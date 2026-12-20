package net.got.mixin;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws a second cloud layer above the normal one by re-running the cloud
 * render at a higher Y. The first layer's height comes from the dimension
 * type's minecraft:visual/cloud_height attribute (250.33 in knownworld.json).
 */
@Mixin(CloudRenderer.class)
public class CloudRendererMixin
{
    /** Blocks between the lower and the upper layer. */
    private static final float GOT_SECOND_LAYER_GAP = 40.0f;

    private static boolean gotDrawingSecondLayer = false;

    @Inject(method = "render", at = @At("TAIL"), remap = false)
    private void got_secondCloudLayer(int color, CloudStatus status, float height,
                                      Vec3 cameraPos, long gameTime, float partialTicks,
                                      CallbackInfo ci)
    {
        if (gotDrawingSecondLayer) return;
        gotDrawingSecondLayer = true;
        try
        {
            ((CloudRenderer) (Object) this).render(color, status,
                    height + GOT_SECOND_LAYER_GAP, cameraPos, gameTime, partialTicks);
        }
        finally
        {
            gotDrawingSecondLayer = false;
        }
    }
}