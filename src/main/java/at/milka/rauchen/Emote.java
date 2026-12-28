package at.milka.rauchen;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Emotes für die eigene Spielfigur. Andere Spieler sehen sie nicht. */
public enum Emote {
    WINKEN(70), DAB(35), JUBELN(80), FACEPALM(70), TANZEN(0), SITZEN(0), SALUTIEREN(60), CHILLEN(0);

    /** Dauer in Ticks, 0 = läuft bis zur nächsten Bewegung. */
    private final int duration;

    private static Emote current;
    private static int time;
    private static float blend, lastBlend;
    private static CameraType previousCamera;

    Emote(int duration) {
        this.duration = duration;
    }

    public Component title() {
        return Component.translatable("rauchen.emote." + name().toLowerCase(java.util.Locale.ROOT));
    }

    public static Emote current() {
        return blend > 0f || lastBlend > 0f ? current : null;
    }

    static void play(Emote emote) {
        Minecraft mc = Minecraft.getInstance();
        if (previousCamera == null) {
            previousCamera = mc.options.getCameraType();
            // In der Ich-Perspektive sieht man sich selbst nicht, deshalb von vorne zeigen.
            if (previousCamera.isFirstPerson()) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
        current = emote;
        time = 0;
    }

    static void reset() {
        if (previousCamera != null) Minecraft.getInstance().options.setCameraType(previousCamera);
        previousCamera = null;
        current = null;
        blend = lastBlend = 0f;
    }

    static void tick(LocalPlayer player) {
        lastBlend = blend;
        if (current == null) return;
        time++;
        boolean moving = player.input.getMoveVector().lengthSquared() > 0f || !player.onGround() || player.isShiftKeyDown() || player.swinging || player.hurtTime > 0;
        boolean over = moving && time > 3 || current.duration > 0 && time > current.duration || previousCamera == null;
        if (over && previousCamera != null) {
            Minecraft.getInstance().options.setCameraType(previousCamera);
            previousCamera = null;
        }
        blend = Mth.clamp(blend + (over ? -0.2f : 0.17f), 0f, 1f);
        if (over && blend == 0f && lastBlend == 0f) current = null;
    }

    /** Setzt die Körperhaltung, weich eingeblendet über die normale Animation. */
    static void pose(PlayerModel model, float partialTick) {
        float w = Mth.lerp(partialTick, lastBlend, blend);
        if (current == null || w <= 0f) return;
        w = w * w * (3f - 2f * w);
        float t = time + partialTick;
        ModelPart head = model.head, right = model.rightArm, left = model.leftArm, rightLeg = model.rightLeg, leftLeg = model.leftLeg;
        switch (current) {
            case WINKEN -> {
                set(right, w, 0f, 0f, 2.55f + 0.35f * Mth.sin(t * 0.55f));
                head.zRot += w * 0.12f;
            }
            case DAB -> {
                set(right, w, -1.75f, -0.95f, 0f);
                set(left, w, 0f, 0f, -2.05f);
                set(head, w, 0.75f, -0.55f, 0f);
            }
            case JUBELN -> {
                float bounce = Math.abs(Mth.sin(t * 0.32f));
                set(right, w, 0f, 0f, 2.75f + 0.25f * Mth.sin(t * 0.64f));
                set(left, w, 0f, 0f, -2.75f + 0.25f * Mth.sin(t * 0.64f));
                set(rightLeg, w, 0.25f * bounce, 0f, 0.08f);
                set(leftLeg, w, 0.25f * bounce, 0f, -0.08f);
                model.root().y -= w * bounce * 5f;
                head.xRot -= w * 0.25f;
            }
            case FACEPALM -> {
                set(right, w, -2.15f, -0.55f, 0f);
                set(head, w, 0.4f, 0.14f * Mth.sin(t * 0.25f), 0f);
            }
            case TANZEN -> {
                float beat = Mth.sin(t * 0.4f), half = Mth.sin(t * 0.2f);
                set(right, w, -1.3f - 0.9f * beat, -0.3f, 0.35f + 0.25f * half);
                set(left, w, -1.3f + 0.9f * beat, 0.3f, -0.35f + 0.25f * half);
                set(rightLeg, w, -0.45f * Math.max(0f, beat), 0f, 0.1f);
                set(leftLeg, w, -0.45f * Math.max(0f, -beat), 0f, -0.1f);
                model.root().y += w * (1f - Math.abs(beat)) * 0.8f;
                model.root().yRot += w * 0.5f * half;
                head.zRot += w * 0.15f * beat;
            }
            case SITZEN -> {
                sit(model, w);
                set(right, w, -0.55f, 0.1f, 0.05f);
                set(left, w, -0.55f, -0.1f, -0.05f);
            }
            case SALUTIEREN -> set(right, w, -2.55f, -0.12f, 0f);
            case CHILLEN -> {
                sit(model, w);
                model.root().xRot -= w * 0.35f;
                set(right, w, -3.5f, 0f, 0.42f);
                set(left, w, -3.5f, 0f, -0.42f);
                set(leftLeg, w, -1.25f, -0.32f, 0f);
                head.xRot += w * (0.15f + 0.05f * Mth.sin(t * 0.1f));
            }
        }
    }

    private static void sit(PlayerModel model, float w) {
        model.root().y += w * 10f;
        set(model.rightLeg, w, -1.45f, 0.22f, 0f);
        set(model.leftLeg, w, -1.45f, -0.22f, 0f);
    }

    private static void set(ModelPart part, float w, float x, float y, float z) {
        part.xRot = Mth.lerp(w, part.xRot, x);
        part.yRot = Mth.lerp(w, part.yRot, y);
        part.zRot = Mth.lerp(w, part.zRot, z);
    }
}
