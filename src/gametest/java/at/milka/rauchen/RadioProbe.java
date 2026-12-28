package at.milka.rauchen;

import net.minecraft.client.Minecraft;

/** Schaut für die Tests in die Radios hinein. */
public final class RadioProbe {
    private RadioProbe() {}

    /** Fragt wie der Sprachchat alle 20 ms nach Ton und schreibt ihn in eine Datei. */
    public static void fakeVoiceChat() {
        Thread thread = new Thread(() -> {
            try (var out = new java.io.DataOutputStream(new java.io.BufferedOutputStream(java.nio.file.Files.newOutputStream(java.nio.file.Path.of("sprachchat.raw"))))) {
                long next = System.nanoTime();
                while (Minecraft.getInstance().isRunning()) {
                    short[] frame = RadioVoice.next();
                    for (int i = 0; i < RadioVoice.FRAME; i++) out.writeShort(frame == null ? 0 : frame[i]);
                    next += 20_000_000L;
                    Thread.sleep(Math.max(0, (next - System.nanoTime()) / 1_000_000L));
                }
            } catch (java.io.IOException | InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }, "Sprachchat-Test");
        thread.setDaemon(true);
        thread.start();
    }

    public static String state() {
        StringBuilder out = new StringBuilder();
        if (Radio.isOn()) out.append("eigenes ").append(state(Radio.LOCAL));
        Radio.OTHERS.values().forEach(radio -> out.append("fremdes ").append(state(radio)));
        return out.isEmpty() ? "kein Radio" : out.toString();
    }

    /** Start des Songs als Uhrzeit: bei beiden Spielern gleich, wenn sie dasselbe hören. */
    private static String state(Radio radio) {
        return radio.title + ", Ton da: " + radio.hasSound() + ", 0:00 war um " + (System.currentTimeMillis() - radio.source.positionMs()) % 1_000_000;
    }
}
