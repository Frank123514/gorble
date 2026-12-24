package net.got.mixin;

import net.got.client.renderer.UpperCloudLayer;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the second cloud layer after the vanilla one, using the separate renderer in
 * {@link UpperCloudLayer}. Drawing both layers with one renderer makes them overwrite each
 * other's mesh and buffers every frame.
 */
@Mixin(CloudRenderer.class)
public class CloudRendererMixin
{
    @Inject(method = "render", at = @At("TAIL"), remap = false)
    private void got_renderUpperLayer(int color, CloudStatus status, float height,
                                      Vec3 cameraPos, long gameTime, float partialTicks,
                                      CallbackInfo ci)
    {
        if (UpperCloudLayer.isUpper((CloudRenderer) (Object) this)) return;
        UpperCloudLayer.render(color, status, height, cameraPos, gameTime, partialTicks);
    }

    @Inject(method = "endFrame", at = @At("TAIL"), remap = false)
    private void got_endUpperLayerFrame(CallbackInfo ci)
    {
        if (UpperCloudLayer.isUpper((CloudRenderer) (Object) this)) return;
        UpperCloudLayer.endFrame();
    }
}
