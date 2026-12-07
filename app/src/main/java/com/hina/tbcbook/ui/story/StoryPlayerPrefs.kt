package com.hina.tbcbook.ui.story

import android.content.Context

object StoryPlayerPrefs {
    private const val PREFS_NAME = "hina_tbc_story_prefs"
    private const val KEY_USERNAME = "story_username"

    const val DEFAULT_USERNAME = "Bahamut"
    const val MAX_USERNAME_LENGTH = 10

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

    fun resolveText(rawText: String, username: String): String {
        return rawText.replace("<username>", username, ignoreCase = true)
    }
}
