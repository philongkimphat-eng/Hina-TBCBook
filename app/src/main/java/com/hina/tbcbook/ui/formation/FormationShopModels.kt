package com.hina.tbcbook.ui.formation

import com.hina.tbcbook.core.stats.CatGroup
import kotlin.random.Random

enum class ShopCurrency(val shortLabel: String) {
    XP("XP"),
    CATFOOD("CF")
}

/**
 * Các bậc hiếm mở bán trong ??? Shop:
 * - Special (non-legend): 17% — 1,000,000 XP
 * - Rare: 63% — 300 Catfood
 * - Super Rare: 35% — 1,200 Catfood
 * - Uber Rare: 1.8% — 3,000 Catfood (Bắn thông báo điện thoại khi reset ra)
 * - Legend Rare: 0.2% — 5,000 Catfood (Bắn thông báo điện thoại khi reset ra)
 */
enum class ShopUnitRarity(
    val rarityCode: Int,
    val displayLabel: String,
    val weightTenths: Int,
    val currency: ShopCurrency,
    val price: Int
) {
    SPECIAL(
        rarityCode = 1,
        displayLabel = "SPECIAL",
        weightTenths = 170,
        currency = ShopCurrency.XP,
        price = 1_000_000
    ),
    RARE(
        rarityCode = 2,
        displayLabel = "RARE",
        weightTenths = 630,
        currency = ShopCurrency.CATFOOD,
        price = 300
    ),
    SUPER_RARE(
        rarityCode = 3,
        displayLabel = "SUPER RARE",
        weightTenths = 350,
        currency = ShopCurrency.CATFOOD,
        price = 1_200
    ),
    UBER_RARE(
        rarityCode = 4,
        displayLabel = "UBER RARE",
        weightTenths = 18,
        currency = ShopCurrency.CATFOOD,
        price = 3_000
    ),
    LEGEND_RARE(
        rarityCode = 5,
        displayLabel = "LEGEND RARE",
        weightTenths = 2,
        currency = ShopCurrency.CATFOOD,
        price = 5_000
    );

    val isHighRarityAlert: Boolean
        get() = this == UBER_RARE || this == LEGEND_RARE

    companion object {
        fun fromRarityCode(code: Int): ShopUnitRarity? =
            entries.firstOrNull { it.rarityCode == code }
    }
}

data class ShopOfferItem(
    val slotIndex: Int,
    val catId: Int,
    val rarity: ShopUnitRarity,
    val currency: ShopCurrency = rarity.currency,
    val price: Int = rarity.price,
    val purchased: Boolean = false
) {
    val xpPrice: Int
        get() = if (currency == ShopCurrency.XP) price else 0
}

data class ShopRollOutcome(
    val snapshot: PlayerFormationSnapshot,
    val hasHighRarityAlert: Boolean,
    val highlightUnits: List<ShopOfferItem>
)

object MysteryShopRules {
    // Chủ quầy Nina: Unit 089 Form 2 (0-indexed formIndex = 1)
    const val SHOPKEEPER_NINA_ID = 89
    const val SHOPKEEPER_NINA_FORM = 1
    const val SHOPKEEPER_NINA_NAME = "Nina"

    const val SHOWCASE_SLOT_COUNT = 10
    const val REFRESH_INTERVAL_MS = 4L * 60L * 60L * 1000L

    // Giá Catfood để Next sang đợt chưng bày 10 unit mới ngay lập tức
    const val REROLL_CATFOOD_COST = 30

    // Giá Catfood để sửa cọc trong Battle bằng nút ảnh riêng
    const val STAKE_REPAIR_CATFOOD_COST = 300
    const val STAKE_REPAIR_ASSET_PATH = "shop/repair_stake.png"

    /**
     * Danh sách Special không bán trong ??? Shop (nhóm Legend Special đi theo sau / nhân vật chính)
     */
    val EXCLUDED_LEGEND_SPECIAL_IDS: Set<Int> = setOf(
        24,  // Valkyrie Cat
        25,  // Bahamut Cat
        130, // Ururun Wolf
        172, // Li'l Nyandam
        268, // Red Riding Mina
        323, // Miyamoku Musashi
        382, // Mecha-Bun
        414, // Eva Unit-02
        415, // Eva Unit-02 alias
        521, // Urs & Fenrir
        558, // Masked Grandmaster / Doron
        614, // Elder Beast Naala
        691  // Great Ape Luza
    )

    // Rare (63% — 300 CF)
    val RARE_POOL_IDS: List<Int> = listOf(
        37, 38, 41, 46, 47, 48, 49, 50, 51, 52,
        55, 56, 58, 78, 148, 149, 294, 295, 296, 297,
        298, 299, 301, 303, 308, 324
    )

    // Super Rare (35% — 1,200 CF)
    val SUPER_RARE_POOL_IDS: List<Int> = listOf(
        32, 33, 35, 36, 39, 40, 61, 68, 151, 287,
        307, 327, 349, 377, 445
    )

    // Uber Rare (1.8% — 3,000 CF)
    val UBER_RARE_POOL_IDS: List<Int> = listOf(
        44, 72, 76, 106, 355, 612
    )

    // Legend Rare (0.2% — 5,000 CF)
    val LEGEND_RARE_POOL_IDS: List<Int> = listOf(
        463, 478
    )

    fun resolveCandidateIdsForRarity(
        rarity: ShopUnitRarity,
        allCatGroups: List<CatGroup>
    ): List<Int> {
        val loadedIds = if (allCatGroups.isNotEmpty()) {
            allCatGroups.mapTo(HashSet()) { it.id }
        } else {
            emptySet()
        }

        val rawPool = when (rarity) {
            ShopUnitRarity.SPECIAL -> {
                allCatGroups
                    .filter { grp ->
                        grp.rarity == 1 &&
                            grp.id !in EXCLUDED_LEGEND_SPECIAL_IDS &&
                            !FormationRules.isExcludedFromCatStorage(grp.id, allCatGroups)
                    }
                    .map { it.id }
            }
            ShopUnitRarity.RARE -> RARE_POOL_IDS
            ShopUnitRarity.SUPER_RARE -> SUPER_RARE_POOL_IDS
            ShopUnitRarity.UBER_RARE -> UBER_RARE_POOL_IDS
            ShopUnitRarity.LEGEND_RARE -> LEGEND_RARE_POOL_IDS
        }

        if (loadedIds.isEmpty()) return rawPool.distinct()
        val matched = rawPool.filter { it in loadedIds }.distinct()
        return matched.ifEmpty { rawPool.distinct() }
    }

    fun rollRarity(random: Random = Random.Default): ShopUnitRarity {
        val totalWeight = ShopUnitRarity.entries.sumOf { it.weightTenths }.coerceAtLeast(1)
        var cursor = random.nextInt(totalWeight)
        for (tier in ShopUnitRarity.entries) {
            if (cursor < tier.weightTenths) return tier
            cursor -= tier.weightTenths
        }
        return ShopUnitRarity.RARE
    }

    fun generateShowcaseOffers(
        allCatGroups: List<CatGroup>,
        unlockedIds: Set<Int>,
        random: Random = Random.Default
    ): List<ShopOfferItem> {
        val poolsByRarity = ShopUnitRarity.entries.associateWith { tier ->
            val allIds = resolveCandidateIdsForRarity(tier, allCatGroups)
            val unowned = allIds.filter { it !in unlockedIds }
            if (unowned.isNotEmpty()) unowned else allIds
        }

        val pickedIds = HashSet<Int>(SHOWCASE_SLOT_COUNT)

        return (0 until SHOWCASE_SLOT_COUNT).mapNotNull { slotIdx ->
            val rolledTier = rollRarity(random)
            val primary = poolsByRarity[rolledTier].orEmpty().filter { it !in pickedIds }

            var chosenTier = rolledTier
            val chosenId = if (primary.isNotEmpty()) {
                primary[random.nextInt(primary.size)]
            } else {
                // Nếu bậc quay trúng đã hết sạch unit chưa trùng trên quầy, bốc sang bậc còn trống gần nhất
                val fallbackEntry = ShopUnitRarity.entries
                    .mapNotNull { tier ->
                        val avail = poolsByRarity[tier].orEmpty().filter { it !in pickedIds }
                        if (avail.isNotEmpty()) tier to avail else null
                    }
                    .firstOrNull()
                if (fallbackEntry != null) {
                    chosenTier = fallbackEntry.first
                    fallbackEntry.second[random.nextInt(fallbackEntry.second.size)]
                } else {
                    null
                }
            } ?: return@mapNotNull null

            pickedIds.add(chosenId)
            ShopOfferItem(
                slotIndex = slotIdx,
                catId = chosenId,
                rarity = chosenTier,
                currency = chosenTier.currency,
                price = chosenTier.price,
                purchased = chosenId in unlockedIds
            )
        }
    }

    fun hasHighRarityOffer(offers: List<ShopOfferItem>): Boolean =
        offers.any { it.rarity.isHighRarityAlert && !it.purchased }
}
