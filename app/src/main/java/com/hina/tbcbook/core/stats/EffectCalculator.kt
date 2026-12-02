package com.hina.tbcbook.core.stats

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
 * (đã tự động gộp giữa chỉ số gốc và các Talent đang bật ở Form >= 3).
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
    val hasBaseDestroyer: Boolean = false,

    val strengthenThresholdPct: Int = 0,
    val strengthenBoostPct: Int = 0,
    val critChancePct: Int = 0,
    val savageBlowChancePct: Int = 0,
    val savageBlowBoostPct: Int = 0, // 200 -> x3, 500 -> x6 (Malevolent Jamiera / Silver Nyanko)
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
    val useFruitTreasure: Boolean = true, // true = có Treasure; false = Aku / Relic / Traitless
    val witchComboActive: Boolean = false, // Combo "My Very Best Friend" (x25 DMG / x50 HP)
    val evaComboActive: Boolean = false,   // Combo "You Will Find Happiness" (x25 DMG / x25 HP)
    val explosionMode: ExplosionMode = ExplosionMode.CENTER_ONLY
)

data class EffectiveHitResult(
    val baseDamage: Int,
    val maxDamage: Long,     // Sát thương tối đa khi mọi hiệu ứng đang bật đều nổ
    val averageDamage: Long, // Sát thương trung bình có tính tỉ lệ % kích hoạt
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
     * Trích xuất toàn bộ hồ sơ Effect/Ability cho phe Cat (gộp gốc + Talent đang bật ở Form >= 3).
     */
    fun extractCatProfile(
        unit: CatForm,
        ctx: CatStatContext,
        computed: ComputedCatStats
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

        val critChance = ((native[4]?.at(0) ?: 0) + talParam(13, 0)).coerceIn(0, 100)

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

        // Mặc định chọn "Không Treasure" nếu unit chỉ nhắm vào Aku / Relic / Traitless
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
     * Trích xuất hồ sơ Ability gây sát thương cho phe Enemy (Strengthen, Crit, Savage Blow x3/x6, Wave, Surge, Explosion...).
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
     * Tính toàn bộ HP thực chiến, Damage/DPS tối đa khi nổ và Damage/DPS trung bình theo %.
     * - Mọi hiệu ứng được phép cộng dồn theo đúng trạng thái bật/tắt trong `toggle`.
     * - Với Multi-Hit: hệ số Trait/Slayer/Strengthen áp lên mọi hit; còn proc (Crit/Savage/Wave/Surge/Explosion)
     *   chỉ áp lên những hit có `canProc == true`.
     */
    fun computeEffectiveStats(
        baseHp: Int,
        hits: List<ComputedHit>,
        attackCycleFrames: Int,
        profile: UnitEffectProfile,
        toggle: EffectToggleState,
        includeAttackOrbBonus: Boolean = false
    ): EffectiveStatResult {
        val enabled = toggle.enabledEffects
        fun isOn(kind: EffectKind): Boolean = kind in enabled

        // 1. Hệ số HP thực chiến (Effective HP = HP / hệ số sát thương nhận vào)
        var hpMult = 1.0
        if (profile.hasStrongAgainst && isOn(EffectKind.STRONG_AGAINST)) {
            hpMult *= if (toggle.useFruitTreasure) 2.5 else 2.0
        }
        if (profile.hasResistant && isOn(EffectKind.RESISTANT)) {
            hpMult *= if (toggle.useFruitTreasure) 5.0 else 4.0
        }
        if (profile.hasInsanelyTough && isOn(EffectKind.INSANELY_TOUGH)) {
            hpMult *= if (toggle.useFruitTreasure) 7.0 else 6.0
        }
        if (profile.hasBehemothSlayer && isOn(EffectKind.BEHEMOTH_SLAYER)) {
            hpMult /= 0.6 // Nhận 0.6x sát thương -> Effective HP = HP / 0.6
        }
        if (profile.hasSageSlayer && isOn(EffectKind.SAGE_SLAYER)) {
            hpMult *= 2.0
        }
        if (profile.hasColossusSlayer && isOn(EffectKind.COLOSSUS_SLAYER)) {
            hpMult /= 0.7 // Nhận 0.7x sát thương -> Effective HP = HP / 0.7
        }
        if (profile.hasWitchKiller && isOn(EffectKind.WITCH_KILLER)) {
            hpMult *= if (toggle.witchComboActive) 50.0 else 10.0
        }
        if (profile.hasEvaAngelKiller && isOn(EffectKind.EVA_ANGEL_KILLER)) {
            hpMult *= if (toggle.evaComboActive) 25.0 else 5.0
        }

        val effectiveHp = (baseHp.toDouble() * hpMult).roundToLong()

        // 2. Hệ số sát thương áp lên MỌI hit (Strengthen + Trait + Slayer/Killer)
        var staticDmgMult = 1.0
        if (profile.strengthenBoostPct > 0 && profile.strengthenThresholdPct > 0 && isOn(EffectKind.STRENGTHEN)) {
            staticDmgMult *= (100.0 + profile.strengthenBoostPct) / 100.0
        }
        if (profile.hasStrongAgainst && isOn(EffectKind.STRONG_AGAINST)) {
            staticDmgMult *= if (toggle.useFruitTreasure) 1.8 else 1.5
        }
        if (profile.hasMassiveDamage && isOn(EffectKind.MASSIVE_DAMAGE)) {
            staticDmgMult *= if (toggle.useFruitTreasure) 4.0 else 3.0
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
            staticDmgMult *= if (toggle.witchComboActive) 25.0 else 5.0
        }
        if (profile.hasEvaAngelKiller && isOn(EffectKind.EVA_ANGEL_KILLER)) {
            staticDmgMult *= if (toggle.evaComboActive) 25.0 else 5.0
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
            val boost = profile.savageBlowBoostPct / 100.0 // 200% -> +2.0 (x3), 500% -> +5.0 (x6)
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
            val bonus = 1.0 * profile.surgeLevel // Lv1: +100% (x2), Lv2: +200% (x3)...
            extraBonusMax += bonus
            extraBonusAvg += p * bonus
            if (profile.surgeChancePct < 100) hasProbabilistic = true
        }
        if (profile.miniSurgeChancePct > 0 && profile.miniSurgeLevel > 0 && isOn(EffectKind.MINI_SURGE)) {
            val p = profile.miniSurgeChancePct / 100.0
            val bonus = 0.2 * profile.miniSurgeLevel // Lv1: +20% (x1.2), Lv2: +40% (x1.4)...
            extraBonusMax += bonus
            extraBonusAvg += p * bonus
            if (profile.miniSurgeChancePct < 100) hasProbabilistic = true
        }
        if (profile.explosionChancePct > 0 && isOn(EffectKind.EXPLOSION)) {
            val p = profile.explosionChancePct / 100.0
            val bonus = when (toggle.explosionMode) {
                ExplosionMode.CENTER_ONLY -> 1.0      // +100% tâm nổ -> tổng x2
                ExplosionMode.FULL_THREE_WAVES -> 2.1 // +100% + 70% + 40% -> tổng x3.1
            }
            extraBonusMax += bonus
            extraBonusAvg += p * bonus
            if (profile.explosionChancePct < 100) hasProbabilistic = true
        }

        val extraMultMax = 1.0 + extraBonusMax
        val extraMultAvg = 1.0 + extraBonusAvg

        // 5. Áp lên từng Hit riêng biệt (tôn trọng cờ canProc của Multi-Hit)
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
        toggle: EffectToggleState
    ): String = when (kind) {
        EffectKind.STRONG_AGAINST ->
            if (toggle.useFruitTreasure) "Strong Against (x1.8 DMG / x2.5 HP)"
            else "Strong Against (x1.5 DMG / x2 HP)"
        EffectKind.MASSIVE_DAMAGE ->
            if (toggle.useFruitTreasure) "Massive Damage (x4 DMG)"
            else "Massive Damage (x3 DMG)"
        EffectKind.INSANE_DAMAGE ->
            if (toggle.useFruitTreasure) "Insane Damage (x6 DMG)"
            else "Insane Damage (x5 DMG)"
        EffectKind.RESISTANT ->
            if (toggle.useFruitTreasure) "Resistant (x5 HP)"
            else "Resistant (x4 HP)"
        EffectKind.INSANELY_TOUGH ->
            if (toggle.useFruitTreasure) "Insanely Tough (x7 HP)"
            else "Insanely Tough (x6 HP)"
        EffectKind.BEHEMOTH_SLAYER -> "Behemoth Slayer (x2.5 DMG / HP÷0.6)"
        EffectKind.SAGE_SLAYER -> "Sage Slayer (x1.2 DMG / x2 HP)"
        EffectKind.COLOSSUS_SLAYER -> "Colossus Slayer (x1.6 DMG / HP÷0.7)"
        EffectKind.WITCH_KILLER ->
            if (toggle.witchComboActive) "Witch Killer + Combo (x25 DMG / x50 HP)"
            else "Witch Killer (x5 DMG / x10 HP)"
        EffectKind.EVA_ANGEL_KILLER ->
            if (toggle.evaComboActive) "EVA Killer + Combo (x25 DMG / x25 HP)"
            else "EVA Angel Killer (x5 DMG / x5 HP)"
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
            val multStr = String.format(java.util.Locale.US, "%.1f", 1.0 + 0.2 * profile.miniSurgeLevel)
            "Mini-Surge Lv.${profile.miniSurgeLevel} (${profile.miniSurgeChancePct}% • x$multStr)"
        }
        EffectKind.EXPLOSION -> {
            val multStr = if (toggle.explosionMode == ExplosionMode.CENTER_ONLY) "x2" else "x3.1"
            "Explosion ${profile.explosionChancePct}% ($multStr)"
        }
    }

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
                val id = trimmed.substring(0, sepIdx).toIntOrNull() ?: continue
                val rest = trimmed.substring(sepIdx + 1)
                val params = if (rest.isEmpty()) emptyList() else rest.split('!').mapNotNull { it.toIntOrNull() }
                result[id] = params
            }
        }
        return result
    }

    private fun List<Int>.at(index: Int): Int = getOrElse(index) { 0 }
}
