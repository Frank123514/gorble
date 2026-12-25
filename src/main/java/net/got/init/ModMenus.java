package net.got.init;

import net.got.GotMod;
import net.got.menu.OvenMenu;
import net.got.menu.SmithyMenu;
import net.got.menu.AlloyMenu;
import net.got.menu.SmithingAnvilMenu;
import net.got.menu.SmithingBenchMenu;
import net.got.menu.HeatTreatingMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModMenus {

    public static final DeferredRegister<MenuType<?>> REGISTRY =
            DeferredRegister.create(Registries.MENU, GotMod.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<net.got.menu.NpcTradeMenu>> NPC_TRADE =
            REGISTRY.register("npc_trade", () ->
                    new MenuType<>(net.got.menu.NpcTradeMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<OvenMenu>> OVEN =
            REGISTRY.register("oven", () ->
                    new MenuType<>(OvenMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<SmithyMenu>> SMITHY =
            REGISTRY.register("smithy", () ->
                    new MenuType<>(SmithyMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<AlloyMenu>> ALLOY =
            REGISTRY.register("alloy", () ->
                    new MenuType<>(AlloyMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<SmithingAnvilMenu>> SMITHING_ANVIL =
            REGISTRY.register("smithing_anvil", () ->
                    new MenuType<>(SmithingAnvilMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<SmithingBenchMenu>> SMITHING_BENCH =
            REGISTRY.register("smithing_bench", () ->
                    new MenuType<>(SmithingBenchMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<SmithingBenchMenu>> BOWYER_BENCH =
            REGISTRY.register("bowyer_bench", () ->
                    new MenuType<>(SmithingBenchMenu::bowyer, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<SmithingBenchMenu>> FLETCHER_BENCH =
            REGISTRY.register("fletcher_bench", () ->
                    new MenuType<>(SmithingBenchMenu::fletcher, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<HeatTreatingMenu>> HEAT_TREATING =
            REGISTRY.register("heat_treating", () ->
                    new MenuType<>(HeatTreatingMenu::new, FeatureFlags.DEFAULT_FLAGS));
}