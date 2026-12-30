package net.got.block;

import net.got.GotMod;
import net.got.init.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Hoes till loam, shovels flatten it, and trampled loam farmland stays loam. */
@EventBusSubscriber(modid = GotMod.MODID)
public final class LoamEvents {

    @SubscribeEvent
    public static void onTool(BlockEvent.BlockToolModificationEvent event) {
        BlockState state = event.getState();
        if (!state.is(ModBlocks.LOAM.get()) && !state.is(ModBlocks.LOAM_GRASS_BLOCK.get())) return;
        if (!event.getLevel().getBlockState(event.getPos().above()).isAir()
                || event.getContext().getClickedFace() == Direction.DOWN) return;
        if (event.getItemAbility() == ItemAbilities.HOE_TILL) {
            event.setFinalState(ModBlocks.LOAM_FARMLAND.get().defaultBlockState());
        } else if (event.getItemAbility() == ItemAbilities.SHOVEL_FLATTEN) {
            event.setFinalState(ModBlocks.LOAM_PATH.get().defaultBlockState());
        }
    }

    @SubscribeEvent
    public static void onTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (!event.getState().is(ModBlocks.LOAM_FARMLAND.get()) || !(event.getLevel() instanceof Level level)) return;
        event.setCanceled(true);
        level.setBlockAndUpdate(event.getPos(), Block.pushEntitiesUp(event.getState(),
                ModBlocks.LOAM.get().defaultBlockState(), level, event.getPos()));
    }

    private LoamEvents() {}
}
