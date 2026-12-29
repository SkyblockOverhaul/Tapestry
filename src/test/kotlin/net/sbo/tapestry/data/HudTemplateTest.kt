package net.sbo.tapestry.data

import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.Base64
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import net.sbo.tapestry.api.editor.AreaRule
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.hud.HudLayout
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class HudTemplateTest {
    private val sample = HudTemplate(
        HudTemplate.VERSION,
        EditorSettings(
            grid = true,
            frames = listOf("tapestry:frame-1"),
            styles = mapOf(
                "tapestry:frame-1" to mapOf("frame" to mapOf("image" to "banner.png", "bgColor" to "#112233ff")),
                "sbo:diana_loot" to mapOf("frame" to mapOf("bgColor" to "#445566ff"))
            )
        ),
        mapOf(
            "tapestry:frame-1" to HudLayout(offsetX = 10f, offsetY = 20f, scale = 1.5f),
            "sbo:diana_loot" to HudLayout(offsetX = 30f, offsetY = 40f),
            "skyhanni:pet" to HudLayout(offsetX = 50f, offsetY = 60f)
        )
    )

    @Test
    fun roundTripsCodeAndSubsets() {
        val encoded = sample.code()
        assertTrue(encoded.startsWith("TAP1:"))
        val decoded = HudTemplate.decode(encoded)
        assertEquals(sample, decoded)

        val subset = decoded.subset(setOf("tapestry:frame-1"), styles = true, settings = false)
        assertEquals(setOf("tapestry:frame-1"), subset.elements.keys)
        assertEquals(setOf("tapestry:frame-1"), subset.editor?.styles?.keys)
        assertEquals(listOf("tapestry:frame-1"), subset.editor?.frames)
        assertEquals(false, subset.editor?.grid)
    }

    @Test
    fun mergesPartialAndCompleteTemplates() {
        val base = SavedProfile(
            EditorSettings(
                grid = false,
                frames = listOf("tapestry:frame-2"),
                styles = mapOf("sbo:other" to mapOf("frame" to mapOf("bgColor" to "#ffffffff")))
            ),
            mapOf("sbo:other" to HudLayout(offsetX = 5f))
        )
        val partial = sample.subset(setOf("tapestry:frame-1"), styles = true, settings = false)
            .merge(base, settings = false, styles = true, complete = false)
        assertEquals(setOf("sbo:other", "tapestry:frame-1"), partial.elements.keys)
        assertEquals(listOf("tapestry:frame-2", "tapestry:frame-1"), partial.editor.frames)
        assertTrue("sbo:other" in partial.editor.styles && "tapestry:frame-1" in partial.editor.styles)

        val full = sample.merge(base, settings = true, styles = true, complete = true)
        assertEquals(sample.elements, full.elements)
        assertEquals(true, full.editor.grid)
        assertEquals(listOf("tapestry:frame-1"), full.editor.frames)
    }

    @Test
    fun hiddenColorsFollowTheStyles() {
        val frame = "tapestry:frame-1|frame|bgColor"
        val loot = "sbo:diana_loot|frame|bgColor"
        val template = sample.copy(editor = sample.editor?.copy(hiddenColors = setOf(frame, loot, "broken")))
        val one = setOf("tapestry:frame-1")
        assertEquals(setOf(frame), template.subset(one, styles = true, settings = false).editor?.hiddenColors)
        assertEquals(setOf(frame), template.subset(one, styles = true, settings = true).editor?.hiddenColors)
        assertEquals(emptySet<String>(), template.subset(one, styles = false, settings = true).editor?.hiddenColors)

        val own = setOf(frame, "sbo:diana_loot|title|color", "sbo:other|frame|bgColor")
        val base = SavedProfile(EditorSettings(frames = listOf("tapestry:frame-1"), hiddenColors = own), mapOf("tapestry:frame-1" to HudLayout()))
        val beside = template.merge(base, settings = false, styles = true, complete = false).editor
        assertEquals(listOf("tapestry:frame-1", "tapestry:frame-2"), beside.frames)
        assertEquals(setOf(frame, "sbo:other|frame|bgColor", "tapestry:frame-2|frame|bgColor", loot, "broken"), beside.hiddenColors)
        for (complete in listOf(true, false)) assertEquals(own, template.merge(base, settings = true, styles = false, complete = complete).editor.hiddenColors)
        for (settings in listOf(true, false)) {
            assertEquals(setOf(frame, loot, "broken"), template.merge(base, settings, styles = true, complete = true).editor.hiddenColors)
        }
    }

    @Test
    fun exportsAndReadsZipArchivesWithImages(@TempDir temp: Path) {
        val textures = temp.resolve("textures")
        val out = temp.resolve("templates")
        Files.createDirectories(textures)
        val png = byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10)
        Files.write(textures.resolve("banner.png"), png)

        val zip = sample.export(out, textures)
        val (loaded, images) = HudTemplate.archive(zip)
        assertEquals(sample, loaded)
        assertEquals(setOf("banner.png"), images.keys)
        assertArrayEquals(png, images["banner.png"])

        val renamed = loaded.renameImages(mapOf("banner.png" to "banner-2.png"))
        assertEquals(setOf("banner-2.png"), renamed.images())
    }

    @Test
    fun rejectsMalformedCodesAndUnsafeArchives(@TempDir temp: Path) {
        assertThrows(IllegalArgumentException::class.java) { HudTemplate.decode("BAD:abc") }
        val badScale = gzipCode("""{"version":1,"editor":{"context":"GAME"},"elements":{"a":{"anchor":"TOP_LEFT","offsetX":0,"offsetY":0,"scale":9.0,"opacity":1.0,"overrides":{}}}}""")
        assertThrows(IllegalArgumentException::class.java) { HudTemplate.decode(badScale) }
        val badFrame = gzipCode("""{"version":1,"editor":{"context":"GAME","frames":["bad:id"]},"elements":{}}""")
        assertThrows(IllegalArgumentException::class.java) { HudTemplate.decode(badFrame) }

        val traversal = temp.resolve("bad.zip")
        Files.newOutputStream(traversal).use { out -> ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("layout.json"))
            zip.write("""{"version":1,"editor":{"context":"GAME"},"elements":{}}""".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("textures/../evil.png"))
            zip.write(byteArrayOf(1, 2, 3))
            zip.closeEntry()
        } }
        assertThrows(IllegalArgumentException::class.java) { HudTemplate.archive(traversal) }
    }

    private fun gzipCode(json: String): String {
        val buffer = ByteArrayOutputStream()
        GZIPOutputStream(buffer).use { it.write(json.toByteArray()) }
        return "TAP1:" + Base64.getEncoder().encodeToString(buffer.toByteArray())
    }

    @Test
    fun textsAndAreasTravelWithTheirElements() {
        val text = "tapestry:text-1"
        val editor = EditorSettings(
            texts = listOf(text, "tapestry:text-2"),
            areas = mapOf(text to AreaRule(true, setOf("DUNGEONS")), "minecraft:hotbar" to AreaRule(false, setOf("HUB"))),
            styles = mapOf(text to mapOf("text" to mapOf("customText" to "{purse} | äß 😀")))
        )
        val template = HudTemplate(HudTemplate.VERSION, editor, mapOf(text to HudLayout()))
        val back = HudTemplate.decode(template.code())
        assertEquals(template, back)
        assertEquals(editor.areas, back.subset(back.ids(), styles = true, settings = true).editor?.areas)
        val part = back.subset(setOf(text), styles = true, settings = false)
        assertEquals(listOf(text), part.editor?.texts)
        assertEquals(setOf(text), part.editor?.areas?.keys)
        val base = SavedProfile(EditorSettings(texts = listOf("tapestry:text-3"), areas = mapOf("minecraft:chat" to AreaRule())), emptyMap())
        val merged = part.merge(base, settings = false, styles = true, complete = false)
        assertEquals(listOf("tapestry:text-3", text), merged.editor.texts)
        assertEquals(setOf("minecraft:chat", text), merged.editor.areas.keys)
    }

    @Test
    fun groupsTravelWithTheirElements() {
        val ids = listOf("a:1", "a:2", "a:3")
        val template = HudTemplate(HudTemplate.VERSION, EditorSettings(groups = mapOf("GAME" to listOf(ids))), ids.associateWith { HudLayout() })
        val base = SavedProfile(EditorSettings(groups = mapOf("GAME" to listOf(listOf("a:1", "b:1", "b:2"), listOf("a:2", "b:3")), "CHAT" to listOf(listOf("b:1", "b:2")))), emptyMap())
        for (settings in listOf(true, false)) assertEquals(template.editor?.groups, template.merge(base, settings, styles = true, complete = true).editor.groups)
        val partial = template.merge(base, settings = false, styles = true, complete = false).editor.groups
        assertEquals(mapOf("GAME" to listOf(listOf("b:1", "b:2"), ids), "CHAT" to listOf(listOf("b:1", "b:2"))), partial)
    }

    @Test
    fun anImportKeepsTheSetupOfTheOwnEditor() {
        val own = EditorSettings(toured = true, simple = false, panelX = 0f, grid = false, sbo = false)
        val shared = HudTemplate(HudTemplate.VERSION, EditorSettings(toured = false, simple = true, panelX = 1f, grid = true, petHud = true), emptyMap())
        val editor = shared.merge(SavedProfile(own, emptyMap()), settings = true, styles = true, complete = true).inEditorOf(own).editor
        assertEquals(EditorSettings(petHud = true).withEditorOf(own).copy(sbo = true, vanilla = true), editor)
        assertTrue(editor.toured && editor.panelX == 0f && !editor.grid && !editor.simple)
    }

    @Test
    fun anOldHeldElementGetsAKey() {
        val json = """{"version": 1, "editor": {"areas": {"a:1": {"held": true}, "a:2": {"held": true, "key": "key.keyboard.k"}}}, "elements": {}}"""
        val areas = requireNotNull(HudTemplate.read(json.toByteArray()).editor).areas
        assertNotNull(areas.getValue("a:1").key)
        assertEquals("key.keyboard.k", areas.getValue("a:2").key)
    }

    @Test
    fun anImportedTextNeverReplacesAnOwnOne() {
        val id = "tapestry:text-1"
        fun profile(text: String) = EditorSettings(texts = listOf(id), styles = mapOf(id to mapOf("text" to mapOf("customText" to text))))
        val part = HudTemplate(HudTemplate.VERSION, profile("theirs"), mapOf(id to HudLayout(offsetX = 9f)))
        val base = SavedProfile(profile("mine"), mapOf(id to HudLayout()))
        val merged = part.merge(base, settings = false, styles = true, complete = false)
        assertEquals(listOf(id, "tapestry:text-2"), merged.editor.texts)
        assertEquals("mine", merged.editor.styles.getValue(id).getValue("text")["customText"])
        assertEquals("theirs", merged.editor.styles.getValue("tapestry:text-2").getValue("text")["customText"])
        assertEquals(9f, merged.elements.getValue("tapestry:text-2").offsetX)

        val same = HudTemplate(HudTemplate.VERSION, base.editor, base.elements).merge(base, settings = false, styles = true, complete = false)
        assertEquals(listOf(id), same.editor.texts)
    }
}
