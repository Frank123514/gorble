package net.got.event.entity.npc.smallfolk;

import net.got.event.entity.npc.data.GenderProvider;
import net.got.event.entity.npc.data.name.NameGenerator;
import net.got.event.entity.npc.data.name.NpcNames;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;

public class NorthmanEntity extends SmallfolkEntity {

    /**
     * Variants no longer pick a texture -- skins are combined from parts when the NPC is rendered (see
     * GeneratedSkins). The counts only decide the gender split and which variant is the beggar (the last male one).
     */
    public static final int MALE_VARIANT_COUNT   = 16;

    public static final int FEMALE_VARIANT_COUNT = 16;

    /** Only used if the skin parts fail to load (vanilla Steve, so the NPC is at least visible). */
    private static final Identifier FALLBACK = Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png");

    public static final Identifier[] MALE_TEXTURES   = { FALLBACK };

    public static final Identifier[] FEMALE_TEXTURES = { FALLBACK };

    public NorthmanEntity(EntityType<? extends NorthmanEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected boolean eggSpawnsChildren() { return true; }

    @Override
    public boolean usesGeneratedSkin() { return true; }

    @Override
    protected GenderProvider getGenderProvider() { return GenderProvider.MALE_OR_FEMALE; }

    @Override
    protected NameGenerator getNameGenerator() { return NpcNames.NORTHMAN; }

    @Override
    public int getVariantsPerGender() { return MALE_VARIANT_COUNT; }

    @Override
    public int getFemaleVariantsPerGender() { return FEMALE_VARIANT_COUNT; }


    @Override
    public String getRegionId() { return "north"; }

    @Override
    protected net.got.event.entity.npc.data.NpcRank skilledRank() {
        return net.got.event.entity.npc.data.NpcRank.HEAVY_CAVALRY;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return SmallfolkEntity.createAttributes();
    }
}
