package com.fangshen.manual.data

import com.fangshen.manual.engine.InteractionEngine
import com.fangshen.manual.model.AppSettings
import com.fangshen.manual.model.CustomEffect
import com.fangshen.manual.model.CustomInteraction
import com.fangshen.manual.model.CustomPack
import com.fangshen.manual.model.EffectCatalog
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * 用户内容仓库：自定义效应/效应包/联用配对 + 应用设置。
 * 全部持久化在 data.json，变更即写回并同步注入 EffectCatalog / InteractionEngine。
 */
class ContentRepository(private val store: JsonDataStore, private val scope: kotlinx.coroutines.CoroutineScope) {

    private val writes = kotlinx.coroutines.Dispatchers.IO.limitedParallelism(1)

    private fun update(custom: Boolean = true, transform: (JsonData) -> JsonData) {
        scope.launch(writes) {
            store.transaction { transform(it) to Unit }
            if (custom) applyCustom()
        }
    }

    val state: StateFlow<JsonData> = store.state

    val settings: AppSettings get() = store.snapshot().settings
    val interfaceStyle = state.map { it.settings.interfaceStyle }.distinctUntilChanged()
    val visualMode = state.map { it.settings.visualMode }.distinctUntilChanged()
    val themeMode = state.map { it.settings.themeMode }.distinctUntilChanged()

    // —— 设置 ——
    fun updateSettings(change: (AppSettings) -> AppSettings) = update(custom = false) {
        it.copy(settings = change(it.settings))
    }

    // —— 自定义效应 ——
    val customEffects: List<CustomEffect> get() = store.snapshot().customEffects

    fun saveCustomEffect(effect: CustomEffect) = update { data ->
        val replaced = data.customEffects.filterNot { it.name == effect.name } + effect
        data.copy(customEffects = replaced)
    }

    fun deleteCustomEffect(name: String) = update { data ->
        data.copy(customEffects = data.customEffects.filterNot { it.name == name })
    }

    // —— 自定义效应包 ——
    val customPacks: List<CustomPack> get() = store.snapshot().customPacks

    fun saveCustomPack(pack: CustomPack) = update { data ->
        val replaced = data.customPacks.filterNot { it.name == pack.name } + pack
        data.copy(customPacks = replaced)
    }

    fun deleteCustomPack(name: String) = update { data ->
        data.copy(customPacks = data.customPacks.filterNot { it.name == name })
    }

    // —— 自定义联用配对 ——
    val customInteractions: List<CustomInteraction> get() = store.snapshot().customInteractions

    fun saveCustomInteraction(pair: CustomInteraction) = update { data ->
        val replaced = data.customInteractions.filterNot {
            it.matcherA == pair.matcherA && it.matcherB == pair.matcherB && it.title == pair.title
        } + pair
        data.copy(customInteractions = replaced)
    }

    fun deleteCustomInteraction(pair: CustomInteraction) = update { data ->
        data.copy(customInteractions = data.customInteractions.filterNot { it == pair })
    }

    /** 把用户内容同步进引擎（启动与每次保存后调用） */
    fun applyCustom() {
        val data = store.snapshot()
        EffectCatalog.updateCustom(
            defs = data.customEffects.map { it.toEffectDef() },
            packs = data.customPacks.associate { it.name to it.members },
        )
        EffectCatalog.updateCustomPacksDescriptions(
            data.customPacks.associate { it.name to it.description },
        )
        InteractionEngine.setCustomPairs(data.customInteractions)
    }
}
