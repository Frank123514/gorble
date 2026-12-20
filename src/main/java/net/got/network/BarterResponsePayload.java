package net.got.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record BarterResponsePayload(
        int entityId,
        byte status,
        boolean playerPays,
        String npcName,
        String merchantLine,
        long baseAmount,
        long merchantDemand,
        long minOffer,
        long maxOffer,
        int patience,
        int cooldownSeconds
) implements CustomPacketPayload {

    public static final byte STATUS_OPEN = 0;
    public static final byte STATUS_COUNTER = 1;
    public static final byte STATUS_ACCEPTED = 2;
    public static final byte STATUS_FAILED = 3;
    public static final byte STATUS_COOLDOWN = 4;

    public static final Identifier ID =
            Identifier.fromNamespaceAndPath("got", "barter_response");

    public static final Type<BarterResponsePayload> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, BarterResponsePayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, pkt) -> {
                        buf.writeInt(pkt.entityId);
                        buf.writeByte(pkt.status);
                        buf.writeBoolean(pkt.playerPays);
                        buf.writeUtf(pkt.npcName);
                        buf.writeUtf(pkt.merchantLine);
                        buf.writeVarLong(pkt.baseAmount);
                        buf.writeVarLong(pkt.merchantDemand);
                        buf.writeVarLong(pkt.minOffer);
                        buf.writeVarLong(pkt.maxOffer);
                        buf.writeVarInt(pkt.patience);
                        buf.writeVarInt(pkt.cooldownSeconds);
                    },
                    buf -> new BarterResponsePayload(
                            buf.readInt(),
                            buf.readByte(),
                            buf.readBoolean(),
                            buf.readUtf(),
                            buf.readUtf(),
                            buf.readVarLong(),
                            buf.readVarLong(),
                            buf.readVarLong(),
                            buf.readVarLong(),
                            buf.readVarInt(),
                            buf.readVarInt()
                    )
            );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
