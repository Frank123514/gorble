package net.got.event.entity.npc.goal;

import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The normal wander, kept on a leash around the NPC's home and kept off ladders so NPCs
 * never climb ladders aimlessly while strolling.
 */
public final class HomeStrollGoal extends WaterAvoidingRandomStrollGoal {

    private final SmallfolkEntity npc;

    public HomeStrollGoal(SmallfolkEntity npc, double speed) {
        super(npc, speed);
        this.npc = npc;
    }

    @Override
    public boolean canUse() {
        if (npc.isSleeping() || npc.isClimbingForGoal()) return false;
        return super.canUse();
    }

    @Override
    protected @Nullable Vec3 getPosition() {
        BlockPos home = npc.getHome();
        if (home == null) {
            for (int i = 0; i < 6; i++) {
                Vec3 pos = super.getPosition();
                if (pos != null && !isNearLadder(npc.level(), BlockPos.containing(pos))) return pos;
            }
            return null;
        }

        double radius = npc.getHomeRadius();
        Vec3 center = Vec3.atBottomCenterOf(home);

        if (npc.distanceToSqr(center) > radius * radius) {
            Vec3 back = DefaultRandomPos.getPosTowards(npc, 10, 7, center, Math.PI / 2.0);
            if (back != null && !isNearLadder(npc.level(), BlockPos.containing(back))) return back;
            return center;
        }

        for (int i = 0; i < 10; i++) {
            Vec3 pos = super.getPosition();
            if (pos != null
                    && pos.distanceToSqr(center) <= radius * radius
                    && !isNearLadder(npc.level(), BlockPos.containing(pos))) {
                return pos;
            }
        }
        return null;
    }

    /** Rejects tiles on a ladder or directly touching a ladder so NPCs never wander onto one. */
    private static boolean isNearLadder(Level level, BlockPos pos) {
        if (level.getBlockState(pos).getBlock() instanceof LadderBlock) return true;
        if (level.getBlockState(pos.above()).getBlock() instanceof LadderBlock) return true;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(dir)).getBlock() instanceof LadderBlock) return true;
        }
        return false;
    }
}
