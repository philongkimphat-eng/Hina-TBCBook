package com.hina.tbcbook.core.stats

import kotlinx.serialization.Serializable

@Serializable
data class AttackHit(
    val baseDamage: Int,
    val hitFrame: Int,
    val canProc: Boolean = true,
    val ldStart: Int? = null,
    val ldWidth: Int? = null
)

/**
 * Định nghĩa 1 Talent / Ultra Talent đọc trực tiếp từ cột `talents` của cat.tsv.
 * Công thức nội suy chuẩn stats.pdf mục 1: nhân 32-bit wrapping, chia nguyên 64-bit.
 */
@Serializable
data class CatTalent(
    val id: Int,
    val maxLevel: Int,         // 1 nếu là talent mở khóa 1 cấp (raw 0 hoặc 1), hoặc 5/10
    val mins: List<Int>,       // [min0, min1, min2, min3]
    val maxs: List<Int>,       // [max0, max1, max2, max3]
    val isUltra: Boolean = false
) {
    fun evalParam(level: Int, paramIndex: Int): Int {
        if (level <= 0) return 0
        val clamped = level.coerceIn(1, maxLevel)
        val minVal = mins.getOrElse(paramIndex) { 0 }
        val maxVal = maxs.getOrElse(paramIndex) { minVal }
        if (maxLevel <= 1) return minVal
        val prod = (clamped - 1) * (maxVal - minVal) // 32-bit wrapping multiply
        return minVal + (prod.toLong() / (maxLevel - 1).toLong()).toInt() // 64-bit integer divide
    }
}

@Serializable
data class CatForm(
    val id: Int,
    val formIndex: Int, // 0: Normal, 1: Evolved, 2: True, 3: Ultra
    val name: String,
    val nameJp: String = "",
    val rarity: Int,
    val curveId: Int,
    val curve: List<Int>,
    val maxBaseLevel: Int = 50,
    val maxPlusLevel: Int = 0,
    val orbCount: Int = 0,       // Đọc từ cột `orb_count` trong cat.tsv (0, 1 hoặc 2 ô Orb)
    val baseHp: Int,
    val hits: List<AttackHit>,
    val speed: Int,
    val range: Int,
    val knockbacks: Int,
    val baseCostCh1: Int,
    val baseCooldownFrames: Int,
    val backswingFrames: Int,
    val tbaFrames: Int,          // 0 = không có TBA
    val baseAttackFrequency: Int,
    val attackTypeMask: Int = 1, // bit1(2)=Area, bit2(4)=LD, bit3(8)=Omni
    val traitMask: Int = 0,
    val immunityMask: Int = 0,
    val rawAbilities: String = "",
    val traits: List<String> = emptyList(),
    val abilities: List<String> = emptyList(),
    val talents: List<CatTalent> = emptyList()
) {
    val isAreaAttack: Boolean get() = (attackTypeMask and 2) != 0
    val isLongDistance: Boolean get() = (attackTypeMask and 4) != 0
    val isOmniStrike: Boolean get() = (attackTypeMask and 8) != 0
    val rarityLabel: String
        get() = when (rarity) {
            0 -> "Normal"
            1 -> "Special"
            2 -> "Rare"
            3 -> "Super Rare"
            4 -> "Uber Rare"
            5 -> "Legend Rare"
            else -> "Rarity $rarity"
        }
}

@Serializable
data class CatGroup(
    val id: Int,
    val rarity: Int,
    val forms: List<CatForm>
)

@Serializable
data class EnemyUnit(
    val id: Int,
    val name: String,
    val nameJp: String = "",
    val baseHp: Int,
    val hits: List<AttackHit>,
    val speed: Int,
    val range: Int,
    val knockbacks: Int,
    val backswingFrames: Int,
    val tbaFrames: Int,
    val baseAttackFrequency: Int,
    val attackTypeMask: Int = 1,
    val traitMask: Int = 0,
    val isStarredAlien: Boolean = false,
    val immunityMask: Int = 0,
    val rawAbilities: String = "",
    val earnMoney: Int = 0,
    val barrierHp: Int = 0,
    val akuShieldHp: Int = 0,
    val akuShieldRegenPct: Int = 0,
    val traits: List<String> = emptyList(),
    val abilities: List<String> = emptyList()
) {
    val isAreaAttack: Boolean get() = (attackTypeMask and 2) != 0
    val isLongDistance: Boolean get() = (attackTypeMask and 4) != 0
    val isOmniStrike: Boolean get() = (attackTypeMask and 8) != 0
}

data class CatStatContext(
    val level: Int = 30,
    val treasureHpPct: Int = 150,         // Full EoC Shield 300% = +150%
    val treasureAtkPct: Int = 150,        // Full EoC Sword 300% = +150%
    val treasureRechargeFrames: Int = 84, // Giảm hồi chiêu từ EoC Energy Drink
    val researchLevel: Int = 30,          // Research 20+10
    val chapterCostTier: Int = 1,         // 0 = Ch1, 1 = Ch2 (SoL/UL), 2 = Ch3
    val comboDefUpPct: Int = 0,
    val comboAtkUpPct: Int = 0,
    val comboSpeedUpPct: Int = 0,
    val comboResearchUpPct: Int = 0,
    val comboCostDownPcts: List<Int> = emptyList(),
    val talentLevels: Map<Int, Int> = emptyMap(),
    val talHealthBuffPct: Int = 0,
    val talHealthBuffPlusPct: Int = 0,
    val talAttackBuffPct: Int = 0,
    val talAttackBuffPlusPct: Int = 0,
    val talMoveSpeedUp: Int = 0,
    val talTbaDownPct: Int = 0,
    val talRecoverSpeedUpFrames: Int = 0,
    val talCostDown: Int = 0,
    val legendOrbHpPct: Int = 0,
    val legendOrbAtkPct: Int = 0,
    val attackUpOrbPct: Int = 0
)

data class ComputedHit(
    val damage: Int,
    val damageWithOrb: Int,
    val hitFrame: Int,
    val canProc: Boolean,
    val ldStart: Int? = null,
    val ldWidth: Int? = null
)

data class ComputedCatStats(
    val hp: Int,
    val hits: List<ComputedHit>,
    val totalDamage: Int,
    val totalDamageWithOrb: Int,
    val dps: Int,
    val speed: Int,
    val knockbacks: Int,
    val deployCost: Int,
    val rechargeFrames: Int,
    val effectiveTbaFrames: Int,
    val attackCycleFrames: Int,
    val strengthenThresholdPct: Int = 0,
    val strengthenBoostPct: Int = 0,
    val strengthenedTotalDamage: Int = 0,
    val strengthenedDps: Int = 0,
    val effectiveTraits: List<String> = emptyList(),
    val activeTalentEffects: List<String> = emptyList()
)

data class ComputedEnemyStats(
    val hp: Int,
    val hits: List<ComputedHit>,
    val totalDamage: Int,
    val dps: Int,
    val barrierHp: Int,
    val akuShieldHp: Int,
    val akuShieldRegenPct: Int,
    val attackCycleFrames: Int
)

/**
 * Kết quả tính thời gian / khoảng đẩy lùi của 1 hiệu ứng khống chế (Freeze, Slow, Weaken, Curse, Dodge, Knockback)
 * sau khi áp Fruit Treasure (+20% thời gian / +30% đẩy lùi) và Cat Combo khống chế.
 */
data class ComputedCcEffect(
    val name: String,
    val chancePct: Int,
    val extraDetail: String = "",        // vd: "xuống 50% ATK" cho Weaken
    val isDistanceEffect: Boolean = false,
    val baseFrames: Int = 0,
    val treasureFrames: Int = 0,         // Hệ có Fruit Treasure (Red/Float/Black/Metal/Angel/Alien/Zombie) + Combo
    val noTreasureFrames: Int = 0,       // Hệ không Treasure (Aku/Relic/Traitless) + Combo
    val treasureDistanceMult: Double = 1.0,
    val noTreasureDistanceMult: Double = 1.0,
    val comboBonusPct: Int = 0,
    val uptimeTreasurePct: Double = 0.0,
    val uptimeNoTreasurePct: Double = 0.0
)
