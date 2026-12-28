package at.milka.rauchen;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Geräusche und Partikel zu den Emotes, für einen selbst und für Mitspieler gleich. */
final class EmoteEffects {
    private static final int PINK = 0xFF6FA8, GOLD = 0xFFE27A;

    private EmoteEffects() {}

    static void tick(ClientLevel level, AbstractClientPlayer player, EmotePlayer emote) {
        int time = emote.time();
        RandomSource random = player.getRandom();
        Vec3 forward = Vec3.directionFromRotation(0f, player.yBodyRot), side = new Vec3(-forward.z, 0, forward.x);
        Vec3 feet = player.position();
        switch (emote.current()) {
            case WEINEN -> {
                if (time > 6 && time % 3 == 0) {
                    Vec3 eye = feet.add(0, 1.35, 0).add(forward.scale(0.42)).add(side.scale(random.nextBoolean() ? 0.12 : -0.12));
                    SmokeParticles.drop(level, eye, forward.scale(0.03), 0x7CC8FF);
                }
            }
            case WUETEND -> {
                // Bei jedem Aufstampfen
                if (time % 4 == 0) RauchenClient.sound(player, SoundEvents.GRASS_STEP, 0.5f, 0.7f);
                if (time % 6 == 0) SmokeParticles.puff(level, feet.add(0, 1.85, 0), new Vec3(random.nextGaussian() * 0.02, 0.05, random.nextGaussian() * 0.02), 0.06f, 18, 0.5f, 0xE0E0E0);
            }
            case KLATSCHEN -> {
                // Die Hände treffen sich, wenn der Sinus in EmotePoses durch Null geht.
                if (time > 4 && (int) (time * EmotePoses.CLAP / Mth.PI) != (int) ((time - 1) * EmotePoses.CLAP / Mth.PI)) RauchenClient.sound(player, SoundEvents.PLAYER_ATTACK_WEAK, 0.4f, 1.7f);
            }
            case LUFTKUSS -> {
                if (time == EmotePoses.KISS) {
                    RauchenClient.sound(player, SoundEvents.BUBBLE_POP, 0.7f, 1.6f);
                    SmokeParticles.heart(level, player.getEyePosition().add(0, -0.12, 0).add(forward.scale(0.5)), player.getViewVector(1f).scale(0.13), 0.13f, 26);
                }
            }
            case HERZ -> {
                if (time > 8 && time % 12 == 0) SmokeParticles.heart(level, feet.add(0, 2.15, 0).add(forward.scale(0.4)), new Vec3(random.nextGaussian() * 0.01, 0.03, random.nextGaussian() * 0.01), 0.1f, 30);
            }
            case ANGEBEN -> {
                if (time % 5 == 0) SmokeParticles.sparkle(level, around(feet.add(0, 1.4, 0), random, 0.55), GOLD);
            }
            case MEDITIEREN -> {
                if (time % 8 == 0) SmokeParticles.sparkle(level, around(feet.add(0, 0.7, 0), random, 0.6), 0xB59CFF);
            }
            case SALTO -> {
                if (time == 9) RauchenClient.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.4f, 1.3f);
                if (time == 27) RauchenClient.sound(player, SoundEvents.PLAYER_SMALL_FALL, 0.5f, 1f);
            }
            case BOXEN -> {
                if (time % 6 == 3) RauchenClient.sound(player, SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.2f, 1.5f);
            }
            case HIGH_FIVE -> {
                if (emote.pairTime() == Together.CLAP_AT) {
                    RauchenClient.sound(player, SoundEvents.PLAYER_ATTACK_STRONG, 0.7f, 1.6f);
                    Vec3 hands = middle(player, emote).add(0, 1.6, 0);
                    for (int i = 0; i < 5; i++) SmokeParticles.sparkle(level, around(hands, random, 0.12), GOLD);
                }
            }
            case UMARMEN -> {
                if (emote.pairTime() > 14 && emote.pairTime() % 10 == 0) floatingHeart(level, player, emote, random);
            }
            case ANTRAG -> {
                if (!emote.isPaired() && time < Together.WAIT && time % 10 == 0) SmokeParticles.sparkle(level, around(feet.add(0, 0.95, 0).add(forward.scale(0.75)), random, 0.12), GOLD);
                if (emote.pairTime() == 2) RauchenClient.sound(player, SoundEvents.PLAYER_LEVELUP, 0.5f, 1.3f);
                if (emote.pairTime() > 2 && emote.pairTime() % 4 == 0) floatingHeart(level, player, emote, random);
            }
            default -> {}
        }
    }

    /** Die Mitte zwischen beiden. */
    private static Vec3 middle(AbstractClientPlayer player, EmotePlayer emote) {
        return player.position().add(Vec3.directionFromRotation(0f, player.yBodyRot + emote.turnDegrees()).scale(emote.distance() / 2));
    }

    private static void floatingHeart(ClientLevel level, AbstractClientPlayer player, EmotePlayer emote, RandomSource random) {
        Vec3 pos = around(middle(player, emote).add(0, 1.9, 0), random, 0.35);
        SmokeParticles.heart(level, pos, new Vec3(0, 0.03, 0), 0.08f + random.nextFloat() * 0.05f, 30);
        if (random.nextInt(3) == 0) SmokeParticles.sparkle(level, around(pos, random, 0.3), PINK);
    }

    private static Vec3 around(Vec3 pos, RandomSource random, double spread) {
        return pos.add((random.nextDouble() * 2 - 1) * spread, (random.nextDouble() * 2 - 1) * spread, (random.nextDouble() * 2 - 1) * spread);
    }
}
