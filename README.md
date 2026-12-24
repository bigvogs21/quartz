# Quartz Bot

A client-side Fabric mod for Minecraft 1.21.1 that walks to nether quartz ore and mines it. Movement comes from [Baritone](https://github.com/cabaletta/baritone).

## Install

1. Install Fabric Loader and [Fabric API](https://modrinth.com/mod/fabric-api) for 1.21.1.
2. Put the Quartz Bot jar in your `mods` folder. Baritone is already inside it, so remove any separate Baritone jar.

Only the player who runs the bot needs the mod. The server doesn't.

## Use

Go to the Nether with a pickaxe in your hotbar.

- `/quartz start` mines quartz ore in the loaded area that has at least one open side. Ore buried in other blocks is ignored until mining uncovers it.
- `/quartz stop` stops.

It skips ore touching lava, because mining it could let the lava out.

It also stops when no reachable ore is left, your inventory is full, you have no pickaxe in your hotbar, you die, or you leave the Nether.

It does not yet eat, fight, or protect you from mobs. Stay nearby while it runs.

## Build

`./gradlew build` with Java 21. The jar is written to `build/libs`. GitHub Actions also builds each push.

## Third-party software

The jar contains an unmodified copy of Baritone 1.11.3, licensed under the [LGPL 3.0](https://github.com/cabaletta/baritone/blob/v1.11.3/LICENSE). Its source is at https://github.com/cabaletta/baritone/tree/v1.11.3.
