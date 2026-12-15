# AuraLB

Modern glass-themed Fabric utility client for SMP. Built for **Minecraft 26.3** (unobfuscated, Fabric Loader 0.20.1) with a
one-line version switch for newer drops — see [Version](#version).

![fabric](https://img.shields.io/badge/loader-Fabric-blue) ![mc](https://img.shields.io/badge/minecraft-26.3-green) ![java](https://img.shields.io/badge/java-25-orange)

## Modules

| Module | Category | What it does |
| --- | --- | --- |
| **TriggerBot** | Combat | Attacks the crosshair target on a humanised CPS, gated by a full charge and the target's invulnerability window. |
| **AutoMine** | World | Keeps mining the looked-at block, auto-switches to the best tool, highlights the target. |
| **ItemESP** | Render | Boxes, tracers and stack labels for dropped items. |
| **ESP** | Render | Boxes, fill, health bars and billboard names for players/mobs. |
| **StorageESP** | Render | Highlights chests, shulkers, furnaces, spawners and other containers with per-type colours. |
| **EndPortalESP** | Render | Boxes end portal blocks and frames, splitting empty frames from frames holding an eye, plus an eyes-placed label per portal. |
| **XRay** | Render | Hides every block except the ores and containers you pick. |
| **Fullbright** | Render | Night-vision lightmap override (or vanilla gamma max) so caves are readable. |
| **Freecam** | Render | Camera flight: the view leaves the body and flies, with camera clipping. The body never moves and nothing is sent, so the server sees a standing player. |
| **Chat** | Client | Tags outgoing chat `message \| AuraLB \| ofx` and masks blocked words (`fuck` -> `f*ck`). |
| **Nametags** | Render | Distance-scaled plates with coloured health, distance and optional background. |
| **Tracer** | Render | Lines from the crosshair to tracked entities. |
| **HUD** | Client | Glass watermark, live module list, FPS and ping, scaled and dimmable. |
| **LogGrinder** | World | Baritone-lite tree farm: walks to the nearest tree, chops the trunk bottom-first, picks the drops up, draws the route. |
| **CleanSpace** | World | Mines the blocks around you and previews the ones still in the queue. |
| **SugarcaneFarm** | World | Sends `/rtp`, scans for sugar cane, walks to it, mines it, picks up the drops and repeats. |
| **BoatFly** | Movement | Flies a boat: keys steer horizontally, jump and sneak change height, gravity cancelled. |
| **EntityControl** | Movement | Steers a rideable mount (horse, camel, pig, strider, happy ghast) without a saddle. |
| **EntitySpeed** | Movement | Faster horizontal movement on any ridden entity; height is left to the mount's own physics. |
| **Jesus** | Movement | Walks on water, lava and powder snow; sneak or a long fall dips through the surface. |
| **GlowESP** | Render | Vanilla glow outline on entities through walls, restored exactly on disable. |
| **SpawnerNametags** | Render | Labels every spawner with the mob it spawns, plus distance, boxes and tracers. |
| **TimeChanger** | Render | Sets a custom client-side time of day and restores server time when switched off. |
| **ChunkScanner** | Render | Boxes chunks that changed blocks while you were away, brighter for busy chunks. |
| **SusChunkFinder** | Render | Finds ticking chunks from fully grown bamboo, kelp, cocoa, vines and amethyst. |
| **BetterSusChunk** | Render | Marks chunks whose natural growth never advanced, so nobody has been near. |
| **AmethystBypass** | Render | Boxes amethyst geodes — budding blocks, buds and clusters — with distance labels. |
| **PlayerBypass** | Render | Boxes far chunks that keep changing: the fingerprint of a hidden player. |
| **MediaBaseFinder** | Render | Clusters recorded chunk activity and points at the likely base with a compass bearing. |
| **LegitAutoTool** | World | Auto tool limited to hotbar slots, only while mining, with switch-back delay. |
| **NetheriteFinder** | World | Boxes nether chunk sections that arrive as air at debris depth — anti-xray placeholders. |
| **NameProtect** | Client | Replaces player names in nametags, tab list and chat with stable aliases. |
| **TpMacro** | Client | Sends /tpa or /tpahere to the nearest player on a timer. |
| **CobblestoneMiner** | World | Walks to stone with the same route finder, mines it, collects the cobblestone and digs down when the scan finds nothing. |
| **WalkMiner** | World | AFK tunnel bore: mines the column in front of the player, and jogs sideways around lava (`----___----`) before returning to the same line and heading. |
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

Requires JDK 25 (Minecraft 26.x targets Java 25). The Gradle wrapper pins Gradle 9.8.2 and Loom 1.19.7.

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
minecraft_version=26.3
loader_version=0.20.1
loom_version=1.19.7
fabric_api_version=0.169.0+26.3
```

Minecraft 26.x ships **unobfuscated**, so there are no Yarn mappings and no remapping step: the build uses the
`net.fabricmc.fabric-loom` plugin with plain `implementation` dependencies. To retarget a newer drop, point
`minecraft_version` / `fabric_api_version` at the matching published values (and bump `loader_version` if needed),
then fix any compile drift. `fabric.mod.json` declares `>=26.3 <26.4` and Java 25.

26.x render details this port handles:

- World drawing goes through `LevelExtractionEvents` / `LevelRenderEvents` plus `StagedVertexBuffer` and custom
  `RenderPipeline`s; the old immediate-mode buffer path no longer exists. Through-walls ESP uses a pipeline with
  depth testing disabled.
- HUD overlays register through `HudElementRegistry`; nametags are projected from world space and drawn in the HUD
  pass with a rounded glass background.
- Screens draw with `GuiGraphicsExtractor` (`extractRenderState`) and SDL-based input events (`KeyEvent`,
  `MouseButtonEvent`, `CharacterEvent`); GLFW and `DrawContext` are gone.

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
- Freecam is client-side only: `Camera.update` is wrapped, the camera entity is moved onto the free point
  for the length of the call and put back at the return, so the frustum, fog probe and eye point are all
  built for the free camera while the body stays put. Nothing about the player position or the movement
  packet is touched, and `KeyboardInput` is zeroed while it flies, so the body cannot walk either.
- ESP uses `RenderTypes.debugFilledBox()` for the depth-tested pass and `RenderTypes.debugQuads()` for the
  through-walls pass; 26.3 made the custom pipeline registration private, so the vanilla debug types are used
  directly.
- Config saves on a 2s debounce and again on client shutdown.

MIT licensed. Use it on servers where you are allowed to.
