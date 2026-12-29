"""Saddle landing: falling onto the back of a saddled horse mounts it. TestBot really falls.

    python tools/testkit/check_saddle_landing.py
"""
import time

from areas import SURFACE_Y, X0, Z0
from harness import BOT, CLIENT, Checks, Session, client_report, ensure_client

X, Z = X0 + 80.5, Z0 + 0.5
SADDLE = 'SaddleItem:{id:"minecraft:saddle",count:1}'
OWNER = "Owner:[I;1,2,3,4]"  # nobody who is online


def is_riding(s):
    return "passed" in s.c(f"execute as {BOT} on vehicle if entity @s[tag=landing]").lower()


def camera(s, tag):
    """How far the camera moved from the bot's eyes since the drop: lowest, highest, and once it has settled."""
    time.sleep(1.2)
    report = client_report(s, f"{tag}-{time.time()}")
    return tuple(round(report.get(key, 99), 3) for key in ("cameraLowest", "cameraHighest", "cameraNow"))


def set_bounce(enabled):
    """Edits the client's config while it runs, as a player would. The client notices the change by itself."""
    path = CLIENT / "config" / "explorerstools-client.toml"
    old, new = f"cameraBounce = {str(not enabled).lower()}", f"cameraBounce = {str(enabled).lower()}"
    path.write_text(path.read_text(encoding="utf-8").replace(old, new), encoding="utf-8")
    time.sleep(2)


def drop(s, height, mob="horse", nbt=f"Tame:1b,{SADDLE},{OWNER}", aside=0.0, sneak=False):
    """Drops TestBot from so many blocks above the ground. Returns whether it is riding, and its and the mob's health lost."""
    s.c(f"ride {BOT} dismount")
    s.c("kill @e[tag=landing]")
    s.c(f"effect give {BOT} minecraft:instant_health 1 10 true")
    s.tp(X + 3, SURFACE_Y, Z)
    s.c(f'summon minecraft:{mob} {X} {SURFACE_Y} {Z} {{Tags:["landing"],NoAI:1b,Health:20f,'
        f'attributes:[{{id:"minecraft:generic.max_health",base:20d}}],{nbt}}}')
    if sneak:
        s.instruct("hold", "sneak 80")
    time.sleep(0.6)
    before = s.state()["health"]
    s.instruct("trace")
    s.tp(X + aside, SURFACE_Y + height, Z)
    s.wait(lambda: is_riding(s) or s.state()["y"] < SURFACE_Y + 0.01, timeout=6, interval=0.05)
    time.sleep(0.4)
    riding = is_riding(s)
    unhurt = "20.0f" in s.c("data get entity @e[tag=landing,limit=1] Health")
    s.instruct("release", "sneak")
    return riding, before - s.state()["health"], unhurt


def glide(s):
    """Glides TestBot down onto the horse. Returns whether it is riding, and whether it was gliding on the way."""
    drop(s, 3, aside=3)
    s.c(f"item replace entity {BOT} armor.chest with minecraft:elytra")
    s.tp(X, SURFACE_Y + 30, Z, pitch=90)
    time.sleep(0.5)
    s.instruct("press", "jump")
    glided = s.wait(lambda: "1b" in s.c(f"data get entity {BOT} FallFlying"), timeout=2, interval=0.05)
    if glided:
        s.tp(X, SURFACE_Y + 5, Z, pitch=90)
    s.wait(lambda: is_riding(s) or s.state()["y"] < SURFACE_Y + 0.01, timeout=6, interval=0.05)
    time.sleep(0.4)
    riding = is_riding(s)
    s.c(f"item replace entity {BOT} armor.chest with minecraft:air")
    return riding, glided


def main(s=None):
    s = s or Session()
    c = Checks("saddle-landing")
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    s.reset_bot()
    x, z = int(X), int(Z)
    s.c(f"forceload add {x - 6} {z - 6} {x + 6} {z + 6}")
    s.c(f"fill {x - 6} {SURFACE_Y - 1} {z - 6} {x + 6} {SURFACE_Y - 1} {z + 6} minecraft:stone")
    s.c(f"fill {x - 6} {SURFACE_Y} {z - 6} {x + 6} {SURFACE_Y + 60} {z + 6} minecraft:air")
    s.c(f"advancement revoke {BOT} only explorerstools:saddle_landing")
    granted = f"execute if entity @a[name={BOT},advancements={{explorerstools:saddle_landing=true}}]"

    s.c("gamerule naturalRegeneration false")  # or the bot heals before its health is read
    for height, least in ((6, 2), (20, 15)):
        r = drop(s, height, nbt="Tame:1b")
        c.check(f"no saddle, {height} block drop: falls past, and is hurt", not r[0] and r[1] >= least, r)
    r = drop(s, 6, sneak=True)
    c.check("crouching: falls past", not r[0], r)
    r = drop(s, 6, aside=1.5)
    c.check("beside the horse: falls past", not r[0], r)
    r, glided = glide(s)
    c.check("gliding with an elytra: flies past", glided and not r, (glided, r))
    r = drop(s, 6, nbt=f'Tame:1b,{SADDLE},Passengers:[{{id:"minecraft:armor_stand"}}]')
    c.check("already ridden: falls past", not r[0], r)
    c.check("no advancement so far", "passed" not in s.c(granted).lower())

    r = drop(s, 3)
    c.check("a short drop onto someone else's horse: riding, nobody hurt", r == (True, 0, True), r)
    short = camera(s, "short")
    c.check("the camera dips, bounces and settles", -0.2 < short[0] < -0.05 and 0 < short[1] < 0.1 and abs(short[2]) < 0.005, short)
    c.check("the advancement is granted", "passed" in s.c(granted).lower())
    before = s.state()["z"], s.state()["x"]
    s.c("data merge entity @e[tag=landing,limit=1] {NoAI:0b}")
    s.instruct("hold", "forward 10")
    time.sleep(1.5)
    after = s.state()["z"], s.state()["x"]
    c.check("and it can be ridden off", max(abs(a - b) for a, b in zip(after, before)) > 1, (before, after))
    for height in (30, 41, 50, 57):  # several blocks a tick by the end, enough to skip the horse altogether
        r = drop(s, height)
        c.check(f"a {height} block drop: riding, nobody hurt", r == (True, 0, True), r)
    long = camera(s, "long")
    c.check("the camera dips further after a long drop, but not too far", -0.31 < long[0] < short[0] - 0.05 and abs(long[2]) < 0.005, long)
    s.instruct("bobbing", "false")
    r = drop(s, 6)
    still = camera(s, "still")
    s.instruct("bobbing", "true")
    c.check("View Bobbing off: riding, and the camera keeps still", r[0] and max(map(abs, still)) < 0.005, still)
    set_bounce(False)
    r = drop(s, 6)
    still = camera(s, "config-off")
    c.check("cameraBounce off in the client config: riding, and the camera keeps still", r[0] and max(map(abs, still)) < 0.005, still)
    set_bounce(True)
    r = drop(s, 6)
    back = camera(s, "config-on")
    c.check("and back on: it bounces again", r[0] and back[0] < -0.05, back)
    s.c(f"ride {BOT} dismount")
    time.sleep(0.5)
    s.instruct("trace")
    s.c(f"ride {BOT} mount @e[tag=landing,limit=1]")
    plain = camera(s, "plain")
    c.check("getting on the ordinary way doesn't bounce", max(map(abs, plain)) < 0.005, plain)
    r = drop(s, 6, mob="donkey")
    c.check("a saddled donkey works too", r == (True, 0, True), r)

    s.c("gamerule naturalRegeneration true")
    s.c(f"ride {BOT} dismount")
    s.c("kill @e[tag=landing]")
    s.c(f"forceload remove {x - 6} {z - 6} {x + 6} {z + 6}")
    return c.summary()


if __name__ == "__main__":
    main()
