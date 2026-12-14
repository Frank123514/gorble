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
     * Steel: 3/6/5/3 defense, enchantability 10, 1.0 toughness.
     */
    public static final Holder<ArmorMaterial> STEEL = Holder.direct(
            new ArmorMaterial(
                    800,
                    Map.of(
                            ArmorType.HELMET,     3,
                            ArmorType.CHESTPLATE, 6,
                            ArmorType.LEGGINGS,   5,
                            ArmorType.BOOTS,      3
                    ),
                    10,
                    SoundEvents.ARMOR_EQUIP_IRON,
                    1.0f,
                    0.0f,
                    repairTag("repairs_steel_armor"),
                    equipmentKey("steel")
            )
    );

    /**
     * Bronze: 3/6/5/3 defense, enchantability 10, 0.5 toughness.
     */
    public static final Holder<ArmorMaterial> BRONZE = Holder.direct(
            new ArmorMaterial(
                    400,
                    Map.of(
                            ArmorType.HELMET,     3,
                            ArmorType.CHESTPLATE, 6,
                            ArmorType.LEGGINGS,   5,
                            ArmorType.BOOTS,      3
                    ),
                    10,
                    SoundEvents.ARMOR_EQUIP_IRON,
                    0.5f,
                    0.0f,
                    repairTag("repairs_bronze_armor"),
                    equipmentKey("bronze")  // ← ResourceKey<EquipmentAsset>, not Identifier
            )
    );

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

    public static final Holder<ArmorMaterial> SKULL_CAP =
            helmetOnly("skull_cap", 130, 1, 9, 0.0f);
    public static final Holder<ArmorMaterial> CONICAL_CAP =
            helmetOnly("conical_cap", 145, 2, 9, 0.0f);
    public static final Holder<ArmorMaterial> KETTLE_HELM =
            helmetOnly("kettle_helm", 160, 2, 9, 0.0f);
    public static final Holder<ArmorMaterial> PADDED_COIF =
            helmetOnly("padded_coif", 70, 1, 9, 0.0f);
    public static final Holder<ArmorMaterial> MAIL_COIF =
            helmetOnly("mail_coif", 120, 2, 10, 0.5f);
    public static final Holder<ArmorMaterial> HALFHELM =
            helmetOnly("halfhelm", 170, 2, 10, 0.5f);
    public static final Holder<ArmorMaterial> BASCINET =
            helmetOnly("bascinet", 200, 3, 10, 1.0f);
    public static final Holder<ArmorMaterial> GREATHELM_FLAT =
            helmetOnly("greathelm_flat", 230, 3, 10, 1.0f);
    public static final Holder<ArmorMaterial> GREATHELM_ROUNDED =
            helmetOnly("greathelm_rounded", 250, 4, 10, 1.5f);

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
    public static final Holder<ArmorMaterial> HAUBERK =
            chestOnly("hauberk", 18, 5, 10, 0.5f, SoundEvents.ARMOR_EQUIP_CHAIN);
    /** Plates riveted between cloth/leather layers: best of the three. */
    public static final Holder<ArmorMaterial> BRIGANDINE =
            chestOnly("brigandine", 22, 6, 9, 0.5f, SoundEvents.ARMOR_EQUIP_IRON);
    /** Quilted boiled leather (northern style): between the gambeson and the hauberk. */
    public static final Holder<ArmorMaterial> BOILED_LEATHER_JERKIN =
            chestOnly("boiled_leather_jerkin", 14, 4, 12, 0.0f, SoundEvents.ARMOR_EQUIP_LEATHER);

    /**
     * Single-piece materials for the leggings / boots slots (wool breeches, leather boots). Durability is the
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

    /** Plain woven wool legwear: very light protection, cheap. Worn in the leggings slot. */
    public static final Holder<ArmorMaterial> WOOL_BREECHES =
            singlePiece("wool_breeches", 10, ArmorType.LEGGINGS, 1, 12, 0.0f, SoundEvents.ARMOR_EQUIP_LEATHER);
    /** Leather smithing apron (clothing, not armor): worn in the chestplate slot, protects almost nothing. */
    public static final Holder<ArmorMaterial> SMITHING_APRON =
            chestOnly("smithing_apron", 6, 1, 12, 0.0f, SoundEvents.ARMOR_EQUIP_LEATHER);
    /** Plain leather boots. Worn in the boots slot. */
    public static final Holder<ArmorMaterial> LEATHER_BOOTS =
            singlePiece("leather_boots", 8, ArmorType.BOOTS, 1, 12, 0.0f, SoundEvents.ARMOR_EQUIP_LEATHER);

    /** Modular plate pieces (net.got.plate), each worn in its own slot. Durability is the base value x16. */
    public static final Holder<ArmorMaterial> GORGET =
            chestOnly("gorget", 14, 1, 9, 0.0f, SoundEvents.ARMOR_EQUIP_IRON);
    public static final Holder<ArmorMaterial> SPAULDERS =
            chestOnly("spaulders", 18, 2, 9, 0.0f, SoundEvents.ARMOR_EQUIP_IRON);
    public static final Holder<ArmorMaterial> VAMBRACES =
            chestOnly("vambraces", 16, 1, 9, 0.0f, SoundEvents.ARMOR_EQUIP_IRON);
    public static final Holder<ArmorMaterial> BREASTPLATE =
            chestOnly("breastplate", 30, 5, 9, 0.5f, SoundEvents.ARMOR_EQUIP_IRON);
    public static final Holder<ArmorMaterial> CUISSES =
            chestOnly("cuisses", 22, 3, 9, 0.0f, SoundEvents.ARMOR_EQUIP_IRON);
}
