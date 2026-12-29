"""Every check, in build order, with the server/client restarts they need:

    python tools/testkit/run_all.py            # everything
    python tools/testkit/run_all.py --no-ars   # skip the Ars phase
    python tools/testkit/run_all.py --no-yung  # skip the YUNG's Better Nether Fortresses phase
    python tools/testkit/run_all.py --no-roads # skip the RoadWeaver (road crossings) phase
    python tools/testkit/run_all.py --no-via-romana # skip the Via Romana (cairns on charted roads) phase
    python tools/testkit/run_all.py --no-glider-mods # skip the glider with Accessories, Curios, a hook and a zipline
    python tools/testkit/run_all.py --no-sable # skip the Sable (campfire spawns on ships) phase

1-8 run without Ars or YUNG's; then the feature toggles (two restarts); then a dedicated-server
boot check; then Ars is installed for phase 9 and removed again, checking the server boots
clean both ways; then YUNG's Better Nether Fortresses is installed (on its own world) and the
Fortress Finder checks run again. Finishes with collect.py's report.
"""
import subprocess
import sys

import check_afk
import check_altar_ship
import check_cairns
import check_campfire_respawn
import check_campfire_ship
import check_end_city
import check_evoker_glow
import check_glider
import check_horse_chest
import check_horse_trample
import check_picket
import check_saddle_landing
import check_fortress_finder
import check_items
import check_loot
import check_portal_rods
import check_return_altar
import check_road_crossings
import check_spell_protection
import check_surface_warper
import check_toggles
import check_trader
import check_via_romana
import check_void_rescue
import collect
from harness import (CLIENT, ROOT, SERVER, Checks, Session, ensure_client, log, quit_client, restart_server, server_up,
                     start_server, stop_server)

SETUP = [sys.executable, str(ROOT / "tools" / "testkit" / "setup.py")]


def boot_check(name, expect_ars):
    """Restarts the server with no client connected and checks its log is clean."""
    if server_up():
        quit_client(Session())
    restart_server()
    c = Checks(name)
    log_text = (SERVER / "logs" / "latest.log").read_text(encoding="utf-8", errors="replace")
    errors = [line for line in log_text.splitlines() if "/ERROR]" in line or "Exception" in line]
    ours = [line for line in errors if "explorerstools" in line.lower()]
    c.check("dedicated server boots (no client connected)", "Done (" in log_text)
    c.check("no errors mentioning explorerstools", not ours, ours[:3])
    c.check("no errors at all", not errors, errors[:3])
    # The loaded-mods list names it "(ars_nouveau)"; a world last saved with Ars only logs it as MISSING.
    c.check("Ars Nouveau " + ("loaded" if expect_ars else "absent"), ("(ars_nouveau)" in log_text) == expect_ars)
    c.summary()


def main():
    with_ars = "--no-ars" not in sys.argv
    with_yung = "--no-yung" not in sys.argv
    with_sable = "--no-sable" not in sys.argv
    with_via_romana = "--no-via-romana" not in sys.argv
    with_glider_mods = "--no-glider-mods" not in sys.argv
    with_roads = "--no-roads" not in sys.argv
    if server_up():  # start from a known state: no Ars, no YUNG's, fresh server config
        quit_client(Session())
        stop_server()
    for config in (SERVER / "config" / "explorerstools-server.toml", SERVER / "config" / "explorerstools-common.toml",
                   CLIENT / "config" / "explorerstools-common.toml"):
        config.unlink(missing_ok=True)
    subprocess.run(SETUP + ["--no-ars", "--no-yung", "--no-sable", "--no-roads", "--no-via-romana",
                            "--no-accessories", "--no-curios", "--no-rides"], check=True)
    start_server()
    s = Session()
    ensure_client(s)
    for check in (check_items, check_loot, check_portal_rods, check_surface_warper, check_fortress_finder,
                  check_trader, check_evoker_glow, check_horse_chest, check_horse_trample, check_saddle_landing, check_picket, check_campfire_respawn, check_void_rescue,
                  check_end_city, check_return_altar, check_cairns, check_afk):
        log(f"=== {check.__name__}")
        check.main(Session())
    log("=== check_glider")
    check_glider.all_of(*check_glider.CORE)
    log("=== check_toggles")
    check_toggles.main()
    log("=== boot without Ars")
    boot_check("boot-no-ars", expect_ars=False)
    if with_ars:
        subprocess.run(SETUP + ["--ars"], check=True)
        boot_check("boot-with-ars", expect_ars=True)
        s = Session()
        ensure_client(s)
        log("=== check_spell_protection")
        check_spell_protection.main(Session())
        subprocess.run(SETUP + ["--no-ars"], check=True)
        boot_check("boot-ars-removed", expect_ars=False)
    if with_sable:
        subprocess.run(SETUP + ["--sable"], check=True)
        boot_check("boot-with-sable", expect_ars=False)
        s = Session()
        ensure_client(s)
        log("=== check_campfire_ship (Sable)")
        check_campfire_ship.main(Session())
        log("=== check_altar_ship (Sable)")
        check_altar_ship.main(Session())
        log("=== check_glider (Sable)")
        check_glider.all_of("ship")
        log("=== check_campfire_respawn (Sable)")
        check_campfire_respawn.main(Session(), phase="campfire-respawn-sable")
        log("=== check_void_rescue (Sable)")
        check_void_rescue.main(Session(), phase="void-rescue-sable")
        subprocess.run(SETUP + ["--no-sable"], check=True)
        boot_check("boot-sable-removed", expect_ars=False)
    if with_glider_mods:
        for name, flags in (("accessories", ["--accessories", "--rides"]), ("curios", ["--no-accessories", "--no-rides", "--curios"]),
                            ("both", ["--accessories", "--curios"])):
            quit_client(Session())
            stop_server()
            subprocess.run(SETUP + flags, check=True)
            start_server()
            log(f"=== check_glider ({name})")
            check_glider.main(phase="slot", name=f"glider-slot-{name}")
            if "--rides" in flags:
                check_glider.all_of("rides")
        quit_client(Session())
        stop_server()
        subprocess.run(SETUP + ["--no-accessories", "--no-curios", "--no-rides"], check=True)
        boot_check("boot-glider-mods-removed", expect_ars=False)
    if with_via_romana:
        subprocess.run(SETUP + ["--via-romana"], check=True)
        boot_check("boot-with-via-romana", expect_ars=False)
        log("=== check_via_romana")
        check_via_romana.main(Session())
        log("=== check_cairns (Via Romana)")
        check_cairns.main(Session())
        subprocess.run(SETUP + ["--no-via-romana"], check=True)
        boot_check("boot-via-romana-removed", expect_ars=False)
    if with_roads:
        for flag, phase in (("--roads", "road-crossings"), ("--roads-plain", "road-crossings-plain")):
            quit_client(Session())
            stop_server()
            subprocess.run(SETUP + [flag], check=True)
            start_server()
            log(f"=== check_road_crossings ({flag})")
            check_road_crossings.main(Session(), phase=phase)
        quit_client(Session())
        stop_server()
        subprocess.run(SETUP + ["--no-roads"], check=True)
        boot_check("boot-roads-removed", expect_ars=False)
    if with_yung:
        subprocess.run(SETUP + ["--yung"], check=True)
        boot_check("boot-with-yung", expect_ars=False)
        s = Session()
        ensure_client(s)
        log("=== check_fortress_finder (YUNG's)")
        check_fortress_finder.main(Session())
        quit_client(Session())
        stop_server()
        subprocess.run(SETUP + ["--no-yung"], check=True)
    collect.main()


if __name__ == "__main__":
    main()
