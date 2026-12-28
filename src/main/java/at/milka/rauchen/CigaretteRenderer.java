package at.milka.rauchen;

import at.milka.rauchen.SmokeState.Anim;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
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
    /** Beide Hände beim Drehen, dazwischen das Papier. */
    private static final Pose HAND_ROLL = new Pose(0.24f, -0.34f, -0.72f, 25f, -30f, 38f);
    private static final Pose PAPER = new Pose(0f, -0.2f, -0.66f, 90f, 0f, 0f);
    private static final Pose LIGHTER = new Pose(0.13f, -0.24f, -0.64f, 20f, 0f, 8f);

    /** Haltung des Gegenstands in Ruhe und am Mund, mit passender Größe. */
    private record Hold(Pose rest, float restScale, Pose mouth, float mouthScale) {}

    private static final Map<SmokeType, Hold> HOLDS = new EnumMap<>(SmokeType.class);

    static {
        HOLDS.put(SmokeType.ZIGARETTE, new Hold(new Pose(0.415f, -0.19f, -0.99f, 35f, 28f, 0f), 0.45f, new Pose(0.05f, -0.185f, -0.44f, -10f, 6f, 0f), 0.3f));
        HOLDS.put(SmokeType.ZIGARRE, new Hold(new Pose(0.41f, -0.185f, -0.99f, 35f, 28f, 0f), 0.48f, new Pose(0.05f, -0.185f, -0.45f, -10f, 6f, 0f), 0.32f));
        HOLDS.put(SmokeType.PFEIFE, new Hold(new Pose(0.39f, -0.20f, -0.81f, -50f, 0f, 0f), 0.5f, new Pose(0.05f, -0.20f, -0.44f, -10f, 0f, 0f), 0.32f));
        HOLDS.put(SmokeType.VAPE, new Hold(new Pose(0.45f, -0.17f, -0.86f, 15f, -10f, 8f), 0.45f, new Pose(0.05f, -0.19f, -0.47f, 0f, 42f, 0f), 0.34f));
        HOLDS.put(SmokeType.JOINT, new Hold(new Pose(0.415f, -0.19f, -0.99f, 35f, 28f, 0f), 0.46f, new Pose(0.05f, -0.185f, -0.44f, -10f, 6f, 0f), 0.31f));
        HOLDS.put(SmokeType.BONG, new Hold(new Pose(0.44f, -0.10f, -0.88f, 20f, -8f, 8f), 0.55f, new Pose(0.05f, -0.24f, -0.50f, 0f, 38f, 0f), 0.42f));
        HOLDS.put(SmokeType.DRACHENPFEIFE, new Hold(new Pose(0.39f, -0.19f, -0.81f, -50f, 0f, 0f), 0.55f, new Pose(0.05f, -0.20f, -0.44f, -10f, 0f, 0f), 0.34f));
        HOLDS.put(SmokeType.SEIFENBLASEN, new Hold(new Pose(0.39f, -0.19f, -0.81f, -50f, 0f, 0f), 0.5f, new Pose(0.05f, -0.20f, -0.44f, -10f, 0f, 0f), 0.32f));
        HOLDS.put(SmokeType.SHISHA, new Hold(new Pose(0.43f, -0.19f, -0.95f, 35f, 28f, 0f), 0.5f, new Pose(0.05f, -0.195f, -0.46f, -10f, 6f, 0f), 0.34f));
        HOLDS.put(SmokeType.PUSTEBLASEN, new Hold(new Pose(0.43f, -0.13f, -0.88f, 20f, -8f, 8f), 0.5f, new Pose(0.05f, -0.17f, -0.50f, 0f, 0f, 0f), 0.36f));
        HOLDS.put(SmokeType.LOLLI, new Hold(new Pose(0.415f, -0.17f, -0.95f, 35f, 40f, 0f), 0.5f, new Pose(0.05f, -0.185f, -0.44f, -10f, 10f, 0f), 0.32f));
        HOLDS.put(SmokeType.KAUGUMMI, new Hold(new Pose(0.43f, -0.16f, -0.88f, 25f, -10f, 8f), 0.45f, new Pose(0f, -0.17f, -0.52f, 0f, 0f, 0f), 0.42f));
        HOLDS.put(SmokeType.KAFFEE, new Hold(new Pose(0.44f, -0.16f, -0.86f, 30f, -4f, 4f), 0.5f, new Pose(0.05f, -0.22f, -0.47f, 0f, 38f, 0f), 0.4f));
        HOLDS.put(SmokeType.ENERGY, new Hold(new Pose(0.44f, -0.15f, -0.86f, 15f, -6f, 6f), 0.5f, new Pose(0.05f, -0.21f, -0.47f, 0f, 48f, 0f), 0.4f));
        HOLDS.put(SmokeType.CHIPS, new Hold(new Pose(0.44f, -0.15f, -0.86f, 15f, -8f, 6f), 0.5f, new Pose(0.05f, -0.18f, -0.46f, 0f, 20f, 0f), 0.34f));
    }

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
        // Kaugummi ist von sich aus rosa, alles andere rot.
        int rgb = color == RauchenConfig.NATURAL && model.startsWith("kaugummi") ? 0xFF8CC4 : RauchenConfig.deviceColor(color);
        ItemStack plain = stack(model);
        return STACKS.computeIfAbsent(model + '#' + rgb, key -> {
            ItemStack stack = plain.copy();
            stack.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb));
            return stack;
        });
    }

    /** Vape, Bong und Feuerzeug gibt es zusätzlich mit Mustern. */
    private static ItemStack patterned(String model, Look look) {
        return device(look.design() == Look.Design.SCHLICHT ? model : model + "_" + look.design().name().toLowerCase(Locale.ROOT), look.color());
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
            case VAPE, BONG -> patterned(type.id() + glow, smoker.look);
            case SHISHA -> device("shisha_schlauch", smoker.look.color());
            case SEIFENBLASEN, KAFFEE, ENERGY -> device(type.id(), smoker.look.color());
            case CHIPS, PUSTEBLASEN, LOLLI -> device(type.id() + (atMouth(state) ? "_mund" : ""), smoker.look.color());
            case KAUGUMMI -> device(atMouth(state) ? "kaugummi_" + Math.min(7, state.dragTicks() / 6) : "kaugummi", smoker.look.color());
        };
    }

    private static boolean atMouth(SmokeState state) {
        return state.anim(Anim.MOUTH, 1f) > 0.55f;
    }

    static ItemStack icon(SmokeType type) {
        return switch (type) {
            case ZIGARETTE, ZIGARRE, JOINT -> stack(type.id() + "_0");
            case PFEIFE -> stack("pfeife_an");
            case DRACHENPFEIFE -> stack("drachenpfeife");
            case VAPE, BONG -> patterned(type.id(), RauchenConfig.look());
            default -> device(type.id(), RauchenConfig.color);
        };
    }

    static ItemStack lighter(Smoker smoker) {
        return patterned(smoker.state.isFlameOn() ? "feuerzeug_an" : "feuerzeug", smoker.look);
    }

    static HumanoidArm smokingArm(AbstractClientPlayer player) {
        return player.getMainArm().getOpposite();
    }

    /** Ob die Nebenhand die Zigarette dauerhaft halten kann. Sonst bleibt sie zwischen den Zügen im Mund. */
    static boolean handFree(AbstractClientPlayer player) {
        return player.getOffhandItem().isEmpty() && !player.getMainHandItem().has(DataComponents.MAP_ID);
    }

    /** So weit wird die normale Hand nach unten geschoben, solange die Rauchhand im Bild ist. Beim Drehen sind es beide. */
    public static float handLowering(boolean offhand, float partialTick) {
        SmokeState state = Smoker.LOCAL.state;
        return offhand || state.isRolling() ? 2f * state.anim(Anim.RAISE, partialTick) : 0f;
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
        float time = player.tickCount + partialTick;
        if (state.isRolling()) {
            rolling(renderer, state, partialTick, time, poseStack, collector, player, light);
            return;
        }
        Hold hold = HOLDS.get(state.type());
        float reach = state.anim(Anim.REACH, partialTick);
        // Die Kaugummiblase braucht keine Hand.
        float handRaise = state.type() == SmokeType.KAUGUMMI && state.phase() == SmokeState.Phase.SMOKING ? raise * (1f - mouth) : raise;
        // Beim Ziehen zittert die Hand leicht, in Ruhe bewegt sie sich langsam mit dem Atem.
        float sway = Mth.sin(time * 0.07f) * 0.006f * (1f - mouth) + (state.isDragging() ? Mth.sin(time * 0.9f) * 0.0012f : 0f);
        float drop = (1f - raise) * -0.75f;
        // Auf dem Weg zum Mund beschreibt die Hand einen kleinen Bogen.
        float arc = Mth.sin(mouth * Mth.PI);

        poseStack.pushPose();
        poseStack.translate(-side * 0.2f * reach, 0.05f * reach, -0.28f * reach);
        // Hand
        if (handRaise > 0.01f && !player.isInvisible()) {
            Pose hand = state.hasLighter() ? HAND_LIGHTER : HAND_REST.lerp(HAND_MOUTH, mouth);
            poseStack.pushPose();
            poseStack.translate(0f, (1f - handRaise) * -0.75f + sway - arc * 0.03f, 0f);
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
        if (state.isThrown()) {
            poseStack.popPose();
            return;
        }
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
        poseStack.popPose();
    }

    /** Joint drehen: beide Hände unten im Bild, dazwischen das Papier in seinem aktuellen Zustand. */
    private static void rolling(ItemInHandRenderer renderer, SmokeState state, float partialTick, float time, PoseStack poseStack, SubmitNodeCollector collector, LocalPlayer player, int light) {
        float raise = state.anim(Anim.RAISE, partialTick);
        float lick = state.anim(Anim.MOUTH, partialTick);
        // Beim Rollen reiben die Finger hin und her.
        float rub = state.rollStep() == 2 ? Mth.sin(time * 0.8f) : 0f;
        poseStack.pushPose();
        poseStack.translate(0f, (1f - raise) * -0.75f + lick * 0.05f, lick * 0.14f);
        for (HumanoidArm arm : HumanoidArm.values()) {
            float side = arm == HumanoidArm.RIGHT ? 1f : -1f;
            if (player.isInvisible()) break;
            poseStack.pushPose();
            poseStack.translate(0f, side * rub * 0.012f, 0f);
            HAND_ROLL.apply(poseStack, side);
            submitArm(poseStack, collector, player, arm, light);
            poseStack.popPose();
        }
        PAPER.apply(poseStack, 1f);
        // Leicht nach vorne kippen, damit man aufs Papier schaut.
        poseStack.mulPose(Axis.ZP.rotationDegrees(48f + rub * 7f));
        poseStack.scale(0.5f, 0.5f, 0.5f);
        renderer.renderItem(player, rollingPaper(state), ItemDisplayContext.NONE, poseStack, collector, light);
        poseStack.popPose();
    }

    static ItemStack radio() {
        return stack("radio");
    }

    static ItemStack ringBox() {
        return device("ringbox", RauchenConfig.NATURAL);
    }

    static ItemStack rainbow() {
        return stack("regenbogen");
    }

    static ItemStack rollingPaper(SmokeState state) {
        return stack("drehen_" + state.rollStep());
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
