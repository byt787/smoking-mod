package at.milka.rauchen;

import at.milka.rauchen.SmokeState.Anim;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import org.joml.Vector3f;

public final class CigaretteRenderer {
    /** Position und Drehung in der Ich-Perspektive. Angaben für die linke Hand, rechts wird gespiegelt. */
    private record Pose(float x, float y, float z, float yaw, float pitch, float roll) {
        Pose lerp(Pose to, float t) {
            return new Pose(Mth.lerp(t, x, to.x), Mth.lerp(t, y, to.y), Mth.lerp(t, z, to.z),
                Mth.lerp(t, yaw, to.yaw), Mth.lerp(t, pitch, to.pitch), Mth.lerp(t, roll, to.roll));
        }

        void apply(PoseStack stack, float side) {
            stack.translate(side * x, y, z);
            stack.mulPose(Axis.ZP.rotationDegrees(side * roll));
            stack.mulPose(Axis.YP.rotationDegrees(side * yaw));
            stack.mulPose(Axis.XP.rotationDegrees(pitch));
        }
    }

    // Ursprung der Hand ist die Mitte der Handkante, der Arm zeigt von dort nach unten.
    private static final Pose HAND_REST = new Pose(0.50f, -0.25f, -0.90f, 20f, -20f, 12f);
    private static final Pose HAND_MOUTH = new Pose(0.15f, -0.20f, -0.52f, 15f, -25f, 26f);
    private static final Pose HAND_LIGHTER = new Pose(0.20f, -0.31f, -0.68f, 20f, -22f, 22f);
    private static final Pose LIGHTER = new Pose(0.13f, -0.24f, -0.64f, 20f, 0f, 8f);

    /** Haltung des Gegenstands in Ruhe und am Mund, mit passender Größe. */
    private record Hold(Pose rest, float restScale, Pose mouth, float mouthScale) {}

    private static final Map<SmokeType, Hold> HOLDS = Map.of(
        SmokeType.ZIGARETTE, new Hold(new Pose(0.415f, -0.19f, -0.99f, 35f, 28f, 0f), 0.45f, new Pose(0.05f, -0.185f, -0.44f, -10f, 6f, 0f), 0.3f),
        SmokeType.ZIGARRE, new Hold(new Pose(0.41f, -0.185f, -0.99f, 35f, 28f, 0f), 0.48f, new Pose(0.05f, -0.185f, -0.45f, -10f, 6f, 0f), 0.32f),
        SmokeType.PFEIFE, new Hold(new Pose(0.39f, -0.20f, -0.81f, -50f, 0f, 0f), 0.5f, new Pose(0.05f, -0.20f, -0.44f, -10f, 0f, 0f), 0.32f),
        SmokeType.VAPE, new Hold(new Pose(0.45f, -0.17f, -0.86f, 15f, -10f, 8f), 0.45f, new Pose(0.05f, -0.19f, -0.47f, 0f, 42f, 0f), 0.34f),
        SmokeType.JOINT, new Hold(new Pose(0.415f, -0.19f, -0.99f, 35f, 28f, 0f), 0.46f, new Pose(0.05f, -0.185f, -0.44f, -10f, 6f, 0f), 0.31f),
        SmokeType.BONG, new Hold(new Pose(0.44f, -0.10f, -0.88f, 20f, -8f, 8f), 0.55f, new Pose(0.05f, -0.24f, -0.50f, 0f, 38f, 0f), 0.42f),
        SmokeType.DRACHENPFEIFE, new Hold(new Pose(0.39f, -0.19f, -0.81f, -50f, 0f, 0f), 0.55f, new Pose(0.05f, -0.20f, -0.44f, -10f, 0f, 0f), 0.34f),
        SmokeType.SEIFENBLASEN, new Hold(new Pose(0.39f, -0.19f, -0.81f, -50f, 0f, 0f), 0.5f, new Pose(0.05f, -0.20f, -0.44f, -10f, 0f, 0f), 0.32f),
        SmokeType.SHISHA, new Hold(new Pose(0.43f, -0.19f, -0.95f, 35f, 28f, 0f), 0.5f, new Pose(0.05f, -0.195f, -0.46f, -10f, 6f, 0f), 0.34f)
    );

    private static final Map<String, ItemStack> STACKS = new HashMap<>();
    /** Letzte Position der Glut im Bild, damit der Rauch genau dort aufsteigt. */
    private static final Vector3f tip = new Vector3f();
    private static boolean tipValid;

    private CigaretteRenderer() {}

    /**
     * Ein normaler Stock, der nur anders aussieht. Es wird kein neues Item registriert,
     * deshalb verändert die Mod nichts, was ein Server sehen könnte.
     */
    private static ItemStack stack(String model) {
        return STACKS.computeIfAbsent(model, name -> {
            ItemStack stack = new ItemStack(Items.STICK);
            stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(RauchenClient.ID, name));
            return stack;
        });
    }

    /** Gegenstand mit einfärbbaren Teilen: Feuerzeug, Vape, Shisha und Bong. */
    static ItemStack device(String model, int color) {
        int rgb = RauchenConfig.deviceColor(color);
        ItemStack plain = stack(model);
        return STACKS.computeIfAbsent(model + '#' + rgb, key -> {
            ItemStack stack = plain.copy();
            stack.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb));
            return stack;
        });
    }

    static ItemStack cigarette(Smoker smoker) {
        SmokeState state = smoker.state;
        SmokeType type = state.type();
        boolean burning = state.isLit() || state.phase() == SmokeState.Phase.FLICK || state.phase() == SmokeState.Phase.PUT_AWAY;
        String glow = state.isGlowing() ? "_zug" : "";
        return switch (type) {
            case ZIGARETTE, ZIGARRE, JOINT -> stack(type.id() + (burning ? "_" + state.stage() + glow : "_neu"));
            case PFEIFE -> stack(burning ? "pfeife_an" + glow : "pfeife");
            case DRACHENPFEIFE -> stack("drachenpfeife" + glow);
            case VAPE, BONG -> device(type.id() + glow, smoker.color);
            case SHISHA -> device("shisha_schlauch", smoker.color);
            case SEIFENBLASEN -> device("seifenblasen", smoker.color);
        };
    }

    static ItemStack icon(SmokeType type) {
        return switch (type) {
            case ZIGARETTE, ZIGARRE, JOINT -> stack(type.id() + "_0");
            case PFEIFE -> stack("pfeife_an");
            case DRACHENPFEIFE -> stack("drachenpfeife");
            case VAPE, SHISHA, BONG, SEIFENBLASEN -> device(type.id(), RauchenConfig.color);
        };
    }

    static ItemStack lighter(Smoker smoker) {
        return device(smoker.state.isFlameOn() ? "feuerzeug_an" : "feuerzeug", smoker.color);
    }

    static HumanoidArm smokingArm(AbstractClientPlayer player) {
        return player.getMainArm().getOpposite();
    }

    /** Ob die Nebenhand die Zigarette dauerhaft halten kann. Sonst bleibt sie zwischen den Zügen im Mund. */
    static boolean handFree(AbstractClientPlayer player) {
        return player.getOffhandItem().isEmpty() && !player.getMainHandItem().has(DataComponents.MAP_ID);
    }

    /** So weit wird das Item der Nebenhand nach unten geschoben, solange die Rauchhand im Bild ist. */
    public static float offhandLowering(float partialTick) {
        return 2f * Smoker.LOCAL.state.anim(Anim.RAISE, partialTick);
    }

    public static void firstPerson(ItemInHandRenderer renderer, float partialTick, PoseStack poseStack, SubmitNodeCollector collector, LocalPlayer player, int light) {
        SmokeState state = Smoker.LOCAL.state;
        tipValid = false;
        if (!state.isActive() || player.isScoping()) return;

        HumanoidArm arm = smokingArm(player);
        float side = arm == HumanoidArm.RIGHT ? 1f : -1f;
        float raise = state.anim(Anim.RAISE, partialTick);
        float mouth = state.anim(Anim.MOUTH, partialTick);
        float tap = state.anim(Anim.TAP, partialTick);
        Hold hold = HOLDS.get(state.type());
        float time = player.tickCount + partialTick;
        // Beim Ziehen zittert die Hand leicht, in Ruhe bewegt sie sich langsam mit dem Atem.
        float sway = Mth.sin(time * 0.07f) * 0.006f * (1f - mouth) + (state.isDragging() ? Mth.sin(time * 0.9f) * 0.0012f : 0f);
        float drop = (1f - raise) * -0.75f;
        // Auf dem Weg zum Mund beschreibt die Hand einen kleinen Bogen.
        float arc = Mth.sin(mouth * Mth.PI);

        // Hand
        if (raise > 0.01f && !player.isInvisible()) {
            Pose hand = state.hasLighter() ? HAND_LIGHTER : HAND_REST.lerp(HAND_MOUTH, mouth);
            poseStack.pushPose();
            poseStack.translate(0f, drop + sway - arc * 0.03f, 0f);
            applyGesture(poseStack, state, partialTick, side, tap);
            hand.apply(poseStack, side);
            submitArm(poseStack, collector, player, arm, light);
            poseStack.popPose();
        }

        // Feuerzeug
        if (state.hasLighter() && raise > 0.01f) {
            poseStack.pushPose();
            poseStack.translate(0f, drop, 0f);
            LIGHTER.apply(poseStack, side);
            poseStack.scale(0.42f, 0.42f, 0.42f);
            renderer.renderItem(player, lighter(Smoker.LOCAL), ItemDisplayContext.NONE, poseStack, collector, light);
            poseStack.popPose();
        }

        // Zigarette: in der Hand oder, wenn die Hand gerade weg ist, im Mund
        if (state.isThrown()) return;
        poseStack.pushPose();
        if (!state.isLoose()) {
            poseStack.translate(0f, state.type().staysInMouth ? drop * (1f - mouth) : drop, 0f);
        }
        poseStack.translate(0f, sway - arc * 0.03f, 0f);
        applyGesture(poseStack, state, partialTick, side, tap);
        hold.rest.lerp(hold.mouth, mouth).apply(poseStack, side);
        float scale = Mth.lerp(mouth, hold.restScale, hold.mouthScale);
        poseStack.scale(scale, scale, scale);
        renderer.renderItem(player, cigarette(Smoker.LOCAL), ItemDisplayContext.NONE, poseStack, collector, light);
        float[] glow = state.type().tip(state.stage());
        if (glow != null) {
            poseStack.last().pose().transformPosition((glow[0] - 8f) / 16f, (glow[1] - 8f) / 16f, (glow[2] - 8f) / 16f, tip);
            tipValid = true;
        }
        poseStack.popPose();
    }

    /** Bewegungen aus dem Ellbogen: Schnippen und Asche abklopfen. */
    private static void applyGesture(PoseStack poseStack, SmokeState state, float partialTick, float side, float tap) {
        float flick = state.anim(Anim.FLICK, partialTick);
        if (flick == 0f && tap == 0f) return;
        // Drehpunkt ist der Ellbogen unterhalb des Bildes.
        poseStack.translate(side * 0.5f, -0.9f, -0.5f);
        poseStack.mulPose(Axis.XP.rotationDegrees((flick < 0f ? -14f * flick : -20f * flick) - 7f * tap));
        poseStack.mulPose(Axis.ZP.rotationDegrees(side * (8f * flick - 5f * tap)));
        poseStack.translate(side * -0.5f, 0.9f, 0.5f);
    }

    /** Zeichnet den Arm mit dem Skin des Spielers, Handkante im Ursprung, Arm nach unten. */
    private static void submitArm(PoseStack poseStack, SubmitNodeCollector collector, LocalPlayer player, HumanoidArm arm, int light) {
        AvatarRenderer<AbstractClientPlayer> avatar = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
        Identifier skin = player.getSkin().body().texturePath();
        boolean right = arm == HumanoidArm.RIGHT;
        float side = right ? -1f : 1f;
        // Vanilla dreht den Arm um seine Schulter (5, 2) um 0.1 rad, das wird hier herausgerechnet.
        poseStack.translate(-side * 1f / 16f, -10f / 16f, 0f);
        poseStack.mulPose(Axis.ZP.rotation(side * 0.1f));
        poseStack.translate(-side * 5f / 16f, -2f / 16f, 0f);
        if (right) {
            avatar.renderRightHand(poseStack, collector, light, skin, player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
        } else {
            avatar.renderLeftHand(poseStack, collector, light, skin, player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
        }
    }

    /** Glut relativ zur Kamera, oder null wenn die Zigarette gerade nicht in der Ich-Perspektive zu sehen ist. */
    static Vector3f tipInView() {
        return tipValid ? new Vector3f(tip) : null;
    }
}
