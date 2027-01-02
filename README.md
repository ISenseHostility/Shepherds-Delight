<div align="center">

<img src="branding/banner.gif" alt="Shepherd's Delight: leave dinner outside, the weather does the cooking" width="100%">

[![Minecraft LTS: 1.20.1, 1.21.1 and 26.x](https://img.shields.io/badge/Minecraft%20LTS-1.20.1%20%7C%201.21.1%20%7C%2026.x-e5484d?style=for-the-badge&labelColor=2a1631)](#supported-versions)
[![Loaders: Fabric, Forge and NeoForge](https://img.shields.io/badge/Loaders-Fabric%20%7C%20Forge%20%7C%20NeoForge-4f93cc?style=for-the-badge&labelColor=2a1631)](#supported-versions)
[![License: MIT](https://img.shields.io/badge/License-MIT-f9c74a?style=for-the-badge&labelColor=2a1631)](LICENSE)

<a href="https://fabricmc.net/use/"><img src="branding/badges/fabric.gif" alt="Runs on Fabric" height="40"></a>
<a href="https://files.minecraftforge.net/"><img src="branding/badges/forge.gif" alt="Runs on Forge" height="40"></a>
<a href="https://neoforged.net/"><img src="branding/badges/neoforge.gif" alt="Runs on NeoForge" height="40"></a>
<br>
<a href="#which-farmers-delight"><img src="branding/badges/requires-farmers-delight.gif" alt="Requires Farmer's Delight" height="40"></a>
<a href="#supported-versions"><img src="branding/badges/minecraft.gif" alt="Minecraft LTS: 1.20.1, 1.21.1 and 26.x" height="40"></a>

[Features](#features) · [How it works](#how-it-works) · [Foods](#foods) · [Installation](#installation) · [Supported versions](#supported-versions) · [Compatibility](#compatibility) · [For modpacks](#for-modpacks) · [FAQ](#faq) · [Building](#building-from-source) · [Support](#support)

</div>

<a name="about"></a>
<img src="branding/headers/about.gif" alt="About" width="100%">

**Shepherd's Delight** is an addon for [Farmer's Delight](https://www.curseforge.com/minecraft/mc-mods/farmers-delight) built around one block: the **Weather Rack**. **Put food on it, leave it outside, and the weather does the cooking.** Sunshine dries, rain soaks, snow freezes, and lightning grills a steak in a flash.

There's no fuel, no menu and nothing to stir. All you need to know is **what the sky is up to.**

<a name="features"></a>
<img src="branding/headers/features.gif" alt="Features" width="100%">

- **🌦️ Four kinds of weather, four ways to cook:** the same rack makes something else when the sky changes.
- **🥩 The weather picks the recipe:** beef in the sun becomes jerky. The same beef under a thunderbolt becomes a Thunder Steak.
- **🌅 Ten new foods:** quick snacks from the sun, a cake that puts you out when you're on fire, a snow cone against the heat and a steak that makes you run.
- **🥧 The Four Skies Pie:** one food from every kind of weather, baked into a single pie. It's the proof that you've seen it all.
- **⏸️ Nothing spoils:** if the weather turns, your food waits. It carries on when the right weather comes back.
- **⚡ Catch the lightning:** a Trident with Channeling or a Lightning Rod brings the thunder to your rack.
- **✨ See what's going on:** food that's being weathered glitters, splashes or snows, and a chime tells you it's done.
- **🐑 The Weathervane:** a block that shows the weather five minutes ahead. In the evening its sheep turns red if tomorrow stays dry, like in the old rhyme.
- **🪣 Works with Hoppers:** a Hopper puts food on the rack and takes off what's done, and a Comparator tells you how many pieces are ready.
- **🏆 Advancements:** one for each kind of weather, and one for the pie. They have a tab of their own.
- **📖 JEI support:** look up any food in [JEI](https://www.curseforge.com/minecraft/mc-mods/jei) to see its ingredient, its weather and how long it takes.
- **🧩 Made for modpacks:** weather recipes are plain datapack files, so you can add your own.
- **🌐 Multi-loader:** Fabric, Forge and NeoForge, on Minecraft 1.20.1, 1.21.1 and 26.x, all of them **LTS** versions.

<a name="how-it-works"></a>
<img src="branding/headers/how-it-works.gif" alt="How it works" width="100%">

<img src="branding/how-it-works.gif" alt="Sunshine dries tomatoes and meat in 1 to 2 minutes, rain turns dried kelp into raindrop cakes in 1 minute, snow turns berries into snow cones in 1 minute, and lightning grills beef and potatoes in a flash" width="100%">

1. **Craft a Weather Rack:** 3 Sticks across the top, String (or Canvas from Farmer's Delight) between 2 Copper Ingots in the middle, and 2 Planks as legs.
   <br><img src="branding/items/weather_rack.png" alt="" width="32" height="32"> `Stick Stick Stick` / `Copper String Copper` / `Planks – Planks`
2. **Put it under the open sky** and use food on it. It holds four pieces.
3. **Wait for the right weather.** Every kind of weather only works on the food that it has a recipe for.
4. **Use the rack with an empty hand** to take everything that's done. If nothing is, you get the last piece you put on it back.

| Weather | When | Good to know |
| --- | --- | --- |
| <img src="branding/weather/sun.png" alt="" width="32" height="32"> **Sunshine** | By day, when it isn't raining | Glass lets the sun through, so a greenhouse works. In a desert it's sunny even while it rains elsewhere |
| <img src="branding/weather/rain.png" alt="" width="32" height="32"> **Rain** | Day and night | Not under glass, and not in deserts |
| <img src="branding/weather/snow.png" alt="" width="32" height="32"> **Snow** | Day and night | It snows when it rains elsewhere: in cold biomes, or high up in the mountains |
| <img src="branding/weather/lightning.png" alt="" width="32" height="32"> **Lightning** | When it strikes within **4 blocks** of the rack | Instant. Works through glass. A Lightning Rod next to the rack helps, a Trident with Channeling does it on command |

### The Weathervane

<img src="branding/items/weathervane.png" alt="" width="32" height="32"> `Copper Wool Copper` / `– Copper –` / `– Copper –`

Craft it from 4 Copper Ingots and any Wool, and put it under the open sky. It shows what the weather will be in five minutes, so you know when to hang out your food. Use it to read what it says in words.

| It shows | In five minutes | Comparator |
| --- | --- | --- |
| Sun | It's dry | 1 |
| Cloud with rain | It rains | 2 |
| Cloud with snow | It snows | 3 |
| Dark cloud with a bolt | There's a thunderstorm | 4 |
| Red sheep | From the evening until the morning: it stays dry until the end of the next day | 5 |
| White sheep | It can't see the sky, so it knows nothing | 0 |

The red sheep glows softly, so you can see it in the dark. The Weathervane knows when the rain comes, but sleeping through a shower or using a command can still change the weather.

<a name="foods"></a>
<img src="branding/headers/foods.gif" alt="Foods" width="100%">

| Food | Put on the rack | Weather | Time | Hunger | What it does |
| --- | --- | --- | --- | --- | --- |
| <img src="branding/items/sun_dried_tomatoes.png" alt="" width="32" height="32"> **Sun-Dried Tomatoes** | Tomato from Farmer's Delight | Sunshine | 2:00 | 3 | Eaten in half a second |
| <img src="branding/items/jerky.png" alt="" width="32" height="32"> **Jerky** | Raw Beef, Mutton or Porkchop | Sunshine | 2:00 | 5 | Eaten in half a second |
| <img src="branding/items/dried_fish.png" alt="" width="32" height="32"> **Dried Fish** | Raw Cod or Raw Salmon | Sunshine | 2:00 | 4 | Eaten in half a second |
| <img src="branding/items/raindrop_cake.png" alt="" width="32" height="32"> **Raindrop Cake** | Dried Kelp | Rain | 1:00 | 3 | Puts out the fire when you're burning |
| <img src="branding/items/berry_snow_cone.png" alt="" width="32" height="32"> **Berry Snow Cone** | Sweet Berries or Glow Berries | Snow | 1:00 | 4 | Fire Resistance, 0:20 |
| <img src="branding/items/frosted_apple.png" alt="" width="32" height="32"> **Frosted Apple** | Apple | Snow | 1:00 | 6 | Fire Resistance, 0:10 |
| <img src="branding/items/thunder_steak.png" alt="" width="32" height="32"> **Thunder Steak** | Raw Beef | Lightning | Instant | 10 | Speed II, 0:20 |
| <img src="branding/items/zapped_potato.png" alt="" width="32" height="32"> **Zapped Potato** | Potato | Lightning | Instant | 7 | Speed II, 0:10 |
| <img src="branding/items/thunder_toast.png" alt="" width="32" height="32"> **Thunder Toast** | Bread | Lightning | Instant | 8 | Speed II, 0:10 |
| <img src="branding/items/four_skies_pie_slice.png" alt="" width="32" height="32"> **Four Skies Pie** | See below | All four | | 8 per slice | Nourishment, 5:00 |

The sun also turns **Kelp** into **Dried Kelp** in one minute, no furnace needed.

<img src="branding/items/four_skies_pie.png" alt="" width="32" height="32"> **Four Skies Pie:** craft one food from each kind of weather together with a Pie Crust from Farmer's Delight, or Bread. Put the pie down to eat it on the spot, or use a knife on it to cut off a slice. It has four slices, and four slices make a pie again.

<a name="installation"></a>
<img src="branding/headers/installation.gif" alt="Installation" width="100%">

1. Install [Fabric](https://fabricmc.net/use/), [Forge](https://files.minecraftforge.net/) or [NeoForge](https://neoforged.net/) for one of the [supported versions](#supported-versions).
2. Download **Farmer's Delight** for that loader (see the table below) and, on Fabric, [**Fabric API**](https://www.curseforge.com/minecraft/mc-mods/fabric-api).
3. Put Shepherd's Delight and its dependencies in your `mods` folder.
4. Playing multiplayer? Install it on the server and on every client.

<a name="supported-versions"></a>

### Supported versions

Every version below is a long-term support (**LTS**) version: they all get new features and bug fixes.

| Minecraft | Branch | Fabric | Forge | NeoForge | Support |
| --- | --- | --- | --- | --- | --- |
| 26.4, 26.4.1 | [`main`](https://github.com/ISenseHostility/shepherds-delight/tree/main) | ✅ | ✅ | ✅ | Latest, **LTS** |
| 26.1 – 26.3 | [`main`](https://github.com/ISenseHostility/shepherds-delight/tree/main) | ✅ | ✅ | ✅ | **LTS** |
| 1.21.1 | [`1.21.1`](https://github.com/ISenseHostility/shepherds-delight/tree/1.21.1) | ✅ | ✅ | ✅ | **LTS** |
| 1.20.1 | [`1.20.1`](https://github.com/ISenseHostility/shepherds-delight/tree/1.20.1) | ✅ | ✅ | Use the Forge jar | **LTS** |

<a name="which-farmers-delight"></a>

### Which Farmer's Delight?

Farmer's Delight itself doesn't exist for every loader. Where it does, Shepherd's Delight needs it. Where it doesn't, Shepherd's Delight runs on its own.

| Minecraft | Fabric | Forge | NeoForge |
| --- | --- | --- | --- |
| 26.x | [Refabricated](https://www.curseforge.com/minecraft/mc-mods/farmers-delight-refabricated) | Optional, no release yet | Optional, no official release yet |
| 1.21.1 | [Refabricated](https://www.curseforge.com/minecraft/mc-mods/farmers-delight-refabricated) | Optional, no release | [Farmer's Delight](https://www.curseforge.com/minecraft/mc-mods/farmers-delight) |
| 1.20.1 | [Refabricated](https://www.curseforge.com/minecraft/mc-mods/farmers-delight-refabricated) | [Farmer's Delight](https://www.curseforge.com/minecraft/mc-mods/farmers-delight) | [Farmer's Delight](https://www.curseforge.com/minecraft/mc-mods/farmers-delight) (Forge) |

Without Farmer's Delight, the pie gives two minutes of Absorption instead of Nourishment, and **Sun-Dried Tomatoes** need a tomato from another mod. Everything else works the same, and Jerky or Dried Fish takes the sunny spot in the pie.

<a name="compatibility"></a>
<img src="branding/headers/compatibility.gif" alt="Compatibility" width="100%">

- **Farmer's Delight:** its Canvas makes a rack, its Pie Crust makes the pie, its Tomatoes dry in the sun, and its Cutting Board slices the pie.
- **Other mods' tomatoes:** anything in the shared `#c:crops/tomato` tag (`#forge:crops/tomato` on Forge 1.20.1) can be dried.
- **Weather and season mods:** the rack asks the game whether it rains, snows or is day at its spot. Mods that change those things change what your rack does.
- **Serene Seasons:** the rack follows the seasons, and so does the Weathervane. When it snows on the plains in winter, berries freeze there, and in the dry season the sun shines in the jungle.
- **JEI:** shows every weather recipe, on every loader except Forge for 26.x, which JEI doesn't support.

Found a mod that doesn't get along? Please [open an issue](https://github.com/ISenseHostility/shepherds-delight/issues).

<a name="for-modpacks"></a>
<img src="branding/headers/modpacks.gif" alt="For modpacks" width="100%">

Weather recipes are datapack files in `data/<namespace>/recipe/`. This example is for **26.x**, the differences are below.

```json
{
  "type": "shepherdsdelight:weathering",
  "weather": "sun",
  "ingredient": "minecraft:wet_sponge",
  "result": { "id": "minecraft:sponge" },
  "time": 600
}
```

- `weather` is `sun`, `rain`, `snow` or `lightning`.
- `time` is in ticks (20 per second) and rounds up to whole seconds. Without it you get 1200, one minute. Lightning ignores it.
- An item can have one recipe for every kind of weather.

| | 26.x | 1.21.1 | 1.20.1 |
| --- | --- | --- | --- |
| Recipe folder | `recipe` | `recipe` | `recipes` |
| Ingredient | `"minecraft:kelp"`, `"#c:crops/tomato"` | `{ "item": "minecraft:kelp" }`, `{ "tag": "c:crops/tomato" }` | `{ "item": "minecraft:kelp" }`, `{ "tag": "…" }` |
| Result | `{ "id": …, "count": … }` | `{ "id": …, "count": … }` | `{ "item": …, "count": … }` |

**Item tags** you can add to, all under `#shepherdsdelight:`

| Tag | What it's for |
| --- | --- |
| `tomatoes` | What dries into Sun-Dried Tomatoes |
| `rack_meshes` | What you can string a Weather Rack with |
| `sun_foods`, `rain_foods`, `snow_foods`, `lightning_foods` | What counts as each kind of weather in the Four Skies Pie |
| `pie_crusts` | What the pie is baked in |
| `knives` | What cuts slices off the pie |

<a name="faq"></a>
<img src="branding/headers/faq.gif" alt="FAQ" width="100%">

**Why isn't my food doing anything?**
The rack needs open sky right above it, and the weather has to match the food. Nothing dries at night, and nothing dries in the rain.

**My rack won't take an item?**
It only takes things that some kind of weather does something to. If it's full, take something off first.

**When will it rain?**
Put down a [Weathervane](#the-weathervane). It shows the weather five minutes ahead.

**Do I have to wait for a thunderstorm?**
For the lightning foods, yes. Put a Lightning Rod within four blocks of the rack, or throw a Trident with Channeling at a mob next to it. Any bolt counts.

**Does it work while I'm away?**
Only while the chunk is loaded. Your food doesn't spoil in the meantime.

**Can I put a roof over it?**
A glass one. Sunshine and lightning still get to your food, rain and snow don't.

**Can I automate it?**
Yes, with Hoppers. One that points at the rack puts food on it, and only food that some kind of weather does something to. One below the rack takes off everything that's done, and leaves the rest until it is. It takes Dried Kelp too, before the rain can get to it. For Raindrop Cakes, put Dried Kelp on the rack yourself or with a Hopper: that stays until it's a cake.

A Comparator next to the rack gives a signal of 1 for every piece that's done, so 4 means that everything is.

**Can I add it to an existing world?**
Yes. It adds no world generation, so nothing you already have changes.

**Does it need to be on the server?**
Yes. In multiplayer, install it on the server and on every client.

**Where does the name come from?**
From the old rhyme: *“Red sky at night, shepherd's delight.”* A red sunset means good weather is coming, so hang out your tomatoes. The Weathervane knows the rhyme too: its sheep turns red when tomorrow stays dry.

<a name="building-from-source"></a>
<img src="branding/headers/building.gif" alt="Building from source" width="100%">

Gradle has to run on Java 25.

```bash
git clone https://github.com/ISenseHostility/shepherds-delight.git
```

```bash
cd shepherds-delight && ./gradlew build -Pmc=26.4
```

`-Pmc` picks the Minecraft target: `26.1` (one jar for 26.1, 26.1.1 and 26.1.2), `26.2`, `26.3` or `26.4` (one jar for 26.4 and 26.4.1). Without it you get `mc` from `gradle.properties`. The jars end up in `<loader>/build/libs`, and `./build-all.sh` builds every target and collects the jars in `build/release`. For a test run in a development client, use `./gradlew :fabric:runClient`, `:forge:runClient` or `:neoforge:runClient`.

**Branches:** `main` builds 26.1 to 26.4.1. Minecraft 1.21.1 and 1.20.1 each have a branch of their own.

**Version-specific code:** where Minecraft changed something the mod uses, a project has `src/before_<version>` and `src/from_<version>` folders next to `src/main`, and the build adds the ones that match the target. The boundaries are listed in `buildSrc/src/main/groovy/multiloader-common.gradle`.

**Tests:** the rack, every kind of weather, hoppers, the pie and the weathervane are covered by GameTests, Minecraft's built-in automated tests. The task starts a server for one loader, runs every test and stops:

```bash
./gradlew :fabric:runGameTestServer -Pmc=26.4
```

**Releases:** the [publish-curseforge](.github/workflows/publish-curseforge.yml) workflow builds every jar and uploads it to CurseForge. It only runs when you start it by hand, and the comment at its top explains the setup.

**Project layout**

| Path | What's in it |
| --- | --- |
| [`common/`](common) | All game logic, data and assets, written against vanilla and JEI's API |
| [`fabric/`](fabric), [`forge/`](forge), [`neoforge/`](neoforge) | Each loader's entrypoint: registration, creative tab and the renderer |
| [`common/src/gametest/`](common/src/gametest) | The GameTests, shared by every loader |
| [`versions/`](versions) | One properties file per Minecraft target: the Minecraft, loader and library versions and the pack formats |
| [`buildSrc/`](buildSrc) | Shared Gradle conventions, based on the MultiLoader-Template |
| [`branding/`](branding) | The animated banner, headers and badges, rendered from code |

Farmer's Delight isn't needed to compile: the mod looks up its items and effects by name when the game runs.

<a name="support"></a>
<img src="branding/headers/support.gif" alt="Support" width="100%">

Bugs, crashes and ideas go to the [issue tracker](https://github.com/ISenseHostility/shepherds-delight/issues). Please include your Minecraft version, mod loader and a log if something crashed.

Shepherd's Delight is © 2026 ISenseHostility and released under the [MIT License](LICENSE). Farmer's Delight is made by [vectorwing](https://github.com/vectorwing/FarmersDelight); this addon is not part of it.

<img src="branding/footer.gif" alt="Sleep well, shepherd" width="100%">
