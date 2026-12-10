package com.hina.tbcbook.ui.formation

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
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
import com.hina.tbcbook.ui.story.StoryUnitStatsResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

private enum class StorageRarityTab(val rarityCode: Int, val label: String) {
    NORMAL(0, "Normal"),
    SPECIAL(1, "Special"),
    RARE(2, "Rare"),
    SUPER_RARE(3, "Super Rare"),
    UBER_RARE(4, "Uber Rare"),
    LEGEND_RARE(5, "Legend Rare")
}

private data class DraggingCatState(
    val catId: Int,
    val formIndex: Int,
    val fromCatSlotIndex: Int, // >= 0 nếu kéo từ 5 slot mèo, -1 nếu kéo từ Kho
    val rootOffset: Offset
)

@Composable
fun FormationScreen(
    catGroups: List<CatGroup>,
    animLoader: AnimPackLoader?,
    iconLoader: IconPackLoader? = null,
    wikiIconLoader: WikiIconLoader? = null,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onConfirmProceed: (() -> Unit)? = null,
    playerUsername: String = ""
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val repository = remember(context) { FormationRepository(context) }

    val resolvedUsername = remember(context, playerUsername) {
        StoryUnitStatsResolver.resolvePlayerDisplayName(context, playerUsername)
    }

    // Lưu bản gốc ban đầu để nút X hoàn tác mọi chỉnh sửa trong phiên hiện tại
    val initialSnapshot = remember(catGroups) { repository.loadSnapshot(catGroups) }
    var snapshot by remember(catGroups) { mutableStateOf(initialSnapshot) }

    // Trạng thái 3 Ô Nhân Vật đứng phía trên
    var selectedHeroSlotIndex by remember { mutableIntStateOf(-1) }
    val isHeroPickerOpen = selectedHeroSlotIndex >= 0

    // Trạng thái Kho Mèo phía dưới
    var activeTab by remember { mutableStateOf(StorageRarityTab.NORMAL) }
    var pendingUnlockCatId by remember { mutableStateOf<Int?>(null) }
    var inspectedUnit by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    // Trạng thái Kéo & Thả (Drag & Drop)
    var dragState by remember { mutableStateOf<DraggingCatState?>(null) }
    val catSlotBoundsInRoot = remember { mutableStateMapOf<Int, Rect>() }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(1700L)
            toastMessage = null
        }
    }

    // Hình nền sân khấu Formation
    var formationBg by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        formationBg = withContext(Dispatchers.IO) {
            loadFormationStageBackground(context)
        }
    }

    // Bộ nhớ đệm icon trần trụi cho các unit
    val iconCache = remember { mutableStateMapOf<String, ImageBitmap>() }
    suspend fun ensureUnitIcon(catId: Int, formIndex: Int) {
        if (catId < 0) return
        val key = "${catId}_$formIndex"
        if (iconCache.containsKey(key)) return
        val bmp = withContext(Dispatchers.IO) {
            StoryUnitStatsResolver.loadUnitIconBitmap(
                context = context,
                iconLoader = iconLoader,
                animLoader = animLoader,
                catId = catId,
                formIndex = formIndex
            )
        }
        if (bmp != null) {
            iconCache[key] = bmp
        }
    }

    // Nạp trước icon cho 3 ô đứng, 5 slot mèo và pool nhân vật đứng
    val selectableHeroPool = remember(snapshot.unlockedCatIds, catGroups) {
        FormationRules.resolveSelectableHeroPool(snapshot.unlockedCatIds, catGroups)
    }

    LaunchedEffect(snapshot, selectableHeroPool) {
        snapshot.heroSlots.filter { it.isOccupied }.forEach { ensureUnitIcon(it.catId, it.formIndex) }
        snapshot.catSlots.filter { it.isOccupied }.forEach { ensureUnitIcon(it.catId, it.formIndex) }
        selectableHeroPool.forEach { (id, form) -> ensureUnitIcon(id, form) }
    }

    // Nạp animation WALK cho tất cả nhân vật đứng đang có mặt trong 3 ô phía trên
    val heroWalkBundles = remember { mutableStateMapOf<String, UnitAnimBundle>() }
    LaunchedEffect(snapshot.heroSlots, animLoader) {
        if (animLoader == null) return@LaunchedEffect
        for (slot in snapshot.heroSlots) {
            if (!slot.isOccupied) continue
            val key = "${slot.catId}_${slot.formIndex}"
            if (!heroWalkBundles.containsKey(key)) {
                val bundle = withContext(Dispatchers.IO) {
                    animLoader.loadCatAnim(slot.catId, slot.formIndex)
                        ?: animLoader.loadCatAnim(slot.catId, 0)
                }
                if (bundle != null) {
                    heroWalkBundles[key] = bundle
                }
            }
        }
    }

    // Đồng hồ frame chạy animation Walk liên tục cho nhân vật đứng ở 3 ô phía trên
    var heroWalkFrame by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    heroWalkFrame += dt * 30f
                }
                lastNanos = now
            }
        }
    }

    // Danh sách mèo hiển thị trong Kho theo từng Tab
    val storageUnits = remember(catGroups, activeTab, snapshot.unlockedCatIds) {
        val baseGroups = if (catGroups.isNotEmpty()) {
            catGroups
        } else {
            // Dự phòng nếu TSV chưa kịp tải
            (0..5).map { id ->
                val st = StoryUnitStatsResolver.resolveCatLevel1Stats(emptyList(), id, 0)
                CatGroup(
                    id = id,
                    rarity = 0,
                    forms = listOf(
                        com.hina.tbcbook.core.stats.CatForm(
                            id = id,
                            formIndex = 0,
                            name = st.displayName,
                            rarity = 0,
                            curveId = 0,
                            curve = st.growthCurve,
                            baseHp = st.maxHp,
                            hits = st.hits,
                            speed = st.moveSpeed,
                            range = st.attackRange,
                            knockbacks = st.knockbacks,
                            baseCostCh1 = st.summonCost,
                            baseCooldownFrames = (st.cooldownSeconds * 30f).toInt(),
                            backswingFrames = 0,
                            tbaFrames = st.tbaFrames,
                            baseAttackFrequency = st.tbaFrames
                        )
                    )
                )
            }
        }

        val visibleInTab = baseGroups.filter { grp ->
            grp.rarity == activeTab.rarityCode &&
                FormationRules.shouldShowInCatStorage(grp, snapshot.unlockedCatIds, baseGroups)
        }

        if (activeTab == StorageRarityTab.NORMAL) {
            FormationRules.sortNormalCatsWithBirdFirst(visibleInTab, snapshot.unlockedCatIds)
        } else {
            visibleInTab.sortedBy { it.id }
        }
    }

    LaunchedEffect(storageUnits) {
        storageUnits.take(72).forEach { grp ->
            ensureUnitIcon(grp.id, 0)
        }
    }

    fun resolveUnitName(catId: Int, formIndex: Int): String {
        if (catId < 0) return "Trống"
        val grp = catGroups.firstOrNull { it.id == catId }
        val form = grp?.forms?.getOrNull(formIndex) ?: grp?.forms?.firstOrNull()
        if (form != null && form.name.isNotBlank()) return form.name
        return when (catId) {
            FormationRules.DEFAULT_BAHAMUT_ID -> "Crazed Bahamut Cat"
            FormationRules.TUTORIAL_REWARD_EVA02_ID, 415 -> "Eva Unit-02"
            FormationRules.BIRD_CAT_ID -> "Bird Cat"
            else -> StoryUnitStatsResolver.resolveCatLevel1Stats(catGroups, catId, formIndex).displayName
        }
    }

    // Nút X: Hoàn tác toàn bộ chỉnh sửa về trạng thái ban đầu và thoát
    fun cancelAndRevertChanges() {
        LobbyMediaManager.playButtonClick(context)
        initialSnapshot.heroSlots.forEach { slot ->
            if (repository.loadSnapshot(catGroups).isHeroSlotUnlocked(slot.slotIndex)) {
                repository.setHeroSlot(slot.slotIndex, slot.catId, slot.formIndex, catGroups)
            }
        }
        initialSnapshot.catSlots.forEach { slot ->
            if (slot.catId >= 0) {
                repository.setCatSlot(slot.slotIndex, slot.catId, slot.formIndex, catGroups)
            } else {
                repository.removeCatSlot(slot.slotIndex, catGroups)
            }
        }
        onBack()
    }

    // Nút Done: Lưu đội hình hiện tại và xác nhận
    fun confirmAndDone() {
        LobbyMediaManager.playEquipSfx(context)
        if (onConfirmProceed != null) {
            onConfirmProceed()
        } else {
            toastMessage = "Đã lưu đội hình!"
            onBack()
        }
    }

    BackHandler(enabled = true) {
        when {
            pendingUnlockCatId != null -> pendingUnlockCatId = null
            inspectedUnit != null -> inspectedUnit = null
            isHeroPickerOpen -> selectedHeroSlotIndex = -1
            else -> cancelAndRevertChanges()
        }
    }

    // Hiệu ứng zoom + trượt sang trái khi chạm vào ô đứng phía trên
    val heroStageZoom by animateFloatAsState(
        targetValue = if (isHeroPickerOpen) 0.88f else 1.0f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
        label = "heroStageZoom"
    )
    val heroStageShiftX by animateFloatAsState(
        targetValue = if (isHeroPickerOpen) with(density) { (-14).dp.toPx() } else 0f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
        label = "heroStageShiftX"
    )

    val formattedXp = remember(snapshot.totalXp) {
        NumberFormat.getNumberInstance(Locale.US).format(snapshot.totalXp)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A2533))
    ) {
        // Nền sân khấu Formation
        val bg = formationBg
        if (bg != null) {
            Image(
                bitmap = bg,
                contentDescription = "Formation Background",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x990C131D),
                        0.45f to Color(0x55121B28),
                        1.0f to Color(0xCC0B1018)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // =====================================================================
            // 1. THANH TOP BAR: Tiêu đề | XP | Âm thanh | Cặp nút Done / X
            // =====================================================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF80CBC4), Color(0xFF00897B), Color(0xFF004D40))
                                )
                            )
                            .border(2.2.dp, TbcPalette.Ink, RoundedCornerShape(9.dp))
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        TbcOutlinedText(
                            text = "FORMATION • ĐỘI HÌNH",
                            fontSize = 13.5.sp,
                            fillColor = Color.White,
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 2.8.dp
                        )
                    }

                    // Hiển thị tổng XP hiện có
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(0xE6221307))
                            .border(2.dp, TbcPalette.GoldMid, RoundedCornerShape(9.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            TbcOutlinedText(
                                text = "XP",
                                fontSize = 11.5.sp,
                                fillColor = TbcPalette.GoldTop,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.2.dp
                            )
                            TbcOutlinedText(
                                text = formattedXp,
                                fontSize = 12.5.sp,
                                fillColor = Color.White,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.2.dp
                            )
                        }
                    }
                }

                // Cụm phải: Âm thanh + Cặp nút Done / X
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FormationHeaderButton(
                        label = if (isMuted) "🔇" else "🔊",
                        bgTop = if (isMuted) Color(0xFF90A4AE) else Color(0xFF81D4FA),
                        bgBot = if (isMuted) Color(0xFF455A64) else Color(0xFF0288D1),
                        onClick = {
                            LobbyMediaManager.playButtonClick(context)
                            onToggleMute()
                        }
                    )

                    // Nút DONE (Lưu & xác nhận)
                    FormationHeaderButton(
                        label = "✓ DONE",
                        bgTop = Color(0xFF69F0AE),
                        bgBot = Color(0xFF00A859),
                        onClick = { confirmAndDone() }
                    )

                    // Nút X (Hủy chỉnh sửa & đóng)
                    FormationHeaderButton(
                        label = "✕",
                        bgTop = Color(0xFFFF7961),
                        bgBot = Color(0xFFC62828),
                        onClick = { cancelAndRevertChanges() }
                    )
                }
            }

            // =====================================================================
            // 2. KHU VỰC PHÍA TRÊN: 3 Ô NHÂN VẬT ĐỨNG + BẢNG CHỌN BÊN PHẢI
            // =====================================================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.45f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Sân khấu 3 Ô Nhân Vật đứng (zoom + trượt sang trái khi mở bảng chọn)
                Box(
                    modifier = Modifier
                        .weight(if (isHeroPickerOpen) 0.56f else 1.0f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = heroStageZoom
                            scaleY = heroStageZoom
                            translationX = heroStageShiftX
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color(0x66192A3E),
                                0.72f to Color(0x4429435C),
                                0.73f to Color(0x992D5A27),
                                1.0f to Color(0xCC1B3B18)
                            )
                        )
                        .border(2.dp, Color(0x88FFD54F), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        val orderedSlots = listOf(
                            snapshot.leftHeroSlot,
                            snapshot.centerHeroSlot,
                            snapshot.rightHeroSlot
                        )
                        orderedSlots.forEach { slot ->
                            val isUnlocked = snapshot.isHeroSlotUnlocked(slot.slotIndex)
                            val isSelected = selectedHeroSlotIndex == slot.slotIndex
                            val hasCharacter = slot.isOccupied
                            val bundleKey = "${slot.catId}_${slot.formIndex}"
                            val walkBundle = heroWalkBundles[bundleKey]

                            val roleCaption = when (slot.slotIndex) {
                                FormationRules.HERO_SLOT_LEFT ->
                                    if (isUnlocked) "HỖ TRỢ TRÁI" else "KHÓA (TUTORIAL)"
                                FormationRules.HERO_SLOT_CENTER -> resolvedUsername
                                else -> "KHÓA"
                            }

                            HeroStandPedestal(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                slot = slot,
                                isUnlocked = isUnlocked,
                                isSelectedWithCharacter = isSelected && hasCharacter,
                                isSelectedEmpty = isSelected && !hasCharacter,
                                caption = roleCaption,
                                isCenterCaptain = slot.slotIndex == FormationRules.HERO_SLOT_CENTER,
                                walkBundle = walkBundle,
                                walkFrame = heroWalkFrame,
                                onClick = {
                                    LobbyMediaManager.playButtonClick(context)
                                    if (!isUnlocked) {
                                        toastMessage = if (slot.slotIndex == FormationRules.HERO_SLOT_LEFT) {
                                            "Hoàn thành Tutorial để mở khóa ô Trái!"
                                        } else {
                                            "Ô bên phải hiện đang khóa!"
                                        }
                                    } else {
                                        selectedHeroSlotIndex = if (selectedHeroSlotIndex == slot.slotIndex) {
                                            -1
                                        } else {
                                            slot.slotIndex
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                // Bảng chọn nhân vật đứng mở bên phải (Bahamut Form 2 hoặc Eva 02)
                AnimatedVisibility(
                    visible = isHeroPickerOpen,
                    enter = fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it / 2 },
                    exit = fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { it / 2 },
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight()
                ) {
                    val targetSlot = snapshot.heroSlots.firstOrNull { it.slotIndex == selectedHeroSlotIndex }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xEB1A1008))
                            .border(2.4.dp, Color(0xFF00E676), RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val slotTitle = if (selectedHeroSlotIndex == FormationRules.HERO_SLOT_LEFT) {
                                "CHỌN HỖ TRỢ TRÁI"
                            } else {
                                "CHỌN ĐỘI TRƯỞNG"
                            }
                            TbcOutlinedText(
                                text = slotTitle,
                                fontSize = 12.sp,
                                fillColor = Color(0xFF69F0AE),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.4.dp
                            )

                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF37474F))
                                    .border(1.5.dp, TbcPalette.Ink, CircleShape)
                                    .clickable {
                                        LobbyMediaManager.playButtonClick(context)
                                        selectedHeroSlotIndex = -1
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "✕",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }

                        // Danh sách nhân vật đứng khả dụng: Bahamut Form 2 & Eva 02 (khi đã mở từ Tutorial)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
                        ) {
                            selectableHeroPool.forEach { (heroId, heroForm) ->
                                val isEquippedHere = targetSlot?.catId == heroId && targetSlot.formIndex == heroForm
                                val equippedElsewhere = snapshot.heroSlots.any {
                                    it.slotIndex != selectedHeroSlotIndex && it.catId == heroId
                                }
                                val heroIcon = iconCache["${heroId}_$heroForm"] ?: iconCache["${heroId}_0"]
                                val heroName = resolveUnitName(heroId, heroForm)
                                val lv1Stats = remember(catGroups, heroId, heroForm) {
                                    StoryUnitStatsResolver.resolveCatLevel1Stats(catGroups, heroId, heroForm)
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isEquippedHere) Color(0xFF1B5E20) else Color(0xFF263238)
                                        )
                                        .border(
                                            width = if (isEquippedHere) 2.2.dp else 1.4.dp,
                                            color = if (isEquippedHere) Color(0xFF00E676) else Color(0xFF546E7A),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            LobbyMediaManager.playEquipSfx(context)
                                            snapshot = repository.setHeroSlot(
                                                slotIndex = selectedHeroSlotIndex,
                                                catId = heroId,
                                                formIndex = heroForm,
                                                allCatGroups = catGroups
                                            )
                                        }
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Icon trần trụi không đóng khung
                                    Box(
                                        modifier = Modifier.size(44.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (heroIcon != null) {
                                            Image(
                                                bitmap = heroIcon,
                                                contentDescription = heroName,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                text = "#$heroId",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Black
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = heroName,
                                            color = Color.White,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Lv.1 • HP ${lv1Stats.maxHp} • ATK ${lv1Stats.primaryDamage}",
                                            color = Color(0xFFB2DFDB),
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Text(
                                        text = when {
                                            isEquippedHere -> "ĐANG ĐỨNG"
                                            equippedElsewhere -> "HOÁN ĐỔI"
                                            else -> "CHỌN"
                                        },
                                        color = if (isEquippedHere) Color(0xFF69F0AE) else TbcPalette.GoldTop,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }

                        // Nút gỡ nhân vật khỏi Ô Trái nếu đang chọn Ô Trái có người đứng
                        if (selectedHeroSlotIndex == FormationRules.HERO_SLOT_LEFT && (targetSlot?.isOccupied == true)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFB71C1C))
                                    .border(1.6.dp, TbcPalette.Ink, RoundedCornerShape(8.dp))
                                    .clickable {
                                        LobbyMediaManager.playButtonClick(context)
                                        snapshot = repository.clearLeftHeroSlot(catGroups)
                                    }
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                TbcOutlinedText(
                                    text = "GỠ NHÂN VẬT KHỎI Ô TRÁI",
                                    fontSize = 10.sp,
                                    fillColor = Color.White,
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 2.dp
                                )
                            }
                        } else {
                            Text(
                                text = "Chạm nhân vật để đặt vào ô đứng (Chỉ số Lv.1 gốc)",
                                color = Color(0xFFB0BEC5),
                                fontSize = 9.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // =====================================================================
            // 3. KHU VỰC PHÍA DƯỚI: 5 SLOT MÈO (ICON TRẦN TRỤI) + KHO MÈO
            // =====================================================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.55f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Hàng 5 Slot Mèo đội hình (icon trần trụi không đóng khung, hỗ trợ kéo thả)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(66.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xCC121B28))
                        .border(1.8.dp, Color(0x884FC3F7), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier.width(86.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        TbcOutlinedText(
                            text = "5 SLOT MÈO",
                            fontSize = 11.sp,
                            fillColor = Color(0xFF80D8FF),
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 2.2.dp,
                            textAlign = TextAlign.Start
                        )
                        Text(
                            text = "Giữ & kéo thả",
                            color = Color(0xFFB0BEC5),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    snapshot.catSlots.forEach { catSlot ->
                        val slotIcon = if (catSlot.isOccupied) {
                            iconCache["${catSlot.catId}_${catSlot.formIndex}"]
                                ?: iconCache["${catSlot.catId}_0"]
                        } else {
                            null
                        }
                        val isBeingDraggedFromHere = dragState?.fromCatSlotIndex == catSlot.slotIndex
                        val isDropTargetHovered = dragState != null &&
                            catSlotBoundsInRoot[catSlot.slotIndex]?.inflate(24f)?.contains(dragState!!.rootOffset) == true

                        var myBoundsInRoot by remember(catSlot.slotIndex) { mutableStateOf(Rect.Zero) }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .onGloballyPositioned { coords ->
                                    val b = coords.boundsInRoot()
                                    myBoundsInRoot = b
                                    catSlotBoundsInRoot[catSlot.slotIndex] = b
                                }
                                .pointerInput(catSlot.slotIndex, catSlot.catId, catSlot.formIndex) {
                                    if (!catSlot.isOccupied) return@pointerInput
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { localOffset ->
                                            LobbyMediaManager.playButtonClick(context)
                                            dragState = DraggingCatState(
                                                catId = catSlot.catId,
                                                formIndex = catSlot.formIndex,
                                                fromCatSlotIndex = catSlot.slotIndex,
                                                rootOffset = myBoundsInRoot.topLeft + localOffset
                                            )
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragState = dragState?.let {
                                                it.copy(rootOffset = it.rootOffset + dragAmount)
                                            }
                                        },
                                        onDragEnd = {
                                            val activeDrag = dragState
                                            dragState = null
                                            if (activeDrag != null) {
                                                val targetEntry = catSlotBoundsInRoot.entries.firstOrNull { (_, rect) ->
                                                    rect.inflate(28f).contains(activeDrag.rootOffset)
                                                }
                                                if (targetEntry != null) {
                                                    if (targetEntry.key != activeDrag.fromCatSlotIndex) {
                                                        LobbyMediaManager.playEquipSfx(context)
                                                        snapshot = repository.swapCatSlots(
                                                            fromSlotIndex = activeDrag.fromCatSlotIndex,
                                                            toSlotIndex = targetEntry.key,
                                                            allCatGroups = catGroups
                                                        )
                                                    }
                                                } else {
                                                    // Thả ra ngoài 5 slot -> gỡ mèo khỏi đội hình
                                                    val nextSnap = repository.removeCatSlot(
                                                        slotIndex = activeDrag.fromCatSlotIndex,
                                                        allCatGroups = catGroups
                                                    )
                                                    if (nextSnap.equippedCatCount == snapshot.equippedCatCount) {
                                                        toastMessage = "Cần giữ tối thiểu 1 mèo trong đội hình!"
                                                    } else {
                                                        LobbyMediaManager.playButtonClick(context)
                                                        snapshot = nextSnap
                                                    }
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            dragState = null
                                        }
                                    )
                                }
                                .clickable(enabled = catSlot.isOccupied) {
                                    LobbyMediaManager.playButtonClick(context)
                                    inspectedUnit = catSlot.catId to catSlot.formIndex
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            // Bệ chân mảnh bên dưới để định vị vị trí slot (icon phía trên hoàn toàn trần trụi)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth(0.76f)
                                    .height(if (isDropTargetHovered) 5.dp else 3.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        when {
                                            isDropTargetHovered -> Color(0xFF00E676)
                                            catSlot.isOccupied -> Color(0x9980D8FF)
                                            else -> Color(0x5590A4AE)
                                        }
                                    )
                            )

                            if (catSlot.isOccupied) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.alpha(if (isBeingDraggedFromHere) 0.28f else 1f)
                                ) {
                                    // Icon trần trụi không đóng khung
                                    Box(
                                        modifier = Modifier.size(44.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (slotIcon != null) {
                                            Image(
                                                bitmap = slotIcon,
                                                contentDescription = resolveUnitName(catSlot.catId, catSlot.formIndex),
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                text = "#${catSlot.catId}",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Black
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Lv.1",
                                        color = Color(0xFF69F0AE),
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            } else {
                                Text(
                                    text = "SLOT ${catSlot.slotIndex + 1}",
                                    color = if (isDropTargetHovered) Color(0xFF69F0AE) else Color(0x88CFD8DC),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                }

                // Kho Mèo phía dưới: Thanh Tab Rarity + Lưới Icon trần trụi không đóng khung
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xD90F1722))
                        .border(1.8.dp, Color(0x6690A4AE), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Thanh Tab: Normal / Special / Rare / Super Rare / Uber Rare / Legend Rare
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(StorageRarityTab.entries) { tab ->
                            val isSelected = activeTab == tab
                            val tabColor = TbcPalette.rarityColor(tab.rarityCode)
                            Box(
                                modifier = Modifier
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (isSelected) tabColor else Color(0xFF1E293B))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.2.dp,
                                        color = if (isSelected) TbcPalette.Ink else tabColor.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(7.dp)
                                    )
                                    .clickable {
                                        LobbyMediaManager.playButtonClick(context)
                                        activeTab = tab
                                    }
                                    .padding(horizontal = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tab.label,
                                    color = if (isSelected) TbcPalette.Ink else Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }

                    // Nội dung Kho Mèo
                    if (storageUnits.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Chưa sở hữu unit nào ở mục ${activeTab.label}",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 84.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(storageUnits, key = { it.id }) { grp ->
                                val isUnlocked = grp.id in snapshot.unlockedCatIds
                                val equippedSlotIdx = snapshot.catSlots.indexOfFirst { it.catId == grp.id }
                                val preferredForm = if (equippedSlotIdx >= 0) {
                                    snapshot.catSlots[equippedSlotIdx].formIndex
                                } else {
                                    0
                                }
                                val iconBmp = iconCache["${grp.id}_$preferredForm"] ?: iconCache["${grp.id}_0"]
                                val unitName = resolveUnitName(grp.id, preferredForm)
                                val isDraggedFromStorage = dragState?.fromCatSlotIndex == -1 && dragState?.catId == grp.id
                                var itemBoundsInRoot by remember(grp.id) { mutableStateOf(Rect.Zero) }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .onGloballyPositioned { coords ->
                                            itemBoundsInRoot = coords.boundsInRoot()
                                        }
                                        .pointerInput(grp.id, isUnlocked, preferredForm) {
                                            if (!isUnlocked) return@pointerInput
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { localOffset ->
                                                    LobbyMediaManager.playButtonClick(context)
                                                    dragState = DraggingCatState(
                                                        catId = grp.id,
                                                        formIndex = preferredForm,
                                                        fromCatSlotIndex = -1,
                                                        rootOffset = itemBoundsInRoot.topLeft + localOffset
                                                    )
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragState = dragState?.let {
                                                        it.copy(rootOffset = it.rootOffset + dragAmount)
                                                    }
                                                },
                                                onDragEnd = {
                                                    val activeDrag = dragState
                                                    dragState = null
                                                    if (activeDrag != null) {
                                                        val targetEntry = catSlotBoundsInRoot.entries.firstOrNull { (_, rect) ->
                                                            rect.inflate(28f).contains(activeDrag.rootOffset)
                                                        }
                                                        if (targetEntry != null) {
                                                            LobbyMediaManager.playEquipSfx(context)
                                                            snapshot = repository.setCatSlot(
                                                                slotIndex = targetEntry.key,
                                                                catId = activeDrag.catId,
                                                                formIndex = activeDrag.formIndex,
                                                                allCatGroups = catGroups
                                                            )
                                                        }
                                                    }
                                                },
                                                onDragCancel = {
                                                    dragState = null
                                                }
                                            )
                                        }
                                        .clickable {
                                            LobbyMediaManager.playButtonClick(context)
                                            if (!isUnlocked && activeTab == StorageRarityTab.NORMAL) {
                                                pendingUnlockCatId = grp.id
                                            } else if (isUnlocked) {
                                                inspectedUnit = grp.id to preferredForm
                                            }
                                        }
                                        .padding(vertical = 2.dp)
                                        .alpha(if (isDraggedFromStorage) 0.30f else 1f)
                                ) {
                                    // Icon trần trụi hoàn toàn không đóng khung
                                    Box(
                                        modifier = Modifier.size(54.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (iconBmp != null) {
                                            Image(
                                                bitmap = iconBmp,
                                                contentDescription = unitName,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .alpha(if (isUnlocked) 1f else 0.42f)
                                            )
                                        } else {
                                            Text(
                                                text = "#${grp.id}",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Black
                                            )
                                        }

                                        if (equippedSlotIdx >= 0) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color(0xFF00C853))
                                                    .padding(horizontal = 4.dp, vertical = 0.5.dp)
                                            ) {
                                                Text(
                                                    text = "S${equippedSlotIdx + 1}",
                                                    color = Color.White,
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Black
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = unitName,
                                        color = if (isUnlocked) Color.White else Color(0xFFCBD5E1),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )

                                    if (!isUnlocked && activeTab == StorageRarityTab.NORMAL) {
                                        Text(
                                            text = "🔒 5,000 XP",
                                            color = TbcPalette.GoldTop,
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    } else {
                                        Text(
                                            text = "Lv.1",
                                            color = Color(0xFF69F0AE),
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // =====================================================================
        // 4. LỚP ICON PHÓNG TO NHẸ ĐI THEO NGÓN TAY KHI KÉO THẢ (DRAG & DROP)
        // =====================================================================
        val activeDrag = dragState
        if (activeDrag != null) {
            val dragIcon = iconCache["${activeDrag.catId}_${activeDrag.formIndex}"]
                ?: iconCache["${activeDrag.catId}_0"]
            val iconHalfPx = with(density) { 30.dp.toPx() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (activeDrag.rootOffset.x - iconHalfPx).roundToInt(),
                            (activeDrag.rootOffset.y - iconHalfPx).roundToInt()
                        )
                    }
                    .size(60.dp)
                    .graphicsLayer {
                        scaleX = 1.24f
                        scaleY = 1.24f
                    },
                contentAlignment = Alignment.Center
            ) {
                if (dragIcon != null) {
                    Image(
                        bitmap = dragIcon,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // =====================================================================
        // 5. HỘP THOẠI MUA MÈO NORMAL BỊ KHÓA (5,000 XP)
        // =====================================================================
        val unlockCatId = pendingUnlockCatId
        if (unlockCatId != null) {
            val unlockName = resolveUnitName(unlockCatId, 0)
            val cost = FormationRules.getNormalCatUnlockCost(unlockCatId)
            val canAfford = snapshot.totalXp >= cost
            val unlockIcon = iconCache["${unlockCatId}_0"]

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB8090D14))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { pendingUnlockCatId = null }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(340.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xF51E120A))
                        .border(2.6.dp, TbcPalette.GoldMid, RoundedCornerShape(16.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TbcOutlinedText(
                        text = "MỞ KHÓA MÈO NORMAL",
                        fontSize = 15.sp,
                        fillColor = TbcPalette.GoldTop,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.6.dp
                    )

                    if (unlockIcon != null) {
                        Image(
                            bitmap = unlockIcon,
                            contentDescription = unlockName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(68.dp)
                        )
                    }

                    Text(
                        text = unlockName,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black
                    )

                    Text(
                        text = "Giá mở khóa: 5,000 XP (Chỉ số cố định Lv.1 gốc)",
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color(0xFF37474F))
                                .border(2.dp, TbcPalette.Ink, RoundedCornerShape(9.dp))
                                .clickable {
                                    LobbyMediaManager.playButtonClick(context)
                                    pendingUnlockCatId = null
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            TbcOutlinedText(
                                text = "HỦY",
                                fontSize = 12.sp,
                                fillColor = Color.White,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.2.dp
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1.2f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (canAfford) Color(0xFFF57C00) else Color(0xFF455A64)
                                )
                                .border(2.dp, TbcPalette.Ink, RoundedCornerShape(9.dp))
                                .clickable(enabled = canAfford) {
                                    val (updatedSnap, ok) = repository.unlockNormalCatWithXp(unlockCatId, catGroups)
                                    if (ok) {
                                        LobbyMediaManager.playUpgradeSfx(context)
                                        snapshot = updatedSnap
                                        pendingUnlockCatId = null
                                        toastMessage = "Đã mở khóa $unlockName!"
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            TbcOutlinedText(
                                text = if (canAfford) "MUA • 5,000 XP" else "KHÔNG ĐỦ XP",
                                fontSize = 11.5.sp,
                                fillColor = if (canAfford) TbcPalette.GoldTop else Color(0xFFB0BEC5),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.2.dp
                            )
                        }
                    }
                }
            }
        }

        // =====================================================================
        // 6. HỘP XEM CHỈ SỐ LEVEL 1 GỐC & ĐỔI FORM KHI CHẠM VÀO MÈO
        // =====================================================================
        val viewPair = inspectedUnit
        if (viewPair != null) {
            val (catId, formIdx) = viewPair
            val grp = catGroups.firstOrNull { it.id == catId }
            val formsCount = (grp?.forms?.size ?: 1).coerceAtLeast(1)
            val safeForm = formIdx.coerceIn(0, formsCount - 1)
            val stats = remember(catGroups, catId, safeForm) {
                StoryUnitStatsResolver.resolveCatLevel1Stats(catGroups, catId, safeForm)
            }
            val iconBmp = iconCache["${catId}_$safeForm"] ?: iconCache["${catId}_0"]

            LaunchedEffect(catId, safeForm) {
                ensureUnitIcon(catId, safeForm)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB8090D14))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { inspectedUnit = null }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(370.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xF5141E2B))
                        .border(2.4.dp, Color(0xFF4FC3F7), RoundedCornerShape(16.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TbcOutlinedText(
                            text = "${stats.displayName} (Lv.1 Gốc)",
                            fontSize = 13.5.sp,
                            fillColor = Color.White,
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 2.4.dp
                        )
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFC62828))
                                .clickable { inspectedUnit = null },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("✕", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                    }

                    if (iconBmp != null) {
                        Image(
                            bitmap = iconBmp,
                            contentDescription = stats.displayName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(64.dp)
                        )
                    }

                    Text(
                        text = "HP: ${stats.maxHp}  •  ATK: ${stats.primaryDamage}  •  Range: ${stats.attackRange}  •  Cost: $${stats.summonCost}",
                        color = Color(0xFFBAE6FD),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    if (formsCount > 1) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (f in 0 until formsCount.coerceAtMost(4)) {
                                val selected = f == safeForm
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (selected) TbcPalette.GoldMid else Color(0xFF263238))
                                        .border(1.4.dp, TbcPalette.Ink, RoundedCornerShape(6.dp))
                                        .clickable {
                                            LobbyMediaManager.playButtonClick(context)
                                            inspectedUnit = catId to f
                                            snapshot = repository.updateCatFormInFormation(catId, f, catGroups)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "Form ${f + 1}",
                                        color = if (selected) TbcPalette.Ink else Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                    }

                    val emptySlotIdx = snapshot.catSlots.indexOfFirst { !it.isOccupied }
                    val targetEquipIdx = if (emptySlotIdx >= 0) emptySlotIdx else 0
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(0xFF0288D1))
                            .border(2.dp, TbcPalette.Ink, RoundedCornerShape(9.dp))
                            .clickable {
                                LobbyMediaManager.playEquipSfx(context)
                                snapshot = repository.setCatSlot(targetEquipIdx, catId, safeForm, catGroups)
                                inspectedUnit = null
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        TbcOutlinedText(
                            text = "LẮP VÀO SLOT ${targetEquipIdx + 1}",
                            fontSize = 11.5.sp,
                            fillColor = Color.White,
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 2.2.dp
                        )
                    }
                }
            }
        }

        // Toast thông báo nhanh
        AnimatedVisibility(
            visible = toastMessage != null,
            enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { -it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 50.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xF21E120A))
                    .border(2.dp, TbcPalette.GoldTop, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                TbcOutlinedText(
                    text = toastMessage.orEmpty(),
                    fontSize = 11.5.sp,
                    fillColor = TbcPalette.GoldTop,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.2.dp
                )
            }
        }
    }
}

@Composable
private fun HeroStandPedestal(
    modifier: Modifier = Modifier,
    slot: FormationHeroSlot,
    isUnlocked: Boolean,
    isSelectedWithCharacter: Boolean,
    isSelectedEmpty: Boolean,
    caption: String,
    isCenterCaptain: Boolean,
    walkBundle: UnitAnimBundle?,
    walkFrame: Float,
    onClick: () -> Unit
) {
    val unitPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val metrics = remember(walkBundle?.key) {
        walkBundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
    }

    val borderColor = when {
        isSelectedWithCharacter -> Color(0xFF00E676) // Thanh viền xanh lá khi ô có nhân vật đứng được chọn
        isSelectedEmpty -> Color(0xFF80D8FF)
        !isUnlocked -> Color(0x6678909C)
        isCenterCaptain -> Color(0x88FFD54F)
        else -> Color(0x66B0BEC5)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(
                when {
                    isSelectedWithCharacter -> Color(0x3300E676)
                    !isUnlocked -> Color(0x660B0F17)
                    else -> Color(0x26000000)
                }
            )
            .border(
                width = if (isSelectedWithCharacter) 3.dp else 1.5.dp,
                color = borderColor,
                shape = RoundedCornerShape(11.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        // Nhãn phía trên: <username> ở ô giữa hoặc trạng thái ô
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .clip(RoundedCornerShape(6.dp))
                .background(
                    when {
                        isCenterCaptain -> Color(0xCC281608)
                        !isUnlocked -> Color(0xCC1E293B)
                        else -> Color(0xAA0F172A)
                    }
                )
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            TbcOutlinedText(
                text = caption,
                fontSize = if (isCenterCaptain) 10.5.sp else 9.sp,
                fillColor = when {
                    isCenterCaptain -> TbcPalette.GoldTop
                    !isUnlocked -> Color(0xFF94A3B8)
                    else -> Color(0xFF80D8FF)
                },
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.dp
            )
        }

        // Khu vực nhân vật đứng chạy animation WALK hoặc ổ khóa
        if (!isUnlocked) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(text = "🔒", fontSize = 22.sp)
                Text(
                    text = "KHÓA",
                    color = Color(0xFF94A3B8),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black
                )
            }
        } else if (slot.isOccupied && walkBundle != null && metrics != null) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 18.dp, bottom = 10.dp)
            ) {
                val walkAnim = walkBundle.animations[AnimType.WALK]
                    ?: walkBundle.animations[AnimType.IDLE]
                    ?: walkBundle.animations.values.firstOrNull()
                val totalF = (walkAnim?.totalFrames ?: 1).coerceAtLeast(1)
                val frame = walkFrame % totalF

                val bw = metrics.bodyBounds.width().coerceAtLeast(48f)
                val bh = metrics.bodyBounds.height().coerceAtLeast(48f)
                val scale = minOf((size.width * 0.78f) / bw, (size.height * 0.84f) / bh)
                    .coerceIn(0.22f * density, 1.45f * density)

                val groundY = size.height * 0.94f
                val centerX = size.width * 0.50f
                val originX = centerX + metrics.anchorOffsetX * scale
                val originY = groundY - metrics.bodyBounds.bottom * scale

                drawIntoCanvas { c ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = c.nativeCanvas,
                        bundle = walkBundle,
                        anim = walkAnim,
                        frame = frame,
                        originX = originX,
                        originY = originY,
                        renderScale = scale,
                        flipHorizontal = true,
                        paint = unitPaint
                    )
                }
            }
        } else if (slot.isOccupied) {
            Text(
                text = "UNIT #${slot.catId}",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "+",
                    color = Color(0xFF69F0AE),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "CHẠM CHỌN",
                    color = Color(0xFFCBD5E1),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Bệ đứng dưới chân
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.72f)
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    if (isSelectedWithCharacter) Color(0xFF00E676) else Color(0x88FFD54F)
                )
        )
    }
}

@Composable
private fun FormationHeaderButton(
    label: String,
    bgTop: Color,
    bgBot: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
            .border(2.2.dp, TbcPalette.Ink, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        TbcOutlinedText(
            text = label,
            fontSize = 11.5.sp,
            fillColor = Color.White,
            outlineColor = TbcPalette.Ink,
            strokeWidthDp = 2.4.dp
        )
    }
}

private fun loadFormationStageBackground(context: Context): ImageBitmap? {
    val exts = setOf("png", "jpg", "jpeg", "webp")
    val dirs = listOf("formation/bg", "formation", "battle/bg", "lobby/bg")
    for (dir in dirs) {
        val files = runCatching { context.assets.list(dir)?.toList() }.getOrNull().orEmpty()
        val firstImg = files
            .filter { it.substringAfterLast('.', "").lowercase(Locale.US) in exts }
            .sorted()
            .firstOrNull()
        if (firstImg != null) {
            val bmp = runCatching {
                context.assets.open("$dir/$firstImg").use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bmp != null) return bmp.asImageBitmap()
        }
    }
    return null
}
