package com.example.iosrustlauncher

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

data class AppInfo(val name: String, val packageName: String)

enum class Ios26ThemeMode(val label: String) {
    CLASSIC("Klasik"), CLEAR("Clear Glass"), TINTED("Tinted")
}

object IconMemoryCache { val cache = mutableStateMapOf<String, ImageBitmap>() }

fun Modifier.liquidGlassSurface(
    cornerRadius: Int = 28,
    tintColor: Color = Color.White.copy(alpha = 0.16f),
    borderAlpha: Float = 0.65f
): Modifier = this
    .clip(RoundedCornerShape(cornerRadius.dp))
    .background(Brush.verticalGradient(listOf(tintColor.copy(alpha = (tintColor.alpha + 0.14f).coerceAtMost(0.95f)), tintColor)))
    .border(BorderStroke(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = borderAlpha), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = borderAlpha * 0.6f)))), RoundedCornerShape(cornerRadius.dp))

@Composable
fun PocoF1StatusHeader(themeMode: Ios26ThemeMode, onCycleTheme: () -> Unit, onOpenControlCenter: () -> Unit) {
    val context = LocalContext.current
    var timeStr by remember { mutableStateOf("13:02") }
    var batteryPct by remember { mutableIntStateOf(100) }
    var isCharging by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val timeFmt = SimpleDateFormat("H:mm", Locale.getDefault())
        while (true) {
            timeStr = timeFmt.format(Date())
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (pct > 0) batteryPct = pct
            delay(3000L)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = timeStr, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { onCycleTheme() })
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.clickable { onOpenControlCenter() }) {
            Icon(Icons.Rounded.SignalCellularAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            Icon(Icons.Rounded.Wifi, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            Box(modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(if (isCharging) Color(0xFF34C759) else Color.White.copy(alpha = 0.85f)).padding(horizontal = 4.dp, vertical = 1.dp)) {
                Text(text = "$batteryPct", color = if (isCharging) Color.White else Color.Black, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun Ios26DualWidgetsRow(modifier: Modifier = Modifier) {
    var dayName by remember { mutableStateOf("THURSDAY") }
    var dayNumber by remember { mutableStateOf("10") }

    LaunchedEffect(Unit) {
        val dayNameFmt = SimpleDateFormat("EEEE", Locale.ENGLISH)
        val dayNumFmt = SimpleDateFormat("d", Locale.getDefault())
        while (true) {
            val now = Date()
            dayName = dayNameFmt.format(now).uppercase()
            dayNumber = dayNumFmt.format(now)
            delay(60000L)
        }
    }

    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f).liquidGlassSurface(24, Color(0xFF1E56A0).copy(alpha = 0.58f), 0.45f).padding(14.dp)) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Bintan Pesisir", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.width(3.dp))
                            Icon(Icons.Rounded.NearMe, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                        }
                        Text("29°", color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Light, letterSpacing = (-1.5).sp)
                    }
                    Column {
                        Icon(Icons.Rounded.Cloud, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("Partly Cloudy", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Text("H:31°  L:25°", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
            Text("Weather", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f).shadow(6.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.96f)).padding(14.dp)) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(dayName, color = Color(0xFFFF3B30), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                        Text(dayNumber, color = Color(0xFF1C1C1E), fontSize = 36.sp, fontWeight = FontWeight.Normal, letterSpacing = (-1).sp)
                    }
                    Column {
                        Text("No Events", color = Color(0xFF8E8E93), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text("Today", color = Color(0xFF8E8E93), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
            Text("Calendar", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
    }
}
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        BigGlassCircleToggle(Icons.Rounded.AutoAwesome, themeMode != Ios26ThemeMode.CLASSIC, onCycleTheme)
                        BigGlassCircleToggle(Icons.Rounded.Settings, false) { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                    }
                }
            }
        }
    }
}

@Composable
fun VerticalGlassSlider(value: Float, onValueChange: (Float) -> Unit, icon: ImageVector, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.liquidGlassSurface(26, Color.White.copy(alpha = 0.16f)).pointerInput(Unit) {
            detectVerticalDragGestures { change, dragAmount ->
                change.consume()
                onValueChange((value + (-dragAmount / size.height.toFloat())).coerceIn(0f, 1f))
            }
        },
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(modifier = Modifier.fillMaxWidth().fillMaxHeight(value.coerceIn(0.08f, 1f)).background(Color.White.copy(alpha = 0.92f)))
        Icon(icon, contentDescription = null, tint = if (value > 0.25f) Color(0xFF1C1C1E) else Color.White, modifier = Modifier.padding(bottom = 16.dp).size(24.dp))
    }
}

@Composable
fun RoundControlButton(icon: ImageVector, active: Boolean, onClick: () -> Unit) {
    Box(modifier = Modifier.size(54.dp).clip(CircleShape).background(if (active) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.16f)).clickable { onClick() }, contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}

@Composable
fun BigGlassCircleToggle(icon: ImageVector, active: Boolean, onClick: () -> Unit) {
    Box(modifier = Modifier.size(68.dp).liquidGlassSurface(34, if (active) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.16f)).clickable { onClick() }, contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = if (active) Color(0xFF1C1C1E) else Color.White, modifier = Modifier.size(28.dp))
    }
}

@Composable
fun Ios26SpotlightOverlay(query: String, onQueryChange: (String) -> Unit, apps: List<AppInfo>, onDismiss: () -> Unit) {
    val filtered = remember(query, apps) { if (query.isBlank()) apps else apps.filter { it.name.contains(query, ignoreCase = true) } }
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.82f)).clickable { onDismiss() }.padding(horizontal = 20.dp, vertical = 48.dp)) {
        Column(modifier = Modifier.fillMaxWidth().clickable(enabled = false) {}, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(text = "App Library (${apps.size} Aplikasi)", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            OutlinedTextField(value = query, onValueChange = onQueryChange, placeholder = { Text("Cari aplikasi...", color = Color.White.copy(alpha = 0.6f)) }, singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.4f)), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth())
            LazyVerticalGrid(columns = GridCells.Fixed(4), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(filtered.size, key = { filtered[it].packageName }) { idx -> Ios26AppIcon(app = filtered[idx], themeMode = Ios26ThemeMode.CLASSIC, showLabel = true) }
            }
        }
    }
}
