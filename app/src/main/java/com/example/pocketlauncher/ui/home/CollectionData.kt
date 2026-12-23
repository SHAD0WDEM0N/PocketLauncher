package com.example.pocketlauncher.ui.home

data class SampleGame(
    val title: String, val subtitle: String, val color: Long,
    val uri: String = "", val fileName: String = "", val sha1: String = "", val crc: String = "",
    val headerTitle: String = "", val region: String = "", val year: String = "",
    val developer: String = "", val publisher: String = "", val artPath: String = "",
    val matched: Boolean = false, val canonicalName: String = "", val language: String = "",
    val tgdbId: Int = 0, val overview: String = "",
    val discPlan: com.example.pocketlauncher.library.DiscPlan? = null,
    val discId: String = ""
) {
    val hasEmbeddedIcon get()=artPath.endsWith("_psp_icon.png",true)
    val hasCoverArt get()=artPath.isNotBlank()&&!hasEmbeddedIcon
}
data class SampleSystem(val name: String, val shortName: String, val games: List<SampleGame>)
val emptySystems = listOf(
    SampleSystem("Game Boy", "GB", emptyList()),
    SampleSystem("Game Boy Color", "GBC", emptyList()),
    SampleSystem("Game Boy Advance", "GBA", emptyList()),
    SampleSystem("NES", "NES", emptyList()),
    SampleSystem("Super Nintendo", "SNES", emptyList()),
    SampleSystem("Mega Drive", "MD", emptyList()),
    SampleSystem("Master System", "SMS", emptyList()),
    SampleSystem("Game Gear", "GG", emptyList()),
    SampleSystem("PlayStation", "PS1", emptyList()),
    SampleSystem("PlayStation Portable", "PSP", emptyList()),
    SampleSystem("Dreamcast", "DC", emptyList()),
    SampleSystem("Nintendo 64", "N64", emptyList()),
    SampleSystem("GameCube", "GC", emptyList()),
    SampleSystem("PC Engine", "PCE", emptyList()),
    SampleSystem("Neo Geo Pocket", "NGPC", emptyList()),
    SampleSystem("WonderSwan", "WS", emptyList()),
    SampleSystem("Nintendo DS", "NDS", emptyList()),
    SampleSystem("Sega Saturn", "SAT", emptyList())
)
val settingsItems = listOf("Choose ROM folder", "Rescan / refresh artwork", "Controller diagnostics", "Scraper settings", "Quick menu shortcut", "PocketLauncher update", "BIOS", "Manage systems", "Appearance", "Default home app", "Personalisation", "GPU diagnostics", "Tester diagnostics", "Licences", "Menu sounds", "Background music", "Return")
