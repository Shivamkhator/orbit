package com.orbit.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.orbit.app.core.events.FlashlightController
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ShortcutActionActivity : ComponentActivity() {

    @Inject lateinit var flashlightController: FlashlightController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent?.action) {
            ACTION_SHORTCUT_FLASHLIGHT -> {
                flashlightController.toggle()
            }
            ACTION_SHORTCUT_PIN_GOAL -> {
                pinWidget(GoalWidgetProvider::class.java, "Goal")
            }
            ACTION_SHORTCUT_PIN_MEMORIES -> {
                pinWidget(MemoriesWidgetProvider::class.java, "Memories")
            }
            ACTION_SHORTCUT_PIN_STACK -> {
                pinWidget(StackWidgetProvider::class.java, "Stack")
            }
        }
        finish()
    }

    private fun pinWidget(providerClass: Class<*>, label: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(AppWidgetManager::class.java)
        if (manager == null || !manager.isRequestPinAppWidgetSupported) {
            Toast.makeText(this, "Long-press home screen to add $label", Toast.LENGTH_SHORT).show()
            return
        }
        val component = ComponentName(this, providerClass)
        manager.requestPinAppWidget(component, null, null)
    }

    companion object {
        const val ACTION_SHORTCUT_FLASHLIGHT = "com.orbit.app.action.SHORTCUT_FLASHLIGHT"
        const val ACTION_SHORTCUT_PIN_GOAL = "com.orbit.app.action.SHORTCUT_PIN_GOAL"
        const val ACTION_SHORTCUT_PIN_MEMORIES = "com.orbit.app.action.SHORTCUT_PIN_MEMORIES"
        const val ACTION_SHORTCUT_PIN_STACK = "com.orbit.app.action.SHORTCUT_PIN_STACK"
    }
}
