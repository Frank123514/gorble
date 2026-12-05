package net.got.event.entity.client.direwolf;

import com.mojang.blaze3d.vertex.PoseStack;
import net.got.event.entity.client.model.ModelLayers;
import net.got.event.entity.direwolf.DirewolfEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

public class DirewolfRenderer
        extends MobRenderer<DirewolfEntity, DirewolfRenderState, DirewolfModel> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath("got", "textures/entity/animals/got_direwolf.png");

    public DirewolfRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,
                new DirewolfModel(ctx.bakeLayer(ModelLayers.GOT_DIREWOLF)),
                0.8F);
    }

    @Override
    public DirewolfRenderState createRenderState() {
        return new DirewolfRenderState();
    }

    @Override
    public void extractRenderState(DirewolfEntity entity,
                                   DirewolfRenderState state,
                                   float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.gaitPhase       = entity.getGaitPhase(partialTick);
        state.runBlend        = entity.getRunBlend(partialTick);
        state.sitAmount       = entity.getSitAmount(partialTick);
        state.howlAmount      = entity.getHowlAmount(partialTick);
        state.howlTime        = entity.getHowlTime(partialTick);
        state.attackProgress  = entity.getAttackProgress(partialTick);
    }

    @Override
    public Identifier getTextureLocation(DirewolfRenderState state) {
        return TEXTURE;
    }

    @Override
    protected void scale(DirewolfRenderState state, PoseStack poseStack) {
        if (state.isBaby) {
            poseStack.scale(0.5F, 0.5F, 0.5F);
        }
        super.scale(state, poseStack);
    }
}
