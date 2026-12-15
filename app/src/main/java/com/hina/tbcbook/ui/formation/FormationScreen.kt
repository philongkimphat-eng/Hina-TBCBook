package com.hina.tbcbook.ui.formation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.UnitAnimBundle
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
    val repository = remember(context) { FormationRepository(context) }

    val resolvedUsername = remember(context, playerUsername) {
        StoryUnitStatsResolver.resolvePlayerDisplayName(context, playerUsername)
    }

    val initialSnapshot = remember(catGroups) { repository.loadSnapshot(catGroups) }
    var snapshot by remember(catGroups) { mutableStateOf(initialSnapshot) }

    // Trạng thái các bảng chọn nổi (popup)
    var pickerHeroSlotIndex by remember { mutableIntStateOf(-1) }
    var pickerCatSlotIndex by remember { mutableIntStateOf(-1) }
    var pendingUnlockCatId by remember { mutableStateOf<Int?>(null) }
    var inspectedUnit by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(1700L)
            toastMessage = null
        }
    }

    // Bộ nhớ đệm icon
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

    val selectableHeroPool = remember(snapshot.unlockedCatIds, catGroups) {
        FormationRules.resolveSelectableHeroPool(snapshot.unlockedCatIds, catGroups)
    }

    LaunchedEffect(snapshot, selectableHeroPool) {
        snapshot.heroSlots.filter { it.isOccupied }.forEach { ensureUnitIcon(it.catId, it.formIndex) }
        snapshot.catSlots.filter { it.isOccupied }.forEach { ensureUnitIcon(it.catId, it.formIndex) }
        selectableHeroPool.forEach { (id, form) -> ensureUnitIcon(id, form) }
    }

    // Nạp animation WALK cho 3 nhân vật đứng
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

    fun resolveUnitName(catId: Int, formIndex: Int): String {
        if (catId < 0) return "Trống"
        val grp = catGroups.firstOrNull { it.id == catId }
        val form = grp?.forms?.getOrNull(formIndex) ?: grp?.forms?.firstOrNull()
        if (form != null && form.name.isNotBlank()) return form.name
        return StoryUnitStatsResolver.resolveCatLevel1Stats(catGroups, catId, formIndex).displayName
    }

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

    fun confirmAndDone() {
        LobbyMediaManager.playEquipSfx(context)
        if (onConfirmProceed != null) {
            onConfirmProceed()
        } else {
            onBack()
        }
    }

    BackHandler(enabled = true) {
        when {
            pendingUnlockCatId != null -> pendingUnlockCatId = null
            inspectedUnit != null -> inspectedUnit = null
            pickerHeroSlotIndex >= 0 -> pickerHeroSlotIndex = -1
            pickerCatSlotIndex >= 0 -> pickerCatSlotIndex = -1
            else -> cancelAndRevertChanges()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Nền comic Nâu - Vàng chuẩn của game
        FormationComicBackdrop(modifier = Modifier.fillMaxSize())

        // 2. Bố cục chính kiểu Blue Archive: Top Bar + Sân khấu 3 nhân vật trung tâm + 5 Slot Mèo phía dưới
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            FormationTopComicBar(
                totalXp = snapshot.totalXp,
                isMuted = isMuted,
                onToggleMute = onToggleMute,
                onConfirmDone = { confirmAndDone() },
                onCancelBack = { cancelAndRevertChanges() }
            )

            // Khu vực trung tâm: 3 nhân vật đứng (chiếm phần lớn màn hình, không cắt khung Eva-02)
            FormationHeroStage(
                snapshot = snapshot,
                playerUsername = resolvedUsername,
                heroWalkBundles = heroWalkBundles,
                walkFrame = heroWalkFrame,
                onTapHeroSlot = { slotIdx ->
                    pickerHeroSlotIndex = slotIdx
                },
                onSwapHeroSlots = { fromIdx, toIdx ->
                    snapshot = repository.swapHeroSlots(fromIdx, toIdx, catGroups)
                },
                onShowToast = { msg ->
                    toastMessage = msg
                },
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 4.dp)
            )

            // Khu vực phía dưới: 5 Slot Mèo
            FormationCatDock(
                catSlots = snapshot.catSlots,
                iconCache = iconCache,
                onTapSlot = { slotIdx ->
                    pickerCatSlotIndex = slotIdx
                },
                onSwapSlots = { fromIdx, toIdx ->
                    snapshot = repository.swapCatSlots(fromIdx, toIdx, catGroups)
                }
            )
        }

        // 3. Bảng chọn Đồng Minh Slot (mở khi chạm vào ngẫu nhiên 1 trong 5 slot bên dưới)
        if (pickerCatSlotIndex >= 0) {
            CatSlotAllyPickerModal(
                targetSlotIndex = pickerCatSlotIndex,
                snapshot = snapshot,
                catGroups = catGroups,
                iconCache = iconCache,
                onEnsureIcon = { id, form -> ensureUnitIcon(id, form) },
                onEquipCatToSlot = { catId, formIdx ->
                    snapshot = repository.setCatSlot(pickerCatSlotIndex, catId, formIdx, catGroups)
                    pickerCatSlotIndex = -1
                },
                onClearTargetSlot = {
                    val nextSnap = repository.removeCatSlot(pickerCatSlotIndex, catGroups)
                    if (nextSnap.equippedCatCount == snapshot.equippedCatCount) {
                        toastMessage = "Cần giữ tối thiểu 1 mèo trong đội hình!"
                    } else {
                        snapshot = nextSnap
                        pickerCatSlotIndex = -1
                    }
                },
                onRequestUnlockNormalCat = { catId ->
                    pendingUnlockCatId = catId
                },
                onInspectUnit = { catId, formIdx ->
                    inspectedUnit = catId to formIdx
                },
                onDismiss = {
                    pickerCatSlotIndex = -1
                }
            )
        }

        // 4. Bảng chọn Đồng Minh Đứng (mở khi chạm vào nhân vật đứng ở trung tâm)
        if (pickerHeroSlotIndex >= 0) {
            HeroAllyPickerModal(
                targetHeroSlotIndex = pickerHeroSlotIndex,
                snapshot = snapshot,
                catGroups = catGroups,
                iconCache = iconCache,
                playerUsername = resolvedUsername,
                onEquipHeroToSlot = { catId, formIdx ->
                    snapshot = repository.setHeroSlot(pickerHeroSlotIndex, catId, formIdx, catGroups)
                    pickerHeroSlotIndex = -1
                },
                onClearHeroSlot = {
                    snapshot = repository.clearHeroSlot(pickerHeroSlotIndex, catGroups)
                    pickerHeroSlotIndex = -1
                },
                onDismiss = {
                    pickerHeroSlotIndex = -1
                }
            )
        }

        // 5. Hộp thoại mở khóa mèo Normal bằng 5,000 XP
        val unlockCatId = pendingUnlockCatId
        if (unlockCatId != null) {
            val unlockName = resolveUnitName(unlockCatId, 0)
            UnlockNormalCatModal(
                catId = unlockCatId,
                unitName = unlockName,
                totalXp = snapshot.totalXp,
                iconBmp = iconCache["${unlockCatId}_0"],
                onConfirmBuy = {
                    val (updatedSnap, ok) = repository.unlockNormalCatWithXp(unlockCatId, catGroups)
                    if (ok) {
                        LobbyMediaManager.playUpgradeSfx(context)
                        snapshot = updatedSnap
                        pendingUnlockCatId = null
                        toastMessage = "Đã mở khóa $unlockName!"
                    }
                },
                onDismiss = {
                    pendingUnlockCatId = null
                }
            )
        }

        // 6. Hộp thoại xem chỉ số Level 1 & đổi Form
        val viewPair = inspectedUnit
        if (viewPair != null) {
            UnitStatsFormInspectModal(
                catId = viewPair.first,
                formIndex = viewPair.second,
                catGroups = catGroups,
                iconCache = iconCache,
                onEnsureIcon = { id, form -> ensureUnitIcon(id, form) },
                onChangeForm = { newForm ->
                    LobbyMediaManager.playButtonClick(context)
                    inspectedUnit = viewPair.first to newForm
                    snapshot = repository.updateCatFormInFormation(viewPair.first, newForm, catGroups)
                },
                onDismiss = {
                    inspectedUnit = null
                }
            )
        }

        // 7. Toast thông báo
        AnimatedVisibility(
            visible = toastMessage != null,
            enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { -it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 52.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(TbcPalette.WoodDark.copy(alpha = 0.96f))
                    .border(2.2.dp, TbcPalette.GoldTop, RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 5.dp)
            ) {
                TbcOutlinedText(
                    text = toastMessage.orEmpty(),
                    fontSize = 11.5.sp,
                    fillColor = TbcPalette.GoldTop,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.4.dp
                )
            }
        }
    }
}
