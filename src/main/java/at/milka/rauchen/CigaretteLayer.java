package at.milka.rauchen;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Zigarette, Feuerzeug und Armhaltung in der Außenansicht (F5) und im Inventar. */
public final class CigaretteLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private final ItemModelResolver items;

    CigaretteLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, ItemModelResolver items) {
        super(parent);
        this.items = items;
    }

    private static float partialTick() {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
    }

    /** Emotes und der Arm, der zum Mund geht. Läuft nach der normalen Animation des Spielers. */
    public static void poseArm(PlayerModel model, AvatarRenderState state) {
        Smoker smoker = Smoker.of(state.id);
        if (smoker == null) return;
        float partialTick = partialTick();
        smoker.emote.pose(model, partialTick);
        if (!smoker.state.isActive()) return;
        boolean left = state.mainArm == HumanoidArm.RIGHT;
        ModelPart part = left ? model.leftArm : model.rightArm;
        float side = left ? 1f : -1f;
        float raise = smoker.state.anim(SmokeState.Anim.RAISE, partialTick);
        float mouth = smoker.state.anim(SmokeState.Anim.MOUTH, partialTick);
        float flick = smoker.state.anim(SmokeState.Anim.FLICK, partialTick);
        float tap = smoker.state.anim(SmokeState.Anim.TAP, partialTick);
        if (smoker.state.isRolling()) {
            for (ModelPart arm : new ModelPart[] {model.rightArm, model.leftArm}) {
                float inward = arm == model.rightArm ? -1f : 1f;
                arm.xRot = Mth.lerp(raise, arm.xRot, -1.05f - 0.25f * mouth);
                arm.yRot = Mth.lerp(raise, arm.yRot, 0.5f * inward);
                arm.zRot = Mth.lerp(raise, arm.zRot, 0f);
            }
            model.head.xRot = Mth.lerp(raise, model.head.xRot, 0.45f);
            return;
        }
        float reach = smoker.state.anim(SmokeState.Anim.REACH, partialTick);
        if (smoker.state.type() == SmokeType.KAUGUMMI && smoker.state.phase() == SmokeState.Phase.SMOKING) raise *= 1f - mouth;
        float x = Mth.lerp(mouth, -0.75f, -1.85f + model.head.xRot * 0.7f) - 0.6f * Math.max(flick, 0f) + 0.15f * tap;
        x = Mth.lerp(reach, x, -1.45f);
        float y = Mth.lerp(mouth, 0.1f, 0.3f) * side + model.head.yRot * mouth;
        y = Mth.lerp(reach, y, 0.25f * side);
        part.xRot = Mth.lerp(raise, part.xRot, x);
        part.yRot = Mth.lerp(raise, part.yRot, y);
        part.zRot = Mth.lerp(raise, part.zRot, 0f);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        Smoker smoker = Smoker.of(state.id);
        if (state.isInvisible || smoker == null) return;
        if (!(Minecraft.getInstance().level.getEntity(state.id) instanceof AbstractClientPlayer player)) return;
        if (smoker.emote.holdsRing()) {
            poseStack.pushPose();
            getParentModel().translateToHand(state, HumanoidArm.RIGHT, poseStack);
            poseStack.translate(-0.03f, 0.62f, -0.22f);
            poseStack.mulPose(Axis.XP.rotationDegrees(-100f));
            // Der Deckel zeigt zu einem selbst, der andere schaut auf den Ring.
            poseStack.mulPose(Axis.YP.rotationDegrees(180f));
            submitItem(poseStack, collector, light, state, player, CigaretteRenderer.ringBox(), 0.45f);
            poseStack.popPose();
        }
        if (!smoker.state.isActive()) return;
        SmokeState smoke = smoker.state;
        float partialTick = partialTick();
        float raise = smoke.anim(SmokeState.Anim.RAISE, partialTick);
        HumanoidArm arm = state.mainArm.getOpposite();
        float side = arm == HumanoidArm.LEFT ? 1f : -1f;

        if (smoke.isRolling()) {
            poseStack.pushPose();
            getParentModel().root().translateAndRotate(poseStack);
            poseStack.translate(0f, 0.42f - 0.2f * smoke.anim(SmokeState.Anim.MOUTH, partialTick), -0.55f);
            poseStack.mulPose(Axis.ZP.rotationDegrees(180f));
            poseStack.mulPose(Axis.YP.rotationDegrees(90f));
            submitItem(poseStack, collector, light, state, player, CigaretteRenderer.rollingPaper(smoke), 0.45f);
            poseStack.popPose();
            return;
        }
        if (smoke.hasLighter() && raise > 0.3f) {
            poseStack.pushPose();
            toHand(poseStack, state, arm, side);
            submitItem(poseStack, collector, light, state, player, CigaretteRenderer.lighter(smoker), 0.4f);
            poseStack.popPose();
        }
        if (smoke.isThrown() || !smoke.type().staysInMouth && raise < 0.3f) return;

        poseStack.pushPose();
        if (smoke.anim(SmokeState.Anim.MOUTH, partialTick) > 0.7f) {
            getParentModel().root().translateAndRotate(poseStack);
            getParentModel().getHead().translateAndRotate(poseStack);
            poseStack.translate(side * 0.01f, -0.11f, -0.4f);
            poseStack.mulPose(Axis.ZP.rotationDegrees(180f));
            if (smoke.type().isUpright()) poseStack.mulPose(Axis.XP.rotationDegrees(60f));
        } else {
            toHand(poseStack, state, arm, side);
        }
        submitItem(poseStack, collector, light, state, player, CigaretteRenderer.cigarette(smoker), 0.4f);
        poseStack.popPose();
    }

    /** Ursprung vorne an der Handkante, vorne (-z) zeigt vom Körper weg nach oben. */
    private void toHand(PoseStack poseStack, AvatarRenderState state, HumanoidArm arm, float side) {
        getParentModel().translateToHand(state, arm, poseStack);
        poseStack.translate(side * 0.03f, 0.56f, -0.24f);
        poseStack.mulPose(Axis.XP.rotationDegrees(20f));
        poseStack.mulPose(Axis.ZP.rotationDegrees(180f));
    }

    private void submitItem(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, AbstractClientPlayer player, ItemStack stack, float scale) {
        ItemStackRenderState item = new ItemStackRenderState();
        items.updateForLiving(item, stack, ItemDisplayContext.NONE, player);
        poseStack.scale(scale, scale, scale);
        item.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
    }
}
