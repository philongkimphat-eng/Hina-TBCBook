package com.hina.tbcbook.ui.formation

import com.hina.tbcbook.core.stats.CatGroup

/**
 * Đại diện cho 1 ô trong khu vực 3 Ô Nhân Vật đứng phía trên:
 * - slotIndex = 0: Ô Trái (Hỗ trợ — khóa ban đầu, mở khóa sau khi hoàn thành Tutorial)
 * - slotIndex = 1: Ô Giữa (Đội trưởng — mặc định đặt sẵn Bahamut Form 2, hiển thị <username>)
 * - slotIndex = 2: Ô Phải (Khóa)
 */
data class FormationHeroSlot(
    val slotIndex: Int,
    val catId: Int,
    val formIndex: Int,
    val level: Int = 1
) {
    val isOccupied: Boolean
        get() = catId >= 0
}

/**
 * Đại diện cho 1 ô trong khu vực 5 Slot Mèo phía dưới (luôn giữ Level 1 gốc ngoài trận)
 */
data class FormationCatSlot(
    val slotIndex: Int,
    val catId: Int,
    val formIndex: Int,
    val level: Int = 1
) {
    val isOccupied: Boolean
        get() = catId >= 0
}

/**
 * Các bậc hiếm mở bán trong SHOP bằng XP (Legend Rare thuộc tab Gacha tạm khóa)
 */
enum class ShopUnitRarity(
    val rarityCode: Int,
    val displayLabel: String,
    val weightPercent: Int,
    val xpPrice: Int
) {
    RARE(
        rarityCode = 2,
        displayLabel = "RARE",
        weightPercent = 60,
        xpPrice = 100_000
    ),
    SUPER_RARE(
        rarityCode = 3,
        displayLabel = "SUPER RARE",
        weightPercent = 35,
        xpPrice = 500_000
    ),
    UBER_RARE(
        rarityCode = 4,
        displayLabel = "UBER SUPER RARE",
        weightPercent = 3,
        xpPrice = 5_000_000
    );

    companion object {
        fun fromRarityCode(code: Int): ShopUnitRarity? =
            entries.firstOrNull { it.rarityCode == code }
    }
}

/**
 * Một vật phẩm unit bày bán trong 10 ô của SHOP
 */
data class ShopOfferItem(
    val slotIndex: Int,
    val catId: Int,
    val rarity: ShopUnitRarity,
    val xpPrice: Int,
    val purchased: Boolean = false
)

/**
 * Ảnh chụp nhanh toàn bộ trạng thái Đội hình, Tiền tệ (XP & Catfood), Tiến độ & Shop
 */
data class PlayerFormationSnapshot(
    val totalXp: Int,
    val catfood: Int,
    val heroSlots: List<FormationHeroSlot>, // Luôn đủ 3 ô (0 = Trái, 1 = Giữa, 2 = Phải)
    val catSlots: List<FormationCatSlot>,   // Luôn đủ 5 ô (0..4)
    val unlockedCatIds: Set<Int>,
    val tutorialRewardClaimed: Boolean,
    val isChapter2Clear: Boolean,
    val shopOffers: List<ShopOfferItem>,
    val shopNextResetEpochMs: Long
) {
    val leftHeroSlot: FormationHeroSlot
        get() = heroSlots.firstOrNull { it.slotIndex == FormationRules.HERO_SLOT_LEFT }
            ?: FormationHeroSlot(FormationRules.HERO_SLOT_LEFT, -1, 0, 1)

    val centerHeroSlot: FormationHeroSlot
        get() = heroSlots.firstOrNull { it.slotIndex == FormationRules.HERO_SLOT_CENTER }
            ?: FormationHeroSlot(
                FormationRules.HERO_SLOT_CENTER,
                FormationRules.DEFAULT_BAHAMUT_ID,
                FormationRules.DEFAULT_BAHAMUT_FORM,
                1
            )

    val rightHeroSlot: FormationHeroSlot
        get() = heroSlots.firstOrNull { it.slotIndex == FormationRules.HERO_SLOT_RIGHT }
            ?: FormationHeroSlot(FormationRules.HERO_SLOT_RIGHT, -1, 0, 1)

    val isLeftHeroSlotUnlocked: Boolean
        get() = tutorialRewardClaimed

    val isRightHeroSlotUnlocked: Boolean
        get() = false

    val isShopUnlocked: Boolean
        get() = FormationRules.SHOP_FORCE_UNLOCKED_FOR_TEST || isChapter2Clear

    val equippedHeroCount: Int
        get() = heroSlots.count { it.catId >= 0 }

    val equippedCatCount: Int
        get() = catSlots.count { it.catId >= 0 }

    val equippedDeckCount: Int
        get() = equippedCatCount

    /**
     * Chỉ số ngoài trận luôn cố định Level 1 gốc theo Form
     */
    fun getUnitLevel(catId: Int): Int = 1

    fun isHeroSlotUnlocked(slotIndex: Int): Boolean = when (slotIndex) {
        FormationRules.HERO_SLOT_LEFT -> isLeftHeroSlotUnlocked
        FormationRules.HERO_SLOT_CENTER -> true
        FormationRules.HERO_SLOT_RIGHT -> false
        else -> false
    }
}

object FormationRules {
    const val HERO_SLOT_COUNT = 3
    const val HERO_SLOT_LEFT = 0
    const val HERO_SLOT_CENTER = 1
    const val HERO_SLOT_RIGHT = 2

    const val CAT_SLOT_COUNT = 5

    // Cờ kiểm thử mở khóa SHOP ngay từ đầu; đặt về false sẽ khóa SHOP cho tới khi hoàn thành Chap 2
    const val SHOP_FORCE_UNLOCKED_FOR_TEST = true

    const val SHOP_SLOT_COUNT = 10
    const val SHOP_REFRESH_INTERVAL_MS = 4L * 60L * 60L * 1000L // 4 tiếng

    // ID 0-indexed khớp với cat.tsv và StoryUnitStatsResolver
    const val DEFAULT_BAHAMUT_ID = 25
    const val DEFAULT_BAHAMUT_FORM = 1 // Crazed Bahamut Cat (Form 2)
    const val TUTORIAL_GUIDE_089_ID = 89
    const val TUTORIAL_REWARD_EVA02_ID = 414 // Eva Unit-02 (index 414 trong cat.tsv)
    const val BIRD_CAT_ID = 5

    const val NORMAL_CAT_UNLOCK_XP_COST = 5_000

    // 5 mèo cơ bản mặc định mở khóa sẵn (ID 0..4)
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
     * Danh sách nhân vật đứng (tối đa 2 nhân vật: Bahamut Form 2 & Eva Unit-02 Form 1)
     */
    fun resolveSelectableHeroPool(
        unlockedCatIds: Set<Int>,
        allCatGroups: List<CatGroup>
    ): List<Pair<Int, Int>> {
        val eva02Id = resolveEva02Id(allCatGroups)
        return buildList {
            add(DEFAULT_BAHAMUT_ID to DEFAULT_BAHAMUT_FORM)
            if (eva02Id in unlockedCatIds) {
                add(eva02Id to 0)
            }
        }
    }

    /**
     * Loại bỏ hoàn toàn nhân vật đứng (Bahamut & Eva 02) khỏi kho mèo phía dưới
     */
    fun isExcludedFromCatStorage(catId: Int, allCatGroups: List<CatGroup>): Boolean {
        val eva02Id = resolveEva02Id(allCatGroups)
        return catId == DEFAULT_BAHAMUT_ID || catId == eva02Id || catId == 415
    }

    /**
     * Quy tắc hiển thị trong Kho Mèo phía dưới:
     * - Tab Normal (rarity == 0): Hiển thị cả mèo đã mở & mèo khóa (để mua bằng 5,000 XP).
     * - Các tab Special/Rare/Super Rare/Uber Rare/Legend Rare (rarity 1..5):
     *   Chỉ hiển thị các unit đã sở hữu (để trống nếu chưa có).
     */
    fun shouldShowInCatStorage(
        group: CatGroup,
        unlockedCatIds: Set<Int>,
        allCatGroups: List<CatGroup>
    ): Boolean {
        if (isExcludedFromCatStorage(group.id, allCatGroups)) return false
        return if (group.rarity == 0) {
            true
        } else {
            group.id in unlockedCatIds
        }
    }

    /**
     * Sắp xếp tab Normal: Mèo đã mở khóa xếp trước theo ID,
     * danh sách mèo khóa đẩy Bird Cat (ID = 5) lên vị trí đầu tiên.
     */
    fun sortNormalCatsWithBirdFirst(
        normalCats: List<CatGroup>,
        unlockedCatIds: Set<Int>
    ): List<CatGroup> {
        val unlocked = normalCats.filter { it.id in unlockedCatIds }.sortedBy { it.id }
        val locked = normalCats.filter { it.id !in unlockedCatIds }.sortedWith(
            compareBy<CatGroup> { if (it.id == BIRD_CAT_ID) 0 else 1 }
                .thenBy { it.id }
        )
        return unlocked + locked
    }

    fun getNormalCatUnlockCost(catId: Int): Int = NORMAL_CAT_UNLOCK_XP_COST
}
