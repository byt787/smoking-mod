package at.milka.rauchen;

import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Eine Viertelsekunde Musik, dazu die Stelle, an der das Radio beim Abschicken war. */
public record RadioBlock(UUID player, int song, int index, int positionMs, byte[] data) implements CustomPacketPayload {
    /** Startwert, Schrittweite und 4000 Bytes Ton, siehe RadioAudio. */
    static final int BYTES = 4003;

    public static final Type<RadioBlock> TYPE = new Type<>(Identifier.fromNamespaceAndPath("rauchen", "radio_ton_v1"));
    public static final StreamCodec<FriendlyByteBuf, RadioBlock> CODEC = StreamCodec.of(
        (buf, block) -> {
            UUIDUtil.STREAM_CODEC.encode(buf, block.player);
            buf.writeInt(block.song);
            buf.writeInt(block.index);
            buf.writeInt(block.positionMs);
            buf.writeByteArray(block.data);
        },
        buf -> new RadioBlock(UUIDUtil.STREAM_CODEC.decode(buf), buf.readInt(), buf.readInt(), buf.readInt(), buf.readByteArray(BYTES))
    );

    boolean isValid() {
        return index >= 0 && data.length == BYTES;
    }

    RadioBlock from(UUID sender) {
        return new RadioBlock(sender, song, index, positionMs, data);
    }

    @Override
    public Type<RadioBlock> type() {
        return TYPE;
    }
}
