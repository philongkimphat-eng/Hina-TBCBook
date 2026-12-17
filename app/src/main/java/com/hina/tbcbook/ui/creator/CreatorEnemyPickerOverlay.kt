package com.hina.tbcbook.ui.creator

import android.content.Context
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.assets.IconPackLoader
import com.hina.tbcbook.core.stats.EnemyUnit
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections
import java.util.Locale

private val QUICK_MAG_PRESETS = listOf(50, 100, 300, 1000)

/**
 * Giao diện nút Custom trong Creator Mode (hiện tại gồm Mục 1: Chọn & cấu hình Enemy để đặt lên sân).
 * Thiết kế tối ưu cho màn hình ngang, tải icon lazy trên Dispatchers.IO cho toàn bộ ~800 enemy.
 */
@Composable
fun CreatorEnemyPickerOverlay(
    enemyUnits: List<EnemyUnit>,
    iconLoader: IconPackLoader?,
    animLoader: AnimPackLoader?,
    initialConfig: CreatorEnemySpawnConfig? = null,
    onDismiss: () -> Unit,
    onPlaceEnemy: (CreatorEnemySpawnConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val missingIconIds = remember(iconLoader) {
        Collections.synchronizedSet(HashSet<Int>())
    }
    val modelStatusMap = remember(animLoader) {
        mutableStateMapOf<Int, CreatorEnemyModelStatus>()
    }

    var activeTab by remember { mutableStateOf(CreatorCustomTab.ENEMIES) }
    var searchQuery by remember { mutableStateOf("") }

    val uniqueEnemies = remember(enemyUnits) {
        enemyUnits.distinctBy { it.id }.sortedBy { it.id }
    }
    val filteredEnemies = remember(uniqueEnemies, searchQuery) {
        filterCreatorEnemies(uniqueEnemies, searchQuery)
    }

    var selectedEnemyId by remember(uniqueEnemies) {
        mutableIntStateOf(
            initialConfig?.enemyId?.takeIf { id -> uniqueEnemies.any { it.id == id } }
                ?: uniqueEnemies.firstOrNull()?.id
                ?: -1
        )
    }

    var hpMagPct by remember {
        mutableIntStateOf(
            (initialConfig?.hpMagnificationPct ?: CREATOR_DEFAULT_MAGNIFICATION_PCT)
                .coerceIn(CREATOR_MIN_MAGNIFICATION_PCT, CREATOR_MAX_INPUT_MAGNIFICATION_PCT)
        )
    }
    var hpMagText by remember { mutableStateOf(hpMagPct.toString()) }

    var atkMagPct by remember {
        mutableIntStateOf(
            (initialConfig?.atkMagnificationPct ?: CREATOR_DEFAULT_MAGNIFICATION_PCT)
                .coerceIn(CREATOR_MIN_MAGNIFICATION_PCT, CREATOR_MAX_INPUT_MAGNIFICATION_PCT)
        )
    }
    var atkMagText by remember { mutableStateOf(atkMagPct.toString()) }

    var isLocked by remember { mutableStateOf(initialConfig?.isLocked ?: false) }

    val selectedEnemy = remember(uniqueEnemies, selectedEnemyId) {
        uniqueEnemies.firstOrNull { it.id == selectedEnemyId }
    }

    // Kiểm tra nhanh model/animation của enemy đang chọn (bắt lỗi an toàn, không làm văng app)
    LaunchedEffect(selectedEnemyId, animLoader) {
        if (selectedEnemyId < 0) return@LaunchedEffect
        val cached = modelStatusMap[selectedEnemyId]
        if (cached is CreatorEnemyModelStatus.Ok || cached is CreatorEnemyModelStatus.Missing || cached is CreatorEnemyModelStatus.Error) {
            return@LaunchedEffect
        }
        if (animLoader == null) {
            modelStatusMap[selectedEnemyId] = CreatorEnemyModelStatus.Missing
            return@LaunchedEffect
        }

        modelStatusMap[selectedEnemyId] = CreatorEnemyModelStatus.Checking
        val probedStatus = withContext(Dispatchers.IO) {
            try {
                val bundle = animLoader.loadEnemyAnim(selectedEnemyId)
                if (bundle == null) {
                    CreatorEnemyModelStatus.Missing
                } else {
                    val missing = buildList {
                        if (AnimType.WALK !in bundle.animations) add("WALK")
                        if (AnimType.IDLE !in bundle.animations) add("IDLE")
                        if (AnimType.ATTACK !in bundle.animations) add("ATK")
                        if (AnimType.KNOCKBACK !in bundle.animations) add("KB")
                    }
                    CreatorEnemyModelStatus.Ok(missingStates = missing)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CreatorEnemyModelStatus.Error(
                    t.message?.trim()?.takeIf { it.isNotEmpty() }?.take(48)
                        ?: t.javaClass.simpleName
                )
            }
        }
        modelStatusMap[selectedEnemyId] = probedStatus
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.70f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF1D2433), Color(0xFF111622))
                    )
                )
                .border(3.dp, TbcPalette.Ink, RoundedCornerShape(14.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // ===== HEADER BAR =====
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TbcOutlinedText(
                    text = "CUSTOM",
                    fontSize = 15.sp,
                    fillColor = TbcPalette.GoldTop,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.6.dp
                )

                CreatorCustomTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (selected) TbcPalette.GoldMid else Color(0xFF283246)
                            )
                            .border(2.dp, TbcPalette.Ink, RoundedCornerShape(8.dp))
                            .clickable { activeTab = tab }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        TbcOutlinedText(
                            text = tab.label,
                            fontSize = 10.5.sp,
                            fillColor = if (selected) Color.White else Color(0xFFB0BEC5),
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 1.9.dp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0E131D))
                        .border(1.dp, Color(0xFF39465E), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${filteredEnemies.size} / ${uniqueEnemies.size} enemy",
                        color = Color(0xFFCFD8DC),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            Brush.verticalGradient(listOf(TbcPalette.RedTop, TbcPalette.RedBot))
                        )
                        .border(2.dp, TbcPalette.Ink, RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    TbcOutlinedText(
                        text = "✕ ĐÓNG",
                        fontSize = 10.5.sp,
                        fillColor = Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.0.dp
                    )
                }
            }

            // ===== MAIN CONTENT (LEFT: GRID, RIGHT: INSPECTOR) =====
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // --- Cột trái: Tìm kiếm + Lưới toàn bộ enemy icon ---
                Column(
                    modifier = Modifier
                        .weight(1.32f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0E131D))
                        .border(2.dp, Color(0xFF2E3A50), RoundedCornerShape(10.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    CreatorSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        onClear = { searchQuery = "" }
                    )

                    if (filteredEnemies.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (uniqueEnemies.isEmpty()) {
                                    "Chưa có dữ liệu enemy (enemy.tsv)."
                                } else {
                                    "Không tìm thấy enemy khớp \"$searchQuery\"."
                                },
                                color = Color(0xFF90A4AE),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 62.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            items(
                                items = filteredEnemies,
                                key = { it.id }
                            ) { enemy ->
                                CreatorEnemyGridCell(
                                    context = context,
                                    enemy = enemy,
                                    iconLoader = iconLoader,
                                    missingIconIds = missingIconIds,
                                    isSelected = enemy.id == selectedEnemyId,
                                    modelStatus = modelStatusMap[enemy.id] ?: CreatorEnemyModelStatus.Unknown,
                                    onClick = { selectedEnemyId = enemy.id }
                                )
                            }
                        }
                    }
                }

                // --- Cột phải: Thông tin enemy, LOCK, HP/Damage Magnification, [ĐẶT] ---
                Column(
                    modifier = Modifier
                        .weight(1.0f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF151C2A))
                        .border(2.dp, Color(0xFF2E3A50), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedEnemy == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Chọn một enemy bên trái để cấu hình.",
                                color = Color(0xFF90A4AE),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        val scrollState = rememberScrollState()
                        val selectedStatus = modelStatusMap[selectedEnemy.id] ?: CreatorEnemyModelStatus.Unknown
                        val baseAtk = remember(selectedEnemy) {
                            selectedEnemy.hits.sumOf { it.baseDamage }.coerceAtLeast(0)
                        }
                        val previewHp = remember(selectedEnemy.baseHp, hpMagPct) {
                            scaleCreatorStatPreview(selectedEnemy.baseHp, hpMagPct)
                        }
                        val previewAtk = remember(baseAtk, atkMagPct) {
                            scaleCreatorStatPreview(baseAtk, atkMagPct)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(scrollState),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            // Thông tin chính + Preview icon lớn
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CreatorEnemyIconBox(
                                    context = context,
                                    enemyId = selectedEnemy.id,
                                    iconLoader = iconLoader,
                                    missingIconIds = missingIconIds,
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF0C1018))
                                        .border(2.dp, TbcPalette.GoldMid, RoundedCornerShape(8.dp))
                                )

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(TbcPalette.GoldMid)
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = "#${formatCreatorEnemyId(selectedEnemy.id)}",
                                                color = TbcPalette.Ink,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1
                                            )
                                        }
                                        ModelStatusBadge(status = selectedStatus)
                                    }

                                    Text(
                                        text = selectedEnemy.name,
                                        color = Color.White,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    if (selectedEnemy.nameJp.isNotBlank()) {
                                        Text(
                                            text = selectedEnemy.nameJp,
                                            color = Color(0xFF90A4AE),
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Text(
                                        text = "SPD ${selectedEnemy.speed} • RNG ${selectedEnemy.range} • KB ${selectedEnemy.knockbacks}",
                                        color = Color(0xFFB0BEC5),
                                        fontSize = 9.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Nút [LOCK]
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isLocked) Color(0xFF006064) else Color(0xFF232D42)
                                    )
                                    .border(
                                        2.dp,
                                        if (isLocked) Color(0xFF00E5FF) else Color(0xFF455A64),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { isLocked = !isLocked }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    TbcOutlinedText(
                                        text = if (isLocked) "LOCK: BẬT (ĐỨNG YÊN)" else "LOCK: TẮT (DI CHUYỂN)",
                                        fontSize = 10.5.sp,
                                        fillColor = if (isLocked) Color(0xFF84FFFF) else Color(0xFFCFD8DC),
                                        outlineColor = TbcPalette.Ink,
                                        strokeWidthDp = 1.9.dp
                                    )
                                    Text(
                                        text = if (isLocked) "Vẫn đánh & KB" else "Bình thường",
                                        color = if (isLocked) Color(0xFFB2EBF2) else Color(0xFF90A4AE),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }

                            // Thanh Magnification HP
                            MagnificationControlCard(
                                label = "HP MAGNIFICATION",
                                accentColor = Color(0xFF69F0AE),
                                valueSummary = "${formatCreatorInt(selectedEnemy.baseHp)} → ${formatCreatorInt(previewHp)}",
                                currentPct = hpMagPct,
                                textValue = hpMagText,
                                onPctChange = { newPct ->
                                    val clamped = newPct.coerceIn(
                                        CREATOR_MIN_MAGNIFICATION_PCT,
                                        CREATOR_MAX_INPUT_MAGNIFICATION_PCT
                                    )
                                    hpMagPct = clamped
                                    hpMagText = clamped.toString()
                                },
                                onTextChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(7)
                                    hpMagText = digits
                                    val parsed = digits.toIntOrNull()
                                    if (parsed != null && parsed >= CREATOR_MIN_MAGNIFICATION_PCT) {
                                        hpMagPct = parsed.coerceAtMost(CREATOR_MAX_INPUT_MAGNIFICATION_PCT)
                                    }
                                }
                            )

                            // Thanh Magnification Damage
                            MagnificationControlCard(
                                label = "DAMAGE MAGNIFICATION",
                                accentColor = Color(0xFFFF8A80),
                                valueSummary = "${formatCreatorInt(baseAtk)} → ${formatCreatorInt(previewAtk)}",
                                currentPct = atkMagPct,
                                textValue = atkMagText,
                                onPctChange = { newPct ->
                                    val clamped = newPct.coerceIn(
                                        CREATOR_MIN_MAGNIFICATION_PCT,
                                        CREATOR_MAX_INPUT_MAGNIFICATION_PCT
                                    )
                                    atkMagPct = clamped
                                    atkMagText = clamped.toString()
                                },
                                onTextChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(7)
                                    atkMagText = digits
                                    val parsed = digits.toIntOrNull()
                                    if (parsed != null && parsed >= CREATOR_MIN_MAGNIFICATION_PCT) {
                                        atkMagPct = parsed.coerceAtMost(CREATOR_MAX_INPUT_MAGNIFICATION_PCT)
                                    }
                                }
                            )
                        }

                        // Cảnh báo nhẹ nếu model thiếu/lỗi (vẫn cho đặt để test)
                        if (selectedStatus is CreatorEnemyModelStatus.Missing || selectedStatus is CreatorEnemyModelStatus.Error) {
                            Text(
                                text = "⚠ Model đang thiếu hoặc lỗi — vẫn bấm [ĐẶT] được để kiểm tra.",
                                color = Color(0xFFFFCA28),
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Hàng nút Reset 100% + [ĐẶT]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF263238))
                                    .border(2.dp, TbcPalette.Ink, RoundedCornerShape(8.dp))
                                    .clickable {
                                        hpMagPct = CREATOR_DEFAULT_MAGNIFICATION_PCT
                                        hpMagText = "100"
                                        atkMagPct = CREATOR_DEFAULT_MAGNIFICATION_PCT
                                        atkMagText = "100"
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                TbcOutlinedText(
                                    text = "100%",
                                    fontSize = 11.sp,
                                    fillColor = Color(0xFFCFD8DC),
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 2.0.dp
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(TbcPalette.GoldTop, TbcPalette.GoldBot)
                                        )
                                    )
                                    .border(2.5.dp, TbcPalette.Ink, RoundedCornerShape(9.dp))
                                    .clickable {
                                        val finalHp = hpMagText.toIntOrNull()
                                            ?.takeIf { it >= CREATOR_MIN_MAGNIFICATION_PCT }
                                            ?: hpMagPct
                                        val finalAtk = atkMagText.toIntOrNull()
                                            ?.takeIf { it >= CREATOR_MIN_MAGNIFICATION_PCT }
                                            ?: atkMagPct
                                        val config = CreatorEnemySpawnConfig(
                                            enemyId = selectedEnemy.id,
                                            hpMagnificationPct = finalHp,
                                            atkMagnificationPct = finalAtk,
                                            isLocked = isLocked
                                        ).normalized()
                                        hpMagPct = config.hpMagnificationPct
                                        hpMagText = config.hpMagnificationPct.toString()
                                        atkMagPct = config.atkMagnificationPct
                                        atkMagText = config.atkMagnificationPct.toString()
                                        onPlaceEnemy(config)
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                TbcOutlinedText(
                                    text = "ĐẶT",
                                    fontSize = 14.sp,
                                    fillColor = Color.White,
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 2.8.dp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF1A2232))
            .border(1.5.dp, Color(0xFF3E4C66), RoundedCornerShape(8.dp))
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Tìm:",
            color = TbcPalette.GoldTop,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "ID (vd: 16) hoặc tên enemy...",
                    color = Color(0xFF78909C),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                cursorBrush = SolidColor(TbcPalette.GoldTop),
                textStyle = TextStyle(
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF37474F))
                    .clickable(onClick = onClear),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "✕",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CreatorEnemyGridCell(
    context: Context,
    enemy: EnemyUnit,
    iconLoader: IconPackLoader?,
    missingIconIds: MutableSet<Int>,
    isSelected: Boolean,
    modelStatus: CreatorEnemyModelStatus,
    onClick: () -> Unit
) {
    val dotColor = when (modelStatus) {
        is CreatorEnemyModelStatus.Ok -> if (modelStatus.isComplete) Color(0xFF00E676) else Color(0xFFFFCA28)
        is CreatorEnemyModelStatus.Missing,
        is CreatorEnemyModelStatus.Error -> Color(0xFFFF5252)
        CreatorEnemyModelStatus.Checking -> Color(0xFF40C4FF)
        CreatorEnemyModelStatus.Unknown -> null
    }

    Box(
        modifier = Modifier
            .aspectRatio(1.0f)
            .clip(RoundedCornerShape(7.dp))
            .background(if (isSelected) Color(0xFF2B354D) else Color(0xFF171E2C))
            .border(
                width = if (isSelected) 2.5.dp else 1.2.dp,
                color = if (isSelected) TbcPalette.GoldTop else Color(0xFF2D3950),
                shape = RoundedCornerShape(7.dp)
            )
            .clickable(onClick = onClick)
    ) {
        CreatorEnemyIconBox(
            context = context,
            enemyId = enemy.id,
            iconLoader = iconLoader,
            missingIconIds = missingIconIds,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 8.dp, bottom = 2.dp, start = 3.dp, end = 3.dp)
        )

        // ID nhỏ góc trái trên
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .background(Color(0xCC0A0E16), RoundedCornerShape(bottomEnd = 5.dp))
                .padding(horizontal = 3.dp, vertical = 0.5.dp)
        ) {
            Text(
                text = formatCreatorEnemyId(enemy.id),
                color = if (isSelected) TbcPalette.GoldTop else Color(0xFFCFD8DC),
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        // Chấm trạng thái model góc phải trên (nếu đã kiểm tra)
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(1.dp, TbcPalette.Ink, CircleShape)
            )
        }
    }
}

@Composable
private fun CreatorEnemyIconBox(
    context: Context,
    enemyId: Int,
    iconLoader: IconPackLoader?,
    missingIconIds: MutableSet<Int>,
    modifier: Modifier = Modifier
) {
    val iconBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = enemyId,
        key2 = iconLoader
    ) {
        value = loadCreatorEnemyIcon(
            context = context,
            iconLoader = iconLoader,
            enemyId = enemyId,
            missingCache = missingIconIds
        )
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val bmp = iconBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "Enemy $enemyId",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = "#${formatCreatorEnemyId(enemyId)}",
                color = Color(0xFF607D8B),
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ModelStatusBadge(status: CreatorEnemyModelStatus) {
    val (label, bgColor, textColor) = when (status) {
        CreatorEnemyModelStatus.Unknown -> Triple("CHƯA CHECK", Color(0xFF263238), Color(0xFFB0BEC5))
        CreatorEnemyModelStatus.Checking -> Triple("ĐANG CHECK...", Color(0xFF01579B), Color(0xFFE1F5FE))
        is CreatorEnemyModelStatus.Ok -> {
            if (status.isComplete) {
                Triple("MODEL OK (4/4)", Color(0xFF1B5E20), Color(0xFFB9F6CA))
            } else {
                Triple("THIẾU: ${status.missingStates.joinToString("/")}", Color(0xFF7A4F01), Color(0xFFFFE082))
            }
        }
        CreatorEnemyModelStatus.Missing -> Triple("THIẾU MODEL", Color(0xFF7F0000), Color(0xFFFFCDD2))
        is CreatorEnemyModelStatus.Error -> Triple("LỖI: ${status.message}", Color(0xFF8E0000), Color(0xFFFFEBEE))
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MagnificationControlCard(
    label: String,
    accentColor: Color,
    valueSummary: String,
    currentPct: Int,
    textValue: String,
    onPctChange: (Int) -> Unit,
    onTextChange: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0E131D))
            .border(1.5.dp, Color(0xFF2C384E), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = accentColor,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            Text(
                text = valueSummary,
                color = Color(0xFFECEFF1),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Slider(
                value = currentPct.coerceIn(CREATOR_MIN_MAGNIFICATION_PCT, CREATOR_SLIDER_MAX_PCT).toFloat(),
                onValueChange = { onPctChange(it.toInt()) },
                valueRange = CREATOR_MIN_MAGNIFICATION_PCT.toFloat()..CREATOR_SLIDER_MAX_PCT.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = Color(0xFF334155)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(24.dp)
            )

            Row(
                modifier = Modifier
                    .width(74.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF1C2536))
                    .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 5.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = textValue,
                    onValueChange = onTextChange,
                    singleLine = true,
                    cursorBrush = SolidColor(accentColor),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End
                    ),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "%",
                    color = accentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            QUICK_MAG_PRESETS.forEach { preset ->
                val isCurrent = currentPct == preset
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (isCurrent) accentColor.copy(alpha = 0.25f) else Color(0xFF1B2333)
                        )
                        .border(
                            1.dp,
                            if (isCurrent) accentColor else Color(0xFF334155),
                            RoundedCornerShape(4.dp)
                        )
                        .clickable { onPctChange(preset) }
                        .padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$preset%",
                        color = if (isCurrent) accentColor else Color(0xFF90A4AE),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private suspend fun loadCreatorEnemyIcon(
    context: Context,
    iconLoader: IconPackLoader?,
    enemyId: Int,
    missingCache: MutableSet<Int>
): ImageBitmap? = withContext(Dispatchers.IO) {
    if (enemyId in missingCache) return@withContext null

    val fromPack = runCatching { iconLoader?.getEnemyIcon(enemyId) }.getOrNull()
    if (fromPack != null) return@withContext fromPack

    val id3 = String.format(Locale.US, "%03d", enemyId)
    val candidates = listOf(
        "icons/edi_${id3}.png",
        "icons/enemy_${id3}.png",
        "icons/e_${id3}.png",
        "icon/edi_${id3}.png"
    )
    for (path in candidates) {
        val bmp = runCatching {
            context.assets.open(path).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
        if (bmp != null) return@withContext bmp
    }

    missingCache.add(enemyId)
    null
}
