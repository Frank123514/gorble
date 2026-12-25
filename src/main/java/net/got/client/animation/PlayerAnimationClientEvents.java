package net.got.client.animation;

import com.google.common.reflect.TypeToken;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.got.GotMod;
import net.got.event.entity.client.npc.smallfolk.HumanoidAnimState;
import net.got.event.entity.npc.NpcWeaponStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * Tracks smooth client-side animation state for every visible player (local and
 * multiplayer) and attaches a {@link HumanoidAnimState} to {@link AvatarRenderState}
 * so the player body, vanilla armor, and custom GoT armor/cloaks all share the
 * crisp pendulum animation system from {@code SmallfolkAnimator}.
 */
public final class PlayerAnimationClientEvents {

    private static final float WALK_RAD_PER_BLOCK  = 2.05F;
    private static final float RUN_RAD_PER_BLOCK   = 1.65F;
    private static final float CLIMB_RAD_PER_BLOCK = 3.80F;
    private static final float WALK_SPEED_FULL     = 0.20F;
    private static final float RUN_SPEED_START     = 0.23F;
    private static final float RUN_SPEED_FULL      = 0.275F;
    private static final float TWO_PI_X64          = (float) (Math.PI * 2.0 * 64.0);

    private static final Int2ObjectOpenHashMap<Tracker> TRACKERS = new Int2ObjectOpenHashMap<>();
    private static int tickCounter;

    private PlayerAnimationClientEvents() {}

    @EventBusSubscriber(modid = GotMod.MODID, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent
        public static void registerRenderStateModifiers(RegisterRenderStateModifiersEvent event) {
            event.registerEntityModifier(
                    new TypeToken<LivingEntityRenderer<? extends LivingEntity, LivingEntityRenderState, ?>>() {},
                    (entity, renderState) -> {
                        if (entity instanceof AbstractClientPlayer player && renderState instanceof AvatarRenderState avatarState) {
                            attachState(player, avatarState);
                        }
                    });
        }
    }

    @EventBusSubscriber(modid = GotMod.MODID, value = Dist.CLIENT)
    public static final class GameBus {
        /**
         * A click at an entity or at thin air starts the swing only; the attack itself happens on the contact
         * frame, against whatever is under the crosshair then. Clicks on blocks (mining) are left alone.
         */
        @SubscribeEvent
        public static void onAttackKey(InputEvent.InteractionKeyMappingTriggered event) {
            if (!event.isAttack()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.gameMode == null || mc.player.isSpectator()) return;
            if (mc.hitResult == null || mc.hitResult.getType() == HitResult.Type.BLOCK) return;

            ItemStack stack = mc.player.getMainHandItem();
            NpcWeaponStyle style = NpcWeaponStyle.classify(stack);
            // bows have no melee animation; vanilla spears run their own attack timing
            if (style == NpcWeaponStyle.BOW || stack.is(ItemTags.SPEARS)) return;

            Tracker tracker = TRACKERS.get(mc.player.getId());
            if (tracker == null) {
                tracker = new Tracker(mc.player);
                TRACKERS.put(mc.player.getId(), tracker);
            }
            event.setCanceled(true);
            if (tracker.pendingHitTick >= 0) {     // still winding up: no restarting, no double hit
                event.setSwingHand(false);
                return;
            }
            tracker.startAttack(style);
            tracker.pendingHitTick = style.hitTick(tracker.attackVariant);
            tracker.pendingItem = stack.getItem();
            event.setSwingHand(true);
        }

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                TRACKERS.clear();
                return;
            }
            if (mc.isPaused()) return;

            tickCounter++;
            for (AbstractClientPlayer player : mc.level.players()) {
                Tracker tracker = TRACKERS.get(player.getId());
                if (tracker == null) {
                    tracker = new Tracker(player);
                    TRACKERS.put(player.getId(), tracker);
                }
                tracker.tick(player, tickCounter);
            }

            // Prune trackers for players who left the level / view range.
            if (tickCounter % 100 == 0) {
                TRACKERS.int2ObjectEntrySet().removeIf(entry -> tickCounter - entry.getValue().lastSeenTick > 40);
            }
        }
    }

    private static void attachState(AbstractClientPlayer player, AvatarRenderState renderState) {
        Tracker tracker = TRACKERS.get(player.getId());
        if (tracker == null) {
            tracker = new Tracker(player);
            TRACKERS.put(player.getId(), tracker);
        }

        float pt = renderState.partialTick;
        HumanoidAnimState anim = new HumanoidAnimState();
        anim.isPlayer         = true;
        anim.entitySeed       = tracker.seed;
        anim.groundGaitPhase  = Mth.lerp(pt, tracker.gaitPhaseO, tracker.gaitPhase);
        anim.groundSpeed      = Mth.lerp(pt, tracker.groundSpeedO, tracker.groundSpeed);
        anim.runBlend         = Mth.lerp(pt, tracker.runBlendO, tracker.runBlend);
        anim.jumpBlend        = Mth.lerp(pt, tracker.jumpBlendO, tracker.jumpBlend);
        anim.verticalVelocity = (float) player.getDeltaMovement().y;
        anim.climbBlend       = Mth.lerp(pt, tracker.climbBlendO, tracker.climbBlend);
        anim.climbPhase       = Mth.lerp(pt, tracker.climbPhaseO, tracker.climbPhase);
        anim.climbDirection   = Mth.lerp(pt, tracker.climbDirO, tracker.climbDir);
        anim.rideBlend        = Mth.lerp(pt, tracker.rideBlendO, tracker.rideBlend);
        anim.isRidingHorse    = player.getVehicle() instanceof AbstractHorse;
        anim.mountSpeed       = Mth.lerp(pt, tracker.mountSpeedO, tracker.mountSpeed);

        ItemStack mainHand = player.getMainHandItem();
        ItemStack offHand  = player.getOffhandItem();
        anim.weaponStyle      = NpcWeaponStyle.classify(mainHand);
        anim.hasOffhandShield = NpcWeaponStyle.isShield(offHand);
        anim.grip             = net.got.combat.WeaponHands.grip(mainHand);
        anim.customAttackProgress = tracker.getAttackProgress(pt);
        if (anim.customAttackProgress >= 0.0F) {
            anim.weaponStyle = tracker.attackStyle;
        }
        anim.attackVariant    = tracker.attackVariant;
        anim.bowDrawProgress  = Mth.lerp(pt, tracker.bowDrawO, tracker.bowDraw);
        anim.bowReleaseRecoil = Mth.lerp(pt, tracker.bowRecoilO, tracker.bowRecoil);
        anim.chopBlend        = Mth.lerp(pt, tracker.chopBlendO, tracker.chopBlend);
        anim.chopPhase        = Mth.lerp(pt, tracker.chopPhaseO, tracker.chopPhase);

        renderState.setRenderData(HumanoidAnimState.KEY, anim);
    }

    private static final class Tracker {
        final float seed;
        int lastSeenTick;

        float gaitPhase, gaitPhaseO;
        float groundSpeed, groundSpeedO;
        float runBlend, runBlendO;
        float jumpBlend, jumpBlendO;
        float climbBlend, climbBlendO;
        float climbPhase, climbPhaseO;
        float climbDir, climbDirO;
        float rideBlend, rideBlendO;
        float mountSpeed, mountSpeedO;
        float bowDraw, bowDrawO;
        float bowRecoil, bowRecoilO;
        boolean wasUsingBow;

        float chopBlend, chopBlendO;
        float chopPhase, chopPhaseO;

        boolean prevSwinging;
        int prevSwingTime;
        int attackTicks = -1;
        int attackTicksO = -1;
        int attackDuration = 12;
        int attackVariant;
        NpcWeaponStyle attackStyle = NpcWeaponStyle.FIST;
        /** Local player only: tick of the current swing on which to attack, or -1. */
        int pendingHitTick = -1;
        Item pendingItem;

        void startAttack(NpcWeaponStyle style) {
            if (style != attackStyle) {
                attackVariant = 0;
            } else {
                attackVariant = (attackVariant + 1) % Math.max(1, style.comboCount);
            }
            attackStyle = style;
            attackDuration = style.attackTicks;
            attackTicks = 0;
            attackTicksO = 0;
        }

        private void landHit(AbstractClientPlayer p) {
            pendingHitTick = -1;
            Minecraft mc = Minecraft.getInstance();
            if (p != mc.player || mc.gameMode == null || mc.screen != null || !p.isAlive()
                    || p.getMainHandItem().getItem() != pendingItem) return;
            if (mc.hitResult instanceof EntityHitResult hit) {
                mc.gameMode.attack(mc.player, hit.getEntity());
            } else {
                mc.player.resetAttackStrengthTicker();   // a miss
            }
        }

        Tracker(AbstractClientPlayer player) {
            long bits = player.getUUID().getLeastSignificantBits();
            this.seed = ((bits & 0xFFFFL) / 65535.0F) * 10.0F;
            this.lastSeenTick = tickCounter;
        }

        void tick(AbstractClientPlayer p, int now) {
            this.lastSeenTick = now;

            double dx = p.getX() - p.xo;
            double dy = p.getY() - p.yo;
            double dz = p.getZ() - p.zo;
            float horizDist = Math.min((float) Math.sqrt(dx * dx + dz * dz), 1.0F);
            boolean passenger = p.isPassenger();
            boolean climbing = !passenger && p.onClimbable();
            boolean airborne = !passenger && !climbing && !p.onGround() && !p.isInWater() && !p.isInLava();

            // Ground locomotion speed & walk/run blend
            float speedTarget = (passenger || climbing) ? 0.0F : Mth.clamp(horizDist / WALK_SPEED_FULL, 0.0F, 1.0F);
            if (speedTarget < 0.05F) speedTarget = 0.0F;
            groundSpeedO = groundSpeed;
            groundSpeed = Mth.approach(groundSpeed, speedTarget, speedTarget > groundSpeed ? 0.18F : 0.14F);

            float runTarget = 0.0F;
            if (!passenger && !climbing) {
                if (p.isSprinting() || horizDist >= RUN_SPEED_FULL) {
                    runTarget = 1.0F;
                } else if (horizDist > RUN_SPEED_START) {
                    runTarget = Mth.clamp((horizDist - RUN_SPEED_START) / (RUN_SPEED_FULL - RUN_SPEED_START), 0.0F, 1.0F);
                }
            }
            runBlendO = runBlend;
            runBlend = Mth.approach(runBlend, runTarget, 0.11F);

            gaitPhaseO = gaitPhase;
            if (!passenger && !climbing && horizDist > 0.002F) {
                gaitPhase += horizDist * Mth.lerp(runBlend, WALK_RAD_PER_BLOCK, RUN_RAD_PER_BLOCK);
                if (gaitPhase > TWO_PI_X64) {
                    gaitPhase -= TWO_PI_X64;
                    gaitPhaseO -= TWO_PI_X64;
                }
            }

            // Jump / airborne blend
            boolean trueJump = airborne && (Math.abs(p.getDeltaMovement().y) > 0.085 || Math.abs(dy) > 0.085 || p.fallDistance > 0.35F);
            jumpBlendO = jumpBlend;
            jumpBlend = Mth.approach(jumpBlend, trueJump ? 1.0F : 0.0F, trueJump ? 0.22F : 0.18F);

            // Ladder climbing blend & directional phase
            climbBlendO = climbBlend;
            climbBlend = Mth.approach(climbBlend, climbing ? 1.0F : 0.0F, climbing ? 0.20F : 0.18F);
            climbPhaseO = climbPhase;
            climbDirO = climbDir;
            if (climbing) {
                float dirTarget = Math.abs(dy) < 0.004 ? 0.0F : (dy > 0.0 ? 1.0F : -1.0F);
                climbDir = Mth.approach(climbDir, dirTarget, 0.20F);
                climbPhase += (float) (dy * CLIMB_RAD_PER_BLOCK);
                if (climbPhase > TWO_PI_X64) {
                    climbPhase -= TWO_PI_X64;
                    climbPhaseO -= TWO_PI_X64;
                } else if (climbPhase < -TWO_PI_X64) {
                    climbPhase += TWO_PI_X64;
                    climbPhaseO += TWO_PI_X64;
                }
            } else {
                climbDir = Mth.approach(climbDir, 0.0F, 0.18F);
            }

            // Riding blend & mount speed
            rideBlendO = rideBlend;
            rideBlend = Mth.approach(rideBlend, passenger ? 1.0F : 0.0F, passenger ? 0.20F : 0.18F);
            float mountTarget = 0.0F;
            if (passenger && p.getVehicle() != null) {
                Entity v = p.getVehicle();
                double vdx = v.getX() - v.xo;
                double vdz = v.getZ() - v.zo;
                float vDist = (float) Math.sqrt(vdx * vdx + vdz * vdz);
                mountTarget = Mth.clamp(vDist / 0.42F, 0.0F, 1.0F);
            }
            mountSpeedO = mountSpeed;
            mountSpeed = Mth.approach(mountSpeed, mountTarget, 0.10F);

            // Bow draw & release recoil
            NpcWeaponStyle mainStyle = NpcWeaponStyle.classify(p.getMainHandItem());
            boolean usingBow = p.isUsingItem() && (
                    (p.getUsedItemHand() == InteractionHand.MAIN_HAND && mainStyle == NpcWeaponStyle.BOW)
                    || (p.getUsedItemHand() == InteractionHand.OFF_HAND && NpcWeaponStyle.classify(p.getOffhandItem()) == NpcWeaponStyle.BOW)
            );
            bowDrawO = bowDraw;
            bowRecoilO = bowRecoil;
            if (usingBow) {
                float target = Mth.clamp(p.getTicksUsingItem() / 16.0F, 0.0F, 1.0F);
                bowDraw = Mth.approach(bowDraw, target, 0.18F);
                bowRecoil = Mth.approach(bowRecoil, 0.0F, 0.24F);
            } else {
                if (wasUsingBow && bowDraw > 0.35F) {
                    bowRecoil = 1.0F;
                }
                bowDraw = Mth.approach(bowDraw, 0.0F, 0.20F);
                bowRecoil = Mth.approach(bowRecoil, 0.0F, 0.12F);
            }
            wasUsingBow = usingBow;

            // Axe wood-chopping loop (local player actively breaking a wood / axe-mineable block)
            Minecraft mc = Minecraft.getInstance();
            boolean choppingWood = false;
            if (p == mc.player && mainStyle == NpcWeaponStyle.AXE && mc.gameMode != null && mc.gameMode.isDestroying()) {
                if (mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK && mc.level != null) {
                    var blockState = mc.level.getBlockState(bhr.getBlockPos());
                    choppingWood = blockState.is(BlockTags.LOGS) || blockState.is(BlockTags.MINEABLE_WITH_AXE);
                }
            }
            chopBlendO = chopBlend;
            chopBlend = Mth.approach(chopBlend, choppingWood ? 1.0F : 0.0F, choppingWood ? 0.22F : 0.16F);
            chopPhaseO = chopPhase;
            if (choppingWood || chopBlend > 0.02F) {
                chopPhase += 0.42F;
            } else {
                chopPhase = 0.0F;
                chopPhaseO = 0.0F;
            }

            // Detect fresh main-hand swings (works for both local player & multiplayer!)
            boolean isSwingingMain = p.swinging && p.swingingArm == InteractionHand.MAIN_HAND;
            if (!choppingWood && isSwingingMain && (!prevSwinging || p.swingTime < prevSwingTime)) {
                if (attackTicks < 0 || attackTicks >= 4) {
                    startAttack(mainStyle);
                }
            }
            prevSwinging = isSwingingMain;
            prevSwingTime = p.swingTime;

            // Advance active attack clock
            attackTicksO = attackTicks;
            if (attackTicks >= 0) {
                attackTicks++;
                if (pendingHitTick >= 0 && attackTicks >= pendingHitTick) landHit(p);
                if (attackTicks > attackDuration) {
                    attackTicks = -1;
                    attackTicksO = -1;
                }
            }
        }

        float getAttackProgress(float pt) {
            if (attackTicks < 0 || attackTicksO < 0) return -1.0F;
            return Mth.clamp(Mth.lerp(pt, attackTicksO, attackTicks) / (float) Math.max(1, attackDuration), 0.0F, 1.0F);
        }
    }
}
