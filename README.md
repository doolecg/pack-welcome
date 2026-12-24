# Pack Welcome

A welcome screen for a modpack. Build it in game with the editor, or write it in one config file. Players see it once, and again after each pack update when you change the version.

- A card in your pack's colour with a title, coloured text, your logo and a background picture. It slides in, and the logo floats a little.
- Or the classic style: plain text over the game's own background, without pictures.
- `&` colour codes in the title, the text and the button labels. Long lines wrap and long texts scroll.
- Up to 6 link buttons, three to a row. The game asks the player before it opens the browser.
- Opens over the title screen at launch, or the first time the player is in a world.
- Shows once per `version`: change it in a pack update and everyone sees the screen once more.
- An editor in the mods list, with a live preview.
- Client-side only: nothing needed on the server and no other mods needed. On Fabric, the button that opens the editor needs Mod Menu.

This source builds the NeoForge and Fabric jars for Minecraft 26.4.1.

## For pack authors

1. Add the jar to your pack and start the game once. It writes `config/packwelcome.json` with an example.
2. Open the mods list, pick Pack Welcome and press Config.
3. Change what you like and press Save.
4. Ship `config/packwelcome.json` and the `config/packwelcome/` folder with your pack. Do not ship `config/packwelcome-seen.json`: it holds the version the player last closed, so your players would not see the screen.

## The editor

The preview is on the left. Click a part of it to jump to its setting. The settings are on the right, in four tabs:

- **Look**: style, colour, logo and its height, background, animation. Drop `.png` files on the window to copy them into the image folder: a wide picture becomes the background, anything else the logo. Scroll over the logo in the preview to resize it.
- **Text**: the title and the text, with a row of colour codes to click.
- **Buttons**: add, move and remove link buttons, and name the close button.
- **When**: on or off, title screen or world, once per version or every launch, and the version. "Show it again on this PC" forgets that you closed the screen.

Test opens the screen full size, Revert goes back to the last save, Save (or Ctrl+S) writes the file. Done asks first if there are unsaved changes. Below the preview the editor lists any setting it cannot use.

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

## Building

Needs JDK 25. The mod, Minecraft and NeoForge versions are set in `gradle.properties`, the Fabric ones in `ports/26.4.1-fabric/gradle.properties`.

    ./gradlew build
    ./gradlew -p ports/26.4.1-fabric build

The jars are written to `build/libs` and `ports/26.4.1-fabric/build/libs`.
