package net.got.event.entity.npc.smallfolk;

import net.got.event.entity.npc.data.GenderProvider;
import net.got.event.entity.npc.data.NpcOccupation;
import net.got.event.entity.npc.data.NpcRank;
import net.got.event.entity.npc.data.name.NameGenerator;
import net.got.event.entity.npc.data.name.NpcNames;
import net.got.init.ModItems;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

/**
 * Free Folk NPC covering the generic Wildling Raider and every subculture from {@code Factions}.
 * All variants share one entity type and one spawn egg; {@link #getSubculture()} picks the tribe.
 */
public class FreefolkEntity extends SmallfolkEntity {

    protected static final EntityDataAccessor<String> DATA_SUBCULTURE =
            SynchedEntityData.defineId(FreefolkEntity.class, EntityDataSerializers.STRING);

    public static final int MALE_VARIANT_COUNT   = 16;
    public static final int FEMALE_VARIANT_COUNT = 16;

    /** Only used if the skin parts fail to load. */
    private static final Identifier FALLBACK = Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png");

    public static final Identifier[] MALE_TEXTURES   = { FALLBACK };
    public static final Identifier[] FEMALE_TEXTURES = { FALLBACK };

    private boolean subcultureFromData;

    // ---- Wildling swords ----
    /** Chance that a Wildling raider carries a looted sword, and that such a sword is iron rather than steel. */
    private static final float WILDLING_SWORD = 0.20F;
    private static final float WILDLING_SWORD_IRON = 0.75F;

    // ---- Thenn sidearm ----
    /** Chance the sidearm is a stone axe; otherwise it is a bronze shortsword or bronze axe, 50/50. */
    private static final float THENN_STONE_AXE = 0.07F;
    /** The sidearm is drawn once the target is within this many blocks. */
    private static final double DRAW_SIDEARM_RANGE = 4.0;

    /** Whichever of spear / sidearm is NOT in the main hand right now. Empty for everyone but Thenn fighters. */
    private ItemStack stowedWeapon = ItemStack.EMPTY;
    private boolean sidearmDrawn;

    public FreefolkEntity(EntityType<? extends FreefolkEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SUBCULTURE, FreefolkSubculture.WILDLING_RAIDER.id);
    }

    public FreefolkSubculture getSubculture() {
        return FreefolkSubculture.fromId(entityData.get(DATA_SUBCULTURE));
    }

    public void setSubculture(FreefolkSubculture subculture) {
        entityData.set(DATA_SUBCULTURE, (subculture != null ? subculture : FreefolkSubculture.WILDLING_RAIDER).id);
    }

    @Override
    public boolean usesGeneratedSkin() { return true; }

    @Override
    public boolean usesFreefolkClothes() { return true; }

    @Override
    public boolean isBarefootSkin() {
        return isBeggar() || getSubculture() == FreefolkSubculture.HORNFOOT;
    }

    @Override
    protected boolean hasBeggarSkin() { return false; }

    @Override
    protected boolean wearsBoots() {
        return !isBeggar() && getSubculture() != FreefolkSubculture.HORNFOOT;
    }

    @Override
    protected net.minecraft.world.item.Item bootsItem() { return net.got.init.ModItems.FUR_BOOTS.get(); }

    @Override
    protected GenderProvider getGenderProvider() { return GenderProvider.MALE_OR_FEMALE; }

    @Override
    protected NameGenerator getNameGenerator() { return NpcNames.FREEFOLK; }

    @Override
    public int getVariantsPerGender() { return MALE_VARIANT_COUNT; }

    @Override
    public int getFemaleVariantsPerGender() { return FEMALE_VARIANT_COUNT; }

    @Override
    public String getRegionId() { return getSubculture().id; }

    /**
     * Thenns: warrior, lawkeeper, magnar, or a villager with a trade.
     * Everyone else: raider, spearwife, or a villager.
     */
    @Override
    protected NpcRank rollRank(RandomSource rand) {
        float r = rand.nextFloat();
        if (getSubculture() == FreefolkSubculture.THENN) {
            if (r < 0.02F) return NpcRank.MAGNAR;
            if (r < 0.09F) return NpcRank.LAWKEEPER;
            if (r < 0.30F) return NpcRank.WARRIOR;
            return NpcRank.PEASANT;
        }
        if (r < 0.25F) return NpcRank.RAIDER;
        if (r < 0.40F) return NpcRank.SPEARWIFE;
        return NpcRank.PEASANT;
    }

    /** Thenn men are miners, smiths or farmers. Other villagers have no role, bar the odd bard. */
    @Override
    protected NpcOccupation rollOccupation(RandomSource rand, boolean male) {
        if (getSubculture() == FreefolkSubculture.THENN) {
            if (!male) return NpcOccupation.NONE;
            NpcOccupation[] pool = { NpcOccupation.MINER, NpcOccupation.SMITH, NpcOccupation.FARMER };
            return pool[rand.nextInt(pool.length)];
        }
        return rand.nextFloat() < 0.08F ? NpcOccupation.BARD : NpcOccupation.NONE;
    }

    @Override
    protected void equipForRank(NpcRank rank) {
        super.equipForRank(rank);
        if (getSubculture() == FreefolkSubculture.WILDLING_RAIDER && rank == NpcRank.RAIDER
                && random.nextFloat() < WILDLING_SWORD) {
            setMainhandItem(rollLootedSword());
        }
        boolean thennFighter = getSubculture() == FreefolkSubculture.THENN
                && (rank == NpcRank.WARRIOR || rank == NpcRank.LAWKEEPER || rank == NpcRank.MAGNAR);
        stowedWeapon = thennFighter ? rollSidearm() : ItemStack.EMPTY;
        sidearmDrawn = false;
        syncHipWeapon();
    }

    private ItemStack rollLootedSword() {
        boolean iron = random.nextFloat() < WILDLING_SWORD_IRON;
        boolean shortsword = random.nextBoolean();
        if (iron) {
            return new ItemStack(shortsword ? ModItems.IRON_SHORTSWORD_CROSSGUARD_POMMEL.get()
                                            : ModItems.IRON_LONGSWORD_CROSSGUARD_POMMEL.get());
        }
        return new ItemStack(shortsword ? ModItems.STEEL_SHORTSWORD_CROSSGUARD_POMMEL.get()
                                        : ModItems.STEEL_LONGSWORD_CROSSGUARD_POMMEL.get());
    }

    private ItemStack rollSidearm() {
        if (random.nextFloat() < THENN_STONE_AXE) return new ItemStack(Items.STONE_AXE);
        return new ItemStack(random.nextBoolean()
                ? ModItems.BRONZE_SHORTSWORD_CROSSGUARD_POMMEL.get()
                : ModItems.BRONZE_AXE.get());
    }

    /** Carry the spear, draw the sidearm when an enemy gets close, sheathe it once the fight is over. */
    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide() || !isAlive()) return;
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            if (sidearmDrawn) swapWeapons();
        } else if (!sidearmDrawn && !stowedWeapon.isEmpty()
                && distanceToSqr(target) <= DRAW_SIDEARM_RANGE * DRAW_SIDEARM_RANGE) {
            swapWeapons();
        }
    }

    private void swapWeapons() {
        ItemStack held = getMainHandItem();
        setMainhandItem(stowedWeapon);
        stowedWeapon = held;
        sidearmDrawn = !sidearmDrawn;
        syncHipWeapon();
    }

    /** While the sidearm is drawn the stowed item is the spear, which does not hang on the leg. */
    private void syncHipWeapon() {
        setHipWeapon(sidearmDrawn ? ItemStack.EMPTY : stowedWeapon);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        EntitySpawnReason reason, @Nullable SpawnGroupData groupData) {
        if (!subcultureFromData) {
            setSubculture(FreefolkSubculture.random(random));
        }
        return super.finalizeSpawn(level, difficulty, reason, groupData);
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString(FreefolkSubculture.NBT_KEY, getSubculture().id);
        output.store("StowedWeapon", ItemStack.OPTIONAL_CODEC, stowedWeapon);
        output.putBoolean("SidearmDrawn", sidearmDrawn);
    }

    @Override
    public void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        stowedWeapon = input.read("StowedWeapon", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        sidearmDrawn = input.getBooleanOr("SidearmDrawn", false);
        syncHipWeapon();
        String saved = input.getStringOr(FreefolkSubculture.NBT_KEY, "");
        if (FreefolkSubculture.isValid(saved)) {
            subcultureFromData = true;
            setSubculture(FreefolkSubculture.fromId(saved));
        }
        // Free Folk saved before fur boots existed swap their leather pair for them
        if (wearsBoots() && getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET)
                .is(net.got.init.ModItems.LEATHER_BOOTS.get())) {
            setBoots(new net.minecraft.world.item.ItemStack(bootsItem()));
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return SmallfolkEntity.createAttributes();
    }
}
