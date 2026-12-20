package net.got.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record StartBarterPayload(int entityId, int[] buyCounts, int[] sellCounts)
        implements CustomPacketPayload {

    public static final Identifier ID =
            Identifier.fromNamespaceAndPath("got", "start_barter");

    public static final Type<StartBarterPayload> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, StartBarterPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, pkt) -> {
                        buf.writeInt(pkt.entityId);
                        buf.writeVarInt(pkt.buyCounts.length);
                        for (int v : pkt.buyCounts) buf.writeVarInt(v);
                        buf.writeVarInt(pkt.sellCounts.length);
                        for (int v : pkt.sellCounts) buf.writeVarInt(v);
                    },
                    buf -> {
                        int entityId = buf.readInt();
                        int blen = Math.max(0, Math.min(64, buf.readVarInt()));
                        int[] buys = new int[blen];
                        for (int i = 0; i < blen; i++) buys[i] = buf.readVarInt();
                        int slen = Math.max(0, Math.min(64, buf.readVarInt()));
                        int[] sells = new int[slen];
                        for (int i = 0; i < slen; i++) sells[i] = buf.readVarInt();
                        return new StartBarterPayload(entityId, buys, sells);
                    }
            );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
