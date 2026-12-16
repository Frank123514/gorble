package net.got.event.entity.npc;

import com.mojang.serialization.Codec;
import net.got.GotMod;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Stores the UUID of the shepherd NPC that an animal (sheep or goat) belongs to and follows.
 */
public final class ShepherdAttachments {

    public static final DeferredRegister<AttachmentType<?>> REGISTRY =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, GotMod.MODID);

    public static final Supplier<AttachmentType<String>> SHEPHERD_UUID = REGISTRY.register(
            "shepherd_uuid",
            () -> AttachmentType.builder(() -> "")
                    .serialize(Codec.STRING.fieldOf("shepherd_uuid"), s -> !s.isEmpty())
                    .build());

    public static void setShepherd(LivingEntity animal, UUID shepherdId) {
        animal.setData(SHEPHERD_UUID, shepherdId.toString());
    }

    public static void clearShepherd(LivingEntity animal) {
        animal.setData(SHEPHERD_UUID, "");
    }

    public static @Nullable UUID getShepherd(LivingEntity animal) {
        String raw = animal.getData(SHEPHERD_UUID);
        if (raw == null || raw.isEmpty()) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public static void register(IEventBus bus) {
        REGISTRY.register(bus);
    }

    private ShepherdAttachments() {}
}
