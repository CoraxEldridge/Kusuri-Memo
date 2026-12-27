package com.fangshen.manual.data

/** 合并保留本机设置和同名内容。不同来源的台账可能从相同编号开始。 */
internal fun JsonData.mergedWith(incoming: JsonData): JsonData {
    val catalog = drugs.associateBy { it.entity.id }
    val other = incoming.drugs.associateBy { it.entity.id }
    val localReferences = entries.mapNotNull { it.drugId }.toSet()
    val importedReferences = incoming.entries.mapNotNull { it.drugId }.toSet()
    for (id in catalog.keys + other.keys) {
        val key = "custom:$id"
        if ((catalog.containsKey(id) || key in localReferences) &&
            (other.containsKey(id) || key in importedReferences)) {
            require(catalog[id] == other[id]) { "自建药物编号 $id 冲突，无法安全合并" }
        }
    }
    val result = entries.toMutableList()
    val origins = doseOrigins.toMutableMap()
    val byId = entries.associateBy { it.id }
    val used = (byId.keys + incoming.entries.map { it.id }).toMutableSet()
    var next = 1L
    // 重新分配过编号的记录也能在再次合并时匹配。保留同一批内的相同剂量条数。
    val counts = entries.groupingBy { it.copy(id = 0) to doseOrigins[it.id] }.eachCount().toMutableMap()
    for (row in incoming.entries) {
        val origin = incoming.doseOrigins[row.id]
        val key = row.copy(id = 0) to origin
        val existing = byId[row.id]
        val count = counts[key] ?: 0
        if (count > 0) {
            counts[key] = count - 1
            continue
        }
        if (existing != null && existing.createdAt == row.createdAt && existing.type == row.type &&
            doseOrigins[row.id] == origin) continue
        val id = if (existing == null) row.id else {
            while (next in used) next++
            used += next
            next++
        }
        result += row.copy(id = id)
        if (origin != null) origins[id] = origin
    }
    return copy(
        entries = result, doseOrigins = origins,
        drugs = (drugs + incoming.drugs).distinctBy { it.entity.id },
        profile = (profile + incoming.profile).distinctBy { it.key },
        alerts = (alerts + incoming.alerts).distinctBy { it.id },
        customDocs = (customDocs + incoming.customDocs).distinctBy { it.id },
        customEffects = (customEffects + incoming.customEffects).distinctBy { it.name },
        customPacks = (customPacks + incoming.customPacks).distinctBy { it.name },
        customInteractions = (customInteractions + incoming.customInteractions).distinctBy {
            it.matcherA to it.matcherB
        },
        settings = settings.copy(
            favoriteDrugs = settings.favoriteDrugs + incoming.settings.favoriteDrugs,
            pinnedPrescriptions = settings.pinnedPrescriptions + incoming.settings.pinnedPrescriptions,
        ),
    )
}
