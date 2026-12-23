package net.got.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.got.client.animation.FirstPersonBodyState;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides vanilla floating first-person hands/weapons while the player's full
 * third-person body is rendered in first person.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {

    @Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true, remap = false)
    private void got$hideVanillaFirstPersonHands(
            float partialTick,
            PoseStack poseStack,
            SubmitNodeCollector nodeCollector,
            LocalPlayer player,
            int packedLight,
            CallbackInfo ci
    ) {
        if (FirstPersonBodyState.shouldRenderLocalFirstPerson(player)) {
            ci.cancel();
        }
    }
}
