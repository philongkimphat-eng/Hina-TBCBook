package com.hina.tbcbook.ui.formation

import android.content.Context
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.ui.story.StoryPlayerPrefs
import org.json.JSONArray
import org.json.JSONObject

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
        private const val KEY_SHOP_OFFERS = "shop_offers_v2_json"
        private const val KEY_SHOP_NEXT_RESET_MS = "shop_next_reset_epoch_ms"
        private const val KEY_LAST_NOTIFIED_RESET_MS = "shop_last_notified_reset_ms"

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

    /**
     * Mua đồng minh trưng bày trong ??? Shop (hỗ trợ cả XP cho Special và Catfood cho Rare/Super/Uber/Legend).
     * Sau khi mua sẽ nhảy thẳng vào kho đồ Formation (unlockedCatIds).
     */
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

        val editor = prefs.edit()
        when (offer.currency) {
            ShopCurrency.XP -> {
                if (current.totalXp < offer.price) return current to false
                editor.putInt(KEY_TOTAL_XP, current.totalXp - offer.price)
            }
            ShopCurrency.CATFOOD -> {
                if (current.catfood < offer.price) return current to false
                editor.putInt(KEY_CATFOOD, current.catfood - offer.price)
            }
        }

        val nextUnlocked = current.unlockedCatIds + offer.catId
        val nextOffers = current.shopOffers.map {
            if (it.slotIndex == offerSlotIndex) it.copy(purchased = true) else it
        }

        editor.apply()
        saveIntSet(KEY_UNLOCKED_IDS, nextUnlocked)
        saveShopOffers(nextOffers)
        return loadSnapshot(allCatGroups) to true
    }

    /**
     * Trả Catfood (Next) để nhảy sang đợt chưng bày 10 unit mới ngay lập tức và đặt lại bộ đếm 4 tiếng.
     */
    fun rerollShopWithCatfood(
        allCatGroups: List<CatGroup>,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<ShopRollOutcome, Boolean> {
        val current = loadSnapshot(allCatGroups, nowMillis)
        val cost = MysteryShopRules.REROLL_CATFOOD_COST
        if (current.catfood < cost) {
            val emptyOutcome = ShopRollOutcome(
                snapshot = current,
                hasHighRarityAlert = MysteryShopRules.hasHighRarityOffer(current.shopOffers),
                highlightUnits = current.shopOffers.filter { it.rarity.isHighRarityAlert }
            )
            return emptyOutcome to false
        }

        val generated = MysteryShopRules.generateShowcaseOffers(allCatGroups, current.unlockedCatIds)
        val nextReset = nowMillis + MysteryShopRules.REFRESH_INTERVAL_MS
        saveShopOffers(generated)
        prefs.edit()
            .putInt(KEY_CATFOOD, current.catfood - cost)
            .putLong(KEY_SHOP_NEXT_RESET_MS, nextReset)
            .apply()

        val updated = loadSnapshot(allCatGroups, nowMillis)
        val highlights = updated.shopOffers.filter { it.rarity.isHighRarityAlert && !it.purchased }
        return ShopRollOutcome(
            snapshot = updated,
            hasHighRarityAlert = highlights.isNotEmpty(),
            highlightUnits = highlights
        ) to true
    }

    /**
     * Sửa cọc trong Battle với giá 300 Catfood.
     */
    fun repairBattleStakeWithCatfood(
        allCatGroups: List<CatGroup> = emptyList()
    ): Pair<PlayerFormationSnapshot, Boolean> {
        val current = loadSnapshot(allCatGroups)
        val currentStakeHp = StoryPlayerPrefs.getBaseCurrentHp(appContext)
        if (currentStakeHp >= StoryPlayerPrefs.BASE_MAX_HP) {
            return current to false
        }
        val cost = MysteryShopRules.STAKE_REPAIR_CATFOOD_COST
        if (current.catfood < cost) {
            return current to false
        }

        prefs.edit()
            .putInt(KEY_CATFOOD, current.catfood - cost)
            .apply()
        StoryPlayerPrefs.repairBaseFull(appContext)
        return loadSnapshot(allCatGroups) to true
    }

    fun forceRefreshShop(
        allCatGroups: List<CatGroup>,
        nowMillis: Long = System.currentTimeMillis()
    ): ShopRollOutcome {
        val current = loadSnapshot(allCatGroups, nowMillis)
        val generated = MysteryShopRules.generateShowcaseOffers(allCatGroups, current.unlockedCatIds)
        val nextReset = nowMillis + MysteryShopRules.REFRESH_INTERVAL_MS
        saveShopOffers(generated)
        prefs.edit().putLong(KEY_SHOP_NEXT_RESET_MS, nextReset).apply()
        val updated = loadSnapshot(allCatGroups, nowMillis)
        val highlights = updated.shopOffers.filter { it.rarity.isHighRarityAlert && !it.purchased }
        return ShopRollOutcome(
            snapshot = updated,
            hasHighRarityAlert = highlights.isNotEmpty(),
            highlightUnits = highlights
        )
    }

    fun shouldFireHighRarityNotificationForReset(resetEpochMs: Long): Boolean {
        val lastNotified = prefs.getLong(KEY_LAST_NOTIFIED_RESET_MS, 0L)
        return resetEpochMs > 0L && resetEpochMs != lastNotified
    }

    fun markHighRarityNotificationSent(resetEpochMs: Long) {
        prefs.edit().putLong(KEY_LAST_NOTIFIED_RESET_MS, resetEpochMs).apply()
    }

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

        if (heroes.none { it.isOccupied }) return current

        saveHeroSlots(heroes)
        return loadSnapshot(allCatGroups)
    }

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
            savedOffers.isEmpty()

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
            val periods = (elapsed / MysteryShopRules.REFRESH_INTERVAL_MS) + 1L
            savedResetMs + periods * MysteryShopRules.REFRESH_INTERVAL_MS
        } else {
            nowMillis + MysteryShopRules.REFRESH_INTERVAL_MS
        }

        val generated = MysteryShopRules.generateShowcaseOffers(allCatGroups, unlockedIds)
        saveShopOffers(generated)
        prefs.edit().putLong(KEY_SHOP_NEXT_RESET_MS, alignedResetMs).apply()
        return generated to alignedResetMs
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
                    val currencyName = obj.optString("currency", rarity.currency.name)
                    val currency = runCatching { ShopCurrency.valueOf(currencyName) }
                        .getOrDefault(rarity.currency)
                    add(
                        ShopOfferItem(
                            slotIndex = obj.optInt("slotIndex", i),
                            catId = obj.optInt("catId", -1),
                            rarity = rarity,
                            currency = currency,
                            price = obj.optInt("price", rarity.price),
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
                    put("currency", item.currency.name)
                    put("price", item.price)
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
