package com.volumewake.app.tile

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.volumewake.app.R
import com.volumewake.app.container
import com.volumewake.app.core.TriggerAction
import com.volumewake.app.service.ServiceController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Quick Settings tile that switches VolumeWake on and off. */
class ToggleTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        render(container.settings.value.serviceEnabled)
    }

    override fun onClick() {
        super.onClick()
        val c = container
        c.scope.launch {
            val next = !c.settingsRepo.settings.first().serviceEnabled
            c.settingsRepo.update { it.copy(serviceEnabled = next) }
            if (next) ServiceController.start(applicationContext)
            render(next)
        }
    }

    private fun render(enabled: Boolean) {
        val tile = qsTile ?: return
        tile.label = getString(R.string.tile_toggle_label)
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}

/** One-tap "lock the screen" tile: handy when the power button is broken. */
class LockTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        tile.label = getString(R.string.tile_lock_label)
        tile.state = Tile.STATE_INACTIVE
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        container.actions.run(TriggerAction.SCREEN_OFF, container.settings.value.haptic)
    }
}
