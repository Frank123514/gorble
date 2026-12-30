package net.got.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.LoomScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.item.HangingSignItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The loom screen assumes every result is a banner; skip that step for a painted sign. */
@Mixin(LoomScreen.class)
public abstract class LoomScreenTradeSignMixin extends AbstractContainerScreen<LoomMenu> {

    private LoomScreenTradeSignMixin(LoomMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(remap = false, method = "containerChanged", at = @At("HEAD"), cancellable = true)
    private void got$skipSignResult(CallbackInfo ci) {
        if (menu.getResultSlot().getItem().getItem() instanceof HangingSignItem) ci.cancel();
    }
}
