package com.fangshen.manual

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import com.fangshen.manual.data.AlertRepository
import com.fangshen.manual.data.ContentRepository
import com.fangshen.manual.data.AppDatabase
import com.fangshen.manual.data.DrugRepository
import com.fangshen.manual.data.EntryRepository
import com.fangshen.manual.data.JsonDataStore
import com.fangshen.manual.data.ProfileRepository

class FangShenApplication : Application() {

    lateinit var entryRepository: EntryRepository
        private set
    lateinit var drugRepository: DrugRepository
        private set
    lateinit var profileRepository: ProfileRepository
        private set
    lateinit var alertRepository: AlertRepository
        private set
    lateinit var contentRepository: ContentRepository
        private set

    /** 全部数据存放在外部私有目录的 JSON 文件里（getExternalFilesDir/fangshen/data.json） */
    lateinit var jsonDataStore: JsonDataStore
        private set

    internal lateinit var migrationSync: com.fangshen.manual.data.MigrationSync
        private set

    enum class Startup { LOADING, READY, FAILED }
    val startup = MutableStateFlow(Startup.LOADING)
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, error ->
        android.util.Log.e("FangShen", "保存失败", error)
        android.os.Handler(mainLooper).post {
            android.widget.Toast.makeText(this, "保存失败，请检查存储空间", android.widget.Toast.LENGTH_LONG).show()
        }
    })

    override fun onCreate() {
        super.onCreate()
        if (android.os.Build.VERSION.SDK_INT >= 26) createNotificationChannel()
        initialize()
    }

    fun initialize() {
        startup.value = Startup.LOADING
        appScope.launch {
            try {
                loadData()
                startup.value = Startup.READY
            } catch (error: Exception) {
                android.util.Log.e("FangShen", "加载本地数据失败", error)
                startup.value = Startup.FAILED
            }
        }
    }

    private suspend fun loadData() {
        jsonDataStore = JsonDataStore(this)
        jsonDataStore.migrateFromRoomIfNeeded { AppDatabase.get(this) }
        entryRepository = EntryRepository(jsonDataStore)
        drugRepository = DrugRepository(jsonDataStore)
        profileRepository = ProfileRepository(jsonDataStore)
        alertRepository = AlertRepository(jsonDataStore)
        contentRepository = ContentRepository(jsonDataStore, appScope)
        contentRepository.applyCustom()
        migrationSync = com.fangshen.manual.data.MigrationSync(this, jsonDataStore, appScope)
        com.fangshen.manual.widget.observeWidgets(this, appScope)
    }

    @androidx.annotation.RequiresApi(26)
    private fun createNotificationChannel() {
        val name = "日程提醒"
        val descriptionText = "Kusuri Memo的日程服药提醒通知"
        val channel = NotificationChannel(
            CHANNEL_SCHEDULE, name, NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = descriptionText
        }
        val notificationManager: NotificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_SCHEDULE = "fangshen_schedule"
    }
}
