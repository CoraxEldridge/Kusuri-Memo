package com.fangshen.manual.widget

import android.app.Application
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fangshen.manual.FangShenApplication
import com.fangshen.manual.core.formatEventTime
import com.fangshen.manual.data.PrescriptionRepository
import com.fangshen.manual.data.RecentPrescription
import com.fangshen.manual.ui.components.ConfirmDialog
import com.fangshen.manual.ui.theme.FangShenTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WidgetDoseActivity : ComponentActivity() {
    private val model by viewModels<WidgetDoseModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val name = intent.getStringExtra("name")
        val version = intent.data?.lastPathSegment
        if (name.isNullOrEmpty() || version.isNullOrEmpty()) {
            finish()
            return
        }
        model.start(name, version)
        setContent {
            val message by model.message.collectAsStateWithLifecycle()
            val repeat by model.repeat.collectAsStateWithLifecycle()
            message?.let {
                LaunchedEffect(it) {
                    Toast.makeText(applicationContext, it, Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            repeat?.let { previous ->
                val app = application as FangShenApplication
                val settings = app.contentRepository.settings
                FangShenTheme(settings.themeMode, settings.visualMode, settings.interfaceStyle) {
                    ConfirmDialog(
                        title = "确认再次记录？",
                        message = "处方「$name」已于 ${formatEventTime(previous.recordedAt)} 记录，距今不足 5 分钟。是否再记一组？",
                        confirmText = "再次记录",
                        onConfirm = { model.confirm(name, version) },
                        onDismiss = { finish() },
                    )
                }
            }
        }
    }
}

class WidgetDoseModel(application: Application, private val saved: SavedStateHandle) : AndroidViewModel(application) {
    private val app = application as FangShenApplication
    val message = MutableStateFlow<String?>(null)
    val repeat = MutableStateFlow<RecentPrescription?>(null)
    private var started = false

    fun start(name: String, version: String) {
        if (started) return
        started = true
        // 进程重建时不重放已经发起过的记录操作。
        if (saved.get<Boolean>("started") == true) {
            message.value = "请打开应用核对最近的服药记录"
            return
        }
        saved["started"] = true
        record(name, version, null)
    }

    fun confirm(name: String, version: String) {
        val previous = repeat.value ?: return
        repeat.value = null
        record(name, version, previous.previousBatch)
    }

    private fun record(name: String, version: String, confirmed: String?) {
        viewModelScope.launch {
            try {
                message.value = withContext(Dispatchers.IO) {
                    if (app.startup.first { it != FangShenApplication.Startup.LOADING } != FangShenApplication.Startup.READY) {
                        return@withContext "无法读取数据，请打开应用重试"
                    }
                    val rx = PrescriptionRepository(app).widgetPlan(name, app.drugRepository.drugs.first())
                    if (rx == null || rx.version != version) {
                        refreshWidgets(app)
                        return@withContext "处方已变化或不可用，未记录，请重新核对"
                    }
                    val now = System.currentTimeMillis()
                    val entries = rx.plan.entries.map { it.copy(eventTime = now, createdAt = now, updatedAt = now) }
                    app.entryRepository.recordDoses(entries, name, confirmed)
                    "已记录「${rx.title}」共 ${entries.size} 条"
                }
            } catch (e: RecentPrescription) {
                repeat.value = e
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message.value = "记录失败，请在应用中核对"
            }
        }
    }
}
