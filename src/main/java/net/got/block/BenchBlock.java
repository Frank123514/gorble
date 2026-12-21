package net.got.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.got.event.entity.seat.SeatEntity;
import net.got.init.ModEntities;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * Wooden bench. One block class shared by every wood type; the wood only changes the
 * block model (see assets/got/models/block/&lt;wood&gt;_bench_*.json) and the base properties.
 * Geometry mirrors the Blockbench "bench" model. With FACING = north the long side runs
 * along the X axis; the other facings rotate it clockwise in 90 degree steps.
 * <p>
 * LEFT / RIGHT are the two ends of the long axis in model space (LEFT = -X when facing north,
 * i.e. the block counter-clockwise of FACING). A bench connects at an end only to a neighbour
 * that is the very same block (same wood, a bench rather than a table) and faces the same way,
 * so a row of benches merges into one long bench with legs only at its two ends, while a
 * side-by-side or differently-oriented bench never merges.
 */
public class BenchBlock extends Block implements SimpleWaterloggedBlock {

    public static final MapCodec<BenchBlock> CODEC = simpleCodec(BenchBlock::new);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    /** {minX, minY, minZ, maxX, maxY, maxZ} in 1/16 block units, facing = NORTH. */
    private static final double[] SEAT = {0, 8, 2.6, 16, 10, 13.6};

    /** Legs and crossbar at the LEFT (-X) end. */
    private static final double[][] LEFT_END = {
            {1, 0, 3.1, 3, 8, 5.1},
            {1, 0, 11.1, 3, 8, 13.1},
            {1.6, 2, 5.1, 2.6, 4, 11.1}
    };

    /** Legs and crossbar at the RIGHT (+X) end. */
    private static final double[][] RIGHT_END = {
            {13, 0, 3, 15, 8, 5},
            {13, 0, 11, 15, 8, 13},
            {13.5, 2, 5, 14.5, 4, 11}
    };

    /** Indexed by facing, then bit 0 = left connected, bit 1 = right connected. */
    private static final Map<Direction, VoxelShape[]> SHAPES = new EnumMap<>(Direction.class);

    static {
        Direction[] order = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int turns = 0; turns < 4; turns++) {
            VoxelShape[] shapes = new VoxelShape[4];
            for (int i = 0; i < 4; i++) {
                shapes[i] = buildShape(turns, (i & 1) != 0, (i & 2) != 0);
            }
            SHAPES.put(order[turns], shapes);
        }
    }

    /** Rotates every box clockwise (seen from above) by the given number of quarter turns. */
    private static VoxelShape buildShape(int quarterTurns, boolean leftConnected, boolean rightConnected) {
        VoxelShape shape = rotatedBox(SEAT, quarterTurns);
        if (!leftConnected) {
            for (double[] box : LEFT_END) shape = Shapes.or(shape, rotatedBox(box, quarterTurns));
        }
        if (!rightConnected) {
            for (double[] box : RIGHT_END) shape = Shapes.or(shape, rotatedBox(box, quarterTurns));
        }
        return shape;
    }

    private static VoxelShape rotatedBox(double[] box, int quarterTurns) {
        double x1 = box[0], y1 = box[1], z1 = box[2], x2 = box[3], y2 = box[4], z2 = box[5];
        for (int i = 0; i < quarterTurns; i++) {
            double nx1 = 16 - z2, nx2 = 16 - z1, nz1 = x1, nz2 = x2;
            x1 = nx1; x2 = nx2; z1 = nz1; z2 = nz2;
        }
        return Block.box(x1, y1, z1, x2, y2, z2);
    }

    public BenchBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(LEFT, false)
                .setValue(RIGHT, false)
                .setValue(WATERLOGGED, false));
    }

    @Override
    public MapCodec<BenchBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LEFT, RIGHT, WATERLOGGED);
    }

    /** Same block (wood + type) and same facing. */
    private boolean connectsTo(BlockState neighborState, Direction facing) {
        return neighborState.is(this) && neighborState.getValue(FACING) == facing;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        int index = (state.getValue(LEFT) ? 1 : 0) | (state.getValue(RIGHT) ? 2 : 0);
        return SHAPES.get(state.getValue(FACING))[index];
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockGetter level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        FluidState fluid = level.getFluidState(pos);
        return this.defaultBlockState()
                .setValue(FACING, facing)
                .setValue(LEFT, connectsTo(level.getBlockState(pos.relative(facing.getCounterClockWise())), facing))
                .setValue(RIGHT, connectsTo(level.getBlockState(pos.relative(facing.getClockWise())), facing))
                .setValue(WATERLOGGED, fluid.getType() == Fluids.WATER);
    }

    /** Height of the seat surface above the bench block's base, in blocks. */
    private static final double SEAT_HEIGHT = 10.0 / 16.0;

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        // Sneaking lets you place blocks against the bench instead of sitting on it.
        if (player.isSecondaryUseActive() || player.isPassenger()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!level.getEntitiesOfClass(SeatEntity.class, new AABB(pos)).isEmpty()) {
            return InteractionResult.CONSUME; // someone is already sitting here
        }
        SeatEntity seat = new SeatEntity(ModEntities.SEAT.get(), level);
        float yaw = state.getValue(FACING).getOpposite().toYRot();
        seat.setPos(pos.getX() + 0.5, pos.getY() + SEAT_HEIGHT, pos.getZ() + 0.5);
        seat.setYRot(yaw);
        level.addFreshEntity(seat);
        player.setYRot(yaw);
        if (!player.startRiding(seat)) {
            seat.discard();
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level,
                                     ScheduledTickAccess scheduledTickAccess,
                                     BlockPos pos, Direction direction, BlockPos neighborPos,
                                     BlockState neighborState, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            scheduledTickAccess.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        Direction facing = state.getValue(FACING);
        if (direction == facing.getCounterClockWise()) {
            state = state.setValue(LEFT, connectsTo(neighborState, facing));
        } else if (direction == facing.getClockWise()) {
            state = state.setValue(RIGHT, connectsTo(neighborState, facing));
        }
        return state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        // Neighbours turn with the bench, so LEFT / RIGHT keep their meaning.
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState rotated = state.rotate(mirror.getRotation(state.getValue(FACING)));
        if (mirror == Mirror.NONE) {
            return rotated;
        }
        // A mirror moves the neighbours to the opposite ends, so the two ends swap.
        return rotated.setValue(LEFT, state.getValue(RIGHT)).setValue(RIGHT, state.getValue(LEFT));
    }
}
