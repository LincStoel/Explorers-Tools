package com.worldtraveler.explorerstools.trail;

import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.advancement.Milestone;
import com.worldtraveler.explorerstools.advancement.MilestoneTrigger;
import com.worldtraveler.explorerstools.cairn.CairnBlock;
import com.worldtraveler.explorerstools.cairn.CairnPermission;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import com.worldtraveler.explorerstools.util.Feedback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * A named compass marks a trail of cairns: used on a cairn it adds it to the trail of that name, and held it shows the
 * trail. A plain compass used on a cairn takes the name of the trail it is on. The name alone is the trail, so a lost compass can be replaced and a friend can follow with their own.
 */
public final class TrailCompass {

    private static final int SYNC_INTERVAL = 10;
    /** How far around the player links are sent. The client draws a little less. */
    private static final int SYNC_RANGE = 192;
    private static final int MAX_LINKS_SENT = 512;

    private record Selection(String trail, ResourceKey<Level> dimension, BlockPos cairn) {
    }

    private record Sent(String trail, ResourceKey<Level> dimension, int revision, ChunkPos around) {
    }

    private static final Map<UUID, Selection> SELECTED = new HashMap<>();
    private static final Map<UUID, Sent> SENT = new HashMap<>();

    private TrailCompass() {
    }

    /** The trail this stack marks, or "" if it isn't a named compass, or already points at something. */
    public static String trailOf(ItemStack stack) {
        Component name = stack.get(DataComponents.CUSTOM_NAME);
        // Finders name the compasses they attune, so those would otherwise all share one trail.
        if (!stack.is(Items.COMPASS) || name == null || stack.has(DataComponents.LODESTONE_TRACKER)) {
            return "";
        }
        return name.getString().strip().toLowerCase(Locale.ROOT);
    }

    /** The trail the player is following: the main hand's, else the off hand's, else "". */
    public static String heldTrail(Player player) {
        String main = trailOf(player.getMainHandItem());
        return main.isEmpty() ? trailOf(player.getOffhandItem()) : main;
    }

    // --- Using it on a cairn

    /** An event rather than the block's own use, which vanilla skips for a crouching player with something in hand. */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        // The event comes before vanilla's own spectator check.
        if (!stack.is(Items.COMPASS) || !Feature.CAIRNS.isEnabled() || event.getEntity().isSpectator()
                || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof CairnBlock)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (event.getEntity() instanceof ServerPlayer player && event.getLevel() instanceof ServerLevel level) {
            use(player, level, CairnBlock.bottom(level, event.getPos()), stack);
        }
    }

    private static void use(ServerPlayer player, ServerLevel level, BlockPos cairn, ItemStack compass) {
        String name = trailOf(compass);
        if (name.isEmpty()) {
            if (compass.has(DataComponents.LODESTONE_TRACKER)) {
                Feedback.actionBar(player, ModLang.TRAIL_COMPASS_TAKEN);
            } else {
                follow(player, level, cairn, compass);
            }
            return;
        }
        if (!CairnPermission.mayChange(player)) {
            Feedback.actionBar(player, ModLang.TRAIL_NOT_ALLOWED);
            return;
        }
        Component title = compass.getHoverName();
        CairnTrails trails = CairnTrails.of(level);
        if (player.isSecondaryUseActive()) {
            SELECTED.remove(player.getUUID());
            boolean left = trails.leave(name, cairn);
            Feedback.actionBar(player, left ? ModLang.TRAIL_LEFT : ModLang.TRAIL_NOT_ON, title);
            if (left) {
                sound(level, cairn, 0.7F);
            }
            return;
        }
        TrailGraph trail = trails.get(name);
        int minStones = ServerConfig.CAIRN_MIN_STONES.get();
        // Only to join: one that has lost stones since is still on the trail.
        if ((trail == null || !trail.contains(cairn)) && CairnBlock.height(level, cairn) < minStones) {
            Feedback.actionBar(player, ModLang.TRAIL_TOO_SHORT, minStones);
            return;
        }

        int range = ServerConfig.CAIRN_MAX_SPACING.get();
        Selection selection = SELECTED.get(player.getUUID());
        BlockPos selected = selection != null && selection.trail.equals(name) && selection.dimension == level.dimension()
                && trail != null && trail.contains(selection.cairn) ? selection.cairn : null;

        if (selected != null) {
            if (selected.equals(cairn)) {
                SELECTED.remove(player.getUUID());
                Feedback.actionBar(player, ModLang.TRAIL_DESELECTED);
                return;
            }
            SELECTED.remove(player.getUUID());
            boolean reachable = TrailGraph.inRange(selected, cairn, range) || trail.linked(selected, cairn);
            if (!reachable && trail.contains(cairn)) {
                Feedback.actionBar(player, ModLang.TRAIL_TOO_FAR, range);
                return;
            }
            if (!reachable) {
                // Selected and walked away from: a new cairn joins the trail as if nothing had been.
                join(player, level, trails, name, title, cairn, range);
                return;
            }
            trail.joinAlone(cairn);
            boolean linked = trail.toggle(selected, cairn);
            trails.changed();
            Feedback.actionBar(player, linked ? ModLang.TRAIL_LINKED : ModLang.TRAIL_UNLINKED);
            mark(level, cairn, linked ? 1.2F : 0.7F);
            if (linked) {
                MilestoneTrigger.award(player, Milestone.TRAIL_LINKED);
            }
            return;
        }
        if (trail != null && trail.contains(cairn)) {
            SELECTED.put(player.getUUID(), new Selection(name, level.dimension(), cairn));
            Feedback.actionBar(player, ModLang.TRAIL_SELECTED);
            mark(level, cairn, 1.5F);
            return;
        }
        join(player, level, trails, name, title, cairn, range);
    }

    /** Adds a cairn to the trail, linked to the nearest on it. */
    private static void join(ServerPlayer player, ServerLevel level, CairnTrails trails, String name, Component title, BlockPos cairn, int range) {
        TrailGraph trail = trails.getOrCreate(name, title.getString().strip());
        boolean first = trail.isEmpty();
        int links = trail.join(cairn, range);
        trails.changed();
        mark(level, cairn, 1.0F);
        if (links > 0) {
            Feedback.actionBar(player, ModLang.TRAIL_JOINED, title);
            MilestoneTrigger.award(player, Milestone.TRAIL_LINKED);
        } else if (first) {
            Feedback.actionBar(player, ModLang.TRAIL_STARTED, title);
        } else {
            Feedback.actionBar(player, ModLang.TRAIL_JOINED_ALONE, title, range);
        }
    }

    /** Gives a plain compass the name of the trail this cairn is on. Just one of a stack, which stays in the hand. */
    private static void follow(ServerPlayer player, ServerLevel level, BlockPos cairn, ItemStack compass) {
        String title = CairnTrails.of(level).titleAt(cairn).orElse(null);
        if (title == null) {
            Feedback.actionBar(player, ModLang.TRAIL_NEED_NAME);
            return;
        }
        ItemStack rest = compass.copyWithCount(compass.getCount() - 1);
        compass.setCount(1);
        compass.set(DataComponents.CUSTOM_NAME, Component.literal(title));
        if (!rest.isEmpty()) {
            player.getInventory().placeItemBackInInventory(rest);
        }
        Feedback.actionBar(player, ModLang.TRAIL_FOLLOWING, compass.getHoverName());
        mark(level, cairn, 1.2F);
    }

    private static void mark(ServerLevel level, BlockPos cairn, float pitch) {
        BlockPos top = CairnBlock.top(level, cairn);
        level.sendParticles(ParticleTypes.WHITE_SMOKE, top.getX() + 0.5, top.getY() + 1, top.getZ() + 0.5, 12, 0.2, 0.2, 0.2, 0.01);
        sound(level, cairn, pitch);
    }

    private static void sound(ServerLevel level, BlockPos cairn, float pitch) {
        level.playSound(null, cairn, SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 1.0F, pitch);
    }

    // --- Showing the trail

    /** Sends a player holding a trail compass the links around them, when those may have changed. */
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % SYNC_INTERVAL != 0 || !Feature.CAIRNS.isEnabled()) {
            return;
        }
        String name = heldTrail(player);
        if (name.isEmpty()) {
            return;
        }
        CairnTrails trails = CairnTrails.of(player.serverLevel());
        Sent now = new Sent(name, player.level().dimension(), trails.revision(), player.chunkPosition());
        if (now.equals(SENT.put(player.getUUID(), now))) {
            return;
        }
        TrailGraph trail = trails.get(name);
        BlockPos at = player.blockPosition();
        List<TrailGraph.Link> near = trail == null ? List.of() : trail.links().stream()
                .filter(link -> isNear(at, link)).limit(MAX_LINKS_SENT).toList();
        PacketDistributor.sendToPlayer(player, new TrailPayload(name, player.level().dimension(), near));
    }

    /** By the nearest point of the link, not its ends: where cairns were taken away, it can be longer than the range. */
    private static boolean isNear(BlockPos at, TrailGraph.Link link) {
        double x = at.getX() - link.from().getX();
        double z = at.getZ() - link.from().getZ();
        double dx = link.to().getX() - link.from().getX();
        double dz = link.to().getZ() - link.from().getZ();
        double along = Math.clamp((x * dx + z * dz) / Math.max(1, dx * dx + dz * dz), 0.0, 1.0);
        return Math.max(Math.abs(x - along * dx), Math.abs(z - along * dz)) <= SYNC_RANGE;
    }

    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        SELECTED.remove(event.getEntity().getUUID());
        SENT.remove(event.getEntity().getUUID());
    }
}
