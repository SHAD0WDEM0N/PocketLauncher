package com.example.pocketlauncher.ui.museum

data class CollectorProfile(val boxAspect: Float, val boxDepth: Float)

/** Stylised, representative proportions rather than measurements of every regional packaging variant. */
object CollectorProfiles {
    private val profiles = mapOf(
        "GB"   to CollectorProfile(.98f,.14f),
        "GBC"  to CollectorProfile(.98f,.14f),
        "GBA"  to CollectorProfile(.98f,.14f),
        "NES"  to CollectorProfile(.73f,.14f),
        "SNES" to CollectorProfile(1.42f,.16f),
        "MD"   to CollectorProfile(.72f,.17f),
        "SMS"  to CollectorProfile(.72f,.14f),
        "GG"   to CollectorProfile(.86f,.14f),
        "PS1"  to CollectorProfile(1.12f,.10f),
        "PSP"  to CollectorProfile(.58f,.10f),
        "DC"   to CollectorProfile(1.0f,.09f),
        "N64"  to CollectorProfile(1.43f,.15f),
        "GC"   to CollectorProfile(.71f,.09f),
        "PCE"  to CollectorProfile(1.14f,.09f),
        "NGPC" to CollectorProfile(.80f,.14f),
        "WS"   to CollectorProfile(.76f,.14f),
        "NDS"  to CollectorProfile(1.10f,.10f),
        "SAT"  to CollectorProfile(1.0f,.10f)
    )
    val supported: Set<String> get() = profiles.keys
    fun forSystem(system: String): CollectorProfile = profiles[system] ?: profiles.getValue("GB")
}
