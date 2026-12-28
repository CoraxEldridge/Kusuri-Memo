package com.fangshen.manual.ui.entry

import com.fangshen.manual.core.Drink
import com.fangshen.manual.core.drink
import com.fangshen.manual.core.isEthanol

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.ViewModel
import com.fangshen.manual.FangShenApplication
import com.fangshen.manual.alarm.AlarmScheduler
import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.engine.DrugDoseInfo
import com.fangshen.manual.core.doseIn
import com.fangshen.manual.core.positiveDose
import com.fangshen.manual.engine.EffectEngine
import com.fangshen.manual.engine.InteractionEngine
import com.fangshen.manual.model.DrugInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class EntryDetailViewModel(
    application: Application,
    private val entryId: Long,
    entries: kotlinx.coroutines.flow.Flow<List<EntryEntity>>,
) : AndroidViewModel(application) {

    val uiState = entries
        .map { list -> list.firstOrNull { it.id == entryId } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = null,
        )

    fun delete(onDone: () -> Unit) {
        val entry = uiState.value ?: return
        viewModelScope.launch {
            val app = getApplication<FangShenApplication>()
            app.entryRepository.delete(entry)
            if (entry.type == "SCHEDULE" && entry.notify) {
                AlarmScheduler.cancel(app, entry.id)
            }
            onDone()
        }
    }

    companion object {
        fun provideFactory(app: Application, entryId: Long): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val a = app as FangShenApplication
                    return EntryDetailViewModel(app, entryId, a.entryRepository.entries) as T
                }
                }
    }
}

data class EntryEditForm(
    val dose: DoseDraft? = null,
    val drug: DrugInfo? = null,
    val title: String = "",
    val content: String = "",
    val eventTime: Long = System.currentTimeMillis(),
    val notify: Boolean = false,
    val repeatDays: Int = 0,
    val attachmentUri: String? = null,
    val durationMs: Long? = null,
    val error: String? = null,
)

class EntryEditViewModel(
    application: Application,
    initialType: String,
    initialUri: String?,
    private val initialEntryId: Long,
    entries: kotlinx.coroutines.flow.Flow<List<EntryEntity>>,
) : AndroidViewModel(application) {

    private var originalEntry: EntryEntity? = null
    var type: String = initialType
        private set

    var form = MutableStateFlow(
        EntryEditForm(attachmentUri = initialUri, notify = initialType == "SCHEDULE"),
    )
        private set

    init {
        if (initialEntryId != 0L) {
            viewModelScope.launch {
                val app = getApplication<FangShenApplication>()
                val current = app.entryRepository.getById(initialEntryId)
                if (current == null) {
                    update { it.copy(error = "该记录已不存在，请返回列表") }
                    return@launch
                }
                current.let { entry ->
                    originalEntry = entry
                    val drug = if (entry.type == "DOSE") app.drugRepository.drugs.first()
                        .firstOrNull { it.id == entry.drugId } else null
                    type = entry.type
                    form.value = EntryEditForm(
                        dose = if (entry.type == "DOSE") DoseDraft.from(entry, drug) else null,
                        drug = drug,
                        title = entry.title,
                        content = if (entry.drink() != null) entry.content.orEmpty().substringAfter('\n', "")
                            else entry.content.orEmpty(),
                        eventTime = entry.eventTime,
                        notify = entry.notify,
                        repeatDays = entry.repeatDays,
                        attachmentUri = entry.attachmentUri,
                        durationMs = entry.durationMs,
                    )
                }
            }
        }
    }

    fun update(transform: (EntryEditForm) -> EntryEditForm) {
        form.value = transform(form.value)
    }

    private var saveJob: kotlinx.coroutines.Job? = null

    fun save(title: String, onDone: () -> Unit) {
        if (saveJob?.isActive == true) return
        val f = form.value
        if (type == "DOSE" && (f.dose?.amount == null || f.eventTime > System.currentTimeMillis())) {
            update { it.copy(error = "请填写有效剂量，服药时间不能晚于现在") }
            return
        }
        if (title.isBlank() && f.attachmentUri == null) {
            update { it.copy(error = "请填写标题") }
            return
        }
        saveJob = viewModelScope.launch {
            try {
                saveEntry(f, title, onDone)
            } catch (_: com.fangshen.manual.data.LedgerConflict) {
                update { it.copy(error = "记录已变化，请返回列表重新打开") }
            } catch (_: java.io.IOException) {
                update { it.copy(error = "保存失败，请检查存储空间") }
            }
        }
    }

    private suspend fun saveEntry(f: EntryEditForm, title: String, onDone: () -> Unit) {
        val app = getApplication<FangShenApplication>()
        val now = System.currentTimeMillis()
        if (initialEntryId == 0L) {
            val entry = EntryEntity(
                type = type,
                title = title.ifBlank { defaultTitle() },
                content = f.content.ifBlank { null },
                drugId = null,
                doseAmount = null,
                doseUnit = null,
                route = null,
                attachmentUri = f.attachmentUri,
                durationMs = f.durationMs,
                eventTime = f.eventTime,
                notify = f.notify,
                repeatDays = f.repeatDays,
                createdAt = now,
                updatedAt = now,
            )
            val id = app.entryRepository.insert(entry)
            if (type == "SCHEDULE" && f.notify) {
                AlarmScheduler.schedule(app, entry.copy(id = id))
            }
        } else {
            val existing = originalEntry ?: return
            val updated = existing.copy(
                doseAmount = f.dose?.amount?.let { com.fangshen.manual.core.formatDoseBD(it) } ?: existing.doseAmount,
                doseUnit = f.dose?.unit?.name ?: existing.doseUnit,
                route = f.dose?.route?.name ?: existing.route,
                title = title.ifBlank { defaultTitle() },
                content = f.dose?.drink?.withNotes(f.content) ?: f.content.ifBlank { null },
                attachmentUri = f.attachmentUri,
                durationMs = f.durationMs,
                eventTime = f.eventTime,
                notify = f.notify,
                repeatDays = f.repeatDays,
                updatedAt = now,
            )
            app.entryRepository.update(updated, expected = existing)
            if (type == "SCHEDULE") {
                if (updated.notify) AlarmScheduler.schedule(app, updated)
                else AlarmScheduler.cancel(app, updated.id)
            }
        }
        onDone()
    }

    private fun defaultTitle(): String = when (type) {
        "NOTE" -> "笔记"
        "PHOTO" -> "照片"
        "VOICE" -> "语音"
        "FILE" -> "文件"
        "SCHEDULE" -> "日程"
        else -> "条目"
    }

    fun setDuration(ms: Long) {
        update { it.copy(durationMs = ms) }
    }

    companion object {
        fun provideFactory(
            app: Application,
            type: String,
            uri: String?,
            entryId: Long,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val a = app as FangShenApplication
                return EntryEditViewModel(app, type, uri, entryId, a.entryRepository.entries) as T
            }
            }
    }
}

class DoseRecordViewModel(
    application: Application,
    val initialDrugId: String?,
    drugs: kotlinx.coroutines.flow.Flow<List<DrugInfo>>,
    entries: kotlinx.coroutines.flow.Flow<List<EntryEntity>>,
) : AndroidViewModel(application) {

    data class UiState(
        val drugs: List<DrugInfo> = emptyList(),
        val selectedDrugId: String? = null,
        val amountText: String = "",
        val drink: Drink = Drink(),
        val routeName: String = "ORAL",
        val eventTime: Long = System.currentTimeMillis(),
        val warnings: List<InteractionEngine.Warning> = emptyList(),
        val error: String? = null,
    )

    private val selectedDrugId = MutableStateFlow(initialDrugId)
    private val doseInput = MutableStateFlow("" to Drink())
    private val routeName = MutableStateFlow("ORAL")
    private val eventTime = MutableStateFlow(System.currentTimeMillis())
    private val error = MutableStateFlow<String?>(null)

    private val active = combine(drugs, entries) { drugList, entryList ->
        val now = System.currentTimeMillis()
        val index = drugList.associateBy { it.id }
        val doses = entryList.mapNotNull { entry ->
            if (entry.type != "DOSE" || entry.eventTime > now) return@mapNotNull null
            val drug = index[entry.drugId] ?: return@mapNotNull null
            DrugDoseInfo(drug, entry.doseIn(drug.doseUnit) ?: return@mapNotNull null,
                entry.eventTime, com.fangshen.manual.model.Route.fromName(entry.route))
        }
        drugList to EffectEngine.compute(doses, now).activeDrugs
    }.flowOn(Dispatchers.Default)

    private val selection = combine(active, selectedDrugId) { (drugList, current), drugId ->
        val activeOther = current.filter { it.id != drugId }
        val newDrug = drugList.firstOrNull { it.id == drugId }
        val warnings = if (newDrug != null) {
            InteractionEngine.check((activeOther + newDrug).distinctBy { it.id })
        } else emptyList()
        Triple(drugList, drugId, warnings)
    }.flowOn(Dispatchers.Default)

    val uiState = combine(selection, doseInput, routeName, eventTime, error) {
        (drugList, drugId, warnings), amount, route, time, message ->
        UiState(
            drugs = drugList,
            selectedDrugId = drugId,
            amountText = amount.first,
            drink = amount.second,
            routeName = route,
            eventTime = time,
            warnings = warnings,
            error = message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = UiState(),
    )

    fun selectDrug(id: String) {
        if (selectedDrugId.value != id) {
            doseInput.value = "" to Drink()
            error.value = null
            selectedDrugId.value = id
        }
    }
    fun setDrink(value: Drink) { doseInput.value = "" to value }
    fun setAmount(text: String) { doseInput.value = text to Drink() }
    fun setRoute(name: String) { routeName.value = name }
    fun setTime(millis: Long) { eventTime.value = millis }

    private var saveJob: kotlinx.coroutines.Job? = null

    fun save(onDone: () -> Unit) {
        if (saveJob?.isActive == true) return
        val state = uiState.value
        val drug = state.drugs.firstOrNull { it.id == state.selectedDrugId }
        val beverage = state.drink.takeIf { drug?.isEthanol == true }
        val amount = if (beverage == null) positiveDose(state.amountText) else beverage.grams
        when {
            drug == null -> { error.value = "请选择药物"; return }
            amount == null || amount <= java.math.BigDecimal.ZERO ->
                { error.value = "请输入大于 0 的剂量"; return }
            else -> {
                saveJob = viewModelScope.launch {
                    val app = getApplication<FangShenApplication>()
                    val now = System.currentTimeMillis()
                    val entry = EntryEntity(
                        type = "DOSE",
                        title = drug.name,
                        content = beverage?.withNotes(),
                        drugId = drug.id,
                        doseAmount = amount.stripTrailingZeros().toPlainString(),
                        doseUnit = drug.doseUnit.name,
                        route = state.routeName,
                        attachmentUri = null,
                        durationMs = null,
                        eventTime = state.eventTime,
                        notify = false,
                        createdAt = now,
                        updatedAt = now,
                    )
                    try {
                        app.entryRepository.insert(entry)
                        onDone()
                    } catch (_: java.io.IOException) {
                        error.value = "保存失败，请检查存储空间"
                    }
                }
            }
        }
    }

    companion object {
        fun provideFactory(app: Application, drugId: String?): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val a = app as FangShenApplication
                    return DoseRecordViewModel(
                        app, drugId, a.drugRepository.drugs, a.entryRepository.entries,
                    ) as T
                }
                }
    }
}

class ScheduleListViewModel(
    application: Application,
    entries: kotlinx.coroutines.flow.Flow<List<EntryEntity>>,
) : AndroidViewModel(application) {

    val uiState = entries
        .map { list -> list.filter { it.type == "SCHEDULE" }.sortedBy { it.eventTime } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList(),
        )

    fun toggle(entry: EntryEntity, enabled: Boolean, onError: (String) -> Unit) {
        val app = getApplication<FangShenApplication>()
        viewModelScope.launch {
            val updated = entry.copy(notify = enabled, updatedAt = System.currentTimeMillis())
            try {
                app.entryRepository.update(updated, expected = entry)
                if (enabled) AlarmScheduler.schedule(app, updated) else AlarmScheduler.cancel(app, entry.id)
            } catch (_: com.fangshen.manual.data.LedgerConflict) {
                onError("日程有变化，请重试")
            } catch (_: java.io.IOException) {
                onError("保存失败，请检查存储空间")
            }
        }
    }

    fun delete(entry: EntryEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            val app = getApplication<FangShenApplication>()
            app.entryRepository.delete(entry)
            if (entry.notify) AlarmScheduler.cancel(app, entry.id)
            onDone()
        }
    }

    companion object {
        fun provideFactory(app: Application): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val a = app as FangShenApplication
                return ScheduleListViewModel(app, a.entryRepository.entries) as T
            }
            }
    }
}
