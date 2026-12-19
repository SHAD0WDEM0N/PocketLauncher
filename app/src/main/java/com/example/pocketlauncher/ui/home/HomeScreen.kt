package com.example.pocketlauncher.ui.home

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.CornerRadius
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
import com.example.pocketlauncher.ui.museum.MuseumObject
import com.example.pocketlauncher.ui.museum.MuseumMeshes
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF111619)
private val Mint = Color(0xFFB3D8C8)
private val Muted = Color(0xFFA8B5B4)
private val Paper = Color(0xFFF3F3EB)

@Composable
fun CollectionScreen(state: PocketUiState) {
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
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF293332), Ink)))) {
        val unit = (maxHeight.value / 360f).coerceIn(0.65f, 2f)
        val edge = (22 * unit).dp
        Column(Modifier.fillMaxSize().padding(horizontal = edge, vertical = (10 * unit).dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("POCKET COLLECTION", color = Paper, fontSize = (14 * unit).sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Spacer(Modifier.weight(1f))
                Text(status, color = Muted, fontSize = (10 * unit).sp)
            }
            Spacer(Modifier.height((8 * unit).dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .12f)))
            when (state.screen) {
                Screen.HOME -> {
                    Row(Modifier.fillMaxWidth().padding(top = (8 * unit).dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("L1", color = Muted, fontSize = (11 * unit).sp)
                        Spacer(Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(system.name, color = Paper, fontSize = (19 * unit).sp, fontWeight = FontWeight.SemiBold)
                            Text("${state.systemIndex + 1} / ${state.systems.size}  •  ${system.games.size} GAMES", color = Muted, fontSize = (9 * unit).sp, letterSpacing = .8.sp)
                        }
                        Spacer(Modifier.weight(1f))
                        Text("R1", color = Muted, fontSize = (11 * unit).sp)
                    }
                    if (game != null) {
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        ShelfCarousel(system, state.carouselPosition, unit)
                    }
                    Column(Modifier.fillMaxWidth().padding(vertical = (5 * unit).dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(game.title, color = Paper, fontSize = (22 * unit).sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${game.subtitle}  •  ${state.menuIndex + 1} / ${system.games.size}", color = Muted, fontSize = (11 * unit).sp)
                    }
                    } else {
                        Column(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
                            Text("No games imported",color=Paper,fontSize=(22*unit).sp,fontWeight=FontWeight.SemiBold)
                            Spacer(Modifier.height((9*unit).dp))
                            Text(if(state.scanning)"Library scan in progress" else "Press A to choose your ROM folder",color=Mint,fontSize=(14*unit).sp)
                            Text("Supported ROMs in subfolders are scanned automatically",color=Muted,fontSize=(10*unit).sp)
                            Text("Online matches can be filled from Scraper settings",color=Muted,fontSize=(10*unit).sp)
                        }
                    }
                }
                Screen.SYSTEMS -> {
                    Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(Modifier.height((10 * unit).dp))
                        Text("Choose a system", color = Paper, fontSize = (22 * unit).sp, fontWeight = FontWeight.SemiBold)
                        SystemCarousel(state.systems,state.systemCarouselPosition,state.systemIndex,unit,Modifier.weight(1f).fillMaxWidth())
                        Text(system.name+"  •  "+(state.systemIndex+1)+"/"+state.systems.size,color=Mint,fontSize=(15*unit).sp,
                            maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.padding(bottom=(5*unit).dp))
                    }
                }
                Screen.SETTINGS -> {
                    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Settings", color = Paper, fontSize = (23 * unit).sp)
                        Spacer(Modifier.height((5 * unit).dp))
                        Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally){
                        settingsItems.forEachIndexed { i, label ->
                            val selected = state.settingsIndex == i
                            val requester=remember{BringIntoViewRequester()}
                            LaunchedEffect(selected){if(selected)requester.bringIntoView()}
                            Text(label, modifier = Modifier.bringIntoViewRequester(requester).fillMaxWidth(.65f).padding(vertical = 2.dp)
                                .background(if (selected) Mint.copy(alpha = .15f) else Color(0xFF202827), RoundedCornerShape(8.dp))
                                .border(1.dp, if (selected) Mint else Color.Transparent, RoundedCornerShape(8.dp)).padding((4 * unit).dp),
                                color = if (selected) Mint else Paper, fontSize = (14 * unit).sp)
                        }
                        }
                        Spacer(Modifier.height((5 * unit).dp))
                        Text(if (state.engineReady) "LIBRETRO HOST READY • 5 CORES" else "JNI ENGINE UNAVAILABLE", color = Muted, fontSize = (10 * unit).sp)
                    }
                }
                Screen.DETAILS -> if(game != null) {
                    val yaw by animateFloatAsState(state.inspectYaw, tween(135), label = "inspectYaw")
                    val pitch by animateFloatAsState(state.inspectPitch, tween(135), label = "inspectPitch")
                    Row(Modifier.weight(1f).fillMaxWidth().padding((10 * unit).dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1.15f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                drawRect(Brush.radialGradient(listOf(Mint.copy(alpha=.13f),Color.Transparent), center=center, radius=size.minDimension*.65f))
                            }
                            MuseumObject(game, system.shortName, yaw, pitch,
                                Modifier.fillMaxSize().padding((5 * unit).dp))
                        }
                        Column(Modifier.weight(.85f).padding(start = (12 * unit).dp)) {
                            Text(system.name.uppercase(), color = Mint, fontSize = (11 * unit).sp)
                            Text(game.title, color = Paper, fontSize = (23 * unit).sp, fontWeight = FontWeight.Bold, maxLines=2)
                            Text(game.subtitle, color = Muted, fontSize = (12 * unit).sp)
                            Spacer(Modifier.height((12 * unit).dp))
                            Text("COLLECTOR CASE", color=Paper, fontSize=(13*unit).sp, fontWeight=FontWeight.SemiBold)
                            Text("Rotate with the D-pad or left stick. Y resets the view.", color=Muted, fontSize=(11*unit).sp)
                            Spacer(Modifier.height((8 * unit).dp))
                            Text(listOf(game.region,game.year,game.developer,game.publisher).filter{it.isNotBlank()}.joinToString(" • ").ifBlank{game.headerTitle.ifBlank{"Local ROM"}},color=Muted,fontSize=(10*unit).sp,maxLines=3,overflow=TextOverflow.Ellipsis)
                            Text(if(game.artPath.isNotEmpty()) (if(game.tgdbId>0) "Cached cover art" else "Libretro cover art") else "Artwork unavailable • generated cover",color=Muted,fontSize=(10*unit).sp)
                            Text("A: Play game",color=Muted,fontSize=(10*unit).sp)
                        }
                    }
                } else Spacer(Modifier.weight(1f))
                else -> Spacer(Modifier.weight(1f))
            }
            if(state.scanning && state.screen!=Screen.INPUT_TEST){
                // A compact in-layout panel leaves the selected console/game visible.
                Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha=.72f),RoundedCornerShape(9.dp))
                    .padding(horizontal=(10*unit).dp,vertical=(5*unit).dp)){
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Text(state.scanTitle.ifBlank{state.libraryStatus},color=Paper,fontSize=(11*unit).sp,
                            modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                        if(state.onlineEnrichment && state.screen in listOf(Screen.SYSTEMS,Screen.HOME)){
                            Spacer(Modifier.width((8*unit).dp));Text("Y Skip online",color=Mint,fontSize=(10*unit).sp,maxLines=1)
                        }
                    }
                    Text(state.libraryStatus,color=Muted,fontSize=(9*unit).sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Spacer(Modifier.height((3*unit).dp))
                    if(state.scanTotal>0){
                        LinearProgressIndicator(progress={((state.scanDone-1).coerceAtLeast(0).toFloat()/state.scanTotal).coerceIn(0f,1f)},
                            modifier=Modifier.fillMaxWidth().height((3*unit).dp),color=Mint,trackColor=Color(0xFF35443E))
                    }else LinearProgressIndicator(modifier=Modifier.fillMaxWidth().height((3*unit).dp),color=Mint,trackColor=Color(0xFF35443E))
                }
            }else Text(state.libraryStatus,color=Muted,fontSize=(9*unit).sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .12f)))
            Row(Modifier.fillMaxWidth().padding(top = (7 * unit).dp), verticalAlignment = Alignment.CenterVertically) {
                val hints = when (state.screen) {
                    Screen.HOME -> listOf("↔" to "Browse", "A" to (if(game==null) "Import" else "Inspect"), "B" to "Systems", "L1/R1" to "Switch")
                    Screen.SYSTEMS -> listOf("↔" to "Browse", "A" to "Open")
                    Screen.SETTINGS -> listOf("↕" to "Navigate", "A" to "Select", "B" to "Back")
                    Screen.DETAILS -> listOf("A" to "Play", "↔↕" to "Rotate", "X" to "Match", "Y" to "Reset", "B" to "Back")
                    else -> listOf("B" to "Back")
                }
                hints.forEach { (button, action) ->
                    Hint(button, action, unit)
                    Spacer(Modifier.width((9 * unit).dp))
                }
                Spacer(Modifier.weight(1f))
                if (state.screen == Screen.HOME || state.screen == Screen.SYSTEMS) Hint("START", "Settings", unit)
                else Text("v"+com.example.pocketlauncher.BuildConfig.VERSION_NAME, color = Mint, fontSize = (10 * unit).sp)
            }
        }

    }
}

@Composable
private fun Hint(button: String, action: String, unit: Float) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((4 * unit).dp)) {
        Text(button, color = Mint, fontSize = (9 * unit).sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.border(1.dp, Muted.copy(alpha = .65f), RoundedCornerShape(7.dp)).padding(horizontal = (5 * unit).dp, vertical = (2 * unit).dp))
        Text(action, color = Paper, fontSize = (10 * unit).sp, maxLines = 1)
    }
}

/** Three full-size cards with a shared animated offset and one recycled slot on either edge. */
@Composable
private fun SystemCarousel(systems:List<SampleSystem>,selected:Long,selectedIndex:Int,unit:Float,modifier:Modifier){
    if(systems.isEmpty())return
    BoxWithConstraints(modifier.clipToBounds(),contentAlignment=Alignment.Center){
        val density=LocalDensity.current
        val cardWidth=minOf(maxWidth*.29f,(236*unit).dp)
        val cardHeight=minOf(maxHeight*.96f,(178*unit).dp)
        val step=with(density){(cardWidth+minOf((14*unit).dp,maxWidth*.026f)).toPx()}
        key(systems.size){
            val origin=remember{selected}
            val position=remember{Animatable(0f)}
            LaunchedEffect(selected){
                val target=(selected-origin).toFloat()
                if(abs(target-position.value)>4f)position.snapTo(target)
                else position.animateTo(target,tween(220,easing=FastOutSlowInEasing))
            }
            val current=position.value
            val base=kotlin.math.floor(current).toInt()
            for(slot in base-2..base+3){
                val offset=slot-current
                val distance=abs(offset)
                val alpha=(2f-distance).coerceIn(0f,1f)
                if(alpha<=0f)continue
                val index=Math.floorMod(origin+slot,systems.size.toLong()).toInt()
                val item=systems[index]
                key(slot){
                    val focused=index==selectedIndex
                    val scale=1f-.07f*distance.coerceIn(0f,1f)
                    Column(Modifier.size(cardWidth,cardHeight).zIndex(10f-distance)
                        .graphicsLayer{translationX=offset*step;scaleX=scale;scaleY=scale;this.alpha=alpha}
                        .background(Color(0xFF202827),RoundedCornerShape(12.dp))
                        .border(if(focused)2.dp else 1.dp,if(focused)Mint else Color.White.copy(alpha=.12f),RoundedCornerShape(12.dp))
                        .padding((8*unit).dp),
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                        ConsoleArt(item.shortName,Modifier.fillMaxWidth().weight(1f))
                        Spacer(Modifier.height((4*unit).dp))
                        Text(item.name,color=Paper,fontSize=(13*unit).sp,fontWeight=if(focused)FontWeight.SemiBold else FontWeight.Normal,
                            maxLines=2,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
                        Text("${item.games.size} games",color=Muted,fontSize=(10*unit).sp,maxLines=1)
                    }
                }
            }
        }
    }
}

private const val caseRatio = 1.22f

@Composable
private fun ShelfCarousel(system: SampleSystem, selected: Long, unit: Float) {
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val localDensity = LocalDensity.current
        val cardHeight = minOf(maxHeight * .79f, maxWidth * .25f / caseRatio)
        val cardWidth = cardHeight * caseRatio
        val stepPx = with(localDensity) { (maxWidth * .185f).toPx() }
        val shelfBottom = maxHeight * .10f
        Canvas(Modifier.fillMaxSize()) {
            val top = size.height * .89f
            drawRect(Brush.verticalGradient(listOf(Color(0xFF52615B), Color(0xFF1B2423)), startY = top, endY = size.height),
                topLeft = Offset(0f, top), size = Size(size.width, size.height-top))
            drawLine(Mint.copy(alpha = .25f), Offset(0f, top), Offset(size.width, top), strokeWidth = 1.5f)
            drawRect(Brush.radialGradient(listOf(Mint.copy(alpha = .10f), Color.Transparent),
                center = Offset(size.width / 2, size.height * .55f), radius = size.width * .36f))
        }
        key(system.shortName,system.games.size) {
            val count=system.games.size
            if(count>0){
                // One shared continuous position: all visible cases move in lockstep.
                val origin=remember{selected}
                val position=remember{Animatable(0f)}
                LaunchedEffect(selected){
                    val target=(selected-origin).toFloat()
                    if(abs(target-position.value)>5f)position.snapTo(target) else position.animateTo(target,tween(240,easing=FastOutSlowInEasing))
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
                            MuseumObject(entry,system.shortName,(offset*-12f).coerceIn(-24f,24f)+12f,4f,Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleArt(system: String, modifier: Modifier) {
    Canvas(modifier) {
        if(system=="PS1"){
            val h=size.height*.62f;val w=minOf(size.width*.92f,h*1.5f)
            val x=(size.width-w)/2f;val y=(size.height-h)/2f
            drawRoundRect(Color.Black.copy(alpha=.4f),Offset(x+3f,y+5f),Size(w,h),CornerRadius(h*.09f))
            drawRoundRect(Color(0xFFADB3BC),Offset(x,y),Size(w,h),CornerRadius(h*.09f))
            drawCircle(Color(0xFF888F99),h*.33f,Offset(x+w*.5f,y+h*.43f))
            drawCircle(Color(0xFFC9CCD1),h*.27f,Offset(x+w*.5f,y+h*.43f))
            drawCircle(Ink,h*.06f,Offset(x+w*.14f,y+h*.77f))
            drawCircle(Ink,h*.06f,Offset(x+w*.86f,y+h*.77f))
            drawRoundRect(Ink,Offset(x+w*.38f,y+h*.82f),Size(w*.24f,h*.09f),CornerRadius(2f))
            return@Canvas
        }
        if(system in setOf("NES","SNES","MD","SMS")){
            val h=size.height*.55f
            val w=minOf(size.width*.91f,h*1.8f)
            val x=(size.width-w)/2f
            val y=(size.height-h)/2f
            val body=when(system){"NES"->Color(0xFFC4C5C0);"SNES"->Color(0xFFABA7B6);"MD"->Color(0xFF45494F);else->Color(0xFF33383D)}
            val accent=when(system){"NES"->Color(0xFF9C4945);"SNES"->Color(0xFF736290);"MD"->Color(0xFF7F9DBB);else->Color(0xFFBA6262)}
            drawRoundRect(Color.Black.copy(alpha=.4f),Offset(x+3f,y+5f),Size(w,h),CornerRadius(h*.08f))
            drawRoundRect(body,Offset(x,y),Size(w,h),CornerRadius(h*.08f))
            drawRoundRect(Ink,Offset(x+w*.20f,y+h*.19f),Size(w*.60f,h*.20f),CornerRadius(h*.035f))
            drawRect(accent,Offset(x+w*.12f,y+h*.65f),Size(w*.18f,h*.12f))
            drawRect(Ink,Offset(x+w*.57f,y+h*.65f),Size(w*.14f,h*.10f))
            drawRect(Ink,Offset(x+w*.75f,y+h*.65f),Size(w*.14f,h*.10f))
            return@Canvas
        }
        val horizontal = system == "GBA" || system == "GG"
        val h = size.height * if (horizontal) .67f else .92f
        val w = minOf(size.width * .88f, h * if (horizontal) 1.8f else .65f)
        val x = (size.width - w) / 2
        val y = (size.height - h) / 2
        val body = when (system) { "GB" -> Color(0xFFCCC9B8); "GBC" -> Color(0xFF655A89); "GG" -> Color(0xFF535962); else -> Color(0xFF586B96) }
        drawRoundRect(Color.Black.copy(alpha = .45f), Offset(x + 4f, y + 6f), Size(w,h), CornerRadius(h*.12f))
        drawRoundRect(body, Offset(x,y), Size(w,h), CornerRadius(h*.12f))
        val sx = x + w * if (horizontal) .25f else .13f
        val sy = y + h * .12f
        val sw = w * if (horizontal) .50f else .74f
        val sh = h * if (horizontal) .72f else .42f
        drawRoundRect(Ink, Offset(sx,sy), Size(sw,sh), CornerRadius(h*.05f))
        drawRoundRect(if (system == "GB") Color(0xFF8E9D60) else Color(0xFF889B9C),
            Offset(sx+sw*.1f,sy+sh*.13f), Size(sw*.8f,sh*.74f), CornerRadius(h*.02f))
        val d = h*.13f
        val dx = x + w * if (horizontal) .13f else .25f
        val dy = y + h * if (horizontal) .50f else .72f
        drawRect(Ink, Offset(dx-d*.5f,dy-d*.16f), Size(d,d*.32f))
        drawRect(Ink, Offset(dx-d*.16f,dy-d*.5f), Size(d*.32f,d))
        val bx = x + w * if (horizontal) .85f else .72f
        drawCircle(if (system == "GB") Color(0xFF87465A) else Paper, h*.047f, Offset(bx,dy-d*.2f))
        drawCircle(if (system == "GB") Color(0xFF87465A) else Paper, h*.047f, Offset(bx-d*.58f,dy+d*.3f))
    }
}

