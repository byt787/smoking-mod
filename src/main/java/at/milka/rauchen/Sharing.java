package at.milka.rauchen;

import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/**
 * Weitergeben, Feuer geben und zusammen Shisha rauchen. Ein Angebot nennt keinen Empfänger, gemeint ist der,
 * den man dabei ansieht. So reicht dafür auch die schmale Übertragung ohne Mod auf dem Server.
 */
final class Sharing {
    private static final double REACH = 5, HOOKAH = 4;

    private static UUID offerFrom;
    private static boolean offersFire;
    private static int offerLeft;
    private static boolean wasOffering, nearHookah;

    private Sharing() {}

    static void reset() {
        offerFrom = null;
        offerLeft = 0;
        wasOffering = nearHookah = false;
    }

    private static boolean looksAt(AbstractClientPlayer from, AbstractClientPlayer to, double tolerance) {
        Vec3 way = to.getEyePosition().add(0, -0.4, 0).subtract(from.getEyePosition());
        return way.length() < REACH && way.normalize().dot(from.getViewVector(1f)) > tolerance;
    }

    private static AbstractClientPlayer target(Minecraft mc, LocalPlayer player) {
        for (AbstractClientPlayer other : mc.level.players()) {
            if (other != player && other.isAlive() && looksAt(player, other, 0.88)) return other;
        }
        return null;
    }

    /** Eine Shisha in der Nähe, die jemand anderem gehört. */
    static Smoker hookahNear(Smoker self, Vec3 pos) {
        if (self != Smoker.LOCAL && offersHookah(Smoker.LOCAL, pos)) return Smoker.LOCAL;
        for (Smoker other : Smoker.OTHERS.values()) {
            if (other != self && offersHookah(other, pos)) return other;
        }
        return null;
    }

    private static boolean offersHookah(Smoker owner, Vec3 pos) {
        return owner.hookah != null && owner.hookahHost == null && owner.hookah.distanceTo(pos) < HOOKAH;
    }

    static void press(Minecraft mc, LocalPlayer player) {
        if (Together.accept()) return;
        SmokeState state = Smoker.LOCAL.state;
        int ticks = ClientPlayNetworking.canSend(SmokeSignal.TYPE) ? SmokeState.OFFER_TICKS : SmokeState.SLOW_OFFER_TICKS;
        if (offerFrom != null) {
            accept(mc, player);
        } else if (state.isOffering()) {
            state.offer(ticks);
        } else if (!state.isActive() && hookahNear(Smoker.LOCAL, player.position()) != null) {
            state.resume(SmokeType.SHISHA, 0);
        } else if (state.phase() == SmokeState.Phase.SMOKING && !state.type().canBeShared()) {
            message("rauchen.teilen.geht_nicht", state.type().title());
        } else {
            AbstractClientPlayer target = target(mc, player);
            if (target == null) {
                message("rauchen.teilen.niemand");
            } else if (state.phase() == SmokeState.Phase.SMOKING) {
                state.offer(ticks);
                wasOffering = true;
                RauchenClient.send(player, SmokeSignal.Kind.OFFER);
                message("rauchen.teilen.angeboten", state.type().title(), target.getName());
            } else if (!state.isActive()) {
                state.offerFire(ticks);
                wasOffering = true;
                RauchenClient.send(player, SmokeSignal.Kind.OFFER_FIRE);
                message("rauchen.teilen.feuer_angeboten", target.getName());
            }
        }
    }

    private static void accept(Minecraft mc, LocalPlayer player) {
        Smoker giver = Smoker.OTHERS.get(offerFrom);
        SmokeState state = Smoker.LOCAL.state;
        offerFrom = null;
        if (giver == null) return;
        RauchenClient.send(player, SmokeSignal.Kind.ACCEPT);
        if (offersFire) {
            state.beginWithFriendsLighter(RauchenConfig.type.needsLighter ? RauchenConfig.type : SmokeType.ZIGARETTE);
            giver.state.acceptFire();
        } else {
            Smoker.LOCAL.borrowed = giver.look;
            state.resume(giver.state.type(), giver.state.stage());
            giver.state.handOver();
            RauchenClient.hint(mc, state.type());
        }
    }

    /** Ein Mitspieler hat etwas angeboten oder angenommen. */
    static void receive(Minecraft mc, UUID from, SmokeSignal.Kind kind) {
        if (!(mc.level.getPlayerByUUID(from) instanceof AbstractClientPlayer other)) return;
        SmokeState state = Smoker.LOCAL.state;
        switch (kind) {
            case OFFER, OFFER_FIRE -> {
                boolean fire = kind == SmokeSignal.Kind.OFFER_FIRE;
                // Wer selbst schon raucht, braucht kein Feuer.
                if (!looksAt(other, mc.player, 0.82) || fire && state.isActive()) return;
                offerFrom = from;
                offersFire = fire;
                offerLeft = SmokeState.OFFER_TICKS;
                prompt(mc, other);
            }
            case ACCEPT -> {
                if (!state.isOffering() || other.distanceTo(mc.player) > REACH + 1) return;
                wasOffering = false;
                if (state.isOfferingFire()) state.acceptFire(); else state.handOver();
                RauchenClient.send(mc.player, SmokeSignal.Kind.HANDED);
                message("rauchen.teilen.angenommen", other.getName());
            }
            default -> {}
        }
    }

    private static void prompt(Minecraft mc, AbstractClientPlayer from) {
        Smoker giver = Smoker.OTHERS.get(offerFrom);
        if (giver == null) return;
        Component key = RauchenClient.shareKey.getTranslatedKeyMessage();
        if (offersFire) message("rauchen.teilen.nimm_feuer", from.getName(), key);
        else message("rauchen.teilen.nimm", from.getName(), giver.state.type().title(), key);
    }

    static void tick(Minecraft mc, LocalPlayer player) {
        if (offerFrom != null) {
            AbstractClientPlayer from = mc.level.getPlayerByUUID(offerFrom) instanceof AbstractClientPlayer other ? other : null;
            if (--offerLeft <= 0 || from == null || from.distanceTo(player) > REACH + 1) offerFrom = null;
            else if (offerLeft % 40 == 0) prompt(mc, from);
        }
        SmokeState state = Smoker.LOCAL.state;
        if (wasOffering && !state.isOffering()) {
            wasOffering = false;
            if (state.isActive() && !state.isDragging()) message("rauchen.teilen.keine_antwort");
        }
        boolean near = !state.isActive() && hookahNear(Smoker.LOCAL, player.position()) != null;
        if (near && !nearHookah) message("rauchen.teilen.shisha", RauchenClient.shareKey.getTranslatedKeyMessage());
        nearHookah = near;
    }

    private static void message(String text, Object... values) {
        Minecraft.getInstance().gui.hud.setOverlayMessage(Component.translatable(text, values), false);
    }
}
