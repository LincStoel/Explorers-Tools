package com.worldtraveler.explorerstools.registry;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.picket.PicketPinEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {

    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExplorersTools.MOD_ID);

    /** Its real bounding box depends on the face it is in; see {@link PicketPinEntity}. */
    public static final DeferredHolder<EntityType<?>, EntityType<PicketPinEntity>> PICKET_PIN = ENTITIES.register("picket_pin",
            () -> EntityType.Builder.<PicketPinEntity>of(PicketPinEntity::new, MobCategory.MISC).sized(0.3125F, 0.125F).eyeHeight(0)
                    .fireImmune().clientTrackingRange(10).updateInterval(Integer.MAX_VALUE).build("picket_pin"));

    private ModEntities() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
    }
}
