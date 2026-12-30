package net.got.sign;

import net.got.GotMod;
import net.got.init.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.HangingSignBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

@EventBusSubscriber(modid = GotMod.MODID)
public final class TradeSignEvents {

    /** Paint with a pattern, or scrape off with an axe. Waxed signs are locked. */
    @SubscribeEvent
    public static void onRightClickSign(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        if (!(level.getBlockEntity(pos) instanceof HangingSignBlockEntity sign)) return;

        Player player = event.getEntity();
        if (sign.isWaxed() || !player.mayBuild()) return;

        ItemStack held = event.getItemStack();
        if (held.getItem() instanceof TradeSignPatternItem pattern) {
            if (!level.isClientSide()
                    && (!sign.hasData(TradeSignAttachments.EMBLEM)
                    || sign.getData(TradeSignAttachments.EMBLEM) != pattern.trade())) {
                sign.setData(TradeSignAttachments.EMBLEM, pattern.trade());
                play(level, pos, SoundEvents.DYE_USE);
            }
        } else if (held.getItem() instanceof AxeItem && sign.hasData(TradeSignAttachments.EMBLEM)) {
            if (!level.isClientSide()) {
                sign.removeData(TradeSignAttachments.EMBLEM);
                play(level, pos, SoundEvents.AXE_STRIP);
                held.hurtAndBreak(1, player, event.getHand());
            }
        } else {
            return;
        }

        // Stops the sign's text editor from opening as well.
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** A painted sign keeps its emblem when broken. */
    @SubscribeEvent
    public static void onSignDrops(BlockDropsEvent event) {
        if (!(event.getBlockEntity() instanceof HangingSignBlockEntity sign)
                || !sign.hasData(TradeSignAttachments.EMBLEM)) return;

        TradeSign trade = sign.getData(TradeSignAttachments.EMBLEM);
        for (ItemEntity drop : event.getDrops()) {
            if (drop.getItem().getItem() instanceof HangingSignItem) {
                drop.getItem().set(ModDataComponents.TRADE_SIGN.get(), trade);
            }
        }
    }

    /** Placing a painted sign item puts the emblem back on the block. */
    @SubscribeEvent
    public static void onSignPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos().immutable();
        if (!(level.getBlockEntity(pos) instanceof HangingSignBlockEntity sign)) return;

        TradeSign trade = sign.components().get(ModDataComponents.TRADE_SIGN.get());
        if (trade == null) return;

        // Wait a tick so clients have the new block before the attachment sync arrives.
        GotMod.queueServerWork(1, () -> {
            if (level.getBlockEntity(pos) == sign) {
                sign.setData(TradeSignAttachments.EMBLEM, trade);
            }
        });
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        TradeSign trade = event.getItemStack().get(ModDataComponents.TRADE_SIGN.get());
        if (trade != null) {
            event.getToolTip().add(Component.translatable(trade.translationKey())
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    private static void play(Level level, BlockPos pos, SoundEvent sound) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    private TradeSignEvents() {}
}
