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
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Läuft auf Client und Server. Der Server leitet nur weiter, wer gerade was raucht und welche Musik läuft,
 * an alle Spieler in Sichtweite, die die Mod auch haben. Am Spiel selbst ändert er nichts.
 */
public final class RauchenMod implements ModInitializer {
    /** Mehr Signale pro Sekunde schickt kein normaler Client. */
    private static final int MAX_PER_SECOND = 20;
    private static final int MAX_BLOCKS = 24, BLOCKS_PER_SECOND = 8;
    /** Weiter weg kann das eigene Radio nicht stehen. */
    private static final double MAX_RADIO_DISTANCE = 80;

    /** Was ein Spieler gerade macht, für alle, die erst später in Sichtweite kommen. */
    private static final class Session {
        SmokeSignal smoking, emote;
        RadioSignal radio;
        /** Guthaben für Musikblöcke: vier pro Sekunde sind normal, beim Start etwas mehr. */
        double blocks = MAX_BLOCKS;
        long lastBlock;
        long second;
        int count;
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(SmokeSignal.TYPE, SmokeSignal.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SmokeSignal.TYPE, SmokeSignal.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(RadioSignal.TYPE, RadioSignal.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RadioSignal.TYPE, RadioSignal.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(RadioBlock.TYPE, RadioBlock.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RadioBlock.TYPE, RadioBlock.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(RadioSignal.TYPE, (signal, context) -> receive(context.player(), signal));
        ServerPlayNetworking.registerGlobalReceiver(RadioBlock.TYPE, (block, context) -> receive(context.player(), block));
        ServerPlayNetworking.registerGlobalReceiver(SmokeSignal.TYPE, (signal, context) -> receive(context.player(), signal));
        EntityTrackingEvents.START_TRACKING.register((entity, watcher) -> {
            Session session = entity instanceof ServerPlayer ? SESSIONS.get(entity.getUUID()) : null;
            if (session == null) return;
            if (session.smoking != null) send(watcher, session.smoking);
            if (session.emote != null) send(watcher, session.emote);
            if (session.radio != null) send(watcher, session.radio);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SESSIONS.remove(handler.player.getUUID()));
    }

    /** Zählt ein Signal mit und liefert null, wenn es zu viele sind. */
    private static Session allow(ServerPlayer player) {
        Session session = SESSIONS.computeIfAbsent(player.getUUID(), id -> new Session());
        long second = System.currentTimeMillis() / 1000;
        if (session.second != second) {
            session.second = second;
            session.count = 0;
        }
        return ++session.count > MAX_PER_SECOND ? null : session;
    }

    private static void receive(ServerPlayer player, SmokeSignal received) {
        if (!received.isValid()) return;
        Session session = allow(player);
        if (session == null) return;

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
        relay(player, signal);
    }

    private static void receive(ServerPlayer player, RadioSignal received) {
        if (!received.isValid() || received.on() && received.pos().distanceTo(player.position()) > MAX_RADIO_DISTANCE) return;
        Session session = allow(player);
        if (session == null) return;
        RadioSignal signal = received.from(player.getUUID());
        session.radio = signal.on() ? signal : null;
        relay(player, signal);
    }

    private static void receive(ServerPlayer player, RadioBlock received) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null || session.radio == null || !received.isValid() || received.song() != session.radio.song()) return;
        long now = System.nanoTime();
        session.blocks = Math.min(MAX_BLOCKS, session.blocks + (now - session.lastBlock) / 1e9 * BLOCKS_PER_SECOND);
        session.lastBlock = now;
        if (session.blocks < 1) return;
        session.blocks--;
        relay(player, received.from(player.getUUID()));
    }

    private static void relay(ServerPlayer player, CustomPacketPayload payload) {
        for (ServerPlayer watcher : PlayerLookup.tracking(player)) {
            if (watcher != player) send(watcher, payload);
        }
    }

    private static void send(ServerPlayer watcher, CustomPacketPayload payload) {
        if (ServerPlayNetworking.canSend(watcher, payload.type())) ServerPlayNetworking.send(watcher, payload);
    }
}
