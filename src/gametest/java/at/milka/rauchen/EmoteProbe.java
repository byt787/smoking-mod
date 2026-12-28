package at.milka.rauchen;

/** Zugang zu den Emotes für die Tests. */
public final class EmoteProbe {
    private EmoteProbe() {}

    public static void play(Emote emote) {
        RauchenClient.playEmote(emote);
    }

    public static String state(int entityId) {
        Smoker smoker = Smoker.of(entityId);
        if (smoker == null || !smoker.emote.isPlaying()) return "-";
        return smoker.emote.current() + (smoker.emote.isPaired() ? "+" + smoker.emote.pairTime() : "@" + smoker.emote.time());
    }
}
