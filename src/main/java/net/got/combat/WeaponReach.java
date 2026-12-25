package net.got.combat;

import net.got.GotMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

import java.util.Map;

/** Extra entity reach for long weapons. */
@EventBusSubscriber(modid = GotMod.MODID)
public final class WeaponReach {

    private static final Map<String, Double> REACH = Map.of(
            "longaxe", 0.5,
            "double_longaxe", 0.5,
            "poleaxe", 0.5,
            "halberd", 1.0,
            "pike", 2.0);

    private WeaponReach() {}

    @SubscribeEvent
    public static void onAttributes(ItemAttributeModifierEvent event) {
        Identifier id = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        if (!id.getNamespace().equals(GotMod.MODID)) return;
        // ids look like iron_halberd: drop the metal prefix
        Double bonus = REACH.get(id.getPath().substring(id.getPath().indexOf('_') + 1));
        if (bonus == null) return;
        event.addModifier(Attributes.ENTITY_INTERACTION_RANGE,
                new AttributeModifier(Identifier.fromNamespaceAndPath(GotMod.MODID, "weapon_reach"),
                        bonus, AttributeModifier.Operation.ADD_VALUE),
                EquipmentSlotGroup.MAINHAND);
    }
}
