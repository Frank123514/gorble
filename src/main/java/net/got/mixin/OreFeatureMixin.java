package net.got.mixin;

import net.got.worldgen.StructureProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.Function;

/** Ore-style features (regional rock, andesite, etc.) run after structures and would eat their stone. */
@Mixin(OreFeature.class)
public class OreFeatureMixin {

    @Redirect(
            method = "doPlace",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/feature/OreFeature;canPlaceOre(Lnet/minecraft/world/level/block/state/BlockState;Ljava/util/function/Function;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/levelgen/feature/configurations/OreConfiguration;Lnet/minecraft/world/level/levelgen/feature/configurations/OreConfiguration$TargetBlockState;Lnet/minecraft/core/BlockPos$MutableBlockPos;)Z"),
            remap = false
    )
    private boolean got$keepStructureBlocks(
            BlockState state,
            Function<BlockPos, BlockState> adjacentState,
            RandomSource random,
            OreConfiguration config,
            OreConfiguration.TargetBlockState target,
            BlockPos.MutableBlockPos pos,
            // first argument of doPlace, captured by Mixin
            WorldGenLevel level
    ) {
        return OreFeature.canPlaceOre(state, adjacentState, random, config, target, pos)
                && !StructureProtection.isInGotStructure(level, pos);
    }
}
