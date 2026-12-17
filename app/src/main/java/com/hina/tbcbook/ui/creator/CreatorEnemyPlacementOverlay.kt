package com.hina.tbcbook.ui.creator

import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.story.TBC_VIEW_HEIGHT_UNITS
import com.hina.tbcbook.ui.story.WORLD_MAX_X
import com.hina.tbcbook.ui.story.WORLD_MIN_X
import com.hina.tbcbook.ui.story.WORLD_WIDTH_UNITS
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt
import kotlin.math.sin

private const val EDGE_PAN_FRACTION = 0.14f
private const val EDGE_PAN_MAX_SPEED_UNITS_PER_SEC = 2600f

/**
 * Lớp phủ tối toàn màn hình khi nhấn [ĐẶT] trong Creator Mode:
 * - Kéo thả tự do toàn sân (WORLD_MIN_X .. WORLD_MAX_X).
 * - Giữ tay sát mép trái/phải để tự động cuộn camera đi dọc bản đồ.
 * - Thả tay để xác nhận vị trí và kích hoạt animation dựng enemy giống đặt cọc Base.
 */
@Composable
fun CreatorEnemyPlacementOverlay(
    config: CreatorEnemySpawnConfig,
    enemyDisplayName: String,
    cameraWorldX: Float,
    cameraZoom: Float,
    onCameraWorldXChange: (Float) -> Unit,
    onConfirmDrop: (worldX: Float) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onCancel)

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var elapsedVisualSec by remember { mutableFloatStateOf(0f) }
    var isHolding by remember { mutableStateOf(false) }
    var lastTouchX by remember { mutableFloatStateOf(0f) }
    var targetWorldX by remember {
        mutableFloatStateOf(
            (cameraWorldX + 480f).coerceIn(WORLD_MIN_X, WORLD_MAX_X)
        )
    }

    val latestCameraWorldX by rememberUpdatedState(cameraWorldX)
    val latestCameraZoom by rememberUpdatedState(cameraZoom)
    val latestOnCameraChange by rememberUpdatedState(onCameraWorldXChange)
    val latestOnConfirmDrop by rememberUpdatedState(onConfirmDrop)

    val placeLabelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val placeLabelOutlinePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            style = Paint.Style.STROKE
            color = android.graphics.Color.rgb(18, 10, 5)
        }
    }
    val coordLabelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = android.graphics.Color.rgb(224, 247, 250)
        }
    }
    val coordLabelOutlinePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            style = Paint.Style.STROKE
            color = android.graphics.Color.rgb(12, 16, 24)
        }
    }

    // Đồng hồ hiệu ứng nhấp nháy & tự cuộn camera khi kéo sát mép
    LaunchedEffect(isHolding, viewportSize) {
        var lastNanos = withFrameNanos { it }
        while (isActive) {
            val now = withFrameNanos { it }
            val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNanos = now
            elapsedVisualSec += dt

            if (isHolding && viewportSize.width > 0 && viewportSize.height > 0) {
                val widthPx = viewportSize.width.toFloat()
                val edgeMarginPx = (widthPx * EDGE_PAN_FRACTION).coerceAtLeast(1f)
                val panRatio = when {
                    lastTouchX < edgeMarginPx -> -((edgeMarginPx - lastTouchX) / edgeMarginPx).coerceIn(0f, 1f)
                    lastTouchX > widthPx - edgeMarginPx -> ((lastTouchX - (widthPx - edgeMarginPx)) / edgeMarginPx).coerceIn(0f, 1f)
                    else -> 0f
                }

                val baseScale = viewportSize.height / TBC_VIEW_HEIGHT_UNITS
                val scale = (baseScale * latestCameraZoom).coerceAtLeast(0.001f)
                val visibleWorldWidth = widthPx / scale
                val maxCamX = (WORLD_WIDTH_UNITS - visibleWorldWidth).coerceAtLeast(0f)

                if (panRatio != 0f) {
                    val deltaX = panRatio * EDGE_PAN_MAX_SPEED_UNITS_PER_SEC * dt
                    val nextCamX = (latestCameraWorldX + deltaX).coerceIn(0f, maxCamX)
                    if (nextCamX != latestCameraWorldX) {
                        latestOnCameraChange(nextCamX)
                    }
                    targetWorldX = (nextCamX + lastTouchX / scale).coerceIn(WORLD_MIN_X, WORLD_MAX_X)
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { viewportSize = it }
    ) {
        // Canvas tối + dải mặt đất sáng toàn sân + mũi tên đặt enemy
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        down.consume()

                        if (size.width <= 0 || size.height <= 0) return@awaitEachGesture
                        val baseScale = size.height / TBC_VIEW_HEIGHT_UNITS
                        val scale = (baseScale * latestCameraZoom).coerceAtLeast(0.001f)

                        val pointerId = down.id
                        isHolding = true
                        lastTouchX = down.position.x.coerceIn(0f, size.width.toFloat())
                        targetWorldX = (latestCameraWorldX + lastTouchX / scale)
                            .coerceIn(WORLD_MIN_X, WORLD_MAX_X)

                        var releasedNormally = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                if (!change.pressed) {
                                    releasedNormally = true
                                    change.consume()
                                    break
                                }
                                change.consume()
                                val activeScale = ((size.height / TBC_VIEW_HEIGHT_UNITS) * latestCameraZoom)
                                    .coerceAtLeast(0.001f)
                                lastTouchX = change.position.x.coerceIn(0f, size.width.toFloat())
                                targetWorldX = (latestCameraWorldX + lastTouchX / activeScale)
                                    .coerceIn(WORLD_MIN_X, WORLD_MAX_X)
                            }
                        } finally {
                            isHolding = false
                        }

                        if (releasedNormally) {
                            latestOnConfirmDrop(targetWorldX)
                        }
                    }
                }
        ) {
            val baseScale = size.height / TBC_VIEW_HEIGHT_UNITS
            val scale = baseScale * cameraZoom
            val baseGroundY = size.height * 0.77f
            val zoomPivotY = size.height * 0.64f
            val gY = zoomPivotY + (baseGroundY - zoomPivotY) * cameraZoom

            // Phủ tối màn hình
            drawRect(
                color = Color.Black.copy(alpha = 0.50f),
                size = size
            )

            // Dải sáng toàn sân (WORLD_MIN_X .. WORLD_MAX_X)
            val zoneLeftPx = (WORLD_MIN_X - cameraWorldX) * scale
            val zoneRightPx = (WORLD_MAX_X - cameraWorldX) * scale
            val clampedLeft = zoneLeftPx.coerceIn(0f, size.width)
            val clampedRight = zoneRightPx.coerceIn(0f, size.width)

            if (clampedRight > clampedLeft) {
                val glowPulse = 0.68f + 0.32f * sin(elapsedVisualSec * 6.5f)
                val zoneW = clampedRight - clampedLeft

                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.55f to Color(0xFFFFD600).copy(alpha = 0.14f * glowPulse),
                        1.0f to Color(0xFFFFEA00).copy(alpha = 0.48f * glowPulse)
                    ),
                    topLeft = Offset(clampedLeft, gY - 120f * scale),
                    size = Size(zoneW, 120f * scale)
                )

                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color(0xFFFFF59D).copy(alpha = 0.90f * glowPulse),
                        0.35f to Color(0xFFFFD600).copy(alpha = 0.72f * glowPulse),
                        1.0f to Color(0xFFFF9100).copy(alpha = 0.25f)
                    ),
                    topLeft = Offset(clampedLeft, gY - 10f * scale),
                    size = Size(zoneW, 38f * scale)
                )

                drawLine(
                    color = Color(0xFFFFFF8D).copy(alpha = 0.95f),
                    start = Offset(clampedLeft, gY - 4f * scale),
                    end = Offset(clampedRight, gY - 4f * scale),
                    strokeWidth = 4.dp.toPx()
                )

                // Vạch biên trái/phải của sân
                if (zoneLeftPx in 0f..size.width) {
                    drawLine(
                        color = Color(0xFF00E5FF).copy(alpha = 0.9f),
                        start = Offset(zoneLeftPx, gY - 76f * scale),
                        end = Offset(zoneLeftPx, gY + 26f * scale),
                        strokeWidth = 3.dp.toPx()
                    )
                }
                if (zoneRightPx in 0f..size.width) {
                    drawLine(
                        color = Color(0xFF00E5FF).copy(alpha = 0.9f),
                        start = Offset(zoneRightPx, gY - 76f * scale),
                        end = Offset(zoneRightPx, gY + 26f * scale),
                        strokeWidth = 3.dp.toPx()
                    )
                }
            }

            // Vùng gợi ý tự cuộn khi đang giữ gần mép
            if (isHolding) {
                val edgeMarginPx = size.width * EDGE_PAN_FRACTION
                if (lastTouchX < edgeMarginPx) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to Color(0xFF00E5FF).copy(alpha = 0.28f),
                            1.0f to Color.Transparent
                        ),
                        topLeft = Offset.Zero,
                        size = Size(edgeMarginPx, size.height)
                    )
                } else if (lastTouchX > size.width - edgeMarginPx) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to Color.Transparent,
                            1.0f to Color(0xFF00E5FF).copy(alpha = 0.28f)
                        ),
                        topLeft = Offset(size.width - edgeMarginPx, 0f),
                        size = Size(edgeMarginPx, size.height)
                    )
                }

                // Mũi tên nhấp nháy giống hệt cơ chế đặt cọc Base
                val targetScreenX = (targetWorldX - cameraWorldX) * scale
                val blinkPhase = 0.5f + 0.5f * sin(elapsedVisualSec * 16f)
                val bounceOffsetY = sin(elapsedVisualSec * 12f) * 6.dp.toPx()

                val fillCol = if (blinkPhase >= 0.5f) Color(0xFFFF1744) else Color(0xFFFFD600)
                val rimCol = if (blinkPhase >= 0.5f) Color(0xFFFFD600) else Color(0xFFFF1744)

                val tipY = gY - 10.dp.toPx() + bounceOffsetY
                val arrowW = 42.dp.toPx()
                val arrowH = 48.dp.toPx()
                val arrowTopY = tipY - arrowH

                val arrowPath = Path().apply {
                    moveTo(targetScreenX - arrowW * 0.24f, arrowTopY)
                    lineTo(targetScreenX + arrowW * 0.24f, arrowTopY)
                    lineTo(targetScreenX + arrowW * 0.24f, arrowTopY + arrowH * 0.52f)
                    lineTo(targetScreenX + arrowW * 0.50f, arrowTopY + arrowH * 0.52f)
                    lineTo(targetScreenX, tipY)
                    lineTo(targetScreenX - arrowW * 0.50f, arrowTopY + arrowH * 0.52f)
                    lineTo(targetScreenX - arrowW * 0.24f, arrowTopY + arrowH * 0.52f)
                    close()
                }

                drawOval(
                    color = fillCol.copy(alpha = 0.65f),
                    topLeft = Offset(targetScreenX - 34.dp.toPx(), gY - 9.dp.toPx()),
                    size = Size(68.dp.toPx(), 18.dp.toPx())
                )

                drawPath(
                    path = arrowPath,
                    color = TbcPalette.Ink,
                    style = Stroke(width = 6.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
                )
                drawPath(
                    path = arrowPath,
                    color = fillCol
                )
                drawPath(
                    path = arrowPath,
                    color = rimCol,
                    style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round)
                )

                drawIntoCanvas { composeCanvas ->
                    val native = composeCanvas.nativeCanvas
                    val labelY = arrowTopY - 12.dp.toPx()
                    placeLabelOutlinePaint.textSize = 20.sp.toPx()
                    placeLabelOutlinePaint.strokeWidth = 4.5.dp.toPx()
                    placeLabelPaint.textSize = 20.sp.toPx()
                    placeLabelPaint.color = if (blinkPhase >= 0.5f) {
                        android.graphics.Color.rgb(255, 234, 0)
                    } else {
                        android.graphics.Color.rgb(255, 82, 82)
                    }

                    native.drawText("Đặt", targetScreenX, labelY, placeLabelOutlinePaint)
                    native.drawText("Đặt", targetScreenX, labelY, placeLabelPaint)

                    val lockTag = if (config.isLocked) " • LOCK" else ""
                    val coordText = "X:${targetWorldX.roundToInt()}$lockTag"
                    val coordY = labelY - 22.dp.toPx()
                    coordLabelOutlinePaint.textSize = 11.5.sp.toPx()
                    coordLabelOutlinePaint.strokeWidth = 3.dp.toPx()
                    coordLabelPaint.textSize = 11.5.sp.toPx()
                    native.drawText(coordText, targetScreenX, coordY, coordLabelOutlinePaint)
                    native.drawText(coordText, targetScreenX, coordY, coordLabelPaint)
                }
            }
        }

        // Hướng dẫn & thông tin enemy đang chờ đặt
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp, start = 76.dp, end = 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TbcOutlinedText(
                text = "NHẤN GIỮ & KÉO TOÀN SÂN (SÁT MÉP ĐỂ CUỘN) • THẢ TAY ĐỂ DỰNG",
                fontSize = 11.5.sp,
                fillColor = Color(0xFFFFEA00),
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.6.dp
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xCC0E131D))
                    .border(1.5.dp, Color(0xFF3E4C66), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val safeName = enemyDisplayName.ifBlank { "Enemy #${formatCreatorEnemyId(config.enemyId)}" }
                Text(
                    text = "#${formatCreatorEnemyId(config.enemyId)} $safeName",
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "HP ${config.hpMagnificationPct}%",
                    color = Color(0xFF69F0AE),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = "ATK ${config.atkMagnificationPct}%",
                    color = Color(0xFFFF8A80),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                if (config.isLocked) {
                    Text(
                        text = "LOCK",
                        color = Color(0xFF00E5FF),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
        }

        // Nút HỦY tách lớp để bấm không làm rơi enemy
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 14.dp, end = 14.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    Brush.verticalGradient(listOf(TbcPalette.RedTop, TbcPalette.RedBot))
                )
                .border(2.dp, TbcPalette.Ink, RoundedCornerShape(8.dp))
                .clickable(onClick = onCancel)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            TbcOutlinedText(
                text = "✕ HỦY",
                fontSize = 11.sp,
                fillColor = Color.White,
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.0.dp
            )
        }
    }
}
