package at.milka.rauchen;

import at.milka.rauchen.mixin.AvatarAccessor;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.util.Util;

/** Verbindet den {@link SkinChannel} mit Minecraft: für Server, auf denen die Mod nicht installiert ist. */
public final class HiddenSync {
    private static final Map<UUID, SkinChannel.Receiver> RECEIVERS = new HashMap<>();
    private static Set<UUID> nearby = Set.of();
    private static SkinChannel.Sender sender = new SkinChannel.Sender();
    private static boolean bit, radioSent;

    private HiddenSync() {}

    public static ClientInformation withBit(ClientInformation info) {
        if (!bit) return info;
        return new ClientInformation(info.language(), info.viewDistance(), info.chatVisibility(), info.chatColors(),
            info.modelCustomisation() | SkinChannel.BIT, info.mainHand(), info.textFilteringEnabled(), info.allowsListing(), info.particleStatus());
    }

    static void send(Minecraft mc, LocalPlayer player, int smoke, int look, boolean dragging, boolean ring, int emote) {
        Set<UUID> now = new HashSet<>();
        for (AbstractClientPlayer other : mc.level.players()) if (other != player) now.add(other.getUUID());
        if (now.isEmpty()) {
            // Ohne Publikum wird nichts gesendet.
            silence(mc);
            nearby = Set.of();
            return;
        }
        boolean someoneNew = !nearby.containsAll(now);
        if (someoneNew) sender.refresh();
        nearby = now;
        if (Radio.isOn() != radioSent || someoneNew && radioSent) {
            radioSent = Radio.isOn();
            sender.event(radioSent ? SkinChannel.RADIO_ON : SkinChannel.RADIO_OFF);
        }
        set(mc, sender.tick(smoke, look, dragging, ring, emote));
    }

    static void event(int code) {
        sender.event(code);
    }

    /** Sendet nichts mehr und lässt die Skin-Einstellungen so zurück, wie sie waren. */
    static void silence(Minecraft mc) {
        radioSent = false;
        sender = new SkinChannel.Sender();
        set(mc, false);
    }

    private static void set(Minecraft mc, boolean next) {
        if (bit == next) return;
        bit = next;
        mc.options.broadcastOptions();
    }

    /** Verbindung getrennt: alles vergessen, ohne noch etwas zu senden. */
    static void reset() {
        RECEIVERS.clear();
        nearby = Set.of();
        sender = new SkinChannel.Sender();
        bit = radioSent = false;
    }

    /** Die Daten einer Spielfigur haben sich geändert. */
    public static void read(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(entityId) instanceof AbstractClientPlayer player) || player == mc.player) return;
        boolean level = (player.getEntityData().get(AvatarAccessor.rauchen$skinParts()) & SkinChannel.BIT) != 0;
        SkinChannel.Receiver receiver = RECEIVERS.get(player.getUUID());
        if (receiver != null) receiver.level(level, Util.getMillis());
        else RECEIVERS.put(player.getUUID(), new SkinChannel.Receiver(new Remote(player.getUUID()), level, Util.getMillis()));
    }

    static void tick(Minecraft mc) {
        RECEIVERS.entrySet().removeIf(entry -> {
            if (mc.level.getPlayerByUUID(entry.getKey()) == null) return true;
            entry.getValue().poll(Util.getMillis());
            return false;
        });
    }

    /** Übersetzt die Nachrichten eines Mitspielers in dieselben Signale, die ein Server mit der Mod schickt. */
    private static final class Remote implements SkinChannel.Listener {
        private final UUID player;
        private SmokeType type = SmokeType.ZIGARETTE;
        private Look look = Look.PLAIN;
        private int lastEmote = SkinChannel.NOTHING;
        private long lastEmoteAt;

        Remote(UUID player) {
            this.player = player;
        }

        private void receive(SmokeSignal.Kind kind, int value) {
            Smoker.receive(SmokeSignal.of(player, kind, type, look, value));
        }

        /** Für alles, was nur zählt, wenn man den Mitspieler schon beim Rauchen gesehen hat. */
        private void receiveKnown(SmokeSignal.Kind kind, int value) {
            if (Smoker.OTHERS.containsKey(player)) receive(kind, value);
        }

        @Override
        public void smoke(int typeId) {
            if (typeId >= SmokeType.values().length) return;
            Smoker known = Smoker.OTHERS.get(player);
            boolean repeated = known != null && known.state.isSmoking() && !known.state.isRolling() && type.ordinal() == typeId;
            type = SmokeType.values()[typeId];
            receive(repeated ? SmokeSignal.Kind.LOOK : SmokeSignal.Kind.START, 0);
        }

        @Override
        public void look(int code) {
            if (code >= Look.CODES * SmokeType.COLOR_COUNT) return;
            look = Look.of(code % SmokeType.COLOR_COUNT, code / SmokeType.COLOR_COUNT);
            receiveKnown(SmokeSignal.Kind.LOOK, 0);
        }

        @Override
        public void end() {
            receiveKnown(SmokeSignal.Kind.END, 0);
        }

        @Override
        public void drag() {
            receiveKnown(SmokeSignal.Kind.DRAG, 0);
        }

        @Override
        public void release(boolean ring) {
            receiveKnown(SmokeSignal.Kind.RELEASE, ring ? SmokeSignal.RING : 0);
        }

        @Override
        public void emote(int id) {
            if (id >= Emote.values().length) return;
            // Emotes werden zur Sicherheit zweimal geschickt. Die Wiederholung zählt nicht, auch wenn es hier schon vorbei ist.
            boolean repeated = id == lastEmote && Util.getMillis() - lastEmoteAt < 12_000;
            lastEmote = id;
            lastEmoteAt = Util.getMillis();
            if (!repeated) receive(SmokeSignal.Kind.EMOTE, id);
        }

        @Override
        public void emoteEnd() {
            lastEmote = SkinChannel.NOTHING;
            Smoker known = Smoker.OTHERS.get(player);
            if (known == null) return;
            receive(known.state.isRolling() ? SmokeSignal.Kind.END : SmokeSignal.Kind.EMOTE_END, 0);
        }

        @Override
        public void event(int code) {
            Smoker known = Smoker.OTHERS.get(player);
            switch (code) {
                case SkinChannel.ROLLING -> {
                    if (known != null && known.state.isSmoking()) return;
                    type = SmokeType.JOINT;
                    receive(SmokeSignal.Kind.START, SmokeSignal.ROLLING);
                }
                case SkinChannel.OFFER -> receiveKnown(SmokeSignal.Kind.OFFER, 0);
                case SkinChannel.OFFER_FIRE -> {
                    if (known == null || !known.state.isOfferingFire()) receive(SmokeSignal.Kind.OFFER_FIRE, 0);
                }
                case SkinChannel.ACCEPT -> receive(SmokeSignal.Kind.ACCEPT, 0);
                case SkinChannel.RADIO_ON, SkinChannel.RADIO_OFF -> {
                    if (Minecraft.getInstance().level.getPlayerByUUID(player) instanceof AbstractClientPlayer other) Radio.receive(other, code == SkinChannel.RADIO_ON);
                }
                case SkinChannel.HANDED -> receiveKnown(SmokeSignal.Kind.HANDED, 0);
                default -> {}
            }
        }
    }
}
