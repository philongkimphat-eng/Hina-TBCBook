package com.hina.tbcbook.ui.story

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.anim.UnitAnimBundle
import com.hina.tbcbook.core.anim.UnitAnimRenderer
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.ui.common.TbcComicActionButton
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.common.tbcSlantedShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private const val WORLD_WIDTH_UNITS = 2600f
private const val WORLD_MIN_X = 140f
private const val WORLD_MAX_X = WORLD_WIDTH_UNITS - 140f
private const val TBC_VIEW_HEIGHT_UNITS = 540f

@Composable
fun StoryGameScreen(
    session: StoryBattleSession,
    catGroups: List<CatGroup>,
    animLoader: AnimPackLoader?,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onExitToStoryMode: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    val storyAudio = remember { StoryAudioManager(context) }
    LaunchedEffect(isMuted) {
        storyAudio.isMuted = isMuted
    }
    DisposableEffect(Unit) {
        onDispose {
            storyAudio.release()
        }
    }

    // Chỉ số gốc của Bahamut Form 2 (Unit #025, formIndex = 1)
    val bahamutStats = remember(catGroups) {
        StoryUnitStatsResolver.resolveBahamutForm2Stats(context, catGroups)
    }
    var currentHp by remember(bahamutStats.maxHp) { mutableIntStateOf(bahamutStats.maxHp) }

    // Nạp nền cơ bản giống CatSolosScreen từ assets
    var basicBgBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        basicBgBitmap = withContext(Dispatchers.IO) {
            loadBasicBattleBackground(context)
        }
    }

    // Nạp animation của Bahamut Form 2 (025_c)
    var bahamutBundle by remember(animLoader, bahamutStats.catId, bahamutStats.formIndex) {
        mutableStateOf<UnitAnimBundle?>(null)
    }
    LaunchedEffect(animLoader, bahamutStats.catId, bahamutStats.formIndex) {
        if (animLoader == null) return@LaunchedEffect
        bahamutBundle = withContext(Dispatchers.IO) {
            animLoader.loadCatAnim(bahamutStats.catId, bahamutStats.formIndex)
                ?: animLoader.loadCatAnim(bahamutStats.catId, 1)
                ?: animLoader.loadCatAnim(bahamutStats.catId, 0)
        }
    }

    // Trạng thái nhấn giữ nút di chuyển trái / phải
    var isLeftPressed by remember { mutableStateOf(false) }
    var isRightPressed by remember { mutableStateOf(false) }
    var lastPressedDirection by remember { mutableIntStateOf(0) } // -1: Trái, +1: Phải

    val activeMoveDir = when {
        isLeftPressed && isRightPressed -> lastPressedDirection
        isLeftPressed -> -1
        isRightPressed -> 1
        else -> 0
    }

    // Vị trí & vận tốc trong không gian 2D (đơn vị chuẩn TBC: 1 speed = 0.5 px/frame @ 30fps = 15 units/giây)
    var playerWorldX by remember { mutableFloatStateOf(520f) }
    var cameraWorldX by remember { mutableFloatStateOf(120f) }
    var velocityX by remember { mutableFloatStateOf(0f) }
    var facingRight by remember { mutableStateOf(true) }
    var isWalking by remember { mutableStateOf(false) }
    var currentAnimFrame by remember { mutableFloatStateOf(0f) }
    var viewportWidthPx by remember { mutableFloatStateOf(0f) }
    var viewportHeightPx by remember { mutableFloatStateOf(0f) }

    // Cập nhật hướng nhìn ngay khi nhấn nút di chuyển sang trái hoặc sang phải
    LaunchedEffect(activeMoveDir) {
        if (activeMoveDir < 0) facingRight = false
        if (activeMoveDir > 0) facingRight = true
    }

    // Lật hướng nhân vật mượt mà
    val animatedFacingSign by animateFloatAsState(
        targetValue = if (facingRight) 1f else -1f,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "bahamutFacingSign"
    )

    // Vòng lặp vật lý 2D & chuyển đổi animation IDLE <-> WALK mượt mà
    LaunchedEffect(bahamutBundle, bahamutStats.moveSpeed) {
        var lastNanos = 0L
        val targetCruisingSpeed = bahamutStats.moveSpeed * 15f // Tốc độ gốc của Bahamut Form 2

        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val targetVel = activeMoveDir * targetCruisingSpeed

                    // Gia tốc mượt khi bắt đầu di chuyển và hãm phanh tự nhiên khi thả nút
                    val accelRate = if (activeMoveDir != 0) 18f else 22f
                    val blend = (accelRate * dt).coerceIn(0f, 1f)
                    velocityX += (targetVel - velocityX) * blend
                    if (activeMoveDir == 0 && abs(velocityX) < 1.5f) {
                        velocityX = 0f
                    }

                    playerWorldX = (playerWorldX + velocityX * dt)
                        .coerceIn(WORLD_MIN_X, WORLD_MAX_X)

                    // Chuyển đổi mượt trạng thái IDLE <-> WALK
                    val nextWalking = activeMoveDir != 0 || abs(velocityX) > 6f
                    if (nextWalking != isWalking) {
                        isWalking = nextWalking
                        currentAnimFrame = 0f
                    }

                    // Cập nhật frame hoạt ảnh ở 30 FPS chuẩn TBC
                    val bundle = bahamutBundle
                    if (bundle != null) {
                        val anim = if (isWalking) {
                            bundle.animations[AnimType.WALK]
                                ?: bundle.animations[AnimType.IDLE]
                                ?: bundle.animations.values.firstOrNull()
                        } else {
                            bundle.animations[AnimType.IDLE]
                                ?: bundle.animations[AnimType.WALK]
                                ?: bundle.animations.values.firstOrNull()
                        }
                        val totalFrames = (anim?.totalFrames ?: 1).coerceAtLeast(1)
                        var nextFrame = currentAnimFrame + dt * 30f
                        if (nextFrame >= totalFrames) {
                            nextFrame %= totalFrames
                        }
                        currentAnimFrame = nextFrame
                    }

                    // Camera bám theo nhân vật mượt mà
                    if (viewportWidthPx > 0f && viewportHeightPx > 0f) {
                        val worldScale = viewportHeightPx / TBC_VIEW_HEIGHT_UNITS
                        val visibleWorldWidth = viewportWidthPx / worldScale
                        val lookAhead = if (facingRight) 95f else -95f
                        val desiredCamX = (playerWorldX - visibleWorldWidth * 0.45f + lookAhead)
                            .coerceIn(0f, (WORLD_WIDTH_UNITS - visibleWorldWidth).coerceAtLeast(0f))
                        val camFollow = (7.5f * dt).coerceIn(0f, 1f)
                        cameraWorldX += (desiredCamX - cameraWorldX) * camFollow
                    }
                }
                lastNanos = now
            }
        }
    }

    BackHandler(enabled = true) {
        storyAudio.playStoryTapSfx()
        onExitToStoryMode()
    }

    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val metrics = remember(bahamutBundle?.key) {
        bahamutBundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
    }

    // Tính vị trí màn hình của Bahamut & thanh máu mini trên đầu
    val worldScale = if (viewportHeightPx > 0f) viewportHeightPx / TBC_VIEW_HEIGHT_UNITS else 1f
    val groundY = viewportHeightPx * 0.77f
    val playerScreenX = (playerWorldX - cameraWorldX) * worldScale

    val spriteScale = (worldScale * 0.62f).coerceIn(0.45f * density.density, 2.2f * density.density)
    val bodyTopOffsetPx = (metrics?.bodyBounds?.top ?: -140f) * spriteScale
    val hpBarCenterX = playerScreenX
    val hpBarTopY = (groundY + bodyTopOffsetPx - with(density) { 26.dp.toPx() })
        .coerceAtLeast(with(density) { 58.dp.toPx() })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF4CA8E0))
    ) {
        // 1. Sân khấu 2D: Nền cơ bản cuộn ngang + Mặt đất + Nhân vật Bahamut Form 2
        Canvas(modifier = Modifier.fillMaxSize()) {
            viewportWidthPx = size.width
            viewportHeightPx = size.height

            val scale = size.height / TBC_VIEW_HEIGHT_UNITS
            val gY = size.height * 0.77f
            val camPx = cameraWorldX * scale

            // Vẽ nền cơ bản (tile ngang mượt mà theo cameraWorldX)
            val bg = basicBgBitmap
            if (bg != null && bg.width > 0 && bg.height > 0) {
                val bgAspect = bg.width.toFloat() / bg.height.toFloat()
                val tileHeight = size.height
                val tileWidth = (tileHeight * bgAspect).coerceAtLeast(64f)

                val parallaxScroll = camPx * 0.85f
                val firstTileIndex = floor(parallaxScroll / tileWidth).toInt() - 1
                val lastTileIndex = ceil((parallaxScroll + size.width) / tileWidth).toInt() + 1

                for (idx in firstTileIndex..lastTileIndex) {
                    val drawX = (idx * tileWidth - parallaxScroll).roundToInt()
                    drawImage(
                        image = bg,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(bg.width, bg.height),
                        dstOffset = IntOffset(drawX, 0),
                        dstSize = IntSize(ceil(tileWidth).toInt() + 1, ceil(tileHeight).toInt())
                    )
                }
            } else {
                // Fallback nền bầu trời & đồng cỏ cơ bản TBC nếu asset nền chưa tải được
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color(0xFF49A6E9),
                        0.68f to Color(0xFFAEE2FF),
                        0.76f to Color(0xFFDFF6FF),
                        1.0f to Color(0xFFDFF6FF)
                    ),
                    size = size
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color(0xFF69B53E),
                        0.22f to Color(0xFF4E942B),
                        1.0f to Color(0xFF3A6F1E)
                    ),
                    topLeft = Offset(0f, gY - 8f * scale),
                    size = androidx.compose.ui.geometry.Size(size.width, size.height - (gY - 8f * scale))
                )
            }

            // Vạch mốc khoảng cách nhẹ trên mặt đất để cảm nhận rõ chuyển động 2D
            val markerStepPx = 220f * scale
            val firstMarker = floor(camPx / markerStepPx).toInt()
            val lastMarker = ceil((camPx + size.width) / markerStepPx).toInt()
            for (m in firstMarker..lastMarker) {
                val mx = m * markerStepPx - camPx
                drawCircle(
                    color = Color(0x28000000),
                    radius = 3.2f * scale,
                    center = Offset(mx, gY + 10f * scale)
                )
            }

            // Bóng đổ dưới chân Bahamut Form 2
            val pScreenX = (playerWorldX - cameraWorldX) * scale
            drawOval(
                color = Color(0x55000000),
                topLeft = Offset(pScreenX - 46f * scale, gY - 8f * scale),
                size = androidx.compose.ui.geometry.Size(92f * scale, 18f * scale)
            )

            // Vẽ Bahamut Form 2 (IDLE hoặc WALK, lật hướng Trái/Phải)
            val bundle = bahamutBundle
            val m = metrics
            if (bundle != null && m != null) {
                val activeAnim = if (isWalking) {
                    bundle.animations[AnimType.WALK]
                        ?: bundle.animations[AnimType.IDLE]
                        ?: bundle.animations.values.firstOrNull()
                } else {
                    bundle.animations[AnimType.IDLE]
                        ?: bundle.animations[AnimType.WALK]
                        ?: bundle.animations.values.firstOrNull()
                }

                // Trong TBC sprite gốc hướng sang Trái: flipHorizontal = true -> hướng sang Phải
                val flipHorizontal = animatedFacingSign >= 0f
                val originX = if (flipHorizontal) {
                    pScreenX + m.anchorOffsetX * spriteScale
                } else {
                    pScreenX - m.anchorOffsetX * spriteScale
                }
                val originY = gY - m.bodyBounds.bottom * spriteScale

                drawIntoCanvas { composeCanvas ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = composeCanvas.nativeCanvas,
                        bundle = bundle,
                        anim = activeAnim,
                        frame = currentAnimFrame,
                        originX = originX,
                        originY = originY,
                        renderScale = spriteScale,
                        flipHorizontal = flipHorizontal,
                        paint = paint
                    )
                }
            }
        }

        // 2. Thanh máu mini trên đầu Bahamut Form 2
        if (viewportWidthPx > 0f && viewportHeightPx > 0f) {
            val hpRatio = (currentHp.toFloat() / bahamutStats.maxHp.coerceAtLeast(1).toFloat())
                .coerceIn(0f, 1f)
            val barWidthDp = 74.dp
            val barWidthPx = with(density) { barWidthDp.toPx() }
            val offsetX = (hpBarCenterX - barWidthPx / 2f).roundToInt()
            val offsetY = hpBarTopY.roundToInt()

            Column(
                modifier = Modifier
                    .offset { IntOffset(offsetX, offsetY) }
                    .width(barWidthDp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TbcOutlinedText(
                    text = "$currentHp/${bahamutStats.maxHp}",
                    fontSize = 9.5.sp,
                    fillColor = Color.White,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.2.dp
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xD9280B0B))
                        .border(1.5.dp, TbcPalette.Ink, RoundedCornerShape(4.dp))
                        .padding(1.2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(hpRatio)
                            .clip(RoundedCornerShape(2.5.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xFF2EE66B), Color(0xFF8CFF52))
                                )
                            )
                    )
                }
            }
        }

        // 3. Thanh thông tin & nút thoát ở góc trên (có độ trong suốt nhẹ theo phong cách TBC)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thẻ tên màn chơi & chỉ số gốc Bahamut Form 2
            Row(
                modifier = Modifier
                    .graphicsLayer { alpha = 0.86f }
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xCC1B1008))
                    .border(1.8.dp, TbcPalette.GoldMid, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(TbcPalette.GoldMid)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = session.stageCode,
                        color = TbcPalette.Ink,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                Column {
                    Text(
                        text = bahamutStats.displayName,
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "HP ${bahamutStats.maxHp}  •  SPD ${bahamutStats.moveSpeed}  •  ATK ${bahamutStats.attackDamage}",
                        color = TbcPalette.GoldTop,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Nút âm thanh & Thoát về chọn màn
            Row(
                modifier = Modifier.graphicsLayer { alpha = 0.86f },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TbcComicActionButton(
                    label = if (isMuted) "🔇" else "🔊",
                    onClick = {
                        storyAudio.playStoryTapSfx()
                        onToggleMute()
                    },
                    topColor = TbcPalette.CreamTop,
                    botColor = TbcPalette.CreamBot,
                    textColor = Color.White,
                    fontSize = 12.sp,
                    cornerRadius = 9.dp,
                    horizontalPadding = 11.dp,
                    modifier = Modifier.height(32.dp)
                )

                TbcComicActionButton(
                    label = "THOÁT",
                    onClick = {
                        storyAudio.playStoryTapSfx()
                        onExitToStoryMode()
                    },
                    topColor = TbcPalette.GoldTop,
                    botColor = TbcPalette.OrangeHot,
                    textColor = Color.White,
                    fontSize = 11.5.sp,
                    cornerRadius = 9.dp,
                    horizontalPadding = 14.dp,
                    modifier = Modifier.height(32.dp)
                )
            }
        }

        // 4. Bộ nút di chuyển Trái / Phải ở góc dưới bên trái (phong cách TBC + độ opacity tinh tế)
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 22.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TbcDirectionalPadButton(
                symbol = "◀",
                label = "TRÁI",
                isPressed = isLeftPressed,
                onPressChanged = { pressed ->
                    if (pressed && !isLeftPressed) {
                        storyAudio.playStoryTapSfx()
                        lastPressedDirection = -1
                    }
                    isLeftPressed = pressed
                }
            )

            TbcDirectionalPadButton(
                symbol = "▶",
                label = "PHẢI",
                isPressed = isRightPressed,
                onPressChanged = { pressed ->
                    if (pressed && !isRightPressed) {
                        storyAudio.playStoryTapSfx()
                        lastPressedDirection = 1
                    }
                    isRightPressed = pressed
                }
            )
        }
    }
}

@Composable
private fun TbcDirectionalPadButton(
    symbol: String,
    label: String,
    isPressed: Boolean,
    onPressChanged: (Boolean) -> Unit
) {
    val skewPx = with(LocalDensity.current) { 10.dp.toPx() }
    val shape = remember(skewPx) { tbcSlantedShape(skewPx) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessHigh),
        label = "padScale"
    )
    val shift by animateDpAsState(
        targetValue = if (isPressed) 3.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "padShift"
    )
    // Opacity vừa phải khi nghỉ (0.72f) để không che mất nhân vật/nền, sáng rõ lên 0.95f khi giữ nút
    val buttonAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 0.72f,
        animationSpec = tween(durationMillis = 120),
        label = "padAlpha"
    )

    Box(
        modifier = Modifier
            .width(96.dp)
            .height(58.dp)
            .graphicsLayer {
                alpha = buttonAlpha
                scaleX = scale
                scaleY = scale
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onPressChanged(true)
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        onPressChanged(false)
                    }
                }
            }
    ) {
        // Bóng đổ mực đen đặc trưng của nút TBC
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 3.5.dp, y = 4.dp)
                .clip(shape)
                .background(TbcPalette.Ink)
        )

        // Thân nút vát chéo tông vàng kem / cam nóng khi nhấn
        Column(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = shift, y = shift)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = if (isPressed) {
                            listOf(TbcPalette.GoldTop, TbcPalette.OrangeHot)
                        } else {
                            listOf(TbcPalette.CreamTop, TbcPalette.CreamBot)
                        }
                    )
                )
                .border(
                    width = 2.6.dp,
                    color = if (isPressed) Color.White else TbcPalette.GoldMid,
                    shape = shape
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            TbcOutlinedText(
                text = symbol,
                fontSize = 18.sp,
                fillColor = Color.White,
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 3.dp
            )
            Text(
                text = label,
                color = if (isPressed) Color.White else TbcPalette.Ink,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp
            )
        }
    }
}

/**
 * Tải nền cơ bản (bg000) từ assets giống CatSolosScreen.
 */
private fun loadBasicBattleBackground(context: Context): ImageBitmap? {
    val imageExts = setOf("png", "jpg", "jpeg", "webp")
    val directCandidates = listOf(
        "bg/bg000.png",
        "bg/bg_000.png",
        "bg/000.png",
        "bg/bg0.png",
        "bg/basic.png",
        "battle/bg/bg000.png",
        "battle/bg/bg_000.png",
        "battle/bg/000.png",
        "battle/bg000.png",
        "backgrounds/bg000.png",
        "backgrounds/000.png",
        "solos/bg000.png",
        "solos/bg.png",
        "bg000.png"
    )

    for (path in directCandidates) {
        val bmp = runCatching {
            context.assets.open(path).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
        if (bmp != null) return bmp.asImageBitmap()
    }

    val scanDirs = listOf("bg", "battle/bg", "battle", "backgrounds", "solos", "")
    for (dir in scanDirs) {
        val files = runCatching { context.assets.list(dir)?.toList() }.getOrNull().orEmpty()
        val matched = files
            .filter { fn ->
                val ext = fn.substringAfterLast('.', "").lowercase(Locale.US)
                val base = fn.substringBeforeLast('.').lowercase(Locale.US)
                ext in imageExts && (base.startsWith("bg") || base == "000" || base.contains("stage"))
            }
            .sorted()
            .firstOrNull()

        if (matched != null) {
            val fullPath = if (dir.isEmpty()) matched else "$dir/$matched"
            val bmp = runCatching {
                context.assets.open(fullPath).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bmp != null) return bmp.asImageBitmap()
        }
    }

    return null
}
