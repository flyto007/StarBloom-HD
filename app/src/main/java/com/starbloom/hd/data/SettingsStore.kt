package com.starbloom.hd.data

import android.content.Context
import com.starbloom.hd.core.ResolutionTier

/** On-device settings and the small amount of state needed by the boot receiver. */
data class PersistedState(
    val selectedTierId: String,
    val riskAccepted: Boolean,
    val patchEnabled: Boolean,
    val enabledWidth: Int,
    val enabledHeight: Int,
    val checkedTuneIds: Set<String>
)

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("starbloom_hd", Context.MODE_PRIVATE)

    fun load(): PersistedState = PersistedState(
        selectedTierId = prefs.getString(KEY_TIER, ResolutionTier.NATIVE.id) ?: ResolutionTier.NATIVE.id,
        riskAccepted = prefs.getBoolean(KEY_RISK_ACCEPTED, false),
        patchEnabled = prefs.getBoolean(KEY_PATCH_ENABLED, false),
        enabledWidth = prefs.getInt(KEY_ENABLED_WIDTH, 0),
        enabledHeight = prefs.getInt(KEY_ENABLED_HEIGHT, 0),
        checkedTuneIds = prefs.getStringSet(KEY_TUNE_CHECKED, emptySet())?.toSet() ?: emptySet()
    )

    fun saveSelectedTier(tier: ResolutionTier) {
        prefs.edit().putString(KEY_TIER, tier.id).apply()
    }

    fun setRiskAccepted(accepted: Boolean) {
        prefs.edit().putBoolean(KEY_RISK_ACCEPTED, accepted).apply()
    }

    fun setPatchMirror(enabled: Boolean, width: Int, height: Int) {
        prefs.edit()
            .putBoolean(KEY_PATCH_ENABLED, enabled)
            .putInt(KEY_ENABLED_WIDTH, if (enabled) width else 0)
            .putInt(KEY_ENABLED_HEIGHT, if (enabled) height else 0)
            .apply()
    }

    fun setTuneChecked(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_TUNE_CHECKED, ids).apply()
    }

    private companion object {
        const val KEY_TIER = "selected_tier"
        const val KEY_RISK_ACCEPTED = "risk_accepted_v1"
        const val KEY_PATCH_ENABLED = "patch_enabled"
        const val KEY_ENABLED_WIDTH = "enabled_width"
        const val KEY_ENABLED_HEIGHT = "enabled_height"
        const val KEY_TUNE_CHECKED = "tune_checked_ids"
    }
}
