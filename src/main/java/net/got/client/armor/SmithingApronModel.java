package net.got.client.armor;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.Identifier;

// Converted from the Blockbench "smithing apron" export (smithing_apron.bbmodel / player.java).
// Worn in the vanilla CHESTPLATE slot (equipment layer "humanoid"), wrapped in GotBodyArmorModel(root, true)
// at render time so the skirt flaps (the "pants" cubes) ride on the legs and follow the walk cycle.
// Parts: jacket (bib, straps, belt, pocket) on the body + one pants cube per leg (the short skirt flaps
// over the thighs). No sleeves, so the arms stay empty.
// UVs are the vanilla player layout the bbmodel was made in: jacket (16,32), right pants (0,32), left pants (0,48).
// Texture sheet is 64x64 (textures/entity/equipment/humanoid/smithing_apron.png).
public class SmithingApronModel {

	/**
	 * Bib / belt: just outside the body and the gambeson (0.25), so it sits on top of both. Hauberk (0.5)
	 * and the boiled leather jerkin (0.8) are bigger and cover it, which is the right order for an apron
	 * that is worn as clothing. UVs don't change with deformation.
	 */
	private static final float JACKET_DEFORM = 0.30F;

	/**
	 * Skirt flaps: bigger than the leather breeches (0.45) and the hauberk (0.5) so the flaps are not buried
	 * inside the legwear, but smaller than the jerkin (0.8).
	 */
	private static final float SKIRT_DEFORM = 0.55F;

	public static final ModelLayerLocation LAYER_LOCATION =
			new ModelLayerLocation(Identifier.fromNamespaceAndPath("got", "smithing_apron"), "main");

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		// "hat" must hang off "head" (HumanoidModel does head.getChild("hat")), not off root.
		PartDefinition head = partdefinition.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
		head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);

		// Body / legs carry no cubes of their own -- the real geometry is on the jacket / pants.
		PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
		body.addOrReplaceChild("jacket",
				CubeListBuilder.create()
						.texOffs(16, 32).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(JACKET_DEFORM)),
				PartPose.ZERO);

		partdefinition.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
		partdefinition.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));

		PartDefinition rightLeg = partdefinition.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
		rightLeg.addOrReplaceChild("right_pants",
				CubeListBuilder.create()
						.texOffs(0, 32).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(SKIRT_DEFORM)),
				PartPose.ZERO);

		PartDefinition leftLeg = partdefinition.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
		leftLeg.addOrReplaceChild("left_pants",
				CubeListBuilder.create()
						.texOffs(0, 48).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(SKIRT_DEFORM)),
				PartPose.ZERO);

		return LayerDefinition.create(meshdefinition, 64, 64);
	}
}
