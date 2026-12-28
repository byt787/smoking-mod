package at.milka.rauchen;

import at.milka.rauchen.mixin.GameRendererAccessor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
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

    /** Verschiedene Trips. Bei ZUFALL wird bei jedem neuen Trip gewürfelt. */
    enum Trip { ZUFALL, FARBEN, ZEITLUPE, REGENBOGEN, TANZ }

    /** Ein Block, der aus dem Boden hüpft. */
    private record Dancer(ItemStack stack, BlockPos pos, float phase, int start, int end) {}

    private static final List<Dancer> DANCERS = new ArrayList<>();
    private static Trip trip = Trip.FARBEN;
    private static float target, level, lastLevel;
    private static int nextThought;

    private High() {}

    static void inhale(SmokeType type, float strength) {
        if (level < 0.05f || RauchenConfig.trip != Trip.ZUFALL) {
            trip = RauchenConfig.trip != Trip.ZUFALL ? RauchenConfig.trip : Trip.values()[1 + RandomSource.create().nextInt(Trip.values().length - 1)];
        }
        target = Math.min(1f, target + strength * (type == SmokeType.BONG ? 0.55f : 0.35f));
        if (nextThought <= 0) nextThought = 160;
    }

    public static float level() {
        return level;
    }

    public static void reset() {
        target = level = lastLevel = 0f;
        nextThought = 0;
        DANCERS.clear();
        apply(Minecraft.getInstance(), null);
    }

    static void tick(Minecraft mc, LocalPlayer player) {
        lastLevel = level;
        target = Math.max(0f, target - DECAY);
        level += (target - level) * 0.02f;
        if (level < 0.002f && target == 0f) level = 0f;

        // Bei Regenbogen und Tanz bleibt der Bildfilter schwächer, damit man die Welt gut sieht.
        float filter = trip == Trip.REGENBOGEN || trip == Trip.TANZ ? 0.5f : 1f;
        int step = Math.round(amount(1f) * filter * LEVELS);
        apply(mc, step == 0 ? null : Identifier.fromNamespaceAndPath(RauchenClient.ID, (trip == Trip.ZEITLUPE ? "zeitlupe_" : "high_") + step));
        DANCERS.removeIf(dancer -> player.tickCount > dancer.end || dancer.start > player.tickCount);
        if (trip == Trip.TANZ && level > 0.05f && DANCERS.size() < 60 * amount(1f)) dance(mc, player);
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
        float amount = amount(partialTick);
        Minecraft mc = Minecraft.getInstance();
        if (amount <= 0f || mc.player == null) return 1f;
        float speed = trip == Trip.ZEITLUPE ? 0.022f : 0.045f;
        return 1f + 0.06f * amount * Mth.sin((mc.player.tickCount + partialTick) * speed);
    }

    /** Stärke zwischen 0 und 1, schon mit der Minecraft-Einstellung verrechnet. */
    private static float amount(float partialTick) {
        return Mth.lerp(partialTick, lastLevel, level) * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
    }

    /** Lässt den Himmel beim Regenbogen-Trip durch alle Farben wandern. */
    public static int skyColor(int color, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        float amount = trip == Trip.REGENBOGEN ? amount(partialTick) : 0f;
        if (amount <= 0f || mc.player == null) return color;
        int rainbow = 0xFF000000 | Mth.hsvToRgb(Mth.frac((mc.player.tickCount + partialTick) * 0.003f), 0.6f, 1f);
        return ARGB.srgbLerp(Math.min(1f, amount * 1.4f), color, rainbow);
    }

    /** Sucht einen Block an der Oberfläche in der Nähe, der mittanzen darf. */
    private static void dance(Minecraft mc, LocalPlayer player) {
        RandomSource random = player.getRandom();
        double angle = random.nextDouble() * Mth.TWO_PI, distance = 2.5 + random.nextDouble() * 9;
        BlockPos.MutableBlockPos pos = BlockPos.containing(player.getX() + Math.cos(angle) * distance, player.getY() + 4, player.getZ() + Math.sin(angle) * distance).mutable();
        for (int i = 0; i < 10; i++, pos.move(Direction.DOWN)) {
            BlockState state = mc.level.getBlockState(pos);
            if (!state.isCollisionShapeFullBlock(mc.level, pos) || !mc.level.getBlockState(pos.above()).getCollisionShape(mc.level, pos.above()).isEmpty()) continue;
            ItemStack stack = new ItemStack(state.getBlock());
            BlockPos found = pos.immutable();
            if (stack.isEmpty() || DANCERS.stream().anyMatch(dancer -> dancer.pos.equals(found))) return;
            DANCERS.add(new Dancer(stack, found, random.nextInt(4) * Mth.HALF_PI, player.tickCount, player.tickCount + 100 + random.nextInt(120)));
            return;
        }
    }

    /** Zeichnet Regenbögen und tanzende Blöcke in die Welt. */
    static void renderWorld(Minecraft mc, LevelRenderContext context, Vec3 camera, float partialTick) {
        float amount = amount(partialTick);
        if (amount <= 0f || mc.player == null) return;
        float time = mc.player.tickCount + partialTick;
        PoseStack poseStack = context.poseStack();
        if (trip == Trip.REGENBOGEN) {
            for (int i = 0; i < 3; i++) {
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(i * 120f + time * 0.15f));
                // Die Bögen wachsen mit der Stärke aus dem Horizont.
                poseStack.translate(0f, 8f + 22f * Math.min(1f, amount * 2f) + Mth.sin(time * 0.03f + i) * 2f, -44f);
                poseStack.scale(64f, 64f, 64f);
                WorldProps.submit(mc, context, poseStack, CigaretteRenderer.rainbow(), 0xF000F0);
                poseStack.popPose();
            }
        }
        for (Dancer dancer : DANCERS) {
            float fade = Math.clamp(Math.min(time - dancer.start, dancer.end - time) / 15f, 0f, 1f);
            float beat = Math.abs(Mth.sin(time * 0.2f + dancer.phase));
            float squash = 1f - 0.18f * fade * (1f - beat);
            Vec3 pos = Vec3.atBottomCenterOf(dancer.pos).add(0, 1.1f * fade * beat * (0.4f + 0.6f * amount), 0);
            poseStack.pushPose();
            poseStack.translate(pos.x - camera.x, pos.y - camera.y + 0.5f * squash, pos.z - camera.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(22f * fade * Mth.sin(time * 0.1f + dancer.phase)));
            poseStack.mulPose(Axis.ZP.rotationDegrees(9f * fade * beat * Mth.cos(time * 0.2f + dancer.phase)));
            // Etwas größer als ein Block, damit nichts mit dem echten Block darunter flimmert.
            poseStack.scale(1.004f * (2f - squash), 1.004f * squash, 1.004f * (2f - squash));
            WorldProps.submit(mc, context, poseStack, dancer.stack, Vec3.atCenterOf(dancer.pos.above()));
            poseStack.popPose();
        }
    }
}
