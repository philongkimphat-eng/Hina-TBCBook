package com.hina.tbcbook.ui.formation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.anim.UnitAnimBundle
import com.hina.tbcbook.core.anim.UnitAnimRenderer
import com.hina.tbcbook.core.assets.IconPackLoader
import com.hina.tbcbook.core.assets.WikiIconLoader
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.lobby.LobbyMediaManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

private enum class SelectedFormationTarget {
    HERO_SLOT,
    CAT_SLOT
}

private enum class RosterFilterMode(val label: String) {
    UNLOCKED("ĐÃ MỞ KHÓA"),
    ALL("TẤT CẢ")
}

private enum class PreviewAnimMode(val label: String, val animType: AnimType) {
    IDLE("ĐỨNG", AnimType.IDLE),
    WALK("DI CHUYỂN", AnimType.WALK),
    ATTACK("TẤN CÔNG", AnimType.ATTACK)
}

@Composable
fun FormationScreen(
    catGroups: List<CatGroup>,
    animLoader: AnimPackLoader?,
    iconLoader: IconPackLoader? = null,
    wikiIconLoader: WikiIconLoader? = null,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val repository = remember(context) { FormationRepository(context) }

    var snapshot by remember(catGroups) {
        mutableStateOf(repository.loadSnapshot(catGroups))
    }

    // Ô đang được chọn trong đội hình (mặc định: Ô Đội trưởng số 0)
    var selectedTargetType by remember { mutableStateOf(SelectedFormationTarget.HERO_SLOT) }
    var selectedTargetIndex by remember { mutableIntStateOf(0) }

    // Unit đang được xem chi tiết / nâng cấp (mặc định theo ô đang chọn)
    var inspectedCatId by remember {
        mutableIntStateOf(
            snapshot.heroSlots.firstOrNull()?.catId?.takeIf { it >= 0 }
                ?: FormationRules.DEFAULT_BAHAMUT_ID
        )
    }
    var inspectedFormIndex by remember {
        mutableIntStateOf(
            snapshot.heroSlots.firstOrNull()?.formIndex
                ?: FormationRules.DEFAULT_BAHAMUT_FORM
        )
    }

    var filterMode by remember { mutableStateOf(RosterFilterMode.UNLOCKED) }
    var previewAnimMode by remember { mutableStateOf(PreviewAnimMode.IDLE) }

    // Nạp background map cho giao diện Formation
    var formationBg by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        formationBg = withContext(Dispatchers.IO) {
            loadFormationBackground(context)
        }
    }

    // Cache icon cho các unit xuất hiện trong đội hình & kho
    val iconCache = remember { mutableStateMapOf<String, ImageBitmap>() }
    suspend fun ensureUnitIcon(catId: Int, formIndex: Int) {
        if (catId < 0) return
        val key = "${catId}_$formIndex"
        if (iconCache.containsKey(key)) return
        val bmp = withContext(Dispatchers.IO) {
            loadUnitThumbnailBitmap(context, animLoader, catId, formIndex)
        }
        if (bmp != null) {
            iconCache[key] = bmp
        }
    }

    // Nạp sẵn icon cho toàn bộ 3 ô Hero, 5 ô Cat và các unit đã mở khóa
    LaunchedEffect(snapshot, animLoader) {
        for (h in snapshot.heroSlots) {
            if (h.catId >= 0) ensureUnitIcon(h.catId, h.formIndex)
        }
        for (c in snapshot.catSlots) {
            if (c.catId >= 0) ensureUnitIcon(c.catId, c.formIndex)
        }
        for (unlockedId in snapshot.unlockedCatIds) {
            val defaultForm = if (unlockedId == FormationRules.DEFAULT_BAHAMUT_ID) {
                FormationRules.DEFAULT_BAHAMUT_FORM
            } else {
                0
            }
            ensureUnitIcon(unlockedId, defaultForm)
        }
    }

    // Nạp animation bundle cho unit đang xem ở khung Preview
    var previewBundle by remember(inspectedCatId, inspectedFormIndex, animLoader) {
        mutableStateOf<UnitAnimBundle?>(null)
    }
    LaunchedEffect(inspectedCatId, inspectedFormIndex, animLoader) {
        if (inspectedCatId < 0 || animLoader == null) {
            previewBundle = null
            return@LaunchedEffect
        }
        previewBundle = withContext(Dispatchers.IO) {
            animLoader.loadCatAnim(inspectedCatId, inspectedFormIndex)
                ?: animLoader.loadCatAnim(inspectedCatId, 0)
        }
    }

    var previewAnimFrame by remember(inspectedCatId, inspectedFormIndex, previewAnimMode) {
        mutableFloatStateOf(0f)
    }
    LaunchedEffect(previewBundle?.key, previewAnimMode) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    previewAnimFrame += dt * 30f
                }
                lastNanos = now
            }
        }
    }

    BackHandler(enabled = true) {
        LobbyMediaManager.playButtonClick(context)
        onBack()
    }

    val catGroupMap = remember(catGroups) {
        catGroups.associateBy { it.id }
    }

    fun resolveUnitName(catId: Int, formIndex: Int): String {
        if (catId < 0) return "TRỐNG"
        val group = catGroupMap[catId]
        val form = group?.forms?.getOrNull(formIndex) ?: group?.forms?.firstOrNull()
        return form?.name?.takeIf { it.isNotBlank() } ?: when (catId) {
            25 -> "Crazed Bahamut Cat"
            415 -> "Eva Unit-02"
            89 -> "???"
            else -> "Cat #${catId.toString().padStart(3, '0')}"
        }
    }

    fun resolveUnitRarityLabel(catId: Int, formIndex: Int): String {
        val group = catGroupMap[catId] ?: return "SPECIAL"
        val form = group.forms.getOrNull(formIndex) ?: group.forms.firstOrNull()
        return form?.rarityLabel?.uppercase(Locale.US)?.takeIf { it.isNotBlank() } ?: when (group.rarity) {
            0 -> "BASIC"
            1 -> "SPECIAL"
            2 -> "RARE"
            3 -> "SUPER RARE"
            4 -> "UBER RARE"
            5 -> "LEGEND RARE"
            else -> "SPECIAL"
        }
    }

    val filteredRoster = remember(catGroups, snapshot.unlockedCatIds, filterMode) {
        val baseList = if (catGroups.isNotEmpty()) {
            catGroups
        } else {
            // Dự phòng nếu TSV chưa kịp load
            snapshot.unlockedCatIds.sorted().map { id ->
                CatGroup(id = id, rarity = 1, forms = emptyList())
            }
        }
        val filtered = when (filterMode) {
            RosterFilterMode.UNLOCKED -> baseList.filter { it.id in snapshot.unlockedCatIds }
            RosterFilterMode.ALL -> baseList
        }
        filtered.sortedWith(
            compareByDescending<CatGroup> { it.id in snapshot.unlockedCatIds }
                .thenBy { it.id }
        )
    }

    val unitPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val previewMetrics = remember(previewBundle?.key) {
        previewBundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
    }

    val inspectedIsUnlocked = inspectedCatId in snapshot.unlockedCatIds
    val inspectedLevel = snapshot.getUnitLevel(inspectedCatId)
    val upgradeCostXp = FormationRules.getUpgradeXpCost(inspectedLevel)
    val canUpgradeInspected = inspectedIsUnlocked &&
        inspectedLevel < FormationRules.MAX_UNIT_LEVEL &&
        snapshot.totalXp >= upgradeCostXp

    val formattedTotalXp = remember(snapshot.totalXp) {
        NumberFormat.getNumberInstance(Locale.US).format(snapshot.totalXp)
    }

    // Kiểm tra unit đang xem đã nằm trong ô đang chọn chưa
    val isAlreadyInSelectedSlot = when (selectedTargetType) {
        SelectedFormationTarget.HERO_SLOT -> {
            val slot = snapshot.heroSlots.getOrNull(selectedTargetIndex)
            slot != null && slot.catId == inspectedCatId && slot.formIndex == inspectedFormIndex
        }
        SelectedFormationTarget.CAT_SLOT -> {
            val slot = snapshot.catSlots.getOrNull(selectedTargetIndex)
            slot != null && slot.catId == inspectedCatId && slot.formIndex == inspectedFormIndex
        }
    }

    val selectedSlotCanUnequip = selectedTargetType == SelectedFormationTarget.HERO_SLOT &&
        selectedTargetIndex > 0 &&
        (snapshot.heroSlots.getOrNull(selectedTargetIndex)?.catId ?: -1) >= 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1F2B38))
    ) {
        // 1. Hình nền Map The Battle Cats
        val bg = formationBg
        if (bg != null) {
            Image(
                bitmap = bg,
                contentDescription = "Formation Map Background",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Lớp phủ tối nhẹ giúp chữ viền đen & các ô đội hình nổi bật rõ nét
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x990D131C),
                        0.5f to Color(0x66101824),
                        1.0f to Color(0xB80A0F17)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 2. Thanh Top Bar: Quay lại | Tiêu đề | Ví XP | Âm thanh | Home
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TbcActionPillButton(
                        text = "◀ QUAY LẠI",
                        bgColor = Color(0xFFE65100),
                        borderColor = TbcPalette.Ink,
                        onClick = {
                            LobbyMediaManager.playButtonClick(context)
                            onBack()
                        }
                    )

                    TbcOutlinedText(
                        text = "FORMATION • ĐỘI HÌNH",
                        fontSize = 16.sp,
                        fillColor = TbcPalette.GoldTop,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 3.dp
                    )
                }

                // Hiển thị tổng XP hiện có của người chơi
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xD91A1205))
                            .border(2.dp, Color(0xFFFFD54F), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TbcOutlinedText(
                                text = "XP",
                                fontSize = 13.sp,
                                fillColor = Color(0xFFFFEA00),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.6.dp
                            )
                            TbcOutlinedText(
                                text = formattedTotalXp,
                                fontSize = 14.5.sp,
                                fillColor = Color.White,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.6.dp
                            )
                        }
                    }

                    TbcActionPillButton(
                        text = if (isMuted) "🔇 TẮT" else "🔊 BẬT",
                        bgColor = Color(0xFF2E3B4E),
                        borderColor = TbcPalette.Ink,
                        onClick = {
                            LobbyMediaManager.playButtonClick(context)
                            onToggleMute()
                        }
                    )

                    TbcActionPillButton(
                        text = "⌂ LOBBY",
                        bgColor = Color(0xFF1565C0),
                        borderColor = TbcPalette.Ink,
                        onClick = {
                            LobbyMediaManager.playButtonClick(context)
                            onHome()
                        }
                    )
                }
            }

            // 3. Nội dung chính 2 cột: [Trái: Preview + 3 Ô Nhân Vật + 5 Slot Mèo] | [Phải: Kho Unit]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // CỘT TRÁI: Sân khấu Preview + 3 Ô Nhân Vật + 5 Slot Mèo
                Column(
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    // Khung Preview Animation & Nâng cấp XP
                    Surface(
                        color = Color(0xCC111926),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(2.dp, Color(0xFF4FC3F7)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Sân khấu nhỏ vẽ animation của unit đang xem
                            Box(
                                modifier = Modifier
                                    .weight(0.46f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color(0xFF23395B),
                                            0.72f to Color(0xFF406E8E),
                                            0.73f to Color(0xFF3E7B27),
                                            1.0f to Color(0xFF254D17)
                                        )
                                    )
                                    .border(1.5.dp, TbcPalette.Ink, RoundedCornerShape(9.dp))
                                    .clickable {
                                        LobbyMediaManager.playButtonClick(context)
                                        previewAnimMode = when (previewAnimMode) {
                                            PreviewAnimMode.IDLE -> PreviewAnimMode.WALK
                                            PreviewAnimMode.WALK -> PreviewAnimMode.ATTACK
                                            PreviewAnimMode.ATTACK -> PreviewAnimMode.IDLE
                                        }
                                    }
                            ) {
                                val bundle = previewBundle
                                val metrics = previewMetrics
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    if (bundle != null && metrics != null) {
                                        val anim = bundle.animations[previewAnimMode.animType]
                                            ?: bundle.animations[AnimType.IDLE]
                                            ?: bundle.animations.values.firstOrNull()
                                        val totalF = (anim?.totalFrames ?: 1).coerceAtLeast(1)
                                        val frame = previewAnimFrame % totalF

                                        val bodyH = metrics.bodyBounds.height().coerceAtLeast(60f)
                                        val bodyW = metrics.bodyBounds.width().coerceAtLeast(60f)
                                        val fitScale = minOf(
                                            (size.height * 0.62f) / bodyH,
                                            (size.width * 0.68f) / bodyW
                                        ).coerceIn(0.28f * density.density, 1.35f * density.density)

                                        val groundY = size.height * 0.80f
                                        val centerX = size.width * 0.50f
                                        val originX = centerX + metrics.anchorOffsetX * fitScale
                                        val originY = groundY - metrics.bodyBounds.bottom * fitScale

                                        drawIntoCanvas { composeCanvas ->
                                            UnitAnimRenderer.drawUnitFrame(
                                                canvas = composeCanvas.nativeCanvas,
                                                bundle = bundle,
                                                anim = anim,
                                                frame = frame,
                                                originX = originX,
                                                originY = originY,
                                                renderScale = fitScale,
                                                flipHorizontal = true,
                                                paint = unitPaint
                                            )
                                        }
                                    }
                                }

                                // Nhãn trạng thái animation góc dưới
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 4.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xB3000000))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    TbcOutlinedText(
                                        text = "↻ ${previewAnimMode.label}",
                                        fontSize = 9.sp,
                                        fillColor = Color(0xFF80D8FF),
                                        outlineColor = TbcPalette.Ink,
                                        strokeWidthDp = 2.dp
                                    )
                                }
                            }

                            // Thông tin chỉ số, đổi Form, Lắp vào đội hình & Nâng cấp XP
                            Column(
                                modifier = Modifier
                                    .weight(0.54f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color(0xFF37474F))
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        ) {
                                            TbcOutlinedText(
                                                text = resolveUnitRarityLabel(inspectedCatId, inspectedFormIndex),
                                                fontSize = 8.5.sp,
                                                fillColor = TbcPalette.GoldTop,
                                                outlineColor = TbcPalette.Ink,
                                                strokeWidthDp = 1.8.dp
                                            )
                                        }

                                        TbcOutlinedText(
                                            text = if (inspectedIsUnlocked) {
                                                "Lv.$inspectedLevel / ${FormationRules.MAX_UNIT_LEVEL}"
                                            } else {
                                                "CHƯA MỞ KHÓA"
                                            },
                                            fontSize = 11.sp,
                                            fillColor = if (inspectedIsUnlocked) Color(0xFF69F0AE) else Color(0xFFFF8A80),
                                            outlineColor = TbcPalette.Ink,
                                            strokeWidthDp = 2.2.dp
                                        )
                                    }

                                    TbcOutlinedText(
                                        text = resolveUnitName(inspectedCatId, inspectedFormIndex),
                                        fontSize = 14.sp,
                                        fillColor = Color.White,
                                        outlineColor = TbcPalette.Ink,
                                        strokeWidthDp = 2.6.dp,
                                        textAlign = TextAlign.Start
                                    )

                                    val bonusPercent = ((FormationRules.getLevelStatMultiplier(inspectedLevel) - 1f) * 100f).roundToInt()
                                    TbcOutlinedText(
                                        text = "Cộng hưởng chỉ số: +$bonusPercent% HP & ATK",
                                        fontSize = 10.sp,
                                        fillColor = Color(0xFFB3E5FC),
                                        outlineColor = TbcPalette.Ink,
                                        strokeWidthDp = 2.dp,
                                        textAlign = TextAlign.Start
                                    )

                                    // Bộ chọn Form (nếu unit có nhiều Form)
                                    val availableForms = catGroupMap[inspectedCatId]?.forms?.size ?: 1
                                    if (availableForms > 1) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(top = 2.dp)
                                        ) {
                                            for (fIdx in 0 until minOf(availableForms, 3)) {
                                                val isFormActive = inspectedFormIndex == fIdx
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(if (isFormActive) Color(0xFFFFA000) else Color(0xFF263238))
                                                        .border(1.dp, TbcPalette.Ink, RoundedCornerShape(5.dp))
                                                        .clickable {
                                                            LobbyMediaManager.playButtonClick(context)
                                                            inspectedFormIndex = fIdx
                                                            // Nếu unit này đang nằm ở ô đang chọn thì cập nhật luôn Form cho ô đó
                                                            if (inspectedIsUnlocked) {
                                                                if (selectedTargetType == SelectedFormationTarget.HERO_SLOT) {
                                                                    val cur = snapshot.heroSlots.getOrNull(selectedTargetIndex)
                                                                    if (cur != null && cur.catId == inspectedCatId) {
                                                                        snapshot = repository.setHeroSlot(
                                                                            selectedTargetIndex,
                                                                            inspectedCatId,
                                                                            fIdx,
                                                                            catGroups
                                                                        )
                                                                    }
                                                                } else {
                                                                    val cur = snapshot.catSlots.getOrNull(selectedTargetIndex)
                                                                    if (cur != null && cur.catId == inspectedCatId) {
                                                                        snapshot = repository.setCatSlot(
                                                                            selectedTargetIndex,
                                                                            inspectedCatId,
                                                                            fIdx,
                                                                            catGroups
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    TbcOutlinedText(
                                                        text = "Form ${fIdx + 1}",
                                                        fontSize = 9.sp,
                                                        fillColor = Color.White,
                                                        outlineColor = TbcPalette.Ink,
                                                        strokeWidthDp = 1.8.dp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Hàng nút hành động: Lắp vào ô đang chọn + Nâng cấp XP
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        val targetLabel = if (selectedTargetType == SelectedFormationTarget.HERO_SLOT) {
                                            "NHÂN VẬT ${selectedTargetIndex + 1}"
                                        } else {
                                            "SLOT MÈO ${selectedTargetIndex + 1}"
                                        }

                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(
                                                    when {
                                                        !inspectedIsUnlocked -> Color(0xFF455A64)
                                                        isAlreadyInSelectedSlot -> Color(0xFF2E7D32)
                                                        else -> Color(0xFF0288D1)
                                                    }
                                                )
                                                .border(1.5.dp, TbcPalette.Ink, RoundedCornerShape(7.dp))
                                                .clickable(enabled = inspectedIsUnlocked && !isAlreadyInSelectedSlot) {
                                                    LobbyMediaManager.playButtonClick(context)
                                                    snapshot = if (selectedTargetType == SelectedFormationTarget.HERO_SLOT) {
                                                        repository.setHeroSlot(
                                                            slotIndex = selectedTargetIndex,
                                                            catId = inspectedCatId,
                                                            formIndex = inspectedFormIndex,
                                                            allCatGroups = catGroups
                                                        )
                                                    } else {
                                                        repository.setCatSlot(
                                                            slotIndex = selectedTargetIndex,
                                                            catId = inspectedCatId,
                                                            formIndex = inspectedFormIndex,
                                                            allCatGroups = catGroups
                                                        )
                                                    }
                                                }
                                                .padding(vertical = 5.dp, horizontal = 4.dp)
                                        ) {
                                            TbcOutlinedText(
                                                text = when {
                                                    !inspectedIsUnlocked -> "CHƯA MỞ KHÓA"
                                                    isAlreadyInSelectedSlot -> "✓ ĐANG Ở $targetLabel"
                                                    else -> "LẮP VÀO $targetLabel"
                                                },
                                                fontSize = 9.5.sp,
                                                fillColor = Color.White,
                                                outlineColor = TbcPalette.Ink,
                                                strokeWidthDp = 2.dp
                                            )
                                        }

                                        if (selectedSlotCanUnequip) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .background(Color(0xFFC62828))
                                                    .border(1.5.dp, TbcPalette.Ink, RoundedCornerShape(7.dp))
                                                    .clickable {
                                                        LobbyMediaManager.playButtonClick(context)
                                                        snapshot = repository.setHeroSlot(
                                                            slotIndex = selectedTargetIndex,
                                                            catId = -1,
                                                            formIndex = 0,
                                                            allCatGroups = catGroups
                                                        )
                                                    }
                                                    .padding(vertical = 5.dp, horizontal = 8.dp)
                                            ) {
                                                TbcOutlinedText(
                                                    text = "GỠ",
                                                    fontSize = 9.5.sp,
                                                    fillColor = Color.White,
                                                    outlineColor = TbcPalette.Ink,
                                                    strokeWidthDp = 2.dp
                                                )
                                            }
                                        }
                                    }

                                    // Nút Nâng cấp bằng XP
                                    val formattedCost = NumberFormat.getNumberInstance(Locale.US).format(upgradeCostXp)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(
                                                when {
                                                    !inspectedIsUnlocked -> Color(0xFF37474F)
                                                    inspectedLevel >= FormationRules.MAX_UNIT_LEVEL -> Color(0xFF5D4037)
                                                    canUpgradeInspected -> Color(0xFFF57C00)
                                                    else -> Color(0xFF4E342E)
                                                }
                                            )
                                            .border(1.5.dp, TbcPalette.Ink, RoundedCornerShape(7.dp))
                                            .clickable(enabled = canUpgradeInspected) {
                                                LobbyMediaManager.playButtonClick(context)
                                                snapshot = repository.upgradeUnitWithXp(
                                                    catId = inspectedCatId,
                                                    allCatGroups = catGroups
                                                )
                                            }
                                            .padding(vertical = 5.dp, horizontal = 6.dp)
                                    ) {
                                        TbcOutlinedText(
                                            text = when {
                                                !inspectedIsUnlocked -> "CẦN MỞ KHÓA ĐỂ NÂNG CẤP"
                                                inspectedLevel >= FormationRules.MAX_UNIT_LEVEL -> "ĐÃ ĐẠT CẤP TỐI ĐA (Lv.30)"
                                                else -> "▲ NÂNG CẤP Lv.${inspectedLevel + 1} • $formattedCost XP"
                                            },
                                            fontSize = 10.sp,
                                            fillColor = if (canUpgradeInspected) Color(0xFFFFEA00) else Color(0xFFB0BEC5),
                                            outlineColor = TbcPalette.Ink,
                                            strokeWidthDp = 2.1.dp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // KHU VỰC 1: 3 Ô NHÂN VẬT (HERO SQUAD)
                    Surface(
                        color = Color(0xCC18120B),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.8.dp, Color(0xFFFFCA28)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TbcOutlinedText(
                                    text = "★ 3 Ô NHÂN VẬT (ĐỘI TRƯỞNG & HỖ TRỢ)",
                                    fontSize = 10.5.sp,
                                    fillColor = Color(0xFFFFD54F),
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 2.2.dp
                                )
                                TbcOutlinedText(
                                    text = "Ô 1 điều khiển chính • Ô 2-3 đồng hành",
                                    fontSize = 9.sp,
                                    fillColor = Color(0xFFFFE082),
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 1.8.dp
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                snapshot.heroSlots.forEach { heroSlot ->
                                    val isSelected = selectedTargetType == SelectedFormationTarget.HERO_SLOT &&
                                        selectedTargetIndex == heroSlot.slotIndex
                                    val roleBadge = when (heroSlot.slotIndex) {
                                        0 -> "ĐỘI TRƯỞNG"
                                        1 -> "HỖ TRỢ 1"
                                        else -> "HỖ TRỢ 2"
                                    }
                                    val icon = if (heroSlot.catId >= 0) {
                                        iconCache["${heroSlot.catId}_${heroSlot.formIndex}"]
                                            ?: iconCache["${heroSlot.catId}_0"]
                                    } else {
                                        null
                                    }

                                    FormationSlotCard(
                                        modifier = Modifier.weight(1f),
                                        badgeText = roleBadge,
                                        unitName = resolveUnitName(heroSlot.catId, heroSlot.formIndex),
                                        level = if (heroSlot.catId >= 0) snapshot.getUnitLevel(heroSlot.catId) else 0,
                                        icon = icon,
                                        isEmpty = heroSlot.catId < 0,
                                        isSelected = isSelected,
                                        accentBorderColor = if (heroSlot.slotIndex == 0) Color(0xFFFFD600) else Color(0xFF4FC3F7),
                                        onClick = {
                                            LobbyMediaManager.playButtonClick(context)
                                            selectedTargetType = SelectedFormationTarget.HERO_SLOT
                                            selectedTargetIndex = heroSlot.slotIndex
                                            if (heroSlot.catId >= 0) {
                                                inspectedCatId = heroSlot.catId
                                                inspectedFormIndex = heroSlot.formIndex
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // KHU VỰC 2: 5 SLOT MÈO RA TRẬN (CAT LINEUP)
                    Surface(
                        color = Color(0xCC0D1824),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.8.dp, Color(0xFF4DD0E1)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TbcOutlinedText(
                                    text = "🐾 5 SLOT MÈO TRIỆU HỒI TRONG TRẬN",
                                    fontSize = 10.5.sp,
                                    fillColor = Color(0xFF80DEEA),
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 2.2.dp
                                )
                                TbcOutlinedText(
                                    text = "Chạm ô để chọn & đổi mèo",
                                    fontSize = 9.sp,
                                    fillColor = Color(0xFFB2EBF2),
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 1.8.dp
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                snapshot.catSlots.forEach { catSlot ->
                                    val isSelected = selectedTargetType == SelectedFormationTarget.CAT_SLOT &&
                                        selectedTargetIndex == catSlot.slotIndex
                                    val icon = iconCache["${catSlot.catId}_${catSlot.formIndex}"]
                                        ?: iconCache["${catSlot.catId}_0"]

                                    FormationSlotCard(
                                        modifier = Modifier.weight(1f),
                                        badgeText = "SLOT ${catSlot.slotIndex + 1}",
                                        unitName = resolveUnitName(catSlot.catId, catSlot.formIndex),
                                        level = snapshot.getUnitLevel(catSlot.catId),
                                        icon = icon,
                                        isEmpty = catSlot.catId < 0,
                                        isSelected = isSelected,
                                        accentBorderColor = Color(0xFF26C6DA),
                                        compact = true,
                                        onClick = {
                                            LobbyMediaManager.playButtonClick(context)
                                            selectedTargetType = SelectedFormationTarget.CAT_SLOT
                                            selectedTargetIndex = catSlot.slotIndex
                                            if (catSlot.catId >= 0) {
                                                inspectedCatId = catSlot.catId
                                                inspectedFormIndex = catSlot.formIndex
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // CỘT PHẢI: Kho Nhân Vật & Mèo
                Surface(
                    color = Color(0xCC101722),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(2.dp, Color(0xFF90A4AE)),
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TbcOutlinedText(
                                text = "KHO UNIT (${snapshot.unlockedCatIds.size})",
                                fontSize = 12.sp,
                                fillColor = Color.White,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.4.dp
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                RosterFilterMode.entries.forEach { mode ->
                                    val active = filterMode == mode
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (active) Color(0xFFEF6C00) else Color(0xFF263238))
                                            .border(1.2.dp, TbcPalette.Ink, RoundedCornerShape(6.dp))
                                            .clickable {
                                                LobbyMediaManager.playButtonClick(context)
                                                filterMode = mode
                                            }
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        TbcOutlinedText(
                                            text = mode.label,
                                            fontSize = 9.5.sp,
                                            fillColor = Color.White,
                                            outlineColor = TbcPalette.Ink,
                                            strokeWidthDp = 2.dp
                                        )
                                    }
                                }
                            }
                        }

                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 86.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            items(filteredRoster, key = { it.id }) { group ->
                                val isUnlocked = group.id in snapshot.unlockedCatIds
                                val defaultForm = if (group.id == FormationRules.DEFAULT_BAHAMUT_ID) {
                                    FormationRules.DEFAULT_BAHAMUT_FORM
                                } else {
                                    0
                                }
                                val isInspected = inspectedCatId == group.id
                                val isEquippedHero = snapshot.heroSlots.any { it.catId == group.id }
                                val isEquippedCat = snapshot.catSlots.any { it.catId == group.id }

                                LaunchedEffect(group.id, defaultForm) {
                                    ensureUnitIcon(group.id, defaultForm)
                                }

                                val icon = iconCache["${group.id}_$defaultForm"]
                                    ?: iconCache["${group.id}_0"]
                                val lv = snapshot.getUnitLevel(group.id)

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            when {
                                                isInspected -> Color(0xE633260D)
                                                isUnlocked -> Color(0xD91D2A3A)
                                                else -> Color(0xB312161D)
                                            }
                                        )
                                        .border(
                                            width = if (isInspected) 2.dp else 1.2.dp,
                                            color = when {
                                                isInspected -> Color(0xFFFFD600)
                                                isEquippedHero -> Color(0xFFFFB300)
                                                isEquippedCat -> Color(0xFF26C6DA)
                                                isUnlocked -> Color(0xFF546E7A)
                                                else -> Color(0xFF263238)
                                            },
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            LobbyMediaManager.playButtonClick(context)
                                            inspectedCatId = group.id
                                            inspectedFormIndex = defaultForm
                                        }
                                        .padding(5.dp)
                                        .alpha(if (isUnlocked) 1f else 0.52f)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TbcOutlinedText(
                                                text = if (isUnlocked) "Lv.$lv" else "🔒",
                                                fontSize = 8.5.sp,
                                                fillColor = if (isUnlocked) Color(0xFF69F0AE) else Color(0xFFFF8A80),
                                                outlineColor = TbcPalette.Ink,
                                                strokeWidthDp = 1.8.dp
                                            )

                                            if (isEquippedHero || isEquippedCat) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(
                                                            if (isEquippedHero) Color(0xFFFF8F00) else Color(0xFF00838F)
                                                        )
                                                        .padding(horizontal = 3.dp, vertical = 0.5.dp)
                                                ) {
                                                    TbcOutlinedText(
                                                        text = if (isEquippedHero) "HERO" else "CAT",
                                                        fontSize = 7.5.sp,
                                                        fillColor = Color.White,
                                                        outlineColor = TbcPalette.Ink,
                                                        strokeWidthDp = 1.5.dp
                                                    )
                                                }
                                            }
                                        }

                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(width = 58.dp, height = 42.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(Color(0x55000000))
                                        ) {
                                            if (icon != null) {
                                                Image(
                                                    bitmap = icon,
                                                    contentDescription = resolveUnitName(group.id, defaultForm),
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                TbcOutlinedText(
                                                    text = "#${group.id}",
                                                    fontSize = 11.sp,
                                                    fillColor = Color.White,
                                                    outlineColor = TbcPalette.Ink,
                                                    strokeWidthDp = 2.dp
                                                )
                                            }
                                        }

                                        TbcOutlinedText(
                                            text = resolveUnitName(group.id, defaultForm),
                                            fontSize = 8.5.sp,
                                            fillColor = Color.White,
                                            outlineColor = TbcPalette.Ink,
                                            strokeWidthDp = 1.8.dp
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
private fun FormationSlotCard(
    modifier: Modifier = Modifier,
    badgeText: String,
    unitName: String,
    level: Int,
    icon: ImageBitmap?,
    isEmpty: Boolean,
    isSelected: Boolean,
    accentBorderColor: Color,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (isSelected) Color(0xE636280B) else Color(0xCC17212E)
            )
            .border(
                width = if (isSelected) 2.2.dp else 1.4.dp,
                color = if (isSelected) Color(0xFFFFEA00) else accentBorderColor,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = if (compact) 4.dp else 5.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TbcOutlinedText(
                    text = badgeText,
                    fontSize = if (compact) 7.5.sp else 8.sp,
                    fillColor = accentBorderColor,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 1.7.dp
                )
                if (!isEmpty && level > 0) {
                    TbcOutlinedText(
                        text = "Lv.$level",
                        fontSize = if (compact) 7.5.sp else 8.sp,
                        fillColor = Color(0xFF69F0AE),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 1.7.dp
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 34.dp else 40.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0x55000000))
            ) {
                if (isEmpty) {
                    TbcOutlinedText(
                        text = "+ TRỐNG",
                        fontSize = 9.sp,
                        fillColor = Color(0xFF90A4AE),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 1.8.dp
                    )
                } else if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = unitName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    TbcOutlinedText(
                        text = "UNIT",
                        fontSize = 9.sp,
                        fillColor = Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 1.8.dp
                    )
                }
            }

            TbcOutlinedText(
                text = if (isEmpty) "Chưa gắn" else unitName,
                fontSize = if (compact) 8.sp else 8.5.sp,
                fillColor = if (isEmpty) Color(0xFFB0BEC5) else Color.White,
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 1.8.dp
            )
        }
    }
}

@Composable
private fun TbcActionPillButton(
    text: String,
    bgColor: Color,
    borderColor: Color,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bgColor)
            .border(2.dp, borderColor, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        TbcOutlinedText(
            text = text,
            fontSize = 11.5.sp,
            fillColor = Color.White,
            outlineColor = TbcPalette.Ink,
            strokeWidthDp = 2.4.dp
        )
    }
}

/**
 * Quét hình nền map The Battle Cats cho giao diện Formation:
 * 1. assets/formation/bg/
 * 2. assets/bg/ hoặc assets/battle/bg/
 * 3. assets/lobby/bg/
 */
private fun loadFormationBackground(context: Context): ImageBitmap? {
    val imageExts = setOf("png", "jpg", "jpeg", "webp")
    val searchDirs = listOf("formation/bg", "formation", "bg", "battle/bg", "lobby/bg")

    for (dir in searchDirs) {
        val files = runCatching { context.assets.list(dir)?.toList() }.getOrNull().orEmpty()
        val matched = files
            .filter { fn ->
                val ext = fn.substringAfterLast('.', "").lowercase(Locale.US)
                ext in imageExts
            }
            .sorted()
            .firstOrNull()

        if (matched != null) {
            val path = if (dir.isEmpty()) matched else "$dir/$matched"
            val bmp = runCatching {
                context.assets.open(path).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bmp != null) return bmp.asImageBitmap()
        }
    }
    return null
}

/**
 * Tải icon unit từ assets/icons/ hoặc tự render frame 0 từ AnimPackLoader nếu không có file icon rời
 */
private fun loadUnitThumbnailBitmap(
    context: Context,
    animLoader: AnimPackLoader?,
    catId: Int,
    formIndex: Int
): ImageBitmap? {
    val idPad = catId.toString().padStart(3, '0')
    val formPad = formIndex.toString().padStart(2, '0')
    val formCode = when (formIndex) {
        0 -> "f"
        1 -> "c"
        2 -> "s"
        else -> "u"
    }

    val candidates = listOf(
        "icons/uni${idPad}_${formCode}00.png",
        "icons/uni${idPad}_f${formPad}.png",
        "icons/uni${idPad}_c${formPad}.png",
        "icons/${idPad}_${formIndex}.png",
        "icons/cat_${idPad}_${formIndex}.png",
        "icons/uni${idPad}_f00.png"
    )

    for (path in candidates) {
        val bmp = runCatching {
            context.assets.open(path).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
        if (bmp != null) return bmp.asImageBitmap()
    }

    // Dự phòng: Render trực tiếp frame 0 từ bundle animation của unit
    val bundle = animLoader?.loadCatAnim(catId, formIndex)
        ?: animLoader?.loadCatAnim(catId, 0)
        ?: return null

    return runCatching {
        val metrics = UnitAnimRenderer.measureCanonicalMetrics(bundle)
        val idleAnim = bundle.animations[AnimType.IDLE]
            ?: bundle.animations[AnimType.WALK]
            ?: bundle.animations.values.firstOrNull()

        val outW = 128
        val outH = 96
        val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val bodyW = metrics.bodyBounds.width().coerceAtLeast(48f)
        val bodyH = metrics.bodyBounds.height().coerceAtLeast(48f)
        val scale = minOf((outW * 0.78f) / bodyW, (outH * 0.78f) / bodyH).coerceIn(0.15f, 1.5f)

        val originX = outW * 0.5f + metrics.anchorOffsetX * scale
        val originY = outH * 0.86f - metrics.bodyBounds.bottom * scale

        UnitAnimRenderer.drawUnitFrame(
            canvas = canvas,
            bundle = bundle,
            anim = idleAnim,
            frame = 0f,
            originX = originX,
            originY = originY,
            renderScale = scale,
            flipHorizontal = true,
            paint = paint
        )
        bitmap.asImageBitmap()
    }.getOrNull()
}
