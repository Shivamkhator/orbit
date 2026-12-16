package com.orbit.app.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbit.app.core.data.OverlayPreferencesRepository
import com.orbit.app.core.designsystem.OrbitColors
import com.orbit.app.core.designsystem.OrbitTheme
import com.orbit.app.core.overlay.IslandFeedbackEvent
import com.orbit.app.core.overlay.IslandFeedbackManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class GoalQuickAddActivity : ComponentActivity() {

    @Inject lateinit var preferencesRepository: OverlayPreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sourceBounds = intent?.sourceBounds
        setContent {
            OrbitTheme(darkTheme = true) {
                var taskTitle by remember { mutableStateOf("") }
                var targetCount by remember { mutableIntStateOf(1) }
                val focusRequester = remember { FocusRequester() }
                val scope = rememberCoroutineScope()
                val density = LocalDensity.current

                LaunchedEffect(Unit) {
                    focusRequester.requestFocus()
                }

                fun submit() {
                    val clean = taskTitle.trim()
                    if (clean.isEmpty()) return
                    scope.launch {
                        preferencesRepository.addTodoItem(clean, targetCount)
                        val gestures = preferencesRepository.gestureConfig.first()
                        IslandFeedbackManager.trigger(
                            context = applicationContext,
                            event = IslandFeedbackEvent.EVENT_SWITCH,
                            hapticEnabled = gestures.hapticFeedbackEnabled,
                            soundEnabled = gestures.soundFeedbackEnabled
                        )
                        GoalWidgetProvider.notifyDataChanged(applicationContext)
                        finish()
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.65f))
                        .statusBarsPadding()
                        .imePadding()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { finish() }
                ) {
                    val estimatedCardHeightDp = 280.dp
                    val maxTopDp = (maxHeight - estimatedCardHeightDp - 12.dp).coerceAtLeast(12.dp)
                    val topPaddingDp = if (sourceBounds != null) {
                        val centerYDp = with(density) { sourceBounds.centerY().toDp() }
                        (centerYDp - estimatedCardHeightDp / 2).coerceIn(12.dp, maxTopDp)
                    } else {
                        12.dp
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = topPaddingDp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.Black)
                            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(24.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                            .padding(horizontal = 20.dp, vertical = 22.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "New Goal",
                                color = OrbitColors.DarkOnSurface,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val canSubmit = taskTitle.isNotBlank()
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (canSubmit) OrbitColors.Mint.copy(alpha = 0.2f)
                                            else Color(0xFF14171F)
                                        )
                                        .border(
                                            1.dp,
                                            if (canSubmit) OrbitColors.Mint else Color(0xFF252A36),
                                            CircleShape
                                        )
                                        .clickable(enabled = canSubmit) { submit() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Add Goal",
                                        tint = if (canSubmit) OrbitColors.Mint else Color(0xFF596070),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1F1215))
                                        .border(1.dp, Color(0xFF442228), CircleShape)
                                        .clickable { finish() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Cancel",
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = taskTitle,
                            onValueChange = { taskTitle = it },
                            placeholder = {
                                Text(
                                    "What needs to be done?",
                                    color = Color(0xFF7A8294)
                                )
                            },
                            minLines = 2,
                            maxLines = 3,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0x662DD4BF),
                                unfocusedBorderColor = Color(0x1EFFFFFF),
                                focusedContainerColor = Color(0xFF0C0E14),
                                unfocusedContainerColor = Color(0xFF0C0E14),
                                focusedTextColor = OrbitColors.DarkOnSurface,
                                unfocusedTextColor = OrbitColors.DarkOnSurface,
                                cursorColor = Color(0xFF2DD4BF)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF0C0E14))
                                .border(1.dp, Color(0x1EFFFFFF), RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Frequency",
                                color = Color(0xFF9EA4B3),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF171A21))
                                        .clickable(enabled = targetCount > 1) {
                                            targetCount = (targetCount - 1).coerceAtLeast(1)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
                                        contentDescription = "Decrease frequency",
                                        tint = if (targetCount > 1) Color.White else Color(0xFF4B5160),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = "${targetCount}x",
                                    color = OrbitColors.Mint,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF171A21))
                                        .clickable(enabled = targetCount < 10) {
                                            targetCount = (targetCount + 1).coerceAtMost(10)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Increase frequency",
                                        tint = if (targetCount < 10) Color.White else Color(0xFF4B5160),
                                        modifier = Modifier.size(16.dp)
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
