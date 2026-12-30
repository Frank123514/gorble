#!/usr/bin/env python3
"""
Installs into the mod:
  1. Trade sign patterns for hanging signs (baker, smith, mason, alehouse, butcher, carpenter, fletcher, bowyer)
  2. A Master Armorer occupation, separate from the Smith, with forge and anvil work
  3. Occupation names on NPCs ("Smith Torrhen")

Usage (close Minecraft first):
    python install_got_update.py path/to/your/project
With no path it uses the current folder. It is safe to run twice, and safe if you already unzipped
the earlier trade sign zip. Changed files are backed up to .got_update_backup/. If any edit does not
match your code, nothing is written.
"""
import base64
import pathlib
import shutil
import sys

# ---- new Java files --------------------------------------------------------
JAVA = {}

JAVA['src/main/java/net/got/client/renderer/TradeHangingSignRenderer.java'] = r'''package net.got.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.got.sign.TradeSign;
import net.got.sign.TradeSignAttachments;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.HangingSignRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.blockentity.state.SignRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Draws the vanilla hanging sign, then the trade emblem (if any) on both faces of its board. */
public class TradeHangingSignRenderer
        implements BlockEntityRenderer<SignBlockEntity, TradeHangingSignRenderer.State> {

    // The emblem is 12x8 pixels. The board face is at 1/16 and vanilla draws text at about 0.073,
    // so this sits between them: any text stays readable on top of the emblem.
    private static final float HALF_WIDTH = 6.0F / 16.0F;
    private static final float HALF_HEIGHT = 4.0F / 16.0F;
    private static final float DEPTH = 1.0F / 16.0F + 0.001F;

    private final HangingSignRenderer vanilla;

    public TradeHangingSignRenderer(BlockEntityRendererProvider.Context ctx) {
        this.vanilla = new HangingSignRenderer(ctx);
    }

    public static class State extends BlockEntityRenderState {
        SignRenderState sign;
        @Nullable TradeSign trade;
        float yRot;
    }

    @Override
    public State createRenderState() {
        State state = new State();
        state.sign = vanilla.createRenderState();
        return state;
    }

    @Override
    public void extractRenderState(SignBlockEntity be, State state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderState.extractBase(be, state, crumblingOverlay);
        vanilla.extractRenderState(be, state.sign, partialTick, cameraPos, crumblingOverlay);
        state.trade = be.hasData(TradeSignAttachments.EMBLEM)
                ? be.getData(TradeSignAttachments.EMBLEM) : null;
        BlockState block = be.getBlockState();
        if (block.getBlock() instanceof SignBlock signBlock) {
            state.yRot = signBlock.getYRotationDegrees(block);
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector,
                       CameraRenderState cameraState) {
        vanilla.submit(state.sign, poseStack, collector, cameraState);
        if (state.trade == null) return;

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.3125F, 0.5F); // centre of the board
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.yRot));
        int light = state.lightCoords;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(state.trade.texture()),
                (pose, buffer) -> {
                    face(pose, buffer, light, 1.0F);
                    face(pose, buffer, light, -1.0F);
                });
        poseStack.popPose();
    }

    /** side is 1 for the front face and -1 for the back, which is mirrored so it reads the same. */
    private static void face(PoseStack.Pose pose, VertexConsumer buffer, int light, float side) {
        vertex(pose, buffer, light, side, -HALF_WIDTH, -HALF_HEIGHT, 0.0F, 1.0F);
        vertex(pose, buffer, light, side, HALF_WIDTH, -HALF_HEIGHT, 1.0F, 1.0F);
        vertex(pose, buffer, light, side, HALF_WIDTH, HALF_HEIGHT, 1.0F, 0.0F);
        vertex(pose, buffer, light, side, -HALF_WIDTH, HALF_HEIGHT, 0.0F, 0.0F);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int light, float side,
                               float x, float y, float u, float v) {
        buffer.addVertex(pose, x * side, y, DEPTH * side)
                .setColor(-1)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0.0F, 0.0F, side);
    }
}
'''

JAVA['src/main/java/net/got/event/entity/npc/goal/ForgeWorkGoal.java'] = r'''package net.got.event.entity.npc.goal;

import net.got.block.BellowsBlockEntity;
import net.got.block.CarpentryBenchBlock;
import net.got.block.ForgeBlock;
import net.got.block.ForgeBlockEntity;
import net.got.block.SmithingAnvilBlock;
import net.got.event.entity.npc.data.NpcOccupation;
import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * Daytime work for smiths and master armorers. Both heat at a forge, and alloy at one with bellows.
 * Only master armorers also hammer at the smithing anvil. This is visible work only: it never
 * takes, makes or changes items in the player's blocks.
 */
public class ForgeWorkGoal extends Goal {

    private static final int RADIUS = 8;
    private static final int WORK_TICKS = 200;
    private static final int TRAVEL_TIMEOUT = 200;

    private final SmallfolkEntity npc;
    private @Nullable BlockPos station;
    private @Nullable BlockPos stand;
    private boolean atAnvil;
    private boolean anvilNext;
    private boolean alloyNext;
    private boolean alloying;
    private boolean arrived;
    private int workTicks;
    private int travelTicks;
    private long nextSearch;

    public ForgeWorkGoal(SmallfolkEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private boolean canWorkNow() {
        return npc.getOccupation().worksForge() && !npc.isChild() && !npc.isTalking()
                && !npc.isSleeping() && !SmallfolkEntity.isNight(npc.level());
    }

    @Override
    public boolean canUse() {
        if (!(npc.level() instanceof ServerLevel level) || !canWorkNow()) return false;
        long now = level.getGameTime();
        if (now < nextSearch) return false;
        nextSearch = now + 100 + npc.getRandom().nextInt(100);
        return findStation(level);
    }

    private boolean findStation(ServerLevel level) {
        NpcOccupation job = npc.getOccupation();
        BlockPos origin = npc.getHome() != null ? npc.getHome() : npc.blockPosition();
        BlockPos forge = null;
        BlockPos anvil = null;
        for (BlockPos p : BlockPos.betweenClosed(origin.offset(-RADIUS, -2, -RADIUS),
                origin.offset(RADIUS, 2, RADIUS))) {
            BlockState state = level.getBlockState(p);
            if (state.getBlock() instanceof ForgeBlock) {
                if (forge == null || p.distSqr(origin) < forge.distSqr(origin)) forge = p.immutable();
            } else if (job.worksAnvil() && state.getBlock() instanceof SmithingAnvilBlock
                    && !(state.getBlock() instanceof CarpentryBenchBlock)) {
                if (anvil == null || p.distSqr(origin) < anvil.distSqr(origin)) anvil = p.immutable();
            }
        }

        atAnvil = anvil != null && (anvilNext || forge == null);
        station = atAnvil ? anvil : forge;
        if (station == null) return false;
        anvilNext = !atAnvil;
        stand = findStand(level, station);
        return stand != null;
    }

    /** A reachable spot beside the station, preferring its front. */
    private @Nullable BlockPos findStand(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Direction front = state.hasProperty(ForgeBlock.FACING)
                ? state.getValue(ForgeBlock.FACING) : Direction.NORTH;
        for (Direction side : new Direction[]{front, front.getClockWise(),
                front.getCounterClockWise(), front.getOpposite()}) {
            BlockPos p = pos.relative(side);
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) continue;
            if (level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) continue;
            Path path = npc.getNavigation().createPath(p, 0);
            if (path != null && path.canReach()) return p;
        }
        return null;
    }

    @Override
    public void start() {
        arrived = false;
        workTicks = 0;
        travelTicks = 0;
        walk();
    }

    private void walk() {
        npc.getNavigation().moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 1.0);
    }

    @Override
    public boolean canContinueToUse() {
        if (station == null || stand == null || !canWorkNow()) return false;
        BlockState state = npc.level().getBlockState(station);
        boolean stillThere = atAnvil
                ? npc.getOccupation().worksAnvil() && state.getBlock() instanceof SmithingAnvilBlock
                : state.getBlock() instanceof ForgeBlock;
        return stillThere && workTicks < WORK_TICKS && travelTicks < TRAVEL_TIMEOUT;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (!(npc.level() instanceof ServerLevel level) || station == null || stand == null) return;

        if (!arrived) {
            double dx = stand.getX() + 0.5 - npc.getX();
            double dz = stand.getZ() + 0.5 - npc.getZ();
            if (dx * dx + dz * dz > 0.8 || Math.abs(stand.getY() - npc.getY()) > 1.2) {
                travelTicks++;
                if (npc.getNavigation().isDone()) walk();
                return;
            }
            arrived = true;
            npc.getNavigation().stop();
            alloying = !atAnvil && alloyNext
                    && level.getBlockEntity(station) instanceof ForgeBlockEntity forge
                    && forge.hasBellowsOnBothSides(level);
            if (!atAnvil) alloyNext = !alloyNext;
        }

        double x = station.getX() + 0.5;
        double y = station.getY() + (atAnvil ? 1.0 : 0.6);
        double z = station.getZ() + 0.5;
        npc.getLookControl().setLookAt(x, y, z);

        if (workTicks++ % 20 != 0) return;
        if (atAnvil) {
            npc.swing(InteractionHand.MAIN_HAND);
            level.playSound(null, station, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.4F, 1.1F);
            level.sendParticles(ParticleTypes.CRIT, x, y, z, 6, 0.15, 0.1, 0.15, 0.0);
            return;
        }
        level.playSound(null, station, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.FLAME, x, station.getY() + 1.05, z,
                alloying ? 8 : 3, 0.2, 0.05, 0.2, 0.01);
        if (alloying) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (level.getBlockEntity(station.relative(side)) instanceof BellowsBlockEntity bellows) {
                    bellows.tryStartPump();
                }
            }
        } else if (workTicks % 40 == 1) {
            npc.swing(InteractionHand.MAIN_HAND);
        }
    }

    @Override
    public void stop() {
        npc.getNavigation().stop();
        station = null;
        stand = null;
        nextSearch = npc.level().getGameTime() + 60 + npc.getRandom().nextInt(120);
    }
}
'''

JAVA['src/main/java/net/got/sign/TradeSign.java'] = r'''package net.got.sign;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.got.GotMod;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;

/**
 * The trade emblems that can be painted on a hanging sign.
 * To add a trade: add a constant here, its item in ModItems, and its textures and lang lines.
 */
public enum TradeSign implements StringRepresentable {
    BAKER, SMITH, MASON, ALEHOUSE, BUTCHER, CARPENTER, FLETCHER, BOWYER;

    public static final Codec<TradeSign> CODEC = StringRepresentable.fromEnum(TradeSign::values);

    public static final StreamCodec<ByteBuf, TradeSign> STREAM_CODEC =
            ByteBufCodecs.STRING_UTF8.map(
                    name -> valueOf(name.toUpperCase(java.util.Locale.ROOT)),
                    TradeSign::getSerializedName);

    private final Identifier texture = Identifier.fromNamespaceAndPath(
            GotMod.MODID, "textures/entity/trade_sign/" + getSerializedName() + ".png");

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public Identifier texture() {
        return texture;
    }

    public String translationKey() {
        return "trade_sign.got." + getSerializedName();
    }
}
'''

JAVA['src/main/java/net/got/sign/TradeSignAttachments.java'] = r'''package net.got.sign;

import java.util.function.Supplier;

import net.got.GotMod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The emblem on a placed hanging sign: a saved, synced attachment on the block entity.
 * Always check hasData first; the BAKER default is only there because the builder needs one.
 */
public final class TradeSignAttachments {

    public static final DeferredRegister<AttachmentType<?>> REGISTRY =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, GotMod.MODID);

    public static final Supplier<AttachmentType<TradeSign>> EMBLEM = REGISTRY.register("trade_sign",
            () -> AttachmentType.builder(() -> TradeSign.BAKER)
                    .serialize(TradeSign.CODEC.fieldOf("trade"))
                    .sync(TradeSign.STREAM_CODEC)
                    .build());

    public static void register(IEventBus bus) {
        REGISTRY.register(bus);
    }

    private TradeSignAttachments() {}
}
'''

JAVA['src/main/java/net/got/sign/TradeSignEvents.java'] = r'''package net.got.sign;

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
'''

JAVA['src/main/java/net/got/sign/TradeSignPatternItem.java'] = r'''package net.got.sign;

import net.minecraft.world.item.Item;

/** A reusable pattern: right-click a hanging sign with it to paint its emblem. */
public class TradeSignPatternItem extends Item {

    private final TradeSign trade;

    public TradeSignPatternItem(TradeSign trade, Properties properties) {
        super(properties);
        this.trade = trade;
    }

    public TradeSign trade() {
        return trade;
    }
}
'''

# ---- new textures and item models (base64) -----------------------------------
ASSETS = {
    'src/main/resources/assets/got/items/alehouse_sign_pattern.json':
        'ewogICJtb2RlbCI6IHsKICAgICJ0eXBlIjogIm1pbmVjcmFmdDptb2RlbCIsCiAgICAibW9kZWwiOiAiZ290Oml0ZW0vYWxlaG91c2Vfc2lnbl9wYXR0ZXJuIgogIH0KfQo=',
    'src/main/resources/assets/got/items/baker_sign_pattern.json':
        'ewogICJtb2RlbCI6IHsKICAgICJ0eXBlIjogIm1pbmVjcmFmdDptb2RlbCIsCiAgICAibW9kZWwiOiAiZ290Oml0ZW0vYmFrZXJfc2lnbl9wYXR0ZXJuIgogIH0KfQo=',
    'src/main/resources/assets/got/items/bowyer_sign_pattern.json':
        'ewogICJtb2RlbCI6IHsKICAgICJ0eXBlIjogIm1pbmVjcmFmdDptb2RlbCIsCiAgICAibW9kZWwiOiAiZ290Oml0ZW0vYm93eWVyX3NpZ25fcGF0dGVybiIKICB9Cn0K',
    'src/main/resources/assets/got/items/butcher_sign_pattern.json':
        'ewogICJtb2RlbCI6IHsKICAgICJ0eXBlIjogIm1pbmVjcmFmdDptb2RlbCIsCiAgICAibW9kZWwiOiAiZ290Oml0ZW0vYnV0Y2hlcl9zaWduX3BhdHRlcm4iCiAgfQp9Cg==',
    'src/main/resources/assets/got/items/carpenter_sign_pattern.json':
        'ewogICJtb2RlbCI6IHsKICAgICJ0eXBlIjogIm1pbmVjcmFmdDptb2RlbCIsCiAgICAibW9kZWwiOiAiZ290Oml0ZW0vY2FycGVudGVyX3NpZ25fcGF0dGVybiIKICB9Cn0K',
    'src/main/resources/assets/got/items/fletcher_sign_pattern.json':
        'ewogICJtb2RlbCI6IHsKICAgICJ0eXBlIjogIm1pbmVjcmFmdDptb2RlbCIsCiAgICAibW9kZWwiOiAiZ290Oml0ZW0vZmxldGNoZXJfc2lnbl9wYXR0ZXJuIgogIH0KfQo=',
    'src/main/resources/assets/got/items/mason_sign_pattern.json':
        'ewogICJtb2RlbCI6IHsKICAgICJ0eXBlIjogIm1pbmVjcmFmdDptb2RlbCIsCiAgICAibW9kZWwiOiAiZ290Oml0ZW0vbWFzb25fc2lnbl9wYXR0ZXJuIgogIH0KfQo=',
    'src/main/resources/assets/got/items/smith_sign_pattern.json':
        'ewogICJtb2RlbCI6IHsKICAgICJ0eXBlIjogIm1pbmVjcmFmdDptb2RlbCIsCiAgICAibW9kZWwiOiAiZ290Oml0ZW0vc21pdGhfc2lnbl9wYXR0ZXJuIgogIH0KfQo=',
    'src/main/resources/assets/got/models/item/alehouse_sign_pattern.json':
        'ewogICJwYXJlbnQiOiAibWluZWNyYWZ0Oml0ZW0vZ2VuZXJhdGVkIiwKICAidGV4dHVyZXMiOiB7CiAgICAibGF5ZXIwIjogImdvdDppdGVtL2FsZWhvdXNlX3NpZ25fcGF0dGVybiIKICB9Cn0K',
    'src/main/resources/assets/got/models/item/baker_sign_pattern.json':
        'ewogICJwYXJlbnQiOiAibWluZWNyYWZ0Oml0ZW0vZ2VuZXJhdGVkIiwKICAidGV4dHVyZXMiOiB7CiAgICAibGF5ZXIwIjogImdvdDppdGVtL2Jha2VyX3NpZ25fcGF0dGVybiIKICB9Cn0K',
    'src/main/resources/assets/got/models/item/bowyer_sign_pattern.json':
        'ewogICJwYXJlbnQiOiAibWluZWNyYWZ0Oml0ZW0vZ2VuZXJhdGVkIiwKICAidGV4dHVyZXMiOiB7CiAgICAibGF5ZXIwIjogImdvdDppdGVtL2Jvd3llcl9zaWduX3BhdHRlcm4iCiAgfQp9Cg==',
    'src/main/resources/assets/got/models/item/butcher_sign_pattern.json':
        'ewogICJwYXJlbnQiOiAibWluZWNyYWZ0Oml0ZW0vZ2VuZXJhdGVkIiwKICAidGV4dHVyZXMiOiB7CiAgICAibGF5ZXIwIjogImdvdDppdGVtL2J1dGNoZXJfc2lnbl9wYXR0ZXJuIgogIH0KfQo=',
    'src/main/resources/assets/got/models/item/carpenter_sign_pattern.json':
        'ewogICJwYXJlbnQiOiAibWluZWNyYWZ0Oml0ZW0vZ2VuZXJhdGVkIiwKICAidGV4dHVyZXMiOiB7CiAgICAibGF5ZXIwIjogImdvdDppdGVtL2NhcnBlbnRlcl9zaWduX3BhdHRlcm4iCiAgfQp9Cg==',
    'src/main/resources/assets/got/models/item/fletcher_sign_pattern.json':
        'ewogICJwYXJlbnQiOiAibWluZWNyYWZ0Oml0ZW0vZ2VuZXJhdGVkIiwKICAidGV4dHVyZXMiOiB7CiAgICAibGF5ZXIwIjogImdvdDppdGVtL2ZsZXRjaGVyX3NpZ25fcGF0dGVybiIKICB9Cn0K',
    'src/main/resources/assets/got/models/item/mason_sign_pattern.json':
        'ewogICJwYXJlbnQiOiAibWluZWNyYWZ0Oml0ZW0vZ2VuZXJhdGVkIiwKICAidGV4dHVyZXMiOiB7CiAgICAibGF5ZXIwIjogImdvdDppdGVtL21hc29uX3NpZ25fcGF0dGVybiIKICB9Cn0K',
    'src/main/resources/assets/got/models/item/smith_sign_pattern.json':
        'ewogICJwYXJlbnQiOiAibWluZWNyYWZ0Oml0ZW0vZ2VuZXJhdGVkIiwKICAidGV4dHVyZXMiOiB7CiAgICAibGF5ZXIwIjogImdvdDppdGVtL3NtaXRoX3NpZ25fcGF0dGVybiIKICB9Cn0K',
    'src/main/resources/assets/got/textures/entity/trade_sign/alehouse.png':
        'iVBORw0KGgoAAAANSUhEUgAAAAwAAAAICAYAAADN5B7xAAAAh0lEQVR4nGNggAI1CYH/H17dQsFqEgL/GdAAE0zxqUun0OUYTl06xYCuiQXG6ErwYsjLE0DRMGnSB7jtDAwMDLdefGBkgkkaqElg2AATu/XiA2NLhA6DmoTAfyYMVQQAXMOFWy8wJGFiahIC/2tWXCHNSbdefGBkYGBgYET2FC4AU8zAwMAAAI9TPFISXctJAAAAAElFTkSuQmCC',
    'src/main/resources/assets/got/textures/entity/trade_sign/baker.png':
        'iVBORw0KGgoAAAANSUhEUgAAAAwAAAAICAYAAADN5B7xAAAAgUlEQVR4nGNgIBEwInPUJAT+Y1N068UHuDpGZIXn1sRgNdUoZAlcIwtM8NyaGIZH5y4xLNnxjCHGQ4qBgYEBzj63JgauiVFNQuA/TDEMYNPEwMDAENB2iYGJgYEBRTEDAwNcATobxQ8hRiIYksg2rjn3huHWiw+McN/jCiEYgIUUAJU/N69LXBEqAAAAAElFTkSuQmCC',
    'src/main/resources/assets/got/textures/entity/trade_sign/bowyer.png':
        'iVBORw0KGgoAAAANSUhEUgAAAAwAAAAICAYAAADN5B7xAAAASUlEQVR4nGNggAI1CYH/ahIC/xkIACYY49SlUwwMDAwMqwpsiNLI8OHVLbgiNQmB/wQ1ImtA14SskQlTK5GALCcRpRDZVGIUAgDMxy8WMpi3TgAAAABJRU5ErkJggg==',
    'src/main/resources/assets/got/textures/entity/trade_sign/butcher.png':
        'iVBORw0KGgoAAAANSUhEUgAAAAwAAAAICAYAAADN5B7xAAAAbklEQVR4nGNUkxD4z4AH3HrxgRGZz8LAwMDQNWcNhkIHMzkGMz0zDHEWXCYfOPWIgYGBgQHdBTg1wECIkQiDgZoEw4VbLxjWnHvDwERIA1Yn/ajIYGBgYGDg6JiBoaBt2x1GtXNv4M5iJDWUSAYAL3EcxuS9wDQAAAAASUVORK5CYII=',
    'src/main/resources/assets/got/textures/entity/trade_sign/carpenter.png':
        'iVBORw0KGgoAAAANSUhEUgAAAAwAAAAICAYAAADN5B7xAAAAWklEQVR4nGNkIBKoSQj8Z2BgYGBE5uADLRE6DDUrrjCwqEkI/O+aswav4l97GuBsplsvPjCWpYTg1VCz4gpCAwMDAwMxmrACNQmB/ykZRf+x0TCMVRM2mmwAAJCmJyCnxL7NAAAAAElFTkSuQmCC',
    'src/main/resources/assets/got/textures/entity/trade_sign/fletcher.png':
        'iVBORw0KGgoAAAANSUhEUgAAAAwAAAAICAYAAADN5B7xAAAAVklEQVR4nGNgIBEwrtBR+Q/jRFy5w0iUrg+vbv1foaPyH1kzDKhJCPxXkxDAEMepSU1C4P+GLXvgmhhhjJYIHZwuYHNpYGBgYGAoSwkh3QaS/UByKAEA/e47e4YyWpoAAAAASUVORK5CYII=',
    'src/main/resources/assets/got/textures/entity/trade_sign/mason.png':
        'iVBORw0KGgoAAAANSUhEUgAAAAwAAAAICAYAAADN5B7xAAAAfElEQVR4nGNkYGBgUJMQ+M+ABm69+MCILsbAwMDAAmN0zVkDF9yyZRsDw4Z5/2GaYAbeevGBkQXDCDSgJiHwH2ZYWUrIf7iGspQQBgYGBoYQIxGGQ+feEDIHYdqqApv/yH5SkxD4n5JRBBdjIs4oBCBZA0rQITsFPYRgYgChdCxZ+nvzgAAAAABJRU5ErkJggg==',
    'src/main/resources/assets/got/textures/entity/trade_sign/smith.png':
        'iVBORw0KGgoAAAANSUhEUgAAAAwAAAAICAYAAADN5B7xAAAAXklEQVR4nGNgIBEwMjAwMKhJCPwnRvGtFx8YGdUkBP53zVlDlOllKSGYNtgFJGFVfGjDPIgN6BJqEgL/YZpgipDlmYhyCxKA64Y5C91JhzbMY2BgYIDbhKEBF4BpAAD9jiFWcJgK0QAAAABJRU5ErkJggg==',
    'src/main/resources/assets/got/textures/item/alehouse_sign_pattern.png':
        'iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAvUlEQVR4nGNgGGjAyMDAwBBjp/SfHM1LDt1jZIFx6jtKSNLcWNHDwMDAwMCCLuEdVMVw6tIpFDEzPTOGrevasBrEREgzAwMDw6lLpxi8g6qwGoDhgq4EL4a8PAEUsUmTPsAtYGBgQHENigsYGBgYDNQkMGyBiW1d18bQEqGD4hoMA0gFGAZcuPUCQxFMzDuoiqFmxRUUL2CEAcS5PzDE1px7gzUmMAyoWXGFgWEFMY7HYgCuuCbKAFjKGnoAADmYNoXkkfZYAAAAAElFTkSuQmCC',
    'src/main/resources/assets/got/textures/item/baker_sign_pattern.png':
        'iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAy0lEQVR4nGNgGGjAyMDAwBBjp/SfHM1LDt1jZIFx6jtKSNLcWNHDwMDAwMBEjs3IgAWboHdQFVbFW9e14TcApvHcmhisBhhB5ZENwnDBuTUxDI/OXWJYsuMZQ4yHFAMDAwOcfW5NDINRyBIU9fBYOHXrHVwzDGAzhIGBgSGg7RKDmZoQw5JD9xhRAhFZMwMDA1wDOhsZwA3Yuq6NIaAN4nRcYMmOZwwBbZdwh8HWdW0M3kFVDGvOvcFpCHpMYAQitqjCB+AGwFLW0AMA/C9Ksqb77ngAAAAASUVORK5CYII=',
    'src/main/resources/assets/got/textures/item/bowyer_sign_pattern.png':
        'iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAoUlEQVR4nGNgGGjAyMDAwBBjp/SfHM1LDt1jZIFx6jtKSNLcWNHDwMDAwMCELuEdVMXgHVRFtEEYBpy6dIqBgYGB4fyqZUQZhGEAAwMDw9Z1bQyGYVFEGYTVAGSDalZcYWiJ0MHpNbwGEANY8El6B1UxtEToMNSsuMKwdV0b8QbANDIwMDAYhkUxbA0jwQVmemZEacRpAC6nEjQAlrKGHgAAHUIsBNGgj6kAAAAASUVORK5CYII=',
    'src/main/resources/assets/got/textures/item/butcher_sign_pattern.png':
        'iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAApElEQVR4nGNgGGjAyMDAwBBjp/SfHM1LDt1jZIFx6jtKSNLcWNHDwMDAwAA3wDuoCq+GrevasIqzIHO65qzBUOBgJsdgpmeG02AWnDJQcODUI6wuNFMTIs4AGAgxEmEwUJNguHDrBcOac2/g4kzEGoALoLjgR0UGAwMDAwNHxwwMhYk1RVgDGsWAujdQp6WEYLUNOSYwohFXNBEC1AsDmJOGHgAAwqoma9IMDpkAAAAASUVORK5CYII=',
    'src/main/resources/assets/got/textures/item/carpenter_sign_pattern.png':
        'iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAApklEQVR4nGNgGGjAyMDAwBBjp/SfHM1LDt1jZIFx6jtKSNLcWNHDwMDAwMBCQB0G8A6qYmBgYGAwUxPCNAAmiQ+0ROgw1Ky4AufDDfAOqmLomrMGr+ZfexowxJhgjK3r2hjKUkLwGoBsM4YBxBqCDjACceu6NgbvoBAGu4AkhkMb5qHQ2FyBNRYghlRhpWEAFo1M2AyAGYKNRgc4DSAWwL0Ac9LQAwBK0zl3l0K1QQAAAABJRU5ErkJggg==',
    'src/main/resources/assets/got/textures/item/fletcher_sign_pattern.png':
        'iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAv0lEQVR4nGNgGGjAyMDAwBBjp/SfHM1LDt1jZIFx6jtKSNLcWNHDwMDAwMBEjs3IAO6Cs2l9cEHjWUVEGwB3gfGsIgaPfdswDIMB76AqBu+gKtwGMDAwMLy+swevIV1z1mAYAo+FU7feMTAwMDC0ROjgdC6bSwMDAwMDQ1lKCIOZmhBqLGxd18bAwMDAIKriwrDDyQvuLWQvdLlANG9d14Y9FnBphgGYZmSAFgt9ODWja8QwgJSow2oAzE9DDwAAwro9slZGI24AAAAASUVORK5CYII=',
    'src/main/resources/assets/got/textures/item/mason_sign_pattern.png':
        'iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAq0lEQVR4nGNgGGjAyMDAwBBjp/SfHM1LDt1jZIFx6jtKSNLcWNHDwMDAwMCCLOgdVIWhcOu6NrwGsaALdM1ZA2dv2bKNwTuoCm4IzAJkQzEMwAW8g6rghnsHhTCYqQlhN6AsJYSBgYGBIcRIhOHQuTcEDWZC5mxd1wZ3noGaBIZzt2zZxlCWEoIihmIAOYB2BtSsuIIhdmjDPAwxrLGALe5xpQe4AbCUNfQAAJ/gMV86xDp+AAAAAElFTkSuQmCC',
    'src/main/resources/assets/got/textures/item/smith_sign_pattern.png':
        'iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAo0lEQVR4nGNgGGjAyMDAwBBjp/SfHM1LDt1jZIFx6jtKSNLcWNHDwMDAwMBEjs3IgAWZ4x1URZSmrevaMA3wDqpi6JqzhigDvINCGMzUhFAN2LqujcE7KASuyC4gCavmQxvmMWxd1wYPAxQvIDvNO6gKbghMEwMDA0N5XBuyFioHIsxmBgZUL9gFJMHFkV2J1QAYOLRhHnkuQLeBaANgoTr0AADRdCxzlhOwegAAAABJRU5ErkJggg==',
}

# ---- edits to existing files: (file, find, replace with, already-applied marker)
EDITS = []

EDITS.append(('src/main/java/net/got/GotMod.java',
r'''        net.got.event.entity.npc.ShepherdAttachments.register(modBus);

''',
r'''        net.got.event.entity.npc.ShepherdAttachments.register(modBus);
        net.got.sign.TradeSignAttachments.register(modBus);

''',
r'''        net.got.sign.TradeSignAttachments.register(modBus);
'''))

EDITS.append(('src/main/java/net/got/client/ClientSetup.java',
r'''        event.registerBlockEntityRenderer(ModBlockEntities.SMITHING_ANVIL.get(), SmithingAnvilBlockEntityRenderer::new);

''',
r'''        event.registerBlockEntityRenderer(ModBlockEntities.SMITHING_ANVIL.get(), SmithingAnvilBlockEntityRenderer::new);
        // Replaces vanilla's renderer for every hanging sign so trade emblems can be drawn.
        event.registerBlockEntityRenderer(net.minecraft.world.level.block.entity.BlockEntityType.HANGING_SIGN,
                net.got.client.renderer.TradeHangingSignRenderer::new);

''',
r'''        // Replaces vanilla's renderer for every hanging sign so trade emblems can be drawn.
        event.registerBlockEntityRenderer(net.minecraft.world.level.block.entity.BlockEntityType.HANGING_SIGN,
                net.got.client.renderer.TradeHangingSignRenderer::new);
'''))

EDITS.append(('src/main/java/net/got/init/ModDataComponents.java',
r'''import net.got.GotMod;
import net.minecraft.core.component.DataComponentType;
''',
r'''import net.got.GotMod;
import net.got.sign.TradeSign;
import net.minecraft.core.component.DataComponentType;
''',
r'''import net.got.sign.TradeSign;
'''))

EDITS.append(('src/main/java/net/got/init/ModDataComponents.java',
r'''
    public static void register(IEventBus bus) {
''',
r'''
    /** Emblem carried by a painted hanging sign item. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<TradeSign>> TRADE_SIGN =
            REGISTRY.register("trade_sign", () -> DataComponentType.<TradeSign>builder()
                    .persistent(TradeSign.CODEC)
                    .networkSynchronized(TradeSign.STREAM_CODEC)
                    .build());

    public static void register(IEventBus bus) {
''',
r'''    /** Emblem carried by a painted hanging sign item. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<TradeSign>> TRADE_SIGN =
            REGISTRY.register("trade_sign", () -> DataComponentType.<TradeSign>builder()
                    .persistent(TradeSign.CODEC)
                    .networkSynchronized(TradeSign.STREAM_CODEC)
                    .build());

'''))

EDITS.append(('src/main/java/net/got/init/ModItems.java',
r'''
    public static final DeferredItem<Item> OVEN = block(ModBlocks.OVEN);
''',
r'''
    public static final DeferredItem<Item> BAKER_SIGN_PATTERN =
            REGISTRY.registerItem("baker_sign_pattern",
                    p -> new net.got.sign.TradeSignPatternItem(net.got.sign.TradeSign.BAKER, p.stacksTo(1)));
    public static final DeferredItem<Item> SMITH_SIGN_PATTERN =
            REGISTRY.registerItem("smith_sign_pattern",
                    p -> new net.got.sign.TradeSignPatternItem(net.got.sign.TradeSign.SMITH, p.stacksTo(1)));
    public static final DeferredItem<Item> MASON_SIGN_PATTERN =
            REGISTRY.registerItem("mason_sign_pattern",
                    p -> new net.got.sign.TradeSignPatternItem(net.got.sign.TradeSign.MASON, p.stacksTo(1)));
    public static final DeferredItem<Item> ALEHOUSE_SIGN_PATTERN =
            REGISTRY.registerItem("alehouse_sign_pattern",
                    p -> new net.got.sign.TradeSignPatternItem(net.got.sign.TradeSign.ALEHOUSE, p.stacksTo(1)));
    public static final DeferredItem<Item> BUTCHER_SIGN_PATTERN =
            REGISTRY.registerItem("butcher_sign_pattern",
                    p -> new net.got.sign.TradeSignPatternItem(net.got.sign.TradeSign.BUTCHER, p.stacksTo(1)));
    public static final DeferredItem<Item> CARPENTER_SIGN_PATTERN =
            REGISTRY.registerItem("carpenter_sign_pattern",
                    p -> new net.got.sign.TradeSignPatternItem(net.got.sign.TradeSign.CARPENTER, p.stacksTo(1)));
    public static final DeferredItem<Item> FLETCHER_SIGN_PATTERN =
            REGISTRY.registerItem("fletcher_sign_pattern",
                    p -> new net.got.sign.TradeSignPatternItem(net.got.sign.TradeSign.FLETCHER, p.stacksTo(1)));
    public static final DeferredItem<Item> BOWYER_SIGN_PATTERN =
            REGISTRY.registerItem("bowyer_sign_pattern",
                    p -> new net.got.sign.TradeSignPatternItem(net.got.sign.TradeSign.BOWYER, p.stacksTo(1)));

    public static final DeferredItem<Item> OVEN = block(ModBlocks.OVEN);
''',
r'''    public static final DeferredItem<Item> BAKER_SIGN_PATTERN =
            REGISTRY.registerItem("baker_sign_pattern",
                    p -> new net.got.sign.TradeSignPatternItem(net.got.sign.TradeSign.BAKER, p.stacksTo(1)));
    public static final DeferredItem<Item> SMITH_SIGN_PATTERN =
            REGISTRY.registerItem("smith_sign_pattern",
                    p -> new net.got.sign.TradeSignPatternItem(net.got.sign.TradeSign.SMITH, p.stacksTo(1)));
    public static final DeferredItem<Item> MASON_SIGN_PATTERN =
            REGISTRY.registerItem("mason_sign_pattern",
                    p -> new net.got.sign.TradeSignPatternItem(net.got.sign.TradeSign.MASON, p.stacksTo(1)));
    public static final DeferredItem<Item> ALEHOUSE_SIGN_PATTERN =
            REGISTRY.registerItem("alehouse_sign_pattern",
                    p -> new net.got.sign.TradeSignPatternItem(net.got.sign.TradeSign.ALEHOUSE, p.stacksTo(1)));
    public static final DeferredItem<Item> BUTCHER_SIGN_PATTERN =
            REGISTRY.registerItem("butcher_sign_pattern",
                    p -> new net.got.sign.TradeSignPatternItem(net.got.sign.TradeSign.BUTCHER, p.stacksTo(1)));
    public static final DeferredItem<Item> CARPENTER_SIGN_PATTERN =
            REGISTRY.registerItem("carpenter_sign_pattern",
                    p -> new net.got.sign.TradeSignPatternItem(net.got.sign.TradeSign.CARPENTER, p.stacksTo(1)));
    public static final DeferredItem<Item> FLETCHER_SIGN_PATTERN =
            REGISTRY.registerItem("fletcher_sign_pattern",
                    p -> new net.got.sign.TradeSignPatternItem(net.got.sign.TradeSign.FLETCHER, p.stacksTo(1)));
    public static final DeferredItem<Item> BOWYER_SIGN_PATTERN =
            REGISTRY.registerItem("bowyer_sign_pattern",
                    p -> new net.got.sign.TradeSignPatternItem(net.got.sign.TradeSign.BOWYER, p.stacksTo(1)));

'''))

EDITS.append(('src/main/java/net/got/init/ModTabs.java',
r'''                        output.accept(ModItems.BOLTON_BANNER_PATTERN.get());

''',
r'''                        output.accept(ModItems.BOLTON_BANNER_PATTERN.get());
                        output.accept(ModItems.BAKER_SIGN_PATTERN.get());
                        output.accept(ModItems.SMITH_SIGN_PATTERN.get());
                        output.accept(ModItems.MASON_SIGN_PATTERN.get());
                        output.accept(ModItems.ALEHOUSE_SIGN_PATTERN.get());
                        output.accept(ModItems.BUTCHER_SIGN_PATTERN.get());
                        output.accept(ModItems.CARPENTER_SIGN_PATTERN.get());
                        output.accept(ModItems.FLETCHER_SIGN_PATTERN.get());
                        output.accept(ModItems.BOWYER_SIGN_PATTERN.get());

''',
r'''                        output.accept(ModItems.BAKER_SIGN_PATTERN.get());
                        output.accept(ModItems.SMITH_SIGN_PATTERN.get());
                        output.accept(ModItems.MASON_SIGN_PATTERN.get());
                        output.accept(ModItems.ALEHOUSE_SIGN_PATTERN.get());
                        output.accept(ModItems.BUTCHER_SIGN_PATTERN.get());
                        output.accept(ModItems.CARPENTER_SIGN_PATTERN.get());
                        output.accept(ModItems.FLETCHER_SIGN_PATTERN.get());
                        output.accept(ModItems.BOWYER_SIGN_PATTERN.get());
'''))

EDITS.append(('src/main/resources/assets/got/lang/en_us.json',
r'''  "tooltip.got.weapon.double_longaxe": "A two-bladed axe on a long haft."
''',
r'''  "tooltip.got.weapon.double_longaxe": "A two-bladed axe on a long haft.",
  "item.got.baker_sign_pattern": "Baker Sign Pattern",
  "trade_sign.got.baker": "Baker’s Sign",
  "item.got.smith_sign_pattern": "Smith Sign Pattern",
  "trade_sign.got.smith": "Smith’s Sign",
  "item.got.mason_sign_pattern": "Mason Sign Pattern",
  "trade_sign.got.mason": "Mason’s Sign",
  "item.got.alehouse_sign_pattern": "Alehouse Sign Pattern",
  "trade_sign.got.alehouse": "Alehouse Sign",
  "item.got.butcher_sign_pattern": "Butcher Sign Pattern",
  "trade_sign.got.butcher": "Butcher’s Sign",
  "item.got.carpenter_sign_pattern": "Carpenter Sign Pattern",
  "trade_sign.got.carpenter": "Carpenter’s Sign",
  "item.got.fletcher_sign_pattern": "Fletcher Sign Pattern",
  "trade_sign.got.fletcher": "Fletcher’s Sign",
  "item.got.bowyer_sign_pattern": "Bowyer Sign Pattern",
  "trade_sign.got.bowyer": "Bowyer’s Sign"
''',
r'''  "tooltip.got.weapon.double_longaxe": "A two-bladed axe on a long haft.",
  "item.got.baker_sign_pattern": "Baker Sign Pattern",
  "trade_sign.got.baker": "Baker’s Sign",
  "item.got.smith_sign_pattern": "Smith Sign Pattern",
  "trade_sign.got.smith": "Smith’s Sign",
  "item.got.mason_sign_pattern": "Mason Sign Pattern",
  "trade_sign.got.mason": "Mason’s Sign",
  "item.got.alehouse_sign_pattern": "Alehouse Sign Pattern",
  "trade_sign.got.alehouse": "Alehouse Sign",
  "item.got.butcher_sign_pattern": "Butcher Sign Pattern",
  "trade_sign.got.butcher": "Butcher’s Sign",
  "item.got.carpenter_sign_pattern": "Carpenter Sign Pattern",
  "trade_sign.got.carpenter": "Carpenter’s Sign",
  "item.got.fletcher_sign_pattern": "Fletcher Sign Pattern",
  "trade_sign.got.fletcher": "Fletcher’s Sign",
  "item.got.bowyer_sign_pattern": "Bowyer Sign Pattern",
  "trade_sign.got.bowyer": "Bowyer’s Sign"
'''))

EDITS.append(('src/main/java/net/got/client/gui/NpcHireScreen.java',
r'''                g.drawString(font, occ.label,
                        bx + (BTN_W - font.width(occ.label)) / 2,
''',
r'''                // "Master Armorer" is too wide for a button.
                String label = occ == NpcOccupation.MASTER_ARMORER ? "Armorer" : occ.label;
                g.drawString(font, label,
                        bx + (BTN_W - font.width(label)) / 2,
''',
r'''                // "Master Armorer" is too wide for a button.
                String label = occ == NpcOccupation.MASTER_ARMORER ? "Armorer" : occ.label;
                g.drawString(font, label,
                        bx + (BTN_W - font.width(label)) / 2,
'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/BarterManager.java',
r'''                : npc.getNpcName();
''',
r'''                : npc.getTitledName();
''',
r'''                : npc.getTitledName();
'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/NpcDialogue.java',
r'''
    private static final List<String> SHEPHERD_GREETINGS = List.of(
''',
r'''
    private static final List<String> TRADER_ARMORER_GREETINGS = List.of(
            "Blades and plate are my craft. What do you need?",
            "Good steel takes patience. Have a look.",
            "If it must turn a sword, you've come to the right anvil."
    );

    private static final List<String> SHEPHERD_GREETINGS = List.of(
''',
r'''    private static final List<String> TRADER_ARMORER_GREETINGS = List.of(
            "Blades and plate are my craft. What do you need?",
            "Good steel takes patience. Have a look.",
            "If it must turn a sword, you've come to the right anvil."
    );

'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/NpcDialogue.java',
r'''            case SMITH -> pick(TRADER_SMITH_GREETINGS, rand);
            case BOWYER -> pick(TRADER_BOWYER_GREETINGS, rand);
''',
r'''            case SMITH -> pick(TRADER_SMITH_GREETINGS, rand);
            case MASTER_ARMORER -> pick(TRADER_ARMORER_GREETINGS, rand);
            case BOWYER -> pick(TRADER_BOWYER_GREETINGS, rand);
''',
r'''            case MASTER_ARMORER -> pick(TRADER_ARMORER_GREETINGS, rand);
'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/data/NpcOccupation.java',
r'''    SMITH     ("smith",      "Smith",     true),
    BOWYER    ("bowyer",     "Bowyer",    true),
''',
r'''    SMITH     ("smith",      "Smith",     true),
    MASTER_ARMORER("master_armorer", "Master Armorer", true),
    BOWYER    ("bowyer",     "Bowyer",    true),
''',
r'''    MASTER_ARMORER("master_armorer", "Master Armorer", true),
'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/data/NpcOccupation.java',
r'''        return this == SMITH || this == BAKER || this == BARKEEP || this == FARMER
                || this == BOWYER || this == FLETCHER || this == CARPENTER;
    }
''',
r'''        return this == SMITH || this == BAKER || this == BARKEEP || this == FARMER
                || this == BOWYER || this == FLETCHER || this == CARPENTER
                || this == MASTER_ARMORER;
    }

    /** Smiths and master armorers: they wear the apron and work at forges. */
    public boolean worksForge() {
        return this == SMITH || this == MASTER_ARMORER;
    }

    /** Only a master armorer hammers weapons and armour out on the smithing anvil. */
    public boolean worksAnvil() {
        return this == MASTER_ARMORER;
    }
''',
r'''                || this == BOWYER || this == FLETCHER || this == CARPENTER
                || this == MASTER_ARMORER;
    }

    /** Smiths and master armorers: they wear the apron and work at forges. */
    public boolean worksForge() {
        return this == SMITH || this == MASTER_ARMORER;
    }

    /** Only a master armorer hammers weapons and armour out on the smithing anvil. */
    public boolean worksAnvil() {
        return this == MASTER_ARMORER;
'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/data/NpcOccupation.java',
r'''                || this == BUTCHER || this == FLORIST || this == FARMER
                || this == BOWYER || this == FLETCHER || this == CARPENTER;
    }
''',
r'''                || this == BUTCHER || this == FLORIST || this == FARMER
                || this == BOWYER || this == FLETCHER || this == CARPENTER
                || this == MASTER_ARMORER;
    }
''',
r'''                || this == BUTCHER || this == FLORIST || this == FARMER
                || this == BOWYER || this == FLETCHER || this == CARPENTER
                || this == MASTER_ARMORER;
    }
'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/data/NpcOccupation.java',
r'''        SMITH, BOWYER, FLETCHER, CARPENTER, FARMER, FARMHAND, BARKEEP, MINER,
''',
r'''        SMITH, MASTER_ARMORER, BOWYER, FLETCHER, CARPENTER, FARMER, FARMHAND, BARKEEP, MINER,
''',
r'''        SMITH, MASTER_ARMORER, BOWYER, FLETCHER, CARPENTER, FARMER, FARMHAND, BARKEEP, MINER,
'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/data/NpcTrades.java',
r'''            case SMITH   -> SMITH_BUY;
            case BOWYER  -> BOWYER_BUY;
''',
r'''            case SMITH   -> SMITH_BUY;
            case MASTER_ARMORER -> ARMORER_BUY;
            case BOWYER  -> BOWYER_BUY;
''',
r'''            case MASTER_ARMORER -> ARMORER_BUY;
'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/data/NpcTrades.java',
r'''            case SMITH   -> SMITH_SELL;
            case BOWYER  -> BOWYER_SELL;
''',
r'''            case SMITH   -> SMITH_SELL;
            case MASTER_ARMORER -> ARMORER_SELL;
            case BOWYER  -> BOWYER_SELL;
''',
r'''            case MASTER_ARMORER -> ARMORER_SELL;
'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/data/NpcTrades.java',
r'''        new BuyOffer(Coin.STAG,   1, Items.IRON_SWORD,      1),
        new BuyOffer(Coin.STAG,   2, Items.IRON_CHESTPLATE, 1),
        new BuyOffer(Coin.MOON,   1, Items.DIAMOND_SWORD,   1)
''',
r'''        new BuyOffer(Coin.STAR,   3, Items.IRON_PICKAXE,    1),
        new BuyOffer(Coin.STAR,   2, Items.IRON_SHOVEL,     1),
        new BuyOffer(Coin.GROAT,  3, Items.SHEARS,          1)
''',
r'''        new BuyOffer(Coin.STAR,   3, Items.IRON_PICKAXE,    1),
        new BuyOffer(Coin.STAR,   2, Items.IRON_SHOVEL,     1),
        new BuyOffer(Coin.GROAT,  3, Items.SHEARS,          1)
'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/data/NpcTrades.java',
r'''        new SellOffer(Items.GOLD_INGOT,  2, Coin.STAR,   3),
        new SellOffer(Items.COAL,       16, Coin.GROAT,  1)
''',
r'''        new SellOffer(Items.GOLD_INGOT,  2, Coin.STAR,   3),
        new SellOffer(Items.COAL,       16, Coin.GROAT,  1)
    );

    private static final List<BuyOffer> ARMORER_BUY = List.of(
        new BuyOffer(Coin.STAG,   1, Items.IRON_SWORD,      1),
        new BuyOffer(Coin.STAG,   2, Items.IRON_CHESTPLATE, 1),
        new BuyOffer(Coin.STAG,   1, net.got.init.ModItems.STEEL_ARMOR_PLATE.get(), 1),
        new BuyOffer(Coin.MOON,   1, Items.DIAMOND_SWORD,   1)
    );
    private static final List<SellOffer> ARMORER_SELL = List.of(
        new SellOffer(Items.IRON_INGOT,  3, Coin.GROAT,  2),
        new SellOffer(Items.COAL,       16, Coin.GROAT,  1)
''',
r'''        new SellOffer(Items.COAL,       16, Coin.GROAT,  1)
    );

    private static final List<BuyOffer> ARMORER_BUY = List.of(
        new BuyOffer(Coin.STAG,   1, Items.IRON_SWORD,      1),
        new BuyOffer(Coin.STAG,   2, Items.IRON_CHESTPLATE, 1),
        new BuyOffer(Coin.STAG,   1, net.got.init.ModItems.STEEL_ARMOR_PLATE.get(), 1),
        new BuyOffer(Coin.MOON,   1, Items.DIAMOND_SWORD,   1)
    );
    private static final List<SellOffer> ARMORER_SELL = List.of(
        new SellOffer(Items.IRON_INGOT,  3, Coin.GROAT,  2),
'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/smallfolk/SmallfolkEntity.java',
r'''        // Name tag shows the personal name only; rank and occupation are not part of it.
''',
r'''        // Name tag shows occupation and personal name ("Smith Torrhen"); military rank is not part of it.
        String titled = getTitledName();
        return titled.isEmpty() ? null : Component.literal(titled);
    }

    /** The personal name with the occupation in front, or just the name for the unemployed. */
    public String getTitledName() {
''',
r'''        // Name tag shows occupation and personal name ("Smith Torrhen"); military rank is not part of it.
        String titled = getTitledName();
        return titled.isEmpty() ? null : Component.literal(titled);
    }

    /** The personal name with the occupation in front, or just the name for the unemployed. */
    public String getTitledName() {
'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/smallfolk/SmallfolkEntity.java',
r'''        if (personal == null || personal.isEmpty()) return null;
        return Component.literal(personal);
''',
r'''        if (personal == null || personal.isEmpty()) return "";
        NpcOccupation job = getOccupation();
        return job.isEmployed() ? job.label + " " + personal : personal;
''',
r'''        if (personal == null || personal.isEmpty()) return "";
        NpcOccupation job = getOccupation();
        return job.isEmployed() ? job.label + " " + personal : personal;
'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/smallfolk/SmallfolkEntity.java',
r'''        if (occupation == NpcOccupation.SMITH) {
''',
r'''        if (occupation.worksForge()) {
''',
r'''        if (occupation.worksForge()) {
'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/smallfolk/SmallfolkEntity.java',
r'''        return pool[rand.nextInt(pool.length)];
''',
r'''        NpcOccupation occ = pool[rand.nextInt(pool.length)];
        // Masters are rare: most would-be armorers are ordinary smiths.
        if (occ == NpcOccupation.MASTER_ARMORER && rand.nextFloat() < 0.75F) return NpcOccupation.SMITH;
        return occ;
''',
r'''        NpcOccupation occ = pool[rand.nextInt(pool.length)];
        // Masters are rare: most would-be armorers are ordinary smiths.
        if (occ == NpcOccupation.MASTER_ARMORER && rand.nextFloat() < 0.75F) return NpcOccupation.SMITH;
        return occ;
'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/smallfolk/SmallfolkEntity.java',
r'''            goalSelector.addGoal(4, new OpenDoorGoal(this, true));
            goalSelector.addGoal(5, new HomeStrollGoal(this, 1.0));
''',
r'''            goalSelector.addGoal(4, new OpenDoorGoal(this, true));
            goalSelector.addGoal(4, new net.got.event.entity.npc.goal.ForgeWorkGoal(this));
            goalSelector.addGoal(5, new HomeStrollGoal(this, 1.0));
''',
r'''            goalSelector.addGoal(4, new net.got.event.entity.npc.goal.ForgeWorkGoal(this));
'''))

EDITS.append(('src/main/java/net/got/event/entity/npc/smallfolk/SmallfolkEntity.java',
r'''                    ? getType().getDescription().getString() : getNpcName();
''',
r'''                    ? getType().getDescription().getString() : getTitledName();
''',
r'''                    ? getType().getDescription().getString() : getTitledName();
'''))

EDITS.append(('src/main/java/net/got/network/Network.java',
r'''                            : npc.getNpcName();
''',
r'''                            : npc.getTitledName();
''',
r'''                            : npc.getTitledName();
'''))

EDITS.append(('src/main/java/net/got/worldgen/StructureNpcSpawner.java',
r'''            new Rule("smithy",         List.of(RoleEntry.indoor(NpcOccupation.SMITH))),
            new Rule("blacksmith",     List.of(RoleEntry.indoor(NpcOccupation.SMITH))),
''',
r'''            new Rule("smithy",         List.of(RoleEntry.indoor(NpcOccupation.SMITH), RoleEntry.indoor(NpcOccupation.MASTER_ARMORER))),
            new Rule("blacksmith",     List.of(RoleEntry.indoor(NpcOccupation.SMITH), RoleEntry.indoor(NpcOccupation.MASTER_ARMORER))),
''',
r'''            new Rule("smithy",         List.of(RoleEntry.indoor(NpcOccupation.SMITH), RoleEntry.indoor(NpcOccupation.MASTER_ARMORER))),
            new Rule("blacksmith",     List.of(RoleEntry.indoor(NpcOccupation.SMITH), RoleEntry.indoor(NpcOccupation.MASTER_ARMORER))),
'''))

EDITS.append(('src/main/resources/assets/got/lang/en_us.json',
r'''  "got.occupation.smith": "Smith",
  "got.hire.none_nearby": "No unemployed NPC nearby.",
''',
r'''  "got.occupation.smith": "Smith",
  "got.occupation.bowyer": "Bowyer",
  "got.occupation.fletcher": "Fletcher",
  "got.occupation.master_armorer": "Master Armorer",
  "got.hire.none_nearby": "No unemployed NPC nearby.",
''',
r'''  "got.occupation.bowyer": "Bowyer",
  "got.occupation.fletcher": "Fletcher",
  "got.occupation.master_armorer": "Master Armorer",
'''))


def main():
    root = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else ".").resolve()
    if not (root / "src/main/java/net/got/GotMod.java").is_file():
        sys.exit(f"{root} is not the mod's project folder (no src/main/java/net/got/GotMod.java).")

    pending, problems, texts, crlf = {}, [], {}, set()
    for path, find, replace, marker in EDITS:
        if path not in texts:
            raw = (root / path).read_bytes().decode("utf-8")
            if "\r\n" in raw:
                crlf.add(path)
            texts[path] = raw.replace("\r\n", "\n")
        if marker in texts[path]:
            continue
        if texts[path].count(find) != 1:
            problems.append(f"{path}: could not find:\n{find}")
            continue
        texts[path] = texts[path].replace(find, replace)
        pending[path] = True
    if problems:
        sys.exit("Nothing was changed. Your code differs here:\n\n" + "\n".join(problems))

    outputs = {}
    for path in pending:
        text = texts[path].replace("\n", "\r\n") if path in crlf else texts[path]
        outputs[path] = text.encode("utf-8")
    for path, text in JAVA.items():
        outputs[path] = text.encode("utf-8")
    for path, data in ASSETS.items():
        outputs[path] = base64.b64decode(data)

    written = 0
    for path, data in outputs.items():
        target = root / path
        if target.is_file():
            if target.read_bytes().replace(b"\r\n", b"\n") == data.replace(b"\r\n", b"\n"):
                continue
            backup = root / ".got_update_backup" / path
            if not backup.exists():
                backup.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(target, backup)
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
        written += 1
    print(f"Done: {written} files written. Now rebuild the mod.")


if __name__ == "__main__":
    main()
