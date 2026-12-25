package net.got.event;

import net.got.GotMod;
import net.got.combat.WeaponHands;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** One-handed / two-handed line and description under a weapon's name. */
@EventBusSubscriber(modid = GotMod.MODID, value = Dist.CLIENT)
public final class WeaponTooltipEvent {

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        WeaponHands.Weapon weapon = WeaponHands.of(event.getItemStack());
        if (weapon == null) return;

        int at = Math.min(1, event.getToolTip().size());
        event.getToolTip().add(at, Component.translatable(
                        weapon.twoHanded() ? "tooltip.got.hands.two" : "tooltip.got.hands.one")
                .withStyle(ChatFormatting.GRAY));
        event.getToolTip().add(at + 1, Component.translatable("tooltip.got.weapon." + weapon.key())
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
