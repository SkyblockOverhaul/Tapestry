package net.sbo.tapestry.twitch.message

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TwitchParserTest {
    private fun said(line: String) = (TwitchParser.parse(line) as TwitchEvent.Said).message

    private fun chat(text: String, tags: String = "id=m1;user-id=7", login: String = "testviewer") =
        "@$tags :$login!$login@$login.tmi.twitch.tv PRIVMSG #testchannel :$text"

    @Test
    fun readsChannelNames() {
        for (text in listOf("TestChannel", " @testchannel ", "#testchannel", "https://www.twitch.tv/TestChannel/", "twitch.tv/testchannel?tt=1",
            "https://www.twitch.tv/popout/testchannel/chat?popout=", "https://twitch.tv/testchannel/videos", "https://dashboard.twitch.tv/u/testchannel/home")) {
            assertEquals("testchannel", TwitchParser.channel(text), text)
        }
        for (text in listOf("", "   ", "two words", "a".repeat(26), "x\r\nJOIN #y", "käse", "https://twitch.tv/")) assertNull(TwitchParser.channel(text), text)
    }

    @Test
    fun readsMessages() {
        val message = said(chat("Kappa hi :) Kappa", "badge-info=subscriber/8;badges=moderator/1,subscriber/6,turbo/1;color=#FF8800;" +
            "display-name=TestViewer;emotes=25:0-4,12-16;id=abc-1;user-id=42"))
        assertEquals("abc-1", message.id)
        assertEquals("42", message.userId)
        assertEquals("TestViewer", message.name)
        assertEquals(0xFF8800, message.color)
        assertEquals(listOf(Badge.MODERATOR, Badge.SUBSCRIBER), message.badges)
        assertEquals(listOf(TwitchPart("Kappa", "25"), TwitchPart(" hi :) "), TwitchPart("Kappa", "25")), message.parts)
        assertEquals("Kappa hi :) Kappa", message.text)
        assertFalse(message.action || message.event || message.bot || message.command)
    }

    @Test
    fun fallsBackWithoutTags() {
        val message = said(":testviewer!testviewer@testviewer.tmi.twitch.tv PRIVMSG #testchannel :!drop a : b")
        assertEquals("testviewer", message.name)
        assertEquals("!drop a : b", message.text)
        assertTrue(message.command && message.badges.isEmpty())
        assertEquals(message.color, said(chat("later", "color=;id=2")).color)
    }

    @Test
    fun readsSpecialBadges() {
        assertEquals(listOf(Badge.BROADCASTER), said(chat("a", "badges=broadcaster/1")).badges)
        assertEquals(listOf(Badge.MODERATOR, Badge.VIP, Badge.SUBSCRIBER), said(chat("a", "badges=founder/0,vip/1,lead_moderator/1")).badges)
        assertEquals(emptyList<Badge>(), said(chat("a", "badges=")).badges)
    }

    @Test
    fun countsEmojiAsOneCharacter() {
        assertEquals(listOf(TwitchPart("😀 "), TwitchPart("LUL", "425618"), TwitchPart(" x")), TwitchParser.parts("😀 LUL x", "425618:2-4"))
    }

    @Test
    fun skipsBrokenEmoteRanges() {
        val whole = listOf(TwitchPart("Kappa hi"))
        for (emotes in listOf("25:6-20", "25:4-0", "25:", "25", "25:a-b", "..x:0-4", ":0-4", "25:-1-4", "/,:-")) {
            assertEquals(whole, TwitchParser.parts("Kappa hi", emotes), emotes)
        }
        assertEquals(listOf(TwitchPart("Kappa", "25"), TwitchPart(" hi")), TwitchParser.parts("Kappa hi", "25:0-4/26:3-6"))
        assertEquals(listOf(TwitchPart("A", "2"), TwitchPart(" "), TwitchPart("B", "1")), TwitchParser.parts("A B", "1:2-2/2:0-0"))
    }

    @Test
    fun emotePositionsStartAfterTheActionPart() {
        val message = said(chat("\u0001ACTION waves Kappa\u0001", "emotes=25:6-10"))
        assertTrue(message.action)
        assertEquals(listOf(TwitchPart("waves "), TwitchPart("Kappa", "25")), message.parts)
    }

    @Test
    fun readsSubsAndRaids() {
        val sub = said("@id=e1;login=testsub;display-name=TestSub;msg-id=resub;user-id=9;emotes=25:6-10;" +
            """system-msg=TestSub\ssubscribed\sat\sTier\s1.\sNice\:\sreally\\. :tmi.twitch.tv USERNOTICE #testchannel :Great Kappa""")
        assertTrue(sub.event)
        assertEquals("9", sub.userId)
        assertEquals("TestSub subscribed at Tier 1. Nice; really\\. Great Kappa", sub.text)
        assertEquals("25", sub.parts.last().emote)
        val raid = said("""@login=testraider;msg-id=raid;system-msg=12\sraiders\sfrom\sTestRaider\shave\sjoined! :tmi.twitch.tv USERNOTICE #testchannel""")
        assertEquals("12 raiders from TestRaider have joined!", raid.text)
        assertFalse(raid.command)
    }

    @Test
    fun showsAGiftBundleOnce() {
        fun gift(tags: String) = TwitchParser.parse("@login=testgifter;$tags;system-msg=TestGifter\\sgifted. :tmi.twitch.tv USERNOTICE #testchannel")
        assertNull(gift("msg-id=subgift;msg-param-community-gift-id=77"))
        assertNull(gift("msg-id=sharedchatnotice;source-msg-id=subgift;msg-param-community-gift-id=77"))
        assertTrue(gift("msg-id=subgift") is TwitchEvent.Said)
        assertTrue(gift("msg-id=submysterygift;msg-param-community-gift-id=77") is TwitchEvent.Said)
    }

    @Test
    fun announcementsAreNormalMessages() {
        val message = said("@login=testmod;display-name=TestMod;msg-id=announcement;system-msg= :tmi.twitch.tv USERNOTICE #testchannel :Hello all")
        assertFalse(message.event)
        assertEquals("TestMod" to "Hello all", message.name to message.text)
        assertNull(TwitchParser.parse("@login=testmod;msg-id=announcement;system-msg= :tmi.twitch.tv USERNOTICE #testchannel"))
    }

    @Test
    fun readsModeration() {
        assertEquals("m1", (TwitchParser.parse("@login=testviewer;target-msg-id=m1 :tmi.twitch.tv CLEARMSG #testchannel :bad") as TwitchEvent.Deleted).id)
        assertNull(TwitchParser.parse("@login=testviewer;target-msg-id= :tmi.twitch.tv CLEARMSG #testchannel :bad"))
        assertEquals("7", (TwitchParser.parse("@ban-duration=60;target-user-id=7 :tmi.twitch.tv CLEARCHAT #testchannel :testviewer") as TwitchEvent.Cleared).userId)
        assertNull((TwitchParser.parse("@room-id=1 :tmi.twitch.tv CLEARCHAT #testchannel") as TwitchEvent.Cleared).userId)
        assertNull(TwitchParser.parse(":tmi.twitch.tv CLEARCHAT #testchannel :testviewer"))
    }

    @Test
    fun readsServerLines() {
        val notice = TwitchParser.parse("@msg-id=msg_channel_suspended :tmi.twitch.tv NOTICE #testchannel :This channel is gone.") as TwitchEvent.Notice
        assertEquals("msg_channel_suspended" to "This channel is gone.", notice.id to notice.text)
        assertEquals("tmi.twitch.tv", (TwitchParser.parse("PING :tmi.twitch.tv") as TwitchEvent.Ping).payload)
        assertSame(TwitchEvent.Reconnect, TwitchParser.parse(":tmi.twitch.tv RECONNECT"))
        assertEquals("1", (TwitchParser.parse("@room-id=1;slow=0 :tmi.twitch.tv ROOMSTATE #testchannel") as TwitchEvent.Joined).room)
        assertNull(TwitchParser.parse(":tmi.twitch.tv CAP * ACK :twitch.tv/tags twitch.tv/commands"))
        assertNull(TwitchParser.parse(":tmi.twitch.tv PONG tmi.twitch.tv :tapestry"))
    }

    @Test
    fun garbageNeverThrows() {
        val lines = listOf("", " ", "@", "@ ", ":", ": ", "@a", "@=;;= :", ":x", "PRIVMSG", "PRIVMSG #a", "@emotes=/:,- :x PRIVMSG #a :", "@color=#GGGGGG PRIVMSG #a :b",
            "@system-msg=\\ USERNOTICE #a", "CLEARCHAT", "CLEARMSG", "NOTICE", "PING", "@badges=/,/ :a PRIVMSG #b :\uD83D", "\u0001ACTION ")
        for (line in lines) TwitchParser.parse(line)
        assertNull(TwitchParser.parse(chat("​⁠")))
    }

    @Test
    fun cleansWhatViewersWrite() {
        assertEquals("cRed k", TwitchParser.clean("§cRed §k"))
        assertEquals("ab", TwitchParser.clean("ab"))
        assertEquals("abc", TwitchParser.clean("a‮b​⁦c﻿"))
        assertEquals("ab", TwitchParser.clean("a\r\n\t b"))
        assertEquals("é́é", TwitchParser.clean("e" + "́".repeat(30) + "é"))
        assertEquals("Grüße 😀 你好", TwitchParser.clean("Grüße 😀 你好"))
        assertEquals("cAdmin", said(chat("x", "display-name=§cAdmin")).name)
    }

    @Test
    fun liftsDarkNames() {
        fun light(rgb: Int) = (0.299 * (rgb shr 16 and 255) + 0.587 * (rgb shr 8 and 255) + 0.114 * (rgb and 255)) / 255
        for (dark in listOf(0x0000FF, 0x000000, 0x8B0000, 0x2E8B57)) assertTrue(light(TwitchParser.readable(dark)) > 0.48, dark.toString(16))
        assertEquals(255, TwitchParser.readable(0x0000FF) and 255)
        for (bright in listOf(0xFFFFFF, 0xFFD700, 0x00FF7F)) assertEquals(bright, TwitchParser.readable(bright))
    }

    @Test
    fun knowsBots() {
        assertTrue(said(chat("hi", login = "nightbot")).bot)
        assertTrue(said(chat("hi", "badges=bot-badge/1,moderator/1", "testhelper")).bot)
        assertFalse(said(chat("hi", "display-name=Nightbot")).bot)
    }

    @Test
    fun tellsSharedChatsApart() {
        fun guest(tags: String, type: String = "PRIVMSG") =
            (TwitchParser.parse("@$tags :ann!ann@ann PRIVMSG #a :hi".replace("PRIVMSG", type)) as TwitchEvent.Said).message.guest
        assertNull(guest("room-id=1"))
        assertNull(guest("room-id=1;source-room-id=1"))
        assertEquals("2", guest("room-id=1;source-room-id=2"))
        assertNull(guest("room-id=1;source-room-id=2&x"))
        assertEquals("2", guest("room-id=1;source-room-id=2;msg-id=sharedchatnotice;source-msg-id=sub;system-msg=Ann\\ssubscribed", "USERNOTICE"))
    }
}
