package net.got.event.entity.client.npc.smallfolk;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Draws a sheathed sword or axe flat against the outside of the right leg (the shield hides the left one). */
public final class HipWeaponLayer extends RenderLayer<SmallfolkRenderState, HumanoidModel<SmallfolkRenderState>> {

    // Tuning. Offsets are in model pixels from the hip; +y is DOWN.
    private static final float OUT = 3.2F;
    private static final float DOWN = 2.5F;
    private static final float SCALE = 0.85F;
    private static final float TILT_BACK_DEGREES = 45.0F;

    public HipWeaponLayer(RenderLayerParent<SmallfolkRenderState, HumanoidModel<SmallfolkRenderState>> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, SmallfolkRenderState state,
                       float yRot, float xRot) {
        if (state.hipWeapon.isEmpty() || state.isInvisible) return;

        poseStack.pushPose();
        getParentModel().root().translateAndRotate(poseStack);
        getParentModel().rightLeg.translateAndRotate(poseStack);
        poseStack.translate(-OUT / 16.0F, DOWN / 16.0F, 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(TILT_BACK_DEGREES));
        poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
        // Item sprites run diagonally: 45 points a sword's tip down, 225 puts an axe's head up.
        poseStack.mulPose(Axis.ZP.rotationDegrees(state.hipWeaponIsAxe ? 225.0F : 45.0F));
        poseStack.scale(SCALE, SCALE, SCALE);
        state.hipWeapon.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }
}
