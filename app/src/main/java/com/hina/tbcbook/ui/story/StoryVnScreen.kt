package com.hina.tbcbook.ui.story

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
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import com.hina.tbcbook.ui.lobby.LobbyMediaManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

@Composable
fun StoryVnScreen(
    script: StoryVnScript,
    catGroups: List<CatGroup>,
    animLoader: AnimPackLoader?,
    onFinishVn: (skipped: Boolean) -> Unit,
    onExitToChapterList: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var username by remember { mutableStateOf(StoryPlayerPrefs.getUsername(context)) }
    var stepIndex by remember { mutableIntStateOf(0) }
    var segmentIndex by remember { mutableIntStateOf(0) }
    var revealedCharsInCurrentSeg by remember { mutableIntStateOf(0) }
    var isFastForward by remember { mutableStateOf(false) }

    var showNameInputDialog by remember { mutableStateOf(false) }
    var nameInputCompletedForStep by remember { mutableIntStateOf(-1) }
    var isFadingToBlack by remember { mutableStateOf(false) }
    var showChapterBanner by remember { mutableStateOf(true) }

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

    // Ghép các đoạn text đã mở trong cùng một hộp thoại
    val displayedBoxText = remember(resolvedSegments, safeSegIdx, revealedCharsInCurrentSeg) {
        buildString {
            for (i in 0 until safeSegIdx) {
                append(resolvedSegments[i].text)
            }
            val cur = resolvedSegments.getOrNull(safeSegIdx)?.text.orEmpty()
            append(cur.take(revealedCharsInCurrentSeg.coerceIn(0, cur.length)))
        }
    }

    // Nạp bundle animation của nhân vật đang xuất hiện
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

    // Lấy tên nhân vật hiển thị trên bảng tên hộp thoại
    val speakerDisplayName = remember(activeStep.speakerCatId, activeStep.speakerFormIndex, activeStep.speakerNameOverride, catGroups) {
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
                form?.name ?: String.format("Unit #%03d", catId)
            }
        }
    }

    // Hoạt ảnh chuyển động nhân vật (Rung 1 lần, Nhảy 2 cái, Xuất hiện mượt)
    val actorAlpha = remember { Animatable(0f) }
    val actorOffsetX = remember { Animatable(0f) }
    val actorOffsetY = remember { Animatable(0f) }
    val actorSquashX = remember { Animatable(1f) }
    val actorSquashY = remember { Animatable(1f) }

    // Màn che tối dần khi kết thúc thoại
    val blackoutAlpha = remember { Animatable(0f) }

    // Hiệu ứng mở đầu: hiện tiêu đề chương sau khi cửa mở ra
    LaunchedEffect(script.stageCode) {
        showChapterBanner = true
        delay(1750L)
        showChapterBanner = false
    }

    // Hiệu ứng xuất hiện nhân vật mượt mà
    LaunchedEffect(activeStep.speakerCatId, activeStep.hideActor) {
        if (activeStep.hideActor || activeStep.speakerCatId == null) {
            actorAlpha.animateTo(0f, tween(220))
        } else if (actorAlpha.value < 0.99f) {
            actorOffsetX.snapTo(if (activeStep.actorSide == VnActorSide.LEFT) -28f else 28f)
            launch { actorOffsetX.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) }
            actorAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
    }

    // Hàm kích hoạt diễn xuất của nhân vật
    fun triggerActorMotion(motion: VnActorMotion) {
        when (motion) {
            VnActorMotion.NONE -> Unit
            VnActorMotion.SHAKE_ONCE -> {
                scope.launch {
                    actorOffsetX.stop()
                    // Rung qua lại 1 lần nhanh rồi trở về vị trí cân bằng
                    actorOffsetX.animateTo(-15f, tween(45, easing = FastOutSlowInEasing))
                    actorOffsetX.animateTo(15f, tween(55, easing = FastOutSlowInEasing))
                    actorOffsetX.animateTo(-6f, tween(45, easing = FastOutSlowInEasing))
                    actorOffsetX.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessHigh))
                }
            }
            VnActorMotion.DOUBLE_HOP -> {
                scope.launch {
                    actorOffsetY.stop()
                    actorSquashX.stop()
                    actorSquashY.stop()
                    repeat(2) {
                        // Nhún nhẹ lấy đà
                        launch { actorSquashX.animateTo(1.06f, tween(55)) }
                        actorSquashY.animateTo(0.93f, tween(55))
                        // Bật nhảy lên
                        launch { actorSquashX.animateTo(0.96f, tween(110)) }
                        launch { actorSquashY.animateTo(1.05f, tween(110)) }
                        actorOffsetY.animateTo(-34f, tween(135, easing = FastOutSlowInEasing))
                        // Tiếp đất
                        actorOffsetY.animateTo(0f, tween(125, easing = FastOutSlowInEasing))
                        launch { actorSquashX.animateTo(1.05f, tween(50)) }
                        actorSquashY.animateTo(0.94f, tween(50))
                        launch { actorSquashX.animateTo(1f, tween(70)) }
                        actorSquashY.animateTo(1f, tween(70))
                        delay(45L)
                    }
                }
            }
        }
    }

    // Chạy chữ từng ký tự (Typewriter) + kích hoạt motion của từng segment
    LaunchedEffect(stepIndex, safeSegIdx, username) {
        revealedCharsInCurrentSeg = 0
        triggerActorMotion(currentSeg.motionOnStart)

        val fullLen = currentSeg.text.length
        while (revealedCharsInCurrentSeg < fullLen) {
            val charDelay = if (isFastForward) 6L else 24L
            delay(charDelay)
            val stepChars = if (isFastForward) 3 else 1
            revealedCharsInCurrentSeg = (revealedCharsInCurrentSeg + stepChars).coerceAtMost(fullLen)
        }
    }

    // Mở hộp nhập tên sau khi câu hỏi tên chạy xong
    LaunchedEffect(stepIndex, isStepFullyTyped) {
        if (activeStep.requestNameInputAfter && isStepFullyTyped && nameInputCompletedForStep != stepIndex) {
            delay(260L)
            isFastForward = false
            showNameInputDialog = true
        }
    }

    // Tua nhanh tự động khi bật nút TUA NHANH (dừng lại ở các điểm nhập tên / lựa chọn / cuối truyện)
    LaunchedEffect(isFastForward, stepIndex, safeSegIdx, isCurrentSegTyping, showNameInputDialog) {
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

    // Kết thúc VN: tối dần màn hình
    fun finishScriptWithBlackout(skipped: Boolean) {
        if (isFadingToBlack) return
        isFadingToBlack = true
        isFastForward = false
        scope.launch {
            blackoutAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing)
            )
            delay(1100L)
            onFinishVn(skipped)
        }
    }

    // Xử lý nhấn vào vùng thoại / màn hình
    fun handleAdvanceTap() {
        if (showNameInputDialog || isFadingToBlack) return
        LobbyMediaManager.playButtonClick(context)

        // 1. Nếu chữ đang chạy -> hiện ngay toàn bộ đoạn hiện tại
        if (isCurrentSegTyping) {
            revealedCharsInCurrentSeg = currentSeg.text.length
            return
        }

        // 2. Nếu đang chờ nhập tên -> mở hộp nhập tên
        if (activeStep.requestNameInputAfter && nameInputCompletedForStep != stepIndex) {
            showNameInputDialog = true
            return
        }

        // 3. Nếu còn đoạn *click* tiếp theo trong cùng hộp thoại -> chạy tiếp đoạn sau
        if (!isLastSegOfStep) {
            segmentIndex = safeSegIdx + 1
            return
        }

        // 4. Nếu hộp thoại có nút lựa chọn -> chờ người chơi bấm nút lựa chọn
        if (activeStep.choices.isNotEmpty()) {
            return
        }

        // 5. Chuyển sang hộp thoại kế tiếp hoặc kết thúc tối màn hình
        if (stepIndex < script.steps.lastIndex) {
            stepIndex += 1
            segmentIndex = 0
        } else {
            finishScriptWithBlackout(skipped = false)
        }
    }

    BackHandler(enabled = true) {
        if (!isFadingToBlack) {
            LobbyMediaManager.playButtonClick(context)
            onExitToChapterList()
        }
    }

    val density = LocalDensity.current
    val namePlateSkewPx = with(density) { 10.dp.toPx() }
    val namePlateShape = remember(namePlateSkewPx) { tbcSlantedShape(namePlateSkewPx) }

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
        // 1. Sân khấu nhân vật (Trái hoặc Phải màn hình, chạy Idle animation)
        VnCharacterStageLayer(
            bundle = actorBundle,
            side = activeStep.actorSide,
            alpha = actorAlpha.value,
            offsetXDp = actorOffsetX.value,
            offsetYDp = actorOffsetY.value,
            squashX = actorSquashX.value,
            squashY = actorSquashY.value
        )

        // 2. Thanh điều khiển góc trên (Tên chương bên trái, TUA NHANH & SKIP bên phải)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Nhãn chương góc trên trái
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(TbcPalette.WoodDark.copy(alpha = 0.88f))
                    .border(2.dp, TbcPalette.GoldMid.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(TbcPalette.GoldMid)
                        .border(1.4.dp, TbcPalette.Ink, RoundedCornerShape(5.dp))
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
                    color = TbcPalette.CreamTop,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Cụm nút Tua nhanh + SKIP bên phải
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TbcComicActionButton(
                    label = if (isFastForward) "ĐANG TUA ▶▶" else "TUA NHANH ▶▶",
                    onClick = { isFastForward = !isFastForward },
                    topColor = if (isFastForward) TbcPalette.GreenTop else TbcPalette.CreamTop,
                    botColor = if (isFastForward) TbcPalette.GreenBot else TbcPalette.CreamBot,
                    textColor = if (isFastForward) Color.White else TbcPalette.Ink,
                    fontSize = 11.sp,
                    cornerRadius = 10.dp,
                    horizontalPadding = 12.dp,
                    modifier = Modifier.height(34.dp)
                )

                TbcComicActionButton(
                    label = "SKIP ⏭",
                    onClick = {
                        finishScriptWithBlackout(skipped = true)
                    },
                    topColor = TbcPalette.GoldTop,
                    botColor = TbcPalette.OrangeHot,
                    textColor = Color.White,
                    fontSize = 11.5.sp,
                    cornerRadius = 10.dp,
                    horizontalPadding = 14.dp,
                    modifier = Modifier.height(34.dp)
                )
            }
        }

        // 3. Banner tiêu đề chương hiện lên khi mở cửa vào màn
        AnimatedVisibility(
            visible = showChapterBanner,
            enter = fadeIn(tween(360)) + slideInVertically(tween(360)) { -it / 3 },
            exit = fadeOut(tween(450)) + slideOutVertically(tween(420)) { -it / 4 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp)
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xCC1A0F07),
                                Color(0xF03A2010),
                                Color(0xCC1A0F07)
                            )
                        )
                    )
                    .border(2.5.dp, TbcPalette.GoldMid, RoundedCornerShape(14.dp))
                    .padding(horizontal = 28.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "${script.chapterCode} • ${script.chapterTitle}",
                    color = TbcPalette.GoldTop,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp
                )
                TbcOutlinedText(
                    text = script.stageTitle,
                    fontSize = 18.sp,
                    fillColor = Color.White,
                    strokeWidthDp = 3.2.dp,
                    letterSpacing = 0.8.sp
                )
            }
        }

        // 4. Thanh lựa chọn hiện phía trên hộp thoại (ví dụ: [ không nhớ gì cả. ])
        val showChoices = isStepFullyTyped && activeStep.choices.isNotEmpty() && !showNameInputDialog
        AnimatedVisibility(
            visible = showChoices,
            enter = fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 2 },
            exit = fadeOut(tween(160)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 144.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(0.68f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                activeStep.choices.forEach { choice ->
                    VnChoiceBarButton(
                        label = choice.label,
                        onClick = {
                            LobbyMediaManager.playButtonClick(context)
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

        // 5. Hộp thoại Visual Novel tông màu The Battle Cats ở dưới màn hình
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.92f)
                .padding(bottom = 12.dp)
        ) {
            // Khung hộp thoại chính
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 15.dp)
            ) {
                // Bóng đổ mực đen
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .offset(x = 3.dp, y = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(TbcPalette.Ink)
                )

                // Viền gỗ + nền kem truyện tranh
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(106.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(TbcPalette.WoodMid, TbcPalette.WoodDark)
                            )
                        )
                        .border(2.8.dp, TbcPalette.GoldMid, RoundedCornerShape(14.dp))
                        .padding(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(TbcPalette.CreamTop, TbcPalette.CreamMid)
                                )
                            )
                            .border(2.dp, TbcPalette.Ink, RoundedCornerShape(10.dp))
                            .padding(start = 18.dp, end = 34.dp, top = 16.dp, bottom = 10.dp)
                    ) {
                        Text(
                            text = displayedBoxText,
                            color = TbcPalette.Ink,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 22.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Mũi tên báo hiệu chạm để tiếp tục
                        if (!isCurrentSegTyping && !showChoices && !showNameInputDialog && !isFadingToBlack) {
                            Text(
                                text = "▼",
                                color = TbcPalette.OrangeHot,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 18.dp, y = arrowBounce.dp)
                            )
                        }
                    }
                }
            }

            // Bảng tên nhân vật góc trên trái hộp thoại
            if (speakerDisplayName.isNotBlank()) {
                Box(
                    modifier = Modifier.padding(start = 18.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .offset(x = 2.dp, y = 2.5.dp)
                            .clip(namePlateShape)
                            .background(TbcPalette.Ink)
                    )
                    Box(
                        modifier = Modifier
                            .clip(namePlateShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(TbcPalette.GoldTop, TbcPalette.GoldMid, TbcPalette.GoldBot)
                                )
                            )
                            .border(2.4.dp, TbcPalette.Ink, namePlateShape)
                            .padding(horizontal = 18.dp, vertical = 4.dp)
                    ) {
                        TbcOutlinedText(
                            text = speakerDisplayName,
                            fontSize = 13.sp,
                            fillColor = Color.White,
                            strokeWidthDp = 2.8.dp
                        )
                    }
                }
            }
        }

        // 6. Hộp nhập tên nhân vật (mặc định Bahamut, tối đa 10 ký tự)
        AnimatedVisibility(
            visible = showNameInputDialog,
            enter = fadeIn(tween(200)) + scaleIn(tween(220), initialScale = 0.88f),
            exit = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.90f),
            modifier = Modifier.fillMaxSize()
        ) {
            VnNameInputOverlay(
                initialName = username,
                onConfirm = { enteredName ->
                    LobbyMediaManager.playButtonClick(context)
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

        // 7. Màn hình tối dần lại khi kết thúc đoạn thoại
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
    offsetXDp: Float,
    offsetYDp: Float,
    squashX: Float,
    squashY: Float
) {
    if (bundle == null || alpha <= 0.01f) return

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
    // Spritesheet gốc TBC quay mặt sang trái -> đứng bên trái thì lật ngang để nhìn vào giữa màn hình
    val flipHorizontal = side == VnActorSide.LEFT
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }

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
        val groundY = size.height - 96.dp.toPx()
        val availableH = (groundY - 46.dp.toPx()).coerceAtLeast(120f)
        val availableW = size.width * 0.44f

        val body = metrics.bodyBounds
        val bw = body.width().coerceAtLeast(32f)
        val bh = body.height().coerceAtLeast(32f)

        val renderScale = min(availableW / bw, (availableH * 0.88f) / bh)
            .coerceIn(0.28f * density, 1.55f * density)

        val originX = if (flipHorizontal) {
            centerX + metrics.anchorOffsetX * renderScale
        } else {
            centerX - metrics.anchorOffsetX * renderScale
        }
        val originY = groundY - metrics.footOffsetY * renderScale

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

            // Ô nhập liệu phong cách giấy kem viền mực đen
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
