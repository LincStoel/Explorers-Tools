package com.worldtraveler.explorerstools.compat.viaromana;

import net.neoforged.fml.ModList;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

/** Whether Via Romana (roads with fast travel) is here. Holds none of its classes; every other class in this package needs it loaded. */
public final class ViaRomanaCompat {

    /** 3.0 is where its road network got a public API. An older one is left alone, rather than refused in neoforge.mods.toml. */
    public static final boolean LOADED = ModList.get().getModContainerById("via_romana")
            .filter(mod -> mod.getModInfo().getVersion().compareTo(new DefaultArtifactVersion("3.0.0")) >= 0).isPresent();

    private ViaRomanaCompat() {
    }
}
