package net.got.block;

import net.got.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirtPathBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Vanilla dirt path, except that it turns back into loam rather than dirt. */
public class LoamPathBlock extends DirtPathBlock {

    public LoamPathBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state.is(Blocks.DIRT) ? ModBlocks.LOAM.get().defaultBlockState() : state;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.tick(state, level, pos, random);
        if (level.getBlockState(pos).is(Blocks.DIRT)) {
            level.setBlock(pos, ModBlocks.LOAM.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }
}
