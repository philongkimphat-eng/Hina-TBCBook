package com.hina.tbcbook.core.stats

import java.util.Locale
import kotlin.math.roundToLong

enum class EffectKind {
    // Hiệu ứng phụ thuộc Trait (có Fruit Treasure vs Aku/Relic/Traitless)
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
    EXPLOSION,

    // Talent Orb có thể bật/tắt mô phỏng riêng
    BERSERKER_ORB,
    DEFENSE_UP_ORB,
    ATTACK_UP_ORB
}

enum class ExplosionMode {
    CENTER_ONLY,      // Chỉ tính tâm nổ (+100% -> tổng x2)
    FULL_THREE_WAVES  // Tính cả 3 sóng nổ 100% + 70% + 40% (+210% -> tổng x3.1)
}

/**
 * Hồ sơ toàn bộ Effect & Ability gây sát thương / tăng độ trâu mà 1 unit sở hữu
 * (đã tự động gộp chỉ số gốc, Talent ở Form >= 3, Cat Combo và Talent Orb đang gắn).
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
    val colossusAtkPct: Int = 160,         // Gốc/Talent = 160; nếu nhận từ Orb thì theo hạng D..S (105..160)
    val colossusDefPct: Int = 70,          // Gốc/Talent = 70; nếu nhận từ Orb thì theo hạng D..S (95..70)
    val colossusFromOrb: Boolean = false,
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

    val berserkerOrbAtkPct: Int = 0,       // +3% .. +20% AP (sau 10 kill)
    val defenseUpOrbReducePct: Int = 0,    // -4% .. -20% sát thương nhận (đúng hệ Orb)
    val attackUpOrbPct: Int = 0,           // +100% .. +500% IS cộng thẳng bước cuối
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

            if (berserkerOrbAtkPct > 0) add(EffectKind.BERSERKER_ORB)
            if (defenseUpOrbReducePct > 0) add(EffectKind.DEFENSE_UP_ORB)
            if (attackUpOrbPct > 0) add(EffectKind.ATTACK_UP_ORB)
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
     * Kiểm tra unit có sở hữu 3 Effect chính (gốc + Talent ở Form >= 3) để lọc Effect Orb hợp lệ.
     */
    fun detectCoreEffectFlags(unit: CatForm, ctx: CatStatContext): Triple<Boolean, Boolean, Boolean> {
        val native = parseAbilityMap(unit.rawAbilities)
        val talentsActive = unit.formIndex >= 2
        val talentsById = if (talentsActive) unit.talents.associateBy { it.id } else emptyMap()
        fun hasTal(id: Int): Boolean = talentsById.containsKey(id) && (ctx.talentLevels[id] ?: 0) > 0

        val hasStrong = native.containsKey(25) || hasTal(5)
        val hasMassive = native.containsKey(28) || hasTal(7)
        val hasResist = native.containsKey(26) || hasTal(6)
        return Triple(hasStrong, hasMassive, hasResist)
    }

    /**
     * Trích xuất toàn bộ hồ sơ Effect/Ability cho phe Cat
     * (gộp chỉ số gốc + Talent đang bật ở Form >= 3 + Cat Combo + Talent Orb).
     */
    fun extractCatProfile(
        unit: CatForm,
        ctx: CatStatContext,
        computed: ComputedCatStats,
        combo: ComboAggregate = ComboAggregate(),
        orb: OrbAggregate = OrbAggregate()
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
        val hasNativeColossus = native.containsKey(17) || hasTal(63)
        val hasColossus = hasNativeColossus || orb.hasColossusOrb
        val colossusAtk = if (hasNativeColossus) 160 else orb.colossusAtkPct
        val colossusDef = if (hasNativeColossus) 70 else orb.colossusDefPct

        val hasWitch = native.containsKey(19)
        val hasEva = native.containsKey(20)
        val hasBaseDest = native.containsKey(3)

        // Quy tắc stats.pdf: Combo Critical Rate Up (type 24) chỉ cộng khi unit đã có sẵn Crit > 0
        val baseCritChance = (native[4]?.at(0) ?: 0) + talParam(13, 0)
        val critChance = if (baseCritChance > 0) {
            (baseCritChance + combo.criticalRateUpPct).coerceIn(0, 100)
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

        val totalAttackUpOrbPct = if (unit.formIndex >= 2) ctx.attackUpOrbPct + orb.attackUpPct else 0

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
            colossusAtkPct = if (hasColossus) colossusAtk else 160,
            colossusDefPct = if (hasColossus) colossusDef else 70,
            colossusFromOrb = !hasNativeColossus && orb.hasColossusOrb,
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
            berserkerOrbAtkPct = if (unit.formIndex >= 2) orb.berserkerAtkPct else 0,
            defenseUpOrbReducePct = if (unit.formIndex >= 2) orb.defenseUpReducePct else 0,
            attackUpOrbPct = totalAttackUpOrbPct,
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
     * Hệ số Strong / Massive / Resistant theo stats.pdf mục 11 & 12 kết hợp đầy đủ Fruit Treasure,
     * Cat Combo và Effect Orb (Strong Effect Up / Massive Damage Up / Tough Effect Up).
     */
    fun strongDamageMultiplier(
        useFruitTreasure: Boolean,
        combo: ComboAggregate = ComboAggregate(),
        orb: OrbAggregate = OrbAggregate()
    ): Double {
        val base = if (useFruitTreasure) 1.8 else 1.5
        val withOrb = base + orb.strongAtkAddThousandths / 1000.0
        return withOrb * (100.0 + combo.strongEffectUpPct) / 100.0
    }

    fun strongHpMultiplier(
        useFruitTreasure: Boolean,
        combo: ComboAggregate = ComboAggregate(),
        orb: OrbAggregate = OrbAggregate()
    ): Double {
        val baseHp = if (useFruitTreasure) 2.5 else 2.0
        val comboFactor = (100.0 - combo.strongEffectUpPct.coerceIn(0, 99)) / 100.0
        val orbFactor = (100.0 - orb.strongDefReducePct.coerceIn(0, 99)) / 100.0
        return baseHp / comboFactor / orbFactor
    }

    fun massiveDamageMultiplier(
        useFruitTreasure: Boolean,
        combo: ComboAggregate = ComboAggregate(),
        orb: OrbAggregate = OrbAggregate()
    ): Double {
        val base = if (useFruitTreasure) 4.0 else 3.0
        val withOrb = base + orb.massiveAtkAddThousandths / 1000.0
        return withOrb * (100.0 + combo.massiveEffectUpPct) / 100.0
    }

    fun resistantHpMultiplier(
        useFruitTreasure: Boolean,
        combo: ComboAggregate = ComboAggregate(),
        orb: OrbAggregate = OrbAggregate()
    ): Double {
        val baseHp = if (useFruitTreasure) 5.0 else 4.0
        val comboFactor = (100.0 - combo.resistantEffectUpPct.coerceIn(0, 99)) / 100.0
        val orbFactor = (100.0 - orb.toughDefReducePct.coerceIn(0, 99)) / 100.0
        return baseHp / comboFactor / orbFactor
    }

    /**
     * Tính toàn bộ HP thực chiến, Damage/DPS tối đa khi nổ và Damage/DPS trung bình theo %.
     * Áp dụng đầy đủ Cat Combo + Effect Orb + Ability Orb + Trait Stat Orb.
     */
    fun computeEffectiveStats(
        baseHp: Int,
        hits: List<ComputedHit>,
        attackCycleFrames: Int,
        profile: UnitEffectProfile,
        toggle: EffectToggleState,
        includeAttackOrbBonus: Boolean = false,
        combo: ComboAggregate = ComboAggregate(),
        orb: OrbAggregate = OrbAggregate()
    ): EffectiveStatResult {
        val enabled = toggle.enabledEffects
        fun isOn(kind: EffectKind): Boolean = kind in enabled

        // 1. Hệ số HP thực chiến
        var hpMult = 1.0
        if (profile.hasStrongAgainst && isOn(EffectKind.STRONG_AGAINST)) {
            hpMult *= strongHpMultiplier(toggle.useFruitTreasure, combo, orb)
        }
        if (profile.hasResistant && isOn(EffectKind.RESISTANT)) {
            hpMult *= resistantHpMultiplier(toggle.useFruitTreasure, combo, orb)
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
            val defRatio = (profile.colossusDefPct.coerceIn(1, 100)) / 100.0
            hpMult /= defRatio
        }
        if (profile.hasWitchKiller && isOn(EffectKind.WITCH_KILLER)) {
            val bonusPct = maxOf(combo.witchKillerEffectUpPct, if (toggle.witchComboActive) 400 else 0)
            val defDiv = (5 - bonusPct / 100).coerceAtLeast(1)
            hpMult *= 10.0 * (5.0 / defDiv.toDouble())
        }
        if (profile.hasEvaAngelKiller && isOn(EffectKind.EVA_ANGEL_KILLER)) {
            val bonusPct = maxOf(combo.evaKillerEffectUpPct, if (toggle.evaComboActive) 400 else 0)
            val defDiv = (5 - bonusPct / 100).coerceAtLeast(1)
            hpMult *= 5.0 * (5.0 / defDiv.toDouble())
        }
        if (profile.kaijinSlayerPct > 0 && isOn(EffectKind.KAIJIN_SLAYER)) {
            val mult = if (profile.kaijinSlayerPct >= 1000) profile.kaijinSlayerPct / 1000.0
            else (100.0 + profile.kaijinSlayerPct) / 100.0
            hpMult *= mult
        }
        if (profile.defenseUpOrbReducePct > 0 && isOn(EffectKind.DEFENSE_UP_ORB)) {
            val takenRatio = (100.0 - profile.defenseUpOrbReducePct.coerceIn(0, 99)) / 100.0
            hpMult /= takenRatio
        }

        val effectiveHp = (baseHp.toDouble() * hpMult).roundToLong()

        // 2. Hệ số sát thương áp lên MỌI hit
        var staticDmgMult = 1.0
        if (profile.strengthenBoostPct > 0 && profile.strengthenThresholdPct > 0 && isOn(EffectKind.STRENGTHEN)) {
            staticDmgMult *= (100.0 + profile.strengthenBoostPct) / 100.0
        }
        if (profile.berserkerOrbAtkPct > 0 && isOn(EffectKind.BERSERKER_ORB)) {
            staticDmgMult *= (100.0 + profile.berserkerOrbAtkPct) / 100.0
        }
        if (profile.hasStrongAgainst && isOn(EffectKind.STRONG_AGAINST)) {
            staticDmgMult *= strongDamageMultiplier(toggle.useFruitTreasure, combo, orb)
        }
        if (profile.hasMassiveDamage && isOn(EffectKind.MASSIVE_DAMAGE)) {
            staticDmgMult *= massiveDamageMultiplier(toggle.useFruitTreasure, combo, orb)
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
            staticDmgMult *= profile.colossusAtkPct / 100.0
        }
        if (profile.hasWitchKiller && isOn(EffectKind.WITCH_KILLER)) {
            val bonusPct = maxOf(combo.witchKillerEffectUpPct, if (toggle.witchComboActive) 400 else 0)
            staticDmgMult *= 5.0 * (100.0 + bonusPct) / 100.0
        }
        if (profile.hasEvaAngelKiller && isOn(EffectKind.EVA_ANGEL_KILLER)) {
            val bonusPct = maxOf(combo.evaKillerEffectUpPct, if (toggle.evaComboActive) 400 else 0)
            staticDmgMult *= 5.0 * (100.0 + bonusPct) / 100.0
        }
        if (profile.kaijinSlayerPct > 0 && isOn(EffectKind.KAIJIN_SLAYER)) {
            val mult = if (profile.kaijinSlayerPct >= 1000) profile.kaijinSlayerPct / 1000.0
            else (100.0 + profile.kaijinSlayerPct) / 100.0
            staticDmgMult *= mult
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

        // Attack Up Orb: cộng thẳng ở bước cuối d16, không nhân chung với các ability tấn công
        val applyAttackOrb = includeAttackOrbBonus || (profile.attackUpOrbPct > 0 && isOn(EffectKind.ATTACK_UP_ORB))

        // 5. Áp lên từng Hit riêng biệt
        val computedHits = hits.map { hit ->
            val orbAdd = if (applyAttackOrb) (hit.damageWithOrb - hit.damage).coerceAtLeast(0).toDouble() else 0.0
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
        combo: ComboAggregate = ComboAggregate(),
        orb: OrbAggregate = OrbAggregate()
    ): String = when (kind) {
        EffectKind.STRONG_AGAINST -> {
            val dmgStr = fmtDec(strongDamageMultiplier(toggle.useFruitTreasure, combo, orb))
            val hpStr = fmtDec(strongHpMultiplier(toggle.useFruitTreasure, combo, orb))
            "Strong Against (x$dmgStr DMG / x$hpStr HP)"
        }
        EffectKind.MASSIVE_DAMAGE -> {
            val dmgStr = fmtDec(massiveDamageMultiplier(toggle.useFruitTreasure, combo, orb))
            "Massive Damage (x$dmgStr DMG)"
        }
        EffectKind.INSANE_DAMAGE ->
            if (toggle.useFruitTreasure) "Insane Damage (x6 DMG)"
            else "Insane Damage (x5 DMG)"
        EffectKind.RESISTANT -> {
            val hpStr = fmtDec(resistantHpMultiplier(toggle.useFruitTreasure, combo, orb))
            "Resistant (x$hpStr HP)"
        }
        EffectKind.INSANELY_TOUGH ->
            if (toggle.useFruitTreasure) "Insanely Tough (x7 HP)"
            else "Insanely Tough (x6 HP)"
        EffectKind.BEHEMOTH_SLAYER -> "Behemoth Slayer (x2.5 DMG / HP÷0.6)"
        EffectKind.SAGE_SLAYER -> "Sage Slayer (x1.2 DMG / x2 HP)"
        EffectKind.COLOSSUS_SLAYER -> {
            val atkStr = fmtDec(profile.colossusAtkPct / 100.0)
            val defStr = fmtDec(profile.colossusDefPct / 100.0)
            val tag = if (profile.colossusFromOrb) " (Orb)" else ""
            "Colossus Slayer$tag (x$atkStr DMG / HP÷$defStr)"
        }
        EffectKind.WITCH_KILLER -> {
            val active = combo.witchKillerEffectUpPct >= 400 || toggle.witchComboActive
            if (active) "Witch Killer + Combo (x25 DMG / x50 HP)"
            else "Witch Killer (x5 DMG / x10 HP)"
        }
        EffectKind.EVA_ANGEL_KILLER -> {
            val active = combo.evaKillerEffectUpPct >= 400 || toggle.evaComboActive
            if (active) "EVA Killer + Combo (x25 DMG / x25 HP)"
            else "EVA Angel Killer (x5 DMG / x5 HP)"
        }
        EffectKind.KAIJIN_SLAYER -> {
            val mult = if (profile.kaijinSlayerPct >= 1000) fmtDec(profile.kaijinSlayerPct / 1000.0)
            else fmtDec((100.0 + profile.kaijinSlayerPct) / 100.0)
            "Kaijin Slayer Combo (x$mult DMG / x$mult HP)"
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
            val multStr = fmtDec(1.0 + 0.2 * profile.miniSurgeLevel)
            "Mini-Surge Lv.${profile.miniSurgeLevel} (${profile.miniSurgeChancePct}% • x$multStr)"
        }
        EffectKind.EXPLOSION -> {
            val multStr = if (toggle.explosionMode == ExplosionMode.CENTER_ONLY) "x2" else "x3.1"
            "Explosion ${profile.explosionChancePct}% ($multStr)"
        }
        EffectKind.BERSERKER_ORB ->
            "Berserker Orb (+${profile.berserkerOrbAtkPct}% AP sau 10 kill)"
        EffectKind.DEFENSE_UP_ORB ->
            "Defense Up Orb (-${profile.defenseUpOrbReducePct}% dmg nhận đúng hệ)"
        EffectKind.ATTACK_UP_ORB ->
            "Attack Up Orb (+${profile.attackUpOrbPct / 100}x IS cộng thẳng)"
    }

    private fun fmtDec(value: Double): String =
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')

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
