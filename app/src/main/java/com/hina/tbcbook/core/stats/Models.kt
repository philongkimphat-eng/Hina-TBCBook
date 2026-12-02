package com.hina.tbcbook.core.stats

import kotlinx.serialization.Serializable

@Serializable
data class UnitDatabase(
    val cats: List<CatUnit> = emptyList(),
    val enemies: List<EnemyUnit> = emptyList()
)

@Serializable
data class CatUnit(
    val id: Int,
    val name: String,
    val rarity: String,
    val curve: List<Int>,
    val formIndex: Int = 0, // 0: Normal, 1: Evolved, 2: True, 3: Ultra
    val baseHp: Int,
    val baseAttacks: List<Int>,
    val speed: Int,
    val range: Int,
    val knockbacks: Int,
    val baseCostCh1: Int,
    val baseCooldownFrames: Int,
    val foreswingFrames: Int,
    val backswingFrames: Int,
    val tbaFrames: Int = 0, // 0 = không có TBA
    val isAreaAttack: Boolean = false,
    val traits: List<String> = emptyList(),
    val abilities: List<String> = emptyList()
)

@Serializable
data class EnemyUnit(
    val id: Int,
    val name: String,
    val baseHp: Int,
    val baseAttacks: List<Int>,
    val speed: Int,
    val range: Int,
    val knockbacks: Int,
    val foreswingFrames: Int,
    val backswingFrames: Int,
    val tbaFrames: Int = 0,
    val isAreaAttack: Boolean = false,
    val traits: List<String> = emptyList(),
    val barrierHp: Int = 0,
    val akuShieldHp: Int = 0
)

data class CatStatContext(
    val level: Int = 30,
    val treasureHpPct: Int = 150,        // Full EoC Shield 300% = +150%
    val treasureAtkPct: Int = 150,       // Full EoC Sword 300% = +150%
    val treasureRechargeFrames: Int = 84,// Giảm hồi chiêu từ Treasure
    val researchLevel: Int = 30,         // Research 20+10
    val chapterCostTier: Int = 1,        // 0 = Ch1, 1 = Ch2 (chuẩn SoL/UL), 2 = Ch3
    val comboDefUpPct: Int = 0,
    val comboAtkUpPct: Int = 0,
    val comboSpeedUpPct: Int = 0,
    val comboResearchUpPct: Int = 0,
    val comboCostDownPcts: List<Int> = emptyList(),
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
    val attackUpOrbPct: Int = 0          // D=100, C=200, B=300, A=400, S=500
)

data class ComputedCatStats(
    val hp: Int,
    val attacks: List<Int>,
    val attacksWithOrb: List<Int>,
    val totalDamage: Int,
    val dps: Int,
    val speed: Int,
    val deployCost: Int,
    val rechargeFrames: Int,
    val effectiveTbaFrames: Int,
    val attackCycleFrames: Int
)

data class ComputedEnemyStats(
    val hp: Int,
    val attacks: List<Int>,
    val totalDamage: Int,
    val dps: Int,
    val barrierHp: Int,
    val akuShieldHp: Int,
    val attackCycleFrames: Int
)
