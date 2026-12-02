package com.hina.tbcbook.core.stats

import java.util.Locale
import kotlin.math.roundToLong

enum class EffectKind {
    // Hiệu ứng phụ thuộc Trait (có Treasure vs Aku/Relic/Traitless)
    STRONG_AGAINST,
    MASSIVE_DAMAGE,
    INSANE_DAMAGE,
    RESISTANT,
    INSANELY_TOUGH,

    // Hiệu ứng khắc chế nhóm phụ (Slayer / Killer)
    BEHEMOTH_SLAYER,
    SAGE_SLAYER,
    COLOSSUS_SLAYER,
    WITCH_KILLER,
    EVA_ANGEL_KILLER,
    KAIJIN_SLAYER,
    BASE_DESTROYER,

    // Ability tăng sát thương / tạo đòn phụ (không phụ thuộc Trait)
    STRENGTHEN,
    CRITICAL,
    SAVAGE_BLOW,
    WAVE,
    MINI_WAVE,
    SURGE,
    MINI_SURGE,
    EXPLOSION
}

enum class ExplosionMode {
    CENTER_ONLY,      // Chỉ tính tâm nổ (+100% -> tổng x2)
    FULL_THREE_WAVES  // Tính cả 3 sóng nổ 100% + 70% + 40% (+210% -> tổng x3.1)
}

/**
 * Hồ sơ toàn bộ Effect & Ability gây sát thương / tăng độ trâu mà 1 unit sở hữu
 * (đã tự động gộp giữa chỉ số gốc, Talent đang bật ở Form >= 3 và Cat Combo đang kích hoạt).
 */
data class UnitEffectProfile(
    val hasStrongAgainst: Boolean = false,
    val hasMassiveDamage: Boolean = false,
    val hasInsaneDamage: Boolean = false,
    val hasResistant: Boolean = false,
    val hasInsanelyTough: Boolean = false,

    val hasBehemothSlayer: Boolean = false,
    val hasSageSlayer: Boolean = false,
    val hasColossusSlayer: Boolean = false,
    val hasWitchKiller: Boolean = false,
    val hasEvaAngelKiller: Boolean = false,
    val kaijinSlayerPct: Int = 0,
    val hasBaseDestroyer: Boolean = false,

    val strengthenThresholdPct: Int = 0,
    val strengthenBoostPct: Int = 0,
    val critChancePct: Int = 0,
    val savageBlowChancePct: Int = 0,
    val savageBlowBoostPct: Int = 0,
    val waveChancePct: Int = 0,
    val waveLevel: Int = 0,
    val miniWaveChancePct: Int = 0,
    val miniWaveLevel: Int = 0,
    val surgeChancePct: Int = 0,
    val surgeLevel: Int = 0,
    val miniSurgeChancePct: Int = 0,
    val miniSurgeLevel: Int = 0,
    val explosionChancePct: Int = 0,
    val defaultUseFruitTreasure: Boolean = true
) {
    val availableEffects: List<EffectKind>
        get() = buildList {
            if (hasStrongAgainst) add(EffectKind.STRONG_AGAINST)
            if (hasMassiveDamage) add(EffectKind.MASSIVE_DAMAGE)
            if (hasInsaneDamage) add(EffectKind.INSANE_DAMAGE)
            if (hasResistant) add(EffectKind.RESISTANT)
            if (hasInsanelyTough) add(EffectKind.INSANELY_TOUGH)

            if (hasBehemothSlayer) add(EffectKind.BEHEMOTH_SLAYER)
            if (hasSageSlayer) add(EffectKind.SAGE_SLAYER)
            if (hasColossusSlayer) add(EffectKind.COLOSSUS_SLAYER)
            if (hasWitchKiller) add(EffectKind.WITCH_KILLER)
            if (hasEvaAngelKiller) add(EffectKind.EVA_ANGEL_KILLER)
            if (kaijinSlayerPct > 0) add(EffectKind.KAIJIN_SLAYER)
            if (hasBaseDestroyer) add(EffectKind.BASE_DESTROYER)

            if (strengthenBoostPct > 0 && strengthenThresholdPct > 0) add(EffectKind.STRENGTHEN)
            if (critChancePct > 0) add(EffectKind.CRITICAL)
            if (savageBlowChancePct > 0 && savageBlowBoostPct > 0) add(EffectKind.SAVAGE_BLOW)
            if (waveChancePct > 0 && waveLevel > 0) add(EffectKind.WAVE)
            if (miniWaveChancePct > 0 && miniWaveLevel > 0) add(EffectKind.MINI_WAVE)
            if (surgeChancePct > 0 && surgeLevel > 0) add(EffectKind.SURGE)
            if (miniSurgeChancePct > 0 && miniSurgeLevel > 0) add(EffectKind.MINI_SURGE)
            if (explosionChancePct > 0) add(EffectKind.EXPLOSION)
        }

    val hasTraitDependentEffect: Boolean
        get() = hasStrongAgainst || hasMassiveDamage || hasInsaneDamage || hasResistant || hasInsanelyTough
}

/**
 * Trạng thái bật/tắt từng Effect và các tùy chọn mô phỏng trên giao diện.
 */
data class EffectToggleState(
    val enabledEffects: Set<EffectKind> = emptySet(),
    val useFruitTreasure: Boolean = true,
    val witchComboActive: Boolean = false,
    val evaComboActive: Boolean = false,
    val explosionMode: ExplosionMode = ExplosionMode.CENTER_ONLY
)

data class EffectiveHitResult(
    val baseDamage: Int,
    val maxDamage: Long,
    val averageDamage: Long,
    val hitFrame: Int,
    val canProc: Boolean
)

data class EffectiveStatResult(
    val baseHp: Int,
    val effectiveHp: Long,
    val hpMultiplier: Double,
    val hits: List<EffectiveHitResult>,
    val totalBaseDamage: Long,
    val totalMaxDamage: Long,
    val totalAverageDamage: Long,
    val baseDps: Long,
    val maxDps: Long,
    val averageDps: Long,
    val maxDamageMultiplier: Double,
    val averageDamageMultiplier: Double,
    val hasProbabilisticEffect: Boolean
)

object EffectCalculator {

    private val FRUIT_TREASURE_TRAITS = setOf("Red", "Floating", "Black", "Metal", "Angel", "Alien", "Zombie")

    /**
     * Trích xuất toàn bộ hồ sơ Effect/Ability cho phe Cat (gộp gốc + Talent ở Form >= 3 + Cat Combo).
     */
    fun extractCatProfile(
        unit: CatForm,
        ctx: CatStatContext,
        computed: ComputedCatStats,
        combo: ComboAggregate = ComboAggregate()
    ): UnitEffectProfile {
        val native = parseAbilityMap(unit.rawAbilities)
        val talentsActive = unit.formIndex >= 2
        val talentsById = if (talentsActive) unit.talents.associateBy { it.id } else emptyMap()

        fun talLevel(id: Int): Int = if (talentsActive) (ctx.talentLevels[id] ?: 0) else 0
        fun hasTal(id: Int): Boolean = talentsById.containsKey(id) && talLevel(id) > 0
        fun talParam(id: Int, p: Int): Int = talentsById[id]?.evalParam(talLevel(id), p) ?: 0

        val hasStrong = native.containsKey(25) || hasTal(5)
        val hasResist = native.containsKey(26) || hasTal(6)
        val hasTough = native.containsKey(27)
        val hasMassive = native.containsKey(28) || hasTal(7)
        val hasInsane = native.containsKey(29)

        val hasBehemoth = native.containsKey(18) || hasTal(64)
        val hasSage = native.containsKey(42) || hasTal(66)
        val hasColossus = native.containsKey(17) || hasTal(63)
        val hasWitch = native.containsKey(19)
        val hasEva = native.containsKey(20)
        val hasBaseDest = native.containsKey(3)

        // Quy tắc stats.pdf: Combo Critical Rate Up chỉ cộng nếu unit đã có sẵn Crit > 0 (từ gốc hoặc Talent)
        val rawCritChance = (native[4]?.at(0) ?: 0) + talParam(13, 0)
        val critChance = if (rawCritChance > 0) {
            (rawCritChance + combo.criticalRateUpPct).coerceIn(0, 100)
        } else {
            0
        }

        val nativeSavage = native[9]
        val savageChance = ((nativeSavage?.at(0) ?: 0) + talParam(50, 0)).coerceIn(0, 100)
        val savageBoost = (nativeSavage?.at(1) ?: 0) + talParam(50, 1)

        val nativeWave = native[13]
        val waveChance = ((nativeWave?.at(0) ?: 0) + talParam(17, 0)).coerceIn(0, 100)
        val waveLevel = (nativeWave?.at(1) ?: 0) + talParam(17, 1)

        val nativeMiniWave = native[12]
        val miniWaveChance = ((nativeMiniWave?.at(0) ?: 0) + talParam(62, 0)).coerceIn(0, 100)
        val miniWaveLevel = (nativeMiniWave?.at(1) ?: 0) + talParam(62, 1)

        val nativeSurge = native[15]
        val surgeChance = ((nativeSurge?.at(0) ?: 0) + talParam(56, 0)).coerceIn(0, 100)
        val surgeLevel = (nativeSurge?.at(3) ?: 0) + talParam(56, 1)

        val nativeMiniSurge = native[14]
        val miniSurgeChance = ((nativeMiniSurge?.at(0) ?: 0) + talParam(65, 0)).coerceIn(0, 100)
        val miniSurgeLevel = (nativeMiniSurge?.at(3) ?: 0) + talParam(65, 1)

        val nativeExplosion = native[45]
        val explosionChance = ((nativeExplosion?.at(0) ?: 0) + talParam(67, 0)).coerceIn(0, 100)

        val effectiveTraits = computed.effectiveTraits
        val useTreasureDefault = effectiveTraits.isEmpty() || effectiveTraits.any { it in FRUIT_TREASURE_TRAITS }

        return UnitEffectProfile(
            hasStrongAgainst = hasStrong,
            hasMassiveDamage = hasMassive,
            hasInsaneDamage = hasInsane,
            hasResistant = hasResist,
            hasInsanelyTough = hasTough,
            hasBehemothSlayer = hasBehemoth,
            hasSageSlayer = hasSage,
            hasColossusSlayer = hasColossus,
            hasWitchKiller = hasWitch,
            hasEvaAngelKiller = hasEva,
            kaijinSlayerPct = combo.kaijinSlayerPct,
            hasBaseDestroyer = hasBaseDest,
            strengthenThresholdPct = computed.strengthenThresholdPct,
            strengthenBoostPct = computed.strengthenBoostPct,
            critChancePct = critChance,
            savageBlowChancePct = savageChance,
            savageBlowBoostPct = savageBoost,
            waveChancePct = waveChance,
            waveLevel = waveLevel,
            miniWaveChancePct = miniWaveChance,
            miniWaveLevel = miniWaveLevel,
            surgeChancePct = surgeChance,
            surgeLevel = surgeLevel,
            miniSurgeChancePct = miniSurgeChance,
            miniSurgeLevel = miniSurgeLevel,
            explosionChancePct = explosionChance,
            defaultUseFruitTreasure = useTreasureDefault
        )
    }

    /**
     * Trích xuất hồ sơ Ability gây sát thương cho phe Enemy.
     */
    fun extractEnemyProfile(enemy: EnemyUnit): UnitEffectProfile {
        val native = parseAbilityMap(enemy.rawAbilities)
        val str = native[1]
        val savage = native[9]
        val wave = native[13]
        val miniWave = native[12]
        val surge = native[15]
        val miniSurge = native[14]
        val explosion = native[45]

        return UnitEffectProfile(
            hasBaseDestroyer = native.containsKey(3),
            strengthenThresholdPct = str?.at(0) ?: 0,
            strengthenBoostPct = str?.at(1) ?: 0,
            critChancePct = (native[4]?.at(0) ?: 0).coerceIn(0, 100),
            savageBlowChancePct = (savage?.at(0) ?: 0).coerceIn(0, 100),
            savageBlowBoostPct = savage?.at(1) ?: 0,
            waveChancePct = (wave?.at(0) ?: 0).coerceIn(0, 100),
            waveLevel = wave?.at(1) ?: 0,
            miniWaveChancePct = (miniWave?.at(0) ?: 0).coerceIn(0, 100),
            miniWaveLevel = miniWave?.at(1) ?: 0,
            surgeChancePct = (surge?.at(0) ?: 0).coerceIn(0, 100),
            surgeLevel = surge?.at(3) ?: 0,
            miniSurgeChancePct = (miniSurge?.at(0) ?: 0).coerceIn(0, 100),
            miniSurgeLevel = miniSurge?.at(3) ?: 0,
            explosionChancePct = (explosion?.at(0) ?: 0).coerceIn(0, 100),
            defaultUseFruitTreasure = false
        )
    }

    /**
     * Tính HP thực chiến, Damage/DPS tối đa và Damage/DPS trung bình có kết hợp đầy đủ Cat Combo.
     */
    fun computeEffectiveStats(
        baseHp: Int,
        hits: List<ComputedHit>,
        attackCycleFrames: Int,
        profile: UnitEffectProfile,
        toggle: EffectToggleState,
        includeAttackOrbBonus: Boolean = false,
        combo: ComboAggregate = ComboAggregate()
    ): EffectiveStatResult {
        val enabled = toggle.enabledEffects
        fun isOn(kind: EffectKind): Boolean = kind in enabled

        // 1. Hệ số HP thực chiến (kết hợp cả Combo Strong/Resistant/Witch/EVA Effects Up theo stats.pdf mục 12)
        var hpMult = 1.0
        if (profile.hasStrongAgainst && isOn(EffectKind.STRONG_AGAINST)) {
            val baseStrongHp = if (toggle.useFruitTreasure) 2.5 else 2.0
            val comboFactor = (100.0 - combo.strongEffectUpPct.coerceIn(0, 99)) / 100.0
            hpMult *= baseStrongHp / comboFactor
        }
        if (profile.hasResistant && isOn(EffectKind.RESISTANT)) {
            val baseResistHp = if (toggle.useFruitTreasure) 5.0 else 4.0
            val comboFactor = (100.0 - combo.resistantEffectUpPct.coerceIn(0, 99)) / 100.0
            hpMult *= baseResistHp / comboFactor
        }
        if (profile.hasInsanelyTough && isOn(EffectKind.INSANELY_TOUGH)) {
            hpMult *= if (toggle.useFruitTreasure) 7.0 else 6.0
        }
        if (profile.hasBehemothSlayer && isOn(EffectKind.BEHEMOTH_SLAYER)) {
            hpMult /= 0.6
        }
        if (profile.hasSageSlayer && isOn(EffectKind.SAGE_SLAYER)) {
            hpMult *= 2.0
        }
        if (profile.hasColossusSlayer && isOn(EffectKind.COLOSSUS_SLAYER)) {
            hpMult /= 0.7
        }
        if (profile.hasWitchKiller && isOn(EffectKind.WITCH_KILLER)) {
            val witchComboPct = maxOf(combo.witchKillerEffectUpPct, if (toggle.witchComboActive) 400 else 0)
            val defDiv = (5 - witchComboPct / 100).coerceAtLeast(1)
            hpMult *= 10.0 * (5.0 / defDiv.toDouble())
        }
        if (profile.hasEvaAngelKiller && isOn(EffectKind.EVA_ANGEL_KILLER)) {
            val evaComboPct = maxOf(combo.evaKillerEffectUpPct, if (toggle.evaComboActive) 400 else 0)
            val defDiv = (5 - evaComboPct / 100).coerceAtLeast(1)
            hpMult *= 5.0 * (5.0 / defDiv.toDouble())
        }
        if (profile.kaijinSlayerPct >= 1000 && isOn(EffectKind.KAIJIN_SLAYER)) {
            hpMult *= profile.kaijinSlayerPct / 1000.0
        }

        val effectiveHp = (baseHp.toDouble() * hpMult).roundToLong()

        // 2. Hệ số sát thương áp lên MỌI hit (Strengthen + Trait + Combo Effect Up + Slayer/Killer)
        var staticDmgMult = 1.0
        if (profile.strengthenBoostPct > 0 && profile.strengthenThresholdPct > 0 && isOn(EffectKind.STRENGTHEN)) {
            staticDmgMult *= (100.0 + profile.strengthenBoostPct) / 100.0
        }
        if (profile.hasStrongAgainst && isOn(EffectKind.STRONG_AGAINST)) {
            val baseStrongDmg = if (toggle.useFruitTreasure) 1.8 else 1.5
            staticDmgMult *= baseStrongDmg * (100.0 + combo.strongEffectUpPct) / 100.0
        }
        if (profile.hasMassiveDamage && isOn(EffectKind.MASSIVE_DAMAGE)) {
            val baseMassiveDmg = if (toggle.useFruitTreasure) 4.0 else 3.0
            staticDmgMult *= baseMassiveDmg * (100.0 + combo.massiveEffectUpPct) / 100.0
        }
        if (profile.hasInsaneDamage && isOn(EffectKind.INSANE_DAMAGE)) {
            staticDmgMult *= if (toggle.useFruitTreasure) 6.0 else 5.0
        }
        if (profile.hasBehemothSlayer && isOn(EffectKind.BEHEMOTH_SLAYER)) {
            staticDmgMult *= 2.5
        }
        if (profile.hasSageSlayer && isOn(EffectKind.SAGE_SLAYER)) {
            staticDmgMult *= 1.2
        }
        if (profile.hasColossusSlayer && isOn(EffectKind.COLOSSUS_SLAYER)) {
            staticDmgMult *= 1.6
        }
        if (profile.hasWitchKiller && isOn(EffectKind.WITCH_KILLER)) {
            val witchComboPct = maxOf(combo.witchKillerEffectUpPct, if (toggle.witchComboActive) 400 else 0)
            staticDmgMult *= 5.0 * (100.0 + witchComboPct) / 100.0
        }
        if (profile.hasEvaAngelKiller && isOn(EffectKind.EVA_ANGEL_KILLER)) {
            val evaComboPct = maxOf(combo.evaKillerEffectUpPct, if (toggle.evaComboActive) 400 else 0)
            staticDmgMult *= 5.0 * (100.0 + evaComboPct) / 100.0
        }
        if (profile.kaijinSlayerPct > 0 && isOn(EffectKind.KAIJIN_SLAYER)) {
            staticDmgMult *= if (profile.kaijinSlayerPct >= 1000) {
                profile.kaijinSlayerPct / 1000.0
            } else {
                (100.0 + profile.kaijinSlayerPct) / 100.0
            }
        }
        if (profile.hasBaseDestroyer && isOn(EffectKind.BASE_DESTROYER)) {
            staticDmgMult *= 4.0
        }

        // 3. Hệ số khuếch đại đòn đánh theo % (Crit, Savage Blow) — chỉ cho hit có canProc
        var procAmpMax = 1.0
        var procAmpAvg = 1.0
        var hasProbabilistic = false

        if (profile.critChancePct > 0 && isOn(EffectKind.CRITICAL)) {
            val p = profile.critChancePct / 100.0
            procAmpMax *= 2.0
            procAmpAvg *= (1.0 + p * 1.0)
            if (profile.critChancePct < 100) hasProbabilistic = true
        }
        if (profile.savageBlowChancePct > 0 && profile.savageBlowBoostPct > 0 && isOn(EffectKind.SAVAGE_BLOW)) {
            val p = profile.savageBlowChancePct / 100.0
            val boost = profile.savageBlowBoostPct / 100.0
            procAmpMax *= (1.0 + boost)
            procAmpAvg *= (1.0 + p * boost)
            if (profile.savageBlowChancePct < 100) hasProbabilistic = true
        }

        // 4. Đòn phụ cộng thêm (Wave, Mini-Wave, Surge, Mini-Surge, Explosion) — chỉ cho hit có canProc
        var extraBonusMax = 0.0
        var extraBonusAvg = 0.0

        if (profile.waveChancePct > 0 && profile.waveLevel > 0 && isOn(EffectKind.WAVE)) {
            val p = profile.waveChancePct / 100.0
            extraBonusMax += 1.0
            extraBonusAvg += p * 1.0
            if (profile.waveChancePct < 100) hasProbabilistic = true
        }
        if (profile.miniWaveChancePct > 0 && profile.miniWaveLevel > 0 && isOn(EffectKind.MINI_WAVE)) {
            val p = profile.miniWaveChancePct / 100.0
            extraBonusMax += 0.2
            extraBonusAvg += p * 0.2
            if (profile.miniWaveChancePct < 100) hasProbabilistic = true
        }
        if (profile.surgeChancePct > 0 && profile.surgeLevel > 0 && isOn(EffectKind.SURGE)) {
            val p = profile.surgeChancePct / 100.0
            val bonus = 1.0 * profile.surgeLevel
            extraBonusMax += bonus
            extraBonusAvg += p * bonus
            if (profile.surgeChancePct < 100) hasProbabilistic = true
        }
        if (profile.miniSurgeChancePct > 0 && profile.miniSurgeLevel > 0 && isOn(EffectKind.MINI_SURGE)) {
            val p = profile.miniSurgeChancePct / 100.0
            val bonus = 0.2 * profile.miniSurgeLevel
            extraBonusMax += bonus
            extraBonusAvg += p * bonus
            if (profile.miniSurgeChancePct < 100) hasProbabilistic = true
        }
        if (profile.explosionChancePct > 0 && isOn(EffectKind.EXPLOSION)) {
            val p = profile.explosionChancePct / 100.0
            val bonus = when (toggle.explosionMode) {
                ExplosionMode.CENTER_ONLY -> 1.0
                ExplosionMode.FULL_THREE_WAVES -> 2.1
            }
            extraBonusMax += bonus
            extraBonusAvg += p * bonus
            if (profile.explosionChancePct < 100) hasProbabilistic = true
        }

        val extraMultMax = 1.0 + extraBonusMax
        val extraMultAvg = 1.0 + extraBonusAvg

        // 5. Áp lên từng Hit riêng biệt
        val computedHits = hits.map { hit ->
            val orbAdd = if (includeAttackOrbBonus) (hit.damageWithOrb - hit.damage).coerceAtLeast(0).toDouble() else 0.0
            val baseVal = hit.damage.toDouble()
            val maxHit = if (hit.canProc) {
                ((baseVal * staticDmgMult * procAmpMax + orbAdd) * extraMultMax).roundToLong()
            } else {
                (baseVal * staticDmgMult + orbAdd).roundToLong()
            }
            val avgHit = if (hit.canProc) {
                ((baseVal * staticDmgMult * procAmpAvg + orbAdd) * extraMultAvg).roundToLong()
            } else {
                (baseVal * staticDmgMult + orbAdd).roundToLong()
            }
            EffectiveHitResult(
                baseDamage = hit.damage,
                maxDamage = maxHit,
                averageDamage = avgHit,
                hitFrame = hit.hitFrame,
                canProc = hit.canProc
            )
        }

        val totalBase = computedHits.sumOf { it.baseDamage.toLong() }
        val totalMax = computedHits.sumOf { it.maxDamage }
        val totalAvg = computedHits.sumOf { it.averageDamage }

        val safeCycle = attackCycleFrames.coerceAtLeast(1).toLong()
        val baseDps = (totalBase * 30L) / safeCycle
        val maxDps = (totalMax * 30L) / safeCycle
        val avgDps = (totalAvg * 30L) / safeCycle

        val maxMultOverall = if (totalBase > 0L) totalMax.toDouble() / totalBase.toDouble() else 1.0
        val avgMultOverall = if (totalBase > 0L) totalAvg.toDouble() / totalBase.toDouble() else 1.0

        return EffectiveStatResult(
            baseHp = baseHp,
            effectiveHp = effectiveHp,
            hpMultiplier = hpMult,
            hits = computedHits,
            totalBaseDamage = totalBase,
            totalMaxDamage = totalMax,
            totalAverageDamage = totalAvg,
            baseDps = baseDps,
            maxDps = maxDps,
            averageDps = avgDps,
            maxDamageMultiplier = maxMultOverall,
            averageDamageMultiplier = avgMultOverall,
            hasProbabilisticEffect = hasProbabilistic
        )
    }

    fun effectLabel(
        kind: EffectKind,
        profile: UnitEffectProfile,
        toggle: EffectToggleState,
        combo: ComboAggregate = ComboAggregate()
    ): String = when (kind) {
        EffectKind.STRONG_AGAINST -> {
            val baseDmg = if (toggle.useFruitTreasure) 1.8 else 1.5
            val baseHp = if (toggle.useFruitTreasure) 2.5 else 2.0
            val dmgM = formatFactor(baseDmg * (100.0 + combo.strongEffectUpPct) / 100.0)
            val hpM = formatFactor(baseHp / ((100.0 - combo.strongEffectUpPct.coerceIn(0, 99)) / 100.0))
            "Strong Against (x$dmgM DMG / x$hpM HP)"
        }
        EffectKind.MASSIVE_DAMAGE -> {
            val baseDmg = if (toggle.useFruitTreasure) 4.0 else 3.0
            val dmgM = formatFactor(baseDmg * (100.0 + combo.massiveEffectUpPct) / 100.0)
            "Massive Damage (x$dmgM DMG)"
        }
        EffectKind.INSANE_DAMAGE ->
            if (toggle.useFruitTreasure) "Insane Damage (x6 DMG)"
            else "Insane Damage (x5 DMG)"
        EffectKind.RESISTANT -> {
            val baseHp = if (toggle.useFruitTreasure) 5.0 else 4.0
            val hpM = formatFactor(baseHp / ((100.0 - combo.resistantEffectUpPct.coerceIn(0, 99)) / 100.0))
            "Resistant (x$hpM HP)"
        }
        EffectKind.INSANELY_TOUGH ->
            if (toggle.useFruitTreasure) "Insanely Tough (x7 HP)"
            else "Insanely Tough (x6 HP)"
        EffectKind.BEHEMOTH_SLAYER -> "Behemoth Slayer (x2.5 DMG / HP÷0.6)"
        EffectKind.SAGE_SLAYER -> "Sage Slayer (x1.2 DMG / x2 HP)"
        EffectKind.COLOSSUS_SLAYER -> "Colossus Slayer (x1.6 DMG / HP÷0.7)"
        EffectKind.WITCH_KILLER -> {
            val activeCombo = combo.witchKillerEffectUpPct >= 400 || toggle.witchComboActive
            if (activeCombo) "Witch Killer + Combo (x25 DMG / x50 HP)"
            else "Witch Killer (x5 DMG / x10 HP)"
        }
        EffectKind.EVA_ANGEL_KILLER -> {
            val activeCombo = combo.evaKillerEffectUpPct >= 400 || toggle.evaComboActive
            if (activeCombo) "EVA Killer + Combo (x25 DMG / x25 HP)"
            else "EVA Angel Killer (x5 DMG / x5 HP)"
        }
        EffectKind.KAIJIN_SLAYER -> {
            val mult = if (profile.kaijinSlayerPct >= 1000) formatFactor(profile.kaijinSlayerPct / 1000.0)
            else formatFactor((100.0 + profile.kaijinSlayerPct) / 100.0)
            "Kaijin Slayer Combo (x$mult DMG / HP)"
        }
        EffectKind.BASE_DESTROYER -> "Base Destroyer (x4 vs Base)"
        EffectKind.STRENGTHEN ->
            "Strengthen (+${profile.strengthenBoostPct}% <= ${profile.strengthenThresholdPct}% HP)"
        EffectKind.CRITICAL ->
            "Critical ${profile.critChancePct}% (x2)"
        EffectKind.SAVAGE_BLOW -> {
            val mult = (100 + profile.savageBlowBoostPct) / 100
            "Savage Blow ${profile.savageBlowChancePct}% (x$mult)"
        }
        EffectKind.WAVE ->
            "Wave Lv.${profile.waveLevel} (${profile.waveChancePct}% • x2)"
        EffectKind.MINI_WAVE ->
            "Mini-Wave Lv.${profile.miniWaveLevel} (${profile.miniWaveChancePct}% • x1.2)"
        EffectKind.SURGE ->
            "Surge Lv.${profile.surgeLevel} (${profile.surgeChancePct}% • x${1 + profile.surgeLevel})"
        EffectKind.MINI_SURGE -> {
            val multStr = String.format(Locale.US, "%.1f", 1.0 + 0.2 * profile.miniSurgeLevel)
            "Mini-Surge Lv.${profile.miniSurgeLevel} (${profile.miniSurgeChancePct}% • x$multStr)"
        }
        EffectKind.EXPLOSION -> {
            val multStr = if (toggle.explosionMode == ExplosionMode.CENTER_ONLY) "x2" else "x3.1"
            "Explosion ${profile.explosionChancePct}% ($multStr)"
        }
    }

    private fun formatFactor(v: Double): String =
        String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')

    private fun parseAbilityMap(rawAbilities: String): Map<Int, List<Int>> {
        if (rawAbilities.isBlank()) return emptyMap()
        val result = HashMap<Int, List<Int>>()
        for (token in rawAbilities.split('|')) {
            val trimmed = token.trim()
            if (trimmed.isEmpty()) continue
            val sepIdx = trimmed.indexOfFirst { it == '@' || it == '&' }
            if (sepIdx < 0) {
                trimmed.toIntOrNull()?.let { result[it] = emptyList() }
            } else {
                Tiếp tục **Đợt 2** — bạn mở lần lượt 2 tệp đã có sẵn dưới đây (bấm biểu tượng cây bút chì ✏️), xóa sạch nội dung cũ rồi dán đè toàn bộ mã nguồn mới để nối toàn bộ chỉ số Cat Combo vào bộ tính.

### 1. Dán đè: `app/src/main/java/com/hina/tbcbook/core/stats/StatCalculator.kt`

```kotlin
package com.hina.tbcbook.core.stats

object StatCalculator {

    /**
     * Mục 3 stats.pdf: S(c, L) tính hoàn toàn bằng số nguyên 64-bit.
     * Dừng cộng bước từ s = 200 trở đi (phẳng từ level 200).
     */
    fun scaleStat(baseCol: Int, level: Int, curve: List<Int>): Long {
        if (level < 1) return 0L
        val c = baseCol.toLong()
        var sumCurve = 0L
        val maxStep = minOf(level - 1, 199)
        for (s in 1..maxStep) {
            val k = s / 10
            val entry = curve.getOrElse(k) { 0 }.toLong()
            sumCurve += entry
        }
        return (100L * c + sumCurve * c + 50L) / 100L
    }

    /**
     * Tên hiển thị của từng Talent ID (đọc từ cat.tsv).
     */
    fun talentDisplayName(talentId: Int): String = when (talentId) {
        1 -> "Weaken"
        2 -> "Freeze"
        3 -> "Slow"
        5 -> "Strong Against"
        6 -> "Resistant"
        7 -> "Massive Damage"
        8 -> "Knockback"
        10 -> "Strengthen"
        11 -> "Survive"
        13 -> "Critical"
        14 -> "Zombie Killer"
        15 -> "Barrier Breaker"
        16 -> "Double Bounty"
        17 -> "Wave Attack"
        18 -> "Resist Weaken"
        19 -> "Resist Freeze"
        20 -> "Resist Slow"
        21 -> "Resist Knockback"
        22 -> "Resist Wave"
        25 -> "Cost Down"
        26 -> "Recover Speed Up"
        27 -> "Move Speed Up"
        28 -> "Improve Knockbacks"
        29 -> "Immune to Curse"
        30 -> "Resist Curse"
        31 -> "Attack Buff"
        32 -> "Defense Buff"
        33 -> "Target Red"
        34 -> "Target Floating"
        35 -> "Target Black"
        36 -> "Target Metal"
        37 -> "Target Angel"
        38 -> "Target Alien"
        39 -> "Target Zombie"
        40 -> "Target Relic"
        41 -> "Target Traitless"
        44 -> "Immune to Weaken"
        45 -> "Immune to Freeze"
        46 -> "Immune to Slow"
        47 -> "Immune to Knockback"
        48 -> "Immune to Wave"
        49 -> "Immune to Warp"
        50 -> "Savage Blow"
        51 -> "Dodge Attack"
        52 -> "Resist Toxic"
        53 -> "Immune to Toxic"
        54 -> "Resist Surge"
        55 -> "Immune to Surge"
        56 -> "Surge Attack"
        57 -> "Target Aku"
        58 -> "Shield Piercer"
        59 -> "Soulstrike"
        60 -> "Curse"
        61 -> "Attack Frequency Up (TBA Down)"
        62 -> "Mini-Wave"
        63 -> "Colossus Slayer"
        64 -> "Behemoth Slayer"
        65 -> "Mini-Surge"
        66 -> "Sage Slayer"
        67 -> "Explosion"
        68 -> "Immune to Explosion"
        69 -> "Counter-Surge"
        71 -> "Attack Buff+"
        72 -> "Defense Buff+"
        73 -> "Recharge Cut"
        else -> "Talent #$talentId"
    }

    /**
     * Format mô tả chi tiết giá trị của 1 Talent tại cấp độ `level` đang chọn.
     */
    fun describeTalentAtLevel(talent: CatTalent, level: Int, unit: CatForm? = null): String {
        val name = talentDisplayName(talent.id)
        if (level <= 0) return "$name: Tắt"
        val p0 = talent.evalParam(level, 0)
        val p1 = talent.evalParam(level, 1)
        val p2 = talent.evalParam(level, 2)
        val p3 = talent.evalParam(level, 3)

        return when (talent.id) {
            1 -> {
                val nativeWeaken = unit?.let { parseNativeAbility(it.rawAbilities, 21) }
                if (nativeWeaken != null) {
                    val ch = nativeWeaken.getOrElse(0) { 0 } + p0
                    val dur = nativeWeaken.getOrElse(2) { 0 } + p1
                    val toPct = maxOf(nativeWeaken.getOrElse(1) { 100 } - p2, 0)
                    "$name: $ch% xuống $toPct% (${dur}f)"
                } else {
                    val toPct = maxOf(100 - p2, 0)
                    "$name: $p0% xuống $toPct% (${p1}f)"
                }
            }
            2, 3, 51, 60 -> {
                val parts = buildList {
                    if (p0 > 0) add("+$p0%")
                    if (p1 > 0) add("+${p1}f")
                }
                if (parts.isEmpty()) "$name: Bật" else "$name: ${parts.joinToString(" / ")}"
            }
            8, 11, 13, 15, 58 -> "$name: +$p0%"
            10 -> {
                val nativeStr = unit?.let { parseNativeAbility(it.rawAbilities, 1) }
                val t0 = nativeStr?.getOrElse(0) { 0 }?.takeIf { it > 0 } ?: 100
                val threshold = maxOf(t0 - p0, 0)
                val boost = (nativeStr?.getOrElse(1) { 0 } ?: 0) + p1
                "$name: +$boost% ATK (khi <= $threshold% HP)"
            }
            17, 62 -> "$name: $p0% Lv.$p1"
            18, 19, 20, 21, 22, 30, 52, 54 -> {
                if (p0 >= 100) "$name: Miễn nhiễm (100%)" else "$name: $p0%"
            }
            25 -> "$name: -${p0}¢ (Ch1) / -${(p0 * 3) / 2}¢ (Ch2/SoL)"
            26 -> "$name: -${p0}f (${String.format(java.util.Locale.US, "%.2fs", p0 / 30.0)})"
            27 -> "$name: +$p0 Speed"
            28 -> "$name: +$p0 KB"
            31, 32, 71, 72 -> "$name: +$p0%"
            50 -> "$name: $p0% (+$p1% DMG)"
            56, 65 -> "$name: $p0% Lv.$p1 [${p2 / 4}..${(p2 + p3) / 4}]"
            61 -> "$name: -$p0% TBA"
            64 -> "$name: Bật (Dodge $p0% / ${p1}f)"
            67 -> "$name: $p0% (tại khoảng cách ${p1 / 4})"
            73 -> "$name: ${p0}f"
            else -> "$name: Đã bật"
        }
    }

    /**
     * Tính độc lập từng hit trong Multi-Hit theo đúng thứ tự cắt cụt số nguyên của stats.pdf.
     */
    private fun scaleSingleCatHit(
        rawCol: Int,
        unit: CatForm,
        ctx: CatStatContext,
        comboAtkUpPct: Int,
        atkBuffPct: Int,
        atkBuffPlusPct: Int
    ): Pair<Int, Int> {
        val a1 = scaleStat(rawCol, ctx.level, unit.curve)
        val a2 = (ctx.treasureAtkPct.toLong() * a1) / 100L + a1
        val a3 = ((comboAtkUpPct.toLong() + 100L) * a2) / 100L
        val bAtk = atkBuffPct + if (unit.formIndex >= 2) ctx.legendOrbAtkPct else 0
        val a4 = if (bAtk > 0) (a3 * (bAtk.toLong() + 100L)) / 100L else a3
        val dmg = (if (atkBuffPlusPct > 0) (a4 * (atkBuffPlusPct.toLong() + 100L)) / 100L else a4).toInt()

        // Mục 11 (d16): Attack Up Orb cộng theo % cột sát thương gốc của riêng hit đó (form >= 2)
        val dmgWithOrb = if (unit.formIndex >= 2 && ctx.attackUpOrbPct > 0) {
            (dmg.toLong() + (rawCol.toLong() * ctx.attackUpOrbPct.toLong()) / 100L).toInt()
        } else {
            dmg
        }
        return dmg to dmgWithOrb
    }

    fun computeCat(
        unit: CatForm,
        ctx: CatStatContext,
        combo: ComboAggregate = ComboAggregate()
    ): ComputedCatStats {
        // Mục 1 stats.pdf: Talent chỉ có hiệu lực khi form >= 2 và level > 0
        val talentsActive = unit.formIndex >= 2
        val activeTalentsById = if (talentsActive) {
            unit.talents.associateBy { it.id }
        } else {
            emptyMap()
        }

        fun talLevel(id: Int): Int = if (talentsActive) (ctx.talentLevels[id] ?: 0) else 0
        fun hasTal(id: Int): Boolean = activeTalentsById.containsKey(id) && talLevel(id) > 0
        fun talParam(id: Int, p: Int): Int {
            val t = activeTalentsById[id] ?: return 0
            return t.evalParam(talLevel(id), p)
        }

        // Gộp chỉ số Cat Combo đang kích hoạt với CatStatContext
        val totalComboDefUpPct = ctx.comboDefUpPct + combo.unitDefenseUpPct
        val totalComboAtkUpPct = ctx.comboAtkUpPct + combo.unitAttackUpPct
        val totalComboSpeedUpPct = ctx.comboSpeedUpPct + combo.unitSpeedUpPct
        val totalComboResearchUpPct = ctx.comboResearchUpPct + combo.researchPowerUpPct
        val allComboCostDownPcts = ctx.comboCostDownPcts + combo.deployCostDownPcts

        // Gộp Talent từ bảng unit với các giá trị ghi đè thủ công trong ctx (nếu có)
        val totalHealthBuffPct = ctx.talHealthBuffPct + talParam(32, 0)
        val totalHealthBuffPlusPct = ctx.talHealthBuffPlusPct + talParam(72, 0)
        val totalAttackBuffPct = ctx.talAttackBuffPct + talParam(31, 0)
        val totalAttackBuffPlusPct = ctx.talAttackBuffPlusPct + talParam(71, 0)
        val totalMoveSpeedUp = ctx.talMoveSpeedUp + talParam(27, 0)
        val totalTbaDownPct = (ctx.talTbaDownPct + talParam(61, 0)).coerceIn(0, 100)
        val totalRecoverSpeedUp = ctx.talRecoverSpeedUpFrames + talParam(26, 0)
        val totalCostDown = ctx.talCostDown + talParam(25, 0)
        val totalKnockbacks = unit.knockbacks + talParam(28, 0)

        // 1. HP (Mục 4 stats.pdf: 64-bit -> lo32, tách riêng HealthBuff và HealthBuffPlus)
        val v1 = scaleStat(unit.baseHp, ctx.level, unit.curve)
        val v2 = (ctx.treasureHpPct.toLong() * v1) / 100L + v1
        val v3 = ((totalComboDefUpPct.toLong() + 100L) * v2) / 100L
        val bHp = totalHealthBuffPct + if (unit.formIndex >= 2) ctx.legendOrbHpPct else 0
        val v4 = if (bHp > 0) (v3 * (bHp.toLong() + 100L)) / 100L else v3
        val hpMax = (if (totalHealthBuffPlusPct > 0) {
            (v4 * (totalHealthBuffPlusPct.toLong() + 100L)) / 100L
        } else {
            v4
        }).toInt()

        // 2. Multi-Hit Attack Damage (Mục 5 stats.pdf: tính riêng từng hit)
        val computedHits = unit.hits.map { hit ->
            val (dmg, dmgOrb) = scaleSingleCatHit(
                rawCol = hit.baseDamage,
                unit = unit,
                ctx = ctx,
                comboAtkUpPct = totalComboAtkUpPct,
                atkBuffPct = totalAttackBuffPct,
                atkBuffPlusPct = totalAttackBuffPlusPct
            )
            ComputedHit(
                damage = dmg,
                damageWithOrb = dmgOrb,
                hitFrame = hit.hitFrame,
                canProc = hit.canProc,
                ldStart = hit.ldStart,
                ldWidth = hit.ldWidth
            )
        }

        // 3. Speed (Mục 6.1 stats.pdf)
        val speed = if (unit.speed == 0 && totalMoveSpeedUp == 0) {
            0
        } else {
            val internalSpeed = ((totalComboSpeedUpPct + 100) * (unit.speed * 2 + 2 * totalMoveSpeedUp)) / 100
            internalSpeed / 2
        }

        // 4. Attack Interval / TBA & Attack Cycle (Mục 6.2 stats.pdf)
        val effectiveTba = if (unit.tbaFrames <= 0) {
            0
        } else {
            ((100 - totalTbaDownPct) * unit.tbaFrames) / 100
        }
        val lastHitFrame = unit.hits.maxOfOrNull { it.hitFrame } ?: 0
        val attackCycle = when {
            totalTbaDownPct == 0 && unit.baseAttackFrequency > 0 -> unit.baseAttackFrequency
            effectiveTba <= 0 -> (lastHitFrame + unit.backswingFrames).coerceAtLeast(1)
            else -> maxOf(
                lastHitFrame + unit.backswingFrames,
                lastHitFrame + effectiveTba - 1
            ).coerceAtLeast(1)
        }

        // 5. Cooldown & Recharge (Mục 6.3 & 6.4 stats.pdf: sàn 60 frame)
        val cooldown = maxOf(unit.baseCooldownFrames - totalRecoverSpeedUp, 0)
        val r = ctx.treasureRechargeFrames + 6 * ctx.researchLevel
        val w = cooldown - r - (totalComboResearchUpPct * r) / 100
        val recharge = if (w >= 61) w else 60

        // 6. Deploy Cost (Mục 6.5 stats.pdf: trừ Cost Down trước hệ số Chapter, sau đó nhân lần lượt từng Combo Cost Down)
        val rawCostCents = unit.baseCostCh1 * 100
        val bCost = maxOf(rawCostCents - 100 * totalCostDown, 0) / 100
        val tCost = (ctx.chapterCostTier + 2) * bCost
        var costCents = (tCost / 2) * 100
        for (comboDown in allComboCostDownPcts) {
            costCents = ((100 - comboDown) * costCents / 10000) * 100
        }
        val deployCost = maxOf(costCents, 0) / 100

        val totalDamage = computedHits.sumOf { it.damage }
        val totalDamageWithOrb = computedHits.sumOf { it.damageWithOrb }
        val dps = ((totalDamage.toLong() * 30L) / attackCycle.toLong()).toInt()

        // 7. Strengthen (Mục 7.2 & Mục 11 d3 stats.pdf, cộng thêm Strengthen Effect Up Combo nếu unit có Strengthen)
        val nativeStr = parseNativeAbility(unit.rawAbilities, 1)
        val nativeThreshold = nativeStr?.getOrElse(0) { 0 } ?: 0
        val nativeBoost = nativeStr?.getOrElse(1) { 0 } ?: 0
        val hasStrTal = hasTal(10)
        val t0 = when {
            nativeThreshold != 0 -> nativeThreshold
            hasStrTal -> 100
            else -> 0
        }
        val strengthenThreshold = if (hasStrTal) maxOf(t0 - talParam(10, 0), 0) else maxOf(t0, 0)
        val baseStrengthenBoost = nativeBoost + talParam(10, 1)
        val strengthenBoost = if (baseStrengthenBoost > 0) {
            baseStrengthenBoost + combo.strengthenEffectUpPct
        } else {
            0
        }
        val strengthenedTotalDamage = if (strengthenBoost > 0 && strengthenThreshold > 0) {
            computedHits.sumOf { hit ->
                ((hit.damage.toLong() * (strengthenBoost + 100).toLong()) / 100L).toInt()
            }
        } else {
            0
        }
        val strengthenedDps = if (strengthenedTotalDamage > 0) {
            ((strengthenedTotalDamage.toLong() * 30L) / attackCycle.toLong()).toInt()
        } else {
            0
        }

        // 8. Gộp Target Trait từ Talent (T33..T41, T57)
        val extraTraits = buildList {
            if (hasTal(33)) add("Red")
            if (hasTal(34)) add("Floating")
            if (hasTal(35)) add("Black")
            if (hasTal(36)) add("Metal")
            if (hasTal(37)) add("Angel")
            if (hasTal(38)) add("Alien")
            if (hasTal(39)) add("Zombie")
            if (hasTal(40)) add("Relic")
            if (hasTal(41)) add("Traitless")
            if (hasTal(57)) add("Aku")
        }
        val effectiveTraits = (unit.traits + extraTraits).distinct()

        // 9. Tóm tắt các Talent đang bật cho UI
        val activeTalentEffects = if (talentsActive) {
            unit.talents.mapNotNull { t ->
                val lv = talLevel(t.id)
                if (lv > 0) {
                    val tag = if (t.isUltra) "[Ultra] " else ""
                    "$tag${describeTalentAtLevel(t, lv, unit)}"
                } else {
                    null
                }
            }
        } else {
            emptyList()
        }

        return ComputedCatStats(
            hp = hpMax,
            hits = computedHits,
            totalDamage = totalDamage,
            totalDamageWithOrb = totalDamageWithOrb,
            dps = dps,
            speed = speed,
            knockbacks = totalKnockbacks,
            deployCost = deployCost,
            rechargeFrames = recharge,
            effectiveTbaFrames = effectiveTba,
            attackCycleFrames = attackCycle,
            strengthenThresholdPct = strengthenThreshold,
            strengthenBoostPct = strengthenBoost,
            strengthenedTotalDamage = strengthenedTotalDamage,
            strengthenedDps = strengthenedDps,
            effectiveTraits = effectiveTraits,
            activeTalentEffects = activeTalentEffects
        )
    }

    /**
     * Tính chỉ số phe Enemy theo magnification HP% và ATK% (số nguyên 64-bit, tính riêng từng hit).
     */
    fun computeEnemy(enemy: EnemyUnit, hpMagPct: Int, atkMagPct: Int): ComputedEnemyStats {
        val hp = ((enemy.baseHp.toLong() * hpMagPct.toLong()) / 100L).toInt()
        val computedHits = enemy.hits.map { hit ->
            val dmg = ((hit.baseDamage.toLong() * atkMagPct.toLong()) / 100L).toInt()
            ComputedHit(
                damage = dmg,
                damageWithOrb = dmg,
                hitFrame = hit.hitFrame,
                canProc = hit.canProc,
                ldStart = hit.ldStart,
                ldWidth = hit.ldWidth
            )
        }
        val akuShield = ((enemy.akuShieldHp.toLong() * hpMagPct.toLong()) / 100L).toInt()

        val lastHitFrame = enemy.hits.maxOfOrNull { it.hitFrame } ?: 0
        val cycle = if (enemy.baseAttackFrequency > 0) {
            enemy.baseAttackFrequency
        } else if (enemy.tbaFrames <= 0) {
            (lastHitFrame + enemy.backswingFrames).coerceAtLeast(1)
        } else {
            maxOf(lastHitFrame + enemy.backswingFrames, lastHitFrame + enemy.tbaFrames - 1).coerceAtLeast(1)
        }

        val totalDamage = computedHits.sumOf { it.damage }
        val dps = ((totalDamage.toLong() * 30L) / cycle.toLong()).toInt()

        return ComputedEnemyStats(
            hp = hp,
            hits = computedHits,
            totalDamage = totalDamage,
            dps = dps,
            barrierHp = enemy.barrierHp,
            akuShieldHp = akuShield,
            akuShieldRegenPct = enemy.akuShieldRegenPct,
            attackCycleFrames = cycle
        )
    }

    private fun parseNativeAbility(rawAbilities: String, targetId: Int): List<Int>? {
        if (rawAbilities.isBlank()) return null
        for (token in rawAbilities.split('|')) {
            val trimmed = token.trim()
            val sepIdx = trimmed.indexOfFirst { it == '@' || it == '&' }
            val id = if (sepIdx < 0) trimmed.toIntOrNull() else trimmed.substring(0, sepIdx).toIntOrNull()
            if (id == targetId) {
                if (sepIdx < 0) return emptyList()
                val rest = trimmed.substring(sepIdx + 1)
                return if (rest.isEmpty()) emptyList() else rest.split('!').mapNotNull { it.toIntOrNull() }
            }
        }
        return null
    }
}
