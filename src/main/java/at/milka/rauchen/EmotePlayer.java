package at.milka.rauchen;

import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.util.Mth;

/** Spielt ein Emote auf einer Spielfigur ab und blendet es weich ein und aus. */
public final class EmotePlayer {
    /** Eine Modelleinheit in Blöcken. Spieler werden etwas verkleinert gezeichnet. */
    private static final float UNIT = 0.9375f / 16f;

    private Emote current;
    private int time;
    private float blend, lastBlend;
    private boolean stopping;

    // Nur bei Emotes zu zweit: Ticks, seit der andere mitmacht, und wo er steht.
    private int pairTime = -1;
    private float turn, distance;

    void play(Emote emote) {
        current = emote;
        time = 0;
        pairTime = -1;
        stopping = false;
    }

    void stop() {
        stopping = true;
    }

    void reset() {
        current = null;
        blend = lastBlend = 0f;
    }

    /** Der andere macht mit. @param turn Grad, die man sich zu ihm drehen muss */
    void join(float turn, float distance) {
        this.turn = turn * Mth.DEG_TO_RAD;
        this.distance = distance;
        pairTime = 0;
    }

    boolean isPaired() {
        return pairTime >= 0;
    }

    float turnDegrees() {
        return turn * Mth.RAD_TO_DEG;
    }

    float distance() {
        return distance;
    }

    int pairTime() {
        return pairTime;
    }

    /** Beim Antrag, bis die Antwort da ist. */
    boolean holdsRing() {
        return current == Emote.ANTRAG && time > 3 && time < Together.WAIT + 8 && pairTime < 8;
    }

    void tick() {
        lastBlend = blend;
        if (current == null) return;
        time++;
        if (isPaired()) {
            if (++pairTime > current.pairDuration) stopping = true;
        } else if (current.duration > 0 && time > current.duration) {
            stopping = true;
        }
        blend = Mth.clamp(blend + (stopping ? -0.2f : 0.17f), 0f, 1f);
        if (stopping && lastBlend == 0f) current = null;
    }

    public Emote current() {
        return current;
    }

    int time() {
        return time;
    }

    /** Läuft noch, ohne das Ausblenden. */
    boolean isPlaying() {
        return current != null && !stopping;
    }

    boolean isActive() {
        return current != null;
    }

    void pose(PlayerModel model, float partialTick) {
        float w = Mth.lerp(partialTick, lastBlend, blend);
        if (current == null || w <= 0f) return;
        w = w * w * (3f - 2f * w);
        float pair = isPaired() ? pairTime + partialTick : -1f;
        EmotePoses.apply(current, model, w, time + partialTick, pair);
        if (isPaired()) approach(model, w, pair);
    }

    /** Dreht sich zum anderen und geht das letzte Stück auf ihn zu, nur im Bild. */
    private void approach(PlayerModel model, float w, float pair) {
        boolean proposal = current == Emote.ANTRAG || current == Emote.JA;
        float ideal = current == Emote.HIGH_FIVE ? 0.85f : 0.5f;
        float close = w * Mth.clamp((pair - (proposal ? Together.STAND_UP - 2f : 0f)) / 8f, 0f, 1f);
        float step = Mth.clamp((distance - ideal) / 2f, -0.4f, 1.4f) / UNIT * close;
        float angle = turn * w * Math.min(1f, pair / 5f);
        model.root().yRot += angle;
        model.root().x -= Mth.sin(angle) * step;
        model.root().z -= Mth.cos(angle) * step;
        model.head.yRot *= 1f - w;
    }
}
