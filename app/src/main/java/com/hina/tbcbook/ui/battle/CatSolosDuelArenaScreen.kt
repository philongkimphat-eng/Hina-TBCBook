package com.hina.tbcbook.ui.battle

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.GenericShape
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.anim.BattleEffectLoader
import com.hina.tbcbook.core.anim.UnitAnimBundle
import com.hina.tbcbook.core.anim.UnitAnimRenderer
import com.hina.tbcbook.core.anim.WarpEffectPack
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.lobby.LobbyMediaManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

private val ARENA_P1_COLOR = Color(0xFF00E5FF)
private val ARENA_P1_DARK = Color(0xFF003647)
private val ARENA_P2_COLOR = Color(0xFFFF3D57)
private val ARENA_P2_DARK = Color(0xFF470813)
private val ARENA_INK = Color(0xFF120A05)

private fun arenaSlantedShape(skewPx: Float): Shape = GenericShape { size, _ ->
    val s = skewPx.coerceIn(0f, size.width * 0.22f)
    moveTo(s, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - s, size.height)
    lineTo(0f, size.height)
    close()
}

private fun loadBg000Bitmap(context: Context): Bitmap? {
    val candidates = listOf(
        "battle/Bg000.png",
        "battle/bg000.png",
        "Bg000.png",
        "bg000.png"
    )
    for (path in candidates) {
        val bmp = runCatching {
            context.assets.open(path).use { ins ->
                BitmapFactory.decodeStream(ins)
            }
        }.getOrNull()
        if (bmp != null) return bmp
    }
    return null
}

/**
 * Tính tỉ lệ hiển thị chuẩn theo hệ tọa độ gốc The Battle Cats (camera cao 512 world units).
 * Giữ nguyên chênh lệch kích thước thật giữa các unit (Basic Cat nhỏ, Balrog/Bahamut cao lớn),
 * chỉ thu nhỏ nhẹ nếu gặp unit siêu khổng lồ (như Nekoluga) vượt quá trần khung hình.
 */
private fun computeCanonicalBattleUnitScale(
    bodyWidth: Float,
    bodyHeight: Float,
    screenWidth: Float,
    screenHeight: Float
): Float {
    val worldScale = (screenHeight / 512f) * 0.96f
    val bw = bodyWidth.coerceAtLeast(24f)
    val bh = bodyHeight.coerceAtLeast(24f)
    val maxCeilingScale = min((screenWidth * 0.44f) / bw, (screenHeight * 0.72f) / bh)
    return min(worldScale, maxCeilingScale).coerceAtLeast(0.25f)
}

@Composable
fun CatSolosDuelArenaScreen(
    p1Cat: CatGroup,
    p1FormIdx: Int,
    p2Cat: CatGroup,
    p2FormIdx: Int,
    animLoader: AnimPackLoader?,
    isDoorTransitioning: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onBackToPick: () -> Unit,
    onHome: () -> Unit,
    lobbyMedia: LobbyMediaManager? = null
) {
    val context = LocalContext.current
    val activeMedia = remember(lobbyMedia) { lobbyMedia ?: LobbyMediaManager.getOrCreate(context) }

    LaunchedEffect(Unit) {
        activeMedia.isMuted = isMuted
        withContext(Dispatchers.IO) {
            activeMedia.stopBgm()
        }
    }

    LaunchedEffect(isMuted) {
        activeMedia.isMuted = isMuted
    }

    BackHandler(enabled = !isDoorTransitioning) {
        activeMedia.playButtonClick()
        onBackToPick()
    }

    var bg000Bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var warpPack by remember { mutableStateOf<WarpEffectPack?>(null) }
    var p1Bundle by remember { mutableStateOf<UnitAnimBundle?>(null) }
    var p2Bundle by remember { mutableStateOf<UnitAnimBundle?>(null) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            bg000Bitmap = loadBg000Bitmap(context)
            warpPack = BattleEffectLoader.loadWarpEffectPack(context)
        }
    }

    LaunchedEffect(p1Cat.id, p1FormIdx, animLoader) {
        if (animLoader == null) {
            p1Bundle = null
        } else {
            val safeForm = p1FormIdx.coerceIn(0, p1Cat.forms.lastIndex.coerceAtLeast(0))
            p1Bundle = withContext(Dispatchers.IO) {
                animLoader.loadCatAnim(p1Cat.id, safeForm)
            }
        }
    }

    LaunchedEffect(p2Cat.id, p2FormIdx, animLoader) {
        if (animLoader == null) {
            p2Bundle = null
        } else {
            val safeForm = p2FormIdx.coerceIn(0, p2Cat.forms.lastIndex.coerceAtLeast(0))
            p2Bundle = withContext(Dispatchers.IO) {
                animLoader.loadCatAnim(p2Cat.id, safeForm)
            }
        }
    }

    var warpReplayNonce by remember { mutableIntStateOf(0) }
    var warpElapsedFrames by remember(warpReplayNonce) { mutableFloatStateOf(0f) }
    var idleClockFrames by remember { mutableFloatStateOf(0f) }

    var doorsCleared by remember(warpReplayNonce) { mutableStateOf(!isDoorTransitioning) }
    LaunchedEffect(isDoorTransitioning, warpReplayNonce) {
        if (!isDoorTransitioning) {
            doorsCleared = true
        } else {
            while (isDoorTransitioning) {
                delay(16L)
            }
            doorsCleared = true
        }
    }

    LaunchedEffect(doorsCleared, warpReplayNonce) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val deltaFrames = ((now - lastNanos) / 1_000_000_000f) * 30f
                    idleClockFrames += deltaFrames
                    if (doorsCleared) {
                        warpElapsedFrames += deltaFrames
                    }
                }
                lastNanos = now
            }
        }
    }

    var cameraOffsetX by remember { mutableFloatStateOf(0f) }
    var showPanHint by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(3600L)
        showPanHint = false
    }

    val p1Form = p1Cat.forms.getOrNull(p1FormIdx) ?: p1Cat.forms.firstOrNull()
    val p2Form = p2Cat.forms.getOrNull(p2FormIdx) ?: p2Cat.forms.firstOrNull()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF79C7E3))
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    cameraOffsetX += dragAmount
                    if (showPanHint) showPanHint = false
                }
            }
    ) {
        InfiniteBg000BattleCanvas(
            bgBitmap = bg000Bitmap,
            cameraOffsetX = cameraOffsetX,
            warpPack = warpPack,
            p1Bundle = p1Bundle,
            p2Bundle = p2Bundle,
            warpFrames = warpElapsedFrames,
            idleClockFrames = idleClockFrames,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArenaPillButton(
                    label = "◄ CHỌN LẠI",
                    bgTop = TbcPalette.CreamTop,
                    bgBot = TbcPalette.CreamBot,
                    onClick = {
                        activeMedia.playButtonClick()
                        onBackToPick()
                    }
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArenaPillButton(
                        label = "WARP LẠI",
                        bgTop = Color(0xFF64B5F6),
                        bgBot = Color(0xFF1565C0),
                        onClick = {
                            activeMedia.playButtonClick()
                            warpReplayNonce++
                        }
                    )
                    if (abs(cameraOffsetX) > 6f) {
                        ArenaPillButton(
                            label = "TÂM SÂN",
                            bgTop = TbcPalette.GoldTop,
                            bgBot = TbcPalette.GoldBot,
                            onClick = {
                                activeMedia.playButtonClick()
                                cameraOffsetX = 0f
                            }
                        )
                    }
                    ArenaPillButton(
                        label = if (isMuted) "MUTE" else "SFX",
                        bgTop = if (isMuted) Color(0xFFB0BEC5) else Color(0xFF4FC3F7),
                        bgBot = if (isMuted) Color(0xFF546E7A) else Color(0xFF0277BD),
                        onClick = {
                            val nextMuted = !isMuted
                            activeMedia.isMuted = nextMuted
                            if (!nextMuted) activeMedia.playButtonClick()
                            onToggleMute()
                        }
                    )
                    ArenaPillButton(
                        label = "SẢNH",
                        bgTop = Color(0xFFFF8A65),
                        bgBot = Color(0xFFD84315),
                        onClick = {
                            activeMedia.playButtonClick()
                            onHome()
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArenaFighterHeader(
                    slotSymbol = "1P",
                    unitName = p1Form?.name ?: "---",
                    accentColor = ARENA_P1_COLOR,
                    darkBg = ARENA_P1_DARK,
                    alignRight = false,
                    modifier = Modifier.widthIn(max = 270.dp)
                )

                ArenaOutlinedText(
                    text = "1V1 DUEL",
                    fontSize = 15.sp,
                    fillColor = TbcPalette.GoldTop,
                    outlineColor = ARENA_INK,
                    strokeWidthDp = 3.dp,
                    letterSpacing = 1.2.sp
                )

                ArenaFighterHeader(
                    slotSymbol = "2P",
                    unitName = p2Form?.name ?: "---",
                    accentColor = ARENA_P2_COLOR,
                    darkBg = ARENA_P2_DARK,
                    alignRight = true,
                    modifier = Modifier.widthIn(max = 270.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = showPanHint,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xAA0D131E))
                    .border(1.2.dp, Color(0x66FFFFFF), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Kéo ngang màn hình để cuộn sân đấu Bg000 vô tận",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun InfiniteBg000BattleCanvas(
    bgBitmap: Bitmap?,
    cameraOffsetX: Float,
    warpPack: WarpEffectPack?,
    p1Bundle: UnitAnimBundle?,
    p2Bundle: UnitAnimBundle?,
    warpFrames: Float,
    idleClockFrames: Float,
    modifier: Modifier = Modifier
) {
    val bgPaint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    val unitPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val effectPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val srcRect = remember { Rect() }
    val dstRect = remember { RectF() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val groundY = h * 0.82f
        val canonicalWorldScale = (h / 512f) * 0.96f

        // 1. Vẽ nền Bg000 lặp vô tận theo trục ngang
        if (bgBitmap != null && bgBitmap.width > 0 && bgBitmap.height > 0) {
            val scale = h / bgBitmap.height.toFloat()
            val tileW = (bgBitmap.width * scale).coerceAtLeast(1f)

            val wrappedOffset = ((cameraOffsetX % tileW) + tileW) % tileW
            val firstIdx = floor((-wrappedOffset) / tileW).toInt() - 1
            val lastIdx = ceil((w - wrappedOffset) / tileW).toInt() + 1

            srcRect.set(0, 0, bgBitmap.width, bgBitmap.height)
            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                for (i in firstIdx..lastIdx) {
                    val left = wrappedOffset + i * tileW
                    dstRect.set(left - 0.5f, 0f, left + tileW + 0.5f, h)
                    native.drawBitmap(bgBitmap, srcRect, dstRect, bgPaint)
                }
            }
        } else {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF5EB5E0), Color(0xFFA8E0F7)),
                    startY = 0f,
                    endY = groundY
                )
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF58A636), Color(0xFF3A7321)),
                    startY = groundY - 8.dp.toPx(),
                    endY = h
                ),
                topLeft = Offset(0f, groundY - 8.dp.toPx()),
                size = Size(w, h - groundY + 8.dp.toPx())
            )
        }

        // 2. Tọa độ đứng đối đầu của P1 và P2
        val arenaCenterX = w * 0.50f + cameraOffsetX
        val spawnOffset = min(w * 0.26f, 240.dp.toPx())
        val p1X = arenaCenterX - spawnOffset
        val p2X = arenaCenterX + spawnOffset

        val p1WarpFrame = warpFrames.coerceAtLeast(0f)
        val p2WarpFrame = (warpFrames - 2f).coerceAtLeast(0f)

        val p1CharaWarp = BattleEffectLoader.evaluateCharaWarp(warpPack?.charaExitAnim, p1WarpFrame)
        val p2CharaWarp = BattleEffectLoader.evaluateCharaWarp(warpPack?.charaExitAnim, p2WarpFrame)

        val p1Metrics = p1Bundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
        val p2Metrics = p2Bundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }

        val p1Scale = if (p1Metrics != null) {
            computeCanonicalBattleUnitScale(
                bodyWidth = p1Metrics.bodyBounds.width(),
                bodyHeight = p1Metrics.bodyBounds.height(),
                screenWidth = w,
                screenHeight = h
            )
        } else canonicalWorldScale

        val p2Scale = if (p2Metrics != null) {
            computeCanonicalBattleUnitScale(
                bodyWidth = p2Metrics.bodyBounds.width(),
                bodyHeight = p2Metrics.bodyBounds.height(),
                screenWidth = w,
                screenHeight = h
            )
        } else canonicalWorldScale

        // 3. Bóng đổ tiếp đất tỉ lệ theo bề ngang thực tế của từng unit
        if (p1CharaWarp.alpha > 0.01f) {
            val heightFactor = (1f - (-p1CharaWarp.offsetY / 260f).coerceIn(0f, 1f))
            val shadowRadiusX = ((p1Metrics?.bodyBounds?.width() ?: 70f) * p1Scale * 0.52f)
                .coerceIn(24.dp.toPx(), 135.dp.toPx())
            drawUnitGroundShadow(
                cx = p1X,
                cy = groundY + 3.dp.toPx(),
                baseRadiusX = shadowRadiusX,
                alpha = 0.42f * p1CharaWarp.alpha * (0.35f + 0.65f * heightFactor),
                scale = 0.55f + 0.45f * heightFactor
            )
        }
        if (p2CharaWarp.alpha > 0.01f) {
            val heightFactor = (1f - (-p2CharaWarp.offsetY / 260f).coerceIn(0f, 1f))
            val shadowRadiusX = ((p2Metrics?.bodyBounds?.width() ?: 70f) * p2Scale * 0.52f)
                .coerceIn(24.dp.toPx(), 135.dp.toPx())
            drawUnitGroundShadow(
                cx = p2X,
                cy = groundY + 3.dp.toPx(),
                baseRadiusX = shadowRadiusX,
                alpha = 0.42f * p2CharaWarp.alpha * (0.35f + 0.65f * heightFactor),
                scale = 0.55f + 0.45f * heightFactor
            )
        }

        // 4. Vẽ P1 (bên trái, nhìn sang phải) theo đúng kích thước thật
        if (p1Bundle != null && p1Metrics != null && p1CharaWarp.alpha > 0.01f) {
            val anim = p1Bundle.animations[AnimType.IDLE]
                ?: p1Bundle.animations[AnimType.WALK]

            val total = (anim?.totalFrames ?: 1).coerceAtLeast(1)
            val frame = idleClockFrames % total

            val pivotX = p1X
            val pivotY = groundY + p1CharaWarp.offsetY * p1Scale
            val originX = pivotX + p1Metrics.anchorOffsetX * p1Scale
            val originY = pivotY - p1Metrics.footOffsetY * p1Scale

            unitPaint.alpha = (p1CharaWarp.alpha * 255f).toInt().coerceIn(0, 255)
            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                native.save()
                native.scale(p1CharaWarp.scaleX, p1CharaWarp.scaleY, pivotX, pivotY)
                UnitAnimRenderer.drawUnitFrame(
                    canvas = native,
                    bundle = p1Bundle,
                    anim = anim,
                    frame = frame,
                    originX = originX,
                    originY = originY,
                    renderScale = p1Scale,
                    flipHorizontal = true,
                    paint = unitPaint
                )
                native.restore()
            }
            unitPaint.alpha = 255
        }

        // 5. Vẽ P2 (bên phải, nhìn sang trái) theo đúng kích thước thật
        if (p2Bundle != null && p2Metrics != null && p2CharaWarp.alpha > 0.01f) {
            val anim = p2Bundle.animations[AnimType.IDLE]
                ?: p2Bundle.animations[AnimType.WALK]

            val total = (anim?.totalFrames ?: 1).coerceAtLeast(1)
            val frame = (idleClockFrames + 7f) % total

            val pivotX = p2X
            val pivotY = groundY + p2CharaWarp.offsetY * p2Scale
            val originX = pivotX - p2Metrics.anchorOffsetX * p2Scale
            val originY = pivotY - p2Metrics.footOffsetY * p2Scale

            unitPaint.alpha = (p2CharaWarp.alpha * 255f).toInt().coerceIn(0, 255)
            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                native.save()
                native.scale(p2CharaWarp.scaleX, p2CharaWarp.scaleY, pivotX, pivotY)
                UnitAnimRenderer.drawUnitFrame(
                    canvas = native,
                    bundle = p2Bundle,
                    anim = anim,
                    frame = frame,
                    originX = originX,
                    originY = originY,
                    renderScale = p2Scale,
                    flipHorizontal = false,
                    paint = unitPaint
                )
                native.restore()
            }
            unitPaint.alpha = 255
        }

        // 6. Vẽ hiệu ứng cổng dịch chuyển skill_warp_exit chuẩn PONOS đồng bộ theo p1Scale / p2Scale
        val wp = warpPack
        val exitAnim = wp?.warpExitAnim
        if (wp != null && exitAnim != null) {
            val maxWarpFrames = exitAnim.totalFrames.coerceAtLeast(30).toFloat()

            if (p1WarpFrame in 0f..maxWarpFrames) {
                drawIntoCanvas { canvas ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = canvas.nativeCanvas,
                        bundle = wp.warpBundle,
                        anim = exitAnim,
                        frame = p1WarpFrame,
                        originX = p1X,
                        originY = groundY,
                        renderScale = p1Scale,
                        flipHorizontal = false,
                        paint = effectPaint
                    )
                }
            }

            if (p2WarpFrame in 0f..maxWarpFrames) {
                drawIntoCanvas { canvas ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = canvas.nativeCanvas,
                        bundle = wp.warpBundle,
                        anim = exitAnim,
                        frame = p2WarpFrame,
                        originX = p2X,
                        originY = groundY,
                        renderScale = p2Scale,
                        flipHorizontal = true,
                        paint = effectPaint
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawUnitGroundShadow(
    cx: Float,
    cy: Float,
    baseRadiusX: Float,
    alpha: Float,
    scale: Float
) {
    val rx = baseRadiusX * scale
    val ry = (baseRadiusX * 0.20f) * scale
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.Black.copy(alpha = alpha.coerceIn(0f, 1f)),
                Color.Black.copy(alpha = (alpha * 0.35f).coerceIn(0f, 1f)),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = rx.coerceAtLeast(1f)
        ),
        topLeft = Offset(cx - rx, cy - ry),
        size = Size(rx * 2f, ry * 2f)
    )
}

@Composable
private fun ArenaFighterHeader(
    slotSymbol: String,
    unitName: String,
    accentColor: Color,
    darkBg: Color,
    alignRight: Boolean,
    modifier: Modifier = Modifier
) {
    val skewPx = with(LocalDensity.current) { 9.dp.toPx() }
    val shape = remember(skewPx) { arenaSlantedShape(skewPx) }

    Row(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = if (alignRight) listOf(Color(0xB00A0D16), darkBg.copy(alpha = 0.94f))
                    else listOf(darkBg.copy(alpha = 0.94f), Color(0xB00A0D16))
                )
            )
            .border(2.dp, accentColor, shape)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        if (!alignRight) {
            Text(
                text = slotSymbol,
                color = accentColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic
            )
        }

        ArenaOutlinedText(
            text = unitName,
            fontSize = 13.sp,
            fillColor = Color.White,
            outlineColor = ARENA_INK,
            strokeWidthDp = 2.5.dp,
            textAlign = if (alignRight) TextAlign.End else TextAlign.Start
        )

        if (alignRight) {
            Text(
                text = slotSymbol,
                color = accentColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic
            )
        }
    }
}

@Composable
private fun ArenaPillButton(
    label: String,
    bgTop: Color,
    bgBot: Color,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessHigh),
        label = "arenaPillScale"
    )

    Box(
        modifier = Modifier
            .height(30.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(8.dp))
            .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
            .border(2.dp, ARENA_INK, RoundedCornerShape(8.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        ArenaOutlinedText(
            text = label,
            fontSize = 10.5.sp,
            fillColor = Color.White,
            outlineColor = ARENA_INK,
            strokeWidthDp = 2.4.dp
        )
    }
}

@Composable
private fun ArenaOutlinedText(
    text: String,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fillColor: Color = Color.White,
    outlineColor: Color = ARENA_INK,
    strokeWidthDp: Dp = 2.8.dp,
    letterSpacing: TextUnit = 0.4.sp,
    textAlign: TextAlign = TextAlign.Center
) {
    val strokePx = with(LocalDensity.current) { strokeWidthDp.toPx() }
    val innerPad = Modifier.padding(horizontal = 2.dp, vertical = 1.dp)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = text,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            letterSpacing = letterSpacing,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
            style = TextStyle(
                color = outlineColor,
                drawStyle = Stroke(width = strokePx, join = StrokeJoin.Round, cap = StrokeCap.Round)
            ),
            modifier = innerPad
        )
        Text(
            text = text,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            letterSpacing = letterSpacing,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
            color = fillColor,
            modifier = innerPad
        )
    }
}
