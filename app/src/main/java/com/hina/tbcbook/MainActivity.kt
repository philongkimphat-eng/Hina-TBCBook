package com.hina.tbcbook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.UnitAnimBundle
import com.hina.tbcbook.core.anim.UnitAnimationPreviewCard
import com.hina.tbcbook.core.assets.IconPackLoader
import com.hina.tbcbook.core.parser.ComboTsvParser
import com.hina.tbcbook.core.parser.StageTsvParser
import com.hina.tbcbook.core.parser.TbcTsvParser
import com.hina.tbcbook.core.stats.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HinaTbcBookApp()
                }
            }
        }
    }
}

private data class LoadedDatabase(
    val catGroups: List<CatGroup>,
    val enemies: List<EnemyUnit>,
    val combos: List<CatCombo>,
    val stageMaps: List<StageMap>,
    val iconLoader: IconPackLoader? = null,
    val animLoader: AnimPackLoader? = null,
    val error: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HinaTbcBookApp() {
    val context = LocalContext.current
    var loaded by remember { mutableStateOf<LoadedDatabase?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedComboIds by remember { mutableStateOf<Set<Int>>(emptySet()) }

    LaunchedEffect(Unit) {
        loaded = withContext(Dispatchers.IO) {
            try {
                fun readAsset(path: String): String =
                    context.assets.open(path).bufferedReader().use { it.readText() }

                val cats = TbcTsvParser.parseCatDatabase(
                    catTsv = readAsset("data/cat.tsv"),
                    catStatTsv = readAsset("data/catstat.tsv"),
                    tcatTsv = readAsset("data/tcat.tsv")
                )
                val enemies = TbcTsvParser.parseEnemyDatabase(
                    enemyTsv = readAsset("data/enemy.tsv"),
                    tenemyTsv = readAsset("data/tenemy.tsv")
                )
                val combos = ComboTsvParser.parseCombos(
                    combosTsv = readAsset("data/combos.tsv"),
                    tcomboTsv = readAsset("data/tcombo.tsv")
                )
                val stageMaps = StageTsvParser.parseStageDatabase(
                    mapTsv = readAsset("data/map.tsv"),
                    stageTsv = readAsset("data/stage.tsv"),
                    tstageTsv = readAsset("data/tstage.tsv"),
                    rewardTsv = readAsset("data/reward.tsv"),
                    titemTsv = readAsset("data/titem.tsv")
                )
                val iconLoader = IconPackLoader(context)
                val animLoader = AnimPackLoader(context)
                LoadedDatabase(
                    catGroups = cats,
                    enemies = enemies,
                    combos = combos,
                    stageMaps = stageMaps,
                    iconLoader = iconLoader,
                    animLoader = animLoader
                )
            } catch (e: Exception) {
                LoadedDatabase(
                    catGroups = emptyList(),
                    enemies = emptyList(),
                    combos = emptyList(),
                    stageMaps = emptyList(),
                    error = "Lỗi đọc dữ liệu assets/data/: ${e.message}"
                )
            }
        }
    }

    val activeCombos = remember(loaded, selectedComboIds) {
        loaded?.combos?.filter { it.id in selectedComboIds }.orEmpty()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hina TBCBook", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        val db = loaded
        when {
            db == null -> {
                Box(
                    modifier = Modifier.padding(padding).fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Đang nạp dữ liệu Cat, Combo, Stage & Animation...")
                    }
                }
            }

            db.error != null -> {
                Box(
                    modifier = Modifier.padding(padding).fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(db.error, color = MaterialTheme.colorScheme.error)
                }
            }

            else -> {
                Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                    TabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Cats", maxLines = 1) }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = {
                                val label = if (selectedComboIds.isNotEmpty()) "Combos (${selectedComboIds.size})" else "Combos"
                                Text(label, maxLines = 1)
                            }
                        )
                        Tab(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            text = { Text("Enemies", maxLines = 1) }
                        )
                        Tab(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            text = { Text("Stages", maxLines = 1) }
                        )
                    }

                    when (selectedTab) {
                        0 -> CatViewerScreen(
                            catGroups = db.catGroups,
                            iconLoader = db.iconLoader,
                            animLoader = db.animLoader,
                            activeCombos = activeCombos,
                            onOpenCombosTab = { selectedTab = 1 },
                            onClearCombos = { selectedComboIds = emptySet() }
                        )
                        1 -> ComboSelectorScreen(
                            combos = db.combos,
                            catGroups = db.catGroups,
                            iconLoader = db.iconLoader,
                            selectedIds = selectedComboIds,
                            onToggleCombo = { id ->
                                selectedComboIds = if (id in selectedComboIds) {
                                    selectedComboIds - id
                                } else {
                                    selectedComboIds + id
                                }
                            },
                            onClearAll = { selectedComboIds = emptySet() }
                        )
                        2 -> EnemyViewerScreen(
                            enemies = db.enemies,
                            iconLoader = db.iconLoader,
                            animLoader = db.animLoader
                        )
                        else -> StageViewerScreen(
                            stageMaps = db.stageMaps,
                            enemies = db.enemies,
                            iconLoader = db.iconLoader
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatIconView(
    iconLoader: IconPackLoader?,
    catId: Int,
    formIndex: Int,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val bmp by produceState<ImageBitmap?>(initialValue = null, iconLoader, catId, formIndex) {
        value = if (iconLoader != null) {
            withContext(Dispatchers.IO) { iconLoader.getCatIcon(catId, formIndex) }
        } else null
    }
    if (bmp != null) {
        Image(
            bitmap = bmp!!,
            contentDescription = "Cat #$catId",
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size).clip(RoundedCornerShape(6.dp))
        )
    }
}

@Composable
private fun EnemyIconView(
    iconLoader: IconPackLoader?,
    enemyId: Int,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val bmp by produceState<ImageBitmap?>(initialValue = null, iconLoader, enemyId) {
        value = if (iconLoader != null) {
            withContext(Dispatchers.IO) { iconLoader.getEnemyIcon(enemyId) }
        } else null
    }
    if (bmp != null) {
        Image(
            bitmap = bmp!!,
            contentDescription = "Enemy #$enemyId",
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size).clip(RoundedCornerShape(6.dp))
        )
    }
}

@Composable
fun StageViewerScreen(
    stageMaps: List<StageMap>,
    enemies: List<EnemyUnit>,
    iconLoader: IconPackLoader?
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableIntStateOf(-1) }
    var selectedMapId by remember { mutableIntStateOf(stageMaps.firstOrNull()?.id ?: 0) }
    var selectedStageIdx by remember { mutableIntStateOf(0) }
    var selectedStarIdx by remember { mutableIntStateOf(0) }

    val enemyById = remember(enemies) { enemies.associateBy { it.id } }

    val filteredMaps = remember(stageMaps, searchQuery, selectedGroup) {
        val q = searchQuery.trim()
        stageMaps.filter { map ->
            val matchGroup = selectedGroup == -1 || map.group == selectedGroup
            val matchQuery = q.isEmpty() ||
                map.id.toString() == q ||
                map.name.contains(q, ignoreCase = true) ||
                map.nameJp.contains(q, ignoreCase = true) ||
                map.stages.any { st ->
                    st.id.toString() == q ||
                        st.name.contains(q, ignoreCase = true) ||
                        st.nameJp.contains(q, ignoreCase = true)
                }
            matchGroup && matchQuery
        }
    }

    val activeMap = filteredMaps.find { it.id == selectedMapId } ?: filteredMaps.firstOrNull()
    val safeStageIdx = if (activeMap != null) {
        selectedStageIdx.coerceIn(0, activeMap.stages.lastIndex)
    } else 0
    val activeStage = activeMap?.stages?.getOrNull(safeStageIdx)

    val safeStarIdx = if (activeMap != null) {
        selectedStarIdx.coerceIn(0, activeMap.starMultipliers.lastIndex)
    } else 0
    val starMultPct = activeMap?.starMultipliers?.getOrNull(safeStarIdx) ?: 100

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Tìm tên Map, Stage hoặc ID (vd: Earthshaker, Korea, Legend)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedGroup == -1,
                        onClick = { selectedGroup = -1 },
                        label = { Text("Tất cả (${stageMaps.size})") }
                    )
                }
                items(StageScheme.CATEGORIES) { cat ->
                    FilterChip(
                        selected = selectedGroup == cat.group,
                        onClick = { selectedGroup = cat.group },
                        label = { Text(cat.nameEn) }
                    )
                }
            }
        }

        if (activeMap == null || activeStage == null) {
            item { Text("Không tìm thấy Map/Stage nào phù hợp.") }
            return@LazyColumn
        }

        item {
            Text(
                "Kết quả: ${filteredMaps.size} Map (hiển thị tối đa 60 kết quả đầu)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredMaps.take(60), key = { it.id }) { map ->
                    FilterChip(
                        selected = map.id == activeMap.id,
                        onClick = {
                            selectedMapId = map.id
                            selectedStageIdx = 0
                            selectedStarIdx = 0
                        },
                        label = { Text("#${map.id} ${map.name}") }
                    )
                }
            }
        }

        item {
            Text(
                "Màn trong ${activeMap.name} (${activeMap.stages.size} màn):",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(activeMap.stages) { idx, st ->
                    FilterChip(
                        selected = idx == safeStageIdx,
                        onClick = { selectedStageIdx = idx },
                        label = { Text("${idx + 1}. ${st.name}") }
                    )
                }
            }
        }

        if (activeMap.starMultipliers.size > 1) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeMap.starMultipliers.forEachIndexed { idx, mult ->
                        FilterChip(
                            selected = idx == safeStarIdx,
                            onClick = { selectedStarIdx = idx },
                            label = { Text("${idx + 1}★ ($mult%)") }
                        )
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(activeStage.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "${StageScheme.categoryNameEn(activeMap.group)} • ${activeMap.name} • ID #${activeStage.id}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    StatRow("Máu thành địch (Base HP)", formatInt(activeStage.baseHp))
                    StatRow("Độ dài sân (Length)", "${formatInt(activeStage.stageLength)}")
                    StatRow("Năng lượng (Energy)", "${formatInt(activeStage.energy)}")
                    StatRow("XP nhận được", formatInt(activeStage.xp))
                    StatRow("Giới hạn quái trên sân", "${activeStage.maxEnemies}")
                    StatRow("Độ khó sao đang xem", "${safeStarIdx + 1}★ ($starMultPct%)")

                    if (activeStage.drops.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Phần thưởng rơi màn", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.tertiary)
                        activeStage.drops.forEach { drop ->
                            Text(
                                "• ${drop.chancePct}%: ${drop.rewardName} x${formatInt(drop.amount)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Lịch xuất hiện quái (${activeStage.enemySpawns.size} dòng)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    HorizontalDivider()

                    activeStage.enemySpawns.forEachIndexed { idx, spawn ->
                        val enemy = enemyById[spawn.enemyId]
                        val effMag = ((spawn.magnificationPct.toLong() * starMultPct.toLong()) / 100L).toInt().coerceAtLeast(1)
                        val computed = enemy?.let { StatCalculator.computeEnemy(it, effMag, effMag) }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                EnemyIconView(
                                    iconLoader = iconLoader,
                                    enemyId = spawn.enemyId,
                                    size = 40.dp
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    val bossTag = if (spawn.isBoss) "[BOSS] " else ""
                                    val countTag = if (spawn.count == 0) "∞" else "x${spawn.count}"
                                    val eName = enemy?.name ?: "Enemy #${spawn.enemyId}"
                                    Text(
                                        text = "${idx + 1}. $bossTag$eName ($countTag • $effMag%)",
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (spawn.isBoss) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                    )
                                    val respawnText = when {
                                        spawn.count == 1 -> "1 lần"
                                        spawn.minRespawnFrames == spawn.maxRespawnFrames ->
                                            "Mỗi ${StatCalculator.formatSec(spawn.minRespawnFrames)}"
                                        else ->
                                            "Mỗi ${StatCalculator.formatSec(spawn.minRespawnFrames)} ~ ${StatCalculator.formatSec(spawn.maxRespawnFrames)}"
                                    }
                                    val triggerText = buildString {
                                        append("Ra lúc ${StatCalculator.formatSec(spawn.startFrame)}")
                                        append(" • $respawnText")
                                        append(" • Thành <= ${spawn.baseHpTriggerPct}%")
                                        if (spawn.killCountTrigger > 0) append(" • Sau ${spawn.killCountTrigger} kill")
                                    }
                                    Text(
                                        text = triggerText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (computed != null) {
                                        Text(
                                            text = "HP: ${formatInt(computed.hp)} • DMG: ${formatInt(computed.totalDamage)} • DPS: ${formatInt(computed.dps)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CatViewerScreen(
    catGroups: List<CatGroup>,
    iconLoader: IconPackLoader?,
    animLoader: AnimPackLoader?,
    activeCombos: List<CatCombo>,
    onOpenCombosTab: () -> Unit,
    onClearCombos: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var rarityFilter by remember { mutableIntStateOf(-1) }
    var onlyWithTalents by remember { mutableStateOf(false) }
    var selectedCatId by remember { mutableIntStateOf(catGroups.firstOrNull()?.id ?: 0) }
    var selectedFormIdx by remember { mutableIntStateOf(0) }
    var level by remember { mutableIntStateOf(30) }
    var fullEocTreasure by remember { mutableStateOf(true) }
    var chapterTier by remember { mutableIntStateOf(1) }

    val talentLevelsByCat = remember { mutableStateMapOf<Int, Map<Int, Int>>() }
    val orbSlotsByCat = remember { mutableStateMapOf<Int, Map<Int, EquippedOrb>>() }

    val rarityOptions = listOf(
        -1 to "Tất cả",
        0 to "Normal",
        1 to "Special",
        2 to "Rare",
        3 to "Super",
        4 to "Uber",
        5 to "Legend"
    )
    val formLabels = listOf("Form 1", "Form 2", "Form 3 (TF)", "Form 4 (UF)")

    val filtered = remember(catGroups, searchQuery, rarityFilter, onlyWithTalents) {
        val q = searchQuery.trim()
        catGroups.filter { group ->
            val matchRarity = rarityFilter == -1 || group.rarity == rarityFilter
            val matchTalent = !onlyWithTalents || group.forms.any { it.talents.isNotEmpty() }
            val matchQuery = q.isEmpty() ||
                group.id.toString() == q ||
                group.forms.any {
                    it.name.contains(q, ignoreCase = true) ||
                        it.nameJp.contains(q, ignoreCase = true)
                }
            matchRarity && matchTalent && matchQuery
        }
    }

    val activeGroup = filtered.find { it.id == selectedCatId } ?: filtered.firstOrNull()
    val safeFormIdx = if (activeGroup != null) {
        selectedFormIdx.coerceIn(0, activeGroup.forms.lastIndex)
    } else 0
    val cat = activeGroup?.forms?.getOrNull(safeFormIdx)

    val catAnimBundle by produceState<UnitAnimBundle?>(
        initialValue = null,
        animLoader,
        cat?.id,
        cat?.formIndex
    ) {
        value = if (animLoader != null && cat != null) {
            withContext(Dispatchers.IO) { animLoader.loadCatAnim(cat.id, cat.formIndex) }
        } else null
    }

    val unitCombo = remember(activeCombos, cat?.id) {
        CatComboScheme.aggregateForUnit(activeCombos, cat?.id)
    }

    val currentTalents = if (cat != null) talentLevelsByCat[cat.id] ?: emptyMap() else emptyMap()
    val currentOrbSlotMap = if (cat != null) orbSlotsByCat[cat.id] ?: emptyMap() else emptyMap()

    val ctx = CatStatContext(
        level = level,
        treasureHpPct = if (fullEocTreasure) 150 else 0,
        treasureAtkPct = if (fullEocTreasure) 150 else 0,
        chapterCostTier = chapterTier,
        talentLevels = currentTalents
    )

    val coreEffectFlags = if (cat != null) {
        EffectCalculator.detectCoreEffectFlags(cat, ctx)
    } else Triple(false, false, false)

    val equippedOrbList = if (cat != null && cat.orbCount > 0) {
        (0 until cat.orbCount).mapNotNull { currentOrbSlotMap[it] }
    } else emptyList()

    val unitOrb = if (cat != null) {
        TalentOrbScheme.aggregate(
            orbs = equippedOrbList,
            formIndex = cat.formIndex,
            maxSlots = cat.orbCount,
            hasStrongAgainst = coreEffectFlags.first,
            hasMassiveDamage = coreEffectFlags.second,
            hasResistant = coreEffectFlags.third
        )
    } else OrbAggregate()

    val stats = if (cat != null) {
        StatCalculator.computeCat(cat, ctx, unitCombo, unitOrb)
    } else null

    val ccEffects = if (cat != null && stats != null) {
        StatCalculator.computeCatCcEffects(cat, ctx, stats, unitCombo, unitOrb)
    } else emptyList()

    val effectProfile = if (cat != null && stats != null) {
        EffectCalculator.extractCatProfile(cat, ctx, stats, unitCombo, unitOrb)
    } else null

    var effectToggle by remember(cat?.id, cat?.formIndex) {
        mutableStateOf(
            EffectToggleState(
                enabledEffects = emptySet(),
                useFruitTreasure = effectProfile?.defaultUseFruitTreasure ?: true
            )
        )
    }

    val effectiveStats = if (cat != null && stats != null && effectProfile != null) {
        EffectCalculator.computeEffectiveStats(
            baseHp = stats.hp,
            hits = stats.hits,
            attackCycleFrames = stats.attackCycleFrames,
            profile = effectProfile,
            toggle = effectToggle,
            combo = unitCombo,
            orb = unitOrb
        )
    } else null

    val anyEffectActive = effectProfile != null &&
        effectToggle.enabledEffects.any { it in effectProfile.availableEffects }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Tìm tên hoặc ID Cat (vd: Lunacia, Balrog, Bahamut, Courier)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = onlyWithTalents,
                        onClick = { onlyWithTalents = !onlyWithTalents },
                        label = { Text("Có Talent / Orb") }
                    )
                }
                items(rarityOptions) { (code, label) ->
                    FilterChip(
                        selected = rarityFilter == code,
                        onClick = { rarityFilter = code },
                        label = { Text(label) }
                    )
                }
            }
        }

        item {
            ActiveComboBanner(
                allSelectedCombos = activeCombos,
                unitCombo = unitCombo,
                onOpenCombosTab = onOpenCombosTab,
                onClearCombos = onClearCombos
            )
        }

        if (activeGroup == null || cat == null || stats == null || effectProfile == null || effectiveStats == null) {
            item { Text("Không tìm thấy Cat nào phù hợp.") }
            return@LazyColumn
        }

        item {
            Text(
                "Kết quả: ${filtered.size} unit (hiển thị tối đa 60 kết quả đầu)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered.take(60), key = { it.id }) { group ->
                    val displayName = group.forms.first().name
                    FilterChip(
                        selected = group.id == activeGroup.id,
                        onClick = {
                            selectedCatId = group.id
                            selectedFormIdx = selectedFormIdx.coerceAtMost(group.forms.lastIndex)
                        },
                        leadingIcon = {
                            CatIconView(
                                iconLoader = iconLoader,
                                catId = group.id,
                                formIndex = 0,
                                size = 24.dp
                            )
                        },
                        label = { Text("#${group.id} $displayName") }
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(activeGroup.forms) { idx, _ ->
                    FilterChip(
                        selected = idx == safeFormIdx,
                        onClick = { selectedFormIdx = idx },
                        label = { Text(formLabels.getOrElse(idx) { "Form ${idx + 1}" }) }
                    )
                }
            }
        }

        item {
            val bundle = catAnimBundle
            if (bundle != null) {
                UnitAnimationPreviewCard(bundle = bundle)
            } else {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Chưa có dữ liệu Animation mẫu cho unit này. Hãy chọn #0 Cat hoặc #1 Tank Cat (Form 1–3) để test.",
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CatIconView(
                            iconLoader = iconLoader,
                            catId = cat.id,
                            formIndex = cat.formIndex,
                            size = 64.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            val targetMode = buildString {
                                append(if (cat.isAreaAttack) "Area" else "Single")
                                if (cat.isLongDistance) append(" • LD")
                                if (cat.isOmniStrike) append(" • Omni")
                                append(" • ${cat.hits.size}-Hit")
                                if (cat.orbCount > 0) append(" • ${cat.orbCount} ô Orb")
                            }
                            Text(
                                "ID #${cat.id} • ${cat.rarityLabel} • $targetMode • Curve #${cat.curveId}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Level: $level", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(1, 30, 50, 60).forEach { preset ->
                                OutlinedButton(
                                    onClick = { level = preset },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text("$preset", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    Slider(
                        value = level.toFloat(),
                        onValueChange = { level = it.toInt() },
                        valueRange = 1f..130f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Full EoC Treasures (300% = x2.5)")
                        Switch(checked = fullEocTreasure, onCheckedChange = { fullEocTreasure = it })
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Cost Ch1", 1 to "Cost Ch2/SoL", 2 to "Cost Ch3").forEach { (tier, label) ->
                            FilterChip(
                                selected = chapterTier == tier,
                                onClick = { chapterTier = tier },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        item {
            TalentOrbEditorCard(
                cat = cat,
                slotMap = currentOrbSlotMap,
                hasStrongAgainst = coreEffectFlags.first,
                hasMassiveDamage = coreEffectFlags.second,
                hasResistant = coreEffectFlags.third,
                orbAggregate = unitOrb,
                onUpdateSlotMap = { updated -> orbSlotsByCat[cat.id] = updated }
            )
        }

        item {
            EffectSimulatorCard(
                profile = effectProfile,
                toggle = effectToggle,
                combo = unitCombo,
                orb = unitOrb,
                onToggleChange = { effectToggle = it }
            )
        }

        if (ccEffects.isNotEmpty()) {
            item {
                CcEffectsCard(
                    ccEffects = ccEffects,
                    effectiveTraits = stats.effectiveTraits
                )
            }
        }

        item {
            TalentEditorCard(
                cat = cat,
                currentLevels = currentTalents,
                onUpdateLevels = { updated -> talentLevelsByCat[cat.id] = updated }
            )
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val modifiers = buildList {
                        if (anyEffectActive) add("Effect")
                        if (!unitCombo.isEmpty) add("Combo")
                        if (!unitOrb.isEmpty) add("Orb")
                    }
                    Text(
                        text = if (modifiers.isEmpty()) {
                            "Chỉ số gốc (chưa bật Effect)"
                        } else {
                            "Chỉ số thực chiến (${modifiers.joinToString(" + ")})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    HorizontalDivider()

                    StatRow("HP gốc", formatInt(stats.hp))
                    if (effectiveStats.effectiveHp != stats.hp.toLong()) {
                        HighlightStatRow(
                            "HP thực chiến (${formatMult(effectiveStats.hpMultiplier)})",
                            formatLong(effectiveStats.effectiveHp)
                        )
                    }

                    StatRow("Tổng Damage gốc", formatInt(stats.totalDamage))
                    StatRow("DPS gốc", formatInt(stats.dps))

                    if (anyEffectActive) {
                        Spacer(modifier = Modifier.height(4.dp))
                        HighlightStatRow(
                            "Damage tối đa (${formatMult(effectiveStats.maxDamageMultiplier)})",
                            formatLong(effectiveStats.totalMaxDamage)
                        )
                        HighlightStatRow(
                            "DPS tối đa",
                            formatLong(effectiveStats.maxDps)
                        )
                        if (effectiveStats.hasProbabilisticEffect || effectiveStats.totalAverageDamage != effectiveStats.totalMaxDamage) {
                            HighlightStatRow(
                                "Damage trung bình (${formatMult(effectiveStats.averageDamageMultiplier)})",
                                formatLong(effectiveStats.totalAverageDamage)
                            )
                            HighlightStatRow(
                                "DPS trung bình",
                                formatLong(effectiveStats.averageDps)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    HorizontalDivider()
                    StatRow("Standing Range", "${cat.range}")
                    StatRow("Speed", "${stats.speed}")
                    StatRow("Knockbacks", "${stats.knockbacks}")
                    StatRow("Deploy Cost", "${formatInt(stats.deployCost)}¢")
                    StatRow("Recharge", StatCalculator.formatSecFrames(stats.rechargeFrames))
                    StatRow("Attack Cycle", StatCalculator.formatSecFrames(stats.attackCycleFrames))
                    StatRow(
                        "Backswing / TBA",
                        StatCalculator.formatSecFrames(cat.backswingFrames) + " / " +
                            if (stats.effectiveTbaFrames == 0) "Không có TBA"
                            else StatCalculator.formatSecFrames(stats.effectiveTbaFrames)
                    )

                    if (unitCombo.grantsWaveImmune || unitCombo.grantsSurgeImmune) {
                        val grants = buildList {
                            if (unitCombo.grantsWaveImmune) add("Wave Immune")
                            if (unitCombo.grantsSurgeImmune) add("Surge Immune")
                        }
                        HighlightStatRow("Combo cấp miễn nhiễm", grants.joinToString(", "))
                    }

                    val passiveOrbs = summarizePassiveOrbs(unitOrb)
                    if (passiveOrbs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Hiệu ứng bổ trợ từ Ability Orb", color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.SemiBold)
                        passiveOrbs.forEach { line ->
                            Text("• $line", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Chi tiết Multi-Hit (${stats.hits.size} đòn)", fontWeight = FontWeight.SemiBold)
                    stats.hits.forEachIndexed { idx, baseHit ->
                        val effHit = effectiveStats.hits.getOrNull(idx)
                        val procTag = if (baseHit.canProc) "Proc" else "No Proc"
                        val ldTag = formatLdRange(baseHit.ldStart, baseHit.ldWidth)
                        val timingTag = "${StatCalculator.formatSec(baseHit.hitFrame)} (${baseHit.hitFrame}f)"
                        val dmgText = when {
                            anyEffectActive && effHit != null && effHit.averageDamage != effHit.maxDamage ->
                                "Max ${formatLong(effHit.maxDamage)} • Avg ${formatLong(effHit.averageDamage)}"
                            anyEffectActive && effHit != null ->
                                "${formatInt(baseHit.damage)} -> ${formatLong(effHit.maxDamage)}"
                            else ->
                                formatInt(baseHit.damage)
                        }
                        StatRow("Hit ${idx + 1} ($timingTag • $procTag$ldTag)", dmgText)
                    }

                    if (stats.effectiveTraits.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        StatRow("Targets", stats.effectiveTraits.joinToString(", "))
                    }
                    if (cat.abilities.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Abilities gốc", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        cat.abilities.forEach { ab ->
                            Text("• $ab", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (stats.activeTalentEffects.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Talent đang kích hoạt", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        stats.activeTalentEffects.forEach { effect ->
                            Text("• $effect", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TalentOrbEditorCard(
    cat: CatForm,
    slotMap: Map<Int, EquippedOrb>,
    hasStrongAgainst: Boolean,
    hasMassiveDamage: Boolean,
    hasResistant: Boolean,
    orbAggregate: OrbAggregate,
    onUpdateSlotMap: (Map<Int, EquippedOrb>) -> Unit
) {
    var editingSlotIdx by remember(cat.id, cat.formIndex) { mutableStateOf<Int?>(null) }

    if (cat.orbCount <= 0) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Unit này chưa có ô Talent Orb.",
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Talent Orbs (${orbAggregate.equipped.size}/${cat.orbCount} ô)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (slotMap.isNotEmpty() && cat.formIndex >= 2) {
                    TextButton(
                        onClick = { onUpdateSlotMap(emptyMap()) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Tháo hết")
                    }
                }
            }

            if (cat.formIndex < 2) {
                Text(
                    text = "Talent Orb chỉ mở khóa từ Form 3 (True Form) trở lên. Hãy chọn Form 3 để gắn Orb.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
                return@Column
            }

            for (slotIdx in 0 until cat.orbCount) {
                val equipped = slotMap[slotIdx]
                val isEligible = equipped == null || equipped.type.isEligibleFor(
                    hasStrongAgainst = hasStrongAgainst,
                    hasMassiveDamage = hasMassiveDamage,
                    hasResistant = hasResistant
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Ô Orb ${slotIdx + 1}: " + (equipped?.shortLabel() ?: "Trống"),
                                fontWeight = FontWeight.SemiBold,
                                color = if (equipped != null && isEligible) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                            if (equipped != null) {
                                Text(
                                    text = if (isEligible) {
                                        equipped.type.formatEffect(equipped.rank)
                                    } else {
                                        "⚠ Không có tác dụng (unit thiếu Effect tương ứng)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isEligible) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilledTonalButton(
                                onClick = { editingSlotIdx = slotIdx },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text(if (equipped == null) "Gắn" else "Đổi", style = MaterialTheme.typography.labelMedium)
                            }
                            if (equipped != null) {
                                OutlinedButton(
                                    onClick = { onUpdateSlotMap(slotMap - slotIdx) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text("Gỡ", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val targetSlot = editingSlotIdx
    if (targetSlot != null) {
        OrbPickerDialog(
            slotNumber = targetSlot + 1,
            current = slotMap[targetSlot],
            hasStrongAgainst = hasStrongAgainst,
            hasMassiveDamage = hasMassiveDamage,
            hasResistant = hasResistant,
            onDismiss = { editingSlotIdx = null },
            onConfirm = { chosen ->
                val next = slotMap.toMutableMap()
                if (chosen != null) next[targetSlot] = chosen else next.remove(targetSlot)
                onUpdateSlotMap(next)
                editingSlotIdx = null
            }
        )
    }
}

@Composable
private fun OrbPickerDialog(
    slotNumber: Int,
    current: EquippedOrb?,
    hasStrongAgainst: Boolean,
    hasMassiveDamage: Boolean,
    hasResistant: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (EquippedOrb?) -> Unit
) {
    var selectedCategory by remember { mutableStateOf(current?.type?.category ?: OrbCategory.ABILITY_ORB) }
    var selectedRank by remember { mutableStateOf(current?.rank ?: OrbRank.S) }

    val typesInCategory = remember(selectedCategory) {
        OrbType.entries.filter { it.category == selectedCategory }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chọn Talent Orb — Ô $slotNumber", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Hạng Orb:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OrbRank.entries.reversed().forEach { rank ->
                        FilterChip(
                            selected = selectedRank == rank,
                            onClick = { selectedRank = rank },
                            label = { Text(rank.label) }
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(OrbCategory.entries) { catItem ->
                        FilterChip(
                            selected = selectedCategory == catItem,
                            onClick = { selectedCategory = catItem },
                            label = {
                                val short = when (catItem) {
                                    OrbCategory.EFFECT_ONLY -> "Effect Orb"
                                    OrbCategory.TRAIT_STAT -> "ATK / DEF"
                                    OrbCategory.ABILITY_ORB -> "Ability Orb"
                                }
                                Text(short)
                            }
                        )
                    }
                }

                HorizontalDivider()

                LazyColumn(
                    modifier = Modifier.heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(typesInCategory) { orbType ->
                        val eligible = orbType.isEligibleFor(
                            hasStrongAgainst = hasStrongAgainst,
                            hasMassiveDamage = hasMassiveDamage,
                            hasResistant = hasResistant
                        )
                        val isCurrent = current?.type == orbType && current.rank == selectedRank

                        Surface(
                            onClick = { if (eligible) onConfirm(EquippedOrb(orbType, selectedRank)) },
                            enabled = eligible,
                            color = when {
                                isCurrent -> MaterialTheme.colorScheme.primaryContainer
                                eligible -> MaterialTheme.colorScheme.surfaceVariant
                                else -> MaterialTheme.colorScheme.surface
                            },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "${orbType.displayName} (${selectedRank.label})",
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (eligible) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (eligible) {
                                        orbType.formatEffect(selectedRank)
                                    } else {
                                        "Cần unit sở hữu hiệu ứng tương ứng"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (eligible) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng")
            }
        },
        dismissButton = {
            if (current != null) {
                TextButton(onClick = { onConfirm(null) }) {
                    Text("Gỡ Orb")
                }
            }
        }
    )
}

@Composable
private fun CcEffectsCard(
    ccEffects: List<ComputedCcEffect>,
    effectiveTraits: List<String>
) {
    val fruitSet = setOf("Red", "Floating", "Black", "Metal", "Angel", "Alien", "Zombie")
    val noTreasureSet = setOf("Aku", "Relic", "Traitless")
    val fruitTargets = effectiveTraits.filter { it in fruitSet }
    val noTreasureTargets = effectiveTraits.filter { it in noTreasureSet }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Hiệu ứng khống chế (đã áp Fruit Treasure & Combo)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Fruit Treasure tăng +20% thời gian (Freeze/Slow/Weaken/Curse/Dodge) và +30% khoảng đẩy Knockback; Aku / Relic / Traitless không có Treasure.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider()

            ccEffects.forEach { cc ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val header = buildString {
                        append("${cc.name} ${cc.chancePct}%")
                        if (cc.extraDetail.isNotEmpty()) append(" • ${cc.extraDetail}")
                        if (cc.comboBonusPct > 0) append(" • Combo +${cc.comboBonusPct}%")
                    }
                    Text(
                        text = header,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (cc.isDistanceEffect) {
                        val tLabel = if (fruitTargets.isNotEmpty()) {
                            "Có Treasure (${fruitTargets.joinToString("/")})"
                        } else {
                            "Có Treasure (Red/Float/...)"
                        }
                        val ntLabel = if (noTreasureTargets.isNotEmpty()) {
                            "Không Treasure (${noTreasureTargets.joinToString("/")})"
                        } else {
                            "Aku / Relic / Traitless"
                        }
                        StatRow(tLabel, "Khoảng đẩy ${formatMult(cc.treasureDistanceMult)}")
                        StatRow(ntLabel, "Khoảng đẩy ${formatMult(cc.noTreasureDistanceMult)}")
                    } else if (cc.treasureFrames == cc.noTreasureFrames) {
                        StatRow("Thời gian hiệu lực", StatCalculator.formatSecFrames(cc.treasureFrames))
                    } else {
                        val tLabel = if (fruitTargets.isNotEmpty()) {
                            "Có Treasure (${fruitTargets.joinToString("/")})"
                        } else {
                            "Có Treasure (Red/Float/...)"
                        }
                        val ntLabel = if (noTreasureTargets.isNotEmpty()) {
                            "Không Treasure (${noTreasureTargets.joinToString("/")})"
                        } else {
                            "Aku / Relic / Traitless"
                        }
                        val tUptime = if (cc.uptimeTreasurePct > 0.0) {
                            " • Uptime ${String.format(Locale.US, "%.1f%%", cc.uptimeTreasurePct)}"
                        } else ""
                        val ntUptime = if (cc.uptimeNoTreasurePct > 0.0) {
                            " • Uptime ${String.format(Locale.US, "%.1f%%", cc.uptimeNoTreasurePct)}"
                        } else ""

                        StatRow(tLabel, "${StatCalculator.formatSecFrames(cc.treasureFrames)}$tUptime")
                        StatRow(ntLabel, "${StatCalculator.formatSecFrames(cc.noTreasureFrames)}$ntUptime")
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveComboBanner(
    allSelectedCombos: List<CatCombo>,
    unitCombo: ComboAggregate,
    onOpenCombosTab: () -> Unit,
    onClearCombos: () -> Unit
) {
    if (allSelectedCombos.isEmpty()) {
        OutlinedButton(
            onClick = onOpenCombosTab,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("+ Chọn Cat Combo để áp vào chỉ số")
        }
        return
    }

    val summaryItems = summarizeComboAggregate(unitCombo)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cat Combo đang bật: ${allSelectedCombos.size}" +
                        if (unitCombo.activeCombos.size != allSelectedCombos.size) {
                            " (áp dụng ${unitCombo.activeCombos.size} cho unit này)"
                        } else "",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = onOpenCombosTab,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Sửa")
                    }
                    TextButton(
                        onClick = onClearCombos,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Tắt hết")
                    }
                }
            }

            Text(
                text = allSelectedCombos.joinToString(" • ") { "${it.name} (${it.levelLabel})" },
                style = MaterialTheme.typography.bodySmall
            )

            if (summaryItems.isNotEmpty()) {
                Text(
                    text = "Tổng cộng dồn: ${summaryItems.joinToString(" | ")}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun ComboSelectorScreen(
    combos: List<CatCombo>,
    catGroups: List<CatGroup>,
    iconLoader: IconPackLoader?,
    selectedIds: Set<Int>,
    onToggleCombo: (Int) -> Unit,
    onClearAll: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableIntStateOf(0) }

    val catNameLookup = remember(catGroups) {
        catGroups.associate { group ->
            group.id to group.forms.map { it.name }
        }
    }

    fun resolveUnitNames(combo: CatCombo): String = combo.units.joinToString(", ") { req ->
        val forms = catNameLookup[req.catId]
        forms?.getOrNull(req.formIndex)
            ?: forms?.firstOrNull()
            ?: "Cat #${req.catId}"
    }

    val filterChips = listOf(
        0 to "Tất cả",
        1 to "Đang bật (${selectedIds.size})",
        2 to "ATK/HP/SPD",
        3 to "Research/Cost",
        4 to "Strong/Massive/Resist",
        5 to "Khống chế (CC)",
        6 to "Crit/Str/Killer",
        7 to "Khác"
    )

    val activeCombos = remember(combos, selectedIds) {
        combos.filter { it.id in selectedIds }
    }
    val totalAgg = remember(activeCombos) {
        CatComboScheme.aggregateForUnit(activeCombos, targetCatId = null)
    }

    val filtered = remember(combos, searchQuery, categoryFilter, selectedIds, catNameLookup) {
        val q = searchQuery.trim()
        combos.filter { combo ->
            val matchCat = when (categoryFilter) {
                1 -> combo.id in selectedIds
                2 -> combo.typeId in setOf(0, 1, 2)
                3 -> combo.typeId in setOf(11, 27)
                4 -> combo.typeId in setOf(14, 15, 16)
                5 -> combo.typeId in setOf(17, 18, 19, 20)
                6 -> combo.typeId in setOf(21, 22, 23, 24, 25)
                7 -> combo.typeId !in setOf(0, 1, 2, 11, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 27)
                else -> true
            }
            val matchQuery = q.isEmpty() ||
                combo.name.contains(q, ignoreCase = true) ||
                combo.nameTw.contains(q, ignoreCase = true) ||
                combo.typeNameEn.contains(q, ignoreCase = true) ||
                resolveUnitNames(combo).contains(q, ignoreCase = true)
            matchCat && matchQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Tìm tên Combo, hiệu ứng hoặc tên mèo (vd: Biohazard, Freeze, Slow)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(filterChips) { (code, label) ->
                    FilterChip(
                        selected = categoryFilter == code,
                        onClick = { categoryFilter = code },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (activeCombos.isNotEmpty()) {
            item {
                val summary = summarizeComboAggregate(totalAgg)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Đang bật ${activeCombos.size} Combo" +
                                    if (activeCombos.size > 5) " (vượt mốc 5 ô trong game)" else "",
                                fontWeight = FontWeight.Bold,
                                color = if (activeCombos.size > 5) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            OutlinedButton(
                                onClick = onClearAll,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text("Tắt hết", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (summary.isNotEmpty()) {
                            Text(
                                text = summary.joinToString(" | "),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Tìm thấy ${filtered.size} Combo (hiển thị tối đa 80 kết quả đầu)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(filtered.take(80), key = { it.id }) { combo ->
            val isOn = combo.id in selectedIds
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${combo.name} (${combo.levelLabel})",
                            fontWeight = FontWeight.Bold,
                            color = if (isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${combo.typeNameEn}: ${combo.formattedBonus}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            combo.units.forEach { req ->
                                CatIconView(
                                    iconLoader = iconLoader,
                                    catId = req.catId,
                                    formIndex = req.formIndex,
                                    size = 32.dp
                                )
                            }
                        }
                        Text(
                            text = resolveUnitNames(combo),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (combo.isUnitRestricted) {
                            Text(
                                text = "※ Chỉ áp dụng cho mèo nằm trong Combo này",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Switch(
                        checked = isOn,
                        onCheckedChange = { onToggleCombo(combo.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EffectSimulatorCard(
    profile: UnitEffectProfile,
    toggle: EffectToggleState,
    combo: ComboAggregate = ComboAggregate(),
    orb: OrbAggregate = OrbAggregate(),
    onToggleChange: (EffectToggleState) -> Unit
) {
    val available = profile.availableEffects
    if (available.isEmpty()) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Unit này không có Effect/Ability nhân sát thương hoặc HP thực chiến.",
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Mô phỏng Effect & Ability (${toggle.enabledEffects.count { it in available }}/${available.size} đang bật)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { onToggleChange(toggle.copy(enabledEffects = available.toSet())) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("Bật hết", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = { onToggleChange(toggle.copy(enabledEffects = emptySet())) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("Tắt hết", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (profile.hasTraitDependentEffect) {
                Text(
                    "Loại hệ mục tiêu (áp cho Strong / Massive / Insane / Resist / Tough):",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = toggle.useFruitTreasure,
                        onClick = { onToggleChange(toggle.copy(useFruitTreasure = true)) },
                        label = { Text("Có Treasure (Red/Float/...)") }
                    )
                    FilterChip(
                        selected = !toggle.useFruitTreasure,
                        onClick = { onToggleChange(toggle.copy(useFruitTreasure = false)) },
                        label = { Text("Aku / Relic / Traitless") }
                    )
                }
            }

            HorizontalDivider()

            available.forEach { kind ->
                val isChecked = kind in toggle.enabledEffects
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = EffectCalculator.effectLabel(kind, profile, toggle, combo, orb),
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = isChecked,
                        onCheckedChange = { checked ->
                            val next = toggle.enabledEffects.toMutableSet()
                            if (checked) next.add(kind) else next.remove(kind)
                            onToggleChange(toggle.copy(enabledEffects = next))
                        }
                    )
                }

                if (kind == EffectKind.EXPLOSION && isChecked) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = toggle.explosionMode == ExplosionMode.CENTER_ONLY,
                            onClick = { onToggleChange(toggle.copy(explosionMode = ExplosionMode.CENTER_ONLY)) },
                            label = { Text("Tâm nổ 100% (x2)") }
                        )
                        FilterChip(
                            selected = toggle.explosionMode == ExplosionMode.FULL_THREE_WAVES,
                            onClick = { onToggleChange(toggle.copy(explosionMode = ExplosionMode.FULL_THREE_WAVES)) },
                            label = { Text("Full 3 sóng 210% (x3.1)") }
                        )
                    }
                }

                if (kind == EffectKind.WITCH_KILLER && isChecked) {
                    val fromComboTab = combo.witchKillerEffectUpPct >= 400
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (fromComboTab) {
                                "Combo My Very Best Friend (Đang bật từ tab Combos)"
                            } else {
                                "Combo My Very Best Friend (x25 DMG / x50 HP)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = fromComboTab || toggle.witchComboActive,
                            enabled = !fromComboTab,
                            onCheckedChange = { onToggleChange(toggle.copy(witchComboActive = it)) }
                        )
                    }
                }

                if (kind == EffectKind.EVA_ANGEL_KILLER && isChecked) {
                    val fromComboTab = combo.evaKillerEffectUpPct >= 400
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (fromComboTab) {
                                "Combo You Will Find Happiness (Đang bật từ tab Combos)"
                            } else {
                                "Combo You Will Find Happiness (x25 DMG / x25 HP)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = fromComboTab || toggle.evaComboActive,
                            enabled = !fromComboTab,
                            onCheckedChange = { onToggleChange(toggle.copy(evaComboActive = it)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TalentEditorCard(
    cat: CatForm,
    currentLevels: Map<Int, Int>,
    onUpdateLevels: (Map<Int, Int>) -> Unit
) {
    val talents = cat.talents
    if (talents.isEmpty()) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Unit này chưa có Talent.",
                modifier = Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val hasUltra = talents.any { it.isUltra }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Talents (${talents.count { !it.isUltra }} thường" +
                    (if (hasUltra) " + ${talents.count { it.isUltra }} Ultra" else "") + ")",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (cat.formIndex < 2) {
                Text(
                    text = "Talent chỉ kích hoạt từ Form 3 (True Form) trở lên. Hãy chọn Form 3 để bật/tắt Talent cho unit này.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
                return@Column
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onUpdateLevels(emptyMap()) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Tắt hết", style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(
                    onClick = {
                        val map = talents.filter { !it.isUltra }.associate { it.id to it.maxLevel }
                        onUpdateLevels(map)
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Max thường", style = MaterialTheme.typography.labelMedium)
                }
                if (hasUltra) {
                    FilledTonalButton(
                        onClick = {
                            val map = talents.associate { it.id to it.maxLevel }
                            onUpdateLevels(map)
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Max cả Ultra", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            HorizontalDivider()

            talents.forEach { talent ->
                val lv = currentLevels[talent.id] ?: 0
                val ultraTag = if (talent.isUltra) "[Ultra] " else ""
                val desc = StatCalculator.describeTalentAtLevel(talent, lv, cat)

                if (talent.maxLevel <= 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$ultraTag${StatCalculator.talentDisplayName(talent.id)}",
                                fontWeight = FontWeight.SemiBold,
                                color = if (talent.isUltra) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = lv > 0,
                            onCheckedChange = { checked ->
                                val next = currentLevels.toMutableMap()
                                if (checked) next[talent.id] = 1 else next.remove(talent.id)
                                onUpdateLevels(next)
                            }
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "$ultraTag${StatCalculator.talentDisplayName(talent.id)}",
                                fontWeight = FontWeight.SemiBold,
                                color = if (talent.isUltra) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Lv $lv/${talent.maxLevel}",
                                fontWeight = FontWeight.Medium,
                                color = if (lv > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = lv.toFloat(),
                            onValueChange = { newVal ->
                                val nextLv = newVal.toInt().coerceIn(0, talent.maxLevel)
                                val next = currentLevels.toMutableMap()
                                if (nextLv > 0) next[talent.id] = nextLv else next.remove(talent.id)
                                onUpdateLevels(next)
                            },
                            valueRange = 0f..talent.maxLevel.toFloat(),
                            steps = (talent.maxLevel - 1).coerceAtLeast(0)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EnemyViewerScreen(
    enemies: List<EnemyUnit>,
    iconLoader: IconPackLoader?,
    animLoader: AnimPackLoader?
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedEnemyId by remember { mutableIntStateOf(enemies.firstOrNull()?.id ?: 0) }
    var hpMag by remember { mutableIntStateOf(100) }
    var atkMag by remember { mutableIntStateOf(100) }

    val filtered = remember(enemies, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) enemies
        else enemies.filter {
            it.id.toString() == q ||
                it.name.contains(q, ignoreCase = true) ||
                it.nameJp.contains(q, ignoreCase = true)
        }
    }

    val enemy = filtered.find { it.id == selectedEnemyId } ?: filtered.firstOrNull()

    val enemyAnimBundle by produceState<UnitAnimBundle?>(
        initialValue = null,
        animLoader,
        enemy?.id
    ) {
        value = if (animLoader != null && enemy != null) {
            withContext(Dispatchers.IO) { animLoader.loadEnemyAnim(enemy.id) }
        } else null
    }

    val stats = if (enemy != null) StatCalculator.computeEnemy(enemy, hpMag, atkMag) else null
    val enemyProfile = if (enemy != null) EffectCalculator.extractEnemyProfile(enemy) else null

    var enemyToggle by remember(enemy?.id) {
        mutableStateOf(EffectToggleState(enabledEffects = emptySet(), useFruitTreasure = false))
    }

    val enemyEffective = if (stats != null && enemyProfile != null) {
        EffectCalculator.computeEffectiveStats(
            baseHp = stats.hp,
            hits = stats.hits,
            attackCycleFrames = stats.attackCycleFrames,
            profile = enemyProfile,
            toggle = enemyToggle
        )
    } else null

    val anyEffectActive = enemyProfile != null &&
        enemyToggle.enabledEffects.any { it in enemyProfile.availableEffects }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Tìm tên hoặc ID Enemy (vd: Doge, Jamiera, UltraBaaBaa)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (enemy == null || stats == null || enemyProfile == null || enemyEffective == null) {
            item { Text("Không tìm thấy Enemy nào phù hợp.") }
            return@LazyColumn
        }

        item {
            Text(
                "Kết quả: ${filtered.size} Enemy (hiển thị tối đa 60 kết quả đầu)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered.take(60), key = { it.id }) { item ->
                    FilterChip(
                        selected = item.id == enemy.id,
                        onClick = { selectedEnemyId = item.id },
                        leadingIcon = {
                            EnemyIconView(
                                iconLoader = iconLoader,
                                enemyId = item.id,
                                size = 24.dp
                            )
                        },
                        label = { Text("#${item.id} ${item.name}") }
                    )
                }
            }
        }

        item {
            val bundle = enemyAnimBundle
            if (bundle != null) {
                UnitAnimationPreviewCard(bundle = bundle)
            } else {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Chưa có dữ liệu Animation mẫu cho Enemy này. Hãy chọn #0 Doge để test.",
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        EnemyIconView(
                            iconLoader = iconLoader,
                            enemyId = enemy.id,
                            size = 64.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(enemy.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            val targetMode = buildString {
                                append(if (enemy.isAreaAttack) "Area" else "Single")
                                if (enemy.isLongDistance) append(" • LD")
                                if (enemy.isOmniStrike) append(" • Omni")
                                append(" • ${enemy.hits.size}-Hit")
                            }
                            Text(
                                "ID #${enemy.id} • $targetMode",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(100, 150, 200, 300, 500, 1000).forEach { preset ->
                            OutlinedButton(
                                onClick = { hpMag = preset; atkMag = preset },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text("$preset%", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Text("HP Magnification: $hpMag%", fontWeight = FontWeight.SemiBold)
                    Slider(
                        value = hpMag.toFloat(),
                        onValueChange = { hpMag = (it.toInt() / 10).coerceAtLeast(1) * 10 },
                        valueRange = 10f..3000f
                    )

                    Text("ATK Magnification: $atkMag%", fontWeight = FontWeight.SemiBold)
                    Slider(
                        value = atkMag.toFloat(),
                        onValueChange = { atkMag = (it.toInt() / 10).coerceAtLeast(1) * 10 },
                        valueRange = 10f..3000f
                    )
                }
            }
        }

        if (enemyProfile.availableEffects.isNotEmpty()) {
            item {
                EffectSimulatorCard(
                    profile = enemyProfile,
                    toggle = enemyToggle,
                    onToggleChange = { enemyToggle = it }
                )
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (anyEffectActive) "Chỉ số Enemy ($hpMag% / $atkMag% • đã áp Effect)" else "Chỉ số Enemy ($hpMag% / $atkMag%)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    HorizontalDivider()
                    StatRow("HP", formatInt(stats.hp))
                    StatRow("Tổng Damage gốc", formatInt(stats.totalDamage))
                    StatRow("DPS gốc", formatInt(stats.dps))

                    if (anyEffectActive) {
                        Spacer(modifier = Modifier.height(4.dp))
                        HighlightStatRow(
                            "Damage tối đa (${formatMult(enemyEffective.maxDamageMultiplier)})",
                            formatLong(enemyEffective.totalMaxDamage)
                        )
                        HighlightStatRow("DPS tối đa", formatLong(enemyEffective.maxDps))
                        if (enemyEffective.hasProbabilisticEffect || enemyEffective.totalAverageDamage != enemyEffective.totalMaxDamage) {
                            HighlightStatRow(
                                "Damage trung bình (${formatMult(enemyEffective.averageDamageMultiplier)})",
                                formatLong(enemyEffective.totalAverageDamage)
                            )
                            HighlightStatRow("DPS trung bình", formatLong(enemyEffective.averageDps))
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    HorizontalDivider()
                    StatRow("Standing Range", "${enemy.range}")
                    StatRow("Speed", "${enemy.speed}")
                    StatRow("Knockbacks", "${enemy.knockbacks}")
                    StatRow("Bounty (Tiền rơi)", "${formatInt(enemy.earnMoney)}¢")
                    StatRow("Attack Cycle", StatCalculator.formatSecFrames(stats.attackCycleFrames))
                    StatRow(
                        "Backswing / TBA",
                        StatCalculator.formatSecFrames(enemy.backswingFrames) + " / " +
                            if (enemy.tbaFrames == 0) "Không có TBA"
                            else StatCalculator.formatSecFrames(enemy.tbaFrames)
                    )

                    if (stats.barrierHp > 0) {
                        StatRow("Barrier HP (cố định)", formatInt(stats.barrierHp))
                    }
                    if (stats.akuShieldHp > 0) {
                        StatRow("Aku Shield HP (Regen ${stats.akuShieldRegenPct}%)", formatInt(stats.akuShieldHp))
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Chi tiết Multi-Hit (${stats.hits.size} đòn)", fontWeight = FontWeight.SemiBold)
                    stats.hits.forEachIndexed { idx, baseHit ->
                        val effHit = enemyEffective.hits.getOrNull(idx)
                        val procTag = if (baseHit.canProc) "Proc" else "No Proc"
                        val ldTag = formatLdRange(baseHit.ldStart, baseHit.ldWidth)
                        val timingTag = "${StatCalculator.formatSec(baseHit.hitFrame)} (${baseHit.hitFrame}f)"
                        val dmgText = when {
                            anyEffectActive && effHit != null && effHit.averageDamage != effHit.maxDamage ->
                                "Max ${formatLong(effHit.maxDamage)} • Avg ${formatLong(effHit.averageDamage)}"
                            anyEffectActive && effHit != null ->
                                "${formatInt(baseHit.damage)} -> ${formatLong(effHit.maxDamage)}"
                            else ->
                                formatInt(baseHit.damage)
                        }
                        StatRow("Hit ${idx + 1} ($timingTag • $procTag$ldTag)", dmgText)
                    }

                    if (enemy.traits.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        StatRow("Traits", enemy.traits.joinToString(", "))
                    }
                    if (enemy.abilities.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Abilities", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        enemy.abilities.forEach { ab ->
                            Text("• $ab", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

private fun summarizeComboAggregate(agg: ComboAggregate): List<String> = buildList {
    if (agg.unitAttackUpPct > 0) add("ATK +${agg.unitAttackUpPct}%")
    if (agg.unitDefenseUpPct > 0) add("HP +${agg.unitDefenseUpPct}%")
    if (agg.unitSpeedUpPct > 0) add("SPD +${agg.unitSpeedUpPct}%")
    if (agg.researchPowerUpPct > 0) add("Research -${agg.researchPowerUpPct}%")
    if (agg.deployCostDownPcts.isNotEmpty()) add("Cost -${agg.deployCostDownPcts.joinToString("%/-")}%")
    if (agg.strongEffectUpPct > 0) add("Strong +${agg.strongEffectUpPct}%")
    if (agg.massiveEffectUpPct > 0) add("Massive +${agg.massiveEffectUpPct}%")
    if (agg.resistantEffectUpPct > 0) add("Resist +${agg.resistantEffectUpPct}%")
    if (agg.knockbackEffectUpPct > 0) add("KB +${agg.knockbackEffectUpPct}%")
    if (agg.slowEffectUpPct > 0) add("Slow +${agg.slowEffectUpPct}%")
    if (agg.freezeEffectUpPct > 0) add("Freeze +${agg.freezeEffectUpPct}%")
    if (agg.weakenEffectUpPct > 0) add("Weaken +${agg.weakenEffectUpPct}%")
    if (agg.strengthenEffectUpPct > 0) add("Strengthen +${agg.strengthenEffectUpPct}%")
    if (agg.criticalRateUpPct > 0) add("Crit +${agg.criticalRateUpPct}%")
    if (agg.witchKillerEffectUpPct > 0) add("Witch +${agg.witchKillerEffectUpPct}%")
    if (agg.evaKillerEffectUpPct > 0) add("EVA +${agg.evaKillerEffectUpPct}%")
    if (agg.kaijinSlayerPct > 0) add("Kaijin Slayer")
    if (agg.grantsWaveImmune) add("Wave Immune")
    if (agg.grantsSurgeImmune) add("Surge Immune")
    if (agg.startingMoney > 0) add("Start +${agg.startingMoney}¢")
    if (agg.workerStartLevel > 0) add("Worker Lv+${agg.workerStartLevel}")
    if (agg.accountingPowerUpPct > 0) add("Bounty +${agg.accountingPowerUpPct}%")
}

private fun summarizePassiveOrbs(orb: OrbAggregate): List<String> = buildList {
    if (orb.legendBoostPct > 0) add("Boost Legend (SoL/UL): +${orb.legendBoostPct}% HP & AP (đã cộng vào chỉ số gốc)")
    if (orb.shortenedCooldownPct > 0) add("Shortened Cooldown: -${orb.shortenedCooldownPct}% thời gian hồi (đã áp)")
    if (orb.productionCostDownPct > 0) add("Production Cost Down: -${orb.productionCostDownPct}% giá xuất quân (đã áp)")
    if (orb.miniDeathsurgePct > 0) add("Mini-Deathsurge: ${orb.miniDeathsurgePct}% sát thương")
    if (orb.singleSurgeCounterPct > 0) add("Single Surge Counter: ${orb.singleSurgeCounterPct}% (1 lần)")
    if (orb.cannonChargeFrames > 0) add("Cat Cannon Charge: giảm ${StatCalculator.formatSecFrames(orb.cannonChargeFrames)}")
    if (orb.cashBackPct > 0) add("Cash Back: hoàn ${orb.cashBackPct}% tiền khi chết")
    if (orb.firstBountyUpPct > 0) add("First Bounty Up: +${orb.firstBountyUpPct}% tiền kill đầu")
    if (orb.resistWavePct > 0) add("Resist Waves: -${orb.resistWavePct}% sát thương Wave")
    if (orb.resistSurgePct > 0) add("Resist Surge: -${orb.resistSurgePct}% sát thương Surge")
    if (orb.resistExplosionPct > 0) add("Resists Explosions: -${orb.resistExplosionPct}% sát thương Explosion")
    if (orb.resistToxicPct > 0) add("Resist Toxic: -${orb.resistToxicPct}% sát thương Toxic")
    if (orb.resistKnockbackPct > 0) add("Resist Knockback: -${orb.resistKnockbackPct}% khoảng KB")
    if (orb.resistFreezePct > 0) add("Resist Freeze: -${orb.resistFreezePct}% thời gian Freeze")
    if (orb.resistSlowPct > 0) add("Resist Slow: -${orb.resistSlowPct}% thời gian Slow")
    if (orb.resistWeakenPct > 0) add("Resist Weaken: -${orb.resistWeakenPct}% thời gian Weaken")
    if (orb.resistCursePct > 0) add("Resist Curse: -${orb.resistCursePct}% thời gian Curse")
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun HighlightStatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        Text(value, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    }
}

private fun formatLdRange(start: Int?, width: Int?): String {
    if (start == null || width == null || width == 0) return ""
    val minR = minOf(start, start + width)
    val maxR = maxOf(start, start + width)
    return " • [$minR..$maxR]"
}

private fun formatInt(value: Int): String = String.format(Locale.US, "%,d", value)
private fun formatLong(value: Long): String = String.format(Locale.US, "%,d", value)
private fun formatMult(value: Double): String {
    val trimmed = String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    return "x$trimmed"
}
