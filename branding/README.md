<img src="banner.gif" alt="Shepherd's Delight" width="100%">

# Branding

The animated banner, icon, section headers and badges for Shepherd's Delight.
They are all drawn in code, from the HTML pages in [`src/`](src), and rendered
to GIF and PNG with Chromium, so they stay crisp and can be rendered again when
something changes.

## Assets

| File | Size | Used for |
| --- | --- | --- |
| [`icon.gif`](icon.gif) | 528 × 528 | Animated project avatar |
| [`icon.png`](icon.png) | 528 × 528 | The same as a still picture, for places that don't take a GIF |
| [`banner.gif`](banner.gif) | 1600 × 512 | Hero banner at the top of the README and the CurseForge page |
| [`banner.png`](banner.png) | 1600 × 512 | The same as a still picture, e.g. for GitHub's social preview |
| [`how-it-works.gif`](how-it-works.gif) | 1600 × 464 | What the four kinds of weather do |
| [`footer.gif`](footer.gif) | 1600 × 240 | Closing banner |
| [`headers/`](headers) | 1600 × 160 | Section headers |
| [`badges/`](badges) | 80 px high | Download, loader, version and dependency badges. Show them at `height="40"` |
| [`items/`](items), [`weather/`](weather) | 64 × 64 | The in-game textures at 4×, for the tables. Show them at 32 px |
| [`../common/src/main/resources/shepherdsdelight.png`](../common/src/main/resources/shepherdsdelight.png) | 240 × 240 | The in-game mod icon (mod list, Mod Menu) |

The full-width images share the same width, so they line up when shown at 100%.
The badges are rendered at twice their display size so they stay sharp on
high-density screens.

## Where they're used

- [`README.md`](../README.md) uses relative paths.
- [`curseforge.html`](../curseforge.html) (pasted into CurseForge's description
  editor in source mode) loads the images from
  `https://raw.githubusercontent.com/ISenseHostility/shepherds-delight/HEAD/branding/…`
  (`HEAD` is the repository's default branch), so they only show up once this
  folder is on the default branch.

## Rendering

```bash
cd branding && npm install && npx playwright install chromium
```

```bash
npm run render              # everything
npm run render -- headers/  # only outputs whose path contains "headers/"
```

[`render.js`](render.js) lists every output: to add a section header, add a line
to its `headers` list and run the render again. It steps through a page's frames
and only stores the pixels that change from one frame to the next, which keeps
the GIFs small. Open a page in a browser with `?play=1` to watch it move.

| Source | What it draws |
| --- | --- |
| [`src/lib/pixel.js`](src/lib/pixel.js) | Palette, sprite and dithering helpers, section icons |
| [`src/lib/scene.js`](src/lib/scene.js) | The landscapes, the cloud sheep, the flock and the shepherd, the rack, raw food, and the sun, rain, snow and lightning |
| [`src/lib/cycle.js`](src/lib/cycle.js) | The round of weather in the banner |
| [`src/lib/base.css`](src/lib/base.css) | Fonts, the wordmark styles and chips |
| [`src/*.html`](src) | One page for each kind of picture |

The fonts are Jersey 10, Pixelify Sans and Silkscreen, under the
[SIL Open Font License](src/fonts/OFL.txt). The CurseForge and GitHub logos on
the badges come from [Simple Icons](https://simpleicons.org/).
