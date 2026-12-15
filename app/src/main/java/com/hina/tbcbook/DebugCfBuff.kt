package com.hina.tbcbook

import android.content.Context
import android.widget.Toast
import java.io.File
import java.util.Locale

/**
 * TỆP TEST BUFF 1.000.000 CF (CAT FOOD).
 * Xóa tệp này đi là tắt hoàn toàn buff, không gây lỗi biên dịch ở bất kỳ đâu.
 */
object DebugCfBuff {

    private const val TARGET_CF = 1_000_000

    @JvmStatic
    fun apply(context: Context) {
        val appContext = context.applicationContext ?: context
        var anyUpdated = false

        val sharedPrefsDir = File(appContext.applicationInfo.dataDir, "shared_prefs")
        val discoveredNames = sharedPrefsDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".xml") }
            ?.map { it.name.removeSuffix(".xml") }
            .orEmpty()

        val allCandidateNames = (discoveredNames + listOf(
            "tbc_story_prefs",
            "tbc_formation_prefs",
            "tbc_lobby_prefs",
            "tbc_shop_prefs",
            "story_prefs",
            "formation_prefs",
            "lobby_prefs",
            "shop_prefs",
            "${appContext.packageName}_preferences"
        )).distinct()

        for (prefName in allCandidateNames) {
            val lowerPref = prefName.lowercase(Locale.US)
            if (lowerPref.contains("androidx") || lowerPref.contains("webview")) continue

            val prefs = appContext.getSharedPreferences(prefName, Context.MODE_PRIVATE)
            val allEntries = prefs.all
            val editor = prefs.edit()
            var prefModified = false
            var matchedExistingCfKey = false

            for ((key, rawVal) in allEntries) {
                val lowerKey = key.lowercase(Locale.US)
                val isCfKey = lowerKey == "cf" ||
                    lowerKey.endsWith("_cf") ||
                    lowerKey.startsWith("cf_") ||
                    lowerKey.contains("catfood") ||
                    lowerKey.contains("cat_food") ||
                    lowerKey == "food"

                if (!isCfKey) continue
                matchedExistingCfKey = true

                val currentVal = when (rawVal) {
                    is Int -> rawVal.toLong()
                    is Long -> rawVal
                    else -> continue
                }

                if (currentVal < TARGET_CF) {
                    if (rawVal is Long) {
                        editor.putLong(key, TARGET_CF.toLong())
                    } else {
                        editor.putInt(key, TARGET_CF)
                    }
                    prefModified = true
                }
            }

            // Dự phòng nếu mở app lần đầu chưa phát sinh key CF trong file prefs của game
            val isGamePrefFile = lowerPref.contains("tbc") ||
                lowerPref.contains("story") ||
                lowerPref.contains("formation") ||
                lowerPref.contains("lobby") ||
                lowerPref.contains("shop")

            if (!matchedExistingCfKey && isGamePrefFile) {
                editor.putInt("cf", TARGET_CF)
                editor.putInt("cat_food", TARGET_CF)
                prefModified = true
            }

            if (prefModified) {
                editor.commit()
                anyUpdated = true
            }
        }

        if (anyUpdated) {
            Toast.makeText(appContext, "DEBUG BUFF: Đã nạp 1.000.000 CF!", Toast.LENGTH_SHORT).show()
        }
    }
}
