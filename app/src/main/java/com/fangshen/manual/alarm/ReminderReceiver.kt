package com.fangshen.manual.alarm

import android.app.PendingIntent
import com.fangshen.manual.FangShenApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.fangshen.manual.MainActivity
import com.fangshen.manual.R

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_REMIND) return
        val entryId = intent.getLongExtra("entry_id", 0L)
        val pending = goAsync()
        val app = context.applicationContext as FangShenApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val state = app.startup.first { it != FangShenApplication.Startup.LOADING }
                if (state != FangShenApplication.Startup.READY) return@launch
                val entry = app.entryRepository.getById(entryId) ?: return@launch
                if (intent.getLongExtra("revision", entry.updatedAt) != entry.updatedAt) return@launch
                if (entry.type != "SCHEDULE" || !entry.notify || entry.eventTime > System.currentTimeMillis()) return@launch
                if (entry.repeatDays > 0) AlarmScheduler.schedule(app, entry)
                if (AlarmScheduler.notificationsEnabled(app)) showNotification(app, entryId, entry.title)
            } finally {
                pending.finish()
            }
        }
    }

    private fun showNotification(context: Context, entryId: Long, title: String) {
        val contentIntent = PendingIntent.getActivity(
            context,
            entryId.toInt(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, "fangshen_schedule")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(title)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify("schedule-$entryId", entryId.toInt(), notification)
        } catch (e: SecurityException) {
            // 未授予通知权限时忽略
        }
    }

    companion object {
        const val ACTION_REMIND = "com.fangshen.manual.action.REMIND"
    }
}
