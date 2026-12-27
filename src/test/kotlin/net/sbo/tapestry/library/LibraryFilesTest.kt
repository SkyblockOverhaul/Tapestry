package net.sbo.tapestry.library

import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class LibraryFilesTest {
    @Test
    fun longNamesStaySafeWithANumber(@TempDir dir: Path) {
        val folder = dir.resolve("library")
        Files.createDirectories(folder)
        val names = (1..3).map { i ->
            val file = Files.writeString(dir.resolve("$i"), "content $i")
            LibraryFiles.copyInto(folder, file, "a".repeat(200) + ".png")
        }
        assertEquals(3, names.toSet().size)
        for (name in names) assertTrue(LibraryFiles.safe(name) && name.endsWith(".png"), name)
    }
}
