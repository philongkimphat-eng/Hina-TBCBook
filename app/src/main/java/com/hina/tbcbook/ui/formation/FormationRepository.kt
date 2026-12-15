package com.hina.tbcbook.ui.formation

import android.content.Context
import com.hina.tbcbook.core.stats.CatGroup
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

class FormationRepository(context: Context) {

    companion object {
        private const val PREFS_NAME = "hina_tbc_formation_prefs_v1"
        private const val LEGACY_PREFS_NAME = "hina_tbc_progression_prefs"
        private const val KEY_MIGRATED_LEGACY = "migrated_from_legacy_v2"

        private const val KEY_TOTAL_XP = "total_xp"
        private const val KEY_CATFOOD = "player_catfood"
        private const val KEY_HERO_SLOTS = "hero_slots_v2_json"
        private const val KEY_LEGACY_HERO_SLOTS = "hero_slots_json"
        private const val KEY_CAT_SLOTS = "cat_slots_json"
        private const val KEY_UNLOCKED_IDS = "unlocked_cat_ids_json"
        private const val KEY_TUTORIAL_REWARD_CLAIMED = "tutorial_reward_claimed"
        private const val KEY_CHAPTER_2_CLEAR = "is_chapter_2_clear"
        private const val KEY_SHOP_OFFERS = "shop_offers_json"
        private const val KEY_SHOP_NEXT_RESET_MS = "shop_next_reset_epoch_ms"

        const val DEFAULT_STARTING_XP = 5_000
        const val DEFAULT_STARTING_CATFOOD = 150
    }

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        migrateFromLegacyIfNeeded()
    }

    private fun migrateFromLegacyIfNeeded() {
        if (prefs.getBoolean(KEY_MIGRATED_LEGACY, false)) return
        val legacy = appContext.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)

        val editor = prefs.edit().putBoolean(KEY_MIGRATED_LEGACY, true)

        if (!prefs.contains(KEY_TOTAL_XP)) {
            val legacyXp = if (legacy.contains("player_total_xp")) {
                legacy.getLong("player_total_xp", DEFAULT_STARTING_XP.toLong())
                    .coerceIn(0L, Int.MAX_VALUE.toLong())
                    .toInt()
            } else {
                DEFAULT_STARTING_XP
            }
            editor.putInt(KEY_TOTAL_XP, legacyXp)
        }

        if (!prefs.contains(KEY_CATFOOD)) {
            editor.putInt(KEY_CATFOOD, DEFAULT_STARTING_CATFOOD)
        }

        editor.apply()

        val legacyUnlocked = legacy.getStringSet("unlocked_cat_ids", emptySet())
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .map { if (it == 415) FormationRules.TUTORIAL_REWARD_EVA02_ID else it }
            .toSet()

        if (legacyUnlocked.isNotEmpty()) {
            val mergedUnlocked = readIntSet(KEY_UNLOCKED_IDS, emptySet()) + legacyUnlocked
            saveIntSet(KEY_UNLOCKED_IDS, mergedUnlocked)
        }

        if (!prefs.contains(KEY_HERO_SLOTS) && prefs.contains(KEY_LEGACY_HERO_SLOTS)) {
            val oldHeroes = readHeroSlots(KEY_LEGACY_HERO_SLOTS)
            val oldSlot0 = oldHeroes.firstOrNull { it.slotIndex == 0 }
            val oldSlot1 = oldHeroes.firstOrNull { it.slotIndex == 1 }
            if (oldSlot0 != null && oldSlot0.catId >= 0 && (oldSlot1 == null || oldSlot1.catId < 0)) {
                val migratedHeroes = listOf(
                    FormationHeroSlot(FormationRules.HERO_SLOT_LEFT, -1, 0, 1),
                    FormationHeroSlot(
                        FormationRules.HERO_SLOT_CENTER,
                        oldSlot0.catId,
                        oldSlot0.formIndex,
                        1
                    ),
                    FormationHeroSlot(FormationRules.HERO_SLOT_RIGHT, -1, 0, 1)
                )
                saveHeroSlots(migratedHeroes)
            }
        }
    }

    fun loadSnapshot(
        allCatGroups: List<CatGroup> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): PlayerFormationSnapshot {
        val totalXp = prefs.getInt(KEY_TOTAL_XP, DEFAULT_STARTING_XP).coerceAtLeast(0)
        val catfood = prefs.getInt(KEY_CATFOOD, DEFAULT_STARTING_CATFOOD).coerceAtLeast(0)
        val tutorialClaimed = prefs.getBoolean(KEY_TUTORIAL_REWARD_CLAIMED, false)
        val chapter2Clear = prefs.getBoolean(KEY_CHAPTER_2_CLEAR, false)
        val eva02Id = FormationRules.resolveEva02Id(allCatGroups)

        val defaultUnlocked = buildSet {
            add(FormationRules.DEFAULT_BAHAMUT_ID)
            addAll(FormationRules.DEFAULT_BASIC_CAT_IDS)
            if (tutorialClaimed) {
                add(eva02Id)
            }
        }
        val rawUnlocked = readIntSet(KEY_UNLOCKED_IDS, defaultUnlocked)
        val unlockedIds = rawUnlocked.map { if (it == 415) eva02Id else it }.toMutableSet().apply {
            add(FormationRules.DEFAULT_BAHAMUT_ID)
            addAll(FormationRules.DEFAULT_BASIC_CAT_IDS)
            if (tutorialClaimed) {
                add(eva02Id)
            }
        }

        // Chuẩn hóa 3 ô đứng: cho phép di chuyển/hoán đổi giữa các ô đã mở khóa
        val rawHeroes = readHeroSlots(KEY_HERO_SLOTS)
        val normalizedHeroes = (0 until FormationRules.HERO_SLOT_COUNT).map { idx ->
            val existing = rawHeroes.firstOrNull { it.slotIndex == idx }
            when (idx) {
                FormationRules.HERO_SLOT_LEFT -> {
                    if (tutorialClaimed && existing != null && existing.catId >= 0) {
                        val mappedId = if (existing.catId == 415) eva02Id else existing.catId
                        if (mappedId in unlockedIds) {
                            FormationHeroSlot(
                                slotIndex = idx,
                                catId = mappedId,
                                formIndex = clampFormIndex(mappedId, existing.formIndex, allCatGroups),
                                level = 1
                            )
                        } else {
                            FormationHeroSlot(idx, -1, 0, 1)
                        }
                    } else {
                        FormationHeroSlot(idx, -1, 0, 1)
                    }
                }
                FormationRules.HERO_SLOT_CENTER -> {
                    val hasSavedHeroes = rawHeroes.isNotEmpty()
                    if (hasSavedHeroes && existing != null && existing.catId < 0) {
                        FormationHeroSlot(idx, -1, 0, 1)
                    } else {
                        val centerId = existing?.catId?.takeIf { it >= 0 }
                            ?.let { if (it == 415) eva02Id else it }
                            ?.takeIf { it in unlockedIds }
                            ?: FormationRules.DEFAULT_BAHAMUT_ID
                        val defaultForm = if (centerId == FormationRules.DEFAULT_BAHAMUT_ID) {
                            FormationRules.DEFAULT_BAHAMUT_FORM
                        } else {
                            0
                        }
                        val requestedForm = existing?.takeIf { it.catId >= 0 }?.formIndex ?: defaultForm
                        FormationHeroSlot(
                            slotIndex = idx,
                            catId = centerId,
                            formIndex = clampFormIndex(centerId, requestedForm, allCatGroups),
                            level = 1
                        )
                    }
                }
                else -> FormationHeroSlot(FormationRules.HERO_SLOT_RIGHT, -1, 0, 1)
            }
        }.toMutableList()

        // Bảo đảm luôn có tối thiểu Bahamut hiện diện trên sân khấu 3 ô
        if (normalizedHeroes.none { it.isOccupied }) {
            normalizedHeroes[FormationRules.HERO_SLOT_CENTER] = FormationHeroSlot(
                slotIndex = FormationRules.HERO_SLOT_CENTER,
                catId = FormationRules.DEFAULT_BAHAMUT_ID,
                formIndex = clampFormIndex(
                    FormationRules.DEFAULT_BAHAMUT_ID,
                    FormationRules.DEFAULT_BAHAMUT_FORM,
                    allCatGroups
                ),
                level = 1
            )
        }

        // Chuẩn hóa 5 slot mèo phía dưới
        val rawCats = readCatSlots()
        val hasSavedCats = prefs.contains(KEY_CAT_SLOTS)
        val normalizedCats = (0 until FormationRules.CAT_SLOT_COUNT).map { idx ->
            val existing = rawCats.firstOrNull { it.slotIndex == idx }
            if (hasSavedCats && existing != null) {
                if (existing.catId >= 0) {
                    val mappedId = if (existing.catId == 415) eva02Id else existing.catId
                    if (mappedId in unlockedIds && !FormationRules.isExcludedFromCatStorage(mappedId, allCatGroups)) {
                        FormationCatSlot(
                            slotIndex = idx,
                            catId = mappedId,
                            formIndex = clampFormIndex(mappedId, existing.formIndex, allCatGroups),
                            level = 1
                        )
                    } else {
                        FormationCatSlot(idx, -1, 0, 1)
                    }
                } else {
                    FormationCatSlot(idx, -1, 0, 1)
                }
            } else {
                val defaultCatId = FormationRules.DEFAULT_BASIC_CAT_IDS.getOrElse(idx) { idx }
                FormationCatSlot(
                    slotIndex = idx,
                    catId = defaultCatId,
                    formIndex = 0,
                    level = 1
                )
            }
        }

        val (shopOffers, nextResetMs) = loadOrRotateShopOffers(
            allCatGroups = allCatGroups,
            unlockedIds = unlockedIds,
            nowMillis = nowMillis
        )

        return PlayerFormationSnapshot(
            totalXp = totalXp,
            catfood = catfood,
            heroSlots = normalizedHeroes,
            catSlots = normalizedCats,
            unlockedCatIds = unlockedIds,
            tutorialRewardClaimed = tutorialClaimed,
            isChapter2Clear = chapter2Clear,
            shopOffers = shopOffers,
            shopNextResetEpochMs = nextResetMs
        )
    }

    fun setTotalXp(newXp: Int, allCatGroups: List<CatGroup> = emptyList()): PlayerFormationSnapshot {
        prefs.edit().putInt(KEY_TOTAL_XP, newXp.coerceAtLeast(0)).apply()
        return loadSnapshot(allCatGroups)
    }

    fun addXp(deltaXp: Int, allCatGroups: List<CatGroup> = emptyList()): PlayerFormationSnapshot {
        if (deltaXp <= 0) return loadSnapshot(allCatGroups)
        val current = prefs.getInt(KEY_TOTAL_XP, DEFAULT_STARTING_XP).coerceAtLeast(0)
        val next = (current.toLong() + deltaXp.toLong()).coerceAtMost(999_999_999L).toInt()
        prefs.edit().putInt(KEY_TOTAL_XP, next).apply()
        return loadSnapshot(allCatGroups)
    }

    fun setCatfood(newCatfood: Int, allCatGroups: List<CatGroup> = emptyList()): PlayerFormationSnapshot {
        prefs.edit().putInt(KEY_CATFOOD, newCatfood.coerceAtLeast(0)).apply()
        return loadSnapshot(allCatGroups)
    }

    fun addCatfood(deltaCatfood: Int, allCatGroups: List<CatGroup> = emptyList()): PlayerFormationSnapshot {
        if (deltaCatfood <= 0) return loadSnapshot(allCatGroups)
        val current = prefs.getInt(KEY_CATFOOD, DEFAULT_STARTING_CATFOOD).coerceAtLeast(0)
        val next = (current.toLong() + deltaCatfood.toLong()).coerceAtMost(999_999_999L).toInt()
        prefs.edit().putInt(KEY_CATFOOD, next).apply()
        return loadSnapshot(allCatGroups)
    }

    fun markChapter2Clear(
        cleared: Boolean = true,
        allCatGroups: List<CatGroup> = emptyList()
    ): PlayerFormationSnapshot {
        prefs.edit().putBoolean(KEY_CHAPTER_2_CLEAR, cleared).apply()
        return loadSnapshot(allCatGroups)
    }

    fun claimBattleVictoryReward(
        earnedXp: Int,
        rewardCatId: Int?,
        isTutorialStage: Boolean,
        isChapter2FinalStage: Boolean = false,
        allCatGroups: List<CatGroup> = emptyList()
    ): PlayerFormationSnapshot {
        val current = loadSnapshot(allCatGroups)
        val safeEarnedXp = earnedXp.coerceAtLeast(0)
        val eva02Id = FormationRules.resolveEva02Id(allCatGroups)

        val shouldGrantFullTutorial = isTutorialStage && !current.tutorialRewardClaimed
        val xpToAdd = if (isTutorialStage && !shouldGrantFullTutorial) {
            (safeEarnedXp * 0.25f).toInt().coerceAtLeast(250)
        } else {
            safeEarnedXp
        }

        val nextXp = (current.totalXp.toLong() + xpToAdd.toLong())
            .coerceAtMost(999_999_999L)
            .toInt()
        val nextUnlocked = current.unlockedCatIds.toMutableSet()

        if (rewardCatId != null && rewardCatId >= 0) {
            val mappedRewardId = if (rewardCatId == 415) eva02Id else rewardCatId
            nextUnlocked.add(mappedRewardId)
        }
        if (isTutorialStage) {
            nextUnlocked.add(eva02Id)
        }

        prefs.edit()
            .putInt(KEY_TOTAL_XP, nextXp)
            .putBoolean(KEY_TUTORIAL_REWARD_CLAIMED, current.tutorialRewardClaimed || isTutorialStage)
            .putBoolean(KEY_CHAPTER_2_CLEAR, current.isChapter2Clear || isChapter2FinalStage)
            .apply()

        saveIntSet(KEY_UNLOCKED_IDS, nextUnlocked)
        return loadSnapshot(allCatGroups)
    }

    fun unlockNormalCatWithXp(
        catId: Int,
        allCatGroups: List<CatGroup> = emptyList()
    ): Pair<PlayerFormationSnapshot, Boolean> {
        val current = loadSnapshot(allCatGroups)
        if (catId < 0 || catId in current.unlockedCatIds) {
            return current to true
        }
        val cost = FormationRules.getNormalCatUnlockCost(catId)
        if (current.totalXp < cost) {
            return current to false
        }

        val nextXp = current.totalXp - cost
        val nextUnlocked = current.unlockedCatIds + catId
        prefs.edit().putInt(KEY_TOTAL_XP, nextXp).apply()
        saveIntSet(KEY_UNLOCKED_IDS, nextUnlocked)
        return loadSnapshot(allCatGroups) to true
    }

    fun purchaseShopOffer(
        offerSlotIndex: Int,
        allCatGroups: List<CatGroup> = emptyList()
    ): Pair<PlayerFormationSnapshot, Boolean> {
        val current = loadSnapshot(allCatGroups)
        val offer = current.shopOffers.firstOrNull { it.slotIndex == offerSlotIndex }
            ?: return current to false

        if (offer.purchased || offer.catId in current.unlockedCatIds) {
            return current to false
        }
        if (current.totalXp < offer.xpPrice) {
            return current to false
        }

        val nextXp = current.totalXp - offer.xpPrice
        val nextUnlocked = current.unlockedCatIds + offer.catId
        val nextOffers = current.shopOffers.map {
            if (it.slotIndex == offerSlotIndex) it.copy(purchased = true) else it
        }

        prefs.edit().putInt(KEY_TOTAL_XP, nextXp).apply()
        saveIntSet(KEY_UNLOCKED_IDS, nextUnlocked)
        saveShopOffers(nextOffers)
        return loadSnapshot(allCatGroups) to true
    }

    fun forceRefreshShop(
        allCatGroups: List<CatGroup>,
        nowMillis: Long = System.currentTimeMillis()
    ): PlayerFormationSnapshot {
        val current = loadSnapshot(allCatGroups, nowMillis)
        val generated = generateRandomShopOffers(allCatGroups, current.unlockedCatIds)
        val nextReset = nowMillis + FormationRules.SHOP_REFRESH_INTERVAL_MS
        saveShopOffers(generated)
        prefs.edit().putLong(KEY_SHOP_NEXT_RESET_MS, nextReset).apply()
        return loadSnapshot(allCatGroups, nowMillis)
    }

    /**
     * Lắp hoặc hoán đổi nhân vật vào 1 trong 3 Ô Nhân Vật đứng đã mở khóa
     */
    fun setHeroSlot(
        slotIndex: Int,
        catId: Int,
        formIndex: Int,
        allCatGroups: List<CatGroup> = emptyList()
    ): PlayerFormationSnapshot {
        val current = loadSnapshot(allCatGroups)
        if (!current.isHeroSlotUnlocked(slotIndex)) return current
        if (catId >= 0 && catId !in current.unlockedCatIds) return current

        val safeForm = if (catId >= 0) clampFormIndex(catId, formIndex, allCatGroups) else 0
        val heroes = current.heroSlots.toMutableList()

        if (catId >= 0) {
            val duplicateIdx = heroes.indexOfFirst { it.slotIndex != slotIndex && it.catId == catId }
            if (duplicateIdx >= 0) {
                val previousInTarget = heroes[slotIndex]
                heroes[duplicateIdx] = previousInTarget.copy(
                    slotIndex = duplicateIdx,
                    level = 1
                )
            }
        }

        heroes[slotIndex] = FormationHeroSlot(
            slotIndex = slotIndex,
            catId = catId,
            formIndex = safeForm,
            level = 1
        )

        // Không cho phép sân khấu trống toàn bộ 3 ô
        if (heroes.none { it.isOccupied }) return current

        saveHeroSlots(heroes)
        return loadSnapshot(allCatGroups)
    }

    /**
     * Kéo thả hoán đổi hoặc di chuyển nhân vật đứng giữa 2 ô đã mở khóa
     */
    fun swapHeroSlots(
        fromSlotIndex: Int,
        toSlotIndex: Int,
        allCatGroups: List<CatGroup> = emptyList()
    ): PlayerFormationSnapshot {
        if (fromSlotIndex !in 0 until FormationRules.HERO_SLOT_COUNT ||
            toSlotIndex !in 0 until FormationRules.HERO_SLOT_COUNT ||
            fromSlotIndex == toSlotIndex
        ) {
            return loadSnapshot(allCatGroups)
        }
        val current = loadSnapshot(allCatGroups)
        if (!current.isHeroSlotUnlocked(fromSlotIndex) || !current.isHeroSlotUnlocked(toSlotIndex)) {
            return current
        }

        val heroes = current.heroSlots.toMutableList()
        val fromHero = heroes[fromSlotIndex]
        val toHero = heroes[toSlotIndex]
        heroes[fromSlotIndex] = toHero.copy(slotIndex = fromSlotIndex, level = 1)
        heroes[toSlotIndex] = fromHero.copy(slotIndex = toSlotIndex, level = 1)

        if (heroes.none { it.isOccupied }) return current

        saveHeroSlots(heroes)
        return loadSnapshot(allCatGroups)
    }

    fun clearHeroSlot(
        slotIndex: Int,
        allCatGroups: List<CatGroup> = emptyList()
    ): PlayerFormationSnapshot {
        return setHeroSlot(slotIndex, -1, 0, allCatGroups)
    }

    fun clearLeftHeroSlot(allCatGroups: List<CatGroup> = emptyList()): PlayerFormationSnapshot {
        return setHeroSlot(FormationRules.HERO_SLOT_LEFT, -1, 0, allCatGroups)
    }

    /**
     * Lắp mèo vào 1 trong 5 Slot Mèo phía dưới (index 0..4)
     */
    fun setCatSlot(
        slotIndex: Int,
        catId: Int,
        formIndex: Int,
        allCatGroups: List<CatGroup> = emptyList()
    ): PlayerFormationSnapshot {
        if (slotIndex !in 0 until FormationRules.CAT_SLOT_COUNT) return loadSnapshot(allCatGroups)
        val current = loadSnapshot(allCatGroups)
        if (catId < 0 || catId !in current.unlockedCatIds) return current
        if (FormationRules.isExcludedFromCatStorage(catId, allCatGroups)) return current

        val safeForm = clampFormIndex(catId, formIndex, allCatGroups)
        val cats = current.catSlots.toMutableList()

        val duplicateIdx = cats.indexOfFirst { it.slotIndex != slotIndex && it.catId == catId }
        if (duplicateIdx >= 0) {
            val previousInTarget = cats[slotIndex]
            cats[duplicateIdx] = previousInTarget.copy(
                slotIndex = duplicateIdx,
                level = 1
            )
        }

        cats[slotIndex] = FormationCatSlot(
            slotIndex = slotIndex,
            catId = catId,
            formIndex = safeForm,
            level = 1
        )

        saveCatSlots(cats)
        return loadSnapshot(allCatGroups)
    }

    /**
     * Gỡ mèo khỏi 1 trong 5 Slot Mèo (giữ tối thiểu 1 mèo trong đội hình)
     */
    fun removeCatSlot(
        slotIndex: Int,
        allCatGroups: List<CatGroup> = emptyList()
    ): PlayerFormationSnapshot {
        if (slotIndex !in 0 until FormationRules.CAT_SLOT_COUNT) return loadSnapshot(allCatGroups)
        val current = loadSnapshot(allCatGroups)
        val occupiedCount = current.catSlots.count { it.catId >= 0 }
        if (occupiedCount <= 1 && current.catSlots[slotIndex].catId >= 0) {
            return current
        }

        val cats = current.catSlots.toMutableList()
        cats[slotIndex] = FormationCatSlot(slotIndex = slotIndex, catId = -1, formIndex = 0, level = 1)
        saveCatSlots(cats)
        return loadSnapshot(allCatGroups)
    }

    /**
     * Hoán đổi vị trí giữa 2 ô trong 5 Slot Mèo (kéo thả qua lại)
     */
    fun swapCatSlots(
        fromSlotIndex: Int,
        toSlotIndex: Int,
        allCatGroups: List<CatGroup> = emptyList()
    ): PlayerFormationSnapshot {
        if (fromSlotIndex !in 0 until FormationRules.CAT_SLOT_COUNT ||
            toSlotIndex !in 0 until FormationRules.CAT_SLOT_COUNT ||
            fromSlotIndex == toSlotIndex
        ) {
            return loadSnapshot(allCatGroups)
        }
        val current = loadSnapshot(allCatGroups)
        val cats = current.catSlots.toMutableList()
        val fromItem = cats[fromSlotIndex]
        val toItem = cats[toSlotIndex]
        cats[fromSlotIndex] = toItem.copy(slotIndex = fromSlotIndex, level = 1)
        cats[toSlotIndex] = fromItem.copy(slotIndex = toSlotIndex, level = 1)
        saveCatSlots(cats)
        return loadSnapshot(allCatGroups)
    }

    fun updateCatFormInFormation(
        catId: Int,
        newFormIndex: Int,
        allCatGroups: List<CatGroup> = emptyList()
    ): PlayerFormationSnapshot {
        val current = loadSnapshot(allCatGroups)
        val safeForm = clampFormIndex(catId, newFormIndex, allCatGroups)

        val heroIdx = current.heroSlots.indexOfFirst { it.catId == catId }
        if (heroIdx >= 0) {
            val heroes = current.heroSlots.toMutableList()
            heroes[heroIdx] = heroes[heroIdx].copy(formIndex = safeForm, level = 1)
            saveHeroSlots(heroes)
        }

        val catIdx = current.catSlots.indexOfFirst { it.catId == catId }
        if (catIdx >= 0) {
            val cats = current.catSlots.toMutableList()
            cats[catIdx] = cats[catIdx].copy(formIndex = safeForm, level = 1)
            saveCatSlots(cats)
        }

        return loadSnapshot(allCatGroups)
    }

    private fun loadOrRotateShopOffers(
        allCatGroups: List<CatGroup>,
        unlockedIds: Set<Int>,
        nowMillis: Long
    ): Pair<List<ShopOfferItem>, Long> {
        val savedResetMs = prefs.getLong(KEY_SHOP_NEXT_RESET_MS, 0L)
        val savedOffers = readShopOffers()

        val needsReset = savedResetMs <= 0L ||
            nowMillis >= savedResetMs ||
            (savedOffers.isEmpty() && allCatGroups.isNotEmpty())

        if (!needsReset) {
            val syncedOffers = savedOffers.map { offer ->
                if (!offer.purchased && offer.catId in unlockedIds) {
                    offer.copy(purchased = true)
                } else {
                    offer
                }
            }
            return syncedOffers to savedResetMs
        }

        val alignedResetMs = if (savedResetMs > 0L && nowMillis >= savedResetMs) {
            val elapsed = nowMillis - savedResetMs
            val periods = (elapsed / FormationRules.SHOP_REFRESH_INTERVAL_MS) + 1L
            savedResetMs + periods * FormationRules.SHOP_REFRESH_INTERVAL_MS
        } else {
            nowMillis + FormationRules.SHOP_REFRESH_INTERVAL_MS
        }

        if (allCatGroups.isEmpty()) {
            return emptyList<ShopOfferItem>() to alignedResetMs
        }

        val generated = generateRandomShopOffers(allCatGroups, unlockedIds)
        saveShopOffers(generated)
        prefs.edit().putLong(KEY_SHOP_NEXT_RESET_MS, alignedResetMs).apply()
        return generated to alignedResetMs
    }

    private fun generateRandomShopOffers(
        allCatGroups: List<CatGroup>,
        unlockedIds: Set<Int>
    ): List<ShopOfferItem> {
        val eva02Id = FormationRules.resolveEva02Id(allCatGroups)
        val eligibleByRarity = ShopUnitRarity.entries.associateWith { rarity ->
            val allInRarity = allCatGroups.filter { grp ->
                grp.rarity == rarity.rarityCode &&
                    grp.id != FormationRules.DEFAULT_BAHAMUT_ID &&
                    grp.id != eva02Id &&
                    grp.id != 415
            }
            val unowned = allInRarity.filter { it.id !in unlockedIds }
            (if (unowned.isNotEmpty()) unowned else allInRarity).toMutableList()
        }

        val totalWeight = ShopUnitRarity.entries.sumOf { it.weightPercent }.coerceAtLeast(1)
        val pickedIds = HashSet<Int>()

        return (0 until FormationRules.SHOP_SLOT_COUNT).mapNotNull { slotIdx ->
            val roll = Random.nextInt(totalWeight)
            val chosenRarity = when {
                roll < ShopUnitRarity.RARE.weightPercent -> ShopUnitRarity.RARE
                roll < ShopUnitRarity.RARE.weightPercent + ShopUnitRarity.SUPER_RARE.weightPercent ->
                    ShopUnitRarity.SUPER_RARE
                else -> ShopUnitRarity.UBER_RARE
            }

            val primaryPool = eligibleByRarity[chosenRarity].orEmpty()
                .filter { it.id !in pickedIds }
            val fallbackPool = ShopUnitRarity.entries
                .flatMap { eligibleByRarity[it].orEmpty() }
                .filter { it.id !in pickedIds }

            val candidate = when {
                primaryPool.isNotEmpty() -> primaryPool[Random.nextInt(primaryPool.size)]
                fallbackPool.isNotEmpty() -> fallbackPool[Random.nextInt(fallbackPool.size)]
                else -> null
            } ?: return@mapNotNull null

            pickedIds.add(candidate.id)
            val actualRarity = ShopUnitRarity.fromRarityCode(candidate.rarity) ?: chosenRarity
            ShopOfferItem(
                slotIndex = slotIdx,
                catId = candidate.id,
                rarity = actualRarity,
                xpPrice = actualRarity.xpPrice,
                purchased = candidate.id in unlockedIds
            )
        }
    }

    private fun clampFormIndex(catId: Int, requestedForm: Int, allCatGroups: List<CatGroup>): Int {
        val group = allCatGroups.firstOrNull { it.id == catId } ?: return requestedForm.coerceAtLeast(0)
        if (group.forms.isEmpty()) return 0
        return requestedForm.coerceIn(0, group.forms.lastIndex)
    }

    private fun readHeroSlots(key: String): List<FormationHeroSlot> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        FormationHeroSlot(
                            slotIndex = obj.optInt("slotIndex", i),
                            catId = obj.optInt("catId", -1),
                            formIndex = obj.optInt("formIndex", 0),
                            level = 1
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveHeroSlots(slots: List<FormationHeroSlot>) {
        val arr = JSONArray()
        for (s in slots) {
            arr.put(
                JSONObject().apply {
                    put("slotIndex", s.slotIndex)
                    put("catId", s.catId)
                    put("formIndex", s.formIndex)
                    put("level", 1)
                }
            )
        }
        prefs.edit().putString(KEY_HERO_SLOTS, arr.toString()).apply()
    }

    private fun readCatSlots(): List<FormationCatSlot> {
        val raw = prefs.getString(KEY_CAT_SLOTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        FormationCatSlot(
                            slotIndex = obj.optInt("slotIndex", i),
                            catId = obj.optInt("catId", -1),
                            formIndex = obj.optInt("formIndex", 0),
                            level = 1
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveCatSlots(slots: List<FormationCatSlot>) {
        val arr = JSONArray()
        for (s in slots) {
            arr.put(
                JSONObject().apply {
                    put("slotIndex", s.slotIndex)
                    put("catId", s.catId)
                    put("formIndex", s.formIndex)
                    put("level", 1)
                }
            )
        }
        prefs.edit().putString(KEY_CAT_SLOTS, arr.toString()).apply()
    }

    private fun readShopOffers(): List<ShopOfferItem> {
        val raw = prefs.getString(KEY_SHOP_OFFERS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val rarityCode = obj.optInt("rarityCode", ShopUnitRarity.RARE.rarityCode)
                    val rarity = ShopUnitRarity.fromRarityCode(rarityCode) ?: ShopUnitRarity.RARE
                    add(
                        ShopOfferItem(
                            slotIndex = obj.optInt("slotIndex", i),
                            catId = obj.optInt("catId", -1),
                            rarity = rarity,
                            xpPrice = obj.optInt("xpPrice", rarity.xpPrice),
                            purchased = obj.optBoolean("purchased", false)
                        )
                    )
                }
            }.filter { it.catId >= 0 }
        }.getOrDefault(emptyList())
    }

    private fun saveShopOffers(offers: List<ShopOfferItem>) {
        val arr = JSONArray()
        for (item in offers) {
            arr.put(
                JSONObject().apply {
                    put("slotIndex", item.slotIndex)
                    put("catId", item.catId)
                    put("rarityCode", item.rarity.rarityCode)
                    put("xpPrice", item.xpPrice)
                    put("purchased", item.purchased)
                }
            )
        }
        prefs.edit().putString(KEY_SHOP_OFFERS, arr.toString()).apply()
    }

    private fun readIntSet(key: String, fallback: Set<Int>): Set<Int> {
        val raw = prefs.getString(key, null) ?: return fallback
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    add(arr.getInt(i))
                }
            }
        }.getOrDefault(fallback)
    }

    private fun saveIntSet(key: String, values: Set<Int>) {
        val arr = JSONArray()
        values.sorted().forEach { arr.put(it) }
        prefs.edit().putString(key, arr.toString()).apply()
    }
}
