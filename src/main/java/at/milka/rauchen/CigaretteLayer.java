package at.milka.rauchen;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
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

    private static boolean isSmoker(AvatarRenderState state) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && state.id == player.getId() && RauchenClient.STATE.isActive();
    }

    private static float anim(SmokeState.Anim anim) {
        return RauchenClient.STATE.anim(anim, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

    /** Emotes und der Arm, der zum Mund geht. Läuft nach der normalen Animation des Spielers. */
    public static void poseArm(PlayerModel model, AvatarRenderState state) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || state.id != player.getId()) return;
        Emote.pose(model, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
        if (!isSmoker(state)) return;
        HumanoidArm arm = CigaretteRenderer.smokingArm(Minecraft.getInstance().player);
        ModelPart part = arm == HumanoidArm.LEFT ? model.leftArm : model.rightArm;
        float side = arm == HumanoidArm.LEFT ? 1f : -1f;
        float raise = anim(SmokeState.Anim.RAISE);
        float mouth = anim(SmokeState.Anim.MOUTH);
        float flick = anim(SmokeState.Anim.FLICK);
        float x = Mth.lerp(mouth, -0.75f, -1.85f + model.head.xRot * 0.7f) - 0.6f * Math.max(flick, 0f) + 0.15f * anim(SmokeState.Anim.TAP);
        float y = Mth.lerp(mouth, 0.1f, 0.3f) * side + model.head.yRot * mouth;
        part.xRot = Mth.lerp(raise, part.xRot, x);
        part.yRot = Mth.lerp(raise, part.yRot, y);
        part.zRot = Mth.lerp(raise, part.zRot, 0f);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible || !isSmoker(state)) return;
        LocalPlayer player = Minecraft.getInstance().player;
        SmokeState smoke = RauchenClient.STATE;
        HumanoidArm arm = CigaretteRenderer.smokingArm(player);
        float side = arm == HumanoidArm.LEFT ? 1f : -1f;

        if (smoke.hasLighter() && anim(SmokeState.Anim.RAISE) > 0.3f) {
            poseStack.pushPose();
            toHand(poseStack, state, arm, side);
            submitItem(poseStack, collector, light, state, player, CigaretteRenderer.lighter(smoke), 0.4f);
            poseStack.popPose();
        }
        if (smoke.isThrown() || !smoke.type().staysInMouth && anim(SmokeState.Anim.RAISE) < 0.3f) return;

        poseStack.pushPose();
        if (anim(SmokeState.Anim.MOUTH) > 0.7f) {
            getParentModel().root().translateAndRotate(poseStack);
            getParentModel().getHead().translateAndRotate(poseStack);
            poseStack.translate(side * 0.01f, -0.11f, -0.4f);
            poseStack.mulPose(Axis.ZP.rotationDegrees(180f));
            if (smoke.type() == SmokeType.VAPE) poseStack.mulPose(Axis.XP.rotationDegrees(60f));
        } else {
            toHand(poseStack, state, arm, side);
        }
        submitItem(poseStack, collector, light, state, player, CigaretteRenderer.cigarette(smoke), 0.4f);
        poseStack.popPose();
    }

    /** Ursprung vorne an der Handkante, vorne (-z) zeigt vom Körper weg nach oben. */
    private void toHand(PoseStack poseStack, AvatarRenderState state, HumanoidArm arm, float side) {
        getParentModel().translateToHand(state, arm, poseStack);
        poseStack.translate(side * 0.03f, 0.56f, -0.24f);
        poseStack.mulPose(Axis.XP.rotationDegrees(20f));
        poseStack.mulPose(Axis.ZP.rotationDegrees(180f));
    }

    private void submitItem(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, LocalPlayer player, ItemStack stack, float scale) {
        ItemStackRenderState item = new ItemStackRenderState();
        items.updateForLiving(item, stack, ItemDisplayContext.NONE, player);
        poseStack.scale(scale, scale, scale);
        item.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
    }
}
