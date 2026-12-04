package com.happypuppy.carrierfury.data

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Preferences
import com.happypuppy.carrierfury.sim.PersistedProgress
import com.happypuppy.carrierfury.sim.SettingsData
import com.happypuppy.carrierfury.sim.SortieSaveCodec

/**
 * Corruption-safe local Preferences persistence backed by SortieSaveCodec.
 */
class GameRepository {
    private val prefs: Preferences by lazy {
        Gdx.app.getPreferences(PREFS_NAME)
    }

    fun loadProgress(): PersistedProgress =
        try {
            val raw = prefs.getString(KEY_SAVE_DATA, "")
            SortieSaveCodec.decode(raw)
        } catch (_: Exception) {
            PersistedProgress()
        }

    fun saveProgress(progress: PersistedProgress) {
        try {
            prefs.putString(KEY_SAVE_DATA, SortieSaveCodec.encode(progress))
            prefs.flush()
        } catch (_: Exception) {
            // Ignore write errors gracefully
        }
    }

    fun saveSettings(current: PersistedProgress, settings: SettingsData): PersistedProgress {
        val updated = current.copy(settings = settings)
        saveProgress(updated)
        return updated
    }

    fun resetScores(current: PersistedProgress): PersistedProgress {
        val updated = current.copy(
            arcadeHighScore = 0,
            arcadeBestRank = 1,
            classicHighScore = 0,
            classicBestRank = 1,
        )
        saveProgress(updated)
        return updated
    }

    companion object {
        private const val PREFS_NAME = "carrier_fury_prefs"
        private const val KEY_SAVE_DATA = "save_v1"
    }
}
