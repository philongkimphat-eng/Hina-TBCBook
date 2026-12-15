package com.hina.tbcbook.ui.story

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.pow
import kotlin.math.sin

/**
 * Cảnh báo Boss nhỏ gọn (3.85s):
 * - 0.00s -> 0.55s: Lóe sáng 4 cánh + vòng sóng mỏng; biểu tượng mặt quỷ trắng nhỏ gọn
 *                   và 2 dòng chữ (Tên Boss + mô tả) hiện lên ngay dưới thanh HUD.
 * - 0.55s -> 2.55s: Giữ ổn định với quầng sáng đỏ nhẹ sau mặt quỷ.
 * - 2.55s -> 3.05s: Mặt quỷ lóe sáng nhẹ và tan biến trước.
 * - 3.05s -> 3.85s: Vết chém nhọn 2 đầu (lõi đen viền đỏ) cắt ngang giữa chữ,
 *                   ép dẹt chữ theo chiều dọc rồi khép lại biến mất.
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

    val totalSec = BOSS_WARNING_DURATION_MS / 1000f
    val tSec = timeline.value * totalSec

    // Pha 1: Lóe sáng + mặt quỷ & chữ xuất hiện (0.00s -> 0.55s)
    val enterP = (tSec / 0.45f).coerceIn(0f, 1f)
    val smoothEnter = 1f - (1f - enterP).pow(3f)

    val burstP = (tSec / 0.52f).coerceIn(0f, 1f)
    val burstAlpha = if (burstP in 0.001f..0.999f) {
        sin(burstP * Math.PI).toFloat().pow(0.75f)
    } else {
        0f
    }

    // Pha 2: Mặt quỷ lóe nhẹ rồi biến mất trước (2.55s -> 3.05s)
    val iconExitP = ((tSec - 2.55f) / 0.50f).coerceIn(0f, 1f)
    val iconExitFlash = if (iconExitP in 0.05f..0.65f) {
        sin(((iconExitP - 0.05f) / 0.60f) * Math.PI).toFloat()
    } else {
        0f
    }
    val iconAlpha = (smoothEnter * (1f - iconExitP)).coerceIn(0f, 1f)
    val iconScale = (0.82f + 0.18f * smoothEnter) + iconExitFlash * 0.14f

    // Pha 3: Vết chém nhọn 2 đầu cắt ngang & ép dẹt chữ (3.05s -> 3.85s)
    val slashGrowP = ((tSec - 3.05f) / 0.24f).coerceIn(0f, 1f)
    val textSquashP = ((tSec - 3.22f) / 0.40f).coerceIn(0f, 1f)
    val slashCloseP = ((tSec - 3.58f) / 0.27f).coerceIn(0f, 1f)

    val textScaleY = (1f - textSquashP * textSquashP).coerceIn(0f, 1f)
    val textScaleX = (0.94f + 0.06f * smoothEnter) + textSquashP * 0.10f
    val textAlpha = (smoothEnter * (1f - ((textSquashP - 0.78f) / 0.22f).coerceIn(0f, 1f)))
        .coerceIn(0f, 1f)

    val auraPulse = 0.82f + 0.18f * sin(tSec * 5.5f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 64.dp), // Nằm gọn bên dưới nút Pause & đồng hồ 05:00
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Biểu tượng mặt quỷ trắng nhỏ gọn + hiệu ứng lóe sáng mở đầu
        Box(
            modifier = Modifier.size(width = 180.dp, height = 46.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.54f
                val u = 15.dp.toPx() * iconScale

                // Quầng sáng đỏ nhẹ phía sau mặt quỷ
                if (iconAlpha > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0x99FF1744).copy(alpha = 0.65f * iconAlpha * auraPulse),
                                Color(0x33D50000).copy(alpha = 0.30f * iconAlpha),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = u * 2.1f
                        ),
                        radius = u * 2.1f,
                        center = Offset(cx, cy)
                    )
                }

                // Vòng sóng xung kích + tia lóe sáng ngang khi mới xuất hiện
                if (burstAlpha > 0.01f) {
                    val ringRadius = (10.dp.toPx() + 44.dp.toPx() * burstP)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.45f * burstAlpha),
                        radius = ringRadius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.6.dp.toPx())
                    )

                    val streakHalfW = 86.dp.toPx() * (0.35f + 0.65f * burstP)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.75f * burstAlpha),
                                Color.Transparent
                            ),
                            startX = cx - streakHalfW,
                            endX = cx + streakHalfW
                        ),
                        topLeft = Offset(cx - streakHalfW, cy - 1.5.dp.toPx()),
                        size = Size(streakHalfW * 2f, 3.dp.toPx())
                    )
                }

                // Mặt quỷ trắng tối giản (phong cách Guardian Tales)
                if (iconAlpha > 0.01f) {
                    val demonHead = Path().apply {
                        // Đỉnh đầu tròn
                        moveTo(cx - u * 0.46f, cy - u * 0.46f)
                        cubicTo(
                            cx - u * 0.22f, cy - u * 0.62f,
                            cx + u * 0.22f, cy - u * 0.62f,
                            cx + u * 0.46f, cy - u * 0.46f
                        )
                        // Sừng phải uốn cong lên
                        cubicTo(
                            cx + u * 0.88f, cy - u * 0.56f,
                            cx + u * 0.96f, cy - u * 0.96f,
                            cx + u * 0.64f, cy - u * 1.16f
                        )
                        cubicTo(
                            cx + u * 0.72f, cy - u * 0.86f,
                            cx + u * 0.62f, cy - u * 0.68f,
                            cx + u * 0.34f, cy - u * 0.56f
                        )
                        // Má phải & cằm thuôn gọn
                        moveTo(cx + u * 0.46f, cy - u * 0.46f)
                        cubicTo(
                            cx + u * 0.76f, cy - u * 0.24f,
                            cx + u * 0.74f, cy + u * 0.24f,
                            cx + u * 0.42f, cy + u * 0.48f
                        )
                        cubicTo(
                            cx + u * 0.20f, cy + u * 0.64f,
                            cx - u * 0.20f, cy + u * 0.64f,
                            cx - u * 0.42f, cy + u * 0.48f
                        )
                        // Má trái
                        cubicTo(
                            cx - u * 0.74f, cy + u * 0.24f,
                            cx - u * 0.76f, cy - u * 0.24f,
                            cx - u * 0.46f, cy - u * 0.46f
                        )
                        // Sừng trái uốn cong lên
                        cubicTo(
                            cx - u * 0.88f, cy - u * 0.56f,
                            cx - u * 0.96f, cy - u * 0.96f,
                            cx - u * 0.64f, cy - u * 1.16f
                        )
                        cubicTo(
                            cx - u * 0.72f, cy - u * 0.86f,
                            cx - u * 0.62f, cy - u * 0.68f,
                            cx - u * 0.34f, cy - u * 0.56f
                        )
                        close()
                    }

                    // Đổ bóng mềm phía sau biểu tượng trắng
                    drawPath(
                        path = demonHead,
                        color = Color(0x991A0308).copy(alpha = 0.65f * iconAlpha),
                        style = Stroke(width = 3.dp.toPx())
                    )
                    drawPath(
                        path = demonHead,
                        color = Color.White.copy(alpha = iconAlpha)
                    )

                    // Hai mắt xếch sắc cạnh khoét vào trong mặt quỷ
                    val eyeColor = Color(0xFF2B070E).copy(alpha = iconAlpha)
                    val leftEye = Path().apply {
                        moveTo(cx - u * 0.12f, cy + u * 0.06f)
                        lineTo(cx - u * 0.46f, cy - u * 0.14f)
                        lineTo(cx - u * 0.40f, cy + u * 0.14f)
                        lineTo(cx - u * 0.16f, cy + u * 0.18f)
                        close()
                    }
                    val rightEye = Path().apply {
                        moveTo(cx + u * 0.12f, cy + u * 0.06f)
                        lineTo(cx + u * 0.46f, cy - u * 0.14f)
                        lineTo(cx + u * 0.40f, cy + u * 0.14f)
                        lineTo(cx + u * 0.16f, cy + u * 0.18f)
                        close()
                    }
                    drawPath(leftEye, color = eyeColor)
                    drawPath(rightEye, color = eyeColor)
                }

                // Ngôi sao lóe sáng 4 cánh lúc xuất hiện & lúc mặt quỷ tan biến
                val flareStrength = maxOf(burstAlpha, iconExitFlash * 0.85f)
                if (flareStrength > 0.01f) {
                    val hLen = 28.dp.toPx() * flareStrength
                    val vLen = 18.dp.toPx() * flareStrength
                    drawLine(
                        color = Color.White.copy(alpha = 0.95f * flareStrength),
                        start = Offset(cx - hLen, cy - u * 0.1f),
                        end = Offset(cx + hLen, cy - u * 0.1f),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.95f * flareStrength),
                        start = Offset(cx, cy - u * 0.1f - vLen),
                        end = Offset(cx, cy - u * 0.1f + vLen),
                        strokeWidth = 2.0.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // 2. Khối 2 dòng chữ trắng sạch + vết chém nhọn 2 đầu ép dẹt chữ
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            if (textAlpha > 0.01f) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = textAlpha
                            scaleX = textScaleX
                            scaleY = textScaleY
                        }
                        .padding(horizontal = 32.dp)
                ) {
                    Text(
                        text = bossName,
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        style = TextStyle(
                            shadow = Shadow(
                                color = Color(0xD9000000),
                                offset = Offset(0f, 2f),
                                blurRadius = 6f
                            )
                        )
                    )
                    Text(
                        text = "Boss đang tiến đến từ phía Đông",
                        color = Color(0xFFF5F5F5),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        style = TextStyle(
                            shadow = Shadow(
                                color = Color(0xD9000000),
                                offset = Offset(0f, 1.5f),
                                blurRadius = 5f
                            )
                        )
                    )
                }
            }

            // Vết chém hình thoi dẹt nhọn 2 đầu (lõi đen + viền đỏ cam) cắt ngang giữa chữ
            if (slashGrowP > 0.01f && slashCloseP < 0.99f) {
                Canvas(
                    modifier = Modifier
                        .width(300.dp)
                        .height(22.dp)
                ) {
                    val midX = size.width * 0.5f
                    val midY = size.height * 0.5f
                    val halfW = (size.width * 0.5f) * slashGrowP * (1f - slashCloseP)
                    val halfH = (6.5.dp.toPx() * (1f - textSquashP * 0.45f) * (1f - slashCloseP))
                        .coerceAtLeast(1.dp.toPx())

                    if (halfW > 2f) {
                        val bladePath = Path().apply {
                            moveTo(midX - halfW, midY)
                            quadraticTo(midX, midY - halfH, midX + halfW, midY)
                            quadraticTo(midX, midY + halfH, midX - halfW, midY)
                            close()
                        }

                        // Viền sáng đỏ cam bên ngoài nhát chém
                        drawPath(
                            path = bladePath,
                            color = Color(0xFFFF3D00).copy(alpha = 0.92f),
                            style = Stroke(width = 2.2.dp.toPx())
                        )
                        // Lõi đen sắc lẹm bên trong
                        drawPath(
                            path = bladePath,
                            color = Color(0xFF140406)
                        )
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
