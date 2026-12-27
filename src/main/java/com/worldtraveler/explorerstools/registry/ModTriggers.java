package com.worldtraveler.explorerstools.registry;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.advancement.MilestoneTrigger;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModTriggers {

    private static final DeferredRegister<CriterionTrigger<?>> TRIGGERS =
            DeferredRegister.create(Registries.TRIGGER_TYPE, ExplorersTools.MOD_ID);

    public static final DeferredHolder<CriterionTrigger<?>, MilestoneTrigger> MILESTONE =
            TRIGGERS.register("milestone", MilestoneTrigger::new);

    private ModTriggers() {
    }

    public static void register(IEventBus modBus) {
        TRIGGERS.register(modBus);
    }
}
