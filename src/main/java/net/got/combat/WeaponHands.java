package net.got.combat;

import net.got.GotMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/** Which GoT weapons are one- or two-handed. Safe on both sides. */
public final class WeaponHands {

    /**
     * @param key  lang key suffix for the description
     * @param grip 0 for one-handed; otherwise how far (model pixels) the rear hand sits down the haft
     */
    public record Weapon(String key, float grip) {
        public boolean twoHanded() { return grip > 0.0F; }
    }

    private static final Map<String, Weapon> WEAPONS = Map.ofEntries(
            one("spear"), one("dagger"), one("scimitar"), one("arakh"),
            one("hand_axe"), one("battle_axe"), one("single_battle_axe"),
            one("shortsword_crossguard_pommel", "shortsword"),
            one("falchion_crossguard_pommel", "falchion"),
            two("longsword_crossguard_pommel", "longsword", 2.5F),
            two("bastard_sword_crossguard_pommel", "bastard_sword", 2.5F),
            two("greatsword_crossguard_pommel", "greatsword", 3.0F),
            two("claymore_sloped_crossguard_pommel", "claymore", 3.0F),
            two("pike", "pike", 5.0F),
            two("halberd", "halberd", 4.5F),
            two("poleaxe", "poleaxe", 4.0F),
            two("longaxe", "longaxe", 3.5F),
            two("double_longaxe", "double_longaxe", 3.5F));

    private WeaponHands() {}

    private static Map.Entry<String, Weapon> one(String type) { return one(type, type); }

    private static Map.Entry<String, Weapon> one(String type, String key) {
        return Map.entry(type, new Weapon(key, 0.0F));
    }

    private static Map.Entry<String, Weapon> two(String type, String key, float grip) {
        return Map.entry(type, new Weapon(key, grip));
    }

    /** The weapon entry for a stack, or null if it is not one of ours. */
    public static Weapon of(ItemStack stack) {
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!GotMod.MODID.equals(id.getNamespace())) return null;
        // ids look like iron_halberd: drop the material prefix
        return WEAPONS.get(id.getPath().substring(id.getPath().indexOf('_') + 1));
    }

    public static float grip(ItemStack stack) {
        Weapon weapon = of(stack);
        return weapon == null ? 0.0F : weapon.grip();
    }
}
