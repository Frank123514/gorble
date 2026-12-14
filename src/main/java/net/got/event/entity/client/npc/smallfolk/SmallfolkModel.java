package net.got.event.entity.client.npc.smallfolk;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.Identifier;

public class SmallfolkModel extends HumanoidModel<SmallfolkRenderState>
        implements SmallfolkModelParts {

    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath("got", "smallfolk"), "main");

    // Skin is 64x128: the top 64x64 is the normal skin layout, the extra rows below hold the female hair extension.
    public static final int TEX_W = 64;
    public static final int TEX_H = 128;
    private static final int HAIR_U = 0;
    private static final int HAIR_V = 64;

    private final ModelPart hairExtension;
    private final ModelPart breasts;
    private final ModelPart jacket;
    private final ModelPart jacketFemale;
    private final ModelPart rightArmFemale;
    private final ModelPart leftArmFemale;

    public SmallfolkModel(ModelPart root) {
        super(root);
        this.hairExtension   = head.getChild("hair_extension");
        this.breasts         = body.getChild("breasts");
        this.jacket          = body.getChild("jacket");
        this.jacketFemale    = body.getChild("jacket_female");
        this.rightArmFemale  = root.getChild("right_arm_female");
        this.leftArmFemale   = root.getChild("left_arm_female");

        // The mesh also carries "armor_*" duplicates of the outer layers at deform 0.5 (same UVs as the jacket,
        // sleeves and pants). Nothing ever hid them, so they were what you actually saw in-game and they covered the
        // real outer layers (jacket / jacket_female / sleeves / pants), which is why resizing those changed nothing.
        // Hidden so the layers below are the visible ones.
        hide(body,                          "armor_body");
        hide(rightArm,                      "armor_right_arm");
        hide(leftArm,                       "armor_left_arm");
        hide(rightArmFemale,                "armor_right_arm_female");
        hide(leftArmFemale,                 "armor_left_arm_female");
        hide(rightLeg,                      "armor_right_leg");
        hide(rightLeg,                      "armor_right_boot");
        hide(leftLeg,                       "armor_left_leg");
        hide(leftLeg,                       "armor_left_boot");
    }

    private static void hide(ModelPart parent, String child) {
        parent.getChild(child).visible = false;
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition head = root.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        // Female long hair: a 2nd cube on the head that continues it straight down (head spans y -8..0, this one
        // y 0..4, same 8x8 footprint). It has its own UV block in the extra space at the bottom of the (now 64x128)
        // skin: texOffs(0, 64) -> sides on v72..76 (u right 0-8, front 8-16, left 16-24, back 24-32), top/bottom on
        // v64..72. Only shown for female NPCs (see setupAnim). Exactly 8x4x8 with no grow, matching the bbmodel.
        head.addOrReplaceChild("hair_extension",
                CubeListBuilder.create()
                        .texOffs(HAIR_U, HAIR_V).addBox(-4.0F, 0.0F, -4.0F, 8.0F, 4.0F, 8.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        head.addOrReplaceChild("hat",
                CubeListBuilder.create()
                        .texOffs(32, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.5F)),
                PartPose.ZERO);

        head.addOrReplaceChild("armor_head",
                CubeListBuilder.create()
                        .texOffs(32, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.5F)),
                PartPose.ZERO);

        PartDefinition body = root.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(16, 16).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        body.addOrReplaceChild("armor_body",
                CubeListBuilder.create()
                        .texOffs(16, 32).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.5F)),
                PartPose.ZERO);

        // Male outer body layer: same size as the gambeson model's layers (0.25).
        body.addOrReplaceChild("jacket",
                CubeListBuilder.create()
                        .texOffs(16, 32).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.ZERO);

        // Female outer body layer: same UV and size as the male "jacket" (0.25, the gambeson's size) and the pants layers, but kept as its
        // own part so it can be tuned separately. Toggled in setupAnim.
        body.addOrReplaceChild("jacket_female",
                CubeListBuilder.create()
                        .texOffs(16, 32).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.ZERO);

        body.addOrReplaceChild("cape",
                CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 3.0F));

        body.addOrReplaceChild("breasts",
                CubeListBuilder.create()
                        .texOffs(24, 3).addBox(-3.0F, -2.0F, -1.0F, 6.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 4.0F, -1.7F, -0.3491F, 0.0F, 0.0F));

        PartDefinition rightArm = root.addOrReplaceChild("right_arm",
                CubeListBuilder.create()
                        .texOffs(40, 16).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-5.0F, 2.0F, 0.0F));

        rightArm.addOrReplaceChild("armor_right_arm",
                CubeListBuilder.create()
                        .texOffs(40, 32).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.5F)),
                PartPose.ZERO);

        rightArm.addOrReplaceChild("right_sleeve",
                CubeListBuilder.create()
                        .texOffs(40, 32).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.ZERO);

        rightArm.addOrReplaceChild("right_item",
                CubeListBuilder.create(), PartPose.offset(-1.0F, 9.3F, 2.0F));

        PartDefinition leftArm = root.addOrReplaceChild("left_arm",
                CubeListBuilder.create()
                        .texOffs(32, 48).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(5.0F, 2.0F, 0.0F));

        leftArm.addOrReplaceChild("armor_left_arm",
                CubeListBuilder.create()
                        .texOffs(48, 48).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.5F)),
                PartPose.ZERO);

        leftArm.addOrReplaceChild("left_sleeve",
                CubeListBuilder.create()
                        .texOffs(48, 48).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.ZERO);

        leftArm.addOrReplaceChild("left_item",
                CubeListBuilder.create(), PartPose.offset(1.0F, 9.3F, 2.0F));

        PartDefinition rightArmFemale = root.addOrReplaceChild("right_arm_female",
                CubeListBuilder.create()
                        .texOffs(40, 16).addBox(-2.0F, -2.0F, -2.0F, 3.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-5.0F, 2.5F, 0.0F));

        rightArmFemale.addOrReplaceChild("armor_right_arm_female",
                CubeListBuilder.create()
                        .texOffs(40, 32).addBox(-2.0F, -2.0F, -2.0F, 3.0F, 12.0F, 4.0F, new CubeDeformation(0.5F)),
                PartPose.ZERO);

        rightArmFemale.addOrReplaceChild("right_sleeve_female",
                CubeListBuilder.create()
                        .texOffs(40, 32).addBox(-2.0F, -2.0F, -2.0F, 3.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.ZERO);

        rightArmFemale.addOrReplaceChild("right_item_female",
                CubeListBuilder.create(), PartPose.offset(-1.0F, 9.3F, 2.0F));

        PartDefinition leftArmFemale = root.addOrReplaceChild("left_arm_female",
                CubeListBuilder.create()
                        .texOffs(32, 48).addBox(-1.0F, -2.0F, -2.0F, 3.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(5.0F, 2.5F, 0.0F));

        leftArmFemale.addOrReplaceChild("armor_left_arm_female",
                CubeListBuilder.create()
                        .texOffs(48, 48).addBox(-1.0F, -2.0F, -2.0F, 3.0F, 12.0F, 4.0F, new CubeDeformation(0.5F)),
                PartPose.ZERO);

        leftArmFemale.addOrReplaceChild("left_sleeve_female",
                CubeListBuilder.create()
                        .texOffs(48, 48).addBox(-1.0F, -2.0F, -2.0F, 3.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.ZERO);

        leftArmFemale.addOrReplaceChild("left_item_female",
                CubeListBuilder.create(), PartPose.offset(1.0F, 9.3F, 2.0F));

        PartDefinition rightLeg = root.addOrReplaceChild("right_leg",
                CubeListBuilder.create()
                        .texOffs(0, 16).addBox(-2.1F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-1.9F, 12.0F, 0.0F));

        rightLeg.addOrReplaceChild("armor_right_leg",
                CubeListBuilder.create()
                        .texOffs(0, 32).addBox(-2.1F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.5F)),
                PartPose.ZERO);

        rightLeg.addOrReplaceChild("armor_right_boot",
                CubeListBuilder.create()
                        .texOffs(0, 32).addBox(-2.1F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.5F)),
                PartPose.ZERO);

        rightLeg.addOrReplaceChild("right_pants",
                CubeListBuilder.create()
                        .texOffs(0, 32).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.ZERO);

        PartDefinition leftLeg = root.addOrReplaceChild("left_leg",
                CubeListBuilder.create()
                        .texOffs(16, 48).addBox(-1.9F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(1.9F, 12.0F, 0.0F));

        leftLeg.addOrReplaceChild("armor_left_leg",
                CubeListBuilder.create()
                        .texOffs(0, 48).addBox(-1.9F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.5F)),
                PartPose.ZERO);

        leftLeg.addOrReplaceChild("armor_left_boot",
                CubeListBuilder.create()
                        .texOffs(0, 48).addBox(-1.9F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.5F)),
                PartPose.ZERO);

        leftLeg.addOrReplaceChild("left_pants",
                CubeListBuilder.create()
                        .texOffs(0, 48).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, TEX_W, TEX_H);
    }

    @Override
    public void setupAnim(SmallfolkRenderState state) {
        super.setupAnim(state);

        hairExtension.visible = state.isFemale;

        if (state.isFemale) {

            breasts.visible        = true;
            jacket.visible         = false;
            jacketFemale.visible   = true;
            rightArmFemale.visible = true;
            leftArmFemale.visible  = true;

            rightArm.visible = false;
            leftArm.visible  = false;

            rightArmFemale.loadPose(rightArm.storePose());
            leftArmFemale.loadPose(leftArm.storePose());

            ModelPart rightSleeveFemale = rightArmFemale.getChild("right_sleeve_female");
            ModelPart leftSleeveFemale  = leftArmFemale.getChild("left_sleeve_female");
            if (rightSleeveFemale != null && rightArm.getChild("right_sleeve") != null) {
                rightSleeveFemale.loadPose(rightArm.getChild("right_sleeve").storePose());
            }
            if (leftSleeveFemale != null && leftArm.getChild("left_sleeve") != null) {
                leftSleeveFemale.loadPose(leftArm.getChild("left_sleeve").storePose());
            }

        } else {

            breasts.visible        = false;
            jacket.visible         = true;
            jacketFemale.visible   = false;
            rightArmFemale.visible = false;
            leftArmFemale.visible  = false;

            rightArm.visible = true;
            leftArm.visible  = true;
        }

        applyTalkAnimation(state);
    }

    private void applyTalkAnimation(SmallfolkRenderState state) {
        if (!state.isTalking && state.talkHeadYaw == 0f
                && state.talkHeadPitch == 0f && state.talkGesture == 0f) return;

        this.head.yRot += state.talkHeadYaw;
        this.head.xRot += state.talkHeadPitch;

        if (state.isFemale) {
            this.rightArmFemale.xRot -= state.talkGesture;
        } else {
            this.rightArm.xRot -= state.talkGesture;
        }
        this.body.yRot += state.talkGesture * 0.1F;
    }

    @Override public ModelPart sfHead()            { return head; }
    @Override public ModelPart sfBody()            { return body; }
    @Override public ModelPart sfRightArm()        { return rightArm; }
    @Override public ModelPart sfLeftArm()         { return leftArm; }
    @Override public ModelPart sfRightLeg()        { return rightLeg; }
    @Override public ModelPart sfLeftLeg()         { return leftLeg; }
    @Override public ModelPart sfRightItemAnchor() { return rightArm.getChild("right_item"); }
    @Override public ModelPart sfLeftItemAnchor()  { return leftArm.getChild("left_item"); }
}