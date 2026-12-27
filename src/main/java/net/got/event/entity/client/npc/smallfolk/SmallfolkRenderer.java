package net.got.event.entity.client.npc.smallfolk;

import com.mojang.blaze3d.vertex.PoseStack;
import net.got.event.entity.client.model.ModelLayers;
import net.got.event.entity.client.npc.smallfolk.skin.GeneratedSkins;
import net.got.event.entity.npc.NpcGender;
import net.got.event.entity.npc.NpcTalkAnimations;
import net.got.event.entity.npc.NpcWeaponStyle;
import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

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
        // Vanilla armor slots (helmet/bascinet, padded coif, leather breeches, boots, bronze/steel pieces).
        // HumanoidMobRenderer doesn't add this layer itself, so without it nothing in the HEAD/CHEST/LEGS/FEET
        // slots is drawn. Fully qualified because net.got.event.entity.client.model.ModelLayers is imported here.
        addLayer(new net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer<>(this,
                // ArmorModelSet is a record of the four per-slot values, so .map() bakes each layer without
                // having to name the class (its package differs between Minecraft versions).
                net.minecraft.client.model.geom.ModelLayers.PLAYER_ARMOR.map(
                        layer -> new SyncedArmorModel(ctx.bakeLayer(layer))),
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
        addLayer(new HipWeaponLayer(this));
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
        state.isChildNpc = entity.isChild();
        state.variant  = entity.getVariant();
        state.variantsPerGender = entity.getVariantsPerGender();

        state.texture = resolveTexture(entity, female);

        state.isTalking    = entity.isTalking();
        state.talkHeadYaw  = entity.getTalkHeadYaw();
        state.talkHeadPitch = entity.getTalkHeadPitch();
        state.talkGesture  = entity.getTalkGesture();

        // Deterministic per-NPC personality & animation phase offset.
        long uuidBits = entity.getUUID().getLeastSignificantBits();
        state.entitySeed = ((uuidBits & 0xFFFFL) / 65535.0F) * 10.0F;
        state.talkStyle  = Math.abs((int) ((uuidBits >>> 16) % NpcTalkAnimations.STYLE_COUNT));

        // Smooth locomotion / airborne / climb / riding / talk states.
        state.groundGaitPhase  = entity.getAnimGaitPhase(partialTick);
        state.groundSpeed      = entity.getAnimGroundSpeed(partialTick);
        state.runBlend         = entity.getAnimRunBlend(partialTick);
        state.jumpBlend        = entity.getAnimJumpBlend(partialTick);
        state.verticalVelocity = (float) entity.getDeltaMovement().y;
        state.climbBlend       = entity.getAnimClimbBlend(partialTick);
        state.climbPhase       = entity.getAnimClimbPhase(partialTick);
        state.climbDirection   = entity.getAnimClimbDir(partialTick);
        state.rideBlend        = entity.getAnimRideBlend(partialTick);
        state.isRidingHorse    = entity.getVehicle() instanceof AbstractHorse;
        state.mountSpeed       = entity.getAnimMountSpeed(partialTick);
        state.talkBlend        = entity.getAnimTalkBlend(partialTick);
        state.talkTime         = entity.getAnimTalkTime(partialTick);

        // Weapon & shield classification + active attack clock.
        ItemStack mainHand = entity.getMainHandItem();
        ItemStack offHand  = entity.getOffhandItem();
        state.weaponStyle      = NpcWeaponStyle.classify(mainHand);
        state.hasOffhandShield = NpcWeaponStyle.isShield(offHand);
        state.grip             = net.got.combat.WeaponHands.grip(mainHand);
        state.customAttackProgress = entity.getAnimAttackProgress(partialTick);
        if (state.customAttackProgress >= 0.0F) {
            // Use the weapon style captured when the swing started so swapping mid-swing won't snap.
            state.weaponStyle = entity.getAnimAttackStyle();
        }
        // A sword or axe rests on the leg until the NPC is fighting (isAggressive is synced by the melee goal).
        ItemStack hip = entity.getHipWeapon();
        if (!entity.isAggressive() && state.customAttackProgress < 0.0F && isSheathable(mainHand)) {
            hip = mainHand;
            state.rightHandItemState.clear();
            state.rightArmPose = HumanoidModel.ArmPose.EMPTY;
            state.weaponStyle = NpcWeaponStyle.FIST;
        }
        state.hipWeaponIsAxe = NpcWeaponStyle.classify(hip) == NpcWeaponStyle.AXE;
        this.itemModelResolver.updateForLiving(state.hipWeapon, hip, ItemDisplayContext.NONE, entity);
        state.attackVariant    = entity.getAnimAttackVariant();
        state.bowDrawProgress  = entity.getAnimBowDraw(partialTick);
        state.bowReleaseRecoil = entity.getAnimBowRecoil(partialTick);
    }

    /** Swords and axes can be worn on the leg. Spears, bows and the smithing hammer stay in hand. */
    private static boolean isSheathable(ItemStack stack) {
        NpcWeaponStyle style = NpcWeaponStyle.classify(stack);
        return (style == NpcWeaponStyle.SWORD || style == NpcWeaponStyle.AXE)
                && !(stack.getItem() instanceof net.got.item.SmithingHammerItem);
    }

    /** Vanilla-slot armor wrapper synced to {@link SmallfolkAnimator} so armor never lags behind the NPC. */
    private static final class SyncedArmorModel extends HumanoidModel<SmallfolkRenderState> {
        SyncedArmorModel(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(SmallfolkRenderState state) {
            this.allParts().forEach(ModelPart::resetPose);
            SmallfolkAnimator.apply(this, state);
        }
    }

    /**
     * NPC types that combine skins live (usesGeneratedSkin) get a texture built from their UUID (beggars use the
     * beggar outfit parts); everything else, and any failure, uses the static texture arrays.
     */
    private Identifier resolveTexture(T entity, boolean female) {
        if (entity.usesGeneratedSkin()) {
            Identifier generated = GeneratedSkins.get(
                    entity.getUUID(), female, entity.isBarefootSkin(), entity.getNpcAge(), entity.usesFreefolkClothes());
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