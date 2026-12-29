package com.fangshen.manual.data

import com.fangshen.manual.data.entity.CustomDrugEntity
import com.fangshen.manual.data.entity.CustomDrugNeuroEntity
import com.fangshen.manual.data.entity.CustomDrugRuleEntity
import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.data.entity.ProfileEntity
import com.fangshen.manual.model.AlertRule
import com.fangshen.manual.model.DrugCatalog
import com.fangshen.manual.model.DrugInfo
import com.fangshen.manual.model.toDrugInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn

/**
 * 药物仓库：合并用户自定义药物（JSON 存储）与内置药物（领域知识目录）。
 */
class DrugRepository(
    private val store: JsonDataStore,
) {
    /** 全部药物：自定义药物在前，内置药物按目录顺序随后 */
    val drugs: Flow<List<DrugInfo>> = store.state.map { it.drugs }.distinctUntilChanged().map { drugs ->
        val custom = drugs.map { dj ->
            dj.entity.toDrugInfo(
                rules = dj.rules,
                neuros = dj.neuros,
            )
        }
        custom + DrugCatalog.all
    }.flowOn(Dispatchers.Default)

    suspend fun customEntity(id: Long): CustomDrugEntity? =
        store.snapshot().drugs.firstOrNull { it.entity.id == id }?.entity

    suspend fun saveDrug(
        entity: CustomDrugEntity,
        rules: List<CustomDrugRuleEntity>,
        neuros: List<CustomDrugNeuroEntity>,
    ): Long = store.write {
        val id = if (entity.id == 0L) nextDrugId(it) else entity.id
        val others = it.drugs.filter { d -> d.entity.id != id }
        val drugJson = DrugJson(
            entity = entity.copy(id = id),
            rules = rules.map { r -> r.copy(drugId = id, id = 0L) },
            neuros = neuros.map { n -> n.copy(drugId = id, id = 0L) },
        )
        it.copy(drugs = others + drugJson) to id
    }

    suspend fun deleteDrug(entity: CustomDrugEntity) = store.write {
        it.copy(
            drugs = it.drugs.filter { d -> d.entity.id != entity.id },
            settings = it.settings.copy(favoriteDrugs = it.settings.favoriteDrugs - "custom:${entity.id}"),
        ) to Unit
    }

    suspend fun loadRules(id: Long): List<CustomDrugRuleEntity> =
        store.snapshot().drugs.firstOrNull { it.entity.id == id }?.rules ?: emptyList()

    suspend fun loadNeuros(id: Long): List<CustomDrugNeuroEntity> =
        store.snapshot().drugs.firstOrNull { it.entity.id == id }?.neuros ?: emptyList()

    private fun nextDrugId(data: JsonData): Long =
        maxOf(data.drugs.maxOfOrNull { it.entity.id } ?: 0L,
            data.entries.maxOfOrNull { it.drugId?.removePrefix("custom:")?.toLongOrNull() ?: 0L } ?: 0L) + 1L
}

class EntryRepository(private val store: JsonDataStore) {

    val entries: Flow<List<EntryEntity>> = store.state.map { it.entries }.distinctUntilChanged()
        .map { it.sortedByDescending { entry -> entry.eventTime } }.flowOn(Dispatchers.Default)

    suspend fun getById(id: Long): EntryEntity? =
        store.snapshot().entries.firstOrNull { it.id == id }

    suspend fun insert(entry: EntryEntity): Long = store.write {
        val id = if (entry.id == 0L) (it.entries.maxOfOrNull { e -> e.id } ?: 0L) + 1L else entry.id
        it.copy(entries = it.entries + entry.copy(id = id)) to id
    }

    /** 手动确认和处方共用同一事务，重复检查和写入之间不会插入另一批记录。 */
    suspend fun recordDoses(
        entries: List<EntryEntity>,
        prescription: String? = null,
        confirmedBatch: String? = null,
    ): LedgerChange = store.write { data ->
        require(entries.isNotEmpty() && entries.all { it.id == 0L && it.type == "DOSE" })
        if (prescription != null) {
            val previous = data.lastPrescriptionUses()[prescription]
            if (previous != null && entries.first().createdAt - previous.createdAt in 0 until REPEAT_WINDOW_MS) {
                val batch = data.doseOrigins.getValue(previous.id).batchId
                if (batch != confirmedBatch) throw RecentPrescription(batch, previous.createdAt)
            }
        }
        val origin = DoseOrigin(java.util.UUID.randomUUID().toString(), prescription)
        var nextId = (data.entries.maxOfOrNull { it.id } ?: 0L) + 1L
        val inserted = entries.map { it.copy(id = nextId++) }
        val origins = inserted.associate { it.id to origin }
        data.copy(entries = data.entries + inserted, doseOrigins = data.doseOrigins + origins) to
            LedgerChange(inserted, origins, added = true)
    }

    suspend fun removeRecords(expected: List<EntryEntity>): LedgerChange = store.write { it.removing(expected) }

    suspend fun undo(change: LedgerChange) = store.write { it.reversing(change) to Unit }

    suspend fun update(entry: EntryEntity, expected: EntryEntity? = null) = store.write {
        if (expected != null && (entry.id != expected.id || expected !in it.entries)) throw LedgerConflict()
        it.copy(entries = it.entries.map { e -> if (e.id == entry.id) entry else e }) to Unit
    }

    suspend fun delete(entry: EntryEntity) = store.write {
        it.removing(listOf(entry)).first to Unit
    }

    suspend fun deleteAll() = store.write {
        it.copy(entries = emptyList(), doseOrigins = emptyMap()) to Unit
    }

    suspend fun upcomingSchedules(from: Long): List<EntryEntity> =
        store.snapshot().entries.filter {
            it.type == "SCHEDULE" && it.notify && (it.eventTime > from || it.repeatDays > 0)
        }
}

class ProfileRepository(private val store: JsonDataStore) {

    fun currentValues(): Map<String, String> = store.snapshot().profile.associate { it.key to it.valueText }

    val values: Flow<Map<String, String>> = store.state.map { it.profile }.distinctUntilChanged().map { profile ->
        profile.associate { e -> e.key to e.valueText }
    }

    /** 当前画像命中的类别与具体条目名集合（供预警规则匹配） */
    val disorderFlags: Flow<Set<String>> = values.map { map ->
        com.fangshen.manual.ui.profile.disorderFlags(map["disorders"])
    }

    suspend fun put(key: String, value: String) = putAll(mapOf(key to value))

    suspend fun putAll(values: Map<String, String>) = store.write { data ->
        val others = data.profile.filterNot { it.key in values }
        val now = System.currentTimeMillis()
        data.copy(profile = others + values.map { (key, value) -> ProfileEntity(key, value, now) }) to Unit
    }

    suspend fun clear() = store.write {
        it.copy(profile = emptyList()) to Unit
    }
}

/** 预警规则仓库：联用/画像规则的增删改查 */
class AlertRepository(private val store: JsonDataStore) {

    val rules: Flow<List<AlertRule>> = store.state.map { it.alerts }.distinctUntilChanged().map { alerts ->
        alerts.filter { it.name.isNotEmpty() }.sortedByDescending { it.id }
    }

    suspend fun add(
        name: String, drug: String, withDrug: String?, withProfile: String?, effect: String, weight: Int,
        conditionSex: String? = null, conditionWeightMin: Int? = null, conditionWeightMax: Int? = null,
    ) = store.write {
        val id = (it.alerts.maxOfOrNull { r -> r.id } ?: 0L) + 1L
        val rule = AlertRule(
            id = id, name = name, enabled = true,
            drug = drug, withDrug = withDrug, withProfile = withProfile,
            effect = effect, weight = weight,
            conditionSex = conditionSex, conditionWeightMin = conditionWeightMin,
            conditionWeightMax = conditionWeightMax,
        )
        it.copy(alerts = it.alerts + rule) to id
    }

    suspend fun update(rule: AlertRule) = store.write {
        val others = it.alerts.filter { r -> r.id != rule.id }
        it.copy(alerts = others + rule) to Unit
    }

    suspend fun toggle(rule: AlertRule) = store.write {
        val updated = rule.copy(enabled = !rule.enabled)
        it.copy(alerts = it.alerts.map { r -> if (r.id == rule.id) updated else r }) to Unit
    }

    suspend fun delete(rule: AlertRule) = store.write {
        it.copy(alerts = it.alerts.filter { r -> r.id != rule.id }) to Unit
    }
}

/**
 * 串行写：同一时刻只有一个写事务落盘，[block] 返回 (新数据, 结果)。
 */
suspend fun <T> JsonDataStore.write(
    block: (JsonData) -> Pair<JsonData, T>,
): T = withContext(Dispatchers.IO) { transaction(block) }
