package at.milka.rauchen;

import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Ein Radio geht an, wechselt den Song oder geht aus. Die Musik selbst kommt als {@link RadioBlock}. */
public record RadioSignal(UUID player, boolean on, int song, double x, double y, double z, float yaw, String title) implements CustomPacketPayload {
    static final int MAX_TITLE = 80;

    public static final Type<RadioSignal> TYPE = new Type<>(Identifier.fromNamespaceAndPath("rauchen", "radio_v1"));
    public static final StreamCodec<FriendlyByteBuf, RadioSignal> CODEC = StreamCodec.of(
        (buf, signal) -> {
            UUIDUtil.STREAM_CODEC.encode(buf, signal.player);
            buf.writeBoolean(signal.on);
            buf.writeInt(signal.song);
            buf.writeDouble(signal.x);
            buf.writeDouble(signal.y);
            buf.writeDouble(signal.z);
            buf.writeFloat(signal.yaw);
            buf.writeUtf(signal.title, MAX_TITLE);
        },
        buf -> new RadioSignal(UUIDUtil.STREAM_CODEC.decode(buf), buf.readBoolean(), buf.readInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readUtf(MAX_TITLE))
    );

    Vec3 pos() {
        return new Vec3(x, y, z);
    }

    boolean isValid() {
        return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z) && Float.isFinite(yaw);
    }

    RadioSignal from(UUID sender) {
        return new RadioSignal(sender, on, song, x, y, z, yaw, title);
    }

    @Override
    public Type<RadioSignal> type() {
        return TYPE;
    }
}
