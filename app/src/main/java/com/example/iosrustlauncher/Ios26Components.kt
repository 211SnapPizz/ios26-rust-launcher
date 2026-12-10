package com.example.iosrustlauncher

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    CLEAR("Clear Glass"),
    TINTED("Tinted Glass"),
    CLASSIC("Klasik")
}

object IconMemoryCache {
    val cache = mutableStateMapOf<String, ImageBitmap>()
}

fun Modifier.liquidGlassSurface(
    cornerRadius: Int = 28,
    tintColor: Color = Color.White.copy(alpha = 0.16f)
): Modifier = this
    .clip(RoundedCornerShape(cornerRadius.dp))
    .background(
        brush = Brush.verticalGradient(
            colors = listOf(
                tintColor.copy(alpha = tintColor.alpha + 0.15f),
                tintColor
            )
        )
    )
    .border(
        BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.65f),
                    Color.White.copy(alpha = 0.08f),
                    Color.White.copy(alpha = 0.35f)
                )
            )
        ),
        shape = RoundedCornerShape(cornerRadius.dp)
    )

@Composable
fun PocoF1NotchHeader(
    themeMode: Ios26ThemeMode,
    onCycleTheme: () -> Unit,
    onControlCenterClick: () -> Unit
) {
    val context = LocalContext.current
    var batteryPct by remember { mutableIntStateOf(100) }
    var isCharging by remember { mutableStateOf(false) }
    var chargeEstimate by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        while (true) {
            val statusIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val status = statusIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (pct > 0) batteryPct = pct

            if (isCharging && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val msRemaining = bm.computeChargeTimeRemaining()
                chargeEstimate = if (msRemaining > 0) {
                    val mins = (msRemaining / 60000).toInt()
                    " • Penuh ${mins}m"
                } else " • Mengisi"
            } else {
                chargeEstimate = ""
            }
            delay(5000L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.76f))
                    .clickable { onCycleTheme() }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = themeMode.label,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.76f))
                    .clickable { onControlCenterClick() }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isCharging) Icons.Rounded.Bolt else Icons.Rounded.Wifi,
                    contentDescription = null,
                    tint = if (isCharging) Color(0xFFFACC15) else Color.White,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "$batteryPct%$chargeEstimate",
                    color = Color(0xFF4ADE80),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun Ios26ClockWidget(
    isBold: Boolean,
    onToggleFont: () -> Unit,
    modifier: Modifier = Modifier
) {
    var timeStr by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEEE, d MMMM", Locale("id", "ID"))
        while (true) {
            val now = Date()
            timeStr = timeFmt.format(now)
            dateStr = dateFmt.format(now)
            delay(1000L)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(cornerRadius = 26, tintColor = Color.White.copy(alpha = 0.14f))
            .clickable { onToggleFont() }
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = dateStr.uppercase(),
                    color = Color.White.copy(alpha = 0.80f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                )
                Text(
                    text = timeStr,
                    color = Color.White,
                    fontSize = 46.sp,
                    fontWeight = if (isBold) FontWeight.Bold else FontWeight.Light,
                    letterSpacing = (-1.5).sp
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Icon(
                    imageVector = Icons.Rounded.WbSunny,
                    contentDescription = null,
                    tint = Color(0xFFFDE047),
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text("29° Cerah", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text("Tap jam: Gaya Font", color = Color.White.copy(alpha = 0.65f), fontSize = 9.sp)
            }
        }
    }
}

@Composable
fun Ios26AppIcon(app: AppInfo, themeMode: Ios26ThemeMode, showLabel: Boolean) {
    val context = LocalContext.current
    val pm = context.packageManager
    val haptic = LocalHapticFeedback.current
    val cachedBitmap = IconMemoryCache.cache[app.packageName]
    var showMenu by remember { mutableStateOf(false) }

    val colorFilter = remember(themeMode) {
        when (themeMode) {
            Ios26ThemeMode.CLEAR -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.18f) })
            Ios26ThemeMode.TINTED -> ColorFilter.tint(Color(0xFF7DD3FC), blendMode = BlendMode.Modulate)
            Ios26ThemeMode.CLASSIC -> null
        }
    }

    val surfaceTint = when (themeMode) {
        Ios26ThemeMode.CLEAR -> Color.White.copy(alpha = 0.18f)
        Ios26ThemeMode.TINTED -> Color(0xFF0284C7).copy(alpha = 0.30f)
        Ios26ThemeMode.CLASSIC -> Color.White.copy(alpha = 0.92f)
    }

    Box {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.pointerInput(app.packageName) {
                detectTapGestures(
                    onTap = {
                        pm.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
                    },
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showMenu = true
                    }
                )
            }
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .liquidGlassSurface(cornerRadius = 15, tintColor = surfaceTint),
                contentAlignment = Alignment.Center
            ) {
                if (cachedBitmap != null) {
                    Image(
                        bitmap = cachedBitmap,
                        contentDescription = app.name,
alpha = if (themeMode == Ios26ThemeMode.CLASSIC) 1.0f else 0.88f,
colorFilter = colorFilter,
modifier = Modifier
.fillMaxSize()
.padding(if (themeMode == Ios26ThemeMode.CLASSIC) 2.dp else 5.dp)
.clip(RoundedCornerShape(13.dp))
)
}
}
if (showLabel) {
Spacer(modifier = Modifier.height(4.dp))
Text(
text = app.name,
color = Color.White,
fontSize = 11.sp,
maxLines = 1,
overflow = TextOverflow.Ellipsis
)
}
}
// Context Menu Haptic ala iOS 26 saat ikon ditahan lama
DropdownMenu(
expanded = showMenu,
onDismissRequest = { showMenu = false }
) {
DropdownMenuItem(
text = { Text("Info Aplikasi") },
onClick = {
showMenu = false
val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
data = Uri.fromParts("package", app.packageName, null)
}
context.startActivity(intent)
}
)
DropdownMenuItem(
text = { Text("Hapus Aplikasi", color = Color.Red) },
onClick = {
showMenu = false
val intent = Intent(Intent.ACTION_DELETE).apply {
data = Uri.fromParts("package", app.packageName, null)
}
context.startActivity(intent)
}
)
}
}
}
@Composable
fun Ios26ControlCenterOverlay(
themeMode: Ios26ThemeMode,
onCycleTheme: () -> Unit,
onDismiss: () -> Unit
) {
val context = LocalContext.current
val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
var volumeLevel by remember {
mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol)
}
var torchOn by remember { mutableStateOf(false) }
var isSilent by remember {
mutableStateOf(audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL)
}
Box(
modifier = Modifier
.fillMaxSize()
.background(Color.Black.copy(alpha = 0.68f))
.clickable { onDismiss() }
.padding(horizontal = 20.dp, vertical = 48.dp)
) {
Column(
modifier = Modifier
.fillMaxWidth()
.clickable(enabled = false) {},
verticalArrangement = Arrangement.spacedBy(14.dp)
) {
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
Text("Control Center", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
IconButton(onClick = onDismiss) {
Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White)
}
}
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
ControlTile(Icons.Rounded.Wifi, "Wi-Fi", true, Modifier.weight(1f)) {
context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
}
ControlTile(Icons.Rounded.Bluetooth, "Bluetooth", true, Modifier.weight(1f)) {
context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
}
}
// Tombol Hardware Asli Poco F1: Senter (Flashlight) & Mode Hening
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
ControlTile(
icon = if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
label = if (torchOn) "Senter: Nyala" else "Senter: Mati",
active = torchOn,
modifier = Modifier.weight(1f)
) {
try {
val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
val camId = cm.cameraIdList.firstOrNull()
if (camId != null) {
torchOn = !torchOn
cm.setTorchMode(camId, torchOn)
}
} catch (e: Exception) {}
}
ControlTile(
icon = if (isSilent) Icons.Rounded.NotificationsOff else Icons.Rounded.NotificationsActive,
label = if (isSilent) "Mode Hening" else "Dering Aktif",
active = isSilent,
modifier = Modifier.weight(1f)
) {
try {
isSilent = !isSilent
audioManager.ringerMode = if (isSilent) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL
} catch (e: Exception) {}
}
}
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
ControlTile(Icons.Rounded.AutoAwesome, "Tema: ${themeMode.label}", true, Modifier.weight(1f), onCycleTheme)
ControlTile(Icons.Rounded.Settings, "Setelan HP", false, Modifier.weight(1f)) {
context.startActivity(Intent(Settings.ACTION_SETTINGS))
}
}
Column(
modifier = Modifier
.fillMaxWidth()
.liquidGlassSurface(cornerRadius = 22)
.padding(16.dp)
) {
Row(verticalAlignment = Alignment.CenterVertically) {
Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = Color.White)
Spacer(modifier = Modifier.width(8.dp))
Text("Volume Media", color = Color.White, fontSize = 13.sp)
}
Slider(
value = volumeLevel,
onValueChange = {
volumeLevel = it
audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (it * maxVol).toInt(), 0)
},
colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White)
)
}
}
}
}
@Composable
fun ControlTile(
icon: ImageVector,
label: String,
active: Boolean,
modifier: Modifier = Modifier,
onClick: () -> Unit
) {
Box(
modifier = modifier
.height(68.dp)
.liquidGlassSurface(
cornerRadius = 22,
tintColor = if (active) Color(0xFF38BDF8).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.14f)
)
.clickable { onClick() }
.padding(14.dp),
contentAlignment = Alignment.CenterStart
) {
Row(verticalAlignment = Alignment.CenterVertically) {
Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
Spacer(modifier = Modifier.width(10.dp))
Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
}
}
}
@Composable
fun Ios26SpotlightOverlay(
query: String,
onQueryChange: (String) -> Unit,
apps: List<AppInfo>,
onDismiss: () -> Unit
) {
val filtered = remember(query, apps) {
if (query.isBlank()) apps
else apps.filter { it.name.contains(query, ignoreCase = true) }
}
Box(
modifier = Modifier
.fillMaxSize()
.background(Color.Black.copy(alpha = 0.82f))
.clickable { onDismiss() }
.padding(horizontal = 20.dp, vertical = 48.dp)
) {
Column(
modifier = Modifier
.fillMaxWidth()
.clickable(enabled = false) {},
verticalArrangement = Arrangement.spacedBy(16.dp)
) {
Text(
text = "App Library & Spotlight (${apps.size} Aplikasi)",
color = Color.White,
fontSize = 16.sp,
fontWeight = FontWeight.Bold
)
OutlinedTextField(
value = query,
onValueChange = onQueryChange,
placeholder = { Text("Cari semua aplikasi...", color = Color.White.copy(alpha = 0.6f)) },
singleLine = true,
colors = OutlinedTextFieldDefaults.colors(
focusedTextColor = Color.White,
unfocusedTextColor = Color.White,
focusedBorderColor = Color.White,
unfocusedBorderColor = Color.White.copy(alpha = 0.4f)
),
shape = RoundedCornerShape(18.dp),
modifier = Modifier.fillMaxWidth()
)
LazyVerticalGrid(
columns = GridCells.Fixed(4),
verticalArrangement = Arrangement.spacedBy(16.dp),
horizontalArrangement = Arrangement.spacedBy(14.dp)
) {
items(filtered.size, key = { filtered[it].packageName }) { idx ->
Ios26AppIcon(app = filtered[idx], themeMode = Ios26ThemeMode.CLASSIC, showLabel = true)
}
}
}
}
}
