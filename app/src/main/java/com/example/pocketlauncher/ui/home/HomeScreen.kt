package com.example.pocketlauncher.ui.home

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
    val system = sampleSystems[state.systemIndex]
    val game = system.games[state.menuIndex]
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF293332), Ink)))) {
        val unit = (maxHeight.value / 360f).coerceIn(0.65f, 2f)
        val edge = (22 * unit).dp
        Column(Modifier.fillMaxSize().padding(horizontal = edge, vertical = (10 * unit).dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("POCKET COLLECTION", color = Paper, fontSize = (14 * unit).sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Spacer(Modifier.weight(1f))
                Text("DEMO  •  " + status, color = Muted, fontSize = (10 * unit).sp)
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
                            Text("${state.systemIndex + 1} / ${sampleSystems.size}  •  ${system.games.size} SAMPLE GAMES", color = Muted, fontSize = (9 * unit).sp, letterSpacing = .8.sp)
                        }
                        Spacer(Modifier.weight(1f))
                        Text("R1", color = Muted, fontSize = (11 * unit).sp)
                    }
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        ShelfCarousel(system, state.menuIndex, unit)
                    }
                    Column(Modifier.fillMaxWidth().padding(vertical = (5 * unit).dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(game.title, color = Paper, fontSize = (22 * unit).sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${game.subtitle}  •  ${state.menuIndex + 1} / ${system.games.size}  •  Preview only", color = Muted, fontSize = (11 * unit).sp)
                    }
                }
                Screen.SYSTEMS -> {
                    Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(Modifier.height((10 * unit).dp))
                        Text("Choose a system", color = Paper, fontSize = (22 * unit).sp, fontWeight = FontWeight.SemiBold)
                        Text("YOUR HANDHELD COLLECTION", color = Muted, fontSize = (10 * unit).sp, letterSpacing = 1.sp)
                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy((14 * unit).dp), verticalAlignment = Alignment.CenterVertically) {
                            sampleSystems.forEachIndexed { i, item ->
                                val selected = state.systemIndex == i
                                val scale by animateFloatAsState(if (selected) 1f else .92f, tween(180), label = "systemScale")
                                Column(Modifier.weight(1f).graphicsLayer { scaleX = scale; scaleY = scale }
                                    .background(Color(0xFF202827), RoundedCornerShape(12.dp))
                                    .border(if (selected) 2.dp else 1.dp, if (selected) Mint else Color.White.copy(alpha = .12f), RoundedCornerShape(12.dp))
                                    .padding((9 * unit).dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    ConsoleArt(item.shortName, Modifier.fillMaxWidth().height((104 * unit).dp))
                                    Spacer(Modifier.height((6 * unit).dp))
                                    Text(item.name, color = Paper, fontSize = (14 * unit).sp, maxLines = 1)
                                    Text("${item.games.size} sample games", color = Muted, fontSize = (10 * unit).sp)
                                }
                            }
                        }
                        Text(system.name, color = Mint, fontSize = (15 * unit).sp, modifier = Modifier.padding(bottom = (8 * unit).dp))
                    }
                }
                Screen.SETTINGS -> {
                    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Settings", color = Paper, fontSize = (23 * unit).sp)
                        Spacer(Modifier.height((16 * unit).dp))
                        listOf("Controller diagnostics", "Return").forEachIndexed { i, label ->
                            val selected = state.settingsIndex == i
                            Text(label, modifier = Modifier.fillMaxWidth(.65f).padding(vertical = 3.dp)
                                .background(if (selected) Mint.copy(alpha = .15f) else Color(0xFF202827), RoundedCornerShape(8.dp))
                                .border(1.dp, if (selected) Mint else Color.Transparent, RoundedCornerShape(8.dp)).padding((10 * unit).dp),
                                color = if (selected) Mint else Paper, fontSize = (15 * unit).sp)
                        }
                        Spacer(Modifier.height((10 * unit).dp))
                        Text(if (state.engineReady) "JNI ENGINE READY • Emulation not implemented" else "JNI ENGINE UNAVAILABLE", color = Muted, fontSize = (10 * unit).sp)
                    }
                }
                Screen.DETAILS -> {
                    Row(Modifier.weight(1f).fillMaxWidth().padding((10 * unit).dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(.9f), contentAlignment = Alignment.Center) { GameBox(game, system.shortName, true, unit) }
                        Column(Modifier.weight(1.2f).padding(start = (20 * unit).dp)) {
                            Text(system.name.uppercase(), color = Mint, fontSize = (11 * unit).sp)
                            Text(game.title, color = Paper, fontSize = (24 * unit).sp, fontWeight = FontWeight.Bold)
                            Text(game.subtitle, color = Muted, fontSize = (13 * unit).sp)
                            Spacer(Modifier.height((12 * unit).dp))
                            Text("Sample collection entry", color = Paper, fontSize = (14 * unit).sp)
                            Text("ROM importing and gameplay will arrive in later phases.", color = Muted, fontSize = (12 * unit).sp)
                        }
                    }
                }
                else -> Spacer(Modifier.weight(1f))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .12f)))
            Row(Modifier.fillMaxWidth().padding(top = (7 * unit).dp), verticalAlignment = Alignment.CenterVertically) {
                val hints = when (state.screen) {
                    Screen.HOME -> listOf("↔" to "Browse", "A" to "Details", "B" to "Systems", "L1/R1" to "Switch")
                    Screen.SYSTEMS -> listOf("↔" to "Browse", "A" to "Open", "B" to "Back")
                    Screen.SETTINGS -> listOf("↕" to "Navigate", "A" to "Select", "B" to "Back")
                    else -> listOf("B" to "Back")
                }
                hints.forEach { (button, action) ->
                    Hint(button, action, unit)
                    Spacer(Modifier.width((9 * unit).dp))
                }
                Spacer(Modifier.weight(1f))
                if (state.screen == Screen.HOME || state.screen == Screen.SYSTEMS) Hint("START", "Settings", unit)
                else Text("v0.5.0", color = Mint, fontSize = (10 * unit).sp)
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

private fun boxRatio(system: String): Float = if (system == "GBA") 1.0f else .80f

@Composable
private fun ShelfCarousel(system: SampleSystem, selected: Int, unit: Float) {
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val localDensity = LocalDensity.current
        val cardHeight = minOf(maxHeight * .79f, maxWidth * .25f / boxRatio(system.shortName))
        val cardWidth = cardHeight * boxRatio(system.shortName)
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
        key(system.shortName) {
            system.games.forEachIndexed { index, entry ->
                key(index) {
                    val offset = Math.floorMod(index - selected + 2, system.games.size) - 2
                    val position = remember { Animatable(offset.toFloat()) }
                    LaunchedEffect(offset) {
                        // Wrap offscreen instead of sliding a distant card through the centre.
                        if (abs(position.value - offset) > 2.5f) position.snapTo(if (offset < 0) -3f else 3f)
                        position.animateTo(offset.toFloat(), tween(210))
                    }
                    val scale by animateFloatAsState(if (offset == 0) 1f else if (abs(offset) == 1) .81f else .72f, tween(210), label = "scale")
                    val angle by animateFloatAsState((offset * -12f).coerceIn(-24f, 24f), tween(210), label = "angle")
                    val opacity by animateFloatAsState(if (offset == 0) 1f else .78f, tween(210), label = "opacity")
                    Box(Modifier.align(Alignment.BottomCenter).padding(bottom = shelfBottom)
                        .size(cardWidth, cardHeight).zIndex(if (offset == 0) 2f else 1f)
                        .graphicsLayer {
                            translationX = position.value * stepPx
                            scaleX = scale; scaleY = scale
                            rotationY = angle; cameraDistance = 18f * localDensity.density
                            transformOrigin = TransformOrigin(.5f, 1f)
                            alpha = opacity
                        }) {
                        GameBox(entry, system.shortName, offset == 0, unit)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleArt(system: String, modifier: Modifier) {
    Canvas(modifier) {
        val horizontal = system == "GBA"
        val h = size.height * if (horizontal) .67f else .92f
        val w = minOf(size.width * .88f, h * if (horizontal) 1.8f else .65f)
        val x = (size.width - w) / 2
        val y = (size.height - h) / 2
        val body = when (system) { "GB" -> Color(0xFFCCC9B8); "GBC" -> Color(0xFF655A89); else -> Color(0xFF586B96) }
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

@Composable
private fun GameBox(game: SampleGame, system: String, focused: Boolean, unit: Float) {
    val color = Color(game.color)
    Box(Modifier.fillMaxWidth().widthIn(max = (160 * unit).dp).aspectRatio(boxRatio(system))) {
        Canvas(Modifier.fillMaxSize()) {
            drawOval(Color.Black.copy(alpha = .35f), topLeft = Offset(size.width * .06f, size.height * .96f), size = Size(size.width*.94f,size.height*.075f))
        }
        Box(Modifier.fillMaxSize().offset(x = (4 * unit).dp, y = (3 * unit).dp)
            .background(Color(0xFF0B1011), RoundedCornerShape(3.dp)))
        Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(color, color.copy(alpha = .85f))), RoundedCornerShape(3.dp))
            .border(if (focused) 2.dp else 1.dp, if (focused) Mint else Color.White.copy(alpha = .25f), RoundedCornerShape(3.dp))
            .padding((5 * unit).dp)) {
            Text(when (system) { "GB" -> "GAME BOY"; "GBC" -> "GAME BOY COLOR"; else -> "GAME BOY ADVANCE" },
                color = Ink, fontSize = (7.5f * unit).sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Clip,
                modifier = Modifier.fillMaxWidth().background(Paper).padding((3 * unit).dp))
            Canvas(Modifier.weight(1f).fillMaxWidth()) {
                val radius = size.minDimension * .30f
                drawCircle(Color.White.copy(alpha = .22f), radius, Offset(size.width * .55f, size.height * .44f))
                drawCircle(Color.Black.copy(alpha = .17f), radius * .67f, Offset(size.width * .37f, size.height * .57f))
                for (i in 0..3) drawLine(Paper.copy(alpha = .28f),
                    Offset(size.width * .12f, size.height * (.72f + i * .05f)),
                    Offset(size.width * .87f, size.height * (.38f + i * .08f)), strokeWidth = 2f * density)
            }
            Text(game.title, color = Paper, fontSize = (12 * unit).sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}
