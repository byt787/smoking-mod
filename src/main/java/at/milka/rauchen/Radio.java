package at.milka.rauchen;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Das eigene Radio und die der Mitspieler. */
final class Radio {
    static final Radio LOCAL = new Radio();
    static final Map<UUID, Radio> OTHERS = new HashMap<>();
    /** So viel Musik wird vorausgeschickt, damit kurze Hänger nicht zu hören sind. */
    private static final int AHEAD_MS = 2500;
    /** Weiter kann man sich vom eigenen Radio nicht entfernen, ohne dass es ausgeht. */
    private static final double LEASH = 64;

    final RadioSpeaker.Source source = new RadioSpeaker.Source();
    /** Standort, oder null wenn es aus ist. */
    Vec3 pos;
    float yaw;
    int age;
    String title = "";
    private RadioSpeaker speaker;
    private int song;
    private int missing;

    // Nur für das eigene Radio
    private static List<RadioLibrary.Song> playlist = List.of();
    private static int current, sent, failed, songCounter;
    private static boolean started, announced;
    private static Level level;
    private static long lastTick;

    private Radio() {}

    // --- Bedienung ---

    static void play(Minecraft mc, List<RadioLibrary.Song> songs, int index) {
        if (songs.isEmpty() || mc.player == null) return;
        playlist = songs;
        failed = 0;
        if (LOCAL.pos == null) place(mc.player);
        start(index);
    }

    static void place(LocalPlayer player) {
        LOCAL.pos = WorldProps.floorBeside(player, -1.1, 2.3);
        if (LOCAL.pos == null) LOCAL.pos = player.position();
        LOCAL.yaw = player.getYRot();
        LOCAL.age = 0;
        if (LOCAL.speaker != null) LOCAL.speaker.move(LOCAL.pos);
        announced = false;
    }

    static boolean isOn() {
        return LOCAL.pos != null;
    }

    static Path playing() {
        return isOn() ? playlist.get(current).file() : null;
    }

    static void skip(int step) {
        if (!isOn()) return;
        if (RauchenConfig.radioShuffle && step > 0 && playlist.size() > 1) {
            start(current + 1 + Minecraft.getInstance().level.getRandom().nextInt(playlist.size() - 1));
        } else {
            start(current + step);
        }
    }

    private static void start(int index) {
        current = Math.floorMod(index, playlist.size());
        RadioLibrary.Song next = playlist.get(current);
        LOCAL.source.track.closed = true;
        LOCAL.source.running = false;
        LOCAL.source.track = RadioAudio.Track.load(next.file());
        LOCAL.title = next.title();
        LOCAL.song = ++songCounter;
        sent = 0;
        started = announced = false;
    }

    static void stop() {
        if (!isOn()) return;
        LOCAL.source.track.closed = true;
        LOCAL.turnOff();
        announced = false;
    }

    private void turnOff() {
        source.running = false;
        source.track = new RadioAudio.Track();
        pos = null;
        if (speaker != null) speaker.turnOff();
        speaker = null;
    }

    // --- Ablauf ---

    /** Verbindung getrennt oder Welt gewechselt. */
    static void reset() {
        stop();
        OTHERS.values().forEach(Radio::turnOff);
        OTHERS.clear();
        level = null;
    }

    static void tick(Minecraft mc, LocalPlayer player) {
        long now = System.nanoTime();
        if (level != mc.level) {
            if (level != null) reset();
            level = mc.level;
        }
        // Im Pausemenü steht auch die Musik.
        if (mc.isPaused()) LOCAL.source.zero += now - lastTick;
        lastTick = now;
        if (mc.isPaused()) return;

        if (isOn()) tickLocal(mc, player);
        send(mc, player);
        OTHERS.entrySet().removeIf(entry -> {
            Radio radio = entry.getValue();
            radio.missing = mc.level.getPlayerByUUID(entry.getKey()) == null ? radio.missing + 1 : 0;
            if (radio.missing > 60) radio.turnOff();
            if (radio.pos == null) return true;
            radio.tickSound(mc);
            return false;
        });
    }

    private static void tickLocal(Minecraft mc, LocalPlayer player) {
        RadioAudio.Track track = LOCAL.source.track;
        if (!started && track.block(0) != null) {
            started = LOCAL.source.running = true;
            failed = 0;
            LOCAL.source.zero = System.nanoTime() + 300_000_000L;
            mc.gui.hud.setOverlayMessage(Component.translatable(canShare(mc) ? "rauchen.radio.laeuft" : "rauchen.radio.allein", LOCAL.title), false);
        }
        if (!started && track.length == 0) {
            mc.gui.hud.setOverlayMessage(Component.translatable("rauchen.radio.kaputt", LOCAL.title), false);
            if (++failed >= Math.min(playlist.size(), 5)) stop();
            else start(current + 1);
            return;
        }
        if (started && track.length > 0 && LOCAL.source.positionMs() > track.length * (long) RadioAudio.BLOCK_MS + 500) skip(1);
        if (player.position().distanceTo(LOCAL.pos) > LEASH) {
            stop();
            return;
        }
        LOCAL.tickSound(mc);
    }

    private void tickSound(Minecraft mc) {
        age++;
        boolean near = mc.player.position().distanceTo(pos) < RadioSpeaker.RANGE + 8;
        if (!near && speaker != null) {
            speaker.turnOff();
            speaker = null;
        } else if (near && (speaker == null || age % 40 == 0 && !mc.getSoundManager().isActive(speaker))) {
            speaker = new RadioSpeaker(source, pos);
            mc.getSoundManager().play(speaker);
        }
        // Die normale Hintergrundmusik würde nur dazwischenspielen.
        if (near && age % 20 == 0) mc.getMusicManager().stopPlaying();
        if (source.running && age % 12 == 0) {
            var random = mc.level.getRandom();
            mc.level.addParticle(ParticleTypes.NOTE, pos.x + random.nextGaussian() * 0.25, pos.y + 0.8, pos.z + random.nextGaussian() * 0.25, random.nextInt(25) / 24.0, 0, 0);
        }
    }

    // --- Übertragung ---

    /** Falsch, wenn Mitspieler da sind, aber der Server die Musik nicht weitergeben kann. */
    private static boolean canShare(Minecraft mc) {
        return mc.level.players().size() < 2 || ClientPlayNetworking.canSend(RadioSignal.TYPE) || RadioVoice.isReady();
    }

    /** Hat der Server die Mod nicht, sehen die anderen nur, dass ein Radio dasteht. Den Ton bringt der Sprachchat. */
    static void receive(AbstractClientPlayer player, boolean on) {
        if (!on) {
            Radio radio = OTHERS.remove(player.getUUID());
            if (radio != null) radio.turnOff();
            return;
        }
        Radio radio = OTHERS.computeIfAbsent(player.getUUID(), id -> new Radio());
        if (radio.pos != null && radio.pos.distanceTo(player.position()) < 12) return;
        radio.pos = WorldProps.floorBeside(player, -1.1, 2.3);
        if (radio.pos == null) radio.pos = player.position();
        radio.yaw = player.getYRot();
        radio.age = 0;
        radio.source.running = true;
    }

    private static void send(Minecraft mc, LocalPlayer player) {
        RadioVoice.wanted = !ClientPlayNetworking.canSend(RadioSignal.TYPE);
        if (RadioVoice.wanted) return;
        if (!announced) {
            announced = true;
            Vec3 at = isOn() ? LOCAL.pos : Vec3.ZERO;
            String title = LOCAL.title.substring(0, Math.min(LOCAL.title.length(), RadioSignal.MAX_TITLE));
            ClientPlayNetworking.send(new RadioSignal(player.getUUID(), isOn(), LOCAL.song, at.x, at.y, at.z, LOCAL.yaw, title));
        }
        // Allein in der eigenen Welt hört niemand zu.
        if (!isOn() || !started || mc.level.players().size() < 2) return;
        int position = (int) LOCAL.source.positionMs();
        sent = Math.max(sent, position / RadioAudio.BLOCK_MS);
        for (int i = 0; i < 3 && sent * RadioAudio.BLOCK_MS < position + AHEAD_MS; i++) {
            byte[] data = LOCAL.source.track.block(sent);
            if (data == null) return;
            ClientPlayNetworking.send(new RadioBlock(player.getUUID(), LOCAL.song, sent++, position, data));
        }
    }

    static void receive(RadioSignal signal) {
        Minecraft mc = Minecraft.getInstance();
        if (!signal.isValid() || mc.player == null || signal.player().equals(mc.player.getUUID())) return;
        if (!signal.on()) {
            Radio radio = OTHERS.remove(signal.player());
            if (radio != null) radio.turnOff();
            return;
        }
        Radio radio = OTHERS.computeIfAbsent(signal.player(), id -> new Radio());
        boolean changed = radio.pos == null || radio.song != signal.song();
        radio.pos = signal.pos();
        radio.yaw = signal.yaw();
        radio.title = signal.title();
        if (radio.speaker != null) radio.speaker.move(radio.pos);
        if (!changed) return;
        radio.song = signal.song();
        radio.source.running = false;
        radio.source.track = new RadioAudio.Track();
        radio.announce(mc, signal.player());
    }

    static void receive(RadioBlock block) {
        Radio radio = OTHERS.get(block.player());
        if (radio == null || radio.pos == null || radio.song != block.song() || !block.isValid()) return;
        RadioSpeaker.Source source = radio.source;
        long zero = System.nanoTime() - block.positionMs() * 1_000_000L;
        // Die schnellste Nachricht verrät die Uhr des anderen am genauesten. Große Sprünge sind echt.
        if (!source.running || Math.abs(zero - source.zero) > 400_000_000L) source.zero = zero;
        else source.zero = Math.min(source.zero, zero);
        source.track.put(block.index(), block.data());
        source.track.forgetBefore(block.positionMs() / RadioAudio.BLOCK_MS - 8);
        source.running = true;
    }

    private void announce(Minecraft mc, UUID player) {
        var other = mc.level.getPlayerByUUID(player);
        if (other != null) mc.gui.hud.setOverlayMessage(Component.translatable("rauchen.radio.hoert", other.getName(), title), false);
    }

    float bounce(float partialTick) {
        return source.running ? Math.abs((float) Math.sin((age + partialTick) * 0.33f)) : 0f;
    }

    /** Für den Test: welcher Block gerade zu hören ist und ob er da ist. */
    boolean hasSound() {
        return source.running && source.track.block((int) (source.positionMs() / RadioAudio.BLOCK_MS)) != null;
    }
}
