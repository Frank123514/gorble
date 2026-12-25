package net.got.client;

import net.got.GotMod;
import net.minecraft.world.item.crafting.RecipeMap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;

/** Keeps the synced recipes for JEI. Runs before JEI's own listener (which is LOWEST). */
@EventBusSubscriber(modid = GotMod.MODID, value = Dist.CLIENT)
public final class GotSyncedRecipes {

    private static RecipeMap recipes = RecipeMap.EMPTY;

    private GotSyncedRecipes() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRecipesReceived(RecipesReceivedEvent event) {
        recipes = event.getRecipeMap();
    }

    public static RecipeMap get() {
        return recipes;
    }
}
