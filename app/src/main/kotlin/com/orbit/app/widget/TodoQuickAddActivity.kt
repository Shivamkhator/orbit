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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
class TodoQuickAddActivity : ComponentActivity() {

    @Inject lateinit var preferencesRepository: OverlayPreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OrbitTheme(darkTheme = true) {
                var taskTitle by remember { mutableStateOf("") }
                val focusRequester = remember { FocusRequester() }
                val scope = rememberCoroutineScope()

                LaunchedEffect(Unit) {
                    focusRequester.requestFocus()
                }

                fun submit() {
                    val clean = taskTitle.trim()
                    if (clean.isEmpty()) return
                    scope.launch {
                        preferencesRepository.addTodoItem(clean)
                        val gestures = preferencesRepository.gestureConfig.first()
                        IslandFeedbackManager.trigger(
                            context = applicationContext,
                            event = IslandFeedbackEvent.EVENT_SWITCH,
                            hapticEnabled = gestures.hapticFeedbackEnabled,
                            soundEnabled = gestures.soundFeedbackEnabled
                        )
                        TodoWidgetProvider.notifyDataChanged(applicationContext)
                        finish()
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.65f))
                        .statusBarsPadding()
                        .imePadding()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { finish() },
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.Black)
                            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(24.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                            .padding(horizontal = 20.dp, vertical = 22.dp)
                    ) {
                        Text(
                            text = "New Task",
                            color = OrbitColors.DarkOnSurface,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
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
                        Spacer(modifier = Modifier.height(18.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { finish() },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(OrbitColors.Coral.copy(alpha = 0.16f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cancel",
                                    tint = OrbitColors.Coral,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Button(
                                onClick = { submit() },
                                enabled = taskTitle.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OrbitColors.Honey,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text("Add Task", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
