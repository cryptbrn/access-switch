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
        val tile = qsTile ?: return
        val on = controller.hasPermission() && controller.isOn()
        tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        tile.contentDescription =
            getString(if (on) R.string.tile_state_on else R.string.tile_state_off)
        tile.updateTile()
    }

    private fun openApp() {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?: return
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
