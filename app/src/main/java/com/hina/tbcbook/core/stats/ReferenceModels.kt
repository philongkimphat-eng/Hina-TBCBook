package com.hina.tbcbook.core.stats

data class OtotoEffect(
    val name: String,
    val format: String,      // "frame", "%", "%2", "hp", "number"
    val values: List<Int>    // 4 mốc: Lv1, Lv10, Lv20, Lv30
)

data class OtotoCastle(
    val index: Int,
    val nameEn: String,
    val nameTw: String,
    val effects: List<OtotoEffect>,
    val cannonLevels: Int,
    val baseLevels: Int,
    val decoLevels: Int
)

data class TreasureStageItem(
    val stageCode: String,   // vd: "0-0", "1-47", "4-47"
    val stageNameEn: String,
    val itemNameEn: String
)

data class TreasureSet(
    val nameEn: String,
    val nameTw: String,
    val nameJp: String,
    val description: String,
    val chapterTag: String,  // "EoC", "ItF", "CotC"
    val items: List<TreasureStageItem>
)

data class GachaPool(
    val nameEn: String,
    val nameTw: String,
    val type: String,        // "rare", "event", "normal", "category"
    val categoryKey: String = "",
    val rareRatePct: Double,
    val superRareRatePct: Double,
    val uberRatePct: Double,
    val legendRatePct: Double,
    val rareUnits: List<Int>,
    val superRareUnits: List<Int>,
    val uberUnits: List<Int>,
    val legendUnits: List<Int>
)

data class EnemySpeciesGroup(
    val name: String,
    val enemyIds: List<Int>
)

data class UnitSchemeData(
    val levelCurves: List<List<Int>>,
    val talentCosts: List<List<Int>>,
    val xpMultipliers: List<Double>,
    val xpCurves: Map<Int, List<Int>>,
    val limitedCatIds: Set<Int>,
    val catGuideOrder: List<Int>
)

data class MeowMedal(
    val index: Int,
    val titleEn: String,
    val descriptionEn: String,
    val titleTw: String,
    val descriptionTw: String,
    val titleJp: String,
    val imagePath: String
)

data class UserRankReward(
    val rank: Int,
    val message: String,
    val rewardId: Int?,      // null nếu là mốc mở giới hạn cấp độ
    val rewardCount: Int
)

data class GamatotoHelper(
    val nameEn: String,
    val nameTw: String,
    val nameJp: String,
    val nameKr: String,
    val tierLevel: Int,      // 0..4: Intern, Lackey, Underling, Assistant, Legend
    val tierLabelEn: String,
    val positionTw: String,
    val description: String,
    val efficiency: String
)

data class CollabHistoryEntry(
    val year: Int,
    val dateRange: String,
    val name: String,
    val edition: String
)

data class CollabInfo(
    val nameEn: String,
    val nameTw: String,
    val nameJp: String,
    val stageCodes: List<String>,
    val enemyIds: List<Int>,
    val poolNames: List<String>,
    val stampUnitIds: List<Int>,
    val buyUnitIds: List<Int>,
    val otherUnitIds: List<Int>,
    val twDates: List<String>,
    val jpDates: List<String>
)

data class CollabDatabase(
    val collabs: List<CollabInfo>,
    val twHistory: List<CollabHistoryEntry>,
    val jpHistory: List<CollabHistoryEntry>
)
