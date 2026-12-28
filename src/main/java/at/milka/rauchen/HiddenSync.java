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
    private static boolean bit;

    private HiddenSync() {}

    public static ClientInformation withBit(ClientInformation info) {
        if (!bit) return info;
        return new ClientInformation(info.language(), info.viewDistance(), info.chatVisibility(), info.chatColors(),
            info.modelCustomisation() | SkinChannel.BIT, info.mainHand(), info.textFilteringEnabled(), info.allowsListing(), info.particleStatus());
    }

    static void send(Minecraft mc, LocalPlayer player, int smoke, boolean dragging, boolean ring, int emote) {
        Set<UUID> now = new HashSet<>();
        for (AbstractClientPlayer other : mc.level.players()) if (other != player) now.add(other.getUUID());
        if (now.isEmpty()) {
            // Ohne Publikum wird nichts gesendet.
            silence(mc);
            nearby = Set.of();
            return;
        }
        if (!nearby.containsAll(now)) sender.refresh();
        nearby = now;
        set(mc, sender.tick(smoke, dragging, ring, emote));
    }

    /** Sendet nichts mehr und lässt die Skin-Einstellungen so zurück, wie sie waren. */
    static void silence(Minecraft mc) {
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
        bit = false;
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
        private int color;

        Remote(UUID player) {
            this.player = player;
        }

        private void receive(SmokeSignal.Kind kind, int value) {
            Smoker.receive(SmokeSignal.of(player, kind, type, color, value));
        }

        @Override
        public void smoke(int code, boolean alreadyLit) {
            int typeId = code / SmokeType.COLOR_COUNT;
            if (typeId >= SmokeType.values().length) return;
            Smoker known = Smoker.OTHERS.get(player);
            SmokeType next = SmokeType.values()[typeId];
            int nextColor = code % SmokeType.COLOR_COUNT;
            boolean repeated = known != null && known.state.isSmoking() && type == next && color == nextColor;
            type = next;
            color = nextColor;
            if (!repeated) receive(SmokeSignal.Kind.START, alreadyLit ? SmokeSignal.ALREADY_LIT : 0);
        }

        @Override
        public void end() {
            if (Smoker.OTHERS.containsKey(player)) receive(SmokeSignal.Kind.END, 0);
        }

        @Override
        public void drag() {
            if (Smoker.OTHERS.containsKey(player)) receive(SmokeSignal.Kind.DRAG, 0);
        }

        @Override
        public void release(boolean ring) {
            if (Smoker.OTHERS.containsKey(player)) receive(SmokeSignal.Kind.RELEASE, ring ? SmokeSignal.RING : 0);
        }

        @Override
        public void emote(int id) {
            if (id >= Emote.values().length) return;
            // Emotes werden zur Sicherheit zweimal geschickt.
            Smoker known = Smoker.OTHERS.get(player);
            if (known == null || !known.emote.isPlaying() || known.emote.current() != Emote.values()[id]) receive(SmokeSignal.Kind.EMOTE, id);
        }

        @Override
        public void emoteEnd() {
            if (Smoker.OTHERS.containsKey(player)) receive(SmokeSignal.Kind.EMOTE_END, 0);
        }
    }
}
