package net.got.client.renderer;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;

/**
 * Owns the second (upper) cloud layer. It uses its own CloudRenderer so it keeps
 * its own mesh cache, and its camera position is shifted so its cloud pattern is
 * different from the lower layer (otherwise the two layers line up exactly and the
 * upper one just hides behind the lower one).
 */
@EventBusSubscriber(modid = "got", value = Dist.CLIENT)
public final class UpperCloudLayer
{
    /** Blocks between the lower and the upper layer. */
    public static final float GAP = 45.0f;

    /** Horizontal shift of the upper layer's pattern, in blocks. */
    private static final double SHIFT_X = 1500.0;
    private static final double SHIFT_Z = 700.0;

    private static CloudRenderer upper;

    private UpperCloudLayer() {}

    @SubscribeEvent
    public static void onAddReloadListeners(AddClientReloadListenersEvent event)
    {
        upper = new CloudRenderer();
        event.addListener(Identifier.fromNamespaceAndPath("got", "upper_clouds"), upper);
    }

    public static boolean isUpper(CloudRenderer renderer)
    {
        return renderer == upper;
    }

    /** Rotates the upper renderer's GPU buffers, as vanilla does for its own renderer every frame. */
    public static void endFrame()
    {
        if (upper != null) upper.endFrame();
    }

    public static void render(int color, CloudStatus status, float height,
                              Vec3 cameraPos, long gameTime, float partialTicks)
    {
        if (upper == null) return;
        upper.render(color, status, height + GAP,
                cameraPos.add(SHIFT_X, 0.0, SHIFT_Z), gameTime, partialTicks);
    }
}