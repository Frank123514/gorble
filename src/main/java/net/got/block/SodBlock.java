package net.got.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Full sod block. Behaves like a decorative grass block: it does not spread,
 * and a shovel flattens it into a dirt path (same as the sod slab/stairs do).
 */
public class SodBlock extends Block {

    public static final MapCodec<SodBlock> CODEC = simpleCodec(SodBlock::new);

    public SodBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<SodBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockState getToolModifiedState(@NotNull BlockState state, @NotNull UseOnContext context,
                                            @NotNull ItemAbility itemAbility, boolean simulate) {
        if (itemAbility != ItemAbilities.SHOVEL_FLATTEN) {
            return super.getToolModifiedState(state, context, itemAbility, simulate);
        }
        return Blocks.DIRT_PATH.defaultBlockState();
    }
}
