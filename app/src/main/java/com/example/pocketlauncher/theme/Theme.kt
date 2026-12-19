package com.example.pocketlauncher.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember

/** Explicit handheld appearance: no dependency on Android's dynamic palette. */
@Composable
fun PocketLauncherTheme(appearance:PocketAppearance=PocketAppearance.BLACK,content:@Composable ()->Unit){
    val palette=paletteFor(appearance)
    val scheme=remember(appearance){
        if(appearance==PocketAppearance.WHITE)lightColorScheme(
            primary=palette.accent,onPrimary=palette.onAccent,primaryContainer=palette.accentContainer,onPrimaryContainer=palette.text,
            background=palette.background,onBackground=palette.text,surface=palette.surface,onSurface=palette.text,
            surfaceVariant=palette.surfaceAlt,onSurfaceVariant=palette.muted,outline=palette.border,
            secondary=palette.muted,onSecondary=palette.background,error=palette.error
        )else darkColorScheme(
            primary=palette.accent,onPrimary=palette.onAccent,primaryContainer=palette.accentContainer,onPrimaryContainer=palette.text,
            background=palette.background,onBackground=palette.text,surface=palette.surface,onSurface=palette.text,
            surfaceVariant=palette.surfaceAlt,onSurfaceVariant=palette.muted,outline=palette.border,
            secondary=palette.muted,onSecondary=palette.background,error=palette.error
        )
    }
    CompositionLocalProvider(LocalPocketPalette provides palette){
        MaterialTheme(colorScheme=scheme,typography=Typography,content=content)
    }
}
