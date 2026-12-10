package com.example.iosrustlauncher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import org.json.JSONArray
import org.json.JSONObject

object RustBridge {
    init {
        System.loadLibrary("iosrustlauncher")
    }
    external fun buildIos26Layout(appsJson: String): String
}

data class AppInfo(val name: String, val packageName: String)

fun Modifier.liquidGlassSurface(
    cornerRadius: Int = 28,
    tintColor: Color = Color.White.copy(alpha = 0.16f)
): Modifier = this
    .clip(RoundedCornerShape(cornerRadius.dp))
    .background(
        brush = Brush.verticalGradient(
            colors = listOf(
                tintColor.copy(alpha = tintColor.alpha + 0.12f),
                tintColor
            )
        )
    )
    .border(
        BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.55f),
                    Color.White.copy(alpha = 0.10f),
                    Color.White.copy(alpha = 0.30f)
                )
            )
        ),
        shape = RoundedCornerShape(cornerRadius.dp)
    )

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Ios26LauncherScreen()
        }
    }
    override fun onBackPressed() {}
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Ios26LauncherScreen() {
    val context = LocalContext.current
    val pm = context.packageManager

    val layoutData = remember {
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
        val jsonArray = JSONArray()

        resolveInfos.forEachIndexed { index, info ->
            val pkg = info.activityInfo.packageName
            if (pkg != context.packageName) {
                val obj = JSONObject().apply {
                    put("name", info.loadLabel(pm).toString())
                    put("package_name", pkg)
                    put("is_dock", index < 4)
                }
                jsonArray.put(obj)
            }
        }

        val resultJson = JSONObject(RustBridge.buildIos26Layout(jsonArray.toString()))
        val pagesArr = resultJson.optJSONArray("pages") ?: JSONArray()
        val dockArr = resultJson.optJSONArray("dock_apps") ?: JSONArray()

        val pages = mutableListOf<List<AppInfo>>()
        for (i in 0 until pagesArr.length()) {
            val p = pagesArr.getJSONArray(i)
            val list = mutableListOf<AppInfo>()
            for (j in 0 until p.length()) {
                val item = p.getJSONObject(j)
                list.add(AppInfo(item.getString("name"), item.getString("package_name")))
            }
            pages.add(list)
        }

        val dock = mutableListOf<AppInfo>()
        for (i in 0 until dockArr.length()) {
            val item = dockArr.getJSONObject(i)
            dock.add(AppInfo(item.getString("name"), item.getString("package_name")))
        }
        Pair(pages, dock)
    }

    val pages = layoutData.first
    val dockApps = layoutData.second
    val pagerState = rememberPagerState(pageCount = { maxOf(pages.size, 1) })

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 42.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f)
        ) { pageIndex ->
            if (pages.isNotEmpty()) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(pages[pageIndex].size) { idx ->
                        Ios26AppIcon(app = pages[pageIndex][idx], isClearGlass = true, showLabel = true)
                    }
                }
            }
        }

        // Kapsul Search Liquid Glass di atas Dock
        Box(
            modifier = Modifier
                .padding(bottom = 12.dp)
                .liquidGlassSurface(cornerRadius = 20, tintColor = Color.White.copy(alpha = 0.18f))
                .padding(horizontal = 16.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "🔍 Search", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp)
        }

        // Dock Liquid Glass Bawah
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(92.dp)
                .liquidGlassSurface(cornerRadius = 30),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                dockApps.forEach { app ->
                    Ios26AppIcon(app = app, isClearGlass = true, showLabel = false)
                }
            }
        }
    }
}

@Composable
fun Ios26AppIcon(app: AppInfo, isClearGlass: Boolean, showLabel: Boolean) {
    val context = LocalContext.current
    val pm = context.packageManager
    val iconBitmap = remember(app.packageName) {
        try {
            pm.getApplicationIcon(app.packageName).toBitmap(128, 128).asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }

    val glassColorFilter = remember(isClearGlass) {
        if (isClearGlass) {
            val matrix = ColorMatrix().apply { setToSaturation(0.15f) }
            ColorFilter.colorMatrix(matrix)
        } else null
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable {
            pm.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
        }
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .liquidGlassSurface(cornerRadius = 15),
            contentAlignment = Alignment.Center
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = app.name,
                    alpha = 0.85f,
                    colorFilter = glassColorFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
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
}
