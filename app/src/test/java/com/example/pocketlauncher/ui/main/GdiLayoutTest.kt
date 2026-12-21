package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.library.DiscSource
import com.example.pocketlauncher.library.GdiLayout
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class GdiLayoutTest {
    private fun source(path: String, size: Long) = DiscSource(path, "content://test/$path", size)
    private val entry = source("DC/Game/Game.gdi", 120)
    private val sources = listOf(entry,
        source("DC/Game/tracks/Data track.bin", 2352L * 10),
        source("DC/Game/tracks/Audio.raw", 2352L * 10),
        source("DC/Game/High.bin", 2048L * 10))
    private val descriptor = """
        3
        1 0 4 2352 "tracks/Data track.bin" 0
        2 450 0 2352 tracks/Audio.raw 0
        3 45000 4 2048 High.bin 0
    """.trimIndent()

    @Test fun aliasesValidatedTracksAndPreservesGeometry() {
        val plan = GdiLayout.plan(entry, sources) { descriptor }
        assertEquals("f0.gdi", plan.entry)
        assertEquals(listOf("f0.gdi", "f1.bin", "f2.raw", "f3.bin"), plan.members.map { it.name })
        assertEquals("3\n1 0 4 2352 f1.bin 0\n2 450 0 2352 f2.raw 0\n3 45000 4 2048 f3.bin 0\n", plan.members.first().text)
        assertTrue(plan.members.drop(1).all { it.text == null })
    }

    @Test fun acceptsBomAndWindowsSeparators() {
        val plan = GdiLayout.plan(entry, sources) { "\uFEFF" + descriptor.replace("tracks/", "tracks\\").replace("\n", "\r\n") }
        assertEquals(4, plan.members.size)
    }

    @Test fun rejectsTraversalAbsoluteMissingAndAmbiguousTracks() {
        for (ref in listOf("../High.bin", "/High.bin", "C:\\High.bin", "Missing.bin")) {
            reject(descriptor.replace("High.bin", ref))
        }
        reject(descriptor, sources + source("DC/Game/HIGH.BIN", 2048L * 10))
    }

    @Test fun rejectsUnsupportedGeometryAndTruncatedDescriptors() {
        for (bad in listOf(
            descriptor.replaceFirst("3\n", "4\n"),
            descriptor.replace("2 450 0", "2 450 4"),
            descriptor.replace("3 45000", "3 44999"),
            descriptor.replace("3 45000 4 2048", "3 45000 4 512"),
            descriptor.replace("High.bin 0", "High.bin 20480"),
            descriptor.replace("High.bin 0", "High.bin 1"),
            descriptor + "\n4 50000 4 2048 High.bin 0",
            " ".repeat(GdiLayout.MAX_DESCRIPTOR_BYTES + 1))) reject(bad)
    }

    @Test fun rejectsInvalidTrackBytes() {
        reject(descriptor, sources.dropLast(1) + source("DC/Game/High.bin", 2049))
    }

    private fun reject(text: String, catalog: List<DiscSource> = sources) {
        try {
            GdiLayout.plan(entry, catalog) { text }
            fail("Accepted invalid GDI")
        } catch (_: IOException) {}
    }
}
