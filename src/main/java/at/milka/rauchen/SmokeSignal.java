package at.milka.rauchen;

import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Kleine Nachricht zwischen den Spielern: wer raucht gerade was, und was macht er damit. */
public record SmokeSignal(UUID player, byte kindId, byte typeId, byte color, byte lookId, byte value) implements CustomPacketPayload {
    public enum Kind { START, DRAG, RELEASE, END, EMOTE, EMOTE_END, LOOK, OFFER, OFFER_FIRE, ACCEPT, HANDED }

    /** Werte bei START: 0 = anzünden, ab LIT = brennt schon, wie weit steht in den Stufen darüber. */
    static final int LIT = 1, ROLLING = 20, FRIENDS_LIGHTER = 21;
    /** Wert bei RELEASE: es kommen Rauchringe. */
    static final int RING = 1;

    private static final Kind[] KINDS = Kind.values();

    public static final Type<SmokeSignal> TYPE = new Type<>(Identifier.fromNamespaceAndPath("rauchen", "signal_v2"));
    public static final StreamCodec<FriendlyByteBuf, SmokeSignal> CODEC = StreamCodec.of(
        (buf, signal) -> {
            UUIDUtil.STREAM_CODEC.encode(buf, signal.player);
            buf.writeByte(signal.kindId);
            buf.writeByte(signal.typeId);
            buf.writeByte(signal.color);
            buf.writeByte(signal.lookId);
            buf.writeByte(signal.value);
        },
        buf -> new SmokeSignal(UUIDUtil.STREAM_CODEC.decode(buf), buf.readByte(), buf.readByte(), buf.readByte(), buf.readByte(), buf.readByte())
    );

    static SmokeSignal of(UUID player, Kind kind, SmokeType type, Look look, int value) {
        return new SmokeSignal(player, (byte) kind.ordinal(), (byte) type.ordinal(), (byte) look.color(), (byte) look.code(), (byte) value);
    }

    boolean isValid() {
        return kindId >= 0 && kindId < KINDS.length
            && typeId >= 0 && typeId < SmokeType.values().length
            && color >= 0 && color < SmokeType.COLOR_COUNT
            && (lookId & 255) < Look.CODES
            && value >= 0 && value < 32;
    }

    Kind kind() {
        return KINDS[kindId];
    }

    SmokeType smokeType() {
        return SmokeType.values()[typeId];
    }

    Look look() {
        return Look.of(color, lookId & 255);
    }

    SmokeSignal from(UUID sender) {
        return new SmokeSignal(sender, kindId, typeId, color, lookId, value);
    }

    SmokeSignal as(Kind newKind, int newValue) {
        return new SmokeSignal(player, (byte) newKind.ordinal(), typeId, color, lookId, (byte) newValue);
    }

    SmokeSignal withValue(int newValue) {
        return new SmokeSignal(player, kindId, typeId, color, lookId, (byte) newValue);
    }

    @Override
    public Type<SmokeSignal> type() {
        return TYPE;
    }
}
