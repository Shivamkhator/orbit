package com.orbit.app

import android.app.Application
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.orbit.app.widget.ShortcutActionActivity
import com.orbit.app.widget.TodoQuickAddActivity
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class OrbitApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        registerAppShortcuts()
    }

    private fun registerAppShortcuts() {
        val addTaskShortcut = ShortcutInfoCompat.Builder(this, "quick_add_task")
            .setShortLabel(getString(R.string.shortcut_pin_task))
            .setLongLabel(getString(R.string.shortcut_pin_task))
            .setIcon(IconCompat.createWithResource(this, R.drawable.ic_shortcut_task))
            .setIntent(
                Intent(this, TodoQuickAddActivity::class.java).apply {
                    action = Intent.ACTION_VIEW
                }
            )
            .build()

        val addImagesShortcut = ShortcutInfoCompat.Builder(this, "quick_add_images")
            .setShortLabel(getString(R.string.shortcut_pin_images))
            .setLongLabel(getString(R.string.shortcut_pin_images))
            .setIcon(IconCompat.createWithResource(this, R.drawable.ic_shortcut_image))
            .setIntent(
                Intent(this, ShortcutActionActivity::class.java).apply {
                    action = ShortcutActionActivity.ACTION_SHORTCUT_PIN_IMAGES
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

        val shortcutsShortcut = ShortcutInfoCompat.Builder(this, "quick_shortcuts")
            .setShortLabel("Manage Shortcuts")
            .setLongLabel("Manage Shortcuts")
            .setIcon(IconCompat.createWithResource(this, R.drawable.ic_shortcut_shortcuts))
            .setIntent(
                Intent(this, MainActivity::class.java).apply {
                    action = Intent.ACTION_VIEW
                    putExtra(MainActivity.EXTRA_OPEN_SHORTCUTS_DRAWER, true)
                }
            )
            .build()

        runCatching {
            ShortcutManagerCompat.setDynamicShortcuts(
                this,
                listOf(addTaskShortcut, addImagesShortcut, flashlightShortcut, shortcutsShortcut)
            )
        }
    }
}
