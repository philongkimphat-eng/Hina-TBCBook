package com.hina.tbcbook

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
        // Massive Damage (x4 với Treasure, x3 với Aku/Relic/Traitless) + Surge Lv2 (100% -> x3)
        val hits = listOf(ComputedHit(damage = 1000, damageWithOrb = 1000, hitFrame = 20, canProc = true))
        val profile = UnitEffectProfile(
            hasMassiveDamage = true,
            surgeChancePct = 100,
            surgeLevel = 2,
            critChancePct = 10
        )

        // Bật Massive + Surge Lv2 (tắt Crit) -> 1000 * 4 * 3 = 12,000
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

        // Chuyển sang hệ không Treasure (Aku/Relic/Traitless) -> 1000 * 3 * 3 = 9,000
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

        // Chỉ bật Crit 10% -> Max = 2000 (x2), Trung bình = 1100 (x1.1)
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

        // Behemoth Slayer: x2.5 DMG, HP / 0.6
        val behemoth = EffectCalculator.computeEffectiveStats(
            baseHp = 12000, hits = hits, attackCycleFrames = 30,
            profile = UnitEffectProfile(hasBehemothSlayer = true),
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.BEHEMOTH_SLAYER))
        )
        assertEquals(2500L, behemoth.totalMaxDamage)
        assertEquals(20000L, behemoth.effectiveHp)

        // Colossus Slayer: x1.6 DMG, HP / 0.7
        val colossus = EffectCalculator.computeEffectiveStats(
            baseHp = 7000, hits = hits, attackCycleFrames = 30,
            profile = UnitEffectProfile(hasColossusSlayer = true),
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.COLOSSUS_SLAYER))
        )
        assertEquals(1600L, colossus.totalMaxDamage)
        assertEquals(10000L, colossus.effectiveHp)

        // Sage Slayer: x1.2 DMG, x2 HP
        val sage = EffectCalculator.computeEffectiveStats(
            baseHp = 10000, hits = hits, attackCycleFrames = 30,
            profile = UnitEffectProfile(hasSageSlayer = true),
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.SAGE_SLAYER))
        )
        assertEquals(1200L, sage.totalMaxDamage)
        assertEquals(20000L, sage.effectiveHp)

        // Witch Killer + Combo "My Very Best Friend" (x25 DMG / x50 HP)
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

        // EVA Angel Killer + Combo "You Will Find Happiness" (x25 DMG / x25 HP)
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
        // Awakened Bahamut Lv30: Hit 1 = 85000 (canProc=true), Hit 2 = 3400 (false), Hit 3 = 5100 (false)
        val bahamutHits = listOf(
            ComputedHit(85000, 85000, 5, canProc = true),
            ComputedHit(3400, 3400, 10, canProc = false),
            ComputedHit(5100, 5100, 20, canProc = false)
        )
        val bahamutProfile = UnitEffectProfile(explosionChancePct = 100)

        // Tâm nổ (+100% lên riêng Hit 1): 85000*2 + 3400 + 5100 = 178,500
        val expCenter = EffectCalculator.computeEffectiveStats(
            baseHp = 25500, hits = bahamutHits, attackCycleFrames = 93,
            profile = bahamutProfile,
            toggle = EffectToggleState(
                enabledEffects = setOf(EffectKind.EXPLOSION),
                explosionMode = ExplosionMode.CENTER_ONLY
            )
        )
        assertEquals(178500L, expCenter.totalMaxDamage)

        // Full 3 sóng nổ (+210% lên riêng Hit 1): 85000*3.1 + 3400 + 5100 = 272,000
        val expFull = EffectCalculator.computeEffectiveStats(
            baseHp = 25500, hits = bahamutHits, attackCycleFrames = 93,
            profile = bahamutProfile,
            toggle = EffectToggleState(
                enabledEffects = setOf(EffectKind.EXPLOSION),
                explosionMode = ExplosionMode.FULL_THREE_WAVES
            )
        )
        assertEquals(272000L, expFull.totalMaxDamage)

        // Enemy Malevolent Jamiera Cat: Savage Blow 20% (+500% -> x6)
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
        // Max = 10,000 * 6 = 60,000; Avg = 10,000 * (1 + 0.2 * 5) = 20,000
        assertEquals(60000L, enemyEff.totalMaxDamage)
        assertEquals(20000L, enemyEff.totalAverageDamage)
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
