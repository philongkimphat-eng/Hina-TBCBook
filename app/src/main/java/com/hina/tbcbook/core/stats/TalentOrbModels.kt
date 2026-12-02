package com.hina.tbcbook.core.stats

import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable
enum class OrbRank(val label: String, val index: Int) {
    D("D", 0),
    C("C", 1),
    B("B", 2),
    A("A", 3),
    S("S", 4)
}

enum class OrbCategory(val label: String) {
    EFFECT_ONLY("Effect Orb (cần có effect)"),
    TRAIT_STAT("Trait Stat Orb"),
    ABILITY_ORB("Ability Orb (mọi unit)")
}

@Serializable
enum class OrbType(
    val displayName: String,
    val category: OrbCategory,
    val primaryValues: List<Int>,     // D, C, B, A, S
    val secondaryValues: List<Int> = listOf(0, 0, 0, 0, 0)
) {
    // --- Ảnh 1: Effect Orbs (chỉ có tác dụng với unit sở hữu effect tương ứng) ---
    STRONG_EFFECT_UP(
        displayName = "Strong Effect Up",
        category = OrbCategory.EFFECT_ONLY,
        primaryValues = listOf(60, 120, 180, 240, 300), // /1000 -> +0.06x .. +0.30x ATK
        secondaryValues = listOf(2, 4, 6, 8, 10)        // -2% .. -10% damage taken
    ),
    MASSIVE_DAMAGE_UP(
        displayName = "Massive Damage Up",
        category = OrbCategory.EFFECT_ONLY,
        primaryValues = listOf(100, 200, 300, 400, 500) // /1000 -> +0.1x .. +0.5x ATK
    ),
    TOUGH_EFFECT_UP(
        displayName = "Tough Effect Up",
        category = OrbCategory.EFFECT_ONLY,
        primaryValues = listOf(5, 10, 15, 20, 25)       // -5% .. -25% damage taken
    ),

    // --- Ảnh 2: Trait Stat Orbs (lắp được cho mọi unit có ô Orb) ---
    DEFENSE_UP(
        displayName = "Defense Up",
        category = OrbCategory.TRAIT_STAT,
        primaryValues = listOf(4, 8, 12, 16, 20)        // -4% .. -20% damage taken
    ),
    ATTACK_UP(
        displayName = "Attack Up",
        category = OrbCategory.TRAIT_STAT,
        primaryValues = listOf(100, 200, 300, 400, 500) // +(1..5 x IS) AP cộng thẳng bước cuối
    ),

    // --- Ảnh 3..8: Ability Orbs (lắp được cho tất cả unit có ô Orb) ---
    COLOSSUS_SLAYER(
        displayName = "Colossus Slayer",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(105, 110, 125, 140, 160), // /100 -> 1.05x .. 1.60x DMG
        secondaryValues = listOf(95, 90, 85, 80, 70)     // /100 -> 0.95x .. 0.70x taken
    ),
    BOOST_SOL(
        displayName = "Boost Stories of Legend",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(5, 10, 20, 30, 50)        // +5% .. +50% HP/AP trong SoL
    ),
    BOOST_UL(
        displayName = "Boost Uncanny Legends",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(5, 10, 20, 30, 50)        // +5% .. +50% HP/AP trong UL
    ),
    BERSERKER(
        displayName = "Berserker",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(3, 6, 10, 14, 20)         // +3% .. +20% AP sau khi hạ 10 địch
    ),
    SHORTENED_COOLDOWN(
        displayName = "Shortened Cooldown",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(2, 4, 7, 10, 15)          // -2% .. -15% recharge time
    ),
    PRODUCTION_COST_DOWN(
        displayName = "Production Cost Down",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(5, 10, 15, 20, 30)        // -5% .. -30% deploy cost
    ),
    DODGE_ATTACK_ALL(
        displayName = "Dodge Attack (All)",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(1, 3, 5, 7, 10)           // 1% .. 10% Dodge chance
    ),
    MINI_DEATHSURGE(
        displayName = "Mini-Deathsurge",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(3, 6, 10, 14, 20)         // 3% .. 20% Mini-Deathsurge dmg
    ),
    SINGLE_SURGE_COUNTER(
        displayName = "Single Surge Counter",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(10, 30, 50, 70, 100)      // 10% .. 100% 1-time Counter-Surge
    ),
    CAT_CANNON_CHARGE(
        displayName = "Cat Cannon Charge",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(3, 5, 7, 10, 15)          // 3f .. 15f skipped
    ),
    CASH_BACK(
        displayName = "Cash Back",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(5, 10, 15, 20, 30)        // 5% .. 30% hoàn tiền khi chết
    ),
    FIRST_BOUNTY_UP(
        displayName = "First Bounty Up",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(5, 10, 15, 25, 40)        // +5% .. +40% tiền kill đầu
    ),
    RESIST_WAVES(
        displayName = "Resist Waves",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(5, 10, 20, 30, 50)
    ),
    RESIST_SURGE(
        displayName = "Resist Surge",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(5, 10, 20, 30, 50)
    ),
    RESIST_EXPLOSIONS(
        displayName = "Resists Explosions",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(5, 10, 20, 30, 50)
    ),
    RESIST_TOXIC(
        displayName = "Resist Toxic",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(5, 10, 20, 30, 50)
    ),
    RESIST_KNOCKBACK(
        displayName = "Resist Knockback",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(5, 10, 20, 30, 50)
    ),
    RESIST_FREEZE(
        displayName = "Resist Freeze",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(5, 10, 20, 30, 50)
    ),
    RESIST_SLOW(
        displayName = "Resist Slow",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(5, 10, 20, 30, 50)
    ),
    RESIST_WEAKEN(
        displayName = "Resist Weaken",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(5, 10, 20, 30, 50)
    ),
    RESIST_CURSE(
        displayName = "Resist Curse",
        category = OrbCategory.ABILITY_ORB,
        primaryValues = listOf(5, 10, 20, 30, 50)
    );

    fun primaryAt(rank: OrbRank): Int = primaryValues[rank.index]
    fun secondaryAt(rank: OrbRank): Int = secondaryValues[rank.index]

    fun isEligibleFor(
        hasStrongAgainst: Boolean,
        hasMassiveDamage: Boolean,
        hasResistant: Boolean
    ): Boolean = when (this) {
        STRONG_EFFECT_UP -> hasStrongAgainst
        MASSIVE_DAMAGE_UP -> hasMassiveDamage
        TOUGH_EFFECT_UP -> hasResistant
        else -> true
    }

    fun formatEffect(rank: OrbRank): String {
        val p = primaryAt(rank)
        val s = secondaryAt(rank)
        return when (this) {
            STRONG_EFFECT_UP -> "+${fmtDec(p / 1000.0)}x ATK / -$s% dmg nhận"
            MASSIVE_DAMAGE_UP -> "+${fmtDec(p / 1000.0)}x ATK"
            TOUGH_EFFECT_UP -> "-$p% dmg nhận"
            DEFENSE_UP -> "-$p% dmg nhận"
            ATTACK_UP -> "+${p / 100}x IS (cộng thẳng)"
            COLOSSUS_SLAYER -> "${fmtDec(p / 100.0)}x DMG / ${fmtDec(s / 100.0)}x nhận"
            BOOST_SOL -> "+$p% HP/AP (SoL)"
            BOOST_UL -> "+$p% HP/AP (UL)"
            BERSERKER -> "+$p% AP (sau 10 kill)"
            SHORTENED_COOLDOWN -> "-$p% thời gian hồi"
            PRODUCTION_COST_DOWN -> "-$p% giá xuất quân"
            DODGE_ATTACK_ALL -> "$p% Dodge (All)"
            MINI_DEATHSURGE -> "$p% Mini-Deathsurge"
            SINGLE_SURGE_COUNTER -> "$p% Counter-Surge (1 lần)"
            CAT_CANNON_CHARGE -> "Giảm ${String.format(Locale.US, "%.2fs", p / 30.0)} (${p}f) Cannon"
            CASH_BACK -> "Hoàn $p% tiền khi chết"
            FIRST_BOUNTY_UP -> "+$p% tiền kill đầu"
            RESIST_WAVES -> "-$p% dmg Wave"
            RESIST_SURGE -> "-$p% dmg Surge"
            RESIST_EXPLOSIONS -> "-$p% dmg Explosion"
            RESIST_TOXIC -> "-$p% dmg Toxic"
            RESIST_KNOCKBACK -> "-$p% khoảng KB"
            RESIST_FREEZE -> "-$p% thời gian Freeze"
            RESIST_SLOW -> "-$p% thời gian Slow"
            RESIST_WEAKEN -> "-$p% thời gian Weaken"
            RESIST_CURSE -> "-$p% thời gian Curse"
        }
    }

    private fun fmtDec(v: Double): String =
        String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
}

@Serializable
data class EquippedOrb(
    val type: OrbType,
    val rank: OrbRank
) {
    fun shortLabel(): String = "${type.displayName} (${rank.label})"
    fun detailLabel(): String = "${type.displayName} [${rank.label}]: ${type.formatEffect(rank)}"
}

/**
 * Tổng hợp hiệu lực toàn bộ Talent Orb đang gắn trên 1 unit (tối đa 1 hoặc 2 ô ở Form >= 3).
 * - Trait / Effect Orb & Cash Back: cộng dồn khi gắn 2 viên cùng loại.
 * - Các Ability Orb còn lại: lấy mức cao nhất (orbmax theo stats.pdf).
 */
data class OrbAggregate(
    val equipped: List<EquippedOrb> = emptyList(),
    val strongAtkAddThousandths: Int = 0, // +60..+300 per orb -> /1000
    val strongDefReducePct: Int = 0,      // 2..10 per orb
    val massiveAtkAddThousandths: Int = 0,// +100..+500 per orb -> /1000
    val toughDefReducePct: Int = 0,       // 5..25 per orb
    val defenseUpReducePct: Int = 0,      // 4..20 per orb
    val attackUpPct: Int = 0,             // 100..500 per orb (% của raw attack col)
    val colossusAtkPct: Int = 0,          // 105..160
    val colossusDefPct: Int = 0,          // 95..70
    val legendBoostPct: Int = 0,          // SoL / UL +5..+50% HP & AP
    val berserkerAtkPct: Int = 0,         // +3..+20% AP
    val shortenedCooldownPct: Int = 0,    // -2..15% recharge
    val productionCostDownPct: Int = 0,   // -5..30% cost
    val dodgeAllChancePct: Int = 0,
    val miniDeathsurgePct: Int = 0,
    val singleSurgeCounterPct: Int = 0,
    val cannonChargeFrames: Int = 0,
    val cashBackPct: Int = 0,
    val firstBountyUpPct: Int = 0,
    val resistWavePct: Int = 0,
    val resistSurgePct: Int = 0,
    val resistExplosionPct: Int = 0,
    val resistToxicPct: Int = 0,
    val resistKnockbackPct: Int = 0,
    val resistFreezePct: Int = 0,
    val resistSlowPct: Int = 0,
    val resistWeakenPct: Int = 0,
    val resistCursePct: Int = 0
) {
    val isEmpty: Boolean get() = equipped.isEmpty()
    val hasColossusOrb: Boolean get() = colossusAtkPct > 0 && colossusDefPct > 0
}

object TalentOrbScheme {

    fun aggregate(
        orbs: List<EquippedOrb>,
        formIndex: Int,
        maxSlots: Int,
        hasStrongAgainst: Boolean,
        hasMassiveDamage: Boolean,
        hasResistant: Boolean
    ): OrbAggregate {
        if (formIndex < 2 || maxSlots <= 0 || orbs.isEmpty()) return OrbAggregate()

        val activeOrbs = orbs.take(maxSlots)
        var strongAtk = 0
        var strongDef = 0
        var massiveAtk = 0
        var toughDef = 0
        var defUp = 0
        var atkUp = 0
        var colAtk = 0
        var colDef = 0
        var legendBoost = 0
        var berserk = 0
        var shortCd = 0
        var costDown = 0
        var dodgeAll = 0
        var miniDeath = 0
        var surgeCounter = 0
        var cannonFrames = 0
        var cashBack = 0
        var firstBounty = 0
        var resWave = 0
        var resSurge = 0
        var resExp = 0
        var resToxic = 0
        var resKb = 0
        var resFreeze = 0
        var resSlow = 0
        var resWeaken = 0
        var resCurse = 0

        for (orb in activeOrbs) {
            val p = orb.type.primaryAt(orb.rank)
            val s = orb.type.secondaryAt(orb.rank)
            when (orb.type) {
                OrbType.STRONG_EFFECT_UP -> if (hasStrongAgainst) {
                    strongAtk += p
                    strongDef += s
                }
                OrbType.MASSIVE_DAMAGE_UP -> if (hasMassiveDamage) {
                    massiveAtk += p
                }
                OrbType.TOUGH_EFFECT_UP -> if (hasResistant) {
                    toughDef += p
                }
                OrbType.DEFENSE_UP -> defUp += p
                OrbType.ATTACK_UP -> atkUp += p
                OrbType.COLOSSUS_SLAYER -> {
                    if (p > colAtk) {
                        colAtk = p
                        colDef = s
                    }
                }
                OrbType.BOOST_SOL, OrbType.BOOST_UL -> legendBoost = maxOf(legendBoost, p)
                OrbType.BERSERKER -> berserk = maxOf(berserk, p)
                OrbType.SHORTENED_COOLDOWN -> shortCd = maxOf(shortCd, p)
                OrbType.PRODUCTION_COST_DOWN -> costDown = maxOf(costDown, p)
                OrbType.DODGE_ATTACK_ALL -> dodgeAll = maxOf(dodgeAll, p)
                OrbType.MINI_DEATHSURGE -> miniDeath = maxOf(miniDeath, p)
                OrbType.SINGLE_SURGE_COUNTER -> surgeCounter = maxOf(surgeCounter, p)
                OrbType.CAT_CANNON_CHARGE -> cannonFrames = maxOf(cannonFrames, p)
                OrbType.CASH_BACK -> cashBack += p
                OrbType.FIRST_BOUNTY_UP -> firstBounty = maxOf(firstBounty, p)
                OrbType.RESIST_WAVES -> resWave = maxOf(resWave, p)
                OrbType.RESIST_SURGE -> resSurge = maxOf(resSurge, p)
                OrbType.RESIST_EXPLOSIONS -> resExp = maxOf(resExp, p)
                OrbType.RESIST_TOXIC -> resToxic = maxOf(resToxic, p)
                OrbType.RESIST_KNOCKBACK -> resKb = maxOf(resKb, p)
                OrbType.RESIST_FREEZE -> resFreeze = maxOf(resFreeze, p)
                OrbType.RESIST_SLOW -> resSlow = maxOf(resSlow, p)
                OrbType.RESIST_WEAKEN -> resWeaken = maxOf(resWeaken, p)
                OrbType.RESIST_CURSE -> resCurse = maxOf(resCurse, p)
            }
        }

        return OrbAggregate(
            equipped = activeOrbs,
            strongAtkAddThousandths = strongAtk,
            strongDefReducePct = strongDef.coerceAtMost(99),
            massiveAtkAddThousandths = massiveAtk,
            toughDefReducePct = toughDef.coerceAtMost(99),
            defenseUpReducePct = defUp.coerceAtMost(99),
            attackUpPct = atkUp,
            colossusAtkPct = colAtk,
            colossusDefPct = colDef,
            legendBoostPct = legendBoost,
            berserkerAtkPct = berserk,
            shortenedCooldownPct = shortCd,
            productionCostDownPct = costDown,
            dodgeAllChancePct = dodgeAll,
            miniDeathsurgePct = miniDeath,
            singleSurgeCounterPct = surgeCounter,
            cannonChargeFrames = cannonFrames,
            cashBackPct = cashBack,
            firstBountyUpPct = firstBounty,
            resistWavePct = resWave,
            resistSurgePct = resSurge,
            resistExplosionPct = resExp,
            resistToxicPct = resToxic,
            resistKnockbackPct = resKb,
            resistFreezePct = resFreeze,
            resistSlowPct = resSlow,
            resistWeakenPct = resWeaken,
            resistCursePct = resCurse
        )
    }
}
