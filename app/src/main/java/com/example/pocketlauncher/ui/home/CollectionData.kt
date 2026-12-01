package com.example.pocketlauncher.ui.home

data class SampleGame(val title: String, val subtitle: String, val color: Long)
data class SampleSystem(val name: String, val shortName: String, val games: List<SampleGame>)

// Fictional demonstration entries. No ROMs or commercial cover art are bundled.
val sampleSystems = listOf(
    SampleSystem("Game Boy", "GB", listOf(
        SampleGame("Moon Circuit", "Arcade", 0xFF687C51), SampleGame("Pocket Quest", "Adventure", 0xFF879566),
        SampleGame("Star Courier", "Action", 0xFF516B70), SampleGame("Tiny Dungeons", "Puzzle", 0xFF8A7561),
        SampleGame("River Run", "Racing", 0xFF537D73))),
    SampleSystem("Game Boy Color", "GBC", listOf(
        SampleGame("Crystal Grove", "Adventure", 0xFF518D81), SampleGame("Night Shift", "Action", 0xFF695D9B),
        SampleGame("Sunset Rally", "Racing", 0xFFB37C52), SampleGame("Garden Tales", "Puzzle", 0xFF769858),
        SampleGame("Orbit Patrol", "Arcade", 0xFF536F9B))),
    SampleSystem("Game Boy Advance", "GBA", listOf(
        SampleGame("Ember Valley", "Adventure", 0xFFAD654B), SampleGame("Skybound", "Action", 0xFF467E9D),
        SampleGame("Jade Frontier", "Role-playing", 0xFF41816F), SampleGame("Golden Ruins", "Adventure", 0xFFA59052),
        SampleGame("Neon Drift", "Racing", 0xFF905E91)))
)
