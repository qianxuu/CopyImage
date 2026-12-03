package com.qianxu.copyimage

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import androidx.core.service.quicksettings.PendingIntentActivityWrapper
import androidx.core.service.quicksettings.TileServiceCompat
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CopyTileService : TileService() {

  companion object {
    private const val TAG = "CopyTileService"
  }

  private val serviceJob = SupervisorJob()
  private val serviceScope = CoroutineScope(serviceJob + Dispatchers.Main.immediate)
  private val isProcessing = AtomicBoolean(false)

  override fun onStartListening() {
    super.onStartListening()
    qsTile?.apply {
      state = Tile.STATE_INACTIVE
      label = getString(R.string.tile_name)
      updateTile()
    }
  }

  override fun onClick() {
    super.onClick()

    if (!isProcessing.compareAndSet(false, true)) {
      Log.d(TAG, "已有复制任务正在执行，跳过重复点击")
      return
    }

    serviceScope.launch {
      try {
        Log.d(TAG, "查询最新图片")
        val imageUri =
          withContext(Dispatchers.IO) { MediaStoreUtil.getLatestImageUri(contentResolver) }
        if (imageUri == null) {
          Log.w(TAG, "未获取到最新图片")
          val errorRes =
            if (hasReadImagePermission()) {
              R.string.toast_image_read_failed
            } else {
              R.string.toast_permission_denied
            }
          launchCopyLatestActivity(null, errorRes)
          return@launch
        }

        Log.d(TAG, "最新图片: $imageUri")
        val cachedUri = ClipboardUtil.cacheImageUri(this@CopyTileService, imageUri)
        if (cachedUri == null) {
          launchCopyLatestActivity(null, R.string.toast_image_copy_failed)
        } else {
          launchCopyLatestActivity(cachedUri, 0)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "处理复制最新图片磁贴点击失败: ${e.message}", e)
        launchCopyLatestActivity(null, R.string.toast_image_copy_failed)
      } finally {
        isProcessing.set(false)
      }
    }
  }

  override fun onDestroy() {
    super.onDestroy()
    serviceJob.cancel()
  }

  private fun launchCopyLatestActivity(cachedUri: Uri?, errorToastRes: Int) {
    val intent =
      Intent(this, CopyLatestActivity::class.java).apply {
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_NO_ANIMATION
        )
        putExtra(CopyLatestActivity.EXTRA_CACHED_URI, cachedUri)
        putExtra(CopyLatestActivity.EXTRA_ERROR_TOAST_RES, errorToastRes)
      }

    val wrapper =
      PendingIntentActivityWrapper(
        this,
        0,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT,
        false,
      )
    runCatching { TileServiceCompat.startActivityAndCollapse(this, wrapper) }
      .onFailure { e -> Log.e(TAG, "启动 CopyLatestActivity 失败: ${e.message}", e) }
  }

  private fun hasReadImagePermission(): Boolean {
    val permission =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
      } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
      }
    return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
  }
}
