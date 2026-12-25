package net.got.event.entity.npc;

import net.got.init.ModItems;
import net.got.item.SmithingHammerItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.item.component.SwingAnimation;

/**
 * Classifies what combat animation set an NPC or player uses based on held items.
 * Safe to load on both logical server and client.
 */
public enum NpcWeaponStyle {
    /** Unarmed brawler combo (right cross / left jab). */
    FIST(15, 2),
    /** 4-move combo: right slash, left slash, stab, overhead swing. */
    SWORD(20, 4),
    /** 3-move combo: right slash, left slash, stab. */
    SPEAR(18, 3),
    /** Pike: stab only. */
    PIKE(18, 1),
    /** 3-move combo: right slash, left slash, overhead swing (no stab). */
    AXE(25, 3),
    /** Sideways archer stance with draw, aim hold, loose & recoil. */
    BOW(26, 1);

    /** Total length of one full attack animation in ticks. */
    public final int attackTicks;
    /** Number of alternating combo moves in this weapon's set. */
    public final int comboCount;

    NpcWeaponStyle(int attackTicks, int comboCount) {
        this.attackTicks = attackTicks;
        this.comboCount = comboCount;
    }

    /** Tick of the attack animation on which the hand or weapon reaches the target (see SmallfolkAnimator). */
    public int hitTick(int variant) {
        return switch (this) {
            case FIST  -> 6;
            case SWORD -> variant == 2 ? 9 : 8;    // 2 = stab
            case SPEAR -> variant == 2 ? 8 : 7;    // 2 = stab
            case AXE   -> variant == 2 ? 12 : 11;  // 2 = overhead chop
            case PIKE  -> 8;
            case BOW   -> 1;                       // no melee animation
        };
    }

    public static NpcWeaponStyle classify(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return FIST;

        if (stack.is(ModItems.IRON_PIKE.get())
                || stack.is(ModItems.BRONZE_PIKE.get())
                || stack.is(ModItems.STEEL_PIKE.get())) {
            return PIKE;
        }

        // GoT basic spears (no longer tagged as vanilla kinetic spears, so match directly).
        if (stack.is(ModItems.WOODEN_SPEAR.get())
                || stack.is(ModItems.STONE_SPEAR.get())
                || stack.is(ModItems.IRON_SPEAR.get())
                || stack.is(ModItems.BRONZE_SPEAR.get())
                || stack.is(ModItems.STEEL_SPEAR.get())
                || stack.is(ModItems.WEIRWOOD_SPEAR.get())
                || stack.is(ModItems.DRAGONGLASS_SPEAR.get())) {
            return SPEAR;
        }

        // Also support vanilla 1.21.11 spears if held.
        if (stack.is(ItemTags.SPEARS) || stack.has(DataComponents.KINETIC_WEAPON)) {
            return SPEAR;
        }
        SwingAnimation swing = stack.get(DataComponents.SWING_ANIMATION);
        if (swing != null && swing.type() == SwingAnimationType.STAB) {
            return SPEAR;
        }

        // Bow / ranged.
        if (stack.getItem() instanceof BowItem
                || stack.getItem() instanceof CrossbowItem
                || stack.getUseAnimation() == ItemUseAnimation.BOW) {
            return BOW;
        }

        // Axe (and heavy smithing hammers get the same weighty cleave/overhead set).
        if (stack.is(ItemTags.AXES)
                || stack.getItem() instanceof AxeItem
                || stack.getItem() instanceof SmithingHammerItem) {
            return AXE;
        }

        // Sword.
        if (stack.is(ItemTags.SWORDS)) {
            return SWORD;
        }

        return FIST;
    }

    public static boolean isShield(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return stack.getItem() instanceof ShieldItem
                || stack.has(DataComponents.BLOCKS_ATTACKS);
    }

    public boolean isMeleeWeapon() {
        return this == SWORD || this == SPEAR || this == PIKE || this == AXE;
    }
}
