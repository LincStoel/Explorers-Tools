# In-game test harness

Dev-only tooling for checking explorerstools in a real game, adapted from crop_climates'
stress harness. None of it ships: the `explorerstools_testkit` mod lives in the `testkit`
source set and is loaded only by the `testServer` / `testClient` runs.

## Pieces

| Where | What |
|---|---|
| `src/testkit/` | `explorerstools_testkit` mod: `/ettest` commands that report state as JSON (inventory with components and cooldowns, player state and attributes, nearby entities, recipes, loot rolls, structure pieces, protection), a few actions (`hold`, `spawnvex`, `config`, `cast` with Ars), and the client probe |
| `src/testkit/.../client/ClientProbe` | TestBot's client: holds and taps keys (use, attack, drop, sneak, swap, inventory…), runs commands as the bot, logs system chat and every action-bar line to `test-chat.txt`, captures tooltips (with Shift forced), dumps the creative tab, reports client state to `test-client.jsonl`, takes screenshots |
| `tools/testkit/setup.py` | Prepares `run-test/server` and `run-test/client`: normal world, fixed seed, structures on, RCON on 127.0.0.1 with a random password, EULA accepted; `--ars` / `--no-ars` installs or removes Ars Nouveau + Curios + GeckoLib from `libs/`; `--sable` / `--no-sable` the same for Sable; `--roads`, `--roads-plain` / `--no-roads` for RoadWeaver, with or without Better RoadWeaver Slopes; `--via-romana` / `--no-via-romana` for Via Romana; `--accessories`, `--curios` and `--rides` (a grappling hook and ziplines) for the glider |
| `tools/testkit/rcon.py` | Stdlib RCON client (copied from crop_climates) |
| `tools/testkit/harness.py` | Server/client processes, RCON session, chat log, PASS/FAIL recording |
| `tools/testkit/areas.py` | The test sites: a flattened overworld column with a sealed cave, a Nether room with a portal |
| `tools/testkit/check_*.py` | One script per phase; each writes `run-test/results/<phase>/checks.json` |
| `tools/testkit/run_all.py` | Every check in order, with the restarts they need; then `collect.py` |

## Workflow

```
./gradlew build                        # unit tests
python tools/testkit/setup.py          # once
python tools/testkit/run_all.py        # everything: ~20 minutes, restarts included
python tools/testkit/check_afk.py      # or any one phase (starts TestBot if needed)
```

A single check needs the server up (`./gradlew runTestServer`, or `harness.start_server()`);
it launches the TestBot client itself when the bot isn't online. The client opens a window;
don't click in it while checks run. Results: `run-test/results/report.md`, screenshots in
`run-test/client/screenshots/`.

The server uses ports 25585 (game) and 25595 (RCON), so it can run next to a normal server.

## Notes

- Vanilla `tp … facing <pos>` aims from the feet; `Session.look` aims from eye height, which
  is what a click actually uses.
- `server.properties` must keep `spawn-npcs=true`: with it off, vanilla discards every
  villager and wandering trader on its first tick.
- Short cooldowns (15–20 ticks) expire before a slow check sees them; `Session.saw_cooldown`
  polls right after the action.
- Ars' AOE footprint depends on where the caster stands, so the spell check learns it from a
  control cast before testing the structure edge.
