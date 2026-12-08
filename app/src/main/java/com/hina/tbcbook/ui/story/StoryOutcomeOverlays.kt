package com.hina.tbcbook.ui.story

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.ui.common.TbcComicActionButton
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Giao diện Chiến thắng WIN:
 * - Tia hào quang mặt trời xoay, vòng sóng xung kích, flash ánh kim và rung nhẹ khi chữ WIN đập xuống.
 * - Phần thưởng EVA 02 (Form 1) trượt vào giữa 2 đường kẻ ngang (không đóng khung).
 * - Điểm SCORE chạy số nhanh (chạm 1 lần để nhảy thẳng tới tổng điểm).
 * - XP đóng dấu mạnh + nút XÁC NHẬN tĩnh (không animation).
 */
@Composable
fun VictoryResultsOverlay(
    rewardUnitName: String,
    rewardUnitId: Int,
    rewardFormNumber: Int,
    rewardIcon: ImageBitmap?,
    finalScore: Int,
    earnedXp: Int,
    onPlayWhooshSfx: () -> Unit,
    onPlayXpStampSfx: () -> Unit,
    onConfirm: () -> Unit
) {
    val density = LocalDensity.current

    val backdropAlpha = remember { Animatable(0f) }
    val impactFlashAlpha = remember { Animatable(0f) }
    val shockwaveProgress = remember { Animatable(0f) }
    val winScale = remember { Animatable(3.1f) }
    val winAlpha = remember { Animatable(0f) }
    val winShake = remember { Animatable(0f) }
    val winSlideUpProgress = remember { Animatable(0f) }

    val listDividerAlpha = remember { Animatable(0f) }
    val rewardSlideProgress = remember { Animatable(0f) }
    val scoreRollProgress = remember { Animatable(0f) }
    val xpStampScale = remember { Animatable(2.85f) }
    val xpStampAlpha = remember { Animatable(0f) }

    var isSkippedToFinal by remember { mutableStateOf(false) }
    var xpStampedDone by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "winResultsEpicGlow")
    val auraPulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraPulse"
    )
    val sunbeamRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sunbeamRotation"
    )
    val sparkleCycle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sparkleCycle"
    )

    LaunchedEffect(isSkippedToFinal) {
        if (isSkippedToFinal) {
            backdropAlpha.snapTo(0.86f)
            impactFlashAlpha.snapTo(0f)
            shockwaveProgress.snapTo(1f)
            winAlpha.snapTo(1f)
            winScale.snapTo(1f)
            winShake.snapTo(0f)
            winSlideUpProgress.snapTo(1f)
            listDividerAlpha.snapTo(1f)
            rewardSlideProgress.snapTo(1f)
            scoreRollProgress.snapTo(1f)
            if (!xpStampedDone) {
                xpStampedDone = true
                xpStampAlpha.snapTo(1f)
                xpStampScale.snapTo(1.22f)
                onPlayXpStampSfx()
                xpStampScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessHigh)
                )
            }
            return@LaunchedEffect
        }

        launch {
            backdropAlpha.animateTo(0.86f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            winAlpha.animateTo(1f, tween(140))
        }
        winScale.animateTo(
            targetValue = 1.0f,
            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
        )
        launch {
            impactFlashAlpha.snapTo(0.55f)
            impactFlashAlpha.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
        }
        launch {
            shockwaveProgress.snapTo(0f)
            shockwaveProgress.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
        }
        launch {
            winShake.snapTo(1f)
            winShake.animateTo(0f, tween(280, easing = LinearEasing))
        }
        delay(680L)

        onPlayWhooshSfx()
        launch {
            winSlideUpProgress.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        }
        delay(220L)
        listDividerAlpha.animateTo(1f, tween(280))

        onPlayWhooshSfx()
        rewardSlideProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
        )

        onPlayWhooshSfx()
        scoreRollProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 3400, easing = FastOutSlowInEasing)
        )

        if (!xpStampedDone) {
            xpStampedDone = true
            xpStampAlpha.snapTo(1f)
            onPlayXpStampSfx()
            xpStampScale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessHigh)
            )
        }
    }

    val displayedScore = (finalScore * scoreRollProgress.value).roundToInt().coerceIn(0, finalScore)
    val slideOffsetPx = with(density) { (-118).dp.toPx() } * winSlideUpProgress.value
    val winFinalScale = winScale.value * (1f - 0.14f * winSlideUpProgress.value)
    val rewardSlideOffsetX = with(density) { 120.dp.toPx() } * (1f - rewardSlideProgress.value)
    val shakeJitterX = sin(winShake.value * Math.PI * 6.0).toFloat() * 9f * winShake.value
    val shakeJitterY = cos(winShake.value * Math.PI * 5.0).toFloat() * 6f * winShake.value

    val tapInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1A0F03).copy(alpha = backdropAlpha.value),
                        Color(0xFF0E0702).copy(alpha = (backdropAlpha.value + 0.06f).coerceIn(0f, 1f))
                    )
                )
            )
            .clickable(
                interactionSource = tapInteraction,
                indication = null,
                onClick = {
                    if (!xpStampedDone && !isSkippedToFinal) {
                        isSkippedToFinal = true
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val particleCount = 24
            for (i in 0 until particleCount) {
                val seed = (i * 73 + 19) % 100
                val xRatio = seed / 100f
                val phase = (sparkleCycle + (i * 0.137f)) % 1f
                val px = size.width * xRatio + sin(phase * Math.PI * 2.0 + i).toFloat() * 14.dp.toPx()
                val py = size.height * (1.05f - phase * 1.15f)
                val alpha = (sin(phase * Math.PI).toFloat() * 0.72f).coerceIn(0f, 1f)
                val r = (2.2f + (i % 3) * 1.2f).dp.toPx()
                drawCircle(
                    color = if (i % 2 == 0) Color(0xFFFFEA00).copy(alpha = alpha) else Color(0xFFFFAB40).copy(alpha = alpha),
                    radius = r,
                    center = Offset(px, py)
                )
            }
        }

        Box(
            modifier = Modifier.graphicsLayer {
                translationX = shakeJitterX
                translationY = slideOffsetPx + shakeJitterY
                scaleX = winFinalScale
                scaleY = winFinalScale
                alpha = winAlpha.value
            },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(280.dp)
                    .graphicsLayer {
                        scaleX = auraPulse
                        scaleY = auraPulse
                    }
            ) {
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val maxR = size.minDimension * 0.5f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xCCFFE57F),
                            Color(0x55FF9100),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxR
                    ),
                    radius = maxR,
                    center = center
                )

                rotate(degrees = sunbeamRotation, pivot = center) {
                    val rayCount = 16
                    for (rIdx in 0 until rayCount) {
                        val angleDeg = rIdx * (360f / rayCount)
                        rotate(degrees = angleDeg, pivot = center) {
                            drawLine(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x66FFF59D),
                                        Color.Transparent
                                    ),
                                    startY = center.y,
                                    endY = center.y - maxR * 0.96f
                                ),
                                start = center,
                                end = Offset(center.x, center.y - maxR * 0.96f),
                                strokeWidth = 8.dp.toPx()
                            )
                        }
                    }
                }

                val sw = shockwaveProgress.value
                if (sw in 0.01f..0.99f) {
                    val ringAlpha = (1f - sw).pow(1.4f) * 0.85f
                    drawCircle(
                        color = Color(0xFFFFEA00).copy(alpha = ringAlpha),
                        radius = maxR * (0.28f + sw * 0.72f),
                        center = center,
                        style = Stroke(width = (5f * (1f - sw) + 1.5f).dp.toPx())
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = ringAlpha * 0.75f),
                        radius = maxR * (0.18f + sw * 0.54f),
                        center = center,
                        style = Stroke(width = (3f * (1f - sw) + 1f).dp.toPx())
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TbcOutlinedText(
                    text = "★",
                    fontSize = 30.sp,
                    fillColor = Color(0xFFFFAB00),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 3.4.dp
                )
                TbcOutlinedText(
                    text = "WIN",
                    fontSize = 60.sp,
                    fillColor = Color(0xFFFFEA00),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 5.0.dp
                )
                TbcOutlinedText(
                    text = "★",
                    fontSize = 30.sp,
                    fillColor = Color(0xFFFFAB00),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 3.4.dp
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .padding(top = 44.dp)
                .graphicsLayer {
                    alpha = listDividerAlpha.value
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TbcOutlinedText(
                text = "RESULTS",
                fontSize = 14.sp,
                fillColor = Color(0xFFFFE082),
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.4.dp
            )

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                TbcPalette.GoldTop,
                                Color.Transparent
                            )
                        )
                    )
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .graphicsLayer {
                        translationX = rewardSlideOffsetX
                        alpha = rewardSlideProgress.value
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (rewardIcon != null) {
                        Image(
                            bitmap = rewardIcon,
                            contentDescription = "$rewardUnitName (Form $rewardFormNumber)",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(width = 52.dp, height = 40.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF5252)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$rewardUnitId",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    TbcOutlinedText(
                        text = "$rewardUnitName (Form $rewardFormNumber)",
                        fontSize = 16.sp,
                        fillColor = Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.6.dp,
                        textAlign = TextAlign.Start
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TbcOutlinedText(
                        text = "#${String.format(Locale.US, "%03d", rewardUnitId)}",
                        fontSize = 14.sp,
                        fillColor = Color(0xFFFFE082),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.4.dp
                    )
                    TbcOutlinedText(
                        text = "NEW",
                        fontSize = 14.sp,
                        fillColor = Color(0xFFFFD54F),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.4.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                TbcPalette.GoldTop,
                                Color.Transparent
                            )
                        )
                    )
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TbcOutlinedText(
                    text = "SCORE:",
                    fontSize = 16.sp,
                    fillColor = Color(0xFFFFE082),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.6.dp
                )
                TbcOutlinedText(
                    text = "$displayedScore",
                    fontSize = 23.sp,
                    fillColor = Color.White,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 3.0.dp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.graphicsLayer {
                    scaleX = xpStampScale.value
                    scaleY = xpStampScale.value
                    alpha = xpStampAlpha.value
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TbcOutlinedText(
                    text = "XP NHẬN ĐƯỢC:",
                    fontSize = 18.sp,
                    fillColor = Color.White,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.8.dp
                )
                TbcOutlinedText(
                    text = "+$earnedXp XP",
                    fontSize = 28.sp,
                    fillColor = Color(0xFFFFD54F),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 3.4.dp
                )
            }
        }

        if (impactFlashAlpha.value > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFFFF8E1).copy(alpha = impactFlashAlpha.value))
            )
        }

        // Nút XÁC NHẬN tĩnh hoàn toàn (không animation)
        if (xpStampedDone) {
            StaticVictoryConfirmButton(
                label = "XÁC NHẬN",
                onClick = onConfirm,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 22.dp, bottom = 18.dp)
                    .height(38.dp)
            )
        }
    }
}

@Composable
private fun StaticVictoryConfirmButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val staticInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(TbcPalette.GoldTop, TbcPalette.OrangeHot)
                )
            )
            .border(2.4.dp, TbcPalette.Ink, RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = staticInteraction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        TbcOutlinedText(
            text = label,
            fontSize = 14.sp,
            fillColor = Color.White,
            outlineColor = TbcPalette.Ink,
            strokeWidthDp = 2.6.dp
        )
    }
}

/**
 * Giao diện Thất bại LOST đồng bộ tông màu chủ đạo của The Battle Cats.
 */
@Composable
fun BattleCatsLostOverlay(
    reasonText: String,
    onRestart: () -> Unit,
    onBackToStageSelect: () -> Unit
) {
    val panelAlpha = remember { Animatable(0f) }
    val bannerScale = remember { Animatable(0.92f) }

    LaunchedEffect(Unit) {
        launch {
            panelAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        bannerScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xE81A0E06),
                        Color(0xF2261408),
                        Color(0xF6120803)
                    )
                )
            )
            .graphicsLayer { alpha = panelAlpha.value },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stripeColor = Color(0x12FFB300)
            val step = 42.dp.toPx()
            var x = -size.height
            while (x < size.width + size.height) {
                drawLine(
                    color = stripeColor,
                    start = Offset(x, 0f),
                    end = Offset(x + size.height * 0.65f, size.height),
                    strokeWidth = 10.dp.toPx()
                )
                x += step
            }
        }

        Column(
            modifier = Modifier
                .widthIn(min = 340.dp, max = 460.dp)
                .graphicsLayer {
                    scaleX = bannerScale.value
                    scaleY = bannerScale.value
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 5.dp)
                        .background(Color(0xFFE53935))
                        .border(1.dp, TbcPalette.Ink)
                )
                TbcOutlinedText(
                    text = "MISSION FAILED",
                    fontSize = 12.sp,
                    fillColor = TbcPalette.GoldTop,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.4.dp
                )
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 5.dp)
                        .background(Color(0xFFE53935))
                        .border(1.dp, TbcPalette.Ink)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xF5381D0C),
                                Color(0xF5211005)
                            )
                        )
                    )
                    .border(2.8.dp, TbcPalette.Ink, RoundedCornerShape(12.dp))
                    .padding(2.dp)
                    .border(1.5.dp, TbcPalette.GoldTop, RoundedCornerShape(10.dp))
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(8.dp)
                        .height(76.dp)
                        .background(Color(0xFFE53935))
                        .border(1.2.dp, TbcPalette.Ink)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TbcOutlinedText(
                        text = "LOST",
                        fontSize = 44.sp,
                        fillColor = Color(0xFFFF5252),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 4.2.dp
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .height(1.8.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        TbcPalette.GoldTop,
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    TbcOutlinedText(
                        text = reasonText,
                        fontSize = 11.5.sp,
                        fillColor = Color(0xFFFFF3E0),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.2.dp
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TbcComicActionButton(
                    label = "QUAY LẠI",
                    onClick = onBackToStageSelect,
                    topColor = TbcPalette.CreamTop,
                    botColor = TbcPalette.CreamBot,
                    textColor = Color.White,
                    fontSize = 13.5.sp,
                    cornerRadius = 10.dp,
                    horizontalPadding = 16.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                )

                TbcComicActionButton(
                    label = "RESTART",
                    onClick = onRestart,
                    topColor = TbcPalette.GoldTop,
                    botColor = TbcPalette.OrangeHot,
                    textColor = Color.White,
                    fontSize = 13.5.sp,
                    cornerRadius = 10.dp,
                    horizontalPadding = 16.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                )
            }
        }
    }
}

@Composable
fun StoryPauseDialog(
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onOpenExitConfirm: () -> Unit,
    onResume: () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(min = 270.dp, max = 330.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF0291A09), Color(0xF0140C04))
                )
            )
            .border(2.5.dp, TbcPalette.GoldTop, RoundedCornerShape(16.dp))
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TbcOutlinedText(
            text = "TẠM DỪNG",
            fontSize = 22.sp,
            fillColor = TbcPalette.GoldTop,
            outlineColor = TbcPalette.Ink,
            strokeWidthDp = 3.2.dp
        )

        TbcComicActionButton(
            label = if (isMuted) "ÂM THANH: TẮT" else "ÂM THANH: BẬT",
            onClick = onToggleMute,
            topColor = TbcPalette.CreamTop,
            botColor = TbcPalette.CreamBot,
            textColor = Color.White,
            fontSize = 13.sp,
            cornerRadius = 10.dp,
            horizontalPadding = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
        )

        TbcComicActionButton(
            label = "THOÁT",
            onClick = onOpenExitConfirm,
            topColor = Color(0xFFFF7043),
            botColor = Color(0xFFD32F2F),
            textColor = Color.White,
            fontSize = 13.sp,
            cornerRadius = 10.dp,
            horizontalPadding = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
        )

        TbcComicActionButton(
            label = "TIẾP TỤC",
            onClick = onResume,
            topColor = TbcPalette.GoldTop,
            botColor = TbcPalette.OrangeHot,
            textColor = Color.White,
            fontSize = 13.sp,
            cornerRadius = 10.dp,
            horizontalPadding = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
        )
    }
}

@Composable
fun StoryExitConfirmDialog(
    onStay: () -> Unit,
    onConfirmExit: () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(min = 290.dp, max = 360.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF52A0A0E), Color(0xF5140507))
                )
            )
            .border(2.5.dp, Color(0xFFFF5252), RoundedCornerShape(16.dp))
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TbcOutlinedText(
            text = "THÔNG BÁO",
            fontSize = 21.sp,
            fillColor = Color(0xFFFFD54F),
            outlineColor = TbcPalette.Ink,
            strokeWidthDp = 3.2.dp
        )

        Text(
            text = "Bạn có chắc muốn thoát trận đấu và quay về sảnh không?",
            color = Color.White,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TbcComicActionButton(
                label = "Ở LẠI",
                onClick = onStay,
                topColor = TbcPalette.CreamTop,
                botColor = TbcPalette.CreamBot,
                textColor = Color.White,
                fontSize = 12.sp,
                cornerRadius = 10.dp,
                horizontalPadding = 18.dp,
                modifier = Modifier.height(36.dp)
            )

            TbcComicActionButton(
                label = "ĐỒNG Ý THOÁT",
                onClick = onConfirmExit,
                topColor = Color(0xFFFF7043),
                botColor = Color(0xFFD32F2F),
                textColor = Color.White,
                fontSize = 12.sp,
                cornerRadius = 10.dp,
                horizontalPadding = 16.dp,
                modifier = Modifier.height(36.dp)
            )
        }
    }
}

@Composable
fun PauseBarsButton(
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessHigh),
        label = "pauseBarsScale"
    )

    Box(
        modifier = Modifier
            .size(width = 42.dp, height = 32.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(9.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(TbcPalette.GoldTop, TbcPalette.OrangeHot)
                )
            )
            .border(2.2.dp, TbcPalette.Ink, RoundedCornerShape(9.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.5.dp)
                    .height(15.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(Color.White)
                    .border(1.dp, TbcPalette.Ink, RoundedCornerShape(1.5.dp))
            )
            Box(
                modifier = Modifier
                    .width(4.5.dp)
                    .height(15.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(Color.White)
                    .border(1.dp, TbcPalette.Ink, RoundedCornerShape(1.5.dp))
            )
        }
    }
}

@Composable
fun NormalCatSummonSlot(
    stats: StoryUnitStats,
    icon: ImageBitmap?,
    remainingCooldownSec: Float,
    canAfford: Boolean,
    onLockedTap: () -> Unit,
    onSummon: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val isCoolingDown = remainingCooldownSec > 0f
    val isReady = !isCoolingDown && canAfford
    val chargeProgress = if (isCoolingDown && stats.cooldownSeconds > 0f) {
        (1f - (remainingCooldownSec / stats.cooldownSeconds)).coerceIn(0f, 1f)
    } else {
        1f
    }

    val tapPulseScale = remember { Animatable(1f) }
    val holdScale by animateFloatAsState(
        targetValue = if (pressed && isReady) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessHigh),
        label = "catSlotHoldScale"
    )
    val combinedScale = holdScale * tapPulseScale.value

    val dimIconColorFilter = remember {
        val matrix = ColorMatrix().apply {
            setToScale(0.42f, 0.42f, 0.42f, 1f)
        }
        ColorFilter.colorMatrix(matrix)
    }

    Box(
        modifier = Modifier
            .size(width = 64.dp, height = 50.dp)
            .graphicsLayer {
                scaleX = combinedScale
                scaleY = combinedScale
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    if (isReady) {
                        scope.launch {
                            tapPulseScale.stop()
                            tapPulseScale.snapTo(0.84f)
                            tapPulseScale.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = 0.46f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                        onSummon()
                    } else if (isCoolingDown) {
                        onLockedTap()
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = stats.displayName,
                contentScale = ContentScale.Fit,
                colorFilter = if (!isReady) dimIconColorFilter else null,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = String.format(Locale.US, "%03d", stats.unitId),
                color = if (!isReady) Color.Gray else Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 2.dp, bottom = if (isCoolingDown) 6.dp else 0.dp)
        ) {
            TbcOutlinedText(
                text = "${stats.summonCost}",
                fontSize = 10.sp,
                fillColor = if (canAfford) Color(0xFFFFEA00) else Color(0xFFFF6E6E),
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.3.dp
            )
        }

        if (isCoolingDown) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 3.dp, vertical = 1.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.Black)
                    .border(0.8.dp, Color(0xFF141824), RoundedCornerShape(2.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(chargeProgress)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFF0077FF), Color(0xFF29D4FF))
                            )
                        )
                )
            }
        }
    }
}
