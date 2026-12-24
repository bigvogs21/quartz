# Progress

## Plan

1. **Mine nearby quartz** with `/quartz start` and `/quartz stop`. Built, not yet tested in a world.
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
- CI builds the jar and checks that Minecraft reaches the title screen with it. No automated test enters a world.
- `exposed-ore-only` branch: the same mod with Baritone's `allowOnlyExposedOres` turned on.

## Gotchas

- Baritone settings are global, so `QuartzMiner` restores each one it changes when a session ends.
- `exploreForBlocks` is turned off during a session. Otherwise Baritone tunnels off to look for ore when it knows of none.
- `mine()` scans at once, and its process is already inactive when it returns if nothing was found.
- Baritone skips ore that touches lava or other liquid.
- By default Baritone only uses tools in the hotbar and only bridges with dirt, cobblestone, netherrack and stone.
