package net.got.mixin;

import net.got.client.animation.FirstPersonBodyState;
import net.got.event.entity.client.npc.smallfolk.SmallfolkAnimator;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drives third-person and first-person-body player rendering (body, wide &amp; slim skins,
 * and vanilla armor layer) through the shared {@link SmallfolkAnimator} procedural engine.
 * When rendering the local player's body in first person, hides head &amp; hat so the camera
 * never clips inside the player's own face.
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"), remap = false)
    private void got$applyCustomPlayerAnim(AvatarRenderState state, CallbackInfo ci) {
        PlayerModel model = (PlayerModel) (Object) this;
        SmallfolkAnimator.applyIfAnimated(model, state, true);
        boolean hideHead = FirstPersonBodyState.isFirstPersonBody(state);
        model.head.visible = !hideHead;
        model.hat.visible = !hideHead;
    }
}
