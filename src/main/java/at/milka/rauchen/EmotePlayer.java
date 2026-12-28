package at.milka.rauchen;

import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.util.Mth;

/** Spielt ein Emote auf einer Spielfigur ab und blendet es weich ein und aus. */
public final class EmotePlayer {
    private Emote current;
    private int time;
    private float blend, lastBlend;
    private boolean stopping;

    void play(Emote emote) {
        current = emote;
        time = 0;
        stopping = false;
    }

    void stop() {
        stopping = true;
    }

    void reset() {
        current = null;
        blend = lastBlend = 0f;
    }

    void tick() {
        lastBlend = blend;
        if (current == null) return;
        time++;
        if (current.duration > 0 && time > current.duration) stopping = true;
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
        if (current != null && w > 0f) current.pose(model, w * w * (3f - 2f * w), time + partialTick);
    }
}
