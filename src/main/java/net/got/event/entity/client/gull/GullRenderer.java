package net.got.event.entity.client.gull;

import com.mojang.blaze3d.vertex.PoseStack;
import net.got.event.entity.client.model.ModelLayers;
import net.got.event.entity.gull.GullEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

public class GullRenderer
        extends MobRenderer<GullEntity, GullRenderState, GullModel> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath("got", "textures/entity/animals/got_gull.png");

    public GullRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new GullModel(ctx.bakeLayer(ModelLayers.GOT_GULL)), 0.3F);
    }

    @Override
    public GullRenderState createRenderState() {
        return new GullRenderState();
    }

    @Override
    public void extractRenderState(GullEntity entity, GullRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.isInWater = entity.isInWater();
        state.isFlying  = entity.airTicks >= 8 && !entity.isInWater();
    }

    @Override
    public Identifier getTextureLocation(GullRenderState state) {
        return TEXTURE;
    }

    @Override
    protected void scale(GullRenderState state, PoseStack poseStack) {
        if (state.isBaby) {
            poseStack.scale(0.5F, 0.5F, 0.5F);
        }
        super.scale(state, poseStack);
    }
}
