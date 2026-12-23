# Sky Overlays

Animated skies for Minecraft. Type **/skyoverlay** to pick one.

| Minecraft | Folder | Needs |
| --- | --- | --- |
| 26.3 | [`fabric-26.3`](fabric-26.3) | Fabric Loader, Fabric API (Mod Menu is optional) |
| 1.8.9 | [`forge-1.8.9`](forge-1.8.9) | Forge (works with OptiFine) |

Each version has its own [release](https://github.com/BestCapybara/SkyOverlays/releases). Both are client-side only.

![All skies](docs/skies.jpg)

- **Skies:** Flow, Nebula, Aurora, Galaxy, Meteors, Silk, Inferno, Tides, Clouds, Sunset, Storm, Plasma, Crystal, Embers, Kaleidoscope, Contours, Marble, Eclipse and Spiral
- **Themes:** 98 color themes, some of which change over time, or let each sky use its own
- **Custom colors:** pick them with a color picker or type a hex code, then save them as a preset under any name
- **Player:** paint your own cape, armor and player model with the same animated sky, or with another sky and theme. Works without owning a cape, and only you see it.
- **Hand chams:** paint your first-person hand and whatever it holds, with an outline and glow. It matches the sky or uses its own sky and theme, with sliders for the pattern, swirl, speed, fill, item detail, outline and glow.
- **Options:** opacity, brightness, speed, detail, stars, quality, blend mode, fog tint, sun and moon, clouds, and which dimensions to cover
- **Favorites:** star a sky, theme or preset and it moves to the top of its list
- **Menu:** a modern look, or a Minecraft look (Options → Menu). Drag it by the top bar, change its size in Options, and it reopens where you left it.

![The menu](docs/menu.jpg)

Under Controls → Sky Overlays you can bind keys for on/off and next sky. Settings are saved in `config/skyoverlays.json`.

On 1.8.9 the overlay steps aside while an OptiFine shader pack is on, because the pack draws its own sky.

## Build

Each folder is its own Gradle project. The code, shaders and fonts both mods use are in `common`.

- `cd fabric-26.3 && ./gradlew build` (Gradle downloads a Java 25 JDK if there is none)
- `cd forge-1.8.9 && ./gradlew build` (run Gradle with Java 17 or 21; it also needs a Java 8 JDK)

The jars end up in `build/libs`. On 1.8.9, use the one without `-dev`.

### Tests

Both tests open a real client, click through the menu, check every sky and save screenshots.

- 26.3: `./gradlew runClientGameTest`. Add `-PgraphicsBackend=vulkan`, `-PtestPart=skies|menus|player|hand`, or `-PtestMods=<folder>` to test next to other mods.
- 1.8.9: `./gradlew build -PclientTest` makes a jar that runs the test by itself and then quits. Do not share that jar.

## Add a sky or theme

- **Sky:** write a function in `common/shaders/skies.glsl` and add it to the end of the `STYLE` list there, then add an entry at the same position in `SkyStyle.java`. Shared shaders have to stay within GLSL 1.20.
- **Theme:** add a line to `Themes.java`.

## Credits

- Flow follows the look of OpenNebula's main menu, which uses [GradientFlow by hahnzhu](https://www.shadertoy.com/view/wdyczG) (CC BY-NC-SA 3.0). The code here is a new 3D version of the same idea; keep this credit and treat Flow as non-commercial.
- Many of the theme colors come from the OpenB4 client.
- The hand chams were inspired by OpenNebula's.
- The menu font is [Inter](https://github.com/rsms/inter), under the [SIL Open Font License](common/fonts/OFL.txt).
