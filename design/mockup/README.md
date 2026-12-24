# Bloom · Mockups

> **This is the first design, from October 2026.** The app has looked different since December: sky, sun and water instead of cards on beige. See `../app-screens.png` for the current screens and `PLAN.md` section 6 for the idea. This folder stays as a reference for the flows, the figure style and the icon.

Every screen of Bloom was designed as a clickable mockup in a Claude design canvas ("Morning App Mockup"). This folder is an export of that canvas from 3 October 2026, so the design is available without access to it.

![All phone screens](overview.png)

## What is here

| Path | What it is |
|------|-----------|
| `overview.png` | All 42 phone screens on one sheet, grouped like the canvas |
| `screens/*.png` | One image per board. Phone screens are 390 × 844, the figure and icon boards are rendered at 2× |
| `source/*.dc.html` | The mockup sources, one file per board |
| `source/canvas.json` | Board titles, positions and order on the canvas |

The images are what to look at. The sources are for exact values: colours, spacing, font sizes, texts and the small bits of logic, such as how the Settle total is computed or which formula gets which colour.

## Boards

| Group | Boards | Notes |
|-------|--------|-------|
| Lavender, Rosé, Sky | start, Wake session, done, settings, meditation, once per palette | The same screens in all three palettes. `Main.dc.html` is the component behind them. Its `palette` and `screen` props pick what is shown |
| App icon | `Icons-sunrise` | Flower E in the three palettes and the single-colour themed version |
| Onboarding | `Onboarding`, `onb-2` to `onb-7` | Seven steps: welcome, colours, week dots, reminder, quiet mode, voice, volume |
| Figure style I | `Figures` | The reference figure in two poses. The SVGs are also in `design/figure/` |
| Move | start, exercise, breather, program menu | |
| Grow | start, pick your three, starting test, set, switch, last round, feedback, result | |
| Settle | start, menu, heaviness, warmth with controls, forehead in Sky, coming back, settings | `Autogenic.dc.html` is the component behind them |

## Mockup and app

The mockup is no longer the target for colours, fonts and layout. Where the mockup and `PLAN.md` disagree, `PLAN.md` wins. Still open from it: figures for most exercises, and an app icon that follows the chosen palette.

## Opening the sources

Each `*.dc.html` file is plain HTML with `{{…}}` placeholders and a small `Component` class at the bottom that fills them. The files load a `support.js` runtime that belongs to the design tool and is not part of this repository. Without that runtime a browser shows the raw template. To read values, open the files in an editor. To see the result, use the PNGs.

The project owner has the live canvas. If the design changes there, export it here again: the `source/` files, the screenshots and `overview.png`.
