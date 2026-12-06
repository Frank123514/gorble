package net.got.event.entity.stag;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;

public class StagEntity extends Animal {

    private static final EntityDataAccessor<Integer> DATA_VARIANT =
            SynchedEntityData.defineId(StagEntity.class, EntityDataSerializers.INT);

    // ---- client-only animation state (ticked in tick(), interpolated with partialTick) ----
    private static final float WALK_RAD_PER_BLOCK = 2.8F;   // gait phase gained per block travelled (walk)
    private static final float RUN_RAD_PER_BLOCK  = 2.0F;   // ... when bounding/galloping (longer stride)
    private static final float RUN_SPEED_START    = 0.22F;  // blocks/tick where walk begins blending into gallop
    private static final float RUN_SPEED_FULL     = 0.29F;  // blocks/tick where it is a full gallop
    private static final float TWO_PI_X64         = (float) (Math.PI * 2.0 * 64.0);

    private float gaitPhase, gaitPhaseO;
    private float runBlend, runBlendO;

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, 0);
    }

    public int getVariant() {
        return this.entityData.get(DATA_VARIANT);
    }

    private void setVariant(int variant) {
        this.entityData.set(DATA_VARIANT, variant);
    }

    public StagEntity(EntityType<? extends StagEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            tickClientAnimation();
        }
    }

    private void tickClientAnimation() {
        double dx = this.getX() - this.xo;
        double dz = this.getZ() - this.zo;
        float dist = Math.min((float) Math.sqrt(dx * dx + dz * dz), 1.0F);

        float runTarget = (this.isSprinting() || this.isInWater() || dist >= RUN_SPEED_FULL) ? 1.0F
                : Mth.clamp((dist - RUN_SPEED_START) / (RUN_SPEED_FULL - RUN_SPEED_START), 0.0F, 1.0F);
        runBlendO = runBlend;
        runBlend = Mth.approach(runBlend, runTarget, 0.12F);

        gaitPhaseO = gaitPhase;
        gaitPhase += dist * Mth.lerp(runBlend, WALK_RAD_PER_BLOCK, RUN_RAD_PER_BLOCK);
        if (gaitPhase > TWO_PI_X64) {
            gaitPhase -= TWO_PI_X64;
            gaitPhaseO -= TWO_PI_X64;
        }
    }

    public float getGaitPhase(float pt) {
        return Mth.lerp(pt, gaitPhaseO, gaitPhase);
    }

    public float getRunBlend(float pt) {
        return Mth.lerp(pt, runBlendO, runBlend);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, 18.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void registerGoals() {
        
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 2.0));
        
        this.goalSelector.addGoal(2, new BreedGoal(this, 1.0));
        
        this.goalSelector.addGoal(3, new FollowParentGoal(this, 1.25));
        
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(Items.WHEAT);
    }

    @Override
    public @Nullable StagEntity getBreedOffspring(ServerLevel level, AgeableMob mate) {
        return (StagEntity) getType().create(level, EntitySpawnReason.BREEDING);
    }

    @SuppressWarnings("unchecked")
    public static boolean checkSpawnRules(EntityType<StagEntity> type,
                                          ServerLevelAccessor level,
                                          EntitySpawnReason spawnType,
                                          BlockPos pos,
                                          RandomSource random) {
        return net.got.event.entity.npc.smallfolk.SmallfolkEntity.defaultSpawnRules(
                (EntityType) type, level, spawnType, pos, random);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level,
                                                  DifficultyInstance difficulty,
                                                  EntitySpawnReason spawnType,
                                                  @Nullable SpawnGroupData spawnGroupData) {
        spawnGroupData = super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
        
        this.setVariant(level.getRandom().nextFloat() < 0.10F ? 1 : 0);
        return spawnGroupData;
    }
}
