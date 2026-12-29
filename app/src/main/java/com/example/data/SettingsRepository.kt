package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.writerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "floating_auto_writer_prefs"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val BUTTONS_JSON = stringPreferencesKey("buttons_json")
        val SELECTED_BUTTON_ID = stringPreferencesKey("selected_button_id")
        val RESTORE_ON_BOOT = booleanPreferencesKey("restore_on_boot")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val OVERLAY_VISIBLE = booleanPreferencesKey("overlay_visible")
        val TOTAL_CHARS = longPreferencesKey("total_chars")
        val TOTAL_SESSIONS = intPreferencesKey("total_sessions")
        val PEAK_CPS = doublePreferencesKey("peak_cps")
        val ACTION_RULES_JSON = stringPreferencesKey("action_rules_json")
        val ACTIONS_ENABLED = booleanPreferencesKey("actions_enabled")
    }

    val settingsFlow: Flow<WriterSettings> = context.writerDataStore.data.map { prefs ->
        val rawJson = prefs[Keys.BUTTONS_JSON]
        val buttons = decodeButtons(rawJson).ifEmpty {
            listOf(FloatingButtonProfile.defaultProfile())
        }
        val storedSelected = prefs[Keys.SELECTED_BUTTON_ID].orEmpty()
        val selectedId = if (buttons.any { it.id == storedSelected }) {
            storedSelected
        } else {
            buttons.first().id
        }

        val actionRules = decodeActionRules(prefs[Keys.ACTION_RULES_JSON])

        WriterSettings(
            buttons = buttons,
            selectedButtonId = selectedId,
            actionRules = actionRules,
            actionsEnabled = prefs[Keys.ACTIONS_ENABLED] ?: true,
            restoreOnBoot = prefs[Keys.RESTORE_ON_BOOT] ?: true,
            darkMode = prefs[Keys.DARK_MODE] ?: false,
            overlayServiceEnabled = prefs[Keys.OVERLAY_ENABLED] ?: false,
            overlayVisible = prefs[Keys.OVERLAY_VISIBLE] ?: true,
            totalCharsWritten = prefs[Keys.TOTAL_CHARS] ?: 0L,
            totalSessions = prefs[Keys.TOTAL_SESSIONS] ?: 0,
            peakMeasuredCps = prefs[Keys.PEAK_CPS] ?: 0.0
        )
    }

    suspend fun getSnapshot(): WriterSettings = settingsFlow.first()

    suspend fun selectButton(buttonId: String) {
        context.writerDataStore.edit { it[Keys.SELECTED_BUTTON_ID] = buttonId }
    }

    suspend fun upsertButton(profile: FloatingButtonProfile) {
        context.writerDataStore.edit { prefs ->
            val current = decodeButtons(prefs[Keys.BUTTONS_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.id == profile.id }
            val normalized = profile.copy(
                label = profile.displayBadge(),
                seriesItems = profile.seriesItems.map { it }.filter { it.isNotEmpty() }.take(MAX_SERIES_ITEMS),
                repeatCount = profile.repeatCount.coerceIn(1, 1000),
                speedCps = profile.speedCps.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE),
                intervalDelayMs = profile.intervalDelayMs.coerceIn(0L, 10000L),
                sizeDp = profile.sizeDp.coerceIn(FloatingButtonProfile.MIN_SIZE_DP, FloatingButtonProfile.MAX_SIZE_DP),
                position = profile.position.clamped()
            )
            if (idx >= 0) {
                current[idx] = normalized
            } else {
                current.add(normalized)
            }
            prefs[Keys.BUTTONS_JSON] = encodeButtons(current)
            prefs[Keys.SELECTED_BUTTON_ID] = normalized.id
        }
    }

    suspend fun deleteButton(buttonId: String) {
        context.writerDataStore.edit { prefs ->
            val current = decodeButtons(prefs[Keys.BUTTONS_JSON])
                .filterNot { it.id == buttonId }
            val updated = current.ifEmpty { listOf(FloatingButtonProfile.defaultProfile()) }
            prefs[Keys.BUTTONS_JSON] = encodeButtons(updated)
            if (prefs[Keys.SELECTED_BUTTON_ID] == buttonId) {
                prefs[Keys.SELECTED_BUTTON_ID] = updated.first().id
            }
        }
    }

    suspend fun toggleButtonEnabled(buttonId: String, enabled: Boolean) {
        context.writerDataStore.edit { prefs ->
            val current = decodeButtons(prefs[Keys.BUTTONS_JSON]).map {
                if (it.id == buttonId) it.copy(enabled = enabled) else it
            }
            prefs[Keys.BUTTONS_JSON] = encodeButtons(current)
        }
    }

    suspend fun updateButtonPosition(buttonId: String, position: FloatingPosition) {
        val clamped = position.clamped()
        context.writerDataStore.edit { prefs ->
            val current = decodeButtons(prefs[Keys.BUTTONS_JSON]).map {
                if (it.id == buttonId) it.copy(position = clamped) else it
            }
            prefs[Keys.BUTTONS_JSON] = encodeButtons(current)
        }
    }

    suspend fun updateRestoreOnBoot(enabled: Boolean) {
        context.writerDataStore.edit { it[Keys.RESTORE_ON_BOOT] = enabled }
    }

    suspend fun toggleActionsEnabled(enabled: Boolean) {
        context.writerDataStore.edit { it[Keys.ACTIONS_ENABLED] = enabled }
    }

    suspend fun upsertActionRule(rule: ActionTriggerRule) {
        context.writerDataStore.edit { prefs ->
            val current = decodeActionRules(prefs[Keys.ACTION_RULES_JSON]).toMutableList()
            val normalized = rule.copy(
                label = rule.label.trim().take(24),
                keyDisplayName = rule.keyDisplayName.trim().ifEmpty { "Key ${rule.keyCode}" },
                seriesItems = rule.seriesItems.filter { it.isNotEmpty() }.take(MAX_SERIES_ITEMS),
                speedCps = rule.speedCps.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE)
            )
            val idx = current.indexOfFirst { it.id == normalized.id }
            if (idx >= 0) {
                current[idx] = normalized
            } else {
                current.add(normalized)
            }
            prefs[Keys.ACTION_RULES_JSON] = encodeActionRules(current)
        }
    }

    suspend fun deleteActionRule(ruleId: String) {
        context.writerDataStore.edit { prefs ->
            val updated = decodeActionRules(prefs[Keys.ACTION_RULES_JSON])
                .filterNot { it.id == ruleId }
            prefs[Keys.ACTION_RULES_JSON] = encodeActionRules(updated)
        }
    }

    suspend fun toggleActionRuleEnabled(ruleId: String, enabled: Boolean) {
        context.writerDataStore.edit { prefs ->
            val updated = decodeActionRules(prefs[Keys.ACTION_RULES_JSON]).map {
                if (it.id == ruleId) it.copy(enabled = enabled) else it
            }
            prefs[Keys.ACTION_RULES_JSON] = encodeActionRules(updated)
        }
    }

    suspend fun updateDarkMode(enabled: Boolean) {
        context.writerDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun updateOverlayState(enabled: Boolean, visible: Boolean) {
        context.writerDataStore.edit {
            it[Keys.OVERLAY_ENABLED] = enabled
            it[Keys.OVERLAY_VISIBLE] = visible
        }
    }

    suspend fun recordWriteSession(charsWritten: Long, peakCps: Double) {
        if (charsWritten <= 0L) return
        context.writerDataStore.edit { prefs ->
            prefs[Keys.TOTAL_CHARS] = (prefs[Keys.TOTAL_CHARS] ?: 0L) + charsWritten
            prefs[Keys.TOTAL_SESSIONS] = (prefs[Keys.TOTAL_SESSIONS] ?: 0) + 1
            val currentPeak = prefs[Keys.PEAK_CPS] ?: 0.0
            if (peakCps > currentPeak) {
                prefs[Keys.PEAK_CPS] = peakCps
            }
        }
    }

    suspend fun resetStats() {
        context.writerDataStore.edit {
            it[Keys.TOTAL_CHARS] = 0L
            it[Keys.TOTAL_SESSIONS] = 0
            it[Keys.PEAK_CPS] = 0.0
        }
    }

    suspend fun resetAllDefaults() {
        context.writerDataStore.edit { it.clear() }
    }

    internal fun encodeButtons(buttons: List<FloatingButtonProfile>): String {
        val arr = JSONArray()
        buttons.forEach { b ->
            val seriesArr = JSONArray()
            b.seriesItems.forEach { item -> seriesArr.put(item) }
            val obj = JSONObject()
                .put("id", b.id)
                .put("label", b.label)
                .put("text", b.text)
                .put("writeMode", b.writeMode.name)
                .put("seriesItems", seriesArr)
                .put("repeatCount", b.repeatCount)
                .put("speedCps", b.speedCps)
                .put("speedUnit", b.speedUnit.name)
                .put("intervalDelayMs", b.intervalDelayMs)
                .put("separator", b.separator.name)
                .put("posX", b.position.xFraction.toDouble())
                .put("posY", b.position.yFraction.toDouble())
                .put("sizeDp", b.sizeDp)
                .put("colorHex", b.colorHex)
                .put("icon", b.icon.name)
                .put("enabled", b.enabled)
                .put("appendMode", b.appendMode)
                .put("pressEnterAfter", b.pressEnterAfter)
            arr.put(obj)
        }
        return arr.toString()
    }

    internal fun decodeButtons(rawJson: String?): List<FloatingButtonProfile> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val rawSep = obj.optString("separator", RepeatSeparator.SPACE.name)
                    val sep = runCatching { RepeatSeparator.valueOf(rawSep) }
                        .getOrDefault(RepeatSeparator.SPACE)
                    val rawUnit = obj.optString("speedUnit", SpeedUnit.WORDS_PER_SEC.name)
                    val unit = runCatching { SpeedUnit.valueOf(rawUnit) }
                        .getOrDefault(SpeedUnit.WORDS_PER_SEC)
                    val rawIcon = obj.optString("icon", ButtonIcon.NONE.name)
                    val icon = runCatching { ButtonIcon.valueOf(rawIcon) }
                        .getOrDefault(ButtonIcon.NONE)
                    val rawMode = obj.optString("writeMode", ButtonWriteMode.SINGLE.name)
                    val writeMode = runCatching { ButtonWriteMode.valueOf(rawMode) }
                        .getOrDefault(ButtonWriteMode.SINGLE)
                    val seriesArr = obj.optJSONArray("seriesItems")
                    val seriesItems = buildList {
                        if (seriesArr != null) {
                            for (j in 0 until seriesArr.length().coerceAtMost(MAX_SERIES_ITEMS)) {
                                val item = seriesArr.optString(j)
                                if (item.isNotEmpty()) add(item)
                            }
                        }
                    }
                    add(
                        FloatingButtonProfile(
                            id = obj.optString("id").ifBlank { "btn_$i" },
                            label = obj.optString("label", "${i + 1}").take(3),
                            text = obj.optString("text", ""),
                            writeMode = writeMode,
                            seriesItems = seriesItems,
                            repeatCount = obj.optInt("repeatCount", 1).coerceIn(1, 1000),
                            speedCps = obj.optInt("speedCps", 30).coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE),
                            speedUnit = unit,
                            intervalDelayMs = obj.optLong("intervalDelayMs", 0L).coerceIn(0L, 10000L),
                            separator = sep,
                            position = FloatingPosition(
                                xFraction = obj.optDouble("posX", 0.90).toFloat(),
                                yFraction = obj.optDouble("posY", 0.56).toFloat()
                            ).clamped(),
                            sizeDp = obj.optInt("sizeDp", FloatingButtonProfile.DEFAULT_SIZE_DP)
                                .coerceIn(FloatingButtonProfile.MIN_SIZE_DP, FloatingButtonProfile.MAX_SIZE_DP),
                            colorHex = obj.optLong("colorHex", ButtonPalette.GRASS),
                            icon = icon,
                            enabled = obj.optBoolean("enabled", true),
                            appendMode = obj.optBoolean("appendMode", true),
                            pressEnterAfter = obj.optBoolean("pressEnterAfter", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    internal fun encodeActionRules(rules: List<ActionTriggerRule>): String {
        val arr = JSONArray()
        rules.forEach { r ->
            val seriesArr = JSONArray()
            r.seriesItems.forEach { item -> seriesArr.put(item) }
            val obj = JSONObject()
                .put("id", r.id)
                .put("keyCode", r.keyCode)
                .put("keyDisplayName", r.keyDisplayName)
                .put("label", r.label)
                .put("text", r.text)
                .put("writeMode", r.writeMode.name)
                .put("seriesItems", seriesArr)
                .put("triggerType", r.triggerType.name)
                .put("speedCps", r.speedCps)
                .put("speedUnit", r.speedUnit.name)
                .put("separator", r.separator.name)
                .put("blockOriginalKey", r.blockOriginalKey)
                .put("pressEnterAfter", r.pressEnterAfter)
                .put("enabled", r.enabled)
            arr.put(obj)
        }
        return arr.toString()
    }

    internal fun decodeActionRules(rawJson: String?): List<ActionTriggerRule> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val keyCode = obj.optInt("keyCode", 0)
                    if (keyCode <= 0) continue
                    val rawMode = obj.optString("writeMode", ButtonWriteMode.SINGLE.name)
                    val writeMode = runCatching { ButtonWriteMode.valueOf(rawMode) }
                        .getOrDefault(ButtonWriteMode.SINGLE)
                    val rawTrigger = obj.optString("triggerType", ActionTriggerType.HOLD_REPEAT.name)
                    val triggerType = runCatching { ActionTriggerType.valueOf(rawTrigger) }
                        .getOrDefault(ActionTriggerType.HOLD_REPEAT)
                    val rawUnit = obj.optString("speedUnit", SpeedUnit.WORDS_PER_SEC.name)
                    val speedUnit = runCatching { SpeedUnit.valueOf(rawUnit) }
                        .getOrDefault(SpeedUnit.WORDS_PER_SEC)
                    val rawSep = obj.optString("separator", RepeatSeparator.NONE.name)
                    val separator = runCatching { RepeatSeparator.valueOf(rawSep) }
                        .getOrDefault(RepeatSeparator.NONE)
                    val seriesArr = obj.optJSONArray("seriesItems")
                    val seriesItems = buildList {
                        if (seriesArr != null) {
                            for (j in 0 until seriesArr.length().coerceAtMost(MAX_SERIES_ITEMS)) {
                                val item = seriesArr.optString(j)
                                if (item.isNotEmpty()) add(item)
                            }
                        }
                    }
                    add(
                        ActionTriggerRule(
                            id = obj.optString("id").ifBlank { "action_$i" },
                            keyCode = keyCode,
                            keyDisplayName = obj.optString("keyDisplayName", "Key $keyCode"),
                            label = obj.optString("label", ""),
                            text = obj.optString("text", ""),
                            writeMode = writeMode,
                            seriesItems = seriesItems,
                            triggerType = triggerType,
                            speedCps = obj.optInt("speedCps", 30).coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE),
                            speedUnit = speedUnit,
                            separator = separator,
                            blockOriginalKey = obj.optBoolean("blockOriginalKey", true),
                            pressEnterAfter = obj.optBoolean("pressEnterAfter", false),
                            enabled = obj.optBoolean("enabled", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        const val MAX_SERIES_ITEMS = 64
    }
}
