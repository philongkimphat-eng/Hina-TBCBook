package com.hina.tbcbook.ui.formation

import com.hina.tbcbook.core.stats.CatGroup
import kotlin.math.roundToInt

/**
 * Đại diện cho 1 ô trong khu vực 3 Ô Nhân Vật (Hero Squad)
 * - slotIndex = 0: Nhân vật Đội trưởng (điều khiển trực tiếp trong trận)
 * - slotIndex = 1, 2: Nhân vật Hỗ trợ (cộng hưởng chỉ số & đồng hành)
 */
data class FormationHeroSlot(
    val slotIndex: Int,
    val catId: Int,
    val formIndex: Int,
    val level: Int = 1
)

/**
 * Đại diện cho 1 ô trong khu vực 5 Slot Mèo (Cat Lineup)
 */
data class FormationCatSlot(
    val slotIndex: Int,
    val catId: Int,
    val formIndex: Int,
    val level: Int = 1
)

/**
 * Ảnh chụp nhanh toàn bộ dữ liệu đội hình & tiến trình XP của người chơi
 */
data class PlayerFormationSnapshot(
    val totalXp: Int,
    val heroSlots: List<FormationHeroSlot>, // Luôn đủ 3 ô (index 0..2)
    val catSlots: List<FormationCatSlot>,   // Luôn đủ 5 ô (index 0..4)
    val unlockedCatIds: Set<Int>,
    val unitLevels: Map<Int, Int>,
    val tutorialRewardClaimed: Boolean
) {
    val equippedHeroCount: Int
        get() = heroSlots.count { it.catId >= 0 }

    val equippedCatCount: Int
        get() = catSlots.count { it.catId >= 0 }

    val equippedDeckCount: Int
        get() = equippedHeroCount + equippedCatCount

    fun getUnitLevel(catId: Int): Int =
        (unitLevels[catId] ?: 1).coerceIn(1, FormationRules.MAX_UNIT_LEVEL)
}

object FormationRules {
    const val HERO_SLOT_COUNT = 3
    const val CAT_SLOT_COUNT = 5
    const val TOTAL_DECK_SLOTS = HERO_SLOT_COUNT + CAT_SLOT_COUNT
    const val MAX_UNIT_LEVEL = 30

    // ID 0-indexed khớp với cat.tsv và StoryUnitStatsResolver
    const val DEFAULT_BAHAMUT_ID = 25
    const val DEFAULT_BAHAMUT_FORM = 1 // Crazed Bahamut Cat (Form 2)
    const val TUTORIAL_GUIDE_089_ID = 89
    const val TUTORIAL_REWARD_EVA02_ID = 414 // Eva Unit-02 (CRO #415 -> index 414 trong cat.tsv)

    // 5 mèo cơ bản mặc định (ID 0..4)
    val DEFAULT_BASIC_CAT_IDS = listOf(0, 1, 2, 3, 4)

    fun resolveEva02Id(catGroups: List<CatGroup>): Int {
        return catGroups.firstOrNull { grp ->
            grp.forms.any { f ->
                f.name.contains("Eva Unit-02", ignoreCase = true) ||
                    f.name.contains("EVA 02", ignoreCase = true)
            }
        }?.id ?: TUTORIAL_REWARD_EVA02_ID
    }

    /**
     * Tính chi phí XP cần thiết để nâng 1 cấp cho nhân vật/mèo từ [currentLevel] lên [currentLevel + 1].
     */
    fun getUpgradeXpCost(currentLevel: Int): Int {
        val lv = currentLevel.coerceIn(1, MAX_UNIT_LEVEL)
        if (lv >= MAX_UNIT_LEVEL) return 0
        return (1200 + (lv - 1) * 650 + (lv - 1) * (lv - 1) * 45)
    }

    /**
     * Hệ số tăng trưởng chỉ số HP/ATK theo cấp độ trong Formation (mỗi cấp +8% chỉ số gốc)
     */
    fun getLevelStatMultiplier(level: Int): Float {
        val safeLv = level.coerceIn(1, MAX_UNIT_LEVEL)
        return 1f + (safeLv - 1) * 0.08f
    }

    fun scaleStatByLevel(baseValue: Int, level: Int): Int {
        return (baseValue * getLevelStatMultiplier(level)).roundToInt().coerceAtLeast(1)
    }
}
