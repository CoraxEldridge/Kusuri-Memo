package com.fangshen.manual.ui.common

import ui.feice.mochi.basic.MochiToastState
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
internal fun rememberLedgerFeedback(host: MochiToastState): (LedgerResult) -> Unit {
    val app = LocalApplication.current as FangShenApplication
    val scope = rememberCoroutineScope()
    return remember(host, scope) {
        { result ->
            val change = result.change
            if (change == null) {
                host.show(result.message)
            } else {
                host.showUndo(result.message, "撤销", durationMillis = 10000) {
                    scope.launch {
                        val message = try {
                            app.entryRepository.undo(change)
                            if (change.added) "已撤销本次记录" else "已恢复删除的记录"
                        } catch (_: LedgerConflict) {
                            "记录已变化，未执行撤销"
                        } catch (_: IOException) {
                            "撤销失败，请检查存储空间"
                        }
                        host.show(message)
                    }
                }
            }
        }
    }
}
