package net.got.event.entity.brownbear;

import net.got.combat.DelayedStrike;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;

public class BrownBearEntity extends Animal {

    private static final EntityDataAccessor<Boolean> DATA_ANGRY =
            SynchedEntityData.defineId(BrownBearEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ATTACKING =
            SynchedEntityData.defineId(BrownBearEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_STANDING =
            SynchedEntityData.defineId(BrownBearEntity.class, EntityDataSerializers.BOOLEAN);

    private int attackAnimTicks = 0;
    private static final int ATTACK_HIT_TICK = 11;
    private final DelayedStrike strike = new DelayedStrike();
    private int standAnimTicks  = 0;

    public static final int ATTACK_ANIM_TICKS = 24;
    public static final int STAND_ANIM_TICKS  = 33;

    // ---- client-only animation state (ticked in tick(), interpolated with partialTick) ----
    private static final float WALK_RAD_PER_BLOCK = 2.6F;   // gait phase gained per block travelled (walk)
    private static final float RUN_RAD_PER_BLOCK  = 1.85F;  // ... when charging/galloping (longer stride)
    private static final float RUN_SPEED_START    = 0.20F;  // blocks/tick where walk blends into run
    private static final float RUN_SPEED_FULL     = 0.28F;  // blocks/tick where it is a full gallop
    private static final float TWO_PI_X64         = (float) (Math.PI * 2.0 * 64.0);

    private float gaitPhase, gaitPhaseO;
    private float runBlend, runBlendO;
    private float standAmount, standAmountO;
    private int   standTicks;
    private int   attackTicks, attackTicksO;

    public BrownBearEntity(EntityType<? extends BrownBearEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ANGRY,     false);
        builder.define(DATA_ATTACKING, false);
        builder.define(DATA_STANDING,  false);
    }

    private void setAngry(boolean v)     { this.entityData.set(DATA_ANGRY,     v); }
    private void setAttacking(boolean v) { this.entityData.set(DATA_ATTACKING, v); }
    private void setStanding(boolean v)  { this.entityData.set(DATA_STANDING,  v); }

    public boolean isAngry()     { return this.entityData.get(DATA_ANGRY);     }
    public boolean isAttacking() { return this.entityData.get(DATA_ATTACKING); }
    public boolean isStanding()  { return this.entityData.get(DATA_STANDING);  }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH,          40.0)
                .add(Attributes.MOVEMENT_SPEED,       0.25)
                .add(Attributes.ATTACK_DAMAGE,         8.0)
                .add(Attributes.FOLLOW_RANGE,         16.0)
                .add(Attributes.KNOCKBACK_RESISTANCE,  0.5);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.3, true) {
            @Override
            public void stop() {
                super.stop();
                
            }
        });
        this.goalSelector.addGoal(2, new BreedGoal(this, 1.0));
        this.goalSelector.addGoal(3, new FollowParentGoal(this, 1.1));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return isAngry() && super.canUse();
            }
        });
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            tickClientAnimation();
        }
        if (!this.level().isClientSide()) {
            
            strike.tick(this);
            if (attackAnimTicks > 0) {
                attackAnimTicks--;
                if (attackAnimTicks == 0) setAttacking(false);
            }

            if (standAnimTicks > 0) {
                standAnimTicks--;
                setStanding(true);
                if (standAnimTicks == 0) setStanding(false);
            }
        }
    }

    private void tickClientAnimation() {
        double dx = this.getX() - this.xo;
        double dz = this.getZ() - this.zo;
        float dist = Math.min((float) Math.sqrt(dx * dx + dz * dz), 1.0F);

        float runTarget = (this.isSprinting() || this.isInWater() || (this.isAngry() && dist > 0.02F) || dist >= RUN_SPEED_FULL)
                ? 1.0F
                : Mth.clamp((dist - RUN_SPEED_START) / (RUN_SPEED_FULL - RUN_SPEED_START), 0.0F, 1.0F);
        runBlendO = runBlend;
        runBlend = Mth.approach(runBlend, runTarget, 0.10F);

        gaitPhaseO = gaitPhase;
        gaitPhase += dist * Mth.lerp(runBlend, WALK_RAD_PER_BLOCK, RUN_RAD_PER_BLOCK);
        if (gaitPhase > TWO_PI_X64) {
            gaitPhase -= TWO_PI_X64;
            gaitPhaseO -= TWO_PI_X64;
        }

        standAmountO = standAmount;
        standAmount = Mth.approach(standAmount, this.isStanding() ? 1.0F : 0.0F, 0.16F);
        standTicks = (standAmount > 0.0F || this.isStanding()) ? standTicks + 1 : 0;

        attackTicksO = attackTicks;
        attackTicks = this.isAttacking() ? Math.min(attackTicks + 1, ATTACK_ANIM_TICKS) : 0;
    }

    public float getGaitPhase(float pt)   { return Mth.lerp(pt, gaitPhaseO, gaitPhase); }
    public float getRunBlend(float pt)    { return Mth.lerp(pt, runBlendO, runBlend); }
    public float getStandAmount(float pt) { return Mth.lerp(pt, standAmountO, standAmount); }
    public float getStandTime(float pt)   { return standTicks + pt; }

    /** 0..1 through the rear-and-swipe attack, or -1 when not attacking. */
    public float getAttackProgress(float pt) {
        if (!this.isAttacking()) return -1.0F;
        return Mth.clamp(Mth.lerp(pt, attackTicksO, attackTicks) / (float) ATTACK_ANIM_TICKS, 0.0F, 1.0F);
    }

    /** An attack starts the animation; the damage is dealt on the frame that makes contact. */
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (strike.isLanding()) {
            return super.doHurtTarget(level, target);
        }
        if (!strike.isPending() && target instanceof LivingEntity victim) {
            strike.begin(victim, ATTACK_HIT_TICK);
            attackAnimTicks = ATTACK_ANIM_TICKS;
            setAttacking(true);
            level.broadcastEntityEvent(this, (byte) 4);   // restart the animation on clients
            setStanding(false);
            standAnimTicks = 0;
        }
        return false;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 4) {
            attackTicks = 0;
            attackTicksO = 0;
        } else {
            super.handleEntityEvent(id);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean result = super.hurtServer(level, source, amount);
        setAngry(true);
        
        if (standAnimTicks == 0) {
            standAnimTicks = STAND_ANIM_TICKS;
        }
        return result;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(Items.SALMON) || stack.is(Items.COD) || stack.is(Items.HONEY_BOTTLE);
    }

    @Override
    public @Nullable BrownBearEntity getBreedOffspring(ServerLevel level, AgeableMob mate) {
        return (BrownBearEntity) getType().create(level, EntitySpawnReason.BREEDING);
    }

    @SuppressWarnings("unchecked")
    public static boolean checkSpawnRules(EntityType<BrownBearEntity> type,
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
        return super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
    }
}