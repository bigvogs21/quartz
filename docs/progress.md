# Progress

## Plan

1. **Mine nearby quartz** with `/quartz start` and `/quartz stop`. Built. Passes the automated world test. Waiting for the owner's test.
2. **Clear whole veins and bridge to them.** Group touching ore into veins, finish one, then pick the next by distance. Bridge with any suitable full block except quartz and falling blocks.
3. **Fly to far-off quartz** with elytra and fireworks when none is close, then land safely and mine.
4. **Stay alive, with settings.**
   - On low health, make sure hunger is full.
   - If too many mobs are after the player, box the player in.
   - Stop or retreat on low tool or elytra durability.
   - Settings for search range, when to fly and which blocks to use.

The owner tests a jar after each step.

## Done

- Step 1: project, commands and session handling. Stops when there is no reachable ore, the inventory is full, there is no pickaxe in the hotbar, the player dies or leaves the Nether, or Baritone is cancelled another way (`#stop`).
- CI builds the jar, checks that Minecraft starts with it, and runs a world test that mines ore in the Nether with a plain and a Silk Touch pickaxe.
- `exposed-ore-only` branch: the same mod with Baritone's `allowOnlyExposedOres` turned on.
- 0.1.1: the owner's first test of the exposed-only version, on their server, always answered "No reachable exposed quartz ore". Baritone looked at only the first 64 ores and dropped the buried ones afterwards. `QuartzMiner.search` now raises that limit until something usable turns up. Silk Touch drops (ore blocks) are now counted and picked up.

## Gotchas

- Baritone settings are global, so change them through `BorrowedSettings`, which restores them when a session ends.
- `exploreForBlocks` is turned off during a session. Otherwise Baritone tunnels off to look for ore when it knows of none.
- `mine()` scans at once, and its process is already inactive when it returns if nothing was found.
- Baritone skips ore with a liquid source beside it or any liquid above it, and most ore with flowing liquid beside it.
- Calling `mine()` again clears Baritone's list of unreachable ore, so `QuartzMiner` only searches wider unless it has collected something. Otherwise it could retry the same ore forever.
- `#stop` is noticed through Baritone's "ok canceled" chat message.
- Baritone's minified jar crashes in Loom's development client (`runClient`), so tests use a production client.
- By default Baritone only uses tools in the hotbar and only bridges with dirt, cobblestone, netherrack and stone.
