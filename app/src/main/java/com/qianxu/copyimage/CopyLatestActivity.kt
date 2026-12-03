package com.qianxu.copyimage

import android.app.Activity
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.core.content.IntentCompat
import com.qianxu.copyimage.ToastUtil.showToast

/** 响应“复制最新图片”快捷设置磁贴的无界面活动，负责在前台同步写入剪贴板并立即退出 */
class CopyLatestActivity : Activity() {

  companion object {
    private const val TAG = "CopyLatestActivity"
    const val EXTRA_CACHED_URI = "extra_cached_uri"
    const val EXTRA_ERROR_TOAST_RES = "extra_error_toast_res"
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    val cachedUri = IntentCompat.getParcelableExtra(intent, EXTRA_CACHED_URI, Uri::class.java)
    val errorToastRes = intent.getIntExtra(EXTRA_ERROR_TOAST_RES, 0)

    if (cachedUri != null) {
      if (ClipboardUtil.writeImageUriToClipboard(this, cachedUri)) {
        Log.d(TAG, "写入剪贴板成功: $cachedUri")
        showToast(this, R.string.toast_image_copied_success)
      } else {
        Log.e(TAG, "写入剪贴板失败: $cachedUri")
        showToast(this, R.string.toast_image_copy_failed)
      }
    } else {
      val messageRes = if (errorToastRes != 0) errorToastRes else R.string.toast_image_copy_failed
      showToast(this, messageRes)
    }

    finishAndRemoveTask()
  }
}
