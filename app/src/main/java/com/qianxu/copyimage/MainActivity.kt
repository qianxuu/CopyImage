package com.qianxu.copyimage

import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.lifecycleScope
import coil.compose.rememberAsyncImagePainter
import com.qianxu.copyimage.ClipboardUtil.cacheAndCopyImageUri
import com.qianxu.copyimage.ToastUtil.showToast
import com.qianxu.copyimage.ui.theme.MainActivityTheme
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  private val tileAddExecutor: ExecutorService by lazy { Executors.newSingleThreadExecutor() }

  override fun onDestroy() {
    super.onDestroy()
    tileAddExecutor.shutdown()
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    enableEdgeToEdge()
    setContent {
      val context = LocalContext.current

      val readPermission =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          Manifest.permission.READ_MEDIA_IMAGES
        } else {
          Manifest.permission.READ_EXTERNAL_STORAGE
        }
      var hasReadPermission by remember {
        mutableStateOf(
          context.checkSelfPermission(readPermission) == PackageManager.PERMISSION_GRANTED
        )
      }

      val requestPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted
          ->
          hasReadPermission = isGranted
          if (isGranted) {
            showToast(context, R.string.toast_permission_granted)
          } else {
            showToast(context, R.string.toast_permission_denied)
          }
        }

      var latestImageUri by remember { mutableStateOf<Uri?>(null) }
      var showImageDialog by remember { mutableStateOf(false) }

      MainActivityTheme {
        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
          Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            SettingsButton(
              text =
                stringResource(
                  if (hasReadPermission) R.string.button_read_image_permission_granted
                  else R.string.button_grant_read_image_permission
                ),
              onClick = {
                if (hasReadPermission) {
                  showToast(context, R.string.toast_permission_granted)
                } else {
                  requestPermissionLauncher.launch(readPermission)
                }
              },
            )

            SettingsButton(
              text = stringResource(R.string.button_add_quick_settings_tile),
              onClick = { addQuickSettingsTile(context) },
            )

            SettingsButton(
              text = stringResource(R.string.button_add_pick_tile),
              onClick = { addPickTile(context) },
            )

            SettingsButton(
              text = stringResource(R.string.button_test_read_image),
              onClick = {
                readLatestImage(
                  onResult = { latestImageUri = it },
                  onShowDialog = { showImageDialog = true },
                  onError = { showToast(context, R.string.toast_image_read_failed) },
                )
              },
            )

            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
              Text(
                text = stringResource(R.string.main_usage_title),
                color = colorScheme.onSurface,
                style = typography.bodyLarge,
              )
              Column(modifier = Modifier.padding(start = 8.dp, top = 4.dp)) {
                Row {
                  Text(
                    "•",
                    color = colorScheme.onSurface,
                    style = typography.bodyMedium,
                    modifier = Modifier.padding(end = 4.dp),
                  )
                  Text(
                    text = stringResource(R.string.main_usage_item1),
                    color = colorScheme.onSurface,
                    style = typography.bodyMedium,
                  )
                }
                Row {
                  Text(
                    "•",
                    color = colorScheme.onSurface,
                    style = typography.bodyMedium,
                    modifier = Modifier.padding(end = 4.dp),
                  )
                  Text(
                    text = stringResource(R.string.main_usage_item2),
                    color = colorScheme.onSurface,
                    style = typography.bodyMedium,
                  )
                }
                Row {
                  Text(
                    "•",
                    color = colorScheme.onSurface,
                    style = typography.bodyMedium,
                    modifier = Modifier.padding(end = 4.dp),
                  )
                  Text(
                    text = stringResource(R.string.main_usage_item3),
                    color = colorScheme.onSurface,
                    style = typography.bodyMedium,
                  )
                }
              }
              Spacer(modifier = Modifier.padding(16.dp))
              Text(
                text = stringResource(R.string.main_permission_hint),
                color = colorScheme.error,
                style = typography.bodySmall,
              )
            }
          }
        }

        if (showImageDialog && latestImageUri != null) {
          val imagePainter = rememberAsyncImagePainter(model = latestImageUri)

          DialogWithImage(
            painter = imagePainter,
            onDismissRequest = { showImageDialog = false },
            onConfirmation = {
              lifecycleScope.launch {
                if (cacheAndCopyImageUri(context, latestImageUri!!)) {
                  showToast(context, R.string.toast_image_copied_success)
                  showImageDialog = false
                } else {
                  showToast(context, R.string.toast_image_copy_failed)
                }
              }
            },
          )
        }
      }
    }
  }

  /**
   * 请求添加“复制最新图片”快捷设置功能块
   *
   * @param context 上下文对象
   */
  private fun addQuickSettingsTile(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val statusBarManager = getSystemService(StatusBarManager::class.java)
      statusBarManager.requestAddTileService(
        ComponentName(context, CopyTileService::class.java),
        getString(R.string.tile_name),
        Icon.createWithResource(context, R.drawable.ic_tile),
        tileAddExecutor,
      ) { result ->
        val mainHandler = Handler(Looper.getMainLooper())
        when (result) {
          StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> {
            mainHandler.post { showToast(context, R.string.toast_tile_added_success) }
          }
          StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> {
            mainHandler.post { showToast(context, R.string.toast_tile_already_exists) }
          }
          else -> {
            mainHandler.post { showToast(context, R.string.toast_tile_add_failed) }
          }
        }
      }
    } else {
      showToast(context, R.string.toast_tile_add_unsupported)
    }
  }

  /**
   * 请求添加“选择图片复制”快捷设置功能块
   *
   * @param context 上下文对象
   */
  private fun addPickTile(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val statusBarManager = getSystemService(StatusBarManager::class.java)
      statusBarManager.requestAddTileService(
        ComponentName(context, PickTileService::class.java),
        getString(R.string.tile_pick_name),
        Icon.createWithResource(context, R.drawable.ic_tile),
        tileAddExecutor,
      ) { result ->
        val mainHandler = Handler(Looper.getMainLooper())
        when (result) {
          StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> {
            mainHandler.post { showToast(context, R.string.toast_tile_added_success) }
          }
          StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> {
            mainHandler.post { showToast(context, R.string.toast_tile_already_exists) }
          }
          else -> {
            mainHandler.post { showToast(context, R.string.toast_tile_add_failed) }
          }
        }
      }
    } else {
      showToast(context, R.string.toast_tile_add_unsupported)
    }
  }

  /**
   * 读取设备最新图片并显示预览对话框
   *
   * @param onResult 图片 URI 回调
   * @param onShowDialog 显示对话框回调
   * @param onError 读取失败回调
   */
  private fun readLatestImage(
    onResult: (Uri?) -> Unit,
    onShowDialog: () -> Unit,
    onError: () -> Unit,
  ) {
    lifecycleScope.launch {
      val uri = MediaStoreUtil.getLatestImageUri(contentResolver)
      onResult(uri)
      if (uri != null) {
        onShowDialog()
      } else {
        onError()
      }
    }
  }

  /**
   * 设置按钮组件
   *
   * @param text 按钮显示的文本
   * @param onClick 点击按钮时执行的操作
   */
  @Composable
  fun SettingsButton(text: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(16.dp, 8.dp)) {
      Text(text = text)
    }
  }

  /**
   * 图片预览与复制确认对话框
   *
   * @param painter 图片绘制器
   * @param onConfirmation 确认复制回调
   * @param onDismissRequest 关闭对话框回调
   */
  @Composable
  fun DialogWithImage(painter: Painter, onConfirmation: () -> Unit, onDismissRequest: () -> Unit) {
    Dialog(onDismissRequest = { onDismissRequest() }) {
      Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Image(
            painter = painter,
            contentDescription = "Image",
            modifier =
              Modifier.fillMaxWidth()
                .fillMaxHeight(0.6f)
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 0.dp),
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { onDismissRequest() }) {
              Text(text = stringResource(R.string.button_cancel))
            }
            TextButton(onClick = { onConfirmation() }) {
              Text(text = stringResource(R.string.button_confirm))
            }
          }
        }
      }
    }
  }
}
