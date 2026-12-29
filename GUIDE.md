# Tapestry Guide

This guide shows how to build your own HUD, from the first start to the details. You can read it from top to bottom or jump to what you need.

- [First steps](#first-steps)
- [Move, resize and align](#move-resize-and-align)
- [Change the look](#change-the-look)
- [Where and when an element shows](#where-and-when-an-element-shows)
- [SkyBlock features](#skyblock-features)
- [Own texts, colors and frames](#own-texts-colors-and-frames)
- [Spotify and Twitch](#spotify-and-twitch)
- [Profiles, ready looks and sharing](#profiles-ready-looks-and-sharing)
- [Problems and answers](#problems-and-answers)

## First steps

1. Type `/tapestry`. The editor opens and a short tour shows the basics. Tapestry is on by default. Only when you turned it off, a window offers to turn it on again.
2. The **Features** tab lists everything Tapestry can do. Use the switch to turn a feature on. A click on its name opens its settings.
3. The **On screen** tab lists what is on your screen right now.
4. **Done** or Esc saves and closes the editor.

You do not want to start from zero? Click the gear at the top, then **New profile**, and start with **Minimal**, **Glass** or **Classic**. Your current HUD stays in its own profile.

You can restart the tour at any time: press **H** in the editor and click Start tour.

## Move, resize and align

| What you want | How |
|---------------|-----|
| Move an element | Drag it, or select it and use the arrow keys |
| Change its size | Scroll over it. Shift gives small steps, Ctrl big ones |
| Align it with others | Turn on **Snap**. Lines show what it sticks to |
| Move several at once | Drag an area from an empty spot over them, then drag one. Hold Ctrl to start on an element |
| Keep several together | Turn on **Link** and let one snap to the other. They are a group now |
| Take one out of a group | Hold Alt while dragging, or click Detach |
| Reach an element below another | Click the same spot again, then drag it out |
| Put one above another | Raise the number next to **Layer** in its menu |
| Take something back | Ctrl+Z, and Ctrl+Y to do it again |

## Change the look

Click an element to open its menu. The tabs are its parts, like Frame, Value and Bar.

- Hold the mouse on a setting and a hint explains it.
- **Simple** at the top leaves only the most important settings. Click it again to see all.
- The round arrow next to a setting puts back its default.
- Text is hard to read without a background? Set **Shadow** to Outline.
- **Copy style** takes over the look of another element.
- A color can move through the rainbow: turn on RGB in the color picker.
- Drop images, fonts or sounds onto the editor to use them.

You do not find a setting? Type it into the search, for example `font` or `shadow`.

### Minecraft font

In **Tapestry settings**, go to **Minecraft font** under **Fonts & colors**. Pick **Inter** or drop a TTF or OTF file onto the editor and select it. Drop the bold file of the font too, like `Roboto-Bold.ttf` beside `Roboto-Regular.ttf`, and bold text uses it by itself. This changes menus, chat, tooltips and mods that use the default Minecraft font. Known SkyBlock icons become sharp too, also in tooltips. Choose **Minecraft** to restore your usual resource pack fonts.

**Include mod fonts** also replaces text fonts registered with Minecraft by mods. It starts off. Mods that draw text with their own renderer keep their fonts. The choice applies across accounts and profiles on this installation. If a font is missing or unreadable, Minecraft uses its original font.

## Where and when an element shows

Click **Everywhere** next to Shows in the menu of an element. Choose the islands where you want to see it, or the ones where it should hide.

Under **Shows → Peek**, choose **Hold** to reveal the element while a key is down, or **Toggle** to show it with one press and hide it with the next. Choose a key for that element. **Off** disables the shortcut. Elements without a key stay visible. Island filters still apply.

Open **Tapestry settings → General → Keybinds** to change the scoreboard, Spotify and active element shortcuts. Click a key and press another one, or press Esc to clear it. Hover an amber key to see what else uses it. You can intentionally share a key between elements. Element keys belong to the layout profile. Spotify and scoreboard shortcuts apply across profiles.

Above the list you can switch between Game, Chat and Inventory. An element can have another place while the chat or your inventory is open, or hide there. It keeps its place from Game until you move it.

The pet, the scoreboard, texts and Spotify change their size with their content. **Anchor X** and **Anchor Y** in the Frame tab choose the side that stays in place. With Simple on they are hidden.

**One color everywhere**: Turn on **Everywhere** in the color picker to change that color in every place that has it. **Fonts & colors** in the Tapestry settings lists all the colors you set and does the same. Right click a color there to see where it is used, open that setting or hide a single place with the eye. A hidden place leaves the list and keeps its color when you change the others. Every place keeps its opacity, and one undo brings all of them back.

**Blur behind** in the Frame tab blurs the world behind an element. **Glass** also bends it at the edges and adds a shine, like real glass. The ready look **Glass** uses it everywhere. You see it once the background is a bit see through. An **Image** can also be a moving GIF.

## SkyBlock features

**Stats** turns Health, Mana, Defense and more from the action bar into elements of their own. Show them as a number, a bar or both. Health can also show as hearts, and **Effective Health** in its settings shows the raw damage you can take: Health × (1 + Defense / 100). When no numbers appear, another mod probably hides them from the action bar, and Tapestry tells you so.

**Scoreboard** sorts, hides and colors every line. The Sections tab has a row for each of them.

- Crossed out rows are off. Click the eye to add lines like Players, Party, Soulflow, God Potion, Tunings or widgets of your tab list.
- **Events** has its own list to order and hide every kind of event.
- Open the bags, the slayer menus and the skill trees once, so Tapestry knows your power, tunings, slayer XP and spent powder. Run `/pl` when the party is missing.
- Title and footer can have own texts. `|` starts a new line, and the footer can have another text for the Alpha server.
- **Outline style** in the Frame tab gives every side or every corner its own color.
- While Jerry is mayor, open `/calendar` once per extra mayor, so Tapestry knows who rules with him.
- Coming from the mod Custom Scoreboard? **Import from Custom Scoreboard mod** in the Display tab takes over your lines, options, look and background image. Turn that mod off after it.
- Set **Show or hide scoreboard** in **Tapestry settings → Keybinds**.

**Tab list** shows players and widgets as cards. Hypixel only sends some of the players of a full lobby, so the rest is counted at the end.

**Pet** shows your active pet with its level, XP and held item.

- Open the Pets menu once so Tapestry knows your pets.
- Turn on the Pet widget with `/widget` for the exact XP. Between two updates, and in dungeons, Tapestry counts the XP itself.
- Open `Your Skills` once, so your Taming level counts too.
- Turn on **Overflow XP** in the XP tab to show extra XP and count levels past max. Each full bar adds one level at the cost of the last real level. **Level > Extra levels** overrides this even with the XP line hidden.
- If the level stays at max, open the Pets menu or enable overflow XP in the Hypixel Pet widget.
- The bar sits under the name. You can turn it off and enable the ring under **Ring**. Each text line has its own **Shadow** switch.
- **Without item** in the Held item tab keeps the line of the item when your pet holds none, so the size stays the same.
- The Exp Share tab adds the pets that get a share of the XP. Open the Exp Sharing menu once for it.

**Equipment** shows necklace, cloak, belt and gloves. Open `/equipment` once so Tapestry knows them.

## Own texts, colors and frames

Add a **Text** at the end of the Features tab and write what you want.

| Write | You get |
|-------|---------|
| `{purse}`, `{area}`, `{ping}` ... | A live value. **+ Value** lists all of them |
| `{gummy}`, `{godpot}` | How long the gummy bear or the God Potion still lasts |
| `{effect:glowy}` | The same for any other effect. A part of its name is enough. Turn on the effects widget in `/tab` first and set its Effect Amount above 0. Hypixel saves that for every island on its own |
| <code>&#124;</code> | A new line |
| `&a`, `&6`, `&c` ... | A color. **+ Color** lists all of them |
| `&l`, `&o`, `&n`, `&m` | Bold, italic, underlined, crossed out |
| `&r` | Back to normal |
| `&&` | A real `&` |

Example: `&6Purse &l{purse}|&bPing &r{ping}`

The codes also work in the own lines of the scoreboard, in its labels, in front of your experience level and in the label of Spotify.

A **Frame** is an empty box you can put behind other elements, with a color or an image of your own.

## Spotify and Twitch

**Spotify** shows the song of the desktop app. There is no login. The buttons do the same as the media keys of a keyboard, so they also work with a free account as far as Spotify allows it. Open the chat to click them. The **Keybinds** button on the widget opens the same window as **Tapestry settings → Keybinds**.

**Twitch** shows a stream chat in the Minecraft chat or in a frame. Enter the channel in its settings. There is no login either.

## Profiles, ready looks and sharing

The gear at the top has your profiles. Each one is a full HUD. A profile can load by itself on an island.

**Share** gives you a code or a ZIP file. A friend can paste the code or drop the file onto the editor.

## Problems and answers

**Something is gone.** Look in the On screen tab. A crossed-out eye means it is hidden. Turn on Show inactive to see elements that only show on other islands.

**I want the normal HUD back.** Open the menu of an element and click the Use vanilla link at the bottom. To turn everything off, use the gear and Turn off Tapestry. Your layout stays saved.

**Two mods show the same.** Turn the element off in one of them.

**The cover of a song is missing.** Spotify sometimes needs a few seconds. If it never comes, run `/tapestry debug spotify`, play a song, run it again and send us the text it copies.

Anything else? Ask on [Discord](https://discord.gg/QvM6b9jsJD) or open an [issue](https://github.com/SkyblockOverhaul/Tapestry/issues).
