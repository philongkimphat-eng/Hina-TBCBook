package com.hina.tbcbook.ui.story

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import kotlinx.coroutines.delay

@Composable
fun StoryTutorialOverlayLayer(
    state: TutorialRuntimeState,
    username: String,
    guideIcon: ImageBitmap?,
    onAdvanceChatTap: () -> Unit,
    onAdvanceOutroTap: () -> Unit,
    onSkipTutorial: () -> Unit,
    onDoorClosedFinished: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "tutorialOverlayPulse")
    val indicatorBob by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "indicatorBob"
    )

    // Rung người nhẹ khi ??? giật mình có việc bận ở Bước 4
    var shiverOffsetX by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state.guideShiverNonce) {
        if (state.guideShiverNonce > 0) {
            val offsets = listOf(-10f, 10f, -8f, 8f, -5f, 5f, -2f, 2f, 0f)
            for (dx in offsets) {
                shiverOffsetX = dx
                delay(38L)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Lớp tối mờ màn hình khi ??? xuất hiện trò chuyện
        val dimAlpha by animateFloatAsState(
            targetValue = if (state.dimScreenActive) 0.50f else 0f,
            animationSpec = tween(durationMillis = 220),
            label = "tutorialDimAlpha"
        )
        if (dimAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dimAlpha))
                    .then(
                        if (!state.dismissChatOnMove) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (state.isChatboxVisible) {
                                    onAdvanceChatTap()
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
            )
        }

        // 2. Chatbox nhỏ của ??? (Unit 089 Form 2)
        if (state.isChatboxVisible && state.currentChatPage != null) {
            TutorialUnit089ChatBox(
                state = state,
                guideIcon = guideIcon,
                shiverOffsetX = shiverOffsetX,
                indicatorBob = indicatorBob,
                onTapChatBox = onAdvanceChatTap,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .offset(y = (-8).dp)
            )
        }

        // 3. Bước 5: Màn hình đen + Textbox Visual Novel của nhân vật "????"
        if (state.step == TutorialStep.STEP_5_OUTRO_VN_TEXTBOX ||
            state.step == TutorialStep.STEP_5_BLACK_WAIT_5S ||
            state.step == TutorialStep.STEP_5_END_SFX_AND_DOOR
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (state.isOutroTextboxVisible) {
                            onAdvanceOutroTap()
                        }
                    }
            ) {
                if (state.isOutroTextboxVisible) {
                    val pages = remember(username) { StoryTutorialScript.step5OutroPages(username) }
                    val pageSegments = pages.getOrNull(state.outroPageIndex).orEmpty()
                    val visibleText = buildString {
                        for (i in pageSegments.indices) {
                            when {
                                i < state.outroSegmentIndex -> append(pageSegments[i])
                                i == state.outroSegmentIndex -> {
                                    val seg = pageSegments[i]
                                    append(seg.take(state.outroRevealedChars.coerceIn(0, seg.length)))
                                }
                            }
                        }
                    }
                    val currentSegLen = pageSegments.getOrNull(state.outroSegmentIndex)?.length ?: 0
                    val isTyping = state.outroRevealedChars < currentSegLen

                    MysteryCharacterBottomTextbox(
                        speakerName = "????",
                        dialogueText = visibleText,
                        isTyping = isTyping,
                        indicatorBob = indicatorBob,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 18.dp, vertical = 16.dp)
                    )
                }
            }
        }

        // 4. Nút SKIP ở góc trên bên phải (chỉ hiện trong quá trình hướng dẫn trước khi vào trận Hippoe)
        if (state.isSkipButtonVisible) {
            TutorialSkipTopRightButton(
                onClick = onSkipTutorial,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 14.dp)
            )
        }

        // 5. Hiệu ứng 2 cánh cửa kéo đóng lại ở cuối Bước 5
        if (state.isClosingDoorActive) {
            TutorialClosingDoorsOverlay(
                onDoorsFullyClosed = onDoorClosedFinished
            )
        }
    }
}

@Composable
fun TutorialBounceArrowBadge(
    label: String,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "tutorialArrowBadgePulse")
    val arrowBounceY by pulseTransition.animateFloat(
        initialValue = -7f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "arrowBounceY"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .wrapContentSize(unbounded = true)
            .graphicsLayer { translationY = arrowBounceY }
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xE6261407))
                .border(1.8.dp, Color(0xFFFFD54F), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            TbcOutlinedText(
                text = label,
                fontSize = 11.sp,
                fillColor = Color(0xFFFFEA00),
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.4.dp
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        DownwardPointerArrowCanvas()
    }
}

@Composable
private fun DownwardPointerArrowCanvas() {
    Canvas(modifier = Modifier.size(width = 34.dp, height = 28.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.30f, 0f)
            lineTo(w * 0.70f, 0f)
            lineTo(w * 0.70f, h * 0.52f)
            lineTo(w * 0.94f, h * 0.52f)
            lineTo(w * 0.50f, h)
            lineTo(w * 0.06f, h * 0.52f)
            lineTo(w * 0.30f, h * 0.52f)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                listOf(Color(0xFFFFEA00), Color(0xFFFF8F00))
            )
        )
        drawPath(
            path = path,
            color = Color(0xFF2B1304),
            style = Stroke(width = 2.4.dp.toPx())
        )
    }
}

@Composable
private fun TutorialUnit089ChatBox(
    state: TutorialRuntimeState,
    guideIcon: ImageBitmap?,
    shiverOffsetX: Float,
    indicatorBob: Float,
    onTapChatBox: () -> Unit,
    modifier: Modifier = Modifier
) {
    val page = state.currentChatPage ?: return
    val visibleText = buildString {
        for (i in page.segments.indices) {
            when {
                i < state.chatSegmentIndex -> append(page.segments[i])
                i == state.chatSegmentIndex -> {
                    val seg = page.segments[i]
                    append(seg.take(state.revealedCharsInSegment.coerceIn(0, seg.length)))
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth(0.76f)
            .graphicsLayer { translationX = shiverOffsetX }
            .then(
                if (!state.dismissChatOnMove) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTapChatBox
                    )
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 4.dp, y = 5.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xC81C0D04))
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFFFF8DF), Color(0xFFF6E3AE))
                    )
                )
                .border(3.dp, Color(0xFF3A1D08), RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // Avatar bên trái: Icon chính thức của Unit 089 Form 2
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(66.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF4E2A10), Color(0xFF2B1406))
                        )
                    )
                    .border(2.5.dp, Color(0xFF3A1D08), RoundedCornerShape(12.dp))
                    .padding(4.dp)
            ) {
                if (guideIcon != null) {
                    Image(
                        bitmap = guideIcon,
                        contentDescription = TUTORIAL_GUIDE_DISPLAY_NAME,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    TbcOutlinedText(
                        text = TUTORIAL_GUIDE_DISPLAY_NAME,
                        fontSize = 14.sp,
                        fillColor = Color(0xFFFFD54F),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.4.dp
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(topStart = 7.dp, bottomEnd = 7.dp, topEnd = 3.dp, bottomStart = 3.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFFFFD54F), Color(0xFFFFB300))
                                )
                            )
                            .border(1.8.dp, Color(0xFF3A1D08), RoundedCornerShape(topStart = 7.dp, bottomEnd = 7.dp, topEnd = 3.dp, bottomStart = 3.dp))
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        TbcOutlinedText(
                            text = TUTORIAL_GUIDE_DISPLAY_NAME,
                            fontSize = 11.5.sp,
                            fillColor = Color(0xFF3A1D08),
                            outlineColor = Color(0xFFFFF8E1),
                            strokeWidthDp = 1.2.dp
                        )
                    }

                    val hintLabel = if (state.dismissChatOnMove) {
                        "CHẠM TRÁI / PHẢI ĐỂ ĐI"
                    } else {
                        "CHẠM ĐỂ TIẾP ▸"
                    }
                    TbcOutlinedText(
                        text = hintLabel,
                        fontSize = 9.5.sp,
                        fillColor = Color(0xFF7B4A1D),
                        outlineColor = Color(0xFFFFF8E1),
                        strokeWidthDp = 1.0.dp
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 46.dp)
                        .padding(end = 14.dp)
                ) {
                    TbcOutlinedText(
                        text = visibleText,
                        fontSize = 13.5.sp,
                        fillColor = Color(0xFF2B1406),
                        outlineColor = Color(0xFFFFFBF0),
                        strokeWidthDp = 1.2.dp,
                        textAlign = TextAlign.Start
                    )
                }
            }
        }

        if (!state.dismissChatOnMove) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 8.dp)
                    .graphicsLayer { translationY = indicatorBob }
            ) {
                TbcOutlinedText(
                    text = "▼",
                    fontSize = 11.sp,
                    fillColor = Color(0xFFE65100),
                    outlineColor = Color(0xFFFFF8E1),
                    strokeWidthDp = 1.5.dp
                )
            }
        }
    }
}

@Composable
private fun MysteryCharacterBottomTextbox(
    speakerName: String,
    dialogueText: String,
    isTyping: Boolean,
    indicatorBob: Float,
    modifier: Modifier = Modifier
) {
    // Thanh thoại Visual Novel trải ngang đáy màn hình (phân biệt rõ với Chatbox ở giữa)
    Column(
        modifier = modifier.fillMaxWidth(0.92f),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(start = 14.dp)
                .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF2A1838), Color(0xFF160B20))
                    )
                )
                .border(2.2.dp, Color(0xFFB388FF), RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                .padding(horizontal = 20.dp, vertical = 4.dp)
        ) {
            TbcOutlinedText(
                text = speakerName,
                fontSize = 14.sp,
                fillColor = Color(0xFFE0B0FF),
                outlineColor = Color.Black,
                strokeWidthDp = 2.6.dp
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 92.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xF2150E1E), Color(0xF70A0610))
                    )
                )
                .border(2.5.dp, Color(0xFFB388FF), RoundedCornerShape(14.dp))
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            TbcOutlinedText(
                text = dialogueText,
                fontSize = 15.sp,
                fillColor = Color(0xFFF3E5F5),
                outlineColor = Color.Black,
                strokeWidthDp = 2.4.dp,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 18.dp)
            )

            if (!isTyping) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .graphicsLayer { translationY = indicatorBob }
                ) {
                    TbcOutlinedText(
                        text = "▼",
                        fontSize = 12.sp,
                        fillColor = Color(0xFFE0B0FF),
                        outlineColor = Color.Black,
                        strokeWidthDp = 2.0.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun TutorialSkipTopRightButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFFFFD54F), Color(0xFFFF8F00))
                )
            )
            .border(2.2.dp, TbcPalette.Ink, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        TbcOutlinedText(
            text = "SKIP ⏭",
            fontSize = 12.5.sp,
            fillColor = Color.White,
            outlineColor = TbcPalette.Ink,
            strokeWidthDp = 2.6.dp
        )
    }
}

@Composable
private fun TutorialClosingDoorsOverlay(
    onDoorsFullyClosed: () -> Unit
) {
    var triggerClose by remember { mutableStateOf(false) }
    val doorCloseProgress by animateFloatAsState(
        targetValue = if (triggerClose) 1f else 0f,
        animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing),
        label = "tutorialDoorCloseProgress"
    )

    LaunchedEffect(Unit) {
        triggerClose = true
        delay(680L)
        onDoorsFullyClosed()
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val halfW = size.width * 0.5f
        val leftDoorWidth = halfW * doorCloseProgress
        val rightDoorLeft = size.width - halfW * doorCloseProgress

        if (leftDoorWidth > 0.5f) {
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF1F1108), Color(0xFF3E2210), Color(0xFF2B170A))
                ),
                topLeft = Offset(0f, 0f),
                size = androidx.compose.ui.geometry.Size(leftDoorWidth, size.height)
            )
            drawLine(
                color = Color(0xFFFFC107),
                start = Offset(leftDoorWidth - 2.dp.toPx(), 0f),
                end = Offset(leftDoorWidth - 2.dp.toPx(), size.height),
                strokeWidth = 4.dp.toPx()
            )
        }

        if (rightDoorLeft < size.width - 0.5f) {
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF2B170A), Color(0xFF3E2210), Color(0xFF1F1108))
                ),
                topLeft = Offset(rightDoorLeft, 0f),
                size = androidx.compose.ui.geometry.Size(size.width - rightDoorLeft, size.height)
            )
            drawLine(
                color = Color(0xFFFFC107),
                start = Offset(rightDoorLeft + 2.dp.toPx(), 0f),
                end = Offset(rightDoorLeft + 2.dp.toPx(), size.height),
                strokeWidth = 4.dp.toPx()
            )
        }
    }
}
