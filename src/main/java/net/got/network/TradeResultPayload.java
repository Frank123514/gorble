package net.got.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record TradeResultPayload(int entityId, boolean success, String message)
        implements CustomPacketPayload {

    public static final Identifier ID =
            Identifier.fromNamespaceAndPath("got", "trade_result");

    public static final Type<TradeResultPayload> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, TradeResultPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, pkt) -> {
                        buf.writeInt(pkt.entityId);
                        buf.writeBoolean(pkt.success);
                        buf.writeUtf(pkt.message);
                    },
                    buf -> new TradeResultPayload(
                            buf.readInt(), buf.readBoolean(), buf.readUtf())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
