package com.example.pocketlauncher.ui.main
import com.example.pocketlauncher.library.ArtworkMatch
import com.example.pocketlauncher.ui.museum.MuseumMeshes
import org.junit.Assert.*
import org.junit.Test
class ArtworkMatchTest{
    @Test fun exactAndRegional(){
        val names=listOf("Example (USA).png","Example (Japan).png","Example 2 (USA).png")
        assertEquals(names[0],ArtworkMatch.choose(names,"Example (USA).gba","","Example","USA"))
        assertEquals(names[1],ArtworkMatch.choose(names,"Example.gba","","Example","Japan"))
        // No region in the file name: prefer the USA release rather than showing nothing.
        assertEquals(names[0],ArtworkMatch.choose(names,"Example.gba","","Example",""))
        assertNull(ArtworkMatch.choose(names,"Example (Europe).gba","","Example",""))
        val releases=listOf("Game (USA) (Beta).png","Game (Europe).png","Game (USA) (Rev 1).png","Game (USA).png")
        assertEquals("Game (USA).png",ArtworkMatch.choose(releases,"Game.z64","","Game",""))
        assertNull(ArtworkMatch.choose(names,"Unrelated.gba","","Unrelated",""))
    }
    @Test fun exactPathsAcrossConsoleFormats(){
        val cases=mapOf("nes" to "NES", "sfc" to "SNES", "md" to "Mega Drive",
            "sms" to "Master System","gg" to "Game Gear","chd" to "PlayStation",
            "cue" to "PS1 disc","m3u" to "PS1 playlist")
        for((extension,title) in cases){
            val name="$title (USA)"
            assertEquals("$name.png",ArtworkMatch.exactCandidates("$name.$extension","",title).first())
        }
        assertEquals("A _ B (USA).png",ArtworkMatch.exactCandidates("A & B (USA).nes","","A & B").first())
        assertEquals(listOf("Exact (Japan).png","Alternate (USA).png","Exact.png"),
            ArtworkMatch.exactCandidates("Alternate (USA).sfc","Exact (Japan)","Exact"))
    }
    @Test fun regionalGuessesNeedNoIndex(){
        val conker=ArtworkMatch.regionalCandidates("Conker's Bad Fur Day (U) [!].z64","Conker's Bad Fur Day","")
        assertEquals("Conker's Bad Fur Day (USA).png",conker.first())
        assertTrue("Legend of Zelda, The - Ocarina of Time (USA).png" in
            ArtworkMatch.regionalCandidates("The Legend of Zelda - Ocarina of Time.z64","",""))
        assertEquals("Game (Japan).png",ArtworkMatch.regionalCandidates("Game.z64","","Japan").first())
    }
    @Test fun betasDoNotBlockAKnownRegionAndLinksAreFollowed(){
        val names=listOf("Game (USA) (Beta).png","Game (USA).png","Game (Europe).png")
        assertEquals("Game (USA).png",ArtworkMatch.choose(names,"Game (Uncensored).z64","","Game","USA"))
        assertEquals("Game (USA).png",ArtworkMatch.linkTarget("Game (USA).png".toByteArray()))
        assertNull(ArtworkMatch.linkTarget("<html>not found</html>".toByteArray()))
    }
    @Test fun adaptiveShape(){
        assertEquals(1f,MuseumMeshes.collectorCase(1f).width,.001f)
        assertEquals(1.4f,MuseumMeshes.collectorCase(1.4f).width,.001f)
    }
}
