package net.got.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record BarterOfferPayload(int entityId, long offerAmount)
        implements CustomPacketPayload {

    public static final Identifier ID =
            Identifier.fromNamespaceAndPath("got", "barter_offer");

    public static final Type<BarterOfferPayload> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, BarterOfferPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, pkt) -> {
                        buf.writeInt(pkt.entityId);
                        buf.writeVarLong(pkt.offerAmount);
                    },
                    buf -> new BarterOfferPayload(buf.readInt(), buf.readVarLong())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
