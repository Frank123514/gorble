package net.got.event.entity.client.stag;

import com.mojang.blaze3d.vertex.PoseStack;
import net.got.event.entity.client.model.ModelLayers;
import net.got.event.entity.stag.StagEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

public class StagRenderer
        extends MobRenderer<StagEntity, StagRenderState, StagModel> {

    private static final Identifier TEXTURE_RED =
            Identifier.fromNamespaceAndPath("got", "textures/entity/animals/got_stag.png");
    private static final Identifier TEXTURE_WHITE =
            Identifier.fromNamespaceAndPath("got", "textures/entity/animals/got_stag_white.png");

    public StagRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,
                new StagModel(ctx.bakeLayer(ModelLayers.GOT_STAG)),
                0.7F);
    }

    @Override
    public StagRenderState createRenderState() {
        return new StagRenderState();
    }

    @Override
    public void extractRenderState(StagEntity entity,
                                   StagRenderState state,
                                   float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.gaitPhase = entity.getGaitPhase(partialTick);
        state.runBlend  = entity.getRunBlend(partialTick);
        state.variant   = entity.getVariant();
    }

    @Override
    public Identifier getTextureLocation(StagRenderState state) {
        return state.variant == 1 ? TEXTURE_WHITE : TEXTURE_RED;
    }

    @Override
    protected void scale(StagRenderState state, PoseStack poseStack) {
        if (state.isBaby) {
            poseStack.scale(0.5F, 0.5F, 0.5F);
        } else {
            poseStack.scale(1.2F, 1.2F, 1.2F);
        }
        super.scale(state, poseStack);
    }
}
