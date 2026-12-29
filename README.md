# NetherPath

Draw a path in the Nether. Click a few points, watch the preview, press Build. The path becomes normal blocks: bridges over lava, tunnels through netherrack, ruins, bones, fungi, magma, glowstone and soul lanterns beside it.

![NetherPath building a bridge over lava in the Nether](media/netherpath.gif)

Built and tested in game on Minecraft 26.4.1 with the Fabulously Optimized profile (Fabric API 0.169.4, Sodium, Iris). The planner, builder and undo were also run on real Fabric dedicated servers for 26.3, 1.21.11 and 1.21.1, and the server plugin was run on real Paper servers 1.20.1, 1.21.8, 1.21.11 and 26.4.1.

## Downloads

Each version has its own GitHub Release. Pick the file for your game or server.

| File | Game / server | Requirements | Release |
| --- | --- | --- | --- |
| `NetherPath-Fabric-1.0.0-mc26.4.1.jar` | Fabric mod, Minecraft 26.4.1 | Fabric Loader 0.19+, Fabric API 0.170.1+26.4.1 (0.169.4+26.4 also works), Java 25 | [v1.0.0-fabric-26.4.1](https://github.com/chiragwastaken/NetherPath/releases/tag/v1.0.0-fabric-26.4.1) |
| `NetherPath-Fabric-1.0.0-mc26.3.jar` | Fabric mod, Minecraft 26.3 | Fabric Loader 0.19+, Fabric API 0.170.0+26.3, Java 25 | [v1.0.0-fabric-26.3](https://github.com/chiragwastaken/NetherPath/releases/tag/v1.0.0-fabric-26.3) |
| `NetherPath-Fabric-1.0.0-mc1.21.11.jar` | Fabric mod, Minecraft 1.21.11 | Fabric Loader 0.19+, Fabric API 0.141.7+1.21.11, Java 21+ | [v1.0.0-fabric-1.21.11](https://github.com/chiragwastaken/NetherPath/releases/tag/v1.0.0-fabric-1.21.11) |
| `NetherPath-Fabric-1.0.0-mc1.21.1.jar` | Fabric mod, Minecraft 1.21.1 | Fabric Loader 0.16+, Fabric API 0.116.19+1.21.1, Java 21 | [v1.0.0-fabric-1.21.1](https://github.com/chiragwastaken/NetherPath/releases/tag/v1.0.0-fabric-1.21.1) |
| `NetherPath-Plugin-1.0.0.jar` | Paper / Spigot plugin, one jar for 1.20+ | Java 17+ | [v1.0.0-plugin](https://github.com/chiragwastaken/NetherPath/releases/tag/v1.0.0-plugin) |

## Screenshots

The menu, the live preview and the built paths, all taken in game on Minecraft 26.4.1.

| | |
| --- | --- |
| ![Menu with styles, sliders and toggles](media/menu.png) | ![Ghost preview over a lava canyon](media/preview.png) |
| The menu: 9 styles, sliders for Width, Curves, Decoration, Edges and Lights, bridge type, Tunnel, Join, Shuffle, Build, Undo and Clear. The ghost preview stays visible behind it. | Live preview: translucent ghost blocks, path line between the points and the info panel showing length, lava crossings and block count. |
| ![Nether Fortress path built on the crimson island](media/nether-fortress.png) | ![Nether Fortress bridge seen from the canyon below](media/nether-fortress-bridge.png) |
| Nether Fortress: nether brick path with crimson roots and glowstone lights on the island. | The bridge arches over the canyon with nether brick stairs, fences and a pillar through the lava. |
| ![Warped Forest path built on the island](media/warped-forest.png) | ![Warped Forest bridge from below](media/warped-forest-bridge.png) |
| Warped Forest style: warped nylium and planks, soul lanterns and glowstone. | The same crossing rebuilt as a warped plank boardwalk, with fence rails on both sides. |

## Fabric mod

Put the jar for your Minecraft version into `mods/` on the client and on the server (or just into your singleplayer `mods/` folder). Fabric API is required.

1. Get the Nether Wand: `/netherpath wand`, the Tools and Utilities creative tab, or craft it (shapeless: blaze rod + netherrack + gold ingot).
2. Hold the wand and right-click the ground to add points. Left-click removes the last or hovered point. Hold right-click on a point to drag it. Sneak + right-click opens the menu.
3. Choose a style and settings, press BUILD PATH. Undo last path is in the menu.

Preview by version:

- 26.4.1 and 26.3: translucent orange ghost blocks for the whole plan, an orange line through the path, white point markers and the HUD info panel.
- 1.21.11 and 1.21.1: a flame trail along the planned line, soul fire rings on the points and end rod sparks at lights, plus the same HUD panel and menu. The whole UI and the server side are the same.

Commands (need creative mode and operator rights, or cheats in your own world):

```
/netherpath wand | help | add <x> <y> <z> | style <id> | width <1-9> | curves <0-100>
/netherpath decor <0-100> | edges <0-100> | lights <0-100>
/netherpath bridge <auto|nether_brick|blackstone|obsidian|boardwalk>
/netherpath tunnel <true|false> | join <true|false> | shuffle | clear | status
/netherpath build | undo | verify | blocks [style]
```

Settings are remembered in `config/netherpath.json`.

## Paper / Spigot plugin

Put `NetherPath-Plugin-1.0.0.jar` into `plugins/`. Permission: `netherpath.use` (default: op). The same jar runs on 1.20 through 1.21.x and 26.x.

- `/netherpath wand` gives a blaze-rod Nether Wand. Right-click a block adds a point, left-click a block removes the last point, sneak + right-click opens a chest menu with the same controls as the mod (9 styles, sliders, bridge, tunnel, join, shuffle, build, undo, clear).
- A 5-line hologram of invisible marker armor stands floats over the last point or the build, showing style, width, length, planned block count, lava crossings and build progress. A flame particle trail runs along the preview.
- `/netherpath verify` checks the last build against the live world and reports the last undo result. `/netherpath blocks [style]` lists every block.

```
/netherpath help | wand | menu | here | add <x> <y> <z> | remove | clear
/netherpath style <id> | width <1-9> | curves <0-100> | decor <0-100> | edges <0-100> | lights <0-100>
/netherpath bridge <auto|nether_brick|blackstone|obsidian|boardwalk>
/netherpath tunnel <true|false> | join <true|false> | shuffle | status | preview
/netherpath build | undo | verify | blocks [style] | world <name>
```

`world <name>` is for the console. `config.yml` has `holograms`, `preview-particles` and `step-ticks`.

## Styles and blocks

All 9 styles exist in every mod version and in the plugin. `/netherpath blocks <style>` prints the same lists in game.

1. **nether_brick - Nether Fortress** (icon nether_bricks): nether_bricks, cracked_nether_bricks, chiseled_nether_bricks, red_nether_bricks, nether_brick_stairs, nether_brick_fence, glowstone, netherrack, crimson_nylium, crimson_roots, nether_sprouts, blackstone, gilded_blackstone, basalt, magma_block, bone_block, crying_obsidian, obsidian
2. **crimson - Crimson Grove** (icon crimson_nylium): crimson_nylium, netherrack, crimson_planks, nether_wart_block, crimson_stairs, crimson_fence, shroomlight, crimson_roots, crimson_fungus, nether_sprouts, crimson_stem, blackstone, gilded_blackstone, basalt, magma_block, glowstone, bone_block, crying_obsidian, obsidian
3. **warped - Warped Forest** (icon warped_nylium): warped_nylium, netherrack, warped_planks, warped_wart_block, warped_stairs, warped_fence, soul_lantern, warped_roots, warped_fungus, nether_sprouts, warped_stem, blackstone, gilded_blackstone, basalt, magma_block, glowstone, bone_block, crying_obsidian, obsidian
4. **soul - Soul Valley** (icon soul_soil): soul_soil, basalt, soul_sand, bone_block, polished_blackstone_stairs, polished_blackstone_wall, polished_blackstone, soul_lantern, blackstone, gilded_blackstone, magma_block, glowstone, crying_obsidian, obsidian, netherrack
5. **basalt - Basalt Delta** (icon basalt): basalt, smooth_basalt, blackstone, polished_basalt, polished_blackstone_stairs, polished_blackstone_wall, polished_blackstone, glowstone, netherrack, gilded_blackstone, magma_block, bone_block, crying_obsidian, obsidian
6. **blackstone - Blackstone Keep** (icon polished_blackstone_bricks): polished_blackstone_bricks, polished_blackstone, chiseled_polished_blackstone, cracked_polished_blackstone_bricks, blackstone, gilded_blackstone, polished_blackstone_brick_stairs, polished_blackstone_brick_wall, soul_lantern, crimson_nylium, crimson_roots, netherrack, basalt, magma_block, glowstone, bone_block, crying_obsidian, obsidian
7. **bastion - Bastion Vault** (icon gold_block): polished_blackstone_bricks, cracked_polished_blackstone_bricks, chiseled_polished_blackstone, gilded_blackstone, ancient_debris, gold_block, polished_blackstone_brick_stairs, polished_blackstone_brick_wall, soul_lantern, blackstone, crimson_nylium, crimson_roots, netherrack, basalt, magma_block, glowstone, bone_block, crying_obsidian, obsidian
8. **bridge - Obsidian Crossing** (icon crying_obsidian): obsidian, crying_obsidian, polished_blackstone_bricks, blackstone, polished_blackstone_brick_stairs, polished_blackstone_wall, polished_blackstone, glowstone, crimson_nylium, netherrack, gilded_blackstone, basalt, magma_block, bone_block
9. **quartz - Quartz Quarry** (icon nether_quartz_ore): netherrack, nether_quartz_ore, nether_gold_ore, smooth_quartz, quartz_bricks, polished_blackstone, smooth_quartz_stairs, polished_blackstone_wall, quartz_block, glowstone, blackstone, gilded_blackstone, basalt, magma_block, bone_block, crying_obsidian, obsidian

Bridge variants: auto (the style's own bridge), nether_brick, blackstone, obsidian, boardwalk (crimson or warped planks with matching fences and stems). No fire, soul fire, lava or soul sand is ever placed in the centre lane.

## Project layout and tests

```
fabric-26.4.1/   Fabric mod for Minecraft 26.4.1 (Java 25)
fabric-26.3/     Fabric mod for Minecraft 26.3 (Java 25)
fabric-1.21.11/  Fabric mod for Minecraft 1.21.11 (Java 21)
fabric-1.21.1/   Fabric mod for Minecraft 1.21.1 (Java 21)
paper-plugin/    Paper / Spigot plugin for 1.20+ (Java 17)
media/           GIF and screenshots
```

Each project is a Gradle build with JUnit tests. Run `./gradlew build` in any folder (on Windows `gradlew.bat build`). GitHub Actions builds and tests all five projects on every push.

What the tests cover:

- 10 planner tests per Fabric version against the real block classes of that Minecraft version: walkable flat floor, lava bridge with rails and pillars through lava, boardwalk and blackstone variants, tunnel carving with ceiling light, stairs on slopes, join on and off, style-only blocks, deterministic seeds, connected 9-wide wild curved path, length limits.
- 12 planner tests for the plugin, including a check that every block of every style exists as a real 1.20.1 block.
- Real server runs: Fabric 26.4.1 (also 26.3, 1.21.11 and 1.21.1) on a dedicated server built and undid flat paths, a 165 block lava bridge (17 bridge rows) and reported 0 differing blocks. Paper 1.20.1, 1.21.8, 1.21.11 and 26.4.1 built and undid a 67 block overworld path and Nether lava bridges (232-233 blocks, 25 lava rows), with the hologram count going 0 -> 5 -> 0.
- Interactive client test on 26.4.1: wand points, drag, ghost preview, menu clicks, sliders, style change, Build, Undo, message toasts, all used for the screenshots above.

Not interactively clicked in a graphical client: the plugin chest menu and wand listeners (no second client was joined to a test server) and the 1.21.x/26.3 Fabric clients (their server sides, planners and tests were run, and 26.4.1 shares the same code paths for input and menu with 26.3).

## License

MIT. See [LICENSE](LICENSE).
