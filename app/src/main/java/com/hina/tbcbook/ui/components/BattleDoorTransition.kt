package com.hina.tbcbook.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class BattleDoorBitmaps(
    val leftDoor: ImageBitmap? = null,
    val rightDoor: ImageBitmap? = null
)

class BattleDoorController {
    var isTransitioning by mutableStateOf(false)
        private set

    internal var requestNonce by mutableIntStateOf(0)
    internal var onMidpointAction: (() -> Unit)? = null
    internal var isHoldConditionActive: () -> Boolean = { false }

    /**
     * Đóng 2 cánh cửa -> đổi giao diện khi cửa khép kín -> giữ đóng nếu màn mới đang load -> mở cửa.
     * - Không dùng cho popup/overlay đè lên giao diện hiện tại.
     * - Khi màn đích không cần load nặng: ~0.34s đóng + ~0.07s khép + ~0.34s mở = ~0.75s.
     */
    fun navigate(
        isTargetLoading: () -> Boolean = { false },
        onSwitchScreen: () -> Unit
    ) {
        if (isTransitioning) return
        onMidpointAction = onSwitchScreen
        isHoldConditionActive = isTargetLoading
        isTransitioning = true
        requestNonce++
    }

    internal fun finishTransition() {
        onMidpointAction = null
        isHoldConditionActive = { false }
        isTransitioning = false
    }
}

@Composable
fun rememberBattleDoorController(): BattleDoorController {
    return remember { BattleDoorController() }
}

@Composable
fun BattleDoorTransitionHost(
    controller: BattleDoorController,
    modifier: Modifier = Modifier,
    closeDurationMs: Int = 340,
    openDurationMs: Int = 340,
    minClosedHoldMs: Long = 70L,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    var doorBitmaps by remember { mutableStateOf(BattleDoorBitmaps()) }

    // 0f = mở hoàn toàn ngoài màn hình, 1f = đóng khít chính giữa màn hình
    val doorProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        doorBitmaps = withContext(Dispatchers.IO) {
            loadBattleDoorBitmaps(context)
        }
    }

    LaunchedEffect(controller.requestNonce) {
        if (controller.requestNonce == 0) return@LaunchedEffect

        doorProgress.snapTo(0f)

        // 1. Đóng 2 cánh cửa vào giữa
        doorProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = closeDurationMs,
                easing = FastOutSlowInEasing
            )
        )

        // 2. Đổi sang giao diện đích ngay lúc cửa đã khép kín 100%
        controller.onMidpointAction?.invoke()

        // 3. Giữ nhịp khép tối thiểu (~70ms) để UI đích kịp khởi tạo trạng thái loading nếu có
        delay(minClosedHoldMs)

        // 4. Nếu giao diện đích đang load dữ liệu, giữ cửa đóng cho tới khi load xong
        while (controller.isHoldConditionActive()) {
            delay(24L)
        }

        // 5. Mở 2 cánh cửa ra để lộ giao diện mới
        doorProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = openDurationMs,
                easing = FastOutSlowInEasing
            )
        )

        controller.finishTransition()
    }

    Box(modifier = modifier.fillMaxSize()) {
        content()

        val progress = doorProgress.value
        if (controller.isTransitioning || progress > 0.001f) {
            // Chặn toàn bộ thao tác chạm xuyên xuống màn hình bên dưới trong lúc cửa đang đóng/mở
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
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val halfWidthDp = maxWidth / 2f
                val overlapDp = 1.dp
                val halfWidthPx = with(density) { (halfWidthDp + overlapDp).toPx() }
                val travelDistance = halfWidthPx * (1f - progress)

                // Cánh cửa bên TRÁI
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(halfWidthDp + overlapDp)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = -travelDistance
                        }
                ) {
                    val leftBmp = doorBitmaps.leftDoor
                    if (leftBmp != null) {
                        Image(
                            bitmap = leftBmp,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        FallbackBattleDoorHalf(isLeft = true)
                    }
                }

                // Cánh cửa bên PHẢI
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(halfWidthDp + overlapDp)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = travelDistance
                        }
                ) {
                    val rightBmp = doorBitmaps.rightDoor
                    if (rightBmp != null) {
                        Image(
                            bitmap = rightBmp,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        FallbackBattleDoorHalf(isLeft = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun FallbackBattleDoorHalf(isLeft: Boolean) {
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

private fun loadBattleDoorBitmaps(context: Context): BattleDoorBitmaps {
    return BattleDoorBitmaps(
        leftDoor = loadFirstMatchingDoorBitmap(
            context,
            listOf("door_left", "left_door", "cua_trai", "gate_left", "door_l")
        ),
        rightDoor = loadFirstMatchingDoorBitmap(
            context,
            listOf("door_right", "right_door", "cua_phai", "gate_right", "door_r")
        )
    )
}

private fun loadFirstMatchingDoorBitmap(context: Context, baseNames: List<String>): ImageBitmap? {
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
