<div align="center">

<img src="https://raw.githubusercontent.com/ISenseHostility/shepherds-delight/HEAD/branding/banner.gif" alt="Shepherd's Delight" width="100%">

[![Minecraft 1.21.1 LTS](https://img.shields.io/badge/Minecraft-1.21.1%20LTS-e5484d?style=for-the-badge&labelColor=2a1631)](https://github.com/ISenseHostility/shepherds-delight#supported-versions)
[![License: MIT](https://img.shields.io/badge/License-MIT-f9c74a?style=for-the-badge&labelColor=2a1631)](LICENSE)

</div>

# Shepherd's Delight for Minecraft 1.21.1 (LTS)

An addon for [Farmer's Delight](https://www.curseforge.com/minecraft/mc-mods/farmers-delight) where the weather does the cooking: leave food on a Weather Rack, and sunshine, rain, snow and lightning each turn it into something new.

**What it does, how it works and every food: see the [main README](https://github.com/ISenseHostility/shepherds-delight#readme).** This branch holds the code for Minecraft 1.21.1, a long-term support (**LTS**) version: it gets the same new features and bug fixes as the newest one.

| Jar | Runs on | Needs |
| --- | --- | --- |
| `shepherdsdelight-fabric-1.21.1-*.jar` | Fabric Loader 0.16+ | [Farmer's Delight Refabricated](https://www.curseforge.com/minecraft/mc-mods/farmers-delight-refabricated), [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |
| `shepherdsdelight-forge-1.21.1-*.jar` | Forge 52+ | Nothing |
| `shepherdsdelight-neoforge-1.21.1-*.jar` | NeoForge 21.1+ | [Farmer's Delight](https://www.curseforge.com/minecraft/mc-mods/farmers-delight) 1.3.0+ |

There is no Farmer's Delight for Forge on 1.21.1. There, the Four Skies Pie gives Absorption instead of Nourishment, and Sun-Dried Tomatoes need a tomato from another mod.

## Building

Gradle has to run on Java 25. The mod itself is compiled for Java 21.

```bash
./gradlew build
```

The jars end up in `<loader>/build/libs`. For a test run in a development client, use `./gradlew` with `:fabric:runClient`, `:forge:runClient` or `:neoforge:runClient`.

Run the GameTests, which cover the rack, every kind of weather and the pie, on a server for one loader:

```bash
./gradlew :fabric:runGameTestServer
```

Swap `fabric` for `forge` or `neoforge`. Fabric and NeoForge run with Farmer's Delight, Forge without.

## Layout

- `common/`: all game logic, data and assets, written against vanilla and JEI's API.
- `fabric/`, `forge/`, `neoforge/`: each loader's entrypoint, with registration, the creative tab and the renderer.
- `common/src/gametest/`: the GameTests, shared by every loader.
- `buildSrc/`: shared Gradle conventions, based on the MultiLoader-Template.

The animated artwork lives in [`branding/`](https://github.com/ISenseHostility/shepherds-delight/tree/HEAD/branding) on the default branch, and so does the workflow that publishes to CurseForge.

## License

Shepherd's Delight is © 2026 ISenseHostility and released under the [MIT License](LICENSE).
