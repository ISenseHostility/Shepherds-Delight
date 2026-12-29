<div align="center">

<img src="https://raw.githubusercontent.com/ISenseHostility/shepherds-delight/HEAD/branding/banner.gif" alt="Shepherd's Delight" width="100%">

[![Minecraft 1.20.1 LTS](https://img.shields.io/badge/Minecraft-1.20.1%20LTS-e5484d?style=for-the-badge&labelColor=2a1631)](https://github.com/ISenseHostility/shepherds-delight#supported-versions)
[![License: MIT](https://img.shields.io/badge/License-MIT-f9c74a?style=for-the-badge&labelColor=2a1631)](LICENSE)

</div>

# Shepherd's Delight for Minecraft 1.20.1 (LTS)

An addon for [Farmer's Delight](https://www.curseforge.com/minecraft/mc-mods/farmers-delight) where the weather does the cooking: leave food on a Weather Rack, and sunshine, rain, snow and lightning each turn it into something new.

**What it does, how it works and every food: see the [main README](https://github.com/ISenseHostility/shepherds-delight#readme).** This branch holds the code for Minecraft 1.20.1, a long-term support (**LTS**) version: it gets the same new features and bug fixes as the newest one.

| Jar | Runs on | Needs |
| --- | --- | --- |
| `shepherdsdelight-fabric-1.20.1-*.jar` | Fabric Loader 0.16+ | [Farmer's Delight Refabricated](https://www.curseforge.com/minecraft/mc-mods/farmers-delight-refabricated), [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |
| `shepherdsdelight-forge-1.20.1-*.jar` | Forge 47.1+ **and** NeoForge for 1.20.1 | [Farmer's Delight](https://www.curseforge.com/minecraft/mc-mods/farmers-delight) |

NeoForge for 1.20.1 is a fork of Forge 47.1 that still loads Forge mods, so it uses the Forge jar.

## Building

Gradle has to run on Java 25. The mod itself is compiled for Java 17.

```bash
./gradlew build
```

The jars end up in `<loader>/build/libs`. For a test run in a development client, use `./gradlew` with `:fabric:runClient` or `:forge:runClient`.

Run the GameTests, which cover the rack, every kind of weather and the pie, on a server for one loader:

```bash
./gradlew :fabric:runGameTestServer
```

Swap `fabric` for `forge`. Both run with Farmer's Delight.

## Layout

- `common/`: all game logic, data and assets, written against vanilla and JEI's API.
- `fabric/`, `forge/`: each loader's entrypoint, with registration, the creative tab and the renderer.
- `common/src/gametest/`: the GameTests, shared by every loader.
- `buildSrc/`: shared Gradle conventions, based on the MultiLoader-Template.

The animated artwork lives in [`branding/`](https://github.com/ISenseHostility/shepherds-delight/tree/HEAD/branding) on the default branch, and so does the workflow that publishes to CurseForge.

## License

Shepherd's Delight is © 2026 ISenseHostility and released under the [MIT License](LICENSE).
