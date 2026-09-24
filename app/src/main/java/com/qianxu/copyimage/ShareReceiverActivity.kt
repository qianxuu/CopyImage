package com.qianxu.copyimage

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider.getUriForFile
import androidx.core.content.IntentCompat
import com.qianxu.copyimage.ClipboardUtil.writeImageUriToClipboard
import com.qianxu.copyimage.ToastUtil.showToast
import java.io.File

class ShareReceiverActivity : Activity() {

  companion object {
    private const val TAG = "ShareReceiverActivity"
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    val receivedUri: Uri? =
      IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        ?: intent.data

    if (receivedUri == null) {
      showToast(this, R.string.toast_need_image)
      finish()
      return
    }

    Log.d(TAG, "收到分享: $receivedUri")

    try {
      val sharedDir = File(cacheDir, "shared")
      sharedDir.mkdirs()
      sharedDir.listFiles()?.forEach { it.delete() }
      val receivedImageFile = File(sharedDir, "received_image")
      val bytesCopied =
        contentResolver.openInputStream(receivedUri)?.use { inputStream ->
          java.io.FileOutputStream(receivedImageFile).use { outputStream ->
            inputStream.copyTo(outputStream)
          }
        }
      val extension =
        if (bytesCopied == null || bytesCopied == 0L) null
        else imageExtension(contentResolver.getType(receivedUri), receivedImageFile)
      val typedImageFile =
        extension?.let { File(receivedImageFile.parentFile, "received_image.$it") }
      val renamed = typedImageFile == null || receivedImageFile.renameTo(typedImageFile)
      if (bytesCopied == null || bytesCopied == 0L || !renamed || typedImageFile == null) {
        showToast(this, R.string.toast_image_read_failed)
      } else {
        val cacheFileUri =
          getUriForFile(this, getString(R.string.file_provider_authority), typedImageFile)

        Log.d(TAG, "缓存文件: $cacheFileUri")

        if (writeImageUriToClipboard(this, cacheFileUri)) {
            showToast(this, R.string.toast_image_copied_success)
          } else {
            showToast(this, R.string.toast_image_copy_failed)
          }
      }
    } catch (e: Exception) {
      Log.e(TAG, e.message, e)
      showToast(this, R.string.toast_image_read_failed)
    } finally {
      finish()
    }
  }

  private fun imageExtension(mimeType: String?, imageFile: File): String? {
    if (mimeType?.startsWith("image/") == true) {
      MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)?.takeIf { it.isNotBlank() }
        ?.let {
          return it
        }
    }
    val header = ByteArray(32)
    val headerSize = imageFile.inputStream().use { it.read(header) }
    if (headerSize < 3) return null
    return when {
      header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte() -> "jpg"
      headerSize >= 8 &&
        header.copyOfRange(0, 8).contentEquals(
          byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        ) -> "png"
      headerSize >= 6 && header.copyOfRange(0, 4).contentEquals("GIF8".toByteArray()) -> "gif"
      headerSize >= 12 &&
        header.copyOfRange(0, 4).contentEquals("RIFF".toByteArray()) &&
        header.copyOfRange(8, 12).contentEquals("WEBP".toByteArray()) -> "webp"
      headerSize >= 12 && header.copyOfRange(4, 8).contentEquals("ftyp".toByteArray()) ->
        isoBmffExtension(header, headerSize)
      else -> null
    }
  }

  private fun isoBmffExtension(header: ByteArray, headerSize: Int): String? {
    val brands = (8 until headerSize step 4).map { header.decodeToString(it, it + 4) }
    return when {
      "avif" in brands -> "avif"
      brands.any { it == "heic" || it == "heix" || it == "mif1" } -> "heic"
      else -> null
    }
  }
}
