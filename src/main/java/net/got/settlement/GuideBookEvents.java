package net.got.settlement;

import java.util.Arrays;
import java.util.List;

import net.got.GotMod;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Gives every player the settlement guide once, in the hotbar where there is room. */
@EventBusSubscriber(modid = GotMod.MODID)
public final class GuideBookEvents {

    private static final String GIVEN_KEY = "got_guide_given";

    private static final String[] PAGES = {
            "BUILDING A SETTLEMENT\n\nCraft a Settlement Charter from a book and any planks. Place it, then right-click it.\n\nIt searches 64 blocks each way.",
            "HOMES\n\nA home bed needs a roof over it and a door within 12 blocks.\n\nSettlers arrive one a minute. Two per home: a man, then a woman, make a family.",
            "WORKSHOPS\n\nA work block with a painted hanging sign close by. Paint signs in a loom.\n\nSmith: forge\nBaker: oven\nCarpenter: carpentry bench",
            "Bowyer: bowyer bench\nFletcher: fletching table\nButcher: smoker\nMason: stonecutter\nAlehouse: barrel",
            "CLAIMING\n\nPlace a charter in a hamlet or town to claim it. The people living there become your settlers.",
            "FARMS\n\nNo sign needed. Put a composter and a barrel side by side. A farmer works 16x16 around it and fills the barrel.",
            "GROWTH\n\n2 workers: village.\n\n4 workers: town. Your smith becomes a master armorer, and a jobless man becomes his apprentice."
    };

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || player.getPersistentData().getBooleanOr(GIVEN_KEY, false)) return;

        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> pages = Arrays.stream(PAGES)
                .map(text -> Filterable.passThrough((Component) Component.literal(text)))
                .toList();
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                Filterable.passThrough("Settlement Guide"), "A Maester", 0, pages, true));

        boolean placed = false;
        for (int slot = 0; slot < 9 && !placed; slot++) {
            if (player.getInventory().getItem(slot).isEmpty()) {
                player.getInventory().setItem(slot, book);
                placed = true;
            }
        }
        // Full hotbar: use the backpack, or drop it at their feet.
        if (!placed && !player.getInventory().add(book)) player.drop(book, false);
        player.getPersistentData().putBoolean(GIVEN_KEY, true);
    }

    /** Keeps the "already given" mark through death, so respawning doesn't hand out another. */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.getOriginal().getPersistentData().getBooleanOr(GIVEN_KEY, false)) {
            event.getEntity().getPersistentData().putBoolean(GIVEN_KEY, true);
        }
    }

    private GuideBookEvents() {}
}
