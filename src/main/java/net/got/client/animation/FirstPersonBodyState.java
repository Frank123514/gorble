package net.got.client.animation;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;

/**
 * Coordinates rendering the local player's full third-person model (with all custom
 * animations, armor, cloak, and held weapons) while in first-person view.
 */
public final class FirstPersonBodyState {

    /** Marked {@code Boolean.TRUE} on the local player's first-person body render state. */
    public static final ContextKey<Boolean> KEY =
            new ContextKey<>(Identifier.fromNamespaceAndPath("got", "first_person_body"));

    /** Horizontal pull-back (blocks) behind the camera so looking down shows chest/legs cleanly. */
    public static final double BODY_OFFSET_BACK = 0.24D;

    private FirstPersonBodyState() {}

    public static boolean shouldRenderLocalFirstPerson(Camera camera, LocalPlayer player) {
        if (player == null || !player.isAlive()) return false;
        if (camera != null && camera.isDetached()) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null || !mc.options.getCameraType().isFirstPerson()) return false;
        return !player.isSpectator()
                && !player.isSleeping()
                && !player.isFallFlying()
                && !player.isVisuallySwimming()
                && !player.isInvisible();
    }

    public static boolean shouldRenderLocalFirstPerson(LocalPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        Camera cam = mc.gameRenderer != null ? mc.gameRenderer.getMainCamera() : null;
        return shouldRenderLocalFirstPerson(cam, player);
    }

    public static boolean isFirstPersonBody(EntityRenderState state) {
        return state != null && Boolean.TRUE.equals(state.getRenderData(KEY));
    }
}
