package com.prism.launcher

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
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
    init { System.loadLibrary("prismlauncher") }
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
    var themeMode by remember { mutableStateOf(Ios26ThemeMode.CLASSIC) }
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
            resolveInfos.forEach { info ->
                val pkg = info.activityInfo.packageName
                if (pkg != context.packageName) {
                    val label = info.loadLabel(pm).toString()
                    rawList.add(AppInfo(label, pkg))
                }
            }
            // A predictable default dock: first four apps alphabetically.
            rawList.sortBy { it.name.lowercase() }
            rawList.forEachIndexed { index, app ->
                jsonArray.put(JSONObject().apply {
                    put("name", app.name)
                    put("package_name", app.packageName)
                    put("is_dock", index < 4)
                })
            }
            rawList.forEach { app ->
                if (!IconMemoryCache.cache.containsKey(app.packageName)) {
                    try { val drw = pm.getApplicationIcon(app.packageName)
                        val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                        val cvs = Canvas(bmp)
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && drw is AdaptiveIconDrawable) {
                            drw.background?.setBounds(-12, -12, 108, 108)
                            drw.background?.draw(cvs)
                            drw.foreground?.setBounds(-9, -9, 105, 105)
                            drw.foreground?.draw(cvs)
                        } else {
                            drw.setBounds(5, 5, 91, 91)
                            drw.draw(cvs)
                        }
                        IconMemoryCache.cache[app.packageName] = bmp.asImageBitmap() } catch (e: Exception) {}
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
                for (j in 0 until p.length()) { val item = p.getJSONObject(j); list.add(AppInfo(item.getString("name"), item.getString("package_name"))) }
                parsedPages.add(list)
            }
            val parsedDock = mutableListOf<AppInfo>()
            for (i in 0 until dockArr.length()) { val item = dockArr.getJSONObject(i); parsedDock.add(AppInfo(item.getString("name"), item.getString("package_name"))) }
            val parsedLib = mutableListOf<CategoryFolderInfo>()
            for (i in 0 until libArr.length()) {
                val fObj = libArr.getJSONObject(i)
                val fApps = fObj.getJSONArray("apps")
                val list = mutableListOf<AppInfo>()
                for (j in 0 until fApps.length()) { val item = fApps.getJSONObject(j); list.add(AppInfo(item.getString("name"), item.getString("package_name"))) }
                parsedLib.add(CategoryFolderInfo(fObj.getString("category_name"), list))
            }
            allApps = rawList.sortedBy { it.name.lowercase() }; pages = parsedPages; dockApps = parsedDock; appLibrary = parsedLib
        }
    }

    val pagerState = rememberPagerState(pageCount = { maxOf(pages.size + 1, 2) })
    Box(modifier = Modifier.fillMaxSize().pointerInput(Unit) {
        detectVerticalDragGestures { _, drag -> if (drag > 28f) showControlCenter = true else if (drag < -28f) { showControlCenter = false; showSpotlight = false } }
    }) {
        Column(modifier = Modifier.fillMaxSize().padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
            PocoF1StatusHeader(themeMode, { themeMode = when (themeMode) { Ios26ThemeMode.CLASSIC -> Ios26ThemeMode.CLEAR; Ios26ThemeMode.CLEAR -> Ios26ThemeMode.TINTED; Ios26ThemeMode.TINTED -> Ios26ThemeMode.CLASSIC } }, { showControlCenter = true })
            HorizontalPager(state = pagerState, beyondViewportPageCount = 1, modifier = Modifier.weight(1f)) { pageIndex ->
                Column(modifier = Modifier.fillMaxSize()) {
                    if (pageIndex == 0) Ios26DualWidgetsRow(Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                    if (pageIndex == pages.size) { Ios26AppLibraryPage(appLibrary, themeMode) { showSpotlight = true } } else if (pages.isNotEmpty() && pageIndex < pages.size) {
                        val itemsToShow = pages[pageIndex]
                        LazyVerticalGrid(columns = GridCells.Fixed(4), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), userScrollEnabled = false) {
                            items(itemsToShow.size, key = { itemsToShow[it].packageName }) { idx -> Ios26AppIcon(itemsToShow[idx], themeMode, true) }
                        }
                    }
                }
            }
            Box(modifier = Modifier.padding(bottom = 10.dp).liquidGlassSurface(18, Color.White.copy(alpha = 0.22f), 0.55f).clickable { showSpotlight = true }.padding(horizontal = 16.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp)); Spacer(Modifier.width(5.dp)); Text("Search", color = Color.White, fontSize = 11.sp) }
            }
            Box(modifier = Modifier.padding(horizontal = 14.dp).fillMaxWidth().height(92.dp).liquidGlassSurface(32, if (themeMode == Ios26ThemeMode.TINTED) Color(0xFF0284C7).copy(alpha = 0.30f) else Color.White.copy(alpha = 0.18f), 0.70f), contentAlignment = Alignment.Center) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { dockApps.forEach { app -> Ios26AppIcon(app, themeMode, false) } }
            }
        }
        AnimatedVisibility(visible = showControlCenter, enter = fadeIn() + slideInVertically(spring(stiffness = Spring.StiffnessMediumLow), initialOffsetY = { -it / 2 }), exit = fadeOut() + slideOutVertically(targetOffsetY = { -it / 2 })) {
            Ios26ControlCenterOverlay(themeMode, { themeMode = when (themeMode) { Ios26ThemeMode.CLASSIC -> Ios26ThemeMode.CLEAR; Ios26ThemeMode.CLEAR -> Ios26ThemeMode.TINTED; Ios26ThemeMode.TINTED -> Ios26ThemeMode.CLASSIC } }, { showControlCenter = false })
        }
        AnimatedVisibility(visible = showSpotlight, enter = fadeIn() + scaleIn(initialScale = 0.95f), exit = fadeOut() + scaleOut(targetScale = 0.95f)) {
            Ios26SpotlightOverlay(searchQuery, { searchQuery = it }, allApps, { showSpotlight = false; searchQuery = "" })
        }
    }
}
