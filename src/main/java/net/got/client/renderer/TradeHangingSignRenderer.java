package net.got.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.got.sign.TradeSign;
import net.got.sign.TradeSignAttachments;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.HangingSignRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.blockentity.state.SignRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Draws the vanilla hanging sign, then the trade emblem (if any) on both faces of its board. */
public class TradeHangingSignRenderer
        implements BlockEntityRenderer<SignBlockEntity, TradeHangingSignRenderer.State> {

    // The emblem is 12x8 pixels. The board face is at 1/16 and vanilla draws text at about 0.073,
    // so this sits between them: any text stays readable on top of the emblem.
    private static final float HALF_WIDTH = 6.0F / 16.0F;
    private static final float HALF_HEIGHT = 4.0F / 16.0F;
    private static final float DEPTH = 1.0F / 16.0F + 0.001F;

    private final HangingSignRenderer vanilla;

    public TradeHangingSignRenderer(BlockEntityRendererProvider.Context ctx) {
        this.vanilla = new HangingSignRenderer(ctx);
    }

    public static class State extends BlockEntityRenderState {
        SignRenderState sign;
        @Nullable TradeSign trade;
        float yRot;
    }

    @Override
    public State createRenderState() {
        State state = new State();
        state.sign = vanilla.createRenderState();
        return state;
    }

    @Override
    public void extractRenderState(SignBlockEntity be, State state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderState.extractBase(be, state, crumblingOverlay);
        vanilla.extractRenderState(be, state.sign, partialTick, cameraPos, crumblingOverlay);
        state.trade = be.hasData(TradeSignAttachments.EMBLEM)
                ? be.getData(TradeSignAttachments.EMBLEM) : null;
        BlockState block = be.getBlockState();
        if (block.getBlock() instanceof SignBlock signBlock) {
            state.yRot = signBlock.getYRotationDegrees(block);
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector,
                       CameraRenderState cameraState) {
        vanilla.submit(state.sign, poseStack, collector, cameraState);
        if (state.trade == null) return;

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.3125F, 0.5F); // centre of the board
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.yRot));
        int light = state.lightCoords;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(state.trade.texture()),
                (pose, buffer) -> {
                    face(pose, buffer, light, 1.0F);
                    face(pose, buffer, light, -1.0F);
                });
        poseStack.popPose();
    }

    /** side is 1 for the front face and -1 for the back, which is mirrored so it reads the same. */
    private static void face(PoseStack.Pose pose, VertexConsumer buffer, int light, float side) {
        vertex(pose, buffer, light, side, -HALF_WIDTH, -HALF_HEIGHT, 0.0F, 1.0F);
        vertex(pose, buffer, light, side, HALF_WIDTH, -HALF_HEIGHT, 1.0F, 1.0F);
        vertex(pose, buffer, light, side, HALF_WIDTH, HALF_HEIGHT, 1.0F, 0.0F);
        vertex(pose, buffer, light, side, -HALF_WIDTH, HALF_HEIGHT, 0.0F, 0.0F);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int light, float side,
                               float x, float y, float u, float v) {
        buffer.addVertex(pose, x * side, y, DEPTH * side)
                .setColor(-1)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0.0F, 0.0F, side);
    }
}
