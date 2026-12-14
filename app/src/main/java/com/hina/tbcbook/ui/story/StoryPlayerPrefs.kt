package com.hina.tbcbook.ui.story

import android.content.Context

object StoryPlayerPrefs {
    private const val PREFS_NAME = "hina_tbc_story_prefs"
    private const val KEY_USERNAME = "story_username"
    private const val KEY_BASE_CURRENT_HP = "story_base_current_hp"

    const val DEFAULT_USERNAME = "Bahamut"
    const val MAX_USERNAME_LENGTH = 10
    const val BASE_MAX_HP = 10000

    fun getUsername(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_USERNAME, null)?.trim().orEmpty()
        return if (raw.isEmpty()) DEFAULT_USERNAME else raw.take(MAX_USERNAME_LENGTH)
    }

    fun setUsername(context: Context, input: String): String {
        val cleaned = input.trim().take(MAX_USERNAME_LENGTH)
        val finalName = cleaned.ifEmpty { DEFAULT_USERNAME }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_USERNAME, finalName)
            .apply()
        return finalName
    }

    fun getBaseCurrentHp(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_BASE_CURRENT_HP, BASE_MAX_HP).coerceIn(0, BASE_MAX_HP)
    }

    fun setBaseCurrentHp(context: Context, hp: Int): Int {
        val clamped = hp.coerceIn(0, BASE_MAX_HP)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_BASE_CURRENT_HP, clamped)
            .apply()
        return clamped
    }

    fun repairBaseFull(context: Context): Int {
        return setBaseCurrentHp(context, BASE_MAX_HP)
    }

    fun resolveText(rawText: String, username: String): String {
        return rawText.replace("<username>", username, ignoreCase = true)
    }
}
