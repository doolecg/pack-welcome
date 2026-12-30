<h1 align="center"><a href="https://www.curseforge.com/minecraft/mc-mods/pack-welcome"><img src="media/banner.png" alt="Pack Welcome"></a></h1>

<p align="center">For modpack authors. Greet players with your pack's own screen, built in game.</p>

<p align="center">
<a href="https://www.curseforge.com/minecraft/mc-mods/pack-welcome"><img src="https://img.shields.io/curseforge/dt/1855777?style=flat-square&label=downloads&labelColor=0f1113&color=2F9FD0" alt="Downloads on CurseForge"></a>
<a href="https://www.curseforge.com/minecraft/mc-mods/pack-welcome/files"><img src="https://img.shields.io/badge/Minecraft-26.4.1-2F9FD0?style=flat-square&labelColor=0f1113" alt="Minecraft 26.4.1"></a>
<a href="LICENSE"><img src="https://img.shields.io/badge/licence-MIT-2F9FD0?style=flat-square&labelColor=0f1113" alt="MIT licence"></a>
<a href="https://discord.gg/2vVK69Byt2"><img src="https://img.shields.io/badge/Discord-join-2F9FD0?style=flat-square&labelColor=0f1113" alt="Join the Discord"></a>
</p>

## What you get

- A card in your pack's colour with your logo, a background picture, coloured text and up to 6 link buttons.
- It opens over the title screen, or the first time the player is in a world.
- Players see it once. Change `version` in a pack update and everyone sees it once more.
- The game asks the player before a link opens the browser.
- A classic style too: plain text over the game's own background.

## The editor

Open the mods list, pick Pack Welcome and press Config. The preview is live: click a part of it to jump to its setting.

<table>
<tr>
<td width="50%"><img src="media/editor-look.png" alt="Look tab"></td>
<td width="50%"><img src="media/editor-text.png" alt="Text tab"></td>
</tr>
<tr>
<td><b>Look</b>: style, colour, logo, background, animation. Drop <code>.png</code> files on the window to add them.</td>
<td><b>Text</b>: the title and the text, with colour codes to click.</td>
</tr>
</table>

<table>
<tr>
<td width="50%"><img src="media/editor-buttons.png" alt="Buttons tab"></td>
<td width="50%"><img src="media/editor-when.png" alt="When tab"></td>
</tr>
<tr>
<td><b>Buttons</b>: add, move and remove link buttons, and name the close button.</td>
<td><b>When</b>: title screen or world, once per version or every launch.</td>
</tr>
</table>

Test opens the screen full size, Revert goes back to the last save, Save (or Ctrl+S) writes the file. Done asks first if there are unsaved changes. Below the preview the editor lists any setting it cannot use.

## Put it in your pack

1. Add the jar to your pack and start the game once. It writes `config/packwelcome.json` with an example.
2. Open the mods list, pick Pack Welcome and press Config.
3. Change what you like and press Save.
4. Ship `config/packwelcome.json` and the `config/packwelcome/` folder with your pack. Do not ship `config/packwelcome-seen.json`: it holds the version the player last closed, so your players would not see the screen.

## Config

The settings are in `config/packwelcome.json`. The editor's changes apply when you save; after editing the file by hand, restart the game. A value the mod cannot use is ignored, with a line in the log, and the default is used instead. If the file itself cannot be read, the screen stays off.

| Option | Default | What it does |
| --- | --- | --- |
| `enabled` | `true` | Master switch. |
| `showOn` | `"title"` | `"title"`: over the title screen at launch. `"world"`: the first time the player is in a world with no other screen open. |
| `title` | an example | Heading at the top, up to 200 characters. `""` for none. |
| `lines` | an example | The text, one string per line: up to 400 lines of 1000 characters. `""` is an empty line. |
| `buttons` | one example | Up to 6 link buttons, each with a `label` (up to 40 characters) and a `url` that starts with `http://` or `https://`. |
| `closeLabel` | `"Continue"` | Text of the close button, up to 40 characters. Esc closes the screen too. |
| `version` | `"1"` | Change it to show the screen to everyone once more. |
| `showEveryTime` | `false` | `true` shows the screen on every launch. |
| `style` | `"modern"` | `"modern"`: the card. `"classic"`: plain text, without the pictures, the colour and the animation. |
| `accentColor` | `"#FFAA00"` | Colour (`#RRGGBB`) of the card's edges and the line under the title. |
| `logo` | `""` | A `.png` file in `config/packwelcome/`, shown at the top of the card. `""` for none. |
| `logoHeight` | `64` | Tallest the logo is drawn, in GUI pixels, from 16 to 256. It also shrinks to fit the card and a quarter of the window. |
| `background` | `""` | A `.png` file in `config/packwelcome/` that fills the screen behind the card, cropped to fit. `""` for the game's own background. |
| `animate` | `true` | The card slides in and the logo floats. |

Colour codes: `&0` to `&9` and `&a` to `&f` for colours, `&l` bold, `&o` italic, `&n` underline, `&m` strikethrough, `&k` obfuscated, `&r` reset. `&&` is a plain `&`. In the text, a colour stops at the end of its line.

Pictures have to be PNG files of at most 4096x4096 pixels and 8 MB. File names can use letters, digits, `_`, `-` and `.`. A picture that is missing or broken is left out, with a line in the log.

## Download

Get it from [CurseForge](https://www.curseforge.com/minecraft/mc-mods/pack-welcome/files). It is client-side only. On Fabric, the button that opens the editor needs [Mod Menu](https://modrinth.com/mod/modmenu).

| Minecraft | Fabric | NeoForge | Forge |
| --- | :---: | :---: | :---: |
| 26.4.1 | Yes | Yes | |
| 26.4 | Yes | Yes | |
| 26.3 | Yes | Yes | Yes |
| 26.2 | Yes | Yes | Yes |
| 26.1.2 | Yes | Yes | Yes |
| 1.21.1 | Yes | Yes | Yes |

This repository holds the source of the 26.4.1 jars, version 1.0.1.

## Building

Needs JDK 25. The mod, Minecraft and NeoForge versions are set in `gradle.properties`, the Fabric ones in `ports/26.4.1-fabric/gradle.properties`.

    ./gradlew build
    ./gradlew -p ports/26.4.1-fabric build

The jars are written to `build/libs` and `ports/26.4.1-fabric/build/libs`.

## Licence

[MIT](LICENSE). Use it in any modpack.
