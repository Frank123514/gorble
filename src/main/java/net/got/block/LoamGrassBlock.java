package net.got.block;

import net.got.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.GrassBlock;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Grass on loam: spreads across loam and dies back to loam. */
public class LoamGrassBlock extends GrassBlock {

    public LoamGrassBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!canHoldGrass(level, pos)) {
            level.setBlockAndUpdate(pos, ModBlocks.LOAM.get().defaultBlockState());
            return;
        }
        if (level.getMaxLocalRawBrightness(pos.above()) < 9) return;
        for (int i = 0; i < 4; i++) {
            BlockPos next = pos.offset(random.nextInt(3) - 1, random.nextInt(5) - 3, random.nextInt(3) - 1);
            if (level.hasChunkAt(next) && level.getBlockState(next).is(ModBlocks.LOAM.get()) && canHoldGrass(level, next)) {
                level.setBlockAndUpdate(next, defaultBlockState()
                        .setValue(SnowyDirtBlock.SNOWY, level.getBlockState(next.above()).is(Blocks.SNOW)));
            }
        }
    }

    private static boolean canHoldGrass(ServerLevel level, BlockPos pos) {
        BlockState above = level.getBlockState(pos.above());
        return above.getFluidState().isEmpty() && !above.isSolidRender();
    }
}
