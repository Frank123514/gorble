package net.got.event;

import net.got.GotMod;
import net.got.init.ModRecipeTypes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

@EventBusSubscriber(modid = GotMod.MODID)
public final class BenchRecipeSync {

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        event.sendRecipes(ModRecipeTypes.SMITHING_BENCH.get(),
                ModRecipeTypes.BOWYER_BENCH.get(),
                ModRecipeTypes.FLETCHER_BENCH.get(),
                ModRecipeTypes.OVEN.get());
    }
}
