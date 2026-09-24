package com.worldtraveler.explorerstools.testkit;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Dev-only test harness for explorerstools. Loaded only by the {@code testServer}/{@code testClient}
 * runs; never packaged. Everything is driven by {@code /ettest} (see {@link TestCommands}) and the
 * scripts in {@code tools/testkit/}.
 */
@Mod(TestkitMod.MOD_ID)
public final class TestkitMod {

    public static final String MOD_ID = "explorerstools_testkit";

    public TestkitMod(IEventBus modBus, ModContainer container) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, TestNet::register);
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, event -> TestCommands.register(event.getDispatcher()));
    }
}
