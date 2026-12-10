package com.example.iosrustlauncher

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object RustBridge {
    init { System.loadLibrary("iosrustlauncher") }
    external fun buildIos26Layout(appsJson: String): String
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { Ios26PocoF1Launcher() }
    }
    override fun onBackPressed() {}
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Ios26PocoF1Launcher() {
    val context = LocalContext.current
    val pm = context.packageManager

    var showControlCenter by remember { mutableStateOf(false) }
    var showSpotlight by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var themeMode by remember { mutableStateOf(Ios26ThemeMode.CLEAR) }
    var isClockBold by remember { mutableStateOf(true) }

    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    val smoothTiltX by animateFloatAsState(targetValue = tiltX, label = "tiltX")
    val smoothTiltY by animateFloatAsState(targetValue = tiltY, label = "tiltY")

    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event != null) {
                    tiltX = (event.values[0] * -1.8f).coerceIn(-12f, 12f)
                    tiltY = ((event.values[1] - 6f) * 1.5f).coerceIn(-10f, 10f)
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
        onDispose { sensorManager.unregisterListener(listener) }
    }

    var allApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var pages by remember { mutableStateOf<List<List<AppInfo>>>(emptyList()) }
    var dockApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }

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
                    jsonArray.put(JSONObject().apply {
                        put("name", label)
                        put("package_name", pkg)
                        put("is_dock", index < 4)
                    })
                }
            }

            rawList.forEach { app ->
                if (!IconMemoryCache.cache.containsKey(app.packageName)) {
                    try {
                        IconMemoryCache.cache[app.packageName] = pm.getApplicationIcon(app.packageName)
                            .toBitmap(120, 120, Bitmap.Config.ARGB_8888).asImageBitmap()
                    } catch (_: Exception) {}
                }
            }

            val resultJson = JSONObject(RustBridge.buildIos26Layout(jsonArray.toString()))
            val pagesArr = resultJson.optJSONArray("pages") ?: JSONArray()
            val dockArr = resultJson.optJSONArray("dock_apps") ?: JSONArray()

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
            pages = parsedPages
            dockApps = parsedDock
        }
    }

    val pagerState = rememberPagerState(pageCount = { maxOf(pages.size, 1) })

    Box(
        modifier = Modifier.fillMaxSize().pointerInput(Unit) {
            detectVerticalDragGestures { _, dragAmount ->
                if (dragAmount > 28f) showControlCenter = true
                else if (dragAmount < -28f) { showControlCenter = false; showSpotlight = false }
            }
        }
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            PocoF1NotchHeader(
                themeMode = themeMode,
                onCycleTheme = {
                    themeMode = when (themeMode) {
                        Ios26ThemeMode.CLEAR -> Ios26ThemeMode.TINTED
                        Ios26ThemeMode.TINTED -> Ios26ThemeMode.CLASSIC
                        Ios26ThemeMode.CLASSIC -> Ios26ThemeMode.CLEAR
                    }
                },
                onControlCenterClick = { showControlCenter = true }
            )

            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier.weight(1f).padding(top = 6.dp).graphicsLayer {
                    translationX = smoothTiltX
                    translationY = smoothTiltY
                }
            ) { pageIndex ->
                Column(modifier = Modifier.fillMaxSize()) {
                    if (pageIndex == 0) {
                        Ios26ClockWidget(
                            isBold = isClockBold,
                            onToggleFont = { isClockBold = !isClockBold },
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                    }

                    if (pages.isNotEmpty() && pageIndex < pages.size) {
                        val itemsToShow = if (pageIndex == 0) pages[0].take(16) else pages[pageIndex]
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            userScrollEnabled = false
                        ) {
                            items(itemsToShow.size, key = { itemsToShow[it].packageName }) { idx ->
                                Ios26AppIcon(app = itemsToShow[idx], themeMode = themeMode, showLabel = true)
                            }
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                repeat(maxOf(pages.size, 1)) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(modifier = Modifier.size(if (active) 7.dp else 5.dp).clip(CircleShape).background(Color.White.copy(alpha = if (active) 0.95f else 0.35f)))
                }
            }

            Box(
                modifier = Modifier.padding(bottom = 12.dp).liquidGlassSurface(cornerRadius = 20, tintColor = Color.White.copy(alpha = 0.20f))
 .clickable { showSpotlight = true }.padding(horizontal = 18.dp, vertical = 7.dp),
contentAlignment = Alignment.Center
) {
Row(verticalAlignment = Alignment.CenterVertically) {
Icon(Icons.Rounded.Search, contentDescription = "Search", tint = Color.White, modifier = Modifier.size(14.dp))
Spacer(modifier = Modifier.width(6.dp))
Text(text = "Search", color = Color.White, fontSize = 12.sp)
}
}
Box(
modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(90.dp).liquidGlassSurface(
cornerRadius = 30,
tintColor = if (themeMode == Ios26ThemeMode.TINTED) Color(0xFF0284C7).copy(alpha = 0.28f) else Color.White.copy(alpha = 0.16f)
),
contentAlignment = Alignment.Center
) {
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
dockApps.forEach { app -> Ios26AppIcon(app = app, themeMode = themeMode, showLabel = false) }
}
}
}
AnimatedVisibility(
visible = showControlCenter,
enter = fadeIn() + slideInVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow), initialOffsetY = { -it / 2 }),
exit = fadeOut() + slideOutVertically(targetOffsetY = { -it / 2 })
) {
Ios26ControlCenterOverlay(
themeMode = themeMode,
onCycleTheme = {
themeMode = when (themeMode) {
Ios26ThemeMode.CLEAR -> Ios26ThemeMode.TINTED
Ios26ThemeMode.TINTED -> Ios26ThemeMode.CLASSIC
Ios26ThemeMode.CLASSIC -> Ios26ThemeMode.CLEAR
}
},
onDismiss = { showControlCenter = false }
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
apps = allApps,
onDismiss = { showSpotlight = false; searchQuery = "" }
)
}
}
}
