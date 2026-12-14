package com.orbit.app.widget

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.orbit.app.core.data.OverlayPreferencesRepository
import com.orbit.app.core.designsystem.OrbitColors
import com.orbit.app.core.designsystem.OrbitTheme
import com.orbit.app.core.model.OrbitQuickAction
import com.orbit.app.core.overlay.AppShortcutIconCache
import com.orbit.app.core.overlay.OverlayWindowController
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

@EntryPoint
@InstallIn(SingletonComponent::class)
interface StackViewerEntryPoint {
    fun preferencesRepository(): OverlayPreferencesRepository
    fun overlayWindowController(): OverlayWindowController
}

class StackViewerActivity : ComponentActivity() {

    private var stackWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private val refreshTick = mutableIntStateOf(0)

    override fun onDestroy() {
        super.onDestroy()
        runCatching { OrbitAppWidgetHost.host(this).stopListening() }
    }

    override fun onResume() {
        super.onResume()
        refreshTick.intValue += 1
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { OrbitAppWidgetHost.host(this).startListening() }

        stackWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (stackWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val initialHosted = OrbitAppWidgetHost.getHostedWidgetIds(this, stackWidgetId)
        if (initialHosted.isEmpty()) {
            startActivity(
                Intent(this, StackConfigActivity::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, stackWidgetId)
                }
            )
            finish()
            return
        }

        val ep = EntryPointAccessors.fromApplication(applicationContext, StackViewerEntryPoint::class.java)
        val shortcuts = runCatching {
            runBlocking { ep.preferencesRepository().petShortcuts.first() }
        }.getOrDefault(emptyList())

        setContent {
            OrbitTheme(darkTheme = true) {
                val tick = refreshTick.intValue
                val hostedIds by remember(tick) {
                    mutableStateOf(OrbitAppWidgetHost.getHostedWidgetIds(this, stackWidgetId))
                }

                if (hostedIds.isEmpty() && shortcuts.isEmpty()) {
                    LaunchedEffect(Unit) { finish() }
                } else {
                    val hasShortcutsPage = shortcuts.isNotEmpty()
                    val totalPages = (if (hasShortcutsPage) 1 else 0) + hostedIds.size
                    val manager = remember { AppWidgetManager.getInstance(this@StackViewerActivity) }
                    val pagerState = rememberPagerState(pageCount = { totalPages })

                    val isShortcutsCurrent = hasShortcutsPage && pagerState.currentPage == 0
                    val cardWidthDp: Int
                    val cardHeightDp: Int
                    if (isShortcutsCurrent) {
                        cardWidthDp = 210
                        cardHeightDp = 210
                    } else {
                        val widgetIdx = pagerState.currentPage - (if (hasShortcutsPage) 1 else 0)
                        val currentId = hostedIds.getOrNull(widgetIdx)
                        val currentInfo = currentId?.let { manager.getAppWidgetInfo(it) }
                        val cellW = (currentInfo?.targetCellWidth ?: 2).coerceIn(1, 4)
                        val cellH = (currentInfo?.targetCellHeight ?: 2).coerceIn(1, 4)
                        cardWidthDp = (cellW * 85).coerceIn(180, 340)
                        cardHeightDp = (cellH * 85).coerceIn(180, 340)
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.6f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { finish() },
                        contentAlignment = Alignment.Center
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .width(cardWidthDp.dp)
                                .height(cardHeightDp.dp)
                                .clip(RoundedCornerShape(24.dp)),
                            pageSpacing = 0.dp
                        ) { page ->
                            if (hasShortcutsPage && page == 0) {
                                StackShortcutsCard(
                                    shortcuts = shortcuts,
                                    onSelect = { key ->
                                        ep.overlayWindowController().launchShortcutPackage(key)
                                        finish()
                                    }
                                )
                            } else {
                                val widgetIdx = page - (if (hasShortcutsPage) 1 else 0)
                                val hostedId = hostedIds[widgetIdx]
                                val info = manager.getAppWidgetInfo(hostedId)
                                if (info != null) {
                                    val wDp = ((info.targetCellWidth.coerceIn(1, 4)) * 85).coerceIn(180, 340)
                                    val hDp = ((info.targetCellHeight.coerceIn(1, 4)) * 85).coerceIn(180, 340)
                                    AndroidView(
                                        factory = { ctx ->
                                            val hostView: AppWidgetHostView =
                                                OrbitAppWidgetHost.host(ctx).createView(ctx, hostedId, info)
                                            hostView.setAppWidget(hostedId, info)
                                            hostView.setPadding(0, 0, 0, 0)
                                            hostView.updateAppWidgetSize(Bundle(), wDp, hDp, wDp, hDp)
                                            hostView.layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                            hostView
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun StackShortcutsCard(
    shortcuts: List<String>,
    onSelect: (String) -> Unit
) {
    val rows = shortcuts.take(4).chunked(2)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .border(1.dp, Color(0x1EFFFFFF), RoundedCornerShape(24.dp))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            rows.forEach { rowItems ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowItems.forEach { key ->
                        val quickAction = OrbitQuickAction.fromShortcutKey(key)
                        val context = androidx.compose.ui.platform.LocalContext.current
                        val appIcon = remember(key) {
                            if (quickAction == null) AppShortcutIconCache.getCachedIcon(context, key) else null
                        }
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF14171F))
                                .border(1.dp, Color(0xFF232836), RoundedCornerShape(18.dp))
                                .clickable { onSelect(key) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (quickAction != null) {
                                val vector = when (quickAction) {
                                    OrbitQuickAction.QR_SCANNER -> Icons.Rounded.QrCodeScanner
                                    OrbitQuickAction.SCREENSHOT -> Icons.Rounded.Screenshot
                                    OrbitQuickAction.LOCK_SCREEN -> Icons.Rounded.Lock
                                    OrbitQuickAction.AUTO_BRIGHTNESS -> Icons.Rounded.BrightnessAuto
                                    OrbitQuickAction.DARK_MODE -> Icons.Rounded.Contrast
                                    OrbitQuickAction.MOBILE_DATA -> Icons.Rounded.SignalCellularAlt
                                    OrbitQuickAction.WIFI -> Icons.Rounded.Wifi
                                    OrbitQuickAction.BLUETOOTH -> Icons.Rounded.Bluetooth
                                    OrbitQuickAction.FLASHLIGHT -> Icons.Rounded.FlashlightOn
                                    OrbitQuickAction.SOUND_MODE -> Icons.Rounded.VolumeUp
                                    OrbitQuickAction.DND -> Icons.Rounded.DoNotDisturbOn
                                    OrbitQuickAction.HOTSPOT -> Icons.Rounded.WifiTethering
                                }
                                Icon(
                                    imageVector = vector,
                                    contentDescription = quickAction.label,
                                    tint = OrbitColors.Mint,
                                    modifier = Modifier.size(28.dp)
                                )
                            } else if (appIcon != null) {
                                Image(
                                    bitmap = appIcon,
                                    contentDescription = key,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
