"""Prepares run-test/server and run-test/client (idempotent).

Writes a normal-world server.properties (fixed seed, structures on, so /locate finds
real fortresses and monuments) with RCON bound to 127.0.0.1 and a random password,
accepts the EULA for this local dev server, writes client options that skip
first-launch screens, and copies runtime mods from libs/ into both mods/ folders:

    python tools/testkit/setup.py            # JEI only
    python tools/testkit/setup.py --ars      # also Ars Nouveau + Curios + GeckoLib
    python tools/testkit/setup.py --no-ars   # remove them again
    python tools/testkit/setup.py --yung     # YUNG's API + Better Nether Fortresses, on a separate world
    python tools/testkit/setup.py --no-yung  # back to the vanilla-fortress world
    python tools/testkit/setup.py --sable    # Sable (physics ships), for check_campfire_ship
    python tools/testkit/setup.py --no-sable # remove it again
    python tools/testkit/setup.py --reset    # new RCON password and server.properties
"""
import json
import pathlib
import secrets
import shutil
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
LIBS = ROOT / "libs"
SERVER = ROOT / "run-test" / "server"
CLIENT = ROOT / "run-test" / "client"
ALWAYS = ("jei-",)
ARS = ("ars_nouveau-", "curios-", "geckolib-")
YUNG = ("YungsApi-", "YungsBetterNetherFortresses-")
SABLE = ("sable-",)
# JEI is client-side in practice, but harmless on the server; keep both folders alike.


def sync_mods(dest, with_ars, with_yung, with_sable=False):
    mods = dest / "mods"
    mods.mkdir(parents=True, exist_ok=True)
    wanted = ALWAYS + (ARS if with_ars else ()) + (YUNG if with_yung else ()) + (SABLE if with_sable else ())
    for jar in LIBS.glob("*.jar"):
        target = mods / jar.name
        if jar.name.startswith(wanted):
            if not target.exists():
                shutil.copy2(jar, target)
        elif target.exists():
            target.unlink()


def ars_installed():
    return any((SERVER / "mods").glob("ars_nouveau-*.jar"))


def sable_installed():
    return any((SERVER / "mods").glob("sable-*.jar"))


def yung_installed():
    return any((SERVER / "mods").glob("YungsBetterNetherFortresses-*.jar"))


def set_level_name(name):
    """YUNG's only affects newly generated chunks, so it gets a world of its own."""
    props = SERVER / "server.properties"
    lines = [f"level-name={name}" if line.startswith("level-name=") else line
             for line in props.read_text(encoding="utf-8").splitlines()]
    props.write_text("\n".join(lines) + "\n", encoding="utf-8")


TEST_ATTUNEMENTS = {
    # An item with a vanilla use of its own (an ender eye flies toward a stronghold): the attunement
    # must win, and only in the Nether. Not consumed, coloured name.
    "bastion_eye": {
        "item": "minecraft:ender_eye", "structures": ["minecraft:bastion_remnant"],
        "name": "Bastion Compass", "name_color": "#55FFFF", "consume": False, "dimensions": ["minecraft:the_nether"],
    },
    # Anywhere, consumed, a tag, plain name, default messages.
    "village_stick": {
        "item": "minecraft:stick", "structures": "#minecraft:village", "name": {"text": "Village Compass"},
    },
}


def write_test_datapack(world):
    """Two extra attunements, loaded like any datapack's. Datapack registries only load at server
    start, so this has to exist before the server starts."""
    root = world / "datapacks" / "et_test_attunements"
    (root / "data" / "ettest" / "explorerstools" / "attunement").mkdir(parents=True, exist_ok=True)
    (root / "pack.mcmeta").write_text(json.dumps({"pack": {"pack_format": 48, "description": "test attunements"}}), encoding="utf-8")
    for name, body in TEST_ATTUNEMENTS.items():
        (root / "data" / "ettest" / "explorerstools" / "attunement" / f"{name}.json").write_text(json.dumps(body, indent=1), encoding="utf-8")


def main():
    SERVER.mkdir(parents=True, exist_ok=True)
    CLIENT.mkdir(parents=True, exist_ok=True)
    if "--ars" in sys.argv:
        with_ars = True
    elif "--no-ars" in sys.argv:
        with_ars = False
    else:
        with_ars = ars_installed()
    if "--yung" in sys.argv:
        with_yung = True
    elif "--no-yung" in sys.argv:
        with_yung = False
    else:
        with_yung = yung_installed()
    if "--sable" in sys.argv:
        with_sable = True
    elif "--no-sable" in sys.argv:
        with_sable = False
    else:
        with_sable = sable_installed()
    sync_mods(SERVER, with_ars, with_yung, with_sable)
    sync_mods(CLIENT, with_ars, with_yung, with_sable)
    (SERVER / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    props = SERVER / "server.properties"
    if not props.exists() or "--reset" in sys.argv:
        password = secrets.token_hex(16)
        props.write_text("\n".join([
            "online-mode=false",
            "enforce-secure-profile=false",
            "server-ip=127.0.0.1",
            "server-port=25585",
            "enable-rcon=true",
            "rcon.port=25595",
            f"rcon.password={password}",
            "broadcast-rcon-to-ops=false",
            "level-name=world",
            "level-seed=424242",
            "level-type=minecraft\\:normal",
            "generate-structures=true",
            "spawn-protection=0",
            "max-tick-time=-1",
            "view-distance=8",
            "simulation-distance=8",
            "difficulty=easy",
            "spawn-monsters=false",
            "spawn-animals=true",
            "spawn-npcs=true",
            "allow-nether=true",
            "allow-flight=false",
            "gamemode=survival",
            "force-gamemode=false",
            "motd=explorerstools test",
            "",
        ]), encoding="utf-8")
    (CLIENT / "options.txt").write_text("\n".join([
        "onboardAccessibility:false",
        "skipMultiplayerWarning:true",
        "joinedFirstServer:true",
        "tutorialStep:none",
        "pauseOnLostFocus:false",
        "enableVsync:false",
        "maxFps:120",
        "renderDistance:8",
        "simulationDistance:8",
        "narrator:0",
        "soundCategory_master:0.0",
        "fullscreen:false",
        "",
    ]), encoding="utf-8")
    set_level_name("world_yung" if with_yung else "world")
    for world in ("world", "world_yung"):
        write_test_datapack(SERVER / world)
    print("ready:", SERVER, CLIENT, "(with Ars)" if with_ars else "(no Ars)", "(with YUNG's)" if with_yung else "(no YUNG's)",
          "(with Sable)" if with_sable else "(no Sable)")


if __name__ == "__main__":
    main()
