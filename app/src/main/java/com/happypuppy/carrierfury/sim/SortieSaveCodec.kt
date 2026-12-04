package com.happypuppy.carrierfury.sim

/**
 * Corruption-safe serialization codec for per-mode scores, best rank, and settings.
 * Zero android.* or com.badlogic.gdx.* imports.
 */
object SortieSaveCodec {
    private const val HEADER = "CF_SAVE_V1"

    fun encode(progress: PersistedProgress): String {
        val s = progress.settings
        return buildString {
            append(HEADER).append('\n')
            append("arcadeHighScore=").append(progress.arcadeHighScore.coerceAtLeast(0)).append('\n')
            append("arcadeBestRank=").append(progress.arcadeBestRank.coerceIn(1, 7)).append('\n')
            append("classicHighScore=").append(progress.classicHighScore.coerceAtLeast(0)).append('\n')
            append("classicBestRank=").append(progress.classicBestRank.coerceIn(1, 7)).append('\n')
            append("soundEnabled=").append(s.soundEnabled).append('\n')
            append("musicMode=").append(s.musicMode.name).append('\n')
            append("hapticsEnabled=").append(s.hapticsEnabled).append('\n')
            append("defaultFlightMode=").append(s.defaultFlightMode.name).append('\n')
            append("invertPitch=").append(s.invertPitch).append('\n')
            append("reducedMotion=").append(s.reducedMotion)
        }
    }

    fun decode(raw: String?): PersistedProgress {
        if (raw.isNullOrBlank()) return PersistedProgress()
        val lines = raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (lines.isEmpty() || lines.first() != HEADER) {
            return PersistedProgress()
        }

        val map = HashMap<String, String>(16)
        for (i in 1 until lines.size) {
            val idx = lines[i].indexOf('=')
            if (idx > 0) {
                map[lines[i].substring(0, idx)] = lines[i].substring(idx + 1)
            }
        }

        fun intOr(key: String, default: Int): Int =
            map[key]?.toIntOrNull()?.coerceAtLeast(0) ?: default

        fun boolOr(key: String, default: Boolean): Boolean =
            map[key]?.toBooleanStrictOrNull() ?: default

        val music = MusicMode.entries.firstOrNull { it.name == map["musicMode"] }
            ?: MusicMode.ARCADE_16BIT
        val mode = FlightMode.entries.firstOrNull { it.name == map["defaultFlightMode"] }
            ?: FlightMode.ARCADE_ASSIST

        return PersistedProgress(
            arcadeHighScore = intOr("arcadeHighScore", 0),
            arcadeBestRank = intOr("arcadeBestRank", 1).coerceIn(1, 7),
            classicHighScore = intOr("classicHighScore", 0),
            classicBestRank = intOr("classicBestRank", 1).coerceIn(1, 7),
            settings = SettingsData(
                soundEnabled = boolOr("soundEnabled", true),
                musicMode = music,
                hapticsEnabled = boolOr("hapticsEnabled", true),
                defaultFlightMode = mode,
                invertPitch = boolOr("invertPitch", false),
                reducedMotion = boolOr("reducedMotion", false),
            ),
        )
    }
}
