package com.hina.tbcbook.core.stats

import java.util.Locale

object StatCalculator {

    fun formatSec(frames: Int): String =
        String.format(Locale.US, "%.2fs", frames / 30.0)

    fun formatSecFrames(frames: Int): String =
        String.format(Locale.US, "%.2fs (%df)", frames / 30.0, frames)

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
     * Format mô tả chi tiết giá trị của 1 Talent tại cấp độ `level` đang chọn (đã quy đổi giây).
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
                    "$name: $ch% xuống $toPct% (${formatSecFrames(dur)})"
                } else {
                    val toPct = maxOf(100 - p2, 0)
                    "$name: $p0% xuống $toPct% (${formatSecFrames(p1)})"
                }
            }
            2, 3, 51, 60 -> {
                val parts = buildList {
                    if (p0 > 0) add("+$p0%")
                    if (p1 > 0) add("+${formatSecFrames(p1)}")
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
            26 -> "$name: -${formatSecFrames(p0)}"
            27 -> "$name: +$p0 Speed"
            28 -> "$name: +$p0 KB"
            31, 32, 71, 72 -> "$name: +$p0%"
            50 -> "$name: $p0% (+$p1% DMG)"
            56, 65 -> "$name: $p0% Lv.$p1 [${p2 / 4}..${(p2 + p3) / 4}]"
            61 -> "$name: -$p0% TBA"
            64 -> "$name: Bật (Dodge $p0% / ${formatSecFrames(p1)})"
            67 -> "$name: $p0% (tại khoảng cách ${p1 / 4})"
            73 -> "$name: ${formatSecFrames(p0)}"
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
        totalComboAtkPct: Int,
        atkBuffPct: Int,
        atkBuffPlusPct: Int,
        legendOrbAtkPct: Int,
        attackUpOrbPct: Int
    ): Pair<Int, Int> {
        val a1 = scaleStat(rawCol, ctx.level, unit.curve)
        val a2 = (ctx.treasureAtkPct.toLong() * a1) / 100L + a1
        val a3 = ((totalComboAtkPct.toLong() + 100L) * a2) / 100L
        val bAtk = atkBuffPct + if (unit.formIndex >= 2) legendOrbAtkPct else 0
        val a4 = if (bAtk > 0) (a3 * (bAtk.toLong() + 100L)) / 100L else a3
        val dmg = (if (atkBuffPlusPct > 0) (a4 * (atkBuffPlusPct.toLong() + 100L)) / 100L else a4).toInt()

        // Mục 11 (d16): Attack Up Orb cộng thẳng theo % cột sát thương gốc (IS), không nhân ability (form >= 2)
        val dmgWithOrb = if (unit.formIndex >= 2 && attackUpOrbPct > 0) {
            (dmg.toLong() + (rawCol.toLong() * attackUpOrbPct.toLong()) / 100L).toInt()
        } else {
            dmg
        }
        return dmg to dmgWithOrb
    }

    fun computeCat(
        unit: CatForm,
        ctx: CatStatContext,
        combo: ComboAggregate = ComboAggregate(),
        orb: OrbAggregate = OrbAggregate()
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

        // Gộp chỉ số Cat Combo đang bật với CatStatContext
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

        // Gộp Legend Boost Orb (SoL/UL) và Attack Up Orb từ ctx + OrbAggregate
        val effectiveLegendHpPct = maxOf(ctx.legendOrbHpPct, orb.legendBoostPct)
        val effectiveLegendAtkPct = maxOf(ctx.legendOrbAtkPct, orb.legendBoostPct)
        val effectiveAttackUpOrbPct = ctx.attackUpOrbPct + orb.attackUpPct

        // 1. HP (Mục 4 stats.pdf: 64-bit -> lo32, tách riêng HealthBuff và HealthBuffPlus)
        val v1 = scaleStat(unit.baseHp, ctx.level, unit.curve)
        val v2 = (ctx.treasureHpPct.toLong() * v1) / 100L + v1
        val v3 = ((totalComboDefUpPct.toLong() + 100L) * v2) / 100L
        val bHp = totalHealthBuffPct + if (unit.formIndex >= 2) effectiveLegendHpPct else 0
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
                totalComboAtkPct = totalComboAtkUpPct,
                atkBuffPct = totalAttackBuffPct,
                atkBuffPlusPct = totalAttackBuffPlusPct,
                legendOrbAtkPct = effectiveLegendAtkPct,
                attackUpOrbPct = effectiveAttackUpOrbPct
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

        // 5. Cooldown & Recharge (Mục 6.3 & 6.4 stats.pdf + Shortened Cooldown Orb, sàn 60f = 2.00s)
        val cooldown = maxOf(unit.baseCooldownFrames - totalRecoverSpeedUp, 0)
        val r = ctx.treasureRechargeFrames + 6 * ctx.researchLevel
        val w = cooldown - r - (totalComboResearchUpPct * r) / 100
        val wAfterOrb = if (orb.shortenedCooldownPct > 0 && w > 60) {
            (w * (100 - orb.shortenedCooldownPct)) / 100
        } else {
            w
        }
        val recharge = if (wAfterOrb >= 61) wAfterOrb else 60

        // 6. Deploy Cost (Mục 6.5 stats.pdf + Combo Cost Down + Production Cost Down Orb)
        val rawCostCents = unit.baseCostCh1 * 100
        val bCost = maxOf(rawCostCents - 100 * totalCostDown, 0) / 100
        val tCost = (ctx.chapterCostTier + 2) * bCost
        var costCents = (tCost / 2) * 100
        for (comboDown in allComboCostDownPcts) {
            costCents = ((100 - comboDown) * costCents / 10000) * 100
        }
        if (orb.productionCostDownPct > 0) {
            costCents = ((100 - orb.productionCostDownPct) * costCents / 10000) * 100
        }
        val deployCost = maxOf(costCents, 0) / 100

        val totalDamage = computedHits.sumOf { it.damage }
        val totalDamageWithOrb = computedHits.sumOf { it.damageWithOrb }
        val dps = ((totalDamage.toLong() * 30L) / attackCycle.toLong()).toInt()

        // 7. Strengthen (Mục 7.2 & Mục 11 d3 stats.pdf: cộng thêm Combo Strengthen Effects Up nếu unit có Strengthen)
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
        val strengthenBoost = if (baseStrengthenBoost > 0 && strengthenThreshold > 0) {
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
     * Tính toàn bộ hiệu ứng khống chế của phe Cat (Freeze, Slow, Weaken, Curse, Dodge, Knockback):
     * - Fruit Treasure: +20% thời gian (Freeze/Slow/Weaken/Curse/Dodge) và +30% khoảng đẩy lùi (Knockback).
     * - Aku / Relic / Traitless không có Fruit Treasure nên giữ nguyên thời gian gốc trước khi nhân Combo.
     * - Cat Combo khống chế (Freeze/Slow/Weaken/Knockback Up) nhân thêm (100 + combo%) / 100 lên cả 2 nhóm hệ.
     */
    fun computeCatCcEffects(
        unit: CatForm,
        ctx: CatStatContext,
        computed: ComputedCatStats,
        combo: ComboAggregate = ComboAggregate(),
        orb: OrbAggregate = OrbAggregate()
    ): List<ComputedCcEffect> {
        val talentsActive = unit.formIndex >= 2
        val talentsById = if (talentsActive) unit.talents.associateBy { it.id } else emptyMap()
        fun talLevel(id: Int): Int = if (talentsActive) (ctx.talentLevels[id] ?: 0) else 0
        fun hasTal(id: Int): Boolean = talentsById.containsKey(id) && talLevel(id) > 0
        fun talParam(id: Int, p: Int): Int = talentsById[id]?.evalParam(talLevel(id), p) ?: 0

        val cycle = computed.attackCycleFrames.coerceAtLeast(1).toDouble()
        val procHits = computed.hits.count { it.canProc }.coerceAtLeast(1).toDouble()

        fun calcDuration(baseFrames: Int, hasTreasure: Boolean, comboPct: Int): Int {
            val afterTreasure = if (hasTreasure) (baseFrames * 120) / 100 else baseFrames
            return (afterTreasure * (100 + comboPct)) / 100
        }

        fun calcUptime(frames: Int, chancePct: Int): Double =
            (frames.toDouble() * (chancePct / 100.0) * procHits / cycle) * 100.0

        return buildList {
            // 1. Freeze (Native 22@chance!dur + Talent 2 + Combo Freeze Up)
            val nFreeze = parseNativeAbility(unit.rawAbilities, 22)
            val freezeChance = ((nFreeze?.getOrElse(0) { 0 } ?: 0) + talParam(2, 0)).coerceIn(0, 100)
            val freezeBase = (nFreeze?.getOrElse(1) { 0 } ?: 0) + talParam(2, 1)
            if (freezeChance > 0 && freezeBase > 0) {
                val tFrames = calcDuration(freezeBase, hasTreasure = true, comboPct = combo.freezeEffectUpPct)
                val ntFrames = calcDuration(freezeBase, hasTreasure = false, comboPct = combo.freezeEffectUpPct)
                add(
                    ComputedCcEffect(
                        name = "Freeze",
                        chancePct = freezeChance,
                        baseFrames = freezeBase,
                        treasureFrames = tFrames,
                        noTreasureFrames = ntFrames,
                        comboBonusPct = combo.freezeEffectUpPct,
                        uptimeTreasurePct = calcUptime(tFrames, freezeChance),
                        uptimeNoTreasurePct = calcUptime(ntFrames, freezeChance)
                    )
                )
            }

            // 2. Slow (Native 23@chance!dur + Talent 3 + Combo Slow Up)
            val nSlow = parseNativeAbility(unit.rawAbilities, 23)
            val slowChance = ((nSlow?.getOrElse(0) { 0 } ?: 0) + talParam(3, 0)).coerceIn(0, 100)
            val slowBase = (nSlow?.getOrElse(1) { 0 } ?: 0) + talParam(3, 1)
            if (slowChance > 0 && slowBase > 0) {
                val tFrames = calcDuration(slowBase, hasTreasure = true, comboPct = combo.slowEffectUpPct)
                val ntFrames = calcDuration(slowBase, hasTreasure = false, comboPct = combo.slowEffectUpPct)
                add(
                    ComputedCcEffect(
                        name = "Slow",
                        chancePct = slowChance,
                        baseFrames = slowBase,
                        treasureFrames = tFrames,
                        noTreasureFrames = ntFrames,
                        comboBonusPct = combo.slowEffectUpPct,
                        uptimeTreasurePct = calcUptime(tFrames, slowChance),
                        uptimeNoTreasurePct = calcUptime(ntFrames, slowChance)
                    )
                )
            }

            // 3. Weaken (Native 21@chance!toPct!dur + Talent 1 + Combo Weaken Up)
            val nWeaken = parseNativeAbility(unit.rawAbilities, 21)
            if (nWeaken != null || hasTal(1)) {
                val weakenChance = ((nWeaken?.getOrElse(0) { 0 } ?: 0) + talParam(1, 0)).coerceIn(0, 100)
                val baseToPct = nWeaken?.getOrElse(1) { 100 } ?: 100
                val weakenToPct = maxOf(baseToPct - talParam(1, 2), 0)
                val weakenBase = (nWeaken?.getOrElse(2) { 0 } ?: 0) + talParam(1, 1)
                if (weakenChance > 0 && weakenBase > 0) {
                    val tFrames = calcDuration(weakenBase, hasTreasure = true, comboPct = combo.weakenEffectUpPct)
                    val ntFrames = calcDuration(weakenBase, hasTreasure = false, comboPct = combo.weakenEffectUpPct)
                    add(
                        ComputedCcEffect(
                            name = "Weaken",
                            chancePct = weakenChance,
                            extraDetail = "xuống $weakenToPct% ATK",
                            baseFrames = weakenBase,
                            treasureFrames = tFrames,
                            noTreasureFrames = ntFrames,
                            comboBonusPct = combo.weakenEffectUpPct,
                            uptimeTreasurePct = calcUptime(tFrames, weakenChance),
                            uptimeNoTreasurePct = calcUptime(ntFrames, weakenChance)
                        )
                    )
                }
            }

            // 4. Curse (Native 33@chance!dur + Talent 60, chịu ảnh hưởng +20% Fruit Treasure)
            val nCurse = parseNativeAbility(unit.rawAbilities, 33)
            val curseChance = ((nCurse?.getOrElse(0) { 0 } ?: 0) + talParam(60, 0)).coerceIn(0, 100)
            val curseBase = (nCurse?.getOrElse(1) { 0 } ?: 0) + talParam(60, 1)
            if (curseChance > 0 && curseBase > 0) {
                val tFrames = calcDuration(curseBase, hasTreasure = true, comboPct = 0)
                val ntFrames = calcDuration(curseBase, hasTreasure = false, comboPct = 0)
                add(
                    ComputedCcEffect(
                        name = "Curse",
                        chancePct = curseChance,
                        baseFrames = curseBase,
                        treasureFrames = tFrames,
                        noTreasureFrames = ntFrames,
                        uptimeTreasurePct = calcUptime(tFrames, curseChance),
                        uptimeNoTreasurePct = calcUptime(ntFrames, curseChance)
                    )
                )
            }

            // 5. Dodge Attack (Native 32@chance!dur + Talent 51, chịu ảnh hưởng +20% Fruit Treasure)
            val nDodge = parseNativeAbility(unit.rawAbilities, 32)
            val dodgeChance = ((nDodge?.getOrElse(0) { 0 } ?: 0) + talParam(51, 0)).coerceIn(0, 100)
            val dodgeBase = (nDodge?.getOrElse(1) { 0 } ?: 0) + talParam(51, 1)
            if (dodgeChance > 0 && dodgeBase > 0) {
                val tFrames = calcDuration(dodgeBase, hasTreasure = true, comboPct = 0)
                val ntFrames = calcDuration(dodgeBase, hasTreasure = false, comboPct = 0)
                add(
                    ComputedCcEffect(
                        name = "Dodge Attack",
                        chancePct = dodgeChance,
                        baseFrames = dodgeBase,
                        treasureFrames = tFrames,
                        noTreasureFrames = ntFrames
                    )
                )
            }

            // 5b. Dodge Attack (All) từ Ability Orb (tách roll riêng theo stats.pdf, mặc định 30f = 1.00s)
            if (orb.dodgeAllChancePct > 0) {
                add(
                    ComputedCcEffect(
                        name = "Dodge (All Orb)",
                        chancePct = orb.dodgeAllChancePct,
                        extraDetail = "Roll riêng mọi hệ",
                        baseFrames = 30,
                        treasureFrames = 30,
                        noTreasureFrames = 30
                    )
                )
            }

            // 6. Knockback (Native 30@chance + Talent 8 + Fruit Treasure +30% khoảng đẩy + Combo Knockback Up)
            val nKb = parseNativeAbility(unit.rawAbilities, 30)
            val kbChance = ((nKb?.getOrElse(0) { 0 } ?: 0) + talParam(8, 0)).coerceIn(0, 100)
            if (kbChance > 0) {
                val comboFactor = (100.0 + combo.knockbackEffectUpPct) / 100.0
                add(
                    ComputedCcEffect(
                        name = "Knockback",
                        chancePct = kbChance,
                        isDistanceEffect = true,
                        treasureDistanceMult = 1.3 * comboFactor,
                        noTreasureDistanceMult = 1.0 * comboFactor,
                        comboBonusPct = combo.knockbackEffectUpPct
                    )
                )
            }
        }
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
