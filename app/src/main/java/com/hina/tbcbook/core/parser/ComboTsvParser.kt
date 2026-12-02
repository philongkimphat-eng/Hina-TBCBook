package com.hina.tbcbook.core.parser

import com.hina.tbcbook.core.stats.CatCombo
import com.hina.tbcbook.core.stats.CatComboScheme
import com.hina.tbcbook.core.stats.ComboUnitRequirement

/**
 * Bộ đọc combos.tsv và tcombo.tsv đặt trong app/src/main/assets/data/:
 * - combos.tsv: name | type | level | units | requirement | category
 * - tcombo.tsv: jp | tw | en | kr (25 dòng đầu là tên loại combo, từ dòng 26 trở đi là tên từng combo)
 */
object ComboTsvParser {

    fun parseCombos(combosTsv: String, tcomboTsv: String): List<CatCombo> {
        val twToEn = HashMap<String, String>()
        val jpToEn = HashMap<String, String>()

        for (cols in readTsvRows(tcomboTsv)) {
            if (cols.size < 3) continue
            val jp = cols[0].trim()
            val tw = cols[1].trim()
            val en = cols[2].trim()
            if (en.isNotEmpty()) {
                if (tw.isNotEmpty() && !twToEn.containsKey(tw)) twToEn[tw] = en
                if (jp.isNotEmpty() && !jpToEn.containsKey(jp)) jpToEn[jp] = en
            }
        }

        val combos = mutableListOf<CatCombo>()
        var idx = 0
        for (cols in readTsvRows(combosTsv)) {
            if (cols.size < 6) continue
            val rawName = cols[0].trim()
            val typeId = cols[1].trim().toIntOrNull() ?: continue
            val levelIdx = cols[2].trim().toIntOrNull() ?: 0
            val unitsRaw = cols[3].trim()
            val requirementId = cols[4].trim().toIntOrNull() ?: 1
            val categoryId = cols[5].trim().toIntOrNull() ?: -1

            val resolvedEn = twToEn[rawName]
                ?: jpToEn[rawName]
                ?: rawName

            val unitPairs = parseUnitPairs(unitsRaw)
            val bonusVal = CatComboScheme.valueFor(typeId, levelIdx)

            combos.add(
                CatCombo(
                    id = idx,
                    name = resolvedEn,
                    nameTw = rawName,
                    typeId = typeId,
                    levelIndex = levelIdx,
                    value = bonusVal,
                    units = unitPairs,
                    requirementId = requirementId,
                    categoryId = categoryId
                )
            )
            idx++
        }
        return combos
    }

    private fun parseUnitPairs(raw: String): List<ComboUnitRequirement> {
        if (raw.isBlank()) return emptyList()
        val nums = raw.split(',').mapNotNull { it.trim().toIntOrNull() }
        val result = mutableListOf<ComboUnitRequirement>()
        var i = 0
        while (i + 1 < nums.size) {
            result.add(ComboUnitRequirement(catId = nums[i], formIndex = nums[i + 1]))
            i += 2
        }
        return result
    }

    private fun readTsvRows(tsvContent: String): List<List<String>> {
        val lines = tsvContent.lineSequence().drop(1)
        val result = mutableListOf<List<String>>()
        for (raw in lines) {
            val clean = raw.trimEnd('\r', '\n')
            if (clean.isEmpty()) continue
            result.add(clean.split('\t'))
        }
        return result
    }
}
