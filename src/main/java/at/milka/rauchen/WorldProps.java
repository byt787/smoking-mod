package at.milka.rauchen;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Dinge, die nur auf diesem Client in der Welt liegen: weggeschnippte Stummel und die Shisha. */
final class WorldProps {
    private static final int BUTT_LIFETIME = 240;

    private static final class Butt {
        final ItemStack stack;
        final float yaw;
        Vec3 pos, last, speed;
        float spin, lastSpin;
        boolean landed;
        int age;

        Butt(ItemStack stack, Vec3 pos, Vec3 speed, float yaw) {
            this.stack = stack;
            this.pos = last = pos;
            this.speed = speed;
            this.yaw = yaw;
        }
    }

    private static final List<Butt> BUTTS = new ArrayList<>();
    private static ClientLevel level;

    private WorldProps() {}

    static void throwButt(AbstractClientPlayer player, ItemStack stack, Vec3 from) {
        Vec3 speed = player.getViewVector(1f).scale(0.42).add(0, 0.17, 0).add(player.getDeltaMovement().multiply(1, 0, 1));
        BUTTS.add(new Butt(stack, from, speed, player.getYRot()));
    }

    static void placeHookah(Smoker smoker, AbstractClientPlayer player) {
        smoker.hookahAge = 0;
        smoker.hookahHost = Sharing.hookahNear(smoker, player.position());
        if (smoker.hookahHost != null) {
            smoker.hookah = smoker.hookahHost.hookah;
            smoker.hookahYaw = smoker.hookahHost.hookahYaw;
            return;
        }
        smoker.hookah = floorBeside(player, CigaretteRenderer.smokingArm(player) == HumanoidArm.RIGHT ? 0.75 : -0.75, 1.5);
        smoker.hookahYaw = player.getYRot();
    }

    /** Platz auf dem Boden schräg vor dem Spieler, rechts bei positivem side. Null, wenn darunter nichts ist. */
    static Vec3 floorBeside(AbstractClientPlayer player, double side, double ahead) {
        Vec3 forward = Vec3.directionFromRotation(0f, player.getYRot());
        Vec3 right = Vec3.directionFromRotation(0f, player.getYRot() + 90f);
        Vec3 start = player.getEyePosition();
        Vec3 wanted = start.add(forward.scale(ahead)).add(right.scale(side));
        // Nicht in Wände stellen, dann nach unten bis zum Boden.
        HitResult wall = clip(player, start, wanted);
        Vec3 top = wall.getType() == HitResult.Type.MISS ? wanted : start.lerp(wall.getLocation(), 0.75);
        HitResult floor = clip(player, top, top.add(0, -4, 0));
        return floor.getType() == HitResult.Type.MISS ? null : floor.getLocation();
    }

    static int buttCount() {
        return BUTTS.size();
    }

    private static BlockHitResult clip(AbstractClientPlayer player, Vec3 from, Vec3 to) {
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
    }

    static void clear() {
        BUTTS.clear();
    }

    static void tick(Minecraft mc, LocalPlayer player) {
        if (level != mc.level) {
            level = mc.level;
            clear();
        }
        BUTTS.removeIf(butt -> ++butt.age > BUTT_LIFETIME);
        for (Butt butt : BUTTS) tickButt(player, butt);
    }

    static void tickHookah(Smoker smoker, AbstractClientPlayer player) {
        Vec3 hookah = smoker.hookah;
        if (hookah == null) return;
        smoker.hookahAge++;
        if (!smoker.state.isActive() || smoker.state.type() != SmokeType.SHISHA) {
            smoker.hookah = null;
            smoker.hookahHost = null;
            return;
        }
        // Geht der Gastgeber, gehört die Shisha dem, der noch raucht.
        if (smoker.hookahHost != null && smoker.hookahHost.hookah != hookah) smoker.hookahHost = null;
        if (smoker.hookahHost == null && smoker.hookahAge % 9 == 0) {
            SmokeParticles.puff(level, hookah.add(0, 1.36, 0), new Vec3(0, 0.012, 0), 0.05f, 40, 0.5f, 0xD8D8D8);
        }
        if (player.position().distanceTo(hookah) > 7) smoker.state.finish();
    }

    private static void tickButt(AbstractClientPlayer player, Butt butt) {
        butt.last = butt.pos;
        butt.lastSpin = butt.spin;
        if (butt.landed) {
            if (butt.age < 160 && butt.age % 8 == 0) {
                SmokeParticles.puff(level, butt.pos.add(0, 0.05, 0), new Vec3(0, 0.01, 0), 0.03f, 35, 0.6f, 0xD0CDC8);
            }
            return;
        }
        BlockHitResult hit = clip(player, butt.pos, butt.pos.add(butt.speed));
        SmokeParticles.spark(level, butt.pos, 0.012);
        if (hit.getType() == HitResult.Type.MISS) {
            butt.pos = butt.pos.add(butt.speed);
            butt.speed = butt.speed.scale(0.98).add(0, -0.045, 0);
            butt.spin += 42f;
            return;
        }
        Direction side = hit.getDirection();
        butt.pos = hit.getLocation().add(side.getUnitVec3().scale(0.02));
        for (int i = 0; i < 9; i++) SmokeParticles.spark(level, butt.pos, 0.05);
        level.playLocalSound(butt.pos.x, butt.pos.y, butt.pos.z, SoundEvents.CANDLE_EXTINGUISH, SoundSource.PLAYERS, 0.4f, 1.5f, false);
        if (side == Direction.UP) {
            butt.landed = true;
            butt.spin = butt.lastSpin = 0f;
        } else {
            Vec3 normal = side.getUnitVec3();
            butt.speed = butt.speed.subtract(normal.scale(2 * butt.speed.dot(normal))).scale(0.35);
        }
    }

    static void render(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level != level) return;
        Vec3 camera = context.levelState().cameraRenderState.pos;
        float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        PoseStack poseStack = context.poseStack();

        High.renderWorld(mc, context, camera, partialTick);
        renderHookah(mc, context, Smoker.LOCAL, camera, partialTick);
        for (Smoker smoker : Smoker.OTHERS.values()) renderHookah(mc, context, smoker, camera, partialTick);
        renderRadio(mc, context, Radio.LOCAL, camera, partialTick);
        for (Radio radio : Radio.OTHERS.values()) renderRadio(mc, context, radio, camera, partialTick);
        for (Butt butt : BUTTS) {
            Vec3 pos = butt.last.lerp(butt.pos, partialTick);
            poseStack.pushPose();
            poseStack.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-butt.yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(butt.lastSpin + (butt.spin - butt.lastSpin) * partialTick));
            poseStack.scale(0.35f, 0.35f, 0.35f);
            submit(mc, context, poseStack, butt.stack, pos.add(0, 0.1, 0));
            poseStack.popPose();
        }
    }

    private static void renderHookah(Minecraft mc, LevelRenderContext context, Smoker smoker, Vec3 camera, float partialTick) {
        Vec3 pos = smoker.hookah;
        if (pos == null || smoker.hookahHost != null) return;
        PoseStack poseStack = context.poseStack();
        float grow = Math.min(1f, (smoker.hookahAge + partialTick) / 6f);
        poseStack.pushPose();
        poseStack.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(-smoker.hookahYaw));
        poseStack.scale(grow, grow, grow);
        poseStack.translate(0f, 0.5f, 0f);
        submit(mc, context, poseStack, CigaretteRenderer.device("shisha", smoker.look.color()), pos.add(0, 0.5, 0));
        poseStack.popPose();
    }

    private static void renderRadio(Minecraft mc, LevelRenderContext context, Radio radio, Vec3 camera, float partialTick) {
        Vec3 pos = radio.pos;
        if (pos == null) return;
        PoseStack poseStack = context.poseStack();
        float grow = Math.min(1f, (radio.age + partialTick) / 6f) * 0.9f, bounce = radio.bounce(partialTick);
        poseStack.pushPose();
        poseStack.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(-radio.yaw));
        // Wippt im Takt mit.
        poseStack.scale(grow * (1f + 0.03f * bounce), grow * (1f - 0.05f * bounce), grow);
        poseStack.translate(0f, 0.5f, 0f);
        submit(mc, context, poseStack, CigaretteRenderer.radio(), pos.add(0, 0.5, 0));
        poseStack.popPose();
    }

    static void submit(Minecraft mc, LevelRenderContext context, PoseStack poseStack, ItemStack stack, Vec3 pos) {
        submit(mc, context, poseStack, stack, LightCoordsUtil.getLightCoords(mc.level, BlockPos.containing(pos)));
    }

    static void submit(Minecraft mc, LevelRenderContext context, PoseStack poseStack, ItemStack stack, int light) {
        ItemStackRenderState item = new ItemStackRenderState();
        mc.getItemModelResolver().updateForTopItem(item, stack, ItemDisplayContext.NONE, mc.level, null, 0);
        item.submit(poseStack, context.submitNodeCollector(), light, OverlayTexture.NO_OVERLAY, 0);
    }
}
