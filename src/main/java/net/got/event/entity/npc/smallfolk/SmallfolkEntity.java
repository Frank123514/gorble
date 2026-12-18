package net.got.event.entity.npc.smallfolk;

import net.got.event.entity.npc.NpcDialogue;
import net.got.event.entity.npc.NpcSpeechBank;
import net.got.event.entity.npc.NpcTalkAnimations;
import net.got.event.entity.npc.NpcGender;
import net.got.event.entity.npc.NpcInventory;
import net.got.event.entity.npc.ShepherdAttachments;
import net.got.event.entity.npc.data.GenderProvider;
import net.got.event.entity.npc.data.NpcOccupation;
import net.got.event.entity.npc.data.NpcPersonality;
import net.got.event.entity.npc.data.NpcRank;
import net.got.event.entity.npc.data.name.NameGenerator;
import net.got.event.entity.npc.goal.GotHurtByTargetGoal;
import net.got.event.entity.npc.goal.GotMeleeAttackGoal;
import net.got.event.entity.npc.goal.HomeStrollGoal;
import net.got.event.entity.npc.goal.LeaveUpperFloorGoal;
import net.got.event.entity.npc.goal.SleepInBedGoal;
import net.got.event.entity.npc.goal.NearestTargetGoal;
import net.got.network.OpenInteractScreenPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

public abstract class SmallfolkEntity extends PathfinderMob {

    protected static final EntityDataAccessor<Byte>    DATA_GENDER   =
            SynchedEntityData.defineId(SmallfolkEntity.class, EntityDataSerializers.BYTE);
    protected static final EntityDataAccessor<Integer> DATA_VARIANT  =
            SynchedEntityData.defineId(SmallfolkEntity.class, EntityDataSerializers.INT);
    protected static final EntityDataAccessor<String>  DATA_NPC_NAME =
            SynchedEntityData.defineId(SmallfolkEntity.class, EntityDataSerializers.STRING);
    protected static final EntityDataAccessor<Boolean> DATA_TALKING  =
            SynchedEntityData.defineId(SmallfolkEntity.class, EntityDataSerializers.BOOLEAN);
    
    protected static final EntityDataAccessor<Float>   DATA_TALK_HEAD_YAW   =
            SynchedEntityData.defineId(SmallfolkEntity.class, EntityDataSerializers.FLOAT);
    protected static final EntityDataAccessor<Float>   DATA_TALK_HEAD_PITCH =
            SynchedEntityData.defineId(SmallfolkEntity.class, EntityDataSerializers.FLOAT);
    protected static final EntityDataAccessor<Float>   DATA_TALK_GESTURE    =
            SynchedEntityData.defineId(SmallfolkEntity.class, EntityDataSerializers.FLOAT);
    
    protected static final EntityDataAccessor<String>  DATA_DIALOGUE_LINE   =
            SynchedEntityData.defineId(SmallfolkEntity.class, EntityDataSerializers.STRING);
    
    protected static final EntityDataAccessor<String>  DATA_OCCUPATION      =
            SynchedEntityData.defineId(SmallfolkEntity.class, EntityDataSerializers.STRING);

    /** Rank / station (peasant, levy, man-at-arms, cavalryman, knight). See {@link NpcRank}. */
    /** age in years, from the calendar (birth year is saved on the server); synced so the client can grey / recede the hair */
    protected static final EntityDataAccessor<Integer> DATA_AGE             =
            SynchedEntityData.defineId(SmallfolkEntity.class, EntityDataSerializers.INT);
    protected static final EntityDataAccessor<String>  DATA_RANK            =
            SynchedEntityData.defineId(SmallfolkEntity.class, EntityDataSerializers.STRING);

    private NpcPersonality personality = NpcPersonality.FRIENDLY;
    private final NpcTalkAnimations talkAnimations = new NpcTalkAnimations(this);
    
    private int speechCooldown;
    private static final int SPEECH_INTERVAL = 40;

    protected int talkTimer;
    private static final int TALK_DURATION = 80;

    private @Nullable Player talkingPlayer;
    private long barterCooldownUntilTick;

    private NpcOccupation occupation = NpcOccupation.NONE;

    private final NpcInventory npcInventory = new NpcInventory();

    /** The structure this NPC spawned in (null for NPCs that wander freely). They stay around it and sleep there. */
    private @Nullable BlockPos home;
    private static final int HOME_RADIUS_BUSINESS = 6;
    private static final int HOME_RADIUS_DEFAULT  = 14;
    private static final int HOME_RADIUS_BEGGAR   = 20;

    private static final int NO_BIRTH_YEAR = Integer.MIN_VALUE;
    /** Calendar year (AC) this NPC was born in; rolled on the first server tick for NPCs that have none (new or old saves). */
    private int birthYear = NO_BIRTH_YEAR;

    /** True when the rank came from saved data / a spawn egg's entity_data, so spawning must not re-roll it. */
    private boolean rankFromData;
    /** The no-female-fighters rule is enforced once on the first server tick (covers saved NPCs). */
    private boolean femaleRuleChecked;

    protected SmallfolkEntity(EntityType<? extends SmallfolkEntity> type, Level level) {
        super(type, level);
        if (getNavigation() instanceof GroundPathNavigation nav) nav.setCanOpenDoors(true);
    }

    // ── Age ───────────────────────────────────────────────────────────────────

    /** Age in years by the mod's calendar. */
    public int getNpcAge() { return entityData.get(DATA_AGE); }

    /** Makes this NPC {@code years} old right now (server side); the birth year follows from the calendar. */
    public void setNpcAge(int years) {
        if (level() instanceof ServerLevel sl) {
            birthYear = net.got.calendar.Calendar.get(sl).getYear() - Math.max(0, years);
            updateAge(sl);
        }
    }

    /** Adults of every age: mostly 16-59, a good number of old folk. Beggars skew older. */
    protected int rollAge() {
        float f = random.nextFloat();
        int age = f < 0.28f ? 16 + random.nextInt(14)
                : f < 0.58f ? 30 + random.nextInt(15)
                : f < 0.82f ? 45 + random.nextInt(15)
                : 60 + random.nextInt(20);
        if (isBeggar()) age = Math.min(80, age + 8 + random.nextInt(8));
        return age;
    }

    private void updateAge(ServerLevel sl) {
        int year = net.got.calendar.Calendar.get(sl).getYear();
        if (birthYear == NO_BIRTH_YEAR) birthYear = year - rollAge();
        int age = Math.max(0, year - birthYear);
        if (age != getNpcAge()) entityData.set(DATA_AGE, age);
    }

    // ── Home / night ──────────────────────────────────────────────────────────

    public @Nullable BlockPos getHome() { return home; }

    public void setHome(@Nullable BlockPos pos) { this.home = pos; }

    /** How far from home this NPC strolls: shop and trade owners stay close, beggars roam the streets. */
    public int getHomeRadius() {
        if (isBeggar()) return HOME_RADIUS_BEGGAR;
        return getOccupation().isBusiness() ? HOME_RADIUS_BUSINESS : HOME_RADIUS_DEFAULT;
    }

    /** Bedtime: from sunset (12000) until just before dawn (23500). */
    public static boolean isNight(Level level) {
        long t = level.getDayTime() % 24000L;
        return t >= 12000L && t < 23500L;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.15)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 35.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.0);
    }

    public static <T extends SmallfolkEntity> boolean checkSpawnRules(
            EntityType<T> type, ServerLevelAccessor level,
            EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        return Mob.checkMobSpawnRules(type, level, reason, pos, random);
    }

    public static boolean defaultSpawnRules(
            EntityType<? extends Mob> type, ServerLevelAccessor level,
            EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        return Mob.checkMobSpawnRules(type, level, reason, pos, random);
    }

    @Override
    public HumanoidArm getMainArm() {
        return HumanoidArm.RIGHT;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_GENDER,   (byte) 0);
        builder.define(DATA_VARIANT,  0);
        builder.define(DATA_NPC_NAME, "");
        builder.define(DATA_TALKING,  false);
        builder.define(DATA_TALK_HEAD_YAW,   0f);
        builder.define(DATA_TALK_HEAD_PITCH, 0f);
        builder.define(DATA_TALK_GESTURE,    0f);
        builder.define(DATA_DIALOGUE_LINE,   "");
        builder.define(DATA_OCCUPATION,      NpcOccupation.NONE.id);
        builder.define(DATA_RANK,            NpcRank.PEASANT.id);
        builder.define(DATA_AGE,             30);
    }

    protected GenderProvider getGenderProvider() {
        return GenderProvider.MALE_OR_FEMALE;
    }

    public NpcGender getGender() {
        return NpcGender.fromByte(entityData.get(DATA_GENDER));
    }

    public boolean isMale()   { return getGender() == NpcGender.MALE; }
    public boolean isFemale() { return getGender() == NpcGender.FEMALE; }

    protected void setGender(NpcGender g) {
        entityData.set(DATA_GENDER, g.toByte());
    }

    protected NameGenerator getNameGenerator() {
        return NameGenerator.NAMELESS;
    }

    public String getNpcName() { return entityData.get(DATA_NPC_NAME); }

    protected void setNpcName(String name) { entityData.set(DATA_NPC_NAME, name); }

    @Override
    public @Nullable Component getCustomName() {
        String personal = getNpcName();
        if (personal == null || personal.isEmpty()) return null;

        if (!isCivilian()) {
            NpcRank rank = getRank();
            if (rank.isPrefixTitle()) {
                return Component.translatable("entity.got.npc.named_knight",
                        Component.literal(rank.title),
                        Component.literal(personal));
            }
            return Component.translatable("entity.got.npc.named_military",
                    Component.literal(personal),
                    Component.literal(rank.title));
        }

        if (isBeggar()) {
            return Component.translatable("entity.got.npc.named_military",
                    Component.literal(personal),
                    Component.literal("Beggar"));
        }

        NpcOccupation occ = getOccupation();
        if (occ.isEmployed()) {
            return Component.translatable("entity.got.npc.named_with_occupation",
                    Component.literal(occ.label),
                    Component.literal(personal),
                    Component.translatable(getType().getDescriptionId()));
        }
        return Component.translatable("entity.got.npc.named",
                Component.literal(personal),
                Component.translatable(getType().getDescriptionId()));
    }

    public @Nullable String getMilitaryTitle() { return isCivilian() ? null : getRank().title; }

    @Override
    public boolean isCustomNameVisible() {
        String personal = getNpcName();
        return personal != null && !personal.isEmpty();
    }

    public NpcPersonality getPersonality() { return personality; }

    public NpcTalkAnimations getTalkAnimations() { return talkAnimations; }

    public boolean isTalking() { return entityData.get(DATA_TALKING); }

    private void setTalking(boolean b) { entityData.set(DATA_TALKING, b); }

    public void startTalkingTo(Player player) {
        if (!level().isClientSide()) {
            setTalking(true);
            talkTimer = 1200;
            talkingPlayer = player;
            String line = NpcDialogue.greetingFor(getOccupation(), isBeggar(), getRandom());
            entityData.set(DATA_DIALOGUE_LINE, line);
            getNavigation().stop();
            setDeltaMovement(0.0, Math.min(0.0, getDeltaMovement().y), 0.0);
            faceTalkingPlayer(1.0f);
        }
    }

    public boolean isBarterOnCooldown() {
        return level().getGameTime() < barterCooldownUntilTick;
    }

    public int getRemainingBarterCooldownSeconds() {
        long rem = barterCooldownUntilTick - level().getGameTime();
        return rem > 0 ? (int) Math.ceil(rem / 20.0) : 0;
    }

    public void triggerBarterCooldown(int ticks) {
        barterCooldownUntilTick = level().getGameTime() + Math.max(0, ticks);
    }

    public @Nullable Player getTalkingPlayer() {
        return talkingPlayer;
    }

    private void faceTalkingPlayer(float lerpFactor) {
        if (talkingPlayer == null || !talkingPlayer.isAlive()) return;
        double dx = talkingPlayer.getX() - getX();
        double dy = talkingPlayer.getEyeY() - getEyeY();
        double dz = talkingPlayer.getZ() - getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float targetYaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
        float targetPitch = (float) (-(Mth.atan2(dy, horiz) * (180.0 / Math.PI)));

        float nextYaw = lerpFactor >= 1.0f ? targetYaw : Mth.rotLerp(lerpFactor, getYRot(), targetYaw);
        float nextBody = lerpFactor >= 1.0f ? targetYaw : Mth.rotLerp(lerpFactor, yBodyRot, targetYaw);
        float nextHead = lerpFactor >= 1.0f ? targetYaw : Mth.rotLerp(lerpFactor, yHeadRot, targetYaw);
        float nextPitch = lerpFactor >= 1.0f ? Mth.clamp(targetPitch, -40f, 40f)
                : Mth.lerp(lerpFactor, getXRot(), Mth.clamp(targetPitch, -40f, 40f));

        setYRot(nextYaw);
        yRotO = nextYaw;
        yBodyRot = nextBody;
        yBodyRotO = nextBody;
        yHeadRot = nextHead;
        yHeadRotO = nextHead;
        setXRot(nextPitch);
        xRotO = nextPitch;
        getLookControl().setLookAt(talkingPlayer.getX(), talkingPlayer.getEyeY(), talkingPlayer.getZ(), 45f, 45f);
    }

    public void extendTalkTimer(int ticks) {
        if (!level().isClientSide()) {
            if (!isTalking()) setTalking(true);
            if (talkTimer < ticks) talkTimer = ticks;
            getNavigation().stop();
        }
    }

    protected boolean shouldHaveOccupation() {
        return isCivilian();
    }

    public void stopTalking() {
        if (!level().isClientSide()) {
            setTalking(false);
            talkingPlayer = null;
            entityData.set(DATA_DIALOGUE_LINE, "");
        }
    }

    @Override
    public boolean isPushable() {
        return !isTalking() && super.isPushable();
    }

    protected NpcSpeechBank getSpeechBank() {
        return NpcSpeechBank.SMALLFOLK_CIVILIAN;
    }

    public String getCurrentDialogueLine() {
        return entityData.get(DATA_DIALOGUE_LINE);
    }

    public NpcOccupation getOccupation() {
        return NpcOccupation.fromString(entityData.get(DATA_OCCUPATION));
    }

    public void setOccupation(NpcOccupation o) {
        occupation = o;
        entityData.set(DATA_OCCUPATION, o.id);
        applyOccupationGear();
    }

    /**
     * Work gear that goes with the occupation. A smith wears the smithing apron (chestplate slot) and
     * carries a smithing hammer (main hand); someone who stops being a smith loses both again. Only fills
     * EMPTY slots, so anything else the NPC already holds or wears is left alone, and it is safe to call
     * repeatedly (spawn, loading a saved NPC, a later hire). Server side only.
     */
    protected void applyOccupationGear() {
        if (level().isClientSide()) return;

        ItemStack chest = getItemBySlot(EquipmentSlot.CHEST);
        ItemStack hand  = getItemBySlot(EquipmentSlot.MAINHAND);

        if (occupation == NpcOccupation.SMITH) {
            if (chest.isEmpty()) setChestplate(new ItemStack(net.got.init.ModItems.SMITHING_APRON.get()));
            if (hand.isEmpty())  setMainhandItem(new ItemStack(net.got.init.ModItems.SMITHING_HAMMER.get()));
        } else {
            if (chest.is(net.got.init.ModItems.SMITHING_APRON.get())) setChestplate(ItemStack.EMPTY);
            if (hand.is(net.got.init.ModItems.SMITHING_HAMMER.get())) setMainhandItem(ItemStack.EMPTY);
        }
    }

    public NpcInventory getNpcInventory() {
        return npcInventory;
    }

    public int getVariantsPerGender() { return 1; }

    /** How many female skins this NPC type has; defaults to the male count. */
    public int getFemaleVariantsPerGender() { return getVariantsPerGender(); }

    public int getVariant() { return entityData.get(DATA_VARIANT); }

    /**
     * True if this NPC type builds its skin live from cut-out parts (hair, beard, shirt, ...) when it is rendered,
     * instead of picking a pre-made PNG by variant. The look is derived from the entity UUID.
     */
    public boolean usesGeneratedSkin() { return false; }

    // ── Beggar ────────────────────────────────────────────────────────────────

    /** Chance that a freshly spawned male civilian is a beggar. */
    protected static final float BEGGAR_CHANCE = 0.06F;

    /**
     * Whether this NPC type has a beggar skin. It is always the LAST male skin (male_16), which is reserved for
     * beggars: ordinary men never roll it.
     */
    protected boolean hasBeggarSkin() { return getVariantsPerGender() > 1; }

    /** A beggar is a man wearing the beggar skin (the last male variant). */
    public boolean isBeggar() {
        return hasBeggarSkin() && isMale() && getVariant() == getVariantsPerGender() - 1;
    }

    protected void setVariant(int v) { entityData.set(DATA_VARIANT, v); }

    public boolean isCivilian() { return getRank().civilian; }

    // ── Rank ──────────────────────────────────────────────────────────────────

    public NpcRank getRank() { return NpcRank.fromString(entityData.get(DATA_RANK)); }

    /** Rank to give a freshly spawned NPC of this region. Regions may override to shift the mix. */
    protected NpcRank rollRank(RandomSource rand) { return NpcRank.roll(rand, skilledRank()); }

    /** The skilled-fighter flavour of this region (knight, heavy cavalry, reaver...). Regions override this. */
    protected NpcRank skilledRank() { return NpcRank.KNIGHT; }

    /** Region id used to pick the armor loadout, e.g. {@code "north"}. Regions override this. */
    public String getRegionId() { return ""; }

    /**
     * Changes rank: title, stats and behaviour follow. Does not touch gear or occupation
     * (spawning handles those), so it is safe to call when loading saved data.
     */
    public void setRank(NpcRank rank) {
        NpcRank previous = getRank();
        entityData.set(DATA_RANK, rank.id);
        if (level().isClientSide()) return;

        applyRankAttributes(rank);
        if (getHealth() > getMaxHealth()) setHealth(getMaxHealth());

        if (previous != rank) {
            goalSelector.removeAllGoals(g -> true);
            targetSelector.removeAllGoals(g -> true);
            registerGoals();
        }
    }

    private void applyRankAttributes(NpcRank rank) {
        setBase(Attributes.MAX_HEALTH,     rank.maxHealth);
        setBase(Attributes.ATTACK_DAMAGE,  rank.attackDamage);
        setBase(Attributes.ARMOR,          rank.armor);
        setBase(Attributes.MOVEMENT_SPEED, rank.speed);
    }

    private void setBase(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, double value) {
        AttributeInstance inst = getAttribute(attr);
        if (inst != null) inst.setBaseValue(value);
    }

    /** Weapon + armor for the current rank and region. Called once, at spawn. */
    protected void equipForRank(NpcRank rank) {
        Item[] weapons = rank.weapons();
        if (weapons.length > 0) {
            setMainhandItem(new ItemStack(weapons[random.nextInt(weapons.length)]));
        }
        net.got.event.entity.npc.data.NpcLoadout.apply(this, rank, getRegionId(), random);
        if (wearsBoots()) {
            setBoots(new ItemStack(net.got.init.ModItems.LEATHER_BOOTS.get()));
        }
        applyOccupationGear();   // the occupation is rolled before the rank gear, which may have replaced the main hand
    }

    /** Every NPC wears the got leather boots, except beggars (barefoot). Subclasses may override this. */
    protected boolean wearsBoots() { return !isBeggar(); }

    /** A woman is always a civilian: never a levy, man-at-arms or skilled fighter of any kind. */
    private boolean femaleMayHoldRank(NpcRank rank) {
        return rank.civilian;
    }

    /** Safety net for saved / hand-edited NPCs: a woman with a fighting rank goes back to being smallfolk. */
    private void enforceNoFemaleFighters() {
        if (!isFemale() || femaleMayHoldRank(getRank())) return;
        setRank(NpcRank.PEASANT);
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
        net.got.gambeson.GambesonSlotData.set(this, ItemStack.EMPTY);
        net.got.hauberk.HauberkSlotData.set(this, ItemStack.EMPTY);
        net.got.brigandine.BrigandineSlotData.set(this, ItemStack.EMPTY);
        net.got.coif.CoifSlotData.set(this, ItemStack.EMPTY);
        net.got.cloak.CloakSlotData.set(this, ItemStack.EMPTY);
        for (net.got.plate.PlatePiece piece : net.got.plate.PlatePiece.values()) {
            net.got.plate.PlateSlotData.set(this, piece, ItemStack.EMPTY);
        }
        if (shouldHaveOccupation()) {
            NpcOccupation[] pool = NpcOccupation.HIREABLE_FEMALE;
            setOccupation(pool[random.nextInt(pool.length)]);
        }
    }

    private void trySpawnMounted(ServerLevel serverLevel) {
        Horse horse = EntityType.HORSE.create(serverLevel, EntitySpawnReason.MOB_SUMMONED);
        if (horse == null) return;
        horse.snapTo(getX(), getY(), getZ(), getYRot(), 0f);
        horse.setTamed(true);
        horse.setOwner(this);
        horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(net.minecraft.world.item.Items.SADDLE));
        if (serverLevel.tryAddFreshEntityWithPassengers(horse)) startRiding(horse, true, true);
    }

    /**
     * Spawn group data for structure-placed smallfolk that need a deterministic civilian role
     * (e.g. Baker, Smith, Farmer, Farmhand, Barkeep, Brewer, Crofter) or Beggar appearance.
     */
    public static final class RoleSpawnData implements SpawnGroupData {
        public final NpcOccupation occupation;
        public final boolean beggar;

        private RoleSpawnData(NpcOccupation occupation, boolean beggar) {
            this.occupation = occupation;
            this.beggar = beggar;
        }

        public static RoleSpawnData occupation(NpcOccupation occupation) {
            return new RoleSpawnData(occupation, false);
        }

        public static RoleSpawnData beggar() {
            return new RoleSpawnData(NpcOccupation.NONE, true);
        }
    }

    protected void assignIdentityFromRandom(RandomSource rand) {
        NpcRank rank = getRank();
        boolean male = !femaleMayHoldRank(rank)      // fighters are always male
                || (rank.femaleChance >= 0f
                    ? rand.nextFloat() >= rank.femaleChance
                    : getGenderProvider().isMale(rand));
        boolean beggar = male && hasBeggarSkin() && rank.civilian && rand.nextFloat() < BEGGAR_CHANCE;
        NpcOccupation occ = NpcOccupation.NONE;
        if (shouldHaveOccupation() && !beggar) {
            NpcOccupation[] pool = male
                    ? NpcOccupation.HIREABLE
                    : NpcOccupation.HIREABLE_FEMALE;
            occ = pool[rand.nextInt(pool.length)];
        }
        applyIdentity(rand, male, beggar, occ);
    }

    private void applyIdentity(RandomSource rand, boolean male, boolean beggar, NpcOccupation occ) {
        setGender(male ? NpcGender.MALE : NpcGender.FEMALE);

        int vpg = getVariantsPerGender();
        boolean beggarSkin = hasBeggarSkin();
        int variant;
        if (!male) {
            variant = vpg + rand.nextInt(Math.max(1, getFemaleVariantsPerGender()));
        } else if (beggar && beggarSkin) {
            variant = vpg - 1;                                           // the beggar skin
        } else {
            variant = rand.nextInt(Math.max(1, beggarSkin ? vpg - 1 : vpg)); // everyone else skips it
        }
        setVariant(variant);

        setNpcName(getNameGenerator().generateName(rand, male));
        personality = NpcPersonality.random(rand);
        setOccupation(occ);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        EntitySpawnReason reason, @Nullable SpawnGroupData groupData) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, groupData);

        if (groupData instanceof RoleSpawnData role) {
            setRank(NpcRank.PEASANT);
            boolean male = role.beggar
                    || role.occupation.maleOnly
                    || getGenderProvider().isMale(random);
            NpcOccupation occ = role.beggar ? NpcOccupation.NONE : role.occupation;
            applyIdentity(random, male, role.beggar, occ);
            setHealth(getMaxHealth());
            equipForRank(NpcRank.PEASANT);
            setPersistenceRequired();
            return result;
        }

        // Rank first: gender, occupation, stats and gear all depend on it.
        if (!rankFromData) setRank(rollRank(random));
        NpcRank rank = getRank();

        assignIdentityFromRandom(random);
        setHealth(getMaxHealth());
        equipForRank(rank);

        if (level instanceof ServerLevel serverLevel
                && rank.horseChance > 0f
                && random.nextFloat() < rank.horseChance) {
            trySpawnMounted(serverLevel);
        }

        if (getOccupation() == NpcOccupation.SHEPHERD
                && reason != EntitySpawnReason.STRUCTURE
                && level.getBrightness(LightLayer.SKY, blockPosition()) >= 8) {
            spawnShepherdFlock(level, reason);
        }
        return result;
    }

    private void spawnShepherdFlock(ServerLevelAccessor level, EntitySpawnReason reason) {
        int sheepCount = 2 + random.nextInt(2);
        int goatCount  = 1 + random.nextInt(2);
        for (int i = 0; i < sheepCount; i++) {
            spawnFlockAnimal(level, reason, EntityType.SHEEP);
        }
        for (int i = 0; i < goatCount; i++) {
            spawnFlockAnimal(level, reason, EntityType.GOAT);
        }
    }

    private <T extends AgeableMob> void spawnFlockAnimal(
            ServerLevelAccessor level, EntitySpawnReason reason, EntityType<T> animalType) {
        int dx = random.nextInt(7) - 3;
        int dz = random.nextInt(7) - 3;
        if (dx == 0 && dz == 0) dx = 2;

        int x = getBlockX() + dx;
        int z = getBlockZ() + dz;
        if (level instanceof WorldGenRegion region
                && !region.hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) {
            x = getBlockX();
            z = getBlockZ();
        }

        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (y <= level.getMinY() || y >= level.getMaxY() - 2) {
            y = getBlockY();
        }

        T animal = animalType.create(level.getLevel(), reason);
        if (animal == null) return;

        animal.snapTo(x + 0.5, y, z + 0.5, random.nextFloat() * 360.0F, 0.0F);
        animal.finalizeSpawn(level, level.getCurrentDifficultyAt(new BlockPos(x, y, z)),
                reason, new AgeableMob.AgeableMobGroupData(false));
        ShepherdAttachments.setShepherd(animal, getUUID());
        level.addFreshEntity(animal);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide()) {
            if (!femaleRuleChecked) {
                femaleRuleChecked = true;
                enforceNoFemaleFighters();
            }
            if ((birthYear == NO_BIRTH_YEAR || tickCount % 200 == 0) && level() instanceof ServerLevel sl) {
                updateAge(sl);
            }
            talkAnimations.serverTick();
            if (speechCooldown < Integer.MAX_VALUE) speechCooldown++;

            if (isSleeping()) {
                // asleep: stay put, and get up at dawn (also covers NPCs that were saved asleep)
                getNavigation().stop();
                zza = 0f;
                xxa = 0f;
                yya = 0f;
                setJumping(false);
                if (!isNight(level()) || home == null) stopSleeping();
            }

            if (isTalking()) {
                if (talkingPlayer == null || !talkingPlayer.isAlive() || talkingPlayer.distanceToSqr(this) > 144.0) {
                    stopTalking();
                } else {
                    getNavigation().stop();
                    zza = 0f;
                    xxa = 0f;
                    yya = 0f;
                    setJumping(false);
                    setDeltaMovement(0.0, Math.min(0.0, getDeltaMovement().y), 0.0);
                    faceTalkingPlayer(0.45f);
                    if (talkTimer > 0) {
                        talkTimer--;
                    } else {
                        stopTalking();
                    }
                }
            }
        }
    }

    protected boolean canSpeakToPlayer() {
        return speechCooldown >= SPEECH_INTERVAL;
    }

    protected void markSpoken() { speechCooldown = 0; }

    @Override
    public void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putByte(NpcGender.NBT_KEY, getGender().toByte());
        output.putInt("Variant", getVariant());
        output.putString("NpcName", getNpcName());
        output.putString("Personality", personality.id);
        output.putString(NpcOccupation.NBT_KEY, occupation.id);
        output.putString(NpcRank.NBT_KEY, getRank().id);
        if (birthYear != NO_BIRTH_YEAR) output.putInt("BirthYear", birthYear);
        output.putInt("HasHome", home != null ? 1 : 0);
        if (home != null) {
            output.putInt("HomeX", home.getX());
            output.putInt("HomeY", home.getY());
            output.putInt("HomeZ", home.getZ());
        }
        npcInventory.save(output);
    }

    @Override
    public void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setGender(NpcGender.fromByte(input.getByteOr(NpcGender.NBT_KEY, (byte) 0)));
        setVariant(input.getIntOr("Variant", 0));
        setNpcName(input.getStringOr("NpcName", ""));
        personality = NpcPersonality.fromString(input.getStringOr("Personality", ""));
        birthYear = input.getIntOr("BirthYear", NO_BIRTH_YEAR);
        String savedRank = input.getStringOr(NpcRank.NBT_KEY, "");
        if (NpcRank.isValid(savedRank)) {
            rankFromData = true;
            setRank(NpcRank.fromString(savedRank));
        }
        if (isCivilian()) {
            setOccupation(NpcOccupation.fromString(input.getStringOr(NpcOccupation.NBT_KEY, "")));
        } else {
            setOccupation(NpcOccupation.NONE);
        }
        home = input.getIntOr("HasHome", 0) == 1
                ? new BlockPos(input.getIntOr("HomeX", 0), input.getIntOr("HomeY", 0), input.getIntOr("HomeZ", 0))
                : null;
        npcInventory.load(input);
    }

    /**
     * Goals depend on rank: peasants flee and wander, combat ranks fight back and hunt monsters.
     * Rebuilt by {@link #setRank} when the rank changes.
     */
    @Override
    protected void registerGoals() {
        NpcRank rank = getRank();
        goalSelector.addGoal(0, new FloatGoal(this));

        if (rank.civilian) {
            goalSelector.addGoal(1, new PanicGoal(this, 1.25));
            goalSelector.addGoal(2, new SleepInBedGoal(this));
            goalSelector.addGoal(3, new LeaveUpperFloorGoal(this));
            goalSelector.addGoal(4, new OpenDoorGoal(this, true));
            goalSelector.addGoal(5, new HomeStrollGoal(this, 1.0));
            goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f, 0.02f));
            goalSelector.addGoal(6, new LookAtPlayerGoal(this, SmallfolkEntity.class, 5.0f, 0.02f));
            goalSelector.addGoal(7, new RandomLookAroundGoal(this));
            return;
        }

        goalSelector.addGoal(2, new GotMeleeAttackGoal(this, rank == NpcRank.LEVY ? 1.3 : 1.4));
        goalSelector.addGoal(4, new OpenDoorGoal(this, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, rank == NpcRank.LEVY ? 1.0 : 0.9));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        targetSelector.addGoal(1, new GotHurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestTargetGoal<>(this, Monster.class, true));
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        // Shift + right click: no dialogue (e.g. to use an item on / near the NPC, or just click past them)
        if (player.isShiftKeyDown()) return InteractionResult.PASS;
        if (hand != InteractionHand.MAIN_HAND || !isAlive()) {
            return super.mobInteract(player, hand);
        }

        if (!level().isClientSide() && player instanceof ServerPlayer sp) {
            if (isSleeping()) stopSleeping();
            startTalkingTo(player);
            extendTalkTimer(600);
            String npcName = getNpcName().isEmpty()
                    ? getType().getDescription().getString() : getNpcName();
            String milTitle = isCivilian() ? "" : (getMilitaryTitle() != null ? getMilitaryTitle() : "");
            String occId = isBeggar() ? "beggar" : getOccupation().id;
            PacketDistributor.sendToPlayer(sp,
                    new OpenInteractScreenPayload(
                            getId(), occId, npcName, milTitle, getCurrentDialogueLine()));
        }
        return InteractionResult.SUCCESS;
    }

    protected void setMainhandItem(ItemStack stack) {
        setItemSlot(EquipmentSlot.MAINHAND, stack);
    }

    protected void setHelmet(ItemStack stack) {
        setItemSlot(EquipmentSlot.HEAD, stack);
    }

    protected void setChestplate(ItemStack stack) {
        setItemSlot(EquipmentSlot.CHEST, stack);
    }

    protected void setLeggings(ItemStack stack) {
        setItemSlot(EquipmentSlot.LEGS, stack);
    }

    protected void setBoots(ItemStack stack) {
        setItemSlot(EquipmentSlot.FEET, stack);
    }

    public void setTalkData(float headYaw, float headPitch, float gesture) {
        entityData.set(DATA_TALK_HEAD_YAW,   headYaw);
        entityData.set(DATA_TALK_HEAD_PITCH, headPitch);
        entityData.set(DATA_TALK_GESTURE,    gesture);
    }

    public float getTalkHeadYaw()   { return entityData.get(DATA_TALK_HEAD_YAW); }
    public float getTalkHeadPitch() { return entityData.get(DATA_TALK_HEAD_PITCH); }
    public float getTalkGesture()   { return entityData.get(DATA_TALK_GESTURE); }

    public void triggerAnim(String controllerName, String animName) {
        this.swing(InteractionHand.MAIN_HAND);
    }
}