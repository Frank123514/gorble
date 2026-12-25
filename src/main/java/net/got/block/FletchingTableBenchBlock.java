package net.got.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

/** The vanilla fletching table, two blocks wide, used for assembling arrows. */
public class FletchingTableBenchBlock extends BaseEntityBlock {

    public static final MapCodec<FletchingTableBenchBlock> CODEC = simpleCodec(FletchingTableBenchBlock::new);

    public FletchingTableBenchBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FletchingTableParts.FACING, Direction.NORTH)
                .setValue(FletchingTableParts.PART, FletchingTableParts.Part.SINGLE));
    }

    @Override public MapCodec<FletchingTableBenchBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FletchingTableParts.FACING, FletchingTableParts.PART);
    }

    @Nullable @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return FletchingTableParts.placement(this.defaultBlockState(), ctx);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @Nullable LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide()) {
            level.setBlock(pos.relative(FletchingTableParts.toPartner(state)),
                    state.setValue(FletchingTableParts.PART, FletchingTableParts.Part.RIGHT), 3);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
                                     BlockPos pos, Direction direction, BlockPos neighborPos,
                                     BlockState neighbor, RandomSource random) {
        if (state.getValue(FletchingTableParts.PART) != FletchingTableParts.Part.SINGLE
                && direction == FletchingTableParts.toPartner(state)
                && !(neighbor.is(this)
                     && neighbor.getValue(FletchingTableParts.PART) != state.getValue(FletchingTableParts.PART))) {
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FletchingTableParts.FACING, rot.rotate(state.getValue(FletchingTableParts.FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FletchingTableParts.FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;

        BlockPos owner = state.getValue(FletchingTableParts.PART) == FletchingTableParts.Part.RIGHT
                ? pos.relative(FletchingTableParts.toPartner(state)) : pos;
        if (level.getBlockEntity(owner) instanceof SmithingBenchBlockEntity bench) {
            player.openMenu(bench);
            player.awardStat(Stats.INTERACT_WITH_CRAFTING_TABLE);
        }
        return InteractionResult.CONSUME;
    }

    @Nullable @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        // the RIGHT half has no inventory of its own
        return state.getValue(FletchingTableParts.PART) == FletchingTableParts.Part.RIGHT
                ? null : new SmithingBenchBlockEntity(pos, state);
    }
}
