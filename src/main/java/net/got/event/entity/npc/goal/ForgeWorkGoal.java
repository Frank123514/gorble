package net.got.event.entity.npc.goal;

import net.got.block.BellowsBlockEntity;
import net.got.block.CarpentryBenchBlock;
import net.got.block.ForgeBlock;
import net.got.block.ForgeBlockEntity;
import net.got.block.SmithingAnvilBlock;
import net.got.event.entity.npc.data.NpcOccupation;
import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * Daytime work for smiths and master armorers. Both heat at a forge, and alloy at one with bellows.
 * Only master armorers also hammer at the smithing anvil. This is visible work only: it never
 * takes, makes or changes items in the player's blocks.
 */
public class ForgeWorkGoal extends Goal {

    private static final int RADIUS = 8;
    private static final int WORK_TICKS = 200;
    private static final int TRAVEL_TIMEOUT = 200;

    private final SmallfolkEntity npc;
    private @Nullable BlockPos station;
    private @Nullable BlockPos stand;
    private boolean atAnvil;
    private boolean anvilNext;
    private boolean alloyNext;
    private boolean alloying;
    private boolean arrived;
    private int workTicks;
    private int travelTicks;
    private long nextSearch;

    public ForgeWorkGoal(SmallfolkEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private boolean canWorkNow() {
        return npc.getOccupation().worksForge() && !npc.isChild() && !npc.isTalking()
                && !npc.isSleeping() && !SmallfolkEntity.isNight(npc.level());
    }

    @Override
    public boolean canUse() {
        if (!(npc.level() instanceof ServerLevel level) || !canWorkNow()) return false;
        long now = level.getGameTime();
        if (now < nextSearch) return false;
        nextSearch = now + 100 + npc.getRandom().nextInt(100);
        return findStation(level);
    }

    private boolean findStation(ServerLevel level) {
        NpcOccupation job = npc.getOccupation();
        BlockPos origin = npc.getHome() != null ? npc.getHome() : npc.blockPosition();
        BlockPos forge = null;
        BlockPos anvil = null;
        for (BlockPos p : BlockPos.betweenClosed(origin.offset(-RADIUS, -2, -RADIUS),
                origin.offset(RADIUS, 2, RADIUS))) {
            BlockState state = level.getBlockState(p);
            if (state.getBlock() instanceof ForgeBlock) {
                if (forge == null || p.distSqr(origin) < forge.distSqr(origin)) forge = p.immutable();
            } else if (job.worksAnvil() && state.getBlock() instanceof SmithingAnvilBlock
                    && !(state.getBlock() instanceof CarpentryBenchBlock)) {
                if (anvil == null || p.distSqr(origin) < anvil.distSqr(origin)) anvil = p.immutable();
            }
        }

        atAnvil = anvil != null && (anvilNext || forge == null);
        station = atAnvil ? anvil : forge;
        if (station == null) return false;
        anvilNext = !atAnvil;
        stand = findStand(level, station);
        return stand != null;
    }

    /** A reachable spot beside the station, preferring its front. */
    private @Nullable BlockPos findStand(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Direction front = state.hasProperty(ForgeBlock.FACING)
                ? state.getValue(ForgeBlock.FACING) : Direction.NORTH;
        for (Direction side : new Direction[]{front, front.getClockWise(),
                front.getCounterClockWise(), front.getOpposite()}) {
            BlockPos p = pos.relative(side);
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) continue;
            if (level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) continue;
            Path path = npc.getNavigation().createPath(p, 0);
            if (path != null && path.canReach()) return p;
        }
        return null;
    }

    @Override
    public void start() {
        arrived = false;
        workTicks = 0;
        travelTicks = 0;
        walk();
    }

    private void walk() {
        npc.getNavigation().moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 1.0);
    }

    @Override
    public boolean canContinueToUse() {
        if (station == null || stand == null || !canWorkNow()) return false;
        BlockState state = npc.level().getBlockState(station);
        boolean stillThere = atAnvil
                ? npc.getOccupation().worksAnvil() && state.getBlock() instanceof SmithingAnvilBlock
                : state.getBlock() instanceof ForgeBlock;
        return stillThere && workTicks < WORK_TICKS && travelTicks < TRAVEL_TIMEOUT;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (!(npc.level() instanceof ServerLevel level) || station == null || stand == null) return;

        if (!arrived) {
            double dx = stand.getX() + 0.5 - npc.getX();
            double dz = stand.getZ() + 0.5 - npc.getZ();
            if (dx * dx + dz * dz > 0.8 || Math.abs(stand.getY() - npc.getY()) > 1.2) {
                travelTicks++;
                if (npc.getNavigation().isDone()) walk();
                return;
            }
            arrived = true;
            npc.getNavigation().stop();
            alloying = !atAnvil && alloyNext
                    && level.getBlockEntity(station) instanceof ForgeBlockEntity forge
                    && forge.hasBellowsOnBothSides(level);
            if (!atAnvil) alloyNext = !alloyNext;
        }

        double x = station.getX() + 0.5;
        double y = station.getY() + (atAnvil ? 1.0 : 0.6);
        double z = station.getZ() + 0.5;
        npc.getLookControl().setLookAt(x, y, z);

        if (workTicks++ % 20 != 0) return;
        if (atAnvil) {
            npc.swing(InteractionHand.MAIN_HAND);
            level.playSound(null, station, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.4F, 1.1F);
            level.sendParticles(ParticleTypes.CRIT, x, y, z, 6, 0.15, 0.1, 0.15, 0.0);
            return;
        }
        level.playSound(null, station, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.FLAME, x, station.getY() + 1.05, z,
                alloying ? 8 : 3, 0.2, 0.05, 0.2, 0.01);
        if (alloying) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (level.getBlockEntity(station.relative(side)) instanceof BellowsBlockEntity bellows) {
                    bellows.tryStartPump();
                }
            }
        } else if (workTicks % 40 == 1) {
            npc.swing(InteractionHand.MAIN_HAND);
        }
    }

    @Override
    public void stop() {
        npc.getNavigation().stop();
        station = null;
        stand = null;
        nextSearch = npc.level().getGameTime() + 60 + npc.getRandom().nextInt(120);
    }
}
