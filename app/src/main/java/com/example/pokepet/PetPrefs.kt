package com.example.pokepet

import android.content.Context
import java.util.concurrent.TimeUnit

class PetPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("poke_pet_v2", Context.MODE_PRIVATE)

    var selectedPokemonId: String
        get() = prefs.getString("selected_id", "mew") ?: "mew"
        set(value) = prefs.edit().putString("selected_id", value).apply()

    var petSizeDp: Int
        get() = prefs.getInt("pet_size_dp", 145)
        set(value) = prefs.edit().putInt("pet_size_dp", value).apply()

    var horizontalRangePercent: Int
        get() = prefs.getInt("horizontal_range", 75)
        set(value) = prefs.edit().putInt("horizontal_range", value).apply()

    var idleSleepMinutes: Int
        get() = prefs.getInt("idle_sleep_min", 3)
        set(value) = prefs.edit().putInt("idle_sleep_min", value).apply()

    var freeRoamEnabled: Boolean
        get() = prefs.getBoolean("free_roam", true)
        set(value) = prefs.edit().putBoolean("free_roam", value).apply()

    fun getCompanionDays(pokemonId: String): Int {
        val key = "adopt_time_$pokemonId"
        var start = prefs.getLong(key, 0L)
        if (start == 0L) {
            start = System.currentTimeMillis()
            prefs.edit().putLong(key, start).apply()
        }
        val bonus = prefs.getInt("bonus_days_$pokemonId", 0)
        val elapsed = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - start).toInt()
        return elapsed + bonus
    }

    fun addBonusDay(pokemonId: String, days: Int = 1) {
        val cur = prefs.getInt("bonus_days_$pokemonId", 0)
        prefs.edit().putInt("bonus_days_$pokemonId", cur + days).apply()
    }

    fun resetDays(pokemonId: String) {
        prefs.edit()
            .putLong("adopt_time_$pokemonId", System.currentTimeMillis())
            .putInt("bonus_days_$pokemonId", 0)
            .apply()
    }

    fun setCustomImagePath(pokemonId: String, stageIndex: Int, path: String?) {
        val key = "custom_img_${pokemonId}_$stageIndex"
        if (path == null) prefs.edit().remove(key).apply()
        else prefs.edit().putString(key, path).apply()
    }

    fun getCustomImagePath(pokemonId: String, stageIndex: Int): String? {
        return prefs.getString("custom_img_${pokemonId}_$stageIndex", null)
    }

    fun getCurrentStageIndex(line: PokemonLine): Int {
        val days = getCompanionDays(line.id)
        var idx = 0
        line.stages.forEachIndexed { i, stage ->
            if (days >= stage.requiredDays) idx = i
        }
        return idx
    }
}
