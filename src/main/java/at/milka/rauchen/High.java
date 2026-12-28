package at.milka.rauchen;

import at.milka.rauchen.mixin.GameRendererAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Bildeffekte nach Joint oder Bong. Rein optisch: Steuerung, Werte und Tränke bleiben unberührt.
 * Wie stark sie sind, folgt der Minecraft-Einstellung "Verzerrungseffekte".
 */
public final class High {
    /** So viele fein abgestufte Varianten hat der Shader. */
    private static final int LEVELS = 12;
    /** Vom Maximum bis nüchtern dauert es 90 Sekunden. */
    private static final float DECAY = 1f / 1800f;
    private static final int THOUGHTS = 8;

    private static float target, level, lastLevel;
    private static int nextThought;

    private High() {}

    static void inhale(SmokeType type, float strength) {
        target = Math.min(1f, target + strength * (type == SmokeType.BONG ? 0.55f : 0.35f));
        if (nextThought <= 0) nextThought = 160;
    }

    public static float level() {
        return level;
    }

    static void reset() {
        target = level = lastLevel = 0f;
        nextThought = 0;
        apply(Minecraft.getInstance(), null);
    }

    static void tick(Minecraft mc, LocalPlayer player) {
        lastLevel = level;
        target = Math.max(0f, target - DECAY);
        level += (target - level) * 0.02f;
        if (level < 0.002f && target == 0f) level = 0f;

        int step = Math.round(level * mc.options.screenEffectScale().get().floatValue() * LEVELS);
        apply(mc, step == 0 ? null : Identifier.fromNamespaceAndPath(RauchenClient.ID, "high_" + step));
        if (level < 0.15f) return;

        RandomSource random = player.getRandom();
        if (random.nextFloat() < level * 0.25f) {
            Vec3 around = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.6, random.nextGaussian()).scale(2.2);
            SmokeParticles.sparkle(mc.level, player.getEyePosition().add(around), RauchenConfig.rainbow(player.tickCount * 1.5f));
        }
        if (--nextThought <= 0) {
            nextThought = 400 + random.nextInt(400);
            mc.gui.hud.setOverlayMessage(Component.translatable("rauchen.gedanke." + random.nextInt(THOUGHTS)), false);
        }
    }

    /** Schaltet den Bildfilter um, ohne fremde Filter (etwa die Creeper-Sicht) anzufassen. */
    private static void apply(Minecraft mc, Identifier wanted) {
        Identifier active = mc.gameRenderer.currentPostEffect();
        boolean ours = active != null && active.getNamespace().equals(RauchenClient.ID);
        if (active != null && !ours) return;
        if (wanted == null) {
            if (ours) mc.gameRenderer.clearPostEffect();
        } else if (!wanted.equals(active)) {
            ((GameRendererAccessor) mc.gameRenderer).rauchen$setPostEffect(wanted);
        }
    }

    /** Das Sichtfeld atmet langsam mit. */
    public static float fovScale(float partialTick) {
        float amount = Mth.lerp(partialTick, lastLevel, level);
        Minecraft mc = Minecraft.getInstance();
        if (amount <= 0f || mc.player == null) return 1f;
        amount *= mc.options.screenEffectScale().get().floatValue();
        return 1f + 0.06f * amount * Mth.sin((mc.player.tickCount + partialTick) * 0.045f);
    }
}
