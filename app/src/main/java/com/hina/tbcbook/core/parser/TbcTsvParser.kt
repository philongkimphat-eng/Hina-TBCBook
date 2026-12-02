package com.hina.tbcbook.core.parser

import com.hina.tbcbook.core.stats.AttackHit
import com.hina.tbcbook.core.stats.CatForm
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.core.stats.CatTalent
import com.hina.tbcbook.core.stats.EnemyUnit
import java.util.Locale

/**
 * Bộ đọc 5 file TSV từ battlecatsinfo đặt trong app/src/main/assets/data/:
 * - cat.tsv (gồm cả bảng Talent, Ultra Talent và cột orb_count), catstat.tsv, tcat.tsv
 * - enemy.tsv, tenemy.tsv
 */
object TbcTsvParser {

    val LEVEL_CURVES: Map<Int, List<Int>> = mapOf(
        // 0: Type A (Normal & Special): +20 đến Lv60, sau đó +10
        0 to listOf(20, 20, 20, 20, 20, 20, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10),
        // 1: Bahamut Cat: +20 đến Lv30, sau đó +10
        1 to listOf(20, 20, 20, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10),
        // 2: Type B (Super Rare, Uber, Legend): +20 đến Lv60, +10 đến Lv80, +5 sau Lv80
        2 to listOf(20, 20, 20, 20, 20, 20, 10, 10, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5),
        // 3: Type C (Rare): +20 đến Lv70, +10 đến Lv90, +5 sau Lv90
        3 to listOf(20, 20, 20, 20, 20, 20, 20, 10, 10, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5),
        // 4: Crazed / Manic Cats: +20 đến Lv20, sau đó +10
        4 to listOf(20, 20, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10),
        // 5: Gacha Cat
        5 to listOf(20, 20, 60, 120, 180, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10),
        // 6 & 7: Special đặc biệt
        6 to listOf(20, 20, 20, 20, 20, 20, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10),
        7 to listOf(20, 20, 20, 20, 20, 20, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10)
    )

    private val DEFAULT_CURVE = LEVEL_CURVES.getValue(2)

    private data class CatMeta(
        val rarity: Int,
        val maxBaseLevel: Int,
        val maxPlusLevel: Int,
        val orbCount: Int,
        val curveId: Int,
        val nameFandom: String,
        val talents: List<CatTalent>
    )

    fun parseCatDatabase(catTsv: String, catStatTsv: String, tcatTsv: String): List<CatGroup> {
        val catMetas = mutableListOf<CatMeta>()
        for (cols in readTsvRows(catTsv)) {
            catMetas.add(
                CatMeta(
                    rarity = cols.intAt(0),
                    maxBaseLevel = cols.intAt(4, 50),
                    maxPlusLevel = cols.intAt(5, 0),
                    orbCount = cols.intAt(11, 0),
                    curveId = cols.intAt(15, 2),
                    nameFandom = cols.strAt(18).replace('_', ' '),
                    talents = parseTalents(cols.strAt(9))
                )
            )
        }

        val enNamesByCatId = mutableListOf<List<String>>()
        for (cols in readTsvRows(tcatTsv)) {
            // Xử lý lỗi dư 1 dấu Tab trống ở dòng 359 (Wolfchild Deale)
            val enCol = if (cols.size >= 5 && cols[2].isBlank()) cols[3] else cols.strAt(2)
            val parts = if (enCol.isBlank()) emptyList() else enCol.split('|').map { it.trim() }
            enNamesByCatId.add(parts)
        }

        val formsByCatId = LinkedHashMap<Int, MutableList<CatForm>>()
        for (cols in readTsvRows(catStatTsv)) {
            if (cols.size < 26) continue
            val id = cols.intAt(0, -1)
            if (id < 0) continue

            val formList = formsByCatId.getOrPut(id) { mutableListOf() }
            val formIndex = formList.size

            val meta = catMetas.getOrNull(id)
            val curveId = meta?.curveId ?: 2
            val curve = LEVEL_CURVES[curveId] ?: DEFAULT_CURVE

            val enForms = enNamesByCatId.getOrNull(id).orEmpty()
            val twName = cols.strAt(1)
            val jpName = cols.strAt(2)
            val resolvedName = enForms.getOrNull(formIndex)?.takeIf { it.isNotBlank() }
                ?: meta?.nameFandom?.takeIf { it.isNotBlank() }?.let {
                    if (formIndex == 0) it else "$it (Form ${formIndex + 1})"
                }
                ?: twName.takeIf { it.isNotBlank() }
                ?: jpName.takeIf { it.isNotBlank() }
                ?: "Cat #$id (Form ${formIndex + 1})"

            val hits = parseMultiHits(
                p1 = cols.intAt(9), p2 = cols.intAt(10), p3 = cols.intAt(11),
                d1 = cols.intAt(12), d2 = cols.intAt(13), d3 = cols.intAt(14),
                abilityEnabledMask = cols.intAt(20, 4),
                ldStartRaw = cols.strAt(21),
                ldWidthRaw = cols.strAt(22)
            )

            val traitMask = cols.intAt(19)
            val rawAbilities = cols.strAt(24)

            formList.add(
                CatForm(
                    id = id,
                    formIndex = formIndex,
                    name = resolvedName,
                    nameJp = jpName,
                    rarity = meta?.rarity ?: 0,
                    curveId = curveId,
                    curve = curve,
                    maxBaseLevel = meta?.maxBaseLevel ?: 50,
                    maxPlusLevel = meta?.maxPlusLevel ?: 0,
                    orbCount = meta?.orbCount ?: 0,
                    baseHp = cols.intAt(5),
                    hits = hits,
                    speed = cols.intAt(7),
                    range = cols.intAt(8),
                    knockbacks = cols.intAt(6),
                    baseCostCh1 = cols.intAt(3),
                    baseCooldownFrames = cols.intAt(25),
                    backswingFrames = cols.intAt(16),
                    tbaFrames = cols.intAt(15),
                    baseAttackFrequency = cols.intAt(17),
                    attackTypeMask = cols.intAt(18, 1),
                    traitMask = traitMask,
                    immunityMask = cols.intAt(23),
                    rawAbilities = rawAbilities,
                    traits = decodeTraits(traitMask, isStarredAlien = false),
                    abilities = decodeAbilities(rawAbilities),
                    talents = meta?.talents.orEmpty()
                )
            )
        }

        return formsByCatId.entries.map { (id, forms) ->
            CatGroup(
                id = id,
                rarity = forms.first().rarity,
                forms = forms
            )
        }
    }

    /**
     * Giải mã cột `talents` trong cat.tsv:
     * Phần tử [0] là prefix trait mask, sau đó cứ mỗi 14 số nguyên là 1 Talent:
     * [0]=id, [1]=maxLv (0 hoặc 1 = mở khóa 1 cấp), [2..9]=min0,max0..min3,max3, [13]=1 nếu là Ultra Talent.
     */
    fun parseTalents(raw: String): List<CatTalent> {
        if (raw.isBlank()) return emptyList()
        val nums = raw.split('|').mapNotNull { it.trim().toIntOrNull() }
        if (nums.size < 15) return emptyList()
        val count = (nums.size - 1) / 14
        return buildList {
            for (i in 0 until count) {
                val base = 1 + i * 14
                val tid = nums[base]
                if (tid <= 0) continue
                val rawMaxLv = nums[base + 1]
                val maxLv = if (rawMaxLv <= 1) 1 else rawMaxLv
                val mins = listOf(nums[base + 2], nums[base + 4], nums[base + 6], nums[base + 8])
                val maxs = listOf(nums[base + 3], nums[base + 5], nums[base + 7], nums[base + 9])
                val isUltra = nums[base + 13] == 1
                add(
                    CatTalent(
                        id = tid,
                        maxLevel = maxLv,
                        mins = mins,
                        maxs = maxs,
                        isUltra = isUltra
                    )
                )
            }
        }
    }

    fun parseEnemyDatabase(enemyTsv: String, tenemyTsv: String): List<EnemyUnit> {
        val jpToEn = HashMap<String, String>()
        val twToEn = HashMap<String, String>()
        for (cols in readTsvRows(tenemyTsv)) {
            val jp = cols.strAt(0)
            val tw = cols.strAt(1)
            val en = cols.strAt(2)
            if (en.isNotBlank()) {
                if (jp.isNotBlank() && !jpToEn.containsKey(jp)) jpToEn[jp] = en
                if (tw.isNotBlank() && !twToEn.containsKey(tw)) twToEn[tw] = en
            }
        }

        val enemies = mutableListOf<EnemyUnit>()
        for (cols in readTsvRows(enemyTsv)) {
            if (cols.size < 27) continue
            val id = cols.intAt(0, -1)
            if (id < 0) continue

            val twName = cols.strAt(1)
            val jpName = cols.strAt(2)
            val fandomName = cols.strAt(3).replace('_', ' ')
            val resolvedName = jpToEn[jpName]
                ?: twToEn[twName]
                ?: fandomName.takeIf { it.isNotBlank() }
                ?: twName.takeIf { it.isNotBlank() }
                ?: jpName.takeIf { it.isNotBlank() }
                ?: "Enemy #$id"

            val hits = parseMultiHits(
                p1 = cols.intAt(9), p2 = cols.intAt(10), p3 = cols.intAt(11),
                d1 = cols.intAt(12), d2 = cols.intAt(13), d3 = cols.intAt(14),
                abilityEnabledMask = cols.intAt(20, 4),
                ldStartRaw = cols.strAt(21),
                ldWidthRaw = cols.strAt(22)
            )

            val traitMask = cols.intAt(19)
            val isStarred = cols.strAt(26) == "1"
            val rawAbilities = cols.strAt(24)
            val (barrierHp, akuShieldHp, akuRegenPct) = extractShields(rawAbilities)

            enemies.add(
                EnemyUnit(
                    id = id,
                    name = resolvedName,
                    nameJp = jpName,
                    baseHp = cols.intAt(5),
                    hits = hits,
                    speed = cols.intAt(7),
                    range = cols.intAt(8),
                    knockbacks = cols.intAt(6),
                    backswingFrames = cols.intAt(16),
                    tbaFrames = cols.intAt(15),
                    baseAttackFrequency = cols.intAt(17),
                    attackTypeMask = cols.intAt(18, 1),
                    traitMask = traitMask,
                    isStarredAlien = isStarred,
                    immunityMask = cols.intAt(23),
                    rawAbilities = rawAbilities,
                    earnMoney = cols.intAt(25),
                    barrierHp = barrierHp,
                    akuShieldHp = akuShieldHp,
                    akuShieldRegenPct = akuRegenPct,
                    traits = decodeTraits(traitMask, isStarredAlien = isStarred),
                    abilities = decodeAbilities(rawAbilities)
                )
            )
        }
        return enemies
    }

    private fun parseMultiHits(
        p1: Int, p2: Int, p3: Int,
        d1: Int, d2: Int, d3: Int,
        abilityEnabledMask: Int,
        ldStartRaw: String,
        ldWidthRaw: String
    ): List<AttackHit> {
        val ldStarts = parsePipeInts(ldStartRaw)
        val ldWidths = parsePipeInts(ldWidthRaw)

        fun ldPairFor(hitIndex: Int): Pair<Int?, Int?> {
            if (ldStarts.isEmpty() || ldWidths.isEmpty()) return null to null
            val start = ldStarts.getOrElse(hitIndex) { ldStarts.first() }
            val width = ldWidths.getOrElse(hitIndex) { ldWidths.first() }
            return if (width == 0) null to null else start to width
        }

        val hits = mutableListOf<AttackHit>()

        val (s1, w1) = ldPairFor(0)
        hits.add(
            AttackHit(
                baseDamage = d1,
                hitFrame = p1,
                canProc = (abilityEnabledMask and 4) != 0,
                ldStart = s1,
                ldWidth = w1
            )
        )

        if (d2 > 0 || p2 > 0) {
            val (s2, w2) = ldPairFor(1)
            hits.add(
                AttackHit(
                    baseDamage = d2,
                    hitFrame = p2,
                    canProc = (abilityEnabledMask and 2) != 0,
                    ldStart = s2,
                    ldWidth = w2
                )
            )
        }

        if (d3 > 0 || p3 > 0) {
            val (s3, w3) = ldPairFor(2)
            hits.add(
                AttackHit(
                    baseDamage = d3,
                    hitFrame = p3,
                    canProc = (abilityEnabledMask and 1) != 0,
                    ldStart = s3,
                    ldWidth = w3
                )
            )
        }

        return hits
    }

    private fun decodeTraits(mask: Int, isStarredAlien: Boolean): List<String> = buildList {
        if ((mask and (1 shl 0)) != 0) add("Red")
        if ((mask and (1 shl 1)) != 0) add("Floating")
        if ((mask and (1 shl 2)) != 0) add("Black")
        if ((mask and (1 shl 3)) != 0) add("Metal")
        if ((mask and (1 shl 4)) != 0) add("Angel")
        if ((mask and (1 shl 5)) != 0) add(if (isStarredAlien) "Starred Alien" else "Alien")
        if ((mask and (1 shl 6)) != 0) add("Zombie")
        if ((mask and (1 shl 7)) != 0) add("Relic")
        if ((mask and (1 shl 8)) != 0) add("Traitless")
        if ((mask and (1 shl 9)) != 0) add("EVA Angel")
        if ((mask and (1 shl 10)) != 0) add("Witch")
        if ((mask and (1 shl 11)) != 0) add("Aku")
        if ((mask and (1 shl 12)) != 0) add("Base")
        if ((mask and (1 shl 13)) != 0) add("Behemoth")
        if ((mask and (1 shl 14)) != 0) add("Colossus")
        if ((mask and (1 shl 15)) != 0) add("Sage")
        if ((mask and (1 shl 16)) != 0) add("Supervillain")
    }

    private fun extractShields(rawAbilities: String): Triple<Int, Int, Int> {
        if (rawAbilities.isBlank()) return Triple(0, 0, 0)
        var barrier = 0
        var akuShield = 0
        var akuRegen = 0
        for (token in rawAbilities.split('|')) {
            val parts = splitAbilityToken(token) ?: continue
            when (parts.first) {
                38 -> barrier = parts.second.getOrElse(0) { 0 }
                39 -> {
                    akuShield = parts.second.getOrElse(0) { 0 }
                    akuRegen = parts.second.getOrElse(1) { 0 }
                }
            }
        }
        return Triple(barrier, akuShield, akuRegen)
    }

    private fun decodeAbilities(rawAbilities: String): List<String> {
        if (rawAbilities.isBlank()) return emptyList()
        return buildList {
            for (token in rawAbilities.split('|')) {
                val parsed = splitAbilityToken(token) ?: continue
                val id = parsed.first
                val p = parsed.second
                val label = when (id) {
                    1 -> "Strengthen +${p.at(1)}% (<= ${p.at(0)}% HP)"
                    2 -> "Survive ${p.at(0)}%"
                    3 -> "Base Destroyer"
                    4 -> "Critical ${p.at(0)}%"
                    5 -> "Zombie Killer"
                    6 -> "Soulstrike"
                    7 -> "Barrier Breaker ${p.at(0)}%"
                    8 -> "Shield Piercer ${p.at(0)}%"
                    9 -> "Savage Blow ${p.at(0)}% (+${p.at(1)}%)"
                    10 -> "Double Bounty"
                    11 -> "Metal"
                    12 -> "Mini-Wave ${p.at(0)}% Lv.${p.at(1)}"
                    13 -> "Wave ${p.at(0)}% Lv.${p.at(1)}"
                    14 -> "Mini-Surge ${p.at(0)}% Lv.${p.at(3)} [${p.at(1)}..${p.at(2)}]"
                    15 -> "Surge ${p.at(0)}% Lv.${p.at(3)} [${p.at(1)}..${p.at(2)}]"
                    16 -> "Wave Blocker"
                    17 -> "Colossus Slayer"
                    18 -> "Behemoth Slayer (Dodge ${p.at(0)}% / ${fmtSecFrames(p.at(1))})"
                    19 -> "Witch Killer"
                    20 -> "EVA Angel Killer"
                    21 -> "Weaken ${p.at(0)}% -> ${p.at(1)}% (${fmtSecFrames(p.at(2))})"
                    22 -> "Freeze ${p.at(0)}% (${fmtSecFrames(p.at(1))})"
                    23 -> "Slow ${p.at(0)}% (${fmtSecFrames(p.at(1))})"
                    24 -> "Target Only"
                    25 -> "Strong Against"
                    26 -> "Resistant"
                    27 -> "Insanely Tough"
                    28 -> "Massive Damage"
                    29 -> "Insane Damage"
                    30 -> "Knockback ${p.at(0)}%"
                    31 -> "Warp ${p.at(0)}% (${fmtSecFrames(p.at(1))})"
                    32 -> "Dodge ${p.at(0)}% (${fmtSecFrames(p.at(1))})"
                    33 -> "Curse ${p.at(0)}% (${fmtSecFrames(p.at(1))})"
                    34 -> "Burrow x${p.at(0)} (${p.at(1)})"
                    35 -> "Revive x${p.at(0)} (${p.at(2)}% HP)"
                    36 -> "Toxic ${p.at(0)}% (${p.at(1)}% HP)"
                    37 -> "Kamikaze"
                    38 -> "Barrier ${p.at(0)} HP"
                    39 -> "Aku Shield ${p.at(0)} HP (Regen ${p.at(1)}%)"
                    40 -> "Counter-Surge"
                    41 -> "Death Surge ${p.at(0)}% Lv.${p.at(3)}"
                    42 -> "Sage Slayer"
                    43 -> "Conjure (ID #${p.at(0)})"
                    44 -> "Metal Killer ${p.at(0)}%"
                    45 -> "Explosion ${p.at(0)}% (${p.at(1)})"
                    else -> "Ability #$token"
                }
                add(label)
            }
        }
    }

    private fun fmtSecFrames(frames: Int): String =
        String.format(Locale.US, "%.2fs (%df)", frames / 30.0, frames)

    private fun splitAbilityToken(token: String): Pair<Int, List<Int>>? {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) return null
        val sepIdx = trimmed.indexOfFirst { it == '@' || it == '&' }
        return if (sepIdx < 0) {
            val id = trimmed.toIntOrNull() ?: return null
            id to emptyList()
        } else {
            val id = trimmed.substring(0, sepIdx).toIntOrNull() ?: return null
            val rest = trimmed.substring(sepIdx + 1)
            val params = if (rest.isEmpty()) emptyList() else rest.split('!').mapNotNull { it.toIntOrNull() }
            id to params
        }
    }

    private fun readTsvRows(tsvContent: String): List<List<String>> {
        val lines = tsvContent.lineSequence().drop(1)
        val result = mutableListOf<List<String>>()
        for (raw in lines) {
            val clean = raw.trimEnd('\r', '\n')
            if (clean.isEmpty()) continue
            result.add(clean.split('\t'))
        }
        return result
    }

    private fun parsePipeInts(raw: String): List<Int> {
        if (raw.isBlank()) return emptyList()
        return raw.split('|').mapNotNull { it.trim().toIntOrNull() }
    }

    private fun List<String>.strAt(index: Int): String = getOrElse(index) { "" }.trim()
    private fun List<String>.intAt(index: Int, default: Int = 0): Int = getOrElse(index) { "" }.trim().toIntOrNull() ?: default
    private fun List<Int>.at(index: Int): Int = getOrElse(index) { 0 }
}
