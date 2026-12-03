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
 * Bộ nạp icon chính thức từ assets/icons/wiki_icons.zip:
 * - Hỗ trợ trực tiếp cấu trúc battlecatsinfo/img:
 *   + enemy/enemy_000.png.. (800 icon Enemy)
 *   + i/e/0..16.png (16 icon Trait)
 *   + i/a/1..49.png (Ability), i/o/0..4.png (Kiểu đánh), i/m/0..11.png (Miễn nhiễm), i/t/1..73.png (Talent)
 * - Giữ fallback đọc thêm cấu trúc trait/ & ability/ hoặc ảnh rời trong assets nếu có.
 */
class WikiIconLoader(private val context: Context) {

    private sealed class IconSource {
        data class ZipSource(val entryName: String) : IconSource()
        data class AssetSource(val assetPath: String) : IconSource()
    }

    private val lock = Any()
    private val zipFile: ZipFile? = openAssetZip()
    private val rawPathIndex = HashMap<String, IconSource>()
    private val enemyIndex = HashMap<Int, IconSource>()
    private val traitIndex = HashMap<String, IconSource>()
    private val abilityIndex = HashMap<String, IconSource>()
    private val bitmapCache = LruCache<String, ImageBitmap>(220)

    init {
        buildZipIndexes()
        buildLooseAssetIndexes()
    }

    fun isReady(): Boolean = rawPathIndex.isNotEmpty() || enemyIndex.isNotEmpty() || traitIndex.isNotEmpty() || abilityIndex.isNotEmpty()

    fun enemyIconCount(): Int = enemyIndex.size
    fun traitIconCount(): Int = traitIndex.size
    fun abilityIconCount(): Int = abilityIndex.size

    fun getEnemyIcon(enemyId: Int): ImageBitmap? {
        val src = enemyIndex[enemyId] ?: return null
        return decodeSource(src)
    }

    fun getTraitIcon(key: TraitIconKey): ImageBitmap? {
        val exactPath = TRAIT_EXACT_PATH[key]
        if (exactPath != null) {
            rawPathIndex[exactPath]?.let { return decodeSource(it) }
        }
        val src = findSourceByAliases(traitIndex, key.fileAliases) ?: return null
        return decodeSource(src)
    }

    fun getTraitIconByName(traitName: String): ImageBitmap? {
        val key = TraitAbilityIconMapper.resolveSingleTrait(traitName) ?: return null
        return getTraitIcon(key)
    }

    fun getAbilityIcon(key: AbilityIconKey): ImageBitmap? {
        val exactCandidates = ABILITY_EXACT_PATHS[key].orEmpty()
        for (path in exactCandidates) {
            rawPathIndex[path]?.let { return decodeSource(it) }
        }
        val src = findSourceByAliases(abilityIndex, key.fileAliases) ?: return null
        return decodeSource(src)
    }

    fun getAbilityIconByText(abilityText: String): ImageBitmap? {
        val key = TraitAbilityIconMapper.resolveSingleAbility(abilityText) ?: return null
        return getAbilityIcon(key)
    }

    fun getTalentIconById(talentId: Int): ImageBitmap? {
        rawPathIndex["i/t/$talentId.png"]?.let { return decodeSource(it) }
        return null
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
            val lower = e.name.replace('\\', '/').lowercase(Locale.US)
            if (!isImageFile(lower)) continue

            val src = IconSource.ZipSource(e.name)
            rawPathIndex[lower] = src

            val baseStem = lower.substringAfterLast('/').substringBeforeLast('.')
            val compact = normalizeCompact(baseStem)

            when {
                lower.startsWith("enemy/") -> {
                    val num = enemyNumRe.find(baseStem)?.groupValues?.get(1)?.toIntOrNull()
                    if (num != null) enemyIndex[num] = src
                }
                lower.startsWith("trait/") -> {
                    traitIndex[compact] = src
                }
                lower.startsWith("ability/") -> {
                    abilityIndex[compact] = src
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
            val outFile = File(context.cacheDir, "wiki_icons_v2.zip")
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
                val innerFile = File(context.cacheDir, "wiki_icons_inner_v2.zip")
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

    companion object {
        // Khớp 1-đối-1 với bit Trait trong TbcTsvParser.decodeTraits (i/e/0..16.png)
        private val TRAIT_EXACT_PATH = mapOf(
            TraitIconKey.RED to "i/e/0.png",
            TraitIconKey.FLOATING to "i/e/1.png",
            TraitIconKey.BLACK to "i/e/2.png",
            TraitIconKey.METAL to "i/e/3.png",
            TraitIconKey.ANGEL to "i/e/4.png",
            TraitIconKey.ALIEN to "i/e/5.png",
            TraitIconKey.ZOMBIE to "i/e/6.png",
            TraitIconKey.RELIC to "i/e/7.png",
            TraitIconKey.TRAITLESS to "i/e/8.png",
            TraitIconKey.EVA_ANGEL to "i/e/9.png",
            TraitIconKey.WITCH to "i/e/10.png",
            TraitIconKey.AKU to "i/e/11.png",
            TraitIconKey.BEHEMOTH to "i/e/13.png",
            TraitIconKey.COLOSSUS to "i/e/14.png",
            TraitIconKey.SAGE to "i/e/15.png",
            TraitIconKey.SUPERVILLAIN to "i/e/16.png"
        )

        // Khớp 1-đối-1 với battlecatsinfo/img: i/o (Attack Type), i/a (Ability ID), i/m (Immunity), i/t (Talent ID)
        private val ABILITY_EXACT_PATHS = mapOf(
            // Kiểu tấn công (i/o/)
            AbilityIconKey.AREA_ATTACK to listOf("i/o/0.png"),
            AbilityIconKey.SINGLE_TARGET to listOf("i/o/1.png"),
            AbilityIconKey.LONG_DISTANCE to listOf("i/o/2.png"),
            AbilityIconKey.OMNI_STRIKE to listOf("i/o/3.png"),
            AbilityIconKey.MULTI_HIT to listOf("i/o/4.png"),

            // Ability & Effect gốc (i/a/1..46)
            AbilityIconKey.STRENGTHEN to listOf("i/a/1.png"),
            AbilityIconKey.SURVIVE to listOf("i/a/2.png"),
            AbilityIconKey.BASE_DESTROYER to listOf("i/a/3.png"),
            AbilityIconKey.CRITICAL to listOf("i/a/4.png"),
            AbilityIconKey.ZOMBIE_KILLER to listOf("i/a/5.png"),
            AbilityIconKey.SOULSTRIKE to listOf("i/a/6.png"),
            AbilityIconKey.BARRIER_BREAKER to listOf("i/a/7.png"),
            AbilityIconKey.SHIELD_PIERCE to listOf("i/a/8.png"),
            AbilityIconKey.SAVAGE_BLOW to listOf("i/a/9.png"),
            AbilityIconKey.EXTRA_MONEY to listOf("i/a/10.png"),
            AbilityIconKey.METAL_TRAIT_ABILITY to listOf("i/a/11.png"),
            AbilityIconKey.MINI_WAVE to listOf("i/a/12.png"),
            AbilityIconKey.WAVE to listOf("i/a/13.png"),
            AbilityIconKey.MINI_SURGE to listOf("i/a/14.png"),
            AbilityIconKey.SURGE to listOf("i/a/15.png"),
            AbilityIconKey.WAVE_BLOCKER to listOf("i/a/16.png"),
            AbilityIconKey.COLOSSUS_SLAYER to listOf("i/a/17.png"),
            AbilityIconKey.BEHEMOTH_SLAYER to listOf("i/a/18.png"),
            AbilityIconKey.WITCH_KILLER to listOf("i/a/19.png"),
            AbilityIconKey.EVA_ANGEL_KILLER to listOf("i/a/20.png"),
            AbilityIconKey.WEAKEN to listOf("i/a/21.png"),
            AbilityIconKey.FREEZE to listOf("i/a/22.png"),
            AbilityIconKey.SLOW to listOf("i/a/23.png"),
            AbilityIconKey.ATTACKS_ONLY to listOf("i/a/24.png"),
            AbilityIconKey.STRONG_AGAINST to listOf("i/a/25.png"),
            AbilityIconKey.RESISTANT to listOf("i/a/26.png"),
            AbilityIconKey.INSANELY_TOUGH to listOf("i/a/27.png"),
            AbilityIconKey.MASSIVE_DAMAGE to listOf("i/a/28.png"),
            AbilityIconKey.INSANE_DAMAGE to listOf("i/a/29.png"),
            AbilityIconKey.KNOCKBACK to listOf("i/a/30.png"),
            AbilityIconKey.WARP to listOf("i/a/31.png"),
            AbilityIconKey.DODGE to listOf("i/a/32.png"),
            AbilityIconKey.CURSE to listOf("i/a/33.png"),
            AbilityIconKey.BURROW to listOf("i/a/34.png"),
            AbilityIconKey.REVIVE to listOf("i/a/35.png"),
            AbilityIconKey.TOXIC to listOf("i/a/36.png"),
            AbilityIconKey.KAMIKAZE to listOf("i/a/37.png"),
            AbilityIconKey.BARRIER to listOf("i/a/38.png"),
            AbilityIconKey.AKU_SHIELD to listOf("i/a/39.png"),
            AbilityIconKey.COUNTER_SURGE to listOf("i/a/40.png"),
            AbilityIconKey.DEATH_SURGE to listOf("i/a/41.png"),
            AbilityIconKey.SAGE_SLAYER to listOf("i/a/42.png"),
            AbilityIconKey.CONJURE to listOf("i/a/43.png"),
            AbilityIconKey.EXPLOSION to listOf("i/a/45.png"),
            AbilityIconKey.SUPERVILLAIN_SLAYER to listOf("i/a/46.png"),

            // Miễn nhiễm (ưu tiên i/m/ đã xác minh và i/t/<talentId>)
            AbilityIconKey.IMMUNE_WAVE to listOf("i/m/0.png", "i/t/48.png"),
            AbilityIconKey.IMMUNE_FREEZE to listOf("i/m/1.png", "i/t/45.png"),
            AbilityIconKey.IMMUNE_SLOW to listOf("i/m/2.png", "i/t/46.png"),
            AbilityIconKey.IMMUNE_KNOCKBACK to listOf("i/m/3.png", "i/t/47.png"),
            AbilityIconKey.IMMUNE_WEAKEN to listOf("i/m/5.png", "i/t/44.png"),
            AbilityIconKey.IMMUNE_WARP to listOf("i/t/49.png", "i/m/6.png"),
            AbilityIconKey.IMMUNE_CURSE to listOf("i/t/29.png", "i/m/7.png"),
            AbilityIconKey.IMMUNE_TOXIC to listOf("i/t/53.png", "i/m/8.png"),
            AbilityIconKey.IMMUNE_SURGE to listOf("i/t/55.png", "i/m/10.png"),
            AbilityIconKey.IMMUNE_EXPLOSION to listOf("i/t/68.png", "i/m/11.png"),
            AbilityIconKey.IMMUNE_BOSS_WAVE to listOf("i/m/9.png", "i/m/4.png"),

            // Kháng hiệu ứng & Talent chỉ số (i/t/<talentId>.png)
            AbilityIconKey.RESIST_WEAKEN to listOf("i/t/18.png"),
            AbilityIconKey.RESIST_FREEZE to listOf("i/t/19.png"),
            AbilityIconKey.RESIST_SLOW to listOf("i/t/20.png"),
            AbilityIconKey.RESIST_KNOCKBACK to listOf("i/t/21.png"),
            AbilityIconKey.RESIST_WAVE to listOf("i/t/22.png"),
            AbilityIconKey.RESIST_CURSE to listOf("i/t/30.png"),
            AbilityIconKey.RESIST_TOXIC to listOf("i/t/52.png"),
            AbilityIconKey.RESIST_SURGE to listOf("i/t/54.png"),
            AbilityIconKey.COST_DOWN to listOf("i/t/25.png"),
            AbilityIconKey.RECHARGE_DOWN to listOf("i/t/26.png", "i/a/48.png"),
            AbilityIconKey.MOVE_SPEED_UP to listOf("i/t/27.png"),
            AbilityIconKey.ATTACK_UP to listOf("i/t/31.png"),
            AbilityIconKey.DEFENSE_UP to listOf("i/t/32.png")
        )
    }
}
