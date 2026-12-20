package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.library.*
import com.example.pocketlauncher.ui.home.SampleGame
import org.junit.Assert.*
import org.junit.Test

class PspCatalogTest {
    @Test fun serialMatchesFullTitleEvenWithTruncatedEmbeddedTitle(){
        val source="""
            clrmamepro (
              name "Sony - PlayStation Portable"
            )
            game (
              name "Castlevania - The Dracula X Chronicles (USA)"
              region "USA"
              serial "ULUS-10277"
              rom ( name "Castlevania - The Dracula X Chronicles (USA).iso" serial "ULUS-10277" )
            )
            game (
              name "Castlevania - The Dracula X Chronicles (USA) (v1.02)"
              region "USA"
              rom ( name "Castlevania - The Dracula X Chronicles (USA) (v1.02).iso" serial "ULUS-10277" )
            )
        """.trimIndent()
        val records=LibretroDat.parse(source)
        assertEquals("ULUS-10277",records[0].serial)
        assertEquals("ULUS-10277",records[1].serial)
        val record=PspCatalog.match(PspCatalog.index(records),"ULUS10277","renamed.iso","Castlevania The Dracula X","USA")
        assertEquals("Castlevania - The Dracula X Chronicles (USA)",record?.name)
        val names=listOf("Castlevania - The Dracula X Chronicles (Europe).png","Castlevania - The Dracula X Chronicles (USA) (v1.02).png","Castlevania - The Dracula X Chronicles (USA).png")
        assertEquals(names.last(),ArtworkMatch.choosePsp(names,"renamed.iso",record!!.name,"Castlevania The Dracula X","USA"))
        assertEquals(names[1],ArtworkMatch.choosePsp(names.dropLast(1),"renamed.iso",record.name,"Castlevania The Dracula X","USA"))
        assertNull(ArtworkMatch.choosePsp(names.take(1),"renamed.iso",record.name,"Castlevania The Dracula X","USA"))
    }
    @Test fun ambiguousSerialDoesNotGuess(){
        val index=PspCatalog.index(listOf(DatRecord(name="Game A (USA)",serial="ULUS-10277"),DatRecord(name="Game B (USA)",serial="ULUS-10277")))
        assertNull(PspCatalog.match(index,"ULUS10277","random.iso","Unknown","USA"))
        assertNull(PspCatalog.match(index,"ULUS00000","Game A.iso","Game A","USA"))
    }
    @Test fun embeddedIconIsNotABoxCover(){
        val game=SampleGame("Example","PSP disc image",0L,artPath="/cache/test_psp_icon.png")
        assertTrue(game.hasEmbeddedIcon)
        assertFalse(game.hasCoverArt)
        assertTrue(game.copy(artPath="/cache/test_libretro.png").hasCoverArt)
        assertFalse(game.copy(artPath="").hasCoverArt)
    }
}
