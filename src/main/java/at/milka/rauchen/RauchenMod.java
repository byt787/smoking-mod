package at.milka.rauchen;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/**
 * Läuft auf Client und Server. Der Server leitet nur weiter, wer gerade was raucht,
 * an alle Spieler in Sichtweite, die die Mod auch haben. Am Spiel selbst ändert er nichts.
 */
public final class RauchenMod implements ModInitializer {
    /** Mehr Signale pro Sekunde schickt kein normaler Client. */
    private static final int MAX_PER_SECOND = 20;

    /** Was ein Spieler gerade macht, für alle, die erst später in Sichtweite kommen. */
    private static final class Session {
        SmokeSignal smoking, emote;
        long second;
        int count;
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(SmokeSignal.TYPE, SmokeSignal.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SmokeSignal.TYPE, SmokeSignal.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(SmokeSignal.TYPE, (signal, context) -> receive(context.player(), signal));
        EntityTrackingEvents.START_TRACKING.register((entity, watcher) -> {
            Session session = entity instanceof ServerPlayer ? SESSIONS.get(entity.getUUID()) : null;
            if (session == null) return;
            if (session.smoking != null) send(watcher, session.smoking);
            if (session.emote != null) send(watcher, session.emote);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SESSIONS.remove(handler.player.getUUID()));
    }

    private static void receive(ServerPlayer player, SmokeSignal received) {
        if (!received.isValid()) return;
        Session session = SESSIONS.computeIfAbsent(player.getUUID(), id -> new Session());
        long second = System.currentTimeMillis() / 1000;
        if (session.second != second) {
            session.second = second;
            session.count = 0;
        }
        if (++session.count > MAX_PER_SECOND) return;

        // Den Absender bestimmt immer der Server, damit niemand für andere sprechen kann.
        SmokeSignal signal = received.from(player.getUUID());
        switch (signal.kind()) {
            case START -> session.smoking = signal.value() == SmokeSignal.ROLLING || signal.value() >= SmokeSignal.LIT && signal.value() <= SmokeState.STAGES ? signal : signal.withValue(SmokeSignal.LIT);
            case LOOK -> {
                if (session.smoking != null) session.smoking = signal.as(SmokeSignal.Kind.START, session.smoking.value());
            }
            case END, HANDED -> session.smoking = null;
            case EMOTE -> session.emote = signal;
            case EMOTE_END -> session.emote = null;
            case DRAG, RELEASE, OFFER, OFFER_FIRE, ACCEPT -> {}
        }
        for (ServerPlayer watcher : PlayerLookup.tracking(player)) {
            if (watcher != player) send(watcher, signal);
        }
    }

    private static void send(ServerPlayer watcher, SmokeSignal signal) {
        if (ServerPlayNetworking.canSend(watcher, SmokeSignal.TYPE)) ServerPlayNetworking.send(watcher, signal);
    }
}
