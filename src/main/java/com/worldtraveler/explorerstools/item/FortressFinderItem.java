package com.worldtraveler.explorerstools.item;

import com.mojang.datafixers.util.Pair;
import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.ModTags;
import com.worldtraveler.explorerstools.compat.BetterFortresses;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import com.worldtraveler.explorerstools.util.Feedback;
import com.worldtraveler.explorerstools.util.ItemGiving;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;

/**
 * Used in the Nether with a compass in the off hand: attunes one compass to the
 * nearest Nether fortress, lodestone-style, and is consumed. Normal compasses
 * spin uselessly in the Nether; a lodestone target works in any dimension.
 */
public class FortressFinderItem extends Item {

    public FortressFinderItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack finder = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(finder);
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResultHolder.consume(finder);
        }
        if (!Feature.FORTRESS_FINDER.isEnabled()) {
            Feedback.disabled(player);
            return InteractionResultHolder.fail(finder);
        }
        if (level.dimension() != Level.NETHER) {
            Feedback.actionBar(player, ModLang.CANNOT_USE_HERE);
            return InteractionResultHolder.fail(finder);
        }
        ItemStack compass = player.getOffhandItem();
        if (!compass.is(Items.COMPASS)) {
            Feedback.actionBar(player, ModLang.FINDER_NEED_COMPASS);
            return InteractionResultHolder.fail(finder);
        }
        BlockPos fortress = findNearest(serverLevel, player.blockPosition());
        if (fortress == null) {
            Feedback.actionBar(player, ModLang.FINDER_NONE_FOUND);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.NOTE_BLOCK_BASS, SoundSource.PLAYERS, 1.0F, 1.0F);
            return InteractionResultHolder.fail(finder);
        }

        // Copy one compass, as a lodestone does, so enchantments and other components carry over.
        ItemStack attuned = compass.copyWithCount(1);
        // tracked = false: no lodestone block is needed, so it points there forever.
        attuned.set(DataComponents.LODESTONE_TRACKER,
                new LodestoneTracker(Optional.of(GlobalPos.of(Level.NETHER, fortress)), false));
        if (!attuned.has(DataComponents.CUSTOM_NAME)) {
            attuned.set(DataComponents.CUSTOM_NAME, Component.translatable(ModLang.FORTRESS_COMPASS_NAME)
                    .withStyle(style -> style.withColor(ChatFormatting.GOLD).withItalic(false)));
        }
        ItemGiving.convertOne(player, InteractionHand.OFF_HAND, attuned);

        finder.consume(1, player);
        player.displayClientMessage(Component.translatable(ModLang.FINDER_ATTUNED).withStyle(ChatFormatting.GOLD), true);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 1.0F, 1.0F);
        return InteractionResultHolder.consume(finder);
    }

    /**
     * The nearest fortress, or null. Searches {@code explorerstools:fortress_finder_targets}, minus
     * vanilla fortresses when YUNG's Better Nether Fortresses has them disabled: their placement is
     * still registered, so otherwise the search would point at fortresses that were never built.
     */
    @Nullable
    public static BlockPos findNearest(ServerLevel level, BlockPos from) {
        if (!level.getServer().getWorldData().worldGenOptions().generateStructures()) {
            return null;
        }
        HolderSet<Structure> targets = targets(level);
        if (targets == null || targets.size() == 0) {
            return null;
        }
        // false: include fortresses whose chunks already generated, so this really is the nearest.
        Pair<BlockPos, Holder<Structure>> found = level.getChunkSource().getGenerator()
                .findNearestMapStructure(level, targets, from, ServerConfig.FORTRESS_SEARCH_RADIUS.get(), false);
        return found == null ? null : found.getFirst();
    }

    @Nullable
    public static HolderSet<Structure> targets(ServerLevel level) {
        Optional<HolderSet.Named<Structure>> tag = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .getTag(ModTags.FORTRESS_FINDER_TARGETS);
        if (tag.isEmpty()) {
            return null;
        }
        if (!BetterFortresses.vanillaFortressesDisabled()) {
            return tag.get();
        }
        List<Holder<Structure>> built = tag.get().stream().filter(holder -> !holder.is(BuiltinStructures.FORTRESS)).toList();
        return HolderSet.direct(built);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
