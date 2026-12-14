package com.orbit.app

import android.app.Application
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.orbit.app.widget.GoalQuickAddActivity
import com.orbit.app.widget.ShortcutActionActivity
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class OrbitApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        registerAppShortcuts()
    }

    private fun registerAppShortcuts() {
        val addGoalShortcut = ShortcutInfoCompat.Builder(this, "quick_add_goal")
            .setShortLabel(getString(R.string.shortcut_pin_goal))
            .setLongLabel(getString(R.string.shortcut_pin_goal))
            .setIcon(IconCompat.createWithResource(this, R.drawable.ic_shortcut_goal))
            .setIntent(
                Intent(this, GoalQuickAddActivity::class.java).apply {
                    action = Intent.ACTION_VIEW
                }
            )
            .build()

        val addMemoriesShortcut = ShortcutInfoCompat.Builder(this, "quick_add_memories")
            .setShortLabel(getString(R.string.shortcut_pin_memories))
            .setLongLabel(getString(R.string.shortcut_pin_memories))
            .setIcon(IconCompat.createWithResource(this, R.drawable.ic_shortcut_memories))
            .setIntent(
                Intent(this, ShortcutActionActivity::class.java).apply {
                    action = ShortcutActionActivity.ACTION_SHORTCUT_PIN_MEMORIES
                }
            )
            .build()

        val flashlightShortcut = ShortcutInfoCompat.Builder(this, "quick_flashlight")
            .setShortLabel(getString(R.string.shortcut_flashlight))
            .setLongLabel(getString(R.string.shortcut_flashlight))
            .setIcon(IconCompat.createWithResource(this, R.drawable.ic_shortcut_flashlight))
            .setIntent(
                Intent(this, ShortcutActionActivity::class.java).apply {
                    action = ShortcutActionActivity.ACTION_SHORTCUT_FLASHLIGHT
                }
            )
            .build()

        val addStackShortcut = ShortcutInfoCompat.Builder(this, "quick_add_stack")
            .setShortLabel(getString(R.string.shortcut_pin_stack))
            .setLongLabel(getString(R.string.shortcut_pin_stack))
            .setIcon(IconCompat.createWithResource(this, R.drawable.ic_shortcut_stack))
            .setIntent(
                Intent(this, ShortcutActionActivity::class.java).apply {
                    action = ShortcutActionActivity.ACTION_SHORTCUT_PIN_STACK
                }
            )
            .build()

        runCatching {
            ShortcutManagerCompat.setDynamicShortcuts(
                this,
                listOf(addGoalShortcut, addMemoriesShortcut, flashlightShortcut, addStackShortcut)
            )
        }
    }
}
