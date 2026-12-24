# Quartz Bot

Client-side Fabric mod for Minecraft 1.21.1 that mines nether quartz. Movement comes from Baritone 1.11.3.

Read `docs/progress.md` before starting work. After each step, update it with what changed, what's left and any gotchas. Keep this file short and put details in `docs/`.

## Commands

- Build: `./gradlew build` (Java 21, jar in `build/libs`)
- Start Minecraft with the finished jar: `./gradlew prodClient`

Both need the Fabric and Mojang download hosts. Where those are blocked, push and let GitHub Actions (`.github/workflows/build.yml`) do both. The jar is the run's `quartz-bot` artifact.

## Decisions

- Build on Baritone and use only the `baritone.api` package. The rest of its jar is obfuscated.
- Bridge with any suitable block except quartz.
- Flying means elytra with fireworks.
- `main` may target hidden ore. The `exposed-ore-only` branch targets only exposed ore. Make changes on `main`, then merge `main` into that branch.
- It is used in single-player and on a server the owner and a friend run.

## Code

- `QuartzBotClient`: entry point and `/quartz` commands.
- `QuartzMiner`: one mining session, including when it stops.
