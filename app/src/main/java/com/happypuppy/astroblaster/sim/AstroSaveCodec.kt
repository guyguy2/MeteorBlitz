package com.happypuppy.astroblaster.sim

object AstroSaveCodec {
    private const val KEY_SUPER_HI = "super_hi"
    private const val KEY_CLASSIC_HI = "classic_hi"
    private const val KEY_HIGHEST_SECTOR = "highest_sector"
    private const val KEY_SOUND = "sound"
    private const val KEY_AUDIO_MODE = "audio_mode"
    private const val KEY_HAPTICS = "haptics"
    private const val KEY_CONTROL = "control"
    private const val KEY_AUTO_FIRE = "auto_fire"
    private const val KEY_REDUCED_MOTION = "reduced_motion"

    fun encode(data: AstroSaveData): String {
        val s = data.settings
        return buildString {
            append(KEY_SUPER_HI).append('=').append(data.superBlasterHighScore.coerceIn(0, 99_999_999)).append('\n')
            append(KEY_CLASSIC_HI).append('=').append(data.classicHighScore.coerceIn(0, 99_999_999)).append('\n')
            append(KEY_HIGHEST_SECTOR).append('=').append(data.highestSector.coerceIn(1, 99)).append('\n')
            append(KEY_SOUND).append('=').append(s.soundEnabled).append('\n')
            append(KEY_AUDIO_MODE).append('=').append(s.audioMode.name).append('\n')
            append(KEY_HAPTICS).append('=').append(s.hapticsEnabled).append('\n')
            append(KEY_CONTROL).append('=').append(s.controlScheme.name).append('\n')
            append(KEY_AUTO_FIRE).append('=').append(s.autoFireEnabled).append('\n')
            append(KEY_REDUCED_MOTION).append('=').append(s.reducedMotion)
        }
    }

    fun decode(raw: String?): AstroSaveData {
        if (raw.isNullOrBlank()) return AstroSaveData()
        val map = HashMap<String, String>()
        val lines = raw.split('\n', ';')
        for (line in lines) {
            val eq = line.indexOf('=')
            if (eq > 0 && eq < line.length - 1) {
                val k = line.substring(0, eq).trim()
                val v = line.substring(eq + 1).trim()
                if (k.isNotEmpty() && v.isNotEmpty()) {
                    map[k] = v
                }
            }
        }

        val superHi = (map[KEY_SUPER_HI]?.toIntOrNull() ?: 0).coerceIn(0, 99_999_999)
        val classicHi = (map[KEY_CLASSIC_HI]?.toIntOrNull() ?: 0).coerceIn(0, 99_999_999)
        val highestSec = (map[KEY_HIGHEST_SECTOR]?.toIntOrNull() ?: 1).coerceIn(1, 99)

        val sound = map[KEY_SOUND]?.toBooleanStrictOrNull() ?: true
        val audioMode = parseEnum(map[KEY_AUDIO_MODE], AudioMode.AMIGA_16BIT)
        val haptics = map[KEY_HAPTICS]?.toBooleanStrictOrNull() ?: true
        val control = parseEnum(map[KEY_CONTROL], ControlScheme.TWIN_THRUST)
        val autoFire = map[KEY_AUTO_FIRE]?.toBooleanStrictOrNull() ?: false
        val reducedMotion = map[KEY_REDUCED_MOTION]?.toBooleanStrictOrNull() ?: false

        return AstroSaveData(
            superBlasterHighScore = superHi,
            classicHighScore = classicHi,
            highestSector = highestSec,
            settings = AstroSettings(
                soundEnabled = sound,
                audioMode = audioMode,
                hapticsEnabled = haptics,
                controlScheme = control,
                autoFireEnabled = autoFire,
                reducedMotion = reducedMotion,
            ),
        )
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw == null) return fallback
        return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
    }
}
