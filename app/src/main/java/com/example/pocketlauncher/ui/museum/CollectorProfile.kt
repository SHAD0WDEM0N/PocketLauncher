package com.example.pocketlauncher.ui.museum

/** Library presentation only; never changes a ROM, core, artwork file or gameplay graphics profile. */
enum class CollectorView { BOX, MEDIA }

data class CollectorProfile(
    val boxAspect: Float,
    val boxDepth: Float,
    val mediaAspect: Float,
    val mediaDepth: Float,
    val corner: Float,
    val shell: Long,
    val mediaName: String = "Cartridge"
)

/** Stylised, representative proportions rather than measurements of every regional packaging variant. */
object CollectorProfiles {
    private val profiles = mapOf(
        "GB"   to CollectorProfile(.98f,.14f,.87f,.13f,.035f,0xFFB2B3AC),
        "GBC"  to CollectorProfile(.98f,.14f,.90f,.14f,.045f,0xFF665E8B),
        "GBA"  to CollectorProfile(.98f,.14f,1.73f,.16f,.075f,0xFF464854),
        "NES"  to CollectorProfile(.73f,.14f,.76f,.12f,.030f,0xFFB5B5B1),
        "SNES" to CollectorProfile(1.42f,.16f,1.45f,.14f,.058f,0xFF999DA4),
        "MD"   to CollectorProfile(.72f,.17f,1.30f,.17f,.065f,0xFF353841),
        "SMS"  to CollectorProfile(.72f,.14f,.92f,.14f,.042f,0xFF3F424B),
        "GG"   to CollectorProfile(.86f,.14f,1.23f,.15f,.060f,0xFF444851),
        "PS1"  to CollectorProfile(1.12f,.10f,1f,.022f,.035f,0xFFC3C8D4,"Disc")
    )
    val supported: Set<String> get() = profiles.keys
    fun forSystem(system: String): CollectorProfile = profiles[system] ?: profiles.getValue("GB")
    fun boxName(system: String) = if(system == "PS1") "Jewel case" else "Box"
    fun viewName(system: String, view: CollectorView) =
        if(view == CollectorView.BOX) boxName(system) else forSystem(system).mediaName
    fun other(view: CollectorView) = if(view == CollectorView.BOX) CollectorView.MEDIA else CollectorView.BOX
}
