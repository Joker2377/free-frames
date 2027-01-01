<img src="src/main/resources/assets/freeframes/icon.png" width="96" align="right" alt="">

# Free Frames

**Free Frames** is a Fabric mod that gives your game a free frame boost: more FPS, steadier frames and faster loading, while the world looks the same.

![The same crowd with Sodium and with Sodium and Free Frames, with FPS and frame times](.github/demo.webp)

## What it does

### Players, mobs and items

Minecraft rebuilds the shape of every player, mob, armor piece and held item on every frame. Free Frames builds each shape once, as a *mesh* on the graphics card. After that it only sends the *pose*, and copies of the same shape are drawn together. This is where most of the FPS comes from.

### Steady frames

While the game waits for the graphics card, the driver puts it to sleep and sometimes wakes it late. You feel that as small hitches when you turn. Free Frames watches for the finished frame itself, so the next one starts on time.

### World and HUD

The **scoreboard** remembers its text layout and only redoes the lines that change.

Every tick, Minecraft tests over a thousand blocks around you for **ambient particles and sounds**. Free Frames remembers which blocks can have any and skips the rest.

When other **players and mobs** move, Minecraft searches for blocks in their way even when the answer changes nothing. Free Frames skips that search.

### Loading

While the game starts, blocks with the same shape are checked once instead of one by one. When textures are arranged into one large image, gaps that are too small are skipped.

Zipped **resource packs** get an index, so files are found without searching the whole archive, and reloads run while you keep playing. **Fonts and translations** are prepared on other CPU cores. Changing the **language** loads only the text.

**Loading screens** share one design and fade into the world once the terrain in view is ready.

## How much it helps

| Installed mods | Average FPS | 1% low |
| :--- | :---: | :---: |
| None | 516 → **1000** | 300 → **493** |
| [Sodium](https://modrinth.com/mod/sodium) | 623 → **1117** | 343 → **558** |
| Sodium, [Polydium](https://modrinth.com/mod/polydium) | 900 → **1572** | 454 → **674** |
| Sodium, Polydium, [Ixeris](https://modrinth.com/mod/ixeris) | 1227 → **2491** | 595 → **957** |

Without → **with Free Frames 0.5.0**, median of three runs. 60 armored players around you while you turn with a 1000 Hz mouse. Minecraft 26.2 with Vulkan, 1920×1080, Ryzen 7 7700, RTX 4060 Ti.

## Installing

Install [Fabric Loader](https://fabricmc.net/use/installer/), then put the file for your Minecraft version from [Releases](https://github.com/Joker2377/free-frames/releases) into your `mods` folder, together with [Fabric API](https://modrinth.com/mod/fabric-api).

Everything is on from the start. To change something, open the video settings of Sodium, use Mod Menu, or type `/freeframes`.

## Supported versions

| | 26.2 | 26.3 | 26.4 | 26.4.1 |
| --- | :---: | :---: | :---: | :---: |
| Players, mobs and items | ✓ | ✓ | ✓ | ✓ |
| Steady frames | ✓ | ✓ | ✓ | ✓ |
| World and HUD | ✓ | ✓ | ✓ | ✓ |
| Loading | ✓ | ✓ | ✓ | ✓ |
| Fabric Loader, or newer | 0.19.5 | 0.20.1 | 0.20.1 | 0.20.1 |
| Fabric API, or newer | 0.152.1 | 0.160.5 | 0.169.2 | 0.169.5 |

## Good to know

- The speedup for players, mobs and items pauses while a shader pack is on.
- *Steady frames* needs Vulkan, VSync off and unlimited FPS. It keeps one CPU core busy, so turn it off on a laptop. When the graphics card is the slowest part, it can add about 1 ms of input delay.
- The lighter movement of other players is for 26.2 only, because the game already does it from 26.3.
- When another mod changes the same part of the game, that part is left to it. The settings show which mod it is.
- Speed has been measured on Windows with an NVIDIA card only.

## Feedback

Free Frames is in beta and has not been widely tested across different mods and devices yet. Your feedback helps, also when everything works. Pick a form, fill it in and press *Create*. It is posted as a public issue on GitHub, so you need a free GitHub account.

| | Form |
| :--- | :--- |
| Something breaks, looks wrong or runs slower | [Report a bug](https://github.com/Joker2377/free-frames/issues/new?template=bug_report.yml) |
| It works, and you want to tell us about your computer | [Report your device](https://github.com/Joker2377/free-frames/issues/new?template=device_report.yml) |

Device reports are most useful from AMD and Intel graphics cards, laptops, Linux and macOS.

For a bug, have these ready:

- what happened and how to make it happen again
- whether it is gone after you choose the *All off* preset in `/freeframes` and restart the game
- your versions of Minecraft and Free Frames, and whether you use Vulkan or OpenGL
- your system, graphics card and other mods
- `logs/latest.log`, and the crash report if there is one

## Building

With JDK 25 and Python 3, run `python tools/build.py 26.2`. The jar ends up in `dist`.

## License

[Apache License 2.0](LICENSE). You may use, change and share Free Frames, including in modpacks. When you share it, keep the license and the [NOTICE](NOTICE) that credits this project.
