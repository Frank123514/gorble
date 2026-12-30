package net.got.event.entity.npc.goal;

import java.util.EnumSet;

import net.got.event.entity.npc.data.NpcOccupation;
import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.got.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Farm work. With a composter and barrel side by side, the farmer tills a 16x16 field around the
 * composter, sows from the barrel, harvests into it, composts spare seeds and uses the bone meal.
 * Without a barrel (crofters at home) they just harvest and replant what is already there.
 */
public final class FarmGoal extends Goal {

    private static final int SEEDS_KEPT = 32;
    private static final int STARTER_SEEDS = 16;

    private enum Task { HARVEST, SOW, FERTILISE, COMPOST }

    private final SmallfolkEntity npc;
    private @Nullable Task task;
    private @Nullable BlockPos target;
    private @Nullable BlockPos composter;
    private int ticks;

    public FarmGoal(SmallfolkEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if ((npc.getOccupation() != NpcOccupation.FARMER && npc.getOccupation() != NpcOccupation.CROFTER)
                || !(npc.level() instanceof ServerLevel level) || SmallfolkEntity.isNight(level)
                || npc.getRandom().nextInt(10) != 0) return false;

        composter = null;
        if (npc.getPersistentData().contains("got_station")) {
            BlockPos p = BlockPos.of(npc.getPersistentData().getLongOr("got_station", 0L));
            if (level.hasChunkAt(p) && level.getBlockState(p).is(Blocks.COMPOSTER)) composter = p;
        }
        BlockPos centre = composter != null ? composter : npc.getHome();
        if (centre == null) return false;

        Container barrel = barrel(level);
        if (barrel != null && !npc.getPersistentData().getBooleanOr("got_seed_bag", false)) {
            store(level, barrel, new ItemStack(Items.WHEAT_SEEDS, STARTER_SEEDS));
            npc.getPersistentData().putBoolean("got_seed_bag", true);
        }
        return findTask(level, centre, barrel);
    }

    /** Picks the most urgent job, nearest first. */
    private boolean findTask(ServerLevel level, BlockPos centre, @Nullable Container barrel) {
        BlockPos ripe = null, bare = null, growing = null;
        boolean haveSeed = barrel != null && seedSlot(barrel) >= 0;
        boolean haveMeal = barrel != null && slotOf(barrel, Items.BONE_MEAL) >= 0;

        // 16x16 around the composter; the ground is one below it, give or take a step.
        for (int dx = -8; dx <= 7; dx++) {
            for (int dz = -8; dz <= 7; dz++) {
                for (int dy = -2; dy <= 1; dy++) {
                    BlockPos p = centre.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(p);
                    if (state.getBlock() instanceof CropBlock crop) {
                        if (crop.isMaxAge(state)) ripe = nearer(ripe, p);
                        else if (haveMeal) growing = nearer(growing, p);
                    } else if (haveSeed && canSow(level, p)) {
                        bare = nearer(bare, p.above());
                    }
                }
            }
        }

        if (ripe != null) return begin(Task.HARVEST, ripe);
        if (bare != null) return begin(Task.SOW, bare);
        if (growing != null) return begin(Task.FERTILISE, growing);
        if (composter != null && barrel != null
                && (surplusSlot(barrel) >= 0 || level.getBlockState(composter).getValue(ComposterBlock.LEVEL) >= 7)) {
            return begin(Task.COMPOST, composter);
        }
        return false;
    }

    private boolean begin(Task next, BlockPos pos) {
        task = next;
        target = pos;
        return true;
    }

    private BlockPos nearer(@Nullable BlockPos best, BlockPos p) {
        return best == null || p.distSqr(npc.blockPosition()) < best.distSqr(npc.blockPosition())
                ? p.immutable() : best;
    }

    /** Open-air grass, dirt or empty farmland with nothing but weeds on it. */
    private static boolean canSow(ServerLevel level, BlockPos soil) {
        BlockState ground = level.getBlockState(soil);
        if (!ground.is(Blocks.GRASS_BLOCK) && !ground.is(Blocks.DIRT) && !ground.is(Blocks.FARMLAND)
                && !isLoam(ground)) return false;
        BlockState above = level.getBlockState(soil.above());
        return (above.isAir() || above.canBeReplaced() && above.getFluidState().isEmpty())
                && level.canSeeSky(soil.above());
    }

    private static boolean isLoam(BlockState state) {
        return state.is(ModBlocks.LOAM.get()) || state.is(ModBlocks.LOAM_GRASS_BLOCK.get())
                || state.is(ModBlocks.LOAM_FARMLAND.get());
    }

    @Override
    public boolean canContinueToUse() {
        return target != null && ticks < 200;
    }

    @Override
    public void start() {
        ticks = 0;
        walk();
    }

    private void walk() {
        npc.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0);
    }

    @Override
    public void tick() {
        ticks++;
        if (target == null || !(npc.level() instanceof ServerLevel level)) return;
        npc.getLookControl().setLookAt(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
        if (npc.distanceToSqr(target.getX() + 0.5, target.getY(), target.getZ() + 0.5) > 5.0) {
            if (npc.getNavigation().isDone() && ticks % 20 == 0) walk();
            return;
        }
        if (ticks < 15) return;   // a moment's work, not an instant sweep

        Container barrel = barrel(level);
        BlockState state = level.getBlockState(target);
        npc.swing(InteractionHand.MAIN_HAND);

        if (task == Task.HARVEST && state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) {
            for (ItemStack drop : Block.getDrops(state, level, target, null)) {
                if (barrel != null) store(level, barrel, drop);
                else Block.popResource(level, target, drop);
            }
            // Without a barrel replant at once; with one, the next sowing pass takes a seed from it.
            level.setBlock(target, barrel == null ? crop.getStateForAge(0) : Blocks.AIR.defaultBlockState(),
                    Block.UPDATE_ALL);
        } else if (task == Task.SOW && barrel != null && canSow(level, target.below())) {
            int slot = seedSlot(barrel);
            if (slot >= 0) {
                Block crop = ((BlockItem) barrel.getItem(slot).getItem()).getBlock();
                Block soil = isLoam(level.getBlockState(target.below())) ? ModBlocks.LOAM_FARMLAND.get() : Blocks.FARMLAND;
                level.setBlock(target.below(), soil.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(target, crop.defaultBlockState(), Block.UPDATE_ALL);
                barrel.removeItem(slot, 1);
            }
        } else if (task == Task.FERTILISE && barrel != null && state.getBlock() instanceof CropBlock crop
                && !crop.isMaxAge(state)) {
            int slot = slotOf(barrel, Items.BONE_MEAL);
            if (slot >= 0) {
                crop.performBonemeal(level, npc.getRandom(), target, state);
                barrel.removeItem(slot, 1);
            }
        } else if (task == Task.COMPOST && barrel != null && state.is(Blocks.COMPOSTER)) {
            compost(level, barrel, state);
        }
        target = null;
    }

    private void compost(ServerLevel level, Container barrel, BlockState state) {
        if (state.getValue(ComposterBlock.LEVEL) >= 7) {
            level.setBlock(target, state.setValue(ComposterBlock.LEVEL, 0), Block.UPDATE_ALL);
            store(level, barrel, new ItemStack(Items.BONE_MEAL));
            return;
        }
        int slot = surplusSlot(barrel);
        if (slot >= 0) {
            ComposterBlock.insertItem(npc, state, level, barrel.getItem(slot), target);
            barrel.setChanged();
        }
    }

    @Override
    public void stop() {
        target = null;
        task = null;
        npc.getNavigation().stop();
    }

    /** The barrel right beside the composter. */
    private @Nullable Container barrel(ServerLevel level) {
        if (composter == null) return null;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getBlockEntity(composter.relative(side)) instanceof BarrelBlockEntity barrel) return barrel;
        }
        return null;
    }

    private static boolean isSeed(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof CropBlock;
    }

    private static int seedSlot(Container barrel) {
        for (int i = 0; i < barrel.getContainerSize(); i++) {
            if (isSeed(barrel.getItem(i))) return i;
        }
        return -1;
    }

    private static int slotOf(Container barrel, net.minecraft.world.item.Item item) {
        for (int i = 0; i < barrel.getContainerSize(); i++) {
            if (barrel.getItem(i).is(item)) return i;
        }
        return -1;
    }

    /** A slot of wheat or beetroot seeds beyond what is kept for sowing. Food crops are never composted. */
    private static int surplusSlot(Container barrel) {
        for (net.minecraft.world.item.Item seed : new net.minecraft.world.item.Item[]{Items.WHEAT_SEEDS, Items.BEETROOT_SEEDS}) {
            int total = 0;
            for (int i = 0; i < barrel.getContainerSize(); i++) {
                if (barrel.getItem(i).is(seed)) total += barrel.getItem(i).getCount();
            }
            if (total > SEEDS_KEPT) return slotOf(barrel, seed);
        }
        return -1;
    }

    /** Stacks into the barrel; anything that doesn't fit drops beside the composter. */
    private void store(ServerLevel level, Container barrel, ItemStack stack) {
        for (int i = 0; i < barrel.getContainerSize() && !stack.isEmpty(); i++) {
            ItemStack held = barrel.getItem(i);
            if (!held.isEmpty() && ItemStack.isSameItemSameComponents(held, stack)) {
                int moved = Math.min(stack.getCount(), held.getMaxStackSize() - held.getCount());
                held.grow(moved);
                stack.shrink(moved);
            }
        }
        for (int i = 0; i < barrel.getContainerSize() && !stack.isEmpty(); i++) {
            if (barrel.getItem(i).isEmpty()) {
                barrel.setItem(i, stack.copy());
                stack.setCount(0);
            }
        }
        barrel.setChanged();
        if (!stack.isEmpty()) Block.popResource(level, composter.above(), stack);
    }
}
