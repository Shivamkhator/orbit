package com.orbit.app.widget

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    private val cachedHostViews = mutableMapOf<Int, AppWidgetHostView>()

    override fun onDestroy() {
        super.onDestroy()
        cachedHostViews.clear()
        runCatching { OrbitAppWidgetHost.host(this).stopListening() }
    }

    override fun onResume() {
        super.onResume()
        refreshTick.intValue += 1
    }

    private fun resolveWidgetSizeDp(hostedId: Int, info: AppWidgetProviderInfo): Pair<Int, Int> {
        val custom = OrbitAppWidgetHost.getHostedWidgetSize(this, hostedId)
        val cellW = custom?.first ?: (if (info.targetCellWidth > 0) {
            info.targetCellWidth
        } else {
            ((info.minWidth + 30) / 70).coerceAtLeast(1)
        }).coerceIn(1, 5)

        val cellH = custom?.second ?: (if (info.targetCellHeight > 0) {
            info.targetCellHeight
        } else {
            ((info.minHeight + 30) / 70).coerceAtLeast(1)
        }).coerceIn(1, 5)

        val wDp = (cellW * 72).coerceIn(90, 360)
        val hDp = (cellH * 72).coerceIn(90, 380)
        return wDp to hDp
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

        val sourceBounds = intent?.sourceBounds
        setContent {
            OrbitTheme(darkTheme = true) {
                val density = LocalDensity.current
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
                    var currentPage by remember(totalPages) { mutableIntStateOf(0) }
                    val safePage = currentPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0))

                    val isShortcutsCurrent = hasShortcutsPage && safePage == 0
                    val cardWidthDp: Int
                    val cardHeightDp: Int
                    if (isShortcutsCurrent) {
                        cardWidthDp = 170
                        cardHeightDp = 170
                    } else {
                        val widgetIdx = safePage - (if (hasShortcutsPage) 1 else 0)
                        val currentId = hostedIds.getOrNull(widgetIdx)
                        val currentInfo = currentId?.let { manager.getAppWidgetInfo(it) }
                        val (wDp, hDp) = if (currentId != null && currentInfo != null) {
                            resolveWidgetSizeDp(currentId, currentInfo)
                        } else {
                            (170 to 170)
                        }
                        cardWidthDp = wDp
                        cardHeightDp = hDp
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.6f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { finish() }
                    ) {
                        val totalPopupHeightDp = cardHeightDp.dp
                        val maxTopDp = (maxHeight - totalPopupHeightDp - 140.dp).coerceAtLeast(24.dp)
                        val topPaddingDp = if (sourceBounds != null) {
                            val centerYDp = with(density) { sourceBounds.centerY().toDp() }
                            (centerYDp - totalPopupHeightDp / 2).coerceIn(24.dp, maxTopDp)
                        } else {
                            ((maxHeight - totalPopupHeightDp) / 2).coerceAtLeast(24.dp)
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = topPaddingDp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {},
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(cardWidthDp.dp)
                                    .height(cardHeightDp.dp)
                                    .clip(RoundedCornerShape(24.dp))
                            ) {
                                if (hasShortcutsPage && safePage == 0) {
                                    StackShortcutsCard(
                                        shortcuts = shortcuts,
                                        onSelect = { key ->
                                            ep.overlayWindowController().launchShortcutPackage(key)
                                            finish()
                                        }
                                    )
                                } else {
                                    val widgetIdx = safePage - (if (hasShortcutsPage) 1 else 0)
                                    val hostedId = hostedIds[widgetIdx]
                                    val info = manager.getAppWidgetInfo(hostedId)
                                    if (info != null) {
                                        val (wDp, hDp) = resolveWidgetSizeDp(hostedId, info)
                                        key(hostedId) {
                                            AndroidView(
                                                factory = { ctx ->
                                                    val existing = cachedHostViews[hostedId]
                                                    if (existing != null) {
                                                        (existing.parent as? ViewGroup)?.removeView(existing)
                                                        existing
                                                    } else {
                                                        val hostView = OrbitAppWidgetHost.host(ctx)
                                                            .createView(ctx, hostedId, info)
                                                        hostView.setAppWidget(hostedId, info)
                                                        hostView.setPadding(0, 0, 0, 0)
                                                        @Suppress("DEPRECATION")
                                                        hostView.updateAppWidgetSize(Bundle(), wDp, hDp, wDp, hDp)
                                                        hostView.layoutParams = ViewGroup.LayoutParams(
                                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                                            ViewGroup.LayoutParams.MATCH_PARENT
                                                        )
                                                        cachedHostViews[hostedId] = hostView
                                                        hostView
                                                    }
                                                },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (totalPages > 1) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(bottom = 96.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xCC0A0C10))
                                    .border(1.dp, Color(0x1EFFFFFF), CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {}
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF14171F))
                                        .clickable(enabled = safePage > 0) {
                                            currentPage = (safePage - 1).coerceAtLeast(0)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronLeft,
                                        contentDescription = "Previous",
                                        tint = if (safePage > 0) Color.White else Color(0xFF4B5160),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    repeat(totalPages) { idx ->
                                        val active = idx == safePage
                                        Box(
                                            modifier = Modifier
                                                .size(if (active) 8.dp else 6.dp)
                                                .clip(CircleShape)
                                                .background(if (active) OrbitColors.Mint else Color(0xFF4B5160))
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF14171F))
                                        .clickable(enabled = safePage < totalPages - 1) {
                                            currentPage = (safePage + 1).coerceAtMost(totalPages - 1)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Next",
                                        tint = if (safePage < totalPages - 1) Color.White else Color(0xFF4B5160),
                                        modifier = Modifier.size(20.dp)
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
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            rows.forEach { rowItems ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                                .size(62.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF14171F))
                                .border(1.dp, Color(0xFF232836), RoundedCornerShape(16.dp))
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
                                    OrbitQuickAction.SOUND_MODE -> Icons.AutoMirrored.Rounded.VolumeUp
                                    OrbitQuickAction.DND -> Icons.Rounded.DoNotDisturbOn
                                    OrbitQuickAction.HOTSPOT -> Icons.Rounded.WifiTethering
                                }
                                Icon(
                                    imageVector = vector,
                                    contentDescription = quickAction.label,
                                    tint = OrbitColors.Mint,
                                    modifier = Modifier.size(26.dp)
                                )
                            } else if (appIcon != null) {
                                Image(
                                    bitmap = appIcon,
                                    contentDescription = key,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
