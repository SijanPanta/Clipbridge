package com.clipbridge.app.tiles

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.clipbridge.app.BridgeActionActivity
import com.clipbridge.app.data.DeviceStore

const val ACTION_SEND = "com.clipbridge.app.action.SEND"

@SuppressLint("StartActivityAndCollapseDeprecated")
internal fun TileService.launchSendAction() {
    val intent =
        Intent(this, BridgeActionActivity::class.java).apply {
            action = ACTION_SEND
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val options = ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()
        val pendingIntent =
            PendingIntent.getActivity(
                this,
                ACTION_SEND.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                options,
            )
        startActivityAndCollapse(pendingIntent)
    } else {
        @Suppress("DEPRECATION")
        startActivityAndCollapse(intent)
    }
}

internal fun TileService.syncTileState(
    @StringRes labelRes: Int,
    @DrawableRes iconRes: Int,
) {
    syncTileState(getString(labelRes), iconRes)
}

internal fun TileService.syncTileState(
    label: String,
    @DrawableRes iconRes: Int,
) {
    val tile = qsTile ?: return
    val connected = DeviceStore(this).load() != null
    tile.state = if (connected) Tile.STATE_ACTIVE else Tile.STATE_UNAVAILABLE
    tile.label = label
    tile.contentDescription = label
    tile.icon = Icon.createWithResource(this, iconRes)
    tile.updateTile()
}
