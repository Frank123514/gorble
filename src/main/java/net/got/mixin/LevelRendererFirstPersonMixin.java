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

        // Face the body where the camera faces (it normally lags behind while you move or turn),
        // then push it back so only the front of the chest and shoulders is in view.
        float yaw = player.getViewYRot(partialTick);
        avatar.bodyRot = yaw;
        avatar.yRot = 0.0F;
        double back = FirstPersonBodyState.BODY_OFFSET_BACK
                + (avatar.isCrouching ? FirstPersonBodyState.CROUCH_EXTRA_BACK : 0.0D);
        avatar.x += Mth.sin(yaw * Mth.DEG_TO_RAD) * back;
        avatar.z -= Mth.cos(yaw * Mth.DEG_TO_RAD) * back;

        // Things on the back or shoulders
        avatar.showCape = false;
        avatar.arrowCount = 0;
        avatar.stingerCount = 0;
        avatar.parrotOnLeftShoulder = null;
        avatar.parrotOnRightShoulder = null;
        if (avatar.chestEquipment.has(net.minecraft.core.component.DataComponents.GLIDER)) {
            avatar.chestEquipment = ItemStack.EMPTY;
        }

        // Hide all head/helmet/skull/pumpkin layers for the first-person camera without touching 3rd person.
        avatar.headEquipment = ItemStack.EMPTY;
        avatar.heldOnHead.clear();
        avatar.shadowRadius = 0.0F;

        levelRenderState.entityRenderStates.add(avatar);
    }
}
