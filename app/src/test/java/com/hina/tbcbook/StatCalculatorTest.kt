package com.hina.tbcbook

import com.hina.tbcbook.core.parser.ComboTsvParser
import com.hina.tbcbook.core.parser.TbcTsvParser
import com.hina.tbcbook.core.stats.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatCalculatorTest {

    private val typeBCurve = TbcTsvParser.LEVEL_CURVES.getValue(2)
    private val bahamutCurve = TbcTsvParser.LEVEL_CURVES.getValue(1)

    @Test
    fun testMultiHitIndependentIntegerTruncation() {
        val unit = CatForm(
            id = 999, formIndex = 2, name = "MultiTest", rarity = 4, curveId = 2, curve = typeBCurve,
            baseHp = 1000,
            hits = listOf(
                AttackHit(101, hitFrame = 10, canProc = true),
                AttackHit(101, hitFrame = 20, canProc = false),
                AttackHit(101, hitFrame = 30, canProc = true)
            ),
            speed = 10, range = 300, knockbacks = 3,
            baseCostCh1 = 1000, baseCooldownFrames = 300,
            backswingFrames = 15, tbaFrames = 0, baseAttackFrequency = 45
        )
        val stats = StatCalculator.computeCat(unit, CatStatContext(level = 1, attackUpOrbPct = 100))
        assertEquals(listOf(252, 252, 252), stats.hits.map { it.damage })
        assertEquals(756, stats.totalDamage)
        assertEquals(1059, stats.totalDamageWithOrb)
        assertEquals(45, stats.attackCycleFrames)
    }

    @Test
    fun testBalrogTalentsAndFormGate() {
        val rawBalrogTalents =
            "0|10|10|67|67|20|200|0|0|0|0|10|7|-1|0|" +
            "22|10|5|50|0|0|0|0|0|0|22|8|-1|0|" +
            "32|10|2|20|0|0|0|0|0|0|27|8|-1|0|" +
            "31|10|2|20|0|0|0|0|0|0|28|8|-1|0|" +
            "25|10|50|500|0|0|0|0|0|0|31|8|-1|0"
        val talents = TbcTsvParser.parseTalents(rawBalrogTalents)
        assertEquals(5, talents.size)

        val balrogTf = CatForm(
            id = 44, formIndex = 2, name = "Greater Balrog Cat", rarity = 4, curveId = 2, curve = typeBCurve,
            baseHp = 4500, hits = listOf(AttackHit(3300, hitFrame = 24, canProc = true)),
            speed = 12, range = 180, knockbacks = 4,
            baseCostCh1 = 1500, baseCooldownFrames = 1100,
            backswingFrames = 15, tbaFrames = 44, baseAttackFrequency = 67,
            talents = talents
        )

        val maxTalents = mapOf(10 to 10, 31 to 10, 32 to 10, 25 to 10)
        val statsTf = StatCalculator.computeCat(balrogTf, CatStatContext(level = 30, talentLevels = maxTalents))
        assertEquals(91800, statsTf.hp)
        assertEquals(67320, statsTf.totalDamage)
        assertEquals(33, statsTf.strengthenThresholdPct)
        assertEquals(200, statsTf.strengthenBoostPct)
        assertEquals(201960, statsTf.strengthenedTotalDamage)
        assertEquals(1500, statsTf.deployCost)

        val balrogF1 = balrogTf.copy(formIndex = 0)
        val statsF1 = StatCalculator.computeCat(balrogF1, CatStatContext(level = 30, talentLevels = maxTalents))
        assertEquals(76500, statsF1.hp)
        assertEquals(56100, statsF1.totalDamage)
        assertEquals(2250, statsF1.deployCost)
        assertEquals(0, statsF1.strengthenBoostPct)
    }

    @Test
    fun testEffectStackingMassiveAndSurgeLv2PlusToggle() {
        val hits = listOf(ComputedHit(damage = 1000, damageWithOrb = 1000, hitFrame = 20, canProc = true))
        val profile = UnitEffectProfile(
            hasMassiveDamage = true,
            surgeChancePct = 100,
            surgeLevel = 2,
            critChancePct = 10
        )

        val resTreasure = EffectCalculator.computeEffectiveStats(
            baseHp = 10000,
            hits = hits,
            attackCycleFrames = 30,
            profile = profile,
            toggle = EffectToggleState(
                enabledEffects = setOf(EffectKind.MASSIVE_DAMAGE, EffectKind.SURGE),
                useFruitTreasure = true
            )
        )
        assertEquals(12000L, resTreasure.totalMaxDamage)
        assertEquals(12000L, resTreasure.totalAverageDamage)

        val resNoTreasure = EffectCalculator.computeEffectiveStats(
            baseHp = 10000,
            hits = hits,
            attackCycleFrames = 30,
            profile = profile,
            toggle = EffectToggleState(
                enabledEffects = setOf(EffectKind.MASSIVE_DAMAGE, EffectKind.SURGE),
                useFruitTreasure = false
            )
        )
        assertEquals(9000L, resNoTreasure.totalMaxDamage)

        val resCritOnly = EffectCalculator.computeEffectiveStats(
            baseHp = 10000,
            hits = hits,
            attackCycleFrames = 30,
            profile = profile,
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.CRITICAL))
        )
        assertEquals(2000L, resCritOnly.totalMaxDamage)
        assertEquals(1100L, resCritOnly.totalAverageDamage)
        assertTrue(resCritOnly.hasProbabilisticEffect)
    }

    @Test
    fun testSlayersAndWitchEvaCombos() {
        val hits = listOf(ComputedHit(damage = 1000, damageWithOrb = 1000, hitFrame = 30, canProc = true))

        val behemoth = EffectCalculator.computeEffectiveStats(
            baseHp = 12000, hits = hits, attackCycleFrames = 30,
            profile = UnitEffectProfile(hasBehemothSlayer = true),
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.BEHEMOTH_SLAYER))
        )
        assertEquals(2500L, behemoth.totalMaxDamage)
        assertEquals(20000L, behemoth.effectiveHp)

        val colossus = EffectCalculator.computeEffectiveStats(
            baseHp = 7000, hits = hits, attackCycleFrames = 30,
            profile = UnitEffectProfile(hasColossusSlayer = true),
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.COLOSSUS_SLAYER))
        )
        assertEquals(1600L, colossus.totalMaxDamage)
        assertEquals(10000L, colossus.effectiveHp)

        val sage = EffectCalculator.computeEffectiveStats(
            baseHp = 10000, hits = hits, attackCycleFrames = 30,
            profile = UnitEffectProfile(hasSageSlayer = true),
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.SAGE_SLAYER))
        )
        assertEquals(1200L, sage.totalMaxDamage)
        assertEquals(20000L, sage.effectiveHp)

        val witchCombo = EffectCalculator.computeEffectiveStats(
            baseHp = 10000, hits = hits, attackCycleFrames = 30,
            profile = UnitEffectProfile(hasWitchKiller = true),
            toggle = EffectToggleState(
                enabledEffects = setOf(EffectKind.WITCH_KILLER),
                witchComboActive = true
            )
        )
        assertEquals(25000L, witchCombo.totalMaxDamage)
        assertEquals(500000L, witchCombo.effectiveHp)

        val evaCombo = EffectCalculator.computeEffectiveStats(
            baseHp = 10000, hits = hits, attackCycleFrames = 30,
            profile = UnitEffectProfile(hasEvaAngelKiller = true),
            toggle = EffectToggleState(
                enabledEffects = setOf(EffectKind.EVA_ANGEL_KILLER),
                evaComboActive = true
            )
        )
        assertEquals(25000L, evaCombo.totalMaxDamage)
        assertEquals(250000L, evaCombo.effectiveHp)
    }

    @Test
    fun testExplosionMultiHitAndEnemySavageBlow6x() {
        val bahamutHits = listOf(
            ComputedHit(85000, 85000, 5, canProc = true),
            ComputedHit(3400, 3400, 10, canProc = false),
            ComputedHit(5100, 5100, 20, canProc = false)
        )
        val bahamutProfile = UnitEffectProfile(explosionChancePct = 100)

        val expCenter = EffectCalculator.computeEffectiveStats(
            baseHp = 25500, hits = bahamutHits, attackCycleFrames = 93,
            profile = bahamutProfile,
            toggle = EffectToggleState(
                enabledEffects = setOf(EffectKind.EXPLOSION),
                explosionMode = ExplosionMode.CENTER_ONLY
            )
        )
        assertEquals(178500L, expCenter.totalMaxDamage)

        val expFull = EffectCalculator.computeEffectiveStats(
            baseHp = 25500, hits = bahamutHits, attackCycleFrames = 93,
            profile = bahamutProfile,
            toggle = EffectToggleState(
                enabledEffects = setOf(EffectKind.EXPLOSION),
                explosionMode = ExplosionMode.FULL_THREE_WAVES
            )
        )
        assertEquals(272000L, expFull.totalMaxDamage)

        val enemy = EnemyUnit(
            id = 668, name = "Malevolent Jamiera Cat", baseHp = 100000,
            hits = listOf(AttackHit(10000, 20, canProc = true)),
            speed = 8, range = 170, knockbacks = 3,
            backswingFrames = 20, tbaFrames = 40, baseAttackFrequency = 59,
            rawAbilities = "9@20!500"
        )
        val enemyProfile = EffectCalculator.extractEnemyProfile(enemy)
        assertEquals(20, enemyProfile.savageBlowChancePct)
        assertEquals(500, enemyProfile.savageBlowBoostPct)

        val enemyEff = EffectCalculator.computeEffectiveStats(
            baseHp = 100000,
            hits = listOf(ComputedHit(10000, 10000, 20, canProc = true)),
            attackCycleFrames = 59,
            profile = enemyProfile,
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.SAVAGE_BLOW))
        )
        assertEquals(60000L, enemyEff.totalMaxDamage)
        assertEquals(20000L, enemyEff.totalAverageDamage)
    }

    @Test
    fun testComboTsvParserAndCategoryRestriction() {
        val combosTsv = buildString {
            appendLine("name\ttype\tlevel\tunits\trequirement\tcategory")
            appendLine("I LOVE JAPAN\t0\t1\t18,0,21,0,20,0,61,0\t1\t-1")
            appendLine("惡貓古堡\t11\t0\t19,0,11,0\t1\t-1")
            appendLine("紅色力量\t25\t5\t831,0\t1\t10")
        }
        val tcomboTsv = buildString {
            appendLine("jp\ttw\ten\tkr")
            appendLine("にっぽんいち\tI LOVE JAPAN\tCool Japan\t아이 러브 재팬")
            appendLine("バイオハザード\t惡貓古堡\tBiohazard\t바이오하자드")
            appendLine("レッドパワー\t紅色力量\tRed Strike\t레드 파워")
        }

        val parsed = ComboTsvParser.parseCombos(combosTsv, tcomboTsv)
        assertEquals(3, parsed.size)
        assertEquals("Cool Japan", parsed[0].name)
        assertEquals(15, parsed[0].value) // Unit Attack Up (M) = +15%
        assertEquals("Biohazard", parsed[1].name)
        assertEquals(10, parsed[1].value) // Research Power Up (Sm) = -10%
        assertTrue(parsed[2].isUnitRestricted)

        // Category = 10 (Red Strike) chỉ áp dụng cho Cat #831, không áp dụng cho Cat #0
        val aggForBasicCat = CatComboScheme.aggregateForUnit(parsed, targetCatId = 0)
        assertEquals(15, aggForBasicCat.unitAttackUpPct)
        assertEquals(10, aggForBasicCat.researchPowerUpPct)
        assertEquals(0, aggForBasicCat.kaijinSlayerPct)

        val aggForRedRanger = CatComboScheme.aggregateForUnit(parsed, targetCatId = 831)
        assertEquals(2500, aggForRedRanger.kaijinSlayerPct)
    }

    @Test
    fun testCatCombosAffectBaseStatsAndSequentialCostDown() {
        val unit = CatForm(
            id = 10, formIndex = 2, name = "ComboTestCat", rarity = 4, curveId = 2, curve = typeBCurve,
            baseHp = 1000, hits = listOf(AttackHit(1000, 15, canProc = true)),
            speed = 10, range = 300, knockbacks = 3,
            baseCostCh1 = 1000, baseCooldownFrames = 600,
            backswingFrames = 15, tbaFrames = 30, baseAttackFrequency = 44
        )
        val combo = ComboAggregate(
            unitAttackUpPct = 15,
            unitDefenseUpPct = 20,
            unitSpeedUpPct = 10,
            researchPowerUpPct = 20, // Biohazard + Bony Bone
            deployCostDownPcts = listOf(10, 10) // 2 combo -10% nhân nối tiếp (1500 -> 1350 -> 1215)
        )
        val stats = StatCalculator.computeCat(unit, CatStatContext(level = 1), combo)
        assertEquals(3000, stats.hp)
        assertEquals(2875, stats.totalDamage)
        assertEquals(11, stats.speed)
        assertEquals(284, stats.rechargeFrames)
        assertEquals(1215, stats.deployCost)
    }

    @Test
    fun testCatCombosAffectEffectsAndCriticalRateRule() {
        val hits = listOf(ComputedHit(1000, 1000, 20, canProc = true))

        // 1. Strong +10%, Massive +20%, Resistant +30% theo công thức stats.pdf
        val strongRes = EffectCalculator.computeEffectiveStats(
            baseHp = 10000, hits = hits, attackCycleFrames = 30,
            profile = UnitEffectProfile(hasStrongAgainst = true),
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.STRONG_AGAINST), useFruitTreasure = true),
            combo = ComboAggregate(strongEffectUpPct = 10)
        )
        assertEquals(1980L, strongRes.totalMaxDamage) // 1.8 * 1.1
        assertEquals(27778L, strongRes.effectiveHp)   // 2.5 / 0.9

        val massiveRes = EffectCalculator.computeEffectiveStats(
            baseHp = 10000, hits = hits, attackCycleFrames = 30,
            profile = UnitEffectProfile(hasMassiveDamage = true),
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.MASSIVE_DAMAGE), useFruitTreasure = true),
            combo = ComboAggregate(massiveEffectUpPct = 20)
        )
        assertEquals(4800L, massiveRes.totalMaxDamage) // 4.0 * 1.2

        val resistRes = EffectCalculator.computeEffectiveStats(
            baseHp = 10000, hits = hits, attackCycleFrames = 30,
            profile = UnitEffectProfile(hasResistant = true),
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.RESISTANT), useFruitTreasure = true),
            combo = ComboAggregate(resistantEffectUpPct = 30)
        )
        assertEquals(71429L, resistRes.effectiveHp) // 5.0 / 0.7

        // 2. Quy tắc Crit Combo (+2%): unit không có sẵn Crit vẫn là 0%; unit có 15% thành 17%
        val noCritCat = CatForm(
            id = 1, formIndex = 2, name = "NoCrit", rarity = 0, curveId = 0, curve = typeBCurve,
            baseHp = 100, hits = listOf(AttackHit(100, 10, true)),
            speed = 10, range = 140, knockbacks = 3, baseCostCh1 = 50, baseCooldownFrames = 150,
            backswingFrames = 10, tbaFrames = 30, baseAttackFrequency = 37, rawAbilities = ""
        )
        val critCat = noCritCat.copy(id = 16, name = "Moneko", rawAbilities = "4&15")
        val critCombo = ComboAggregate(criticalRateUpPct = 2)

        val noCritStats = StatCalculator.computeCat(noCritCat, CatStatContext(level = 1), critCombo)
        val noCritProfile = EffectCalculator.extractCatProfile(noCritCat, CatStatContext(level = 1), noCritStats, critCombo)
        assertEquals(0, noCritProfile.critChancePct)

        val critStats = StatCalculator.computeCat(critCat, CatStatContext(level = 1), critCombo)
        val critProfile = EffectCalculator.extractCatProfile(critCat, CatStatContext(level = 1), critStats, critCombo)
        assertEquals(17, critProfile.critChancePct)

        val critEff = EffectCalculator.computeEffectiveStats(
            baseHp = 1000, hits = hits, attackCycleFrames = 30,
            profile = critProfile,
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.CRITICAL)),
            combo = critCombo
        )
        assertEquals(1170L, critEff.totalAverageDamage) // 1000 * 1.17

        // 3. Witch Killer Combo bật trực tiếp từ ComboAggregate (+400%) -> x25 DMG / x50 HP
        val witchAuto = EffectCalculator.computeEffectiveStats(
            baseHp = 10000, hits = hits, attackCycleFrames = 30,
            profile = UnitEffectProfile(hasWitchKiller = true),
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.WITCH_KILLER), witchComboActive = false),
            combo = ComboAggregate(witchKillerEffectUpPct = 400)
        )
        assertEquals(25000L, witchAuto.totalMaxDamage)
        assertEquals(500000L, witchAuto.effectiveHp)
    }

    @Test
    fun testParseCatTsvAndBahamutTalent() {
        val catTsv = buildString {
            appendLine("rarity\tform_count\tobtain\tevol\tmax_base_level\tmax_plus_level\tegg_id\tevol_require\tevol4_require\ttalents\tversion\torb_count\txp_curve\tevol_description\tevol4_description\tlevel_curve\tobtain_stage\tevol_stage\tname_fandom\tmax_plus_level_tw")
            appendLine("1\t3\t\t\t50\t0\t\t\t\t0|67|10|28|100|800|800|0|0|0|0|94|7|-1|0|27|10|1|10|0|0|0|0|0|0|29|8|-1|0|46|0|0|0|0|0|0|0|0|0|55|9|-1|0\t\t1\t\t\t\t1\t\t\tBahamut_Cat\t0")
        }
        val catStatTsv = buildString {
            appendLine("id\tname_tw\tname_jp\tprice\tdescription\thealth_point\tknockbacks\tspeed\trange\tpreswing_1\tpreswing_2\tpreswing_3\tattack_power_1\tattack_power_2\tattack_power_3\ttime_between_attacks\tbackswing\tattack_frequency\tattack_type\ttrait\tability_enabled\tlong_distance_1\tlong_distance_2\timmunity\tability\tcd")
            appendLine("0\t覺醒的巴哈姆特貓\t覚醒のネコムート\t3000\t\t1500\t6\t60\t200\t5\t10\t20\t5000\t200\t300\t0\t73\t93\t18\t0\t4\t\t\t0\t\t3200")
        }
        val tcatTsv = buildString {
            appendLine("jp\ttw\ten\tkr")
            appendLine("覚醒のネコムート\t覺醒的巴哈姆特貓\t\tAwakened Bahamut Cat\t각성한 무트")
        }

        val groups = TbcTsvParser.parseCatDatabase(catTsv, catStatTsv, tcatTsv)
        val bahamut = groups[0].forms[0].copy(formIndex = 2)
        val ctx = CatStatContext(level = 30, talentLevels = mapOf(27 to 10, 67 to 10, 46 to 1))
        val computed = StatCalculator.computeCat(bahamut, ctx)
        val profile = EffectCalculator.extractCatProfile(bahamut, ctx, computed)

        assertEquals(bahamutCurve, bahamut.curve)
        assertEquals(70, computed.speed)
        assertEquals(100, profile.explosionChancePct)
        assertFalse(computed.hits[1].canProc)
    }
}
