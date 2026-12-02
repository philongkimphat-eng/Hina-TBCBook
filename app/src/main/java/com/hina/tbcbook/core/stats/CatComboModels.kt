package com.hina.tbcbook.core.stats

import kotlinx.serialization.Serializable

@Serializable
data class ComboUnitRequirement(
    val catId: Int,
    val formIndex: Int
)

@Serializable
data class CatCombo(
    val id: Int,
    val name: String,
    val nameTw: String,
    val typeId: Int,
    val levelIndex: Int,
    val value: Int,
    val units: List<ComboUnitRequirement>,
    val requirementId: Int = 1,
    val categoryId: Int = -1 // -1 = Toàn đội; 10 = Chỉ áp dụng cho các unit nằm trong Combo
) {
    val typeNameEn: String get() = CatComboScheme.typeName(typeId)
    val levelLabel: String get() = CatComboScheme.levelLabel(levelIndex)
    val formattedBonus: String get() = CatComboScheme.formatBonus(typeId, value)
    val isUnitRestricted: Boolean get() = categoryId == 10
}

/**
 * Tổng hợp toàn bộ hiệu ứng từ các Cat Combo đang kích hoạt cho một Cat cụ thể.
 * Đã tự động lọc theo `categoryId` (mục 1 stats.pdf) và tách riêng danh sách Cost Down để nhân nối tiếp.
 */
data class ComboAggregate(
    val activeCombos: List<CatCombo> = emptyList(),
    val unitAttackUpPct: Int = 0,          // type 0
    val unitDefenseUpPct: Int = 0,         // type 1
    val unitSpeedUpPct: Int = 0,           // type 2
    val cannonStartLevel: Int = 0,         // type 3
    val workerStartLevel: Int = 0,         // type 4
    val startingMoney: Int = 0,            // type 5
    val cannonPowerUpPct: Int = 0,         // type 6
    val cannonRechargeDownPct: Int = 0,    // type 7
    val workerSpeedUpPct: Int = 0,         // type 8
    val workerMaxUpPct: Int = 0,           // type 9
    val baseDefenseUpPct: Int = 0,         // type 10
    val researchPowerUpPct: Int = 0,       // type 11
    val accountingPowerUpPct: Int = 0,     // type 12
    val studyPowerUpPct: Int = 0,          // type 13
    val strongEffectUpPct: Int = 0,        // type 14
    val massiveEffectUpPct: Int = 0,       // type 15
    val resistantEffectUpPct: Int = 0,     // type 16
    val knockbackEffectUpPct: Int = 0,     // type 17
    val slowEffectUpPct: Int = 0,          // type 18
    val freezeEffectUpPct: Int = 0,        // type 19
    val weakenEffectUpPct: Int = 0,        // type 20
    val strengthenEffectUpPct: Int = 0,    // type 21
    val witchKillerEffectUpPct: Int = 0,   // type 22 (+400% -> x5 hiệu ứng gốc = x25 DMG / x50 HP)
    val evaKillerEffectUpPct: Int = 0,     // type 23 (+400% -> x5 hiệu ứng gốc = x25 DMG / x25 HP)
    val criticalRateUpPct: Int = 0,        // type 24 (chỉ cộng khi unit đã có sẵn Crit > 0)
    val kaijinSlayerPct: Int = 0,          // type 25
    val grantsWaveImmune: Boolean = false, // type 26
    val deployCostDownPcts: List<Int> = emptyList(), // type 27 (áp dụng lần lượt từng combo, không cộng dồn)
    val grantsSurgeImmune: Boolean = false // type 28
) {
    val isEmpty: Boolean get() = activeCombos.isEmpty()
}

/**
 * Bảng tra cứu chuẩn từ combos_scheme.json (29 loại hiệu ứng, các mức Sm/M/L/XL và giá trị tương ứng).
 */
object CatComboScheme {

    private val TYPE_NAMES_EN = listOf(
        "Unit Attack Up",           // 0
        "Unit Defense Up",          // 1
        "Unit Speed Up",            // 2
        "Cannon Start Level",       // 3
        "Worker Cat Start Level",   // 4
        "Starting Money",           // 5
        "Cat Cannon Power",         // 6
        "Cat Cannon Recharge",      // 7
        "Worker Cat Speed",         // 8
        "Worker Cat Max",           // 9
        "Cat Base Defense",         // 10
        "Research Power Up",        // 11
        "Accounting Power Up",      // 12
        "Study Power Up",           // 13
        "\"Strong\" Effect Up",     // 14
        "\"Massive Damage\" Effect Up", // 15
        "\"Resistant\" Effect Up",  // 16
        "\"Knockback\" Effect Up",  // 17
        "\"Slow\" Effect Up",       // 18
        "\"Freeze\" Effect Up",     // 19
        "\"Weaken\" Effect Up",     // 20
        "\"Strengthen\" Effect Up", // 21
        "\"Witch Killer\" Effect Up",     // 22
        "\"Eva Angel Killer\" Effect Up", // 23
        "\"Critical\" Rate Up",     // 24
        "Kaijin Slayer Effect",     // 25
        "Wave Immune",              // 26
        "Deploy Cost Down",         // 27
        "Surge Immune"              // 28
    )

    private val LEVEL_LABELS = listOf("Sm", "M", "L", "XL", "Remove", "Grant")

    private val VALUES_TABLE: List<List<Int>> = listOf(
        listOf(10, 15, 20, 30),             // 0: Unit Attack
        listOf(10, 20, 30, 50),             // 1: Unit Defense
        listOf(10, 15, 20, 30),             // 2: Unit Speed
        listOf(2, 4, 6, 10),                // 3: Cannon Start
        listOf(1, 2, 3, 4),                 // 4: Worker Start
        listOf(300, 500, 1000, 2000),       // 5: Starting Money
        listOf(20, 50, 100, 200),           // 6: Cannon Power
        listOf(20, 30, 40, 50),             // 7: Cannon Recharge
        listOf(10, 20, 30, 50),             // 8: Worker Speed
        listOf(10, 20, 30, 50),             // 9: Worker Max
        listOf(20, 50, 100, 200),           // 10: Base Defense
        listOf(10, 20, 30, 50, 100),        // 11: Research Power
        listOf(10, 20, 30, 50),             // 12: Accounting Power
        listOf(10, 15, 20, 30),             // 13: Study Power
        listOf(10, 20, 30, 50),             // 14: Strong Effect
        listOf(10, 20, 30, 50),             // 15: Massive Damage Effect
        listOf(10, 20, 30, 50),             // 16: Resistant Effect
        listOf(10, 20, 30, 50),             // 17: Knockback Effect
        listOf(10, 20, 30, 50),             // 18: Slow Effect
        listOf(10, 20, 30, 50),             // 19: Freeze Effect
        listOf(10, 20, 30, 50),             // 20: Weaken Effect
        listOf(20, 30, 50, 100),            // 21: Strengthen Effect
        listOf(400, 400, 400, 400, 400),    // 22: Witch Killer Effect
        listOf(400, 400, 400, 400, 400),    // 23: Eva Angel Killer Effect
        listOf(1, 2, 3, 4),                 // 24: Critical Rate
        listOf(0, 0, 0, 5, 2500, 2500, 2500), // 25: Kaijin Slayer
        listOf(1, 1, 1, 1, 1, 1),           // 26: Wave Immune
        listOf(5, 10, 15, 20, 0, 0, 0),     // 27: Deploy Cost Down
        listOf(1, 1, 1, 1, 1, 1)            // 28: Surge Immune
    )

    fun typeName(typeId: Int): String = TYPE_NAMES_EN.getOrElse(typeId) { "Combo Type #$typeId" }

    fun levelLabel(levelIndex: Int): String = LEVEL_LABELS.getOrElse(levelIndex) { "Lv.$levelIndex" }

    fun valueFor(typeId: Int, levelIndex: Int): Int {
        val row = VALUES_TABLE.getOrNull(typeId) ?: return 0
        return row.getOrElse(levelIndex) { row.lastOrNull() ?: 0 }
    }

    fun formatBonus(typeId: Int, value: Int): String = when (typeId) {
        3 -> "+$value Lv"
        4 -> "+$value Lv"
        5 -> "+${value}¢"
        7, 11, 27 -> "-$value%"
        25 -> if (value >= 1000) "x${value / 1000.0}" else "+$value%"
        26 -> "Wave Immune"
        28 -> "Surge Immune"
        else -> "+$value%"
    }

    /**
     * Gom nhóm các Combo đang bật và tính tổng chỉ số áp dụng cho `targetCatId`.
     */
    fun aggregateForUnit(activeCombos: List<CatCombo>, targetCatId: Int? = null): ComboAggregate {
        if (activeCombos.isEmpty()) return ComboAggregate()

        var atk = 0
        var def = 0
        var spd = 0
        var cannonStart = 0
        var workerStart = 0
        var startMoney = 0
        var cannonPow = 0
        var cannonRech = 0
        var workerSpd = 0
        var workerMax = 0
        var baseDef = 0
        var research = 0
        var accounting = 0
        var study = 0
        var strong = 0
        var massive = 0
        var resistant = 0
        var kb = 0
        var slow = 0
        var freeze = 0
        var weaken = 0
        var strengthen = 0
        var witch = 0
        var eva = 0
        var crit = 0
        var kaijin = 0
        var waveImm = false
        var surgeImm = false
        val costDowns = mutableListOf<Int>()
        val appliedCombos = mutableListOf<CatCombo>()

        for (combo in activeCombos) {
            // Mục 1 stats.pdf: Combo giới hạn nhóm nhân vật (category == 10) chỉ tính cho mèo trong Combo đó
            if (combo.categoryId == 10 && targetCatId != null && combo.units.none { it.catId == targetCatId }) {
                continue
            }
            appliedCombos.add(combo)
            val v = combo.value
            when (combo.typeId) {
                0 -> atk += v
                1 -> def += v
                2 -> spd += v
                3 -> cannonStart += v
                4 -> workerStart += v
                5 -> startMoney += v
                6 -> cannonPow += v
                7 -> cannonRech += v
                8 -> workerSpd += v
                9 -> workerMax += v
                10 -> baseDef += v
                11 -> research += v
                12 -> accounting += v
                13 -> study += v
                14 -> strong += v
                15 -> massive += v
                16 -> resistant += v
                17 -> kb += v
                18 -> slow += v
                19 -> freeze += v
                20 -> weaken += v
                21 -> strengthen += v
                22 -> witch += v
                23 -> eva += v
                24 -> crit += v
                25 -> kaijin = maxOf(kaijin, v)
                26 -> if (v > 0) waveImm = true
                27 -> if (v > 0) costDowns.add(v)
                28 -> if (v > 0) surgeImm = true
            }
        }

        return ComboAggregate(
            activeCombos = appliedCombos,
            unitAttackUpPct = atk,
            unitDefenseUpPct = def,
            unitSpeedUpPct = spd,
            cannonStartLevel = cannonStart,
            workerStartLevel = workerStart,
            startingMoney = startMoney,
            cannonPowerUpPct = cannonPow,
            cannonRechargeDownPct = cannonRech,
            workerSpeedUpPct = workerSpd,
            workerMaxUpPct = workerMax,
            baseDefenseUpPct = baseDef,
            researchPowerUpPct = research,
            accountingPowerUpPct = accounting,
            studyPowerUpPct = study,
            strongEffectUpPct = strong,
            massiveEffectUpPct = massive,
            resistantEffectUpPct = resistant,
            knockbackEffectUpPct = kb,
            slowEffectUpPct = slow,
            freezeEffectUpPct = freeze,
            weakenEffectUpPct = weaken,
            strengthenEffectUpPct = strengthen,
            witchKillerEffectUpPct = witch,
            evaKillerEffectUpPct = eva,
            criticalRateUpPct = crit,
            kaijinSlayerPct = kaijin,
            grantsWaveImmune = waveImm,
            deployCostDownPcts = costDowns,
            grantsSurgeImmune = surgeImm
        )
    }
}
