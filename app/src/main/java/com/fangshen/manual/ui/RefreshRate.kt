package com.fangshen.manual.ui

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Window
import androidx.core.view.doOnAttach
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

internal enum class RefreshMode(val label: String) {
    SMART("智能高刷"), HIGH("优先高刷"), SYSTEM("跟随系统")
}

internal val LocalRefreshRate = staticCompositionLocalOf<RefreshRate> { error("缺少刷新率设置") }

// 刷新率由当前设备决定，不随药物台账迁移。
internal class RefreshRate(private val window: Window) : DisplayManager.DisplayListener {
    private val prefs = window.context.getSharedPreferences("display", Context.MODE_PRIVATE)
    private val displays = window.context.getSystemService(DisplayManager::class.java)
    var mode by mutableStateOf(RefreshMode.entries.firstOrNull {
        it.name == prefs.getString("refreshMode", null)
    } ?: RefreshMode.SMART)
        private set
    private var active = false
    private val release = Runnable {
        active = false
        applyPreference()
    }

    fun select(value: RefreshMode) {
        mode = value
        prefs.edit().putString("refreshMode", value.name).apply()
        if (value == RefreshMode.SMART) interact() else applyPreference()
    }

    fun start() {
        displays.registerDisplayListener(this, null)
        window.decorView.doOnAttach { applyPreference() }
    }

    fun stop() {
        displays.unregisterDisplayListener(this)
        window.decorView.removeCallbacks(release)
        active = false
    }

    fun interact(holding: Boolean = false) {
        if (mode != RefreshMode.SMART) return
        window.decorView.removeCallbacks(release)
        if (!active) {
            active = true
            applyPreference()
        }
        if (!holding) window.decorView.postDelayed(release, 2000L)
    }

    private fun applyPreference() {
        val display = window.decorView.display ?: return
        val current = display.mode
        val rate = if (mode == RefreshMode.HIGH || (mode == RefreshMode.SMART && active)) {
            display.supportedModes.filter {
                it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
            }.maxOfOrNull { it.refreshRate } ?: 0f
        } else 0f
        val params = window.attributes
        if (params.preferredRefreshRate != rate) {
            params.preferredRefreshRate = rate
            window.attributes = params
        }
    }

    override fun onDisplayChanged(displayId: Int) {
        if (window.decorView.display?.displayId == displayId) applyPreference()
    }
    override fun onDisplayAdded(displayId: Int) = Unit
    override fun onDisplayRemoved(displayId: Int) = Unit
}
