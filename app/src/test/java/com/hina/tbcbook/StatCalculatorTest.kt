package com.hina.tbcbook

import com.hina.tbcbook.core.parser.ComboTsvParser
import com.hina.tbcbook.core.parser.StageTsvParser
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
    fun testLunaciaCcTreasureAndFreezeComboDuration() {
        val lunacia = CatForm(
            id = 779, formIndex = 1, name = "Salvation's Daughter Lunacia", rarity = 4, curveId = 2, curve = typeBCurve,
            baseHp = 4000, hits = listOf(AttackHit(2000, hitFrame = 40, canProc = true)),
            speed = 15, range = 400, knockbacks = 3,
            baseCostCh1 = 3000, baseCooldownFrames = 3000,
            backswingFrames = 121, tbaFrames = 0, baseAttackFrequency = 161,
            rawAbilities = "25&|22@100!60|16&|5&|45@100!400!400",
            traits = listOf("Red", "Alien", "Zombie", "Relic")
        )
        val ctx = CatStatContext(level = 30)
        val stats = StatCalculator.computeCat(lunacia, ctx)

        val ccNoCombo = StatCalculator.computeCatCcEffects(lunacia, ctx, stats)
        assertEquals(1, ccNoCombo.size)
        val freeze = ccNoCombo[0]
        assertEquals("Freeze", freeze.name)
        assertEquals(60, freeze.baseFrames)
        assertEquals(72, freeze.treasureFrames)
        assertEquals(60, freeze.noTreasureFrames)
        assertEquals("2.40s", StatCalculator.formatSec(freeze.treasureFrames))
        assertEquals("2.00s", StatCalculator.formatSec(freeze.noTreasureFrames))

        val ccWithCombo = StatCalculator.computeCatCcEffects(
            lunacia, ctx, stats, combo = ComboAggregate(freezeEffectUpPct = 20)
        )
        assertEquals(86, ccWithCombo[0].treasureFrames)
        assertEquals(72, ccWithCombo[0].noTreasureFrames)
    }

    @Test
    fun testStageTsvParserBase36AndSpawns() {
        val mapTsv = buildString {
            appendLine("id\tname_tw\tname_jp\tstars\tmapcond\tstagecond\tmaterialdrop\tmultiplier\tflags\twaitfortimer\tresetmode\tspecialcond\tinvalid_combo\tlimit\tcostmulti")
            appendLine("0\t傳說的開始\t伝説のはじまり\t100,150,200,300\t\t\t\t\t\t\t0\t\t\t\t")
        }
        val stageTsv = buildString {
            appendLine("id\tname_tw\tname_jp\txp\thealth\tenergy\tlen\trand\tdrop\tconsecutive_drop\ttime\tmaxmaterial\tflags\tmax\tmin_spawn\tbg\tenemy_lines\tex_stage\tdifficulty")
            appendLine("0\t天搖地動\t大地を揺るがす\tqe\t60000\t1e\t4200\t0\t1,0,1\t\t\t3\t\t7\t1\t0\t0,50,0,60,180,100,0,5k|1b,1,0,,,99,1,b4\t\t1")
        }
        val tstageTsv = buildString {
            appendLine("jp\ttw\ten\tkr")
            appendLine("伝説のはじまり\t傳說的開始\tThe Legend Begins\t전설의 시작")
            appendLine("大地を揺るがす\t天搖地動\tEarthshaker\t대지를 흔들다")
        }
        val rewardTsv = buildString {
            appendLine("id\treward\ticon")
            appendLine("0\t加速\t")
        }
        val titemTsv = buildString {
            appendLine("jp\ttw\ten\tkr")
            appendLine("スピードアップ\t加速\tSpeed Up\t스피드 업")
        }

        val maps = StageTsvParser.parseStageDatabase(mapTsv, stageTsv, tstageTsv, rewardTsv, titemTsv)
        assertEquals(1, maps.size)
        val map = maps[0]
        assertEquals("The Legend Begins", map.name)
        assertEquals(listOf(100, 150, 200, 300), map.starMultipliers)
        assertEquals(1, map.stages.size)

        val stage = map.stages[0]
        assertEquals("Earthshaker", stage.name)
        assertEquals(950, stage.xp)     // Base-36 "qe" = 950
        assertEquals(50, stage.energy)  // Base-36 "1e" = 50
        assertEquals(60000, stage.baseHp)
        assertEquals(4200, stage.stageLength)
        assertEquals(1, stage.drops.size)
        assertEquals("Speed Up", stage.drops[0].rewardName)

        assertEquals(2, stage.enemySpawns.size)
        // Spawn 1: Doge (0), count=50, mag="5k" (200%)
        assertEquals(0, stage.enemySpawns[0].enemyId)
        assertEquals(50, stage.enemySpawns[0].count)
        assertEquals(200, stage.enemySpawns[0].magnificationPct)
        assertFalse(stage.enemySpawns[0].isBoss)
        // Spawn 2: Boss ID "1b" (47), mag="b4" (400%)
        assertEquals(47, stage.enemySpawns[1].enemyId)
        assertEquals(400, stage.enemySpawns[1].magnificationPct)
        assertTrue(stage.enemySpawns[1].isBoss)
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
        assertEquals(15, parsed[0].value)
        assertEquals("Biohazard", parsed[1].name)
        assertEquals(10, parsed[1].value)
        assertTrue(parsed[2].isUnitRestricted)

        val aggForBasicCat = CatComboScheme.aggregateForUnit(parsed, targetCatId = 0)
        assertEquals(15, aggForBasicCat.unitAttackUpPct)
        assertEquals(10, aggForBasicCat.researchPowerUpPct)
        assertEquals(0, aggForBasicCat.kaijinSlayerPct)

        val aggForRedRanger = CatComboScheme.aggregateForUnit(parsed, targetCatId = 831)
        assertEquals(2500, aggForRedRanger.kaijinSlayerPct)
    }

    @Test
    fun testParseCatTsvOrbCountAndBahamutTalent() {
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
        assertEquals(1, bahamut.orbCount)
        assertEquals(bahamutCurve, bahamut.curve)
        assertFalse(bahamut.hits[1].canProc)
    }
}
