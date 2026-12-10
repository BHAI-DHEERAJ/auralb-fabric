# AuraLB

Modern glass-themed Fabric utility client for SMP. Built for **Minecraft 1.21.4** (Yarn `1.21.4+build.8`) with a
one-line version switch for newer drops — see [Version](#version).

![fabric](https://img.shields.io/badge/loader-Fabric-blue) ![mc](https://img.shields.io/badge/minecraft-1.21.4-green) ![java](https://img.shields.io/badge/java-21-orange)

## Modules

| Module | Category | What it does |
| --- | --- | --- |
| **TriggerBot** | Combat | Attacks the crosshair target with humanised CPS, jitter, rotation and priority modes. |
| **AutoMine** | World | Keeps mining the looked-at block, auto-switches to the best tool, highlights the target. |
| **ESP** | Render | Boxes, fill, health bars and billboard names for players/mobs. |
| **StorageESP** | Render | Highlights chests, shulkers, furnaces, spawners and other containers with per-type colours. |
| **Fullbright** | Render | Night-vision lightmap override (or vanilla gamma max) so caves are readable. |
| **Freecam** | Render | Detached mouse-look camera with WASD/Space/Shift flight and a leash distance. |
| **Nametags** | Render | Distance-scaled plates with coloured health, distance and optional background. |
| **Tracer** | Render | Lines from the crosshair to tracked entities. |
| **HUD** | Client | Glass watermark, live module list, FPS and ping, scaled and dimmable. |
| **ClickGUI** | Client | The glass interface itself. |

## ClickGUI

- Glass panels with gradient headers, soft shadows, rounded corners and an accent sweep.
- Drag panels by their header, collapse with right-click or the chevron, scroll long lists.
- **Scale / Panel Width / Glass Opacity / Backdrop Dim / Corner Radius / Panel Spacing** are all live settings.
- Per-setting widgets: switches, sliders, cycling modes and hue pickers.
- Search bar filters modules across every category.
- Right-click a module row, then press a key to bind it. `Esc` clears the bind.
- Hover a module for its description.

Default open key: **Right Shift**. `Esc` or Right Shift closes (the GUI does not pause the game).
**V** toggles Freecam by default; every other module starts unbound. Right-click a row in the GUI to bind it.

## Build

Requires JDK 21.

```bash
./gradlew build
# output: build/libs/auralb-1.0.0.jar
```

GitHub Actions builds every push and uploads the jar as an artifact. Pushing a `v*` tag also publishes a release
with the jar attached.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) for the matching Minecraft version.
2. Drop [Fabric API](https://modrinth.com/mod/fabric-api) and `auralb-1.0.0.jar` into `.minecraft/mods`.
3. Launch the Fabric profile.

Config lives at `.minecraft/config/auralb.json` and is written automatically (debounced, 2s).

## Version

`gradle.properties` is the only place versions live:

```properties
minecraft_version=1.21.4
yarn_mappings=1.21.4+build.8
loader_version=0.16.10
fabric_version=0.114.0+1.21.4
```

To retarget a newer Minecraft build, point `minecraft_version` / `yarn_mappings` / `fabric_version` at the
matching published values and fix any compile drift. `1.26.3` is not a published Minecraft release, loader target or Yarn mapping set, so
this build pins the newest stable surface (`1.21.4`) and declares `>=1.21.4 <1.21.5` in `fabric.mod.json`.
Retargeting is one edit in `gradle.properties` plus whatever the compiler asks for.

## Layout

```
src/main/java/com/auralb/client
├── AuraLB.java              entrypoint, event wiring
├── config/                  JSON config, debounced save
├── module/                  Module base, categories, manager
│   └── modules/             TriggerBot, AutoMine, ESP, StorageESP, Tracer, Fullbright,
│                            Freecam, Nametags, ClickGUI
├── mixin/                   Camera + Mouse hooks for freecam
├── setting/                 bool / number / mode / colour settings
├── ui/                      ClickGuiScreen, Render2D, Theme
└── util/                    colour, animation, rotation, world render, text
```

## Notes

- Rendering uses immediate-mode debug lines/quads with depth disabled for ESP, so boxes draw through walls by
  default (`Through Walls` toggles the dimmer depth-tested pass).
- All loops over world data are bounded by a configurable distance and a per-frame entity cap inherited from
  the client's entity list; chunk scans are cached and refreshed every 20 ticks.
- Module failures are contained per-module so a bad tick never kills the client loop.
- Freecam is driven by three small mixins (`Camera`, `Mouse`, `KeyboardInput`) declared with
  `required: false` and `defaultRequire: 0`, so an unmapped injector degrades to "freecam does nothing"
  instead of crashing the game.
- Config saves on a 2s debounce and again on client shutdown.

MIT licensed. Use it on servers where you are allowed to.
