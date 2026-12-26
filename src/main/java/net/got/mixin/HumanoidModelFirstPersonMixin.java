package net.got.mixin;

import net.got.client.animation.FirstPersonBodyState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies the first-person body pose to models the animator doesn't pose. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelFirstPersonMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V",
            at = @At("TAIL"), remap = false)
    private void got$hideHeadAndTorso(HumanoidRenderState state, CallbackInfo ci) {
        FirstPersonBodyState.adjust((HumanoidModel<?>) (Object) this, state);
    }
}
