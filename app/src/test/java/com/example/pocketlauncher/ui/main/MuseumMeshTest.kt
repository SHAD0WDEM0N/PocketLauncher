package com.example.pocketlauncher.ui.main
import com.example.pocketlauncher.ui.museum.*
import org.junit.Assert.*
import org.junit.Test

class MuseumMeshTest {
    @Test fun geometryHasDepthAndFiniteNormals() {
        for(system in listOf("GB","GBC","GBA")) for(model in listOf(MuseumMeshes.box(system),MuseumMeshes.cartridge(system))) {
            val points=model.faces.flatMap{it.vertices}
            assertTrue(points.maxOf{it.z}-points.minOf{it.z}>.1f)
            assertTrue(model.faces.all{it.normal.dot(it.normal)>.99f})
            assertEquals(2,model.labels.size)
            assertTrue(points.all{val p=it.rotated(180f,35f); p.x.isFinite() && p.y.isFinite() && p.z.isFinite()})
        }
    }
    @Test fun modelProportionsAndRotation() {
        assertTrue(MuseumMeshes.cartridge("GBA").width > MuseumMeshes.cartridge("GBA").height)
        assertTrue(MuseumMeshes.cartridge("GB").height > MuseumMeshes.cartridge("GB").width)
        assertEquals(-1f,Vec3(0f,0f,1f).rotated(180f,0f).z,.001f)
        assertTrue(MuseumMeshes.cartridge("GBC").faces.size > MuseumMeshes.cartridge("GB").faces.size)
    }
}
