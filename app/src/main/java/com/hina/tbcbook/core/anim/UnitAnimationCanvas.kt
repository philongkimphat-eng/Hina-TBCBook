package com.hina.tbcbook.core.anim

import android.graphics.Bitmap
import android.graphics.Canvas as NativeCanvas
import android.graphics.Matrix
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Lõi tính toán khung xương & vẽ 1 khung hình (30 FPS) theo chuẩn Battle Cats:
 * - Mỗi track tính từ giá trị gốc .mamodel (không cộng/nhân chồng giữa nhiều track cùng modId)
 * - Tách riêng modId = 8 (globalScale) khỏi modId = 9/10 (scaleX/scaleY) và modId = 50/51 (extendX/Y)
 * - Bỏ qua vẽ xương giả (dummy bone có unitId < 0) nhưng vẫn kế thừa transform cho xương con
 * - Kênh opacity (modId = 12) gán trực tiếp theo giá trị keyframe để hiệu ứng ẩn ban đầu vẫn hiện khi đánh
 */
object UnitAnimRenderer {

    private val DISCRETE_MODS = setOf(0, 1, 2, 3, 13, 14)
    private val ADDITIVE_XFERMODE = PorterDuffXfermode(PorterDuff.Mode.ADD)

    private class PartPose(
        val index: Int,
        var parentId: Int,
        var unitId: Int,
        var imgcutId: Int,
        var zDepth: Int,
        var x: Float,
        var y: Float,
        var pivotX: Float,
        var pivotY: Float,
        var scaleX: Float,
        var scaleY: Float,
        var globalScale: Float = 1f,
        var extendX: Float = 1f,
        var extendY: Float = 1f,
        var rotationDeg: Float,
        var opacity: Float,
        var glow: Int,
        var flipX: Boolean = false,
        var flipY: Boolean = false
    ) {
        val effectiveScaleX: Float get() = scaleX * globalScale
        val effectiveScaleY: Float get() = scaleY * globalScale
    }

    private fun buildPoses(bundle: UnitAnimBundle, anim: MaAnim?, frame: Float): Array<PartPose> {
        val model = bundle.model
        val parts = model.parts
        val scaleUnit = model.scaleUnit.toFloat()
        val angleUnit = model.angleUnit.toFloat()
        val opacityUnit = model.opacityUnit.toFloat()

        val poses = Array(parts.size) { i ->
            val p = parts[i]
            PartPose(
                index = i,
                parentId = p.parentId,
                unitId = p.unitId,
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

        if (anim != null) {
            for (track in anim.tracks) {
                val pIdx = track.partId
                if (pIdx !in poses.indices) continue
                val value = evaluateTrack(track, frame) ?: continue
                val base = parts[pIdx]
                val pose = poses[pIdx]
                when (track.modId) {
                    0 -> pose.parentId = value.roundToInt()
                    1 -> pose.unitId = value.roundToInt()
                    2 -> pose.imgcutId = value.roundToInt()
                    3 -> pose.zDepth = value.roundToInt()
                    4 -> pose.x = base.x.toFloat() + value
                    5 -> pose.y = base.y.toFloat() + value
                    6 -> pose.pivotX = base.pivotX.toFloat() + value
                    7 -> pose.pivotY = base.pivotY.toFloat() + value
                    8 -> pose.globalScale = value / scaleUnit
                    9 -> pose.scaleX = (base.scaleX / scaleUnit) * (value / scaleUnit)
                    10 -> pose.scaleY = (base.scaleY / scaleUnit) * (value / scaleUnit)
                    11 -> pose.rotationDeg = (base.rotation + value) * 360f / angleUnit
                    12 -> pose.opacity = (value / opacityUnit).coerceIn(0f, 1f)
                    13 -> pose.flipX = value.roundToInt() != 0
                    14 -> pose.flipY = value.roundToInt() != 0
                    50 -> pose.extendX = value / scaleUnit
                    51 -> pose.extendY = value / scaleUnit
                    52 -> pose.globalScale = value / scaleUnit
                    53 -> pose.opacity = (value / opacityUnit).coerceIn(0f, 1f)
                }
            }
        }
        return poses
    }

    private fun computeTrimmedCutRect(bmp: Bitmap, cut: ImgCutRect): RectF? {
        val sx = cut.x.coerceIn(0, bmp.width)
        val sy = cut.y.coerceIn(0, bmp.height)
        val sw = cut.w.coerceAtMost(bmp.width - sx).coerceAtLeast(0)
        val sh = cut.h.coerceAtMost(bmp.height - sy).coerceAtLeast(0)
        if (sw <= 0 || sh <= 0) return null

        val row = IntArray(sw)
        val stepY = if (sh > 64) 2 else 1
        val stepX = if (sw > 64) 2 else 1

        var minX = Int.MAX_VALUE
        var maxX = -1
        var minY = Int.MAX_VALUE
        var maxY = -1

        var y = 0
        while (y < sh) {
            bmp.getPixels(row, 0, sw, sx, sy + y, sw, 1)
            var x = 0
            while (x < sw) {
                val alpha = (row[x] ushr 24) and 0xFF
                if (alpha >= 24) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
                x += stepX
            }
            y += stepY
        }

        if (maxX < minX || maxY < minY) return null
        val padX = stepX.toFloat()
        val padY = stepY.toFloat()
        return RectF(
            (minX - padX).coerceAtLeast(0f),
            (minY - padY).coerceAtLeast(0f),
            (maxX + padX + 1f).coerceAtMost(cut.w.toFloat()),
            (maxY + padY + 1f).coerceAtMost(cut.h.toFloat())
        )
    }

    fun measureAnimBounds(bundle: UnitAnimBundle, anim: MaAnim?): RectF {
        val cuts = bundle.imgCut.cuts
        val bmp = bundle.spriteSheet
        if (bundle.model.parts.isEmpty() || cuts.isEmpty()) {
            return RectF(-80f, -180f, 80f, 10f)
        }

        val trimmedCache = arrayOfNulls<RectF>(cuts.size)
        val trimmedComputed = BooleanArray(cuts.size)

        fun getTrimmed(cutId: Int): RectF? {
            if (cutId !in cuts.indices) return null
            if (!trimmedComputed[cutId]) {
                trimmedCache[cutId] = computeTrimmedCutRect(bmp, cuts[cutId])
                trimmedComputed[cutId] = true
            }
            return trimmedCache[cutId]
        }

        val total = (anim?.totalFrames ?: 1).coerceAtLeast(1)
        val sampleFrames = if (total > 2) {
            listOf(0f, total * 0.33f, total * 0.66f)
        } else {
            listOf(0f)
        }

        var coreMinX = Float.POSITIVE_INFINITY
        var coreMaxX = Float.NEGATIVE_INFINITY
        var coreMinY = Float.POSITIVE_INFINITY
        var coreMaxY = Float.NEGATIVE_INFINITY

        var allMinX = Float.POSITIVE_INFINITY
        var allMaxX = Float.NEGATIVE_INFINITY
        var allMinY = Float.POSITIVE_INFINITY
        var allMaxY = Float.NEGATIVE_INFINITY

        val matrix = Matrix()
        val pts = FloatArray(8)

        for (frame in sampleFrames) {
            val poses = buildPoses(bundle, anim, frame)

            fun applyMatrixChain(partIdx: Int, depth: Int): Triple<Float, Float, Float> {
                if (partIdx !in poses.indices || depth > 64) {
                    return Triple(1f, 1f, 1f)
                }
                val pose = poses[partIdx]
                val hasParent = pose.parentId in poses.indices && pose.parentId != partIdx
                val (pSx, pSy, pAlpha) = if (hasParent) {
                    applyMatrixChain(pose.parentId, depth + 1)
                } else {
                    Triple(1f, 1f, 1f)
                }

                matrix.preTranslate(pose.x * pSx, pose.y * pSy)
                val rotSign = if (pSx * pSy < 0f) -1f else 1f
                if (pose.rotationDeg != 0f) {
                    matrix.preRotate(pose.rotationDeg * rotSign)
                }

                return Triple(
                    pSx * pose.effectiveScaleX,
                    pSy * pose.effectiveScaleY,
                    (pAlpha * pose.opacity).coerceIn(0f, 1f)
                )
            }

            for (pose in poses) {
                if (pose.unitId < 0) continue
                val trimmed = getTrimmed(pose.imgcutId) ?: continue

                matrix.reset()
                val (accSx, accSy, accAlpha) = applyMatrixChain(pose.index, 0)
                if (accAlpha <= 0.05f || accSx == 0f || accSy == 0f) continue

                val drawSx = accSx * pose.extendX * if (pose.flipX) -1f else 1f
                val drawSy = accSy * pose.extendY * if (pose.flipY) -1f else 1f
                if (drawSx == 0f || drawSy == 0f) continue

                matrix.preScale(drawSx, drawSy)
                matrix.preTranslate(-pose.pivotX, -pose.pivotY)

                pts[0] = trimmed.left;  pts[1] = trimmed.top
                pts[2] = trimmed.right; pts[3] = trimmed.top
                pts[4] = trimmed.left;  pts[5] = trimmed.bottom
                pts[6] = trimmed.right; pts[7] = trimmed.bottom
                matrix.mapPoints(pts)

                val isCoreBody = pose.glow != 1 && accAlpha >= 0.25f

                for (k in 0 until 4) {
                    val px = pts[k * 2]
                    val py = pts[k * 2 + 1]
                    if (px < allMinX) allMinX = px
                    if (px > allMaxX) allMaxX = px
                    if (py < allMinY) allMinY = py
                    if (py > allMaxY) allMaxY = py

                    if (isCoreBody) {
                        if (px < coreMinX) coreMinX = px
                        if (px > coreMaxX) coreMaxX = px
                        if (py < coreMinY) coreMinY = py
                        if (py > coreMaxY) coreMaxY = py
                    }
                }
            }
        }

        if (coreMinX.isFinite() && coreMaxX.isFinite() && coreMinY.isFinite() && coreMaxY.isFinite()) {
            return RectF(coreMinX, coreMinY, coreMaxX, coreMaxY)
        }
        if (allMinX.isFinite() && allMaxX.isFinite() && allMinY.isFinite() && allMaxY.isFinite()) {
            return RectF(allMinX, allMinY, allMaxX, allMaxY)
        }
        return RectF(-80f, -180f, 80f, 10f)
    }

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
        if (bundle.model.parts.isEmpty()) return

        val poses = buildPoses(bundle, anim, frame)
        val drawOrder = poses.sortedWith(compareBy<PartPose> { it.zDepth }.thenBy { it.index })

        val srcRect = Rect()
        val dstRect = RectF()
        val rootFlipX = if (flipHorizontal) -1f else 1f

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

            canvas.translate(pose.x * pSx, pose.y * pSy)

            val rotSign = if (pSx * pSy < 0f) -1f else 1f
            if (pose.rotationDeg != 0f) {
                canvas.rotate(pose.rotationDeg * rotSign)
            }

            return Triple(
                pSx * pose.effectiveScaleX,
                pSy * pose.effectiveScaleY,
                (pAlpha * pose.opacity).coerceIn(0f, 1f)
            )
        }

        val cuts = bundle.imgCut.cuts
        val bmp = bundle.spriteSheet
        for (pose in drawOrder) {
            if (pose.unitId < 0) continue
            val cutId = pose.imgcutId
            if (cutId !in cuts.indices) continue
            val cut = cuts[cutId]
            if (cut.w <= 0 || cut.h <= 0) continue

            canvas.save()
            canvas.translate(originX, originY)
            val (accSx, accSy, accAlpha) = applyChain(pose.index, 0)

            val alphaInt = (accAlpha * 255f).roundToInt().coerceIn(0, 255)
            val drawSx = accSx * pose.extendX * if (pose.flipX) -1f else 1f
            val drawSy = accSy * pose.extendY * if (pose.flipY) -1f else 1f

            if (alphaInt > 0 && drawSx != 0f && drawSy != 0f) {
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
            4 -> {
                val p = k0.easePower
                val factor = when {
                    p > 0 -> (1.0 - cos(PI * t.toDouble() * 0.5)).toFloat()
                    p < 0 -> sin(PI * t.toDouble() * 0.5).toFloat()
                    else -> ((1.0 - cos(PI * t.toDouble())) * 0.5).toFloat()
                }
                k0.value + (k1.value - k0.value) * factor
            }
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
    val bounds = remember(bundle.key, selectedType) {
        UnitAnimRenderer.measureAnimBounds(bundle, activeAnim)
    }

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

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1A1D24))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val groundY = size.height * 0.87f
                    drawLine(
                        color = Color(0x44FFFFFF),
                        start = Offset(0f, groundY),
                        end = Offset(size.width, groundY),
                        strokeWidth = 2f
                    )
                    val bw = bounds.width().coerceAtLeast(32f)
                    val bh = bounds.height().coerceAtLeast(32f)
                    val renderScale = min((size.width * 0.86f) / bw, (size.height * 0.82f) / bh)
                        .coerceIn(0.20f * density, 1.45f * density)
                    val cx = if (flipHorizontal) {
                        size.width * 0.5f + bounds.centerX() * renderScale
                    } else {
                        size.width * 0.5f - bounds.centerX() * renderScale
                    }
                    val originY = groundY - bounds.bottom * renderScale

                    drawIntoCanvas { composeCanvas ->
                        UnitAnimRenderer.drawUnitFrame(
                            canvas = composeCanvas.nativeCanvas,
                            bundle = bundle,
                            anim = activeAnim,
                            frame = currentFrame,
                            originX = cx,
                            originY = originY,
                            renderScale = renderScale,
                            flipHorizontal = flipHorizontal,
                            paint = paint
                        )
                    }
                }
            }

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

            Slider(
                value = currentFrame.coerceIn(0f, totalFrames.toFloat()),
                onValueChange = {
                    isPlaying = false
                    currentFrame = it
                },
                valueRange = 0f..totalFrames.toFloat()
            )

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
