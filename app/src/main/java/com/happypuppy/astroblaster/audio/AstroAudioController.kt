package com.happypuppy.astroblaster.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.TimeUtils
import com.happypuppy.astroblaster.sim.AstroSettings
import com.happypuppy.astroblaster.sim.AudioMode
import com.happypuppy.astroblaster.sim.GameMode
import com.happypuppy.astroblaster.sim.GamePhase
import com.happypuppy.astroblaster.sim.RaiderKind
import com.happypuppy.astroblaster.sim.RockSize
import com.happypuppy.astroblaster.sim.SimEvent

class AstroAudioController : Disposable {
    private val sounds = HashMap<String, Sound>()
    private val cooldownMs = HashMap<String, Long>()
    private val tracks = HashMap<String, Music>()

    private var thrusterLoopId: Long = -1L
    private var saucerLargeLoopId: Long = -1L
    private var saucerSmallLoopId: Long = -1L
    private var activeTrackKey: String? = null

    init {
        val sfxNames = listOf(
            "heartbeat_lo",
            "heartbeat_hi",
            "thruster_loop",
            "saucer_large_loop",
            "saucer_small_loop",
            "laser_pulse",
            "twin_lance",
            "spread_shot",
            "plasma_overdrive",
            "saucer_shot",
            "rock_explode_large",
            "rock_explode_medium",
            "rock_explode_small",
            "cryo_shatter",
            "ferrite_clang",
            "shield_bounce",
            "hyperspace_warp",
            "nova_bomb",
            "mine_beep",
            "powerup_pickup",
            "extra_life",
            "boss_explode",
            "player_die",
            "ui_click",
        )
        for (name in sfxNames) {
            sounds[name] = Gdx.audio.newSound(Gdx.files.internal("sfx/$name.wav"))
        }

        val musicNames = listOf("title_theme", "sector_theme", "boss_theme", "warp_theme")
        for (name in musicNames) {
            tracks[name] = Gdx.audio.newMusic(Gdx.files.internal("music/$name.wav")).apply {
                isLooping = true
                volume = 0.55f
            }
        }
    }

    fun playUiClick(settings: AstroSettings) {
        if (!settings.soundEnabled) return
        playSfx("ui_click", 0.65f, 35L)
    }

    fun handleEvents(events: List<SimEvent>, settings: AstroSettings) {
        for (i in events.indices) {
            val ev = events[i]
            when (ev) {
                is SimEvent.FireWeapon -> if (settings.soundEnabled) {
                    val cue = when {
                        ev.isOverdrive || ev.tier == 4 -> "plasma_overdrive"
                        ev.tier == 3 -> "spread_shot"
                        ev.tier == 2 -> "twin_lance"
                        else -> "laser_pulse"
                    }
                    playSfx(cue, 0.55f, 45L)
                }
                SimEvent.EnemyShot -> if (settings.soundEnabled) {
                    playSfx("saucer_shot", 0.50f, 60L)
                }
                is SimEvent.AsteroidSplit -> if (settings.soundEnabled) {
                    val cue = when (ev.size) {
                        RockSize.LARGE -> "rock_explode_large"
                        RockSize.MEDIUM -> "rock_explode_medium"
                        RockSize.SMALL -> "rock_explode_small"
                    }
                    playSfx(cue, 0.78f, 45L)
                }
                is SimEvent.CryoShatter -> if (settings.soundEnabled) {
                    playSfx("cryo_shatter", 0.72f, 50L)
                }
                is SimEvent.FerriteClang -> if (settings.soundEnabled) {
                    playSfx("ferrite_clang", 0.75f, 45L)
                }
                is SimEvent.HeartbeatTick -> if (settings.soundEnabled) {
                    val cue = if (ev.highPitch) "heartbeat_hi" else "heartbeat_lo"
                    val vol = if (settings.audioMode == AudioMode.ARCADE_HEARTBEAT) 0.85f else 0.35f
                    playSfx(cue, vol, 50L)
                }
                is SimEvent.HyperspaceJump -> {
                    if (settings.soundEnabled) playSfx("hyperspace_warp", 0.80f, 80L)
                    vibrate(settings, 28)
                }
                is SimEvent.ShieldBounce -> {
                    if (settings.soundEnabled) playSfx("shield_bounce", 0.72f, 50L)
                    vibrate(settings, 18)
                }
                is SimEvent.NovaDetonate -> {
                    if (settings.soundEnabled) playSfx("nova_bomb", 0.95f, 120L)
                    vibrate(settings, 65)
                }
                is SimEvent.MineBeep -> if (settings.soundEnabled) {
                    playSfx("mine_beep", 0.50f, 70L)
                }
                is SimEvent.MineExplode -> {
                    if (settings.soundEnabled) playSfx("rock_explode_medium", 0.85f, 50L)
                    vibrate(settings, 35)
                }
                is SimEvent.SaucerDestroyed -> {
                    if (settings.soundEnabled) {
                        val vol = if (ev.kind == RaiderKind.SMALL_SAUCER) 0.85f else 0.75f
                        playSfx("rock_explode_medium", vol, 45L)
                    }
                    vibrate(settings, 24)
                }
                is SimEvent.PickupCollected -> if (settings.soundEnabled) {
                    playSfx("powerup_pickup", 0.78f, 50L)
                }
                SimEvent.ExtraLife -> {
                    if (settings.soundEnabled) playSfx("extra_life", 0.90f, 120L)
                    vibrate(settings, 45)
                }
                is SimEvent.BossHit -> if (settings.soundEnabled) {
                    playSfx("rock_explode_small", 0.55f, 45L)
                }
                is SimEvent.BossExplode -> {
                    if (settings.soundEnabled) playSfx("boss_explode", 0.95f, 200L)
                    vibrate(settings, 90)
                }
                is SimEvent.PlayerDied -> {
                    if (settings.soundEnabled) playSfx("player_die", 0.92f, 120L)
                    vibrate(settings, 80)
                }
                else -> Unit
            }
        }
    }

    fun updateLoopsAndMusic(
        splashActive: Boolean,
        phase: GamePhase,
        mode: GameMode,
        bossActive: Boolean,
        thrusting: Boolean,
        hasLargeSaucer: Boolean,
        hasSmallSaucer: Boolean,
        settings: AstroSettings,
    ) {
        val inGameplay = !splashActive && (phase == GamePhase.PLAYING || phase == GamePhase.WARP_TUNNEL)
        val allowSfxLoops = settings.soundEnabled && inGameplay

        thrusterLoopId = syncLoop("thruster_loop", thrusterLoopId, allowSfxLoops && thrusting, 0.40f)
        saucerLargeLoopId = syncLoop("saucer_large_loop", saucerLargeLoopId, allowSfxLoops && hasLargeSaucer && phase == GamePhase.PLAYING, 0.42f)
        saucerSmallLoopId = syncLoop("saucer_small_loop", saucerSmallLoopId, allowSfxLoops && hasSmallSaucer && phase == GamePhase.PLAYING, 0.44f)

        val desiredTrack: String? = when {
            splashActive -> null
            settings.audioMode == AudioMode.MUSIC_OFF -> null
            phase == GamePhase.READY || phase == GamePhase.PAUSED || phase == GamePhase.GAME_OVER -> "title_theme"
            phase == GamePhase.WARP_TUNNEL -> "warp_theme"
            phase == GamePhase.SECTOR_CLEAR || phase == GamePhase.WARP_SUMMARY -> "title_theme"
            settings.audioMode == AudioMode.ARCADE_HEARTBEAT -> null
            mode == GameMode.CLASSIC_1979 -> null
            bossActive -> "boss_theme"
            else -> "sector_theme"
        }

        if (desiredTrack != activeTrackKey) {
            stopActiveMusic()
            if (desiredTrack != null) {
                tracks[desiredTrack]?.apply {
                    volume = 0.52f
                    play()
                }
            }
            activeTrackKey = desiredTrack
        }
    }

    fun stopAllLoopsAndPauseMusic() {
        thrusterLoopId = stopLoop("thruster_loop", thrusterLoopId)
        saucerLargeLoopId = stopLoop("saucer_large_loop", saucerLargeLoopId)
        saucerSmallLoopId = stopLoop("saucer_small_loop", saucerSmallLoopId)
        activeTrackKey?.let { key -> tracks[key]?.pause() }
    }

    fun resumeMusicIfNeeded() {
        activeTrackKey?.let { key ->
            val track = tracks[key]
            if (track != null && !track.isPlaying) {
                track.play()
            }
        }
    }

    private fun stopActiveMusic() {
        activeTrackKey?.let { key -> tracks[key]?.stop() }
        activeTrackKey = null
    }

    private fun syncLoop(name: String, currentId: Long, shouldPlay: Boolean, volume: Float): Long {
        val snd = sounds[name] ?: return -1L
        if (shouldPlay) {
            if (currentId == -1L) {
                return snd.loop(volume)
            }
            return currentId
        } else if (currentId != -1L) {
            snd.stop(currentId)
            return -1L
        }
        return -1L
    }

    private fun stopLoop(name: String, currentId: Long): Long {
        if (currentId != -1L) {
            sounds[name]?.stop(currentId)
        }
        return -1L
    }

    private fun playSfx(name: String, volume: Float, minGapMs: Long) {
        val now = TimeUtils.millis()
        val last = cooldownMs[name] ?: 0L
        if (now - last < minGapMs) return
        cooldownMs[name] = now
        sounds[name]?.play(volume)
    }

    private fun vibrate(settings: AstroSettings, ms: Int) {
        if (settings.hapticsEnabled) {
            Gdx.input.vibrate(ms)
        }
    }

    override fun dispose() {
        stopAllLoopsAndPauseMusic()
        for (s in sounds.values) s.dispose()
        sounds.clear()
        for (t in tracks.values) t.dispose()
        tracks.clear()
    }
}
