package com.example.pocketlauncher.ui.main
import com.example.pocketlauncher.library.ScraperMatching
import org.junit.Assert.*
import org.junit.Test
class ScraperMatchingTest {
    @Test fun normalizedNames(){
        assertEquals(ScraperMatching.normalized("Pokémon - Red Version (USA, Europe).gb"),ScraperMatching.normalized("Pokemon Red Version"))
        assertEquals("The Legend of Zelda",ScraperMatching.clean("Legend of Zelda, The (USA) [!].gb"))
        assertNotEquals(ScraperMatching.normalized("Pokemon Red"),ScraperMatching.normalized("Pokemon Blue"))
    }
    @Test fun platformIds(){
        assertEquals(4,ScraperMatching.platform("GB"))
        assertEquals(41,ScraperMatching.platform("GBC"))
        assertEquals(5,ScraperMatching.platform("GBA"))
    }
}
