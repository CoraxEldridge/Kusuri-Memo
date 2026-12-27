package com.fangshen.manual.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.fangshen.manual.data.entity.EntryEntity

object AlarmScheduler {

    private const val EXTRA_ENTRY_ID = "entry_id"

    fun notificationsEnabled(context: Context): Boolean {
        if (!androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT < 26) return true
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        val channel = manager.getNotificationChannel(com.fangshen.manual.FangShenApplication.CHANNEL_SCHEDULE)
        return channel != null && channel.importance != android.app.NotificationManager.IMPORTANCE_NONE
    }

    fun precise(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()

    /** 每次只安排下一次提醒。 */
    fun schedule(context: Context, entry: EntryEntity) {
        if (!entry.notify || entry.type != "SCHEDULE") return
        val time = entry.nextOccurrence(System.currentTimeMillis()) ?: return
        val pending = pendingIntent(context, entry.id, entry.updatedAt, PendingIntentFlagUpdate)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (precise(context)) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pending)
                return
            } catch (_: SecurityException) {
                // 权限可能在检查后被系统收回。
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pending)
    }

    /** 取消条目提醒 */
    fun cancel(context: Context, entryId: Long) {
        val pending = pendingIntent(context, entryId, 0L, PendingIntentFlagUpdate)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(pending)
    }

    /** 开机后重新安排所有未来日程 */
    suspend fun rescheduleAll(context: Context, entries: List<EntryEntity>) {
        entries.forEach { schedule(context, it) }
    }

    private val PendingIntentFlagUpdate = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    private fun pendingIntent(context: Context, entryId: Long, revision: Long, flags: Int) =
        PendingIntent.getBroadcast(
            context,
            entryId.toInt(),
            Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_REMIND
                putExtra(EXTRA_ENTRY_ID, entryId)
                putExtra("revision", revision)
                if (entryId > Int.MAX_VALUE) data = android.net.Uri.parse("fangshen://schedule/$entryId")
            },
            flags,
        )
}
