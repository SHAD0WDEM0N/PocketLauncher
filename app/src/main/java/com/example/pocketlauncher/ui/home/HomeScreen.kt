package com.example.pocketlauncher.ui.home

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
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
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val y = size.height * .84f
                            drawRect(Brush.verticalGradient(listOf(Color(0xFF56605D), Color(0xFF1C2424)), startY = y, endY = size.height),
                                topLeft = Offset(0f, y), size = Size(size.width, size.height-y))
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal = (8 * unit).dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((8 * unit).dp)) {
                            for (offset in -2..2) {
                                val index = Math.floorMod(state.menuIndex + offset, system.games.size)
                                val entry = system.games[index]
                                Box(Modifier.weight(if (offset == 0) 1.35f else 1f), contentAlignment = Alignment.Center) {
                                    GameBox(entry, system.shortName, offset, unit)
                                }
                            }
                        }
                    }
                    Column(Modifier.fillMaxWidth().padding(vertical = (5 * unit).dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(game.title, color = Paper, fontSize = (22 * unit).sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${game.subtitle}  •  ${state.menuIndex + 1} / ${system.games.size}  •  Preview only", color = Muted, fontSize = (11 * unit).sp)
                    }
                }
                Screen.SETTINGS -> {
                    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Settings", color = Paper, fontSize = (23 * unit).sp)
                        Spacer(Modifier.height((16 * unit).dp))
                        listOf("Controller diagnostics", "Return to collection").forEachIndexed { i, label ->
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
                        Box(Modifier.weight(.9f), contentAlignment = Alignment.Center) { GameBox(game, system.shortName, 0, unit) }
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
                    Screen.HOME -> "← → Browse    A / X Details    L1 / R1 System"
                    Screen.SETTINGS -> "↑ ↓ Navigate    A Select    B Back"
                    else -> "B Back"
                }
                Text(hints, color = Paper, fontSize = (10 * unit).sp)
                Spacer(Modifier.weight(1f))
                Text(if (state.screen == Screen.HOME) "START Settings" else "v0.4.0", color = Mint, fontSize = (10 * unit).sp)
            }
        }
    }
}

@Composable
private fun GameBox(game: SampleGame, system: String, offset: Int, unit: Float) {
    val focused = offset == 0
    val scale by animateFloatAsState(if (focused) 1f else .84f, tween(180), label = "boxScale")
    val angle by animateFloatAsState(if (offset < 0) 16f else if (offset > 0) -16f else 0f, tween(180), label = "boxAngle")
    val color = Color(game.color)
    Box(Modifier.fillMaxWidth().widthIn(max = (160 * unit).dp).aspectRatio(.82f).graphicsLayer {
        scaleX = scale; scaleY = scale; rotationY = angle; cameraDistance = 14f * density
        alpha = if (focused) 1f else .76f
    }) {
        Box(Modifier.fillMaxSize().offset(x = (5 * unit).dp, y = (4 * unit).dp).background(Color(0xFF0B1011), RoundedCornerShape(4.dp)))
        Column(Modifier.fillMaxSize().background(color, RoundedCornerShape(4.dp))
            .border(if (focused) 2.dp else 1.dp, if (focused) Mint else Color.White.copy(alpha = .25f), RoundedCornerShape(4.dp))
            .padding((5 * unit).dp)) {
            Text(system, color = Ink, fontSize = (10 * unit).sp, fontWeight = FontWeight.Black,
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
