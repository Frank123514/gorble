package net.got.client.armor;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.Identifier;

// Fur boots. Worn in the vanilla BOOTS slot (equipment layer "humanoid"), wrapped in GotLegArmorModel.
// Vanilla player UV layout: right leg = (0,16) + (0,32), left leg = (16,48) + (0,48).
// The inner layer is the dark boot (bottom 6px of the leg plus sole); the outer layer is the ragged fur
// band (leg rows 5-7) that hides the top edge of the boot.
// Texture sheet is 64x64 (textures/entity/equipment/humanoid/fur_boots.png).
public class FurBootsModel {

	/** Inner (foot) layer: same size as the breeches so the two meet cleanly. Well under the jerkin's 0.75. */
	private static final float DEFORM = 0.45F;
	/** Outer fur layer: puffed out past the foot layer so the fur reads as thick. */
	private static final float CUFF_DEFORM = 0.75F;

	public static final ModelLayerLocation LAYER_LOCATION =
			new ModelLayerLocation(Identifier.fromNamespaceAndPath("got", "fur_boots"), "main");

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		// "hat" must hang off "head" (HumanoidModel does head.getChild("hat")), not off root.
		PartDefinition head = partdefinition.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
		head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		partdefinition.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
		partdefinition.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
		partdefinition.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));

		PartDefinition rightLeg = partdefinition.addOrReplaceChild("right_leg",
				CubeListBuilder.create()
						.texOffs(0, 16).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(DEFORM)),
				PartPose.offset(-1.9F, 12.0F, 0.0F));
		rightLeg.addOrReplaceChild("right_cuff",
				CubeListBuilder.create()
						.texOffs(0, 32).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(CUFF_DEFORM)),
				PartPose.ZERO);

		PartDefinition leftLeg = partdefinition.addOrReplaceChild("left_leg",
				CubeListBuilder.create()
						.texOffs(16, 48).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(DEFORM)),
				PartPose.offset(1.9F, 12.0F, 0.0F));
		leftLeg.addOrReplaceChild("left_cuff",
				CubeListBuilder.create()
						.texOffs(0, 48).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(CUFF_DEFORM)),
				PartPose.ZERO);

		return LayerDefinition.create(meshdefinition, 64, 64);
	}
}
