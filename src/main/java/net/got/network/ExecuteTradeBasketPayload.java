package net.got.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record ExecuteTradeBasketPayload(int entityId, int[] buyCounts, int[] sellCounts)
        implements CustomPacketPayload {

    public static final Identifier ID =
            Identifier.fromNamespaceAndPath("got", "execute_trade_basket");

    public static final Type<ExecuteTradeBasketPayload> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, ExecuteTradeBasketPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, pkt) -> {
                        buf.writeInt(pkt.entityId);
                        writeIntArray(buf, pkt.buyCounts);
                        writeIntArray(buf, pkt.sellCounts);
                    },
                    buf -> new ExecuteTradeBasketPayload(
                            buf.readInt(), readIntArray(buf), readIntArray(buf))
            );

    private static void writeIntArray(FriendlyByteBuf buf, int[] arr) {
        buf.writeVarInt(arr.length);
        for (int v : arr) buf.writeVarInt(v);
    }

    private static int[] readIntArray(FriendlyByteBuf buf) {
        int len = Math.max(0, Math.min(64, buf.readVarInt()));
        int[] out = new int[len];
        for (int i = 0; i < len; i++) out[i] = buf.readVarInt();
        return out;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
