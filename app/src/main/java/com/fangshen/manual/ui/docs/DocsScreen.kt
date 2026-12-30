package com.fangshen.manual.ui.docs

import ui.feice.mochi.icons.MochiLucideIcon
import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import com.fangshen.manual.ui.components.MemoPage
import com.fangshen.manual.ui.components.MemoField
import ui.feice.mochi.basic.MochiSuggestionField
import kotlinx.collections.immutable.toImmutableList
import com.fangshen.manual.ui.components.MemoTitleBar
import com.fangshen.manual.ui.components.MemoBackButton
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import com.fangshen.manual.ui.components.ConfirmDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.fangshen.manual.ui.components.MemoIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fangshen.manual.data.DocEntry
import com.fangshen.manual.data.DocsRepository
import com.fangshen.manual.ui.components.MemoCard
import com.fangshen.manual.ui.components.MemoDialog
import com.fangshen.manual.ui.components.MemoFab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 文档库：按种类分组的通俗读物列表（内置 + 用户自建） */
@Composable
fun DocsScreen(
    onBack: () -> Unit,
    onOpenDoc: (String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as com.fangshen.manual.FangShenApplication
    val repo = remember { DocsRepository(app, app.jsonDataStore) }
    val storeState by app.jsonDataStore.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<DocEntry?>(null) }
    var deleting by remember { mutableStateOf<DocEntry?>(null) }

    val docs = remember(storeState) {
        repo.all().sortedBy { doc ->
            val catIndex = repo.categories().indexOf(doc.category)
            catIndex * 1000 + doc.order
        }
    }
    val categories = remember(storeState) { repo.categories() }

    MemoPage(
        topBar = {
            MemoTitleBar(
                title = "文档",
                navigationIcon = { MemoBackButton(onClick = onBack) },
            )
        },
        floatingActionButton = {
            MemoFab(onClick = {
                editing = DocEntry(
                    id = "", category = "", title = "", subtitle = "", preface = "", content = "",
                    order = 0, isCustom = true,
                )
            }) {
                MochiLucideIcon("plus", contentDescription = "新建文档")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            categories.forEach { category ->
                val inCategory = docs.filter { it.category == category }
                if (inCategory.isEmpty()) return@forEach
                item(key = "cat_$category") {
                    Text(
                        text = category,
                        style = MochiTheme.textStyles.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MochiTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 14.dp, start = 4.dp),
                    )
                }
                items(inCategory, key = { it.id }) { doc ->
                    DocCard(
                        doc = doc,
                        onClick = { onOpenDoc(doc.id) },
                        onEdit = if (doc.isCustom) ({ editing = doc }) else null,
                        onDelete = if (doc.isCustom) ({ deleting = doc }) else null,
                    )
                }
            }
            item { Box(modifier = Modifier.padding(24.dp)) {} }
        }
    }

    editing?.let { doc ->
        DocEditDialog(
            initial = doc,
            categories = categories,
            onDismiss = { editing = null },
            onConfirm = { category, title, subtitle, content ->
                scope.launch(Dispatchers.IO) {
                    repo.saveCustom(doc.id, category, title, subtitle, content)
                }
                editing = null
            },
        )
    }
    deleting?.let { doc ->
        ConfirmDialog(
            title = "删除文档",
            message = "确认删除「${doc.title}」吗？",
            confirmText = "删除",
            destructive = true,
            onConfirm = { scope.launch(Dispatchers.IO) { repo.deleteCustom(doc.id) } },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun DocCard(
    doc: DocEntry,
    onClick: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    MemoCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(
                modifier = Modifier.weight(1f).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(doc.title, style = MochiTheme.textStyles.titleMedium, fontWeight = FontWeight.SemiBold)
                if (doc.subtitle.isNotBlank()) {
                    Text(
                        doc.subtitle,
                        style = MochiTheme.textStyles.bodySmall,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (onEdit != null) {
                MemoIconButton(onClick = onEdit) { MochiLucideIcon("pencil", contentDescription = "编辑") }
            }
            if (onDelete != null) {
                MemoIconButton(onClick = onDelete) { MochiLucideIcon("trash", contentDescription = "删除") }
            }
        }
    }
}

/** 新建/编辑自建文档：标题、分类（可选择或填写新分类）、副标题、正文 */
@Composable
private fun DocEditDialog(
    initial: DocEntry,
    categories: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (category: String, title: String, subtitle: String, content: String) -> Unit,
) {
    var title by remember { mutableStateOf(initial.title) }
    var category by remember { mutableStateOf(initial.category.ifBlank { categories.first() }) }
    var subtitle by remember { mutableStateOf(initial.subtitle) }
    var content by remember { mutableStateOf(initial.content) }

    MemoDialog(
        onDismissRequest = onDismiss,
        title = if (initial.id.isBlank()) "新建文档" else "编辑文档",
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MemoField(
                    value = title,
                    onValueChange = { title = it },
                    label = "标题",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("分类（可选已有或输入新分类）")
                MochiSuggestionField(category, { category = it }, categories.toImmutableList(), Modifier.fillMaxWidth())
                MemoField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = "副标题（可空）",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                MemoField(
                    value = content,
                    onValueChange = { content = it },
                    label = "正文（支持标题/引用/列表/表格/粗体/[[跳转]]）",
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                )
            }
        },
        actions = listOf(
            MochiDialogAction(
                "保存", MochiDialogActionRole.Primary,
                onClick = {
                    if (title.isBlank()) return@MochiDialogAction
                    onConfirm(category.trim(), title.trim(), subtitle.trim(), content)
                },
                enabled = title.isNotBlank(),
            ),
            MochiDialogAction("取消", MochiDialogActionRole.Cancel, onClick = onDismiss),
        ),
    )
}
