<h1 align="center">
  Tapestry: HUD Editor for Hypixel SkyBlock
</h1>

<div align="center">

[![Discord](https://img.shields.io/discord/1163913835514699886?label=discord&color=9089DA&logo=discord&style=for-the-badge)](https://discord.gg/QvM6b9jsJD)
</div>

## What it does

Tapestry puts your whole HUD into one editor. Move, scale, group and style the Minecraft HUD, your SkyBlock stats, the scoreboard, the tab list, the chat and more, all with live preview. It runs on Minecraft 26.2, 26.3, 26.4 and 26.4.1 with Fabric.

Open the editor with `/tapestry`. Nothing changes on your screen until you turn something on. New here? The [guide](GUIDE.md) explains everything step by step.

---

## Table of Contents

- [Installation](#installation)
- [Features](#features)
  - [Editor](#editor)
  - [SkyBlock](#skyblock)
  - [Minecraft](#minecraft)
  - [Spotify](#spotify)
  - [Twitch Chat](#twitch-chat)
  - [More Elements](#more-elements)
  - [Own Files](#own-files)
  - [Profiles and Sharing](#profiles-and-sharing)
- [Commands](#commands)
- [Keys in the Editor](#keys-in-the-editor)
- [Keybinds](#keybinds)
- [Configuration](#configuration)
- [Connections](#connections)
- [For Other Mods](#for-other-mods)
- [Support](#support)

---

## Installation

### Prerequisites

* **Fabric API**: [Download from Modrinth](https://modrinth.com/mod/fabric-api)
* **Fabric Language Kotlin**: Tapestry is written in Kotlin. [Download from Modrinth](https://modrinth.com/mod/fabric-language-kotlin)
* **Mod Menu** (optional): opens the editor from the mod list. [Download from Modrinth](https://modrinth.com/mod/modmenu)

WeaveUI is bundled with the Tapestry jar. SBO is not needed. When it is installed, its overlays show up in the same editor.

### Step-by-Step Installation

1. **Install Dependencies**
   - Download **Fabric API** and **Fabric Language Kotlin** for your Minecraft version
   - Place the `.jar` files in your `mods` folder

2. **Install Tapestry**
   - Download from [Modrinth](https://modrinth.com/mod/tapestry-skyblockoverhaul) or the [Releases](https://github.com/SkyblockOverhaul/Tapestry/releases)

3. **Launch the Game**
   - Join SkyBlock and open the editor with `/tapestry`

---

## Features

### Editor

| Feature | Description |
|---------|-------------|
| **Move and Scale** | Drag every element, scale it from 50 % to 500 %, lock or hide it |
| **Select several** | Drag an area over elements and move all of them at once |
| **Snapping** | Elements stick to each other, to the screen center and to equal gaps, with an optional grid |
| **Groups** | Elements that snap together stay together and move as one |
| **Layers** | Choose which element lies on top where two overlap |
| **Undo and Redo** | Every step can be taken back |
| **Styles** | Colors, fonts, sizes, corners, outlines, text shadows and text outlines, images and moving RGB colors for each part of an element |
| **Peek** | Hold a key to show an element or press it to toggle visibility. Each element has its own shortcut |
| **Copy Style** | Copies the look of one element to others |
| **Own Places** | An element can have another place while the chat or the inventory is open |
| **Islands** | An element can show only on the islands you choose, or everywhere except there |
| **Tour** | Shows the basics the first time you open the editor, later again from the help |
| **Simple Mode** | Shows only the settings most people need |
| **Search** | Finds features, elements and single settings |

### SkyBlock

| Feature | Description |
|---------|-------------|
| **Stats** | Health, Mana, Overflow Mana and Vitality as bars or numbers, health also as hearts, and Defense as a number. Health can also show your Effective Health. Skill XP and Rift time get elements of their own |
| **Scoreboard** | Order, hide and color every section, with short numbers and extra lines like bank, party, soulflow or mayor. Takes over your settings from Custom Scoreboard |
| **Tab List** | Players and widgets as cards, sorted by level or name |
| **Pet** | Your active pet with its level, XP bar, held item and Exp Share pets, also with overflow levels. Open the Pets menu once so Tapestry knows your pets |
| **Equipment** | Necklace, cloak, belt and gloves. Open `/equipment` or `/stats` once so Tapestry knows them |

### Minecraft

| Feature | Description |
|---------|-------------|
| **Hotbar** | Own slots, frame and highlight |
| **Experience Bar and Level** | Own bar with label and icon, the level in an own font |
| **Chat** | Own font and width, a movable input, stacked repeats, search with Ctrl+F, copy with right click, slide animations |
| **Crosshair** | Own shape, color and size |
| **Held Item Name, Action Bar Text** | Own font and color |
| **Armor, Inventory** | The pieces you wear and your inventory rows on the HUD |
| **Minecraft Font** | Inter or your own font for all texts of Minecraft, with an option for the fonts of other mods |

### Spotify

| Feature | Description |
|---------|-------------|
| **Now Playing** | Song, artist, cover and progress of the Spotify desktop app, without a login |
| **Controls** | Play, pause, skip, seek, shuffle, repeat and a volume ring while the chat is open, or with keybinds |

It works on Windows and Linux. On Linux the volume needs `pactl`.

### Twitch Chat

| Feature | Description |
|---------|-------------|
| **Stream Chat** | Shows a Twitch chat inside the Minecraft chat or in a frame of its own, without a login |
| **Emotes and Badges** | Twitch and 7TV emotes, badges and shared chat |
| **Sound** | Plays a sound for new messages if you want |

### More Elements

| Feature | Description |
|---------|-------------|
| **Text** | Your own text with values like `{purse}`, `{area}`, `{pet}`, `{fps}`, `{ping}` or `{tps}`, and with color codes like `&a` or `&l` |
| **Frame** | A free box behind other elements, up to the size of the screen |
| **Tab Widget** | One widget of the tab list as an element of its own |
| **Hidden Messages** | Leaves out chat messages you do not want to see. Shift + right click a message or write a pattern |

### Own Files

Drop files onto the editor or put them into the folders below `config/tapestry/`.

| Type | Formats |
|------|---------|
| **Images** | PNG, APNG, GIF, JPEG, BMP, TGA, WebP, SVG |
| **Fonts** | TTF, OTF |
| **Sounds** | MP3, OGG, WAV |

### Profiles and Sharing

| Feature | Description |
|---------|-------------|
| **Layout Profiles** | Several layouts per account, also one that loads by itself on an island |
| **Share** | Send a layout to a friend as a code or a ZIP with its images and fonts |
| **Ready Looks** | Start with Minimal or Classic (close to Minecraft) instead of an empty layout |
| **Backup** | Keeps the last working layout and offers to restore it when the file is damaged |

---

## Commands

| Command | Description |
|---------|-------------|
| `/tapestry` | Open the editor |
| `/tapestry profile use <name>` | Switch to a layout profile |
| `/tapestry profile new <name>` | Create a profile from the current layout |
| `/tapestry debug spotify` | Record what the Spotify widget does. The second time it copies a report for a bug report |

---

## Keys in the Editor

| Key | Description |
|-----|-------------|
| **G**, **S**, **L**, **B** | Turn grid, snapping, linking or blur on and off |
| **H** | Open the help |
| **Arrow keys** | Move the selected element |
| **+** / **-** | Scale the selected element |
| **Delete** | Hide the selected element |
| **Ctrl+Z** / **Ctrl+Y** | Undo and redo |
| **Alt** while dragging | Place an element freely |
| **Esc** | Save and close |

---

## Keybinds

Open **Tapestry settings → Keybinds** or click **Keybinds** on the Spotify widget. Click a shortcut and press a key or mouse button. Esc clears it. An amber key also has another use. Hover to see the conflicts.

| Keybind | Description |
|---------|-------------|
| **Show or hide scoreboard** | Toggle the custom scoreboard |
| **Element visibility** | Set **Hold** or **Toggle** under **Shows** on each element |
| **Play/Pause**, **Next**, **Previous** | Control the song |
| **Forward**, **Back** | Jump 10 seconds |
| **Shuffle**, **Repeat** | Change the play mode |
| **Volume up**, **Volume down**, **Mute** | Change the volume of Spotify only |

---

## Configuration

- **Config Location**: `config/tapestry/`
- **Layouts**: `layout.json`, with a backup in `layout.json.bak`. Every Minecraft account has its own layout
- **Own Files**: `textures/`, `fonts/` and `sounds/`
- **Shared Layouts**: `templates/`
- **Cache**: `.cache/tapestry/`, can be deleted at any time

All settings are in the editor.

---

## Connections

Tapestry connects to other servers only for features you turn on:

- **Pet**: `api.hypixel.net` for the perks of the mayor, because some of them change pet XP
- **SkyBlock Scoreboard**: `api.hypixel.net` for the mayor, the minister and the votes of an election, while a line shows them
- **Twitch Chat**: the chat of Twitch, the emote servers of Twitch and 7TV, and `api.ivr.fi` for the names in a shared chat
- **Spotify on Linux**: `i.scdn.co` for the cover of the song

---

## For Other Mods

Show the HUD elements of your mod in the Tapestry editor with one class and one entry point, in Java or Kotlin. Your mod keeps working without Tapestry. See [DOCS.md](DOCS.md).

---

## Support

For help, bug reports, or feature requests, please join our [Discord](https://discord.gg/QvM6b9jsJD) or open an [issue](https://github.com/SkyblockOverhaul/Tapestry/issues).

---

The names, levels and icons of the pets come from the [NotEnoughUpdates repository](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) (MIT License).

Contributions are welcome, see [CONTRIBUTING.md](CONTRIBUTING.md). The source is available under the [Tapestry License](LICENSE): use it for free and change it for yourself, but do not publish changed or self-built versions.
