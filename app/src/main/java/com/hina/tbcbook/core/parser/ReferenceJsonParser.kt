package com.hina.tbcbook.core.parser

import com.hina.tbcbook.core.stats.CollabDatabase
import com.hina.tbcbook.core.stats.CollabHistoryEntry
import com.hina.tbcbook.core.stats.CollabInfo
import com.hina.tbcbook.core.stats.EnemySpeciesGroup
import com.hina.tbcbook.core.stats.GachaPool
import com.hina.tbcbook.core.stats.GamatotoHelper
import com.hina.tbcbook.core.stats.MeowMedal
import com.hina.tbcbook.core.stats.OtotoCastle
import com.hina.tbcbook.core.stats.OtotoEffect
import com.hina.tbcbook.core.stats.TreasureSet
import com.hina.tbcbook.core.stats.TreasureStageItem
import com.hina.tbcbook.core.stats.UnitSchemeData
import com.hina.tbcbook.core.stats.UserRankReward
import org.json.JSONArray
import org.json.JSONObject

object ReferenceJsonParser {

    private val OTOTO_NAME_EN = listOf(
        "Cat Cannon",
        "Cat Base",
        "Slow Beam",
        "Iron Wall",
        "Thunderbolt",
        "Waterblast",
        "Holy Blast",
        "Breakerblast",
        "Curseblast"
    )

    private val GAMATOTO_TIER_EN = listOf(
        "Intern",
        "Lackey",
        "Underling",
        "Assistant",
        "Legend"
    )

    private val HTML_TAG_REGEX = Regex("<[^>]+>")

    fun parseOtoto(jsonText: String): List<OtotoCastle> {
        val root = JSONObject(jsonText)
        val castles = root.optJSONArray("castles") ?: return emptyList()
        return buildList {
            for (i in 0 until castles.length()) {
                val obj = castles.optJSONObject(i) ?: continue
                val twName = obj.optString("name", "Castle #$i")
                val enName = OTOTO_NAME_EN.getOrElse(i) { twName }

                val cannonObj = obj.optJSONObject("cannon")
                val effectsArr = cannonObj?.optJSONArray("effects")
                val effects = buildList {
                    if (effectsArr != null) {
                        for (eIdx in 0 until effectsArr.length()) {
                            val eObj = effectsArr.optJSONObject(eIdx) ?: continue
                            add(
                                OtotoEffect(
                                    name = eObj.optString("name", ""),
                                    format = eObj.optString("format", "number"),
                                    values = eObj.optJSONArray("values").toIntList()
                                )
                            )
                        }
                    }
                }

                add(
                    OtotoCastle(
                        index = i,
                        nameEn = enName,
                        nameTw = twName,
                        effects = effects,
                        cannonLevels = cannonObj?.optJSONArray("materials")?.length() ?: 0,
                        baseLevels = obj.optJSONObject("base")?.optJSONArray("materials")?.length() ?: 0,
                        decoLevels = obj.optJSONObject("deco")?.optJSONArray("materials")?.length() ?: 0
                    )
                )
            }
        }
    }

    fun parseTreasures(jsonText: String): List<TreasureSet> {
        val arr = JSONArray(jsonText)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val content = obj.optJSONArray("content")
                val items = buildList {
                    if (content != null) {
                        for (j in 0 until content.length()) {
                            val row = content.optJSONArray(j) ?: continue
                            val code = row.optString(0, "")
                            val stageEn = row.optString(5, row.optString(1, ""))
                            val itemEn = row.optString(6, row.optString(2, ""))
                            add(TreasureStageItem(code, stageEn, itemEn))
                        }
                    }
                }
                val firstCode = items.firstOrNull()?.stageCode.orEmpty()
                val chapterTag = when {
                    firstCode.startsWith("0-") -> "EoC"
                    firstCode.startsWith("1-") -> "ItF"
                    firstCode.startsWith("4-") -> "CotC"
                    else -> "Other"
                }
                add(
                    TreasureSet(
                        nameEn = obj.optString("en_name", obj.optString("tw_name", "Treasure #$i")),
                        nameTw = obj.optString("tw_name", ""),
                        nameJp = obj.optString("jp_name", "").trim(),
                        description = obj.optString("desc", ""),
                        chapterTag = chapterTag,
                        items = items
                    )
                )
            }
        }
    }

    fun parseGachaCategories(gachaSchemeJson: String): Map<String, List<Int>> {
        val root = JSONObject(gachaSchemeJson)
        val cats = root.optJSONObject("categories") ?: return emptyMap()
        val result = LinkedHashMap<String, List<Int>>()
        val keys = cats.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            result[k] = cats.optJSONArray(k).toIntList()
        }
        return result
    }

    fun parseGachaPools(poolsJson: String, gachaCategories: Map<String, List<Int>> = emptyMap()): List<GachaPool> {
        val arr = JSONArray(poolsJson)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val type = obj.optString("type", "")
                val categoryKey = obj.optString("category", "")
                val itemsGroups = obj.optJSONArray("group_items")
                val rates = obj.optJSONArray("group_rates")

                fun extractUnitIds(groupIndex: Int): List<Int> {
                    val grp = itemsGroups?.optJSONArray(groupIndex) ?: return emptyList()
                    val ids = LinkedHashSet<Int>()
                    for (k in 0 until grp.length()) {
                        val pair = grp.optJSONArray(k) ?: continue
                        if (pair.optString(0) == "unit") {
                            ids.add(pair.optInt(1, -1))
                        }
                    }
                    return ids.filter { it >= 0 }
                }

                val isRareBanner = type == "rare" && rates != null && rates.length() >= 5
                val rarePct = if (isRareBanner) rates!!.optInt(1, 0) / 100.0 else 0.0
                val superPct = if (isRareBanner) rates!!.optInt(2, 0) / 100.0 else 0.0
                val uberPct = if (isRareBanner) rates!!.optInt(3, 0) / 100.0 else 0.0
                val legendPct = if (isRareBanner) rates!!.optInt(4, 0) / 100.0 else 0.0

                val catUnits = if (type == "category" && categoryKey.isNotEmpty()) {
                    gachaCategories[categoryKey].orEmpty()
                } else emptyList()

                add(
                    GachaPool(
                        nameEn = obj.optString("en_name", obj.optString("tw_name", "Pool #$i")),
                        nameTw = obj.optString("tw_name", ""),
                        type = type,
                        categoryKey = categoryKey,
                        rareRatePct = rarePct,
                        superRareRatePct = superPct,
                        uberRatePct = uberPct,
                        legendRatePct = legendPct,
                        rareUnits = if (type == "category") catUnits else extractUnitIds(1),
                        superRareUnits = extractUnitIds(2),
                        uberUnits = extractUnitIds(3),
                        legendUnits = extractUnitIds(4)
                    )
                )
            }
        }
    }

    fun parseEnemySpecies(tsvText: String): List<EnemySpeciesGroup> {
        return buildList {
            for (raw in tsvText.lineSequence().drop(1)) {
                val clean = raw.trimEnd('\r', '\n')
                if (clean.isEmpty()) continue
                val cols = clean.split('\t')
                if (cols.size < 2) continue
                val name = cols[0].trim()
                val ids = cols[1].split(',').mapNotNull { it.trim().toIntOrNull() }
                if (name.isNotEmpty() && ids.isNotEmpty()) {
                    add(EnemySpeciesGroup(name = name, enemyIds = ids))
                }
            }
        }
    }

    fun parseUnitScheme(jsonText: String): UnitSchemeData {
        val root = JSONObject(jsonText)

        val curvesArr = root.optJSONArray("levelcurves")
        val levelCurves = buildList {
            if (curvesArr != null) {
                for (i in 0 until curvesArr.length()) {
                    add(curvesArr.optJSONArray(i).toIntList())
                }
            }
        }

        val costsArr = root.optJSONObject("talents")?.optJSONArray("costs")
        val talentCosts = buildList {
            if (costsArr != null) {
                for (i in 0 until costsArr.length()) {
                    add(costsArr.optJSONArray(i).toIntList())
                }
            }
        }

        val multArr = root.optJSONArray("xp_multipliers")
        val xpMults = buildList {
            if (multArr != null) {
                for (i in 0 until multArr.length()) {
                    add(multArr.optDouble(i, 1.0))
                }
            }
        }

        val xpObj = root.optJSONObject("xp_curves")
        val xpCurves = LinkedHashMap<Int, List<Int>>()
        if (xpObj != null) {
            val keys = xpObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                k.toIntOrNull()?.let { xpCurves[it] = xpObj.optJSONArray(k).toIntList() }
            }
        }

        return UnitSchemeData(
            levelCurves = levelCurves,
            talentCosts = talentCosts,
            xpMultipliers = xpMults,
            xpCurves = xpCurves,
            limitedCatIds = root.optJSONArray("limited_cats").toIntList().toSet(),
            catGuideOrder = root.optJSONArray("cat_guide_ids").toIntList()
        )
    }

    fun parseMedals(medalTsv: String, tmedalTsv: String): List<MeowMedal> {
        // Bảng dịch ghép theo tên TW vì medal.tsv và tmedal.tsv không cùng thứ tự dòng
        data class MedalTrans(val jpTitle: String, val enTitle: String, val enDesc: String)
        val byTwTitle = HashMap<String, MedalTrans>()

        for (raw in tmedalTsv.lineSequence().drop(1)) {
            val clean = raw.trimEnd('\r', '\n')
            if (clean.isEmpty()) continue
            val cols = clean.split('\t')
            if (cols.size < 3) continue
            val jpParts = cols[0].split('|', limit = 2)
            val twParts = cols[1].split('|', limit = 2)
            val enParts = cols[2].split('|', limit = 2)
            val twKey = twParts[0].trim()
            if (twKey.isNotEmpty() && !byTwTitle.containsKey(twKey)) {
                byTwTitle[twKey] = MedalTrans(
                    jpTitle = jpParts[0].trim(),
                    enTitle = enParts.getOrElse(0) { "" }.trim(),
                    enDesc = enParts.getOrElse(1) { "" }.trim()
                )
            }
        }

        return buildList {
            var idx = 0
            for (raw in medalTsv.lineSequence().drop(1)) {
                val clean = raw.trimEnd('\r', '\n')
                if (clean.isEmpty()) continue
                val cols = clean.split('\t')
                if (cols.size < 2) continue
                val twTitle = cols[0].trim()
                val twDesc = cols[1].trim()
                val imagePath = cols.getOrElse(2) { "" }.trim()
                val trans = byTwTitle[twTitle]
                add(
                    MeowMedal(
                        index = idx++,
                        titleEn = trans?.enTitle?.ifEmpty { twTitle } ?: twTitle,
                        descriptionEn = trans?.enDesc?.ifEmpty { twDesc } ?: twDesc,
                        titleTw = twTitle,
                        descriptionTw = twDesc,
                        titleJp = trans?.jpTitle.orEmpty(),
                        imagePath = imagePath
                    )
                )
            }
        }
    }

    fun parseUserRanks(rankTsv: String): List<UserRankReward> {
        return buildList {
            for (raw in rankTsv.lineSequence().drop(1)) {
                val clean = raw.trimEnd('\r', '\n')
                if (clean.isEmpty()) continue
                val cols = clean.split('\t')
                if (cols.size < 2) continue
                val rank = cols[0].trim().toIntOrNull() ?: continue
                val msgClean = cols[1]
                    .replace("<br>", "\n", ignoreCase = true)
                    .replace(HTML_TAG_REGEX, "")
                    .trim()
                val rewardId = cols.getOrNull(2)?.trim()?.toIntOrNull()
                val rewardCount = cols.getOrNull(3)?.trim()?.toIntOrNull() ?: 0
                add(
                    UserRankReward(
                        rank = rank,
                        message = msgClean,
                        rewardId = rewardId,
                        rewardCount = rewardCount
                    )
                )
            }
        }
    }

    fun parseGamatotoHelpers(gamatotoTsv: String): List<GamatotoHelper> {
        return buildList {
            for (raw in gamatotoTsv.lineSequence().drop(1)) {
                val clean = raw.trimEnd('\r', '\n')
                if (clean.isEmpty()) continue
                val cols = clean.split('\t')
                if (cols.size < 5) continue
                val names = cols[0].split('/')
                val nameTw = names.getOrElse(0) { "" }.trim()
                val nameJp = names.getOrElse(1) { "" }.trim()
                val nameEn = names.getOrElse(2) { nameTw }.trim().ifEmpty { nameTw }
                val nameKr = names.getOrElse(3) { "" }.trim()
                val tier = cols[1].trim().toIntOrNull() ?: 0
                add(
                    GamatotoHelper(
                        nameEn = nameEn,
                        nameTw = nameTw,
                        nameJp = nameJp,
                        nameKr = nameKr,
                        tierLevel = tier,
                        tierLabelEn = GAMATOTO_TIER_EN.getOrElse(tier) { "Tier $tier" },
                        positionTw = cols[2].trim(),
                        description = cols[3].trim(),
                        efficiency = cols[4].trim()
                    )
                )
            }
        }
    }

    fun parseCollabs(collabJson: String): CollabDatabase {
        val root = JSONObject(collabJson)

        fun parseHistory(obj: JSONObject?): List<CollabHistoryEntry> {
            if (obj == null) return emptyList()
            val list = mutableListOf<CollabHistoryEntry>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val yearKey = keys.next()
                val year = yearKey.toIntOrNull() ?: continue
                val arr = obj.optJSONArray(yearKey) ?: continue
                for (i in 0 until arr.length()) {
                    val row = arr.optJSONArray(i) ?: continue
                    list.add(
                        CollabHistoryEntry(
                            year = year,
                            dateRange = row.optString(0, "").trim(),
                            name = row.optString(1, "").trim(),
                            edition = row.optString(2, "").trim()
                        )
                    )
                }
            }
            return list.sortedByDescending { it.year }
        }

        val collabsArr = root.optJSONArray("collabs")
        val collabs = buildList {
            if (collabsArr != null) {
                for (i in 0 until collabsArr.length()) {
                    val c = collabsArr.optJSONObject(i) ?: continue
                    val twName = c.optString("tw_name", "").trim()
                    val enName = c.optString("en_name", twName).trim().ifEmpty { twName }
                    add(
                        CollabInfo(
                            nameEn = enName,
                            nameTw = twName,
                            nameJp = c.optString("jp_name", "").trim(),
                            stageCodes = c.optJSONArray("stages").toStringList(),
                            enemyIds = c.optJSONArray("enemies").toIntList(),
                            poolNames = c.optJSONArray("pools").toStringList(),
                            stampUnitIds = c.optJSONArray("stamp").toIntList(),
                            buyUnitIds = c.optJSONArray("buy").toIntList(),
                            otherUnitIds = c.optJSONArray("other").toIntList(),
                            twDates = c.optJSONArray("tw_history").toStringList(),
                            jpDates = c.optJSONArray("jp_history").toStringList()
                        )
                    )
                }
            }
        }

        return CollabDatabase(
            collabs = collabs,
            twHistory = parseHistory(root.optJSONObject("tw_history")),
            jpHistory = parseHistory(root.optJSONObject("jp_history"))
        )
    }

    private fun JSONArray?.toIntList(): List<Int> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                add(optInt(i, 0))
            }
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val s = optString(i, "").trim()
                if (s.isNotEmpty()) add(s)
            }
        }
    }
}
