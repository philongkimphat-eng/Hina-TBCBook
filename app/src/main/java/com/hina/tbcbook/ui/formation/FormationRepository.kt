package com.hina.tbcbook.ui.formation

import android.content.Context
import com.hina.tbcbook.core.stats.CatGroup
import org.json.JSONArray
import org.json.JSONObject

class FormationRepository(context: Context) {

    companion object {
        private const val PREFS_NAME = "hina_tbc_formation_prefs_v1"
        private const val LEGACY_PREFS_NAME = "hina_tbc_progression_prefs"
        private const val KEY_MIGRATED_LEGACY = "migrated_from_legacy_v1"

        private const val KEY_TOTAL_XP = "total_xp"
        private const val KEY_HERO_SLOTS = "hero_slots_json"
        private const val KEY_CAT_SLOTS = "cat_slots_json"
        private const val KEY_UNLOCKED_IDS = "unlocked_cat_ids_json"
        private const val KEY_UNIT_LEVELS = "unit_levels_json"
        private const val KEY_TUTORIAL_REWARD_CLAIMED = "tutorial_reward_claimed"
    }

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        migrateFromLegacyIfNeeded()
    }

    private fun migrateFromLegacyIfNeeded() {
        if (prefs.getBoolean(KEY_MIGRATED_LEGACY, false)) return
        val legacy = appContext.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        if (legacy.all.isEmpty()) {
            prefs.edit().putBoolean(KEY_MIGRATED_LEGACY, true).apply()
            return
        }

        val legacyXp = legacy.getLong("player_total_xp", 0L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        val legacyUnlocked = legacy.getStringSet("unlocked_cat_ids", emptySet())
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .map { if (it == 415) FormationRules.TUTORIAL_REWARD_EVA02_ID else it }
            .toSet()

        val legacyLevels = mutableMapOf<Int, Int>()
        for ((k, v) in legacy.all) {
            if (k.startsWith("cat_saved_level_") && v is Int && v > 1) {
                val rawId = k.removePrefix("cat_saved_level_").toIntOrNull() ?: continue
                val id = if (rawId == 415) FormationRules.TUTORIAL_REWARD_EVA02_ID else rawId
                legacyLevels[id] = v.coerceIn(1, FormationRules.MAX_UNIT_LEVEL)
            }
        }

        val editor = prefs.edit().putBoolean(KEY_MIGRATED_LEGACY, true)
        if (!prefs.contains(KEY_TOTAL_XP) && legacyXp > 0) {
            editor.putInt(KEY_TOTAL_XP, legacyXp)
        }
        editor.apply()

        if (legacyUnlocked.isNotEmpty()) {
            val mergedUnlocked = readIntSet(KEY_UNLOCKED_IDS, emptySet()) + legacyUnlocked
            saveIntSet(KEY_UNLOCKED_IDS, mergedUnlocked)
        }
        if (legacyLevels.isNotEmpty()) {
            val mergedLevels = readIntMap(KEY_UNIT_LEVELS).toMutableMap()
            for ((id, lv) in legacyLevels) {
                mergedLevels[id] = maxOf(mergedLevels[id] ?: 1, lv)
            }
            saveIntMap(KEY_UNIT_LEVELS, mergedLevels)
        }
    }

    fun loadSnapshot(allCatGroups: List<CatGroup> = emptyList()): PlayerFormationSnapshot {
        val totalXp = prefs.getInt(KEY_TOTAL_XP, 0).coerceAtLeast(0)
        val tutorialClaimed = prefs.getBoolean(KEY_TUTORIAL_REWARD_CLAIMED, false)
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

        val unitLevels = readIntMap(KEY_UNIT_LEVELS).toMutableMap()
        if (unitLevels.containsKey(415) && !unitLevels.containsKey(eva02Id)) {
            unitLevels[eva02Id] = unitLevels.remove(415) ?: 1
        }
        for (id in unlockedIds) {
            if ((unitLevels[id] ?: 0) < 1) {
                unitLevels[id] = 1
            }
        }

        val rawHeroes = readHeroSlots()
        val normalizedHeroes = (0 until FormationRules.HERO_SLOT_COUNT).map { idx ->
            val existing = rawHeroes.firstOrNull { it.slotIndex == idx }
            if (existing != null) {
                val mappedId = if (existing.catId == 415) eva02Id else existing.catId
                val safeForm = clampFormIndex(mappedId, existing.formIndex, allCatGroups)
                existing.copy(
                    catId = mappedId,
                    formIndex = safeForm,
                    level = (unitLevels[mappedId] ?: existing.level).coerceIn(1, FormationRules.MAX_UNIT_LEVEL)
                )
            } else {
                when (idx) {
                    0 -> FormationHeroSlot(
                        slotIndex = 0,
                        catId = FormationRules.DEFAULT_BAHAMUT_ID,
                        formIndex = clampFormIndex(
                            FormationRules.DEFAULT_BAHAMUT_ID,
                            FormationRules.DEFAULT_BAHAMUT_FORM,
                            allCatGroups
                        ),
                        level = unitLevels[FormationRules.DEFAULT_BAHAMUT_ID] ?: 1
                    )
                    else -> FormationHeroSlot(
                        slotIndex = idx,
                        catId = -1,
                        formIndex = 0,
                        level = 1
                    )
                }
            }
        }

        val rawCats = readCatSlots()
        val normalizedCats = (0 until FormationRules.CAT_SLOT_COUNT).map { idx ->
            val existing = rawCats.firstOrNull { it.slotIndex == idx }
            if (existing != null && existing.catId >= 0) {
                val mappedId = if (existing.catId == 415) eva02Id else existing.catId
                val safeForm = clampFormIndex(mappedId, existing.formIndex, allCatGroups)
                existing.copy(
                    catId = mappedId,
                    formIndex = safeForm,
                    level = (unitLevels[mappedId] ?: existing.level).coerceIn(1, FormationRules.MAX_UNIT_LEVEL)
                )
            } else {
                val defaultCatId = FormationRules.DEFAULT_BASIC_CAT_IDS.getOrElse(idx) { idx }
                FormationCatSlot(
                    slotIndex = idx,
                    catId = defaultCatId,
                    formIndex = 0,
                    level = unitLevels[defaultCatId] ?: 1
                )
            }
        }

        return PlayerFormationSnapshot(
            totalXp = totalXp,
            heroSlots = normalizedHeroes,
            catSlots = normalizedCats,
            unlockedCatIds = unlockedIds,
            unitLevels = unitLevels,
            tutorialRewardClaimed = tutorialClaimed
        )
    }

    /**
     * Cộng thưởng chiến thắng màn chơi (đặc biệt là màn Tutorial).
     */
    fun claimBattleVictoryReward(
        earnedXp: Int,
        rewardCatId: Int?,
        isTutorialStage: Boolean,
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

        val nextXp = (current.totalXp + xpToAdd).coerceAtLeast(0)
        val nextUnlocked = current.unlockedCatIds.toMutableSet()
        val nextLevels = current.unitLevels.toMutableMap()

        if (rewardCatId != null && rewardCatId >= 0) {
            val mappedRewardId = if (rewardCatId == 415) eva02Id else rewardCatId
            nextUnlocked.add(mappedRewardId)
            if ((nextLevels[mappedRewardId] ?: 0) < 1) {
                nextLevels[mappedRewardId] = 1
            }
        }
        if (isTutorialStage) {
            nextUnlocked.add(eva02Id)
            if ((nextLevels[eva02Id] ?: 0) < 1) {
                nextLevels[eva02Id] = 1
            }
        }

        prefs.edit()
            .putInt(KEY_TOTAL_XP, nextXp)
            .putBoolean(KEY_TUTORIAL_REWARD_CLAIMED, current.tutorialRewardClaimed || isTutorialStage)
            .apply()

        saveIntSet(KEY_UNLOCKED_IDS, nextUnlocked)
        saveIntMap(KEY_UNIT_LEVELS, nextLevels)

        return loadSnapshot(allCatGroups)
    }

    /**
     * Dùng XP để nâng cấp 1 nhân vật hoặc mèo lên +1 cấp
     */
    fun upgradeUnitWithXp(
        catId: Int,
        allCatGroups: List<CatGroup> = emptyList()
    ): PlayerFormationSnapshot {
        val current = loadSnapshot(allCatGroups)
        if (catId < 0 || catId !in current.unlockedCatIds) return current

        val oldLv = current.getUnitLevel(catId)
        if (oldLv >= FormationRules.MAX_UNIT_LEVEL) return current

        val cost = FormationRules.getUpgradeXpCost(oldLv)
        if (current.totalXp < cost) return current

        val nextXp = current.totalXp - cost
        val nextLevels = current.unitLevels.toMutableMap()
        nextLevels[catId] = oldLv + 1

        prefs.edit().putInt(KEY_TOTAL_XP, nextXp).apply()
        saveIntMap(KEY_UNIT_LEVELS, nextLevels)

        return loadSnapshot(allCatGroups)
    }

    /**
     * Lắp hoặc gỡ nhân vật vào 1 trong 3 Ô Nhân Vật (slotIndex = 0..2).
     */
    fun setHeroSlot(
        slotIndex: Int,
        catId: Int,
        formIndex: Int,
        allCatGroups: List<CatGroup> = emptyList()
    ): PlayerFormationSnapshot {
        if (slotIndex !in 0 until FormationRules.HERO_SLOT_COUNT) return loadSnapshot(allCatGroups)
        val current = loadSnapshot(allCatGroups)
        if (catId < 0 && slotIndex == 0) return current
        if (catId >= 0 && catId !in current.unlockedCatIds) return current

        val safeForm = if (catId >= 0) clampFormIndex(catId, formIndex, allCatGroups) else 0
        val heroes = current.heroSlots.toMutableList()

        if (catId >= 0) {
            val duplicateIdx = heroes.indexOfFirst { it.slotIndex != slotIndex && it.catId == catId }
            if (duplicateIdx >= 0) {
                val previousInTarget = heroes[slotIndex]
                if (duplicateIdx == 0 && previousInTarget.catId < 0) {
                    return current
                }
                heroes[duplicateIdx] = previousInTarget.copy(slotIndex = duplicateIdx)
            }
        }

        heroes[slotIndex] = FormationHeroSlot(
            slotIndex = slotIndex,
            catId = catId,
            formIndex = safeForm,
            level = if (catId >= 0) current.getUnitLevel(catId) else 1
        )

        saveHeroSlots(heroes)
        return loadSnapshot(allCatGroups)
    }

    /**
     * Lắp mèo vào 1 trong 5 Slot Mèo (slotIndex = 0..4).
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

        val safeForm = clampFormIndex(catId, formIndex, allCatGroups)
        val cats = current.catSlots.toMutableList()

        val duplicateIdx = cats.indexOfFirst { it.slotIndex != slotIndex && it.catId == catId }
        if (duplicateIdx >= 0) {
            val previousInTarget = cats[slotIndex]
            cats[duplicateIdx] = previousInTarget.copy(slotIndex = duplicateIdx)
        }

        cats[slotIndex] = FormationCatSlot(
            slotIndex = slotIndex,
            catId = catId,
            formIndex = safeForm,
            level = current.getUnitLevel(catId)
        )

        saveCatSlots(cats)
        return loadSnapshot(allCatGroups)
    }

    private fun clampFormIndex(catId: Int, requestedForm: Int, allCatGroups: List<CatGroup>): Int {
        val group = allCatGroups.firstOrNull { it.id == catId } ?: return requestedForm.coerceAtLeast(0)
        if (group.forms.isEmpty()) return 0
        return requestedForm.coerceIn(0, group.forms.lastIndex)
    }

    private fun readHeroSlots(): List<FormationHeroSlot> {
        val raw = prefs.getString(KEY_HERO_SLOTS, null) ?: return emptyList()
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
                            level = obj.optInt("level", 1)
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
                    put("level", s.level)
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
                            level = obj.optInt("level", 1)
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
                    put("level", s.level)
                }
            )
        }
        prefs.edit().putString(KEY_CAT_SLOTS, arr.toString()).apply()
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

    private fun readIntMap(key: String): Map<Int, Int> {
        val raw = prefs.getString(key, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val id = k.toIntOrNull() ?: continue
                    put(id, obj.optInt(k, 1))
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun saveIntMap(key: String, map: Map<Int, Int>) {
        val obj = JSONObject()
        for ((k, v) in map) {
            obj.put(k.toString(), v)
        }
        prefs.edit().putString(key, obj.toString()).apply()
    }
}
