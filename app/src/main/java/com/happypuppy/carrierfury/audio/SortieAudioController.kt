package com.happypuppy.carrierfury.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.happypuppy.carrierfury.sim.GameEvent
import com.happypuppy.carrierfury.sim.GamePhase
import com.happypuppy.carrierfury.sim.MusicMode
import com.happypuppy.carrierfury.sim.SettingsData

/**
 * Cooldown-throttled SFX pool, throttle/speed-linked propeller loop,
 * 3-mode BGM controller (16-Bit Arcade / Amiga Classic / Off), and gated haptics + screen shake.
 */
class SortieAudioController {
    private val sfxMap = HashMap<String, Sound>(24)
    private val lastPlayTimeMs = HashMap<String, Long>(24)
    private var musicTracks = HashMap<String, Music>(4)
    private var activeMusicKey: String? = null

    private var propSound: Sound? = null
    private var propStreamId: Long = -1L

    var trauma: Float = 0f
        private set

    init {
        val sfxNames = listOf(
            "engine_prop_loop", "mg_burst", "bomb_release", "rocket_launch",
            "torpedo_drop", "torpedo_shatter", "flip_whoosh", "gear_toggle",
            "arrestor_trap", "stall_warning", "oil_low_alarm", "fuel_low_chirp",
            "flak_burst", "plane_hit", "explosion_small", "explosion_large",
            "ship_sink", "water_splash", "carrier_klaxon", "island_cleared",
            "rank_promotion", "extra_plane", "player_crash", "ui_click",
        )
        for (name in sfxNames) {
            val f = Gdx.files.internal("sfx/$name.wav")
            if (f.exists()) {
                val snd = Gdx.audio.newSound(f)
                sfxMap[name] = snd
                if (name == "engine_prop_loop") propSound = snd
            }
        }

        val musicNames = listOf("title_theme", "hangar_theme", "sortie_theme", "victory_fanfare")
        for (name in musicNames) {
            val f = Gdx.files.internal("music/$name.wav")
            if (f.exists()) {
                musicTracks[name] = Gdx.audio.newMusic(f)
            }
        }
    }

    fun resetTrauma() {
        trauma = 0f
    }

    fun stepJuice(
        dt: Float,
        phase: GamePhase,
        throttle: Float,
        speedRatio: Float,
        engineRunning: Boolean,
        settings: SettingsData,
        effectiveReducedMotion: Boolean,
    ) {
        if (effectiveReducedMotion || phase != GamePhase.PLAYING) {
            trauma = 0f
        } else if (trauma > 0f) {
            trauma = (trauma - dt * 2.2f).coerceAtLeast(0f)
        }

        // Propeller loop lifecycle
        val shouldRunProp = phase == GamePhase.PLAYING && settings.soundEnabled && engineRunning
        val ps = propSound
        if (ps != null) {
            if (shouldRunProp) {
                val pitch = (0.82f + throttle * 0.38f + speedRatio * 0.15f).coerceIn(0.75f, 1.40f)
                if (propStreamId < 0L) {
                    propStreamId = ps.loop(0.32f)
                }
                if (propStreamId >= 0L) {
                    ps.setPitch(propStreamId, pitch)
                }
            } else {
                stopPropLoop()
            }
        }

        // Music mode routing (16-Bit Arcade vs Amiga Classic vs Off)
        val desiredTrack: String? = when (settings.musicMode) {
            MusicMode.OFF -> null
            MusicMode.AMIGA_CLASSIC -> when (phase) {
                GamePhase.READY -> "title_theme"
                GamePhase.HANGAR -> "hangar_theme"
                GamePhase.MISSION_COMPLETE -> "victory_fanfare"
                else -> null // Silent music during active flight, honoring 1990 Amiga Paula mix
            }
            MusicMode.ARCADE_16BIT -> when (phase) {
                GamePhase.READY -> "title_theme"
                GamePhase.HANGAR -> "hangar_theme"
                GamePhase.PLAYING -> "sortie_theme"
                GamePhase.MISSION_COMPLETE -> "victory_fanfare"
                else -> null
            }
        }
        syncMusic(desiredTrack)
    }

    fun handleEvents(
        events: List<GameEvent>,
        settings: SettingsData,
        effectiveReducedMotion: Boolean,
    ) {
        for (i in 0 until events.size) {
            when (val ev = events[i]) {
                GameEvent.MgFired -> playSfx("mg_burst", 0.55f, 55L, settings)
                GameEvent.BombReleased -> playSfx("bomb_release", 0.78f, 60L, settings)
                GameEvent.RocketLaunched -> playSfx("rocket_launch", 0.80f, 60L, settings)
                GameEvent.TorpedoDropped -> playSfx("torpedo_drop", 0.85f, 120L, settings)
                GameEvent.TorpedoShattered -> playSfx("torpedo_shatter", 0.85f, 120L, settings)
                GameEvent.FlipStarted -> playSfx("flip_whoosh", 0.75f, 120L, settings)
                GameEvent.GearToggled -> playSfx("gear_toggle", 0.72f, 100L, settings)
                GameEvent.ArrestorTrapped -> {
                    playSfx("arrestor_trap", 0.90f, 200L, settings)
                    vibrate(25, settings)
                }
                GameEvent.StallWarning -> playSfx("stall_warning", 0.72f, 450L, settings)
                GameEvent.OilLowAlarm -> playSfx("oil_low_alarm", 0.78f, 600L, settings)
                GameEvent.FuelLowChirp -> playSfx("fuel_low_chirp", 0.70f, 600L, settings)
                GameEvent.FlakBurst -> playSfx("flak_burst", 0.45f, 90L, settings)
                GameEvent.PlaneHit -> {
                    playSfx("plane_hit", 0.90f, 90L, settings)
                    addTrauma(0.45f, effectiveReducedMotion)
                    vibrate(35, settings)
                }
                is GameEvent.ExplosionSmall -> {
                    playSfx("explosion_small", 0.65f, 65L, settings)
                    addTrauma(0.18f, effectiveReducedMotion)
                }
                is GameEvent.ExplosionLarge -> {
                    playSfx("explosion_large", 0.88f, 80L, settings)
                    addTrauma(0.50f, effectiveReducedMotion)
                    vibrate(30, settings)
                }
                is GameEvent.ShipSunk -> {
                    playSfx("ship_sink", 0.95f, 180L, settings)
                    addTrauma(0.70f, effectiveReducedMotion)
                    vibrate(45, settings)
                }
                is GameEvent.WaterSplash -> playSfx("water_splash", 0.55f, 70L, settings)
                GameEvent.CarrierKlaxon -> playSfx("carrier_klaxon", 0.92f, 900L, settings)
                is GameEvent.IslandCleared -> {
                    playSfx("island_cleared", 0.90f, 300L, settings)
                    vibrate(35, settings)
                }
                GameEvent.RankPromotion -> playSfx("rank_promotion", 0.95f, 400L, settings)
                GameEvent.ExtraPlane -> playSfx("extra_plane", 0.92f, 300L, settings)
                GameEvent.PlayerCrash -> {
                    playSfx("player_crash", 0.95f, 200L, settings)
                    addTrauma(0.85f, effectiveReducedMotion)
                    vibrate(60, settings)
                }
                is GameEvent.BannerCue,
                is GameEvent.ScorePopup -> Unit
            }
        }
    }

    fun playUiClick(settings: SettingsData) {
        playSfx("ui_click", 0.65f, 40L, settings)
    }

    fun stopAllLoopsAndMusic() {
        stopPropLoop()
        syncMusic(null)
    }

    private fun stopPropLoop() {
        val ps = propSound
        if (ps != null && propStreamId >= 0L) {
            ps.stop(propStreamId)
            propStreamId = -1L
        }
    }

    private fun playSfx(name: String, volume: Float, cooldownMs: Long, settings: SettingsData) {
        if (!settings.soundEnabled) return
        val snd = sfxMap[name] ?: return
        val now = System.currentTimeMillis()
        val prev = lastPlayTimeMs[name] ?: 0L
        if (now - prev < cooldownMs) return
        lastPlayTimeMs[name] = now
        snd.play(volume)
    }

    private fun syncMusic(desired: String?) {
        if (activeMusicKey == desired) return
        activeMusicKey?.let { oldKey ->
            musicTracks[oldKey]?.stop()
        }
        activeMusicKey = desired
        if (desired != null) {
            musicTracks[desired]?.apply {
                isLooping = desired != "victory_fanfare"
                volume = 0.52f
                play()
            }
        }
    }

    private fun addTrauma(amount: Float, reducedMotion: Boolean) {
        if (reducedMotion) return
        trauma = (trauma + amount).coerceAtMost(1f)
    }

    private fun vibrate(ms: Int, settings: SettingsData) {
        if (!settings.hapticsEnabled) return
        try {
            Gdx.input.vibrate(ms)
        } catch (_: Exception) {
            // Safe fallback if vibrator unavailable
        }
    }

    fun dispose() {
        stopPropLoop()
        sfxMap.values.forEach { it.dispose() }
        sfxMap.clear()
        musicTracks.values.forEach { it.dispose() }
        musicTracks.clear()
    }
}
