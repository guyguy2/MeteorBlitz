package com.happypuppy.astroblaster.data

import com.badlogic.gdx.Gdx
import com.happypuppy.astroblaster.sim.AstroSaveCodec
import com.happypuppy.astroblaster.sim.AstroSaveData

class GameRepository {
    private val prefs by lazy { Gdx.app.getPreferences(PREFS_NAME) }

    fun load(): AstroSaveData {
        val raw = prefs.getString(KEY_SAVE_DATA, "")
        return AstroSaveCodec.decode(raw)
    }

    fun save(data: AstroSaveData) {
        prefs.putString(KEY_SAVE_DATA, AstroSaveCodec.encode(data))
        prefs.flush()
    }

    companion object {
        private const val PREFS_NAME = "astro_blaster_prefs"
        private const val KEY_SAVE_DATA = "save_v1"
    }
}
