package net.got.sign;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.got.GotMod;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;

/**
 * The trade emblems that can be painted on a hanging sign.
 * To add a trade: add a constant here, its item in ModItems, and its textures and lang lines.
 */
public enum TradeSign implements StringRepresentable {
    BAKER, SMITH, MASON, ALEHOUSE, BUTCHER, CARPENTER, FLETCHER, BOWYER;

    public static final Codec<TradeSign> CODEC = StringRepresentable.fromEnum(TradeSign::values);

    public static final StreamCodec<ByteBuf, TradeSign> STREAM_CODEC =
            ByteBufCodecs.STRING_UTF8.map(
                    name -> valueOf(name.toUpperCase(java.util.Locale.ROOT)),
                    TradeSign::getSerializedName);

    private final Identifier texture = Identifier.fromNamespaceAndPath(
            GotMod.MODID, "textures/entity/trade_sign/" + getSerializedName() + ".png");

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public Identifier texture() {
        return texture;
    }

    public String translationKey() {
        return "trade_sign.got." + getSerializedName();
    }
}
