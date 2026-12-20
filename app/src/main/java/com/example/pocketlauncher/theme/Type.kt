package com.example.pocketlauncher.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Typography

// Use Android's scalable, readable sans-serif for all launcher text.
val PocketFontFamily = FontFamily.SansSerif

val Typography = Typography(
    displayLarge = TextStyle(fontFamily=PocketFontFamily,fontWeight=FontWeight.SemiBold,fontSize=28.sp,letterSpacing=.25.sp),
    headlineMedium = TextStyle(fontFamily=PocketFontFamily,fontWeight=FontWeight.SemiBold,fontSize=18.sp,letterSpacing=0.sp),
    titleMedium = TextStyle(fontFamily=PocketFontFamily,fontWeight=FontWeight.SemiBold,fontSize=16.sp,letterSpacing=0.sp),
    bodyLarge = TextStyle(fontFamily=PocketFontFamily,fontWeight=FontWeight.Normal,fontSize=16.sp,letterSpacing=0.sp),
    bodyMedium = TextStyle(fontFamily=PocketFontFamily,fontWeight=FontWeight.Normal,fontSize=14.sp,letterSpacing=0.sp),
    bodySmall = TextStyle(fontFamily=PocketFontFamily,fontWeight=FontWeight.Normal,fontSize=12.sp,letterSpacing=0.sp),
    labelSmall = TextStyle(fontFamily=PocketFontFamily,fontWeight=FontWeight.Medium,fontSize=11.sp,letterSpacing=0.sp)
)
