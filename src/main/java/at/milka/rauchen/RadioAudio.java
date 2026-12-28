package at.milka.rauchen;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.JavaLayerException;
import javazoom.jl.decoder.SampleBuffer;
import net.minecraft.client.sounds.JOrbisAudioStream;
import org.jflac.ChannelData;
import org.jflac.FLACDecoder;
import org.jflac.frame.Frame;
import org.jflac.metadata.StreamInfo;

/**
 * Der Ton des Radios: Mono mit 32 kHz, gepackt als IMA-ADPCM (4 Bit pro Wert). Damit braucht Musik nur 16 KB pro
 * Sekunde, und wer sie empfängt, muss keine fremden Dateien öffnen, sondern nur Zahlen entpacken.
 */
final class RadioAudio {
    static final int RATE = 32000;
    /** Ein Block ist eine Viertelsekunde. */
    static final int BLOCK = RATE / 4, BLOCK_MS = 250, BLOCK_BYTES = 3 + BLOCK / 2;
    /** Länger als drei Stunden wird nichts geladen. */
    private static final int MAX_BLOCKS = 3 * 60 * 60 * 4;

    private static final int[] INDEX = {-1, -1, -1, -1, 2, 4, 6, 8};
    private static final int[] STEP = {
        7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31, 34, 37, 41, 45, 50, 55, 60, 66, 73, 80, 88, 97, 107, 118, 130, 143, 157, 173,
        190, 209, 230, 253, 279, 307, 337, 371, 408, 449, 494, 544, 598, 658, 724, 796, 876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066,
        2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899, 15289, 16818,
        18500, 20350, 22385, 24623, 27086, 29794, 32767};

    private RadioAudio() {}

    static boolean isSupported(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".mp3") || name.endsWith(".ogg") || name.endsWith(".flac") || name.endsWith(".wav");
    }

    /** Ein Song in gepackten Blöcken, der noch wachsen kann, während er schon läuft. */
    static final class Track {
        private final Map<Integer, byte[]> blocks = new ConcurrentHashMap<>();
        /** Anzahl der Blöcke, sobald sie feststeht, vorher -1. */
        volatile int length = -1;
        volatile boolean closed;

        byte[] block(int i) {
            return blocks.get(i);
        }

        void put(int i, byte[] data) {
            blocks.put(i, data);
        }

        /** Vergisst alles vor diesem Block. */
        void forgetBefore(int first) {
            blocks.keySet().removeIf(i -> i < first);
        }

        /** Lädt eine Datei im Hintergrund. */
        static Track load(Path file) {
            Track track = new Track();
            Thread thread = new Thread(() -> {
                Packer packer = new Packer(track);
                try {
                    decode(file, packer);
                } catch (IOException | JavaLayerException | UnsupportedAudioFileException | RuntimeException e) {
                    if (!track.closed) RauchenClient.LOGGER.warn("Das Radio kann eine Datei nicht (ganz) lesen: {}", e.toString());
                }
                packer.finish();
            }, "Rauchen Radio");
            thread.setDaemon(true);
            thread.start();
            return track;
        }
    }

    private static void decode(Path file, Packer out) throws IOException, JavaLayerException, UnsupportedAudioFileException {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        try (InputStream in = new BufferedInputStream(Files.newInputStream(file), 1 << 16)) {
            if (name.endsWith(".mp3")) mp3(in, out);
            else if (name.endsWith(".ogg")) ogg(in, out);
            else if (name.endsWith(".flac")) flac(in, out);
            else wav(in, out);
        }
    }

    private static void mp3(InputStream in, Packer out) throws JavaLayerException {
        Bitstream stream = new Bitstream(in);
        Decoder decoder = new Decoder();
        Header header;
        while (!out.full() && (header = stream.readFrame()) != null) {
            SampleBuffer pcm;
            try {
                pcm = (SampleBuffer) decoder.decodeFrame(header, stream);
            } catch (JavaLayerException | ArrayIndexOutOfBoundsException e) {
                // Einzelne kaputte Stücke überspringen.
                stream.closeFrame();
                continue;
            }
            int channels = pcm.getChannelCount();
            short[] samples = pcm.getBuffer();
            out.rate(pcm.getSampleFrequency());
            for (int i = 0; i + channels <= pcm.getBufferLength(); i += channels) {
                out.add(channels == 1 ? samples[i] : (samples[i] + samples[i + 1]) * 0.5f);
            }
            stream.closeFrame();
        }
    }

    private static void ogg(InputStream in, Packer out) throws IOException {
        try (JOrbisAudioStream stream = new JOrbisAudioStream(in)) {
            int channels = stream.getFormat().getChannels();
            out.rate(stream.getFormat().getSampleRate());
            float[] sum = {0f};
            int[] count = {0};
            boolean more = true;
            while (more && !out.full()) {
                more = stream.readChunk(value -> {
                    sum[0] += value;
                    if (++count[0] == channels) {
                        out.add(sum[0] / channels * 32767f);
                        sum[0] = count[0] = 0;
                    }
                });
            }
        }
    }

    private static void flac(InputStream in, Packer out) throws IOException {
        FLACDecoder decoder = new FLACDecoder(in);
        StreamInfo info = decoder.readStreamInfo();
        decoder.readMetadata(info);
        int channels = info.getChannels();
        // Bringt 8, 16 oder 24 Bit auf den Bereich von 16 Bit.
        float scale = (float) Math.pow(2, 16 - info.getBitsPerSample()) / channels;
        out.rate(info.getSampleRate());
        Frame frame;
        while (!out.full() && (frame = decoder.readNextFrame()) != null) {
            ChannelData[] data = decoder.getChannelData();
            for (int i = 0; i < frame.header.blockSize; i++) {
                float sum = 0f;
                for (int c = 0; c < channels; c++) sum += data[c].getOutput()[i];
                out.add(sum * scale);
            }
        }
    }

    private static void wav(InputStream in, Packer out) throws IOException, UnsupportedAudioFileException {
        try (AudioInputStream raw = AudioSystem.getAudioInputStream(in)) {
            AudioFormat from = raw.getFormat();
            int channels = from.getChannels();
            AudioFormat to = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, from.getSampleRate(), 16, channels, channels * 2, from.getSampleRate(), false);
            out.rate(from.getSampleRate());
            try (AudioInputStream pcm = AudioSystem.getAudioInputStream(to, raw)) {
                byte[] bytes = new byte[channels * 2 * 4096];
                int n;
                while (!out.full() && (n = pcm.readNBytes(bytes, 0, bytes.length)) > 0) {
                    for (int i = 0; i + channels * 2 <= n; i += channels * 2) {
                        float sum = 0f;
                        for (int c = 0; c < channels; c++) sum += (short) (bytes[i + c * 2] & 255 | bytes[i + c * 2 + 1] << 8);
                        out.add(sum / channels);
                    }
                }
            }
        }
    }

    /** Rechnet auf 32 kHz um und packt die Werte in Blöcke. */
    static final class Packer {
        private static final int TAPS = 16;
        private final Track track;
        private final short[] block = new short[BLOCK];
        private final float[] history = new float[TAPS];
        private int filled, index;
        private double step, next;
        private float cutoff;

        Packer(Track track) {
            this.track = track;
        }

        boolean full() {
            return track.closed || index >= MAX_BLOCKS;
        }

        void rate(float rate) {
            step = RATE / (double) rate;
            cutoff = (float) Math.min(1.0, step * 0.95);
        }

        void add(float value) {
            System.arraycopy(history, 1, history, 0, TAPS - 1);
            history[TAPS - 1] = value;
            next += step;
            while (next >= 1.0) {
                next -= 1.0;
                // So weit liegt der gesuchte Zeitpunkt vor dem neuesten Wert, in Schritten der Quelle.
                float back = (float) (next / step) + TAPS / 2f - 1f;
                float sum = 0f, weights = 0f;
                for (int i = 0; i < TAPS; i++) {
                    float x = TAPS - 1 - i - back;
                    float weight = sinc(x * cutoff) * (0.5f + 0.5f * (float) Math.cos(Math.PI * Math.min(1f, Math.abs(x) / (TAPS / 2f))));
                    sum += history[i] * weight;
                    weights += weight;
                }
                push(sum / weights);
            }
        }

        private static float sinc(float x) {
            if (Math.abs(x) < 1e-4f) return 1f;
            double p = Math.PI * x;
            return (float) (Math.sin(p) / p);
        }

        private void push(float value) {
            block[filled++] = (short) Math.clamp(Math.round(value), -32768, 32767);
            if (filled == BLOCK) flush();
        }

        private void flush() {
            track.put(index++, encode(block));
            java.util.Arrays.fill(block, (short) 0);
            filled = 0;
        }

        void finish() {
            if (filled > 0) flush();
            track.length = index;
        }
    }

    private static int decodeStep(int code, int step) {
        int diff = step >> 3;
        if ((code & 4) != 0) diff += step;
        if ((code & 2) != 0) diff += step >> 1;
        if ((code & 1) != 0) diff += step >> 2;
        return (code & 8) != 0 ? -diff : diff;
    }

    /** Jeder Block beginnt mit Startwert und Schrittweite und lässt sich allein entpacken. */
    static byte[] encode(short[] samples) {
        byte[] out = new byte[BLOCK_BYTES];
        int value = samples[0], index = 0;
        // Passende Schrittweite für den Anfang, sonst knackt es an den Übergängen.
        int jump = 0;
        for (int i = 1; i < 16; i++) jump = Math.max(jump, Math.abs(samples[i] - samples[i - 1]));
        while (index < 88 && STEP[index] * 3 / 2 < jump) index++;
        out[0] = (byte) value;
        out[1] = (byte) (value >> 8);
        out[2] = (byte) index;
        for (int i = 0; i < BLOCK; i++) {
            int step = STEP[index], diff = samples[i] - value, code = 0;
            if (diff < 0) {
                code = 8;
                diff = -diff;
            }
            if (diff >= step) {
                code |= 4;
                diff -= step;
            }
            if (diff >= step >> 1) {
                code |= 2;
                diff -= step >> 1;
            }
            if (diff >= step >> 2) code |= 1;
            value = Math.clamp(value + decodeStep(code, step), -32768, 32767);
            index = Math.clamp(index + INDEX[code & 7], 0, 88);
            out[3 + i / 2] |= (byte) (code << (i % 2 * 4));
        }
        return out;
    }

    static void decode(byte[] data, short[] out) {
        int value = (short) (data[0] & 255 | data[1] << 8), index = Math.clamp(data[2], 0, 88);
        for (int i = 0; i < BLOCK; i++) {
            int code = data[3 + i / 2] >> i % 2 * 4 & 15;
            value = Math.clamp(value + decodeStep(code, STEP[index]), -32768, 32767);
            index = Math.clamp(index + INDEX[code & 7], 0, 88);
            out[i] = (short) value;
        }
    }
}
