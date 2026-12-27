package com.fangshen.manual.ui.common

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.fangshen.manual.FangShenApplication
import com.fangshen.manual.data.LedgerConflict
import com.fangshen.manual.data.LedgerResult
import com.fangshen.manual.ui.LocalApplication
import kotlinx.coroutines.launch
import java.io.IOException

/** 只撤销这次实际写入或移除的条目。 */
@Composable
internal fun rememberLedgerFeedback(host: SnackbarHostState): (LedgerResult) -> Unit {
    val app = LocalApplication.current as FangShenApplication
    val scope = rememberCoroutineScope()
    return remember(host, scope) {
        { result ->
            scope.launch {
                host.currentSnackbarData?.dismiss()
                val change = result.change
                val action = host.showSnackbar(
                    message = result.message,
                    actionLabel = if (change != null) "撤销" else null,
                    duration = SnackbarDuration.Long,
                )
                if (change != null && action == SnackbarResult.ActionPerformed) {
                    val message = try {
                        app.entryRepository.undo(change)
                        if (change.added) "已撤销本次记录" else "已恢复删除的记录"
                    } catch (_: LedgerConflict) {
                        "记录已变化，未执行撤销"
                    } catch (_: IOException) {
                        "撤销失败，请检查存储空间"
                    }
                    host.showSnackbar(message)
                }
            }
        }
    }
}
