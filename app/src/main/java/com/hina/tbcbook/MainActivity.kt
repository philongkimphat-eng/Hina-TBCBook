package com.hina.tbcbook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hina.tbcbook.core.stats.*
import kotlinx.serialization.json.Json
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HinaTbcBookApp() {
    val context = LocalContext.current
    val db = remember {
        val rawJson = context.assets.open("sample_units.json").bufferedReader().use { it.readText() }
        Json { ignoreUnknownKeys = true }.decodeFromString<UnitDatabase>(rawJson)
    }

    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hina TBCBook — Stat Viewer", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Cats (${db.cats.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Enemies (${db.enemies.size})") })
            }

            if (selectedTab == 0 && db.cats.isNotEmpty()) {
                CatViewerScreen(db.cats)
            } else if (selectedTab == 1 && db.enemies.isNotEmpty()) {
                EnemyViewerScreen(db.enemies)
            }
        }
    }
}

@Composable
fun CatViewerScreen(cats: List<CatUnit>) {
    var selectedIdx by remember { mutableIntStateOf(0) }
    var level by remember { mutableIntStateOf(30) }
    var fullEocTreasure by remember { mutableStateOf(true) }
    var orbRankIdx by remember { mutableIntStateOf(0) } // 0=None, 1=D..5=S

    val orbLabels = listOf("Không", "D (+100%)", "C (+200%)", "B (+300%)", "A (+400%)", "S (+500%)")
    val cat = cats[selectedIdx]
    val ctx = CatStatContext(
        level = level,
        treasureHpPct = if (fullEocTreasure) 150 else 0,
        treasureAtkPct = if (fullEocTreasure) 150 else 0,
        attackUpOrbPct = orbRankIdx * 100
    )
    val stats = StatCalculator.computeCat(cat, ctx)

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(cats) { idx, item ->
                    FilterChip(
                        selected = idx == selectedIdx,
                        onClick = { selectedIdx = idx },
                        label = { Text(item.name) }
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${cat.name} (${cat.rarity})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Form index: ${cat.formIndex} • ${if (cat.isAreaAttack) "Area Attack" else "Single Target"}")

                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Level: $level", fontWeight = FontWeight.SemiBold)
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

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Chỉ số thực chiến", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    HorizontalDivider()
                    StatRow("HP", formatInt(stats.hp))
                    StatRow("Damage", stats.attacks.joinToString(" / ") { formatInt(it) })
                    if (cat.formIndex >= 2 && orbRankIdx > 0) {
                        StatRow("Damage (có Orb đúng hệ)", stats.attacksWithOrb.joinToString(" / ") { formatInt(it) })
                    }
                    StatRow("DPS", formatInt(stats.dps))
                    StatRow("Range", "${cat.range}")
                    StatRow("Speed", "${stats.speed}")
                    StatRow("Knockbacks", "${cat.knockbacks}")
                    StatRow("Cost (Ch2/SoL)", "${formatInt(stats.deployCost)}¢")
                    StatRow("Recharge", "${stats.rechargeFrames}f (${formatSec(stats.rechargeFrames)})")
                    StatRow(
                        "Attack Cycle",
                        "${stats.attackCycleFrames}f (${formatSec(stats.attackCycleFrames)})"
                    )
                    StatRow(
                        "Timings (Fore / Back / TBA)",
                        "${cat.foreswingFrames}f / ${cat.backswingFrames}f / " +
                            if (stats.effectiveTbaFrames == 0) "Không có TBA" else "${stats.effectiveTbaFrames}f"
                    )
                    if (cat.traits.isNotEmpty()) StatRow("Targets", cat.traits.joinToString(", "))
                    if (cat.abilities.isNotEmpty()) StatRow("Abilities", cat.abilities.joinToString(", "))
                }
            }
        }
    }
}

@Composable
fun EnemyViewerScreen(enemies: List<EnemyUnit>) {
    var selectedIdx by remember { mutableIntStateOf(0) }
    var hpMag by remember { mutableIntStateOf(100) }
    var atkMag by remember { mutableIntStateOf(100) }

    val enemy = enemies[selectedIdx]
    val stats = StatCalculator.computeEnemy(enemy, hpMag, atkMag)

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(enemies) { idx, item ->
                    FilterChip(
                        selected = idx == selectedIdx,
                        onClick = { selectedIdx = idx },
                        label = { Text(item.name) }
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(enemy.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("HP Magnification: $hpMag%", fontWeight = FontWeight.SemiBold)
                    Slider(value = hpMag.toFloat(), onValueChange = { hpMag = (it.toInt() / 10) * 10 }, valueRange = 10f..2000f)

                    Text("ATK Magnification: $atkMag%", fontWeight = FontWeight.SemiBold)
                    Slider(value = atkMag.toFloat(), onValueChange = { atkMag = (it.toInt() / 10) * 10 }, valueRange = 10f..2000f)
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Chỉ số Enemy ($hpMag% / $atkMag%)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    HorizontalDivider()
                    StatRow("HP", formatInt(stats.hp))
                    StatRow("Damage", stats.attacks.joinToString(" / ") { formatInt(it) })
                    StatRow("DPS", formatInt(stats.dps))
                    StatRow("Range", "${enemy.range}")
                    StatRow("Speed", "${enemy.speed}")
                    StatRow("Knockbacks", "${enemy.knockbacks}")
                    StatRow(
                        "Timings (Fore / Back / TBA)",
                        "${enemy.foreswingFrames}f / ${enemy.backswingFrames}f / " +
                            if (enemy.tbaFrames == 0) "Không có TBA" else "${enemy.tbaFrames}f"
                    )
                    if (stats.barrierHp > 0) StatRow("Barrier HP (cố định)", formatInt(stats.barrierHp))
                    if (stats.akuShieldHp > 0) StatRow("Aku Shield HP", formatInt(stats.akuShieldHp))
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

private fun formatInt(value: Int): String = String.format(Locale.US, "%,d", value)
private fun formatSec(frames: Int): String = String.format(Locale.US, "%.2fs", frames / 30.0)
