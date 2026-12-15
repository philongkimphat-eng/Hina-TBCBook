package com.hina.tbcbook.ui.formation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.lobby.LobbyMediaManager
import kotlin.math.roundToInt

private data class CatDockDragState(
    val fromSlotIndex: Int,
    val catId: Int,
    val formIndex: Int,
    val rootOffset: Offset
)

/**
 * Thanh 5 Slot Mèo ở cạnh dưới (thay cho 2 ô Special của Blue Archive):
 * - Chạm vào ngẫu nhiên 1 trong 5 slot -> mở bảng danh sách đồng minh Slot (dạng icon) để lắp/đổi.
 * - Nhấn giữ & kéo thả giữa 5 slot -> đổi thứ tự nhanh.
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

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(TbcPalette.WoodMid.copy(alpha = 0.96f), TbcPalette.WoodDark.copy(alpha = 0.98f))
                    )
                )
                .border(2.6.dp, TbcPalette.GoldMid, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Nhãn chỉ dẫn bên trái thanh 5 slot
            Column(
                modifier = Modifier.width(108.dp),
                verticalArrangement = Arrangement.Center
            ) {
                TbcOutlinedText(
                    text = "ĐỘI HÌNH MÈO",
                    fontSize = 11.5.sp,
                    fillColor = TbcPalette.GoldTop,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.4.dp
                )
                Text(
                    text = "Chạm ô để đổi • Giữ kéo",
                    color = TbcPalette.CreamTop.copy(alpha = 0.85f),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // 5 Ô Slot Mèo
            catSlots.forEach { slot ->
                val iconBmp = if (slot.isOccupied) {
                    iconCache["${slot.catId}_${slot.formIndex}"] ?: iconCache["${slot.catId}_0"]
                } else {
                    null
                }
                val isDraggedSource = dragState?.fromSlotIndex == slot.slotIndex
                val isHoveredTarget = dragState != null &&
                    slotBounds[slot.slotIndex]?.inflate(20f)?.contains(dragState!!.rootOffset) == true

                var myBounds by remember(slot.slotIndex) { mutableStateOf(Rect.Zero) }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInRoot()
                            myBounds = b
                            slotBounds[slot.slotIndex] = b
                        }
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            when {
                                isHoveredTarget -> Brush.verticalGradient(
                                    listOf(TbcPalette.GreenTop.copy(alpha = 0.45f), TbcPalette.WoodDark)
                                )
                                slot.isOccupied -> Brush.verticalGradient(
                                    listOf(TbcPalette.CreamTop.copy(alpha = 0.22f), Color(0xCC180C05))
                                )
                                else -> Brush.verticalGradient(
                                    listOf(Color(0x881A0F07), Color(0xCC120803))
                                )
                            }
                        )
                        .border(
                            width = if (isHoveredTarget) 2.6.dp else 2.dp,
                            color = when {
                                isHoveredTarget -> TbcPalette.GreenTop
                                slot.isOccupied -> TbcPalette.GoldMid
                                else -> TbcPalette.CreamBot.copy(alpha = 0.35f)
                            },
                            shape = RoundedCornerShape(10.dp)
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
                        .clickable {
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
                            .background(TbcPalette.Ink.copy(alpha = 0.78f))
                            .padding(horizontal = 4.dp, vertical = 0.5.dp)
                    ) {
                        Text(
                            text = "${slot.slotIndex + 1}",
                            color = TbcPalette.GoldTop,
                            fontSize = 8.sp,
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
                                    modifier = Modifier
                                        .size(48.dp)
                                        .padding(bottom = 4.dp)
                                )
                            } else {
                                Text(
                                    text = "#${slot.catId}",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }

                            Text(
                                text = "Lv.1",
                                color = TbcPalette.GreenTop,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.align(Alignment.BottomEnd)
                            )
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "+",
                                color = TbcPalette.GoldTop,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "TRỐNG",
                                color = TbcPalette.CreamBot.copy(alpha = 0.75f),
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Icon bay theo ngón tay khi kéo thả giữa 5 slot
        val activeDrag = dragState
        if (activeDrag != null) {
            val dragBmp = iconCache["${activeDrag.catId}_${activeDrag.formIndex}"]
                ?: iconCache["${activeDrag.catId}_0"]
            val halfPx = with(density) { 26.dp.toPx() }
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
                        .size(52.dp)
                        .graphicsLayer {
                            scaleX = 1.22f
                            scaleY = 1.22f
                        }
                )
            }
        }
    }
}
