package com.reckless.chessmodule.service

import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.highcapable.yukihookapi.hook.log.YLog
import com.reckless.chessmodule.Config
import com.reckless.chessmodule.R

/** Quick Settings tile that flips `engine_enabled` without opening the app. */
class EngineTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        runCatching {
            val current = Config.read(this)
            val result = Config.write(this, current.copy(engineEnabled = !current.engineEnabled))
            YLog.info("EngineTileService: engineEnabled=${result.settings.engineEnabled} sync=${result.sync}")
        }.onFailure {
            YLog.warn("EngineTileService: toggle failed: ${it.message}")
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val enabled = runCatching { Config.read(this).engineEnabled }.getOrDefault(true)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_launcher)
        tile.label = getString(R.string.app_name)
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
