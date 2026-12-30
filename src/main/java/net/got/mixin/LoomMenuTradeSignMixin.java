package net.got.mixin;

import java.util.List;

import net.got.init.ModDataComponents;
import net.got.sign.TradeSignPatternItem;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPattern;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Loom: hanging sign (banner slot) + trade sign pattern (pattern slot) = painted sign. No dye. */
@Mixin(LoomMenu.class)
public abstract class LoomMenuTradeSignMixin extends AbstractContainerMenu {

    @Shadow(remap = false) private List<Holder<BannerPattern>> selectablePatterns;
    @Shadow(remap = false) @Final private DataSlot selectedBannerPatternIndex;

    private LoomMenuTradeSignMixin(MenuType<?> type, int id) {
        super(type, id);
    }

    @Inject(remap = false, method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
            at = @At("TAIL"))
    private void got$acceptSignItems(int id, Inventory inventory, ContainerLevelAccess access, CallbackInfo ci) {
        got$widen(0, true);
        got$widen(2, false);
    }

    /** Swaps in a slot that takes what the vanilla one takes, plus our items. */
    private void got$widen(int index, boolean signSlot) {
        Slot old = slots.get(index);
        Slot wider = new Slot(old.container, old.getContainerSlot(), old.x, old.y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return old.mayPlace(stack) || (signSlot
                        ? stack.getItem() instanceof HangingSignItem
                        : stack.getItem() instanceof TradeSignPatternItem);
            }

            @Override
            public Identifier getNoItemIcon() {
                return old.getNoItemIcon();
            }
        };
        wider.index = old.index;
        slots.set(index, wider);
    }

    @Inject(remap = false, method = "slotsChanged", at = @At("HEAD"), cancellable = true)
    private void got$paintSign(Container container, CallbackInfo ci) {
        ItemStack base = slots.get(0).getItem();
        ItemStack pattern = slots.get(2).getItem();
        boolean sign = base.getItem() instanceof HangingSignItem;
        if (!sign && !(pattern.getItem() instanceof TradeSignPatternItem)) return; // normal banner work

        ItemStack result = ItemStack.EMPTY;
        if (sign && pattern.getItem() instanceof TradeSignPatternItem trade
                && base.get(ModDataComponents.TRADE_SIGN.get()) != trade.trade()) {
            result = base.copyWithCount(1);
            result.set(ModDataComponents.TRADE_SIGN.get(), trade.trade());
        }
        selectablePatterns = List.of();
        selectedBannerPatternIndex.set(-1);
        slots.get(3).set(result);
        broadcastChanges();
        ci.cancel();
    }

    @Inject(remap = false, method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void got$shiftClick(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        if (index < 4) return; // loom's own slots behave as normal
        ItemStack stack = slots.get(index).getItem();
        int target = stack.getItem() instanceof HangingSignItem ? 0
                : stack.getItem() instanceof TradeSignPatternItem ? 2 : -1;
        if (target < 0) return;
        if (moveItemStackTo(stack, target, target + 1, false)) slots.get(index).setChanged();
        cir.setReturnValue(ItemStack.EMPTY);
    }
}
