package com.example.iosrustlauncher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.BatteryManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

data class AppInfo(val name: String, val packageName: String)
data class CategoryFolderInfo(val categoryName: String, val apps: List<AppInfo>)

enum class Ios26ThemeMode { CLASSIC, CLEAR, TINTED }

object IconMemoryCache {
    val cache = mutableMapOf<String, ImageBitmap>()
}

/**
 * Penyimpanan terpusat untuk Custom Icon.
 * Menyimpan salinan PNG 144x144 ke internal storage (filesDir/custom_icons)
 * agar 100% permanen meski HP di-restart atau file galeri asli dihapus,
 * sekaligus tetap ringan untuk POCO F1.
 */
object CustomIconStore {
    val customBitmaps = mutableStateMapOf<String, ImageBitmap>()
    private var isInitialized = false

    fun init(context: Context) {
        if (isInitialized) return
        isInitialized = true
        val dir = File(context.filesDir, "custom_icons")
        if (!dir.exists()) return
        dir.listFiles()?.forEach { file ->
            if (file.extension == "png") {
                val pkg = file.nameWithoutExtension
                BitmapFactory.decodeFile(file.absolutePath)?.let { bmp ->
                    customBitmaps[pkg] = bmp.asImageBitmap()
                }
            }
        }
    }

    suspend fun saveCustomIcon(context: Context, packageName: String, uri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }
                if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@withContext false

                var sampleSize = 1
                val targetSize = 144
                while (boundsOpts.outWidth / sampleSize > targetSize * 2 ||
                    boundsOpts.outHeight / sampleSize > targetSize * 2
                ) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val rawBmp = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext false

                val scaledBmp = Bitmap.createScaledBitmap(rawBmp, targetSize, targetSize, true)
                if (scaledBmp != rawBmp) rawBmp.recycle()

                val dir = File(context.filesDir, "custom_icons").apply { mkdirs() }
                val outFile = File(dir, "$packageName.png")
                FileOutputStream(outFile).use { fos ->
                    scaledBmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
                }

                withContext(Dispatchers.Main) {
                    customBitmaps[packageName] = scaledBmp.asImageBitmap()
                }
                true
            } catch (e: Exception) {
                false
            }
        }

    fun resetCustomIcon(context: Context, packageName: String) {
        val file = File(File(context.filesDir, "custom_icons"), "$packageName.png")
        if (file.exists()) file.delete()
        customBitmaps.remove(packageName)
    }
}

enum class PrismWidgetType(val label: String) {
    CLOCK("Jam & Tanggal"),
    BATTERY("Baterai"),
    CALENDAR("Kalender & Agenda"),
    WEATHER("Cuaca")
}

data class PrismWidgetItem(
    val id: String,
    val type: PrismWidgetType,
    val pageIndex: Int = 0,
    val configTitle: String = "",
    val configSubtitle: String = "",
    val is24Hour: Boolean = true
)

object PrismWidgetStore {
    private const val PREF_NAME = "prism_widgets_v1"
    private const val KEY_LIST = "widget_items_json"

    val widgets = mutableStateListOf<PrismWidgetItem>()
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_LIST, null)
        if (raw == null) {
            widgets.addAll(
                listOf(
                    PrismWidgetItem(
                        id = "w_clock_default",
                        type = PrismWidgetType.CLOCK,
                        pageIndex = 0,
                        is24Hour = true
                    ),
                    PrismWidgetItem(
                        id = "w_battery_default",
                        type = PrismWidgetType.BATTERY,
                        pageIndex = 0
                    )
                )
            )
            save(context)
            return
        }
        try {
            val arr = JSONArray(raw)
            widgets.clear()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val type = PrismWidgetType.entries.find { it.name == obj.optString("type") }
                    ?: PrismWidgetType.CLOCK
                widgets.add(
                    PrismWidgetItem(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        type = type,
                        pageIndex = obj.optInt("pageIndex", 0),
                        configTitle = obj.optString("configTitle", ""),
                        configSubtitle = obj.optString("configSubtitle", ""),
                        is24Hour = obj.optBoolean("is24Hour", true)
                    )
                )
            }
        } catch (_: Exception) {
        }
    }

    fun save(context: Context) {
        val arr = JSONArray()
        widgets.forEach { w ->
            arr.put(
                JSONObject().apply {
                    put("id", w.id)
                    put("type", w.type.name)
                    put("pageIndex", w.pageIndex)
                    put("configTitle", w.configTitle)
                    put("configSubtitle", w.configSubtitle)
                    put("is24Hour", w.is24Hour)
                }
            )
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LIST, arr.toString())
            .apply()
    }

    fun addWidget(context: Context, type: PrismWidgetType, pageIndex: Int) {
        val defaultTitle = when (type) {
            PrismWidgetType.WEATHER -> "Bintan Pesisir"
            PrismWidgetType.CALENDAR -> "Agenda Hari Ini"
            else -> ""
        }
        val defaultSub = when (type) {
            PrismWidgetType.WEATHER -> "29°C • Cerah Berawan"
            PrismWidgetType.CALENDAR -> "Belum ada catatan"
            else -> ""
        }
        widgets.add(
            PrismWidgetItem(
                id = UUID.randomUUID().toString(),
                type = type,
                pageIndex = pageIndex,
                configTitle = defaultTitle,
                configSubtitle = defaultSub,
                is24Hour = true
            )
        )
        save(context)
    }

    fun removeWidget(context: Context, id: String) {
        widgets.removeAll { it.id == id }
        save(context)
    }

    fun moveWidget(context: Context, id: String, delta: Int) {
        val idx = widgets.indexOfFirst { it.id == id }
        if (idx == -1) return
        val target = (idx + delta).coerceIn(0, widgets.lastIndex)
        if (idx != target) {
            val item = widgets.removeAt(idx)
            widgets.add(target, item)
            save(context)
        }
    }

    fun moveWidgetToPage(context: Context, id: String, newPage: Int) {
        val idx = widgets.indexOfFirst { it.id == id }
        if (idx != -1 && newPage >= 0) {
            widgets[idx] = widgets[idx].copy(pageIndex = newPage)
            save(context)
        }
    }

    fun updateWidget(context: Context, updated: PrismWidgetItem) {
        val idx = widgets.indexOfFirst { it.id == updated.id }
        if (idx != -1) {
            widgets[idx] = updated
            save(context)
        }
    }
}

fun Modifier.liquidGlassSurface(
    cornerRadius: Int,
    tint: Color = Color.White.copy(alpha = 0.18f),
    borderAlpha: Float = 0.45f
): Modifier = this
    .clip(RoundedCornerShape(cornerRadius.dp))
    .background(
        Brush.verticalGradient(
            listOf(
                tint.copy(alpha = (tint.alpha * 1.25f).coerceAtMost(0.85f)),
                tint
            )
        )
    )
    .border(
        width = 1.dp,
        brush = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = borderAlpha),
                Color.White.copy(alpha = borderAlpha * 0.25f)
            )
        ),
        shape = RoundedCornerShape(cornerRadius.dp)
    )

@Composable
fun PocoF1StatusHeader(
    themeMode: Ios26ThemeMode,
    isEditMode: Boolean,
    onToggleEditMode: () -> Unit,
    onOpenWidgetPicker: () -> Unit,
    onCycleTheme: () -> Unit,
    onOpenControlCenter: () -> Unit
) {
    var timeText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            timeText = fmt.format(Date())
            delay(5000)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = timeText,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .liquidGlassSurface(14, Color.White.copy(alpha = 0.22f), 0.5f)
                    .clickable { onOpenWidgetPicker() }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "Tambah Widget",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text("Widget", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }

            Box(
                modifier = Modifier
                    .liquidGlassSurface(
                        14,
                        if (isEditMode) Color(0xFF0EA5E9).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.22f),
                        0.5f
                    )
                    .clickable { onToggleEditMode() }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (isEditMode) "Selesai" else "Edit",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Box(
                modifier = Modifier
                    .liquidGlassSurface(14, Color.White.copy(alpha = 0.22f), 0.5f)
                    .clickable { onCycleTheme() }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = when (themeMode) {
                        Ios26ThemeMode.CLASSIC -> "Glass"
                        Ios26ThemeMode.CLEAR -> "Clear"
                        Ios26ThemeMode.TINTED -> "Tint"
                    },
                    color = Color.White,
                    fontSize = 11.sp
                )
            }

            Box(
                modifier = Modifier
                    .liquidGlassSurface(14, Color.White.copy(alpha = 0.22f), 0.5f)
                    .clickable { onOpenControlCenter() }
                    .padding(6.dp)
            ) {
                Icon(
                    Icons.Rounded.Tune,
                    contentDescription = "Control Center",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Ios26AppIcon(
    app: AppInfo,
    themeMode: Ios26ThemeMode,
    showLabel: Boolean
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var showMenu by remember { mutableStateOf(false) }

    val customBitmap = CustomIconStore.customBitmaps[app.packageName]
    val defaultBitmap = IconMemoryCache.cache[app.packageName]
    val displayBitmap = customBitmap ?: defaultBitmap

    val iconPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                CustomIconStore.saveCustomIcon(context, app.packageName, uri)
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(68.dp)
    ) {
        Box {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .liquidGlassSurface(
                        cornerRadius = 16,
                        tint = when (themeMode) {
                            Ios26ThemeMode.CLASSIC -> Color.White.copy(alpha = 0.16f)
                            Ios26ThemeMode.CLEAR -> Color.White.copy(alpha = 0.08f)
                            Ios26ThemeMode.TINTED -> Color(0xFF38BDF8).copy(alpha = 0.24f)
                        },
                        borderAlpha = 0.55f
                    )
                    .combinedClickable(
                        onClick = {
                            val launchIntent = context.packageManager.getLaunchIntentForPackage(app.packageName)
                            if (launchIntent != null) {
                                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(launchIntent)
                            }
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showMenu = true
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (displayBitmap != null) {
                    Image(
                        bitmap = displayBitmap,
                        contentDescription = app.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                    )
                } else {
                    Text(
                        text = app.name.take(1).uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                }
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Ganti Ikon dari Galeri") },
                    leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        iconPicker.launch("image/*")
                    }
                )
                if (customBitmap != null) {
                    DropdownMenuItem(
                        text = { Text("Gunakan Ikon Asli") },
                        leadingIcon = { Icon(Icons.Rounded.Restore, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            CustomIconStore.resetCustomIcon(context, app.packageName)
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Info Aplikasi") },
                    leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", app.packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Hapus Aplikasi") },
                    leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        val intent = Intent(Intent.ACTION_DELETE).apply {
                            data = Uri.fromParts("package", app.packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }
                )
            }
        }

        if (showLabel) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = app.name,
                color = Color.White,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun PrismPageWidgetsSection(
    pageIndex: Int,
    totalPages: Int,
    themeMode: Ios26ThemeMode,
    isEditMode: Boolean,
    onEditWidget: (PrismWidgetItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val pageWidgets = PrismWidgetStore.widgets.filter { it.pageIndex == pageIndex }
    if (pageWidgets.isEmpty()) return

    val glassTint = when (themeMode) {
        Ios26ThemeMode.CLASSIC -> Color.White.copy(alpha = 0.20f)
        Ios26ThemeMode.CLEAR -> Color.White.copy(alpha = 0.10f)
        Ios26ThemeMode.TINTED -> Color(0xFF0284C7).copy(alpha = 0.30f)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        pageWidgets.chunked(2).forEach { rowWidgets ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowWidgets.forEach { item ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(108.dp)
                            .liquidGlassSurface(24, glassTint, 0.55f)
                            .clickable {
                                if (isEditMode || item.type == PrismWidgetType.CALENDAR || item.type == PrismWidgetType.WEATHER) {
                                    onEditWidget(item)
                                }
                            }
                            .padding(12.dp)
                    ) {
                        when (item.type) {
                            PrismWidgetType.CLOCK -> LiveClockWidgetContent(item)
                            PrismWidgetType.BATTERY -> LiveBatteryWidgetContent()
                            PrismWidgetType.CALENDAR -> LiveCalendarWidgetContent(item)
                            PrismWidgetType.WEATHER -> LiveWeatherWidgetContent(item)
                        }

                        if (isEditMode) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { PrismWidgetStore.moveWidget(context, item.id, -1) },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowLeft, "Geser Kiri", tint = Color.White, modifier = Modifier.size(15.dp))
                                }
                                IconButton(
                                    onClick = { PrismWidgetStore.moveWidget(context, item.id, 1) },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowRight, "Geser Kanan", tint = Color.White, modifier = Modifier.size(15.dp))
                                }
                                if (totalPages > 1) {
                                    IconButton(
                                        onClick = {
                                            val nextPage = (item.pageIndex + 1) % totalPages
                                            PrismWidgetStore.moveWidgetToPage(context, item.id, nextPage)
                                        },
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(Icons.Rounded.SwapHoriz, "Pindah Halaman", tint = Color(0xFF38BDF8), modifier = Modifier.size(14.dp))
                                    }
                                }
                                IconButton(
                                    onClick = { onEditWidget(item) },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(Icons.Rounded.Edit, "Edit Widget", tint = Color(0xFFFACC15), modifier = Modifier.size(13.dp))
                                }
                                IconButton(
                                    onClick = { PrismWidgetStore.removeWidget(context, item.id) },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, "Hapus Widget", tint = Color(0xFFF87171), modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveClockWidgetContent(item: PrismWidgetItem) {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000)
        }
    }
    val pattern = if (item.is24Hour) "HH:mm" else "hh:mm a"
    val timeStr = remember(now, pattern) { SimpleDateFormat(pattern, Locale.getDefault()).format(now) }
    val dateStr = remember(now) { SimpleDateFormat("EEEE, d MMM", Locale("id", "ID")).format(now) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text("JAM", color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Text(text = timeStr, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(text = dateStr, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun LiveBatteryWidgetContent() {
    val context = LocalContext.current
    var level by remember { mutableIntStateOf(100) }
    var isCharging by remember { mutableStateOf(false) }
    var tempC by remember { mutableFloatStateOf(0f) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent == null) return
                val rawLevel = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                if (rawLevel >= 0 && scale > 0) {
                    level = (rawLevel * 100) / scale
                }
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
                val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
                tempC = tempTenths / 10f
            }
        }
        val sticky = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        sticky?.let { receiver.onReceive(context, it) }
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }

    val accentColor = when {
        isCharging -> Color(0xFF4ADE80)
        level <= 20 -> Color(0xFFF87171)
        else -> Color(0xFF38BDF8)
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text("BATERAI", color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(text = "$level%", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(6.dp))
            if (tempC > 0f) {
                Text(text = "${tempC}°C", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
            }
        }
        Text(
            text = if (isCharging) "Sedang mengisi daya" else "Daya baterai aktif",
            color = accentColor,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LiveCalendarWidgetContent(item: PrismWidgetItem) {
    val today = remember { Date() }
    val dayName = remember(today) { SimpleDateFormat("EEEE", Locale("id", "ID")).format(today).uppercase() }
    val dayNum = remember(today) { SimpleDateFormat("d", Locale.getDefault()).format(today) }
    val agenda = item.configSubtitle.ifBlank { "Ketuk untuk isi catatan" }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = dayName, color = Color(0xFFF87171), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(text = dayNum, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(
            text = agenda,
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LiveWeatherWidgetContent(item: PrismWidgetItem) {
    val city = item.configTitle.ifBlank { "Lokasi" }
    val status = item.configSubtitle.ifBlank { "29°C • Cerah" }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(text = city, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            text = status.substringBefore("•").trim(),
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = status.substringAfter("•", "Ketuk untuk ubah").trim(),
            color = Color.White.copy(alpha = 0.80f),
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AddWidgetDialog(
    currentPage: Int,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Widget (Halaman ${currentPage + 1})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrismWidgetType.entries.forEach { type ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF1E293B).copy(alpha = 0.08f))
                            .clickable {
                                PrismWidgetStore.addWidget(context, type, currentPage)
                                onDismiss()
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when (type) {
                                PrismWidgetType.CLOCK -> Icons.Rounded.Schedule
                                PrismWidgetType.BATTERY -> Icons.Rounded.BatteryChargingFull
                                PrismWidgetType.CALENDAR -> Icons.Rounded.CalendarToday
                                PrismWidgetType.WEATHER -> Icons.Rounded.WbSunny
                            },
                            contentDescription = null
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(type.label, fontWeight = FontWeight.Medium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun EditWidgetDialog(
    widget: PrismWidgetItem,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var titleInput by remember { mutableStateOf(widget.configTitle) }
    var subtitleInput by remember { mutableStateOf(widget.configSubtitle) }
    var is24H by remember { mutableStateOf(widget.is24Hour) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Widget ${widget.type.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (widget.type) {
                    PrismWidgetType.CLOCK -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Format 24 Jam")
                            Switch(checked = is24H, onCheckedChange = { is24H = it })
                        }
                    }
                    PrismWidgetType.BATTERY -> {
                        Text("Widget baterai membaca sensor sistem Android secara otomatis dan real-time.")
                    }
                    PrismWidgetType.CALENDAR -> {
                        OutlinedTextField(
                            value = subtitleInput,
                            onValueChange = { subtitleInput = it },
                            label = { Text("Catatan / Agenda Hari Ini") },
                            singleLine = true
                        )
                    }
                    PrismWidgetType.WEATHER -> {
                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it },
                            label = { Text("Nama Kota / Daerah") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = subtitleInput,
                            onValueChange = { subtitleInput = it },
                            label = { Text("Suhu & Kondisi (contoh: 29°C • Cerah)") },
                            singleLine = true
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    PrismWidgetStore.updateWidget(
                        context,
                        widget.copy(
                            configTitle = titleInput,
                            configSubtitle = subtitleInput,
                            is24Hour = is24H
                        )
                    )
                    onDismiss()
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        PrismWidgetStore.removeWidget(context, widget.id)
                        onDismiss()
                    }
                ) {
                    Text("Hapus", color = Color.Red)
                }
                TextButton(onClick = onDismiss) { Text("Batal") }
            }
        }
    )
}

@Composable
fun Ios26AppLibraryPage(
    appLibrary: List<CategoryFolderInfo>,
    themeMode: Ios26ThemeMode,
    onOpenSearch: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(20, Color.White.copy(alpha = 0.22f), 0.55f)
                .clickable { onOpenSearch() }
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text("App Library", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(appLibrary, key = { it.categoryName }) { folder ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(24, Color.White.copy(alpha = 0.16f), 0.45f)
                        .padding(14.dp)
                ) {
                    Text(
                        text = folder.categoryName,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        folder.apps.take(4).forEach { app ->
                            Ios26AppIcon(app = app, themeMode = themeMode, showLabel = true)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Ios26ControlCenterOverlay(
    themeMode: Ios26ThemeMode,
    onCycleTheme: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable { onClose() }
            .padding(20.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .liquidGlassSurface(30, Color(0xFF0F172A).copy(alpha = 0.72f), 0.55f)
                .clickable(enabled = false) {}
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Control Center", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ControlTile(
                    title = "Wi-Fi",
                    icon = Icons.Rounded.Wifi,
                    modifier = Modifier.weight(1f)
                ) {
                    context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                ControlTile(
                    title = "Bluetooth",
                    icon = Icons.Rounded.Bluetooth,
                    modifier = Modifier.weight(1f)
                ) {
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ControlTile(
                    title = "Tema: ${themeMode.name}",
                    icon = Icons.Rounded.Palette,
                    modifier = Modifier.weight(1f),
                    onClick = onCycleTheme
                )
                ControlTile(
                    title = "Default Home",
                    icon = Icons.Rounded.Home,
                    modifier = Modifier.weight(1f)
                ) {
                    context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
    }
}

@Composable
private fun ControlTile(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .liquidGlassSurface(20, Color.White.copy(alpha = 0.18f), 0.45f)
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color(0xFF0EA5E9).copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun Ios26SpotlightOverlay(
    query: String,
    onQueryChange: (String) -> Unit,
    allApps: List<AppInfo>,
    onClose: () -> Unit
) {
    val filtered = remember(query, allApps) {
        if (query.isBlank()) allApps.take(12)
        else allApps.filter { it.name.contains(query, ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable { onClose() }
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .liquidGlassSurface(28, Color(0xFF0F172A).copy(alpha = 0.78f), 0.55f)
                .clickable(enabled = false) {}
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Cari aplikasi...", color = Color.White.copy(alpha = 0.6f)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF38BDF8),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                )
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.heightIn(max = 360.dp)
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Ios26AppIcon(app = app, themeMode = Ios26ThemeMode.CLASSIC, showLabel = false)
                        Spacer(Modifier.width(12.dp))
                        Text(app.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}
