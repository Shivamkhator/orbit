package com.orbit.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.orbit.app.core.designsystem.OrbitColors
import com.orbit.app.core.designsystem.OrbitTheme

private data class AppWidgetGroup(
    val packageName: String,
    val appLabel: String,
    val appIcon: Drawable?,
    val providers: List<AppWidgetProviderInfo>
)

class StackConfigActivity : ComponentActivity() {

    private var stackWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingProviderInfo: AppWidgetProviderInfo? = null
    private val uiRefreshTick = mutableIntStateOf(0)
    private var showAppPickerState = mutableStateOf(false)
    private var resizingHostedIdState = mutableStateOf<Int?>(null)

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            val id = pendingWidgetId
            val info = pendingProviderInfo
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            pendingProviderInfo = null
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val isOptional = (info?.widgetFeatures ?: 0) and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
                if (resultCode == RESULT_OK || isOptional) {
                    OrbitAppWidgetHost.addHostedWidgetId(applicationContext, stackWidgetId, id)
                    StackWidgetHelper.notifyDataChanged(applicationContext)
                    showAppPickerState.value = false
                    resizingHostedIdState.value = id
                    uiRefreshTick.intValue += 1
                } else {
                    runCatching { OrbitAppWidgetHost.host(this).deleteAppWidgetId(id) }
                }
            }
        }
    }

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val id = pendingWidgetId
        val info = pendingProviderInfo
        if (result.resultCode == RESULT_OK && id != AppWidgetManager.INVALID_APPWIDGET_ID && info != null) {
            completeWidgetAdd(id, info)
        } else {
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                runCatching { OrbitAppWidgetHost.host(this).deleteAppWidgetId(id) }
            }
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            pendingProviderInfo = null
        }
    }

    private fun bindAndAddWidget(info: AppWidgetProviderInfo) {
        val current = OrbitAppWidgetHost.getHostedWidgetIds(this, stackWidgetId)
        if (current.size >= OrbitAppWidgetHost.MAX_STACK_WIDGETS) {
            Toast.makeText(this, "Maximum 4 widgets allowed", Toast.LENGTH_SHORT).show()
            return
        }
        val manager = AppWidgetManager.getInstance(this)
        val newId = OrbitAppWidgetHost.host(this).allocateAppWidgetId()
        pendingWidgetId = newId
        pendingProviderInfo = info
        val bound = manager.bindAppWidgetIdIfAllowed(newId, info.provider)
        if (bound) {
            completeWidgetAdd(newId, info)
        } else {
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, newId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            }
            bindWidgetLauncher.launch(bindIntent)
        }
    }

    private fun completeWidgetAdd(id: Int, info: AppWidgetProviderInfo) {
        if (info.configure != null) {
            runCatching {
                OrbitAppWidgetHost.host(this).startAppWidgetConfigureActivityForResult(
                    this,
                    id,
                    0,
                    REQUEST_CONFIGURE_WIDGET,
                    null
                )
            }.onFailure {
                pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
                pendingProviderInfo = null
                OrbitAppWidgetHost.addHostedWidgetId(applicationContext, stackWidgetId, id)
                StackWidgetHelper.notifyDataChanged(applicationContext)
                showAppPickerState.value = false
                resizingHostedIdState.value = id
                uiRefreshTick.intValue += 1
            }
        } else {
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            pendingProviderInfo = null
            OrbitAppWidgetHost.addHostedWidgetId(applicationContext, stackWidgetId, id)
            StackWidgetHelper.notifyDataChanged(applicationContext)
            showAppPickerState.value = false
            resizingHostedIdState.value = id
            uiRefreshTick.intValue += 1
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        stackWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (stackWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContent {
            OrbitTheme(darkTheme = true) {
                val tick = uiRefreshTick.intValue
                var hostedIds by remember(tick) {
                    mutableStateOf(OrbitAppWidgetHost.getHostedWidgetIds(this, stackWidgetId))
                }
                var isEditing by remember { mutableStateOf(false) }
                var isResizing by remember { mutableStateOf(false) }
                var selectedColor by remember {
                    mutableIntStateOf(OrbitAppWidgetHost.getStackColor(this, stackWidgetId))
                }
                val showAppPicker by remember { showAppPickerState }
                val resizingHostedId by remember { resizingHostedIdState }
                var selectedGroup by remember { mutableStateOf<AppWidgetGroup?>(null) }

                val manager = remember { AppWidgetManager.getInstance(this) }
                val pm = remember { packageManager }

                val appGroups = remember(showAppPicker) {
                    if (!showAppPicker) {
                        emptyList()
                    } else {
                        manager.installedProviders
                            .filter { it.provider.className != StackWidgetProvider::class.java.name }
                            .groupBy { it.provider.packageName }
                            .mapNotNull { (pkg, list) ->
                                val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
                                val appLabel = appInfo?.let { pm.getApplicationLabel(it).toString() } ?: pkg
                                val appIcon = runCatching { pm.getApplicationIcon(pkg) }.getOrNull()
                                AppWidgetGroup(
                                    packageName = pkg,
                                    appLabel = appLabel,
                                    appIcon = appIcon,
                                    providers = list.sortedBy { it.loadLabel(pm).lowercase() }
                                )
                            }
                            .sortedBy { it.appLabel.lowercase() }
                    }
                }

                fun saveAndClose() {
                    StackWidgetHelper.notifyDataChanged(applicationContext)
                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, stackWidgetId))
                    finish()
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.65f))
                        .statusBarsPadding()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { saveAndClose() },
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 20.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0xFF000000))
                            .border(1.dp, Color(0x1EFFFFFF), RoundedCornerShape(24.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        val activeResizeId = resizingHostedId
                        if (activeResizeId != null) {
                            val resizeInfo = manager.getAppWidgetInfo(activeResizeId)
                            val defaultCols = (resizeInfo?.targetCellWidth ?: 2).coerceIn(1, 5)
                            val defaultRows = (resizeInfo?.targetCellHeight ?: 2).coerceIn(1, 5)
                            val savedSize = OrbitAppWidgetHost.getHostedWidgetSize(this@StackConfigActivity, activeResizeId)
                            var cols by remember(activeResizeId) { mutableIntStateOf(savedSize?.first ?: defaultCols) }
                            var rows by remember(activeResizeId) { mutableIntStateOf(savedSize?.second ?: defaultRows) }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Size",
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(OrbitColors.Mint.copy(alpha = 0.2f))
                                            .border(1.dp, OrbitColors.Mint, CircleShape)
                                            .clickable {
                                                OrbitAppWidgetHost.setHostedWidgetSize(
                                                    applicationContext,
                                                    activeResizeId,
                                                    cols,
                                                    rows
                                                )
                                                resizingHostedIdState.value = null
                                                isResizing = false
                                                uiRefreshTick.intValue += 1
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ThumbUp,
                                            contentDescription = "Confirm size",
                                            tint = OrbitColors.Mint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF1F1215))
                                            .border(1.dp, Color(0xFF442228), CircleShape)
                                            .clickable {
                                                resizingHostedIdState.value = null
                                                isResizing = false
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Discard",
                                            tint = Color(0xFFEF4444),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            // Interactive 5x5 square grid configurator (1x1 up to 5x5)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF14171F))
                                    .border(1.dp, Color(0xFF232836), RoundedCornerShape(16.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (r in 1..5) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        for (c in 1..5) {
                                            val inSelection = c <= cols && r <= rows
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(
                                                        if (inSelection) OrbitColors.Mint.copy(alpha = 0.26f)
                                                        else Color(0xFF0C0E14)
                                                    )
                                                    .border(
                                                        1.dp,
                                                        if (inSelection) OrbitColors.Mint else Color(0xFF252A36),
                                                        RoundedCornerShape(8.dp)
                                                    )
                                                    .clickable {
                                                        cols = c
                                                        rows = r
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (c == cols && r == rows) {
                                                    Text(
                                                        text = "${c}×${r}",
                                                        color = Color.White,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (showAppPicker) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF14171F))
                                            .border(1.dp, Color(0xFF252A36), CircleShape)
                                            .clickable {
                                                if (selectedGroup != null) {
                                                    selectedGroup = null
                                                } else {
                                                    showAppPickerState.value = false
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Back",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = selectedGroup?.appLabel ?: "Select App",
                                        color = Color.White,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1F1215))
                                        .border(1.dp, Color(0xFF442228), CircleShape)
                                        .clickable {
                                            selectedGroup = null
                                            showAppPickerState.value = false
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close",
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 420.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val activeGroup = selectedGroup
                                if (activeGroup == null) {
                                    items(appGroups, key = { it.packageName }) { group ->
                                        val bmp = remember(group.packageName) {
                                            group.appIcon?.toBitmap(64, 64)?.asImageBitmap()
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color(0xFF14171F))
                                                .border(1.dp, Color(0xFF232836), RoundedCornerShape(14.dp))
                                                .clickable { selectedGroup = group }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            if (bmp != null) {
                                                Image(
                                                    bitmap = bmp,
                                                    contentDescription = group.appLabel,
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = group.appLabel,
                                                    color = Color.White,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "${group.providers.size} widget${if (group.providers.size == 1) "" else "s"}",
                                                    color = Color(0xFF9EA4B3),
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = Color(0xFF9EA4B3)
                                            )
                                        }
                                    }
                                } else {
                                    items(activeGroup.providers, key = { it.provider.flattenToString() }) { info ->
                                        val label = remember(info) { info.loadLabel(pm) }
                                        val sizeText = "${info.targetCellWidth.coerceAtLeast(1)} × ${info.targetCellHeight.coerceAtLeast(1)}"
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color(0xFF14171F))
                                                .border(1.dp, Color(0xFF232836), RoundedCornerShape(14.dp))
                                                .clickable {
                                                    selectedGroup = null
                                                    bindAndAddWidget(info)
                                                }
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = label,
                                                    color = Color.White,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = sizeText,
                                                    color = OrbitColors.Mint,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "Add",
                                                tint = OrbitColors.Mint
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Header: Manage + styled Edit & Close buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Manage",
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (hostedIds.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isResizing) OrbitColors.Mint.copy(alpha = 0.2f)
                                                    else Color(0xFF14171F)
                                                )
                                                .border(
                                                    1.dp,
                                                    if (isResizing) OrbitColors.Mint else Color(0xFF252A36),
                                                    CircleShape
                                                )
                                                .clickable {
                                                    if (hostedIds.size == 1) {
                                                        isEditing = false
                                                        resizingHostedIdState.value = hostedIds.first()
                                                    } else {
                                                        isResizing = !isResizing
                                                        if (isResizing) isEditing = false
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AspectRatio,
                                                contentDescription = "Resize widgets",
                                                tint = if (isResizing) OrbitColors.Mint else Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isEditing) OrbitColors.Mint.copy(alpha = 0.2f)
                                                    else Color(0xFF14171F)
                                                )
                                                .border(
                                                    1.dp,
                                                    if (isEditing) OrbitColors.Mint else Color(0xFF252A36),
                                                    CircleShape
                                                )
                                                .clickable {
                                                    isEditing = !isEditing
                                                    if (isEditing) isResizing = false
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isEditing) Icons.Rounded.Check else Icons.Rounded.Edit,
                                                contentDescription = if (isEditing) "Done" else "Edit",
                                                tint = if (isEditing) OrbitColors.Mint else Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF1F1215))
                                            .border(1.dp, Color(0xFF442228), CircleShape)
                                            .clickable { saveAndClose() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Close",
                                            tint = Color(0xFFEF4444),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            // Symbol-only widget tiles (max 4) + '+' add symbol
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                hostedIds.forEach { hostedId ->
                                    val info = manager.getAppWidgetInfo(hostedId)
                                    val pkg = info?.provider?.packageName
                                    val iconBmp = remember(hostedId, pkg) {
                                        pkg?.let {
                                            runCatching { pm.getApplicationIcon(it).toBitmap(96, 96).asImageBitmap() }.getOrNull()
                                        }
                                    }
                                    val tileModifier = if (hostedIds.size >= OrbitAppWidgetHost.MAX_STACK_WIDGETS) {
                                        Modifier.weight(1f).height(64.dp)
                                    } else {
                                        Modifier.size(64.dp)
                                    }
                                    Box(modifier = tileModifier) {
                                        val savedSize = OrbitAppWidgetHost.getHostedWidgetSize(this@StackConfigActivity, hostedId)
                                        val tileCols = savedSize?.first ?: (info?.targetCellWidth ?: 2).coerceIn(1, 5)
                                        val tileRows = savedSize?.second ?: (info?.targetCellHeight ?: 2).coerceIn(1, 5)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(Color(0xFF14171F))
                                                .border(
                                                    1.dp,
                                                    if (isResizing) OrbitColors.Mint else Color(0xFF232836),
                                                    RoundedCornerShape(16.dp)
                                                )
                                                .then(
                                                    if (isResizing) {
                                                        Modifier.clickable { resizingHostedIdState.value = hostedId }
                                                    } else {
                                                        Modifier
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (iconBmp != null) {
                                                Image(
                                                    bitmap = iconBmp,
                                                    contentDescription = info?.loadLabel(pm) ?: "Widget",
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                )
                                            }
                                            if (isResizing) {
                                                Text(
                                                    text = "${tileCols}×${tileRows}",
                                                    color = Color.Black,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .align(Alignment.BottomCenter)
                                                        .padding(bottom = 3.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(OrbitColors.Mint)
                                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        if (isEditing) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .offset(x = 4.dp, y = (-4).dp)
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFEF4444))
                                                    .clickable {
                                                        OrbitAppWidgetHost.removeHostedWidgetId(
                                                            applicationContext,
                                                            stackWidgetId,
                                                            hostedId
                                                        )
                                                        hostedIds = OrbitAppWidgetHost.getHostedWidgetIds(
                                                            applicationContext,
                                                            stackWidgetId
                                                        )
                                                        if (hostedIds.isEmpty()) isEditing = false
                                                        StackWidgetHelper.notifyDataChanged(applicationContext)
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Remove",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (hostedIds.size < OrbitAppWidgetHost.MAX_STACK_WIDGETS) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Color(0xFF10131A))
                                            .border(1.dp, OrbitColors.Mint.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                            .clickable { showAppPickerState.value = true },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Add",
                                            tint = OrbitColors.Mint,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }

                            // 7-dot color selector below app choice
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF14171F))
                                    .border(1.dp, Color(0xFF232836), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OrbitAppWidgetHost.STACK_COLOR_OPTIONS.forEach { colorInt ->
                                    val isSelected = selectedColor == colorInt
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .then(
                                                if (isSelected) {
                                                    Modifier.border(2.dp, Color.White, CircleShape)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .padding(3.dp)
                                            .clip(CircleShape)
                                            .background(Color(colorInt))
                                            .clickable {
                                                selectedColor = colorInt
                                                OrbitAppWidgetHost.setStackColor(
                                                    applicationContext,
                                                    stackWidgetId,
                                                    colorInt
                                                )
                                                StackWidgetHelper.notifyDataChanged(applicationContext)
                                            }
                                    )
                                }
                            }

                            Spacer(Modifier.height(2.dp))
                            Button(
                                onClick = { saveAndClose() },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OrbitColors.Mint,
                                    contentColor = Color(0xFF0A2418)
                                )
                            ) {
                                Text("Save", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val REQUEST_CONFIGURE_WIDGET = 4102
    }
}
