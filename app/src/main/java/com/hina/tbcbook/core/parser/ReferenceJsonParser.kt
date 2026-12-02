package com.hina.tbcbook.core.parser

import com.hina.tbcbook.core.stats.EnemySpeciesGroup
import com.hina.tbcbook.core.stats.GachaPool
import com.hina.tbcbook.core.stats.OtotoCastle
import com.hina.tbcbook.core.stats.OtotoEffect
import com.hina.tbcbook.core.stats.TreasureSet
import com.hina.tbcbook.core.stats.TreasureStageItem
import com.hina.tbcbook.core.stats.UnitSchemeData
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

    private fun JSONArray?.toIntList(): List<Int> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                add(optInt(i, 0))
            }
        }
    }
}
