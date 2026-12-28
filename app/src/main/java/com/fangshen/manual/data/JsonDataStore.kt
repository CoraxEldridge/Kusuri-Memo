package com.fangshen.manual.data

import android.content.Context
import com.fangshen.manual.model.AlertRule
import com.fangshen.manual.model.AppSettings
import com.fangshen.manual.model.CustomEffect
import com.fangshen.manual.model.CustomDoc
import com.fangshen.manual.model.CustomInteraction
import com.fangshen.manual.model.CustomPack
import com.fangshen.manual.model.parseCustomEffect
import com.fangshen.manual.model.parseCustomInteraction
import com.fangshen.manual.model.parseCustomPack
import com.fangshen.manual.model.parseSettings
import com.fangshen.manual.model.toJson
import com.fangshen.manual.data.entity.CustomDrugEntity
import com.fangshen.manual.data.entity.CustomDrugNeuroEntity
import com.fangshen.manual.data.entity.CustomDrugRuleEntity
import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.data.entity.ProfileEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import com.fangshen.manual.core.positiveDose
import com.fangshen.manual.model.DoseUnit
import com.fangshen.manual.model.DrugCatalog
import com.fangshen.manual.model.EntryType
import com.fangshen.manual.model.Route
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 导出数据文件中的自定义药物：实体 + 关联的效应线与神经递质权重 */
data class DrugJson(
    val entity: CustomDrugEntity,
    val rules: List<CustomDrugRuleEntity>,
    val neuros: List<CustomDrugNeuroEntity>,
)

/**
 * 应用的全部数据：服药记录、个人画像、自定义药物。
 * 持久化为 JSON 文件，存放在应用外部私有目录（无需存储权限，卸载即清除）。
 */
data class JsonData(
    val entries: List<EntryEntity> = emptyList(),
    val doseOrigins: Map<Long, DoseOrigin> = emptyMap(),
    val profile: List<ProfileEntity> = emptyList(),
    val drugs: List<DrugJson> = emptyList(),
    val alerts: List<AlertRule> = emptyList(),
    // —— v4 用户内容 ——
    val customEffects: List<CustomEffect> = emptyList(),
    val customPacks: List<CustomPack> = emptyList(),
    val customInteractions: List<CustomInteraction> = emptyList(),
    // —— v5 用户自建文档 ——
    val customDocs: List<CustomDoc> = emptyList(),
    val settings: AppSettings = AppSettings(),
)

/**
 * JSON 数据存储：单一文件 [FILE_NAME]，位于 getExternalFilesDir/fangshen/。
 * 读写均在调用方协程中完成；[state] 变更即通知所有观察者。
 */
class JsonDataStore internal constructor(
    internal val dir: File,
) {
    constructor(context: Context) : this(
        (context.getExternalFilesDir(null) ?: context.filesDir)
            .let { File(it, "fangshen") }
            .apply { mkdirs() },
    )

    private val file = File(dir, FILE_NAME)

    var recoveredFromBackup = false
        private set

    private val _state = MutableStateFlow(load())

    /** 当前数据快照（同时是唯一的变更通知源） */
    val state: StateFlow<JsonData> = _state.asStateFlow()

    fun snapshot(): JsonData = _state.value

    /** 写入中断时保留上一份可读文件，解析失败不得默认为空台账。 */
    private fun load(): JsonData {
        if (dir.resolve(".pending-import").exists()) recoverImport()
        val previous = File(dir, "data.json.previous")
        fun read(source: File): JsonData {
            val root = JSONObject(source.readText())
            require(root.optJSONArray("entries") != null && root.optJSONArray("profile") != null &&
                root.optJSONArray("customDrugs") != null)
            return parseJson(root)
        }
        if (!file.exists() && !previous.exists()) return JsonData()
        return try {
            read(file)
        } catch (failure: Exception) {
            if (failure is IOException && file.exists()) throw failure
            if (!previous.exists()) throw failure
            val recovered = read(previous)
            if (file.exists() && !file.renameTo(File(dir, "damaged-${System.currentTimeMillis()}.json"))) {
                throw IOException("无法保留损坏的台账", failure)
            }
            if (!previous.renameTo(file)) throw IOException("无法恢复台账", failure)
            recoveredFromBackup = true
            recovered
        }
    }

    private fun replace(target: File, text: String) {
        val tmp = File(dir, target.name + ".tmp")
        val previous = File(dir, target.name + ".previous")
        tmp.outputStream().use { stream ->
            stream.write(text.toByteArray(Charsets.UTF_8))
            stream.fd.sync()
        }
        if (target.exists()) {
            if (previous.exists() && !previous.delete()) throw IOException("无法更新备份")
            if (!target.renameTo(previous)) throw IOException("无法备份原文件")
        }
        if (!tmp.renameTo(target)) {
            previous.renameTo(target)
            throw IOException("无法写入本地数据")
        }
    }

    private fun save(data: JsonData) {
        replace(file, toJsonString(data))
        _state.value = data
    }

    @Synchronized
    internal fun <T> transaction(block: (JsonData) -> Pair<JsonData, T>): T {
        val (next, result) = block(snapshot())
        save(next)
        return result
    }

    @Synchronized
    fun importJsonString(raw: String): JsonData = importData(decodeImportJson(raw))

    @Synchronized
    internal fun importData(
        data: JsonData,
        documents: File? = null,
        merge: Boolean = false,
    ): JsonData = synchronized(documentLock) {
        val next = if (merge) snapshot().mergedWith(data) else data
        val backup = dir.resolve("before-import.json")
        val oldFolder = if (backup.isFile) runCatching { snapshotFolder(backup.readText()) }.getOrNull() else null
        val json = JSONObject(exportJsonString())
        if (documents != null) {
            val folder = dir.resolve("snapshot-" + java.util.UUID.randomUUID())
            check(folder.mkdir())
            try {
                for (name in documentFolders.keys) {
                    val live = dir.resolve(name)
                    val existing = folder.resolve(name)
                    if (live.exists()) live.copyRecursively(existing) else check(existing.mkdir())
                }
                json.put("documentSnapshot", folder.name)
                replace(backup, json.toString())
            } catch (e: Exception) {
                folder.deleteRecursively()
                throw e
            }
            val pending = dir.resolve(".pending-import")
            check(pending.createNewFile())
            try {
                for ((name, suffix) in documentFolders) {
                    val live = dir.resolve(name)
                    if (!live.isDirectory) check(live.mkdir())
                    if (!merge) {
                        for (file in checkNotNull(live.listFiles())) {
                            if (file.isFile && file.name.endsWith(suffix)) check(file.delete())
                        }
                    }
                    val incoming = documents.resolve(name)
                    if (incoming.exists()) {
                        for (file in checkNotNull(incoming.listFiles())) {
                            val target = live.resolve(file.name)
                            if (file.isFile && file.name.endsWith(suffix) && !target.exists()) file.copyTo(target)
                        }
                    }
                }
                replace(file, toJsonString(next))
                check(pending.delete())
                _state.value = next
                PrescriptionRepository.revision.value++
                documentChanges.trySend(Unit)
            } catch (e: Exception) {
                recoverImport()
                throw e
            }
        } else {
            replace(backup, json.toString())
            save(next)
        }
        oldFolder?.deleteRecursively()
        dir.resolve("before-import.json.previous").delete()
        next
    }

    internal fun snapshotFolder(raw: String): File? {
        val name = JSONObject(raw).optString("documentSnapshot")
        if (name.isEmpty()) return null
        require(Regex("snapshot-[0-9a-f-]{36}").matches(name))
        return dir.resolve(name).also { folder ->
            require(documentFolders.keys.all { folder.resolve(it).isDirectory }) { "处方或报告快照已丢失" }
        }
    }

    // 只有在处方、报告与台账均写入成功后才移除标记。进程被中断时下次启动回滚。
    private fun recoverImport() {
        val raw = beforeImport()
        val original = checkNotNull(snapshotFolder(raw))
        for (name in documentFolders.keys) {
            val live = dir.resolve(name)
            check(live.deleteRecursively())
            original.resolve(name).copyRecursively(live)
        }
        replace(file, toJsonString(parseJson(JSONObject(raw))))
        check(dir.resolve(".pending-import").delete())
    }

    @Synchronized
    fun beforeImport(): String {
        val backup = File(dir, "before-import.json")
        val source = if (backup.exists()) backup else File(dir, "before-import.json.previous")
        require(source.isFile) { "还没有导入前的备份" }
        return source.readText()
    }

    @Synchronized
    internal fun previousSave(): JsonData {
        val previous = dir.resolve("data.json.previous")
        require(previous.isFile) { "还没有上次保存的自动备份" }
        return decodeImportJson(JSONObject(previous.readText()).put("app", EXPORT_APP_ID).toString())
    }

    /** 整份数据的 JSON 文本（含导出元信息，用于分享与复制） */
    fun exportJsonString(): String {
        val data = _state.value
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("app", EXPORT_APP_ID)
        root.put("note", "Kusuri Memo数据导出：服药记录 / 个人画像 / 自定义药物")
        root.put("entries", JSONArray(data.entries.map { it.toJson(data.doseOrigins[it.id]) }))
        root.put("profile", JSONArray(data.profile.map { it.toJson() }))
        root.put("customDrugs", JSONArray(data.drugs.map { it.toJson() }))
        root.put("alerts", JSONArray(data.alerts.map { it.toJson() }))
        root.put("customEffects", JSONArray(data.customEffects.map { it.toJson() }))
        root.put("customPacks", JSONArray(data.customPacks.map { it.toJson() }))
        root.put("customInteractions", JSONArray(data.customInteractions.map { it.toJson() }))
        root.put("customDocs", JSONArray(data.customDocs.map { customDocToJson(it) }))
        root.put("settings", data.settings.toJson())
        return root.toString(2)
    }

    /** 把导出文件写入外部私有目录的 [exportDir]，并返回文件 */
    fun writeExportCopy(): File {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
            .format(Date(System.currentTimeMillis()))
        val target = File(dir, "export/fangshen_$stamp.json")
        target.parentFile?.mkdirs()
        target.writeText(exportJsonString())
        return target
    }

    /** 首次升级：从旧的 Room 数据库迁移到 JSON（文件已存在则跳过） */
    suspend fun migrateFromRoomIfNeeded(database: () -> AppDatabase) {
        if (file.exists()) return
        val db = database()
        val entries = db.entryDao().allOnce()
        val profile = db.profileDao().allOnce()
        val rulesByDrug = db.customDrugRuleDao().allOnce().groupBy { it.drugId }
        val neurosByDrug = db.customDrugNeuroDao().allOnce().groupBy { it.drugId }
        val drugs = db.customDrugDao().allOnce().map { entity ->
            DrugJson(
                entity = entity,
                rules = rulesByDrug[entity.id].orEmpty(),
                neuros = neurosByDrug[entity.id].orEmpty(),
            )
        }
        save(JsonData(entries = entries, profile = profile, drugs = drugs))
    }

    private fun toJsonString(data: JsonData): String {
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("updatedAt", System.currentTimeMillis())
        root.put("entries", JSONArray(data.entries.map { it.toJson(data.doseOrigins[it.id]) }))
        root.put("profile", JSONArray(data.profile.map { it.toJson() }))
        root.put("customDrugs", JSONArray(data.drugs.map { it.toJson() }))
        root.put("alerts", JSONArray(data.alerts.map { it.toJson() }))
        root.put("customEffects", JSONArray(data.customEffects.map { it.toJson() }))
        root.put("customPacks", JSONArray(data.customPacks.map { it.toJson() }))
        root.put("customInteractions", JSONArray(data.customInteractions.map { it.toJson() }))
        root.put("customDocs", JSONArray(data.customDocs.map { customDocToJson(it) }))
        root.put("settings", data.settings.toJson())
        return root.toString()
    }

    companion object {
        private const val FILE_NAME = "data.json"
    }
}

private const val EXPORT_APP_ID = "com.kusuri.memo"
private const val LEGACY_APP_ID = "com.fangshen.manual"
private const val EXPORT_SCHEMA_VERSION = 1

/**
 * 解析由本应用导出的 JSON 备份。只接受带应用标识和必要字段的导出文件，
 * 避免把任意 JSON 或损坏文件当作空备份覆盖现有记录。
 */
internal fun decodeImportJson(raw: String): JsonData {
    val text = raw.trim().removePrefix("\uFEFF")
    if (text.isEmpty()) throw IllegalArgumentException("备份内容为空")
    val root = try {
        JSONObject(text)
    } catch (_: Exception) {
        throw IllegalArgumentException("这不是有效的 JSON 备份文件")
    }
    if (root.optInt("schemaVersion", -1) != EXPORT_SCHEMA_VERSION) {
        throw IllegalArgumentException("备份版本不受支持")
    }
    if (root.optString("app") !in setOf(EXPORT_APP_ID, LEGACY_APP_ID)) {
        throw IllegalArgumentException("这不是Kusuri Memo导出的备份文件")
    }
    if (root.optJSONArray("entries") == null ||
        root.optJSONArray("profile") == null ||
        root.optJSONArray("customDrugs") == null
    ) {
        throw IllegalArgumentException("备份文件缺少必要的数据字段")
    }
    for (key in listOf("alerts", "customEffects", "customPacks", "customInteractions", "customDocs")) {
        require(!root.has(key) || root.optJSONArray(key) != null) { "备份字段 $key 格式错误" }
    }
    require(!root.has("settings") || root.optJSONObject("settings") != null) { "设置格式错误" }
    val data = try {
        parseJson(root)
    } catch (_: Exception) {
        throw IllegalArgumentException("备份内容不完整或格式有误")
    }
    val ids = mutableSetOf<Long>()
    val drugIds = DrugCatalog.all.mapTo(mutableSetOf()) { it.id }
    for ((drug, rules) in data.drugs) {
        require(drug.id in 1 until Long.MAX_VALUE && drugIds.add("custom:${drug.id}")) { "自定义药物编号无效或重复" }
        require(drug.name.isNotBlank() && drug.halfLifeHours.isFinite() && drug.halfLifeHours > 0 &&
            DoseUnit.entries.any { it.name == drug.doseUnit } && Route.entries.any { it.name == drug.route } &&
            rules.all { it.threshold.toBigDecimalOrNull() != null }) { "自定义药物「${drug.name}」参数无效" }
    }
    for ((index, entry) in data.entries.withIndex()) {
        val label = "第 ${index + 1} 条记录"
        val rawEntry = root.getJSONArray("entries").getJSONObject(index)
        require(rawEntry.optString("id").toLongOrNull() == entry.id &&
            entry.id in 1 until Long.MAX_VALUE && ids.add(entry.id)) { "${label}编号无效或重复" }
        require(rawEntry.optString("eventTime").toLongOrNull() == entry.eventTime &&
            entry.eventTime in 1L..253402300799999L) { "${label}时间无效" }
        require(EntryType.entries.any { it.name == rawEntry.optString("type") }) { "${label}类型无效" }
        if (rawEntry.has("repeatDays")) {
            require(entry.type == "SCHEDULE" && entry.repeatDays in com.fangshen.manual.alarm.repeatOptions &&
                rawEntry.optString("repeatDays").toIntOrNull() == entry.repeatDays) { "${label}重复周期无效" }
        }
        if (entry.type != "DOSE") continue
        // 删除过的自定义药物仍可保留其原始台账，预览时报告，计算时跳过。
        val customId = entry.drugId?.takeIf { it.startsWith("custom:") }?.substringAfter(':')?.toLongOrNull()
        require(entry.drugId in drugIds || (customId != null && customId in 1 until Long.MAX_VALUE)) { "${label}药物引用无效" }
        require(positiveDose(entry.doseAmount.orEmpty()) != null) { "${label}剂量无效" }
        require(entry.doseUnit == null || DoseUnit.entries.any { it.name == entry.doseUnit }) { "${label}单位无效" }
        require(entry.route == null || Route.entries.any { it.name == entry.route }) { "${label}给药途径无效" }
    }
    return data
}

/** 导入确认框里的备份内容摘要。 */
internal fun describeImportData(data: JsonData): String {
    val parts = buildList {
        if (data.entries.isNotEmpty()) add("${data.entries.size} 条台账")
        if (data.profile.isNotEmpty()) add("${data.profile.size} 项个人画像")
        if (data.drugs.isNotEmpty()) add("${data.drugs.size} 种自定义药物")
        if (data.alerts.isNotEmpty()) add("${data.alerts.size} 条自定义预警")
        if (data.customEffects.isNotEmpty()) add("${data.customEffects.size} 种自定义效应")
        if (data.customPacks.isNotEmpty()) add("${data.customPacks.size} 个自定义效应包")
        if (data.customInteractions.isNotEmpty()) add("${data.customInteractions.size} 条自定义联用")
        if (data.customDocs.isNotEmpty()) add("${data.customDocs.size} 篇自建文档")
        val ids = data.drugs.mapTo(mutableSetOf()) { "custom:${it.entity.id}" }
        val missing = data.entries.count { it.drugId?.startsWith("custom:") == true && it.drugId !in ids }
        if (missing > 0) add("$missing 条记录的自定义药物已删除，仅保留历史")
    }
    return parts.joinToString("、").ifEmpty { "仅包含设置或空数据" }
}

private fun parseJson(root: JSONObject): JsonData = JsonData(
    entries = root.optJSONArray("entries")?.let { arr ->
        List(arr.length()) { i -> parseEntry(arr.getJSONObject(i)) }
    } ?: emptyList(),
    doseOrigins = buildMap {
        root.optJSONArray("entries")?.let { array ->
            for (index in 0 until array.length()) {
                val row = array.getJSONObject(index)
                if (row.optString("type") != "DOSE") continue
                val batch = row.opt("batchId") as? String ?: continue
                val source = row.opt("prescription") as? String
                if (batch.isNotBlank()) put(row.getLong("id"), DoseOrigin(batch, source))
            }
        }
    },
    profile = root.optJSONArray("profile")?.let { arr ->
        List(arr.length()) { i -> parseProfile(arr.getJSONObject(i)) }
    } ?: emptyList(),
    drugs = root.optJSONArray("customDrugs")?.let { arr ->
        List(arr.length()) { i -> parseDrug(arr.getJSONObject(i)) }
    } ?: emptyList(),
    alerts = root.optJSONArray("alerts")?.let { arr ->
        List(arr.length()) { i -> parseAlert(arr.getJSONObject(i)) }
    } ?: emptyList(),
    customEffects = root.optJSONArray("customEffects")?.let { arr ->
        List(arr.length()) { i -> parseCustomEffect(arr.getJSONObject(i)) }
    } ?: emptyList(),
    customPacks = root.optJSONArray("customPacks")?.let { arr ->
        List(arr.length()) { i -> parseCustomPack(arr.getJSONObject(i)) }
    } ?: emptyList(),
    customInteractions = root.optJSONArray("customInteractions")?.let { arr ->
        List(arr.length()) { i -> parseCustomInteraction(arr.getJSONObject(i)) }
    } ?: emptyList(),
    customDocs = root.optJSONArray("customDocs")?.let { arr ->
        List(arr.length()) { i -> parseCustomDoc(arr.getJSONObject(i)) }
    } ?: emptyList(),
    settings = root.optJSONObject("settings")?.let { parseSettings(it) } ?: AppSettings(),
)

private fun AlertRule.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("name", name)
    put("enabled", enabled)
    put("drug", drug)
    put("withDrug", withDrug)
    put("withProfile", withProfile)
    put("effect", effect)
    put("weight", weight)
    conditionSex?.let { put("conditionSex", it) }
    conditionWeightMin?.let { put("conditionWeightMin", it) }
    conditionWeightMax?.let { put("conditionWeightMax", it) }
}

private fun customDocToJson(doc: CustomDoc): JSONObject = JSONObject().apply {
    put("id", doc.id)
    put("category", doc.category)
    put("title", doc.title)
    put("subtitle", doc.subtitle)
    put("content", doc.content)
    put("order", doc.order)
    put("createdAt", doc.createdAt)
}

private fun parseCustomDoc(o: JSONObject): CustomDoc = CustomDoc(
    id = o.optString("id"),
    category = o.optString("category"),
    title = o.optString("title"),
    subtitle = o.optString("subtitle"),
    content = o.optString("content"),
    order = o.optInt("order", 0),
    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
)

private fun parseAlert(o: JSONObject): AlertRule = AlertRule(
    id = o.optLong("id"),
    name = o.optString("name"),
    enabled = o.optBoolean("enabled", true),
    drug = o.optString("drug"),
    withDrug = o.optString("withDrug").takeIf { !it.isNullOrEmpty() && o.opt("withDrug") != JSONObject.NULL },
    withProfile = o.optString("withProfile").takeIf { !it.isNullOrEmpty() && o.opt("withProfile") != JSONObject.NULL },
    effect = o.optString("effect"),
    weight = o.optInt("weight"),
    conditionSex = o.optString("conditionSex").ifEmpty { null },
    conditionWeightMin = o.optInt("conditionWeightMin", -1).takeIf { it >= 0 },
    conditionWeightMax = o.optInt("conditionWeightMax", -1).takeIf { it >= 0 },
)

private fun EntryEntity.toJson(origin: DoseOrigin?): JSONObject = JSONObject().apply {
    origin?.let {
        put("batchId", it.batchId)
        it.prescription?.let { name -> put("prescription", name) }
    }
    put("id", id)
    put("type", type)
    put("title", title)
    content?.let { put("content", it) }
    drugId?.let { put("drugId", it) }
    doseAmount?.let { put("doseAmount", it) }
    doseUnit?.let { put("doseUnit", it) }
    route?.let { put("route", it) }
    attachmentUri?.let { put("attachmentUri", it) }
    durationMs?.let { put("durationMs", it) }
    put("eventTime", eventTime)
    put("notify", notify)
    if (type == "SCHEDULE") put("repeatDays", repeatDays)
    put("createdAt", createdAt)
    put("updatedAt", updatedAt)
}

private fun parseEntry(o: JSONObject): EntryEntity = EntryEntity(
    id = o.optLong("id"),
    type = o.optString("type", "NOTE"),
    title = o.optString("title", ""),
    content = o.optString("content", "").ifEmpty { null },
    drugId = o.optString("drugId", "").ifEmpty { null },
    doseAmount = o.optString("doseAmount", "").ifEmpty { null },
    doseUnit = o.optString("doseUnit", "").ifEmpty { null },
    route = o.optString("route", "").ifEmpty { null },
    attachmentUri = o.optString("attachmentUri", "").ifEmpty { null },
    durationMs = if (o.has("durationMs")) o.getLong("durationMs") else null,
    eventTime = o.optLong("eventTime"),
    notify = o.optBoolean("notify", false),
    repeatDays = o.optInt("repeatDays", 0),
    createdAt = o.optLong("createdAt"),
    updatedAt = o.optLong("updatedAt"),
)

private fun ProfileEntity.toJson(): JSONObject = JSONObject().apply {
    put("key", key)
    put("valueText", valueText)
    put("updatedAt", updatedAt)
}

private fun parseProfile(o: JSONObject): ProfileEntity = ProfileEntity(
    key = o.optString("key"),
    valueText = o.optString("valueText"),
    updatedAt = o.optLong("updatedAt"),
)

private fun DrugJson.toJson(): JSONObject = JSONObject().apply {
    val e = entity
    put("id", e.id)
    put("name", e.name)
    put("colorArgb", e.colorArgb)
    e.tabletDoseMg?.let { put("tabletDoseMg", it) }
    put("doseUnit", e.doseUnit)
    put("managementClass", e.managementClass)
    e.subjectiveTags?.let { put("subjectiveTags", it) }
    e.effectTags?.let { put("effectTags", it) }
    put("moleculeTag", e.moleculeTag)
    put("halfLifeHours", e.halfLifeHours)
    put("bioavailabilityPct", e.bioavailabilityPct)
    put("route", e.route)
    e.tmaxHours?.let { put("tmaxHours", it) }
    e.substrates?.let { put("substrates", it) }
    e.inhibitors?.let { put("inhibitors", it) }
    e.inducers?.let { put("inducers", it) }
    put("createdAt", e.createdAt)
    e.description?.let { put("description", it) }
    e.routes?.let { put("routes", it) }
    put("addictive", e.addictive)
    put("addictionRatePerHour", e.addictionRatePerHour)
    e.withdrawalNote?.let { put("withdrawalNote", it) }
    e.toleranceGroup?.let { put("toleranceGroup", it) }
    e.activeMetabolites?.let { put("activeMetabolites", it) }
    e.attributes?.let { put("attributes", it) }
    put("rules", JSONArray(rules.map { r ->
        JSONObject().apply {
            put("id", r.id)
            put("drugId", r.drugId)
            put("threshold", r.threshold)
            put("effectName", r.effectName)
            put("weight", r.weight)
        }
    }))
    put("neuros", JSONArray(neuros.map { n ->
        JSONObject().apply {
            put("id", n.id)
            put("drugId", n.drugId)
            put("neurotransmitter", n.neurotransmitter)
            put("delta", n.delta)
        }
    }))
}

private fun parseDrug(o: JSONObject): DrugJson = DrugJson(
    entity = CustomDrugEntity(
        id = o.optLong("id"),
        name = o.optString("name"),
        colorArgb = o.optLong("colorArgb"),
        tabletDoseMg = o.optString("tabletDoseMg", "").ifEmpty { null },
        doseUnit = o.optString("doseUnit", "MG"),
        managementClass = o.optString("managementClass", "RX"),
        subjectiveTags = o.optString("subjectiveTags", "").ifEmpty { null },
        effectTags = o.optString("effectTags", "").ifEmpty { null },
        moleculeTag = o.optString("moleculeTag", ""),
        halfLifeHours = o.optDouble("halfLifeHours", 12.0),
        bioavailabilityPct = o.optInt("bioavailabilityPct", 100),
        route = o.optString("route", "ORAL"),
        tmaxHours = o.optDouble("tmaxHours", Double.NaN).let { if (it.isNaN()) null else it },
        substrates = o.optString("substrates", "").ifEmpty { null },
        inhibitors = o.optString("inhibitors", "").ifEmpty { null },
        inducers = o.optString("inducers", "").ifEmpty { null },
        createdAt = o.optLong("createdAt"),
        description = o.optString("description", "").ifEmpty { null },
        routes = o.optString("routes", "").ifEmpty { null },
        addictive = o.optBoolean("addictive", false),
        addictionRatePerHour = o.optDouble("addictionRatePerHour", 0.0),
        withdrawalNote = o.optString("withdrawalNote", "").ifEmpty { null },
        toleranceGroup = o.optString("toleranceGroup", "").ifEmpty { null },
        activeMetabolites = o.optString("activeMetabolites", "").ifEmpty { null },
        attributes = o.optString("attributes", "").ifEmpty { null },
    ),
    rules = o.optJSONArray("rules")?.let { arr ->
        List(arr.length()) { i ->
            val r = arr.getJSONObject(i)
            CustomDrugRuleEntity(
                id = r.optLong("id"),
                drugId = r.optLong("drugId"),
                threshold = r.optString("threshold", "0"),
                effectName = r.optString("effectName"),
                weight = r.optInt("weight", 1),
            )
        }
    } ?: emptyList(),
    neuros = o.optJSONArray("neuros")?.let { arr ->
        List(arr.length()) { i ->
            val n = arr.getJSONObject(i)
            CustomDrugNeuroEntity(
                id = n.optLong("id"),
                drugId = n.optLong("drugId"),
                neurotransmitter = n.optString("neurotransmitter"),
                delta = n.optInt("delta", 0),
            )
        }
    } ?: emptyList(),
)
