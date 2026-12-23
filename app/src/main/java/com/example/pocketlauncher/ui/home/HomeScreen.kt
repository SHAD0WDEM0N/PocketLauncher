package com.example.pocketlauncher.ui.home

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.font.FontFamily
import com.example.pocketlauncher.R
import com.example.pocketlauncher.theme.PocketFontFamily
import com.example.pocketlauncher.theme.PocketPalette
import com.example.pocketlauncher.theme.LocalPocketPalette
import com.example.pocketlauncher.theme.LocalPocketPersonalisation
import com.example.pocketlauncher.theme.PocketAppearance
import com.example.pocketlauncher.theme.paletteFor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.abs
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pocketlauncher.PocketUiState
import com.example.pocketlauncher.Screen
import com.example.pocketlauncher.apps.DashboardItem
import com.example.pocketlauncher.personalisation.*
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import com.example.pocketlauncher.apps.AppTab
import com.example.pocketlauncher.library.GameHistory
import com.example.pocketlauncher.ui.museum.MuseumObject
import com.example.pocketlauncher.ui.museum.CollectorProfiles
import com.example.pocketlauncher.ui.museum.InspectionMotion
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Crisp square rails and pixel-corner highlights on the selection surface. */
internal fun Modifier.pixelPanel(palette:PocketPalette,focused:Boolean=false)=drawWithCache{
    val dot=(size.minDimension*.015f).coerceIn(1f,3f)
    val gradient=Brush.verticalGradient(if(focused)listOf(palette.focusTop,palette.focusBottom) else listOf(palette.panelTop,palette.panelBottom))
    onDrawBehind {
    drawRect(gradient)
    // A single cool top-edge reflection gives the panels a lightly moulded finish.
    if(!focused)drawRect(palette.bevel.copy(alpha=.34f),Offset(dot,dot),Size((size.width-2*dot).coerceAtLeast(0f),1f))
    val line=if(focused)palette.accent else palette.border
    drawRect(line,Offset(0f,0f),Size(size.width,dot))
    drawRect(line,Offset(0f,size.height-dot),Size(size.width,dot))
    drawRect(line,Offset(0f,dot),Size(dot,size.height-dot*2))
    drawRect(line,Offset(size.width-dot,dot),Size(dot,size.height-dot*2))
    if(focused){
        val arm=dot*4
        drawRect(palette.accent,Offset(0f,0f),Size(arm,dot*2))
        drawRect(palette.accent,Offset(size.width-arm,0f),Size(arm,dot*2))
        drawRect(palette.accent,Offset(0f,size.height-dot*2),Size(arm,dot*2))
        drawRect(palette.accent,Offset(size.width-arm,size.height-dot*2),Size(arm,dot*2))
        drawRect(palette.accent,Offset(0f,0f),Size(dot*2,arm))
        drawRect(palette.accent,Offset(size.width-dot*2,0f),Size(dot*2,arm))
        drawRect(palette.accent,Offset(0f,size.height-arm),Size(dot*2,arm))
        drawRect(palette.accent,Offset(size.width-dot*2,size.height-arm),Size(dot*2,arm))
    }
    }
}

@Composable
fun CollectionScreen(state: PocketUiState,
                     onDashboardChoice:(DashboardItem)->Unit={},
                     onDashboardFocus:(DashboardItem)->Unit={},
                     onPinnedChoice:(String)->Unit={},
                     onPinnedFocus:(String)->Unit={},
                     onAppTab:(AppTab)->Unit={},
                     onOpenApp:(String)->Unit={},
                     onManageApp:(String)->Unit={},
                     onFocusApp:(String)->Unit={},
                     onQuickEntry:(String)->Unit={},
                     onQuickFocus:(String)->Unit={},
                     onQuickSearch:()->Unit={},
                     onQuickSort:()->Unit={}) {
    val palette=LocalPocketPalette.current
    val context = LocalContext.current
    var status by remember { mutableStateOf("") }
    LaunchedEffect(context) {
        while (true) {
            val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val pct = if (level >= 0 && scale > 0) "  •  BAT " + (level * 100 / scale) + "%" else ""
            status = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) + pct
            delay(15000)
        }
    }
    val system = state.systems[state.systemIndex]
    val game = system.games.getOrNull(state.menuIndex)
    BoxWithConstraints(Modifier.fillMaxSize().background(palette.background)) {
        val unit = (maxHeight.value / 360f).coerceIn(0.65f, 2f)
        val edge=(19*unit).dp
        Column(Modifier.fillMaxSize().padding(horizontal = edge, vertical = (10 * unit).dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size((18*unit).dp)){
                    val dot=size.width/5
                    drawRect(palette.accent,Offset(dot,0f),Size(dot*3,dot))
                    drawRect(palette.accent,Offset(0f,dot),Size(dot*5,dot*3))
                    drawRect(palette.accent,Offset(dot,dot*4),Size(dot*3,dot))
                    drawRect(palette.background,Offset(dot,dot*2),Size(dot,dot))
                    drawRect(palette.background,Offset(dot*3,dot*2),Size(dot,dot))
                }
                Spacer(Modifier.width((7*unit).dp))
                Text("PocketLauncher",color=palette.text,fontSize=(14*unit).sp,fontFamily=PocketFontFamily,fontWeight=FontWeight.SemiBold,maxLines=1)
                Spacer(Modifier.weight(1f))
                Text(status,color=palette.muted,fontSize=(10*unit).sp,fontFamily=PocketFontFamily,fontWeight=FontWeight.SemiBold,maxLines=1)
            }
            Spacer(Modifier.height((8 * unit).dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(palette.border))
            when (state.screen) {
                Screen.DASHBOARD -> DashboardPanel(state,unit,Modifier.weight(1f).fillMaxWidth(),
                    onChoice={card->when(card){is HomeCard.Builtin->onDashboardChoice(card.item);is HomeCard.Shortcut->onPinnedChoice(card.app.id)}},
                    onFocus={card->when(card){is HomeCard.Builtin->onDashboardFocus(card.item);is HomeCard.Shortcut->onPinnedFocus(card.app.id)}})
                Screen.QUICK_LIST -> QuickListPanel(state,unit,Modifier.weight(1f).fillMaxWidth(),onQuickEntry,onQuickFocus,onQuickSearch,onQuickSort)
                Screen.ANDROID_APPS -> AndroidAppsPanel(state,unit,Modifier.weight(1f).fillMaxWidth(),onAppTab,onOpenApp,onManageApp,onFocusApp)
                Screen.HOME -> {
                    Row(Modifier.fillMaxWidth().padding(top = (8 * unit).dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("L1", color = palette.muted, fontSize = (11 * unit).sp)
                        Spacer(Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(system.name,color=palette.text,fontSize=(17*unit).sp,fontFamily=PocketFontFamily,fontWeight=FontWeight.SemiBold,maxLines=1)
                            Text("${state.visibleIndex + 1} / ${state.visibleSystems.size}  •  ${system.games.size} games",color=palette.muted,fontSize=(10*unit).sp,fontFamily=PocketFontFamily)
                        }
                        Spacer(Modifier.weight(1f))
                        Text("R1", color = palette.muted, fontSize = (11 * unit).sp)
                    }
                    if (game != null) {
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        ShelfCarousel(system, state.carouselPosition, unit,state.gameHistory)
                    }
                    Column(Modifier.fillMaxWidth().padding(vertical = (5 * unit).dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(game.title, color = palette.text, fontSize = (22 * unit).sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${game.subtitle}  •  ${state.menuIndex + 1} / ${system.games.size}", color = palette.muted, fontSize = (11 * unit).sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    } else {
                        Column(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
                            Text("No games found",color=palette.text,fontSize=(18*unit).sp,fontFamily=PocketFontFamily)
                            Spacer(Modifier.height((9*unit).dp))
                            Text(if(state.scanning)"Library scan in progress" else "Press A to choose your ROM folder",color=palette.accent,fontSize=(14*unit).sp)
                            Text("Link a dedicated folder in Manage systems.",color=palette.muted,fontSize=(11*unit).sp)
                        }
                    }
                }
                Screen.SYSTEMS -> {
                    val visible=state.visibleSystems
                    Column(Modifier.weight(1f).fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally) {
                        Spacer(Modifier.height((8*unit).dp))
                        Text("Choose a system",color=palette.text,fontSize=(19*unit).sp,fontFamily=PocketFontFamily,fontWeight=FontWeight.SemiBold)
                        if(visible.isEmpty()){
                            Column(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                                Canvas(Modifier.size((48*unit).dp)){
                                    val px=size.width/12
                                    drawRect(palette.border,Offset(px,px*3),Size(px*10,px*7))
                                    drawRect(palette.accent,Offset(px,px*2),Size(px*4,px*2))
                                    drawRect(palette.accent,Offset(px,px*4),Size(px*10,px*6))
                                    drawRect(palette.surface,Offset(px*2,px*5),Size(px*8,px*4))
                                }
                                Text(if(state.scanning)"Scanning library" else "No systems found",color=palette.text,fontSize=(16*unit).sp,fontFamily=PocketFontFamily,fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center)
                                Spacer(Modifier.height((5*unit).dp))
                                Text(if(state.scanning)"Searching for supported games…" else "Choose a ROM folder or add a system manually.",color=palette.muted,fontSize=(12*unit).sp,textAlign=TextAlign.Center)
                            }
                        }else{
                            SystemCarousel(visible,state.systemCarouselPosition,state.visibleIndex,unit,Modifier.weight(1f).fillMaxWidth())
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy((4*unit).dp)){
                                visible.forEachIndexed{i,_->
                                    Box(Modifier.width((if(i==state.visibleIndex)10*unit else 4*unit).dp).height((4*unit).dp).background(if(i==state.visibleIndex)palette.accent else palette.border))
                                }
                            }
                            Spacer(Modifier.height((4*unit).dp))
                            Text("${visible.size} systems   /   ${visible.sumOf{it.games.size}} games",color=palette.muted,fontSize=(10*unit).sp,fontFamily=PocketFontFamily,modifier=Modifier.padding(bottom=(5*unit).dp))
                        }
                    }
                }
                Screen.APPEARANCE -> AppearancePanel(state,unit,Modifier.weight(1f).fillMaxWidth())
                Screen.SETTINGS -> {
                    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Settings",color=palette.text,fontSize=(19*unit).sp,fontFamily=PocketFontFamily,fontWeight=FontWeight.SemiBold)
                        Spacer(Modifier.height((5 * unit).dp))
                        Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally){
                        settingsItems.forEachIndexed { i, label ->
                            val selected = state.settingsIndex == i
                            val requester=remember{BringIntoViewRequester()}
                            LaunchedEffect(selected){if(selected)requester.bringIntoView()}
                            Text(when(label){
                                "Appearance"->"$label  •  "+state.appearance.label
                                "Menu sounds"->"$label  •  "+if(state.menuSounds)"On" else "Off"
                                "Background music"->"$label  •  "+if(state.backgroundMusic)"On" else "Off"
                                else->label
                            }, modifier = Modifier.bringIntoViewRequester(requester).fillMaxWidth(.65f).padding(vertical = 2.dp)
                                .pixelPanel(palette,selected).padding(horizontal=(10*unit).dp,vertical=(5*unit).dp),
                                color = if (selected) palette.accent else palette.text, fontSize = (14 * unit).sp)
                        }
                        }
                        Spacer(Modifier.height((5 * unit).dp))
                        Text(if (state.engineReady) "LIBRETRO HOST READY • ${com.example.pocketlauncher.engine.CoreSpec.entries.size} CORES" else "JNI ENGINE UNAVAILABLE", color = palette.muted, fontSize = (10 * unit).sp)
                    }
                }
                Screen.DETAILS -> if(game != null) {
                    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
                    val idlePhase=if(lifecycleState==Lifecycle.State.RESUMED&&state.personalisation.animate){
                        rememberInfiniteTransition(label="inspectionIdle").animateFloat(
                            initialValue=0f,targetValue=1f,
                            animationSpec=infiniteRepeatable(tween(InspectionMotion.CYCLE_MS,easing=LinearEasing),RepeatMode.Restart),
                            label="caseSway")
                    }else null
                    Row(Modifier.weight(1f).fillMaxWidth().padding((10 * unit).dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1.15f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                drawRect(Brush.radialGradient(listOf(palette.glow.copy(alpha=.14f),Color.Transparent), center=center, radius=size.minDimension*.65f))
                            }
                            MuseumObject(game, system.shortName, 0f, 5f,
                                Modifier.fillMaxSize().padding((5 * unit).dp), idlePhase=idlePhase,favourite=state.currentGameHistory.favourite)
                        }
                        Column(Modifier.weight(.85f).padding(start = (12 * unit).dp)) {
                            Text(system.name,color=palette.accent,fontSize=(11*unit).sp,fontFamily=PocketFontFamily)
                            Text(game.title, color = palette.text, fontSize = (23 * unit).sp, fontWeight = FontWeight.Bold, maxLines=2)
                            Text(game.subtitle, color = palette.muted, fontSize = (12 * unit).sp)
                            Spacer(Modifier.height((12 * unit).dp))
                            Text(listOf(game.region,game.year,game.developer,game.publisher).filter{it.isNotBlank()}.joinToString(" • ").ifBlank{game.headerTitle.ifBlank{"Local ROM"}},color=palette.muted,fontSize=(10*unit).sp,maxLines=3,overflow=TextOverflow.Ellipsis)
                            Text(when{game.hasCoverArt->"Cached cover art";game.hasEmbeddedIcon->"Game icon only • box cover missing";else->"Artwork unavailable • generic design"},color=palette.muted,fontSize=(10*unit).sp)
                            if(state.currentGameHistoryKey!=null){
                                Spacer(Modifier.height((5*unit).dp))
                                Text(GameHistory.label(state.currentGameHistory.playMillis,state.currentGameHistory.lastPlayed>0),color=palette.accent,fontSize=(11*unit).sp)
                                Text(if(state.currentGameHistory.favourite)"★ FAVOURITE  •  SELECT to remove" else "SELECT  •  Add to favourites",
                                    color=if(state.currentGameHistory.favourite)palette.accent else palette.muted,fontSize=(10*unit).sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                    }
                } else Spacer(Modifier.weight(1f))
                else -> Spacer(Modifier.weight(1f))
            }
            if(state.scanning && state.screen!=Screen.INPUT_TEST){
                // A compact in-layout panel leaves the selected console/game visible.
                Column(Modifier.fillMaxWidth().pixelPanel(palette).padding(horizontal=(10*unit).dp,vertical=(5*unit).dp)){
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Text(state.scanTitle.ifBlank{state.libraryStatus},color=palette.text,fontSize=(11*unit).sp,
                            modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                        if(state.onlineEnrichment && state.screen in listOf(Screen.SYSTEMS,Screen.HOME,Screen.DASHBOARD)){
                            Spacer(Modifier.width((8*unit).dp));Text("Y Skip online",color=palette.accent,fontSize=(10*unit).sp,maxLines=1)
                        }
                    }
                    Text(state.libraryStatus,color=palette.muted,fontSize=(9*unit).sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Spacer(Modifier.height((3*unit).dp))
                    if(state.scanTotal>0){
                        LinearProgressIndicator(progress={((state.scanDone-1).coerceAtLeast(0).toFloat()/state.scanTotal).coerceIn(0f,1f)},
                            modifier=Modifier.fillMaxWidth().height((3*unit).dp),color=palette.accent,trackColor=palette.track)
                    }else LinearProgressIndicator(modifier=Modifier.fillMaxWidth().height((3*unit).dp),color=palette.accent,trackColor=palette.track)
                }
            }else if(state.screen !in listOf(Screen.DASHBOARD,Screen.ANDROID_APPS,Screen.QUICK_LIST))Text(state.libraryStatus,color=palette.muted,fontSize=(9*unit).sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            Box(Modifier.fillMaxWidth().height(1.dp).background(palette.border))
            Row(Modifier.fillMaxWidth().padding(top = (7 * unit).dp), verticalAlignment = Alignment.CenterVertically) {
                val hints = when (state.screen) {
                    Screen.DASHBOARD -> listOf("↔" to "Browse","A" to "Open","SELECT" to "Search")
                    Screen.QUICK_LIST -> listOf("↕" to "Browse","A" to "Open / resume","B" to "Home")
                    Screen.ANDROID_APPS -> listOf("↔↕" to "Browse","A" to "Open","X" to "Fav","Y" to "Manage","B" to "Home")
                    Screen.HOME -> if(game==null) listOf("A" to "Import","B" to "Systems","L1/R1" to "Switch")
                        else listOf("↔" to "Browse","A" to "Inspect","X" to "Fav","B" to "Systems","L1/R1" to "Switch")
                    Screen.SYSTEMS -> if(state.hasVisibleSystems)listOf("↔" to "Browse","A" to "Open","X" to "Systems","B" to "Home") else listOf("A" to "Import","X" to "Add system","B" to "Home")
                    Screen.APPEARANCE -> listOf("↔" to "Choose", "A" to "Apply", "B" to "Back")
                    Screen.SETTINGS -> listOf("↕" to "Navigate", "A" to "Select", "B" to "Back")
                    Screen.DETAILS -> listOf("A" to "Play", "X" to "Match", "B" to "Back")
                    else -> listOf("B" to "Back")
                }
                hints.forEach { (button, action) ->
                    Hint(button, action, unit,if(state.screen==Screen.DASHBOARD&&button=="SELECT")Modifier.clickable(onClick=onQuickSearch) else Modifier)
                    Spacer(Modifier.width((9 * unit).dp))
                }
                Spacer(Modifier.weight(1f))
                if (state.screen in listOf(Screen.DASHBOARD,Screen.ANDROID_APPS,Screen.HOME,Screen.SYSTEMS)) Hint("START", if(state.screen==Screen.DASHBOARD)"Launcher settings" else "Settings", unit)
                else Text("v"+com.example.pocketlauncher.BuildConfig.VERSION_NAME, color = palette.accent, fontSize = (10 * unit).sp)
            }
        }

    }
}

/** Both candidates are previewed independently, and the rest of the UI changes only on A. */
@Composable
private fun AppearancePanel(state:PocketUiState,unit:Float,modifier:Modifier){
    val palette=LocalPocketPalette.current
    Column(modifier.padding(vertical=(8*unit).dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
        Text("Appearance",color=palette.text,fontSize=(19*unit).sp,fontFamily=PocketFontFamily,fontWeight=FontWeight.SemiBold)
        Spacer(Modifier.height((12*unit).dp))
        Row(Modifier.fillMaxWidth(.88f).weight(1f,fill=false),horizontalArrangement=Arrangement.spacedBy((12*unit).dp)){
            PocketAppearance.entries.forEachIndexed{index,appearance->
                val candidate=paletteFor(appearance,state.personalisation.accent)
                val selected=index==state.appearanceIndex
                Column(Modifier.weight(1f).pixelPanel(palette,selected).padding((8*unit).dp),
                    horizontalAlignment=Alignment.CenterHorizontally){
                    Column(Modifier.fillMaxWidth().height((92*unit).dp).background(candidate.background)
                        .border(1.dp,candidate.border).padding((7*unit).dp),verticalArrangement=Arrangement.SpaceBetween){
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Box(Modifier.size((11*unit).dp).background(candidate.accent))
                            Spacer(Modifier.width((4*unit).dp))
                            Text("Pocket",color=candidate.text,fontFamily=PocketFontFamily,fontSize=(10*unit).sp,maxLines=1)
                        }
                        Row(Modifier.fillMaxWidth().weight(1f).padding(vertical=(5*unit).dp),horizontalArrangement=Arrangement.spacedBy((4*unit).dp)){
                            listOf("GB","GBA","PS1").forEachIndexed{i,id->
                                Box(Modifier.weight(1f).fillMaxHeight().pixelPanel(candidate,i==1).padding((3*unit).dp)){
                                    ConsoleArt(id,Modifier.fillMaxSize())
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height((7*unit).dp))
                    Text(appearance.label,color=if(selected)palette.accent else palette.text,
                        fontSize=(13*unit).sp,fontFamily=PocketFontFamily,fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center,maxLines=1)
                    Text(if(state.appearance==appearance)"Active" else if(selected)"A to apply" else " ",
                        color=palette.muted,fontSize=(10*unit).sp,maxLines=1)
                }
            }
        }
    }
}

private fun systemTrim(system:String)=Color(when(system){
    "GB"->0xFF96B477
    "GBC"->0xFFAD8ADE
    "GBA"->0xFF737FCF
    "NES"->0xFFD06B71
    "SNES"->0xFF9A8DD1
    "MD"->0xFF487ABA
    "SMS"->0xFFD38B65
    "GG"->0xFF6CA9B1
    "PCE"->0xFFD9814E
    "NGPC"->0xFF6F8FD0
    "WS"->0xFF93A7B3
    "NDS"->0xFFB9C3D6
    "SAT"->0xFF8FA0C8
    else->0xFF8E9CB6
})

@Composable
private fun Hint(button: String, action: String, unit: Float,modifier:Modifier=Modifier) {
    val palette=LocalPocketPalette.current
    Row(modifier,verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((4 * unit).dp)) {
        ControllerGlyph(button,unit)
        Text(action, color = palette.text, fontSize = (10 * unit).sp, maxLines = 1)
    }
}

/** Physical controller shapes, with restrained Super Famicom-style face-button accents. */
@Composable
internal fun ControllerGlyph(button:String,unit:Float){
    val palette=LocalPocketPalette.current
    val light=palette.background==Color.White
    if(button in listOf("A","B","X","Y")){
        val tint=when(button){
            "A"->if(light)Color(0xFFB23B48) else Color(0xFFF28E97)
            "B"->if(light)Color(0xFF916200) else Color(0xFFF1CF72)
            "X"->if(light)Color(0xFF285DA6) else Color(0xFF93BBFF)
            else->if(light)Color(0xFF267049) else Color(0xFF82DCA0)
        }
        Box(Modifier.size((18*unit).dp).background(tint.copy(alpha=if(light).11f else .14f),CircleShape)
            .border((1.3f*unit).dp,tint,CircleShape),contentAlignment=Alignment.Center){
            Text(button,color=tint,fontSize=(10*unit).sp,fontWeight=FontWeight.Bold,maxLines=1)
        }
    }else if(button=="↔"||button=="↕"||button=="↔↕"){
        Canvas(Modifier.size((19*unit).dp)){
            val w=size.width
            val cross=Path().apply{
                moveTo(w*.34f,w*.05f);lineTo(w*.66f,w*.05f);lineTo(w*.66f,w*.34f)
                lineTo(w*.95f,w*.34f);lineTo(w*.95f,w*.66f);lineTo(w*.66f,w*.66f)
                lineTo(w*.66f,w*.95f);lineTo(w*.34f,w*.95f);lineTo(w*.34f,w*.66f)
                lineTo(w*.05f,w*.66f);lineTo(w*.05f,w*.34f);lineTo(w*.34f,w*.34f);close()
            }
            drawPath(cross,palette.surface)
            drawPath(cross,palette.border,style=Stroke(width=(w*.065f).coerceAtLeast(1f)))
            val horizontal=button!="↕"
            val vertical=button!="↔"
            val arrowSize=w*.078f
            fun arrow(cx:Float,cy:Float,dx:Float,dy:Float,active:Boolean){
                val center=Offset(w*cx,w*cy)
                val tip=center+Offset(dx*arrowSize,dy*arrowSize)
                val base=center-Offset(dx*arrowSize,dy*arrowSize)
                val p=Path().apply{
                    moveTo(tip.x,tip.y)
                    lineTo(base.x-dy*arrowSize,base.y+dx*arrowSize)
                    lineTo(base.x+dy*arrowSize,base.y-dx*arrowSize)
                    close()
                }
                drawPath(p,if(active)palette.accent else palette.muted.copy(alpha=.24f))
            }
            arrow(.18f,.5f,-1f,0f,horizontal);arrow(.82f,.5f,1f,0f,horizontal)
            arrow(.5f,.18f,0f,-1f,vertical);arrow(.5f,.82f,0f,1f,vertical)
        }
    }else{
        // Shoulder labels are intentionally unchanged; Start/Select look like narrow controller buttons.
        val shape=if(button=="START"||button=="SELECT")RoundedCornerShape(percent=50)
            else androidx.compose.ui.graphics.RectangleShape
        Text(button,color=palette.accent,fontSize=(9*unit).sp,fontWeight=FontWeight.Bold,
            modifier=Modifier.background(palette.surface,shape).border(1.dp,palette.border,shape)
                .padding(horizontal=(5*unit).dp,vertical=(2*unit).dp))
    }
}

/** Three cards at rest. Single/two-system libraries never render duplicate consoles. */
@Composable
private fun SystemCarousel(systems:List<SampleSystem>,selected:Long,selectedIndex:Int,unit:Float,modifier:Modifier){
    if(systems.isEmpty())return
    val animate=LocalPocketPersonalisation.current.animate
    BoxWithConstraints(modifier.clipToBounds(),contentAlignment=Alignment.Center){
        val density=LocalDensity.current
        val cardWidth=minOf(maxWidth*.29f,(236*unit).dp)
        val cardHeight=minOf(maxHeight*.94f,(178*unit).dp)
        val gap=minOf((14*unit).dp,maxWidth*.026f)
        val step=with(density){(cardWidth+gap).toPx()}
        if(systems.size<=2){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(gap)){
                systems.forEachIndexed{i,item->
                    val scale by animateFloatAsState(if(i==selectedIndex)1f else .93f,tween(if(animate)160 else 0),label="small-system-focus")
                    SystemCard(item,i==selectedIndex,unit,Modifier.size(cardWidth,cardHeight).graphicsLayer{scaleX=scale;scaleY=scale})
                }
            }
        }else key(systems.map{it.shortName}){
            val origin=remember{selected}
            val position=remember{Animatable(0f)}
            LaunchedEffect(selected,animate){
                val target=(selected-origin).toFloat()
                if(!animate||abs(target-position.value)>4f)position.snapTo(target)
                else position.animateTo(target,tween(220,easing=FastOutSlowInEasing))
            }
            val current=position.value
            val base=kotlin.math.floor(current).toInt()
            val slots=(base-2..base+3).filter{abs(it-current)<2f}
                .groupBy{Math.floorMod(origin+it,systems.size.toLong()).toInt()}
                .mapValues{(_,choices)->choices.minBy{abs(it-current)}}
            for((index,slot) in slots){
                val offset=slot-current
                val distance=abs(offset)
                val alpha=(2f-distance).coerceIn(0f,1f)
                key(slot){
                    val scale=1f-.07f*distance.coerceIn(0f,1f)
                    SystemCard(systems[index],index==selectedIndex,unit,Modifier.size(cardWidth,cardHeight).zIndex(10f-distance)
                        .graphicsLayer{translationX=offset*step;scaleX=scale;scaleY=scale;this.alpha=alpha})
                }
            }
        }
    }
}

@Composable
private fun SystemCard(item:SampleSystem,focused:Boolean,unit:Float,modifier:Modifier){
    val palette=LocalPocketPalette.current
    Column(modifier.pixelPanel(palette,focused).padding((8*unit).dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
        ConsoleArt(item.shortName,Modifier.fillMaxWidth().weight(1f))
        // A small jewel-colour insert gives each chrome-edged console tile its own hardware identity.
        Box(Modifier.width((30*unit).dp).height((3*unit).dp).background(systemTrim(item.shortName)))
        Spacer(Modifier.height((4*unit).dp))
        Text(item.name,color=if(focused)palette.accent else palette.text,fontSize=(12*unit).sp,fontFamily=PocketFontFamily,fontWeight=FontWeight.SemiBold,
            maxLines=2,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
        Text("${item.games.size} "+if(item.games.size==1)"game" else "games",color=palette.muted,fontSize=(10*unit).sp,fontFamily=PocketFontFamily,fontWeight=FontWeight.SemiBold,maxLines=1)
    }
}

@Composable
private fun ShelfCarousel(system: SampleSystem, selected: Long, unit: Float,history:Map<String,GameHistory>) {
    val animate=LocalPocketPersonalisation.current.animate
    val palette=LocalPocketPalette.current
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val localDensity = LocalDensity.current
        val profile=CollectorProfiles.forSystem(system.shortName)
        val ratio=profile.boxAspect.coerceIn(.90f,1.73f)
        // Keep wide boxes (PS1, SNES, N64) close to Game Boy Advance height; one shared
        // width limit made them look small.
        val widthLimited = maxWidth * .29f / if (ratio > 1f) Math.pow(ratio.toDouble(), .2).toFloat() else ratio
        val cardHeight = minOf(maxHeight * .85f, widthLimited)
        val cardWidth = cardHeight * ratio
        val spread = kotlin.math.sqrt((ratio / 1.12f).coerceAtLeast(1f))
        val stepPx = with(localDensity) { (maxWidth * .185f * spread).toPx() }
        val shelfBottom = maxHeight * .10f
        Canvas(Modifier.fillMaxSize()) {
            val top = size.height * .89f
            drawRect(Brush.verticalGradient(listOf(palette.shelfTop,palette.shelfBottom), startY = top, endY = size.height),
                topLeft = Offset(0f, top), size = Size(size.width, size.height-top))
            drawRect(palette.border,Offset(0f,top),Size(size.width,2f))
        }
        key(system.shortName,system.games.size) {
            val count=system.games.size
            if(count>0){
                // One shared continuous position: all visible cases move in lockstep.
                val origin=remember{selected}
                val position=remember{Animatable(0f)}
                LaunchedEffect(selected,animate){
                    val target=(selected-origin).toFloat()
                    if(!animate||abs(target-position.value)>5f)position.snapTo(target) else position.animateTo(target,tween(240,easing=FastOutSlowInEasing))
                }
                val center=position.value
                val base=kotlin.math.floor(center).toInt()
                // Buffered off-screen slots prevent the incoming rightmost case popping into view.
                val left=if(count>=3)4 else 0
                val right=if(count>=3)4 else count-1
                val visible=(base-left..base+right).map{absolute->absolute to Math.floorMod(origin+absolute,count.toLong()).toInt()}
                visible.forEach{(absolute,index)->
                    val entry=system.games[index]
                    key(absolute,entry.sha1.ifBlank{entry.title}){
                        val offset=absolute-center
                        val distance=abs(offset)
                        val scale=when{distance<=1f->1f-.19f*distance;else->(.81f-.09f*(distance-1f)).coerceAtLeast(.65f)}
                        val edge=if(count>=3)minOf(3.5f,count/2f) else 3.5f
                        val opacity=when{distance<=1f->1f-.22f*distance;distance>=edge->0f;else->.78f*((edge-distance)/(edge-1f)).coerceIn(0f,1f)}
                        Box(Modifier.align(Alignment.BottomCenter).padding(bottom=shelfBottom)
                            .size(cardWidth,cardHeight).zIndex(10f-distance)
                            .graphicsLayer{
                                translationX=offset*stepPx
                                scaleX=scale;scaleY=scale;transformOrigin=TransformOrigin(.5f,1f);alpha=opacity
                            }){
                            MuseumObject(entry,system.shortName,(offset*-12f).coerceIn(-24f,24f)+12f,4f,Modifier.fillMaxSize(),
                                favourite=GameHistory.key(system.shortName,entry.sha1)?.let{history[it]?.favourite}==true)
                        }
                    }
                }
            }
        }
    }
}

/** Colour hardware art and outlines remain crisp vectors; classic sprites use nearest-neighbour. */
@Composable
internal fun ConsoleArt(system:String,modifier:Modifier){
    val style=LocalPocketPersonalisation.current.systemArt
    if(style==SystemArtStyle.COLOUR||((system=="PSP"||system=="DC"||system=="N64"||system=="GC"||system=="PCE"||system=="NGPC"||system=="WS"||system=="NDS"||system=="SAT")&&style!=SystemArtStyle.OUTLINE)){
        val icon=when(system){
            "GB"->R.drawable.system_colour_gb
            "GBC"->R.drawable.system_colour_gbc
            "GBA"->R.drawable.system_colour_gba
            "NES"->R.drawable.system_colour_nes
            "SNES"->R.drawable.system_colour_snes
            "MD"->R.drawable.system_colour_md
            "SMS"->R.drawable.system_colour_sms
            "GG"->R.drawable.system_colour_gg
            "PSP"->R.drawable.system_colour_psp
            "DC"->R.drawable.system_colour_dc
            "N64"->R.drawable.system_colour_n64
            "GC"->R.drawable.system_colour_gc
            "PCE"->R.drawable.system_colour_pce
            "NGPC"->R.drawable.system_colour_ngpc
            "WS"->R.drawable.system_colour_ws
            "NDS"->R.drawable.system_colour_nds
            "SAT"->R.drawable.system_colour_sat
            else->R.drawable.system_colour_ps1
        }
        Image(painterResource(icon),contentDescription=null,modifier=modifier)
        return
    }
    if(style==SystemArtStyle.OUTLINE){
        val icon=when(system){
            "GB"->R.drawable.system_outline_gb
            "GBC"->R.drawable.system_outline_gbc
            "GBA"->R.drawable.system_outline_gba
            "NES"->R.drawable.system_outline_nes
            "SNES"->R.drawable.system_outline_snes
            "MD"->R.drawable.system_outline_md
            "SMS"->R.drawable.system_outline_sms
            "GG"->R.drawable.system_outline_gg
            "PSP"->R.drawable.system_outline_psp
            "DC"->R.drawable.system_outline_dc
            "N64"->R.drawable.system_outline_n64
            "GC"->R.drawable.system_outline_gc
            "PCE"->R.drawable.system_outline_pce
            "NGPC"->R.drawable.system_outline_ngpc
            "WS"->R.drawable.system_outline_ws
            "NDS"->R.drawable.system_outline_nds
            "SAT"->R.drawable.system_outline_sat
            else->R.drawable.system_outline_ps1
        }
        val palette=LocalPocketPalette.current
        Image(painterResource(icon),contentDescription=null,modifier=modifier,
            colorFilter=ColorFilter.tint(if(palette.background==Color.White)Color(0xFF40536D) else Color(0xFFB8C9DF)))
        return
    }
    val id=when(system){
        "GB"->R.drawable.pixel_gb
        "GBC"->R.drawable.pixel_gbc
        "GBA"->R.drawable.pixel_gba
        "NES"->R.drawable.pixel_nes
        "SNES"->R.drawable.pixel_snes
        "MD"->R.drawable.pixel_md
        "SMS"->R.drawable.pixel_sms
        "GG"->R.drawable.pixel_gg
        else->R.drawable.pixel_ps1
    }
    val art=ImageBitmap.imageResource(id)
    Canvas(modifier){
        val factor=minOf(size.width/art.width,size.height/art.height)
        if(factor<=0f)return@Canvas
        val scale=if(factor>=1f)factor.toInt().toFloat() else factor
        val w=(art.width*scale).toInt().coerceAtLeast(1)
        val h=(art.height*scale).toInt().coerceAtLeast(1)
        drawImage(art,dstOffset=IntOffset(((size.width-w)/2).toInt(),((size.height-h)/2).toInt()),
            dstSize=IntSize(w,h),filterQuality=FilterQuality.None)
    }
}
