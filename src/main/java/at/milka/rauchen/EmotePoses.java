package at.milka.rauchen;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.util.Mth;

/**
 * Die Körperhaltung zu jedem Emote. Sie kommt über die normale Animation, w blendet sie von 0 bis 1 ein.
 * Im Modell zeigt y nach unten: Hals bei 0, Hüfte bei 12, Boden bei 24. Vorne ist -z, ein Block sind etwa 17 Einheiten.
 */
final class EmotePoses {
    private static final float NECK_TO_HIP = 12f, NECK_TO_GROUND = 24f;

    private EmotePoses() {}

    /** @param t Ticks seit dem Start, @param pair Ticks, seit der andere mitmacht, oder negativ */
    static void apply(Emote emote, PlayerModel model, float w, float t, float pair) {
        ModelPart root = model.root(), head = model.head, right = model.rightArm, left = model.leftArm, rightLeg = model.rightLeg, leftLeg = model.leftLeg;
        switch (emote) {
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
                root.y -= w * bounce * 5f;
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
                root.y += w * (1f - Math.abs(beat)) * 0.8f;
                root.yRot += w * 0.5f * half;
                head.zRot += w * 0.15f * beat;
            }
            case SITZEN -> {
                sit(model, w);
                set(right, w, -0.55f, 0.1f, 0.05f);
                set(left, w, -0.55f, -0.1f, -0.05f);
            }
            case PINKELN -> {
                // Zum Schluss einmal abschütteln.
                float shake = t > 150f ? 0.09f * Mth.sin(t * 2.4f) : 0f;
                set(right, w, -0.72f + shake, -0.62f, 0f);
                set(left, w, -0.72f + shake, 0.62f, 0f);
                set(rightLeg, w, 0f, 0.15f, 0.1f);
                set(leftLeg, w, 0f, -0.15f, -0.1f);
            }
            case SALUTIEREN -> set(right, w, -2.55f, -0.12f, 0f);
            case CHILLEN -> {
                sit(model, w);
                root.xRot -= w * 0.35f;
                set(right, w, -3.5f, 0f, 0.42f);
                set(left, w, -3.5f, 0f, -0.42f);
                set(leftLeg, w, -1.25f, -0.32f, 0f);
                head.xRot += w * (0.15f + 0.05f * Mth.sin(t * 0.1f));
            }

            // Tänze
            case FLOSS -> {
                float swing = Mth.sin(t * 0.55f), front = Mth.cos(t * 0.275f) > 0f ? 1f : -1f;
                set(right, w, -0.4f * front, 0f, 0.1f + 0.95f * swing);
                set(left, w, 0.4f * front, 0f, -0.1f + 0.95f * swing);
                // Die Hüfte schwingt gegen die Arme, die Füße bleiben stehen.
                model.body.zRot += w * 0.18f * swing;
                for (ModelPart leg : new ModelPart[] {rightLeg, leftLeg}) {
                    leg.x -= w * 2.15f * swing;
                    set(leg, w, 0f, 0f, -0.18f * swing);
                }
            }
            case ROBOTER -> {
                int step = (int) (t / 9f);
                float[] from = ROBOT[(step + ROBOT.length - 1) % ROBOT.length], to = ROBOT[step % ROBOT.length];
                float move = Math.min(1f, t % 9f / 3f);
                float[] p = new float[to.length];
                for (int i = 0; i < p.length; i++) p[i] = Mth.lerp(move, from[i], to[i]);
                set(right, w, p[0], p[1], p[2]);
                set(left, w, p[3], p[4], p[5]);
                set(head, w, 0f, p[6], 0f);
                root.yRot += w * p[7];
                set(rightLeg, w, 0f, 0f, 0.05f);
                set(leftLeg, w, 0f, 0f, -0.05f);
            }
            case DISCO -> {
                float up = smooth(0.5f + 0.75f * Mth.sin(t * 0.3f)), hip = Mth.sin(t * 0.6f);
                set(right, w, Mth.lerp(up, -0.75f, -0.25f), Mth.lerp(up, -0.9f, 0f), Mth.lerp(up, 0f, 2.55f));
                set(left, w, 0.35f, 0f, -0.75f);
                set(head, w, Mth.lerp(up, 0.25f, -0.3f), Mth.lerp(up, -0.4f, 0.45f), 0f);
                set(rightLeg, w, 0f, 0.2f, 0.16f);
                set(leftLeg, w, -0.12f * Math.max(0f, hip), -0.2f, -0.16f);
                root.yRot += w * 0.2f * hip;
                root.y += w * 0.3f;
            }
            case KASATSCHOK -> {
                float kick = Mth.clamp(1.7f * Mth.sin(t * 0.45f), -1f, 1f);
                set(right, w, -1.05f, -0.95f, 0f);
                set(left, w, -1.15f, 0.95f, 0f);
                left.y += w;
                // Ein Bein tritt nach vorne, auf dem anderen hockt man.
                set(rightLeg, w, Mth.lerp(Math.max(0f, kick), 1.15f, -1.4f), 0f, 0.05f);
                set(leftLeg, w, Mth.lerp(Math.max(0f, -kick), 1.15f, -1.4f), 0f, -0.05f);
                root.y += w * (7f - 2f * (1f - Math.abs(kick)));
                head.xRot -= w * 0.1f;
            }
            case HUHN -> {
                float flap = Mth.sin(t * 0.9f), peck = Math.max(0f, Mth.sin(t * 0.45f));
                bend(model, w, 0.4f, 0.25f * flap, -0.25f * flap);
                set(right, w, 0.35f, 0f, 1f + 0.45f * flap);
                set(left, w, 0.35f, 0f, -1f - 0.45f * flap);
                set(head, w, -0.35f + 0.6f * peck, 0f, 0f);
                head.z -= w * 2f * peck;
            }
            case HEADBANGEN -> {
                float bang = Mth.sin(t * 0.75f);
                bend(model, w, 0.2f + 0.2f * bang, 0f, 0f);
                set(head, w, 0.25f + 0.7f * bang, 0f, 0f);
                set(right, w, -2.8f - 0.2f * bang, 0f, 0.15f);
                set(left, w, -0.35f + 0.2f * bang, 0f, -0.2f);
                rightLeg.zRot += w * 0.14f;
                leftLeg.zRot -= w * 0.14f;
            }
            case WURM -> {
                float wave = t * 0.32f, pitch = 0.2f * Mth.sin(wave);
                tilt(model, w, 1.52f + pitch, NECK_TO_HIP);
                root.y += w * (9.2f - 2f * (1f + Mth.sin(wave + 0.9f)));
                set(head, w, -0.75f - 0.35f * Mth.sin(wave), 0f, 0f);
                set(right, w, -1.5f - 0.5f * Mth.sin(wave), 0.9f, 0f);
                set(left, w, -1.5f - 0.5f * Mth.sin(wave), -0.9f, 0f);
                float legs = 0.25f + 0.35f * Mth.sin(wave - 1.6f);
                set(rightLeg, w, legs, 0f, 0f);
                set(leftLeg, w, legs, 0f, 0f);
            }
            case LUFTGITARRE -> {
                float strum = Mth.sin(t * 1.3f), beat = Mth.sin(t * 0.65f);
                bend(model, w, -0.18f + 0.06f * beat, 0f, 0f);
                set(right, w, -0.75f + 0.25f * strum, -0.65f, 0f);
                set(left, w, -1.25f, -0.4f + 0.12f * Mth.sin(t * 0.3f), 0f);
                set(head, w, 0.3f + 0.3f * beat, -0.2f, 0f);
                rightLeg.zRot += w * 0.18f;
                leftLeg.zRot -= w * 0.18f;
                root.y -= w * 0.6f * Math.abs(beat);
            }

            // Gefühle
            case LACHEN -> {
                // Kugelt sich auf dem Rücken und strampelt.
                float kick = Mth.sin(t * 0.85f);
                lieOnBack(model, w);
                root.y -= w * 0.4f * Math.abs(Mth.sin(t * 1.7f));
                set(rightLeg, w, -0.75f - 0.45f * kick, 0f, 0.08f);
                set(leftLeg, w, -0.75f + 0.45f * kick, 0f, -0.08f);
                set(right, w, -0.6f + 0.08f * kick, -0.65f, 0f);
                set(left, w, -0.6f - 0.08f * kick, 0.65f, 0f);
                set(head, w, -0.1f, 0f, 0.3f * Mth.sin(t * 0.6f));
            }
            case WEINEN -> {
                float sob = Math.abs(Mth.sin(t * 0.35f));
                bend(model, w, 0.28f + 0.06f * sob, 0f, 0f);
                set(head, w, 0.45f + 0.12f * sob, 0f, 0f);
                set(right, w, -2.05f, -0.5f, 0f);
                set(left, w, -2.05f, 0.5f, 0f);
            }
            case WUETEND -> {
                float stamp = Mth.sin(t * 0.8f);
                set(right, w, 0.25f, 0f, 0.4f + 0.06f * Mth.sin(t * 2.6f));
                set(left, w, 0.25f, 0f, -0.4f + 0.06f * Mth.sin(t * 2.6f));
                set(rightLeg, w, -0.85f * Math.max(0f, stamp), 0f, 0.05f);
                set(leftLeg, w, -0.85f * Math.max(0f, -stamp), 0f, -0.05f);
                set(head, w, 0.15f, 0.35f * Mth.sin(t * 0.8f), 0f);
            }
            case ZITTERN -> {
                float shiver = Mth.sin(t * 3.1f);
                bend(model, w, 0.15f, 0f, 0f);
                set(right, w, -1.05f, -1f, 0f);
                set(left, w, -1.2f, 1f, 0f);
                root.x += w * 0.3f * shiver;
                set(head, w, 0.2f, 0.08f * shiver, 0f);
                rightLeg.zRot -= w * 0.08f;
                leftLeg.zRot += w * 0.08f;
            }
            case DENKEN -> {
                set(right, w, -2f, -0.42f, 0f);
                set(left, w, -0.95f, 0.95f, 0f);
                set(head, w, 0.05f + 0.12f * Mth.sin(t * 0.09f), 0.3f * Mth.sin(t * 0.06f), 0.12f);
            }
            case ACHSELZUCKEN -> {
                float up = smooth(Math.min(t / 8f, (45f - t) / 10f));
                set(right, w, -0.8f, 0.8f, 0.1f);
                set(left, w, -0.8f, -0.8f, -0.1f);
                right.y -= w * 1.4f * up;
                left.y -= w * 1.4f * up;
                set(head, w, 0f, 0f, 0.28f * up);
            }
            case KLATSCHEN -> {
                float open = Math.abs(Mth.sin(t * CLAP));
                set(right, w, -1.3f, -0.55f + 0.45f * open, 0f);
                set(left, w, -1.3f, 0.55f - 0.45f * open, 0f);
                head.xRot -= w * 0.06f * open;
            }
            case SCHLAFEN -> {
                lieOnBack(model, w);
                set(right, w, -3.05f, 0f, 0.35f);
                set(left, w, -0.3f - 0.05f * Mth.sin(t * 0.09f), 0.45f, 0f);
                set(rightLeg, w, 0f, 0f, 0.08f);
                set(leftLeg, w, 0f, 0f, -0.06f);
                set(head, w, 0.2f, 0f, 0.2f);
            }

            // Gesten
            case ZEIGEN -> {
                set(right, w, -1.57f + head.xRot, head.yRot, 0f);
                right.z -= w * 0.8f * Math.max(0f, Mth.sin(t * 0.5f));
            }
            case VERBEUGEN -> {
                float down = smooth(Math.min(t / 18f, (54f - t) / 16f));
                bend(model, w, 1.05f * down, 0f, 0f);
                set(right, w, -0.85f, -0.9f, 0f);
                set(left, w, 0.5f * down, 0f, -0.9f * down);
                set(head, w, 0.25f * down, 0f, 0f);
            }
            case ANGEBEN -> {
                // Zwei Posen im Wechsel: Arme hoch und nach vorne angespannt.
                float front = smooth(0.5f + 1.6f * Mth.sin(t * 0.1f - 0.9f)), pump = Mth.sin(t * 0.5f);
                set(right, w, -0.85f * front, -0.8f * front, Mth.lerp(front, 2.15f + 0.1f * pump, 0.35f));
                set(left, w, -0.85f * front, 0.8f * front, Mth.lerp(front, -2.15f - 0.1f * pump, -0.35f));
                bend(model, w, Mth.lerp(front, -0.12f, 0.28f), 0f, 0f);
                set(head, w, Mth.lerp(front, -0.1f, 0.05f), Mth.lerp(front, 0.6f, 0f), 0f);
                rightLeg.zRot += w * 0.16f;
                leftLeg.zRot -= w * 0.16f;
                root.yRot += w * 0.3f * Mth.sin(t * 0.05f);
            }
            case LUFTKUSS -> {
                float out = smooth((t - KISS) / 6f);
                set(right, w, Mth.lerp(out, -2.1f, -1.45f), Mth.lerp(out, -0.5f, 0.15f), 0f);
                set(left, w, 0.2f, 0f, -0.15f);
                set(head, w, Mth.lerp(out, 0.12f, -0.12f), 0f, Mth.lerp(out, 0f, 0.15f));
                set(rightLeg, w, 0.45f * out, 0f, 0f);
            }
            case HERZ -> {
                float beat = Math.max(0f, Mth.sin(t * 0.5f));
                set(right, w, -2.5f, 0f, 0.5f + 0.05f * beat);
                set(left, w, -2.5f, 0f, -0.5f - 0.05f * beat);
                set(head, w, 0.05f, 0f, 0.12f * Mth.sin(t * 0.15f));
            }
            case ZOMBIE -> {
                float walk = Mth.sin(t * 0.22f);
                set(right, w, -1.5f + 0.1f * walk, -0.05f, 0f);
                set(left, w, -1.45f - 0.12f * walk, 0.05f, 0f);
                set(rightLeg, w, 0.4f * walk, 0f, 0f);
                set(leftLeg, w, -0.4f * walk, 0f, 0f);
                set(head, w, 0.1f, 0f, 0.35f + 0.08f * walk);
                lean(model, w, 0.09f * walk);
            }
            case MEDITIEREN -> {
                root.y += w * (5f + 1.3f * Mth.sin(t * 0.09f));
                set(rightLeg, w, -1.45f, -0.5f, 0f);
                set(leftLeg, w, -1.3f, 0.5f, 0f);
                set(right, w, -0.75f, 0.35f, 0f);
                set(left, w, -0.75f, -0.35f, 0f);
                set(head, w, 0.1f, 0f, 0f);
            }
            case BOXEN -> {
                float punch = Mth.sin(t * 0.5f), one = smooth(punch * 1.4f), two = smooth(-punch * 1.4f);
                root.yRot += w * (0.25f + 0.35f * (two - one));
                jab(right, w, one, -1f);
                jab(left, w, two, 1f);
                set(head, w, 0.1f, -0.25f - 0.35f * (two - one), 0f);
                set(rightLeg, w, 0.3f, 0f, 0.1f);
                set(leftLeg, w, -0.3f, 0f, -0.1f);
                root.y -= w * 0.7f * Math.abs(Mth.sin(t * 0.5f));
            }

            // Sport
            case LIEGESTUETZE -> {
                float down = 0.5f - 0.5f * Mth.cos(t * 0.22f), angle = Mth.lerp(down, 1.12f, 1.42f);
                tilt(model, w, angle, NECK_TO_GROUND);
                root.z += w * NECK_TO_HIP;
                // Die Arme bleiben senkrecht. Beim Runtergehen spreizen sie sich, weil sie keine Ellbogen haben.
                set(right, w, -angle, 1.15f * down, 0f);
                set(left, w, -angle, -1.15f * down, 0f);
                set(head, w, -0.6f, 0f, 0f);
                set(rightLeg, w, 0f, 0f, 0.04f);
                set(leftLeg, w, 0f, 0f, -0.04f);
            }
            case HAMPELMANN -> {
                float open = 0.5f - 0.5f * Mth.cos(t * 0.5f);
                set(right, w, 0f, 0f, 0.15f + 2.75f * open);
                set(left, w, 0f, 0f, -0.15f - 2.75f * open);
                set(rightLeg, w, 0f, 0f, 0.45f * open);
                set(leftLeg, w, 0f, 0f, -0.45f * open);
                root.y += w * (1.2f * open - 2.5f * Math.abs(Mth.sin(t * 0.5f)));
            }
            case SALTO -> {
                float air = Mth.clamp((t - 8f) / 18f, 0f, 1f), crouch = smooth(Math.min(t / 5f, (9f - t) / 3f)) + smooth(Math.min((t - 25f) / 2f, (34f - t) / 6f));
                float tuck = Mth.sin(air * Mth.PI);
                // Eine volle Drehung endet genau wie sie anfängt, deshalb ohne Blende.
                tilt(model, 1f, -Mth.TWO_PI * smooth(air), NECK_TO_HIP);
                root.y -= 22f * tuck;
                set(right, w, Mth.lerp(tuck, 0.7f * crouch, -1.3f), 0f, 0.1f);
                set(left, w, Mth.lerp(tuck, 0.7f * crouch, -1.3f), 0f, -0.1f);
                set(rightLeg, w, -1.5f * tuck, 0f, 0f);
                set(leftLeg, w, -1.5f * tuck, 0f, 0f);
                bend(model, w, 0.35f * crouch, 0f, 0f);
            }
            case HANDSTAND -> {
                float balance = Mth.sin(t * 0.17f);
                tilt(model, w, Mth.PI + 0.05f * balance, NECK_TO_HIP);
                root.y -= w * 8f;
                set(right, w, -3.1f, 0f, 0.12f);
                set(left, w, -3.1f, 0f, -0.12f);
                set(head, w, -0.35f, 0f, 0f);
                set(rightLeg, w, 0.35f * balance, 0f, 0.06f);
                set(leftLeg, w, -0.35f * balance, 0f, -0.06f);
            }

            // Zu zweit
            case HIGH_FIVE -> {
                if (pair < 0f) {
                    set(right, w, -2.75f + 0.08f * Mth.sin(t * 0.3f), 0f, 0.05f);
                    head.zRot += w * 0.1f;
                    return;
                }
                float hit = smooth((pair - 5f) / (Together.CLAP_AT - 5f)), after = smooth((pair - 15f) / 8f);
                set(right, w, Mth.lerp(after, Mth.lerp(hit, -3.2f, -2.15f), -0.3f), Mth.lerp(after, -0.6f * hit, 0f), 0f);
                set(rightLeg, w, 0.3f * hit * (1f - after), 0f, 0f);
                set(leftLeg, w, -0.3f * hit * (1f - after), 0f, 0f);
            }
            case UMARMEN -> {
                if (pair < 0f) openArms(model, w, t);
                else hug(model, w, pair, t);
            }
            case ANTRAG -> {
                // Aufstehen, sobald das Ja kommt. Ohne Antwort lässt man den Kopf hängen.
                float kneel = w * (pair < 0f ? 1f : 1f - smooth(pair / 12f)), sad = pair < 0f ? smooth((t - Together.WAIT) / 10f) : 0f;
                root.y += kneel * 6f;
                set(leftLeg, kneel, -1.05f, 0f, 0f);
                set(rightLeg, kneel, 1.05f, 0f, 0f);
                set(right, kneel, Mth.lerp(sad, -1.35f, -0.25f), Mth.lerp(sad, -0.3f, 0f), 0f);
                set(left, kneel, Mth.lerp(sad, -0.95f, -0.2f), Mth.lerp(sad, 0.85f, 0f), 0f);
                set(head, kneel, Mth.lerp(sad, -0.3f, 0.7f), 0f, Mth.lerp(sad, 0f, 0.1f * Mth.sin(t * 0.3f)));
                if (pair > 0f) hug(model, w * smooth((pair - 10f) / 8f), pair - Together.STAND_UP, t);
            }
            case JA -> {
                // Hände vors Gesicht und hüpfen vor Freude.
                float joy = pair < 0f ? w : w * (1f - smooth((pair - 12f) / 6f)), hop = Math.abs(Mth.sin(t * 0.45f));
                set(right, joy, -2.1f, -0.4f, 0f);
                set(left, joy, -2.1f, 0.4f, 0f);
                set(head, joy, 0.1f + 0.2f * Mth.sin(t * 0.45f), 0f, 0f);
                root.y -= joy * 2.5f * hop;
                if (pair > 0f) hug(model, w * smooth((pair - 12f) / 8f), pair - Together.STAND_UP, t);
            }
        }
    }

    /** Klatschgeschwindigkeit, der Ton dazu kommt aus {@link EmoteEffects}. */
    static final float CLAP = 0.4f;
    /** Tick, in dem der Luftkuss losfliegt. */
    static final int KISS = 14;

    /** Rechter Arm, linker Arm, Kopf und Drehung für jeden Schritt des Roboters. */
    private static final float[][] ROBOT = {
        {-1.57f, 0f, 0f, 0f, 0f, -0.1f, 0.5f, 0f},
        {-1.57f, 0f, 0f, -1.57f, 0f, 0f, 0f, 0.35f},
        {-3.1f, 0f, 0f, -1.57f, 0f, 0f, -0.5f, 0.35f},
        {0f, 0f, 1.57f, 0f, 0f, -1.57f, 0f, 0f},
        {0f, 0f, 0.1f, -3.1f, 0f, 0f, 0.5f, -0.35f},
        {-1.57f, -0.75f, 0f, -1.57f, 0.75f, 0f, 0f, -0.35f},
    };

    private static void openArms(PlayerModel model, float w, float t) {
        float wave = 0.08f * Mth.sin(t * 0.25f);
        set(model.rightArm, w, -1.35f, 0.75f + wave, 0f);
        set(model.leftArm, w, -1.35f, -0.75f - wave, 0f);
        model.head.zRot += w * 0.12f;
    }

    private static void hug(PlayerModel model, float w, float pair, float t) {
        float close = smooth(pair / 12f), side = 0.05f * Mth.sin(t * 0.16f) * close;
        set(model.rightArm, w, -1.35f, Mth.lerp(close, 0.75f, -0.45f), 0f);
        set(model.leftArm, w, -1.2f, Mth.lerp(close, -0.75f, 0.45f), 0f);
        // Beide neigen den Kopf zu ihrer rechten Seite, so kommen sie aneinander vorbei.
        set(model.head, w, 0.15f * close, 0f, 0.3f * close);
        lean(model, w, side);
    }

    private static void jab(ModelPart arm, float w, float punch, float inward) {
        set(arm, w, Mth.lerp(punch, -1.95f, -1.6f), inward * Mth.lerp(punch, 0.45f, 0.3f), 0f);
        arm.z += w * Mth.lerp(punch, 1.5f, -3.5f);
    }

    private static void sit(PlayerModel model, float w) {
        model.root().y += w * 10f;
        set(model.rightLeg, w, -1.45f, 0.22f, 0f);
        set(model.leftLeg, w, -1.45f, -0.22f, 0f);
    }

    private static void lieOnBack(PlayerModel model, float w) {
        tilt(model, w, -Mth.HALF_PI, NECK_TO_HIP);
        model.root().y += w * 10f;
    }

    /** Kippt die ganze Figur nach vorne, um einen Punkt so weit unter dem Hals. */
    private static void tilt(PlayerModel model, float w, float angle, float pivot) {
        ModelPart root = model.root();
        angle *= w;
        root.xRot += angle;
        root.y += pivot * (1f - Mth.cos(angle));
        root.z -= pivot * Mth.sin(angle);
    }

    /** Beugt nur den Oberkörper. Die Beine bleiben stehen und haben zusätzlich ihren eigenen Winkel. */
    private static void bend(PlayerModel model, float w, float angle, float rightLeg, float leftLeg) {
        tilt(model, w, angle, NECK_TO_HIP);
        model.rightLeg.xRot = Mth.lerp(w, model.rightLeg.xRot, rightLeg) - w * angle;
        model.leftLeg.xRot = Mth.lerp(w, model.leftLeg.xRot, leftLeg) - w * angle;
    }

    /** Neigt die ganze Figur zur Seite, die Füße bleiben stehen. */
    private static void lean(PlayerModel model, float w, float angle) {
        ModelPart root = model.root();
        root.zRot += w * angle;
        root.x += w * NECK_TO_GROUND * Mth.sin(angle);
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0f, 1f);
        return x * x * (3f - 2f * x);
    }

    private static void set(ModelPart part, float w, float x, float y, float z) {
        part.xRot = Mth.lerp(w, part.xRot, x);
        part.yRot = Mth.lerp(w, part.yRot, y);
        part.zRot = Mth.lerp(w, part.zRot, z);
    }
}
