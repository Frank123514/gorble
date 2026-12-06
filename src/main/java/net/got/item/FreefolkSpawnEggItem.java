package net.got.item;

import net.got.init.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * A normal spawn egg that spawns a random Free Folk clan each time, all equally likely.
 * Skagossi are NOT in the pool (separate people, own egg).
 *
 * Registered like every other egg (p.spawnEgg(...)); the type given there is only a placeholder.
 * Block-click, water-click and dispenser spawning are overridden to pick a random clan instead.
 */
public class FreefolkSpawnEggItem extends SpawnEggItem {

    private static final List<Supplier<? extends EntityType<?>>> CLANS = List.of(
            ModEntities.THENN,
            ModEntities.HORNFOOT,
            ModEntities.ICE_RIVER_CLAN,
            ModEntities.FROZEN_SHORE,
            ModEntities.NIGHTRUNNER,
            ModEntities.CAVE_DWELLER,
            ModEntities.SPEARWIFE,
            ModEntities.HAUNTED_FOREST_CLAN,
            ModEntities.MILKWATER_CLAN);

    public FreefolkSpawnEggItem(Properties properties) {
        super(properties);
    }

    private static EntityType<?> randomClan(RandomSource random) {
        return CLANS.get(random.nextInt(CLANS.size())).get();
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level instanceof ServerLevel serverLevel)) return InteractionResult.SUCCESS;

        ItemStack stack = context.getItemInHand();
        BlockPos clicked = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockPos spawnPos = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty()
                ? clicked : clicked.relative(face);

        if (randomClan(level.getRandom()).spawn(serverLevel, stack, context.getPlayer(), spawnPos,
                EntitySpawnReason.SPAWN_ITEM_USE, true,
                !Objects.equals(clicked, spawnPos) && face == Direction.UP) != null) {
            stack.shrink(1);
            level.gameEvent(context.getPlayer(), GameEvent.ENTITY_PLACE, clicked);
        }
        return InteractionResult.SUCCESS;
    }

    /** Right-clicking a water/lava surface, same as vanilla eggs. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel serverLevel)) return InteractionResult.SUCCESS;

        BlockPos pos = hit.getBlockPos();
        if (!(level.getBlockState(pos).getBlock() instanceof LiquidBlock)) return InteractionResult.PASS;

        ItemStack stack = player.getItemInHand(hand);
        if (level.mayInteract(player, pos) && player.mayUseItemAt(pos, hit.getDirection(), stack)) {
            if (randomClan(level.getRandom()).spawn(serverLevel, stack, player, pos,
                    EntitySpawnReason.SPAWN_ITEM_USE, false, false) == null) {
                return InteractionResult.PASS;
            }
            stack.consume(1, player);
            player.awardStat(Stats.ITEM_USED.get(this));
            level.gameEvent(player, GameEvent.ENTITY_PLACE, pos);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.FAIL;
    }

    /** Call once from common setup so dispensers also pick a random clan. */
    public static void registerDispenserBehavior(FreefolkSpawnEggItem item) {
        DispenserBlock.registerBehavior(item, new DefaultDispenseItemBehavior() {
            @Override
            public ItemStack execute(BlockSource source, ItemStack stack) {
                Direction dir = source.state().getValue(DispenserBlock.FACING);
                ServerLevel level = source.level();
                randomClan(level.getRandom()).spawn(level, stack, null, source.pos().relative(dir),
                        EntitySpawnReason.DISPENSER, dir != Direction.UP, false);
                stack.shrink(1);
                level.gameEvent(null, GameEvent.ENTITY_PLACE, source.pos());
                return stack;
            }
        });
    }
}
