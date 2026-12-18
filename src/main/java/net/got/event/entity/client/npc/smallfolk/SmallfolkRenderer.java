package net.got.event.entity.client.npc.smallfolk;

import com.mojang.blaze3d.vertex.PoseStack;
import net.got.event.entity.client.model.ModelLayers;
import net.got.event.entity.client.npc.smallfolk.skin.GeneratedSkins;
import net.got.event.entity.npc.NpcGender;
import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;

public final class SmallfolkRenderer<T extends SmallfolkEntity>
        extends HumanoidMobRenderer<T, SmallfolkRenderState, HumanoidModel<SmallfolkRenderState>> {

    private final Identifier[] maleTextures;
    private final Identifier[] femaleTextures;

    private static final float PLAYER_SCALE = 0.9375F;

    public SmallfolkRenderer(EntityRendererProvider.Context ctx,
                             Identifier[] maleTextures,
                             Identifier[] femaleTextures) {
        super(ctx,
                new SmallfolkModel(ctx.bakeLayer(ModelLayers.SMALLFOLK)),
                PLAYER_SCALE);
        this.maleTextures   = maleTextures;
        this.femaleTextures = femaleTextures;
        // Vanilla armor slots (helmet/bascinet, padded coif, wool breeches, boots, bronze/steel pieces).
        // HumanoidMobRenderer doesn't add this layer itself, so without it nothing in the HEAD/CHEST/LEGS/FEET
        // slots is drawn. Fully qualified because net.got.event.entity.client.model.ModelLayers is imported here.
        addLayer(new net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer<>(this,
                // ArmorModelSet is a record of the four per-slot values, so .map() bakes each layer without
                // having to name the class (its package differs between Minecraft versions).
                net.minecraft.client.model.geom.ModelLayers.PLAYER_ARMOR.map(
                        layer -> new HumanoidModel<SmallfolkRenderState>(ctx.bakeLayer(layer))),
                ctx.getEquipmentRenderer()));
        addLayer(new net.got.client.armor.GambesonLayer<>(this,
                new net.got.client.armor.GotBodyArmorModel(
                        ctx.bakeLayer(net.got.client.armor.GambesonModel.LAYER_LOCATION), true)));
        addLayer(new net.got.client.armor.HauberkLayer<>(this,
                new net.got.client.armor.GotBodyArmorModel(
                        ctx.bakeLayer(net.got.client.armor.HauberkModel.LAYER_LOCATION), true)));
        addLayer(net.got.client.armor.BrigandineLayer.create(this, ctx::bakeLayer));
        addLayer(net.got.client.armor.PlateLayer.create(this, ctx::bakeLayer));
        addLayer(net.got.client.armor.CloakLayer.create(this, ctx::bakeLayer));
        addLayer(new net.got.client.armor.CoifLayer<>(this,
                new net.got.client.armor.GotHelmBodyModel(
                        ctx.bakeLayer(net.got.client.armor.MailCoifModel.LAYER_LOCATION))));
    }

    @Override
    public SmallfolkRenderState createRenderState() {
        return new SmallfolkRenderState();
    }

    @Override
    public void extractRenderState(T entity, SmallfolkRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);

        boolean female = entity.getGender() == NpcGender.FEMALE;
        state.isFemale = female;
        state.variant  = entity.getVariant();
        state.variantsPerGender = entity.getVariantsPerGender();

        state.texture = resolveTexture(entity, female);

        state.isTalking    = entity.isTalking();
        state.talkHeadYaw  = entity.getTalkHeadYaw();
        state.talkHeadPitch = entity.getTalkHeadPitch();
        state.talkGesture  = entity.getTalkGesture();
    }

    /**
     * NPC types that combine skins live (usesGeneratedSkin) get a texture built from their UUID (beggars use the
     * beggar outfit parts); everything else, and any failure, uses the static texture arrays.
     */
    private Identifier resolveTexture(T entity, boolean female) {
        if (entity.usesGeneratedSkin()) {
            Identifier generated = GeneratedSkins.get(entity.getUUID(), female, entity.isBeggar(), entity.getNpcAge());
            if (generated != null) return generated;
        }
        if (female) {
            int idx = entity.getVariant() - entity.getVariantsPerGender();
            return femaleTextures[Math.abs(idx) % femaleTextures.length];
        }
        return maleTextures[entity.getVariant() % maleTextures.length];
    }

    @Override
    protected void scale(SmallfolkRenderState state, PoseStack poseStack) {
        poseStack.scale(PLAYER_SCALE, PLAYER_SCALE, PLAYER_SCALE);
    }

    @Override
    public Identifier getTextureLocation(SmallfolkRenderState state) {
        return state.texture;
    }
}