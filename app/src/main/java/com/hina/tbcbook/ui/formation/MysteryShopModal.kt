package com.hina.tbcbook.ui.formation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.UnitAnimBundle
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.ui.common.TbcComicActionButton
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.common.tbcSlantedShape
import com.hina.tbcbook.ui.lobby.LobbyMediaManager
import com.hina.tbcbook.ui.story.StoryPlayerPrefs
import com.hina.tbcbook.ui.story.StoryUnitStatsResolver
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

/**
 * Giao diện ??? Shop kiểu quầy bán rong của Nina (Unit 089 Form 2):
 * - Mỗi lần mở Shop hoặc bấm NEXT (Catfood) sẽ chạy hoạt ảnh bày 10 unit ngẫu nhiên lên kệ.
 * - Tự động xoay vòng mỗi 4 tiếng thời gian thực.
 * - Mua unit xong bay thẳng vào Kho Đội Hình của Formation.
 * - Nút sửa cọc 300 Catfood dùng ảnh chuẩn bị sẵn.
 */
@Composable
fun MysteryShopModal(
    visible: Boolean,
    snapshot: PlayerFormationSnapshot,
    repository: FormationRepository,
    catGroups: List<CatGroup>,
    iconCache: Map<String, ImageBitmap>,
    ninaBundle: UnitAnimBundle?,
    animFrame: Float,
    onEnsureIcon: suspend (Int, Int) -> Unit,
    onSnapshotChanged: (PlayerFormationSnapshot) -> Unit,
    onHighRarityRolled: (List<ShopOfferItem>, Long) -> Unit = { _, _ -> },
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AnimatedFormationOverlay(
        visible = visible,
        onDismiss = onDismiss
    ) { _ ->
        val context = LocalContext.current
        val density = LocalDensity.current

        var showcaseRevealWave by remember { mutableIntStateOf(0) }
        var ninaReactionPulse by remember { mutableIntStateOf(0) }
        var ninaDialogue by remember {
            mutableStateOf("Chào khách quý! Hôm nay quầy có 10 đồng minh hiếm đây~")
        }

        var currentStakeHp by remember {
            mutableIntStateOf(StoryPlayerPrefs.getBaseCurrentHp(context))
        }
        var stakeRepairFlash by remember { mutableIntStateOf(0) }

        var inspectedOffer by remember { mutableStateOf<ShopOfferItem?>(null) }
        var activeFlight by remember { mutableStateOf<FlyingPurchasedUnitFlight?>(null) }
        var deckBounceTrigger by remember { mutableIntStateOf(0) }

        val slotCenterMap = remember { mutableStateMapOf<Int, Offset>() }
        var deckBadgeCenter by remember { mutableStateOf(Offset.Zero) }

        // Đồng hồ đếm ngược 4 tiếng thời gian thực
        var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(visible) {
            if (!visible) return@LaunchedEffect
            nowMillis = System.currentTimeMillis()
            currentStakeHp = StoryPlayerPrefs.getBaseCurrentHp(context)
            showcaseRevealWave++
            ninaDialogue = if (MysteryShopRules.hasHighRarityOffer(snapshot.shopOffers)) {
                "Ồ! Lô hàng đợt này có hàng CỰC HIẾM lấp lánh luôn kìa!"
            } else {
                "Chào mừng tới quầy ??? của Nina! Chọn đồng minh bạn ưng ý nhé~"
            }
            ninaReactionPulse++

            while (true) {
                delay(1000L)
                val currentNow = System.currentTimeMillis()
                nowMillis = currentNow
                if (currentNow >= snapshot.shopNextResetEpochMs && snapshot.shopNextResetEpochMs > 0L) {
                    val refreshed = repository.loadSnapshot(catGroups, currentNow)
                    onSnapshotChanged(refreshed)
                    showcaseRevealWave++
                    ninaDialogue = "Đã qua 4 tiếng! Nina vừa bày lô 10 đồng minh mới tinh rồi nè!"
                    ninaReactionPulse++
                    val highOffers = refreshed.shopOffers.filter {
                        it.rarity.isHighRarityAlert && !it.purchased
                    }
                    if (highOffers.isNotEmpty()) {
                        onHighRarityRolled(highOffers, refreshed.shopNextResetEpochMs)
                    }
                }
            }
        }

        // Nạp trước icon của Nina + toàn bộ 10 unit đang bày trên quầy
        LaunchedEffect(snapshot.shopOffers, visible) {
            if (!visible) return@LaunchedEffect
            onEnsureIcon(MysteryShopRules.SHOPKEEPER_NINA_ID, MysteryShopRules.SHOPKEEPER_NINA_FORM)
            snapshot.shopOffers.forEach { offer ->
                onEnsureIcon(offer.catId, 0)
            }
        }

        val remainingMs = (snapshot.shopNextResetEpochMs - nowMillis).coerceAtLeast(0L)
        val countdownText = remember(remainingMs) { formatShopCountdown(remainingMs) }
        val formattedXp = remember(snapshot.totalXp) {
            NumberFormat.getNumberInstance(Locale.US).format(snapshot.totalXp)
        }
        val formattedCf = remember(snapshot.catfood) {
            NumberFormat.getNumberInstance(Locale.US).format(snapshot.catfood)
        }

        val skewPx = with(density) { 10.dp.toPx() }
        val ribbonShape = remember(skewPx) { tbcSlantedShape(skewPx) }

        Box(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF4A2814), TbcPalette.WoodDark, Color(0xFF140904))
                    )
                )
                .border(3.dp, TbcPalette.GoldMid, RoundedCornerShape(18.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 1. Thanh tiêu đề Quầy ??? Shop + Tiền tệ + Đồng hồ 4h + Nút NEXT + Đóng
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(ribbonShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(TbcPalette.GoldTop, TbcPalette.GoldMid, TbcPalette.GoldBot)
                                    )
                                )
                                .border(2.2.dp, TbcPalette.Ink, ribbonShape)
                                .padding(horizontal = 14.dp, vertical = 3.dp)
                        ) {
                            TbcOutlinedText(
                                text = "??? SHOP • QUẦY NINA",
                                fontSize = 13.sp,
                                fillColor = Color.White,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.8.dp
                            )
                        }

                        // Khung XP
                        ShopCurrencyPill(
                            label = "XP",
                            valueText = formattedXp,
                            accentColor = TbcPalette.GoldTop
                        )

                        // Khung Catfood
                        ShopCurrencyPill(
                            label = "CF",
                            valueText = formattedCf,
                            accentColor = Color(0xFFFF8A80)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        // Đếm ngược 4 tiếng
                        Row(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xCC120803))
                                .border(1.6.dp, TbcPalette.GoldMid.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "ĐỔI SAU",
                                color = TbcPalette.CreamBot,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = countdownText,
                                color = TbcPalette.GoldTop,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black
                            )
                        }

                        // Nút NEXT trả Catfood để nhảy sang lô 10 unit mới ngay
                        val canReroll = snapshot.catfood >= MysteryShopRules.REROLL_CATFOOD_COST
                        TbcComicActionButton(
                            label = "NEXT • ${MysteryShopRules.REROLL_CATFOOD_COST} CF",
                            onClick = {
                                if (!canReroll) {
                                    LobbyMediaManager.playButtonClick(context)
                                    ninaDialogue = "Bạn cần ${MysteryShopRules.REROLL_CATFOOD_COST} Catfood để Nina đổi lô hàng mới nhé!"
                                    ninaReactionPulse++
                                    onShowToast("Không đủ ${MysteryShopRules.REROLL_CATFOOD_COST} Catfood!")
                                    return@TbcComicActionButton
                                }
                                LobbyMediaManager.playUpgradeSfx(context)
                                val (outcome, ok) = repository.rerollShopWithCatfood(catGroups)
                                if (ok) {
                                    onSnapshotChanged(outcome.snapshot)
                                    showcaseRevealWave++
                                    ninaReactionPulse++
                                    if (outcome.hasHighRarityAlert) {
                                        val topTier = outcome.highlightUnits.maxByOrNull { it.rarity.rarityCode }
                                        ninaDialogue = "TRÚNG LỚN RỒI!! Xuất hiện ${topTier?.rarity?.displayLabel} trên quầy kìa!!"
                                        onHighRarityRolled(
                                            outcome.highlightUnits,
                                            outcome.snapshot.shopNextResetEpochMs
                                        )
                                    } else {
                                        ninaDialogue = "Úm ba la! Lô 10 đồng minh mới vừa lên kệ rồi đây!"
                                    }
                                }
                            },
                            topColor = if (canReroll) TbcPalette.BlueTop else Color(0xFF90A4AE),
                            botColor = if (canReroll) TbcPalette.BlueBot else Color(0xFF455A64),
                            textColor = Color.White,
                            fontSize = 10.sp,
                            cornerRadius = 8.dp,
                            horizontalPadding = 10.dp,
                            modifier = Modifier.height(32.dp)
                        )

                        // Nút đóng Shop
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(TbcPalette.RedBot)
                                .border(2.dp, TbcPalette.Ink, CircleShape)
                                .clickable {
                                    LobbyMediaManager.playButtonClick(context)
                                    onDismiss()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("✕", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }

                // 2. Thân chính quầy hàng: Cột trái (Nina 089 Form 2 + Nút sửa cọc) | Cột phải (Kệ 10 ô trưng bày)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Cột trái: Gian quầy của Nina + Nút sửa cọc 300 CF + Huy hiệu Kho Formation
                    Column(
                        modifier = Modifier
                            .weight(0.31f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        NinaShopkeeperBooth(
                            ninaBundle = ninaBundle,
                            ninaIconBmp = iconCache["${MysteryShopRules.SHOPKEEPER_NINA_ID}_${MysteryShopRules.SHOPKEEPER_NINA_FORM}"]
                                ?: iconCache["${MysteryShopRules.SHOPKEEPER_NINA_ID}_0"],
                            animFrame = animFrame,
                            dialogueText = ninaDialogue,
                            reactionPulseKey = ninaReactionPulse,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )

                        // Nút sửa cọc trong Battle giá 300 Catfood
                        StakeRepairActionCard(
                            currentStakeHp = currentStakeHp,
                            canAfford = snapshot.catfood >= MysteryShopRules.STAKE_REPAIR_CATFOOD_COST,
                            repairFlashTrigger = stakeRepairFlash,
                            onClickRepair = {
                                if (currentStakeHp >= StoryPlayerPrefs.BASE_MAX_HP) {
                                    LobbyMediaManager.playButtonClick(context)
                                    ninaDialogue = "Cọc phòng thủ trong Battle vẫn đang nguyên vẹn 10,000 HP mà!"
                                    ninaReactionPulse++
                                    onShowToast("Cọc phòng thủ đã đầy 10,000 HP!")
                                    return@StakeRepairActionCard
                                }
                                if (snapshot.catfood < MysteryShopRules.STAKE_REPAIR_CATFOOD_COST) {
                                    LobbyMediaManager.playButtonClick(context)
                                    ninaDialogue = "Sửa cọc tốn ${MysteryShopRules.STAKE_REPAIR_CATFOOD_COST} Catfood, bạn gom thêm chút nữa nhé!"
                                    ninaReactionPulse++
                                    onShowToast("Không đủ ${MysteryShopRules.STAKE_REPAIR_CATFOOD_COST} Catfood!")
                                    return@StakeRepairActionCard
                                }
                                val (updated, ok) = repository.repairBattleStakeWithCatfood(catGroups)
                                if (ok) {
                                    LobbyMediaManager.playUpgradeSfx(context)
                                    onSnapshotChanged(updated)
                                    currentStakeHp = StoryPlayerPrefs.getBaseCurrentHp(context)
                                    stakeRepairFlash++
                                    ninaDialogue = "Xong ngay! Cọc Battle đã được gia cố lại 10,000 HP chắc nịch!"
                                    ninaReactionPulse++
                                    onShowToast("Đã sửa cọc Battle đầy 10,000 HP (-300 CF)!")
                                }
                            }
                        )

                        // Đích bay của icon khi mua unit thành công
                        FormationInventoryDockBadge(
                            ownedCount = snapshot.unlockedCatIds.size,
                            bounceTrigger = deckBounceTrigger,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coords ->
                                    deckBadgeCenter = coords.boundsInRoot().center
                                }
                        )
                    }

                    // Cột phải: Kệ gỗ 2 hàng x 5 cột trưng bày 10 unit ngẫu nhiên
                    Column(
                        modifier = Modifier
                            .weight(0.69f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xAA261308), Color(0xCC160A04))
                                )
                            )
                            .border(2.2.dp, TbcPalette.GoldMid.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val offers = snapshot.shopOffers
                        val topShelf = offers.take(5)
                        val bottomShelf = offers.drop(5).take(5)

                        ShopShelfRow(
                            offers = topShelf,
                            rowOffsetIndex = 0,
                            revealWave = showcaseRevealWave,
                            snapshot = snapshot,
                            catGroups = catGroups,
                            iconCache = iconCache,
                            onSlotPositioned = { slotIdx, center ->
                                slotCenterMap[slotIdx] = center
                            },
                            onBuyOffer = { offer ->
                                handlePurchaseOffer(
                                    offer = offer,
                                    snapshot = snapshot,
                                    repository = repository,
                                    catGroups = catGroups,
                                    context = context,
                                    startPos = slotCenterMap[offer.slotIndex] ?: Offset.Zero,
                                    targetPos = deckBadgeCenter,
                                    onSnapshotChanged = onSnapshotChanged,
                                    onLaunchFlight = { activeFlight = it },
                                    onNinaReact = { msg ->
                                        ninaDialogue = msg
                                        ninaReactionPulse++
                                    },
                                    onShowToast = onShowToast
                                )
                            },
                            onInspectOffer = { offer ->
                                LobbyMediaManager.playButtonClick(context)
                                inspectedOffer = offer
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )

                        // Thanh ngang kệ gỗ phân tách 2 tầng trưng bày
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(TbcPalette.GoldMid, Color(0xFF4E2A12))
                                    )
                                )
                        )

                        ShopShelfRow(
                            offers = bottomShelf,
                            rowOffsetIndex = 5,
                            revealWave = showcaseRevealWave,
                            snapshot = snapshot,
                            catGroups = catGroups,
                            iconCache = iconCache,
                            onSlotPositioned = { slotIdx, center ->
                                slotCenterMap[slotIdx] = center
                            },
                            onBuyOffer = { offer ->
                                handlePurchaseOffer(
                                    offer = offer,
                                    snapshot = snapshot,
                                    repository = repository,
                                    catGroups = catGroups,
                                    context = context,
                                    startPos = slotCenterMap[offer.slotIndex] ?: Offset.Zero,
                                    targetPos = deckBadgeCenter,
                                    onSnapshotChanged = onSnapshotChanged,
                                    onLaunchFlight = { activeFlight = it },
                                    onNinaReact = { msg ->
                                        ninaDialogue = msg
                                        ninaReactionPulse++
                                    },
                                    onShowToast = onShowToast
                                )
                            },
                            onInspectOffer = { offer ->
                                LobbyMediaManager.playButtonClick(context)
                                inspectedOffer = offer
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }

            // Lớp hiệu ứng icon bay vào Kho Formation khi vừa mua xong
            val currentFlight = activeFlight
            FlyingPurchaseToDeckOverlay(
                flight = currentFlight,
                iconBmp = currentFlight?.let { iconCache["${it.catId}_0"] },
                onFlightArrived = { finished ->
                    if (activeFlight?.id == finished.id) {
                        activeFlight = null
                    }
                    deckBounceTrigger++
                }
            )

            // Hộp thoại xem nhanh chỉ số Level 1 của món hàng trên kệ
            val inspecting = inspectedOffer
            UnitStatsFormInspectModal(
                visible = inspecting != null,
                catId = inspecting?.catId ?: 0,
                formIndex = 0,
                catGroups = catGroups,
                iconCache = iconCache,
                onEnsureIcon = onEnsureIcon,
                onChangeForm = {},
                onDismiss = { inspectedOffer = null }
            )
        }
    }
}

private fun handlePurchaseOffer(
    offer: ShopOfferItem,
    snapshot: PlayerFormationSnapshot,
    repository: FormationRepository,
    catGroups: List<CatGroup>,
    context: android.content.Context,
    startPos: Offset,
    targetPos: Offset,
    onSnapshotChanged: (PlayerFormationSnapshot) -> Unit,
    onLaunchFlight: (FlyingPurchasedUnitFlight) -> Unit,
    onNinaReact: (String) -> Unit,
    onShowToast: (String) -> Unit
) {
    if (offer.purchased || offer.catId in snapshot.unlockedCatIds) {
        LobbyMediaManager.playButtonClick(context)
        onNinaReact("Đồng minh này đã nằm gọn trong Kho Formation của bạn rồi!")
        return
    }

    val unitName = StoryUnitStatsResolver
        .resolveCatLevel1Stats(catGroups, offer.catId, 0)
        .displayName

    val canAfford = when (offer.currency) {
        ShopCurrency.XP -> snapshot.totalXp >= offer.price
        ShopCurrency.CATFOOD -> snapshot.catfood >= offer.price
    }

    if (!canAfford) {
        LobbyMediaManager.playButtonClick(context)
        val unitLabel = if (offer.currency == ShopCurrency.XP) "XP" else "Catfood"
        onNinaReact("Tiếc quá, bạn chưa đủ ${formatCompactPrice(offer.price)} $unitLabel cho $unitName rồi!")
        onShowToast("Không đủ ${formatCompactPrice(offer.price)} $unitLabel!")
        return
    }

    val (updated, ok) = repository.purchaseShopOffer(offer.slotIndex, catGroups)
    if (ok) {
        LobbyMediaManager.playEquipSfx(context)
        onSnapshotChanged(updated)
        if (startPos != Offset.Zero && targetPos != Offset.Zero) {
            onLaunchFlight(
                FlyingPurchasedUnitFlight(
                    id = System.nanoTime(),
                    catId = offer.catId,
                    unitName = unitName,
                    startRoot = startPos,
                    targetRoot = targetPos
                )
            )
        }
        onNinaReact("Cảm ơn khách quý! $unitName đã được chuyển thẳng vào Kho Đội Hình!")
        onShowToast("Đã chiêu mộ $unitName vào Kho Formation!")
    }
}

@Composable
private fun ShopShelfRow(
    offers: List<ShopOfferItem>,
    rowOffsetIndex: Int,
    revealWave: Int,
    snapshot: PlayerFormationSnapshot,
    catGroups: List<CatGroup>,
    iconCache: Map<String, ImageBitmap>,
    onSlotPositioned: (Int, Offset) -> Unit,
    onBuyOffer: (ShopOfferItem) -> Unit,
    onInspectOffer: (ShopOfferItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        for (i in 0 until 5) {
            val offer = offers.getOrNull(i)
            if (offer != null) {
                ShopShowcaseSlotCard(
                    offer = offer,
                    staggerIndex = rowOffsetIndex + i,
                    revealWave = revealWave,
                    isAlreadyOwned = offer.purchased || offer.catId in snapshot.unlockedCatIds,
                    canAfford = when (offer.currency) {
                        ShopCurrency.XP -> snapshot.totalXp >= offer.price
                        ShopCurrency.CATFOOD -> snapshot.catfood >= offer.price
                    },
                    catGroups = catGroups,
                    iconBmp = iconCache["${offer.catId}_0"],
                    onPositioned = { center -> onSlotPositioned(offer.slotIndex, center) },
                    onClickBuy = { onBuyOffer(offer) },
                    onClickInspect = { onInspectOffer(offer) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ShopShowcaseSlotCard(
    offer: ShopOfferItem,
    staggerIndex: Int,
    revealWave: Int,
    isAlreadyOwned: Boolean,
    canAfford: Boolean,
    catGroups: List<CatGroup>,
    iconBmp: ImageBitmap?,
    onPositioned: (Offset) -> Unit,
    onClickBuy: () -> Unit,
    onClickInspect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val unitName = remember(catGroups, offer.catId) {
        StoryUnitStatsResolver.resolveCatLevel1Stats(catGroups, offer.catId, 0).displayName
    }

    // Hoạt ảnh bày hàng nối đuôi nhau mỗi lần vào Shop hoặc bấm NEXT
    val revealAnim = remember(revealWave, offer.catId) { Animatable(0f) }
    LaunchedEffect(revealWave, offer.catId) {
        revealAnim.snapTo(0f)
        delay(staggerIndex * 42L)
        revealAnim.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium)
        )
    }

    val tierColor = TbcPalette.rarityColor(offer.rarity.rarityCode)
    val isUltraHighlight = offer.rarity.isHighRarityAlert && !isAlreadyOwned

    val infinite = rememberInfiniteTransition(label = "highRarityPulse")
    val auraPulse by infinite.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(780, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraPulse"
    )

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !isAlreadyOwned) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessHigh),
        label = "shopCardPress"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                val p = revealAnim.value
                alpha = p.coerceIn(0f, 1f)
                translationY = (1f - p) * 26.dp.toPx()
                rotationY = (1f - p) * 28f
                scaleX = (0.78f + 0.22f * p) * pressScale
                scaleY = (0.78f + 0.22f * p) * pressScale
            }
            .onGloballyPositioned { coords ->
                onPositioned(coords.boundsInRoot().center)
            }
            .clip(RoundedCornerShape(11.dp))
            .background(
                Brush.verticalGradient(
                    when {
                        isAlreadyOwned -> listOf(Color(0xAA1F2B21), Color(0xCC111712))
                        offer.rarity == ShopUnitRarity.LEGEND_RARE -> listOf(Color(0xFF4A1942), Color(0xFF1F0A1D))
                        offer.rarity == ShopUnitRarity.UBER_RARE -> listOf(Color(0xFF4D320C), Color(0xFF211404))
                        else -> listOf(Color(0xCC331B0E), Color(0xEE180C05))
                    }
                )
            )
            .border(
                width = if (isUltraHighlight) 2.4.dp else 1.6.dp,
                color = when {
                    isAlreadyOwned -> Color(0xFF66BB6A)
                    isUltraHighlight -> tierColor.copy(alpha = auraPulse)
                    else -> tierColor.copy(alpha = 0.85f)
                },
                shape = RoundedCornerShape(11.dp)
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClickBuy
            )
            .padding(horizontal = 5.dp, vertical = 5.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Dòng trên: Nhãn độ hiếm + nút xem nhanh chỉ số (?)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(tierColor)
                        .border(1.dp, TbcPalette.Ink, RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 0.5.dp)
                ) {
                    Text(
                        text = offer.rarity.displayLabel,
                        color = TbcPalette.Ink,
                        fontSize = 6.8.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(0xAA120803))
                        .border(1.dp, TbcPalette.GoldMid.copy(alpha = 0.7f), CircleShape)
                        .clickable { onClickInspect() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "?",
                        color = TbcPalette.GoldTop,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            // Icon Unit ở giữa kệ
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (iconBmp != null) {
                    Image(
                        bitmap = iconBmp,
                        contentDescription = unitName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(54.dp)
                            .alpha(if (isAlreadyOwned) 0.45f else 1f)
                    )
                } else {
                    Text(
                        text = "#${offer.catId}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                if (isAlreadyOwned) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(TbcPalette.GreenBot.copy(alpha = 0.92f))
                            .border(1.4.dp, TbcPalette.Ink, RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "ĐÃ MUA",
                            color = Color.White,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            // Tên Unit
            Text(
                text = unitName,
                color = if (isAlreadyOwned) TbcPalette.CreamBot else Color.White,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            // Bảng giá dưới đáy thẻ (1M XP hoặc 300/1200/3000/5000 CF)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(21.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        Brush.verticalGradient(
                            when {
                                isAlreadyOwned -> listOf(Color(0xFF37474F), Color(0xFF263238))
                                !canAfford -> listOf(Color(0xFF5D4037), Color(0xFF3E2723))
                                offer.currency == ShopCurrency.XP -> listOf(TbcPalette.GoldTop, TbcPalette.GoldBot)
                                else -> listOf(Color(0xFFFF7043), Color(0xFFD84315))
                            }
                        )
                    )
                    .border(1.2.dp, TbcPalette.Ink, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isAlreadyOwned) {
                        "TRONG KHO"
                    } else {
                        "${formatCompactPrice(offer.price)} ${offer.currency.shortLabel}"
                    },
                    color = if (isAlreadyOwned) Color(0xFFB0BEC5) else Color.White,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun ShopCurrencyPill(
    label: String,
    valueText: String,
    accentColor: Color
) {
    Row(
        modifier = Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(TbcPalette.WoodDark)
            .border(1.8.dp, accentColor.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            color = accentColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black
        )
        TbcOutlinedText(
            text = valueText,
            fontSize = 11.sp,
            fillColor = Color.White,
            outlineColor = TbcPalette.Ink,
            strokeWidthDp = 2.dp
        )
    }
}

private fun formatCompactPrice(price: Int): String {
    return if (price >= 1_000_000 && price % 1_000_000 == 0) {
        "${price / 1_000_000}M"
    } else {
        NumberFormat.getNumberInstance(Locale.US).format(price)
    }
}

private fun formatShopCountdown(remainingMs: Long): String {
    val totalSec = (remainingMs / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
}
