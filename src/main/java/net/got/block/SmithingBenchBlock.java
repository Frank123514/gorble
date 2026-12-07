package net.got.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

/**
 * Two-block-long crafting bench where smithed weapon parts are assembled into finished weapons.
 *
 * Seen from the front, the bench is made of a LEFT and a RIGHT half. Only the LEFT half owns the
 * block entity (the four part slots); either half opens the same menu.
 */
public class SmithingBenchBlock extends BaseEntityBlock {

    public static final MapCodec<SmithingBenchBlock> CODEC = simpleCodec(SmithingBenchBlock::new);

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part>      PART   = EnumProperty.create("part", Part.class);

    public enum Part implements StringRepresentable {
        LEFT("left"),
        RIGHT("right");

        private final String name;
        Part(String name) { this.name = name; }

        @Override
        public String getSerializedName() { return name; }
    }

    // ---- collision / outline shapes (built for FACING = north, rotated for the other directions) ----
    //
    // Table top spans the whole half. The crossed legs sit at the two ends of the bench, crossing in
    // the plane perpendicular to its length, so each end is approximated by one solid box. A stretcher
    // beam runs between the two ends.
    private static final VoxelShape TOP = Block.box(0, 12, 0, 16, 15, 16);

    private static final VoxelShape RIGHT_NORTH = Shapes.or(
            TOP,
            Block.box(1.5, 0, 2,   4.5, 12, 14),
            Block.box(3,   6, 6.5, 16,  8,  9.5)
    );
    private static final VoxelShape LEFT_NORTH = Shapes.or(
            TOP,
            Block.box(11.5, 0, 2,   14.5, 12, 14),
            Block.box(0,    6, 6.5, 13,   8,  9.5)
    );

    private static final Map<Part, Map<Direction, VoxelShape>> SHAPES = buildShapes();

    private static Map<Part, Map<Direction, VoxelShape>> buildShapes() {
        Map<Part, Map<Direction, VoxelShape>> all = new EnumMap<>(Part.class);
        all.put(Part.LEFT,  rotatedShapes(LEFT_NORTH));
        all.put(Part.RIGHT, rotatedShapes(RIGHT_NORTH));
        return all;
    }

    private static Map<Direction, VoxelShape> rotatedShapes(VoxelShape north) {
        Map<Direction, VoxelShape> map = new EnumMap<>(Direction.class);
        for (Direction dir : Direction.Plane.HORIZONTAL) map.put(dir, rotateShape(north, dir));
        return map;
    }

    private static VoxelShape rotateShape(VoxelShape shape, Direction facing) {
        int steps = switch (facing) {
            case NORTH -> 0;
            case EAST  -> 1;
            case SOUTH -> 2;
            case WEST  -> 3;
            default    -> 0;
        };
        VoxelShape result = shape;
        for (int i = 0; i < steps; i++) {
            VoxelShape current = result;
            VoxelShape[] holder = new VoxelShape[]{Shapes.empty()};
            current.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> {
                holder[0] = Shapes.or(holder[0], Shapes.box(
                        1 - maxZ, minY, minX,
                        1 - minZ, maxY, maxX
                ));
            });
            result = holder[0];
        }
        return result;
    }

    public SmithingBenchBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(PART, Part.LEFT));
    }

    @Override public MapCodec<SmithingBenchBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    // ---- the direction from this half toward the other half ----
    private static Direction toPartner(BlockState state) {
        Direction facing = state.getValue(FACING);
        return state.getValue(PART) == Part.LEFT
                ? facing.getCounterClockWise()
                : facing.getClockWise();
    }

    // ---- placement: the clicked block becomes the LEFT half, the RIGHT half goes beside it ----
    @Nullable @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        BlockPos  pos    = ctx.getClickedPos();
        BlockPos  other  = pos.relative(facing.getCounterClockWise());
        Level     level  = ctx.getLevel();

        if (!level.getBlockState(other).canBeReplaced(ctx)) return null;
        if (!level.getWorldBorder().isWithinBounds(other))  return null;

        return this.defaultBlockState()
                .setValue(FACING, facing)
                .setValue(PART, Part.LEFT);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) {
            BlockPos other = pos.relative(toPartner(state));
            level.setBlock(other, state.setValue(PART, Part.RIGHT), 3);
            level.updateNeighborsAt(pos, Blocks.AIR);
            state.updateNeighbourShapes(level, pos, 3);
        }
    }

    /** If one half goes away, the other half goes with it. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level,
                                     ScheduledTickAccess tickAccess,
                                     BlockPos pos, Direction direction,
                                     BlockPos neighborPos, BlockState neighborState,
                                     RandomSource random) {
        if (direction == toPartner(state)) {
            boolean partnerOk = neighborState.is(this)
                    && neighborState.getValue(FACING) == state.getValue(FACING)
                    && neighborState.getValue(PART)   != state.getValue(PART);
            if (!partnerOk) return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, tickAccess, pos,
                direction, neighborPos, neighborState, random);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level,
                                  BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(PART)).get(state.getValue(FACING));
    }

    @Override
    public boolean useShapeForLightOcclusion(BlockState state) { return true; }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hitResult) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;

        // the block entity lives in the LEFT half
        BlockPos benchPos = state.getValue(PART) == Part.LEFT ? pos : pos.relative(toPartner(state));
        BlockEntity be = level.getBlockEntity(benchPos);
        if (be instanceof SmithingBenchBlockEntity bench) {
            player.openMenu(bench);
            player.awardStat(Stats.INTERACT_WITH_CRAFTING_TABLE);
        }
        return InteractionResult.CONSUME;
    }

    @Nullable @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.LEFT ? new SmithingBenchBlockEntity(pos, state) : null;
    }
}