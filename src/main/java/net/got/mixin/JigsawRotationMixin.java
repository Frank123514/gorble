package net.got.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Holder;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Jigsaw structures pick a random rotation. The winter town must not: its market faces Winterfell, to the north. */
@Mixin(JigsawPlacement.class)
public abstract class JigsawRotationMixin {
    @ModifyExpressionValue(
            method = "addPieces",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/Rotation;getRandom(Lnet/minecraft/util/RandomSource;)Lnet/minecraft/world/level/block/Rotation;"),
            require = 1)
    private static Rotation got$lockWinterTown(Rotation random,
                                              @Local(argsOnly = true) Holder<StructureTemplatePool> startPool) {
        boolean winterTown = startPool.unwrapKey()
                .map(key -> key.identifier().getPath().equals("winterfell_town/town_centers"))
                .orElse(false);
        return winterTown ? Rotation.NONE : random;
    }
}
