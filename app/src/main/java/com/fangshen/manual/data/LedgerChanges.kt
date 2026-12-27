package com.fangshen.manual.data

import com.fangshen.manual.data.entity.EntryEntity

/** 只在 JSON 中保存批次信息，旧 Room 台账和旧备份不需要推断批次。 */
data class DoseOrigin(val batchId: String, val prescription: String? = null)

data class LedgerChange(
    val entries: List<EntryEntity>,
    val origins: Map<Long, DoseOrigin>,
    val added: Boolean,
)

data class LedgerResult(val message: String, val change: LedgerChange? = null)

class LedgerConflict : IllegalStateException("记录已变化，请刷新后重试")

class RecentPrescription(val previousBatch: String, val recordedAt: Long) : IllegalStateException()

internal const val REPEAT_WINDOW_MS = 5 * 60_000L

internal fun JsonData.lastPrescriptionUses(): Map<String, EntryEntity> = buildMap {
    for (entry in this@lastPrescriptionUses.entries) {
        val name = doseOrigins[entry.id]?.prescription ?: continue
        val previous = get(name)
        if (previous == null || previous.createdAt <= entry.createdAt) put(name, entry)
    }
}

internal fun JsonData.removing(expected: List<EntryEntity>): Pair<JsonData, LedgerChange> {
    val byId = expected.associateBy { it.id }
    if (byId.isEmpty() || entries.count { it == byId[it.id] } != expected.size) throw LedgerConflict()
    val removed = LedgerChange(expected, doseOrigins.filterKeys { it in byId }, added = false)
    return copy(
        entries = entries.filterNot { it.id in byId },
        doseOrigins = doseOrigins - byId.keys,
    ) to removed
}

internal fun JsonData.reversing(change: LedgerChange): JsonData {
    val ids = change.entries.mapTo(mutableSetOf()) { it.id }
    if (change.added) {
        // 记录可能已经被编辑、删除，或者其编号被导入的数据复用。此时整组放弃撤销。
        if (doseOrigins.filterKeys { it in ids } != change.origins) throw LedgerConflict()
        return removing(change.entries).first
    }
    if (entries.any { it.id in ids }) throw LedgerConflict()
    return copy(entries = entries + change.entries, doseOrigins = doseOrigins + change.origins)
}
