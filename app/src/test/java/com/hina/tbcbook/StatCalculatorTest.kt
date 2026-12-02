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
        // Dữ liệu thực của Greater Balrog Cat từ cat.tsv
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

        // Form 3 (True Form): kích hoạt đủ Talent
        val statsTf = StatCalculator.computeCat(balrogTf, CatStatContext(level = 30, talentLevels = maxTalents))
        // HP Lv30 x17 = 76,500 -> +20% = 91,800
        assertEquals(91800, statsTf.hp)
        // ATK Lv30 x17 = 56,100 -> +20% = 67,320; Strengthen +200% tại <=33% HP -> 201,960
        assertEquals(67320, statsTf.totalDamage)
        assertEquals(33, statsTf.strengthenThresholdPct)
        assertEquals(200, statsTf.strengthenBoostPct)
        assertEquals(201960, statsTf.strengthenedTotalDamage)
        // Cost Ch2/SoL: (1500 - 500) * 1.5 = 1500¢
        assertEquals(1500, statsTf.deployCost)

        // Form 1 (formIndex = 0): Talent bị khóa theo stats.pdf mục 1
        val balrogF1 = balrogTf.copy(formIndex = 0)
        val statsF1 = StatCalculator.computeCat(balrogF1, CatStatContext(level = 30, talentLevels = maxTalents))
        assertEquals(76500, statsF1.hp)
        assertEquals(56100, statsF1.totalDamage)
        assertEquals(2250, statsF1.deployCost)
        assertEquals(0, statsF1.strengthenBoostPct)
    }

    @Test
    fun testUltraTalentTbaDownAndAttackBuffPlusTruncation() {
        // Test Anubis TBA Down (T61: 11..74%) + Ultra Attack Buff+ (T71: 10..50%) tách 2 bước cắt cụt
        val rawTalents =
            "0|31|10|2|20|0|0|0|0|0|0|28|8|-1|0|" +
            "71|5|10|50|0|0|0|0|0|0|103|14|-1|1|" +
            "61|10|11|74|0|0|0|0|0|0|82|14|-1|1|" +
            "27|10|1|10|0|0|0|0|0|0|29|5|-1|0"
        val talents = TbcTsvParser.parseTalents(rawTalents)
        assertTrue(talents.find { it.id == 71 }!!.isUltra)
        assertTrue(talents.find { it.id == 61 }!!.isUltra)

        val unit = CatForm(
            id = 258, formIndex = 2, name = "Almighty Anubis", rarity = 4, curveId = 2, curve = typeBCurve,
            baseHp = 3000, hits = listOf(AttackHit(101, hitFrame = 116, canProc = true)),
            speed = 11, range = 425, knockbacks = 3,
            baseCostCh1 = 2800, baseCooldownFrames = 3800,
            backswingFrames = 41, tbaFrames = 152, baseAttackFrequency = 267,
            talents = talents
        )

        val stats = StatCalculator.computeCat(
            unit,
            CatStatContext(level = 1, talentLevels = mapOf(31 to 10, 71 to 5, 61 to 10, 27 to 10))
        )
        // Raw 101 -> Full EoC x2.5 = 252 -> AttackBuff +20% = floor(252*120/100) = 302
        // -> AttackBuff+ +50% = floor(302*150/100) = 453 (hai lần cắt cụt độc lập)
        assertEquals(453, stats.totalDamage)
        // TBA 152 giảm 74% -> floor(26*152/100) = 39f; cycle = max(116+41, 116+39-1) = 157f
        assertEquals(39, stats.effectiveTbaFrames)
        assertEquals(157, stats.attackCycleFrames)
        // Speed 11 + 10 = 21
        assertEquals(21, stats.speed)
    }

    @Test
    fun testParseCatTsvAndEnemyTsv() {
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
        assertEquals("Awakened Bahamut Cat", bahamut.name)
        assertEquals(bahamutCurve, bahamut.curve)
        assertEquals(3, bahamut.talents.size)

        // Bật Move Speed Up Lv10 -> 60 + 10 = 70; Explosion Lv10 -> 100%; Immune to Slow (maxLv=1)
        val computed = StatCalculator.computeCat(
            bahamut,
            CatStatContext(level = 30, talentLevels = mapOf(27 to 10, 67 to 10, 46 to 1))
        )
        assertEquals(70, computed.speed)
        assertEquals(3, computed.activeTalentEffects.size)
        assertFalse(computed.hits[1].canProc)
    }
}
