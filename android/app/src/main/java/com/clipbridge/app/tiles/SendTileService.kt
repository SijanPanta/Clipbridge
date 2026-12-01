package com.clipbridge.app.tiles

import android.service.quicksettings.TileService
import com.clipbridge.app.R
import com.clipbridge.app.data.DeviceStore

class SendTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        syncTileState(R.string.tile_send_label, R.drawable.ic_send)
    }

    override fun onClick() {
        super.onClick()
        if (DeviceStore(this).load() == null) {
            syncTileState(R.string.tile_send_label, R.drawable.ic_send)
            return
        }
        if (isLocked) {
            unlockAndRun { launchSendAction() }
        } else {
            launchSendAction()
        }
    }
}
