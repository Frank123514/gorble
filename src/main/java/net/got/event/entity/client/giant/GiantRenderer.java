package net.got.event.entity.client.giant;

import com.mojang.blaze3d.vertex.PoseStack;
import net.got.event.entity.client.model.ModelLayers;
import net.got.event.entity.giant.GiantEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public class GiantRenderer
        extends MobRenderer<GiantEntity, GiantRenderState, GiantModel> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath("got", "textures/entity/giant/got_giant.png");

    public GiantRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,
                new GiantModel(ctx.bakeLayer(ModelLayers.GOT_GIANT)),
                0.8F);
    }

    @Override
    public GiantRenderState createRenderState() {
        return new GiantRenderState();
    }

    @Override
    public void extractRenderState(GiantEntity entity,
                                   GiantRenderState state,
                                   float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.isAttacking   = entity.isAttacking();
        state.isRoaring     = entity.isRoaring();
        state.isEnraged     = entity.isEnraged();
        state.isMoving      = entity.getDeltaMovement().horizontalDistanceSqr() > 1.0E-6;
        state.isSprinting   = entity.isSprinting();
        state.isDeadOrDying = entity.isDeadOrDying();
        state.isMounting    = entity.isMounting();
        state.isRiding      = entity.isRiding();

        // Animation clocks live on the entity (ticked on both sides), so one-shot
        // animations restart cleanly instead of depending on render-state history.
        state.attackTime = entity.attackClock < GiantEntity.ATTACK_ANIM_TICKS
                ? entity.attackClock + partialTick : -1F;
        state.roarTime   = entity.isRoaring()  ? entity.roarClock  + partialTick : -1F;
        state.mountTime  = entity.isMounting() ? entity.mountClock + partialTick : -1F;

        state.deathProgress = entity.deathTime > 0
                ? Mth.clamp((entity.deathTime + partialTick) / 20.0F, 0.0F, 1.0F)
                : 0.0F;
    }

    @Override
    public Identifier getTextureLocation(GiantRenderState state) {
        return TEXTURE;
    }

    @Override
    protected void scale(GiantRenderState state, PoseStack poseStack) {
        poseStack.scale(1.3F, 1.3F, 1.3F);
        super.scale(state, poseStack);
    }
}
