package com.fangshen.manual.ui.home

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.ViewModel
import com.fangshen.manual.FangShenApplication
import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.data.LedgerResult
import com.fangshen.manual.data.LedgerConflict
import com.fangshen.manual.ui.entry.DoseDraft
import com.fangshen.manual.core.Drink
import com.fangshen.manual.core.isEthanol
import com.fangshen.manual.model.DoseUnit
import com.fangshen.manual.model.Route
import com.fangshen.manual.model.effectiveRoutes
import java.math.BigDecimal
import com.fangshen.manual.model.DrugInfo
import com.fangshen.manual.model.drugId
import com.fangshen.manual.engine.DrugDoseInfo
import com.fangshen.manual.engine.EffectEngine
import com.fangshen.manual.engine.InteractionEngine
import com.fangshen.manual.model.AlertRule
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.distinctUntilChangedBy
import com.fangshen.manual.core.pickerDay
import com.fangshen.manual.core.formatDayLabel
import com.fangshen.manual.core.convertDose
import com.fangshen.manual.core.doseIn
import com.fangshen.manual.core.formatDoseBD

internal fun groupTimeline(records: List<EntryEntity>, now: Long): Map<String, List<EntryEntity>> =
    records.asSequence().filterNot { it.type == "SCHEDULE" }.groupBy { formatDayLabel(it.eventTime, now) }

data class HomeUiState(
    val entries: List<EntryEntity> = emptyList(),
    val activeDoseDrugs: List<DrugInfo> = emptyList(),
    val chartDoses: Map<String, List<DosePoint>> = emptyMap(),
    val drugIndex: Map<String, DrugInfo> = emptyMap(),
    val drugs: List<DrugInfo> = emptyList(),
    val effectResult: EffectEngine.Result = EffectEngine.Result(emptyList(), emptyList()),
    val interactions: List<InteractionEngine.Warning> = emptyList(),
    val now: Long = System.currentTimeMillis(),
) {
    val activeEffects: List<EffectEngine.EffectGroup> get() = effectResult.groups
}

/**
 * 服药抽屉里的一条待服用项目。
 * - [tablets] > 0：按片计数（点击药物卡片服用一片）。
 * - [customAmount] != null：长按弹出的对话框里手动输入的剂量。
 */
data class QueueItem(
    val id: Long,
    val drugId: String,
    val tablets: Int = 0,
    val customAmount: BigDecimal? = null,
    /** 自定义途径；短按默认取药物首发途径 */
    val route: Route? = null,
    /** 长按自定义的单位 */
    val customUnit: DoseUnit? = null,
    val drink: Drink? = null,
) {
    fun amount(drug: DrugInfo) = customAmount ?: drug.tabletDose?.multiply(tablets.toBigDecimal())
    fun toDraft(drug: DrugInfo) = DoseDraft(
        amount(drug)?.let(::formatDoseBD).orEmpty(),
        customUnit ?: drug.doseUnit,
        route ?: drug.effectiveRoutes().first(),
        drink,
    )
}

class HomeViewModel(
    application: Application,
    entries: kotlinx.coroutines.flow.Flow<List<EntryEntity>>,
    drugs: kotlinx.coroutines.flow.Flow<List<DrugInfo>>,
    alertRules: kotlinx.coroutines.flow.Flow<List<AlertRule>>,
    profileFlags: kotlinx.coroutines.flow.Flow<Set<String>>,
    profileValues: kotlinx.coroutines.flow.Flow<Map<String, String>>,
) : AndroidViewModel(application) {

    var saving by androidx.compose.runtime.mutableStateOf(false)
        private set
    var queueError by androidx.compose.runtime.mutableStateOf<String?>(null)
        private set

    /** 服药抽屉中的待服用列表（仅存在于内存，确认服用前不会写入台账） */
    val doseQueue: SnapshotStateList<QueueItem> = mutableStateListOf()

    private var queueIdSeq = 0L
    var recordTime by androidx.compose.runtime.mutableStateOf<Long?>(null)
        private set

    fun selectRecordTime(time: Long?) {
        if (saving) return
        recordTime = time
        queueError = null
    }

    fun toggleFavorite(id: String) {
        getApplication<FangShenApplication>().contentRepository.updateSettings { settings ->
            val favorites = settings.favoriteDrugs
            settings.copy(favoriteDrugs = if (id in favorites) favorites - id else favorites + id)
        }
    }

    fun adjustTablets(item: QueueItem, delta: Int) {
        if (saving || item.customAmount != null || item.tablets + delta < 1) return
        val index = doseQueue.indexOf(item)
        if (index >= 0) doseQueue[index] = item.copy(tablets = item.tablets + delta)
    }

    fun replaceDose(item: QueueItem, draft: DoseDraft) {
        if (saving) return
        val amount = draft.amount ?: return
        val index = doseQueue.indexOf(item)
        if (index >= 0) {
            doseQueue[index] = item.copy(tablets = 0, customAmount = amount, customUnit = draft.unit,
                route = draft.route, drink = draft.drink)
            queueError = null
        }
    }

    private val profileBundle = combine(alertRules, profileFlags, profileValues) { rules, flags, prof ->
        Triple(rules, flags, prof)
    }

    private val whileActive = SharingStarted.WhileSubscribed(replayExpirationMillis = 0)
    private val sortedEntries = entries.shareIn(viewModelScope, whileActive, replay = 1)

    // 仅在台账或药库更改时换算历史剂量并准备代谢物。显示单位不参与引擎计算。
    private val history = combine(sortedEntries, drugs) { records, catalog ->
        val index = catalog.associateBy { it.id }
        val doses = records.mapNotNull { entry ->
            if (entry.type != "DOSE") return@mapNotNull null
            val drug = index[entry.drugId] ?: return@mapNotNull null
            val amount = entry.doseIn(drug.doseUnit) ?: return@mapNotNull null
            DrugDoseInfo(drug, amount, entry.eventTime, Route.fromName(entry.route))
        }
        val metabolites = doses.flatMap { dose ->
            dose.drug.activeMetabolites.mapNotNull { meta ->
                val target = index[meta.drugId()] ?: return@mapNotNull null
                val delay = meta.formationDelayHours ?: dose.drug.halfLifeHours.coerceIn(0.25, 24.0) * 0.25
                val time = dose.time + (delay * 3_600_000.0).toLong()
                val amount = dose.amount.convertDose(dose.drug.doseUnit, target.doseUnit).toDouble() *
                    (meta.fmPct / 100.0) * meta.potency
                if (!amount.isFinite() || amount <= 0) return@mapNotNull null
                val rounded = amount.toBigDecimal().setScale(3, java.math.RoundingMode.HALF_UP)
                if (rounded.signum() == 0) return@mapNotNull null
                DrugDoseInfo(target, rounded, time, target.route) to dose.time
            }
        }
        val initial = HomeUiState(entries = records, drugs = catalog, drugIndex = index)
        Triple(initial, doses, metabolites)
    }

    private val clock = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000L)
        }
    }.shareIn(viewModelScope, whileActive, replay = 1)

    // 时间线和推演共用已排序的记录。入账、删除、撤销无需等待效应计算完成。
    val timeline = combine(sortedEntries, clock.distinctUntilChangedBy { pickerDay(it) }) { records, now ->
        groupTimeline(records, now)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyMap())

    private val calculations = combine(history, profileBundle, clock) { (initial, doses, metabolites), (rules, flags, prof), _ ->
        val now = System.currentTimeMillis()
        val current = doses.filter { it.time <= now }
        val projected = metabolites.mapNotNull { (dose, originalTime) -> dose.takeIf { originalTime <= now } }
        val result = EffectEngine.compute(
            current + projected.filter { it.time <= now }, now, alertRules = rules, profileFlags = flags,
            profileSex = prof["sex"], profileWeightKg = prof["weightKg"]?.toIntOrNull(),
        )
        val activeIds = initial.entries.asSequence()
            .filter { it.type == "DOSE" && it.eventTime <= now }
            .mapNotNull { entry ->
                val drug = initial.drugIndex[entry.drugId] ?: return@mapNotNull null
                drug.id.takeIf { now - entry.eventTime <= drug.halfLifeHours * 5 * 3_600_000L }
            }.toSet()
        initial.copy(
            activeDoseDrugs = initial.drugs.filter { it.id in activeIds },
            chartDoses = (current + projected).groupBy(
                { it.drug.id }, { DosePoint(it.amount, it.time, it.route ?: it.drug.route) },
            ),
            effectResult = result,
            interactions = InteractionEngine.check(result.activeDrugs),
            now = now,
        )
    }.flowOn(Dispatchers.Default)

    val uiState = calculations.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), HomeUiState())

    /** 点击药物卡片：服用一片（无单片剂量的药物请改用 [addCustomDose]） */
    fun takeTablet(drug: DrugInfo) {
        if (saving) return
        queueError = null
        val existing = doseQueue.firstOrNull { it.drugId == drug.id && it.customAmount == null }
        if (existing != null) {
            doseQueue[doseQueue.indexOf(existing)] = existing.copy(tablets = existing.tablets + 1)
        } else {
            doseQueue.add(QueueItem(id = ++queueIdSeq, drugId = drug.id, tablets = 1))
        }
    }

    /** 长按药物卡片（或无单片剂量的药物短按）：手动输入剂量加入待服用列表 */
    fun addCustomDose(drug: DrugInfo, draft: DoseDraft) {
        if (saving) return
        val amount = draft.amount ?: return
        queueError = null
        doseQueue.add(QueueItem(id = ++queueIdSeq, drugId = drug.id, customAmount = amount,
            customUnit = draft.unit, route = draft.route, drink = draft.drink))
    }

    fun removeQueueItem(item: QueueItem) {
        if (!saving) {
            doseQueue.remove(item)
            if (doseQueue.isEmpty()) recordTime = null
            queueError = null
        }
    }

    fun clearQueue() {
        if (saving) return
        doseQueue.clear()
        selectRecordTime(null)
    }

    // 快捷饮酒独立入账，保留尚未确认的待服用药物和时间。
    fun recordDrink(drink: Drink, time: Long?, onDone: (LedgerResult) -> Unit) {
        if (saving) return
        val grams = drink.grams ?: return
        val ethanol = uiState.value.drugs.firstOrNull { it.isEthanol }
            ?: return onDone(LedgerResult("暂时无法读取乙醇信息，请稍后重试"))
        val now = System.currentTimeMillis()
        if (time != null && time > now) return onDone(LedgerResult("饮酒时间不能晚于现在"))
        val entry = EntryEntity(
            type = "DOSE", title = ethanol.name, content = drink.withNotes(),
            drugId = ethanol.id, doseAmount = formatDoseBD(grams), doseUnit = DoseUnit.G.name,
            route = Route.ORAL.name, attachmentUri = null, durationMs = null,
            eventTime = time ?: now, createdAt = now, updatedAt = now,
        )
        saving = true
        viewModelScope.launch {
            val result = try {
                val change = getApplication<FangShenApplication>().entryRepository.recordDoses(listOf(entry))
                LedgerResult("已记录饮酒 · ${drink.label}", change)
            } catch (_: java.io.IOException) {
                LedgerResult("保存失败，请检查存储空间")
            } finally {
                saving = false
            }
            onDone(result)
        }
    }

    /** 整组只写一次，失败时保留队列，等待用户核对或重试。 */
    fun confirmQueue(onDone: (LedgerResult) -> Unit) {
        if (saving || doseQueue.isEmpty()) return
        val queued = doseQueue.toList()
        val index = uiState.value.drugIndex
        val now = System.currentTimeMillis()
        val time = recordTime ?: now
        if (time > now) {
            queueError = "服药记录不能晚于当前时间"
            return
        }
        val records = queued.mapNotNull { item ->
            val drug = index[item.drugId] ?: return@mapNotNull null
            val amount = item.amount(drug)
            if (amount == null || amount.signum() <= 0) return@mapNotNull null
            EntryEntity(
                type = "DOSE", title = drug.name,
                content = item.drink?.withNotes() ?: item.customAmount?.let { "手动输入剂量" },
                drugId = drug.id, doseAmount = formatDoseBD(amount),
                doseUnit = (item.customUnit ?: drug.doseUnit).name,
                route = (item.route ?: drug.effectiveRoutes().first()).name,
                attachmentUri = null, durationMs = null, eventTime = time, notify = false,
                createdAt = now, updatedAt = now,
            )
        }
        if (records.size != queued.size) {
            doseQueue.removeAll { index[it.drugId] == null }
            queueError = "药物信息已变化，请核对待服用列表"
            return
        }
        saving = true
        queueError = null
        viewModelScope.launch {
            try {
                val change = getApplication<FangShenApplication>().entryRepository.recordDoses(records)
                doseQueue.removeAll(queued.toSet())
                recordTime = null
                onDone(LedgerResult("已记录 ${records.size} 条 · ${com.fangshen.manual.core.formatEventTime(time)}", change))
            } catch (_: java.io.IOException) {
                queueError = "保存失败，待服用列表已保留，请检查存储空间"
            } finally {
                saving = false
            }
        }
    }

    fun removeRecords(entries: List<EntryEntity>, feedback: (LedgerResult) -> Unit) {
        if (entries.isEmpty() || entries.any { it.type == "SCHEDULE" }) return
        viewModelScope.launch {
            val result = try {
                val change = getApplication<FangShenApplication>().entryRepository.removeRecords(entries)
                LedgerResult("已删除 ${entries.size} 条记录", change)
            } catch (_: LedgerConflict) {
                LedgerResult("记录已变化，未执行删除")
            } catch (_: java.io.IOException) {
                LedgerResult("删除失败，请检查存储空间")
            }
            feedback(result)
        }
    }

    companion object {
        fun provideFactory(app: Application): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val a = app as FangShenApplication
                return HomeViewModel(
                    application = app,
                    entries = a.entryRepository.entries,
                    drugs = a.drugRepository.drugs,
                    alertRules = a.alertRepository.rules,
                    profileFlags = a.profileRepository.disorderFlags,
                    profileValues = a.profileRepository.values,
                ) as T
            }
        }
    }
}
