package net.got.mixin;

import net.got.block.FletchingTableBenchBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Function;

/** Registers minecraft:fletching_table as the two-wide arrow assembly bench. */
@Mixin(Blocks.class)
public abstract class BlocksFletchingMixin {

    @ModifyVariable(
            method = "register(Lnet/minecraft/resources/ResourceKey;Ljava/util/function/Function;Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;)Lnet/minecraft/world/level/block/Block;",
            at = @At("HEAD"), argsOnly = true, remap = false)
    private static Function<BlockBehaviour.Properties, Block> got$fletchingTable(
            Function<BlockBehaviour.Properties, Block> factory, ResourceKey<Block> key) {
        return key.equals(ResourceKey.create(Registries.BLOCK, Identifier.withDefaultNamespace("fletching_table")))
                ? FletchingTableBenchBlock::new
                : factory;
    }
}
