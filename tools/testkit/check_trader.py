"""Phase 6: offering a wandering trader an emerald block, through TestBot's real clicks.

    python tools/testkit/check_trader.py

Traders are summoned with NoAI so they stand still to be clicked; the chances are
forced to 0 or 1 through /ettest config and restored at the end.
"""
import time

from areas import SURFACE_Y, X0, Z0, build_overworld
from harness import BOT, Checks, Session, client_report, ensure_client

EMERALD_BLOCK = "minecraft:emerald_block"
TX, TZ = X0 + 0.5, Z0 + 3.5


def summon_trader(s, name=None):
    s.c(f"kill @e[type=minecraft:wandering_trader]")
    s.c(f"kill @e[type=minecraft:villager]")
    tag = "{NoAI:1b,PersistenceRequired:1b"
    if name:
        tag += f",CustomName:'\"{name}\"',CustomNameVisible:1b"
    tag += "}"
    s.c(f"summon minecraft:wandering_trader {TX} {SURFACE_Y} {TZ} {tag}")
    time.sleep(0.5)
    return mobs(s, "minecraft:wandering_trader")


def mobs(s, entity_type):
    found = s.json(f"ettest entities {X0} {SURFACE_Y} {Z0} 8")
    return [e for e in (found if isinstance(found, list) else []) if e["type"] == entity_type]


def face_trader(s):
    s.look(X0 + 0.5, SURFACE_Y, Z0 + 0.5, TX, SURFACE_Y + 1.2, TZ, settle=1.0)


def settings(s, settle, bonus):
    s.c(f"ettest config traderConversion.traderSettleChance {settle}")
    s.c(f"ettest config traderConversion.traderRefusedBonus {bonus}")


def offer(s):
    """Re-aims first: the client needs a moment to see (and be able to pick) a just-summoned trader."""
    face_trader(s)
    time.sleep(0.5)
    s.instruct("press", "use")
    time.sleep(1.5)


def emeralds(s):
    inv = s.inv()
    total = sum(stack["count"] for stack in inv.get("slots", []) if stack["id"] == EMERALD_BLOCK)
    return total


def main(s=None):
    s = s or Session()
    c = Checks("6-trader")
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    s.reset_bot()
    build_overworld(s, biome="minecraft:desert")
    face_trader(s)

    # Accept: a desert-biome villager that keeps the trader's name.
    settings(s, 1.0, 0.0)
    summon_trader(s, name="Bob")
    s.hold(EMERALD_BLOCK, 3)
    offer(s)
    villagers = mobs(s, "minecraft:villager")
    traders = mobs(s, "minecraft:wandering_trader")
    report = client_report(s, f"trader-{time.time()}")
    c.check("accepted: the trader is replaced by one villager", len(villagers) == 1 and not traders, (villagers, traders))
    v = villagers[0] if villagers else {}
    c.check("accepted: villager type follows the biome (desert)", v.get("villagerType") == "minecraft:desert", v.get("villagerType"))
    c.check("accepted: name and name visibility kept", v.get("customName") == "Bob" and v.get("nameVisible"), v)
    c.check("accepted: persistence kept", v.get("persistent"), v.get("persistent"))
    c.check("one emerald block spent", emeralds(s) == 2, s.inv()["mainHand"])
    c.check("the trade screen never opened", report.get("screen") == "none", report.get("screen"))

    # Refuse: remembered on the trader, saved with it.
    settings(s, 0.0, 0.0)
    trader = summon_trader(s)
    offer(s)
    traders = mobs(s, "minecraft:wandering_trader")
    c.check("refused: the trader stays, marked as refused", len(traders) == 1 and traders[0]["traderRefused"], traders)
    c.check("refused: the block is still spent", emeralds(s) == 1, s.inv()["mainHand"])
    uuid = traders[0]["uuid"] if traders else ""
    saved = s.c(f"data get entity {uuid} neoforge:attachments")
    c.check("refused: the refusal is saved with the entity", "explorerstools:trader_refused" in saved and "1b" in saved, saved.strip())

    # Having refused once, the bonus applies: with settle 0 and bonus 1, the next offer converts.
    settings(s, 0.0, 1.0)
    s.hold(EMERALD_BLOCK, 1)
    offer(s)
    c.check("after a refusal, the bonus makes the next offer succeed",
            len(mobs(s, "minecraft:villager")) == 1 and not mobs(s, "minecraft:wandering_trader"), mobs(s, "minecraft:villager"))
    c.check("the second conversion also takes the desert type",
            (mobs(s, "minecraft:villager") or [{}])[0].get("villagerType") == "minecraft:desert")

    # Emerald blocks in both hands: charged once per click.
    settings(s, 0.0, 0.0)
    summon_trader(s)
    s.c(f"clear {BOT}")
    s.hold(EMERALD_BLOCK, 5)
    s.hold(EMERALD_BLOCK, 5, hand="off")
    offer(s)
    inv = s.inv()
    both = inv["mainHand"]["count"] + inv["offHand"]["count"]
    c.check("both hands hold emerald blocks: only one is spent", both == 9, (inv["mainHand"], inv["offHand"]))

    # Creative: nothing spent.
    s.c(f"gamemode creative {BOT}")
    s.c(f"clear {BOT}")
    s.hold(EMERALD_BLOCK, 1)
    offer(s)
    c.check("creative: the block isn't spent", s.inv()["mainHand"]["count"] == 1, s.inv()["mainHand"])
    s.c(f"gamemode survival {BOT}")

    # Anything else in hand: vanilla trading is untouched.
    s.c(f"clear {BOT}")
    s.hold("minecraft:emerald", 1)
    s.instruct("press", "use")
    time.sleep(1.5)
    report = client_report(s, f"trade-{time.time()}")
    c.check("any other item: the trade screen opens as normal", report.get("screen") == "MerchantScreen", report.get("screen"))
    s.instruct("closescreen")

    settings(s, 0.05, 0.35)
    s.c("kill @e[type=minecraft:wandering_trader]")
    s.c("kill @e[type=minecraft:villager]")
    s.c(f"clear {BOT}")
    return c.summary()


if __name__ == "__main__":
    main()
