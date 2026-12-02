package com.hina.tbcbook.core.stats

import kotlinx.serialization.Serializable

@Serializable
data class StageCategoryInfo(
    val group: Int,
    val nameEn: String,
    val nameTw: String,
    val nameJp: String
)

@Serializable
data class StageEnemySpawn(
    val enemyId: Int,
    val count: Int,                 // 0 = vô hạn (∞)
    val startFrame: Int,
    val minRespawnFrames: Int,
    val maxRespawnFrames: Int,
    val baseHpTriggerPct: Int,      // % máu thành địch để kích hoạt
    val isBoss: Boolean,
    val magnificationPct: Int,      // Hệ số phóng đại gốc (100, 200, 400...)
    val killCountTrigger: Int = 0   // Số quái cần hạ (nếu có cột thứ 9)
)

@Serializable
data class StageDrop(
    val chancePct: Int,
    val rewardId: Int,
    val rewardName: String,
    val amount: Int
)

@Serializable
data class StageInfo(
    val id: Int,
    val mapId: Int,
    val stageIndex: Int,
    val name: String,
    val nameJp: String,
    val xp: Int,
    val baseHp: Int,
    val energy: Int,
    val stageLength: Int,
    val maxEnemies: Int,
    val minSpawnFrames: Int,
    val bgId: Int,
    val difficulty: Int,
    val enemySpawns: List<StageEnemySpawn>,
    val drops: List<StageDrop>
)

@Serializable
data class StageMap(
    val id: Int,
    val group: Int,
    val name: String,
    val nameJp: String,
    val starMultipliers: List<Int>, // vd: [100, 150, 200, 300] cho 1★..4★
    val stages: List<StageInfo>
)

object StageScheme {
    val CATEGORIES: List<StageCategoryInfo> = listOf(
        StageCategoryInfo(0, "Stories of Legend", "傳奇關卡", "レジェンドストーリー"),
        StageCategoryInfo(1, "Special Stages", "特別關卡", "イベントステージ"),
        StageCategoryInfo(2, "Collaboration Stages", "期間限定合作關卡", "コラボステージ"),
        StageCategoryInfo(3, "Main Chapters", "主篇章", "ストーリー"),
        StageCategoryInfo(4, "Continuation Stages", "EX關卡", "EXステージ"),
        StageCategoryInfo(5, "Catclaw Dojo", "貓咪道場關卡", "ネコ道場"),
        StageCategoryInfo(6, "Towers", "貓咪塔", "にゃんこ塔"),
        StageCategoryInfo(7, "Ranking Dojo", "排行關卡", "ネコ道場ランキングイベント"),
        StageCategoryInfo(8, "Challenge Battle", "挑戰賽", "チャレンジバトル"),
        StageCategoryInfo(9, "Uncanny Legends", "真傳奇關卡", "真レジェンドステージ"),
        StageCategoryInfo(10, "Catamin Stages", "喵力達專用關卡", "ネコビタンステージ"),
        StageCategoryInfo(11, "Gauntlets", "強襲關卡", "強襲ステージ"),
        StageCategoryInfo(12, "Enigma Stages", "發掘關卡", "発掘ステージ"),
        StageCategoryInfo(13, "Collaboration Gauntlets", "合作強襲", "コラボ強襲ステージ"),
        StageCategoryInfo(14, "Behemoth Culling", "超獸討伐關卡", "超獣研究ステージ"),
        StageCategoryInfo(15, "Underground Labyrinth", "地底迷宮", "地底迷宮"),
        StageCategoryInfo(16, "Zero Legends", "傳奇故事0", "レジェンドストーリー0"),
        StageCategoryInfo(17, "Otherworld Colosseum", "異次元競技場", "異次元コロシアム"),
        StageCategoryInfo(18, "Catclaw Championships", "貓咪道檢定", "にゃんこ道検定"),
        StageCategoryInfo(19, "Point Stages", "積分關卡", "Pt ステージ")
    )

    private val BY_GROUP = CATEGORIES.associateBy { it.group }

    fun categoryNameEn(group: Int): String =
        BY_GROUP[group]?.nameEn ?: "Group #$group"
}
