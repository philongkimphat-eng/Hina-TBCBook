package com.hina.tbcbook.ui.story

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import java.util.Locale
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Hiệu ứng Cảnh báo Boss 4 giây đầu trận:
 * - 0.00s -> 0.55s: Đầu lâu mặt quỷ cách điệu (vẽ Canvas) hiện lên với hào quang đỏ sẫm & tàn lửa.
 * - 0.50s -> 1.35s: Hai hốc mắt lóe sáng và bắn tia sáng ngang ra 2 bên rồi tắt dần.
 * - 1.15s -> 2.35s: Dòng chữ cảnh báo & tên Boss dần hiện ra phía dưới đầu lâu.
 * - 2.45s -> 3.45s: Vết chém ngang ở trung tâm nở rộng và ép dẹt toàn bộ chữ.
 * - 3.40s -> 4.00s: Toàn bộ mặt quỷ và tàn lửa tan biến vào không trung.
 */
@Composable
fun StoryBossWarningOverlay(
    visible: Boolean,
    bossName: String,
    isMuted: Boolean,
    modifier: Modifier = Modifier
) {
    if (!visible) return

    val context = LocalContext.current
    val timeline = remember { Animatable(0f) }

    // Tự động nạp & phát SFX từ assets/battle/sfx/boss_warning.ogg (.mp3/.wav)
    DisposableEffect(visible) {
        val player = if (visible && !isMuted) {
            createBossWarningMediaPlayer(context)?.apply {
                runCatching { start() }
            }
        } else {
            null
        }
        onDispose {
            runCatching {
                if (player?.isPlaying == true) player.stop()
                player?.release()
            }
        }
    }

    LaunchedEffect(visible) {
        timeline.snapTo(0f)
        timeline.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = BOSS_WARNING_DURATION_MS.toInt(),
                easing = LinearEasing
            )
        )
    }

    val tSec = timeline.value * 4.0f

    // Pha 1: Mặt quỷ xuất hiện (0.00s -> 0.55s)
    val skullAppearP = (tSec / 0.55f).coerceIn(0f, 1f)
    val skullEnterScale = 1.38f - 0.38f * (1f - (1f - skullAppearP).pow(3f))

    // Pha 2: Hai hốc mắt lóe tia sáng ngang 2 bên rồi tắt (0.50s -> 1.35s)
    val eyeBeamP = ((tSec - 0.50f) / 0.85f).coerceIn(0f, 1f)
    val eyeBeamIntensity = if (eyeBeamP in 0.001f..0.999f) {
        sin(eyeBeamP * Math.PI).toFloat().pow(0.72f)
    } else {
        0f
    }
    val eyeBeamReach = (eyeBeamP / 0.42f).coerceIn(0f, 1f)

    // Pha 3: Chữ dần hiện ra phía dưới đầu lâu (1.15s -> 2.35s)
    val textRevealP = ((tSec - 1.15f) / 1.20f).coerceIn(0f, 1f)
    val smoothTextReveal = textRevealP * textRevealP * (3f - 2f * textRevealP)

    // Pha 4: Vết gạch ngang trung tâm nở ra và ép hẹp toàn bộ chữ (2.45s -> 3.45s)
    val slashExpandP = ((tSec - 2.45f) / 0.32f).coerceIn(0f, 1f)
    val textCrushP = ((tSec - 2.74f) / 0.52f).coerceIn(0f, 1f)
    val slashCloseP = ((tSec - 3.22f) / 0.24f).coerceIn(0f, 1f)

    val textVerticalScale = (1f - textCrushP * textCrushP).coerceIn(0f, 1f)
    val textHorizontalStretch = 1f + textCrushP * 0.16f
    val textVisibleAlpha = if (tSec < 1.15f) {
        0f
    } else {
        (1f - ((textCrushP - 0.72f) / 0.28f).coerceIn(0f, 1f))
    }

    // Pha 5: Tan biến hoàn toàn (3.40s -> 4.00s)
    val dissolveP = ((tSec - 3.40f) / 0.60f).coerceIn(0f, 1f)
    val masterAlpha = (skullAppearP * (1f - dissolveP)).coerceIn(0f, 1f)
    val dissolveRiseDp = dissolveP * 22f
    val dissolveScale = 1f + dissolveP * 0.12f

    val microTremorX = if (tSec in 0.45f..1.35f) {
        sin(tSec * 58f) * 2.5f * eyeBeamIntensity
    } else {
        0f
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        // Lớp Canvas vẽ hào quang tối nền, đầu lâu mặt quỷ, tia sáng mắt & tàn lửa
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = masterAlpha
                }
        ) {
            val cx = size.width * 0.5f + microTremorX.dp.toPx()
            val skullCy = size.height * 0.27f - dissolveRiseDp.dp.toPx()
            val unit = (size.minDimension * 0.145f) * skullEnterScale * dissolveScale

            // Hào quang tối đỏ sẫm tập trung sau đầu lâu
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xB8240308),
                        Color(0x66120205),
                        Color.Transparent
                    ),
                    center = Offset(cx, skullCy + unit * 0.35f),
                    radius = size.width * 0.52f
                ),
                size = size
            )

            // Hạt tàn lửa bay lên xung quanh mặt quỷ
            for (i in 0 until 14) {
                val angle = (i * 0.47f) + tSec * 1.4f
                val radiusX = unit * (1.15f + (i % 4) * 0.38f)
                val emberX = cx + cos(angle) * radiusX
                val floatProgress = ((tSec * 0.55f + i * 0.13f) % 1f)
                val emberY = skullCy + unit * 0.8f - floatProgress * unit * 2.4f
                val emberAlpha = sin(floatProgress * Math.PI).toFloat().coerceIn(0f, 1f) * 0.78f
                val emberR = (2.2f + (i % 3) * 1.1f).dp.toPx()

                drawCircle(
                    color = if (i % 2 == 0) {
                        Color(0xFFFF5252).copy(alpha = emberAlpha)
                    } else {
                        Color(0xFFFFD54F).copy(alpha = emberAlpha)
                    },
                    radius = emberR,
                    center = Offset(emberX, emberY)
                )
            }

            // 1. Cặp sừng quỷ uốn cong đối xứng 2 bên
            val leftHorn = Path().apply {
                moveTo(cx - unit * 0.46f, skullCy - unit * 0.38f)
                cubicTo(
                    cx - unit * 1.18f, skullCy - unit * 0.46f,
                    cx - unit * 1.32f, skullCy - unit * 1.08f,
                    cx - unit * 0.84f, skullCy - unit * 1.36f
                )
                cubicTo(
                    cx - unit * 0.94f, skullCy - unit * 0.94f,
                    cx - unit * 0.78f, skullCy - unit * 0.68f,
                    cx - unit * 0.28f, skullCy - unit * 0.58f
                )
                close()
            }
            val rightHorn = Path().apply {
                moveTo(cx + unit * 0.46f, skullCy - unit * 0.38f)
                cubicTo(
                    cx + unit * 1.18f, skullCy - unit * 0.46f,
                    cx + unit * 1.32f, skullCy - unit * 1.08f,
                    cx + unit * 0.84f, skullCy - unit * 1.36f
                )
                cubicTo(
                    cx + unit * 0.94f, skullCy - unit * 0.94f,
                    cx + unit * 0.78f, skullCy - unit * 0.68f,
                    cx + unit * 0.28f, skullCy - unit * 0.58f
                )
                close()
            }

            val hornBrush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFF5252), Color(0xFF7F0000), Color(0xFF210408)),
                startY = skullCy - unit * 1.36f,
                endY = skullCy - unit * 0.35f
            )
            drawPath(leftHorn, brush = hornBrush)
            drawPath(leftHorn, color = TbcPalette.Ink, style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round))
            drawPath(rightHorn, brush = hornBrush)
            drawPath(rightHorn, color = TbcPalette.Ink, style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round))

            // 2. Hộp sọ mặt quỷ cách điệu (gò má góc cạnh + hàm răng nanh)
            val jawClench = sin(tSec * 9f) * unit * 0.025f
            val skullPath = Path().apply {
                moveTo(cx, skullCy - unit * 0.74f)
                cubicTo(
                    cx + unit * 0.58f, skullCy - unit * 0.74f,
                    cx + unit * 0.82f, skullCy - unit * 0.34f,
                    cx + unit * 0.72f, skullCy + unit * 0.06f
                )
                // Gò má phải nhọn
                lineTo(cx + unit * 0.86f, skullCy + unit * 0.24f)
                lineTo(cx + unit * 0.54f, skullCy + unit * 0.44f)
                // Hàm dưới & răng nanh
                lineTo(cx + unit * 0.42f, skullCy + unit * 0.78f + jawClench)
                lineTo(cx + unit * 0.24f, skullCy + unit * 0.64f + jawClench)
                lineTo(cx + unit * 0.12f, skullCy + unit * 0.82f + jawClench)
                lineTo(cx, skullCy + unit * 0.68f + jawClench)
                lineTo(cx - unit * 0.12f, skullCy + unit * 0.82f + jawClench)
                lineTo(cx - unit * 0.24f, skullCy + unit * 0.64f + jawClench)
                lineTo(cx - unit * 0.42f, skullCy + unit * 0.78f + jawClench)
                // Gò má trái nhọn
                lineTo(cx - unit * 0.54f, skullCy + unit * 0.44f)
                lineTo(cx - unit * 0.86f, skullCy + unit * 0.24f)
                lineTo(cx - unit * 0.72f, skullCy + unit * 0.06f)
                cubicTo(
                    cx - unit * 0.82f, skullCy - unit * 0.34f,
                    cx - unit * 0.58f, skullCy - unit * 0.74f,
                    cx, skullCy - unit * 0.74f
                )
                close()
            }

            drawPath(
                path = skullPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF3A0D16), Color(0xFF1A0509), Color(0xFF0D0204)),
                    startY = skullCy - unit * 0.74f,
                    endY = skullCy + unit * 0.84f
                )
            )
            drawPath(
                path = skullPath,
                color = Color(0xFFFF3D3D),
                style = Stroke(width = 2.4.dp.toPx(), join = StrokeJoin.Round)
            )
            drawPath(
                path = skullPath,
                color = TbcPalette.Ink,
                style = Stroke(width = 4.6.dp.toPx(), join = StrokeJoin.Round)
            )

            // Ấn ký trán quỷ (hình thoi phát sáng mờ)
            val foreheadMark = Path().apply {
                moveTo(cx, skullCy - unit * 0.56f)
                lineTo(cx + unit * 0.10f, skullCy - unit * 0.38f)
                lineTo(cx, skullCy - unit * 0.24f)
                lineTo(cx - unit * 0.10f, skullCy - unit * 0.38f)
                close()
            }
            drawPath(foreheadMark, color = Color(0xFFFF1744).copy(alpha = 0.78f))

            // 3. Hai hốc mắt xếch dữ tợn
            val eyeY = skullCy - unit * 0.04f
            val leftEyeX = cx - unit * 0.31f
            val rightEyeX = cx + unit * 0.31f

            val leftSocket = Path().apply {
                moveTo(cx - unit * 0.11f, eyeY + unit * 0.05f)
                lineTo(cx - unit * 0.52f, eyeY - unit * 0.14f)
                lineTo(cx - unit * 0.46f, eyeY + unit * 0.16f)
                lineTo(cx - unit * 0.15f, eyeY + unit * 0.18f)
                close()
            }
            val rightSocket = Path().apply {
                moveTo(cx + unit * 0.11f, eyeY + unit * 0.05f)
                lineTo(cx + unit * 0.52f, eyeY - unit * 0.14f)
                lineTo(cx + unit * 0.46f, eyeY + unit * 0.16f)
                lineTo(cx + unit * 0.15f, eyeY + unit * 0.18f)
                close()
            }

            drawPath(leftSocket, color = Color(0xFF090102))
            drawPath(rightSocket, color = Color(0xFF090102))

            // Hốc mũi đầu lâu ở giữa
            val nosePath = Path().apply {
                moveTo(cx, eyeY + unit * 0.20f)
                lineTo(cx + unit * 0.09f, eyeY + unit * 0.40f)
                lineTo(cx, eyeY + unit * 0.35f)
                lineTo(cx - unit * 0.09f, eyeY + unit * 0.40f)
                close()
            }
            drawPath(nosePath, color = Color(0xFF090102))

            // 4. Lóe tia sáng từ 2 hốc mắt ra 2 bên rồi tắt dần
            if (eyeBeamIntensity > 0.005f) {
                val glowColor = Color(0xFFFF1744).copy(alpha = 0.92f * eyeBeamIntensity)
                val coreColor = Color(0xFFFFF59D).copy(alpha = 0.98f * eyeBeamIntensity)

                drawPath(leftSocket, color = glowColor)
                drawPath(rightSocket, color = glowColor)

                val beamLength = size.width * 0.46f * eyeBeamReach
                val beamThickness = (14.dp.toPx() * eyeBeamIntensity).coerceAtLeast(2f)

                // Tia sáng bắn sang trái từ mắt trái
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, glowColor, coreColor),
                        startX = (leftEyeX - beamLength).coerceAtLeast(0f),
                        endX = leftEyeX
                    ),
                    topLeft = Offset((leftEyeX - beamLength).coerceAtLeast(0f), eyeY - beamThickness * 0.5f),
                    size = Size(beamLength.coerceAtMost(leftEyeX), beamThickness)
                )

                // Tia sáng bắn sang phải từ mắt phải
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(coreColor, glowColor, Color.Transparent),
                        startX = rightEyeX,
                        endX = (rightEyeX + beamLength).coerceAtMost(size.width)
                    ),
                    topLeft = Offset(rightEyeX, eyeY - beamThickness * 0.5f),
                    size = Size(beamLength.coerceAtMost(size.width - rightEyeX), beamThickness)
                )

                // Ngôi sao 4 cánh lóe sáng ngay tâm mỗi hốc mắt
                val starHalfW = unit * 0.55f * eyeBeamIntensity
                val starHalfH = unit * 0.26f * eyeBeamIntensity
                listOf(leftEyeX, rightEyeX).forEach { ex ->
                    drawLine(
                        color = coreColor,
                        start = Offset(ex - starHalfW, eyeY),
                        end = Offset(ex + starHalfW, eyeY),
                        strokeWidth = 3.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = coreColor,
                        start = Offset(ex, eyeY - starHalfH),
                        end = Offset(ex, eyeY + starHalfH),
                        strokeWidth = 2.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // Khối chữ phía dưới đầu lâu: Hiện dần -> Vết cắt ngang trung tâm nở ra ép hẹp chữ -> Tan biến
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 186.dp),
            contentAlignment = Alignment.Center
        ) {
            // Chữ cảnh báo + Tên Boss
            if (textVisibleAlpha > 0.005f) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = textVisibleAlpha * (1f - dissolveP)
                            scaleX = textHorizontalStretch
                            scaleY = textVerticalScale
                            translationY = -dissolveRiseDp.dp.toPx()
                        }
                        .padding(horizontal = 24.dp)
                ) {
                    Box(
                        modifier = Modifier.graphicsLayer {
                            // Cắt hiển thị chữ mượt từ trái sang phải khi hiện dần
                            clip = true
                        }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            TbcOutlinedText(
                                text = "BOSS ĐANG TIẾN ĐẾN TỪ PHÍA ĐÔNG",
                                fontSize = 12.5.sp,
                                fillColor = Color(0xFFFF6E6E).copy(alpha = smoothTextReveal),
                                outlineColor = TbcPalette.Ink.copy(alpha = smoothTextReveal),
                                strokeWidthDp = 2.6.dp,
                                textAlign = TextAlign.Center
                            )
                            TbcOutlinedText(
                                text = bossName.uppercase(Locale.US),
                                fontSize = 23.sp,
                                fillColor = Color(0xFFFFEA00).copy(alpha = smoothTextReveal),
                                outlineColor = TbcPalette.Ink.copy(alpha = smoothTextReveal),
                                strokeWidthDp = 3.6.dp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Vết gạch ngang ở trung tâm nở rộng và ép dẹt chữ
            if (slashExpandP > 0.005f && slashCloseP < 0.995f) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .height(32.dp)
                        .graphicsLayer {
                            translationY = -dissolveRiseDp.dp.toPx()
                        }
                ) {
                    val midX = size.width * 0.5f
                    val midY = size.height * 0.5f
                    val currentHalfW = (size.width * 0.5f) * slashExpandP * (1f - slashCloseP)
                    val slashThickness = (10.dp.toPx() * (1f - textCrushP * 0.65f) * (1f - slashCloseP))
                        .coerceAtLeast(1.5f)

                    if (currentHalfW > 1f) {
                        clipRect(
                            left = midX - currentHalfW,
                            top = 0f,
                            right = midX + currentHalfW,
                            bottom = size.height
                        ) {
                            // Quầng sáng đỏ của nhát cắt
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0xFFFF1744),
                                        Color(0xFFFFEA00),
                                        Color(0xFFFF1744),
                                        Color.Transparent
                                    ),
                                    startX = midX - currentHalfW,
                                    endX = midX + currentHalfW
                                ),
                                start = Offset(midX - currentHalfW, midY),
                                end = Offset(midX + currentHalfW, midY),
                                strokeWidth = slashThickness * 2.2f,
                                cap = StrokeCap.Round
                            )
                            // Lõi trắng sắc bén ở chính giữa
                            drawLine(
                                color = Color.White,
                                start = Offset(midX - currentHalfW * 0.92f, midY),
                                end = Offset(midX + currentHalfW * 0.92f, midY),
                                strokeWidth = slashThickness * 0.72f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun createBossWarningMediaPlayer(context: Context): MediaPlayer? {
    val candidates = listOf(
        "battle/sfx/boss_warning.ogg",
        "battle/sfx/boss_warning.mp3",
        "battle/sfx/boss_warning.wav",
        "battle/sfx/boss_warning.m4a",
        "sfx/boss_warning.ogg",
        "sfx/boss_warning.mp3",
        "sfx/boss_warning.wav"
    )
    for (assetPath in candidates) {
        val player = runCatching {
            val afd = context.assets.openFd(assetPath)
            MediaPlayer().apply {
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setVolume(1.0f, 1.0f)
                prepare()
            }
        }.getOrNull()
        if (player != null) return player
    }
    return null
}
