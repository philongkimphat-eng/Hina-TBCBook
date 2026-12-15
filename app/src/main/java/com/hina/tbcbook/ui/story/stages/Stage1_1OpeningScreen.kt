package com.hina.tbcbook.ui.story.stages

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.anim.UnitAnimBundle
import com.hina.tbcbook.core.anim.UnitAnimRenderer
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.story.StoryAudioManager
import com.hina.tbcbook.ui.story.StoryUnitStatsResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Màn hình diễn hoạt Chương 1.1 - [ Mở đầu ] (HĐ 1 -> HĐ 6).
 */
@Composable
fun Stage1_1OpeningScreen(
    animLoader: AnimPackLoader?,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onExitToStoryMode: () -> Unit,
    playerUsername: String = ""
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    val resolvedUsername = remember(context, playerUsername) {
        StoryUnitStatsResolver.resolvePlayerDisplayName(context, playerUsername)
    }

    val tapAudio = remember { StoryAudioManager(context) }
    val cutsceneAudio = remember { StoryCutsceneAudioPlayer(context) }

    LaunchedEffect(isMuted) {
        tapAudio.isMuted = isMuted
        cutsceneAudio.isMuted = isMuted
    }
    DisposableEffect(Unit) {
        onDispose {
            tapAudio.release()
            cutsceneAudio.release()
        }
    }

    // Nạp Background rừng sương mù đêm & Animation Unit 414 (Eva 02), Unit 365 (Rekon)
    var forestBgBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var eva02Bundle by remember { mutableStateOf<UnitAnimBundle?>(null) }
    var rekonBundle by remember { mutableStateOf<UnitAnimBundle?>(null) }

    LaunchedEffect(animLoader) {
        forestBgBitmap = withContext(Dispatchers.IO) {
            loadCutsceneBitmap(
                context,
                listOf(
                    "story/bg/forest_mist_night.png",
                    "story/bg/forest_mist_night.webp",
                    "story/bg/forest_mist_night.jpg"
                )
            )
        }
        if (animLoader != null) {
            eva02Bundle = withContext(Dispatchers.IO) {
                animLoader.loadCatAnim(Stage1_1OpeningScript.UNIT_EVA_02_ID, 0)
                    ?: animLoader.loadCatAnim(Stage1_1OpeningScript.UNIT_EVA_02_ID, 1)
                    ?: animLoader.loadCatAnim(Stage1_1OpeningScript.UNIT_EVA_02_ID, 2)
            }
            rekonBundle = withContext(Dispatchers.IO) {
                animLoader.loadCatAnim(Stage1_1OpeningScript.UNIT_REKON_ID, 0)
                    ?: animLoader.loadCatAnim(Stage1_1OpeningScript.UNIT_REKON_ID, 1)
                    ?: animLoader.loadCatAnim(Stage1_1OpeningScript.UNIT_REKON_ID, 2)
            }
        }
    }

    val eva02Metrics = remember(eva02Bundle?.key) {
        eva02Bundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
    }
    val rekonMetrics = remember(rekonBundle?.key) {
        rekonBundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
    }

    // Trạng thái cốt truyện & diễn hoạt
    var currentBeat by remember { mutableStateOf(Stage1_1Beat.HD1_BLACK_INTRO) }
    var segmentIndex by remember { mutableIntStateOf(0) }
    var revealedCharsInCurrentSegment by remember { mutableIntStateOf(0) }
    var dragonNickname by remember { mutableStateOf(resolvedUsername) }

    // Hiệu ứng màn hình (mở mắt, tối đen, rung màn hình, rung textbox)
    val eyeOpenAnim = remember { Animatable(0f) }
    val endBlackoutAnim = remember { Animatable(0f) }
    val screenShakeAnim = remember { Animatable(0f) }
    val boxShakeAnim = remember { Animatable(0f) }

    // Trạng thái nhân vật Eva 02 (Unit 414)
    var evaVisible by remember { mutableStateOf(false) }
    var evaTargetXFraction by remember { mutableFloatStateOf(-0.24f) }
    var evaFacingRight by remember { mutableStateOf(true) }
    val evaDipAnim = remember { Animatable(0f) }
    val evaJumpAnim = remember { Animatable(0f) }

    // Trạng thái nhân vật Rekon (Unit 365)
    var rekonVisible by remember { mutableStateOf(false) }
    var rekonTargetXFraction by remember { mutableFloatStateOf(-0.24f) }
    var rekonFacingRight by remember { mutableStateOf(true) }
    var rekonIsWalking by remember { mutableStateOf(false) }
    val rekonShakeAnim = remember { Animatable(0f) }

    val evaAnimatedXFraction by animateFloatAsState(
        targetValue = evaTargetXFraction,
        animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
        label = "evaXFraction"
    )
    val rekonAnimatedXFraction by animateFloatAsState(
        targetValue = rekonTargetXFraction,
        animationSpec = tween(durationMillis = 860, easing = FastOutSlowInEasing),
        label = "rekonXFraction"
    )

    // Vòng lặp frame animation cho Idle / Walk của Unit 414 & Unit 365
    var animFrameCounter by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    animFrameCounter += dt * 30f
                }
                lastNanos = now
            }
        }
    }

    fun triggerScreenShake() {
        coroutineScope.launch {
            screenShakeAnim.snapTo(1f)
            screenShakeAnim.animateTo(0f, tween(durationMillis = 360, easing = LinearEasing))
        }
    }

    fun triggerBoxShake() {
        coroutineScope.launch {
            boxShakeAnim.snapTo(1f)
            boxShakeAnim.animateTo(0f, tween(durationMillis = 300, easing = LinearEasing))
        }
    }

    fun triggerEvaDisappointedDip() {
        cutsceneAudio.playSfx(Stage1_1OpeningScript.SFX_DISAPPOINTED)
        coroutineScope.launch {
            evaDipAnim.snapTo(0f)
            evaDipAnim.animateTo(1f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
            delay(120L)
            evaDipAnim.animateTo(0f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
        }
    }

    fun triggerEvaDoubleJump() {
        cutsceneAudio.playSfx(Stage1_1OpeningScript.SFX_EXCITED)
        coroutineScope.launch {
            repeat(2) {
                evaJumpAnim.snapTo(0f)
                evaJumpAnim.animateTo(1f, tween(durationMillis = 160, easing = FastOutSlowInEasing))
                evaJumpAnim.animateTo(0f, tween(durationMillis = 160, easing = FastOutSlowInEasing))
            }
        }
    }

    fun triggerRekonShake() {
        coroutineScope.launch {
            rekonShakeAnim.snapTo(1f)
            rekonShakeAnim.animateTo(0f, tween(durationMillis = 320, easing = LinearEasing))
        }
    }

    fun enterBeat(nextBeat: Stage1_1Beat) {
        currentBeat = nextBeat
        segmentIndex = 0
        revealedCharsInCurrentSegment = 0

        val segs = Stage1_1OpeningScript.segmentsForBeat(nextBeat, resolvedUsername, dragonNickname)
        val firstSeg = segs.firstOrNull()
        if (firstSeg?.shakeBoxOnStart == true) triggerBoxShake()
        if (firstSeg?.sfxOnStart != null) cutsceneAudio.playSfx(firstSeg.sfxOnStart)

        when (nextBeat) {
            Stage1_1Beat.HD2_EYE_OPEN_CHOICE -> {
                cutsceneAudio.playBgm(Stage1_1OpeningScript.BGM_FOREST, loop = true)
                coroutineScope.launch {
                    eyeOpenAnim.animateTo(1f, tween(durationMillis = 1500, easing = FastOutSlowInEasing))
                }
            }

            Stage1_1Beat.HD2_UNKNOWN_CALLOUT -> {
                triggerScreenShake()
            }

            Stage1_1Beat.HD2_EVA_ENTER_NAME_CHOICE -> {
                evaVisible = true
                evaFacingRight = true
                evaTargetXFraction = 0.50f
            }

            Stage1_1Beat.HD2_EVA_CAUTIOUS_REACTION -> {
                triggerEvaDisappointedDip()
            }

            Stage1_1Beat.HD3_EVA_EXCITED_INTRO -> {
                triggerEvaDoubleJump()
            }

            Stage1_1Beat.HD5_REKON_QUESTION -> {
                // Eva 02 đẩy sang phải, Rekon (unit 365) bước vào từ góc khuất bên trái
                evaVisible = true
                evaFacingRight = false
                evaTargetXFraction = 0.74f

                rekonVisible = true
                rekonFacingRight = true
                rekonTargetXFraction = 0.26f
                rekonIsWalking = true
                coroutineScope.launch {
                    delay(840L)
                    rekonIsWalking = false
                }
            }

            Stage1_1Beat.HD5_REKON_WARNING_SHAKE -> {
                triggerRekonShake()
            }

            Stage1_1Beat.HD5_REKON_EXIT_AND_EVA_COMFORT -> {
                // Rekon quay người đi khỏi màn hình bên trái, Eva 02 hụt hẫng
                rekonFacingRight = false
                rekonIsWalking = true
                rekonTargetXFraction = -0.28f
                triggerEvaDisappointedDip()
                coroutineScope.launch {
                    delay(880L)
                    rekonIsWalking = false
                    rekonVisible = false
                }
            }

            Stage1_1Beat.HD6_BLACK_PAUSE_END -> {
                coroutineScope.launch {
                    endBlackoutAnim.animateTo(1f, tween(durationMillis = 950, easing = FastOutSlowInEasing))
                }
            }

            else -> Unit
        }
    }

    // Khởi chạy HĐ 1: Màn hình đen 2.5s -> vang tiếng bước chân -> bật Textbox ??? đỏ
    LaunchedEffect(Unit) {
        delay(2500L)
        cutsceneAudio.playSfx(Stage1_1OpeningScript.SFX_FOOTSTEPS)
        delay(500L)
        enterBeat(Stage1_1Beat.HD1_DIALOGUE)
    }

    val segments = remember(currentBeat, resolvedUsername, dragonNickname) {
        Stage1_1OpeningScript.segmentsForBeat(currentBeat, resolvedUsername, dragonNickname)
    }
    val choices = remember(currentBeat, resolvedUsername) {
        Stage1_1OpeningScript.choicesForBeat(currentBeat, resolvedUsername)
    }

    val currentSegment = segments.getOrNull(segmentIndex)
    val isTyping = currentSegment != null && revealedCharsInCurrentSegment < currentSegment.text.length
    val isLastSegment = segments.isEmpty() || segmentIndex >= segments.lastIndex
    val areChoicesVisible = choices.isNotEmpty() && !isTyping && isLastSegment

    // Hiệu ứng gõ chữ từng ký tự (Typewriter)
    LaunchedEffect(currentBeat, segmentIndex) {
        val seg = segments.getOrNull(segmentIndex) ?: return@LaunchedEffect
        revealedCharsInCurrentSegment = 0
        while (revealedCharsInCurrentSegment < seg.text.length) {
            delay(26L)
            revealedCharsInCurrentSegment += 1
        }
    }

    // Ghép toàn bộ text đang hiển thị trong bong bóng thoại hiện tại
    val displayedBubbleText = remember(segments, segmentIndex, revealedCharsInCurrentSegment) {
        if (segments.isEmpty()) {
            ""
        } else {
            val sb = StringBuilder()
            for (i in 0..segmentIndex.coerceAtMost(segments.lastIndex)) {
                val seg = segments[i]
                if (!seg.appendToPrevious) {
                    sb.clear()
                }
                val visiblePart = if (i == segmentIndex) {
                    seg.text.take(revealedCharsInCurrentSegment.coerceIn(0, seg.text.length))
                } else {
                    seg.text
                }
                sb.append(visiblePart)
            }
            sb.toString()
        }
    }

    val activeSpeakerType = remember(currentBeat) {
        when (currentBeat) {
            Stage1_1Beat.HD1_DIALOGUE,
            Stage1_1Beat.HD2_UNKNOWN_CALLOUT,
            Stage1_1Beat.HD2_EVA_ENTER_NAME_CHOICE -> CutsceneSpeakerType.UNKNOWN_RED

            Stage1_1Beat.HD5_REKON_QUESTION,
            Stage1_1Beat.HD5_REKON_WARNING_SHAKE,
            Stage1_1Beat.HD5_REKON_GIVE_IN -> CutsceneSpeakerType.REKON_WHITE

            else -> CutsceneSpeakerType.EVA_02
        }
    }

    val isTextboxVisible = segments.isNotEmpty() && currentBeat != Stage1_1Beat.HD6_BLACK_PAUSE_END

    fun handleScreenTap() {
        when (currentBeat) {
            Stage1_1Beat.HD1_BLACK_INTRO,
            Stage1_1Beat.HD6_BLACK_PAUSE_END -> return

            Stage1_1Beat.HD1_WAIT_SCREEN_TAP -> {
                tapAudio.playStoryTapSfx()
                enterBeat(Stage1_1Beat.HD2_EYE_OPEN_CHOICE)
                return
            }

            Stage1_1Beat.HD5_WAIT_TAP_REKON_ENTER -> {
                tapAudio.playStoryTapSfx()
                enterBeat(Stage1_1Beat.HD5_REKON_QUESTION)
                return
            }

            else -> Unit
        }

        // Nếu đang gõ chữ thì chạm để hiện hết câu ngay
        if (currentSegment != null && isTyping) {
            revealedCharsInCurrentSegment = currentSegment.text.length
            return
        }

        // Nếu đang chờ chọn câu trả lời thì bắt buộc bấm vào nút câu trả lời
        if (areChoicesVisible) return

        // Chuyển sang đoạn tiếp theo trong cùng textbox
        if (!isLastSegment) {
            tapAudio.playStoryTapSfx()
            val nextIdx = segmentIndex + 1
            val nextSeg = segments[nextIdx]
            segmentIndex = nextIdx
            revealedCharsInCurrentSegment = 0
            if (nextSeg.shakeBoxOnStart) triggerBoxShake()
            if (nextSeg.sfxOnStart != null) cutsceneAudio.playSfx(nextSeg.sfxOnStart)
            return
        }

        // Hết đoạn trong Beat hiện tại -> chuyển Beat tiếp theo
        tapAudio.playStoryTapSfx()
        when (currentBeat) {
            Stage1_1Beat.HD1_DIALOGUE -> {
                // Tắt textbox, đợi người chơi chạm màn hình thêm lần nữa để mở mắt ở HĐ 2
                enterBeat(Stage1_1Beat.HD1_WAIT_SCREEN_TAP)
            }

            Stage1_1Beat.HD2_UNKNOWN_CALLOUT -> {
                enterBeat(Stage1_1Beat.HD2_EVA_ENTER_NAME_CHOICE)
            }

            Stage1_1Beat.HD3_EVA_EXCITED_INTRO -> {
                enterBeat(Stage1_1Beat.HD3_EVA_ASK_LOCATION)
            }

            Stage1_1Beat.HD4_EVA_BACKSTORY -> {
                enterBeat(Stage1_1Beat.HD4_EVA_INVITE_CHOICE)
            }

            Stage1_1Beat.HD5_REKON_QUESTION -> {
                enterBeat(Stage1_1Beat.HD5_EVA_DEFEND_1)
            }

            Stage1_1Beat.HD5_EVA_DEFEND_1 -> {
                enterBeat(Stage1_1Beat.HD5_REKON_WARNING_SHAKE)
            }

            Stage1_1Beat.HD5_REKON_WARNING_SHAKE -> {
                enterBeat(Stage1_1Beat.HD5_EVA_PLEAD_WITH_KO_SFX)
            }

            Stage1_1Beat.HD5_EVA_PLEAD_WITH_KO_SFX -> {
                enterBeat(Stage1_1Beat.HD5_REKON_GIVE_IN)
            }

            Stage1_1Beat.HD5_REKON_GIVE_IN -> {
                enterBeat(Stage1_1Beat.HD5_REKON_EXIT_AND_EVA_COMFORT)
            }

            Stage1_1Beat.HD5_REKON_EXIT_AND_EVA_COMFORT -> {
                enterBeat(Stage1_1Beat.HD6_EVA_DEPARTURE)
            }

            else -> Unit
        }
    }

    fun handleChoiceSelected(choice: CutsceneChoiceOption) {
        tapAudio.playStoryTapSfx()
        when (choice.id) {
            "where_am_i" -> {
                enterBeat(Stage1_1Beat.HD2_UNKNOWN_CALLOUT)
            }

            "say_username" -> {
                dragonNickname = resolvedUsername
                enterBeat(Stage1_1Beat.HD3_EVA_EXCITED_INTRO)
            }

            "too_dangerous" -> {
                enterBeat(Stage1_1Beat.HD2_EVA_CAUTIOUS_REACTION)
            }

            "give_username_after_all" -> {
                dragonNickname = resolvedUsername
                enterBeat(Stage1_1Beat.HD3_EVA_EXCITED_INTRO)
            }

            "accept_rong_lon" -> {
                dragonNickname = "Rồng Lộn"
                enterBeat(Stage1_1Beat.HD3_EVA_EXCITED_INTRO)
            }

            "dont_know_either" -> {
                enterBeat(Stage1_1Beat.HD4_EVA_BACKSTORY)
            }

            "accept_join" -> {
                // Chuyển sang HĐ 5 và đợi người chơi nhấn tiếp vào màn hình
                enterBeat(Stage1_1Beat.HD5_WAIT_TAP_REKON_ENTER)
            }

            "accept_depart" -> {
                // HĐ 6: Màn hình đen lại và tạm dừng ở đây
                enterBeat(Stage1_1Beat.HD6_BLACK_PAUSE_END)
            }
        }
    }

    BackHandler(enabled = true) {
        tapAudio.playStoryTapSfx()
        cutsceneAudio.release()
        onExitToStoryMode()
    }

    val unitPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }

    val screenShakeOffsetX = if (screenShakeAnim.value > 0.001f) {
        (sin(screenShakeAnim.value * 36f) * 14f * screenShakeAnim.value).dp
    } else {
        0.dp
    }
    val screenShakeOffsetY = if (screenShakeAnim.value > 0.001f) {
        (sin(screenShakeAnim.value * 28f) * 8f * screenShakeAnim.value).dp
    } else {
        0.dp
    }

    val boxShakeOffsetX = if (boxShakeAnim.value > 0.001f) {
        (sin(boxShakeAnim.value * 40f) * 11f * boxShakeAnim.value).dp
    } else {
        0.dp
    }

    val eyeOpenValue = eyeOpenAnim.value.coerceIn(0f, 1f)
    val endBlackoutValue = endBlackoutAnim.value.coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                handleScreenTap()
            }
    ) {
        // 1. Sân khấu nền rừng sương mù đêm + Nhân vật Eva 02 (414) & Rekon (365)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = screenShakeOffsetX, y = screenShakeOffsetY)
        ) {
            val groundY = size.height * 0.76f
            val spriteScale = (size.height / 760f * 0.72f)
                .coerceIn(0.55f * density.density, 2.3f * density.density)

            // Vẽ nền rừng sương mù đêm
            val bg = forestBgBitmap
            if (bg != null && bg.width > 0 && bg.height > 0) {
                val bgAspect = bg.width.toFloat() / bg.height.toFloat()
                val drawH = size.height
                val drawW = maxOf(size.width, drawH * bgAspect)
                val drawLeft = ((size.width - drawW) * 0.5f).roundToInt()
                drawImage(
                    image = bg,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(bg.width, bg.height),
                    dstOffset = IntOffset(drawLeft, 0),
                    dstSize = IntSize(ceil(drawW).toInt(), ceil(drawH).toInt())
                )
            } else {
                // Nền rừng sương mù đêm dự phòng nếu chưa chép file ảnh vào assets
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color(0xFF07111A),
                        0.55f to Color(0xFF102433),
                        0.76f to Color(0xFF172C26),
                        1.0f to Color(0xFF0A1412)
                    ),
                    size = size
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.6f to Color(0x33A5C9D6),
                        1.0f to Color(0x557EA6B8)
                    ),
                    topLeft = Offset(0f, size.height * 0.48f),
                    size = Size(size.width, size.height * 0.32f)
                )
            }

            // Vẽ Unit 414 (Eva 02)
            val eBundle = eva02Bundle
            val eMetrics = eva02Metrics
            if (evaVisible && eBundle != null && eMetrics != null) {
                val eAnim = eBundle.animations[AnimType.IDLE]
                    ?: eBundle.animations[AnimType.WALK]
                    ?: eBundle.animations.values.firstOrNull()
                val totalF = (eAnim?.totalFrames ?: 1).coerceAtLeast(1)
                val renderFrame = animFrameCounter % totalF

                val screenX = size.width * evaAnimatedXFraction
                val dipOffsetPx = evaDipAnim.value * 36.dp.toPx()
                val jumpOffsetPx = evaJumpAnim.value * 44.dp.toPx()
                val groundCharY = groundY + dipOffsetPx - jumpOffsetPx

                val originX = if (evaFacingRight) {
                    screenX + eMetrics.anchorOffsetX * spriteScale
                } else {
                    screenX - eMetrics.anchorOffsetX * spriteScale
                }
                val originY = groundCharY - eMetrics.bodyBounds.bottom * spriteScale

                drawIntoCanvas { composeCanvas ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = composeCanvas.nativeCanvas,
                        bundle = eBundle,
                        anim = eAnim,
                        frame = renderFrame,
                        originX = originX,
                        originY = originY,
                        renderScale = spriteScale,
                        flipHorizontal = evaFacingRight,
                        paint = unitPaint
                    )
                }
            }

            // Vẽ Unit 365 (Rekon)
            val rBundle = rekonBundle
            val rMetrics = rekonMetrics
            if (rekonVisible && rBundle != null && rMetrics != null) {
                val rAnim = if (rekonIsWalking) {
                    rBundle.animations[AnimType.WALK]
                        ?: rBundle.animations[AnimType.IDLE]
                        ?: rBundle.animations.values.firstOrNull()
                } else {
                    rBundle.animations[AnimType.IDLE]
                        ?: rBundle.animations[AnimType.WALK]
                        ?: rBundle.animations.values.firstOrNull()
                }
                val totalF = (rAnim?.totalFrames ?: 1).coerceAtLeast(1)
                val renderFrame = animFrameCounter % totalF

                val rShakePx = if (rekonShakeAnim.value > 0.001f) {
                    sin(rekonShakeAnim.value * 38f) * 12.dp.toPx() * rekonShakeAnim.value
                } else {
                    0f
                }
                val screenX = size.width * rekonAnimatedXFraction + rShakePx

                val originX = if (rekonFacingRight) {
                    screenX + rMetrics.anchorOffsetX * spriteScale
                } else {
                    screenX - rMetrics.anchorOffsetX * spriteScale
                }
                val originY = groundY - rMetrics.bodyBounds.bottom * spriteScale

                drawIntoCanvas { composeCanvas ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = composeCanvas.nativeCanvas,
                        bundle = rBundle,
                        anim = rAnim,
                        frame = renderFrame,
                        originX = originX,
                        originY = originY,
                        renderScale = spriteScale,
                        flipHorizontal = rekonFacingRight,
                        paint = unitPaint
                    )
                }
            }

            // Hiệu ứng mở mắt từ màn hình đen ở HĐ 2
            if (eyeOpenValue < 0.999f) {
                val darkAlpha = (1f - eyeOpenValue).coerceIn(0f, 1f)
                drawRect(
                    color = Color.Black.copy(alpha = darkAlpha),
                    size = size
                )
                val lidHeight = (size.height * 0.5f) * (1f - eyeOpenValue)
                if (lidHeight > 0.5f) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset.Zero,
                        size = Size(size.width, lidHeight)
                    )
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(0f, size.height - lidHeight),
                        size = Size(size.width, lidHeight)
                    )
                }
            }
        }

        // 2. Các nút lựa chọn câu trả lời ở giữa màn hình
        AnimatedVisibility(
            visible = areChoicesVisible && currentBeat != Stage1_1Beat.HD6_BLACK_PAUSE_END,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.widthIn(min = 260.dp, max = 460.dp)
            ) {
                choices.forEach { option ->
                    CutsceneChoiceButton(
                        text = option.label,
                        onClick = { handleChoiceSelected(option) }
                    )
                }
            }
        }

        // Gợi ý chạm màn hình ở các nhịp chuyển cảnh (HĐ 1 -> HĐ 2, HĐ 4 -> HĐ 5)
        val showTapHint = currentBeat == Stage1_1Beat.HD1_WAIT_SCREEN_TAP ||
            currentBeat == Stage1_1Beat.HD5_WAIT_TAP_REKON_ENTER
        if (showTapHint) {
            val pulse = rememberInfiniteTransition(label = "tapHintPulse")
            val hintAlpha by pulse.animateFloat(
                initialValue = 0.35f,
                targetValue = 0.95f,
                animationSpec = infiniteRepeatable(
                    animation = tween(850, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "hintAlpha"
            )
            Text(
                text = "▼ Chạm vào màn hình để tiếp tục",
                color = Color.White.copy(alpha = hintAlpha),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 26.dp)
            )
        }

        // 3. Khung hội thoại VN ở cạnh dưới màn hình
        if (isTextboxVisible) {
            val pulse = rememberInfiniteTransition(label = "nextTrianglePulse")
            val nextAlpha by pulse.animateFloat(
                initialValue = 0.3f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(600, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "nextAlpha"
            )

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .offset(x = boxShakeOffsetX)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xE6141923),
                                    Color(0xF20B0E14)
                                )
                            )
                        )
                        .border(
                            width = 2.dp,
                            color = Color(0xCCB8C4D4),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 18.dp, vertical = 13.dp)
                ) {
                    // Tên nhân vật (??? đỏ / Eva 02 / Rekon trắng)
                    TbcOutlinedText(
                        text = Stage1_1OpeningScript.speakerLabel(activeSpeakerType),
                        fontSize = 15.sp,
                        fillColor = Stage1_1OpeningScript.speakerColor(activeSpeakerType),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.6.dp,
                        textAlign = TextAlign.Start
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Nội dung hội thoại
                    Text(
                        text = displayedBubbleText,
                        color = Color(0xFFF3F6FA),
                        fontSize = 15.5.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                    )

                    // Dấu nháy báo hiệu click tiếp
                    if (!areChoicesVisible) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(
                                text = "▼",
                                color = Color(0xFFFFD54F).copy(alpha = nextAlpha),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // 4. Lớp phủ đen cuối HĐ 6 (tạm dừng tại đây chờ phần tiếp theo)
        if (endBlackoutValue > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = endBlackoutValue))
            )
        }

        // Thanh điều khiển gọn góc trên phải (Âm thanh + Thoát về Story Mode)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x9912161F))
                    .border(1.5.dp, Color(0x88FFFFFF), RoundedCornerShape(8.dp))
                    .clickable {
                        tapAudio.playStoryTapSfx()
                        onToggleMute()
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (isMuted) "TẮT TIẾNG" else "ÂM THANH",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x9912161F))
                    .border(1.5.dp, Color(0x88FFFFFF), RoundedCornerShape(8.dp))
                    .clickable {
                        tapAudio.playStoryTapSfx()
                        cutsceneAudio.release()
                        onExitToStoryMode()
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "THOÁT",
                    color = Color(0xFFFFCDD2),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CutsceneChoiceButton(
    text: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xF0253042),
                        Color(0xF5151C28)
                    )
                )
            )
            .border(
                border = BorderStroke(2.dp, Color(0xFFFFCA28)),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

private fun loadCutsceneBitmap(context: Context, candidates: List<String>): ImageBitmap? {
    for (path in candidates) {
        val bmp = runCatching {
            context.assets.open(path).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
        if (bmp != null) return bmp
    }
    return null
}
