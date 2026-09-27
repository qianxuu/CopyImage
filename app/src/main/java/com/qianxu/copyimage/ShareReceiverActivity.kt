package com.qianxu.copyimage

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.core.content.IntentCompat
import com.qianxu.copyimage.ClipboardUtil.cacheAndCopyImageUri
import com.qianxu.copyimage.ToastUtil.showToast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ShareReceiverActivity : Activity() {

  companion object {
    private const val TAG = "ShareReceiverActivity"
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    val receivedUri: Uri? =
      IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) ?: intent.data

    if (receivedUri == null) {
      showToast(this, R.string.toast_need_image)
      finish()
      return
    }

    Log.d(TAG, "收到分享: $receivedUri")

    CoroutineScope(Dispatchers.Main).launch {
      if (cacheAndCopyImageUri(this@ShareReceiverActivity, receivedUri)) {
        showToast(this@ShareReceiverActivity, R.string.toast_image_copied_success)
      } else {
        showToast(this@ShareReceiverActivity, R.string.toast_image_copy_failed)
      }
      finishAndRemoveTask()
    }
  }
}
