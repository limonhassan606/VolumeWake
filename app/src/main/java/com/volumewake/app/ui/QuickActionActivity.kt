package com.volumewake.app.ui

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import com.volumewake.app.R
import com.volumewake.app.container
import com.volumewake.app.core.TriggerAction

/**
 * Invisible activity behind the launcher shortcuts (long-press the app icon): it performs one
 * action and closes immediately.
 */
class QuickActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val action = when (intent?.action) {
            ACTION_LOCK -> TriggerAction.SCREEN_OFF
            ACTION_POWER_MENU -> TriggerAction.POWER_MENU
            else -> TriggerAction.NONE
        }
        if (action != TriggerAction.NONE) {
            val c = container
            if (!c.actions.run(action, c.settings.value.haptic)) {
                Toast.makeText(this, R.string.quick_action_failed, Toast.LENGTH_LONG).show()
            }
        }
        finish()
    }

    companion object {
        const val ACTION_LOCK = "com.volumewake.app.action.LOCK"
        const val ACTION_POWER_MENU = "com.volumewake.app.action.POWER_MENU"
    }
}
