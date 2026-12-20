package com.example.pocketlauncher.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.pocketlauncher.personalisation.PocketAccent

enum class PocketAppearance(val label:String){
    BLACK("Jet Black"),
    WHITE("Pearl White");
    companion object{
        fun fromStored(value:String?)=entries.firstOrNull{it.name==value}?:BLACK
    }
}

/** Neutral background; the early-2000s colour lives on the controls and hardware art. */
data class PocketPalette(
    val background:Color,val surface:Color,val surfaceAlt:Color,
    val panelTop:Color,val panelBottom:Color,val focusTop:Color,val focusBottom:Color,
    val border:Color,val bevel:Color,val text:Color,val muted:Color,val subtle:Color,
    val accent:Color,val accentContainer:Color,val onAccent:Color,val glow:Color,
    val track:Color,val shelfTop:Color,val shelfBottom:Color,val success:Color,val error:Color
)

private val jetBlack=PocketPalette(
    background=Color(0xFF000000),surface=Color(0xFF17191F),surfaceAlt=Color(0xFF252832),
    panelTop=Color(0xFF2A2E38),panelBottom=Color(0xFF15171D),
    focusTop=Color(0xFF304967),focusBottom=Color(0xFF19283E),
    border=Color(0xFF687181),bevel=Color(0xFFCED5E2),
    text=Color(0xFFF4F5F8),muted=Color(0xFFC6CCD5),subtle=Color(0xFF9AA4B5),
    accent=Color(0xFFA7D5FF),accentContainer=Color(0xFF233B63),onAccent=Color(0xFF0D1426),
    glow=Color(0xFF729FF2),track=Color(0xFF323743),
    shelfTop=Color(0xFF30343C),shelfBottom=Color(0xFF101114),
    success=Color(0xFF65D7AD),error=Color(0xFFFF818A)
)
private val pearlWhite=PocketPalette(
    background=Color(0xFFFFFFFF),surface=Color(0xFFF1F3F6),surfaceAlt=Color(0xFFE3E6ED),
    panelTop=Color(0xFFFAFBFD),panelBottom=Color(0xFFDDE1E8),
    focusTop=Color(0xFFE5EDFF),focusBottom=Color(0xFFC9D7F0),
    border=Color(0xFF8892A4),bevel=Color(0xFFFFFFFF),
    text=Color(0xFF161C29),muted=Color(0xFF3F4958),subtle=Color(0xFF596274),
    accent=Color(0xFF244B91),accentContainer=Color(0xFFD4E2FF),onAccent=Color(0xFFFFFFFF),
    glow=Color(0xFF89A4D7),track=Color(0xFFCDD2DB),
    shelfTop=Color(0xFFD3D7DF),shelfBottom=Color(0xFFF1F2F5),
    success=Color(0xFF16664B),error=Color(0xFFB32637)
)
fun paletteFor(appearance:PocketAppearance,choice:PocketAccent=PocketAccent.OCEAN):PocketPalette{
    val light=appearance==PocketAppearance.WHITE
    val base=if(light)pearlWhite else jetBlack
    if(choice==PocketAccent.OCEAN)return base
    val accent=when(choice){
        PocketAccent.OCEAN->base.accent
        PocketAccent.MINT->if(light)Color(0xFF12675D) else Color(0xFF9CE3CA)
        PocketAccent.AMBER->if(light)Color(0xFF815100) else Color(0xFFFFD288)
        PocketAccent.VIOLET->if(light)Color(0xFF62428E) else Color(0xFFD6B9FF)
        PocketAccent.ROSE->if(light)Color(0xFF9A344D) else Color(0xFFFFB5C5)
    }
    val focusTop=lerp(base.panelTop,accent,if(light).13f else .19f)
    val focusBottom=lerp(base.panelBottom,accent,if(light).19f else .14f)
    return base.copy(accent=accent,focusTop=focusTop,focusBottom=focusBottom,
        accentContainer=focusBottom,glow=accent)
}
val LocalPocketPalette=staticCompositionLocalOf{jetBlack}
