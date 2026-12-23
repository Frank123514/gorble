package net.got.mixin;

import net.got.client.animation.FirstPersonBodyState;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Injects the local player's full third-person render state into first-person view
 * (pulled slightly back so looking down shows torso, arms, legs, armor, cloak, and weapons)
 * while clearing head/helmet equipment so the camera never clips inside the player's own face.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererFirstPersonMixin {

    @Shadow @Final private Minecraft minecraft;

    @Shadow
    private EntityRenderState extractEntity(Entity entity, float partialTick) {
        throw new AssertionError();
    }

    @Inject(method = "extractVisibleEntities", at = @At("TAIL"), remap = false)
    private void got$addFirstPersonPlayerBody(
            Camera camera,
            Frustum frustum,
            DeltaTracker deltaTracker,
            LevelRenderState levelRenderState,
            CallbackInfo ci
    ) {
        LocalPlayer player = this.minecraft.player;
        if (!FirstPersonBodyState.shouldRenderLocalFirstPerson(camera, player)) return;

        // Avoid duplicate submission if another mod or state already added the local player.
        int playerId = player.getId();
        for (EntityRenderState existing : levelRenderState.entityRenderStates) {
            if (existing instanceof AvatarRenderState avatar && avatar.id == playerId) {
                return;
            }
        }

        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        EntityRenderState state = this.extractEntity(player, partialTick);
        if (!(state instanceof AvatarRenderState avatar)) return;

        // Mark this render state ONLY for the first-person world pass (inventory paper-doll stays intact!).
        avatar.setRenderData(FirstPersonBodyState.KEY, Boolean.TRUE);

        // Pull body slightly backward along the horizontal body yaw so the camera sits cleanly in front of the chest.
        float yawRad = Mth.lerp(partialTick, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        double backX = Mth.sin(yawRad) * FirstPersonBodyState.BODY_OFFSET_BACK;
        double backZ = -Mth.cos(yawRad) * FirstPersonBodyState.BODY_OFFSET_BACK;
        avatar.x += backX;
        avatar.z += backZ;

        // Hide all head/helmet/skull/pumpkin layers for the first-person camera without touching 3rd person.
        avatar.headEquipment = ItemStack.EMPTY;
        avatar.heldOnHead.clear();
        avatar.shadowRadius = 0.0F;

        levelRenderState.entityRenderStates.add(avatar);
    }
}
