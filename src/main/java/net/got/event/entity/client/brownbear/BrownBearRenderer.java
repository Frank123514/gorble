package net.got.event.entity.client.brownbear;

import com.mojang.blaze3d.vertex.PoseStack;
import net.got.event.entity.brownbear.BrownBearEntity;
import net.got.event.entity.client.model.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

public class BrownBearRenderer
        extends MobRenderer<BrownBearEntity, BrownBearRenderState, BrownBearModel> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath("got", "textures/entity/animals/got_brown_bear.png");

    public BrownBearRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,
                new BrownBearModel(ctx.bakeLayer(ModelLayers.GOT_BROWN_BEAR)),
                0.8F);
    }

    @Override
    public BrownBearRenderState createRenderState() {
        return new BrownBearRenderState();
    }

    @Override
    public void extractRenderState(BrownBearEntity entity,
                                   BrownBearRenderState state,
                                   float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.gaitPhase      = entity.getGaitPhase(partialTick);
        state.runBlend       = entity.getRunBlend(partialTick);
        state.standAmount    = entity.getStandAmount(partialTick);
        state.standTime      = entity.getStandTime(partialTick);
        state.attackProgress = entity.getAttackProgress(partialTick);
    }

    @Override
    public Identifier getTextureLocation(BrownBearRenderState state) {
        return TEXTURE;
    }

    @Override
    protected void scale(BrownBearRenderState state, PoseStack poseStack) {
        if (state.isBaby) {
            poseStack.scale(0.5F, 0.5F, 0.5F);
        } else {
            poseStack.scale(1.6F, 1.6F, 1.6F);
        }
        super.scale(state, poseStack);
    }
}
