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
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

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
        PrismWidgetStore.load(context)
    }

    var showControlCenter by remember { mutableStateOf(false) }
    var showSpotlight by remember { mutableStateOf(false) }
    var showAddWidgetDialog by remember { mutableStateOf(false) }
    var editingWidget by remember { mutableStateOf<PrismWidgetItem?>(null) }
    var isWidgetEditMode by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var themeMode by remember { mutableStateOf(Ios26ThemeMode.CLASSIC) }
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    val smoothTiltX by animateFloatAsState(targetValue = tiltX, label = "tiltX")
    val smoothTiltY by animateFloatAsState(targetValue = tiltY, label = "tiltY")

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
    var appLibrary by remember { mutableStateOf<List<CategoryFolderInfo>>(emptyList()) }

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
            val resultJson = JSONObject(RustBridge.buildIos26Layout(jsonArray.toString()))
            val pagesArr = resultJson.optJSONArray("pages") ?: JSONArray()
            val dockArr = resultJson.optJSONArray("dock_apps") ?: JSONArray()
            val libArr = resultJson.optJSONArray("app_library") ?: JSONArray()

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
            val parsedLib = mutableListOf<CategoryFolderInfo>()
            for (i in 0 until libArr.length()) {
                val fObj = libArr.getJSONObject(i)
                val fApps = fObj.getJSONArray("apps")
                val list = mutableListOf<AppInfo>()
                for (j in 0 until fApps.length()) {
                    val item = fApps.getJSONObject(j)
                    list.add(AppInfo(item.getString("name"), item.getString("package_name")))
                }
                parsedLib.add(CategoryFolderInfo(fObj.getString("category_name"), list))
            }
            allApps = rawList.sortedBy { it.name.lowercase() }
            pages = parsedPages
            dockApps = parsedDock
            appLibrary = parsedLib
        }
    }

    val pagerState = rememberPagerState(pageCount = { maxOf(pages.size + 1, 2) })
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
            PocoF1StatusHeader(
                themeMode = themeMode,
                isEditMode = isWidgetEditMode,
                onToggleEditMode = { isWidgetEditMode = !isWidgetEditMode },
                onOpenWidgetPicker = { showAddWidgetDialog = true },
                onCycleTheme = {
                    themeMode = when (themeMode) {
                        Ios26ThemeMode.CLASSIC -> Ios26ThemeMode.CLEAR
                        Ios26ThemeMode.CLEAR -> Ios26ThemeMode.TINTED
                        Ios26ThemeMode.TINTED -> Ios26ThemeMode.CLASSIC
                    }
                },
                onOpenControlCenter = { showControlCenter = true }
            )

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
                    if (pageIndex < totalHomePages) {
                        PrismPageWidgetsSection(
                            pageIndex = pageIndex,
                            totalPages = totalHomePages,
                            themeMode = themeMode,
                            isEditMode = isWidgetEditMode,
                            onEditWidget = { editingWidget = it },
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                        )
                    }

                    if (pageIndex == pages.size) {
                        Ios26AppLibraryPage(appLibrary, themeMode) { showSpotlight = true }
                    } else if (pages.isNotEmpty() && pageIndex < pages.size) {
                        val pageWidgetsCount = PrismWidgetStore.widgets.count { it.pageIndex == pageIndex }
                        val maxIconsForPage = when {
                            pageWidgetsCount >= 3 -> 8
                            pageWidgetsCount >= 1 -> 12
                            else -> 16
                        }
                        val itemsToShow = pages[pageIndex].take(maxIconsForPage)
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            userScrollEnabled = false
                        ) {
                            items(itemsToShow.size, key = { itemsToShow[it].packageName }) { idx ->
                                Ios26AppIcon(itemsToShow[idx], themeMode, true)
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .padding(bottom = 10.dp)
                    .liquidGlassSurface(18, Color.White.copy(alpha = 0.22f), 0.55f)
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
                    .height(92.dp)
                    .liquidGlassSurface(
                        32,
                        if (themeMode == Ios26ThemeMode.TINTED) Color(0xFF0284C7).copy(alpha = 0.30f) else Color.White.copy(alpha = 0.18f),
                        0.70f
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    dockApps.forEach { app ->
                        Ios26AppIcon(app, themeMode, false)
                    }
                }
            }
        }

        if (showAddWidgetDialog) {
            val targetPage = pagerState.currentPage.coerceIn(0, totalHomePages - 1)
            AddWidgetDialog(
                currentPage = targetPage,
                onDismiss = { showAddWidgetDialog = false }
            )
        }

        editingWidget?.let { targetWidget ->
            EditWidgetDialog(
                widget = targetWidget,
                onDismiss = { editingWidget = null }
            )
        }

        AnimatedVisibility(
            visible = showControlCenter,
            enter = fadeIn() + slideInVertically(spring(stiffness = Spring.StiffnessMediumLow), initialOffsetY = { -it / 2 }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { -it / 2 })
        ) {
            Ios26ControlCenterOverlay(
                themeMode = themeMode,
                onCycleTheme = {
                    themeMode = when (themeMode) {
                        Ios26ThemeMode.CLASSIC -> Ios26ThemeMode.CLEAR
                        Ios26ThemeMode.CLEAR -> Ios26ThemeMode.TINTED
                        Ios26ThemeMode.TINTED -> Ios26ThemeMode.CLASSIC
                    }
                },
                onClose = { showControlCenter = false }
            )
        }

        AnimatedVisibility(
            visible = showSpotlight,
            enter = fadeIn() + scaleIn(initialScale = 0.95f),
            exit = fadeOut() + scaleOut(targetScale = 0.95f)
        ) {
            Ios26SpotlightOverlay(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                allApps = allApps,
                onClose = {
                    showSpotlight = false
                    searchQuery = ""
                }
            )
        }
    }
}
