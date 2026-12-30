package com.fangshen.manual.ui.docs

import ui.feice.mochi.icons.MochiLucideIcon
import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.rememberMochiToastState
import com.fangshen.manual.ui.components.MemoPage
import com.fangshen.manual.ui.components.MemoTitleBar
import com.fangshen.manual.ui.components.MemoBackButton
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import com.fangshen.manual.ui.components.MemoIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fangshen.manual.data.DocsRepository
import com.fangshen.manual.ui.LocalApplication
import com.fangshen.manual.ui.markdown.MarkdownDoc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 文档阅读页：主/次标题 + 前言引用块 + 正文（锚点与跨文档跳转） */
@Composable
fun DocReaderScreen(
    docId: String,
    onBack: () -> Unit,
    onOpenDoc: (String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as com.fangshen.manual.FangShenApplication
    val repo = remember { DocsRepository(app) }
    val doc = remember(docId) { repo.get(docId) }
    val view = LocalView.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toast = rememberMochiToastState()

    MemoPage(
        topBar = {
            MemoTitleBar(
                title = doc?.title ?: "文档",
                navigationIcon = { MemoBackButton(onClick = onBack) },
                actions = {
                    MemoIconButton(onClick = {
                        scope.launch {
                            val msg = saveDocScreenshot(context, view, doc?.title ?: "文档")
                            toast.show(msg)
                        }
                    }) { MochiLucideIcon("camera", contentDescription = "保存截图到相册") }
                },
            )
        },
        toastHost = { MochiToastHost(toast) },
    ) { padding ->
        if (doc == null) {
            Column(modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp)) {
                Text("文档不存在", style = MochiTheme.textStyles.bodyLarge)
            }
            return@MemoPage
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    doc.title,
                    style = MochiTheme.textStyles.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (doc.subtitle.isNotBlank()) {
                    Text(
                        doc.subtitle,
                        style = MochiTheme.textStyles.bodyMedium,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            MarkdownDoc(
                content = (if (doc.preface.isNotBlank()) "> " + doc.preface.replace("\n", "\n> ") + "\n\n" else "") + doc.content,
                onDocJump = { id, heading -> onOpenDoc(id) },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** 截取当前页面位图并保存到相册 Pictures/Kusuri Memo */
private suspend fun saveDocScreenshot(context: Context, view: android.view.View, title: String): String =
    withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            view.draw(canvas)
            val name = "Kusuri Memo_" + title.replace(Regex("[/\\:*?\"<>|]"), "_") +
                "_" + System.currentTimeMillis() + ".png"
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Kusuri Memo")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = context.contentResolver.insert(collection, values)
                ?: return@withContext "保存失败：无法创建文件"
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: return@withContext "保存失败：无法写入"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
            }
            "截图已保存到相册：Pictures/Kusuri Memo/$name"
        }.getOrElse { "保存失败：${it.message ?: "未知错误"}" }
    }
