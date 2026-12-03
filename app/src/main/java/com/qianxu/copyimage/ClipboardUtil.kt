package com.qianxu.copyimage

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Context.CLIPBOARD_SERVICE
import android.net.Uri
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider.getUriForFile
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 剪贴板工具类 */
object ClipboardUtil {
  private const val TAG = "ClipboardUtil"
  private const val COPY_BUFFER_SIZE = 256 * 1024
  private val cacheMutex = Mutex()

  /**
   * 将图片 URI 复制到系统剪贴板
   *
   * @param context 上下文对象
   * @param uri 图片 URI
   * @return 是否成功写入剪贴板
   */
  fun writeImageUriToClipboard(context: Context, uri: Uri): Boolean {
    return try {
      val clipboardManager = context.getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
      val data = ClipData.newUri(context.contentResolver, "Image", uri)
      clipboardManager.setPrimaryClip(data)
      Log.d(TAG, "写入图片 URI 到剪贴板成功: $uri")
      true
    } catch (e: Exception) {
      Log.e(TAG, "写入图片 URI 到剪贴板失败", e)
      false
    }
  }

  /**
   * 将图片缓存至应用私有目录，并返回对应的 FileProvider URI
   *
   * @param context 上下文对象
   * @param sourceUri 源图片 URI
   * @return 缓存后的 FileProvider URI，失败则返回 null
   */
  suspend fun cacheImageUri(context: Context, sourceUri: Uri): Uri? = cacheMutex.withLock {
    cacheImageUriLocked(context, sourceUri)
  }

  /**
   * 将图片缓存至应用私有目录，并通过 FileProvider URI 复制到系统剪贴板
   *
   * @param context 上下文对象
   * @param sourceUri 源图片 URI
   * @return 是否成功完成缓存并写入剪贴板
   */
  suspend fun cacheAndCopyImageUri(context: Context, sourceUri: Uri): Boolean =
    cacheMutex.withLock {
      val cacheFileUri = cacheImageUriLocked(context, sourceUri) ?: return@withLock false
      withContext(Dispatchers.Main) { writeImageUriToClipboard(context, cacheFileUri) }
    }

  private suspend fun cacheImageUriLocked(context: Context, sourceUri: Uri): Uri? =
    withContext(Dispatchers.IO) {
      try {
        val sharedDir = File(context.cacheDir, "shared")
        sharedDir.mkdirs()
        sharedDir.listFiles()?.forEach { it.delete() }
        val receivedImageFile = File(sharedDir, "received_image")
        val bytesCopied =
          context.contentResolver.openInputStream(sourceUri)?.use { inputStream ->
            java.io.FileOutputStream(receivedImageFile).use { outputStream ->
              inputStream.copyTo(outputStream, COPY_BUFFER_SIZE)
            }
          }
        val extension =
          if (bytesCopied == null || bytesCopied == 0L) null
          else imageExtension(context.contentResolver.getType(sourceUri), receivedImageFile)
        val typedImageFile = extension?.let {
          File(receivedImageFile.parentFile, "received_image.$it")
        }
        val renamed = typedImageFile == null || receivedImageFile.renameTo(typedImageFile)
        if (bytesCopied == null || bytesCopied == 0L || !renamed || typedImageFile == null) {
          null
        } else {
          val cacheFileUri =
            getUriForFile(
              context,
              context.getString(R.string.file_provider_authority),
              typedImageFile,
            )
          Log.d(TAG, "缓存文件: $cacheFileUri")
          cacheFileUri
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "缓存图片失败: ${e.message}", e)
        null
      }
    }

  private fun imageExtension(mimeType: String?, imageFile: File): String? {
    if (mimeType?.startsWith("image/") == true) {
      MimeTypeMap.getSingleton()
        .getExtensionFromMimeType(mimeType)
        ?.takeIf { it.isNotBlank() }
        ?.let {
          return it
        }
    }
    val header = ByteArray(32)
    val headerSize = imageFile.inputStream().use { it.read(header) }
    if (headerSize < 3) return null
    return when {
      header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte() ->
        "jpg"
      headerSize >= 8 &&
        header
          .copyOfRange(0, 8)
          .contentEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) ->
        "png"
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
    val brands = (8..headerSize - 4 step 4).map { header.decodeToString(it, it + 4) }
    return when {
      "avif" in brands -> "avif"
      brands.any { it == "heic" || it == "heix" || it == "mif1" } -> "heic"
      else -> null
    }
  }
}
