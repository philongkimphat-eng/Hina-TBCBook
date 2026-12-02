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
        // 3 hit 101 ở Lv1 Full EoC (x2.5): mỗi hit = 252 -> tổng 756 (không phải 757)
        val stats = StatCalculator.computeCat(unit, CatStatContext(level = 1, attackUpOrbPct = 100))
        assertEquals(listOf(252, 252, 252), stats.hits.map { it.damage })
        assertEquals(756, stats.totalDamage)
        // Attack Up Orb hạng D (+100% raw col) cộng thêm +101 vào từng hit -> 353 * 3 = 1059
        assertEquals(1059, stats.totalDamageWithOrb)
        assertEquals(45, stats.attackCycleFrames)
    }

    @Test
    fun testParseCatTsvMultiHitAndDealeExtraTab() {
        val catTsv = buildString {
            appendLine("rarity\tform_count\tobtain\tevol\tmax_base_level\tmax_plus_level\tegg_id\tevol_require\tevol4_require\ttalents\tversion\torb_count\txp_curve\tevol_description\tevol4_description\tlevel_curve\tobtain_stage\tevol_stage\tname_fandom\tmax_plus_level_tw")
            appendLine("1\t3\t\t\t50\t0\t\t\t\t\t\t1\t\t\t\t1\t\t\tBahamut_Cat\t0")
        }
        val catStatTsv = buildString {
            appendLine("id\tname_tw\tname_jp\tprice\tdescription\thealth_point\tknockbacks\tspeed\trange\tpreswing_1\tpreswing_2\tpreswing_3\tattack_power_1\tattack_power_2\tattack_power_3\ttime_between_attacks\tbackswing\tattack_frequency\tattack_type\ttrait\tability_enabled\tlong_distance_1\tlong_distance_2\timmunity\tability\tcd")
            appendLine("0\t覺醒的巴哈姆特貓\t覚醒のネコムート\t3000\t\t1500\t6\t60\t200\t5\t10\t20\t5000\t200\t300\t0\t73\t93\t18\t0\t4\t\t\t0\t\t3200")
        }
        // Test luôn trường hợp dư 1 tab trống trước cột tiếng Anh giống dòng 359 của tcat.tsv
        val tcatTsv = buildString {
            appendLine("jp\ttw\ten\tkr")
            appendLine("覚醒のネコムート\t覺醒的巴哈姆特貓\t\tAwakened Bahamut Cat\t각성한 무트")
        }

        val groups = TbcTsvParser.parseCatDatabase(catTsv, catStatTsv, tcatTsv)
        assertEquals(1, groups.size)
        val bahamut = groups[0].forms[0]
        assertEquals("Awakened Bahamut Cat", bahamut.name)
        assertEquals(bahamutCurve, bahamut.curve)
        assertEquals(3, bahamut.hits.size)
        assertEquals(listOf(5000, 200, 300), bahamut.hits.map { it.baseDamage })
        assertEquals(listOf(5, 10, 20), bahamut.hits.map { it.hitFrame })
        assertTrue(bahamut.hits[0].canProc)
        assertFalse(bahamut.hits[1].canProc)
        assertFalse(bahamut.hits[2].canProc)
        assertEquals(0, bahamut.tbaFrames)

        // Lv30 Full EoC (x17): HP = 25,500; Hits = 85,000 / 3,400 / 5,100 -> Total 93,500
        val computed = StatCalculator.computeCat(bahamut, CatStatContext(level = 30))
        assertEquals(25500, computed.hp)
        assertEquals(listOf(85000, 3400, 5100), computed.hits.map { it.damage })
        assertEquals(93500, computed.totalDamage)
        assertEquals(93, computed.attackCycleFrames)
    }

    @Test
    fun testParseEnemyTsvNameMatchingAndShields() {
        val enemyTsv = buildString {
            appendLine("id\tname_tw\tname_jp\tname_fandom\tdescription\thealth_point\tknockbacks\tspeed\trange\tpreswing_1\tpreswing_2\tpreswing_3\tattack_power_1\tattack_power_2\tattack_power_3\ttime_between_attacks\tbackswing\tattack_frequency\tattack_type\ttrait\tability_enabled\tlong_distance_1\tlong_distance_2\timmunity\tability\tearn\tstar")
            appendLine("388\t激動咩咩\tウルトラメェメェ\tUltraBaaBaa\t\t500\t1\t4\t140\t15\t0\t0\t1000\t0\t0\t60\t20\t74\t1\t32\t4\t\t\t0\t38@266000\t500\t1")
            appendLine("552\t惡魔狗仔\t悪魔わんこ\tAku_Doge\t\t1000\t2\t10\t120\t8\t0\t0\t500\t0\t0\t30\t10\t37\t1\t2048\t4\t\t\t0\t39@4500!50\t200\t")
        }
        val tenemyTsv = buildString {
            appendLine("jp\ttw\ten\tkr")
            appendLine("ウルトラメェメェ\t激動咩咩\tUltraBaaBaa\t울트라 메에메에")
        }

        val enemies = TbcTsvParser.parseEnemyDatabase(enemyTsv, tenemyTsv)
        assertEquals(2, enemies.size)

        val baa = enemies[0]
        assertEquals("UltraBaaBaa", baa.name)
        assertTrue(baa.traits.contains("Starred Alien"))
        val baaStats = StatCalculator.computeEnemy(baa, hpMagPct = 200, atkMagPct = 150)
        assertEquals(1000, baaStats.hp)
        assertEquals(1500, baaStats.totalDamage)
        assertEquals(266000, baaStats.barrierHp) // Barrier cố định không nhân theo hpMag

        val aku = enemies[1]
        assertEquals("Aku Doge", aku.name) // Fallback chuẩn từ name_fandom
        val akuStats = StatCalculator.computeEnemy(aku, hpMagPct = 200, atkMagPct = 100)
        assertEquals(2000, akuStats.hp)
        assertEquals(9000, akuStats.akuShieldHp) // Aku Shield nhân theo hpMag 200%
        assertEquals(50, akuStats.akuShieldRegenPct)
    }
}
