package com.hina.tbcbook.ui.formation

import android.graphics.Paint
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.anim.UnitAnimBundle
import com.hina.tbcbook.core.anim.UnitAnimRenderer
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.common.tbcSlantedShape
import com.hina.tbcbook.ui.lobby.LobbyMediaManager

/**
 * Sân khấu trung tâm kiểu Blue Archive:
 * - Áp dụng CÙNG MỘT hệ số tỷ lệ thực tế (sharedWorldScale) cho cả 3 nhân vật:
 *   Eva Unit-02 cao vượt trội so với Crazed Bahamut Cat đúng như kích thước thật trong game,
 *   vừa vặn trọn vẹn từ đầu tới chân trong khung spotlight mà không đè lên thanh TopBar.
 */
@Composable
fun FormationHeroStage(
    snapshot: PlayerFormationSnapshot,
    playerUsername: String,
    heroWalkBundles: Map<String, UnitAnimBundle>,
    walkFrame: Float,
    onTapHeroSlot: (slotIndex: Int) -> Unit,
    onSwapHeroSlots: (fromSlotIndex: Int, toSlotIndex: Int) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    var draggingFromSlot by remember { mutableIntStateOf(-1) }
    var dragFingerRoot by remember { mutableStateOf(Offset.Zero) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    val slotBoundsMap = remember { mutableStateMapOf<Int, Rect>() }

    val orderedSlots = remember(snapshot.heroSlots) {
        listOf(
            snapshot.leftHeroSlot,
            snapshot.centerHeroSlot,
            snapshot.rightHeroSlot
        )
    }

    val infinite = rememberInfiniteTransition(label = "heroStageAura")
    val pedestalPulse by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pedestalPulse"
    )

    // Đo kích thước gốc (raw animation bounds) của toàn bộ hero đã nạp để giữ tỷ lệ thật 1:1 giữa các con
    val worldBoundsSummary = remember(heroWalkBundles.keys.toSet(), snapshot.heroSlots) {
        var maxRawH = 380f // Trần chuẩn theo chiều cao thực của Eva Unit-02 trong game
        var maxEquippedRawW = 210f
        heroWalkBundles.values.forEach { bundle ->
            val m = UnitAnimRenderer.measureCanonicalMetrics(bundle)
            if (m.bodyBounds.height() > maxRawH) {
                maxRawH = m.bodyBounds.height()
            }
        }
        orderedSlots.forEach { slot ->
            if (slot.isOccupied) {
                heroWalkBundles["${slot.catId}_${slot.formIndex}"]?.let { bundle ->
                    val m = UnitAnimRenderer.measureCanonicalMetrics(bundle)
                    if (m.bodyBounds.width() > maxEquippedRawW) {
                        maxEquippedRawW = m.bodyBounds.width()
                    }
                }
            }
        }
        maxRawH to maxEquippedRawW
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        val stageHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(140f)
        val stageWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(240f)
        val columnWidthPx = ((stageWidthPx - with(density) { 56.dp.toPx() }) / 3f).coerceAtLeast(72f)

        val groundBottomOffsetPx = with(density) { 26.dp.toPx() }
        val topClearancePx = with(density) { 4.dp.toPx() }
        val usableVerticalPx = (stageHeightPx - groundBottomOffsetPx - topClearancePx).coerceAtLeast(110f)

        val (tallestRawHeight, widestEquippedRawWidth) = worldBoundsSummary
        val scaleByHeight = usableVerticalPx / tallestRawHeight
        val scaleByWidth = (columnWidthPx * 1.16f) / widestEquippedRawWidth

        // Hệ số thu phóng đồng nhất cho mọi unit trên sân khấu -> giữ nguyên chênh lệch chiều cao thật trong game
        val sharedWorldScale = minOf(scaleByHeight, scaleByWidth)
            .coerceIn(0.26f * density.density, 1.15f * density.density)

        // Sàn đội hình chiến thuật phía dưới chân 3 nhân vật
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.94f)
                .height(74.dp)
        ) {
            val w = size.width
            val h = size.height
            val inset = w * 0.08f
            val deckPath = Path().apply {
                moveTo(inset, 0f)
                lineTo(w - inset, 0f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = deckPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0x554E2C16),
                        Color(0xCC2B160A),
                        Color(0xEE1A0F07)
                    )
                )
            )
            drawPath(
                path = deckPath,
                color = TbcPalette.GoldMid.copy(alpha = 0.55f),
                style = Stroke(width = 2.dp.toPx())
            )
        }

        // Hàng 3 vị trí đứng trung tâm
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.Bottom
        ) {
            orderedSlots.forEach { slot ->
                val isUnlocked = snapshot.isHeroSlotUnlocked(slot.slotIndex)
                val isCenterControl = slot.slotIndex == FormationRules.HERO_SLOT_CENTER
                val isBahamut = slot.isOccupied && slot.catId == FormationRules.DEFAULT_BAHAMUT_ID
                val bundle = heroWalkBundles["${slot.catId}_${slot.formIndex}"]

                val isBeingDragged = draggingFromSlot == slot.slotIndex
                val isDropHovered = draggingFromSlot >= 0 &&
                    draggingFromSlot != slot.slotIndex &&
                    slotBoundsMap[slot.slotIndex]?.inflate(24f)?.contains(dragFingerRoot) == true

                val badgeLabel = when {
                    isBahamut -> playerUsername
                    !isUnlocked && slot.slotIndex == FormationRules.HERO_SLOT_LEFT -> "KHÓA • TUTORIAL"
                    !isUnlocked -> "KHÓA"
                    slot.slotIndex == FormationRules.HERO_SLOT_LEFT && slot.isOccupied -> "ĐỒNG MINH HỖ TRỢ"
                    slot.slotIndex == FormationRules.HERO_SLOT_LEFT -> "TRỐNG • CHẠM LẮP"
                    isCenterControl && slot.isOccupied -> "ĐỘI TRƯỞNG"
                    else -> "CHẠM CHỌN"
                }

                HeroStageColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .zIndex(if (isBeingDragged) 20f else if (isCenterControl) 5f else 1f),
                    slot = slot,
                    isUnlocked = isUnlocked,
                    isCenterControl = isCenterControl,
                    isBahamut = isBahamut,
                    badgeLabel = badgeLabel,
                    walkBundle = bundle,
                    walkFrame = walkFrame,
                    sharedWorldScale = sharedWorldScale,
                    pedestalPulse = pedestalPulse,
                    isBeingDragged = isBeingDragged,
                    dragOffset = if (isBeingDragged) dragDelta else Offset.Zero,
                    isDropHovered = isDropHovered,
                    onBoundsChanged = { rect ->
                        slotBoundsMap[slot.slotIndex] = rect
                    },
                    onTap = {
                        LobbyMediaManager.playButtonClick(context)
                        if (!isUnlocked) {
                            onShowToast(
                                if (slot.slotIndex == FormationRules.HERO_SLOT_LEFT) {
                                    "Hoàn thành Tutorial để mở khóa ô hỗ trợ bên trái!"
                                } else {
                                    "Ô bên phải hiện đang khóa!"
                                }
                            )
                        } else {
                            onTapHeroSlot(slot.slotIndex)
                        }
                    },
                    onDragStart = { startRoot ->
                        if (!isUnlocked || !slot.isOccupied) return@HeroStageColumn
                        LobbyMediaManager.playButtonClick(context)
                        draggingFromSlot = slot.slotIndex
                        dragFingerRoot = startRoot
                        dragDelta = Offset.Zero
                    },
                    onDragMove = { delta ->
                        dragDelta += delta
                        dragFingerRoot += delta
                    },
                    onDragEnd = {
                        val fromIdx = draggingFromSlot
                        val dropPoint = dragFingerRoot
                        draggingFromSlot = -1
                        dragDelta = Offset.Zero

                        if (fromIdx >= 0) {
                            val targetEntry = slotBoundsMap.entries.firstOrNull { (_, rect) ->
                                rect.inflate(28f).contains(dropPoint)
                            }
                            if (targetEntry != null && targetEntry.key != fromIdx) {
                                val targetIdx = targetEntry.key
                                if (!snapshot.isHeroSlotUnlocked(targetIdx)) {
                                    onShowToast(
                                        if (targetIdx == FormationRules.HERO_SLOT_LEFT) {
                                            "Hoàn thành Tutorial để mở khóa ô Trái!"
                                        } else {
                                            "Ô bên phải hiện đang khóa!"
                                        }
                                    )
                                } else {
                                    LobbyMediaManager.playEquipSfx(context)
                                    onSwapHeroSlots(fromIdx, targetIdx)
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        draggingFromSlot = -1
                        dragDelta = Offset.Zero
                    }
                )
            }
        }
    }
}

@Composable
private fun HeroStageColumn(
    modifier: Modifier = Modifier,
    slot: FormationHeroSlot,
    isUnlocked: Boolean,
    isCenterControl: Boolean,
    isBahamut: Boolean,
    badgeLabel: String,
    walkBundle: UnitAnimBundle?,
    walkFrame: Float,
    sharedWorldScale: Float,
    pedestalPulse: Float,
    isBeingDragged: Boolean,
    dragOffset: Offset,
    isDropHovered: Boolean,
    onBoundsChanged: (Rect) -> Unit,
    onTap: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
) {
    val density = LocalDensity.current
    val unitPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val metrics = remember(walkBundle?.key) {
        walkBundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
    }
    var myBoundsInRoot by remember(slot.slotIndex) { mutableStateOf(Rect.Zero) }

    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val tapBounce by animateFloatAsState(
        targetValue = if (isPressed && !isBeingDragged) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "heroTapBounce"
    )

    val skewPx = with(density) { 8.dp.toPx() }
    val plateShape = remember(skewPx) { tbcSlantedShape(skewPx) }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = tapBounce
                scaleY = tapBounce
            }
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                myBoundsInRoot = b
                onBoundsChanged(b)
            }
            .pointerInput(slot.slotIndex, slot.catId, isUnlocked) {
                if (!isUnlocked || !slot.isOccupied) return@pointerInput
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        onDragStart(myBoundsInRoot.topLeft + localOffset)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDragMove(dragAmount)
                    },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragCancel() }
                )
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onTap
            )
            .padding(bottom = 8.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // 1. Đĩa bệ đứng kiểu Blue Archive dưới chân nhân vật
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.76f)
                .height(32.dp)
        ) {
            val ringColor = when {
                isDropHovered -> TbcPalette.GreenTop
                isBeingDragged -> TbcPalette.GoldTop
                !isUnlocked -> Color(0xFF607D8B)
                isCenterControl -> TbcPalette.GoldMid
                else -> TbcPalette.CreamBot
            }
            val pulseAlpha = if (isCenterControl || isDropHovered) {
                (0.24f * pedestalPulse).coerceIn(0.16f, 0.42f)
            } else {
                0.22f
            }

            drawOval(
                color = ringColor.copy(alpha = if (isDropHovered || isBeingDragged) 0.45f else pulseAlpha),
                topLeft = Offset(0f, size.height * 0.18f),
                size = Size(size.width, size.height * 0.72f)
            )
            drawOval(
                color = ringColor,
                topLeft = Offset(0f, size.height * 0.18f),
                size = Size(size.width, size.height * 0.72f),
                style = Stroke(width = if (isCenterControl || isDropHovered) 2.8.dp.toPx() else 2.dp.toPx())
            )
            drawOval(
                color = TbcPalette.Ink.copy(alpha = 0.65f),
                topLeft = Offset(size.width * 0.16f, size.height * 0.30f),
                size = Size(size.width * 0.68f, size.height * 0.48f)
            )
        }

        // 2. Nhân vật đứng chạy animation WALK với sharedWorldScale đồng nhất
        if (!isUnlocked) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TbcPalette.WoodDark.copy(alpha = 0.9f))
                        .border(2.dp, TbcPalette.Ink, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "🔒", fontSize = 19.sp)
                }
            }
        } else if (slot.isOccupied && walkBundle != null && metrics != null) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = dragOffset.x
                        translationY = dragOffset.y - (if (isBeingDragged) 14.dp.toPx() else 0f)
                        scaleX = if (isBeingDragged) 1.06f else 1f
                        scaleY = if (isBeingDragged) 1.06f else 1f
                    }
            ) {
                val walkAnim = walkBundle.animations[AnimType.WALK]
                    ?: walkBundle.animations[AnimType.IDLE]
                    ?: walkBundle.animations.values.firstOrNull()
                val totalF = (walkAnim?.totalFrames ?: 1).coerceAtLeast(1)
                val frame = walkFrame % totalF

                val groundY = size.height - 18.dp.toPx()
                val centerX = size.width * 0.50f
                val originX = centerX + metrics.anchorOffsetX * sharedWorldScale
                val originY = groundY - metrics.bodyBounds.bottom * sharedWorldScale

                drawIntoCanvas { c ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = c.nativeCanvas,
                        bundle = walkBundle,
                        anim = walkAnim,
                        frame = frame,
                        originX = originX,
                        originY = originY,
                        renderScale = sharedWorldScale,
                        flipHorizontal = true,
                        paint = unitPaint
                    )
                }
            }
        } else if (slot.isOccupied) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(TbcPalette.WoodDark)
                    .border(2.dp, TbcPalette.GoldMid, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                TbcOutlinedText(
                    text = "UNIT #${slot.catId}",
                    fontSize = 11.sp,
                    fillColor = Color.White,
                    strokeWidthDp = 2.2.dp
                )
            }
        } else {
            // Ô trống đã mở khóa (ví dụ Ô Trái sau khi xong Tutorial)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TbcPalette.WoodDark.copy(alpha = 0.82f))
                    .border(2.dp, TbcPalette.GoldMid, RoundedCornerShape(10.dp))
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TbcOutlinedText(
                    text = "+ THÊM ĐỒNG MINH",
                    fontSize = 9.5.sp,
                    fillColor = TbcPalette.GoldTop,
                    strokeWidthDp = 2.2.dp
                )
            }
        }

        // 3. Bảng tên / Vai trò gắn dưới chân mỗi nhân vật
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (isCenterControl) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(TbcPalette.OrangeHot)
                        .border(1.4.dp, TbcPalette.Ink, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 0.5.dp)
                ) {
                    Text(
                        text = "★ ĐIỀU KHIỂN",
                        color = Color.White,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(plateShape)
                    .background(
                        when {
                            isBahamut -> Brush.verticalGradient(
                                listOf(TbcPalette.GoldTop, TbcPalette.GoldMid, TbcPalette.GoldBot)
                            )
                            isCenterControl -> Brush.verticalGradient(
                                listOf(TbcPalette.CreamTop, TbcPalette.CreamBot)
                            )
                            isUnlocked -> Brush.verticalGradient(
                                listOf(TbcPalette.WoodMid, TbcPalette.WoodDark)
                            )
                            else -> Brush.verticalGradient(
                                listOf(Color(0xFF455A64), Color(0xFF263238))
                            )
                        }
                    )
                    .border(2.dp, TbcPalette.Ink, plateShape)
                    .padding(horizontal = 11.dp, vertical = 2.dp)
            ) {
                TbcOutlinedText(
                    text = badgeLabel,
                    fontSize = if (isBahamut || isCenterControl) 10.sp else 8.5.sp,
                    fillColor = when {
                        isBahamut -> Color.White
                        isCenterControl -> TbcPalette.GoldTop
                        isUnlocked -> TbcPalette.CreamTop
                        else -> Color(0xFFCFD8DC)
                    },
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.4.dp
                )
            }
        }
    }
}
