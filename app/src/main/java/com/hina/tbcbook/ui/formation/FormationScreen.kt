package com.hina.tbcbook.ui.formation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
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
import com.hina.tbcbook.ui.story.StoryProgressionManager
import com.hina.tbcbook.ui.story.StoryUnitStatsResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

private enum class CatRarityTab(val code: Int, val label: String) {
    NORMAL(0, "Normal"),
    SPECIAL(1, "Special"),
    RARE(2, "Rare"),
    SUPER_RARE(3, "Super Rare"),
    UBER_RARE(4, "Uber Rare"),
    LEGEND_RARE(5, "Legend Rare")
}

private sealed class DragPayload {
    data class FromInventory(val catId: Int, val formIndex: Int) : DragPayload()
    data class FromLineupSlot(val slotIndex: Int, val catId: Int, val formIndex: Int) : DragPayload()
}

private val HERO_GREEN_ACTIVE = Color(0xFF00E676)
private val HERO_GREEN_GLOW = Color(0xFF69F0AE)

@Composable
fun FormationScreen(
    catGroups: List<CatGroup>,
    animLoader: AnimPackLoader?,
    iconLoader: IconPackLoader? = null,
    wikiIconLoader: WikiIconLoader? = null,
    currencyIcons: List<ImageBitmap> = emptyList(),
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onSnapshotChanged: (PlayerFormationSnapshot) -> Unit = {},
    onBack: () -> Unit,
    onHome: () -> Unit,
    playerUsername: String = ""
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val repository = remember(context) { FormationRepository(context) }

    val resolvedUsername = remember(context, playerUsername) {
        StoryUnitStatsResolver.resolvePlayerDisplayName(context, playerUsername)
    }

    var snapshot by remember(catGroups) {
        mutableStateOf(repository.loadSnapshot(catGroups))
    }

    LaunchedEffect(snapshot) {
        onSnapshotChanged(snapshot)
    }

    var draftCatSlots by remember(snapshot.catSlots) {
        mutableStateOf(snapshot.catSlots)
    }
    val hasUnsavedLineupChanges = remember(draftCatSlots, snapshot.catSlots) {
        draftCatSlots.map { it.catId to it.formIndex } != snapshot.catSlots.map { it.catId to it.formIndex }
    }

    var selectedHeroSlotIndex by remember { mutableStateOf<Int?>(null) }
    var selectedCatSlotIndex by remember { mutableIntStateOf(0) }
    var selectedRarityTab by remember { mutableStateOf(CatRarityTab.NORMAL) }
    var pendingUnlockCatId by remember { mutableStateOf<Int?>(null) }
    var toastText by remember { mutableStateOf<String?>(null) }

    var activeDrag by remember { mutableStateOf<DragPayload?>(null) }
    var dragRootOffset by remember { mutableStateOf(Offset.Zero) }
    var hoveredCatSlotIndex by remember { mutableStateOf<Int?>(null) }
    val slotBoundsInRoot = remember { mutableStateMapOf<Int, Rect>() }

    LaunchedEffect(toastText) {
        if (toastText != null) {
            delay(1700L)
            toastText = null
        }
    }

    var formationBg by remember { mutableStateOf<ImageBitmap?>(null) }
    var localCurrencyIcons by remember { mutableStateOf(currencyIcons) }
    LaunchedEffect(Unit) {
        formationBg = withContext(Dispatchers.IO) { loadFormationBackground(context) }
        if (localCurrencyIcons.isEmpty()) {
            localCurrencyIcons = withContext(Dispatchers.IO) {
                LobbyMediaManager(context.applicationContext).loadCurrencyIcons(maxCount = 2)
            }
        }
    }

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

    val heroBundles = remember { mutableStateMapOf<String, UnitAnimBundle>() }
    LaunchedEffect(snapshot.heroSlots, animLoader) {
        if (animLoader == null) return@LaunchedEffect
        for (h in snapshot.heroSlots) {
            if (h.catId >= 0) {
                val key = "${h.catId}_${h.formIndex}"
                if (!heroBundles.containsKey(key)) {
                    val loaded = withContext(Dispatchers.IO) {
                        animLoader.loadCatAnim(h.catId, h.formIndex)
                            ?: animLoader.loadCatAnim(h.catId, 0)
                    }
                    if (loaded != null) heroBundles[key] = loaded
                }
            }
        }
    }

    var walkAnimFrame by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    walkAnimFrame += dt * 30f
                }
                lastNanos = now
            }
        }
    }

    val catGroupMap = remember(catGroups) { catGroups.associateBy { it.id } }

    fun resolveUnitName(catId: Int, formIndex: Int): String {
        if (catId < 0) return ""
        val group = catGroupMap[catId]
        val form = group?.forms?.getOrNull(formIndex) ?: group?.forms?.firstOrNull()
        return form?.name?.takeIf { it.isNotBlank() } ?: when (catId) {
            FormationRules.DEFAULT_BAHAMUT_ID -> "Crazed Bahamut Cat"
            FormationRules.TUTORIAL_REWARD_EVA02_ID -> "Eva Unit-02"
            FormationRules.BIRD_CAT_ID -> "Bird Cat"
            else -> "Cat #${catId.toString().padStart(3, '0')}"
        }
    }

    fun resolvePreferredForm(catId: Int): Int {
        if (catId == FormationRules.DEFAULT_BAHAMUT_ID) return FormationRules.DEFAULT_BAHAMUT_FORM
        if (catId == FormationRules.TUTORIAL_REWARD_EVA02_ID) return 0
        val maxIdx = (catGroupMap[catId]?.forms?.lastIndex ?: 0).coerceAtLeast(0)
        return StoryProgressionManager.getPreferredForm(context, catId, maxIdx)
    }

    val inventoryGroups = remember(catGroups, snapshot.unlockedCatIds, selectedRarityTab) {
        val allBase = if (catGroups.isNotEmpty()) {
            catGroups
        } else {
            (0..9).map { id ->
                val st = StoryUnitStatsResolver.resolveCatLevel1Stats(emptyList(), id, 0)
                CatGroup(id = id, rarity = 0, forms = emptyList())
            }
        }
        val withoutEva02 = allBase.filter { it.id != FormationRules.TUTORIAL_REWARD_EVA02_ID }

        if (selectedRarityTab == CatRarityTab.NORMAL) {
            val normalCats = withoutEva02.filter { it.rarity == 0 }
            val unlockedNormals = normalCats
                .filter { it.id in snapshot.unlockedCatIds }
                .sortedBy { it.id }
            val lockedNormals = normalCats
                .filter { it.id !in snapshot.unlockedCatIds }
                .sortedWith(
                    compareBy<CatGroup> { if (it.id == FormationRules.BIRD_CAT_ID) 0 else 1 }
                        .thenBy { it.id }
                )
            unlockedNormals + lockedNormals
        } else {
            withoutEva02
                .filter { it.rarity == selectedRarityTab.code && it.id in snapshot.unlockedCatIds }
                .sortedBy { it.id }
        }
    }

    LaunchedEffect(snapshot, draftCatSlots, inventoryGroups, animLoader, iconLoader) {
        for (h in snapshot.heroSlots) {
            if (h.catId >= 0) ensureUnitIcon(h.catId, h.formIndex)
        }
        ensureUnitIcon(FormationRules.DEFAULT_BAHAMUT_ID, FormationRules.DEFAULT_BAHAMUT_FORM)
        ensureUnitIcon(FormationRules.TUTORIAL_REWARD_EVA02_ID, 0)
        for (c in draftCatSlots) {
            if (c.catId >= 0) ensureUnitIcon(c.catId, c.formIndex)
        }
        for (grp in inventoryGroups.take(80)) {
            ensureUnitIcon(grp.id, resolvePreferredForm(grp.id))
        }
    }

    fun applyDraftEquip(targetSlotIdx: Int, catId: Int, formIndex: Int) {
        if (targetSlotIdx !in 0 until FormationRules.CAT_SLOT_COUNT) return
        if (catId < 0 || catId == FormationRules.TUTORIAL_REWARD_EVA02_ID) return
        if (catId !in snapshot.unlockedCatIds) return

        val next = draftCatSlots.toMutableList()
        val existingIdx = next.indexOfFirst { it.slotIndex != targetSlotIdx && it.catId == catId }
        if (existingIdx >= 0) {
            val displaced = next[targetSlotIdx]
            next[existingIdx] = FormationCatSlot(
                slotIndex = existingIdx,
                catId = displaced.catId,
                formIndex = displaced.formIndex
            )
        }
        next[targetSlotIdx] = FormationCatSlot(
            slotIndex = targetSlotIdx,
            catId = catId,
            formIndex = formIndex
        )
        draftCatSlots = next
    }

    fun applyDraftSwap(fromSlotIdx: Int, toSlotIdx: Int) {
        if (fromSlotIdx == toSlotIdx) return
        if (fromSlotIdx !in 0 until FormationRules.CAT_SLOT_COUNT) return
        if (toSlotIdx !in 0 until FormationRules.CAT_SLOT_COUNT) return
        val next = draftCatSlots.toMutableList()
        val a = next[fromSlotIdx]
        val b = next[toSlotIdx]
        next[fromSlotIdx] = b.copy(slotIndex = fromSlotIdx)
        next[toSlotIdx] = a.copy(slotIndex = toSlotIdx)
        draftCatSlots = next
    }

    fun applyDraftRemove(slotIdx: Int) {
        if (slotIdx !in 0 until FormationRules.CAT_SLOT_COUNT) return
        val occupied = draftCatSlots.count { it.catId >= 0 }
        if (occupied <= 1 && draftCatSlots[slotIdx].catId >= 0) {
            toastText = "Cần giữ ít nhất 1 mèo trong đội hình!"
            return
        }
        val next = draftCatSlots.toMutableList()
        next[slotIdx] = FormationCatSlot(slotIndex = slotIdx, catId = -1, formIndex = 0)
        draftCatSlots = next
    }

    fun updateHoveredSlot(pointerInRoot: Offset) {
        val hit = slotBoundsInRoot.entries.firstOrNull { (_, rect) ->
            rect.inflate(14f).contains(pointerInRoot)
        }?.key
        hoveredCatSlotIndex = hit
    }

    fun finalizeDragDrop() {
        val payload = activeDrag
        val targetSlot = hoveredCatSlotIndex
        if (payload != null) {
            when (payload) {
                is DragPayload.FromInventory -> {
                    if (targetSlot != null) {
                        LobbyMediaManager.playButtonClick(context)
                        applyDraftEquip(targetSlot, payload.catId, payload.formIndex)
                        selectedCatSlotIndex = targetSlot
                    }
                }
                is DragPayload.FromLineupSlot -> {
                    if (targetSlot != null && targetSlot != payload.slotIndex) {
                        LobbyMediaManager.playButtonClick(context)
                        applyDraftSwap(payload.slotIndex, targetSlot)
                        selectedCatSlotIndex = targetSlot
                    } else if (targetSlot == null) {
                        LobbyMediaManager.playButtonClick(context)
                        applyDraftRemove(payload.slotIndex)
                    }
                }
            }
        }
        activeDrag = null
        hoveredCatSlotIndex = null
    }

    BackHandler(enabled = true) {
        LobbyMediaManager.playButtonClick(context)
        if (selectedHeroSlotIndex != null) {
            selectedHeroSlotIndex = null
        } else {
            onBack()
        }
    }

    val heroFocusProgress by animateFloatAsState(
        targetValue = if (selectedHeroSlotIndex != null) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "heroFocusZoom"
    )

    val unitPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val formattedXp = remember(snapshot.totalXp) {
        NumberFormat.getNumberInstance(Locale.US).format(snapshot.totalXp)
    }
    val formattedCatfood = remember(snapshot.totalCatfood) {
        NumberFormat.getNumberInstance(Locale.US).format(snapshot.totalCatfood)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A2430))
    ) {
        val bg = formationBg
        if (bg != null) {
            Image(
                bitmap = bg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x880B1018),
                        0.45f to Color(0x4D0F1722),
                        1.0f to Color(0xA6090D14)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 1. Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FormationPillButton(
                        text = "◀ QUAY LẠI",
                        bgColor = Color(0xFFE65100),
                        onClick = {
                            LobbyMediaManager.playButtonClick(context)
                            if (selectedHeroSlotIndex != null) {
                                selectedHeroSlotIndex = null
                            } else {
                                onBack()
                            }
                        }
                    )

                    TbcOutlinedText(
                        text = "FORMATION",
                        fontSize = 16.sp,
                        fillColor = TbcPalette.GoldTop,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 3.dp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CurrencyBadgePill(
                        icon = localCurrencyIcons.getOrNull(0),
                        fallbackTag = "XP",
                        valueText = formattedXp,
                        valueColor = TbcPalette.GoldTop
                    )
                    CurrencyBadgePill(
                        icon = localCurrencyIcons.getOrNull(1),
                        fallbackTag = "CF",
                        valueText = formattedCatfood,
                        valueColor = Color(0xFFFF8A80)
                    )

                    FormationPillButton(
                        text = if (isMuted) "🔇 TẮT" else "🔊 NHẠC",
                        bgColor = Color(0xFF2E3B4E),
                        onClick = {
                            LobbyMediaManager.playButtonClick(context)
                            onToggleMute()
                        }
                    )

                    FormationPillButton(
                        text = "⌂ SẢNH",
                        bgColor = Color(0xFF1565C0),
                        onClick = {
                            LobbyMediaManager.playButtonClick(context)
                            onHome()
                        }
                    )
                }
            }

            // 2. Khu vực phía trên: 3 Ô đứng (Hero Pedestals) + Bảng chọn bên phải khi zoom
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.47f)
            ) {
                val stageScale = 1f + 0.24f * heroFocusProgress
                val stageTranslateX = with(density) { (-95.dp.toPx()) * heroFocusProgress }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = stageScale
                            scaleY = stageScale
                            translationX = stageTranslateX
                        },
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Bottom
                ) {
                    snapshot.heroSlots.forEach { heroSlot ->
                        val isSlotSelected = selectedHeroSlotIndex == heroSlot.slotIndex
                        val hasCharacter = !heroSlot.isLocked && heroSlot.catId >= 0
                        val showGreenBorder = isSlotSelected && hasCharacter

                        val slotLabel = when (heroSlot.slotIndex) {
                            FormationRules.HERO_CENTER_SLOT_INDEX -> resolvedUsername
                            FormationRules.HERO_LEFT_SLOT_INDEX -> when {
                                heroSlot.isLocked -> "KHÓA"
                                heroSlot.catId >= 0 -> resolveUnitName(heroSlot.catId, heroSlot.formIndex)
                                else -> "Ô TRÁI"
                            }
                            else -> "KHÓA"
                        }

                        val bundle = if (hasCharacter) {
                            heroBundles["${heroSlot.catId}_${heroSlot.formIndex}"]
                        } else {
                            null
                        }

                        StandingHeroPedestal(
                            modifier = Modifier
                                .width(156.dp)
                                .fillMaxHeight(0.94f),
                            heroSlot = heroSlot,
                            displayLabel = slotLabel,
                            bundle = bundle,
                            animFrame = walkAnimFrame,
                            unitPaint = unitPaint,
                            isSelected = isSlotSelected,
                            showGreenBorder = showGreenBorder,
                            onClick = {
                                LobbyMediaManager.playButtonClick(context)
                                if (heroSlot.isLocked) {
                                    toastText = if (heroSlot.slotIndex == FormationRules.HERO_LEFT_SLOT_INDEX) {
                                        "Hoàn thành Tutorial để mở khóa ô này!"
                                    } else {
                                        "Ô đứng này hiện đang khóa!"
                                    }
                                } else {
                                    selectedHeroSlotIndex = if (selectedHeroSlotIndex == heroSlot.slotIndex) {
                                        null
                                    } else {
                                        heroSlot.slotIndex
                                    }
                                }
                            }
                        )
                    }
                }

                // Bảng chọn nhân vật đứng trượt vào từ bên phải khi chạm vào 1 ô đứng
                val activeHeroIdx = selectedHeroSlotIndex
                val activeHeroSlot = activeHeroIdx?.let { snapshot.heroSlots.getOrNull(it) }

                androidx.compose.animation.AnimatedVisibility(
                    visible = activeHeroSlot != null && !activeHeroSlot.isLocked,
                    enter = fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it / 2 },
                    exit = fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { it / 2 },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight(0.94f)
                        .width(248.dp)
                ) {
                    if (activeHeroSlot != null) {
                        val eva02Unlocked = FormationRules.TUTORIAL_REWARD_EVA02_ID in snapshot.unlockedCatIds
                        val heroCandidates = listOf(
                            Triple(
                                FormationRules.DEFAULT_BAHAMUT_ID,
                                FormationRules.DEFAULT_BAHAMUT_FORM,
                                true
                            ),
                            Triple(
                                FormationRules.TUTORIAL_REWARD_EVA02_ID,
                                0,
                                eva02Unlocked
                            )
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xE6141E2B))
                                .border(2.dp, HERO_GREEN_ACTIVE, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TbcOutlinedText(
                                    text = if (activeHeroSlot.slotIndex == FormationRules.HERO_CENTER_SLOT_INDEX) {
                                        "CHỌN NHÂN VẬT GIỮA"
                                    } else {
                                        "CHỌN NHÂN VẬT TRÁI"
                                    },
                                    fontSize = 11.sp,
                                    fillColor = HERO_GREEN_GLOW,
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 2.2.dp
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    SmallSquareAction(
                                        text = "Done",
                                        bgColor = Color(0xFF2E7D32),
                                        onClick = {
                                            LobbyMediaManager.playButtonClick(context)
                                            selectedHeroSlotIndex = null
                                        }
                                    )
                                    SmallSquareAction(
                                        text = "X",
                                        bgColor = Color(0xFFC62828),
                                        onClick = {
                                            LobbyMediaManager.playButtonClick(context)
                                            selectedHeroSlotIndex = null
                                        }
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                heroCandidates.forEach { (candId, candForm, isUnlocked) ->
                                    val isStandingHere = activeHeroSlot.catId == candId &&
                                        activeHeroSlot.formIndex == candForm
                                    val candIcon = iconCache["${candId}_$candForm"] ?: iconCache["${candId}_0"]
                                    val candName = resolveUnitName(candId, candForm)

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(
                                                when {
                                                    isStandingHere -> Color(0xFF1B5E20)
                                                    isUnlocked -> Color(0xFF223142)
                                                    else -> Color(0xFF161C24)
                                                }
                                            )
                                            .border(
                                                width = if (isStandingHere) 2.2.dp else 1.4.dp,
                                                color = if (isStandingHere) HERO_GREEN_ACTIVE else Color(0xFF455A64),
                                                shape = RoundedCornerShape(9.dp)
                                            )
                                            .clickable {
                                                LobbyMediaManager.playButtonClick(context)
                                                if (!isUnlocked) {
                                                    toastText = "Hoàn thành Tutorial để nhận Eva 02!"
                                                } else {
                                                    snapshot = repository.setHeroSlot(
                                                        slotIndex = activeHeroSlot.slotIndex,
                                                        catId = candId,
                                                        formIndex = candForm,
                                                        allCatGroups = catGroups
                                                    )
                                                }
                                            }
                                            .padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .alpha(if (isUnlocked) 1f else 0.42f),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (candIcon != null) {
                                                Image(
                                                    bitmap = candIcon,
                                                    contentDescription = candName,
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                TbcOutlinedText(
                                                    text = "#$candId",
                                                    fontSize = 10.sp,
                                                    fillColor = Color.White,
                                                    outlineColor = TbcPalette.Ink,
                                                    strokeWidthDp = 2.dp
                                                )
                                            }
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            TbcOutlinedText(
                                                text = candName,
                                                fontSize = 11.sp,
                                                fillColor = if (isUnlocked) Color.White else Color(0xFF90A4AE),
                                                outlineColor = TbcPalette.Ink,
                                                strokeWidthDp = 2.2.dp,
                                                textAlign = TextAlign.Start
                                            )
                                            TbcOutlinedText(
                                                text = when {
                                                    isStandingHere -> "Đang đứng ở ô này"
                                                    isUnlocked -> "Chạm để đặt vào ô"
                                                    else -> "Khóa (Thưởng Tutorial)"
                                                },
                                                fontSize = 8.5.sp,
                                                fillColor = if (isStandingHere) HERO_GREEN_GLOW else Color(0xFFB0BEC5),
                                                outlineColor = TbcPalette.Ink,
                                                strokeWidthDp = 1.8.dp,
                                                textAlign = TextAlign.Start
                                            )
                                        }
                                    }
                                }
                            }

                            if (activeHeroSlot.slotIndex == FormationRules.HERO_LEFT_SLOT_INDEX &&
                                activeHeroSlot.catId >= 0
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(26.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(Color(0xFF8E2424))
                                        .border(1.4.dp, TbcPalette.Ink, RoundedCornerShape(7.dp))
                                        .clickable {
                                            LobbyMediaManager.playButtonClick(context)
                                            snapshot = repository.setHeroSlot(
                                                slotIndex = activeHeroSlot.slotIndex,
                                                catId = -1,
                                                formIndex = 0,
                                                allCatGroups = catGroups
                                            )
                                        }
                                ) {
                                    TbcOutlinedText(
                                        text = "GỠ KHỎI Ô TRÁI",
                                        fontSize = 9.5.sp,
                                        fillColor = Color.White,
                                        outlineColor = TbcPalette.Ink,
                                        strokeWidthDp = 2.dp
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.height(2.dp))
                            }
                        }
                    }
                }
            }

            // 3. Khu vực phía dưới: 5 Slot Mèo (icon trần trụi) + Kho Mèo bên dưới
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.53f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xCC0E1520))
                    .border(2.dp, TbcPalette.GoldMid, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Hàng 5 Slot Mèo trần trụi không khung + nút Done / X
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        draftCatSlots.forEach { catSlot ->
                            val isSelected = selectedCatSlotIndex == catSlot.slotIndex
                            val isDropHovered = hoveredCatSlotIndex == catSlot.slotIndex
                            val isBeingDragged = (activeDrag as? DragPayload.FromLineupSlot)?.slotIndex == catSlot.slotIndex
                            val icon = if (catSlot.catId >= 0) {
                                iconCache["${catSlot.catId}_${catSlot.formIndex}"]
                                    ?: iconCache["${catSlot.catId}_0"]
                            } else {
                                null
                            }

                            val slotScale by animateFloatAsState(
                                targetValue = when {
                                    isBeingDragged -> 1.22f
                                    isDropHovered -> 1.16f
                                    isSelected -> 1.07f
                                    else -> 1f
                                },
                                animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                                label = "lineupIconScale"
                            )

                            var itemRootPos by remember { mutableStateOf(Offset.Zero) }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(width = 74.dp, height = 56.dp)
                                    .onGloballyPositioned { coords ->
                                        itemRootPos = coords.positionInRoot()
                                        slotBoundsInRoot[catSlot.slotIndex] = coords.boundsInRoot()
                                    }
                                    .graphicsLayer {
                                        scaleX = slotScale
                                        scaleY = slotScale
                                        alpha = if (isBeingDragged) 0.45f else 1f
                                    }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        LobbyMediaManager.playButtonClick(context)
                                        selectedCatSlotIndex = catSlot.slotIndex
                                    }
                                    .pointerInput(catSlot.slotIndex, catSlot.catId, catSlot.formIndex) {
                                        if (catSlot.catId >= 0) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { localOffset ->
                                                    activeDrag = DragPayload.FromLineupSlot(
                                                        slotIndex = catSlot.slotIndex,
                                                        catId = catSlot.catId,
                                                        formIndex = catSlot.formIndex
                                                    )
                                                    dragRootOffset = itemRootPos + localOffset
                                                    updateHoveredSlot(dragRootOffset)
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragRootOffset += dragAmount
                                                    updateHoveredSlot(dragRootOffset)
                                                },
                                                onDragEnd = { finalizeDragDrop() },
                                                onDragCancel = {
                                                    activeDrag = null
                                                    hoveredCatSlotIndex = null
                                                }
                                            )
                                        }
                                    }
                            ) {
                                // Bóng nền tròn mảnh dưới chân icon trần trụi
                                Canvas(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .width(52.dp)
                                        .height(10.dp)
                                ) {
                                    drawOval(
                                        color = when {
                                            isDropHovered -> HERO_GREEN_ACTIVE.copy(alpha = 0.65f)
                                            isSelected -> TbcPalette.GoldTop.copy(alpha = 0.55f)
                                            else -> Color(0x66000000)
                                        }
                                    )
                                }

                                if (icon != null) {
                                    Image(
                                        bitmap = icon,
                                        contentDescription = resolveUnitName(catSlot.catId, catSlot.formIndex),
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(54.dp)
                                            .padding(bottom = 3.dp)
                                    )
                                } else {
                                    TbcOutlinedText(
                                        text = "+${catSlot.slotIndex + 1}",
                                        fontSize = 12.sp,
                                        fillColor = if (isDropHovered) HERO_GREEN_ACTIVE else Color(0x99FFFFFF),
                                        outlineColor = TbcPalette.Ink,
                                        strokeWidthDp = 2.2.dp
                                    )
                                }
                            }
                        }
                    }

                    // Cặp nút Done & X bên cạnh 5 slot mèo
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SmallSquareAction(
                            text = "Done",
                            bgColor = if (hasUnsavedLineupChanges) Color(0xFF00C853) else Color(0xFF2E7D32),
                            onClick = {
                                LobbyMediaManager.playButtonClick(context)
                                snapshot = repository.saveCatLineup(draftCatSlots, catGroups)
                                toastText = "Đã lưu đội hình mèo!"
                            }
                        )
                        SmallSquareAction(
                            text = "X",
                            bgColor = if (hasUnsavedLineupChanges) Color(0xFFE53935) else Color(0xFF6D4C41),
                            onClick = {
                                LobbyMediaManager.playButtonClick(context)
                                if (hasUnsavedLineupChanges) {
                                    draftCatSlots = snapshot.catSlots
                                    toastText = "Đã hoàn tác thay đổi!"
                                } else {
                                    applyDraftRemove(selectedCatSlotIndex)
                                }
                            }
                        )
                    }
                }

                // Thanh chọn Rarity (Normal / Special / Rare / Super Rare / Uber Rare / Legend Rare)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(CatRarityTab.entries) { tab ->
                        val active = selectedRarityTab == tab
                        val accent = TbcPalette.rarityColor(tab.code)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(24.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (active) accent else Color(0xFF1C2736))
                                .border(
                                    width = if (active) 1.8.dp else 1.2.dp,
                                    color = if (active) TbcPalette.Ink else accent.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(7.dp)
                                )
                                .clickable {
                                    LobbyMediaManager.playButtonClick(context)
                                    selectedRarityTab = tab
                                    pendingUnlockCatId = null
                                }
                                .padding(horizontal = 10.dp)
                        ) {
                            TbcOutlinedText(
                                text = tab.label,
                                fontSize = 10.sp,
                                fillColor = Color.White,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.dp
                            )
                        }
                    }
                }

                // Lưới Kho Mèo phía dưới (icon trần trụi không đóng khung)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    if (inventoryGroups.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            TbcOutlinedText(
                                text = "Chưa sở hữu unit nào thuộc hệ ${selectedRarityTab.label}",
                                fontSize = 11.5.sp,
                                fillColor = Color(0x99CFD8DC),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.2.dp
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 68.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(inventoryGroups, key = { it.id }) { group ->
                                val isUnlocked = group.id in snapshot.unlockedCatIds
                                val prefForm = resolvePreferredForm(group.id)
                                val icon = iconCache["${group.id}_$prefForm"] ?: iconCache["${group.id}_0"]
                                val isEquipped = draftCatSlots.any { it.catId == group.id }
                                val isBeingDragged = (activeDrag as? DragPayload.FromInventory)?.catId == group.id

                                LaunchedEffect(group.id, prefForm) {
                                    ensureUnitIcon(group.id, prefForm)
                                }

                                val itemScale by animateFloatAsState(
                                    targetValue = if (isBeingDragged) 1.24f else 1f,
                                    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                                    label = "invIconZoom"
                                )

                                var cellRootPos by remember { mutableStateOf(Offset.Zero) }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .height(64.dp)
                                        .onGloballyPositioned { coords ->
                                            cellRootPos = coords.positionInRoot()
                                        }
                                        .graphicsLayer {
                                            scaleX = itemScale
                                            scaleY = itemScale
                                            alpha = when {
                                                isBeingDragged -> 0.40f
                                                !isUnlocked -> 0.48f
                                                else -> 1f
                                            }
                                        }
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            LobbyMediaManager.playButtonClick(context)
                                            if (isUnlocked) {
                                                applyDraftEquip(selectedCatSlotIndex, group.id, prefForm)
                                                selectedCatSlotIndex = (selectedCatSlotIndex + 1) % FormationRules.CAT_SLOT_COUNT
                                            } else if (group.rarity == 0) {
                                                pendingUnlockCatId = group.id
                                            }
                                        }
                                        .pointerInput(group.id, prefForm, isUnlocked) {
                                            if (isUnlocked) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = { localOffset ->
                                                        activeDrag = DragPayload.FromInventory(
                                                            catId = group.id,
                                                            formIndex = prefForm
                                                        )
                                                        dragRootOffset = cellRootPos + localOffset
                                                        updateHoveredSlot(dragRootOffset)
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragRootOffset += dragAmount
                                                        updateHoveredSlot(dragRootOffset)
                                                    },
                                                    onDragEnd = { finalizeDragDrop() },
                                                    onDragCancel = {
                                                        activeDrag = null
                                                        hoveredCatSlotIndex = null
                                                    }
                                                )
                                            }
                                        }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        if (icon != null) {
                                            Image(
                                                bitmap = icon,
                                                contentDescription = resolveUnitName(group.id, prefForm),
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

                                        if (isEquipped) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(HERO_GREEN_ACTIVE)
                                                    .border(1.2.dp, TbcPalette.Ink, CircleShape)
                                            )
                                        }
                                    }

                                    if (!isUnlocked && group.rarity == 0) {
                                        val cost = StoryProgressionManager.getUnlockXpCost(0, group.id)
                                        val formattedCost = NumberFormat.getNumberInstance(Locale.US).format(cost)
                                        TbcOutlinedText(
                                            text = "$formattedCost XP",
                                            fontSize = 8.5.sp,
                                            fillColor = TbcPalette.GoldTop,
                                            outlineColor = TbcPalette.Ink,
                                            strokeWidthDp = 1.8.dp
                                        )
                                    } else {
                                        TbcOutlinedText(
                                            text = resolveUnitName(group.id, prefForm),
                                            fontSize = 8.sp,
                                            fillColor = Color.White,
                                            outlineColor = TbcPalette.Ink,
                                            strokeWidthDp = 1.7.dp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Thanh xác nhận mở khóa mèo Normal (Bird Cat = 5,000 XP)
                    val unlockTargetId = pendingUnlockCatId
                    if (unlockTargetId != null && unlockTargetId !in snapshot.unlockedCatIds) {
                        val cost = StoryProgressionManager.getUnlockXpCost(0, unlockTargetId)
                        val canAfford = snapshot.totalXp >= cost
                        val formattedCost = NumberFormat.getNumberInstance(Locale.US).format(cost)
                        val unitName = resolveUnitName(unlockTargetId, 0)

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth(0.86f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xF01C1208))
                                .border(2.dp, TbcPalette.GoldTop, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TbcOutlinedText(
                                text = "Mở khóa $unitName với $formattedCost XP?",
                                fontSize = 11.sp,
                                fillColor = Color.White,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.2.dp
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SmallSquareAction(
                                    text = "MỞ KHÓA",
                                    bgColor = if (canAfford) Color(0xFF00C853) else Color(0xFF546E7A),
                                    onClick = {
                                        if (canAfford) {
                                            LobbyMediaManager.playButtonClick(context)
                                            snapshot = repository.unlockNormalCatWithXp(unlockTargetId, catGroups)
                                            pendingUnlockCatId = null
                                            toastText = "Đã mở khóa $unitName!"
                                        } else {
                                            LobbyMediaManager.playButtonClick(context)
                                            toastText = "Không đủ XP!"
                                        }
                                    }
                                )
                                SmallSquareAction(
                                    text = "X",
                                    bgColor = Color(0xFFC62828),
                                    onClick = {
                                        LobbyMediaManager.playButtonClick(context)
                                        pendingUnlockCatId = null
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bóng icon phóng to đi theo ngón tay khi đang kéo thả (Drag & Drop)
        val dragging = activeDrag
        if (dragging != null) {
            val (dragCatId, dragForm) = when (dragging) {
                is DragPayload.FromInventory -> dragging.catId to dragging.formIndex
                is DragPayload.FromLineupSlot -> dragging.catId to dragging.formIndex
            }
            val dragBmp = iconCache["${dragCatId}_$dragForm"] ?: iconCache["${dragCatId}_0"]
            val ghostSizePx = with(density) { 64.dp.toPx() }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (dragRootOffset.x - ghostSizePx * 0.5f).roundToInt(),
                            (dragRootOffset.y - ghostSizePx * 0.65f).roundToInt()
                        )
                    }
                    .size(64.dp)
            ) {
                if (dragBmp != null) {
                    Image(
                        bitmap = dragBmp,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = toastText != null,
            enter = fadeIn(tween(140)) + slideInVertically(tween(170)) { -it / 2 },
            exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xEB261509))
                    .border(2.dp, TbcPalette.GoldTop, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                TbcOutlinedText(
                    text = toastText.orEmpty(),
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
private fun StandingHeroPedestal(
    modifier: Modifier = Modifier,
    heroSlot: FormationHeroSlot,
    displayLabel: String,
    bundle: UnitAnimBundle?,
    animFrame: Float,
    unitPaint: Paint,
    isSelected: Boolean,
    showGreenBorder: Boolean,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    val hasCharacter = !heroSlot.isLocked && heroSlot.catId >= 0
    val metrics = remember(bundle?.key) {
        bundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
    }

    val boxShape = RoundedCornerShape(12.dp)
    val borderColor = when {
        showGreenBorder -> HERO_GREEN_ACTIVE
        isSelected -> TbcPalette.GoldTop
        heroSlot.isLocked -> Color(0x66546E7A)
        else -> Color(0x88FFD54F)
    }

    Box(
        modifier = modifier
            .clip(boxShape)
            .background(
                if (showGreenBorder) Color(0x2E00E676) else Color(0x2609101A)
            )
            .border(
                width = if (showGreenBorder) 3.dp else 1.6.dp,
                color = borderColor,
                shape = boxShape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        // Bục đứng & nhân vật chạy animation Walk
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val groundY = size.height * 0.84f

            drawOval(
                color = when {
                    showGreenBorder -> HERO_GREEN_ACTIVE.copy(alpha = 0.45f)
                    heroSlot.isLocked -> Color(0x44000000)
                    else -> Color(0x77000000)
                },
                topLeft = Offset(cx - size.width * 0.34f, groundY - 7.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(size.width * 0.68f, 14.dp.toPx())
            )

            if (hasCharacter && bundle != null && metrics != null) {
                val anim = bundle.animations[AnimType.WALK]
                    ?: bundle.animations[AnimType.IDLE]
                    ?: bundle.animations.values.firstOrNull()
                val totalF = (anim?.totalFrames ?: 1).coerceAtLeast(1)
                val frame = animFrame % totalF

                val bodyH = metrics.bodyBounds.height().coerceAtLeast(60f)
                val bodyW = metrics.bodyBounds.width().coerceAtLeast(60f)
                val fitScale = minOf(
                    (size.height * 0.68f) / bodyH,
                    (size.width * 0.78f) / bodyW
                ).coerceIn(0.28f * density.density, 1.45f * density.density)

                val originX = cx - metrics.anchorOffsetX * fitScale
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
                        flipHorizontal = false,
                        paint = unitPaint
                    )
                }
            }
        }

        if (heroSlot.isLocked) {
            Box(
                modifier = Modifier.align(Alignment.Center),
                contentAlignment = Alignment.Center
            ) {
                TbcOutlinedText(
                    text = "🔒",
                    fontSize = 20.sp,
                    fillColor = Color(0xFFB0BEC5),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.4.dp
                )
            }
        } else if (!hasCharacter) {
            Box(
                modifier = Modifier.align(Alignment.Center),
                contentAlignment = Alignment.Center
            ) {
                TbcOutlinedText(
                    text = "+ CHỌN",
                    fontSize = 12.sp,
                    fillColor = TbcPalette.GoldTop,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.4.dp
                )
            }
        }

        // Bảng tên phía trên ô đứng (ô giữa hiện <username>)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xB8111824))
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            TbcOutlinedText(
                text = displayLabel,
                fontSize = 10.sp,
                fillColor = when {
                    showGreenBorder -> HERO_GREEN_GLOW
                    heroSlot.isLocked -> Color(0xFF90A4AE)
                    else -> Color.White
                },
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.dp
            )
        }

        // Thanh viền xanh lá phát sáng dưới đáy ô khi ô có nhân vật được chọn
        if (showGreenBorder) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.86f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(HERO_GREEN_ACTIVE)
            )
        }
    }
}

@Composable
private fun CurrencyBadgePill(
    icon: ImageBitmap?,
    fallbackTag: String,
    valueText: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xD91A1205))
            .border(1.8.dp, Color(0xFFFFD54F), RoundedCornerShape(9.dp))
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = fallbackTag,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(20.dp)
            )
        } else {
            TbcOutlinedText(
                text = fallbackTag,
                fontSize = 10.5.sp,
                fillColor = valueColor,
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.dp
            )
        }
        TbcOutlinedText(
            text = valueText,
            fontSize = 12.sp,
            fillColor = Color.White,
            outlineColor = TbcPalette.Ink,
            strokeWidthDp = 2.2.dp
        )
    }
}

@Composable
private fun FormationPillButton(
    text: String,
    bgColor: Color,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.8.dp, TbcPalette.Ink, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp)
    ) {
        TbcOutlinedText(
            text = text,
            fontSize = 11.sp,
            fillColor = Color.White,
            outlineColor = TbcPalette.Ink,
            strokeWidthDp = 2.2.dp
        )
    }
}

@Composable
private fun SmallSquareAction(
    text: String,
    bgColor: Color,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(1.5.dp, TbcPalette.Ink, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
    ) {
        TbcOutlinedText(
            text = text,
            fontSize = 10.sp,
            fillColor = Color.White,
            outlineColor = TbcPalette.Ink,
            strokeWidthDp = 2.dp
        )
    }
}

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
