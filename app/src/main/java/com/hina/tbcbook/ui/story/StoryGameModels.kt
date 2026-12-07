package com.hina.tbcbook.ui.story

import android.content.Context
import com.hina.tbcbook.core.stats.CatGroup

data class StoryBattleSession(
    val chapterCode: String,
    val chapterTitle: String,
    val stageCode: String,
    val stageTitle: String,
    val isTutorial: Boolean
)

data class BahamutBaseStats(
    val catId: Int = 25,
    val formIndex: Int = 1,
    val displayName: String = "Crazed Bahamut Cat",
    val maxHp: Int = 3200,
    val moveSpeed: Int = 6,
    val attackDamage: Int = 5000,
    val attackRange: Int = 450,
    val knockbacks: Int = 3,
    val tbaFrames: Int = 220
)

object StoryUnitStatsResolver {

    const val BAHAMUT_CAT_ID = 25
    const val BAHAMUT_FORM_2_INDEX = 1

    /**
     * Lấy chỉ số gốc của Bahamut Form 2 (Unit #025, formIndex = 1) từ dữ liệu game,
     * đồng thời đảm bảo fallback chuẩn xác theo thông số gốc PONOS của Crazed Bahamut Cat.
     */
    fun resolveBahamutForm2Stats(
        context: Context,
        catGroups: List<CatGroup>
    ): BahamutBaseStats {
        val bahamutGroup = catGroups.firstOrNull { it.id == BAHAMUT_CAT_ID }
            ?: catGroups.firstOrNull { grp ->
                grp.forms.any { f -> f.name.contains("Bahamut", ignoreCase = true) }
            }

        val catId = bahamutGroup?.id ?: BAHAMUT_CAT_ID
        val form = bahamutGroup?.forms?.getOrNull(BAHAMUT_FORM_2_INDEX)
            ?: bahamutGroup?.forms?.lastOrNull()

        val cleanName = form?.name
            ?.let { StoryScriptRegistry.cleanUnitDisplayName(it) }
            ?.takeIf { it.isNotBlank() }
            ?: "Crazed Bahamut Cat"

        var hp = 0
        var speed = 0
        var atk = 0
        var range = 0
        var kb = 0
        var tba = 0

        // 1. Đọc từ object CatForm đã parse trong bộ nhớ (nếu có)
        if (form != null) {
            hp = readIntField(form, "hp", "baseHp", "health", "maxHp")
            speed = readIntField(form, "speed", "moveSpeed", "spd")
            atk = readIntField(form, "atk", "attack", "damage", "baseAtk")
            range = readIntField(form, "range", "attackRange", "rng")
            kb = readIntField(form, "kb", "knockback", "knockbacks")
            tba = readIntField(form, "tba", "attackFreq", "tbaFrames")
        }

        // 2. Bổ sung từ assets/data/catstat.tsv nếu trường nào chưa có
        if (hp <= 0 || speed <= 0) {
            val tsvParsed = parseFromCatStatTsv(context, catId, BAHAMUT_FORM_2_INDEX)
            if (tsvParsed != null) {
                if (hp <= 0) hp = tsvParsed.maxHp
                if (speed <= 0) speed = tsvParsed.moveSpeed
                if (atk <= 0) atk = tsvParsed.attackDamage
                if (range <= 0) range = tsvParsed.attackRange
                if (kb <= 0) kb = tsvParsed.knockbacks
                if (tba <= 0) tba = tsvParsed.tbaFrames
            }
        }

        // 3. Đảm bảo chỉ số gốc chuẩn của Bahamut Form 2 (Crazed Bahamut Cat Lv.1)
        return BahamutBaseStats(
            catId = catId,
            formIndex = BAHAMUT_FORM_2_INDEX,
            displayName = cleanName,
            maxHp = if (hp > 0) hp else 3200,
            moveSpeed = if (speed > 0) speed else 6,
            attackDamage = if (atk > 0) atk else 5000,
            attackRange = if (range > 0) range else 450,
            knockbacks = if (kb > 0) kb else 3,
            tbaFrames = if (tba > 0) tba else 220
        )
    }

    private fun readIntField(target: Any, vararg names: String): Int {
        val cls = target.javaClass
        for (name in names) {
            val value = runCatching {
                val field = cls.declaredFields.firstOrNull { it.name.equals(name, ignoreCase = true) }
                    ?: return@runCatching 0
                field.isAccessible = true
                when (val raw = field.get(target)) {
                    is Int -> raw
                    is Long -> raw.toInt()
                    is Float -> raw.toInt()
                    is Double -> raw.toInt()
                    is String -> raw.trim().toIntOrNull() ?: 0
                    else -> 0
                }
            }.getOrDefault(0)
            if (value > 0) return value
        }
        return 0
    }

    private fun parseFromCatStatTsv(
        context: Context,
        catId: Int,
        formIndex: Int
    ): BahamutBaseStats? {
        return runCatching {
            val lines = context.assets.open("data/catstat.tsv")
                .bufferedReader()
                .use { it.readLines() }
                .filter { it.isNotBlank() && !it.startsWith("#") }

            // Hỗ trợ cả dạng có cột (id, form, ...) lẫn dạng 3 dòng / 1 unit như PONOS unit CSV
            val directLine = lines.firstOrNull { line ->
                val cols = line.split('\t', ',')
                cols.size >= 8 &&
                    cols[0].trim().toIntOrNull() == catId &&
                    cols[1].trim().toIntOrNull() == formIndex
            }

            if (directLine != null) {
                val cols = directLine.split('\t', ',').map { it.trim() }
                val hp = cols.getOrNull(2)?.toIntOrNull() ?: 0
                val kb = cols.getOrNull(3)?.toIntOrNull() ?: 0
                val spd = cols.getOrNull(4)?.toIntOrNull() ?: 0
                val atk = cols.getOrNull(5)?.toIntOrNull() ?: 0
                val tba = cols.getOrNull(6)?.toIntOrNull() ?: 0
                val rng = cols.getOrNull(7)?.toIntOrNull() ?: 0
                if (hp > 0 && spd > 0) {
                    return@runCatching BahamutBaseStats(
                        catId = catId,
                        formIndex = formIndex,
                        maxHp = hp,
                        knockbacks = kb.coerceAtLeast(1),
                        moveSpeed = spd,
                        attackDamage = atk.coerceAtLeast(1),
                        tbaFrames = tba.coerceAtLeast(1),
                        attackRange = rng.coerceAtLeast(1)
                    )
                }
            }

            val rowIndex = catId * 3 + formIndex
            val positionalLine = lines.getOrNull(rowIndex) ?: return@runCatching null
            val cols = positionalLine.split('\t', ',').map { it.trim() }
            val hp = cols.getOrNull(0)?.toIntOrNull() ?: 0
            val kb = cols.getOrNull(1)?.toIntOrNull() ?: 0
            val spd = cols.getOrNull(2)?.toIntOrNull() ?: 0
            val atk = cols.getOrNull(3)?.toIntOrNull() ?: 0
            val tba = cols.getOrNull(4)?.toIntOrNull() ?: 0
            val rng = cols.getOrNull(5)?.toIntOrNull() ?: 0

            if (hp > 0 && spd > 0) {
                BahamutBaseStats(
                    catId = catId,
                    formIndex = formIndex,
                    maxHp = hp,
                    knockbacks = kb.coerceAtLeast(1),
                    moveSpeed = spd,
                    attackDamage = atk.coerceAtLeast(1),
                    tbaFrames = tba.coerceAtLeast(1),
                    attackRange = rng.coerceAtLeast(1)
                )
            } else {
                null
            }
        }.getOrNull()
    }
}
