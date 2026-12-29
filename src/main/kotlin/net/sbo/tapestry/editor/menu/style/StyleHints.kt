package net.sbo.tapestry.editor.menu.style

import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.api.style.StyleProp.*
import net.sbo.tapestry.skyblock.pet.view.PetLooks
import net.sbo.tapestry.skyblock.tablist.TabListStyle
import net.sbo.tapestry.spotify.view.SpotifyLooks
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.vanilla.chat.ChatStyle

/** What the tooltips of the element menu say. A new [StyleProp] does not compile without a text here. */
internal object StyleHints {
    /** Longer names are cut off in the row, so the tooltip has to tell them too. */
    private const val CUT = 12

    fun row(part: StylePart, prop: StyleProp): String {
        val title = part.title(prop)
        val hint = special(part.key, prop) ?: hint(prop)
        return if (title.length > CUT) "$title: $hint" else hint
    }

    fun tab(key: String): String? = when (key) {
        Looks.FRAME -> "Size, background and outline of the whole element"
        Looks.VALUE -> "Font and color of the number"
        Looks.NAME -> "The name or icon next to the value"
        Looks.BAR -> "Size and colors of the bar"
        Looks.TEXT -> "Font, size and color of the text"
        Looks.HEARTS -> "Number, size and effects of the hearts"
        Looks.SECTIONS -> "Order, visibility and look of every single part"
        Looks.DISPLAY -> "When and how the element shows"
        TabListStyle.CARDS -> "The boxes around players and widgets"
        TabListStyle.people.key -> "Order and look of the player names"
        ChatStyle.INPUT -> "The line you type in"
        ChatStyle.EXTRAS -> "Repeats, history, animation, search and copy"
        PetLooks.ICON -> "Place, size and circle of the pet"
        PetLooks.RING -> "The circle that fills up with XP"
        PetLooks.NAME -> "Font and color of the name, and the star of a skin"
        PetLooks.LEVEL -> "Text, place and look of the level"
        PetLooks.ITEM -> "The item your pet holds"
        PetLooks.XP -> "XP until the next level, the total and the overflow"
        PetLooks.SHARED -> "The pets in your Exp Share slots"
        SpotifyLooks.COVER -> "Place, size and look of the album cover"
        SpotifyLooks.LABEL -> "The small text above the song"
        SpotifyLooks.SONG -> "Font and color of the song title"
        SpotifyLooks.ARTIST -> "Font and color of the artist"
        SpotifyLooks.TIME -> "How far the song is, in minutes"
        SpotifyLooks.BUTTONS -> "Previous, pause and next"
        SpotifyLooks.VOLUME -> "How loud Spotify is in the volume mixer of your system. The slider in Spotify is another one, and your old volume comes back when you close the game"
        else -> null
    }

    fun choice(prop: StyleProp, key: String): String? = when (prop) {
        MUSIC_STAY -> if (key == "0") "Stays on screen the whole time" else "Shows for $key seconds, then hides until the next song"
        MUSIC_PAUSED -> when (key) { "show" -> "No change while the music is paused"; "dim" -> "Half transparent while paused"; else -> "Gone while paused" }
        MUSIC_TIME -> when (key) { "both" -> "Like 1:23 and 4:00"; "played" -> "Like 1:23"; "left" -> "Like -2:37"; else -> null }
        MUSIC_BUTTONS -> when (key) { "chat" -> "Only while the chat is open"; "always" -> "Always visible. You can click them while the chat is open"; else -> null }
        MUSIC_VOLUME -> when (key) {
            "chat" -> "While the chat is open, and for a moment when you use a volume key"
            "always" -> "Always visible. You can change it while the chat is open"
            else -> "The volume keys still work"
        }
        VOLUME_LOOK -> if (key == "knob") "Drag it up or down. A click mutes" else "Drag along the bar. A click on the speaker mutes"
        MUSIC_LONG -> if (key == "cut") "Ends with ..." else "Moves through the line"
        IMAGE_MODE -> when (key) {
            "stretch" -> "Pulls the image to the size of the frame"
            "fit" -> "Shows the whole image, edges can stay empty"
            "fill" -> "Fills the frame, edges can be cut off"
            "center" -> "Keeps the size of the image"
            "tile" -> "Repeats the image"
            else -> "Keeps the corners and stretches only the middle, good for borders"
        }
        BLUR -> when (key) { "false" -> "Shows the world as it is"; "true" -> "Frosts the world behind it"; else -> "Bends the world at the edges and shines like real glass" }
        SERVER_ICONS -> when (key) { "auto" -> "Fits the icons to the font"; "vector" -> "Smooth icons"; else -> "The pixel icons of Hypixel" }
        SEPARATORS -> when (key) { "off" -> "No blank lines"; "one" -> "Never more than one in a row"; else -> "All that the server sends" }
        PIGGY_LABEL -> if (key == "server") "Piggy when you have a piggy bank" else "Always says Purse"
        TAB_SORT -> when (key) { "server" -> "As the server sorts them"; "level" -> "Highest SkyBlock level first"; else -> "From A to Z" }
        CHAT_BOX -> if (key == "panel") "One background behind the whole chat" else "Every line has its own background"
        CHAT_REPEATS -> if (key == "off") "Every message gets its own line" else "The same message again only counts up"
        CHAT_INPUT_WIDTH -> if (key == "chat") "As wide as the chat" else "Across the whole screen"
        CHAT_RIGHT_CLICK -> if (key == "copy") "Copies the message" else null
        TWITCH_NAMES -> if (key == "twitch") "Everyone has their own color from Twitch" else "All names in the color you choose"
        PET_NUMBERS -> when (key) { "auto" -> "1,234/5.6k"; "short" -> "1.2k/5.6k"; else -> "1,234/5,600" }
        GROW_X -> when (key) { "auto" -> "The side closer to the edge of the screen"; "center" -> "Grows to both sides"; else -> "The $key side never moves" }
        GROW_Y -> when (key) { "auto" -> "The top, or the bottom low on the screen"; "center" -> "Grows up and down"; else -> "The $key never moves" }
        LABEL -> when (key) { "text" -> "Only the name"; "icon" -> "Only the icon"; else -> "Icon and name" }
        else -> null
    }

    private fun special(part: String, prop: StyleProp): String? = when (prop) {
        MUSIC_LINE -> when (part) {
            SpotifyLooks.LABEL -> "Shows the small text above the song"
            SpotifyLooks.ARTIST -> "Shows the line with the artist"
            PetLooks.RING -> "Shows the XP as a ring around the pet"
            PetLooks.LEVEL -> "Shows the level of your pet"
            PetLooks.ITEM -> "Shows the name of the held item"
            PetLooks.XP -> "Shows XP progress toward the next level"
            PetLooks.SHARED -> "Shows the pets that get a share of the XP"
            Looks.BAR -> "Shows the progress as a bar"
            else -> "Shows how far the song is as a bar"
        }
        PREFIX -> if (part == SpotifyLooks.LABEL) "Your own words instead of NOW PLAYING" else null
        COLOR -> when (part) {
            Looks.ROWS -> allSections(prop)
            Looks.NAME -> "The color of the name or icon"
            PetLooks.NAME -> "Empty follows the rarity of the pet"
            PetLooks.LEVEL -> "The color of the level"
            PetLooks.ITEM -> "Empty follows the rarity of the item"
            Looks.TEXT -> "The color of text that has no color of its own"
            SpotifyLooks.BUTTONS -> "The color of the buttons"
            SpotifyLooks.VOLUME -> "The color of the speaker"
            TabListStyle.people.key -> "The color of the names"
            else -> null
        }
        FONT, SIZE -> if (part == Looks.ROWS) allSections(prop) else null
        ICON_SIZE -> when (part) {
            TabListStyle.people.key -> "How big the faces are"
            SpotifyLooks.BUTTONS -> "How big the buttons are"
            else -> null
        }
        GAP -> if (part == TabListStyle.CARDS) "The space between two lines" else null
        BACKGROUND -> when (part) {
            Looks.BAR -> "The color of the empty part of the bar"
            SpotifyLooks.VOLUME -> "The color of the part above the volume"
            PetLooks.RING -> "The color of the ring where XP is missing"
            else -> null
        }
        COVER_PLACE -> if (part == PetLooks.ICON) "On which side the pet is" else null
        COVER_SIZE -> if (part == PetLooks.ICON) "How big the pet is" else null
        RING_WIDTH -> if (part == PetLooks.RING) "How thick the ring is" else null
        FILL -> if (part == SpotifyLooks.VOLUME) "The color up to the volume" else null
        else -> null
    }

    private fun allSections(prop: StyleProp) = hint(prop) + ". Counts for all sections that have no own value"

    private fun hint(prop: StyleProp): String = when (prop) {
        WIDTH, BOX_WIDTH -> "How wide it is"
        HEIGHT, BOX_HEIGHT -> "How high it is"
        FRAME_WIDTH -> "A fixed width. The content is cut off when it does not fit"
        FRAME_HEIGHT -> "A fixed height. The content sits in the middle and is cut off when it does not fit"
        PADDING -> "The space between the edge and the content"
        GAP -> "The space between the parts inside"
        RADIUS -> "How round the corners are"
        BACKGROUND -> "The color behind it. Lower the opacity to see through it"
        BLUR -> "Blurs the world behind it, not other parts of the HUD. You see it once the background is a bit see through"
        BORDER_WIDTH, RING_WIDTH, CROSS_OUTLINE -> "How thick the line around it is. 0 is no line"
        BORDER_COLOR, RING_COLOR, CROSS_OUTLINE_COLOR -> "The color of the line around it"
        BORDER_SIDES -> "One color, one per side, or one per corner that run into each other"
        BORDER_TOP -> "The outline color at the top"
        BORDER_RIGHT -> "The outline color on the right"
        BORDER_BOTTOM -> "The outline color at the bottom"
        BORDER_LEFT -> "The outline color on the left"
        BORDER_TOP_LEFT, BORDER_TOP_RIGHT, BORDER_BOTTOM_LEFT, BORDER_BOTTOM_RIGHT -> "The outline color in this corner. It runs into the next one"
        DROP -> "A shadow below and to the right of the bar. 0 is no shadow"
        FRAME_SHADOW -> "A soft shadow around it. 0 is no shadow"
        DROP_COLOR, FRAME_SHADOW_COLOR -> "The color of the shadow"
        COLOR -> "The color of the text"
        VALUE_COLOR -> "The color of the values, like the number after Level:"
        DETAIL_COLOR -> "The color of less important text"
        FILL_MODE -> "One color, or a gradient from one color to another"
        FILL -> "The color of the filled part"
        FILL_END -> "The color at the right end of the gradient"
        OVERFLOW_FILL -> "The color of Overflow Mana in the bar"
        ABSORB_FILL -> "The color of health above your maximum"
        SIZE -> "How big the text is"
        ICON_SIZE -> "How big the icon is"
        TEXT_ALIGN -> "Where the text stands next to the icon"
        SHADOW -> "A dark shadow behind the text or a line around it, easier to read on bright ground"
        TEXT_EDGE -> "The color of the line around the text"
        ICON_OUTLINE -> "A dark line around the icon, easier to see on bright ground"
        FONT -> "Inter, the Minecraft font or your own font file. Drop a TTF or OTF on the editor to add one"
        ALIGN -> "On which side the content starts"
        GROW_X -> "Which side stays in place when the width changes"
        GROW_Y -> "Which side stays in place when the height changes"
        LABEL -> "Shows the name as a word, as an icon or both"
        XP_LABEL -> "What stands next to the bar"
        SHOW_ICON -> "Shows the icon next to the value"
        IMAGE -> "Your own picture as background, also a moving GIF. Drop an image on the editor to add one"
        IMAGE_MODE -> "How the picture fills the frame"
        IMAGE_ALPHA -> "How strong the picture is. Less lets the background through"
        IMAGE_X -> "Moves the picture left or right. 50 is the middle"
        IMAGE_Y -> "Moves the picture up or down. 50 is the middle"
        SLICE -> "How many pixels of the picture belong to the border"
        EDGE -> "How thick that border is drawn"
        SLICE_FILL -> "Also draws the middle of the picture, not only its border"
        FILL_IMAGE -> "A picture on the filled part of the bar"
        TRACK_IMAGE -> "A picture on the empty part of the bar"
        SMOOTH -> "Smooths the picture. Off keeps pixel art sharp"
        SHAPE -> "The form of the crosshair"
        CROSS_COLOR -> "The color of the crosshair"
        ARM -> "How long the lines of the crosshair are"
        THICKNESS -> "How thick the lines of the crosshair are"
        CROSS_GAP -> "The free space in the middle"
        DOT -> "A dot exactly in the middle"
        CROSS_IMAGE -> "Your own picture as crosshair"
        SLOT_SIZE -> "How big one slot is"
        SELECTED -> "The color that marks the slot in your hand"
        DIRECTION -> "Side by side or below each other"
        OFFHAND -> "Shows the offhand slot when something is in it"
        HEART_STYLE -> "Smooth hearts or the pixel hearts of Minecraft"
        HEART_COUNT -> "How many hearts your full health has"
        HEART_ROW -> "How many hearts stand in one row"
        HEART_SIZE -> "How big one heart is"
        HEART_GAP -> "The space between two hearts"
        GOLDEN -> "Shows health above your maximum as extra golden hearts"
        GOLDEN_PLACE -> "Where the golden hearts stand. Over puts them on the red ones"
        PULSE -> "The hearts blink slowly while your health is low"
        FLASH -> "The hearts light up when you lose health"
        PREFIX -> "Your own word in front of the value, also with codes like &a. Empty keeps the default"
        BOARD_LABEL -> "Where the word in front of the value stands"
        LABEL_COLOR -> "The color of the label. Empty is the color of the text"
        GAP_ABOVE -> "A blank line above, when something stands above it"
        INDENT -> "Moves the line a bit to the right"
        LOBBY_DATE -> "The real date in front of the lobby"
        SMOOTH_TIME -> "Counts every minute. The server only sends every tenth"
        TIME_MINUTES -> "Off shows only the hour"
        BITS_TOTAL -> "Puts the bits you can still claim behind your bits"
        BANK_LAYOUT -> "The order of the two accounts of a co-op, or both together"
        GEMS_AREA -> "Shows gems only in the Community Center"
        SHOW_MP -> "Your Accessory Power behind the name. Open your bags once so Tapestry knows it"
        ARROW_COLOR -> "Red with few arrows and green with many"
        ARROW_PERCENT -> "How full the quiver is"
        POWDER_SHOW -> "What you have, or with what you spent. Open the skill tree once for that"
        PET_DETAIL -> "The level gets its own line"
        MAYOR_TIME -> "How long the mayor stays"
        PERK_COUNT -> "How many perks the mayor has"
        MAYOR_BOTH -> "The minister in the same line, with the perk below"
        JERRY_GUEST -> "Shows the mayor Jerry brings along in place of a minister. Open /calendar once per mayor so Tapestry knows them"
        FOXY_EVENT -> "Which event Foxy brings"
        PARTY_MAX -> "How many members show"
        PARTY_EVERYWHERE -> "Off shows it only in the Dungeon Hub, on the Crimson Isle and in the Dwarven Mines"
        SLAYER_SHOW_LEVEL -> "Your level for this slayer"
        STATS_ROW -> "How many values stand in one line"
        HIDE_ZERO -> "Leaves out lines whose value is 0 or missing"
        ALL_EVENTS -> "Off shows only the first event of your order"
        EVENT_GAPS -> "A blank line between two events"
        EVENT_TAB -> "The current or next event of the player list"
        EVENT_PREFIX -> "The word Event in front of its name"
        EVENT_DUNGEON -> "Leaves it out in dungeons and Kuudra"
        EVENT_VOTES -> "The votes of the running election while you are in the Hub"
        EVENT_POWDER -> "The powder and whispers the server sends"
        TOGETHER -> "Puts the name of the mining event above its line"
        FLIGHT_LETTERS -> "Shows the flight duration as 3h 5m"
        COLORED_MONTH -> "Colors the date to fit the SkyBlock season"
        HIDE_DUNGEON -> "Leaves the purse out during a dungeon run"
        HIDE_OUTSIDE_SLAYER -> "Shows the slayer quest only where you can do slayers"
        SORT_EVENTS -> "Puts the most important events first. Off keeps the order of the server"
        MARK_UNKNOWN -> "Puts [?] in front of lines Tapestry does not know"
        OUTSIDE_SKYBLOCK -> "Also shows this scoreboard in lobbies and other games"
        EVERY_TICK -> "Reads the scoreboard 20 times per second. Only needed when a line hangs behind"
        CLICK_ACTIONS -> "With the chat open, a click on a line runs a command, like /bank. Shift + click copies the line"
        PIGGY_LABEL -> "What the purse line is called"
        TAB_BALANCE -> "Takes the balance from the player list when the scoreboard does not have it"
        PERKS -> "Shows the perks below the mayor"
        SHOW_LEVEL -> "Shows the level of your pet"
        SHOW_LEADER -> "Shows who leads the party"
        HIDE_TAB -> "Hides the scoreboard while the player list is open"
        HIDE_CHAT -> "Hides the scoreboard while the chat is open"
        HIDE_DEBUG -> "Hides the scoreboard while the F3 screen is open"
        SEPARATORS -> "What happens to the blank lines between the sections"
        TRIM_EDGES -> "Removes blank lines at the very top and bottom"
        MIN_WIDTH -> "It never gets narrower than this. It still grows with its content"
        MIN_HEIGHT -> "It never gets lower than this. It still grows with its content"
        ELEMENT_NAME -> "What the editor calls it, like in the list. It does not show in the game"
        CUSTOM_TEXT -> "Your own text. | starts a new line, + Value adds things like your purse and + Color adds codes like &a or &l"
        ALPHA_TEXT -> "Your own text while you play on the Alpha server. Empty takes the text above"
        TITLE_OUTSIDE -> "Also shows your own title in lobbies and other games. Off shows the one of the server there"
        COMPACT -> "Short numbers, like 1.2M in place of 1,234,567"
        CLOCK_24 -> "19:30 in place of 7:30pm"
        DATE_ORDER -> "How the date is written"
        TAB_ROWS -> "How many lines one column has before the next one starts"
        TAB_HEADS -> "Shows the face of every player"
        TAB_LEVEL -> "Shows the SkyBlock level in front of the names"
        TAB_SORT -> "The order of the players"
        SELF_COLOR -> "Marks lines with your name in this color. Lower the opacity to 0 to turn it off"
        TITLE_COLOR -> "The color of the headline"
        SPLIT_VALUES -> "Moves the values to the right edge"
        TAB_HEADER -> "Shows the text of the server above the list"
        TAB_FOOTER -> "Shows the text of the server below the list"
        TAB_KEEP -> "One press opens the list, the next one closes it. You do not have to hold the key"
        TAB_PER_ROW -> "How many stand side by side"
        TAB_LIMIT -> "How many players show. Hypixel names 38 of a lobby at most, the rest only counts, like ... 12 more"
        SELF_TOP -> "Puts your own name first"
        SERVER_ICONS -> "Which icons stand in front of the lines"
        SERVER_COLORS -> "Keeps the colors of Hypixel inside the lines. The color of a section then only fills the rest"
        STATS_COLORS -> "Every value has the color of its own line, like the one of Bits. Off gives all of them one color"
        KEEP_VALUE -> "Hypixel does not always send it. On keeps showing the last known value"
        CHAT_BOX -> "How the background of the chat looks"
        CHAT_WIDTH -> "How wide the chat is"
        CHAT_FIT -> "The background is only as wide as the text"
        CHAT_INPUT -> "Styles the line you type in. Off keeps the one of Minecraft"
        CHAT_INPUT_WIDTH -> "How wide the line you type in is"
        CHAT_REPEATS -> "What happens when the same message comes again"
        CHAT_HISTORY -> "How far you can scroll up. Minecraft keeps 100 lines"
        CHAT_ANIMATION -> "How new messages come in"
        CHAT_SEARCH -> "Adds a search to the open chat. Ctrl + F opens it too"
        CHAT_RIGHT_CLICK -> "What a right click on a message does. Shift + right click hides messages like it"
        TWITCH_NAMES -> "The color of the names in the chat"
        NAME_COLOR -> "The color of all names"
        TWITCH_BADGES -> "Shows the icons for moderators, VIPs and subscribers"
        TWITCH_EMOTES -> "Shows emotes as pictures. Off shows their names"
        TWITCH_SHARED -> "How messages from the other channel stand out in a shared chat"
        GUEST_COLOR -> "The color of messages from the other channel"
        TWITCH_IN -> "How a new message comes in"
        TWITCH_FADE -> "How long a message stays. The open chat still shows all of them"
        TWITCH_OUT -> "How an old message goes away"
        TWITCH_OUT_TIME -> "How many seconds a message takes to go away"
        COVER_PLACE -> "On which side the album cover is"
        COVER_SIZE -> "How big the album cover is"
        COVER_GRAY -> "Shows the album cover in black and white"
        COVER_GROUND -> "Fills the background with a blurred version of the album cover"
        MUSIC_LINE -> "Shows this line"
        MUSIC_BARS -> "Three small bars that move while music plays"
        MUSIC_ALBUM -> "Adds the name of the album behind the artist"
        MUSIC_LONG -> "What happens when the text does not fit"
        MUSIC_TIME -> "Which times stand next to the bar"
        MUSIC_BUTTONS -> "When you see the buttons for previous, pause and next"
        MUSIC_VOLUME -> "When you see the volume. With the chat open you can also turn it with the mouse wheel"
        VOLUME_LOOK -> "What the volume looks like"
        VOLUME_SIZE -> "How big the knob is. The bar is twice as long"
        MUSIC_STAY -> "How long the element shows after a new song starts or you press a Spotify key"
        MUSIC_PAUSED -> "What happens while the music is paused"
        MUSIC_SWAP -> "The animation when the next song starts"
        MUSIC_IN -> "The animation when the element shows up"
        MUSIC_OUT -> "The animation when the element goes away"
        PET_DISC -> "A circle behind the pet"
        PET_DISC_COLOR -> "Empty follows the rarity of the pet"
        PET_LEVEL_TEXT -> "How the level is written"
        PET_LEVEL_PLACE -> "Where the level stands"
        PET_BADGE -> "Shows the held item in the corner of the pet"
        PET_STAR -> "Shows the star of a pet with a skin"
        PET_ENDLESS -> "Each full bar after max adds a level. Reset to follow the Overflow XP setting"
        PET_PERCENT -> "Adds how far the level is in percent"
        PET_TOTAL -> "Adds a line with all the XP your pet has"
        PET_OVERFLOW -> "Shows the extra XP and counts overflow levels unless disabled under Name"
        PET_NUMBERS -> "How the XP is written"
        PET_NO_ITEM -> "Shows No pet item when your pet holds nothing, so the size stays the same"
        PET_IDLE -> "Also shows pets in slots that only work with a perk of Diana"
        PET_GLIDE -> "The XP runs to its new value in place of a jump"
        PET_HINT -> "Tells you when Tapestry needs the Pet widget of Hypixel or the Pets menu to know the XP"
    }
}
