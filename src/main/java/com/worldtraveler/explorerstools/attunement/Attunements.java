package com.worldtraveler.explorerstools.attunement;

import com.mojang.datafixers.util.Pair;
import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.compat.SuppressedStructures;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import com.worldtraveler.explorerstools.registry.ModDataComponents;
import com.worldtraveler.explorerstools.registry.ModItems;
import com.worldtraveler.explorerstools.util.Feedback;
import com.worldtraveler.explorerstools.util.ItemGiving;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Using an attunement item: with a compass in the off hand, one compass is pointed, lodestone-style,
 * at the nearest matching structure in the current dimension, and named.
 */
public final class Attunements {

    private Attunements() {
    }

    /** The attunement for this item, if a datapack defines one (the first by id, if several do). */
    public static Optional<Holder.Reference<Attunement>> forItem(RegistryAccess access, ItemStack stack) {
        Optional<Registry<Attunement>> registry = access.registry(Attunement.REGISTRY);
        if (registry.isEmpty() || stack.isEmpty()) {
            return Optional.empty();
        }
        return registry.get().holders()
                .filter(holder -> stack.is(holder.value().item()))
                .min((a, b) -> a.key().location().compareTo(b.key().location()))
                .map(holder -> holder);
    }

    /**
     * Runs on both sides so the item's own use (an ender eye's throw, say) never happens on top.
     * Main hand only; the compass goes in the off hand.
     */
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Player player = event.getEntity();
        Optional<Holder.Reference<Attunement>> attunement = forItem(event.getLevel().registryAccess(), event.getItemStack());
        if (attunement.isEmpty()) {
            return;
        }
        if (!Feature.COMPASS_ATTUNEMENT.isEnabled()) {
            // Datapack items fall back to their normal use; the mod's own finder just says it's off.
            if (event.getItemStack().is(ModItems.FORTRESS_FINDER.get())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.FAIL);
                if (player instanceof ServerPlayer) {
                    Feedback.disabled(player);
                }
            }
            return;
        }
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.isEmpty() && !offhand.is(Items.COMPASS) && !event.getItemStack().is(ModItems.FORTRESS_FINDER.get())) {
            return; // or an ordinary item in the main hand would stop a shield or food in the other
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
        if (player instanceof ServerPlayer serverPlayer && event.getLevel() instanceof ServerLevel level) {
            attune(serverPlayer, level, attunement.get());
        }
    }

    private static void attune(ServerPlayer player, ServerLevel level, Holder.Reference<Attunement> holder) {
        Attunement attunement = holder.value();
        if (!attunement.worksIn(level.dimension())) {
            Feedback.actionBar(player, ModLang.CANNOT_USE_HERE);
            return;
        }
        ItemStack compass = player.getOffhandItem();
        if (!compass.is(Items.COMPASS)) {
            Feedback.actionBar(player, ModLang.FINDER_NEED_COMPASS);
            return;
        }
        BlockPos target = findNearest(level, attunement, player.blockPosition());
        if (target == null) {
            player.displayClientMessage(attunement.notFoundMessage().orElseGet(
                    () -> Component.translatable(ModLang.ATTUNE_NONE_FOUND).withStyle(ChatFormatting.GRAY)), true);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_BASS, SoundSource.PLAYERS, 1.0F, 1.0F);
            return;
        }

        // Copy one compass, as a lodestone does, so enchantments and other components carry over.
        ItemStack attuned = compass.copyWithCount(1);
        // tracked = false: no lodestone block is needed, so it points there forever.
        attuned.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(GlobalPos.of(level.dimension(), target)), false));
        boolean rename = !attuned.has(DataComponents.CUSTOM_NAME) || hasFinderName(level.registryAccess(), compass);
        attuned.set(ModDataComponents.ATTUNED.get(), holder.key().location());
        if (rename) {
            attuned.set(DataComponents.CUSTOM_NAME, compassName(attunement));
        }
        ItemGiving.convertOne(player, InteractionHand.OFF_HAND, attuned);
        if (attunement.consume()) {
            useUp(player);
        }
        player.displayClientMessage(attunement.foundMessage().orElseGet(
                () -> Component.translatable(ModLang.ATTUNE_FOUND).withStyle(ChatFormatting.GOLD)), true);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /** Whether the compass is still called what the attunement it last had named it, rather than something a player chose. */
    private static boolean hasFinderName(RegistryAccess access, ItemStack compass) {
        ResourceLocation last = compass.get(ModDataComponents.ATTUNED.get());
        return last != null && access.registry(Attunement.REGISTRY).map(registry -> registry.get(last))
                .map(attunement -> compassName(attunement).equals(compass.get(DataComponents.CUSTOM_NAME))).orElse(false);
    }

    /** Uses up one attunement item, handing back what it leaves behind (the bottle, for dragon's breath). */
    private static void useUp(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        ItemStack left = held.getCraftingRemainingItem();
        if (left.isEmpty() || player.hasInfiniteMaterials()) {
            held.consume(1, player);
        } else {
            ItemGiving.convertOne(player, InteractionHand.MAIN_HAND, left);
        }
    }

    /** The name an attuned compass takes: the attunement's name in its colour, never italic. */
    public static Component compassName(Attunement attunement) {
        MutableComponent name = attunement.name().copy();
        return name.withStyle(style -> {
            var styled = style.withItalic(false);
            return attunement.nameColor().map(styled::withColor).orElse(styled);
        });
    }

    /** The nearest target structure to {@code from} in this level, or null. */
    @Nullable
    public static BlockPos findNearest(ServerLevel level, Attunement attunement, BlockPos from) {
        if (!level.getServer().getWorldData().worldGenOptions().generateStructures()) {
            return null;
        }
        HolderSet<Structure> targets = targets(level.registryAccess(), attunement);
        if (targets.size() == 0) {
            return null;
        }
        // Normally false: include structures already located, so this really is the nearest. When true, those are passed
        // over, and the one found is marked as located, as by an explorer map.
        Supplier<Pair<BlockPos, Holder<Structure>>> search = () -> level.getChunkSource().getGenerator()
                .findNearestMapStructure(level, targets, from, ServerConfig.ATTUNEMENT_SEARCH_RADIUS.get(), attunement.skipLocated());
        Pair<BlockPos, Holder<Structure>> found = attunement.skipLocated() ? LocatedMarks.markingOnlyTheResult(level, search) : search.get();
        return found == null ? null : found.getFirst();
    }

    /**
     * The structures an attunement searches: its tags and ids resolved against this world's
     * registry (unknown ones skipped), minus any vanilla structure another mod has switched off.
     */
    public static HolderSet<Structure> targets(RegistryAccess access, Attunement attunement) {
        Registry<Structure> registry = access.registryOrThrow(Registries.STRUCTURE);
        Set<Holder<Structure>> holders = new LinkedHashSet<>();
        for (Attunement.Target target : attunement.structures()) {
            if (target.tag()) {
                registry.getTag(target.tagKey()).ifPresent(tag -> tag.forEach(holders::add));
            } else {
                registry.getHolder(target.key()).ifPresent(holders::add);
            }
        }
        Set<ResourceLocation> suppressed = SuppressedStructures.get();
        List<Holder<Structure>> kept = new ArrayList<>();
        for (Holder<Structure> holder : holders) {
            if (holder.unwrapKey().map(key -> !suppressed.contains(key.location())).orElse(true)) {
                kept.add(holder);
            }
        }
        return HolderSet.direct(kept);
    }
}
