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
- `exposed-ore-only` branch: the same mod with `EXPOSED_ONLY` turned on.
- 0.1.1: the owner's first test of the exposed-only version, on their server, always answered "No reachable exposed quartz ore". Baritone's own mining (`MineProcess`) looks at only the first 64 ores, chunk by chunk, and drops the buried ones afterwards. Raising that limit worked but made it dig to far ore above or below instead of ore close by. The mod now has its own search (`OreFinder`) and Baritone process (`QuartzProcess`), and uses Baritone only for movement and digging. Silk Touch drops (ore blocks) are counted and picked up.

## Gotchas

- Unloaded chunks read as air, so check that a neighbour is loaded before treating ore as exposed.
- Baritone won't break a block with a liquid source beside it or any liquid above it. Liquid beside it that is already falling is fine. `OreFinder` applies the same rule.
- Baritone's minified jar crashes in Loom's development client (`runClient`), so tests use a production client.
- By default Baritone only uses tools in the hotbar and only bridges with dirt, cobblestone, netherrack and stone.
