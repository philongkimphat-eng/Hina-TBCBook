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
    fun testLunaciaCcTreasureAndFreezeComboDuration() {
        // Salvation's Daughter Lunacia: Freeze 100% 60f (2.00s), targets Red/Alien/Zombie/Relic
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

        // Không có Combo: 72f (2.40s) cho Red/Alien/Zombie và 60f (2.00s) cho Relic
        val ccNoCombo = StatCalculator.computeCatCcEffects(lunacia, ctx, stats)
        assertEquals(1, ccNoCombo.size)
        val freeze = ccNoCombo[0]
        assertEquals("Freeze", freeze.name)
        assertEquals(60, freeze.baseFrames)
        assertEquals(72, freeze.treasureFrames)
        assertEquals(60, freeze.noTreasureFrames)
        assertEquals("2.40s", StatCalculator.formatSec(freeze.treasureFrames))
        assertEquals("2.00s", StatCalculator.formatSec(freeze.noTreasureFrames))

        // Bật Combo Freeze Up M (+20%): 86f (2.87s) cho hệ có Treasure và 72f (2.40s) cho Relic
        val ccWithCombo = StatCalculator.computeCatCcEffects(
            lunacia, ctx, stats, combo = ComboAggregate(freezeEffectUpPct = 20)
        )
        assertEquals(86, ccWithCombo[0].treasureFrames)
        assertEquals(72, ccWithCombo[0].noTreasureFrames)
    }

    @Test
    fun testKnockbackTreasureAndComboDistance() {
        val unit = CatForm(
            id = 135, formIndex = 2, name = "Supernova Cosmo", rarity = 4, curveId = 2, curve = typeBCurve,
            baseHp = 2000, hits = listOf(AttackHit(1000, hitFrame = 100, canProc = true)),
            speed = 10, range = 850, knockbacks = 4,
            baseCostCh1 = 3000, baseCooldownFrames = 4000,
            backswingFrames = 50, tbaFrames = 200, baseAttackFrequency = 299,
            rawAbilities = "30@100|22@100!150"
        )
        val ctx = CatStatContext(level = 30)
        val stats = StatCalculator.computeCat(unit, ctx)
        val cc = StatCalculator.computeCatCcEffects(
            unit, ctx, stats, combo = ComboAggregate(knockbackEffectUpPct = 20)
        )
        val kb = cc.first { it.name == "Knockback" }
        assertTrue(kb.isDistanceEffect)
        assertEquals(1.56, kb.treasureDistanceMult, 0.001)   // 1.3 * 1.2
        assertEquals(1.20, kb.noTreasureDistanceMult, 0.001) // 1.0 * 1.2
    }

    @Test
    fun testEffectOrbsAndTraitStatOrbsAndAbilityOrbs() {
        val hits = listOf(ComputedHit(damage = 1000, damageWithOrb = 1000, hitFrame = 20, canProc = true))

        // 1. Strong Effect Up (S: +0.3x ATK, -10% taken) + Combo Strong Sm (+10%)
        val strongOrb = TalentOrbScheme.aggregate(
            orbs = listOf(EquippedOrb(OrbType.STRONG_EFFECT_UP, OrbRank.S)),
            formIndex = 2, maxSlots = 1,
            hasStrongAgainst = true, hasMassiveDamage = false, hasResistant = false
        )
        val strongRes = EffectCalculator.computeEffectiveStats(
            baseHp = 10000, hits = hits, attackCycleFrames = 30,
            profile = UnitEffectProfile(hasStrongAgainst = true),
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.STRONG_AGAINST), useFruitTreasure = true),
            combo = ComboAggregate(strongEffectUpPct = 10),
            orb = strongOrb
        )
        assertEquals(2310L, strongRes.totalMaxDamage) // (1.8 + 0.3) * 1.1
        assertEquals(30864L, strongRes.effectiveHp)   // 2.5 / 0.9 / 0.9

        // Effect Orb tự vô hiệu nếu unit không có Effect tương ứng
        val invalidStrongOrb = TalentOrbScheme.aggregate(
            orbs = listOf(EquippedOrb(OrbType.STRONG_EFFECT_UP, OrbRank.S)),
            formIndex = 2, maxSlots = 1,
            hasStrongAgainst = false, hasMassiveDamage = false, hasResistant = false
        )
        assertEquals(0, invalidStrongOrb.strongAtkAddThousandths)

        // 2. Massive Damage Up (S: +0.5x) + Combo Massive M (+20%) -> (4.0 + 0.5) * 1.2 = 5.4x
        val massiveOrb = TalentOrbScheme.aggregate(
            orbs = listOf(EquippedOrb(OrbType.MASSIVE_DAMAGE_UP, OrbRank.S)),
            formIndex = 2, maxSlots = 1,
            hasStrongAgainst = false, hasMassiveDamage = true, hasResistant = false
        )
        val massiveRes = EffectCalculator.computeEffectiveStats(
            baseHp = 10000, hits = hits, attackCycleFrames = 30,
            profile = UnitEffectProfile(hasMassiveDamage = true),
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.MASSIVE_DAMAGE), useFruitTreasure = true),
            combo = ComboAggregate(massiveEffectUpPct = 20),
            orb = massiveOrb
        )
        assertEquals(5400L, massiveRes.totalMaxDamage)

        // 3. Tough Effect Up (S: -25% taken) + Combo Resist Sm (+10%) -> 5.0 / 0.9 / 0.75
        val toughOrb = TalentOrbScheme.aggregate(
            orbs = listOf(EquippedOrb(OrbType.TOUGH_EFFECT_UP, OrbRank.S)),
            formIndex = 2, maxSlots = 1,
            hasStrongAgainst = false, hasMassiveDamage = false, hasResistant = true
        )
        val resistRes = EffectCalculator.computeEffectiveStats(
            baseHp = 10000, hits = hits, attackCycleFrames = 30,
            profile = UnitEffectProfile(hasResistant = true),
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.RESISTANT), useFruitTreasure = true),
            combo = ComboAggregate(resistantEffectUpPct = 10),
            orb = toughOrb
        )
        assertEquals(74074L, resistRes.effectiveHp)

        // 4. Trait Stat Orbs: Attack Up S (+5x IS cộng thẳng, không nhân Massive) & Defense Up S (-20% taken)
        val statOrbUnit = CatForm(
            id = 500, formIndex = 2, name = "OrbTester", rarity = 4, curveId = 2, curve = typeBCurve,
            orbCount = 2, baseHp = 1000, hits = listOf(AttackHit(100, 15, true)),
            speed = 10, range = 300, knockbacks = 3, baseCostCh1 = 1000, baseCooldownFrames = 600,
            backswingFrames = 15, tbaFrames = 30, baseAttackFrequency = 44, rawAbilities = "28&"
        )
        val statOrbs = TalentOrbScheme.aggregate(
            orbs = listOf(
                EquippedOrb(OrbType.ATTACK_UP, OrbRank.S),
                EquippedOrb(OrbType.DEFENSE_UP, OrbRank.S)
            ),
            formIndex = 2, maxSlots = 2,
            hasStrongAgainst = false, hasMassiveDamage = true, hasResistant = false
        )
        val ctx = CatStatContext(level = 1)
        val computed = StatCalculator.computeCat(statOrbUnit, ctx, orb = statOrbs)
        val profile = EffectCalculator.extractCatProfile(statOrbUnit, ctx, computed, orb = statOrbs)
        val eff = EffectCalculator.computeEffectiveStats(
            baseHp = computed.hp, hits = computed.hits, attackCycleFrames = computed.attackCycleFrames,
            profile = profile,
            toggle = EffectToggleState(
                enabledEffects = setOf(EffectKind.MASSIVE_DAMAGE, EffectKind.ATTACK_UP_ORB, EffectKind.DEFENSE_UP_ORB),
                useFruitTreasure = true
            ),
            orb = statOrbs
        )
        // Lv1 Full EoC: HP=2500, DMG=250. Massive x4 = 1000, Attack Up S (+5*100 = +500) -> 1500 (không nhân x4)
        assertEquals(1500L, eff.totalMaxDamage)
        // Defense Up S (-20% taken): 2500 / 0.8 = 3125
        assertEquals(3125L, eff.effectiveHp)

        // 5. Ability Orbs: Colossus Slayer (A: 1.4x DMG / 0.8x taken) & Berserker (S: +20% AP)
        val colBerserkOrbs = TalentOrbScheme.aggregate(
            orbs = listOf(
                EquippedOrb(OrbType.COLOSSUS_SLAYER, OrbRank.A),
                EquippedOrb(OrbType.BERSERKER, OrbRank.S)
            ),
            formIndex = 2, maxSlots = 2,
            hasStrongAgainst = false, hasMassiveDamage = false, hasResistant = false
        )
        val colProfile = UnitEffectProfile(
            hasColossusSlayer = true,
            colossusAtkPct = colBerserkOrbs.colossusAtkPct,
            colossusDefPct = colBerserkOrbs.colossusDefPct,
            colossusFromOrb = true,
            berserkerOrbAtkPct = colBerserkOrbs.berserkerAtkPct
        )
        val colRes = EffectCalculator.computeEffectiveStats(
            baseHp = 10000, hits = hits, attackCycleFrames = 30,
            profile = colProfile,
            toggle = EffectToggleState(enabledEffects = setOf(EffectKind.COLOSSUS_SLAYER, EffectKind.BERSERKER_ORB)),
            orb = colBerserkOrbs
        )
        // 1000 * 1.2 (Berserker S) * 1.4 (Colossus A) = 1680; HP = 10000 / 0.8 = 12500
        assertEquals(1680L, colRes.totalMaxDamage)
        assertEquals(12500L, colRes.effectiveHp)

        // 6. Ability Orbs ảnh hưởng chỉ số gốc: Boost SoL S (+50% HP/AP), Shortened Cooldown S (-15%), Cost Down S (-30%)
        val baseStatOrbs = TalentOrbScheme.aggregate(
            orbs = listOf(
                EquippedOrb(OrbType.BOOST_SOL, OrbRank.S),
                EquippedOrb(OrbType.SHORTENED_COOLDOWN, OrbRank.S),
                EquippedOrb(OrbType.PRODUCTION_COST_DOWN, OrbRank.S)
            ),
            formIndex = 2, maxSlots = 3,
            hasStrongAgainst = false, hasMassiveDamage = false, hasResistant = false
        )
        val baseOrbUnit = statOrbUnit.copy(hits = listOf(AttackHit(1000, 15, true)))
        val baseOrbStats = StatCalculator.computeCat(baseOrbUnit, CatStatContext(level = 1), orb = baseStatOrbs)
        assertEquals(3750, baseOrbStats.hp)
        assertEquals(3750, baseOrbStats.totalDamage)
        assertEquals(285, baseOrbStats.rechargeFrames)
        assertEquals(1050, baseOrbStats.deployCost)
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
