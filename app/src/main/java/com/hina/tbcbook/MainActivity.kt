package com.hina.tbcbook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
    val error: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HinaTbcBookApp() {
    val context = LocalContext.current
    var loaded by remember { mutableStateOf<LoadedDatabase?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }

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
                LoadedDatabase(catGroups = cats, enemies = enemies)
            } catch (e: Exception) {
                LoadedDatabase(
                    catGroups = emptyList(),
                    enemies = emptyList(),
                    error = "Lỗi đọc dữ liệu assets/data/: ${e.message}"
                )
            }
        }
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
                        Text("Đang nạp dữ liệu Cat, Talent & Enemy...")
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
                            text = { Text("Cats (${db.catGroups.size})") }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Enemies (${db.enemies.size})") }
                        )
                    }

                    if (selectedTab == 0) {
                        CatViewerScreen(db.catGroups)
                    } else {
                        EnemyViewerScreen(db.enemies)
                    }
                }
            }
        }
    }
}

@Composable
fun CatViewerScreen(catGroups: List<CatGroup>) {
    var searchQuery by remember { mutableStateOf("") }
    var rarityFilter by remember { mutableIntStateOf(-1) }
    var onlyWithTalents by remember { mutableStateOf(false) }
    var selectedCatId by remember { mutableIntStateOf(catGroups.firstOrNull()?.id ?: 0) }
    var selectedFormIdx by remember { mutableIntStateOf(0) }
    var level by remember { mutableIntStateOf(30) }
    var fullEocTreasure by remember { mutableStateOf(true) }
    var chapterTier by remember { mutableIntStateOf(1) }
    var orbRankIdx by remember { mutableIntStateOf(0) }

    // Lưu mức Talent riêng cho từng Cat ID trong phiên sử dụng
    val talentLevelsByCat = remember { mutableStateMapOf<Int, Map<Int, Int>>() }

    val rarityOptions = listOf(
        -1 to "Tất cả",
        0 to "Normal",
        1 to "Special",
        2 to "Rare",
        3 to "Super",
        4 to "Uber",
        5 to "Legend"
    )
    val orbLabels = listOf("Không", "D (+100%)", "C (+200%)", "B (+300%)", "A (+400%)", "S (+500%)")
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

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Tìm tên hoặc ID Cat (vd: Balrog, Can Can, Bahamut, Anubis)") },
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
                        label = { Text("Có Talent") }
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

        if (activeGroup == null) {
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
                        label = { Text("#${group.id} $displayName") }
                    )
                }
            }
        }

        val cat = activeGroup.forms[safeFormIdx]
        val currentTalents = talentLevelsByCat[cat.id] ?: emptyMap()
        val ctx = CatStatContext(
            level = level,
            treasureHpPct = if (fullEocTreasure) 150 else 0,
            treasureAtkPct = if (fullEocTreasure) 150 else 0,
            chapterCostTier = chapterTier,
            talentLevels = currentTalents,
            attackUpOrbPct = orbRankIdx * 100
        )
        val stats = StatCalculator.computeCat(cat, ctx)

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
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(cat.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    val targetMode = buildString {
                        append(if (cat.isAreaAttack) "Area" else "Single")
                        if (cat.isLongDistance) append(" • LD")
                        if (cat.isOmniStrike) append(" • Omni")
                        append(" • ${cat.hits.size}-Hit")
                    }
                    Text("ID #${cat.id} • ${cat.rarityLabel} • $targetMode • Curve #${cat.curveId}")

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

                    if (cat.formIndex >= 2) {
                        Text("Attack Up Orb (Form >= 2): ${orbLabels[orbRankIdx]}", fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = orbRankIdx.toFloat(),
                            onValueChange = { orbRankIdx = it.toInt() },
                            valueRange = 0f..5f,
                            steps = 4
                        )
                    }
                }
            }
        }

        // Bảng cấu hình Talent / Ultra Talent riêng cho từng Unit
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
                    Text("Chỉ số thực chiến", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    HorizontalDivider()
                    StatRow("HP", formatInt(stats.hp))
                    StatRow("Tổng Damage", formatInt(stats.totalDamage))
                    if (cat.formIndex >= 2 && orbRankIdx > 0) {
                        StatRow("Tổng Damage (có Orb)", formatInt(stats.totalDamageWithOrb))
                    }
                    StatRow("DPS", formatInt(stats.dps))
                    if (stats.strengthenedTotalDamage > 0) {
                        StatRow(
                            "Strengthen (+${stats.strengthenBoostPct}% <= ${stats.strengthenThresholdPct}% HP)",
                            "${formatInt(stats.strengthenedTotalDamage)} DMG / ${formatInt(stats.strengthenedDps)} DPS"
                        )
                    }
                    StatRow("Standing Range", "${cat.range}")
                    StatRow("Speed", "${stats.speed}")
                    StatRow("Knockbacks", "${stats.knockbacks}")
                    StatRow("Deploy Cost", "${formatInt(stats.deployCost)}¢")
                    StatRow("Recharge", "${stats.rechargeFrames}f (${formatSec(stats.rechargeFrames)})")
                    StatRow("Attack Cycle", "${stats.attackCycleFrames}f (${formatSec(stats.attackCycleFrames)})")
                    StatRow(
                        "Backswing / TBA",
                        "${cat.backswingFrames}f / " +
                            if (stats.effectiveTbaFrames == 0) "Không có TBA" else "${stats.effectiveTbaFrames}f"
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Chi tiết Multi-Hit (${stats.hits.size} đòn)", fontWeight = FontWeight.SemiBold)
                    stats.hits.forEachIndexed { idx, hit ->
                        val procTag = if (hit.canProc) "Proc" else "No Proc"
                        val ldTag = formatLdRange(hit.ldStart, hit.ldWidth)
                        val dmgText = if (cat.formIndex >= 2 && orbRankIdx > 0) {
                            "${formatInt(hit.damage)} (Orb: ${formatInt(hit.damageWithOrb)})"
                        } else {
                            formatInt(hit.damage)
                        }
                        StatRow("Hit ${idx + 1} (${hit.hitFrame}f • $procTag$ldTag)", dmgText)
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
fun EnemyViewerScreen(enemies: List<EnemyUnit>) {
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

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Tìm tên hoặc ID Enemy (vd: Doge, UltraBaaBaa, 388)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (enemy == null) {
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
                        label = { Text("#${item.id} ${item.name}") }
                    )
                }
            }
        }

        val stats = StatCalculator.computeEnemy(enemy, hpMag, atkMag)

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(enemy.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    val targetMode = buildString {
                        append(if (enemy.isAreaAttack) "Area" else "Single")
                        if (enemy.isLongDistance) append(" • LD")
                        if (enemy.isOmniStrike) append(" • Omni")
                        append(" • ${enemy.hits.size}-Hit")
                    }
                    Text("ID #${enemy.id} • $targetMode")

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

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Chỉ số Enemy ($hpMag% / $atkMag%)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    HorizontalDivider()
                    StatRow("HP", formatInt(stats.hp))
                    StatRow("Tổng Damage", formatInt(stats.totalDamage))
                    StatRow("DPS", formatInt(stats.dps))
                    StatRow("Standing Range", "${enemy.range}")
                    StatRow("Speed", "${enemy.speed}")
                    StatRow("Knockbacks", "${enemy.knockbacks}")
                    StatRow("Bounty (Tiền rơi)", "${formatInt(enemy.earnMoney)}¢")
                    StatRow("Attack Cycle", "${stats.attackCycleFrames}f (${formatSec(stats.attackCycleFrames)})")
                    StatRow(
                        "Backswing / TBA",
                        "${enemy.backswingFrames}f / " +
                            if (enemy.tbaFrames == 0) "Không có TBA" else "${enemy.tbaFrames}f"
                    )

                    if (stats.barrierHp > 0) {
                        StatRow("Barrier HP (cố định)", formatInt(stats.barrierHp))
                    }
                    if (stats.akuShieldHp > 0) {
                        StatRow("Aku Shield HP (Regen ${stats.akuShieldRegenPct}%)", formatInt(stats.akuShieldHp))
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Chi tiết Multi-Hit (${stats.hits.size} đòn)", fontWeight = FontWeight.SemiBold)
                    stats.hits.forEachIndexed { idx, hit ->
                        val procTag = if (hit.canProc) "Proc" else "No Proc"
                        val ldTag = formatLdRange(hit.ldStart, hit.ldWidth)
                        StatRow("Hit ${idx + 1} (${hit.hitFrame}f • $procTag$ldTag)", formatInt(hit.damage))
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

@Composable
private fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium)
    }
}

private fun formatLdRange(start: Int?, width: Int?): String {
    if (start == null || width == null || width == 0) return ""
    val minR = minOf(start, start + width)
    val maxR = maxOf(start, start + width)
    return " • [$minR..$maxR]"
}

private fun formatInt(value: Int): String = String.format(Locale.US, "%,d", value)
private fun formatSec(frames: Int): String = String.format(Locale.US, "%.2fs", frames / 30.0)
