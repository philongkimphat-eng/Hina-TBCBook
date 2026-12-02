package com.hina.tbcbook

import com.hina.tbcbook.core.stats.*
import org.junit.Assert.assertEquals
import org.junit.Test

class StatCalculatorTest {

    private val typeBCurve = listOf(20, 20, 20, 20, 20, 20, 10, 10, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5)
    private val bahamutCurve = listOf(20, 20, 20, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10)

    @Test
    fun testBasicCatPartialTreasures() {
        val basicCat = CatUnit(
            id = 0, name = "Cat", rarity = "NORMAL", curve = typeBCurve,
            baseHp = 100, baseAttacks = listOf(8), speed = 10, range = 140,
            knockbacks = 3, baseCostCh1 = 50, baseCooldownFrames = 60,
            foreswingFrames = 8, backswingFrames = 11, tbaFrames = 18
        )
        // Shield 200% (+100%), Sword 100% (+50%)
        val stats = StatCalculator.computeCat(
            basicCat,
            CatStatContext(level = 1, treasureHpPct = 100, treasureAtkPct = 50)
        )
        assertEquals(200, stats.hp)
        assertEquals(12, stats.totalDamage)
    }

    @Test
    fun testKasaJizoLevel20() {
        val jizo = CatUnit(
            id = 135, name = "Kasa Jizo", rarity = "UBER", curve = typeBCurve,
            baseHp = 900, baseAttacks = listOf(400), speed = 14, range = 320,
            knockbacks = 3, baseCostCh1 = 500, baseCooldownFrames = 390,
            foreswingFrames = 19, backswingFrames = 19, tbaFrames = 76
        )
        val stats = StatCalculator.computeCat(jizo, CatStatContext(level = 20))
        assertEquals(10800, stats.hp)
        assertEquals(4800, stats.totalDamage)
    }

    @Test
    fun testAmaterasuCurveAtLv60AndLv70() {
        val amaterasu = CatUnit(
            id = 272, name = "Amaterasu", rarity = "UBER", curve = typeBCurve,
            formIndex = 2, baseHp = 3200, baseAttacks = listOf(1000), speed = 10, range = 455,
            knockbacks = 4, baseCostCh1 = 3100, baseCooldownFrames = 3746,
            foreswingFrames = 33, backswingFrames = 43, tbaFrames = 140
        )
        assertEquals(32000, StatCalculator.computeCat(amaterasu, CatStatContext(level = 60)).totalDamage)
        assertEquals(34500, StatCalculator.computeCat(amaterasu, CatStatContext(level = 70)).totalDamage)
    }

    @Test
    fun testAwakenedBahamutNoTba() {
        val bahamut = CatUnit(
            id = 25, name = "Awakened Bahamut", rarity = "SPECIAL", curve = bahamutCurve,
            formIndex = 2, baseHp = 1500, baseAttacks = listOf(5000), speed = 60, range = 200,
            knockbacks = 6, baseCostCh1 = 3000, baseCooldownFrames = 3200,
            foreswingFrames = 5, backswingFrames = 88, tbaFrames = 0
        )
        val stats = StatCalculator.computeCat(bahamut, CatStatContext(level = 30))
        assertEquals(25500, stats.hp)
        assertEquals(85000, stats.totalDamage)
        assertEquals(0, stats.effectiveTbaFrames)
        assertEquals(93, stats.attackCycleFrames)
    }

    @Test
    fun testEnemyMagnification() {
        val doge = EnemyUnit(
            id = 0, name = "Doge", baseHp = 100, baseAttacks = listOf(50),
            speed = 5, range = 110, knockbacks = 3,
            foreswingFrames = 8, backswingFrames = 11, tbaFrames = 29
        )
        val stats = StatCalculator.computeEnemy(doge, hpMagPct = 120, atkMagPct = 100)
        assertEquals(120, stats.hp)
        assertEquals(50, stats.totalDamage)
    }
}
