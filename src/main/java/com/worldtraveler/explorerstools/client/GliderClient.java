package com.worldtraveler.explorerstools.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.compat.LoadedMods;
import com.worldtraveler.explorerstools.compat.grapple.ClientGrapple;
import com.worldtraveler.explorerstools.compat.sable.ShipAir;
import com.worldtraveler.explorerstools.compat.zipline.Ziplines;
import com.worldtraveler.explorerstools.config.ClientConfig;
import com.worldtraveler.explorerstools.glider.GliderPayload;
import com.worldtraveler.explorerstools.glider.Gliders;
import com.worldtraveler.explorerstools.glider.Updrafts;
import com.worldtraveler.explorerstools.registry.ModAttachments;
import com.worldtraveler.explorerstools.util.Feedback;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** The player's own gliding: the jump key, how the glider moves them, the camera, the wind, and the wing seen from below it. */
@EventBusSubscriber(modid = ExplorersTools.MOD_ID, value = Dist.CLIENT)
public final class GliderClient {

    /** Switches {@link ClientConfig#GLIDER_THIRD_PERSON}. */
    static final KeyMapping CAMERA_KEY = new KeyMapping(ModLang.KEY_GLIDER_CAMERA, KeyConflictContext.IN_GAME, KeyModifier.ALT,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, ModLang.KEY_CATEGORY);

    private static boolean jumpWasDown;
    /** On a zipline or a hook last tick, so the jump that lets go of it doesn't open the glider too. */
    private static boolean wasCarried;
    private static boolean wasGliding;
    /** Whether this put the camera behind the player, and so should put it back. */
    private static boolean movedCamera;

    private GliderClient() {
    }

    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }
        boolean pressed = event.getInput().jumping && !jumpWasDown;
        jumpWasDown = event.getInput().jumping;
        boolean gliding = Gliders.isGliding(player);
        if (gliding) {
            event.getInput().shiftKeyDown = false;
        }
        if (!pressed || wasCarried || isCarried(player)) {
            return;
        }
        if (gliding) {
            PacketDistributor.sendToServer(new GliderPayload(false));
        } else if (!player.getItemBySlot(EquipmentSlot.CHEST).canElytraFly(player) && Gliders.canOpen(player)) {
            PacketDistributor.sendToServer(new GliderPayload(true));
        }
    }

    private static boolean isCarried(LocalPlayer player) {
        return LoadedMods.ZIPLINE && Ziplines.isRiding(player) || LoadedMods.GRAPPLE && ClientGrapple.isSwinging(player);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }
        boolean carried = isCarried(player);
        wasCarried = carried;
        if (!Gliders.isGliding(player)) {
            return;
        }
        if (carried) {
            PacketDistributor.sendToServer(new GliderPayload(false));
            return;
        }
        if (Gliders.mustFold(player)) {
            // The server is about to notice too.
            return;
        }
        player.resetFallDistance();
        if (LoadedMods.GRAPPLE) {
            ClientGrapple.endFlight(player);
        }
        if (LoadedMods.SABLE) {
            ShipAir.catchFall(player);
        }
        Vec3 motion = player.getDeltaMovement();
        if (Updrafts.lifts(player)) {
            player.setDeltaMovement(0, Gliders.RISE_SPEED, 0);
        } else if (motion.y < -Gliders.SINK_SPEED) {
            player.setDeltaMovement(motion.x, -Gliders.SINK_SPEED, motion.z);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        while (CAMERA_KEY.consumeClick()) {
            if (player != null) {
                switchCamera(minecraft, player);
            }
        }
        boolean gliding = player != null && Gliders.isGliding(player);
        if (gliding == wasGliding) {
            return;
        }
        wasGliding = gliding;
        if (gliding) {
            minecraft.getSoundManager().play(new Wind(player));
            if (ClientConfig.GLIDER_THIRD_PERSON.get()) {
                moveCamera(minecraft);
            }
        } else {
            restoreCamera(minecraft);
        }
    }

    /** Saved to the config file. In mid-flight, the camera moves at once. */
    private static void switchCamera(Minecraft minecraft, LocalPlayer player) {
        boolean thirdPerson = !ClientConfig.GLIDER_THIRD_PERSON.get();
        ClientConfig.GLIDER_THIRD_PERSON.set(thirdPerson);
        ClientConfig.GLIDER_THIRD_PERSON.save();
        Feedback.actionBar(player, thirdPerson ? ModLang.GLIDER_CAMERA_ON : ModLang.GLIDER_CAMERA_OFF);
        if (!thirdPerson) {
            restoreCamera(minecraft);
        } else if (wasGliding) {
            moveCamera(minecraft);
        }
    }

    private static void moveCamera(Minecraft minecraft) {
        if (minecraft.options.getCameraType() == CameraType.FIRST_PERSON) {
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            movedCamera = true;
        }
    }

    private static void restoreCamera(Minecraft minecraft) {
        // Unless the player has changed it since.
        if (movedCamera && minecraft.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        }
        movedCamera = false;
    }

    /** Both hands on the bar, in place of what they held, so that it shows without looking up. */
    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        player.getExistingData(ModAttachments.GLIDE).ifPresent(glide -> {
            event.setCanceled(true);
            // Asked once for each hand, and this draws both.
            if (event.getHand() == InteractionHand.MAIN_HAND) {
                GliderRenderer.renderHands(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), glide, player, event.getPartialTick());
            }
        });
    }

    /** In first person the player isn't drawn, so nor is what they wear: the wing overhead is drawn here instead. */
    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || player == null || event.getCamera().isDetached()
                || event.getCamera().getEntity() != player) {
            return;
        }
        player.getExistingData(ModAttachments.GLIDE).ifPresent(glide -> {
            float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            Vec3 at = player.getPosition(partialTick).subtract(event.getCamera().getPosition());
            PoseStack pose = event.getPoseStack();
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot)));
            // Into the space player models are drawn in, as LivingEntityRenderer does.
            pose.scale(-1, -1, 1);
            pose.scale(0.9375F, 0.9375F, 0.9375F);
            pose.translate(0, -1.501F, 0);
            MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
            int light = LevelRenderer.getLightColor(player.level(), BlockPos.containing(player.getEyePosition(partialTick)));
            // Without the bar, which is drawn with the hands.
            GliderRenderer.render(pose, buffers, light, glide, player, partialTick, false);
            buffers.endBatch();
            pose.popPose();
        });
    }

    /** Wind in the canvas for as long as the glider is open: louder the faster it goes. */
    private static final class Wind extends AbstractTickableSoundInstance {

        private final LocalPlayer player;

        private Wind(LocalPlayer player) {
            super(SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.player = player;
            looping = true;
            delay = 0;
            volume = 0.05F;
        }

        @Override
        public void tick() {
            if (player.isRemoved() || !Gliders.isGliding(player)) {
                stop();
                return;
            }
            x = player.getX();
            y = player.getY();
            z = player.getZ();
            float target = 0.12F + 0.5F * (float) Math.min(0.5, player.getDeltaMovement().length());
            volume = Mth.lerp(0.1F, volume, target);
        }
    }
}
