package at.milka.rauchen;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.valueproviders.ConstantFloat;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.BufferUtils;

/** Der Lautsprecher eines Radios. Wo im Song er gerade ist, bestimmt allein die Uhr, damit alle dasselbe hören. */
final class RadioSpeaker extends AbstractSoundInstance implements TickableSoundInstance {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(RauchenClient.ID, "radio");
    static final int RANGE = 32;

    /** Song und Uhr. Beides darf sich ändern, während der Lautsprecher läuft. */
    static final class Source {
        volatile RadioAudio.Track track = new RadioAudio.Track();
        /** Zeitpunkt (System.nanoTime), an dem der Song bei 0:00 war. */
        volatile long zero;
        volatile boolean running;

        long positionMs() {
            return (System.nanoTime() - zero) / 1_000_000L;
        }
    }

    private final Source source;
    private boolean stopped;

    RadioSpeaker(Source source, Vec3 pos) {
        super(ID, SoundSource.RECORDS, SoundInstance.createUnseededRandom());
        this.source = source;
        sound = new Sound(ID, ConstantFloat.of(1f), ConstantFloat.of(1f), 1, Sound.Type.FILE, true, false, RANGE);
        move(pos);
        tick();
    }

    void move(Vec3 pos) {
        x = pos.x;
        y = pos.y + 0.4;
        z = pos.z;
    }

    void turnOff() {
        stopped = true;
    }

    @Override
    public boolean isStopped() {
        return stopped;
    }

    @Override
    public void tick() {
        // Quadratisch, weil sich Lautstärke fürs Ohr so gleichmäßiger regeln lässt.
        volume = RauchenConfig.radioVolume * RauchenConfig.radioVolume / 10000f;
    }

    @Override
    public WeighedSoundEvents resolve(SoundManager manager) {
        return new WeighedSoundEvents(ID, null);
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary library, Identifier id, boolean repeat) {
        return CompletableFuture.completedFuture(new Stream(source));
    }

    /** Liefert den Ton in kurzen Stücken und richtet sich dabei immer wieder nach der Uhr. */
    static final class Stream implements AudioStream {
        private static final AudioFormat FORMAT = new AudioFormat(RadioAudio.RATE, 16, 1, true, false);
        /** 0,2 Sekunden pro Stück. Minecraft hält vier davon bereit. */
        private static final int CHUNK = RadioAudio.RATE / 5;
        private static final long CHUNK_NANOS = 200_000_000L;
        /** Kleinere Abweichungen als 80 ms hört man nicht, größere werden mit einem Sprung ausgeglichen. */
        private static final long TOLERANCE = RadioAudio.RATE * 80 / 1000;

        private final Source source;
        private final short[] decoded = new short[RadioAudio.BLOCK];
        private byte[] decodedFrom;
        /** Wann das nächste Stück zu hören sein wird. */
        private long heardAt;
        private long position;

        Stream(Source source) {
            this.source = source;
        }

        @Override
        public AudioFormat getFormat() {
            return FORMAT;
        }

        @Override
        public ByteBuffer read(int size) {
            heardAt = Math.max(heardAt, System.nanoTime());
            long wanted = (heardAt - source.zero) / 1000L * RadioAudio.RATE / 1_000_000L;
            if (Math.abs(wanted - position) > TOLERANCE) position = wanted;
            heardAt += CHUNK_NANOS;

            ByteBuffer out = BufferUtils.createByteBuffer(CHUNK * 2).order(ByteOrder.nativeOrder());
            RadioAudio.Track track = source.track;
            for (int i = 0; i < CHUNK; i++) out.putShort(source.running ? sample(track, position + i) : 0);
            position += CHUNK;
            return out.flip();
        }

        private short sample(RadioAudio.Track track, long at) {
            if (at < 0) return 0;
            byte[] block = track.block((int) (at / RadioAudio.BLOCK));
            if (block == null) return 0;
            if (block != decodedFrom) {
                RadioAudio.decode(block, decoded);
                decodedFrom = block;
            }
            return decoded[(int) (at % RadioAudio.BLOCK)];
        }

        @Override
        public void close() {}
    }
}
