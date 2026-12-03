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
 * Bộ nạp icon chuẩn từ Battle Cats Wiki (assets/icons/wiki_icons.zip):
 * - Enemy icons (64x64 sắc nét, thay thế/fix cho enemy icons cũ)
 * - 16 Trait icons (Red, Floating, Black, ..., Aku, Relic, Behemoth, Colossus, Sage, Witch, EVA, Supervillain)
 * - Toàn bộ Effect / Ability / Immunity / Talent icons
 */
class WikiIconLoader(private val context: Context) {

    private val lock = Any()
    private val zipFile: ZipFile? = openAssetZip()
    private val enemyIndex = HashMap<Int, String>()          // enemyId -> entryName
    private val traitIndex = HashMap<String, String>()       // compactSlug -> entryName
    private val abilityIndex = HashMap<String, String>()     // compactSlug -> entryName
    private val bitmapCache = LruCache<String, ImageBitmap>(180)

    init {
        buildIndexes()
    }

    fun isReady(): Boolean = zipFile != null && (enemyIndex.isNotEmpty() || traitIndex.isNotEmpty() || abilityIndex.isNotEmpty())

    fun enemyIconCount(): Int = enemyIndex.size
    fun traitIconCount(): Int = traitIndex.size
    fun abilityIconCount(): Int = abilityIndex.size

    fun getEnemyIcon(enemyId: Int): ImageBitmap? {
        val entryName = enemyIndex[enemyId] ?: return null
        return decodeEntry(entryName)
    }

    fun getTraitIcon(key: TraitIconKey): ImageBitmap? {
        val entryName = findEntryByAliases(traitIndex, key.fileAliases) ?: return null
        return decodeEntry(entryName)
    }

    fun getTraitIconByName(traitName: String): ImageBitmap? {
        val key = TraitAbilityIconMapper.resolveSingleTrait(traitName) ?: return null
        return getTraitIcon(key)
    }

    fun getAbilityIcon(key: AbilityIconKey): ImageBitmap? {
        val entryName = findEntryByAliases(abilityIndex, key.fileAliases) ?: return null
        return decodeEntry(entryName)
    }

    fun getAbilityIconByText(abilityText: String): ImageBitmap? {
        val key = TraitAbilityIconMapper.resolveSingleAbility(abilityText) ?: return null
        return getAbilityIcon(key)
    }

    private fun findEntryByAliases(index: Map<String, String>, aliases: List<String>): String? {
        for (alias in aliases) {
            val compact = normalizeCompact(alias)
            index[compact]?.let { return it }
        }
        // Fallback khớp chứa chuỗi nếu Wiki thêm hậu tố "ability" hoặc "icon"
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

    private fun decodeEntry(entryName: String): ImageBitmap? {
        synchronized(lock) {
            bitmapCache.get(entryName)?.let { return it }
        }
        val zf = zipFile ?: return null
        val entry = zf.getEntry(entryName) ?: return null
        val bytes = runCatching {
            zf.getInputStream(entry).use { it.readBytes() }
        }.getOrNull() ?: return null

        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() ?: return null
        synchronized(lock) {
            bitmapCache.put(entryName, bmp)
        }
        return bmp
    }

    private fun buildIndexes() {
        val zf = zipFile ?: return
        val enemyNumRe = Regex("enemy[_\\s-]*(\\d+)", RegexOption.IGNORE_CASE)

        val entries = zf.entries()
        while (entries.hasMoreElements()) {
            val e = entries.nextElement()
            if (e.isDirectory) continue
            val lower = e.name.lowercase(Locale.US)
            if (!lower.endsWith(".png") && !lower.endsWith(".webp") && !lower.endsWith(".jpg")) continue

            val baseStem = lower.substringAfterLast('/').substringBeforeLast('.')
            val compact = normalizeCompact(baseStem)

            when {
                lower.startsWith("enemy/") -> {
                    val num = enemyNumRe.find(baseStem)?.groupValues?.get(1)?.toIntOrNull()
                    if (num != null) enemyIndex[num] = e.name
                }
                lower.startsWith("trait/") -> {
                    traitIndex[compact] = e.name
                }
                lower.startsWith("ability/") -> {
                    abilityIndex[compact] = e.name
                }
            }
        }
    }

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
