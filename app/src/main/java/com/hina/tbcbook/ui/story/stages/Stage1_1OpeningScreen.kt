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
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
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
import com.hina.tbcbook.ui.common.TbcComicActionButton
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.common.tbcSlantedShape
import com.hina.tbcbook.ui.story.StoryAudioManager
import com.hina.tbcbook.ui.story.StoryUnitStatsResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Màn hình diễn hoạt Chương 1.1 - [ Mở đầu ] (HĐ 1 -> HĐ 6).
 * Giao diện và bố cục sân khấu đồng bộ với StoryVnScreen và StoryTutorialOverlay.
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

    // Hiệu ứng màn hình (mở mắt, tối đen cuối cảnh, rung màn hình, rung vùng thoại)
    val eyeOpenAnim = remember { Animatable(0f) }
    val endBlackoutAnim = remember { Animatable(0f) }
    val screenShakeAnim = remember { Animatable(0f) }
    val boxShakeAnim = remember { Animatable(0f) }

    // Trạng thái nhân vật Eva 02 (Unit 414)
    var evaVisible by remember { mutableStateOf(false) }
    var evaTargetXFraction by remember { mutableFloatStateOf(-0.28f) }
    var evaFacingRight by remember { mutableStateOf(true) }
    val evaAlphaAnim = remember { Animatable(0f) }
    val evaDipAnim = remember { Animatable(0f) }
    val evaJumpAnim = remember { Animatable(0f) }
    val evaSquashX = remember { Animatable(1f) }
    val evaSquashY = remember { Animatable(1f) }

    // Trạng thái nhân vật Rekon (Unit 365)
    var rekonVisible by remember { mutableStateOf(false) }
    var rekonTargetXFraction by remember { mutableFloatStateOf(-0.30f) }
    var rekonFacingRight by remember { mutableStateOf(true) }
    var rekonIsWalking by remember { mutableStateOf(false) }
    val rekonAlphaAnim = remember { Animatable(0f) }
    val rekonShakeAnim = remember { Animatable(0f) }

    val evaAnimatedXFraction by animateFloatAsState(
        targetValue = evaTargetXFraction,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "evaXFraction"
    )
    val rekonAnimatedXFraction by animateFloatAsState(
        targetValue = rekonTargetXFraction,
        animationSpec = tween(durationMillis = 860, easing = FastOutSlowInEasing),
        label = "rekonXFraction"
    )

    // Vòng lặp frame animation 30fps chuẩn theo StoryVnScreen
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
            evaDipAnim.stop()
            evaSquashX.stop()
            evaSquashY.stop()
            launch { evaSquashX.animateTo(1.05f, tween(140, easing = FastOutSlowInEasing)) }
            launch { evaSquashY.animateTo(0.93f, tween(140, easing = FastOutSlowInEasing)) }
            evaDipAnim.animateTo(1f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
            delay(120L)
            launch { evaSquashX.animateTo(1f, tween(200, easing = FastOutSlowInEasing)) }
            launch { evaSquashY.animateTo(1f, tween(200, easing = FastOutSlowInEasing)) }
            evaDipAnim.animateTo(0f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
        }
    }

    // Nhảy 2 nhịp kèm squash & stretch giống DOUBLE_HOP của StoryVnScreen
    fun triggerEvaDoubleJump() {
        cutsceneAudio.playSfx(Stage1_1OpeningScript.SFX_EXCITED)
        coroutineScope.launch {
            evaJumpAnim.stop()
            evaSquashX.stop()
            evaSquashY.stop()
            repeat(2) {
                launch { evaSquashX.animateTo(1.05f, tween(55)) }
                evaSquashY.animateTo(0.94f, tween(55))
                launch { evaSquashX.animateTo(0.97f, tween(110)) }
                launch { evaSquashY.animateTo(1.04f, tween(110)) }
                evaJumpAnim.animateTo(1f, tween(140, easing = FastOutSlowInEasing))
                evaJumpAnim.animateTo(0f, tween(130, easing = FastOutSlowInEasing))
                launch { evaSquashX.animateTo(1.04f, tween(50)) }
                evaSquashY.animateTo(0.95f, tween(50))
                launch { evaSquashX.animateTo(1f, tween(70)) }
                evaSquashY.animateTo(1f, tween(70))
                delay(45L)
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
                coroutineScope.launch {
                    evaAlphaAnim.animateTo(1f, tween(durationMillis = 650, easing = FastOutSlowInEasing))
                }
            }

            Stage1_1Beat.HD2_EVA_CAUTIOUS_REACTION -> {
                triggerEvaDisappointedDip()
            }

            Stage1_1Beat.HD3_EVA_EXCITED_INTRO -> {
                triggerEvaDoubleJump()
            }

            Stage1_1Beat.HD5_REKON_QUESTION -> {
                // Eva 02 lùi sang bên phải (0.75f), Rekon (unit 365) bước từ góc khuất bên trái vào (0.25f)
                evaVisible = true
                evaFacingRight = false
                evaTargetXFraction = 0.75f

                rekonVisible = true
                rekonFacingRight = true
                rekonTargetXFraction = 0.25f
                rekonIsWalking = true
                coroutineScope.launch {
                    rekonAlphaAnim.animateTo(1f, tween(durationMillis = 550, easing = FastOutSlowInEasing))
                }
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
                rekonTargetXFraction = -0.32f
                triggerEvaDisappointedDip()
                coroutineScope.launch {
                    delay(520L)
                    rekonAlphaAnim.animateTo(0f, tween(durationMillis = 360))
                    rekonIsWalking = false
                    rekonVisible = false
                }
            }

            Stage1_1Beat.HD6_EVA_DEPARTURE -> {
                // Eva 02 tiến nhẹ về trung tâm sân khấu khi rủ lên đường
                evaFacingRight = true
                evaTargetXFraction = 0.50f
            }

            Stage1_1Beat.HD6_BLACK_PAUSE_END -> {
                coroutineScope.launch {
                    endBlackoutAnim.animateTo(1f, tween(durationMillis = 950, easing = FastOutSlowInEasing))
                }
            }

            else -> Unit
        }
    }

    // Khởi chạy HĐ 1: Màn hình đen 2.5s -> vang tiếng bước chân -> bật vùng thoại ??? đỏ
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

    // Hiệu ứng gõ chữ từng ký tự (Typewriter 28ms chuẩn StoryVnScreen)
    LaunchedEffect(currentBeat, segmentIndex) {
        val seg = segments.getOrNull(segmentIndex) ?: return@LaunchedEffect
        revealedCharsInCurrentSegment = 0
        while (revealedCharsInCurrentSegment < seg.text.length) {
            delay(28L)
            revealedCharsInCurrentSegment += 1
        }
    }

    // Ghép toàn bộ text đang hiển thị trong vùng thoại hiện tại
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

        // Nếu đang chờ chọn câu trả lời thì bắt buộc bấm vào thanh lựa chọn
        if (areChoicesVisible) return

        // Chuyển sang đoạn tiếp theo trong cùng vùng thoại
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
                enterBeat(Stage1_1Beat.HD5_WAIT_TAP_REKON_ENTER)
            }

            "accept_depart" -> {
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

    val infinite = rememberInfiniteTransition(label = "stage1_1AdvanceBlink")
    val arrowBounce by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "stage1_1ArrowBounce"
    )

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
        // 1. Sân khấu nền rừng sương mù đêm + Nhân vật Eva 02 (414) & Rekon (365) tỷ lệ chuẩn VN
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = screenShakeOffsetX, y = screenShakeOffsetY)
        ) {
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
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color(0xFF0A0603),
                        0.55f to Color(0xFF1A1109),
                        1.0f to Color(0xFF060402)
                    ),
                    size = size
                )
            }

            // Vẽ Unit 414 (Eva 02) theo thước đo canonical bodyBounds của StoryVnScreen
            val eBundle = eva02Bundle
            val eMetrics = eva02Metrics
            val eAlpha = evaAlphaAnim.value.coerceIn(0f, 1f)
            if (evaVisible && eAlpha > 0.005f && eBundle != null && eMetrics != null) {
                val eAnim = eBundle.animations[AnimType.IDLE]
                    ?: eBundle.animations[AnimType.WALK]
                    ?: eBundle.animations.values.firstOrNull()
                val totalF = (eAnim?.totalFrames ?: 1).coerceAtLeast(1)
                val renderFrame = animFrameCounter % totalF

                val body = eMetrics.bodyBounds
                val bw = body.width().coerceAtLeast(32f)
                val bh = body.height().coerceAtLeast(32f)

                val targetBodyHeight = size.height * 0.94f
                val maxBodyWidth = size.width * 0.46f
                val renderScale = min(targetBodyHeight / bh, maxBodyWidth / bw)
                    .coerceIn(0.65f * density, 3.80f * density)

                val centerX = size.width * evaAnimatedXFraction
                val topScreenY = size.height * 0.08f
                val dipOffsetPx = evaDipAnim.value * 26.dp.toPx()
                val jumpOffsetPx = evaJumpAnim.value * 36.dp.toPx()

                // Quầng sáng ấm phía sau nhân vật đồng bộ StoryVnScreen
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x28FFB703).copy(alpha = 0.16f * eAlpha),
                            Color(0x10FFB703).copy(alpha = 0.06f * eAlpha),
                            Color.Transparent
                        ),
                        center = Offset(centerX, size.height * 0.46f),
                        radius = size.height * 0.44f
                    ),
                    radius = size.height * 0.44f,
                    center = Offset(centerX, size.height * 0.46f)
                )

                val originX = if (evaFacingRight) {
                    centerX + eMetrics.anchorOffsetX * renderScale
                } else {
                    centerX - eMetrics.anchorOffsetX * renderScale
                }
                val originY = topScreenY - body.top * renderScale + dipOffsetPx - jumpOffsetPx

                unitPaint.alpha = (eAlpha * 255f).toInt().coerceIn(0, 255)
                drawIntoCanvas { composeCanvas ->
                    val native = composeCanvas.nativeCanvas
                    native.save()
                    native.scale(
                        evaSquashX.value,
                        evaSquashY.value,
                        centerX,
                        topScreenY + bh * renderScale
                    )
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = native,
                        bundle = eBundle,
                        anim = eAnim,
                        frame = renderFrame,
                        originX = originX,
                        originY = originY,
                        renderScale = renderScale,
                        flipHorizontal = evaFacingRight,
                        paint = unitPaint
                    )
                    native.restore()
                }
            }

            // Vẽ Unit 365 (Rekon) theo thước đo canonical bodyBounds của StoryVnScreen
            val rBundle = rekonBundle
            val rMetrics = rekonMetrics
            val rAlpha = rekonAlphaAnim.value.coerceIn(0f, 1f)
            if (rekonVisible && rAlpha > 0.005f && rBundle != null && rMetrics != null) {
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

                val body = rMetrics.bodyBounds
                val bw = body.width().coerceAtLeast(32f)
                val bh = body.height().coerceAtLeast(32f)

                val targetBodyHeight = size.height * 0.94f
                val maxBodyWidth = size.width * 0.46f
                val renderScale = min(targetBodyHeight / bh, maxBodyWidth / bw)
                    .coerceIn(0.65f * density, 3.80f * density)

                val rShakePx = if (rekonShakeAnim.value > 0.001f) {
                    sin(rekonShakeAnim.value * 38f) * 14.dp.toPx() * rekonShakeAnim.value
                } else {
                    0f
                }
                val centerX = size.width * rekonAnimatedXFraction + rShakePx
                val topScreenY = size.height * 0.08f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x28FFB703).copy(alpha = 0.14f * rAlpha),
                            Color(0x10FFB703).copy(alpha = 0.05f * rAlpha),
                            Color.Transparent
                        ),
                        center = Offset(centerX, size.height * 0.46f),
                        radius = size.height * 0.44f
                    ),
                    radius = size.height * 0.44f,
                    center = Offset(centerX, size.height * 0.46f)
                )

                val originX = if (rekonFacingRight) {
                    centerX + rMetrics.anchorOffsetX * renderScale
                } else {
                    centerX - rMetrics.anchorOffsetX * renderScale
                }
                val originY = topScreenY - body.top * renderScale

                unitPaint.alpha = (rAlpha * 255f).toInt().coerceIn(0, 255)
                drawIntoCanvas { composeCanvas ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = composeCanvas.nativeCanvas,
                        bundle = rBundle,
                        anim = rAnim,
                        frame = renderFrame,
                        originX = originX,
                        originY = originY,
                        renderScale = renderScale,
                        flipHorizontal = rekonFacingRight,
                        paint = unitPaint
                    )
                }
            }
            unitPaint.alpha = 255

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

        // 2. Vùng thoại Visual Novel chuẩn StoryVnScreen & TutorialOutroBlackAndTextbox
        if (isTextboxVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.46f)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.32f to Color(0x990A0603),
                            0.62f to Color(0xE00A0603),
                            1.0f to Color(0xFA060402)
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.84f)
                    .padding(bottom = 18.dp)
                    .graphicsLayer { translationX = boxShakeOffsetX.toPx() },
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // Tên nhân vật viền mực đen chuẩn TbcOutlinedText
                TbcOutlinedText(
                    text = Stage1_1OpeningScript.speakerLabel(activeSpeakerType),
                    fontSize = 20.sp,
                    fillColor = Stage1_1OpeningScript.speakerColor(activeSpeakerType),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 3.2.dp,
                    letterSpacing = 0.6.sp,
                    textAlign = TextAlign.Start
                )

                // Đường kẻ mảnh tông vàng TBC mờ dần sang phải
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.6.dp)
                        .background(
                            Brush.horizontalGradient(
                                0.0f to TbcPalette.GoldMid.copy(alpha = 0.85f),
                                0.55f to TbcPalette.GoldMid.copy(alpha = 0.32f),
                                1.0f to Color.Transparent
                            )
                        )
                )

                // Lời thoại màu kem ấm (0xFFFFF8E8)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .padding(end = 26.dp)
                ) {
                    Text(
                        text = displayedBubbleText,
                        color = Color(0xFFFFF8E8),
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 24.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!isTyping && !areChoicesVisible) {
                        Text(
                            text = "▼",
                            color = TbcPalette.GoldTop,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 22.dp, y = arrowBounce.dp)
                        )
                    }
                }
            }
        }

        // Dấu nháy vàng nhỏ góc dưới phải khi chờ người chơi chạm màn hình để chuyển cảnh (HĐ 1 -> HĐ 2, HĐ 4 -> HĐ 5)
        val isWaitingTapBeat = currentBeat == Stage1_1Beat.HD1_WAIT_SCREEN_TAP ||
            currentBeat == Stage1_1Beat.HD5_WAIT_TAP_REKON_ENTER
        if (isWaitingTapBeat) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.84f)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "▼",
                    color = TbcPalette.GoldTop,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-4).dp, y = arrowBounce.dp)
                )
            }
        }

        // 3. Các thanh lựa chọn hình bình hành xéo chuẩn VnChoiceBarButton (StoryVnScreen.kt)
        AnimatedVisibility(
            visible = areChoicesVisible && currentBeat != Stage1_1Beat.HD6_BLACK_PAUSE_END,
            enter = fadeIn(tween(240)) + slideInVertically(tween(260)) { it / 2 },
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 138.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(0.62f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                choices.forEach { option ->
                    Stage1_1ChoiceBarButton(
                        label = option.label,
                        onClick = { handleChoiceSelected(option) }
                    )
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

        // 5. Thanh tiêu đề & nút điều khiển góc trên đồng bộ hoàn toàn với StoryVnScreen.kt
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x991A0F07))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(TbcPalette.GoldMid)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "1.1",
                        color = TbcPalette.Ink,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Text(
                    text = Stage1_1OpeningScript.STAGE_TITLE,
                    color = TbcPalette.CreamTop.copy(alpha = 0.9f),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TbcComicActionButton(
                    label = if (isMuted) "MUTE" else "SOUND",
                    onClick = onToggleMute,
                    topColor = if (isMuted) TbcPalette.CreamTop else TbcPalette.GreenTop,
                    botColor = if (isMuted) TbcPalette.CreamBot else TbcPalette.GreenBot,
                    textColor = Color.White,
                    fontSize = 11.5.sp,
                    cornerRadius = 9.dp,
                    horizontalPadding = 14.dp,
                    modifier = Modifier.height(32.dp)
                )

                TbcComicActionButton(
                    label = "THOÁT",
                    onClick = {
                        cutsceneAudio.release()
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
    }
}

/**
 * Thanh lựa chọn câu trả lời thiết kế giống hệt VnChoiceBarButton trong StoryVnScreen.kt.
 */
@Composable
private fun Stage1_1ChoiceBarButton(
    label: String,
    onClick: () -> Unit
) {
    val skewPx = with(LocalDensity.current) { 10.dp.toPx() }
    val shape = remember(skewPx) { tbcSlantedShape(skewPx) }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessHigh),
        label = "stage1_1ChoiceScale"
    )
    val shift by animateDpAsState(
        targetValue = if (pressed) 2.5.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "stage1_1ChoiceShift"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 3.dp, y = 3.5.dp)
                .clip(shape)
                .background(TbcPalette.Ink)
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = shift, y = shift)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(TbcPalette.CreamTop, TbcPalette.CreamMid)
                    )
                )
                .border(2.6.dp, TbcPalette.GoldMid, shape)
                .padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "▶  $label",
                color = TbcPalette.Ink,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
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
