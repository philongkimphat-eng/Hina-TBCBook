package com.hina.tbcbook.ui.story

import android.graphics.LightingColorFilter
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min

private enum class OpeningPhase {
    DOOR_OPENING,
    CHAPTER_BANNER,
    CHARACTER_ENTRANCE,
    DIALOGUE_ACTIVE
}

@Composable
fun StoryVnScreen(
    script: StoryVnScript,
    catGroups: List<CatGroup>,
    animLoader: AnimPackLoader?,
    isMuted: Boolean,
    onFinishVn: (skipped: Boolean) -> Unit,
    onExitToChapterList: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val storyAudio = remember { StoryAudioManager(context) }
    LaunchedEffect(isMuted) {
        storyAudio.isMuted = isMuted
    }
    DisposableEffect(Unit) {
        onDispose {
            storyAudio.release()
        }
    }

    var username by remember { mutableStateOf(StoryPlayerPrefs.getUsername(context)) }
    var stepIndex by remember { mutableIntStateOf(0) }
    var segmentIndex by remember { mutableIntStateOf(0) }
    var revealedCharsInCurrentSeg by remember { mutableIntStateOf(0) }
    var isFastForward by remember { mutableStateOf(false) }

    var showNameInputDialog by remember { mutableStateOf(false) }
    var nameInputCompletedForStep by remember { mutableIntStateOf(-1) }
    var isFadingToBlack by remember { mutableStateOf(false) }

    var openingPhase by remember(script.stageCode) { mutableStateOf(OpeningPhase.DOOR_OPENING) }
    var showCenterChapterTitle by remember(script.stageCode) { mutableStateOf(false) }

    val activeStep = script.steps.getOrNull(stepIndex) ?: script.steps.last()
    val segments = activeStep.segments
    val safeSegIdx = segmentIndex.coerceIn(0, segments.lastIndex.coerceAtLeast(0))

    val resolvedSegments = remember(activeStep.id, username) {
        segments.map { seg ->
            seg.copy(text = StoryPlayerPrefs.resolveText(seg.text, username))
        }
    }

    val currentSeg = resolvedSegments.getOrElse(safeSegIdx) { VnTextSegment("") }
    val isCurrentSegTyping = revealedCharsInCurrentSeg < currentSeg.text.length
    val isLastSegOfStep = safeSegIdx >= resolvedSegments.lastIndex
    val isStepFullyTyped = isLastSegOfStep && !isCurrentSegTyping

    val displayedBoxText = remember(resolvedSegments, safeSegIdx, revealedCharsInCurrentSeg) {
        buildString {
            for (i in 0 until safeSegIdx) {
                append(resolvedSegments[i].text)
            }
            val cur = resolvedSegments.getOrNull(safeSegIdx)?.text.orEmpty()
            append(cur.take(revealedCharsInCurrentSeg.coerceIn(0, cur.length)))
        }
    }

    // Nạp sẵn bundle animation nhân vật ngay khi vào màn (khi chưa hiển thị)
    var actorBundle by remember { mutableStateOf<UnitAnimBundle?>(null) }
    LaunchedEffect(activeStep.speakerCatId, activeStep.speakerFormIndex, animLoader) {
        val catId = activeStep.speakerCatId
        if (catId == null || animLoader == null) {
            actorBundle = null
            return@LaunchedEffect
        }
        actorBundle = withContext(Dispatchers.IO) {
            animLoader.loadCatAnim(catId, activeStep.speakerFormIndex)
                ?: animLoader.loadCatAnim(catId, 1)
                ?: animLoader.loadCatAnim(catId, 0)
        }
    }

    // Tên nhân vật hiển thị (ưu tiên speakerNameOverride như "???", nếu không thì lọc sạch hậu tố ngoặc)
    val speakerDisplayName = remember(
        activeStep.speakerCatId,
        activeStep.speakerFormIndex,
        activeStep.speakerNameOverride,
        catGroups
    ) {
        if (!activeStep.speakerNameOverride.isNullOrBlank()) {
            activeStep.speakerNameOverride
        } else {
            val catId = activeStep.speakerCatId
            if (catId == null) {
                ""
            } else {
                val grp = catGroups.firstOrNull { it.id == catId }
                val form = grp?.forms?.getOrNull(activeStep.speakerFormIndex)
                    ?: grp?.forms?.firstOrNull()
                val raw = form?.name ?: String.format("Unit #%03d", catId)
                StoryScriptRegistry.cleanUnitDisplayName(raw)
            }
        }
    }

    // Hoạt ảnh chuyển động & độ sáng của nhân vật
    val actorAlpha = remember { Animatable(0f) }
    val actorBrightness = remember { Animatable(0.12f) }
    val actorOffsetX = remember { Animatable(-48f) }
    val actorOffsetY = remember { Animatable(0f) }
    val actorSquashX = remember { Animatable(1f) }
    val actorSquashY = remember { Animatable(1f) }

    val dialogueAreaAlpha = remember { Animatable(0f) }
    val blackoutAlpha = remember { Animatable(0f) }

    // Nhịp đạo diễn mở màn tuần tự:
    // 1. Chờ cửa trượt mở hẳn -> 2. Hiện tiêu đề chương rồi tan dần -> 3. Nhân vật hiện sáng dần & trượt vào -> 4. Mở thoại
    LaunchedEffect(script.stageCode) {
        openingPhase = OpeningPhase.DOOR_OPENING
        showCenterChapterTitle = false
        actorAlpha.snapTo(0f)
        actorBrightness.snapTo(0.12f)
        actorOffsetX.snapTo(if (activeStep.actorSide == VnActorSide.LEFT) -48f else 48f)
        dialogueAreaAlpha.snapTo(0f)

        // Bước 1: Chờ cánh cửa trượt mở hoàn toàn
        delay(650L)
        if (openingPhase != OpeningPhase.DOOR_OPENING) return@LaunchedEffect

        // Bước 2: Tiêu đề chương hiện từ từ ở giữa màn hình rồi tan biến dần
        openingPhase = OpeningPhase.CHAPTER_BANNER
        showCenterChapterTitle = true
        delay(2050L)
        if (openingPhase != OpeningPhase.CHAPTER_BANNER) return@LaunchedEffect

        showCenterChapterTitle = false
        delay(650L)
        if (openingPhase != OpeningPhase.CHAPTER_BANNER) return@LaunchedEffect

        // Bước 3: Khoảnh khắc gặp nhân vật — hiện mờ từ bóng tối, sáng dần và trượt nhẹ vào vị trí
        openingPhase = OpeningPhase.CHARACTER_ENTRANCE
        if (!activeStep.hideActor && activeStep.speakerCatId != null) {
            launch {
                actorOffsetX.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing)
                )
            }
            launch {
                actorBrightness.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing)
                )
            }
            actorAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
            )
            // Giữ thêm 1 nhịp ngắn để người xem kịp nhìn thấy cô ấy trước khi cất tiếng
            delay(260L)
        }
        if (openingPhase != OpeningPhase.CHARACTER_ENTRANCE) return@LaunchedEffect

        // Bước 4: Mở vùng thoại và bắt đầu câu đầu tiên
        openingPhase = OpeningPhase.DIALOGUE_ACTIVE
        dialogueAreaAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
        )
    }

    // Xử lý ẩn/hiện nhân vật khi đổi nhân vật ở các bước thoại về sau
    LaunchedEffect(activeStep.speakerCatId, activeStep.hideActor, openingPhase) {
        if (openingPhase == OpeningPhase.DOOR_OPENING || openingPhase == OpeningPhase.CHAPTER_BANNER) {
            return@LaunchedEffect
        }
        if (openingPhase == OpeningPhase.CHARACTER_ENTRANCE) return@LaunchedEffect

        if (activeStep.hideActor || activeStep.speakerCatId == null) {
            actorAlpha.animateTo(0f, tween(260))
        } else if (actorAlpha.value < 0.99f) {
            actorOffsetX.snapTo(if (activeStep.actorSide == VnActorSide.LEFT) -40f else 40f)
            actorBrightness.snapTo(0.2f)
            launch {
                actorOffsetX.animateTo(0f, tween(650, easing = FastOutSlowInEasing))
            }
            launch {
                actorBrightness.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
            }
            actorAlpha.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        }
    }

    fun triggerActorMotion(motion: VnActorMotion) {
        when (motion) {
            VnActorMotion.NONE -> Unit
            VnActorMotion.SHAKE_ONCE -> {
                scope.launch {
                    actorOffsetX.stop()
                    actorOffsetX.animateTo(-18f, tween(45, easing = FastOutSlowInEasing))
                    actorOffsetX.animateTo(18f, tween(55, easing = FastOutSlowInEasing))
                    actorOffsetX.animateTo(-7f, tween(45, easing = FastOutSlowInEasing))
                    actorOffsetX.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessHigh))
                }
            }
            VnActorMotion.DOUBLE_HOP -> {
                scope.launch {
                    actorOffsetY.stop()
                    actorSquashX.stop()
                    actorSquashY.stop()
                    repeat(2) {
                        launch { actorSquashX.animateTo(1.05f, tween(55)) }
                        actorSquashY.animateTo(0.94f, tween(55))
                        launch { actorSquashX.animateTo(0.97f, tween(110)) }
                        launch { actorSquashY.animateTo(1.04f, tween(110)) }
                        actorOffsetY.animateTo(-36f, tween(135, easing = FastOutSlowInEasing))
                        actorOffsetY.animateTo(0f, tween(125, easing = FastOutSlowInEasing))
                        launch { actorSquashX.animateTo(1.04f, tween(50)) }
                        actorSquashY.animateTo(0.95f, tween(50))
                        launch { actorSquashX.animateTo(1f, tween(70)) }
                        actorSquashY.animateTo(1f, tween(70))
                        delay(45L)
                    }
                }
            }
        }
    }

    // Chỉ bắt đầu gõ chữ và phát voice khi openingPhase đạt DIALOGUE_ACTIVE
    LaunchedEffect(openingPhase, stepIndex, safeSegIdx, username) {
        if (openingPhase != OpeningPhase.DIALOGUE_ACTIVE) {
            revealedCharsInCurrentSeg = 0
            return@LaunchedEffect
        }

        revealedCharsInCurrentSeg = 0
        triggerActorMotion(currentSeg.motionOnStart)
        if (!isFastForward) {
            storyAudio.playVoice(currentSeg.voiceKey)
        }

        val fullLen = currentSeg.text.length
        while (revealedCharsInCurrentSeg < fullLen) {
            val charDelay = if (isFastForward) 6L else 28L
            delay(charDelay)
            val stepChars = if (isFastForward) 3 else 1
            revealedCharsInCurrentSeg = (revealedCharsInCurrentSeg + stepChars).coerceAtMost(fullLen)
        }
    }

    // Mở hộp nhập tên sau khi câu hỏi tên chạy xong
    LaunchedEffect(openingPhase, stepIndex, isStepFullyTyped) {
        if (openingPhase == OpeningPhase.DIALOGUE_ACTIVE &&
            activeStep.requestNameInputAfter &&
            isStepFullyTyped &&
            nameInputCompletedForStep != stepIndex
        ) {
            delay(280L)
            isFastForward = false
            showNameInputDialog = true
        }
    }

    // Tự động tua nhanh khi bật nút AUTO
    LaunchedEffect(openingPhase, isFastForward, stepIndex, safeSegIdx, isCurrentSegTyping, showNameInputDialog) {
        if (openingPhase != OpeningPhase.DIALOGUE_ACTIVE) return@LaunchedEffect
        if (!isFastForward || showNameInputDialog || isFadingToBlack) return@LaunchedEffect
        if (!isCurrentSegTyping) {
            if (activeStep.requestNameInputAfter && nameInputCompletedForStep != stepIndex) {
                isFastForward = false
                return@LaunchedEffect
            }
            if (isStepFullyTyped && activeStep.choices.isNotEmpty()) {
                isFastForward = false
                return@LaunchedEffect
            }
            delay(260L)
            if (!isLastSegOfStep) {
                segmentIndex = safeSegIdx + 1
            } else if (stepIndex < script.steps.lastIndex) {
                stepIndex += 1
                segmentIndex = 0
            } else {
                isFastForward = false
            }
        }
    }

    fun skipIntroToDialogue() {
        showCenterChapterTitle = false
        openingPhase = OpeningPhase.DIALOGUE_ACTIVE
        scope.launch {
            actorOffsetX.snapTo(0f)
            actorBrightness.snapTo(1f)
            actorAlpha.snapTo(if (!activeStep.hideActor && activeStep.speakerCatId != null) 1f else 0f)
            dialogueAreaAlpha.snapTo(1f)
        }
    }

    fun finishScriptWithBlackout(skipped: Boolean) {
        if (isFadingToBlack) return
        isFadingToBlack = true
        isFastForward = false
        showCenterChapterTitle = false
        storyAudio.stopVoice()
        scope.launch {
            blackoutAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing)
            )
            delay(1100L)
            onFinishVn(skipped)
        }
    }

    fun handleAdvanceTap() {
        if (showNameInputDialog || isFadingToBlack) return
        storyAudio.playStoryTapSfx()

        // Nếu chạm trong lúc đang chiếu mở màn (tiêu đề chương / nhân vật xuất hiện), chuyển thẳng vào hội thoại
        if (openingPhase != OpeningPhase.DIALOGUE_ACTIVE) {
            skipIntroToDialogue()
            return
        }

        if (isCurrentSegTyping) {
            revealedCharsInCurrentSeg = currentSeg.text.length
            return
        }

        if (activeStep.requestNameInputAfter && nameInputCompletedForStep != stepIndex) {
            showNameInputDialog = true
            return
        }

        if (!isLastSegOfStep) {
            segmentIndex = safeSegIdx + 1
            return
        }

        if (activeStep.choices.isNotEmpty()) {
            return
        }

        if (stepIndex < script.steps.lastIndex) {
            stepIndex += 1
            segmentIndex = 0
        } else {
            finishScriptWithBlackout(skipped = false)
        }
    }

    BackHandler(enabled = true) {
        if (!isFadingToBlack) {
            storyAudio.playStoryTapSfx()
            storyAudio.stopVoice()
            onExitToChapterList()
        }
    }

    val infinite = rememberInfiniteTransition(label = "vnAdvanceBlink")
    val arrowBounce by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "vnArrowBounce"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (script.useBlackBackground) Color.Black else Color(0xFF140B06))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { handleAdvanceTap() }
            )
    ) {
        // 1. Sân khấu nhân vật cỡ lớn (hiện mờ + sáng dần + trượt nhẹ vào từ giai đoạn CHARACTER_ENTRANCE)
        if (openingPhase == OpeningPhase.CHARACTER_ENTRANCE || openingPhase == OpeningPhase.DIALOGUE_ACTIVE) {
            VnCharacterStageLayer(
                bundle = actorBundle,
                side = activeStep.actorSide,
                alpha = actorAlpha.value,
                brightness = actorBrightness.value,
                offsetXDp = actorOffsetX.value,
                offsetYDp = actorOffsetY.value,
                squashX = actorSquashX.value,
                squashY = actorSquashY.value
            )
        }

        // 2. Lớp phủ nền tối chuyển sắc (gradient) ở đáy màn hình — chỉ hiện khi vào hội thoại
        if (dialogueAreaAlpha.value > 0.001f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.46f)
                    .graphicsLayer { alpha = dialogueAreaAlpha.value }
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.32f to Color(0x990A0603),
                            0.62f to Color(0xE00A0603),
                            1.0f to Color(0xFA060402)
                        )
                    )
            )

            // 3. Nội dung hội thoại (Tên nhân vật + Đường kẻ mờ dần sang phải + Lời thoại)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.84f)
                    .padding(bottom = 18.dp)
                    .graphicsLayer { alpha = dialogueAreaAlpha.value },
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (speakerDisplayName.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TbcOutlinedText(
                            text = speakerDisplayName,
                            fontSize = 20.sp,
                            fillColor = Color.White,
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 3.2.dp,
                            letterSpacing = 0.6.sp,
                            textAlign = TextAlign.Start
                        )

                        if (!activeStep.speakerSubtitle.isNullOrBlank()) {
                            Text(
                                text = activeStep.speakerSubtitle,
                                color = TbcPalette.GoldTop,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                    }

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
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .padding(end = 26.dp)
                ) {
                    Text(
                        text = displayedBoxText,
                        color = Color(0xFFFFF8E8),
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 24.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    val showChoicesNow = isStepFullyTyped && activeStep.choices.isNotEmpty() && !showNameInputDialog
                    if (openingPhase == OpeningPhase.DIALOGUE_ACTIVE &&
                        !isCurrentSegTyping &&
                        !showChoicesNow &&
                        !showNameInputDialog &&
                        !isFadingToBlack
                    ) {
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

        // 4. Thanh lựa chọn hiện phía trên vùng thoại (vd: [ không nhớ gì cả. ])
        val showChoices = openingPhase == OpeningPhase.DIALOGUE_ACTIVE &&
            isStepFullyTyped &&
            activeStep.choices.isNotEmpty() &&
            !showNameInputDialog
        AnimatedVisibility(
            visible = showChoices,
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
                activeStep.choices.forEach { choice ->
                    VnChoiceBarButton(
                        label = choice.label,
                        onClick = {
                            storyAudio.playStoryTapSfx()
                            if (stepIndex < script.steps.lastIndex) {
                                stepIndex += 1
                                segmentIndex = 0
                            } else {
                                finishScriptWithBlackout(skipped = false)
                            }
                        }
                    )
                }
            }
        }

        // 5. Thanh điều khiển góc trên (chỉ hiện rõ sau khi cửa mở xong)
        AnimatedVisibility(
            visible = openingPhase != OpeningPhase.DOOR_OPENING,
            enter = fadeIn(tween(400)),
            exit = fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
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
                            text = script.stageCode,
                            color = TbcPalette.Ink,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Text(
                        text = script.stageTitle,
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
                        label = if (isFastForward) "AUTO ON" else "AUTO",
                        onClick = {
                            storyAudio.playStoryTapSfx()
                            if (openingPhase != OpeningPhase.DIALOGUE_ACTIVE) {
                                skipIntroToDialogue()
                            }
                            isFastForward = !isFastForward
                        },
                        topColor = if (isFastForward) TbcPalette.GreenTop else TbcPalette.CreamTop,
                        botColor = if (isFastForward) TbcPalette.GreenBot else TbcPalette.CreamBot,
                        textColor = Color.White,
                        fontSize = 11.5.sp,
                        cornerRadius = 9.dp,
                        horizontalPadding = 14.dp,
                        modifier = Modifier.height(32.dp)
                    )

                    TbcComicActionButton(
                        label = "SKIP ⏭",
                        onClick = {
                            storyAudio.playStoryTapSfx()
                            finishScriptWithBlackout(skipped = true)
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

        // 6. Tiêu đề chương hiện giữa màn hình trước tiên: KHÔNG khung viền, mờ dần trái phải, hiện từ từ rồi tan biến dần
        AnimatedVisibility(
            visible = showCenterChapterTitle,
            enter = fadeIn(tween(durationMillis = 700, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = 650, easing = FastOutSlowInEasing)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color.Transparent,
                            0.22f to Color(0xB8160C05),
                            0.50f to Color(0xE0241308),
                            0.78f to Color(0xB8160C05),
                            1.0f to Color.Transparent
                        )
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                0.0f to Color.Transparent,
                                0.25f to TbcPalette.GoldMid.copy(alpha = 0.65f),
                                0.50f to TbcPalette.GoldTop,
                                0.75f to TbcPalette.GoldMid.copy(alpha = 0.65f),
                                1.0f to Color.Transparent
                            )
                        )
                )

                Column(
                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${script.chapterCode}  •  ${script.chapterTitle}",
                        color = TbcPalette.GoldTop,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.6.sp
                    )
                    TbcOutlinedText(
                        text = script.stageTitle,
                        fontSize = 21.sp,
                        fillColor = Color.White,
                        strokeWidthDp = 3.2.dp,
                        letterSpacing = 1.0.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                0.0f to Color.Transparent,
                                0.25f to TbcPalette.GoldMid.copy(alpha = 0.65f),
                                0.50f to TbcPalette.GoldTop,
                                0.75f to TbcPalette.GoldMid.copy(alpha = 0.65f),
                                1.0f to Color.Transparent
                            )
                        )
                )
            }
        }

        // 7. Hộp nhập tên nhân vật (mặc định Bahamut, tối đa 10 ký tự)
        AnimatedVisibility(
            visible = showNameInputDialog,
            enter = fadeIn(tween(200)) + scaleIn(tween(220), initialScale = 0.88f),
            exit = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.90f),
            modifier = Modifier.fillMaxSize()
        ) {
            VnNameInputOverlay(
                initialName = username,
                onConfirm = { enteredName ->
                    storyAudio.playStoryTapSfx()
                    val saved = StoryPlayerPrefs.setUsername(context, enteredName)
                    username = saved
                    nameInputCompletedForStep = stepIndex
                    showNameInputDialog = false
                    if (stepIndex < script.steps.lastIndex) {
                        stepIndex += 1
                        segmentIndex = 0
                    }
                }
            )
        }

        // 8. Màn hình tối dần khi kết thúc đoạn thoại
        if (blackoutAlpha.value > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = blackoutAlpha.value.coerceIn(0f, 1f)))
            )
        }
    }
}

@Composable
private fun VnCharacterStageLayer(
    bundle: UnitAnimBundle?,
    side: VnActorSide,
    alpha: Float,
    brightness: Float,
    offsetXDp: Float,
    offsetYDp: Float,
    squashX: Float,
    squashY: Float
) {
    if (bundle == null || alpha <= 0.005f) return

    val idleAnim = remember(bundle.key) {
        bundle.animations[AnimType.IDLE]
            ?: bundle.animations[AnimType.WALK]
            ?: bundle.animations.values.firstOrNull()
    }
    val metrics = remember(bundle.key) {
        UnitAnimRenderer.measureCanonicalMetrics(bundle)
    }
    val totalFrames = (idleAnim?.totalFrames ?: 1).coerceAtLeast(1)
    var currentFrame by remember(bundle.key) { mutableFloatStateOf(0f) }

    LaunchedEffect(bundle.key, idleAnim) {
        if (idleAnim == null) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val deltaSec = (now - lastNanos) / 1_000_000_000f
                    var next = currentFrame + deltaSec * 30f
                    if (next >= totalFrames) next %= totalFrames
                    currentFrame = next
                }
                lastNanos = now
            }
        }
    }

    val targetXFraction by animateFloatAsState(
        targetValue = if (side == VnActorSide.LEFT) 0.25f else 0.75f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
        label = "vnActorSideX"
    )
    val flipHorizontal = side == VnActorSide.LEFT
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }

    val clampedBrightness = brightness.coerceIn(0f, 1f)
    paint.colorFilter = if (clampedBrightness >= 0.995f) {
        null
    } else {
        val ch = (clampedBrightness * 255f).toInt().coerceIn(0, 255)
        LightingColorFilter(android.graphics.Color.rgb(ch, ch, ch), 0)
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                this.alpha = alpha.coerceIn(0f, 1f)
                translationX = offsetXDp.dp.toPx()
                translationY = offsetYDp.dp.toPx()
                scaleX = squashX
                scaleY = squashY
            }
    ) {
        val centerX = size.width * targetXFraction
        val body = metrics.bodyBounds
        val bw = body.width().coerceAtLeast(32f)
        val bh = body.height().coerceAtLeast(32f)

        val targetBodyHeight = size.height * 1.12f
        val maxBodyWidth = size.width * 0.64f
        val renderScale = min(targetBodyHeight / bh, maxBodyWidth / bw)
            .coerceIn(0.65f * density, 3.80f * density)

        val topScreenY = size.height * 0.06f
        val originX = if (flipHorizontal) {
            centerX + metrics.anchorOffsetX * renderScale
        } else {
            centerX - metrics.anchorOffsetX * renderScale
        }
        val originY = topScreenY - body.top * renderScale

        // Quầng sáng sau lưng nhân vật cũng sáng dần lên theo độ sáng của cô ấy
        val glowAlphaScale = clampedBrightness * alpha.coerceIn(0f, 1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x28FFB703).copy(alpha = 0.16f * glowAlphaScale),
                    Color(0x10FFB703).copy(alpha = 0.06f * glowAlphaScale),
                    Color.Transparent
                ),
                center = Offset(centerX, size.height * 0.44f),
                radius = size.height * 0.46f
            ),
            radius = size.height * 0.46f,
            center = Offset(centerX, size.height * 0.44f)
        )

        drawIntoCanvas { composeCanvas ->
            UnitAnimRenderer.drawUnitFrame(
                canvas = composeCanvas.nativeCanvas,
                bundle = bundle,
                anim = idleAnim,
                frame = currentFrame,
                originX = originX,
                originY = originY,
                renderScale = renderScale,
                flipHorizontal = flipHorizontal,
                paint = paint
            )
        }
    }
}

@Composable
private fun VnChoiceBarButton(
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
        label = "vnChoiceScale"
    )
    val shift by animateDpAsState(
        targetValue = if (pressed) 2.5.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "vnChoiceShift"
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

@Composable
private fun VnNameInputOverlay(
    initialName: String,
    onConfirm: (String) -> Unit
) {
    var fieldValue by remember {
        val init = initialName.take(StoryPlayerPrefs.MAX_USERNAME_LENGTH)
        mutableStateOf(TextFieldValue(text = init, selection = TextRange(init.length)))
    }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        delay(120L)
        runCatching { focusRequester.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(360.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(TbcPalette.WoodMid, TbcPalette.WoodDark)
                    )
                )
                .border(3.dp, TbcPalette.GoldMid, RoundedCornerShape(16.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TbcOutlinedText(
                text = "NHẬP TÊN CỦA BẠN",
                fontSize = 16.sp,
                fillColor = TbcPalette.GoldTop,
                strokeWidthDp = 3.dp
            )

            Text(
                text = "Tên này sẽ được dùng xuyên suốt toàn bộ các Arc về sau (tối đa 10 ký tự)",
                color = TbcPalette.CreamTop.copy(alpha = 0.9f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                lineHeight = 15.sp
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TbcPalette.CreamTop)
                    .border(2.5.dp, TbcPalette.Ink, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                BasicTextField(
                    value = fieldValue,
                    onValueChange = { next ->
                        val trimmed = next.text.take(StoryPlayerPrefs.MAX_USERNAME_LENGTH)
                        fieldValue = next.copy(
                            text = trimmed,
                            selection = TextRange(
                                next.selection.start.coerceAtMost(trimmed.length),
                                next.selection.end.coerceAtMost(trimmed.length)
                            )
                        )
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = TbcPalette.Ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black
                    ),
                    cursorBrush = SolidColor(TbcPalette.OrangeHot),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            onConfirm(fieldValue.text)
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                )

                Text(
                    text = "${fieldValue.text.length}/${StoryPlayerPrefs.MAX_USERNAME_LENGTH}",
                    color = TbcPalette.WoodMid,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            TbcComicActionButton(
                label = "XÁC NHẬN",
                onClick = {
                    focusManager.clearFocus()
                    onConfirm(fieldValue.text)
                },
                topColor = TbcPalette.GoldTop,
                botColor = TbcPalette.OrangeHot,
                textColor = Color.White,
                fontSize = 14.sp,
                cornerRadius = 11.dp,
                horizontalPadding = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
            )
        }
    }
}
