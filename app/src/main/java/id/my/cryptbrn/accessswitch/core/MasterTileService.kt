package id.my.cryptbrn.accessswitch.core

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import id.my.cryptbrn.accessswitch.R

class MasterTileService : TileService() {
    private val controller by lazy { A11yController(this) }

    override fun onStartListening() {
        render()
    }

    override fun onClick() {
        if (!controller.hasPermission() || controller.pickedApps().isEmpty()) {
            openApp()
            return
        }
        controller.setOn(!controller.isOn())
        render()
    }

    private fun render() {
        val tile = qsTile
        if (tile == null) {
            return
        }
        var on = false
        if (controller.hasPermission() && controller.isOn()) {
            on = true
        }
        if (on) {
            tile.state = Tile.STATE_ACTIVE
        } else {
            tile.state = Tile.STATE_INACTIVE
        }
        tile.label = getString(R.string.tile_label)
        var description = R.string.tile_state_off
        if (on) {
            description = R.string.tile_state_on
        }
        tile.contentDescription = getString(description)
        tile.updateTile()
    }

    private fun openApp() {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        if (intent == null) {
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
