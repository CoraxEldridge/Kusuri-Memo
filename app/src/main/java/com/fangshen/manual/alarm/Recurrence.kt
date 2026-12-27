package com.fangshen.manual.alarm

import com.fangshen.manual.core.pickerDay
import com.fangshen.manual.data.entity.EntryEntity
import java.util.Calendar
import java.util.TimeZone

internal val repeatOptions = mapOf(0 to "单次", 1 to "每天", 7 to "每周")

/** 保留第一次设置的本地时分。跳过已错过的周期，跨夏令时时按日历推进。 */
internal fun EntryEntity.nextOccurrence(after: Long, zone: TimeZone = TimeZone.getDefault()): Long? {
    if (eventTime > after) return eventTime
    if (repeatDays != 1 && repeatDays != 7) return null
    val elapsed = ((pickerDay(after, zone) - pickerDay(eventTime, zone)) / 86_400_000L).toInt()
    val days = elapsed.coerceAtLeast(0) / repeatDays * repeatDays
    fun occurrence(offset: Int) = Calendar.getInstance(zone).apply {
        timeInMillis = eventTime
        add(Calendar.DATE, offset)
    }.timeInMillis
    val candidate = occurrence(days)
    return if (candidate > after) candidate else occurrence(days + repeatDays)
}
