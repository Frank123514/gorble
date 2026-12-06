package net.got.event.entity.client.mammoth;

import com.mojang.blaze3d.vertex.PoseStack;
import net.got.event.entity.client.model.ModelLayers;
import net.got.event.entity.mammoth.MammothEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

public class MammothRenderer
        extends MobRenderer<MammothEntity, MammothRenderState, MammothModel> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath("got", "textures/entity/animals/got_mammoth.png");

    public MammothRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,
                new MammothModel(ctx.bakeLayer(ModelLayers.GOT_MAMMOTH)),
                1.4F);
    }

    @Override
    public MammothRenderState createRenderState() {
        return new MammothRenderState();
    }

    @Override
    public void extractRenderState(MammothEntity entity,
                                   MammothRenderState state,
                                   float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.gaitPhase      = entity.getGaitPhase(partialTick);
        state.runBlend       = entity.getRunBlend(partialTick);
        state.attackProgress = entity.getAttackProgress(partialTick);
        state.hasGiantRider  = entity.hasGiantRider();
    }

    @Override
    public Identifier getTextureLocation(MammothRenderState state) {
        return TEXTURE;
    }

    @Override
    protected void scale(MammothRenderState state, PoseStack poseStack) {
        if (state.isBaby) {
            poseStack.scale(0.65F, 0.65F, 0.65F);
        } else {
            poseStack.scale(2.2F, 2.2F, 2.2F);
        }
        super.scale(state, poseStack);
    }
}
