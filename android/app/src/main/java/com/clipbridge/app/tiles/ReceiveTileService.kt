package com.clipbridge.app.tiles

import android.service.quicksettings.TileService
import com.clipbridge.app.R
import com.clipbridge.app.data.DeviceStore

class ReceiveTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        syncTileState(
            ClipboardTileCoordinator.receiveLabel(getString(R.string.tile_receive_label)),
            R.drawable.ic_receive,
        )
    }

    override fun onClick() {
        super.onClick()
        if (DeviceStore(this).load() == null) {
            syncTileState(R.string.tile_receive_label, R.drawable.ic_receive)
            return
        }
        val receive = { ClipboardTileCoordinator.receive(applicationContext) }
        if (isLocked) {
            unlockAndRun(receive)
        } else {
            receive()
        }
    }
}
