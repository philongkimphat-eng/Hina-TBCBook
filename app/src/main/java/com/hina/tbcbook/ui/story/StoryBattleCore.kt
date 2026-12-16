package com.hina.tbcbook.ui.story

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.anim.UnitAnimBundle
import com.hina.tbcbook.core.stats.AttackHit
import com.hina.tbcbook.core.stats.EnemyUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

internal const val WORLD_WIDTH_UNITS = 7600f
internal const val WORLD_CENTER_X = WORLD_WIDTH_UNITS * 0.5f // 3800f
internal const val WORLD_SPAWN_LEFT_X = 140f
internal const val WORLD_MIN_X = 180f
internal const val WORLD_MAX_X = WORLD_WIDTH_UNITS - 180f
internal const val BOSS_SPAWN_RIGHT_X = 6300f
internal const val MOB_SPAWN_RIGHT_X = 6650f

internal const val BOSS_BODY_BLOCK_GAP_PX = 76f
internal const val TBC_VIEW_HEIGHT_UNITS = 540f
internal const val KNOCKBACK_DURATION_FRAMES = 12f
internal const val KNOCKBACK_SPEED_UNITS_PER_SEC = 340f
internal const val PLAYER_FATAL_LAUNCH_SPEED_PER_SEC = 1080f
internal const val ENEMY_DYING_DURATION_SEC = 2.0f

internal const val MAX_WALLET_COST = 1500
internal const val COST_REGEN_PER_SEC = 50f
internal const val MATCH_TIME_LIMIT_SEC = 300f

internal const val TIMEOUT_WARNING_THRESHOLD_SEC = 30f
internal const val ASSASSIN_BEAR_ENEMY_ID = 24
internal const val ASSASSIN_BEAR_BUFF_PERCENT = 120000
internal const val ASSASSIN_BEAR_SPAWN_RIGHT_X = WORLD_MAX_X + 120f

internal const val BOSS_DEATH_SLOWMO_FACTOR = 0.62f
internal const val BLUE_BOOK_OVERLAY_SLOWMO_FACTOR = 0.50f
internal const val RED_BOOK_OVERLAY_SLOWMO_FACTOR = 0.25f
internal const val BASE_PLACEMENT_SLOWMO_FACTOR = 0.25f
internal const val BOSS_DEATH_TARGET_ZOOM = 1.58f

internal const val TUTORIAL_TYPEWRITER_CHARS_PER_SEC = 38f
internal const val SUPPORT_HERO_ESCORT_OFFSET = 135f

internal const val BASE_RISE_DURATION_SEC = 0.45f
internal const val BASE_DESTROY_DURATION_SEC = 1.45f
internal const val BASE_RECALL_COOLDOWN_SEC = 120f
internal const val BASE_DUST_DURATION_SEC = 0.78f

internal const val BOSS_WARNING_DURATION_MS = 3850L

internal enum class BattleOutcome {
    ONGOING,
    BOSS_DYING_CINEMATIC,
    PLAYER_DYING_CINEMATIC,
    VICTORY,
    DEFEAT_HP,
    DEFEAT_TIMEOUT
}

/**
 * Trả về chỉ số của Assassin Bear (ID 024) được buff 120,000% (hệ số 1200x).
 * Xuất hiện ở cuối đường bên phải khi đồng hồ đếm ngược chạm 00:00, lao sang trái
 * và hạ gục toàn bộ đồng minh lẫn người chơi (bỏ qua cọc Base).
 */
internal fun resolveAssassinBearSuddenDeathStats(
    enemyUnits: List<EnemyUnit>
): StoryUnitStats {
    val rawBear = enemyUnits.firstOrNull { it.id == ASSASSIN_BEAR_ENEMY_ID }
        ?: enemyUnits.firstOrNull { it.name.contains("assassin bear", ignoreCase = true) }

    val magnification = ASSASSIN_BEAR_BUFF_PERCENT / 100.0 // 1200x
    if (rawBear != null) {
        val base = StoryUnitStatsResolver.resolveEnemyStats(enemyUnits, rawBear.id)
        val buffedHp = (base.maxHp.toDouble() * magnification)
            .roundToInt()
            .coerceIn(100_000, Int.MAX_VALUE)
        val buffedHits = base.hits.map { h ->
            val dmg = (h.baseDamage.toDouble() * magnification)
                .roundToInt()
                .coerceIn(50_000, Int.MAX_VALUE)
            h.copy(baseDamage = dmg)
        }.ifEmpty {
            listOf(AttackHit(baseDamage = 99_999_999, hitFrame = 2))
        }
        return base.copy(
            unitId = rawBear.id,
            displayName = rawBear.name.ifBlank { "Assassin Bear" },
            maxHp = buffedHp,
            moveSpeed = base.moveSpeed.coerceAtLeast(60),
            attackRange = base.attackRange.coerceAtLeast(115),
            tbaFrames = base.tbaFrames.coerceIn(1, 4),
            knockbacks = 1,
            isAreaAttack = true,
            hits = buffedHits
        )
    }

    return StoryUnitStats(
        unitId = ASSASSIN_BEAR_ENEMY_ID,
        formIndex = 0,
        displayName = "Assassin Bear",
        maxHp = 120_000_000,
        moveSpeed = 65,
        attackRange = 120,
        tbaFrames = 1,
        knockbacks = 1,
        summonCost = 0,
        cooldownSeconds = 0f,
        isAreaAttack = true,
        isLongDistance = false,
        isOmniStrike = false,
        hits = listOf(AttackHit(baseDamage = 99_999_999, hitFrame = 2))
    )
}

internal fun computeNpDropOffsetWorld(ageSec: Float, startHeight: Float): Float {
    return when {
        ageSec < 0.62f -> {
            val p = (ageSec / 0.62f).coerceIn(0f, 1f)
            startHeight * (1f - p * p)
        }
        ageSec < 0.86f -> {
            val p = ((ageSec - 0.62f) / 0.24f).coerceIn(0f, 1f)
            sin(p * Math.PI).toFloat() * 26f
        }
        else -> 0f
    }
}

internal fun computeVictoryScore(
    remainingTimeSec: Float,
    currentHp: Int,
    maxHp: Int
): Int {
    val safeMaxHp = maxHp.coerceAtLeast(1)
    if (remainingTimeSec >= MATCH_TIME_LIMIT_SEC - 0.1f && currentHp >= safeMaxHp) {
        return 10000
    }
    val timeRatio = (remainingTimeSec / MATCH_TIME_LIMIT_SEC).coerceIn(0f, 1f)
    val hpRatio = (currentHp.toFloat() / safeMaxHp.toFloat()).coerceIn(0f, 1f)
    val weighted = (timeRatio * 0.50f + hpRatio * 0.50f) * 10000f
    return weighted.roundToInt().coerceIn(100, 9999)
}

internal fun computeSmoothDyingBouncePx(elapsedSec: Float, scale: Float): Float {
    val t = elapsedSec.coerceIn(0f, ENEMY_DYING_DURATION_SEC)
    return when {
        t < 0.68f -> {
            val p = t / 0.68f
            sin(p * Math.PI).toFloat() * 62f * scale
        }
        t < 1.16f -> {
            val p = (t - 0.68f) / 0.48f
            sin(p * Math.PI).toFloat() * 27f * scale
        }
        t < 1.48f -> {
            val p = (t - 1.16f) / 0.32f
            sin(p * Math.PI).toFloat() * 9f * scale
        }
        else -> 0f
    }
}

internal fun resolveBundleAnimation(
    bundle: UnitAnimBundle,
    state: UnitCombatState
) = when (state) {
    UnitCombatState.WALK ->
        bundle.animations[AnimType.WALK]
            ?: bundle.animations[AnimType.IDLE]
            ?: bundle.animations.values.firstOrNull()
    UnitCombatState.IDLE ->
        bundle.animations[AnimType.IDLE]
            ?: bundle.animations[AnimType.WALK]
            ?: bundle.animations.values.firstOrNull()
    UnitCombatState.ATTACK ->
        bundle.animations[AnimType.ATTACK]
            ?: bundle.animations[AnimType.IDLE]
            ?: bundle.animations.values.firstOrNull()
    UnitCombatState.KNOCKBACK,
    UnitCombatState.DYING ->
        bundle.animations[AnimType.KNOCKBACK]
            ?: bundle.animations[AnimType.IDLE]
            ?: bundle.animations.values.firstOrNull()
}

internal fun isTargetInAttackRange(
    attackerX: Float,
    targetX: Float,
    facingRight: Boolean,
    stats: StoryUnitStats,
    worldToPixelScale: Float,
    bidirectional: Boolean = false
): Boolean {
    if (bidirectional) {
        val pixelDist = abs(targetX - attackerX) * worldToPixelScale
        return pixelDist <= stats.attackRange.toFloat()
    }
    val signedPixelDist = (if (facingRight) (targetX - attackerX) else (attackerX - targetX)) * worldToPixelScale
    val firstHit = stats.hits.firstOrNull()
    val ldStart = firstHit?.ldStart
    val ldWidth = firstHit?.ldWidth
    return if (ldStart != null && ldWidth != null && ldWidth != 0) {
        val minD = minOf(ldStart, ldStart + ldWidth).toFloat()
        val maxD = maxOf(ldStart, ldStart + ldWidth).toFloat()
        signedPixelDist in minD..maxD
    } else {
        signedPixelDist in -36f..stats.attackRange.toFloat()
    }
}

internal fun findTargetsForHit(
    attackerX: Float,
    facingRight: Boolean,
    stats: StoryUnitStats,
    hit: AttackHit,
    worldToPixelScale: Float,
    candidateIndices: List<Int>,
    targetXProvider: (Int) -> Float
): List<Int> {
    if (candidateIndices.isEmpty()) return emptyList()

    val ldStart = hit.ldStart
    val ldWidth = hit.ldWidth
    val useLdBox = ldStart != null && ldWidth != null && ldWidth != 0

    val inBox = candidateIndices.filter { idx ->
        val tx = targetXProvider(idx)
        val signedPixelDist = (if (facingRight) (tx - attackerX) else (attackerX - tx)) * worldToPixelScale
        if (useLdBox) {
            val minD = minOf(ldStart!!, ldStart + ldWidth!!).toFloat()
            val maxD = maxOf(ldStart, ldStart + ldWidth).toFloat()
            signedPixelDist in minD..maxD
        } else {
            signedPixelDist in -42f..stats.attackRange.toFloat()
        }
    }

    if (inBox.isEmpty()) return emptyList()

    val isArea = stats.isAreaAttack || stats.isLongDistance || stats.isOmniStrike
    return if (isArea) {
        inBox
    } else {
        val nearest = inBox.minByOrNull { idx -> abs(targetXProvider(idx) - attackerX) }
        listOfNotNull(nearest)
    }
}

internal fun loadBattleAssetBitmap(context: Context, candidatePaths: List<String>): ImageBitmap? {
    for (path in candidatePaths) {
        val bmp = runCatching {
            context.assets.open(path).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
        if (bmp != null) return bmp.asImageBitmap()
    }
    return null
}

internal fun loadBasicBattleBackground(context: Context): ImageBitmap? {
    val imageExts = setOf("png", "jpg", "jpeg", "webp")
    val directCandidates = listOf(
        "bg/bg000.png",
        "bg/bg_000.png",
        "bg/000.png",
        "bg/bg0.png",
        "bg/basic.png",
        "battle/bg/bg000.png",
        "battle/bg/bg_000.png",
        "battle/bg/000.png",
        "battle/bg000.png",
        "backgrounds/bg000.png",
        "backgrounds/000.png",
        "solos/bg000.png",
        "solos/bg.png",
        "bg000.png"
    )

    for (path in directCandidates) {
        val bmp = runCatching {
            context.assets.open(path).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
        if (bmp != null) return bmp.asImageBitmap()
    }

    val scanDirs = listOf("bg", "battle/bg", "battle", "backgrounds", "solos", "")
    for (dir in scanDirs) {
        val files = runCatching { context.assets.list(dir)?.toList() }.getOrNull().orEmpty()
        val matched = files
            .filter { fn ->
                val ext = fn.substringAfterLast('.', "").lowercase(Locale.US)
                val base = fn.substringBeforeLast('.').lowercase(Locale.US)
                ext in imageExts && (base.startsWith("bg") || base == "000" || base.contains("stage"))
            }
            .sorted()
            .firstOrNull()

        if (matched != null) {
            val fullPath = if (dir.isEmpty()) matched else "$dir/$matched"
            val bmp = runCatching {
                context.assets.open(fullPath).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bmp != null) return bmp.asImageBitmap()
        }
    }

    return null
}

internal data class NpBattleUpgradeResult(
    val updatedSquad: List<StoryUnitStats>,
    val updatedSummonedUnits: List<SummonedStoryUnit>,
    val npSpent: Int,
    val remainingNp: Int,
    val didFormEvolve: Boolean,
    val evolvedToFormIndex: Int
)

internal fun resolveEvolutionStatusLabel(stats: StoryUnitStats): String {
    val maxForms = stats.maxAvailableFormCount
    return when {
        stats.level < FORM_2_UNLOCK_LEVEL && maxForms >= 2 ->
            "Lv.10 → Form 2 (${stats.formNameAt(1)})"
        stats.level < FORM_3_UNLOCK_LEVEL && maxForms >= 3 ->
            "Lv.30 → Form 3 (${stats.formNameAt(2)})"
        stats.level < FORM_4_UNLOCK_LEVEL && maxForms >= 4 ->
            "Lv.60 → Form 4 (${stats.formNameAt(3)})"
        else ->
            "Form ${stats.formIndex + 1} MAX (Nâng thêm chỉ tăng chỉ số)"
    }
}

internal fun computeNpSpendForStep(
    currentStats: StoryUnitStats,
    step: NpUpgradeStep,
    availableNp: Int
): Int {
    if (availableNp <= 0 || currentStats.level >= MAX_BATTLE_CAT_LEVEL) return 0
    val remainingLevelsToCap = (MAX_BATTLE_CAT_LEVEL - currentStats.level).coerceAtLeast(0)
    return minOf(step.amount, availableNp, remainingLevelsToCap).coerceAtLeast(0)
}

internal fun applyNpUpgradeToBattleSlot(
    squadStats: List<StoryUnitStats>,
    slotIndex: Int,
    step: NpUpgradeStep,
    availableNp: Int,
    summonedUnits: List<SummonedStoryUnit>
): NpBattleUpgradeResult? {
    val current = squadStats.getOrNull(slotIndex) ?: return null
    val npSpent = computeNpSpendForStep(current, step, availableNp)
    if (npSpent <= 0) return null

    // Quy tắc: 1 NP = +1 Level ngay trong trận
    val upgraded = current.atBattleLevel(current.level + npSpent)
    val didEvolve = upgraded.formIndex > current.formIndex

    val nextSquad = squadStats.mapIndexed { idx, item ->
        if (idx == slotIndex) upgraded else item
    }

    // Đồng bộ ngay các đồng minh cùng unitId đang có mặt trên sân (đổi form + giữ nguyên tỷ lệ % HP)
    val nextSummoned = summonedUnits.map { unit ->
        if (unit.stats.unitId == upgraded.unitId && unit.state != UnitCombatState.DYING) {
            val hpRatio = (unit.currentHp.toFloat() / unit.stats.maxHp.coerceAtLeast(1).toFloat())
                .coerceIn(0.05f, 1f)
            val scaledCurrentHp = (upgraded.maxHp * hpRatio).roundToInt().coerceIn(1, upgraded.maxHp)
            unit.copy(
                stats = upgraded,
                currentHp = scaledCurrentHp,
                remainingKbs = unit.remainingKbs.coerceAtMost(upgraded.knockbacks)
            )
        } else {
            unit
        }
    }

    return NpBattleUpgradeResult(
        updatedSquad = nextSquad,
        updatedSummonedUnits = nextSummoned,
        npSpent = npSpent,
        remainingNp = (availableNp - npSpent).coerceAtLeast(0),
        didFormEvolve = didEvolve,
        evolvedToFormIndex = upgraded.formIndex
    )
}
