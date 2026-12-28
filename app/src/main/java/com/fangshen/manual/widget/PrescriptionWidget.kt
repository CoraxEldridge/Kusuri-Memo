package com.fangshen.manual.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.fangshen.manual.FangShenApplication
import com.fangshen.manual.MainActivity
import com.fangshen.manual.R
import com.fangshen.manual.data.PrescriptionRepository
import com.fangshen.manual.data.lastPrescriptionUses
import com.fangshen.manual.model.DrugInfo
import com.fangshen.manual.model.parsePrescription
import com.fangshen.manual.ui.prescription.PrescriptionDosePlan
import com.fangshen.manual.ui.prescription.buildPrescriptionDosePlan
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val NEXT = "com.kusuri.memo.widget.NEXT"
private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
private val renderLock = Mutex()

internal data class WidgetPlan(val title: String, val version: String, val plan: PrescriptionDosePlan)

// 桌面可能保留旧行。将按钮绑定到当时的处方内容和解析出的实际药物、剂量、途径。
internal fun PrescriptionRepository.widgetPlan(name: String, catalog: List<DrugInfo>): WidgetPlan? {
    val raw = read(name) ?: return null
    val parsed = runCatching { parsePrescription(raw) }.getOrNull() ?: return null
    val plan = buildPrescriptionDosePlan(parsed, catalog, 0L)
    if (plan.entries.isEmpty() || plan.missingDrugs.isNotEmpty() || plan.invalidDoses.isNotEmpty()) return null
    val content = name + "\u0000" + raw + "\u0000" + plan.entries.joinToString {
        "${it.drugId}:${it.doseAmount}:${it.doseUnit}:${it.route}"
    }
    val digest = MessageDigest.getInstance("SHA-256").digest(content.toByteArray())
    val version = android.util.Base64.encodeToString(digest, android.util.Base64.NO_WRAP or android.util.Base64.URL_SAFE)
    return WidgetPlan(parsed.name.ifBlank { name }, version, plan)
}

class PrescriptionWidget4x1 : PrescriptionWidget()
class PrescriptionWidget4x2 : PrescriptionWidget()

open class PrescriptionWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as FangShenApplication
        val prefs = app.getSharedPreferences("widget_pages", Context.MODE_PRIVATE)
        when (intent.action) {
            AppWidgetManager.ACTION_APPWIDGET_DELETED -> {
                prefs.edit().remove(intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1).toString()).apply()
                return
            }
            NEXT -> prefs.edit().putInt(intent.getIntExtra("widget", -1).toString(), intent.getIntExtra("page", 0)).apply()
            AppWidgetManager.ACTION_APPWIDGET_UPDATE, AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED,
            AppWidgetManager.ACTION_APPWIDGET_ENABLED, AppWidgetManager.ACTION_APPWIDGET_RESTORED -> Unit
            else -> return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8000) {
                    if (app.startup.first { it != FangShenApplication.Startup.LOADING } == FangShenApplication.Startup.READY) {
                        refreshWidgets(app)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}

internal fun observeWidgets(app: FangShenApplication, scope: CoroutineScope) {
    scope.launch {
        combine(app.jsonDataStore.state, PrescriptionRepository.revision) { _, _ -> Unit }
            .conflate().collect { refreshWidgets(app) }
    }
}

internal suspend fun refreshWidgets(app: FangShenApplication) = withContext(Dispatchers.IO) {
    try {
        renderLock.withLock {
            val manager = AppWidgetManager.getInstance(app)
            val widgets = listOf(
                PrescriptionWidget::class.java to 2,
                PrescriptionWidget4x1::class.java to 1,
                PrescriptionWidget4x2::class.java to 2,
            ).flatMap { (provider, rows) ->
                manager.getAppWidgetIds(ComponentName(app, provider)).map { it to rows }
            }
            if (widgets.isEmpty()) return@withLock
            val data = app.jsonDataStore.snapshot()
            val repo = PrescriptionRepository(app)
            val names = repo.listFiles().map(repo::displayName)
                .sortedByDescending { it in data.settings.pinnedPrescriptions }
            val last = data.lastPrescriptionUses()
            val catalog = app.drugRepository.drugs.first()
            val formatter = SimpleDateFormat("MM/dd HH:mm", Locale.getDefault())
            val prefs = app.getSharedPreferences("widget_pages", Context.MODE_PRIVATE)
            val open = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), FLAGS)
            val plans = mutableMapOf<String, WidgetPlan?>()
            for ((id, rows) in widgets) {
                val count = rows * 3
                val pages = ((names.size + count - 1) / count).coerceAtLeast(1)
                val page = prefs.getInt(id.toString(), 0).coerceIn(0, pages - 1)
                val visible = names.drop(page * count).take(count)
                val columns = if (visible.size == 4) 2 else visible.size.coerceIn(1, 3)
                val views = RemoteViews(app.packageName, R.layout.prescription_widget)
                views.setViewVisibility(R.id.widget_empty, if (names.isEmpty()) View.VISIBLE else View.GONE)
                views.setViewVisibility(R.id.widget_rows, if (names.isEmpty()) View.GONE else View.VISIBLE)
                views.setTextViewText(R.id.widget_empty, "暂无处方，点击打开应用添加")
                views.setOnClickPendingIntent(R.id.widget_empty, open)
                views.setViewVisibility(R.id.widget_next, if (pages > 1) View.VISIBLE else View.GONE)
                if (pages > 1) {
                    val next = Intent(app, PrescriptionWidget::class.java).setAction(NEXT)
                        .putExtra("widget", id).putExtra("page", (page + 1) % pages)
                    val counter = "${page + 1}/$pages"
                    views.setTextViewText(R.id.widget_next, "$counter\n›")
                    views.setContentDescription(R.id.widget_next, "下一页，当前 $counter")
                    views.setOnClickPendingIntent(R.id.widget_next, PendingIntent.getBroadcast(app, id, next, FLAGS))
                }
                views.removeAllViews(R.id.widget_first)
                views.removeAllViews(R.id.widget_second)
                views.setViewVisibility(R.id.widget_second, if (visible.size > columns) View.VISIBLE else View.GONE)
                for ((index, name) in visible.withIndex()) {
                    if (name !in plans) plans[name] = repo.widgetPlan(name, catalog)
                    val rx = plans[name]
                    val cell = RemoteViews(app.packageName, R.layout.prescription_widget_cell)
                    val time = last[name]?.let { formatter.format(Date(it.createdAt)) }
                    val title = if (rx == null || rx.title == name) name else "$name · ${rx.title}"
                    val subtitle = when {
                        rx == null -> "检查处方"
                        time == null -> "尚未记录"
                        columns == 3 -> time
                        else -> "上次 $time"
                    }
                    cell.setTextViewText(R.id.widget_name, title)
                    cell.setTextViewText(R.id.widget_last, subtitle)
                    val action = if (rx == null) "打开应用检查" else "点击记录服药"
                    cell.setContentDescription(R.id.widget_record, "$title，$subtitle，$action")
                    val click = if (rx == null) open else {
                        val intent = Intent(app, WidgetDoseActivity::class.java)
                            .setData(Uri.parse("kusuri-widget://record/${rx.version}"))
                            .putExtra("name", name)
                        PendingIntent.getActivity(app, 0, intent, FLAGS)
                    }
                    cell.setOnClickPendingIntent(R.id.widget_record, click)
                    views.addView(if (index < columns) R.id.widget_first else R.id.widget_second, cell)
                }
                manager.updateAppWidget(id, views)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.w("PrescriptionWidget", "无法刷新桌面组件", e)
    }
}
