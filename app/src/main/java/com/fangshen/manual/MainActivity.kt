package com.fangshen.manual

import android.os.Bundle
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.fangshen.manual.ui.navigation.AppNav
import com.fangshen.manual.ui.theme.FangShenTheme
import com.fangshen.manual.model.ThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val app = application as FangShenApplication
            val startup = app.startup.collectAsStateWithLifecycle().value
            val mode = if (startup == FangShenApplication.Startup.READY) {
                val repo = app.contentRepository
                repo.themeMode.collectAsStateWithLifecycle(initialValue = repo.settings.themeMode).value
            } else ThemeMode.SYSTEM
            FangShenTheme(mode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    when (startup) {
                        FangShenApplication.Startup.READY -> {
                            androidx.compose.runtime.LaunchedEffect(app) {
                                if (app.jsonDataStore.recoveredFromBackup) {
                                    android.widget.Toast.makeText(app, "已从上次保存的副本恢复，请核对最近的记录", android.widget.Toast.LENGTH_LONG).show()
                                }
                            }
                            AppNav(application = app)
                        }
                        FangShenApplication.Startup.LOADING -> Box(contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        FangShenApplication.Startup.FAILED -> Box(contentAlignment = Alignment.Center) {
                            Button(onClick = app::initialize) { Text("无法读取本地数据，点击重试") }
                        }
                    }
                }
            }
        }
    }
}
