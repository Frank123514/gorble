package net.got.client.armor;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.Identifier;

// Geometry-only, wrapped in GotHelmModel at render time -- see BascinetModel.
// Converted from conical_player_model_classic.bbmodel (built on the vanilla player
// model, helmet cubes in the "hat" group). Blockbench -> Minecraft mapping:
// mc_y = 24 - bb_yMax, x and z unchanged.
// Texture sheet is 64x32 (textures/entity/equipment/humanoid/conical_cap.png).
// Sized to match the other helmets: base layer grows 0.5 (9x9x9, like SkullCap/Bascinet/...) and the outer shell is
// 9.5 wide/deep x 10.5 tall (the others get that from a 7x8x7 box + 1.25; here the box stays 8x8x8 so the
// existing texture mapping is unchanged, so x/z grow 0.75 and y grows 1.25).
public class ConicalCapModel {

	public static final ModelLayerLocation LAYER_LOCATION =
			new ModelLayerLocation(Identifier.fromNamespaceAndPath("got", "conical_cap"), "main");

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition head = partdefinition.addOrReplaceChild("head",
				CubeListBuilder.create()
						.texOffs(24, 27).addBox(-2.0F, -11.975F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.52315F))
						.texOffs(27, 29).addBox(-1.0F, -12.975F, -1.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.52315F))
						.texOffs(0, 25).addBox(-3.0F, -10.475F, -3.0F, 6.0F, 1.0F, 6.0F, new CubeDeformation(0.765F))
						.texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.5F))
						.texOffs(32, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.75F, 1.25F, 0.75F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		// "hat" must hang off "head" (HumanoidModel does head.getChild("hat")), not off root.
		head.addOrReplaceChild("hat", CubeListBuilder.create().addBox(0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
		partdefinition.addOrReplaceChild("body",      CubeListBuilder.create().addBox(0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
		partdefinition.addOrReplaceChild("right_arm", CubeListBuilder.create().addBox(0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F), PartPose.offset(-5.0F, 2.0F, 0.0F));
		partdefinition.addOrReplaceChild("left_arm",  CubeListBuilder.create().addBox(0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F), PartPose.offset(5.0F, 2.0F, 0.0F));
		partdefinition.addOrReplaceChild("right_leg", CubeListBuilder.create().addBox(0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F), PartPose.offset(-1.9F, 12.0F, 0.0F));
		partdefinition.addOrReplaceChild("left_leg",  CubeListBuilder.create().addBox(0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F), PartPose.offset(1.9F, 12.0F, 0.0F));

		return LayerDefinition.create(meshdefinition, 64, 32);
	}
}
