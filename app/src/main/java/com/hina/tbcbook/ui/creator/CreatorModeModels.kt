package com.hina.tbcbook.ui.creator

import com.hina.tbcbook.core.stats.EnemyUnit
import com.hina.tbcbook.ui.story.StoryUnitStats
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

const val CREATOR_MIN_MAGNIFICATION_PCT = 1
const val CREATOR_DEFAULT_MAGNIFICATION_PCT = 100
const val CREATOR_SLIDER_MAX_PCT = 1000
const val CREATOR_MAX_INPUT_MAGNIFICATION_PCT = 1_000_000

/**
 * Danh sách tab trong nút Custom của Creator Mode (để sẵn chỗ mở rộng Mục 2 sau này).
 */
enum class CreatorCustomTab(val label: String) {
    ENEMIES("MỤC 1 • ENEMY")
}

/**
 * Trạng thái kiểm tra model/animation của từng enemy khi bấm xem trước.
 */
sealed interface CreatorEnemyModelStatus {
    data object Unknown : CreatorEnemyModelStatus
    data object Checking : CreatorEnemyModelStatus
    data class Ok(val missingStates: List<String> = emptyList()) : CreatorEnemyModelStatus {
        val isComplete: Boolean get() = missingStates.isEmpty()
    }
    data object Missing : CreatorEnemyModelStatus
    data class Error(val message: String) : CreatorEnemyModelStatus
}

/**
 * Cấu hình enemy sắp được kéo thả xuống sân đấu.
 */
data class CreatorEnemySpawnConfig(
    val enemyId: Int,
    val hpMagnificationPct: Int = CREATOR_DEFAULT_MAGNIFICATION_PCT,
    val atkMagnificationPct: Int = CREATOR_DEFAULT_MAGNIFICATION_PCT,
    val isLocked: Boolean = false
) {
    fun normalized(): CreatorEnemySpawnConfig = copy(
        hpMagnificationPct = hpMagnificationPct.coerceIn(
            CREATOR_MIN_MAGNIFICATION_PCT,
            CREATOR_MAX_INPUT_MAGNIFICATION_PCT
        ),
        atkMagnificationPct = atkMagnificationPct.coerceIn(
            CREATOR_MIN_MAGNIFICATION_PCT,
            CREATOR_MAX_INPUT_MAGNIFICATION_PCT
        )
    )

    fun applyMagnification(baseStats: StoryUnitStats): StoryUnitStats {
        val safe = normalized()
        val hpScale = safe.hpMagnificationPct / 100.0
        val atkScale = safe.atkMagnificationPct / 100.0

        val scaledHp = (baseStats.maxHp.toDouble() * hpScale)
            .roundToLong()
            .coerceIn(1L, Int.MAX_VALUE.toLong())
            .toInt()

        val scaledHits = baseStats.hits.map { hit ->
            val minDmg = if (hit.baseDamage > 0) 1L else 0L
            val scaledDmg = (hit.baseDamage.toDouble() * atkScale)
                .roundToLong()
                .coerceIn(minDmg, Int.MAX_VALUE.toLong())
                .toInt()
            hit.copy(baseDamage = scaledDmg)
        }

        return baseStats.copy(
            maxHp = scaledHp,
            hits = scaledHits
        )
    }
}

/**
 * Trạng thái tạm khi nhấn [ĐẶT] và đang kéo mũi tên thả enemy trên sân.
 */
data class CreatorEnemyPlacementState(
    val isActive: Boolean = false,
    val config: CreatorEnemySpawnConfig? = null,
    val targetWorldX: Float? = null,
    val isDragging: Boolean = false
)

fun formatCreatorEnemyId(enemyId: Int): String =
    String.format(Locale.US, "%03d", enemyId)

fun formatCreatorInt(value: Int): String =
    NumberFormat.getIntegerInstance(Locale.US).format(value)

fun scaleCreatorStatPreview(baseValue: Int, magnificationPct: Int): Int {
    if (baseValue <= 0) return 0
    val safePct = magnificationPct.coerceIn(
        CREATOR_MIN_MAGNIFICATION_PCT,
        CREATOR_MAX_INPUT_MAGNIFICATION_PCT
    )
    return (baseValue.toDouble() * (safePct / 100.0))
        .roundToLong()
        .coerceIn(1L, Int.MAX_VALUE.toLong())
        .toInt()
}

/**
 * Lọc và sắp xếp danh sách enemy theo ID (kể cả gõ dạng "16", "#16", "016"),
 * tên tiếng Anh/resolved, tên tiếng Nhật hoặc trait.
 */
fun filterCreatorEnemies(
    enemies: List<EnemyUnit>,
    rawQuery: String
): List<EnemyUnit> {
    val uniqueEnemies = enemies.distinctBy { it.id }
    val trimmed = rawQuery.trim()
    if (trimmed.isEmpty()) {
        return uniqueEnemies.sortedBy { it.id }
    }

    val normalizedIdQuery = trimmed.removePrefix("#").trim()
    val numericQuery = normalizedIdQuery.toIntOrNull()
    val lower = trimmed.lowercase(Locale.US)

    return uniqueEnemies
        .mapNotNull { unit ->
            val idPlain = unit.id.toString()
            val idPadded = formatCreatorEnemyId(unit.id)
            val nameLower = unit.name.lowercase(Locale.US)
            val jpLower = unit.nameJp.lowercase(Locale.US)
            val traitsLower = unit.traits.joinToString(" ").lowercase(Locale.US)

            val rank = when {
                numericQuery != null && unit.id == numericQuery -> 0
                normalizedIdQuery.isNotEmpty() &&
                    normalizedIdQuery.all { it.isDigit() } &&
                    (idPlain.startsWith(normalizedIdQuery) || idPadded.startsWith(normalizedIdQuery)) -> 1
                nameLower.startsWith(lower) -> 2
                idPlain.contains(normalizedIdQuery) || idPadded.contains(normalizedIdQuery) -> 3
                nameLower.contains(lower) || jpLower.contains(lower) -> 4
                traitsLower.contains(lower) -> 5
                else -> return@mapNotNull null
            }
            rank to unit
        }
        .sortedWith(compareBy<Pair<Int, EnemyUnit>> { it.first }.thenBy { it.second.id })
        .map { it.second }
}
