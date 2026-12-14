package com.example.iosrustlauncher

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import android.graphics.BitmapFactory

@Keep
object RustBridge {
    init { System.loadLibrary("prismlauncher") }
    external fun buildIos26Layout(appsJson: String): String
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { Ios26PocoF1Launcher() }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {}
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Ios26PocoF1Launcher() {
    val context = LocalContext.current
    val pm = context.packageManager

    LaunchedEffect(Unit) {
        CustomIconStore.init(context)
        // PrismWidgetStore.load(context) // Uncomment kalau udah ada
    }

    var showControlCenter by remember { mutableStateOf(false) }
    var showSpotlight by remember { mutableStateOf(false) }
    var showAddWidgetDialog by remember { mutableStateOf(false) }
    // var editingWidget by remember { mutableStateOf<PrismWidgetItem?>(null) }
    var isWidgetEditMode by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    // var themeMode by remember { mutableStateOf(Ios26ThemeMode.CLASSIC) } // Uncomment kalau udah ada enum-nya
    var themeMode by remember { mutableStateOf("CLASSIC") } // Fallback sementara
    
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    val smoothTiltX by animateFloatAsState(targetValue = tiltX, label = "tiltX")
    val smoothTiltY by animateFloatAsState(targetValue = tiltY, label = "tiltY")

    // Launcher buat pilih gambar dari galeri
    var targetIconPackage by remember { mutableStateOf<String?>(null) }
    val iconPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null && targetIconPackage != null) {
            CustomIconStore.saveIcon(context, targetIconPackage!!, uri)
        }
        targetIconPackage = null
    }

    LaunchedEffect(targetIconPackage) {
        if (targetIconPackage != null) {
            iconPickerLauncher.launch("image/*")
        }
    }

    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent?) {
                if (e != null) {
                    tiltX = (e.values[0] * -1.4f).coerceIn(-10f, 10f)
                    tiltY = ((e.values[1] - 6f) * 1.2f).coerceIn(-8f, 8f)
                }
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        sm.registerListener(listener, sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }

    var allApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var pages by remember { mutableStateOf<List<List<AppInfo>>>(emptyList()) }
    var dockApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    // var appLibrary by remember { mutableStateOf<List<CategoryFolderInfo>>(emptyList()) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
            val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
            val jsonArray = JSONArray()
            val rawList = mutableListOf<AppInfo>()
            resolveInfos.forEachIndexed { index, info ->
                val pkg = info.activityInfo.packageName
                if (pkg != context.packageName) {
                    val label = info.loadLabel(pm).toString()
                    rawList.add(AppInfo(label, pkg))
                    jsonArray.put(
                        JSONObject().apply {
                            put("name", label)
                            put("package_name", pkg)
                            put("is_dock", index < 4)
                        }
                    )
                }
            }
            rawList.forEach { app ->
                if (!IconMemoryCache.cache.containsKey(app.packageName)) {
                    try {
                        val drw = pm.getApplicationIcon(app.packageName)
                        val bmp = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888)
                        val cvs = Canvas(bmp)
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && drw is AdaptiveIconDrawable) {
                            drw.background?.setBounds(-18, -18, 162, 162)
                            drw.background?.draw(cvs)
                            drw.foreground?.setBounds(-14, -14, 158, 158)
                            drw.foreground?.draw(cvs)
                        } else {
                            drw.setBounds(8, 8, 136, 136)
                            drw.draw(cvs)
                        }
                        IconMemoryCache.cache[app.packageName] = bmp.asImageBitmap()
                    } catch (_: Exception) {
                    }
                }
            }
            
            // Fallback kalau Rust belum siap, pakai data mentah
            val resultJson = try {
                JSONObject(RustBridge.buildIos26Layout(jsonArray.toString()))
            } catch (e: Exception) {
                JSONObject().apply {
                    put("pages", JSONArray().apply { put(jsonArray) })
                    put("dock_apps", JSONArray().apply { 
                        for(i in 0 until 4) { if(i < jsonArray.length()) put(jsonArray.getJSONObject(i)) } 
                    })
                    put("app_library", JSONArray())
                }
            }

            val pagesArr = resultJson.optJSONArray("pages") ?: JSONArray()
            val dockArr = resultJson.optJSONArray("dock_apps") ?: JSONArray()
            // val libArr = resultJson.optJSONArray("app_library") ?: JSONArray()

            val parsedPages = mutableListOf<List<AppInfo>>()
            for (i in 0 until pagesArr.length()) {
                val p = pagesArr.getJSONArray(i)
                val list = mutableListOf<AppInfo>()
                for (j in 0 until p.length()) {
                    val item = p.getJSONObject(j)
                    list.add(AppInfo(item.getString("name"), item.getString("package_name")))
                }
                parsedPages.add(list)
            }
            val parsedDock = mutableListOf<AppInfo>()
            for (i in 0 until dockArr.length()) {
                val item = dockArr.getJSONObject(i)
                parsedDock.add(AppInfo(item.getString("name"), item.getString("package_name")))
            }
            
            allApps = rawList.sortedBy { it.name.lowercase() }
            pages = if (parsedPages.isEmpty()) listOf(allApps) else parsedPages
            dockApps = parsedDock
        }
    }

    val pagerState = rememberPagerState(pageCount = { maxOf(pages.size, 1) })
    val totalHomePages = maxOf(pages.size, 1)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, drag ->
                    if (drag > 36f) {
                        showControlCenter = true
                    } else if (drag < -36f) {
                        showControlCenter = false
                        showSpotlight = false
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // PocoF1StatusHeader(...) // Uncomment kalau udah ada
            
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        translationX = smoothTiltX
                        translationY = smoothTiltY
                    }
            ) { pageIndex ->
                Column(modifier = Modifier.fillMaxSize()) {
                    if (pages.isNotEmpty() && pageIndex < pages.size) {
                        val itemsToShow = pages[pageIndex]
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            userScrollEnabled = false
                        ) {
                            items(itemsToShow.size, key = { itemsToShow[it].packageName }) { idx ->
                                Ios26AppIcon(
                                    app = itemsToShow[idx],
                                    themeMode = themeMode,
                                    showLabel = true,
                                    onIconChangeRequested = { pkg -> targetIconPackage = pkg }
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .padding(bottom = 10.dp)
                    .clickable { showSpotlight = true }
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Search", color = Color.White, fontSize = 11.sp)
                }
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 14.dp)
                    .fillMaxWidth()
                    .height(92.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    dockApps.forEach { app ->
                        Ios26AppIcon(
                            app = app,
                            themeMode = themeMode,
                            showLabel = false,
                            onIconChangeRequested = { pkg -> targetIconPackage = pkg }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showControlCenter,
            enter = fadeIn() + slideInVertically(spring(stiffness = Spring.StiffnessMediumLow), initialOffsetY = { -it / 2 }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { -it / 2 })
        ) {
            Box(modifier = Modifier.fillMaxSize().clickable { showControlCenter = false }) {
                Text("Control Center", color = Color.White, modifier = Modifier.align(Alignment.TopCenter))
            }
        }

        AnimatedVisibility(
            visible = showSpotlight,
            enter = fadeIn() + scaleIn(initialScale = 0.95f),
            exit = fadeOut() + scaleOut(targetScale = 0.95f)
        ) {
            Box(modifier = Modifier.fillMaxSize().clickable { showSpotlight = false }) {
                Text("Spotlight", color = Color.White, modifier = Modifier.align(Alignment.Center))
            }
        }
    }
}

// ==========================================
// CUSTOM ICON STORE & APP ICON COMPONENT
// ==========================================

object CustomIconStore {
    private const val PREFS_NAME = "prism_custom_icons"
    private lateinit var prefs: android.content.SharedPreferences

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun saveIcon(context: Context, packageName: String, uri: Uri) {
        val fileName = "icon_$packageName.png"
        val file = File(context.filesDir, fileName)
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            prefs.edit().putString(packageName, file.absolutePath).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getIcon(packageName: String): String? {
        return prefs.getString(packageName, null)
    }

    fun clearIcon(packageName: String) {
        prefs.edit().remove(packageName).apply()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Ios26AppIcon(
    app: AppInfo,
    themeMode: String,
    showLabel: Boolean,
    onIconChangeRequested: (String) -> Unit
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    
    val customIconPath = CustomIconStore.getIcon(app.packageName)
    
    val iconBitmap = remember(customIconPath, app.packageName) {
        if (customIconPath != null) {
            val file = File(customIconPath)
            if (file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
            } else null
        } else {
            IconMemoryCache.cache[app.packageName]
        }
    }

    Box(
        modifier = Modifier
            .width(64.dp)
            .combinedClickable(
                onClick = {
                    val pm = context.packageManager
                    val intent = pm.getLaunchIntentForPackage(app.packageName)
                    if (intent != null) context.startActivity(intent)
                },
                onLongClick = { showMenu = true }
            )
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(56.dp),
                contentAlignment = Alignment.Center
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = app.name,
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }
            if (showLabel) {
                Text(text = app.name, fontSize = 11.sp, color = Color.White, maxLines = 1)
            }
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text("Ganti Ikon dari Galeri") },
                onClick = {
                    showMenu = false
                    onIconChangeRequested(app.packageName)
                }
            )
            if (customIconPath != null) {
                DropdownMenuItem(
                    text = { Text("Gunakan Ikon Asli") },
                    onClick = {
                        CustomIconStore.clearIcon(app.packageName)
                        showMenu = false
                    }
                )
            }
        }
    }
}

// Dummy classes biar nggak error kalau lu belum punya
data class AppInfo(val name: String, val packageName: String)
object IconMemoryCache {
    val cache = mutableMapOf<String, androidx.compose.ui.graphics.ImageBitmap>()
}
