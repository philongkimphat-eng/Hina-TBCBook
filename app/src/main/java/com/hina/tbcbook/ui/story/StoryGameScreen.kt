package com.hina.tbcbook.ui.story

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.anim.UnitAnimBundle
import com.hina.tbcbook.core.anim.UnitAnimRenderer
import com.hina.tbcbook.core.assets.IconPackLoader
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.ui.common.TbcComicActionButton
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private const val WORLD_WIDTH_UNITS = 2600f
private const val WORLD_SPAWN_LEFT_X = 24f
private const val WORLD_MIN_X = 90f
private const val WORLD_MAX_X = WORLD_WIDTH_UNITS - 120f
private const val TBC_VIEW_HEIGHT_UNITS = 540f

@Composable
fun StoryGameScreen(
    session: StoryBattleSession,
    catGroups: List<CatGroup>,
    animLoader: AnimPackLoader?,
    iconLoader: IconPackLoader?,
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

    // 1. Chỉ số gốc của Bahamut Form 2 (ID 25, Form 2)
    val bahamutStats = remember(catGroups) {
        StoryUnitStatsResolver.resolveBahamutForm2Stats(context, catGroups)
    }
    var currentHp by remember(bahamutStats.maxHp) { mutableIntStateOf(bahamutStats.maxHp) }

    // 2. Chỉ số Level 1 & Form 1 của 5 Normal Cat đầu tiên (ID 0..4) + thời gian cooldown riêng
    val normalCatSlots = remember(catGroups) {
        StoryUnitStatsResolver.resolveFirstFiveNormalCats(context, catGroups)
    }

    // Thời gian cooldown còn lại (giây) của từng slot mèo (catId -> giây còn lại)
    val cooldownRemainingMap = remember { mutableStateMapOf<Int, Float>() }

    // Nạp nền cơ bản giống CatSolosScreen
    var basicBgBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        basicBgBitmap = withContext(Dispatchers.IO) {
            loadBasicBattleBackground(context)
        }
    }

    // Nạp animation của Bahamut Form 2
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

    // Nạp animation Form 1 của 5 Normal Cat đầu tiên
    val normalCatBundles = remember { mutableStateMapOf<Int, UnitAnimBundle>() }
    LaunchedEffect(animLoader) {
        normalCatBundles.clear()
        if (animLoader == null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            val map = mutableMapOf<Int, UnitAnimBundle>()
            for (catId in 0..4) {
                val bundle = animLoader.loadCatAnim(catId, 0)
                if (bundle != null) map[catId] = bundle
            }
            map
        }
        normalCatBundles.putAll(loaded)
    }

    // Nạp Icon nguyên bản của Bahamut Form 2 và 5 Normal Cat Form 1
    var bahamutForm2Icon by remember(iconLoader, animLoader, bahamutStats.catId) {
        mutableStateOf<ImageBitmap?>(null)
    }
    val normalCatIcons = remember { mutableStateMapOf<Int, ImageBitmap>() }
    LaunchedEffect(iconLoader, animLoader, bahamutStats.catId) {
        normalCatIcons.clear()
        val (bIcon, nIcons) = withContext(Dispatchers.IO) {
            val b = StoryUnitStatsResolver.loadUnitIconBitmap(
                context = context,
                iconLoader = iconLoader,
                animLoader = animLoader,
                catId = bahamutStats.catId,
                formIndex = bahamutStats.formIndex
            )
            val map = mutableMapOf<Int, ImageBitmap>()
            for (catId in 0..4) {
                val ic = StoryUnitStatsResolver.loadUnitIconBitmap(
                    context = context,
                    iconLoader = iconLoader,
                    animLoader = animLoader,
                    catId = catId,
                    formIndex = 0
                )
                if (ic != null) map[catId] = ic
            }
            b to map
        }
        bahamutForm2Icon = bIcon
        normalCatIcons.putAll(nIcons)
    }

    // Danh sách mèo đồng minh đã được gọi ra sân
    val summonedUnits = remember { mutableStateListOf<SummonedStoryUnit>() }
    var nextSummonInstanceId by remember { mutableLongStateOf(1L) }

    // Trạng thái nhấn giữ nút di chuyển Trái / Phải
    var isLeftPressed by remember { mutableStateOf(false) }
    var isRightPressed by remember { mutableStateOf(false) }
    var lastPressedDirection by remember { mutableIntStateOf(0) } // -1: Trái, +1: Phải

    val activeMoveDir = when {
        isLeftPressed && isRightPressed -> lastPressedDirection
        isLeftPressed -> -1
        isRightPressed -> 1
        else -> 0
    }
    val currentMoveDirState by rememberUpdatedState(activeMoveDir)

    // Vị trí & vận tốc trong không gian 2D (1 speed TBC = 15 units/giây @ 30fps)
    var playerWorldX by remember { mutableFloatStateOf(520f) }
    var cameraWorldX by remember { mutableFloatStateOf(120f) }
    var velocityX by remember { mutableFloatStateOf(0f) }
    var facingRight by remember { mutableStateOf(true) }
    var isWalking by remember { mutableStateOf(false) }
    var currentAnimFrame by remember { mutableFloatStateOf(0f) }
    var viewportWidthPx by remember { mutableFloatStateOf(0f) }
    var viewportHeightPx by remember { mutableFloatStateOf(0f) }

    // Đổi hướng nhìn ngay khi nhấn Trái hoặc Phải
    LaunchedEffect(activeMoveDir) {
        if (activeMoveDir < 0) facingRight = false
        if (activeMoveDir > 0) facingRight = true
    }

    val animatedFacingSign by animateFloatAsState(
        targetValue = if (facingRight) 1f else -1f,
        animationSpec = tween(durationMillis = 100, easing = FastOutSlowInEasing),
        label = "bahamutFacingSign"
    )

    // Vòng lặp vật lý 2D: cập nhật di chuyển Bahamut, mèo đồng minh và thời gian hồi chiêu (cooldown)
    LaunchedEffect(bahamutStats.moveSpeed) {
        var lastNanos = 0L
        val targetCruisingSpeed = bahamutStats.moveSpeed * 15f

        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)

                    // 1. Giảm thời gian cooldown của các slot mèo đang nạp
                    if (cooldownRemainingMap.isNotEmpty()) {
                        val activeIds = cooldownRemainingMap.keys.toList()
                        for (id in activeIds) {
                            val rem = cooldownRemainingMap[id] ?: continue
                            val nextRem = rem - dt
                            if (nextRem <= 0f) {
                                cooldownRemainingMap.remove(id)
                            } else {
                                cooldownRemainingMap[id] = nextRem
                            }
                        }
                    }

                    // 2. Di chuyển Bahamut Form 2
                    val moveDir = currentMoveDirState
                    val targetVel = moveDir * targetCruisingSpeed

                    val accelRate = if (moveDir != 0) 20f else 24f
                    val blend = (accelRate * dt).coerceIn(0f, 1f)
                    velocityX += (targetVel - velocityX) * blend
                    if (moveDir == 0 && abs(velocityX) < 1.2f) {
                        velocityX = 0f
                    }

                    playerWorldX = (playerWorldX + velocityX * dt)
                        .coerceIn(WORLD_MIN_X, WORLD_MAX_X)

                    val nextWalking = moveDir != 0 || abs(velocityX) > 5f
                    if (nextWalking != isWalking) {
                        isWalking = nextWalking
                        currentAnimFrame = 0f
                    }

                    // 3. Cập nhật frame hoạt ảnh của Bahamut (30 FPS chuẩn TBC)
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
                        if (nextFrame >= totalFrames) nextFrame %= totalFrames
                        currentAnimFrame = nextFrame
                    }

                    // 4. Cập nhật các Normal Cat xuất phát từ cuối đường bên trái tiến thẳng sang phải
                    if (summonedUnits.isNotEmpty()) {
                        for (i in summonedUnits.indices.reversed()) {
                            val unit = summonedUnits[i]
                            val unitSpeedPxPerSec = unit.stats.moveSpeed * 15f
                            val nextX = unit.worldX + unitSpeedPxPerSec * dt

                            if (nextX > WORLD_WIDTH_UNITS + 160f) {
                                summonedUnits.removeAt(i)
                            } else {
                                val uBundle = normalCatBundles[unit.stats.catId]
                                val uAnim = uBundle?.animations?.get(AnimType.WALK)
                                    ?: uBundle?.animations?.get(AnimType.IDLE)
                                    ?: uBundle?.animations?.values?.firstOrNull()
                                val uTotalFrames = (uAnim?.totalFrames ?: 1).coerceAtLeast(1)
                                var nextUFrame = unit.animFrame + dt * 30f
                                if (nextUFrame >= uTotalFrames) nextUFrame %= uTotalFrames

                                summonedUnits[i] = unit.copy(
                                    worldX = nextX,
                                    animFrame = nextUFrame
                                )
                            }
                        }
                    }

                    // 5. Camera bám theo Bahamut mượt mà
                    if (viewportWidthPx > 0f && viewportHeightPx > 0f) {
                        val worldScale = viewportHeightPx / TBC_VIEW_HEIGHT_UNITS
                        val visibleWorldWidth = viewportWidthPx / worldScale
                        val lookAhead = if (facingRight) 90f else -90f
                        val desiredCamX = (playerWorldX - visibleWorldWidth * 0.44f + lookAhead)
                            .coerceIn(0f, (WORLD_WIDTH_UNITS - visibleWorldWidth).coerceAtLeast(0f))
                        val camFollow = (8.0f * dt).coerceIn(0f, 1f)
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
    val bahamutMetrics = remember(bahamutBundle?.key) {
        bahamutBundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
    }
    val normalCatMetricsMap = remember(normalCatBundles.size) {
        normalCatBundles.mapValues { (_, b) -> UnitAnimRenderer.measureCanonicalMetrics(b) }
    }

    val spriteScale = if (viewportHeightPx > 0f) {
        (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS * 0.62f)
            .coerceIn(0.45f * density.density, 2.2f * density.density)
    } else {
        1f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF4CA8E0))
    ) {
        // 1. Sân khấu 2D: Nền cơ bản + Bahamut Form 2 + Các Normal Cat được gọi ra
        Canvas(modifier = Modifier.fillMaxSize()) {
            viewportWidthPx = size.width
            viewportHeightPx = size.height

            val scale = size.height / TBC_VIEW_HEIGHT_UNITS
            val gY = size.height * 0.77f
            val camPx = cameraWorldX * scale

            // Vẽ nền cơ bản cuộn ngang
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

            // Vẽ Bahamut Form 2
            val bBundle = bahamutBundle
            val bMetrics = bahamutMetrics
            if (bBundle != null && bMetrics != null) {
                val pScreenX = (playerWorldX - cameraWorldX) * scale
                val activeAnim = if (isWalking) {
                    bBundle.animations[AnimType.WALK]
                        ?: bBundle.animations[AnimType.IDLE]
                        ?: bBundle.animations.values.firstOrNull()
                } else {
                    bBundle.animations[AnimType.IDLE]
                        ?: bBundle.animations[AnimType.WALK]
                        ?: bBundle.animations.values.firstOrNull()
                }

                val flipHorizontal = animatedFacingSign >= 0f
                val originX = if (flipHorizontal) {
                    pScreenX + bMetrics.anchorOffsetX * spriteScale
                } else {
                    pScreenX - bMetrics.anchorOffsetX * spriteScale
                }
                val originY = gY - bMetrics.bodyBounds.bottom * spriteScale

                drawIntoCanvas { composeCanvas ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = composeCanvas.nativeCanvas,
                        bundle = bBundle,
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

            // Vẽ các Normal Cat đi từ cuối đường bên trái sang phải
            for (unit in summonedUnits) {
                val uBundle = normalCatBundles[unit.stats.catId] ?: continue
                val uMetrics = normalCatMetricsMap[unit.stats.catId] ?: continue
                val uScreenX = (unit.worldX - cameraWorldX) * scale
                if (uScreenX < -240f || uScreenX > size.width + 240f) continue

                val uAnim = uBundle.animations[AnimType.WALK]
                    ?: uBundle.animations[AnimType.IDLE]
                    ?: uBundle.animations.values.firstOrNull()

                val flipRight = unit.facingRight
                val uOriginX = if (flipRight) {
                    uScreenX + uMetrics.anchorOffsetX * spriteScale
                } else {
                    uScreenX - uMetrics.anchorOffsetX * spriteScale
                }
                val uOriginY = gY - uMetrics.bodyBounds.bottom * spriteScale

                drawIntoCanvas { composeCanvas ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = composeCanvas.nativeCanvas,
                        bundle = uBundle,
                        anim = uAnim,
                        frame = unit.animFrame,
                        originX = uOriginX,
                        originY = uOriginY,
                        renderScale = spriteScale,
                        flipHorizontal = flipRight,
                        paint = paint
                    )
                }
            }
        }

        // 2. HUD góc trên: Icon Bahamut Form 2 trần trụi không khung + Tên & Thanh máu nhãn HP bên cạnh
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Icon Bahamut Form 2 xuất hiện nguyên bản không bọc khung hay nền
                val icon = bahamutForm2Icon
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = bahamutStats.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(width = 58.dp, height = 45.dp)
                    )
                } else {
                    Text(
                        text = "025",
                        color = TbcPalette.GoldTop,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                // Tên nhân vật + Thanh máu nhỏ nhãn HP ngay bên dưới tên
                val hpRatio = (currentHp.toFloat() / bahamutStats.maxHp.coerceAtLeast(1).toFloat())
                    .coerceIn(0f, 1f)
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TbcOutlinedText(
                        text = bahamutStats.displayName,
                        fontSize = 13.5.sp,
                        fillColor = Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.6.dp,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.padding(start = 3.dp)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TbcOutlinedText(
                            text = "HP",
                            fontSize = 10.5.sp,
                            fillColor = TbcPalette.GoldTop,
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 2.4.dp,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.padding(start = 3.dp)
                        )

                        Box(
                            modifier = Modifier
                                .width(136.dp)
                                .height(11.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color(0xCC1E0A0A))
                                .border(1.5.dp, TbcPalette.Ink, RoundedCornerShape(5.dp))
                                .padding(1.5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(hpRatio)
                                    .clip(RoundedCornerShape(3.5.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(Color(0xFF28DF66), Color(0xFF8CFF52))
                                        )
                                    )
                            )
                        }

                        TbcOutlinedText(
                            text = "$currentHp/${bahamutStats.maxHp}",
                            fontSize = 10.sp,
                            fillColor = Color.White,
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 2.2.dp,
                            textAlign = TextAlign.Start
                        )
                    }
                }
            }

            // Nút âm thanh & Thoát
            Row(
                modifier = Modifier.graphicsLayer { alpha = 0.85f },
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

        // 3. Bộ nút di chuyển Trái / Phải đơn giản ở góc dưới bên trái
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SimpleArrowPadButton(
                arrow = "◀",
                isPressed = isLeftPressed,
                onPressChanged = { pressed ->
                    if (pressed && !isLeftPressed) {
                        lastPressedDirection = -1
                    }
                    isLeftPressed = pressed
                }
            )

            SimpleArrowPadButton(
                arrow = "▶",
                isPressed = isRightPressed,
                onPressChanged = { pressed ->
                    if (pressed && !isRightPressed) {
                        lastPressedDirection = 1
                    }
                    isRightPressed = pressed
                }
            )
        }

        // 4. Hàng 5 icon Normal Cat nguyên bản (không khung) góc dưới bên phải kèm Cooldown
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            normalCatSlots.forEach { catStats ->
                val remainingSec = cooldownRemainingMap[catStats.catId] ?: 0f
                NormalCatSummonSlot(
                    stats = catStats,
                    icon = normalCatIcons[catStats.catId],
                    remainingCooldownSec = remainingSec,
                    onSummon = {
                        if (remainingSec <= 0f) {
                            cooldownRemainingMap[catStats.catId] = catStats.cooldownSeconds
                            storyAudio.playSummonSfx()
                            summonedUnits.add(
                                SummonedStoryUnit(
                                    instanceId = nextSummonInstanceId++,
                                    stats = catStats,
                                    worldX = WORLD_SPAWN_LEFT_X,
                                    currentHp = catStats.maxHp,
                                    animFrame = 0f,
                                    facingRight = true
                                )
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SimpleArrowPadButton(
    arrow: String,
    isPressed: Boolean,
    onPressChanged: (Boolean) -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessHigh),
        label = "simplePadScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 0.55f,
        animationSpec = tween(durationMillis = 100),
        label = "simplePadAlpha"
    )

    Box(
        modifier = Modifier
            .size(width = 64.dp, height = 46.dp)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(10.dp))
            .background(if (isPressed) Color(0xCC3B220E) else Color(0x99160E07))
            .border(
                width = 1.8.dp,
                color = if (isPressed) TbcPalette.GoldTop else TbcPalette.GoldMid.copy(alpha = 0.8f),
                shape = RoundedCornerShape(10.dp)
            )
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
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = arrow,
            color = if (isPressed) TbcPalette.GoldTop else Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black
        )
    }
}

@Composable
private fun NormalCatSummonSlot(
    stats: StoryUnitStats,
    icon: ImageBitmap?,
    remainingCooldownSec: Float,
    onSummon: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val isCoolingDown = remainingCooldownSec > 0f
    val chargeProgress = if (isCoolingDown && stats.cooldownSeconds > 0f) {
        (1f - (remainingCooldownSec / stats.cooldownSeconds)).coerceIn(0f, 1f)
    } else {
        1f
    }

    // Hoạt ảnh thu nhỏ nhẹ khi nhấn vào để tạo cảm giác bấm rõ ràng
    val tapPulseScale = remember { Animatable(1f) }
    val holdScale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessHigh),
        label = "catSlotHoldScale"
    )
    val combinedScale = holdScale * tapPulseScale.value

    // Bộ lọc làm tối trực tiếp phần hình ảnh icon khi đang cooldown (không tạo khung vuông)
    val dimIconColorFilter = remember {
        val matrix = ColorMatrix().apply {
            setToScale(0.42f, 0.42f, 0.42f, 1f)
        }
        ColorFilter.colorMatrix(matrix)
    }

    Box(
        modifier = Modifier
            .size(width = 60.dp, height = 46.dp)
            .graphicsLayer {
                scaleX = combinedScale
                scaleY = combinedScale
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    if (!isCoolingDown) {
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
                colorFilter = if (isCoolingDown) dimIconColorFilter else null,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = String.format(Locale.US, "%03d", stats.catId),
                color = if (isCoolingDown) Color.Gray else Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        }

        // Thanh nạp màu xanh lam trên nền thanh đen chạy từ 0% đến 100% khi đang cooldown
        if (isCoolingDown) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .height(6.dp)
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
