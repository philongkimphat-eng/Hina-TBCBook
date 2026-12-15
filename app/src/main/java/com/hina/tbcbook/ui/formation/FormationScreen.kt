package com.hina.tbcbook.ui.formation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlinx.coroutines.launch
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
    onOpenShop: () -> Unit = {},
    onHighRarityShopRolled: (List<ShopOfferItem>, Long) -> Unit = { _, _ -> },
    playerUsername: String = ""
) {
    val context = LocalContext.current
    val repository = remember(context) { FormationRepository(context) }

    val resolvedUsername = remember(context, playerUsername) {
        StoryUnitStatsResolver.resolvePlayerDisplayName(context, playerUsername)
    }

    val initialSnapshot = remember(catGroups) { repository.loadSnapshot(catGroups) }
    var snapshot by remember(catGroups) { mutableStateOf(initialSnapshot) }
    BindMysteryShopNotifications(repository = repository, snapshot = snapshot, catGroups = catGroups)

    // Trạng thái các bảng chọn nổi (popup) kèm bộ nhớ đệm để hoạt ảnh đóng mượt mà
    var isShopModalOpen by remember { mutableStateOf(false) }
    var pickerHeroSlotIndex by remember { mutableIntStateOf(-1) }
    var pickerCatSlotIndex by remember { mutableIntStateOf(-1) }
    var pendingUnlockCatId by remember { mutableStateOf<Int?>(null) }
    var lastUnlockCatId by remember { mutableIntStateOf(FormationRules.BIRD_CAT_ID) }
    if (pendingUnlockCatId != null) {
        lastUnlockCatId = pendingUnlockCatId!!
    }

    var inspectedUnit by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var lastInspectedUnit by remember { mutableStateOf(0 to 0) }
    if (inspectedUnit != null) {
        lastInspectedUnit = inspectedUnit!!
    }

    var toastMessage by remember { mutableStateOf<String?>(null) }

    // Hoạt ảnh mở màn hình Formation
    val topBarEnter = remember { Animatable(0f) }
    val stageEnter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch {
            topBarEnter.animateTo(
                1f,
                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
            )
        }
        launch {
            delay(60L)
            stageEnter.animateTo(
                1f,
                spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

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

    // Nạp animation WALK/IDLE cho 3 nhân vật đứng, pool nhân vật và chủ quầy Nina (089 form 2)
    val heroWalkBundles = remember { mutableStateMapOf<String, UnitAnimBundle>() }
    LaunchedEffect(snapshot.heroSlots, selectableHeroPool, isShopModalOpen, animLoader) {
        if (animLoader == null) return@LaunchedEffect
        val pairsToLoad = buildSet {
            snapshot.heroSlots.filter { it.isOccupied }.forEach { add(it.catId to it.formIndex) }
            selectableHeroPool.forEach { add(it) }
            add(MysteryShopRules.SHOPKEEPER_NINA_ID to MysteryShopRules.SHOPKEEPER_NINA_FORM)
        }
        for ((catId, formIndex) in pairsToLoad) {
            val key = "${catId}_${formIndex}"
            if (!heroWalkBundles.containsKey(key)) {
                val bundle = withContext(Dispatchers.IO) {
                    animLoader.loadCatAnim(catId, formIndex)
                        ?: animLoader.loadCatAnim(catId, 0)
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
            isShopModalOpen -> isShopModalOpen = false
            pickerHeroSlotIndex >= 0 -> pickerHeroSlotIndex = -1
            pickerCatSlotIndex >= 0 -> pickerCatSlotIndex = -1
            else -> cancelAndRevertChanges()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Nền comic Nâu - Vàng chuẩn của game
        FormationComicBackdrop(modifier = Modifier.fillMaxSize())

        // 2. Bố cục chính: Top Bar + Spotlight 3 nhân vật trung tâm + 5 Slot Mèo trần sát đáy
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            FormationTopComicBar(
                totalXp = snapshot.totalXp,
                onOpenShop = {
                    LobbyMediaManager.playButtonClick(context)
                    snapshot = repository.loadSnapshot(catGroups)
                    isShopModalOpen = true
                    onOpenShop()
                },
                onConfirmDone = { confirmAndDone() },
                onCancelBack = { cancelAndRevertChanges() },
                modifier = Modifier.graphicsLayer {
                    val p = topBarEnter.value
                    translationY = -(1f - p) * 28.dp.toPx()
                    alpha = p.coerceIn(0f, 1f)
                }
            )

            // Khu vực trung tâm: 3 nhân vật đứng theo tỷ lệ kích thước thực tế trong game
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
                    .padding(top = 2.dp, bottom = 6.dp)
                    .graphicsLayer {
                        val p = stageEnter.value
                        alpha = p.coerceIn(0f, 1f)
                        scaleX = 0.94f + 0.06f * p
                        scaleY = 0.94f + 0.06f * p
                    }
            )

            // Khu vực phía dưới: 5 Slot Mèo trần trụi, xẹp gọn sát đáy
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

        // 3. Quầy hàng ??? Shop của Nina (mở khi bấm nút SHOP)
        val ninaBundle = heroWalkBundles["${MysteryShopRules.SHOPKEEPER_NINA_ID}_${MysteryShopRules.SHOPKEEPER_NINA_FORM}"]
            ?: heroWalkBundles["${MysteryShopRules.SHOPKEEPER_NINA_ID}_0"]
        MysteryShopModal(
            visible = isShopModalOpen,
            snapshot = snapshot,
            repository = repository,
            catGroups = catGroups,
            iconCache = iconCache,
            ninaBundle = ninaBundle,
            animFrame = heroWalkFrame,
            onEnsureIcon = { id, form -> ensureUnitIcon(id, form) },
            onSnapshotChanged = { updated -> snapshot = updated },
            onHighRarityRolled = onHighRarityShopRolled,
            onShowToast = { msg -> toastMessage = msg },
            onDismiss = { isShopModalOpen = false }
        )

        // 4. Bảng chọn Đồng Minh Slot (có hoạt ảnh bật mở & đóng mượt)
        CatSlotAllyPickerModal(
            visible = pickerCatSlotIndex >= 0,
            targetSlotIndex = pickerCatSlotIndex,
            snapshot = snapshot,
            catGroups = catGroups,
            iconCache = iconCache,
            onEnsureIcon = { id, form -> ensureUnitIcon(id, form) },
            onEquipCatToSlot = { catId, formIdx ->
                if (pickerCatSlotIndex >= 0) {
                    snapshot = repository.setCatSlot(pickerCatSlotIndex, catId, formIdx, catGroups)
                }
                pickerCatSlotIndex = -1
            },
            onClearTargetSlot = {
                if (pickerCatSlotIndex >= 0) {
                    val nextSnap = repository.removeCatSlot(pickerCatSlotIndex, catGroups)
                    if (nextSnap.equippedCatCount == snapshot.equippedCatCount) {
                        toastMessage = "Cần giữ tối thiểu 1 mèo trong đội hình!"
                    } else {
                        snapshot = nextSnap
                        pickerCatSlotIndex = -1
                    }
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

        // 5. Bảng chọn Đồng Minh Đứng (có hoạt ảnh bật mở & đóng mượt)
        HeroAllyPickerModal(
            visible = pickerHeroSlotIndex >= 0,
            targetHeroSlotIndex = pickerHeroSlotIndex,
            snapshot = snapshot,
            catGroups = catGroups,
            iconCache = iconCache,
            playerUsername = resolvedUsername,
            onEquipHeroToSlot = { catId, formIdx ->
                if (pickerHeroSlotIndex >= 0) {
                    snapshot = repository.setHeroSlot(pickerHeroSlotIndex, catId, formIdx, catGroups)
                }
                pickerHeroSlotIndex = -1
            },
            onClearHeroSlot = {
                if (pickerHeroSlotIndex >= 0) {
                    snapshot = repository.clearHeroSlot(pickerHeroSlotIndex, catGroups)
                }
                pickerHeroSlotIndex = -1
            },
            onDismiss = {
                pickerHeroSlotIndex = -1
            }
        )

        // 6. Hộp thoại mở khóa mèo Normal bằng 5,000 XP
        val unlockName = resolveUnitName(lastUnlockCatId, 0)
        UnlockNormalCatModal(
            visible = pendingUnlockCatId != null,
            catId = lastUnlockCatId,
            unitName = unlockName,
            totalXp = snapshot.totalXp,
            iconBmp = iconCache["${lastUnlockCatId}_0"],
            onConfirmBuy = {
                val targetId = pendingUnlockCatId ?: return@UnlockNormalCatModal
                val (updatedSnap, ok) = repository.unlockNormalCatWithXp(targetId, catGroups)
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

        // 7. Hộp thoại xem chỉ số Level 1 & đổi Form
        UnitStatsFormInspectModal(
            visible = inspectedUnit != null,
            catId = lastInspectedUnit.first,
            formIndex = lastInspectedUnit.second,
            catGroups = catGroups,
            iconCache = iconCache,
            onEnsureIcon = { id, form -> ensureUnitIcon(id, form) },
            onChangeForm = { newForm ->
                LobbyMediaManager.playButtonClick(context)
                val currentId = lastInspectedUnit.first
                inspectedUnit = currentId to newForm
                snapshot = repository.updateCatFormInFormation(currentId, newForm, catGroups)
            },
            onDismiss = {
                inspectedUnit = null
            }
        )

        // 8. Toast thông báo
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
