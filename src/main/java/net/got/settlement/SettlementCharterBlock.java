package net.got.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The heart of a settlement. It runs on saved scheduled ticks, so it needs no block entity. */
public class SettlementCharterBlock extends Block {

    public SettlementCharterBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        if (!level.isClientSide()) level.scheduleTick(pos, this, Settlement.INTERVAL);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, Settlement.INTERVAL);
        Settlement.update(level, pos);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (level instanceof ServerLevel server && placer instanceof ServerPlayer player) {
            Settlement.Scan scan = Settlement.scan(server, pos);
            int homes = scan.homes().size();
            player.sendSystemMessage(Component.literal(homes > 0
                    ? "Charter placed. " + homes + " usable beds found. Settlers will start to arrive."
                    : "Charter placed. Beds are needed, each with a roof and a door. Found "
                            + scan.noRoof() + " with no roof and " + scan.noDoor() + " with no door."));
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
            Settlement.sendInfo(server, pos, serverPlayer);
        }
        return InteractionResult.SUCCESS;
    }
}
