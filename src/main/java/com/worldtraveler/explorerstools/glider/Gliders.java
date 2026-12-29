package com.worldtraveler.explorerstools.glider;

import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.ModTags;
import com.worldtraveler.explorerstools.advancement.Milestone;
import com.worldtraveler.explorerstools.advancement.MilestoneTrigger;
import com.worldtraveler.explorerstools.compat.LoadedMods;
import com.worldtraveler.explorerstools.compat.grapple.GrappleHooks;
import com.worldtraveler.explorerstools.compat.sable.ShipAir;
import com.worldtraveler.explorerstools.compat.slots.AccessoriesSlot;
import com.worldtraveler.explorerstools.compat.slots.CuriosSlot;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import com.worldtraveler.explorerstools.mixin.FloatingTicksAccessor;
import com.worldtraveler.explorerstools.registry.ModAttachments;
import com.worldtraveler.explorerstools.util.Feedback;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Gliding. The player's own game moves them, as it does for any walking or falling, and asks the server to open or fold
 * the glider. The server decides whether it is open ({@link ModAttachments#GLIDE}), wears it down, and sends the lightning.
 */
public final class Gliders {

    /** Blocks sunk per tick: one per second. */
    public static final double SINK_SPEED = 0.05;
    /** Blocks risen per tick in smoke. */
    public static final double RISE_SPEED = 0.5;
    /** Radians: how far each arm leans in, on its way up to the bar. */
    public static final float ARM_LEAN = 0.12F;
    /** How much air there must be below to open the glider, just more than a jump gives. */
    private static final double ROOM_BELOW = 1.5;
    /** Falling this far is reason enough to open it, however near the ground. */
    private static final float FALLING = 2;

    /** Ticks of gliding in the rain until thunder is heard, and until lightning can strike. */
    private static final int THUNDER_AFTER = 100;
    private static final int STRIKE_AFTER = 200;
    private static final int STRIKE_ODDS = 24;

    /** The server's running count of a player's flying. Kept between flights, so folding the glider often saves no wear. */
    public static final class Log {
        double wear;
        int inRain;
        boolean raining;
        boolean lifted;
    }

    private Gliders() {
    }

    public static boolean isGliding(Entity entity) {
        return entity.hasData(ModAttachments.GLIDE);
    }

    /** The glider a player is wearing. A usable one comes before a worn-out one, then the chest before the glider's own slot. */
    public static ItemStack worn(LivingEntity entity) {
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        if (GliderItem.isUsable(chest)) {
            return chest;
        }
        ItemStack slot = LoadedMods.ACCESSORIES ? AccessoriesSlot.find(entity) : LoadedMods.CURIOS ? CuriosSlot.find(entity) : ItemStack.EMPTY;
        return chest.getItem() instanceof GliderItem && !GliderItem.isUsable(slot) ? chest : slot;
    }

    /** Whether something rules gliding out right now, so an open glider folds. */
    public static boolean mustFold(Player player) {
        return !player.isAlive() || player.isSpectator() || player.onGround() || player.isInWater() || player.isInLava()
                || player.isPassenger() || player.isFallFlying() || player.isSleeping() || player.getAbilities().flying
                || player.onClimbable()
                || LoadedMods.GRAPPLE && !player.level().isClientSide && GrappleHooks.isOut(player);
    }

    /** Whether the player has a glider to open and is high enough for it. */
    public static boolean canOpen(Player player) {
        return Feature.GLIDER.isEnabled() && GliderItem.isUsable(worn(player)) && !mustFold(player)
                && (player.fallDistance > FALLING || hasRoomBelow(player) || Updrafts.lifts(player));
    }

    private static boolean hasRoomBelow(Player player) {
        AABB box = player.getBoundingBox();
        AABB below = new AABB(box.minX, box.minY - ROOM_BELOW, box.minZ, box.maxX, box.minY, box.maxZ);
        return player.level().noBlockCollision(player, below) && (!LoadedMods.SABLE || ShipAir.isClear(player.level(), below));
    }

    /** The player's game asks to open or fold the glider. It has checked the height; the server is a step behind on that. */
    public static void onRequest(ServerPlayer player, boolean open) {
        if (!open) {
            fold(player);
        } else if (Feature.GLIDER.isEnabled() && !isGliding(player) && !mustFold(player)) {
            ItemStack glider = worn(player);
            if (GliderItem.isUsable(glider)) {
                player.setData(ModAttachments.GLIDE, new Glide(glider.copy(), player.level().getGameTime()));
                player.resetFallDistance();
                playSound(player, SoundEvents.ARMOR_EQUIP_ELYTRA.value(), 1.0F, 0.8F);
            } else if (glider.getItem() instanceof GliderItem) {
                Feedback.actionBar(player, ModLang.GLIDER_WORN_OUT);
            }
        }
    }

    public static void fold(Player player) {
        if (isGliding(player)) {
            player.removeData(ModAttachments.GLIDE);
            player.getData(ModAttachments.GLIDER_LOG).inRain = 0;
            player.getData(ModAttachments.GLIDER_LOG).lifted = false;
            playSound(player, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.6F, 0.8F);
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !isGliding(player)) {
            return;
        }
        ItemStack glider = worn(player);
        if (mustFold(player) || !GliderItem.isUsable(glider) || !Feature.GLIDER.isEnabled()) {
            fold(player);
            return;
        }
        player.resetFallDistance();
        // Counted from zero after folding too, so a long flight doesn't end in a kick for flying.
        ((FloatingTicksAccessor) player.connection).explorerstools$setFloatingTicks(0);
        ServerLevel level = player.serverLevel();
        Log log = player.getData(ModAttachments.GLIDER_LOG);
        if (player.tickCount % 5 == 0) {
            log.raining = isRainedOn(level, player);
            if (!log.lifted && Updrafts.lifts(player)) {
                log.lifted = true;
                MilestoneTrigger.award(player, Milestone.UPDRAFT);
            }
        }
        boolean burning = level.dimensionType().ultraWarm() && !GliderUpgrade.FIREPROOF.isOn(glider);
        if (burning) {
            smoulder(level, player);
        }
        wear(level, player, glider, log, burning);
        storm(level, player, glider, log);
    }

    private static void wear(ServerLevel level, ServerPlayer player, ItemStack glider, Log log, boolean burning) {
        double wear = burning ? ServerConfig.GLIDER_HEAT_WEAR.get() : 1;
        if (log.raining && !GliderUpgrade.WAXED.isOn(glider)) {
            wear *= ServerConfig.GLIDER_RAIN_WEAR.get();
        }
        log.wear += wear;
        int ticksPerDurability = ServerConfig.GLIDER_TICKS_PER_DURABILITY.get();
        while (log.wear >= ticksPerDurability && GliderItem.isUsable(glider)) {
            log.wear -= ticksPerDurability;
            glider.hurtAndBreak(1, level, player, item -> { });
        }
        if (!GliderItem.isUsable(glider)) {
            wearOut(player);
        }
    }

    private static void wearOut(ServerPlayer player) {
        fold(player);
        playSound(player, SoundEvents.ITEM_BREAK, 0.8F, 0.8F);
        Feedback.actionBar(player, ModLang.GLIDER_WORN_OUT);
    }

    private static void smoulder(ServerLevel level, ServerPlayer player) {
        if (player.getRandom().nextInt(8) == 0) {
            particles(level, player, ParticleTypes.LARGE_SMOKE, 2);
            particles(level, player, ParticleTypes.FLAME, 2);
        }
        if (player.getRandom().nextInt(24) == 0) {
            playSound(player, SoundEvents.BLAZE_BURN, 0.8F, 0.6F);
        }
    }

    /** Sparks, then thunder close by, then the bolt: a warning to land, for a glider without copper. */
    private static void storm(ServerLevel level, ServerPlayer player, ItemStack glider, Log log) {
        if (!log.raining || GliderUpgrade.COPPER_LINED.isOn(glider) || !ServerConfig.GLIDER_LIGHTNING.get()) {
            log.inRain = 0;
            return;
        }
        log.inRain++;
        if (player.getRandom().nextInt(log.inRain > THUNDER_AFTER ? 4 : 16) == 0) {
            particles(level, player, ParticleTypes.ELECTRIC_SPARK, 3);
        }
        if (log.inRain == THUNDER_AFTER) {
            playSound(player, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.5F, 0.7F);
            Feedback.actionBar(player, ModLang.GLIDER_STORM);
        }
        if (log.inRain > STRIKE_AFTER && player.getRandom().nextInt(STRIKE_ODDS) == 0) {
            log.inRain = 0;
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
            if (bolt != null) {
                bolt.moveTo(player.position());
                level.addFreshEntity(bolt);
            }
        }
    }

    private static boolean isRainedOn(Level level, Player player) {
        return level.isRainingAt(player.blockPosition()) && !(LoadedMods.SABLE && ShipAir.isOverhead(level, player.blockPosition()));
    }

    /**
     * Any bolt, not just the glider's own. Copper carries it off; without, the glider is ruined and folds in mid-air.
     * An unbreakable one, or one worn in creative, only folds.
     */
    public static void onStruck(EntityStruckByLightningEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isGliding(player)) {
            ItemStack glider = worn(player);
            if (GliderUpgrade.COPPER_LINED.isOn(glider)) {
                event.setCanceled(true);
            } else if (glider.isDamageableItem() && !player.hasInfiniteMaterials()) {
                glider.setDamageValue(glider.getMaxDamage() - 1);
                wearOut(player);
            } else {
                fold(player);
            }
        }
    }

    // Both hands are on the bar.

    public static void onAttack(AttackEntityEvent event) {
        if (isGliding(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (isGliding(event.getEntity()) && !event.getItemStack().is(ModTags.USABLE_WHILE_GLIDING)) {
            event.setCanceled(true);
        }
    }

    private static void particles(ServerLevel level, Player player, ParticleOptions particle, int count) {
        Vec3 at = player.position();
        level.sendParticles(particle, at.x, at.y + 2.6, at.z, count, 0.8, 0.1, 0.8, 0.01);
    }

    private static void playSound(Player player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }
}
