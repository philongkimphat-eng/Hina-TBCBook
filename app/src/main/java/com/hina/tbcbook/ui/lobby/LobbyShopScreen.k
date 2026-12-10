package com.hina.tbcbook.ui.lobby

import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.anim.UnitAnimBundle
import com.hina.tbcbook.core.anim.UnitAnimRenderer
import com.hina.tbcbook.core.assets.IconPackLoader
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.formation.FormationRepository
import com.hina.tbcbook.ui.formation.FormationRules
import com.hina.tbcbook.ui.formation.ShopOfferItem
import com.hina.tbcbook.ui.formation.ShopUnitRarity
import com.hina.tbcbook.ui.story.StoryUnitStatsResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

private enum class ShopSectionTab {
    XP_SHOP,
    GACHA_LOCKED
}

@Composable
fun LobbyShopScreen(
    catGroups: List<CatGroup>,
    animLoader: AnimPackLoader?,
    iconLoader: IconPackLoader? = null,
    currencyIcons: List<ImageBitmap> = emptyList(),
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val repository = remember(context) { FormationRepository(context) }

    var resolvedCurrencyIcons by remember(currencyIcons) { mutableStateOf(currencyIcons) }
    LaunchedEffect(currencyIcons.isEmpty()) {
        if (resolvedCurrencyIcons.isEmpty()) {
            resolvedCurrencyIcons = withContext(Dispatchers.IO) {
                LobbyMediaManager(context).loadCurrencyIcons(maxCount = 2)
            }
        }
    }

    var snapshot by remember(catGroups) {
        mutableStateOf(repository.loadSnapshot(catGroups, System.currentTimeMillis()))
    }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var activeTab by remember { mutableStateOf(ShopSectionTab.XP_SHOP) }
    var selectedOffer by remember { mutableStateOf<ShopOfferItem?>(null) }
    var toastText by remember { mutableStateOf<String?>(null) }

    // Đồng hồ đếm ngược 4 tiếng & tự động xoay vòng 10 unit khi chạm 00:00:00
    LaunchedEffect(catGroups) {
        while (true) {
            delay(1000L)
            val current = System.currentTimeMillis()
            nowMillis = current
            if (current >= snapshot.shopNextResetEpochMs) {
                snapshot = repository.loadSnapshot(catGroups, current)
            }
        }
    }

    LaunchedEffect(toastText) {
        if (toastText != null) {
            delay(1700L)
            toastText = null
        }
    }

    // Nạp animation IDLE cho Unit 089 đứng trong quầy hàng
    var shopkeeper089Bundle by remember(animLoader) { mutableStateOf<UnitAnimBundle?>(null) }
    LaunchedEffect(animLoader) {
        if (animLoader == null) return@LaunchedEffect
        shopkeeper089Bundle = withContext(Dispatchers.IO) {
            animLoader.loadCatAnim(FormationRules.TUTORIAL_GUIDE_089_ID, 1)
                ?: animLoader.loadCatAnim(FormationRules.TUTORIAL_GUIDE_089_ID, 2)
                ?: animLoader.loadCatAnim(FormationRules.TUTORIAL_GUIDE_089_ID, 0)
        }
    }

    var shopkeeperIdleFrame by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(shopkeeper089Bundle?.key) {
        if (shopkeeper089Bundle == null) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    shopkeeperIdleFrame += dt * 30f
                }
                lastNanos = now
            }
        }
    }

    // Nạp icon cho 10 unit đang bày bán trong SHOP
    val offerIcons = remember { mutableStateMapOf<Int, ImageBitmap>() }
    LaunchedEffect(snapshot.shopOffers, iconLoader, animLoader) {
        for (offer in snapshot.shopOffers) {
            if (!offerIcons.containsKey(offer.catId)) {
                val bmp = withContext(Dispatchers.IO) {
                    StoryUnitStatsResolver.loadUnitIconBitmap(
                        context = context,
                        iconLoader = iconLoader,
                        animLoader = animLoader,
                        catId = offer.catId,
                        formIndex = 0
                    )
                }
                if (bmp != null) {
                    offerIcons[offer.catId] = bmp
                }
            }
        }
    }

    BackHandler(enabled = true) {
        LobbyMediaManager.playButtonClick(context)
        if (selectedOffer != null) {
            selectedOffer = null
        } else {
            onBack()
        }
    }

    fun resolveUnitName(catId: Int): String {
        val grp = catGroups.firstOrNull { it.id == catId }
        val name = grp?.forms?.firstOrNull()?.name
        return if (!name.isNullOrBlank()) {
            name
        } else {
            StoryUnitStatsResolver.resolveCatLevel1Stats(catGroups, catId, 0).displayName
        }
    }

    val remainingMs = (snapshot.shopNextResetEpochMs - nowMillis).coerceAtLeast(0L)
    val countdownText = remember(remainingMs) {
        val totalSec = remainingMs / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    val formattedXp = remember(snapshot.totalXp) {
        NumberFormat.getNumberInstance(Locale.US).format(snapshot.totalXp)
    }
    val formattedCatfood = remember(snapshot.catfood) {
        NumberFormat.getNumberInstance(Locale.US).format(snapshot.catfood)
    }

    val skewPx = with(density) { 10.dp.toPx() }
    val ribbonShape = remember(skewPx) { slantedRibbonShape(skewPx) }
    val shopkeeperMetrics = remember(shopkeeper089Bundle?.key) {
        shopkeeper089Bundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
    }
    val unitPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF4C2B14), Color(0xFF281408), Color(0xFF120803))
                )
            )
    ) {
        // Sọc nền comic TBC
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stripeW = 32.dp.toPx()
            val gap = 68.dp.toPx()
            var x = -size.height
            while (x < size.width + size.height) {
                val p = Path().apply {
                    moveTo(x, 0f)
                    lineTo(x + stripeW, 0f)
                    lineTo(x + stripeW - size.height * 0.52f, size.height)
                    lineTo(x - size.height * 0.52f, size.height)
                    close()
                }
                drawPath(p, color = Color(0x0DFFD54F))
                x += gap
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // =====================================================================
            // 1. TOP BAR: Quay lại | Tiêu đề SHOP | Thanh tiền tệ XP & Catfood | Nhạc & Sảnh
            // =====================================================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShopActionPill(
                        text = "QUAY LẠI",
                        bgTop = TBC_CREAM_TOP,
                        bgBot = TBC_CREAM_BOT,
                        fillColor = TBC_INK,
                        outlinedText = false,
                        onClick = {
                            LobbyMediaManager.playButtonClick(context)
                            onBack()
                        }
                    )

                    Box {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .offset(x = 2.dp, y = 2.5.dp)
                                .clip(ribbonShape)
                                .background(TBC_INK)
                        )
                        Row(
                            modifier = Modifier
                                .clip(ribbonShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF80CBC4), Color(0xFF00897B), Color(0xFF004D40))
                                    )
                                )
                                .border(2.4.dp, TBC_INK, ribbonShape)
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Canvas(modifier = Modifier.size(16.dp)) {
                                drawComicGlyph(LobbyIconKind.SHOP, TBC_INK)
                            }
                            OutlinedComicText(
                                text = "UNIT SHOP",
                                fontSize = 14.sp,
                                fillColor = Color.White,
                                strokeWidthDp = 2.8.dp
                            )
                        }
                    }
                }

                // Đồng bộ thanh tiền tệ XP thật và Catfood thật
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CurrencySlotBar(
                        iconBitmap = resolvedCurrencyIcons.getOrNull(0),
                        badgeLabel = "XP",
                        valueText = formattedXp,
                        valueColor = TBC_GOLD_TOP,
                        slotWidth = 136.dp
                    )
                    CurrencySlotBar(
                        iconBitmap = resolvedCurrencyIcons.getOrNull(1),
                        badgeLabel = "CF",
                        valueText = formattedCatfood,
                        valueColor = Color(0xFFFF80AB),
                        slotWidth = 108.dp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    TopComicIconButton(
                        label = if (isMuted) "TẮT" else "NHẠC",
                        icon = LobbyIconKind.MUSIC,
                        bgTop = if (isMuted) Color(0xFFB0BEC5) else Color(0xFF81D4FA),
                        bgBot = if (isMuted) Color(0xFF546E7A) else Color(0xFF0288D1),
                        onClick = {
                            LobbyMediaManager.playButtonClick(context)
                            onToggleMute()
                        }
                    )
                    ShopActionPill(
                        text = "SẢNH",
                        bgTop = Color(0xFFFF8A65),
                        bgBot = Color(0xFFD84315),
                        fillColor = Color.White,
                        outlinedText = true,
                        onClick = {
                            LobbyMediaManager.playButtonClick(context)
                            onHome()
                        }
                    )
                }
            }

            // =====================================================================
            // 2. NỘI DUNG CHÍNH: TRÁI (QUẦY HÀNG UNIT 089 IDLE) | PHẢI (10 UNIT + TAB)
            // =====================================================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // CỘT TRÁI: Quầy hàng với Unit 089 đứng chạy animation IDLE
                Column(
                    modifier = Modifier
                        .weight(0.32f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.verticalGradient(listOf(TBC_WOOD_MID, TBC_WOOD_DARK))
                        )
                        .border(2.6.dp, TBC_GOLD_MID, RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Mái hiên cửa tiệm
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFFD84315), Color(0xFFFF8F00), Color(0xFFD84315))
                                )
                            )
                            .border(2.dp, TBC_INK, RoundedCornerShape(8.dp))
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        OutlinedComicText(
                            text = "QUẦY HÀNG BÍ ẨN • ???",
                            fontSize = 11.5.sp,
                            fillColor = TBC_GOLD_TOP,
                            strokeWidthDp = 2.4.dp
                        )
                    }

                    // Sân khấu quầy hàng vẽ Unit 089 chạy animation IDLE
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color(0xFF231309),
                                    0.72f to Color(0xFF3E2414),
                                    0.73f to Color(0xFF6D4C41),
                                    1.0f to Color(0xFF4E342E)
                                )
                            )
                            .border(2.dp, TBC_INK, RoundedCornerShape(10.dp))
                    ) {
                        val bundle = shopkeeper089Bundle
                        val metrics = shopkeeperMetrics
                        if (bundle != null && metrics != null) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val idleAnim = bundle.animations[AnimType.IDLE]
                                    ?: bundle.animations[AnimType.WALK]
                                    ?: bundle.animations.values.firstOrNull()
                                val totalF = (idleAnim?.totalFrames ?: 1).coerceAtLeast(1)
                                val frame = shopkeeperIdleFrame % totalF

                                val bw = metrics.bodyBounds.width().coerceAtLeast(48f)
                                val bh = metrics.bodyBounds.height().coerceAtLeast(48f)
                                val scale = minOf((size.width * 0.78f) / bw, (size.height * 0.72f) / bh)
                                    .coerceIn(0.24f * density, 1.5f * density)

                                val counterTopY = size.height * 0.74f
                                val centerX = size.width * 0.50f
                                val originX = centerX + metrics.anchorOffsetX * scale
                                val originY = counterTopY - metrics.bodyBounds.bottom * scale

                                drawIntoCanvas { c ->
                                    UnitAnimRenderer.drawUnitFrame(
                                        canvas = c.nativeCanvas,
                                        bundle = bundle,
                                        anim = idleAnim,
                                        frame = frame,
                                        originX = originX,
                                        originY = originY,
                                        renderScale = scale,
                                        flipHorizontal = true,
                                        paint = unitPaint
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "UNIT #089",
                                color = TBC_GOLD_TOP,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }

                        // Mặt quầy gỗ phía trước
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(32.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF8D6E63), Color(0xFF4E342E))
                                    )
                                )
                                .border(1.8.dp, TBC_INK, RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "\"Chào mừng! Hàng mới về mỗi 4 tiếng!\"",
                                color = TBC_CREAM_TOP,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                    }

                    // Bảng niêm yết tỉ lệ xuất hiện & giá XP
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x99160B04))
                            .border(1.4.dp, TBC_GOLD_MID.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ShopRateLine(
                            label = "Rare (${ShopUnitRarity.RARE.weightPercent}%)",
                            price = "100,000 XP",
                            color = TbcPalette.rarityColor(2)
                        )
                        ShopRateLine(
                            label = "Super Rare (${ShopUnitRarity.SUPER_RARE.weightPercent}%)",
                            price = "500,000 XP",
                            color = TbcPalette.rarityColor(3)
                        )
                        ShopRateLine(
                            label = "Uber Rare (${ShopUnitRarity.UBER_RARE.weightPercent}%)",
                            price = "5,000,000 XP",
                            color = TbcPalette.rarityColor(4)
                        )
                    }
                }

                // CỘT PHẢI: Tab XP SHOP / GACHA (Tạm khóa) + Đồng hồ 4h + 10 ô Unit
                Column(
                    modifier = Modifier
                        .weight(0.68f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xDE1E1007))
                        .border(2.4.dp, TBC_GOLD_MID, RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Thanh Tab & Đồng hồ đếm ngược 4 tiếng
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Tab 1: XP SHOP (10 unit)
                            Box(
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (activeTab == ShopSectionTab.XP_SHOP) TBC_GOLD_MID else Color(0xFF2D1A0E)
                                    )
                                    .border(2.dp, TBC_INK, RoundedCornerShape(8.dp))
                                    .clickable {
                                        LobbyMediaManager.playButtonClick(context)
                                        activeTab = ShopSectionTab.XP_SHOP
                                    }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "XP SHOP (10 UNIT)",
                                    color = if (activeTab == ShopSectionTab.XP_SHOP) TBC_INK else Color.White,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }

                            // Tab 2: GACHA dành cho Legend Rare đang tạm khóa chưa sử dụng
                            Box(
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF263238))
                                    .border(1.8.dp, Color(0xFF607D8B), RoundedCornerShape(8.dp))
                                    .clickable {
                                        LobbyMediaManager.playButtonClick(context)
                                        toastText = "GACHA (Legend Rare) — Đang tạm khóa chưa sử dụng!"
                                    }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "🔒 GACHA • LEGEND RARE",
                                    color = Color(0xFFCFD8DC),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }

                        // Đồng hồ đếm ngược 4 tiếng
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF140A04))
                                .border(1.6.dp, TBC_GOLD_TOP, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "RESET: $countdownText",
                                color = TBC_GOLD_TOP,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    // Lưới 10 ô Unit bày bán (5 cột x 2 hàng trên màn hình ngang)
                    if (snapshot.shopOffers.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Đang tải danh sách hàng hóa...",
                                color = TBC_CREAM_TOP,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(5),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            items(snapshot.shopOffers, key = { it.slotIndex }) { offer ->
                                val isSold = offer.purchased || offer.catId in snapshot.unlockedCatIds
                                val rarityColor = TbcPalette.rarityColor(offer.rarity.rarityCode)
                                val iconBmp = offerIcons[offer.catId]
                                val unitName = resolveUnitName(offer.catId)
                                val priceFormatted = NumberFormat.getNumberInstance(Locale.US).format(offer.xpPrice)

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSold) {
                                                Brush.verticalGradient(listOf(Color(0xFF263238), Color(0xFF161D22)))
                                            } else {
                                                Brush.verticalGradient(listOf(TBC_CREAM_TOP, TBC_CREAM_BOT))
                                            }
                                        )
                                        .border(
                                            width = 2.dp,
                                            color = if (isSold) Color(0xFF546E7A) else rarityColor,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            LobbyMediaManager.playButtonClick(context)
                                            if (isSold) {
                                                toastText = "$unitName đã có trong Kho của bạn!"
                                            } else {
                                                selectedOffer = offer
                                            }
                                        }
                                        .padding(5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    // Nhãn độ hiếm
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(rarityColor)
                                            .padding(vertical = 1.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = offer.rarity.displayLabel,
                                            color = TBC_INK,
                                            fontSize = 7.5.sp,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Icon unit trần trụi
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .padding(vertical = 2.dp)
                                            .alpha(if (isSold) 0.45f else 1f),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (iconBmp != null) {
                                            Image(
                                                bitmap = iconBmp,
                                                contentDescription = unitName,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                text = "#${offer.catId}",
                                                color = if (isSold) Color.White else TBC_INK,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black
                                            )
                                        }
                                    }

                                    Text(
                                        text = unitName,
                                        color = if (isSold) Color(0xFFCFD8DC) else TBC_INK,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(if (isSold) Color(0xFF37474F) else TBC_WOOD_DARK)
                                            .padding(vertical = 2.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (isSold) "ĐÃ SỞ HỮU" else "$priceFormatted XP",
                                            color = if (isSold) Color(0xFF69F0AE) else TBC_GOLD_TOP,
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 1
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
        // 3. HỘP XÁC NHẬN MUA UNIT BẰNG XP
        // =====================================================================
        val offerToBuy = selectedOffer
        if (offerToBuy != null) {
            val unitName = resolveUnitName(offerToBuy.catId)
            val lv1Stats = remember(catGroups, offerToBuy.catId) {
                StoryUnitStatsResolver.resolveCatLevel1Stats(catGroups, offerToBuy.catId, 0)
            }
            val iconBmp = offerIcons[offerToBuy.catId]
            val priceStr = NumberFormat.getNumberInstance(Locale.US).format(offerToBuy.xpPrice)
            val canAfford = snapshot.totalXp >= offerToBuy.xpPrice

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xBD0D0704))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { selectedOffer = null }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(360.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.verticalGradient(listOf(TBC_WOOD_MID, TBC_WOOD_DARK)))
                        .border(2.8.dp, TBC_GOLD_MID, RoundedCornerShape(16.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    OutlinedComicText(
                        text = "XÁC NHẬN CHIÊU MỘ UNIT",
                        fontSize = 15.sp,
                        fillColor = TBC_GOLD_TOP,
                        strokeWidthDp = 2.6.dp
                    )

                    if (iconBmp != null) {
                        Image(
                            bitmap = iconBmp,
                            contentDescription = unitName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(66.dp)
                        )
                    }

                    Text(
                        text = "$unitName (${offerToBuy.rarity.displayLabel})",
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Chỉ số Lv.1 gốc: HP ${lv1Stats.maxHp} • ATK ${lv1Stats.primaryDamage} • Range ${lv1Stats.attackRange}",
                        color = TBC_CREAM_TOP,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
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
                                .background(Color(0xFF455A64))
                                .border(2.dp, TBC_INK, RoundedCornerShape(9.dp))
                                .clickable {
                                    LobbyMediaManager.playButtonClick(context)
                                    selectedOffer = null
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            OutlinedComicText(
                                text = "HỦY",
                                fontSize = 12.sp,
                                fillColor = Color.White,
                                strokeWidthDp = 2.2.dp
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1.3f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (canAfford) Color(0xFF00A859) else Color(0xFF37474F)
                                )
                                .border(2.dp, TBC_INK, RoundedCornerShape(9.dp))
                                .clickable(enabled = canAfford) {
                                    val (updatedSnap, ok) = repository.purchaseShopOffer(
                                        offerSlotIndex = offerToBuy.slotIndex,
                                        allCatGroups = catGroups
                                    )
                                    if (ok) {
                                        LobbyMediaManager.playUpgradeSfx(context)
                                        snapshot = updatedSnap
                                        selectedOffer = null
                                        toastText = "Đã mua $unitName vào Kho Đội Hình!"
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            OutlinedComicText(
                                text = if (canAfford) "MUA • $priceStr XP" else "KHÔNG ĐỦ XP",
                                fontSize = 11.5.sp,
                                fillColor = if (canAfford) TBC_GOLD_TOP else Color(0xFFB0BEC5),
                                strokeWidthDp = 2.2.dp
                            )
                        }
                    }
                }
            }
        }

        // Toast thông báo
        AnimatedVisibility(
            visible = toastText != null,
            enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { -it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 54.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(TBC_WOOD_DARK.copy(alpha = 0.95f))
                    .border(2.5.dp, TBC_GOLD_MID, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                OutlinedComicText(
                    text = toastText.orEmpty(),
                    fontSize = 12.sp,
                    fillColor = TBC_GOLD_TOP,
                    strokeWidthDp = 2.4.dp
                )
            }
        }
    }
}

@Composable
private fun ShopRateLine(
    label: String,
    price: String,
    color: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Black
        )
        Text(
            text = price,
            color = TBC_GOLD_TOP,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Black
        )
    }
}

@Composable
private fun ShopActionPill(
    text: String,
    bgTop: Color,
    bgBot: Color,
    fillColor: Color,
    outlinedText: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
            .border(2.2.dp, TBC_INK, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        if (outlinedText) {
            OutlinedComicText(
                text = text,
                fontSize = 11.sp,
                fillColor = fillColor,
                strokeWidthDp = 2.4.dp
            )
        } else {
            Text(
                text = text,
                color = fillColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}
