package net.got.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** State for the two-wide vanilla fletching table. SINGLE covers tables already in the world. */
public final class FletchingTableParts {

    public enum Part implements StringRepresentable {
        SINGLE("single"), LEFT("left"), RIGHT("right");

        private final String name;
        Part(String name) { this.name = name; }

        @Override public String getSerializedName() { return name; }
    }

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part>      PART   = EnumProperty.create("part", Part.class);

    private FletchingTableParts() {}

    public static Direction toPartner(BlockState state) {
        Direction facing = state.getValue(FACING);
        return state.getValue(PART) == Part.LEFT ? facing.getCounterClockWise() : facing.getClockWise();
    }

    /** The clicked block becomes the LEFT half; null if there is no room for the RIGHT half. */
    public static BlockState placement(BlockState base, BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        BlockPos other = ctx.getClickedPos().relative(facing.getCounterClockWise());
        Level level = ctx.getLevel();
        if (!level.getBlockState(other).canBeReplaced(ctx) || !level.getWorldBorder().isWithinBounds(other)) return null;
        return base.setValue(FACING, facing).setValue(PART, Part.LEFT);
    }
}
