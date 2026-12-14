package com.example.iosrustlauncher

import android.content.Context
import android.graphics.BitmapFactory
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.combinedClickable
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

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun Ios26AppIcon(app: AppInfo, themeMode: Ios26ThemeMode, showLabel: Boolean) {
    val context = LocalContext.current
    val pm = context.packageManager
    val haptic = LocalHapticFeedback.current
    val cachedBitmap = IconMemoryCache.cache[app.packageName]
    val prefs = remember { context.getSharedPreferences("prism_custom_icons", Context.MODE_PRIVATE) }
    var customBitmap by remember(app.packageName) { mutableStateOf<ImageBitmap?>(null) }
    var showMenu by remember { mutableStateOf(false) }

    // Restore the user's selected icon after the launcher is reopened.
    LaunchedEffect(app.packageName) {
        val saved = prefs.getString(app.packageName, null)
        if (!saved.isNullOrBlank()) {
            try {
                val uri = Uri.parse(saved)
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    customBitmap = BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            } catch (_: Exception) {
                // If the image was deleted or access was revoked, use the original app icon.
                prefs.edit().remove(app.packageName).apply()
            }
        }
    }

    val iconPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                prefs.edit().putString(app.packageName, uri.toString()).apply()
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    customBitmap = BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            } catch (_: Exception) {
                // Keep the current icon if the selected image cannot be read.
            }
        }
    }

    val colorFilter = remember(themeMode) {
        when (themeMode) {
            Ios26ThemeMode.CLEAR -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.15f) })
            Ios26ThemeMode.TINTED -> ColorFilter.tint(Color(0xFF7DD3FC), blendMode = BlendMode.Modulate)
            Ios26ThemeMode.CLASSIC -> null
        }
    }

    Box {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.combinedClickable(
                onClick = {
                    pm.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showMenu = true
                }
            )
        ) {
            Box(
                modifier = Modifier.size(if (showLabel) 58.dp else 52.dp)
                    .shadow(4.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (themeMode == Ios26ThemeMode.CLASSIC) Color.White else Color.White.copy(alpha = 0.22f))
                    .then(if (themeMode != Ios26ThemeMode.CLASSIC) Modifier.border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(16.dp)) else Modifier),
                contentAlignment = Alignment.Center
            ) {
                val displayBitmap = customBitmap ?: cachedBitmap
                if (displayBitmap != null) {
                    Image(
                        bitmap = displayBitmap,
                        contentDescription = app.name,
                        alpha = if (themeMode == Ios26ThemeMode.CLASSIC) 1.0f else 0.85f,
                        colorFilter = colorFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.24f), Color.Transparent, Color.Black.copy(alpha = 0.12f)))))
            }
            if (showLabel) {
                Spacer(Modifier.height(4.dp))
                Text(app.name, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(
                text = { Text("Ganti Ikon dari Galeri") },
                onClick = { showMenu = false; iconPicker.launch(arrayOf("image/*")) }
            )
            if (customBitmap != null) {
                DropdownMenuItem(
                    text = { Text("Gunakan Ikon Asli") },
                    onClick = {
                        showMenu = false
                        customBitmap = null
                        prefs.edit().remove(app.packageName).apply()
                    }
                )
            }
            DropdownMenuItem(
                text = { Text("Info Aplikasi") },
                onClick = {
                    showMenu = false
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", app.packageName, null)
                    })
                }
            )
            DropdownMenuItem(
                text = { Text("Hapus Aplikasi", color = Color.Red) },
                onClick = {
                    showMenu = false
                    context.startActivity(Intent(Intent.ACTION_DELETE).apply {
                        data = Uri.fromParts("package", app.packageName, null)
                    })
                }
            )
        }
    }
}

@Composable
fun Ios26ControlCenterOverlay(themeMode: Ios26ThemeMode, onCycleTheme: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volumeFraction by remember { mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol) }
    var brightnessFraction by remember { mutableFloatStateOf(0.65f) }
    var torchOn by remember { mutableStateOf(false) }
    var isSilent by remember { mutableStateOf(audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) }
    var isPlaying by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.88f)).clickable { onDismiss() }.padding(horizontal = 22.dp, vertical = 38.dp)) {
        Column(modifier = Modifier.fillMaxWidth().clickable(enabled = false) {}, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCycleTheme) { Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp)) }
                Text("Control Center • ${themeMode.label}", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp)) }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(modifier = Modifier.weight(1f).aspectRatio(1f).liquidGlassSurface(30, Color.White.copy(alpha = 0.14f)).padding(14.dp)) {
                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            RoundControlButton(Icons.Rounded.AirplanemodeActive, false) { context.startActivity(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)) }
                            RoundControlButton(Icons.Rounded.WifiTethering, true) { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            RoundControlButton(Icons.Rounded.Wifi, true) { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                            RoundControlButton(Icons.Rounded.Bluetooth, true) { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f).aspectRatio(1f).liquidGlassSurface(30, Color.White.copy(alpha = 0.14f)).padding(14.dp)) {
                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFFF2D55)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White) }
                            Icon(Icons.Rounded.Sensors, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                        }
                        Column { Text("Apple Music", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1); Text("Poco F1 Audio", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, maxLines = 1) }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.FastRewind, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp).clickable { audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PREVIOUS)); audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PREVIOUS)) })
                            Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp).clickable { isPlaying = !isPlaying; audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)); audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)) })
                            Icon(Icons.Rounded.FastForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp).clickable { audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_NEXT)); audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_NEXT)) })
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    VerticalGlassSlider(brightnessFraction, { brightnessFraction = it }, Icons.Rounded.WbSunny, Modifier.weight(1f).height(152.dp))
                    VerticalGlassSlider(volumeFraction, { volumeFraction = it; audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (it * maxVol).toInt(), 0) }, Icons.Rounded.VolumeUp, Modifier.weight(1f).height(152.dp))
                }
                Column(modifier = Modifier.weight(1f).height(152.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        BigGlassCircleToggle(if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff, torchOn) { try { val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager; val id = cm.cameraIdList.firstOrNull(); if (id != null) { torchOn = !torchOn; cm.setTorchMode(id, torchOn) } } catch (e: Exception) {} }
                        BigGlassCircleToggle(if (isSilent) Icons.Rounded.NotificationsOff else Icons.Rounded.NotificationsActive, isSilent) { try { isSilent = !isSilent; audioManager.ringerMode = if (isSilent) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL } catch (e: Exception) {} }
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

data class CategoryFolderInfo(val categoryName: String, val apps: List<AppInfo>)

@Composable
fun Ios26AppLibraryPage(folders: List<CategoryFolderInfo>, themeMode: Ios26ThemeMode, onOpenAll: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(modifier = Modifier.fillMaxWidth().liquidGlassSurface(20, Color.White.copy(alpha = 0.20f), 0.55f).clickable { onOpenAll() }.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("App Library • Cari Semua Aplikasi", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
            }
        }
        LazyVerticalGrid(columns = GridCells.Fixed(2), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(folders.size) { idx ->
                val folder = folders[idx]
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f).liquidGlassSurface(26, Color.White.copy(alpha = 0.16f), 0.55f).padding(12.dp)) {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                folder.apps.getOrNull(0)?.let { Ios26AppIcon(it, themeMode, false) }
                                folder.apps.getOrNull(1)?.let { Ios26AppIcon(it, themeMode, false) }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                folder.apps.getOrNull(2)?.let { Ios26AppIcon(it, themeMode, false) }
                                Box(modifier = Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.12f)).clickable { onOpenAll() }, contentAlignment = Alignment.Center) {
                                    Text("+${(folder.apps.size - 3).coerceAtLeast(1)}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(folder.categoryName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
fun Ios26VectorSkin(pkg: String, name: String): Boolean {
    val p = pkg.lowercase()
    val n = name.lowercase()
    val skin: Triple<List<Color>, ImageVector, Color>? = when {
        p.contains("dialer") || p.contains("telecom") || p.contains("contacts") || n.contains("telepon") || n.contains("phone") || n.contains("kontak") ->
            Triple(listOf(Color(0xFF4CD964), Color(0xFF28CD41)), Icons.Rounded.Call, Color.White)
        p.contains("mms") || p.contains("messaging") || p.contains("whatsapp") || n.contains("pesan") || n.contains("messages") || n.contains("whatsapp") ->
            Triple(listOf(Color(0xFF5AC8FA), Color(0xFF34C759)), Icons.Rounded.ChatBubble, Color.White)
        p.contains("camera") || p.contains("aperture") || n.contains("kamera") || n.contains("camera") ->
            Triple(listOf(Color(0xFFE5E5EA), Color(0xFF8E8E93)), Icons.Rounded.PhotoCamera, Color(0xFF1C1C1E))
        p.contains("gallery") || p.contains("photos") || n.contains("galeri") || n.contains("foto") || n.contains("photos") ->
            Triple(listOf(Color(0xFFFFFFFF), Color(0xFFF2F2F7)), Icons.Rounded.FilterVintage, Color(0xFFFF2D55))
        p.contains("settings") || n.contains("setelan") || n.contains("pengaturan") || n.contains("settings") ->
            Triple(listOf(Color(0xFF8E8E93), Color(0xFF48484A)), Icons.Rounded.Settings, Color.White)
        p.contains("calculator") || n.contains("kalkulator") || n.contains("calculator") ->
            Triple(listOf(Color(0xFF3A3A3C), Color(0xFF1C1C1E)), Icons.Rounded.Calculate, Color(0xFFFF9F0A))
        p.contains("deskclock") || p.contains("clock") || n == "jam" || n == "clock" ->
            Triple(listOf(Color(0xFF1C1C1E), Color(0xFF000000)), Icons.Rounded.AccessTime, Color.White)
        p.contains("calendar") || n.contains("kalender") || n.contains("calendar") ->
            Triple(listOf(Color(0xFFFFFFFF), Color(0xFFF2F2F7)), Icons.Rounded.CalendarToday, Color(0xFFFF3B30))
        p.contains("music") || p.contains("eleven") || p.contains("spotify") || p.contains("youtube") || n.contains("musik") || n.contains("music") ->
            Triple(listOf(Color(0xFFFF375F), Color(0xFFFF2D55)), Icons.Rounded.MusicNote, Color.White)
        p.contains("chrome") || p.contains("browser") || p.contains("jelly") || p.contains("brave") || n.contains("browser") || n.contains("chrome") ->
            Triple(listOf(Color(0xFF5AC8FA), Color(0xFF007AFF)), Icons.Rounded.Explore, Color.White)
        p.contains("maps") || n.contains("peta") || n.contains("maps") ->
            Triple(listOf(Color(0xFF34C759), Color(0xFF007AFF)), Icons.Rounded.Navigation, Color.White)
        p.contains("documentsui") || p.contains("files") || n.contains("file") || n.contains("berkas") ->
            Triple(listOf(Color(0xFF64D2FF), Color(0xFF0A84FF)), Icons.Rounded.Folder, Color.White)
        p.contains("vending") || n.contains("play store") ->
            Triple(listOf(Color(0xFF0A84FF), Color(0xFF0055D4)), Icons.Rounded.ShoppingBag, Color.White)
        else -> null
    }
    if (skin != null) {
        Box(
            modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(skin.first)),
            contentAlignment = Alignment.Center
        ) {
            Icon(skin.second, contentDescription = name, tint = skin.third, modifier = Modifier.size(34.dp))
            Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent, Color.Black.copy(alpha = 0.15f)))))
        }
        return true
    }
    return false
}
