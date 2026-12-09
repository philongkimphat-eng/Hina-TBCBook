package com.hina.tbcbook.ui.story

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.anim.UnitAnimBundle
import com.hina.tbcbook.core.anim.UnitAnimRenderer
import com.hina.tbcbook.ui.common.TbcComicActionButton
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.common.tbcSlantedShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

/**
 * Lớp phủ UI toàn diện cho chế độ Tutorial:
 * - Nút SKIP ⏭ phong cách The Battle Cats
 * - Mũi tên chỉ dẫn vào Slot 3 (Axe Cat) & Sách Đỏ (Red Book)
 * - Lớp nền tối mờ + Chatbox của Unit 089 (hỗ trợ cả dạng nhỏ không chặn cảm ứng ở Bước 1 và dạng bấm để tiếp ở các bước sau)
 * - Màn hình đen + Textbox của nhân vật "????" ở Bước 5
 * - Hiệu ứng đóng 2 cánh cửa kéo khi kết thúc Tutorial
 */
@Composable
fun StoryTutorialOverlayLayer(
    state: TutorialRuntimeState,
    username: String,
    guideBundle: UnitAnimBundle?,
    onAdvanceChatTap: () -> Unit,
    onAdvanceOutroTap: () -> Unit,
    onSkipTutorial: () -> Unit,
    onDoorClosedFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shiverOffset = remember { Animatable(0f) }
    LaunchedEffect(state.guideShiverNonce) {
        if (state.guideShiverNonce > 0) {
            repeat(3) {
                shiverOffset.animateTo(-10f, tween(36, easing = FastOutSlowInEasing))
                shiverOffset.animateTo(10f, tween(42, easing = FastOutSlowInEasing))
            }
            shiverOffset.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessHigh))
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Mũi tên chỉ dẫn Slot 3 (Axe Cat) ở Bước 3
        AnimatedVisibility(
            visible = state.showSlot3Arrow,
            enter = fadeIn(tween(240)) + scaleIn(tween(260), initialScale = 0.7f),
            exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.75f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 86.dp)
        ) {
            TbcTutorialPointerArrow(
                label = "CHẠM ĐỂ GỌI!",
                pointDown = true
            )
        }

        // 2. Mũi tên chỉ dẫn Sách Đỏ (Red Book) ở Bước 4
        AnimatedVisibility(
            visible = state.showRedBookArrow,
            enter = fadeIn(tween(240)) + scaleIn(tween(260), initialScale = 0.7f),
            exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.75f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 94.dp, bottom = 78.dp)
        ) {
            TbcTutorialPointerArrow(
                label = "MỞ SÁCH ĐỎ!",
                pointDown = true
            )
        }

        // 3. Lớp tối mờ nền khi Unit 089 nói chuyện (trừ Bước 1 đang tập di chuyển)
        AnimatedVisibility(
            visible = state.dimScreenActive && !state.dismissChatOnMove,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xA6080402))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onAdvanceChatTap
                    )
            )
        }

        // 4A. Chatbox nhỏ ở Bước 1 (không chặn thao tác chạm trái/phải màn hình để di chuyển)
        AnimatedVisibility(
            visible = state.isChatboxVisible && state.dismissChatOnMove,
            enter = fadeIn(tween(260)) + slideInVertically(tween(300)) { -it / 2 },
            exit = fadeOut(tween(220)) + slideOutVertically(tween(220)) { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 52.dp)
        ) {
            TbcUnit089Chatbox(
                state = state,
                guideBundle = guideBundle,
                shiverXDp = shiverOffset.value,
                compactMode = true,
                onTapBox = null
            )
        }

        // 4B. Chatbox hội thoại chính của Unit 089 ở Bước 2, 3, 4 (chạm bất kỳ đâu trên màn hình để chạy tiếp chữ / đổi hộp)
        AnimatedVisibility(
            visible = state.isChatboxVisible && !state.dismissChatOnMove,
            enter = fadeIn(tween(240)) + scaleIn(
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                initialScale = 0.90f
            ),
            exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp)
        ) {
            TbcUnit089Chatbox(
                state = state,
                guideBundle = guideBundle,
                shiverXDp = shiverOffset.value,
                compactMode = false,
                onTapBox = onAdvanceChatTap
            )
        }

        // 5. Bước 5: Màn hình đen tĩnh + Textbox của nhân vật "????" (giống Visual Novel đầu màn)
        val isStep5BlackPhase = state.step == TutorialStep.STEP_5_OUTRO_VN_TEXTBOX ||
            state.step == TutorialStep.STEP_5_BLACK_WAIT_5S ||
            state.step == TutorialStep.STEP_5_END_SFX_AND_DOOR

        AnimatedVisibility(
            visible = isStep5BlackPhase,
            enter = fadeIn(tween(520, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.fillMaxSize()
        ) {
            TutorialOutroBlackAndTextbox(
                state = state,
                username = username,
                onAdvanceTap = onAdvanceOutroTap
            )
        }

        // 6. Nút SKIP ⏭ góc trên phải mang tông màu The Battle Cats
        AnimatedVisibility(
            visible = state.showSkipButton,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 14.dp)
        ) {
            TbcComicActionButton(
                label = "SKIP ⏭",
                onClick = onSkipTutorial,
                topColor = TbcPalette.GoldTop,
                botColor = TbcPalette.OrangeHot,
                textColor = Color.White,
                fontSize = 11.5.sp,
                cornerRadius = 9.dp,
                horizontalPadding = 14.dp,
                modifier = Modifier.height(32.dp)
            )
        }

        // 7. Hiệu ứng đóng 2 cánh cửa kéo khi xong Tutorial hoặc khi SKIP
        if (state.isClosingDoorActive) {
            TutorialClosingDoorOverlay(
                onClosedComplete = onDoorClosedFinished
            )
        }
    }
}

/**
 * Khung Chatbox nhỏ gọn phong cách The Battle Cats dành riêng cho Unit 089
 */
@Composable
private fun TbcUnit089Chatbox(
    state: TutorialRuntimeState,
    guideBundle: UnitAnimBundle?,
    shiverXDp: Float,
    compactMode: Boolean,
    onTapBox: (() -> Unit)?
) {
    val page = state.currentChatPage ?: return
    val safeSegIdx = state.chatSegmentIndex.coerceIn(0, page.segments.lastIndex.coerceAtLeast(0))

    val displayedText = remember(page, safeSegIdx, state.revealedCharsInSegment) {
        buildString {
            for (i in 0 until safeSegIdx) {
                append(page.segments[i])
            }
            val cur = page.segments.getOrNull(safeSegIdx).orEmpty()
            append(cur.take(state.revealedCharsInSegment.coerceIn(0, cur.length)))
        }
    }

    val infinite = rememberInfiniteTransition(label = "tutChatBlink")
    val arrowBounce by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 4.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tutChatArrow"
    )

    val skewPx = with(LocalDensity.current) { 10.dp.toPx() }
    val badgeShape = remember(skewPx) { tbcSlantedShape(skewPx) }
    val boxShape = RoundedCornerShape(14.dp)
    val boxWidthFraction = if (compactMode) 0.68f else 0.74f

    Box(
        modifier = Modifier
            .fillMaxWidth(boxWidthFraction)
            .graphicsLayer {
                translationX = shiverXDp.dp.toPx()
            }
            .then(
                if (onTapBox != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTapBox
                    )
                } else {
                    Modifier
                }
            )
    ) {
        // Đổ bóng mực đen đặc trưng TBC
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 3.5.dp, y = 4.5.dp)
                .clip(boxShape)
                .background(TbcPalette.Ink)
        )

        // Thân hộp chat viền vàng đồng, nền giấy kem TBC
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(boxShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(TbcPalette.CreamTop, TbcPalette.CreamMid)
                    )
                )
                .border(3.dp, TbcPalette.Ink, boxShape)
                .padding(3.dp)
                .clip(RoundedCornerShape(11.dp))
                .border(2.dp, TbcPalette.GoldMid, RoundedCornerShape(11.dp))
                .padding(horizontal = 12.dp, vertical = if (compactMode) 8.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Khung chân dung động Unit 089 (Idle animation)
            Unit089MiniPortrait(
                bundle = guideBundle,
                sizeDp = if (compactMode) 48.dp else 58.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(badgeShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(TbcPalette.GoldTop, TbcPalette.GoldMid)
                                )
                            )
                            .border(1.8.dp, TbcPalette.Ink, badgeShape)
                            .padding(horizontal = 10.dp, vertical = 1.5.dp)
                    ) {
                        Text(
                            text = "UNIT 089",
                            color = TbcPalette.Ink,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black,
                            fontStyle = FontStyle.Italic
                        )
                    }

                    Text(
                        text = if (compactMode) "CHẠM TRÁI / PHẢI ĐỂ ĐI" else "CHẠM ĐỂ TIẾP ▶",
                        color = TbcPalette.WoodMid,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (compactMode) 36.dp else 48.dp)
                        .padding(end = 18.dp)
                ) {
                    Text(
                        text = displayedText,
                        color = TbcPalette.Ink,
                        fontSize = if (compactMode) 13.sp else 14.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = if (compactMode) 18.sp else 20.sp
                    )

                    if (!compactMode && !state.isCurrentChatSegmentTyping) {
                        Text(
                            text = "▼",
                            color = TbcPalette.OrangeHot,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 14.dp, y = arrowBounce.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Unit089MiniPortrait(
    bundle: UnitAnimBundle?,
    sizeDp: Dp
) {
    val idleAnim = remember(bundle?.key) {
        bundle?.animations?.get(AnimType.IDLE)
            ?: bundle?.animations?.get(AnimType.WALK)
            ?: bundle?.animations?.values?.firstOrNull()
    }
    val metrics = remember(bundle?.key) {
        bundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
    }
    val totalFrames = (idleAnim?.totalFrames ?: 1).coerceAtLeast(1)
    var frame by remember(bundle?.key) { mutableFloatStateOf(0f) }

    LaunchedEffect(bundle?.key, idleAnim) {
        if (bundle == null || idleAnim == null) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    var next = frame + dt * 30f
                    if (next >= totalFrames) next %= totalFrames
                    frame = next
                }
                lastNanos = now
            }
        }
    }

    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }

    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(TbcPalette.WoodMid, TbcPalette.WoodDark)
                )
            )
            .border(2.2.dp, TbcPalette.Ink, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (bundle != null && idleAnim != null && metrics != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val body = metrics.bodyBounds
                val bw = body.width().coerceAtLeast(24f)
                val bh = body.height().coerceAtLeast(24f)
                val scale = min((size.width * 0.84f) / bw, (size.height * 0.84f) / bh)
                    .coerceIn(0.25f * density, 2.2f * density)

                val centerX = size.width * 0.5f
                val bottomY = size.height * 0.90f
                val originX = centerX - metrics.anchorOffsetX * scale
                val originY = bottomY - body.bottom * scale

                drawIntoCanvas { c ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = c.nativeCanvas,
                        bundle = bundle,
                        anim = idleAnim,
                        frame = frame,
                        originX = originX,
                        originY = originY,
                        renderScale = scale,
                        flipHorizontal = false,
                        paint = paint
                    )
                }
            }
        } else {
            Text(
                text = "089",
                color = TbcPalette.GoldTop,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

/**
 * Mũi tên chỉ dẫn vàng-cam nhấp nhô phong cách The Battle Cats
 */
@Composable
fun TbcTutorialPointerArrow(
    label: String,
    pointDown: Boolean = true,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "tbcPointerAnim")
    val bounceY by infinite.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 460, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tbcPointerBounce"
    )

    Column(
        modifier = modifier.graphicsLayer {
            translationY = bounceY.dp.toPx()
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(TbcPalette.WoodDark)
                .border(2.dp, TbcPalette.GoldTop, RoundedCornerShape(7.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text(
                text = label,
                color = TbcPalette.GoldTop,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.4.sp
            )
        }

        Canvas(modifier = Modifier.size(34.dp, 30.dp)) {
            val w = size.width
            val h = size.height
            val arrowPath = if (pointDown) {
                Path().apply {
                    moveTo(w * 0.34f, h * 0.06f)
                    lineTo(w * 0.66f, h * 0.06f)
                    lineTo(w * 0.66f, h * 0.50f)
                    lineTo(w * 0.88f, h * 0.50f)
                    lineTo(w * 0.50f, h * 0.94f)
                    lineTo(w * 0.12f, h * 0.50f)
                    lineTo(w * 0.34f, h * 0.50f)
                    close()
                }
            } else {
                Path().apply {
                    moveTo(w * 0.50f, h * 0.06f)
                    lineTo(w * 0.88f, h * 0.50f)
                    lineTo(w * 0.66f, h * 0.50f)
                    lineTo(w * 0.66f, h * 0.94f)
                    lineTo(w * 0.34f, h * 0.94f)
                    lineTo(w * 0.34f, h * 0.50f)
                    lineTo(w * 0.12f, h * 0.50f)
                    close()
                }
            }

            // Bóng đổ đen
            drawPath(
                path = arrowPath,
                color = TbcPalette.Ink,
                style = Stroke(width = 6.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
            )
            // Thân mũi tên gradient vàng cam TBC
            drawPath(
                path = arrowPath,
                brush = Brush.verticalGradient(
                    colors = listOf(TbcPalette.GoldTop, TbcPalette.OrangeHot)
                )
            )
        }
    }
}

/**
 * Bước 5: Màn hình đen + Textbox Visual Novel của nhân vật "????"
 */
@Composable
private fun TutorialOutroBlackAndTextbox(
    state: TutorialRuntimeState,
    username: String,
    onAdvanceTap: () -> Unit
) {
    val pages = remember(username) { StoryTutorialScript.step5OutroPages(username) }
    val safePageIdx = state.outroPageIndex.coerceIn(0, pages.lastIndex)
    val pageSegments = pages[safePageIdx]
    val safeSegIdx = state.outroSegmentIndex.coerceIn(0, pageSegments.lastIndex)

    val displayedText = remember(pageSegments, safeSegIdx, state.outroRevealedChars) {
        buildString {
            for (i in 0 until safeSegIdx) {
                append(pageSegments[i])
            }
            val cur = pageSegments.getOrNull(safeSegIdx).orEmpty()
            append(cur.take(state.outroRevealedChars.coerceIn(0, cur.length)))
        }
    }

    val isTyping = state.outroRevealedChars < (pageSegments.getOrNull(safeSegIdx)?.length ?: 0)

    val infinite = rememberInfiniteTransition(label = "outroVnBlink")
    val arrowBounce by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "outroVnArrow"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (state.isOutroTextboxVisible) {
                        onAdvanceTap()
                    }
                }
            )
    ) {
        AnimatedVisibility(
            visible = state.isOutroTextboxVisible,
            enter = fadeIn(tween(340, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(340, easing = FastOutSlowInEasing)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Gradient đáy giống hệt StoryVnScreen
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(0.46f)
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.32f to Color(0x990A0603),
                                0.62f to Color(0xE00A0603),
                                1.0f to Color(0xFA060402)
                            )
                        )
                )

                // Textbox nhân vật "????"
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(0.84f)
                        .padding(bottom = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    TbcOutlinedText(
                        text = "????",
                        fontSize = 21.sp,
                        fillColor = Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 3.2.dp,
                        letterSpacing = 1.2.sp,
                        textAlign = TextAlign.Start
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.6.dp)
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to TbcPalette.GoldMid.copy(alpha = 0.85f),
                                    0.55f to TbcPalette.GoldMid.copy(alpha = 0.32f),
                                    1.0f to Color.Transparent
                                )
                            )
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .padding(end = 26.dp)
                    ) {
                        Text(
                            text = displayedText,
                            color = Color(0xFFFFF8E8),
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 24.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (!isTyping) {
                            Text(
                                text = "▼",
                                color = TbcPalette.GoldTop,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 22.dp, y = arrowBounce.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Hiệu ứng 2 cánh cửa kéo đóng khép lại ở cuối Bước 5 hoặc khi SKIP
 */
@Composable
private fun TutorialClosingDoorOverlay(
    onClosedComplete: () -> Unit
) {
    val context = LocalContext.current
    var leftDoor by remember { mutableStateOf<ImageBitmap?>(null) }
    var rightDoor by remember { mutableStateOf<ImageBitmap?>(null) }
    val closeProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            leftDoor = loadTutorialDoorBitmap(context, listOf("door_left", "left_door", "cua_trai", "gate_left", "door_l"))
            rightDoor = loadTutorialDoorBitmap(context, listOf("door_right", "right_door", "cua_phai", "gate_right", "door_r"))
        }
        closeProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
        )
        onClosedComplete()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val halfWidthDp = maxWidth / 2f
            val overlapDp = 1.dp
            val halfWidthPx = with(density) { (halfWidthDp + overlapDp).toPx() }
            val travelDistance = halfWidthPx * (1f - closeProgress.value)

            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(halfWidthDp + overlapDp)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = -travelDistance }
            ) {
                val bmp = leftDoor
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    FallbackTutorialDoorHalf(isLeft = true)
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(halfWidthDp + overlapDp)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = travelDistance }
            ) {
                val bmp = rightDoor
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    FallbackTutorialDoorHalf(isLeft = false)
                }
            }
        }
    }
}

@Composable
private fun FallbackTutorialDoorHalf(isLeft: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = if (isLeft) {
                        listOf(Color(0xFF2B170A), Color(0xFF4A2A14), Color(0xFF331C0D))
                    } else {
                        listOf(Color(0xFF331C0D), Color(0xFF4A2A14), Color(0xFF2B170A))
                    }
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val seamX = if (isLeft) size.width - 4.dp.toPx() else 0f
            drawRect(
                color = Color(0xFFFFB703),
                topLeft = Offset(seamX, 0f),
                size = Size(4.dp.toPx(), size.height)
            )
        }
    }
}

private fun loadTutorialDoorBitmap(context: Context, baseNames: List<String>): ImageBitmap? {
    val folders = listOf("door/", "doors/", "", "transition/", "lobby/", "battle/")
    val exts = listOf(".png", ".jpg", ".jpeg", ".webp")
    for (folder in folders) {
        for (name in baseNames) {
            for (ext in exts) {
                val path = "$folder$name$ext"
                try {
                    context.assets.open(path).use { stream ->
                        val bmp = BitmapFactory.decodeStream(stream)
                        if (bmp != null) return bmp.asImageBitmap()
                    }
                } catch (_: Exception) {
                }
            }
        }
    }
    return null
}
