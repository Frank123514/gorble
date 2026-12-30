package net.got.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SettlementRefreshPayload(BlockPos pos) implements CustomPacketPayload {

    public static final Type<SettlementRefreshPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("got", "settlement_refresh"));

    public static final StreamCodec<FriendlyByteBuf, SettlementRefreshPayload> STREAM_CODEC =
            StreamCodec.of((buf, p) -> buf.writeBlockPos(p.pos),
                    buf -> new SettlementRefreshPayload(buf.readBlockPos()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
