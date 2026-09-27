package com.worldtraveler.explorerstools.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.worldtraveler.explorerstools.ExplorersTools;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

public final class ModDataMaps {

    /** A Surface Warper's number of uses: its durability. Synced, so clients draw the right durability bar. */
    public record WarperUses(int uses) {
        public static final Codec<WarperUses> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ExtraCodecs.POSITIVE_INT.fieldOf("uses").forGetter(WarperUses::uses)).apply(instance, WarperUses::new));
    }

    /** {@code data/explorerstools/data_maps/item/surface_warper_uses.json} in any datapack. The bundled default is 3. */
    public static final DataMapType<Item, WarperUses> SURFACE_WARPER_USES = DataMapType
            .builder(ExplorersTools.id("surface_warper_uses"), Registries.ITEM, WarperUses.CODEC)
            .synced(WarperUses.CODEC, false)
            .build();

    private ModDataMaps() {
    }

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(SURFACE_WARPER_USES);
    }
}
