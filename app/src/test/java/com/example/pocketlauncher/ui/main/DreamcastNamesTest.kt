package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.library.ArtworkMatch
import com.example.pocketlauncher.library.DreamcastNames
import com.example.pocketlauncher.library.ScraperMatching
import org.junit.Assert.*
import org.junit.Test

class DreamcastNamesTest {
    @Test fun goodDumpNamesFromDevice(){
        assertEquals(DreamcastNames.Info("Sonic Adventure","USA"),DreamcastNames.parse("Sonic Adventure v1.005(Sega)(NTSC)(US)(M5)[!].gdi"))
        assertEquals(DreamcastNames.Info("Spider-Man","USA"),DreamcastNames.parse("Spider-Man v1.000(Activision)(NTSC)(US)[!].GDI"))
        assertEquals(DreamcastNames.Info("Crazy Taxi","Europe"),DreamcastNames.parse("Crazy Taxi (Europe).chd"))
        assertEquals("Sonic Adventure",ScraperMatching.clean("Sonic Adventure.gdi"))
        assertEquals(DreamcastNames.Info("Spider-Man","USA"),DreamcastNames.parse("Spider-Man v1.000(Activision)(NTSC)(US)[!].CDI"))
        assertEquals("Crazy Taxi",ScraperMatching.clean("Crazy Taxi.cdi"))
        assertEquals("Crazy Taxi (Europe).png",ArtworkMatch.dreamcastCandidates("Crazy Taxi (Europe).cdi","","Crazy Taxi","Europe").first())
    }
    @Test fun retainDiscNumbersAndMeaningfulParentheses(){
        assertEquals("Shenmue (Disc 2)",DreamcastNames.parse("Shenmue v1.001(Sega)(US)(Disc 2)[!].gdi").title)
        assertEquals("Shenmue (Disc 1)",DreamcastNames.parse("Shenmue (Disc 1) (USA).chd").title)
        assertEquals("Sonic Adventure - Limited Edition",DreamcastNames.parse("Sonic Adventure - Limited Edition (USA).gdi").title)
        assertEquals("Game (Special Edition)",DreamcastNames.parse("Game (Special Edition) (Japan).gdi").title)
        assertEquals("Game v2.0 Championship",DreamcastNames.parse("Game v2.0 Championship.gdi").title)
    }
    @Test fun preferCorrectRegionalCoverWithoutFuzzyTitle(){
        val name="Sonic Adventure v1.005(Sega)(NTSC)(US)(M5)[!].gdi"
        val info=DreamcastNames.parse(name)
        val candidates=ArtworkMatch.dreamcastCandidates(name,"",info.title,info.region)
        assertEquals("Sonic Adventure (USA).png",candidates.first())
        val covers=listOf("Sonic Adventure (Japan).png","Sonic Adventure (USA).png","Sonic Adventure 2 (USA).png")
        assertEquals("Sonic Adventure (USA).png",ArtworkMatch.chooseDreamcast(covers,name,"",info.title,info.region))
        assertNull(ArtworkMatch.chooseDreamcast(listOf("Sonic Adventure 2 (USA).png"),name,"",info.title,info.region))
        assertEquals("Spider-Man (USA).png",ArtworkMatch.dreamcastCandidates("Spider-Man v1.000(Activision)(NTSC)(US)[!].gdi","","Spider-Man","").first())
    }
}
