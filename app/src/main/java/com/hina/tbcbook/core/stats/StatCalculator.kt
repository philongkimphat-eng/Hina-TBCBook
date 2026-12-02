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
     * Tính độc lập từng hit trong Multi-Hit theo đúng thứ tự cắt cụt số nguyên của stats.pdf.
     */
    private fun scaleSingleCatHit(rawCol: Int, unit: CatForm, ctx: CatStatContext): Pair<Int, Int> {
        val a1 = scaleStat(rawCol, ctx.level, unit.curve)
        val a2 = (ctx.treasureAtkPct.toLong() * a1) / 100L + a1
        val a3 = ((ctx.comboAtkUpPct.toLong() + 100L) * a2) / 100L
        val bAtk = ctx.talAttackBuffPct + if (unit.formIndex >= 2) ctx.legendOrbAtkPct else 0
        val a4 = if (bAtk > 0) (a3 * (bAtk.toLong() + 100L)) / 100L else a3
        val bAtkPlus = ctx.talAttackBuffPlusPct
        val dmg = (if (bAtkPlus > 0) (a4 * (bAtkPlus.toLong() + 100L)) / 100L else a4).toInt()

        // Mục 11 (d16): Attack Up Orb cộng theo % cột sát thương gốc của riêng hit đó (form >= 2)
        val dmgWithOrb = if (unit.formIndex >= 2 && ctx.attackUpOrbPct > 0) {
            (dmg.toLong() + (rawCol.toLong() * ctx.attackUpOrbPct.toLong()) / 100L).toInt()
        } else {
            dmg
        }
        return dmg to dmgWithOrb
    }

    fun computeCat(unit: CatForm, ctx: CatStatContext): ComputedCatStats {
        // 1. HP (64-bit -> lo32)
        val v1 = scaleStat(unit.baseHp, ctx.level, unit.curve)
        val v2 = (ctx.treasureHpPct.toLong() * v1) / 100L + v1
        val v3 = ((ctx.comboDefUpPct.toLong() + 100L) * v2) / 100L
        val bHp = ctx.talHealthBuffPct + if (unit.formIndex >= 2) ctx.legendOrbHpPct else 0
        val v4 = if (bHp > 0) (v3 * (bHp.toLong() + 100L)) / 100L else v3
        val bHpPlus = ctx.talHealthBuffPlusPct
        val hpMax = (if (bHpPlus > 0) (v4 * (bHpPlus.toLong() + 100L)) / 100L else v4).toInt()

        // 2. Multi-Hit: tính riêng từng hit rồi mới cộng tổng
        val computedHits = unit.hits.map { hit ->
            val (dmg, dmgOrb) = scaleSingleCatHit(hit.baseDamage, unit, ctx)
            ComputedHit(
                damage = dmg,
                damageWithOrb = dmgOrb,
                hitFrame = hit.hitFrame,
                canProc = hit.canProc,
                ldStart = hit.ldStart,
                ldWidth = hit.ldWidth
            )
        }

        // 3. Speed (Mục 6.1): Talent tốc độ nhân đôi trước khi nhân Combo
        val speed = ((ctx.comboSpeedUpPct + 100) * (unit.speed + 2 * ctx.talMoveSpeedUp)) / 100

        // 4. TBA & Attack Frequency (Mục 6.2)
        val effectiveTba = if (unit.tbaFrames <= 0) {
            0
        } else {
            ((100 - ctx.talTbaDownPct) * unit.tbaFrames) / 100
        }

        val lastHitFrame = unit.hits.maxOfOrNull { it.hitFrame } ?: 0
        val attackCycle = when {
            ctx.talTbaDownPct == 0 && unit.baseAttackFrequency > 0 -> unit.baseAttackFrequency
            effectiveTba <= 0 -> (lastHitFrame + unit.backswingFrames).coerceAtLeast(1)
            else -> maxOf(
                lastHitFrame + unit.backswingFrames,
                lastHitFrame + effectiveTba - 1
            ).coerceAtLeast(1)
        }

        // 5. Cooldown & Recharge (Mục 6.3 & 6.4): Sàn 60 frame
        val cooldown = maxOf(unit.baseCooldownFrames - ctx.talRecoverSpeedUpFrames, 0)
        val r = ctx.treasureRechargeFrames + 6 * ctx.researchLevel
        val w = cooldown - r - (ctx.comboResearchUpPct * r) / 100
        val recharge = if (w >= 61) w else 60

        // 6. Deploy Cost (Mục 6.5): Tính theo cent (x100) rồi đổi ra giá hiển thị
        val rawCostCents = unit.baseCostCh1 * 100
        val bCost = maxOf(rawCostCents - 100 * ctx.talCostDown, 0) / 100
        val tCost = (ctx.chapterCostTier + 2) * bCost
        var costCents = (tCost / 2) * 100
        for (comboDown in ctx.comboCostDownPcts) {
            costCents = ((100 - comboDown) * costCents / 10000) * 100
        }
        val deployCost = maxOf(costCents, 0) / 100

        val totalDamage = computedHits.sumOf { it.damage }
        val totalDamageWithOrb = computedHits.sumOf { it.damageWithOrb }
        val dps = ((totalDamage.toLong() * 30L) / attackCycle.toLong()).toInt()

        return ComputedCatStats(
            hp = hpMax,
            hits = computedHits,
            totalDamage = totalDamage,
            totalDamageWithOrb = totalDamageWithOrb,
            dps = dps,
            speed = speed,
            deployCost = deployCost,
            rechargeFrames = recharge,
            effectiveTbaFrames = effectiveTba,
            attackCycleFrames = attackCycle
        )
    }

    /**
     * Tính chỉ số phe Enemy theo magnification HP% và ATK% (số nguyên 64-bit, tính riêng từng hit).
     * Barrier cố định; Aku Shield nhân theo hpMagPct.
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
}
