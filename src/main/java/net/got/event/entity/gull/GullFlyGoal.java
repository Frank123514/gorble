package net.got.event.entity.gull;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public class GullFlyGoal extends Goal {

    private static final int COOLDOWN_MIN  = 200;
    private static final int COOLDOWN_MAX  = 700;
    private static final int SEARCH_RANGE = 16;
    private static final float FLIGHT_SPEED = 0.34F;

    private final GullEntity gull;
    private Vec3  target;
    private int   cooldown;
    private Phase phase = Phase.IDLE;

    private enum Phase { IDLE, LIFTOFF, CRUISE, DESCEND }

    public GullFlyGoal(GullEntity gull) {
        this.gull = gull;
        this.cooldown = gull.getRandom().nextIntBetweenInclusive(COOLDOWN_MIN, COOLDOWN_MAX);
        setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        if (cooldown-- > 0) return false;
        if (gull.isInWater() || gull.isBaby()) return false;
        target = findLandingSpot();
        return target != null;
    }

    @Override
    public boolean canContinueToUse() {
        return phase != Phase.IDLE && !gull.isInWater();
    }

    @Override
    public void start() {
        phase = Phase.LIFTOFF;
        gull.setNoGravity(true);
        gull.setDeltaMovement(gull.getDeltaMovement().add(0, 0.5, 0));
    }

    @Override
    public void stop() {
        gull.setNoGravity(false);
        phase = Phase.IDLE;
        cooldown = gull.getRandom().nextIntBetweenInclusive(COOLDOWN_MIN, COOLDOWN_MAX);
    }

    @Override
    public void tick() {
        if (target == null) { stop(); return; }

        double dx = target.x - gull.getX();
        double dz = target.z - gull.getZ();
        double horizDist = Math.sqrt(dx * dx + dz * dz);

        switch (phase) {
            case LIFTOFF -> {
                if (gull.getY() >= target.y + 4) phase = Phase.CRUISE;
                gull.setDeltaMovement(gull.getDeltaMovement().add(0, 0.04, 0));
            }
            case CRUISE -> {
                if (horizDist < 2.0) {
                    phase = Phase.DESCEND;
                } else {
                    double speed = FLIGHT_SPEED;
                    gull.setDeltaMovement(dx / horizDist * speed, 0, dz / horizDist * speed);
                }
            }
            case DESCEND -> {
                gull.setNoGravity(false);
                if (gull.onGround()) stop();
            }
            default -> stop();
        }
    }

    private Vec3 findLandingSpot() {
        var rng = gull.getRandom();
        double ox = (rng.nextDouble() * 2 - 1) * SEARCH_RANGE;
        double oz = (rng.nextDouble() * 2 - 1) * SEARCH_RANGE;
        var level = gull.level();
        var pos = gull.blockPosition().offset((int) ox, 0, (int) oz);
        
        for (int dy = 4; dy >= -4; dy--) {
            var check = pos.above(dy);
            if (level.getBlockState(check.below()).isSolid()
                    && level.isEmptyBlock(check)
                    && level.isEmptyBlock(check.above())) {
                return Vec3.atBottomCenterOf(check);
            }
        }
        return null;
    }
}
