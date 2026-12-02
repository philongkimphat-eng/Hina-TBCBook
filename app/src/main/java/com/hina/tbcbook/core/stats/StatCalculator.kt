package com.hina.tbcbook.core.stats

import java.util.Locale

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
            26 -> "$name: -${p0}f (${String.format(Locale.US, "%.2fs", p0 / 30.0)})"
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
        totalComboAtkPct: Int,
        atkBuffPct: Int,
        atkBuffPlusPct: Int
    ): Pair<Int, Int> {
        val a1 = scaleStat(rawCol, ctx.level, unit.curve)
        val a2 = (ctx.treasureAtkPct.toLong() * a1) / 100L + a1
        val a3 = ((totalComboAtkPct.toLong() + 100L) * a2) / 100L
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
                totalComboAtkPct = totalComboAtkUpPct,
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
