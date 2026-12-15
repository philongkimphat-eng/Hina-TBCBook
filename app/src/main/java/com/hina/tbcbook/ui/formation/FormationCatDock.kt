package com.hina.tbcbook.ui.formation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.lobby.LobbyMediaManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class CatDockDragState(
    val fromSlotIndex: Int,
    val catId: Int,
    val formIndex: Int,
    val rootOffset: Offset
)

/**
 * 5 Slot Mèo trần trụi, ép xẹp gọn gàng sát đáy màn hình để nhường tối đa diện tích spotlight
 * cho hàng nhân vật đồng minh phía trên:
 * - Không bọc khung ngoài, không cột nhãn phụ.
 * - Chạm: mở bảng chọn Đồng Minh Slot.
 * - Nhấn giữ & kéo thả giữa 5 slot: hoán đổi vị trí nhanh.
 */
@Composable
fun FormationCatDock(
    catSlots: List<FormationCatSlot>,
    iconCache: Map<String, ImageBitmap>,
    onTapSlot: (slotIndex: Int) -> Unit,
    onSwapSlots: (fromSlotIndex: Int, toSlotIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    var dragState by remember { mutableStateOf<CatDockDragState?>(null) }
    val slotBounds = remember { mutableStateMapOf<Int, Rect>() }

    // Hoạt ảnh nảy nối đuôi nhau khi 5 ô mèo xuất hiện
    val slotEnters = remember { List(FormationRules.CAT_SLOT_COUNT) { Animatable(0f) } }
    LaunchedEffect(Unit) {
        slotEnters.forEachIndexed { idx, anim ->
            launch {
                delay(70L + idx * 45L)
                anim.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessMedium)
                )
            }
        }
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .height(50.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            catSlots.forEachIndexed { idx, slot ->
                val iconBmp = if (slot.isOccupied) {
                    iconCache["${slot.catId}_${slot.formIndex}"] ?: iconCache["${slot.catId}_0"]
                } else {
                    null
                }
                val isDraggedSource = dragState?.fromSlotIndex == slot.slotIndex
                val isHoveredTarget = dragState != null &&
                    slotBounds[slot.slotIndex]?.inflate(20f)?.contains(dragState!!.rootOffset) == true

                var myBounds by remember(slot.slotIndex) { mutableStateOf(Rect.Zero) }
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val pressScale by animateFloatAsState(
                    targetValue = if (pressed) 0.90f else 1f,
                    animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessHigh),
                    label = "catSlotPress"
                )

                val enterProg = slotEnters.getOrNull(idx)?.value ?: 1f

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationY = (1f - enterProg) * 26.dp.toPx()
                            alpha = enterProg.coerceIn(0f, 1f)
                            scaleX = (0.86f + 0.14f * enterProg) * pressScale
                            scaleY = (0.86f + 0.14f * enterProg) * pressScale
                        }
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInRoot()
                            myBounds = b
                            slotBounds[slot.slotIndex] = b
                        }
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            when {
                                isHoveredTarget -> Brush.verticalGradient(
                                    listOf(TbcPalette.GreenTop.copy(alpha = 0.50f), Color(0xCC120803))
                                )
                                slot.isOccupied -> Brush.verticalGradient(
                                    listOf(TbcPalette.CreamTop.copy(alpha = 0.18f), Color(0xB8140904))
                                )
                                else -> Brush.verticalGradient(
                                    listOf(Color(0x701A0F07), Color(0xA8120803))
                                )
                            }
                        )
                        .border(
                            width = if (isHoveredTarget) 2.4.dp else 1.8.dp,
                            color = when {
                                isHoveredTarget -> TbcPalette.GreenTop
                                slot.isOccupied -> TbcPalette.GoldMid.copy(alpha = 0.85f)
                                else -> TbcPalette.CreamBot.copy(alpha = 0.35f)
                            },
                            shape = RoundedCornerShape(9.dp)
                        )
                        .pointerInput(slot.slotIndex, slot.catId, slot.formIndex) {
                            if (!slot.isOccupied) return@pointerInput
                            detectDragGesturesAfterLongPress(
                                onDragStart = { localOffset ->
                                    LobbyMediaManager.playButtonClick(context)
                                    dragState = CatDockDragState(
                                        fromSlotIndex = slot.slotIndex,
                                        catId = slot.catId,
                                        formIndex = slot.formIndex,
                                        rootOffset = myBounds.topLeft + localOffset
                                    )
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragState = dragState?.let {
                                        it.copy(rootOffset = it.rootOffset + dragAmount)
                                    }
                                },
                                onDragEnd = {
                                    val active = dragState
                                    dragState = null
                                    if (active != null) {
                                        val target = slotBounds.entries.firstOrNull { (_, rect) ->
                                            rect.inflate(24f).contains(active.rootOffset)
                                        }
                                        if (target != null && target.key != active.fromSlotIndex) {
                                            LobbyMediaManager.playEquipSfx(context)
                                            onSwapSlots(active.fromSlotIndex, target.key)
                                        }
                                    }
                                },
                                onDragCancel = {
                                    dragState = null
                                }
                            )
                        }
                        .clickable(
                            interactionSource = interaction,
                            indication = null
                        ) {
                            LobbyMediaManager.playButtonClick(context)
                            onTapSlot(slot.slotIndex)
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Số thứ tự Slot ở góc trên trái
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .clip(RoundedCornerShape(4.dp))
                            .background(TbcPalette.Ink.copy(alpha = 0.80f))
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = "${slot.slotIndex + 1}",
                            color = TbcPalette.GoldTop,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }

                    if (slot.isOccupied) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(if (isDraggedSource) 0.25f else 1f),
                            contentAlignment = Alignment.Center
                        ) {
                            if (iconBmp != null) {
                                Image(
                                    bitmap = iconBmp,
                                    contentDescription = "Slot ${slot.slotIndex + 1}",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(38.dp)
                                )
                            } else {
                                Text(
                                    text = "#${slot.catId}",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }

                            Text(
                                text = "Lv.1",
                                color = TbcPalette.GreenTop,
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.align(Alignment.BottomEnd)
                            )
                        }
                    } else {
                        Text(
                            text = "+",
                            color = TbcPalette.GoldTop.copy(alpha = 0.85f),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }

        // Icon bay theo ngón tay khi kéo thả giữa 5 slot
        val activeDrag = dragState
        if (activeDrag != null) {
            val dragBmp = iconCache["${activeDrag.catId}_${activeDrag.formIndex}"]
                ?: iconCache["${activeDrag.catId}_0"]
            val halfPx = with(density) { 22.dp.toPx() }
            if (dragBmp != null) {
                Image(
                    bitmap = dragBmp,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (activeDrag.rootOffset.x - halfPx).roundToInt(),
                                (activeDrag.rootOffset.y - halfPx).roundToInt()
                            )
                        }
                        .size(44.dp)
                        .graphicsLayer {
                            scaleX = 1.24f
                            scaleY = 1.24f
                        }
                )
            }
        }
    }
}
