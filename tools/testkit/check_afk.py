"""Phase 8: /afk. TestBot runs /afk itself (so the countdown and permission rules apply),
then tries to act, take harm, drop, open screens and be pushed while locked.

    python tools/testkit/check_afk.py

Relaunches TestBot's client once, for the logout check.
"""
import time

from areas import NETHER, NX, NZ, SURFACE_Y, X0, Z0, build_nether, build_overworld
from harness import BOT, Chat, Checks, Session, client_report, ensure_client, relaunch_client

HOME = (X0 + 0.5, SURFACE_Y, Z0 + 0.5)
LOCKED = ["movement_speed", "jump_strength", "gravity", "block_interaction_range", "entity_interaction_range",
          "block_break_speed"]


def home(s):
    s.tp(*HOME)
    time.sleep(0.6)


def afk(s):
    return s.state().get("afk")


def enter_via_command(s, chat):
    """Runs /afk as TestBot and waits out the countdown. Returns whether AFK began."""
    s.instruct("cmd", "afk")
    return s.wait(lambda: afk(s), timeout=6)


def item_entities_near_bot(s):
    return "passed" in s.c(f"execute at {BOT} if entity @e[type=minecraft:item,distance=..6]").lower()


def main(s=None):
    s = s or Session()
    c = Checks("8-afk")
    chat = Chat()
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    s.c(f"deop {BOT}")
    s.reset_bot()
    build_overworld(s)
    home(s)
    s.c(f"kill @e[type=!minecraft:player,x={X0 - 10},y=0,z={Z0 - 10},dx=20,dy=200,dz=20]")
    baseline = s.state()["attributes"]

    # --- Countdown, entry, and leaving
    mark = chat.mark()
    s.instruct("cmd", "afk")
    time.sleep(1.5)
    c.check("countdown: not AFK yet after 1.5 s", not afk(s) and s.state()["afkCountdown"] > 0, s.state()["afkCountdown"])
    c.check("countdown shows on the action bar", chat.wait_for("Going AFK in 3...", mark, 1)
            and chat.wait_for("Going AFK in 2...", mark, 1), chat.since(mark)[-300:])
    entered = s.wait(lambda: afk(s), timeout=4)
    c.check("AFK after the 3 s countdown", entered)
    c.check("entry broadcast in chat", chat.wait_for("[chat] TestBot is now afk", mark, 2), chat.since(mark)[-300:])
    mark = chat.mark()
    s.instruct("cmd", "afk")
    c.check("/afk again leaves at once", s.wait(lambda: not afk(s), timeout=1.5))
    c.check("exit broadcast in chat", chat.wait_for("[chat] TestBot is no longer afk", mark, 2), chat.since(mark)[-200:])

    # --- Countdown aborts
    for name, action in [
        ("moving away", lambda: s.tp(X0 + 2.5, SURFACE_Y, Z0 + 0.5)),
        ("taking damage", lambda: s.c(f"damage {BOT} 1 minecraft:generic")),
        ("running /afk again", lambda: s.instruct("cmd", "afk")),
    ]:
        home(s)
        mark = chat.mark()
        s.instruct("cmd", "afk")
        time.sleep(1.0)
        action()
        time.sleep(3.0)
        c.check(f"countdown cancelled by {name}", chat.wait_for("AFK cancelled", mark, 1) and not afk(s),
                chat.since(mark)[-200:])
    home(s)
    s.c(f"summon minecraft:armor_stand {X0 + 0.5} {SURFACE_Y} {Z0 + 2.5} {{Tags:[\"afk_target\"]}}")
    s.look(*HOME, X0 + 0.5, SURFACE_Y + 1.0, Z0 + 2.5)
    mark = chat.mark()
    s.instruct("cmd", "afk")
    time.sleep(1.0)
    s.instruct("press", "attack")
    time.sleep(3.0)
    c.check("countdown cancelled by attacking", chat.wait_for("AFK cancelled", mark, 1) and not afk(s), chat.since(mark)[-200:])
    s.c("kill @e[tag=afk_target]")

    # --- The lock
    home(s)
    s.c(f"effect give {BOT} minecraft:saturation 1 10 true")
    time.sleep(0.5)
    c.check("AFK entered for the lock checks", enter_via_command(s, chat))
    st = s.state()
    zeroed = {name: st["attributes"][name]["value"] for name in LOCKED}
    c.check("movement, jump, gravity, reach and break speed are zero", all(v == 0 for v in zeroed.values()), zeroed)
    # The AFK flag is sent at once; attribute changes reach the client at the end of the tick.
    report = s.wait(lambda: (lambda r: r if r.get("afk") and r.get("blockReach") == 0 else None)(
        client_report(s, f"afk-{time.time()}")), timeout=3, interval=0.3) or client_report(s, f"afk-{time.time()}")
    c.check("the client knows: AFK flag and zero reach", report.get("afk") and report.get("blockReach") == 0, report)
    c.check("[afk] prefix: display name, tab list, and the name tag other clients see",
            st["displayName"].startswith("[afk] ") and st["tabName"].startswith("[afk] ")
            and report.get("names", {}).get(BOT, "").startswith("[afk] "), (st["displayName"], st["tabName"], report.get("names")))
    s.instruct("hold", "playerlist 40")
    time.sleep(1)
    s.instruct("shot", "8-afk-tablist")
    time.sleep(1)

    s.c(f"damage {BOT} 6 minecraft:generic")
    s.c(f"damage {BOT} 6 minecraft:mob_attack")
    time.sleep(0.5)
    c.check("damage is ignored", s.state()["health"] == 20, s.state()["health"])

    s.c(f"setblock {X0} {SURFACE_Y} {Z0} minecraft:fire")
    time.sleep(2.5)
    st = s.state()
    c.check("standing in fire: no damage, never burning", st["health"] == 20 and st["fireTicks"] <= 0, (st["health"], st["fireTicks"]))
    s.c(f"setblock {X0} {SURFACE_Y} {Z0} minecraft:water")
    s.c(f"setblock {X0} {SURFACE_Y + 1} {Z0} minecraft:water")
    time.sleep(5)
    st = s.state()
    c.check("under water for 5 s: air stays full", st["air"] == 300 and st["health"] == 20, (st["air"], st["health"]))
    s.c(f"setblock {X0} {SURFACE_Y + 1} {Z0} minecraft:air")
    s.c(f"setblock {X0} {SURFACE_Y} {Z0} minecraft:air")

    food = (s.state()["food"], s.state()["saturation"])
    s.c(f"effect give {BOT} minecraft:hunger 10 100 true")
    time.sleep(3)
    c.check("hunger effect: food and saturation held", (s.state()["food"], s.state()["saturation"]) == food,
            (food, s.state()["food"], s.state()["saturation"]))
    s.c(f"effect clear {BOT} minecraft:hunger")

    s.hold("minecraft:dirt", 10)
    mark = chat.mark()
    s.instruct("press", "drop")
    time.sleep(1.5)
    c.check("Q-drop: the item stays in the hand", s.inv()["mainHand"] == {"id": "minecraft:dirt", "count": 10}
            and not item_entities_near_bot(s), s.inv()["mainHand"])
    c.check("blocked actions explain on the action bar", chat.wait_for("You are AFK. Run /afk to return.", mark, 2),
            chat.since(mark)[-200:])
    s.instruct("press", "swap")
    time.sleep(1)
    inv = s.inv()
    c.check("swap-hands: nothing moves", inv["mainHand"]["id"] == "minecraft:dirt" and inv["offHand"]["id"] == "minecraft:air", inv)

    mark = chat.mark()
    s.instruct("inventory")
    c.check("the inventory screen won't open", chat.wait_for("[screen] none", mark, 3), chat.since(mark)[-200:])
    c.check("actions the client refuses itself explain too",
            chat.wait_for("[gui] You are AFK. Run /afk to return.", mark, 2), chat.since(mark)[-200:])

    s.hold("minecraft:ender_pearl", 4)
    s.instruct("press", "use")
    time.sleep(1.5)
    c.check("item use blocked (no ender pearl thrown)", s.inv()["mainHand"]["count"] == 4
            and "passed" not in s.c(f"execute at {BOT} if entity @e[type=minecraft:ender_pearl,distance=..30]").lower(),
            s.inv()["mainHand"])

    # A husk: unlike a zombie, it doesn't burn in the noon sun, so any lost health would be ours.
    s.c(f"summon minecraft:husk {X0 + 0.5} {SURFACE_Y} {Z0 + 2.5} {{NoAI:1b,Tags:[\"afk_target\"]}}")
    s.look(*HOME, X0 + 0.5, SURFACE_Y + 1.0, Z0 + 2.5)
    s.instruct("press", "attack")
    time.sleep(1)
    zombie = [e for e in s.json(f"ettest entities {X0} {SURFACE_Y} {Z0} 4") if e["type"] == "minecraft:husk"]
    c.check("attacking blocked", zombie and zombie[0]["health"] == 20, zombie)
    s.c("kill @e[tag=afk_target]")

    s.c(f"setblock {X0 + 1} {SURFACE_Y} {Z0} minecraft:dirt")
    s.look(*HOME, X0 + 1.5, SURFACE_Y + 0.5, Z0 + 0.5)
    s.instruct("hold", "attack 60")
    time.sleep(3.5)
    c.check("block breaking blocked", s.c(f"ettest block {X0 + 1} {SURFACE_Y} {Z0}").strip() == "minecraft:dirt")
    s.c(f"setblock {X0 + 1} {SURFACE_Y} {Z0} minecraft:air")

    s.c(f"summon minecraft:husk {X0 + 4.5} {SURFACE_Y} {Z0 + 4.5} {{Tags:[\"afk_hunter\"],PersistenceRequired:1b}}")
    time.sleep(4)
    hunter = [e for e in s.json(f"ettest entities {X0} {SURFACE_Y} {Z0} 10") if e["type"] == "minecraft:husk"]
    c.check("mobs don't target an AFK player", hunter and hunter[0]["target"] == "" and s.state()["health"] == 20, hunter)
    s.c("kill @e[tag=afk_hunter]")

    s.c(f"effect give {BOT} minecraft:levitation 3 5 true")
    time.sleep(2.5)
    st = s.state()
    c.check("pushed (levitation): held at the anchor", abs(st["y"] - SURFACE_Y) < 0.1 and abs(st["x"] - HOME[0]) < 0.1,
            (st["x"], st["y"], st["z"]))
    s.c(f"effect clear {BOT}")
    c.check("milk-style effect clearing doesn't end AFK (no effects are used)", afk(s))

    s.tp(X0 + 3.5, SURFACE_Y, Z0 + 0.5)
    time.sleep(1.5)
    c.check("an operator's /tp moves the anchor instead of being undone", abs(s.state()["x"] - (X0 + 3.5)) < 0.1, s.state()["x"])
    home(s)

    s.instruct("cmd", f"afk {BOT}")
    time.sleep(1)
    c.check("non-operators can't use /afk <target>", afk(s))

    # --- An operator's /afk <target>: instant both ways, everything restored
    mark = chat.mark()
    s.c(f"afk {BOT}")
    c.check("operator /afk <target>: leaves at once", not afk(s))
    st = s.state()
    restored = {name: (st["attributes"][name]["value"], baseline[name]["value"],
                       st["attributes"][name]["modifiers"], baseline[name]["modifiers"]) for name in LOCKED}
    c.check("every attribute back to its value before AFK",
            all(v[0] == v[1] and v[2] == v[3] for v in restored.values()), restored)
    report = client_report(s, f"after-{time.time()}")
    c.check("name prefix and client flag cleared", not st["displayName"].startswith("[afk]")
            and not report.get("afk") and not report.get("names", {}).get(BOT, "").startswith("[afk]"), report)
    s.c(f"afk {BOT}")
    c.check("operator /afk <target>: enters at once (no countdown)", afk(s))
    s.c(f"afk {BOT}")

    # --- Only the void and /kill get through; the respawned player is normal
    s.c(f"afk {BOT}")
    s.c(f"kill {BOT}")
    time.sleep(1.5)
    s.instruct("respawn")
    time.sleep(3)
    st = s.state()
    report = client_report(s, f"respawn-{time.time()}")
    c.check("/kill still kills an AFK player; the respawned player is not AFK",
            not st["afk"] and not report.get("afk") and not st["tabName"].startswith("[afk]")
            and not report.get("names", {}).get(BOT, "").startswith("[afk]"), (st["afk"], st["tabName"], report))

    # --- Changing dimension ends AFK
    build_nether(s)
    home(s)
    s.c(f"afk {BOT}")
    mark = chat.mark()
    s.tp(NX + 3.5, 70, NZ + 2.5, dim=NETHER)
    time.sleep(3)
    c.check("changing dimension ends AFK, with the broadcast",
            not afk(s) and chat.wait_for("TestBot is no longer afk", mark, 2), chat.since(mark)[-200:])

    # --- Automatic AFK after inactivity (off by default; 0.1 minutes = 6 s here)
    home(s)
    time.sleep(2)
    c.check("automatic AFK is off by default", not afk(s))
    s.c("ettest config afk.autoAfkMinutes 0.1")
    mark = chat.mark()
    entered = s.wait(lambda: afk(s), timeout=12, interval=0.5)
    c.check("idle for 6 s: AFK automatically, announced as idle",
            entered and chat.wait_for("TestBot is now afk (idle)", mark, 2), chat.since(mark)[-160:])
    mark = chat.mark()
    s.instruct("turn", "30")
    c.check("automatic AFK ends on activity (looking around)",
            s.wait(lambda: not afk(s), timeout=3) and chat.wait_for("TestBot is no longer afk", mark, 2), chat.since(mark)[-160:])
    s.c(f"damage {BOT} 1 minecraft:generic")
    time.sleep(8)
    c.check("recently damaged: not put AFK (10 s grace), though idle past the limit", not afk(s))
    c.check("... and AFK once the grace has passed", s.wait(lambda: afk(s), timeout=6, interval=0.5))
    s.instruct("turn", "-30")
    s.wait(lambda: not afk(s), timeout=3)
    s.c("ettest config afk.autoAfkMinutes 0")
    s.instruct("cmd", "afk")
    s.wait(lambda: afk(s), timeout=6)
    s.instruct("turn", "30")
    time.sleep(1.5)
    c.check("AFK from the command isn't ended by activity", afk(s))

    # --- No natural spawning around AFK players; the sleep count leaves them out
    far = f"{X0 + 20} {SURFACE_Y} {Z0 + 20}"
    c.check("AFK player alone nearby: natural spawns refused", s.c(f"ettest spawncheck {far}").strip() == "FAIL")
    c.check("AFK player: left out of the sleep count", s.c("ettest sleepcount").strip() == "0")
    s.c("ettest config afk.suppressMobSpawning false")
    s.c("ettest config afk.excludeFromSleep false")
    c.check("suppressMobSpawning=false: spawns allowed again", s.c(f"ettest spawncheck {far}").strip() == "DEFAULT")
    c.check("excludeFromSleep=false: counted again", s.c("ettest sleepcount").strip() == "1")
    s.c("ettest config afk.suppressMobSpawning true")
    s.c("ettest config afk.excludeFromSleep true")
    s.c(f"afk {BOT}")
    c.check("active player nearby: spawns as normal", s.c(f"ettest spawncheck {far}").strip() == "DEFAULT")
    c.check("active player: counted for sleep", s.c("ettest sleepcount").strip() == "1")

    # --- Logging out ends AFK
    home(s)
    time.sleep(2)
    s.c(f"afk {BOT}")
    c.check("AFK before logging out", afk(s))
    rejoined = relaunch_client(s)
    st = s.state() if rejoined else {}
    c.check("logging back in: not AFK, attributes normal",
            rejoined and not st.get("afk") and st["attributes"]["movement_speed"]["value"] == baseline["movement_speed"]["value"],
            (st.get("afk"), st.get("attributes", {}).get("movement_speed")))
    s.c(f"clear {BOT}")
    return c.summary()


if __name__ == "__main__":
    main()
