package com.qianxu.copyimage

import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.qianxu.copyimage.ClipboardUtil.cacheAndCopyImageUri
import com.qianxu.copyimage.ToastUtil.showToast
import kotlinx.coroutines.launch

class PickAndCopyActivity : ComponentActivity() {

  companion object {
    private const val TAG = "PickAndCopyActivity"
  }

  private val pickMediaLauncher =
    registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
      if (uri != null) {
        Log.d(TAG, "选中图片: $uri")
        lifecycleScope.launch {
          if (cacheAndCopyImageUri(this@PickAndCopyActivity, uri)) {
            showToast(this@PickAndCopyActivity, R.string.toast_image_copied_success)
          } else {
            showToast(this@PickAndCopyActivity, R.string.toast_image_copy_failed)
          }
          finishAndRemoveTask()
        }
      } else {
        finishAndRemoveTask()
      }
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    if (savedInstanceState == null) {
      pickMediaLauncher.launch(
        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
      )
    }
  }
}
