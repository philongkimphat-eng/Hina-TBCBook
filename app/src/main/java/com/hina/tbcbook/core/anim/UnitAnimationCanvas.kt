package com.hina.tbcbook.core.anim

import android.graphics.Canvas as NativeCanvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Lõi tính toán khung xương & vẽ 1 khung hình (30 FPS) theo đúng quy tắc Battle Cats:
 * - Tọa độ con tính từ góc trên-trái của bộ phận cha (trừ đi pivot của cha)
 * - Nội suy Linear (0), Step (1), Exponential (2), và Lagrange Polynomial (3)
 * - Kế thừa độ mờ (opacity), hỗ trợ lật ngang/dọc và chế độ phát sáng cộng màu (glow = 1)
 */
object UnitAnimRenderer {

    private val DISCRETE_MODS = setOf(0, 1, 2, 3, 13, 14)
    private val ADDITIVE_XFERMODE = PorterDuffXfermode(PorterDuff.Mode.ADD)

    private class PartPose(
        val index: Int,
        var parentId: Int,
        var imgcutId: Int,
        var zDepth: Int,
        var x: Float,
        var y: Float,
        var pivotX: Float,
        var pivotY: Float,
        var scaleX: Float,
        var scaleY: Float,
        var rotationDeg: Float,
        var opacity: Float,
        var glow: Int,
        var flipX: Boolean = false,
        var flipY: Boolean = false
    )

    fun drawUnitFrame(
        canvas: NativeCanvas,
        bundle: UnitAnimBundle,
        anim: MaAnim?,
        frame: Float,
        originX: Float,
        originY: Float,
        renderScale: Float = 1f,
        flipHorizontal: Boolean = false,
        paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    ) {
        val model = bundle.model
        val parts = model.parts
        if (parts.isEmpty()) return

        val scaleUnit = model.scaleUnit.toFloat()
        val angleUnit = model.angleUnit.toFloat()
        val opacityUnit = model.opacityUnit.toFloat()

        // 1. Khởi tạo tư thế mặc định từ .mamodel
        val poses = Array(parts.size) { i ->
            val p = parts[i]
            PartPose(
                index = i,
                parentId = p.parentId,
                imgcutId = p.imgcutId,
                zDepth = p.zDepth,
                x = p.x.toFloat(),
                y = p.y.toFloat(),
                pivotX = p.pivotX.toFloat(),
                pivotY = p.pivotY.toFloat(),
                scaleX = p.scaleX / scaleUnit,
                scaleY = p.scaleY / scaleUnit,
                rotationDeg = p.rotation * 360f / angleUnit,
                opacity = (p.opacity / opacityUnit).coerceIn(0f, 1f),
                glow = p.glow
            )
        }

        // 2. Áp các track keyframe của .maanim tại khung hình `frame`
        if (anim != null) {
            for (track in anim.tracks) {
                val pIdx = track.partId
                if (pIdx !in poses.indices) continue
                val value = evaluateTrack(track, frame) ?: continue
                val pose = poses[pIdx]
                when (track.modId) {
                    0 -> pose.parentId = value.roundToInt()
                    2 -> pose.imgcutId = value.roundToInt()
                    3 -> pose.zDepth = value.roundToInt()
                    4 -> pose.x += value
                    5 -> pose.y += value
                    6 -> pose.pivotX += value
                    7 -> pose.pivotY += value
                    8 -> {
                        val s = value / scaleUnit
                        pose.scaleX *= s
                        pose.scaleY *= s
                    }
                    9 -> pose.scaleX *= (value / scaleUnit)
                    10 -> pose.scaleY *= (value / scaleUnit)
                    11 -> pose.rotationDeg += value * 360f / angleUnit
                    12 -> pose.opacity *= (value / opacityUnit)
                    13 -> if (value.roundToInt() != 0) pose.flipX = !pose.flipX
                    14 -> if (value.roundToInt() != 0) pose.flipY = !pose.flipY
                }
            }
        }

        // 3. Sắp xếp thứ tự lớp vẽ theo zDepth tăng dần (trùng zDepth giữ nguyên thứ tự gốc)
        val drawOrder = poses.sortedWith(compareBy<PartPose> { it.zDepth }.thenBy { it.index })

        val srcRect = Rect()
        val dstRect = RectF()
        val rootFlipX = if (flipHorizontal) -1f else 1f

        // Hàm đệ quy áp ma trận cha -> con, trả về (accScaleX, accScaleY, accAlpha)
        fun applyChain(partIdx: Int, depth: Int): Triple<Float, Float, Float> {
            if (partIdx !in poses.indices || depth > 64) {
                return Triple(renderScale * rootFlipX, renderScale, 1f)
            }
            val pose = poses[partIdx]
            val hasParent = pose.parentId in poses.indices && pose.parentId != partIdx
            val (pSx, pSy, pAlpha) = if (hasParent) {
                applyChain(pose.parentId, depth + 1)
            } else {
                Triple(renderScale * rootFlipX, renderScale, 1f)
            }

            val parentPivotX = if (hasParent) poses[pose.parentId].pivotX else 0f
            val parentPivotY = if (hasParent) poses[pose.parentId].pivotY else 0f

            val dx = (pose.x - parentPivotX) * pSx
            val dy = (pose.y - parentPivotY) * pSy
            canvas.translate(dx, dy)

            val rotSign = if (pSx * pSy < 0f) -1f else 1f
            if (pose.rotationDeg != 0f) {
                canvas.rotate(pose.rotationDeg * rotSign)
            }

            return Triple(
                pSx * pose.scaleX,
                pSy * pose.scaleY,
                (pAlpha * pose.opacity).coerceIn(0f, 1f)
            )
        }

        // 4. Vẽ từng bộ phận lên Canvas
        val cuts = bundle.imgCut.cuts
        val bmp = bundle.spriteSheet
        for (pose in drawOrder) {
            val cutId = pose.imgcutId
            if (cutId !in cuts.indices) continue
            val cut = cuts[cutId]
            if (cut.w <= 0 || cut.h <= 0) continue

            canvas.save()
            canvas.translate(originX, originY)
            val (accSx, accSy, accAlpha) = applyChain(pose.index, 0)

            val alphaInt = (accAlpha * 255f).roundToInt().coerceIn(0, 255)
            if (alphaInt > 0 && accSx != 0f && accSy != 0f) {
                val drawSx = accSx * if (pose.flipX) -1f else 1f
                val drawSy = accSy * if (pose.flipY) -1f else 1f
                canvas.scale(drawSx, drawSy)
                canvas.translate(-pose.pivotX, -pose.pivotY)

                paint.alpha = alphaInt
                paint.xfermode = if (pose.glow == 1) ADDITIVE_XFERMODE else null

                srcRect.set(cut.x, cut.y, cut.x + cut.w, cut.y + cut.h)
                dstRect.set(0f, 0f, cut.w.toFloat(), cut.h.toFloat())
                canvas.drawBitmap(bmp, srcRect, dstRect, paint)
            }
            canvas.restore()
        }
        paint.xfermode = null
        paint.alpha = 255
    }

    private fun evaluateTrack(track: MaAnimTrack, frame: Float): Float? {
        val kfs = track.keyframes
        if (kfs.isEmpty()) return null

        val first = kfs.first().frame
        if (frame < first) return null
        if (kfs.size == 1) return kfs[0].value.toFloat()

        val last = kfs.last().frame
        val span = last - first

        val localFrame = when {
            span <= 0 -> first.toFloat()
            track.loop == -1 -> first + ((frame - first) % span)
            track.loop > 1 -> {
                val totalSpan = span * track.loop
                if (frame < first + totalSpan) first + ((frame - first) % span) else last.toFloat()
            }
            else -> frame.coerceAtMost(last.toFloat())
        }

        if (localFrame >= last) return kfs.last().value.toFloat()

        var idx = 0
        for (i in 0 until kfs.lastIndex) {
            if (localFrame >= kfs[i].frame && localFrame < kfs[i + 1].frame) {
                idx = i
                break
            }
        }

        val k0 = kfs[idx]
        val k1 = kfs[idx + 1]
        if (track.modId in DISCRETE_MODS || k0.easeMode == 1) {
            return k0.value.toFloat()
        }

        val dt = (k1.frame - k0.frame).toFloat()
        if (dt <= 0f) return k0.value.toFloat()
        val t = ((localFrame - k0.frame) / dt).coerceIn(0f, 1f)

        return when (k0.easeMode) {
            2 -> {
                val p = k0.easePower
                val factor = when {
                    p > 0 -> (1.0 - sqrt(max(0.0, 1.0 - t.toDouble().pow(p.toDouble())))).toFloat()
                    p < 0 -> sqrt(max(0.0, 1.0 - (1.0 - t.toDouble()).pow((-p).toDouble()))).toFloat()
                    else -> t
                }
                k0.value + (k1.value - k0.value) * factor
            }
            3 -> evaluateLagrange(kfs, idx, localFrame)
            else -> k0.value + (k1.value - k0.value) * t
        }
    }

    private fun evaluateLagrange(kfs: List<MaAnimKeyframe>, idx: Int, x: Float): Float {
        var lo = idx
        while (lo > 0 && kfs[lo - 1].easeMode == 3) lo--
        var hi = idx
        while (hi < kfs.lastIndex && kfs[hi].easeMode == 3) hi++

        var sum = 0.0
        for (i in lo..hi) {
            val xi = kfs[i].frame.toDouble()
            var term = kfs[i].value.toDouble()
            for (j in lo..hi) {
                if (i == j) continue
                val xj = kfs[j].frame.toDouble()
                val denom = xi - xj
                if (denom != 0.0) {
                    term *= (x.toDouble() - xj) / denom
                }
            }
            sum += term
        }
        return sum.toFloat()
    }
}

/**
 * Thẻ xem trước Animation 30 FPS (gắn vào màn hình chi tiết Cat / Enemy):
 * Hỗ trợ chuyển Walk / Idle / Attack / Knockback, Play/Pause, tốc độ 0.5x / 1x / 2x và tua từng frame.
 */
@Composable
fun UnitAnimationPreviewCard(
    bundle: UnitAnimBundle,
    modifier: Modifier = Modifier
) {
    val availableTypes = remember(bundle.key) {
        AnimType.entries.filter { it in bundle.animations }
    }
    var selectedType by remember(bundle.key) {
        mutableStateOf(availableTypes.firstOrNull() ?: AnimType.WALK)
    }
    var isPlaying by remember(bundle.key) { mutableStateOf(true) }
    var speed by remember(bundle.key) { mutableFloatStateOf(1f) }
    var flipHorizontal by remember(bundle.key) { mutableStateOf(false) }
    var currentFrame by remember(bundle.key, selectedType) { mutableFloatStateOf(0f) }

    val activeAnim = bundle.animations[selectedType]
    val totalFrames = (activeAnim?.totalFrames ?: 1).coerceAtLeast(1)

    LaunchedEffect(bundle.key, selectedType, isPlaying, speed) {
        if (!isPlaying || activeAnim == null) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val deltaSec = (now - lastNanos) / 1_000_000_000f
                    var next = currentFrame + deltaSec * 30f * speed
                    if (next >= totalFrames) {
                        next %= totalFrames
                    }
                    currentFrame = next
                }
                lastNanos = now
            }
        }
    }

    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Animation Preview (30 FPS)", fontWeight = FontWeight.Bold)
                Text(
                    text = String.format(Locale.US, "Frame %d / %d", currentFrame.toInt(), totalFrames),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Khung Canvas vẽ Unit
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1A1D24))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val groundY = size.height * 0.80f
                    drawLine(
                        color = Color(0x44FFFFFF),
                        start = androidx.compose.ui.geometry.Offset(0f, groundY),
                        end = androidx.compose.ui.geometry.Offset(size.width, groundY),
                        strokeWidth = 2f
                    )
                    val renderScale = (size.height / 240f).coerceIn(0.6f, 2.2f)
                    drawIntoCanvas { composeCanvas ->
                        UnitAnimRenderer.drawUnitFrame(
                            canvas = composeCanvas.nativeCanvas,
                            bundle = bundle,
                            anim = activeAnim,
                            frame = currentFrame,
                            originX = size.width * 0.5f,
                            originY = groundY,
                            renderScale = renderScale,
                            flipHorizontal = flipHorizontal,
                            paint = paint
                        )
                    }
                }
            }

            // Chọn động tác: Walk / Idle / Attack / Knockback
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                availableTypes.forEach { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = {
                            selectedType = type
                            currentFrame = 0f
                        },
                        label = { Text(type.label) }
                    )
                }
            }

            // Thanh tua từng frame
            Slider(
                value = currentFrame.coerceIn(0f, totalFrames.toFloat()),
                onValueChange = {
                    isPlaying = false
                    currentFrame = it
                },
                valueRange = 0f..totalFrames.toFloat()
            )

            // Nút Play/Pause, tốc độ & lật hướng
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = { isPlaying = !isPlaying },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text(if (isPlaying) "Tạm dừng" else "Chạy tiếp")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0.5f to "0.5x", 1f to "1x", 2f to "2x").forEach { (sp, label) ->
                        FilterChip(
                            selected = speed == sp,
                            onClick = { speed = sp },
                            label = { Text(label) }
                        )
                    }
                    OutlinedButton(
                        onClick = { flipHorizontal = !flipHorizontal },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Lật")
                    }
                }
            }
        }
    }
}
