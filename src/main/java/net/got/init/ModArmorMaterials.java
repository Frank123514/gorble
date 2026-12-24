package net.got.init;

import net.got.GotMod;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

import java.util.Map;

/**
 * Armor materials for GoT custom metals (MC 1.21.4 / NeoForge 21.4.x).
 *
 * The last constructor parameter of ArmorMaterial changed from Identifier
 * to ResourceKey<EquipmentAsset> in 1.21.4.  Use ResourceKey.create() with
 * EquipmentAssets.ROOT_ID as the registry key.
 */
public class ModArmorMaterials {

    private static TagKey<Item> repairTag(String path) {
        return TagKey.create(Registries.ITEM, Identifier.withDefaultNamespace(path));
    }

    private static ResourceKey<EquipmentAsset> equipmentKey(String path) {
        return ResourceKey.create(
                EquipmentAssets.ROOT_ID,
                Identifier.fromNamespaceAndPath(GotMod.MODID, path)
        );
    }

    /**
     * Helmet-only materials for the distinct headwear types from the AWOIAF
     * Armament#Headwear page. Each gets its own equipment asset so it renders
     * with its own texture; durability/defense follow the wiki's rough
     * protection tiers (padded/mail lightest, greathelms heaviest).
     */
    private static Holder<ArmorMaterial> helmetOnly(String name, int durability, int defense,
                                                      int enchantability, float toughness) {
        return Holder.direct(
                new ArmorMaterial(
                        durability,
                        Map.of(ArmorType.HELMET, defense),
                        enchantability,
                        SoundEvents.ARMOR_EQUIP_IRON,
                        toughness,
                        0.0f,
                        repairTag("repairs_steel_armor"),
                        equipmentKey(name)
                )
        );
    }

    public static final Holder<ArmorMaterial> PADDED_COIF =
            helmetOnly("padded_coif", 70, 1, 9, 0.0f);

    /**
     * Chest-slot-only materials for the gambeson, brigandine and hauberk from the
     * AWOIAF Armament page. Durability is the ArmorMaterial base value (multiplied
     * by 16 for the chest slot, so 8 -> 128, 18 -> 288, 22 -> 352 uses). Each material
     * has its own equipment asset and its own repair tag (data/got/tags/item/).
     */
    private static TagKey<Item> gotRepairTag(String path) {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(GotMod.MODID, path));
    }

    private static Holder<ArmorMaterial> chestOnly(String name, int durability, int defense,
                                                     int enchantability, float toughness,
                                                     Holder<SoundEvent> equipSound) {
        return Holder.direct(
                new ArmorMaterial(
                        durability,
                        Map.of(ArmorType.CHESTPLATE, defense),
                        enchantability,
                        equipSound,
                        toughness,
                        0.0f,
                        gotRepairTag("repairs_" + name),
                        equipmentKey(name)
                )
        );
    }

    /** Padded cloth: lightest and cheapest body armor (leather-tier protection). */
    public static final Holder<ArmorMaterial> GAMBESON =
            chestOnly("gambeson", 8, 3, 12, 0.0f, SoundEvents.ARMOR_EQUIP_LEATHER);
    /** Mail shirt: between gambeson and brigandine. */
    /** Plates riveted between cloth/leather layers: best of the three. */
    public static final Holder<ArmorMaterial> BRIGANDINE =
            chestOnly("brigandine", 22, 6, 9, 0.5f, SoundEvents.ARMOR_EQUIP_IRON);
    /** Quilted boiled leather (northern style): between the gambeson and the hauberk. */
    public static final Holder<ArmorMaterial> BOILED_LEATHER_JERKIN =
            chestOnly("boiled_leather_jerkin", 14, 4, 12, 0.0f, SoundEvents.ARMOR_EQUIP_LEATHER);

    /**
     * Single-piece materials for the leggings / boots slots (leather breeches, leather boots). Durability is the
     * base value multiplied by the slot's vanilla factor (leggings x15, boots x13).
     */
    private static Holder<ArmorMaterial> singlePiece(String name, int durability, ArmorType type, int defense,
                                                       int enchantability, float toughness,
                                                       Holder<SoundEvent> equipSound) {
        return Holder.direct(
                new ArmorMaterial(
                        durability,
                        Map.of(type, defense),
                        enchantability,
                        equipSound,
                        toughness,
                        0.0f,
                        gotRepairTag("repairs_" + name),
                        equipmentKey(name)
                )
        );
    }

    /** Plain leather legwear: very light protection, cheap. Worn in the leggings slot. */
    public static final Holder<ArmorMaterial> LEATHER_BREECHES =
            singlePiece("leather_breeches", 10, ArmorType.LEGGINGS, 1, 12, 0.0f, SoundEvents.ARMOR_EQUIP_LEATHER);
    /** Leather smithing apron (clothing, not armor): worn in the chestplate slot, protects almost nothing. */
    public static final Holder<ArmorMaterial> SMITHING_APRON =
            chestOnly("smithing_apron", 6, 1, 12, 0.0f, SoundEvents.ARMOR_EQUIP_LEATHER);
    /** Boiled leather shirt worn in the hauberk slot: the poor man's mail. */
    public static final Holder<ArmorMaterial> BOILED_LEATHER_HAUBERK =
            chestOnly("boiled_leather_hauberk", 10, 3, 12, 0.0f, SoundEvents.ARMOR_EQUIP_LEATHER);

    /** Plain leather boots. Worn in the boots slot. */
    public static final Holder<ArmorMaterial> LEATHER_BOOTS =
            singlePiece("leather_boots", 8, ArmorType.BOOTS, 1, 12, 0.0f, SoundEvents.ARMOR_EQUIP_LEATHER);

    /** Boiled leather boots and greaves: hardened, so a little longer-lasting than plain leather. */
    public static final Holder<ArmorMaterial> BOILED_LEATHER_BOOTS =
            singlePiece("boiled_leather_boots", 11, ArmorType.BOOTS, 1, 12, 0.0f, SoundEvents.ARMOR_EQUIP_LEATHER);
    public static final Holder<ArmorMaterial> BOILED_LEATHER_GREAVES =
            singlePiece("boiled_leather_greaves", 10, ArmorType.LEGGINGS, 2, 12, 0.0f, SoundEvents.ARMOR_EQUIP_LEATHER);

    /** Fur-trimmed boots. Worn in the boots slot; a little sturdier than plain leather boots. */
    public static final Holder<ArmorMaterial> FUR_BOOTS =
            singlePiece("fur_boots", 10, ArmorType.BOOTS, 1, 12, 0.0f, SoundEvents.ARMOR_EQUIP_LEATHER);

    /** Modular plate pieces (net.got.plate), each worn in its own slot. Durability is the base value x16. */

    /** Iron, bronze and steel pieces: one equipment asset each, repaired with their own ingot. */
    private static Holder<ArmorMaterial> metalPiece(ArmorMetal metal, String piece, ArmorType type, int durability,
                                                    int defense, int enchantability, float toughness,
                                                    Holder<SoundEvent> equipSound) {
        return Holder.direct(new ArmorMaterial(
                metal.durability(durability), Map.of(type, defense), enchantability, equipSound,
                toughness + (float) metal.toughnessBonus, 0.0f,
                gotRepairTag("repairs_" + metal.id + "_armor"), equipmentKey(metal.id + "_" + piece)));
    }

    public static Holder<ArmorMaterial> skull_cap(ArmorMetal metal) {
        return metalPiece(metal, "skull_cap", ArmorType.HELMET, 130, metal.helmetDefense(1), 9, 0.0f,
                SoundEvents.ARMOR_EQUIP_IRON);
    }

    public static Holder<ArmorMaterial> conical_cap(ArmorMetal metal) {
        return metalPiece(metal, "conical_cap", ArmorType.HELMET, 145, metal.helmetDefense(2), 9, 0.0f,
                SoundEvents.ARMOR_EQUIP_IRON);
    }

    public static Holder<ArmorMaterial> kettle_helm(ArmorMetal metal) {
        return metalPiece(metal, "kettle_helm", ArmorType.HELMET, 160, metal.helmetDefense(2), 9, 0.0f,
                SoundEvents.ARMOR_EQUIP_IRON);
    }

    public static Holder<ArmorMaterial> mail_coif(ArmorMetal metal) {
        return metalPiece(metal, "mail_coif", ArmorType.HELMET, 120, metal.helmetDefense(2), 10, 0.5f,
                SoundEvents.ARMOR_EQUIP_IRON);
    }

    public static Holder<ArmorMaterial> halfhelm(ArmorMetal metal) {
        return metalPiece(metal, "halfhelm", ArmorType.HELMET, 170, metal.helmetDefense(2), 10, 0.5f,
                SoundEvents.ARMOR_EQUIP_IRON);
    }

    public static Holder<ArmorMaterial> bascinet(ArmorMetal metal) {
        return metalPiece(metal, "bascinet", ArmorType.HELMET, 200, metal.helmetDefense(3), 10, 1.0f,
                SoundEvents.ARMOR_EQUIP_IRON);
    }

    public static Holder<ArmorMaterial> greathelm_flat(ArmorMetal metal) {
        return metalPiece(metal, "greathelm_flat", ArmorType.HELMET, 230, metal.helmetDefense(3), 10, 1.0f,
                SoundEvents.ARMOR_EQUIP_IRON);
    }

    public static Holder<ArmorMaterial> greathelm_rounded(ArmorMetal metal) {
        return metalPiece(metal, "greathelm_rounded", ArmorType.HELMET, 250, metal.helmetDefense(4), 10, 1.5f,
                SoundEvents.ARMOR_EQUIP_IRON);
    }

    public static Holder<ArmorMaterial> hauberk(ArmorMetal metal) {
        return metalPiece(metal, "hauberk", ArmorType.CHESTPLATE, 18, 5, 10, 0.5f,
                SoundEvents.ARMOR_EQUIP_CHAIN);
    }

    public static Holder<ArmorMaterial> gorget(ArmorMetal metal) {
        return metalPiece(metal, "gorget", ArmorType.CHESTPLATE, 14, 1, 9, 0.0f,
                SoundEvents.ARMOR_EQUIP_IRON);
    }

    public static Holder<ArmorMaterial> spaulders(ArmorMetal metal) {
        return metalPiece(metal, "spaulders", ArmorType.CHESTPLATE, 18, 2, 9, 0.0f,
                SoundEvents.ARMOR_EQUIP_IRON);
    }

    public static Holder<ArmorMaterial> vambraces(ArmorMetal metal) {
        return metalPiece(metal, "vambraces", ArmorType.CHESTPLATE, 16, 1, 9, 0.0f,
                SoundEvents.ARMOR_EQUIP_IRON);
    }

    public static Holder<ArmorMaterial> breastplate(ArmorMetal metal) {
        return metalPiece(metal, "breastplate", ArmorType.CHESTPLATE, 30, 5, 9, 0.5f,
                SoundEvents.ARMOR_EQUIP_IRON);
    }

    public static Holder<ArmorMaterial> cuisses(ArmorMetal metal) {
        return metalPiece(metal, "cuisses", ArmorType.CHESTPLATE, 22, 3, 9, 0.0f,
                SoundEvents.ARMOR_EQUIP_IRON);
    }
}
