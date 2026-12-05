package net.got.event.entity.client.direwolf;

import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Blocky, vanilla-wolf style direwolf: one box body with a chunky mane, a boxy head with
 * snout/jaw/ears, a single tail and four straight box legs. Texture is 128x64, 1 texel = 1 unit.
 */
public class DirewolfModel extends EntityModel<DirewolfRenderState> {

    final ModelPart body;
    final ModelPart mane;
    final ModelPart head;
    final ModelPart snout;
    final ModelPart jaw;
    final ModelPart ear_right;
    final ModelPart ear_left;
    final ModelPart tail;
    final ModelPart leg_front_left;
    final ModelPart leg_front_right;
    final ModelPart leg_back_left;
    final ModelPart leg_back_right;
    private final ModelPart root;
    private final ModelPart[] allParts;
    private final Map<AnimationDefinition, KeyframeAnimation> bakedAnimations = new HashMap<>();

    public DirewolfModel(ModelPart root) {
        super(root);
        this.root            = root;
        this.body            = root.getChild("body");
        this.mane            = body.getChild("mane");
        this.head            = body.getChild("head");
        this.snout           = head.getChild("snout");
        this.jaw             = head.getChild("jaw");
        this.ear_right       = head.getChild("ear_right");
        this.ear_left        = head.getChild("ear_left");
        this.tail            = body.getChild("tail");
        this.leg_front_left  = body.getChild("leg_front_left");
        this.leg_front_right = body.getChild("leg_front_right");
        this.leg_back_left   = body.getChild("leg_back_left");
        this.leg_back_right  = body.getChild("leg_back_right");
        this.allParts = new ModelPart[]{body, mane, head, snout, jaw, ear_right, ear_left, tail,
                leg_front_left, leg_front_right, leg_back_left, leg_back_right};
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Body: 10 wide, 10 tall, 16 long. Pivot at the body centre so it can pitch / roll / bob.
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5F, -5F, -8F, 10F, 10F, 16F)
                        .texOffs(80, 26).addBox(-1F, -8F, 3F, 2F, 3F, 2F)
                        .addBox(-1F, -8F, 6F, 2F, 3F, 2F),
                PartPose.offset(0F, 7F, 4F));

        // Chunky mane / chest over the front half, with a few back spikes.
        body.addOrReplaceChild("mane", CubeListBuilder.create()
                        .texOffs(52, 0).addBox(-6F, -6F, -5F, 12F, 12F, 10F)
                        .texOffs(80, 26).addBox(-1F, -9F, -4F, 2F, 3F, 2F)
                        .addBox(-1F, -9F, -1F, 2F, 3F, 2F)
                        .addBox(-1F, -9F, 2F, 2F, 3F, 2F),
                PartPose.offset(0F, 0F, -4F));

        // Head (8x8x6) with snout, jaw and ears.
        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 26).addBox(-4F, -4F, -6F, 8F, 8F, 6F),
                PartPose.offset(0F, -1F, -8F));
        head.addOrReplaceChild("snout", CubeListBuilder.create()
                        .texOffs(44, 26).addBox(-2F, 0F, -5F, 4F, 3F, 5F),
                PartPose.offset(0F, 0F, -6F));
        head.addOrReplaceChild("jaw", CubeListBuilder.create()
                        .texOffs(62, 26).addBox(-2F, 0F, -5F, 4F, 2F, 5F),
                PartPose.offset(0F, 3F, -6F));
        head.addOrReplaceChild("ear_left", CubeListBuilder.create()
                        .texOffs(88, 26).addBox(-1F, -3F, 0F, 2F, 3F, 1F),
                PartPose.offset(3F, -4F, -2F));
        head.addOrReplaceChild("ear_right", CubeListBuilder.create()
                        .texOffs(88, 26).addBox(-1F, -3F, 0F, 2F, 3F, 1F),
                PartPose.offset(-3F, -4F, -2F));

        // Tail: 4x10x4 hanging down and back.
        body.addOrReplaceChild("tail", CubeListBuilder.create()
                        .texOffs(28, 26).addBox(-2F, 0F, -2F, 4F, 10F, 4F),
                PartPose.offsetAndRotation(0F, -4F, 9F, 1.0F, 0F, 0F));

        // Legs: 4x14x4, pivot at the hip. Feet end exactly on the ground (model y = 24).
        CubeListBuilder leg = CubeListBuilder.create().texOffs(96, 0).addBox(-2F, 0F, -2F, 4F, 14F, 4F);
        body.addOrReplaceChild("leg_front_left",  leg, PartPose.offset( 3.5F, 3F, -6F));
        body.addOrReplaceChild("leg_front_right", leg, PartPose.offset(-3.5F, 3F, -6F));
        body.addOrReplaceChild("leg_back_left",   leg, PartPose.offset( 3.5F, 3F,  5F));
        body.addOrReplaceChild("leg_back_right",  leg, PartPose.offset(-3.5F, 3F,  5F));

        return LayerDefinition.create(mesh, 128, 64);
    }

    public void applyAnimation(AnimationDefinition definition, float ageInTicks, float weight) {
        for (ModelPart part : allParts) {
            part.resetPose();
        }
        bakedAnimations.computeIfAbsent(definition, d -> d.bake(this.root)).apply((long) (ageInTicks * 50F), weight);
    }

    @Override
    public void setupAnim(DirewolfRenderState state) {
    }
}
