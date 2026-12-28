package at.milka.rauchen;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Emotes zu zweit. Einer fängt an und wartet, der andere macht mit. Übertragen werden nur die beiden Emotes,
 * wer zusammengehört, findet jeder Client selbst heraus: wer sich nahe ist und ansieht.
 */
final class Together {
    /** So lange wartet man. Ohne Mod auf dem Server braucht allein der Hin- und Rückweg etwa acht Sekunden. */
    static final int WAIT = 360;
    /** Tick, in dem sich die Hände beim High Five treffen. */
    static final int CLAP_AT = 9;
    /** So lange dauert das Aufstehen nach dem Ja. */
    static final int STAND_UP = 14;
    private static final double REACH = 3.2;

    private record Partner(AbstractClientPlayer player, Smoker smoker) {
        EmotePlayer emote() {
            return smoker.emote;
        }

        boolean isWaiting() {
            Emote current = emote().current();
            return emote().isPlaying() && !emote().isPaired() && current.isForTwo() && !(current == Emote.ANTRAG && emote().time() >= WAIT);
        }
    }

    private static UUID asker;
    private static int promptIn;

    private Together() {}

    static void reset() {
        asker = null;
    }

    private static double distance(AbstractClientPlayer a, AbstractClientPlayer b) {
        return a.position().distanceTo(b.position());
    }

    private static boolean faces(AbstractClientPlayer from, AbstractClientPlayer to) {
        Vec3 way = to.position().subtract(from.position()).multiply(1, 0, 1).normalize();
        return way.dot(Vec3.directionFromRotation(0f, from.getYRot())) > 0.6;
    }

    static void tick(Minecraft mc, LocalPlayer self) {
        List<Partner> waiting = new ArrayList<>();
        for (AbstractClientPlayer player : mc.level.players()) {
            Smoker smoker = Smoker.of(player.getId());
            if (smoker == null) continue;
            Partner partner = new Partner(player, smoker);
            if (partner.isWaiting() && player.isAlive()) waiting.add(partner);
        }
        for (Partner a : waiting) {
            for (Partner b : waiting) {
                if (a == b || a.emote().current().answer() != b.emote().current() || a.emote().isPaired() || b.emote().isPaired()) continue;
                if (distance(a.player, b.player) > REACH || !faces(a.player, b.player) && !faces(b.player, a.player)) continue;
                join(a, b);
                join(b, a);
                if (a.player == self || b.player == self) joined(a, b, self);
            }
        }
        ask(waiting, self);
        EmotePlayer own = Smoker.LOCAL.emote;
        if (own.isPlaying() && own.current() == Emote.ANTRAG && !own.isPaired() && own.time() == WAIT) message("rauchen.zu_zweit.stehen_gelassen");
    }

    private static void join(Partner who, Partner with) {
        Vec3 way = with.player.position().subtract(who.player.position());
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        who.emote().join(Mth.wrapDegrees(yaw - who.player.yBodyRot), (float) way.horizontalDistance());
    }

    private static void joined(Partner a, Partner b, LocalPlayer self) {
        asker = null;
        if (a.emote().current() != Emote.ANTRAG) message(null);
        else if (a.player == self) message("rauchen.zu_zweit.ja", b.player.getName());
        else message("rauchen.zu_zweit.ja_gesagt");
    }

    /** Zeigt an, dass jemand vor einem steht und wartet. */
    private static void ask(List<Partner> waiting, LocalPlayer self) {
        UUID before = asker;
        asker = null;
        if (Smoker.LOCAL.emote.isPlaying() && Smoker.LOCAL.emote.current().isForTwo()) return;
        for (Partner other : waiting) {
            Emote emote = other.emote().current();
            if (other.player == self || emote.answer() == null || distance(other.player, self) > REACH || !faces(other.player, self)) continue;
            asker = other.player.getUUID();
            if (!asker.equals(before) || --promptIn <= 0) {
                promptIn = 40;
                message("rauchen.zu_zweit." + emote.name().toLowerCase(java.util.Locale.ROOT), other.player.getName(), RauchenClient.shareKey.getTranslatedKeyMessage());
            }
            return;
        }
        if (before != null) message(null);
    }

    /** Teilen-Taste: macht mit, wenn jemand wartet. */
    static boolean accept() {
        Smoker other = asker == null ? null : Smoker.OTHERS.get(asker);
        if (other == null || !other.emote.isPlaying() || other.emote.current().answer() == null) return false;
        RauchenClient.playEmote(other.emote.current().answer());
        return true;
    }

    private static void message(String text, Object... values) {
        Minecraft.getInstance().gui.hud.setOverlayMessage(text == null ? Component.empty() : Component.translatable(text, values), false);
    }
}
