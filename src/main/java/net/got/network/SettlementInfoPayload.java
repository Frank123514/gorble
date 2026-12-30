package net.got.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SettlementInfoPayload(BlockPos pos, int settlers, int jobless, int homes, int beds, int families, int noRoof, int noDoor, String rank,
                                    String workshops) implements CustomPacketPayload {

    public static final Type<SettlementInfoPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("got", "settlement_info"));

    public static final StreamCodec<FriendlyByteBuf, SettlementInfoPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeBlockPos(p.pos);
                        buf.writeVarInt(p.settlers);
                        buf.writeVarInt(p.jobless);
                        buf.writeVarInt(p.homes);
                        buf.writeVarInt(p.beds);
                        buf.writeVarInt(p.families);
                        buf.writeVarInt(p.noRoof);
                        buf.writeVarInt(p.noDoor);
                        buf.writeUtf(p.rank);
                        buf.writeUtf(p.workshops);
                    },
                    buf -> new SettlementInfoPayload(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(),
                            buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                            buf.readUtf(), buf.readUtf()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
