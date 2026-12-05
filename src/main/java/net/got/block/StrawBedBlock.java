package net.got.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Straw bed: vanilla bed behaviour (sleeping, spawn point, two-part placement) but rendered from
 * regular JSON block models instead of the bed block-entity renderer, so it needs no block entity.
 */
public class StrawBedBlock extends BedBlock {

    public StrawBedBlock(Properties properties) {
        super(DyeColor.YELLOW, properties);
    }

    // Full vanilla bed footprint, 6 pixels tall mattress.
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 6, 16);

    @Override
    public @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level,
                                        @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return null;
    }
}
