package com.hina.tbcbook.ui.story

import android.content.Context
import android.graphics.BitmapFactory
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ============================================================================
// 1. DỮ LIỆU IMGCUT / MAMODEL / MAANIM CỦA CUỐN SÁCH SKILL (reward000)
// ============================================================================

data class SkillCutRect(
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int
)

data class SkillModelPart(
    val parent: Int,
    val unitId: Int,
    val spriteId: Int,
    val zOrder: Int,
    val posX: Float,
    val posY: Float,
    val pivotX: Float,
    val pivotY: Float,
    val scaleX: Float,
    val scaleY: Float,
    val angle: Float,
    val alpha: Float,
    val glow: Int
)

data class SkillAnimKeyframe(
    val frame: Int,
    val value: Int,
    val easeMode: Int,
    val easeParam: Int
)

data class SkillAnimTrack(
    val partIndex: Int,
    val modType: Int,
    val loopCount: Int,
    val keyframes: List<SkillAnimKeyframe>
)

data class SkillBookAssetBundle(
    val spriteSheet: ImageBitmap?,
    val cuts: List<SkillCutRect>,
    val parts: List<SkillModelPart>,
    val scaleUnit: Float,
    val angleUnit: Float,
    val alphaUnit: Float,
    val tracks: List<SkillAnimTrack>,
    val totalFrames: Int
)

object SkillBookAssetLoader {

    private const val DEFAULT_IMGCUT = """
0
reward000.png
17
124,238,1,1,dm
1,1,154,106
454,2,34,38
415,149,30,102
37,217,22,32
62,218,18,17
313,149,100,28
2,218,32,32
62,238,30,8
157,1,146,145
305,1,146,146
1,109,154,106
447,149,30,102
313,179,100,28
157,148,154,106
479,149,30,102
313,209,100,28
"""

    private const val DEFAULT_MAMODEL = """
3
17
-1,-1,0,0,0,0,0,0,1000,1000,0,1000,0,dm
0,0,1,20,487,298,76,50,1000,1000,0,1000,0,
1,0,3,3,-69,27,26,7,1000,1000,-750,1000,0,
2,0,6,6,-23,92,1,24,1000,1000,300,1000,0,
2,0,4,5,-6,19,11,5,1000,1000,1000,1000,0,
1,0,8,2,70,-5,4,4,1000,1000,1164,1000,0,
1,0,5,1,6,17,10,9,10000,10000,0,1000,1,
0,0,2,21,498,320,53,64,2000,2000,0,1000,1,
0,0,2,21,487,283,-11,84,2000,2000,1200,1000,1,
0,0,9,0,487,303,74,75,1800,1800,0,400,1,
0,0,9,0,487,303,74,75,1600,1600,900,300,1,
0,0,0,0,487,303,0,0,1000,1000,0,1000,0,
11,0,7,20,-70,37,16,16,800,800,0,400,1,
11,0,7,20,-18,-54,16,16,900,900,0,500,1,
11,0,7,20,72,18,16,16,1000,1000,0,500,1,
0,0,10,0,487,303,74,75,1800,1800,0,400,1,
0,0,10,0,487,303,74,75,1600,1600,900,300,1,
1000,3600,1000
0
"""

    private const val DEFAULT_MAANIM = """
1
33
1,5,-1,0,0,dm
5
0,0,0,0
20,-10,2,1
40,0,2,-1
60,10,2,1
80,0,0,0
1,11,-1,0,0,dm
3
0,0,0,0
100,-100,0,0
200,0,0,0
2,11,-1,0,0,
3
0,0,0,0
50,50,0,0
100,0,0,0
3,11,-1,0,0,dm
3
0,0,0,0
50,-50,0,0
100,0,0,0
6,8,-1,0,0,
3
0,500,0,0
75,1500,0,0
76,1000,0,0
6,12,-1,0,0,
3
0,1000,0,0
75,0,0,0
76,1000,0,0
7,8,-1,0,0,
3
0,500,0,0
50,1100,0,0
51,1000,0,0
7,11,-1,0,0,dm
4
0,0,0,0
50,0,0,0
51,800,1,0
102,0,0,0
7,12,-1,0,0,
4
0,0,0,0
10,1000,0,0
50,0,0,0
51,1000,0,0
8,2,1,0,0,dm
2
0,0,1,0
25,2,1,0
8,8,-1,0,0,
3
-25,500,0,0
25,1100,0,0
26,1000,0,0
8,11,-1,0,0,
4
-25,0,0,0
25,0,0,0
26,800,1,0
77,0,0,0
8,12,-1,0,0,
4
-25,0,0,0
-15,1000,0,0
25,0,0,0
26,1000,0,0
9,8,-1,0,0,dm
3
0,600,0,0
20,900,0,0
40,600,0,0
9,11,-1,0,0,dm
2
0,0,0,0
600,5400,0,0
10,8,-1,0,0,
3
0,1300,0,0
20,1600,0,0
40,1300,0,0
10,11,-1,0,0,
2
0,0,0,0
600,3600,0,0
12,4,-1,0,0,dm
4
0,0,0,0
5,0,0,0
20,-10,0,0
55,-10,0,0
12,5,-1,0,0,dm
4
0,0,0,0
5,0,0,0
20,10,0,0
55,10,0,0
12,8,-1,0,0,dm
4
0,0,0,0
5,1200,0,0
20,1000,0,0
55,1000,0,0
12,12,-1,0,0,dm
4
0,0,0,0
5,1000,0,0
20,0,0,0
55,0,0,0
13,4,-1,0,0,
5
0,0,0,0
12,0,0,0
17,0,0,0
32,-10,0,0
50,-10,0,0
13,5,-1,0,0,
5
0,0,0,0
12,0,0,0
17,0,0,0
32,-10,0,0
50,-10,0,0
13,8,-1,0,0,
5
0,0,0,0
12,0,0,0
17,1200,0,0
32,1000,0,0
50,1000,0,0
13,12,-1,0,0,
5
0,0,0,0
12,0,0,0
17,1000,0,0
32,0,0,0
50,0,0,0
14,4,-1,0,0,
5
0,0,0,0
5,0,0,0
10,0,0,0
25,10,0,0
70,10,0,0
14,5,-1,0,0,
5
0,0,0,0
5,0,0,0
10,0,0,0
25,10,0,0
70,10,0,0
14,8,-1,0,0,
5
0,0,0,0
5,0,0,0
10,1200,0,0
25,1000,0,0
70,1000,0,0
14,12,-1,0,0,
5
0,0,0,0
5,0,0,0
10,1000,0,0
25,0,0,0
70,0,0,0
15,8,-1,0,0,
3
0,1100,0,0
20,900,0,0
40,1100,0,0
15,11,-1,0,0,
2
0,0,0,0
600,3600,0,0
16,8,-1,0,0,
3
0,1100,0,0
20,850,0,0
40,1100,0,0
16,11,-1,0,0,
2
0,0,0,0
600,3600,0,0
"""

    fun load(context: Context): SkillBookAssetBundle {
        val spriteCandidates = listOf(
            "battle/skill/reward000.png",
            "skill/reward000.png",
            "icons/reward000.png",
            "anim/reward000.png",
            "reward000.png"
        )
        var bitmap: ImageBitmap? = null
        for (path in spriteCandidates) {
            val bmp = runCatching {
                context.assets.open(path).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bmp != null) {
                bitmap = bmp.asImageBitmap()
                break
            }
        }

        val imgcutText = readAssetTextOrNull(
            context,
            listOf("battle/skill/reward000.imgcut", "skill/reward000.imgcut", "anim/reward000.imgcut", "reward000.imgcut")
        ) ?: DEFAULT_IMGCUT

        val mamodelText = readAssetTextOrNull(
            context,
            listOf("battle/skill/reward000.mamodel", "skill/reward000.mamodel", "anim/reward000.mamodel", "reward000.mamodel")
        ) ?: DEFAULT_MAMODEL

        val maanimText = readAssetTextOrNull(
            context,
            listOf(
                "battle/skill/reward000_00.maanim",
                "battle/skill/reward000.maanim",
                "skill/reward000_00.maanim",
                "skill/reward000.maanim",
                "anim/reward000_00.maanim",
                "reward000_00.maanim"
            )
        ) ?: DEFAULT_MAANIM

        val cuts = parseImgcut(imgcutText)
        val (parts, scaleUnit, angleUnit, alphaUnit) = parseMamodel(mamodelText)
        val tracks = parseMaanim(maanimText)
        val maxFrame = tracks.flatMap { it.keyframes }.maxOfOrNull { it.frame }?.coerceAtLeast(80) ?: 80

        return SkillBookAssetBundle(
            spriteSheet = bitmap,
            cuts = cuts,
            parts = parts,
            scaleUnit = scaleUnit,
            angleUnit = angleUnit,
            alphaUnit = alphaUnit,
            tracks = tracks,
            totalFrames = maxFrame
        )
    }

    private fun readAssetTextOrNull(context: Context, paths: List<String>): String? {
        for (p in paths) {
            val txt = runCatching {
                context.assets.open(p).bufferedReader().use { it.readText() }
            }.getOrNull()
            if (!txt.isNullOrBlank()) return txt
        }
        return null
    }

    private fun parseImgcut(raw: String): List<SkillCutRect> {
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.size < 4) return emptyList()
        val count = lines[2].substringBefore(',').trim().toIntOrNull() ?: 0
        val out = ArrayList<SkillCutRect>(count)
        for (i in 0 until count) {
            val line = lines.getOrNull(3 + i) ?: break
            val cols = line.split(',')
            if (cols.size >= 4) {
                out.add(
                    SkillCutRect(
                        x = cols[0].trim().toIntOrNull() ?: 0,
                        y = cols[1].trim().toIntOrNull() ?: 0,
                        w = cols[2].trim().toIntOrNull() ?: 1,
                        h = cols[3].trim().toIntOrNull() ?: 1
                    )
                )
            }
        }
        return out
    }

    private data class ParsedModel(
        val parts: List<SkillModelPart>,
        val scaleUnit: Float,
        val angleUnit: Float,
        val alphaUnit: Float
    )

    private fun parseMamodel(raw: String): ParsedModel {
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.size < 3) return ParsedModel(emptyList(), 1000f, 3600f, 1000f)
        val count = lines[1].substringBefore(',').trim().toIntOrNull() ?: 0
        val parts = ArrayList<SkillModelPart>(count)
        for (i in 0 until count) {
            val line = lines.getOrNull(2 + i) ?: break
            val c = line.split(',')
            if (c.size >= 13) {
                parts.add(
                    SkillModelPart(
                        parent = c[0].trim().toIntOrNull() ?: -1,
                        unitId = c[1].trim().toIntOrNull() ?: 0,
                        spriteId = c[2].trim().toIntOrNull() ?: 0,
                        zOrder = c[3].trim().toIntOrNull() ?: 0,
                        posX = c[4].trim().toFloatOrNull() ?: 0f,
                        posY = c[5].trim().toFloatOrNull() ?: 0f,
                        pivotX = c[6].trim().toFloatOrNull() ?: 0f,
                        pivotY = c[7].trim().toFloatOrNull() ?: 0f,
                        scaleX = c[8].trim().toFloatOrNull() ?: 1000f,
                        scaleY = c[9].trim().toFloatOrNull() ?: 1000f,
                        angle = c[10].trim().toFloatOrNull() ?: 0f,
                        alpha = c[11].trim().toFloatOrNull() ?: 1000f,
                        glow = c[12].trim().toIntOrNull() ?: 0
                    )
                )
            }
        }
        val unitLine = lines.getOrNull(2 + count)?.split(',')
        val scaleU = unitLine?.getOrNull(0)?.trim()?.toFloatOrNull()?.takeIf { it > 0f } ?: 1000f
        val angleU = unitLine?.getOrNull(1)?.trim()?.toFloatOrNull()?.takeIf { it > 0f } ?: 3600f
        val alphaU = unitLine?.getOrNull(2)?.trim()?.toFloatOrNull()?.takeIf { it > 0f } ?: 1000f
        return ParsedModel(parts, scaleU, angleU, alphaU)
    }

    private fun parseMaanim(raw: String): List<SkillAnimTrack> {
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.size < 3) return emptyList()
        val trackCount = lines[1].substringBefore(',').trim().toIntOrNull() ?: 0
        val tracks = ArrayList<SkillAnimTrack>(trackCount)
        var cursor = 2
        for (t in 0 until trackCount) {
            if (cursor + 1 >= lines.size) break
            val header = lines[cursor].split(',')
            val keyCount = lines[cursor + 1].substringBefore(',').trim().toIntOrNull() ?: 0
            cursor += 2
            val keys = ArrayList<SkillAnimKeyframe>(keyCount)
            for (k in 0 until keyCount) {
                val kl = lines.getOrNull(cursor + k)?.split(',') ?: break
                if (kl.size >= 4) {
                    keys.add(
                        SkillAnimKeyframe(
                            frame = kl[0].trim().toIntOrNull() ?: 0,
                            value = kl[1].trim().toIntOrNull() ?: 0,
                            easeMode = kl[2].trim().toIntOrNull() ?: 0,
                            easeParam = kl[3].trim().toIntOrNull() ?: 0
                        )
                    )
                }
            }
            cursor += keyCount
            if (header.size >= 3 && keys.isNotEmpty()) {
                tracks.add(
                    SkillAnimTrack(
                        partIndex = header[0].trim().toIntOrNull() ?: 0,
                        modType = header[1].trim().toIntOrNull() ?: 0,
                        loopCount = header[2].trim().toIntOrNull() ?: -1,
                        keyframes = keys
                    )
                )
            }
        }
        return tracks
    }
}

private fun evaluateTrackValue(track: SkillAnimTrack, globalFrame: Float): Float {
    val keys = track.keyframes
    if (keys.isEmpty()) return 0f
    if (keys.size == 1) return keys[0].value.toFloat()

    val startF = keys.first().frame.toFloat()
    val endF = keys.last().frame.toFloat()
    val span = (endF - startF).coerceAtLeast(1f)
    val localF = startF + ((globalFrame % span) + span) % span

    if (localF <= startF) return keys.first().value.toFloat()
    if (localF >= endF) return keys.last().value.toFloat()

    for (i in 0 until keys.size - 1) {
        val k0 = keys[i]
        val k1 = keys[i + 1]
        if (localF >= k0.frame && localF <= k1.frame) {
            val segSpan = (k1.frame - k0.frame).coerceAtLeast(1).toFloat()
            val rawT = ((localF - k0.frame) / segSpan).coerceIn(0f, 1f)
            val easedT = when (k0.easeMode) {
                1 -> 0f // Step hold
                2 -> {
                    if (k0.easeParam >= 0) 1f - (1f - rawT) * (1f - rawT)
                    else rawT * rawT
                }
                else -> rawT
            }
            return k0.value + (k1.value - k0.value) * easedT
        }
    }
    return keys.last().value.toFloat()
}

// ============================================================================
// 2. NÚT SKILL HÌNH CUỐN SÁCH TRẦN TRỤI (KHÔNG VIỀN, KHÔNG KHUNG) + COOLDOWN 166s
// ============================================================================

@Composable
fun NakedSkillBookSlot(
    bundle: SkillBookAssetBundle?,
    cooldownRemainingSec: Float,
    isSkillBuffActive: Boolean,
    onOpenSkillOverlay: () -> Unit,
    onLockedTap: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val isCoolingDown = cooldownRemainingSec > 0f
    val chargeProgress = if (isCoolingDown) {
        (1f - (cooldownRemainingSec / SKILL_COOLDOWN_DURATION_SEC)).coerceIn(0f, 1f)
    } else {
        1f
    }

    val infiniteTransition = rememberInfiniteTransition(label = "skillBookAnim")
    val animFrame by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 600f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 20000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "skillBookFrame"
    )

    val tapBounce = remember { Animatable(1f) }
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !isCoolingDown) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessHigh),
        label = "skillBookPress"
    )

    val dimFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix().apply {
                setToScale(0.32f, 0.32f, 0.32f, 1f)
            }
        )
    }

    Box(
        modifier = Modifier
            .size(width = 64.dp, height = 52.dp)
            .graphicsLayer {
                val s = pressScale * tapBounce.value
                scaleX = s
                scaleY = s
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    if (!isCoolingDown) {
                        scope.launch {
                            tapBounce.stop()
                            tapBounce.snapTo(0.84f)
                            tapBounce.animateTo(
                                1f,
                                spring(dampingRatio = 0.46f, stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                        onOpenSkillOverlay()
                    } else {
                        onLockedTap()
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        // Vẽ cuốn sách trần trụi từ reward000.png + mamodel + maanim (không khung, không viền)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (isCoolingDown) 6.dp else 0.dp)
        ) {
            drawSkillBookSprite(
                bundle = bundle,
                frame = animFrame,
                dimmed = isCoolingDown,
                dimColorFilter = dimFilter,
                activeGlow = isSkillBuffActive
            )
        }

        // Khi đã dùng: icon bị đen đi và thanh cooldown chạy dần dần suốt 166s
        if (isCoolingDown) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 1.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xDD080A10))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(chargeProgress)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFFFF9100), Color(0xFFFFEA00))
                            )
                        )
                )
            }
        }
    }
}

private fun DrawScope.drawSkillBookSprite(
    bundle: SkillBookAssetBundle?,
    frame: Float,
    dimmed: Boolean,
    dimColorFilter: ColorFilter,
    activeGlow: Boolean
) {
    val sheet = bundle?.spriteSheet
    if (sheet == null || bundle.parts.isEmpty() || bundle.cuts.isEmpty()) {
        // Fallback tối giản khi chưa chép reward000.png vào assets
        val alpha = if (dimmed) 0.36f else 1f
        drawRect(
            color = Color(0xFF8D3B18).copy(alpha = alpha),
            topLeft = Offset(size.width * 0.18f, size.height * 0.16f),
            size = Size(size.width * 0.64f, size.height * 0.68f)
        )
        drawRect(
            color = Color(0xFFFFD54F).copy(alpha = alpha),
            topLeft = Offset(size.width * 0.24f, size.height * 0.24f),
            size = Size(size.width * 0.52f, size.height * 0.52f)
        )
        return
    }

    val n = bundle.parts.size
    val spriteIds = IntArray(n) { bundle.parts[it].spriteId }
    val posX = FloatArray(n) { bundle.parts[it].posX }
    val posY = FloatArray(n) { bundle.parts[it].posY }
    val scaleX = FloatArray(n) { bundle.parts[it].scaleX / bundle.scaleUnit }
    val scaleY = FloatArray(n) { bundle.parts[it].scaleY / bundle.scaleUnit }
    val angleDeg = FloatArray(n) { (bundle.parts[it].angle / bundle.angleUnit) * 360f }
    val alphaArr = FloatArray(n) { (bundle.parts[it].alpha / bundle.alphaUnit).coerceIn(0f, 1f) }

    for (track in bundle.tracks) {
        val idx = track.partIndex
        if (idx !in 0 until n) continue
        val v = evaluateTrackValue(track, frame)
        when (track.modType) {
            2 -> spriteIds[idx] = v.toInt()
            4 -> posX[idx] = bundle.parts[idx].posX + v
            5 -> posY[idx] = bundle.parts[idx].posY + v
            8 -> {
                val mult = v / bundle.scaleUnit
                scaleX[idx] = (bundle.parts[idx].scaleX / bundle.scaleUnit) * mult
                scaleY[idx] = (bundle.parts[idx].scaleY / bundle.scaleUnit) * mult
            }
            9 -> scaleX[idx] = (bundle.parts[idx].scaleX / bundle.scaleUnit) * (v / bundle.scaleUnit)
            10 -> scaleY[idx] = (bundle.parts[idx].scaleY / bundle.scaleUnit) * (v / bundle.scaleUnit)
            11 -> angleDeg[idx] = ((bundle.parts[idx].angle + v) / bundle.angleUnit) * 360f
            12 -> alphaArr[idx] = ((bundle.parts[idx].alpha / bundle.alphaUnit) * (v / bundle.alphaUnit)).coerceIn(0f, 1f)
        }
    }

    // Tâm cuốn sách trong mamodel nằm quanh (487, 298) với kích thước gốc ~154x106
    val rootAnchorX = 487f
    val rootAnchorY = 298f
    val fitScale = minOf(size.width / 168f, size.height / 132f)

    data class ComputedTransform(
        val worldX: Float,
        val worldY: Float,
        val worldAngle: Float,
        val worldScaleX: Float,
        val worldScaleY: Float,
        val worldAlpha: Float
    )

    val cache = arrayOfNulls<ComputedTransform>(n)

    fun resolveNode(idx: Int, depth: Int = 0): ComputedTransform {
        cache[idx]?.let { return it }
        val p = bundle.parts[idx]
        if (p.parent < 0 || p.parent >= n || depth > 12) {
            val res = ComputedTransform(
                worldX = 0f,
                worldY = 0f,
                worldAngle = angleDeg[idx],
                worldScaleX = scaleX[idx],
                worldScaleY = scaleY[idx],
                worldAlpha = alphaArr[idx]
            )
            cache[idx] = res
            return res
        }
        val parentT = resolveNode(p.parent, depth + 1)
        val localX = if (p.parent == 0) posX[idx] - rootAnchorX else posX[idx]
        val localY = if (p.parent == 0) posY[idx] - rootAnchorY else posY[idx]
        val rad = Math.toRadians(parentT.worldAngle.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val sx = localX * parentT.worldScaleX
        val sy = localY * parentT.worldScaleY
        val wx = parentT.worldX + (sx * cosA - sy * sinA)
        val wy = parentT.worldY + (sx * sinA + sy * cosA)
        val res = ComputedTransform(
            worldX = wx,
            worldY = wy,
            worldAngle = parentT.worldAngle + angleDeg[idx],
            worldScaleX = parentT.worldScaleX * scaleX[idx],
            worldScaleY = parentT.worldScaleY * scaleY[idx],
            worldAlpha = (parentT.worldAlpha * alphaArr[idx]).coerceIn(0f, 1f)
        )
        cache[idx] = res
        return res
    }

    val sortedIndices = (1 until n).sortedBy { bundle.parts[it].zOrder }
    val centerX = size.width * 0.5f
    val centerY = size.height * 0.52f

    for (idx in sortedIndices) {
        val part = bundle.parts[idx]
        val cutIdx = spriteIds[idx]
        if (cutIdx !in bundle.cuts.indices) continue
        val cut = bundle.cuts[cutIdx]
        if (cut.w <= 2 || cut.h <= 2) continue

        // Bỏ qua các hào quang quá to vượt khung icon nhỏ trừ khi đang kích hoạt buff
        if (part.glow == 1 && (cut.w > 110 && !activeGlow)) continue

        val tr = resolveNode(idx)
        val finalAlpha = (tr.worldAlpha * (if (dimmed) 0.52f else 1f)).coerceIn(0f, 1f)
        if (finalAlpha <= 0.02f) continue

        val screenX = centerX + tr.worldX * fitScale
        val screenY = centerY + tr.worldY * fitScale
        val drawW = (cut.w * tr.worldScaleX * fitScale).coerceAtLeast(1f)
        val drawH = (cut.h * tr.worldScaleY * fitScale).coerceAtLeast(1f)
        val pivX = part.pivotX * tr.worldScaleX * fitScale
        val pivY = part.pivotY * tr.worldScaleY * fitScale

        withTransform({
            translate(left = screenX, top = screenY)
            rotate(degrees = tr.worldAngle, pivot = Offset.Zero)
        }) {
            drawImage(
                image = sheet,
                srcOffset = IntOffset(cut.x, cut.y),
                srcSize = IntSize(cut.w, cut.h),
                dstOffset = IntOffset((-pivX).toInt(), (-pivY).toInt()),
                dstSize = IntSize(drawW.toInt().coerceAtLeast(1), drawH.toInt().coerceAtLeast(1)),
                alpha = finalAlpha,
                colorFilter = if (dimmed) dimColorFilter else null,
                blendMode = if (part.glow == 1 && !dimmed) BlendMode.Plus else BlendMode.SrcOver
            )
        }
    }
}

// ============================================================================
// 3. MÀN HÌNH ĐIỀU CHỈNH SKILL (2 THANH KÉO TRẦN TRỤI ĐỐI NGHỊCH, 10s, LÀM CHẬM 0.5x)
// ============================================================================

@Composable
fun SkillAdjustmentOverlay(
    remainingWindowSec: Float,
    draftBalance: Float,
    onBalanceChange: (Float) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val enterProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
        )
    }

    val dmgPercent = StorySkillRuntimeState.computeDamagePercent(draftBalance)
    val hpPercentDisplay = StorySkillRuntimeState.computeHpPercentDisplay(draftBalance)

    // Thanh trên = Damage (0f = -60%, 0.5f = 0%, 1.0f = +130%)
    val topSliderNormalized = ((draftBalance + 1f) * 0.5f).coerceIn(0f, 1f)
    // Thanh dưới = HP đối nghịch (1.0f = 200% HP, 0.5f = 100%, 0.0f = -50% Cur HP)
    val bottomSliderNormalized = (1f - topSliderNormalized).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.64f * enterProgress.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCancel
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.74f)
                .graphicsLayer {
                    alpha = enterProgress.value
                    scaleX = 0.90f + 0.10f * enterProgress.value
                    scaleY = 0.90f + 0.10f * enterProgress.value
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {} // Chặn click xuyên xuống nền
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Đếm ngược thời gian tồn tại 10 giây của bảng điều chỉnh
            TbcOutlinedText(
                text = String.format(Locale.US, "ĐIỀU CHỈNH CHỈ SỐ  •  %.1fs", remainingWindowSec.coerceAtLeast(0f)),
                fontSize = 14.sp,
                fillColor = if (remainingWindowSec <= 3f) Color(0xFFFF5252) else Color(0xFFFFEA00),
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.6.dp
            )

            // THANH KÉO TRÊN: DAMAGE (trần trụi, không khung viền)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TbcOutlinedText(
                        text = "DAMAGE",
                        fontSize = 15.sp,
                        fillColor = Color(0xFFFF7043),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.6.dp
                    )
                    val dmgLabel = when {
                        dmgPercent > 0 -> "+$dmgPercent% DMG (Máu trừ dần xuống ${100 + hpPercentDisplay}% hiện tại)"
                        dmgPercent < 0 -> "$dmgPercent% DMG"
                        else -> "0% (Mặc định)"
                    }
                    TbcOutlinedText(
                        text = dmgLabel,
                        fontSize = 13.sp,
                        fillColor = if (dmgPercent > 0) Color(0xFFFFD54F) else if (dmgPercent < 0) Color(0xFFFF6E6E) else Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.4.dp
                    )
                }

                NakedOpposingSlider(
                    normalizedValue = topSliderNormalized,
                    activeTrackBrush = Brush.horizontalGradient(
                        listOf(Color(0xFF546E7A), Color(0xFFFF7043), Color(0xFFFF1744))
                    ),
                    thumbColor = Color(0xFFFF5252),
                    onNormalizedChange = { newTop ->
                        val nextBalance = (newTop * 2f - 1f).coerceIn(-1f, 1f)
                        onBalanceChange(if (kotlin.math.abs(nextBalance) < 0.04f) 0f else nextBalance)
                    }
                )
            }

            // THANH KÉO DƯỚI: HP (đối nghịch trực tiếp với Damage, trần trụi không khung)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TbcOutlinedText(
                        text = "HP",
                        fontSize = 15.sp,
                        fillColor = Color(0xFF40C4FF),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.6.dp
                    )
                    val hpLabel = when {
                        hpPercentDisplay > 100 -> "$hpPercentDisplay% HP (Giảm thẳng ${-dmgPercent}% DMG)"
                        hpPercentDisplay < 0 -> "Trừ dần ${-hpPercentDisplay}% HP hiện tại"
                        else -> "100% (Mặc định)"
                    }
                    TbcOutlinedText(
                        text = hpLabel,
                        fontSize = 13.sp,
                        fillColor = if (hpPercentDisplay > 100) Color(0xFF69F0AE) else if (hpPercentDisplay < 0) Color(0xFFFF6E6E) else Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.4.dp
                    )
                }

                NakedOpposingSlider(
                    normalizedValue = bottomSliderNormalized,
                    activeTrackBrush = Brush.horizontalGradient(
                        listOf(Color(0xFF455A64), Color(0xFF00E5FF), Color(0xFF00E676))
                    ),
                    thumbColor = Color(0xFF40C4FF),
                    onNormalizedChange = { newBottom ->
                        val newTop = (1f - newBottom).coerceIn(0f, 1f)
                        val nextBalance = (newTop * 2f - 1f).coerceIn(-1f, 1f)
                        onBalanceChange(if (kotlin.math.abs(nextBalance) < 0.04f) 0f else nextBalance)
                    }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Nút Xác nhận áp thẳng vào trận đấu (tồn tại 30s, cooldown 166s)
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onCancel
                        )
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    TbcOutlinedText(
                        text = "HỦY",
                        fontSize = 14.sp,
                        fillColor = Color(0xFFB0BEC5),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.5.dp
                    )
                }

                Box(
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onConfirm
                        )
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                ) {
                    TbcOutlinedText(
                        text = "XÁC NHẬN",
                        fontSize = 17.sp,
                        fillColor = Color(0xFFFFEA00),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 3.0.dp
                    )
                }
            }
        }
    }
}

/**
 * Thanh kéo trần trụi (không khung hộp, chỉ có rãnh trượt thanh mảnh & điểm kéo phát sáng mượt mà).
 */
@Composable
private fun NakedOpposingSlider(
    normalizedValue: Float,
    activeTrackBrush: Brush,
    thumbColor: Color,
    onNormalizedChange: (Float) -> Unit
) {
    val animatedVal by animateFloatAsState(
        targetValue = normalizedValue.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessHigh),
        label = "nakedSliderValue"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val ratio = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    onNormalizedChange(ratio)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val ratio = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    onNormalizedChange(ratio)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val trackH = 6.dp.toPx()
            val cy = size.height * 0.5f
            val thumbX = size.width * animatedVal

            // Rãnh nền mờ
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(0f, cy - trackH * 0.5f),
                size = Size(size.width, trackH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH * 0.5f)
            )

            // Phần rãnh đã kéo
            if (thumbX > 1f) {
                drawRoundRect(
                    brush = activeTrackBrush,
                    topLeft = Offset(0f, cy - trackH * 0.5f),
                    size = Size(thumbX, trackH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH * 0.5f)
                )
            }

            // Vạch mốc trung tâm (0%)
            drawCircle(
                color = Color.White.copy(alpha = 0.75f),
                radius = 2.5.dp.toPx(),
                center = Offset(size.width * 0.5f, cy)
            )

            // Nút kéo tròn phát sáng nhẹ (không viền dày)
            drawCircle(
                color = thumbColor.copy(alpha = 0.35f),
                radius = 13.dp.toPx(),
                center = Offset(thumbX, cy)
            )
            drawCircle(
                color = Color.White,
                radius = 8.dp.toPx(),
                center = Offset(thumbX, cy)
            )
            drawCircle(
                color = thumbColor,
                radius = 4.5.dp.toPx(),
                center = Offset(thumbX, cy)
            )
        }
    }
}

// ============================================================================
// 4. HIỆU ỨNG 3 MŨI TÊN SIÊU NHỎ NHÁY TRẮNG - XANH LUÂN PHIÊN TRÊN BAHAMUT (30s)
// ============================================================================

fun DrawScope.drawBahamutSkillEffectArrows(
    centerX: Float,
    centerY: Float,
    scale: Float,
    isDamageBuff: Boolean,
    timeSec: Float
) {
    // Nháy luân phiên giữa Trắng tinh (#FFFFFF) và Xanh dương/Cyan sáng (#29E7FF)
    val blinkPhase = ((timeSec * 6.5f).toInt() % 2) == 0
    val arrowColor = if (blinkPhase) Color.White else Color(0xFF29E7FF)
    val glowColor = if (blinkPhase) Color(0x8829E7FF) else Color(0x88FFFFFF)

    val floatOffset = sin(timeSec * 5.0 * PI).toFloat() * 3.5f * scale
    val spacingX = 11f * scale
    val halfW = 3.4f * scale
    val arrowH = 4.8f * scale
    val dirSign = if (isDamageBuff) -1f else -1f // 3 mũi tên nhỏ chỉ lên vị trí hiệu ứng buff

    for (i in -1..1) {
        val ax = centerX + i * spacingX
        val staggerY = abs(i) * 2.5f * scale
        val ay = centerY + floatOffset + staggerY

        val path = Path().apply {
            moveTo(ax, ay + dirSign * arrowH)
            lineTo(ax - halfW, ay - dirSign * (arrowH * 0.35f))
            lineTo(ax, ay - dirSign * (arrowH * 0.05f))
            lineTo(ax + halfW, ay - dirSign * (arrowH * 0.35f))
            close()
        }
        drawPath(path = path, color = glowColor)
        drawPath(path = path, color = arrowColor)
    }
}
