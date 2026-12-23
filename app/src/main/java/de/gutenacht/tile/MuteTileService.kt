package de.gutenacht.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import de.gutenacht.R
import de.gutenacht.container
import de.gutenacht.domain.TimerLogic
import de.gutenacht.system.QuickActionActivity
import kotlinx.coroutines.runBlocking

/** Ein Tipp startet die eingestellte Dauer, ein weiterer beendet den Timer. */
class MuteTileService : TileService() {

    override fun onStartListening() {
        val tile = qsTile ?: return
        val (active, minutes) = runBlocking {
            container.repo.currentTimer().isActive to container.repo.currentSettings().tileMinutes
        }
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (active) {
            getString(R.string.action_stop)
        } else {
            getString(R.string.tile_start, TimerLogic.durationLabel(minutes))
        }
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        val minutes = runBlocking {
            if (container.repo.currentTimer().isActive) 0 else container.repo.currentSettings().tileMinutes
        }
        val intent = QuickActionActivity.intent(this, minutes)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(
                    this,
                    minutes,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
