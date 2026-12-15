package com.hina.tbcbook.ui.formation

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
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
 * - 3 nhân vật đứng ở trung tâm màn hình trên 3 bệ đội hình.
 * - Không cắt khung (clip) để nhân vật quá cao như Eva Unit-02 hiển thị nguyên kích thước gốc tràn ra màn hình.
 * - Bahamut luôn hiển thị nhãn tên là username của người chơi.
 * - Ô giữa được đánh dấu là ô người chơi điều khiển.
 * - Chạm: mở danh sách đồng minh đứng để thay đổi.
 * - Nhấn giữ & kéo: di chuyển / hoán đổi nhân vật giữa các slot.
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

    // Không dùng .clip() ở container ngoài để sprite cao như Eva-02 tự do vươn lên trên màn hình
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Sàn đội hình chiến thuật phía dưới chân 3 nhân vật
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.94f)
                .height(86.dp)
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

    val skewPx = with(density) { 8.dp.toPx() }
    val plateShape = remember(skewPx) { tbcSlantedShape(skewPx) }

    // KHÔNG dùng .clip() để Eva Unit-02 cao tràn ra ngoài thoải mái
    Box(
        modifier = modifier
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
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap
            )
            .padding(bottom = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // 1. Đĩa bệ đứng kiểu Blue Archive dưới chân nhân vật
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.78f)
                .height(34.dp)
        ) {
            val ringColor = when {
                isDropHovered -> TbcPalette.GreenTop
                isBeingDragged -> TbcPalette.GoldTop
                !isUnlocked -> Color(0xFF607D8B)
                isCenterControl -> TbcPalette.GoldMid
                else -> TbcPalette.CreamBot
            }
            // Vòng ngoài elip
            drawOval(
                color = ringColor.copy(alpha = if (isDropHovered || isBeingDragged) 0.45f else 0.24f),
                topLeft = Offset(0f, size.height * 0.18f),
                size = Size(size.width, size.height * 0.72f)
            )
            drawOval(
                color = ringColor,
                topLeft = Offset(0f, size.height * 0.18f),
                size = Size(size.width, size.height * 0.72f),
                style = Stroke(width = if (isCenterControl || isDropHovered) 2.8.dp.toPx() else 2.dp.toPx())
            )
            // Vòng lõi trong
            drawOval(
                color = TbcPalette.Ink.copy(alpha = 0.65f),
                topLeft = Offset(size.width * 0.16f, size.height * 0.30f),
                size = Size(size.width * 0.68f, size.height * 0.48f)
            )
        }

        // 2. Nhân vật đứng chạy animation WALK (tỷ lệ gốc, không ép nhỏ theo chiều cao để Eva-02 tràn tự nhiên)
        if (!isUnlocked) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TbcPalette.WoodDark.copy(alpha = 0.9f))
                        .border(2.dp, TbcPalette.Ink, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "🔒", fontSize = 20.sp)
                }
            }
        } else if (slot.isOccupied && walkBundle != null && metrics != null) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = dragOffset.x
                        translationY = dragOffset.y - (if (isBeingDragged) 14.dp.toPx() else 0f)
                        scaleX = if (isBeingDragged) 1.08f else 1f
                        scaleY = if (isBeingDragged) 1.08f else 1f
                    }
            ) {
                val walkAnim = walkBundle.animations[AnimType.WALK]
                    ?: walkBundle.animations[AnimType.IDLE]
                    ?: walkBundle.animations.values.firstOrNull()
                val totalF = (walkAnim?.totalFrames ?: 1).coerceAtLeast(1)
                val frame = walkFrame % totalF

                // Tính scale theo chiều ngang chuẩn thay vì bóp nghẹt theo chiều cao của Eva-02
                val bw = metrics.bodyBounds.width().coerceAtLeast(56f)
                val referenceWidth = bw.coerceAtMost(210f)
                val baseScale = ((size.width * 0.72f) / referenceWidth)
                    .coerceIn(0.42f * density.density, 1.35f * density.density)

                val groundY = size.height - 20.dp.toPx()
                val centerX = size.width * 0.50f
                val originX = centerX + metrics.anchorOffsetX * baseScale
                val originY = groundY - metrics.bodyBounds.bottom * baseScale

                drawIntoCanvas { c ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = c.nativeCanvas,
                        bundle = walkBundle,
                        anim = walkAnim,
                        frame = frame,
                        originX = originX,
                        originY = originY,
                        renderScale = baseScale,
                        flipHorizontal = true,
                        paint = unitPaint
                    )
                }
            }
        } else if (slot.isOccupied) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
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
                    .align(Alignment.Center)
                    .padding(bottom = 14.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TbcPalette.WoodDark.copy(alpha = 0.78f))
                    .border(2.dp, TbcPalette.GoldMid, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TbcOutlinedText(
                    text = "+ THÊM ĐỒNG MINH",
                    fontSize = 10.sp,
                    fillColor = TbcPalette.GoldTop,
                    strokeWidthDp = 2.2.dp
                )
            }
        }

        // 3. Bảng tên / Vai trò gắn dưới chân mỗi nhân vật
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Nhãn "ĐIỀU KHIỂN" cố định ở ô trung tâm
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
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            // Bảng tên nhân vật (Bahamut luôn hiện username người chơi)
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
                    .padding(horizontal = 12.dp, vertical = 2.5.dp)
            ) {
                TbcOutlinedText(
                    text = badgeLabel,
                    fontSize = if (isBahamut || isCenterControl) 10.5.sp else 9.sp,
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
