package com.hina.tbcbook.core.parser

import com.hina.tbcbook.core.stats.StageDrop
import com.hina.tbcbook.core.stats.StageEnemySpawn
import com.hina.tbcbook.core.stats.StageInfo
import com.hina.tbcbook.core.stats.StageMap

/**
 * Bộ đọc bộ 5 tệp Stage/Map từ battlecatsinfo đặt trong app/src/main/assets/data/:
 * - map.tsv, stage.tsv, tstage.tsv, reward.tsv, titem.tsv
 * Hỗ trợ đầy đủ giải mã Base-36 cho ID, XP, Energy, Enemy ID và Magnification.
 */
object StageTsvParser {

    fun parseStageDatabase(
        mapTsv: String,
        stageTsv: String,
        tstageTsv: String,
        rewardTsv: String,
        titemTsv: String
    ): List<StageMap> {
        // 1. Bảng dịch tên Map & Stage (jp/tw -> en)
        val jpToEn = HashMap<String, String>()
        val twToEn = HashMap<String, String>()
        for (cols in readTsvRows(tstageTsv)) {
            if (cols.size < 3) continue
            val jp = cols[0].trim()
            val tw = cols[1].trim()
            val en = cols[2].trim()
            if (en.isNotEmpty()) {
                if (jp.isNotEmpty() && !jpToEn.containsKey(jp)) jpToEn[jp] = en
                if (tw.isNotEmpty() && !twToEn.containsKey(tw)) twToEn[tw] = en
            }
        }

        // 2. Bảng dịch tên vật phẩm thưởng (rewardId -> enName / twName)
        val itemTwToEn = HashMap<String, String>()
        for (cols in readTsvRows(titemTsv)) {
            if (cols.size < 3) continue
            val tw = cols[1].trim()
            val en = cols[2].trim()
            if (tw.isNotEmpty() && en.isNotEmpty() && !itemTwToEn.containsKey(tw)) {
                itemTwToEn[tw] = en
            }
        }

        val rewardNames = HashMap<Int, String>()
        for (cols in readTsvRows(rewardTsv)) {
            if (cols.size < 2) continue
            val rid = cols[0].trim().toIntOrNull() ?: continue
            val tw = cols[1].trim()
            rewardNames[rid] = itemTwToEn[tw] ?: tw.ifEmpty { "Item #$rid" }
        }

        // 3. Đọc toàn bộ Stage và gom theo mapId = stageId / 1000
        val stagesByMapId = LinkedHashMap<Int, MutableList<StageInfo>>()
        for (cols in readTsvRows(stageTsv)) {
            if (cols.size < 17) continue
            val stageId = parseBase36(cols[0]) ?: continue
            val mapId = stageId / 1000
            val stageIdx = stageId % 1000

            val tw = cols.strAt(1)
            val jp = cols.strAt(2)
            val enName = twToEn[tw] ?: jpToEn[jp] ?: tw.ifEmpty { jp.ifEmpty { "Stage #$stageId" } }

            val stage = StageInfo(
                id = stageId,
                mapId = mapId,
                stageIndex = stageIdx,
                name = enName,
                nameJp = jp,
                xp = parseBase36(cols.strAt(3)) ?: 0,
                baseHp = cols.intAt(4, 0),
                energy = parseBase36(cols.strAt(5)) ?: 0,
                stageLength = cols.intAt(6, 4000),
                maxEnemies = cols.intAt(13, 10),
                minSpawnFrames = cols.intAt(14, 1),
                bgId = cols.intAt(15, 0),
                difficulty = cols.intAt(18, 0),
                enemySpawns = parseEnemyLines(cols.strAt(16)),
                drops = parseDrops(cols.strAt(8), rewardNames)
            )
            stagesByMapId.getOrPut(mapId) { mutableListOf() }.add(stage)
        }

        // 4. Đọc toàn bộ Map và gắn danh sách Stage tương ứng
        val maps = mutableListOf<StageMap>()
        for (cols in readTsvRows(mapTsv)) {
            if (cols.size < 4) continue
            val mapId = parseBase36(cols[0]) ?: continue
            val group = mapId / 1000
            val tw = cols.strAt(1)
            val jp = cols.strAt(2)
            val enName = twToEn[tw] ?: jpToEn[jp] ?: tw.ifEmpty { jp.ifEmpty { "Map #$mapId" } }

            val stars = cols.strAt(3)
                .split(',')
                .mapNotNull { it.trim().toIntOrNull() }
                .ifEmpty { listOf(100) }

            val stageList = stagesByMapId[mapId]
                ?.sortedBy { it.stageIndex }
                .orEmpty()

            if (stageList.isEmpty()) continue

            maps.add(
                StageMap(
                    id = mapId,
                    group = group,
                    name = enName,
                    nameJp = jp,
                    starMultipliers = stars,
                    stages = stageList
                )
            )
        }

        return maps
    }

    fun parseEnemyLines(raw: String): List<StageEnemySpawn> {
        if (raw.isBlank()) return emptyList()
        return buildList {
            for (line in raw.split('|')) {
                val trimmed = line.trim()
                if (trimmed.isEmpty()) continue
                val parts = trimmed.split(',')
                if (parts.size < 8) continue

                val enemyId = parseBase36(parts[0]) ?: continue
                val count = parts[1].trim().toIntOrNull() ?: 0 // 0 = vô hạn
                val startFrame = parts[2].trim().toIntOrNull() ?: 0
                val minRespawn = parts[3].trim().toIntOrNull() ?: 0
                val maxRespawn = parts[4].trim().toIntOrNull() ?: minRespawn
                val baseHpPct = parts[5].trim().toIntOrNull() ?: 100
                val isBoss = parts[6].trim() == "1"
                val mag = parseBase36(parts[7]) ?: 100
                val killCount = parts.getOrNull(8)?.trim()?.toIntOrNull() ?: 0

                add(
                    StageEnemySpawn(
                        enemyId = enemyId,
                        count = count,
                        startFrame = startFrame,
                        minRespawnFrames = minRespawn,
                        maxRespawnFrames = maxRespawn,
                        baseHpTriggerPct = baseHpPct,
                        isBoss = isBoss,
                        magnificationPct = mag,
                        killCountTrigger = killCount
                    )
                )
            }
        }
    }

    private fun parseDrops(raw: String, rewardNames: Map<Int, String>): List<StageDrop> {
        if (raw.isBlank()) return emptyList()
        return buildList {
            for (token in raw.split('|')) {
                val parts = token.trim().split(',')
                if (parts.size < 3) continue
                val chance = parts[0].trim().toIntOrNull() ?: continue
                val rewardId = parts[1].trim().toIntOrNull() ?: continue
                val amount = parts[2].trim().toIntOrNull() ?: 1
                add(
                    StageDrop(
                        chancePct = chance,
                        rewardId = rewardId,
                        rewardName = rewardNames[rewardId] ?: "Item #$rewardId",
                        amount = amount
                    )
                )
            }
        }
    }

    fun parseBase36(raw: String): Int? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        return clean.toIntOrNull(36)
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

    private fun List<String>.strAt(index: Int): String = getOrElse(index) { "" }.trim()
    private fun List<String>.intAt(index: Int, default: Int = 0): Int =
        getOrElse(index) { "" }.trim().toIntOrNull() ?: default
}
