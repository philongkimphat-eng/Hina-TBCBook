package com.hina.tbcbook.core.assets

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * Bộ nạp icon từ Battle Cats Wiki:
 * - Ưu tiên đọc từ assets/icons/wiki_icons.zip (hoặc gói zip icon phụ trong assets/icons/)
 * - Tự quét thêm các thư mục ảnh rời trong assets (icons/trait, icons/ability, icons/enemy, trait, ability...)
 */
class WikiIconLoader(private val context: Context) {

    private sealed class IconSource {
        data class ZipSource(val entryName: String) : IconSource()
        data class AssetSource(val assetPath: String) : IconSource()
    }

    private val lock = Any()
    private val zipFile: ZipFile? = openAssetZip()
    private val enemyIndex = HashMap<Int, IconSource>()
    private val traitIndex = HashMap<String, IconSource>()
    private val abilityIndex = HashMap<String, IconSource>()
    private val bitmapCache = LruCache<String, ImageBitmap>(200)

    init {
        buildZipIndexes()
        buildLooseAssetIndexes()
    }

    fun isReady(): Boolean = enemyIndex.isNotEmpty() || traitIndex.isNotEmpty() || abilityIndex.isNotEmpty()

    fun enemyIconCount(): Int = enemyIndex.size
    fun traitIconCount(): Int = traitIndex.size
    fun abilityIconCount(): Int = abilityIndex.size

    fun getEnemyIcon(enemyId: Int): ImageBitmap? {
        val src = enemyIndex[enemyId] ?: return null
        return decodeSource(src)
    }

    fun getTraitIcon(key: TraitIconKey): ImageBitmap? {
        val src = findSourceByAliases(traitIndex, key.fileAliases) ?: return null
        return decodeSource(src)
    }

    fun getTraitIconByName(traitName: String): ImageBitmap? {
        val key = TraitAbilityIconMapper.resolveSingleTrait(traitName) ?: return null
        return getTraitIcon(key)
    }

    fun getAbilityIcon(key: AbilityIconKey): ImageBitmap? {
        val src = findSourceByAliases(abilityIndex, key.fileAliases) ?: return null
        return decodeSource(src)
    }

    fun getAbilityIconByText(abilityText: String): ImageBitmap? {
        val key = TraitAbilityIconMapper.resolveSingleAbility(abilityText) ?: return null
        return getAbilityIcon(key)
    }

    private fun findSourceByAliases(index: Map<String, IconSource>, aliases: List<String>): IconSource? {
        for (alias in aliases) {
            val compact = normalizeCompact(alias)
            index[compact]?.let { return it }
        }
        for (alias in aliases) {
            val compact = normalizeCompact(alias)
            if (compact.length < 4) continue
            val partial = index.entries.firstOrNull { (k, _) ->
                k == "${compact}ability" || k == "${compact}icon" || k == "${compact}traiticon"
            }?.value
            if (partial != null) return partial
        }
        return null
    }

    private fun decodeSource(source: IconSource): ImageBitmap? {
        val cacheKey = when (source) {
            is IconSource.ZipSource -> "z:${source.entryName}"
            is IconSource.AssetSource -> "a:${source.assetPath}"
        }
        synchronized(lock) {
            bitmapCache.get(cacheKey)?.let { return it }
        }

        val bytes = when (source) {
            is IconSource.ZipSource -> {
                val zf = zipFile ?: return null
                val entry = zf.getEntry(source.entryName) ?: return null
                runCatching { zf.getInputStream(entry).use { it.readBytes() } }.getOrNull()
            }
            is IconSource.AssetSource -> {
                runCatching { context.assets.open(source.assetPath).use { it.readBytes() } }.getOrNull()
            }
        } ?: return null

        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() ?: return null
        synchronized(lock) {
            bitmapCache.put(cacheKey, bmp)
        }
        return bmp
    }

    private fun buildZipIndexes() {
        val zf = zipFile ?: return
        val enemyNumRe = Regex("enemy[_\\s-]*(\\d+)", RegexOption.IGNORE_CASE)

        val entries = zf.entries()
        while (entries.hasMoreElements()) {
            val e = entries.nextElement()
            if (e.isDirectory) continue
            val lower = e.name.lowercase(Locale.US)
            if (!isImageFile(lower)) continue

            val baseStem = lower.substringAfterLast('/').substringBeforeLast('.')
            val compact = normalizeCompact(baseStem)

            when {
                lower.startsWith("enemy/") -> {
                    val num = enemyNumRe.find(baseStem)?.groupValues?.get(1)?.toIntOrNull()
                    if (num != null) enemyIndex[num] = IconSource.ZipSource(e.name)
                }
                lower.startsWith("trait/") -> {
                    traitIndex[compact] = IconSource.ZipSource(e.name)
                }
                lower.startsWith("ability/") -> {
                    abilityIndex[compact] = IconSource.ZipSource(e.name)
                }
            }
        }
    }

    private fun buildLooseAssetIndexes() {
        val enemyNumRe = Regex("(?:enemy[_\\s-]*|e[_\\s-]*)(\\d+)", RegexOption.IGNORE_CASE)

        val traitDirs = listOf("icons/trait", "icons/traits", "trait", "traits")
        for (dir in traitDirs) {
            val files = runCatching { context.assets.list(dir) }.getOrNull() ?: continue
            for (fn in files) {
                if (!isImageFile(fn.lowercase(Locale.US))) continue
                val compact = normalizeCompact(fn.substringBeforeLast('.'))
                traitIndex.putIfAbsent(compact, IconSource.AssetSource("$dir/$fn"))
            }
        }

        val abilityDirs = listOf(
            "icons/ability", "icons/abilities", "icons/effect", "icons/effects",
            "ability", "abilities", "effect", "effects"
        )
        for (dir in abilityDirs) {
            val files = runCatching { context.assets.list(dir) }.getOrNull() ?: continue
            for (fn in files) {
                if (!isImageFile(fn.lowercase(Locale.US))) continue
                val compact = normalizeCompact(fn.substringBeforeLast('.'))
                abilityIndex.putIfAbsent(compact, IconSource.AssetSource("$dir/$fn"))
            }
        }

        val enemyDirs = listOf("icons/enemy", "icons/enemies", "enemy_icons")
        for (dir in enemyDirs) {
            val files = runCatching { context.assets.list(dir) }.getOrNull() ?: continue
            for (fn in files) {
                if (!isImageFile(fn.lowercase(Locale.US))) continue
                val num = enemyNumRe.find(fn.substringBeforeLast('.'))?.groupValues?.get(1)?.toIntOrNull()
                if (num != null) {
                    enemyIndex.putIfAbsent(num, IconSource.AssetSource("$dir/$fn"))
                }
            }
        }
    }

    private fun isImageFile(lower: String): Boolean =
        lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")

    private fun normalizeCompact(raw: String): String =
        raw.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")

    private fun openAssetZip(): ZipFile? {
        val candidates = listOf(
            "icons/wiki_icons.zip",
            "icons/wiki-icons-pack.zip",
            "wiki_icons.zip"
        )
        for (assetPath in candidates) {
            val outFile = File(context.cacheDir, "wiki_icons_v1.zip")
            val copied = runCatching {
                context.assets.open(assetPath).use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
                true
            }.getOrDefault(false)

            if (!copied || outFile.length() == 0L) continue

            val outer = runCatching { ZipFile(outFile) }.getOrNull() ?: continue
            val innerEntry = findSingleInnerZip(outer)
            if (innerEntry != null) {
                val innerFile = File(context.cacheDir, "wiki_icons_inner_v1.zip")
                val ok = runCatching {
                    outer.getInputStream(innerEntry).use { input ->
                        innerFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    true
                }.getOrDefault(false)
                outer.close()
                if (ok && innerFile.length() > 0L) {
                    runCatching { ZipFile(innerFile) }.getOrNull()?.let { return it }
                }
            } else {
                return outer
            }
        }
        return null
    }

    private fun findSingleInnerZip(zip: ZipFile): ZipEntry? {
        var found: ZipEntry? = null
        val entries = zip.entries()
        while (entries.hasMoreElements()) {
            val e = entries.nextElement()
            if (e.isDirectory) continue
            if (e.name.endsWith(".zip", ignoreCase = true)) {
                found = e
            } else {
                return null
            }
        }
        return found
    }
}
