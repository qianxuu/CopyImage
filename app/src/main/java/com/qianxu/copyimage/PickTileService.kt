package com.qianxu.copyimage

import android.app.PendingIntent
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.service.quicksettings.PendingIntentActivityWrapper
import androidx.core.service.quicksettings.TileServiceCompat

class PickTileService : TileService() {

  override fun onStartListening() {
    super.onStartListening()
    qsTile?.apply {
      state = Tile.STATE_INACTIVE
      label = getString(R.string.tile_pick_name)
      updateTile()
    }
  }

  override fun onClick() {
    super.onClick()

    val intent =
      Intent(this, PickAndCopyActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      }

    val wrapper =
      PendingIntentActivityWrapper(
        this,
        0,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT,
        false,
      )
    TileServiceCompat.startActivityAndCollapse(this, wrapper)
  }
}
