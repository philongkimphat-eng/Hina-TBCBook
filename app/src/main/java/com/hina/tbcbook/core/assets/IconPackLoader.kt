package com.hina.tbcbook.core.assets

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.util.Locale
import java.util.zip.ZipFile

/**
 * Bộ đọc icon offline từ app/src/main/assets/icons/cat_icons.zip và enemy_icons.zip.
 * Tự chép 1 lần vào cacheDir để mở bằng ZipFile (tra cứu O(1) tức thì, không tốn thời gian quét lại).
 */
class IconPackLoader(context: Context) {

    private val catZip: ZipFile? = openAssetZip(context, "icons/cat_icons.zip", "cat_icons_v1.zip")
    private val enemyZip: ZipFile? = openAssetZip(context, "icons/enemy_icons.zip", "enemy_icons_v1.zip")
    private val bitmapCache = LruCache<String, ImageBitmap>(150)

    val hasCatIcons: Boolean get() = catZip != null
    val hasEnemyIcons: Boolean get() = enemyZip != null

    fun getCatIcon(catId: Int, formIndex: Int): ImageBitmap? {
        val zip = catZip ?: return null
        val key = "c_${catId}_$formIndex"
        bitmapCache.get(key)?.let { return it }

        val formChar = when (formIndex) {
            0 -> 'f'
            1 -> 'c'
            2 -> 's'
            3 -> 'u'
            else -> 'f'
        }
        val idStr = String.format(Locale.US, "%03d", catId)
        val candidates = listOf(
            "Uni${idStr}_${formChar}00.png",
            "Uni${idStr}_${formChar}00.webp",
            "Uni${idStr}_f00.png",
            "Uni${idStr}_f00.webp"
        )
        return decodeFromZip(zip, candidates, key)
    }

    fun getEnemyIcon(enemyId: Int): ImageBitmap? {
        val zip = enemyZip ?: return null
        val key = "e_$enemyId"
        bitmapCache.get(key)?.let { return it }

        val idStr = String.format(Locale.US, "%03d", enemyId)
        val candidates = listOf(
            "Enemy_icon_${idStr}.png",
            "Enemy_icon_${idStr}.webp"
        )
        return decodeFromZip(zip, candidates, key)
    }

    private fun decodeFromZip(zip: ZipFile, candidates: List<String>, cacheKey: String): ImageBitmap? {
        for (entryName in candidates) {
            val entry = zip.getEntry(entryName) ?: continue
            val bmp = try {
                zip.getInputStream(entry).use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            } catch (_: Exception) {
                null
            }
            if (bmp != null) {
                bitmapCache.put(cacheKey, bmp)
                return bmp
            }
        }
        return null
    }

    private fun openAssetZip(context: Context, assetPath: String, cacheName: String): ZipFile? {
        return try {
            val outFile = File(context.cacheDir, cacheName)
            if (!outFile.exists() || outFile.length() == 0L) {
                context.assets.open(assetPath).use { input ->
                    outFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }
            ZipFile(outFile)
        } catch (_: Exception) {
            null
        }
    }
}
