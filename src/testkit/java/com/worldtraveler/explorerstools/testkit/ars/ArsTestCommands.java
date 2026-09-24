package com.worldtraveler.explorerstools.testkit.ars;

import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.worldtraveler.explorerstools.testkit.TestCommands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code /ettest cast <player> <x y z> <face> <glyphs>}: the player casts a spell (for example
 * {@code glyph_touch,glyph_break,glyph_aoe}) on a block face, through Ars' own resolver. Only
 * registered when Ars Nouveau is loaded.
 */
public final class ArsTestCommands {

    private ArsTestCommands() {
    }

    public static void register(LiteralArgumentBuilder<CommandSourceStack> root) {
        // /ettest castentity <player> <entity uuid> <glyphs>: the same, cast on an entity.
        root.then(Commands.literal("castentity").then(Commands.argument("player", StringArgumentType.word())
                .then(Commands.argument("target", StringArgumentType.word())
                        .then(Commands.argument("glyphs", StringArgumentType.greedyString()).executes(ctx -> {
                            ServerPlayer player = TestCommands.player(ctx);
                            net.minecraft.world.entity.Entity target = player.serverLevel()
                                    .getEntity(java.util.UUID.fromString(StringArgumentType.getString(ctx, "target")));
                            if (target == null) {
                                return TestCommands.reply(ctx, "no such entity");
                            }
                            List<AbstractSpellPart> parts = parts(StringArgumentType.getString(ctx, "glyphs"));
                            if (parts == null) {
                                return TestCommands.reply(ctx, "unknown glyph");
                            }
                            SpellResolver resolver = new SpellResolver(
                                    new SpellContext(player.level(), new Spell(parts), player, new PlayerCaster(player)));
                            return TestCommands.reply(ctx, "cast: " + resolver.onCastOnEntity(player.getMainHandItem(), target,
                                    net.minecraft.world.InteractionHand.MAIN_HAND));
                        })))));
        root.then(Commands.literal("cast").then(Commands.argument("player", StringArgumentType.word())
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .then(Commands.argument("face", StringArgumentType.word())
                                .then(Commands.argument("glyphs", StringArgumentType.greedyString()).executes(ctx -> {
                                    ServerPlayer player = TestCommands.player(ctx);
                                    BlockPos pos = BlockPosArgument.getBlockPos(ctx, "pos");
                                    Direction face = Direction.byName(StringArgumentType.getString(ctx, "face"));
                                    List<AbstractSpellPart> parts = new ArrayList<>();
                                    for (String glyph : StringArgumentType.getString(ctx, "glyphs").split(",")) {
                                        String id = glyph.contains(":") ? glyph.trim() : "ars_nouveau:" + glyph.trim();
                                        AbstractSpellPart part = GlyphRegistry.getSpellPart(ResourceLocation.parse(id));
                                        if (part == null) {
                                            return TestCommands.reply(ctx, "unknown glyph " + id);
                                        }
                                        parts.add(part);
                                    }
                                    Spell spell = new Spell(parts);
                                    SpellResolver resolver = new SpellResolver(
                                            new SpellContext(player.level(), spell, player, new PlayerCaster(player)));
                                    BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false);
                                    return TestCommands.reply(ctx, "cast: " + resolver.onCastOnBlock(hit));
                                }))))));
    }

    /** "glyph_touch,glyph_pull" to spell parts, or null if any id is unknown. */
    private static List<AbstractSpellPart> parts(String glyphs) {
        List<AbstractSpellPart> parts = new ArrayList<>();
        for (String glyph : glyphs.split(",")) {
            String id = glyph.contains(":") ? glyph.trim() : "ars_nouveau:" + glyph.trim();
            AbstractSpellPart part = GlyphRegistry.getSpellPart(ResourceLocation.parse(id));
            if (part == null) {
                return null;
            }
            parts.add(part);
        }
        return parts;
    }
}
