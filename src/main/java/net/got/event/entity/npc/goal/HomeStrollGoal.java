package net.got.event.entity.npc.goal;

import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The normal wander, kept on a leash: an NPC with a home (the structure it spawned in) only strolls to spots
 * within {@link SmallfolkEntity#getHomeRadius()} of it, and walks back when it has ended up outside that radius.
 * An NPC without a home wanders freely, exactly as before.
 */
public final class HomeStrollGoal extends WaterAvoidingRandomStrollGoal {

    private final SmallfolkEntity npc;

    public HomeStrollGoal(SmallfolkEntity npc, double speed) {
        super(npc, speed);
        this.npc = npc;
    }

    @Override
    public boolean canUse() {
        if (npc.isSleeping()) return false;
        return super.canUse();
    }

    @Override
    protected @Nullable Vec3 getPosition() {
        BlockPos home = npc.getHome();
        if (home == null) return super.getPosition();

        double radius = npc.getHomeRadius();
        Vec3 center = Vec3.atBottomCenterOf(home);

        if (npc.distanceToSqr(center) > radius * radius) {
            // too far from home: head back
            Vec3 back = DefaultRandomPos.getPosTowards(npc, 10, 7, center, Math.PI / 2.0);
            return back != null ? back : center;
        }

        for (int i = 0; i < 10; i++) {
            Vec3 pos = super.getPosition();
            if (pos != null && pos.distanceToSqr(center) <= radius * radius) return pos;
        }
        return null;
    }
}
