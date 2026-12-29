package net.sbo.tapestry.library

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class BoldFileTest {
    private val files = listOf("arial.ttf", "arialbd.ttf", "Roboto-Bold.ttf", "Roboto-Light.ttf", "Roboto-Regular.ttf", "Roboto-SemiBold.ttf", "Some Font.otf")

    @Test
    fun aFontFindsItsBoldFile() {
        assertEquals("arialbd.ttf", BoldFile.of("arial.ttf", files))
        assertEquals("Roboto-Bold.ttf", BoldFile.of("Roboto-Regular.ttf", files))
        assertEquals("Some Font Bold.otf", BoldFile.of("Some Font.otf", files + "Some Font Bold.otf"))
    }

    @Test
    fun otherWeightsAndBoldFilesHaveNone() {
        for (name in listOf("Roboto-Light.ttf", "Roboto-Bold.ttf", "Roboto-SemiBold.ttf", "arialbd.ttf", "Some Font.otf")) assertNull(BoldFile.of(name, files))
    }
}
