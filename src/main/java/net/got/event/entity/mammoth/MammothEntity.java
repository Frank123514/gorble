package net.got.event.entity.mammoth;

import net.got.combat.DelayedStrike;
import net.got.event.entity.giant.GiantEntity;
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
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class MammothEntity extends Animal {

    public static final double MOUNT_SEEK_RADIUS = 20.0;

    private static final float RIDER_Y_OFFSET = 6.0F;

    private static final EntityDataAccessor<Boolean> DATA_ANGRY =
            SynchedEntityData.defineId(MammothEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ATTACKING =
            SynchedEntityData.defineId(MammothEntity.class, EntityDataSerializers.BOOLEAN);

    private int attackAnimTicks = 0;
    private static final int ATTACK_HIT_TICK = 10;
    private final DelayedStrike strike = new DelayedStrike();
    public static final int ATTACK_ANIM_TICKS = 20;

    // ---- client-only animation state (ticked in tick(), interpolated with partialTick) ----
    private static final float WALK_RAD_PER_BLOCK = 2.0F;   // gait phase gained per block travelled (walk)
    private static final float RUN_RAD_PER_BLOCK  = 1.45F;  // ... when charging (longer stride)
    private static final float RUN_SPEED_START    = 0.16F;  // blocks/tick where walk blends into charge
    private static final float RUN_SPEED_FULL     = 0.22F;  // blocks/tick where it is a full charge
    private static final float TWO_PI_X64         = (float) (Math.PI * 2.0 * 64.0);

    private float gaitPhase, gaitPhaseO;
    private float runBlend, runBlendO;
    private int   attackTicks, attackTicksO;

    public MammothEntity(EntityType<? extends MammothEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ANGRY,     false);
        builder.define(DATA_ATTACKING, false);
    }

    private void setAngry(boolean value)    { this.entityData.set(DATA_ANGRY,     value); }
    private void setAttacking(boolean value){ this.entityData.set(DATA_ATTACKING, value); }

    public boolean isAngry()     { return this.entityData.get(DATA_ANGRY); }
    public boolean isAttacking() { return this.entityData.get(DATA_ATTACKING); }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH,          150.0)
                .add(Attributes.MOVEMENT_SPEED,       0.18)
                .add(Attributes.ATTACK_DAMAGE,        20.0)
                .add(Attributes.FOLLOW_RANGE,         28.0)
                .add(Attributes.KNOCKBACK_RESISTANCE,  1.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2, true) {
            @Override
            public void start() {
                super.start();
            }
            @Override
            public void tick() {
                super.tick();
            }
            @Override
            public void stop() {
                super.stop();
                if (attackAnimTicks <= 0) {
                    setAttacking(false);
                }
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
                if (attackAnimTicks == 0) {
                    setAttacking(false);
                }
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

        attackTicksO = attackTicks;
        attackTicks = this.isAttacking() ? Math.min(attackTicks + 1, ATTACK_ANIM_TICKS) : 0;
    }

    public float getGaitPhase(float pt) { return Mth.lerp(pt, gaitPhaseO, gaitPhase); }
    public float getRunBlend(float pt)  { return Mth.lerp(pt, runBlendO, runBlend); }

    /** 0..1 through the tusk gore/slam attack, or -1 when not attacking. */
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
        super.hurtServer(level, source, amount);
        setAngry(true);
        return false;
    }

    public boolean hasGiantRider() {
        return this.getFirstPassenger() instanceof GiantEntity;
    }

    @Override
    public Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float partialTick) {
        
        return new Vec3(0.0, RIDER_Y_OFFSET / 2.2F, -0.3);
    }

    @Override
    public boolean canBeRiddenUnderFluidType(net.neoforged.neoforge.fluids.FluidType type, Entity rider) {
        return false;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(Items.HAY_BLOCK);
    }

    @Override
    public @Nullable MammothEntity getBreedOffspring(ServerLevel level, AgeableMob mate) {
        return (MammothEntity) getType().create(level, EntitySpawnReason.BREEDING);
    }

    @SuppressWarnings("unchecked")
    public static boolean checkSpawnRules(EntityType<MammothEntity> type,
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