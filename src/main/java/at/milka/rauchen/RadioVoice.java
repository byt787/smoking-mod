package at.milka.rauchen;

/** Schneidet das eigene Radio in die 20-ms-Stücke, die der Sprachchat verschickt. */
final class RadioVoice {
    /** Der Sprachchat arbeitet mit 48 kHz, also mit drei Werten für je zwei vom Radio. */
    static final int FRAME = 960;
    private static final int SOURCE_FRAME = FRAME * 2 / 3;
    private static final long TOLERANCE = RadioAudio.RATE * 80 / 1000;
    /** Etwas leiser, damit man sich darüber noch unterhalten kann. */
    private static final float GAIN = 0.55f;

    /** Ob das Radio über den Sprachchat laufen soll, gesetzt vom Spiel. */
    static volatile boolean wanted;
    private static volatile long lastAsked;

    // Nur im Mikrofon-Thread
    private static final short[] DECODED = new short[RadioAudio.BLOCK];
    private static byte[] decodedFrom;
    private static long position;

    private RadioVoice() {}

    /** Der Sprachchat ist verbunden, eingeschaltet und hat ein Mikrofon, denn er fragt laufend nach Ton. */
    static boolean isReady() {
        return System.nanoTime() - lastAsked < 1_000_000_000L;
    }

    /** Das nächste Stück Musik, oder null wenn nichts läuft. */
    static short[] next() {
        lastAsked = System.nanoTime();
        RadioSpeaker.Source source = Radio.LOCAL.source;
        if (!wanted || !source.running) return null;
        long now = (lastAsked - source.zero) / 1000L * RadioAudio.RATE / 1_000_000L;
        if (Math.abs(now - position) > TOLERANCE) position = now;
        RadioAudio.Track track = source.track;
        short[] out = new short[FRAME];
        for (int i = 0; i < FRAME; i++) {
            long at = position + i * 2L / 3;
            float between = i * 2 % 3 / 3f;
            float value = sample(track, at);
            if (between > 0f) value += (sample(track, at + 1) - value) * between;
            out[i] = (short) (value * GAIN);
        }
        position += SOURCE_FRAME;
        return out;
    }

    private static short sample(RadioAudio.Track track, long at) {
        if (at < 0) return 0;
        byte[] block = track.block((int) (at / RadioAudio.BLOCK));
        if (block == null) return 0;
        if (block != decodedFrom) {
            RadioAudio.decode(block, DECODED);
            decodedFrom = block;
        }
        return DECODED[(int) (at % RadioAudio.BLOCK)];
    }
}
