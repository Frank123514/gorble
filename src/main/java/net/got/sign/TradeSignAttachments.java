package net.got.sign;

import java.util.function.Supplier;

import net.got.GotMod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The emblem on a placed hanging sign: a saved, synced attachment on the block entity.
 * Always check hasData first; the BAKER default is only there because the builder needs one.
 */
public final class TradeSignAttachments {

    public static final DeferredRegister<AttachmentType<?>> REGISTRY =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, GotMod.MODID);

    public static final Supplier<AttachmentType<TradeSign>> EMBLEM = REGISTRY.register("trade_sign",
            () -> AttachmentType.builder(() -> TradeSign.BAKER)
                    .serialize(TradeSign.CODEC.fieldOf("trade"))
                    .sync(TradeSign.STREAM_CODEC)
                    .build());

    public static void register(IEventBus bus) {
        REGISTRY.register(bus);
    }

    private TradeSignAttachments() {}
}
