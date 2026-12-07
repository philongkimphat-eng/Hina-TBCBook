package com.hina.tbcbook.ui.battle

import android.content.Context
import android.graphics.BitmapFactory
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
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
import com.hina.tbcbook.core.assets.IconPackLoader
import com.hina.tbcbook.core.assets.WikiIconLoader
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.ui.components.BattleDoorController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min

private data class DuelMatchupState(
    val p1Cat: CatGroup,
    val p1FormIdx: Int,
    val p2Cat: CatGroup,
    val p2FormIdx: Int
)

private enum class CatSolosMode(
    val title: String,
    val subtitle: String,
    val badgeText: String,
    val isReady: Boolean
) {
    DUEL_1V1(
        title = "Đấu 1v1",
        subtitle = "Solo trực diện giữa 2 con mèo",
        badgeText = "SẴN SÀNG",
        isReady = true
    ),
    STAGE_TIER(
        title = "Đấu theo cấp",
        subtitle = "Vượt chuỗi ải theo từng bậc khó",
        badgeText = "SẮP MỞ",
        isReady = false
    ),
    RANKED(
        title = "Đấu xếp hạng",
        subtitle = "Leo hạng & chấm điểm sức mạnh",
        badgeText = "SẮP MỞ",
        isReady = false
    )
}

private val SOLOS_INK = Color(0xFF1A0F07)
private val SOLOS_GOLD_TOP = Color(0xFFFFE75A)
private val SOLOS_GOLD_MID = Color(0xFFFFB703)
private val SOLOS_GOLD_BOT = Color(0xFFF07C00)
private val SOLOS_ORANGE_HOT = Color(0xFFFF5E00)
private val SOLOS_WOOD_DARK = Color(0xFF2D180B)
private val SOLOS_WOOD_MID = Color(0xFF4B2A15)
private val SOLOS_CREAM_TOP = Color(0xFFFFF8DC)
private val SOLOS_CREAM_BOT = Color(0xFFEBD394)

private fun solosSlantedShape(skewPx: Float): Shape = GenericShape { size, _ ->
    val s = skewPx.coerceIn(0f, size.width * 0.18f)
    moveTo(s, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - s, size.height)
    lineTo(0f, size.height)
    close()
}

private fun solosCardShape(skewPx: Float, radiusPx: Float): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val s = skewPx.coerceIn(0f, w * 0.10f)
    val r = radiusPx.coerceIn(0f, min(w, h) * 0.2f)

    moveTo(s + r, 0f)
    lineTo(w - r, 0f)
    quadraticTo(w, 0f, w - (s / h) * r, r)
    lineTo(w - s + (s / h) * r, h - r)
    quadraticTo(w - s, h, w - s - r, h)
    lineTo(r, h)
    quadraticTo(0f, h, (s / h) * r, h - r)
    lineTo(s - (s / h) * r, r)
    quadraticTo(s, 0f, s + r, 0f)
    close()
}

private fun loadCatSolosPreviewBitmap(context: Context): ImageBitmap? {
    val folders = listOf("battle/cat_solos/", "battle/", "cat_solos/", "solos/", "", "images/")
    val baseNames = listOf(
        "cat_solos_1v1",
        "solos_1v1",
        "1v1",
        "cat_solos_preview",
        "cat_solos_banner",
        "solo_1v1",
        "cat_solos"
    )
    val exts = listOf(".png", ".jpg", ".jpeg", ".webp")
    for (folder in folders) {
        for (name in baseNames) {
            for (ext in exts) {
                val path = "$folder$name$ext"
                try {
                    context.assets.open(path).use { stream ->
                        val bmp = BitmapFactory.decodeStream(stream)
                        if (bmp != null) return bmp.asImageBitmap()
                    }
                } catch (_: Exception) {
                }
            }
        }
    }
    return null
}

@Composable
fun CatSolosScreen(
    catGroups: List<CatGroup>,
    animLoader: AnimPackLoader?,
    iconLoader: IconPackLoader?,
    wikiIconLoader: WikiIconLoader?,
    doorController: BattleDoorController,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    var inDuelSelect by remember { mutableStateOf(false) }
    var activeMatchup by remember { mutableStateOf<DuelMatchupState?>(null) }

    val matchup = activeMatchup
    if (matchup != null) {
        CatSolosDuelArenaScreen(
            p1Cat = matchup.p1Cat,
            p1FormIdx = matchup.p1FormIdx,
            p2Cat = matchup.p2Cat,
            p2FormIdx = matchup.p2FormIdx,
            animLoader = animLoader,
            isDoorTransitioning = doorController.isTransitioning,
            isMuted = isMuted,
            onToggleMute = onToggleMute,
            onBackToPick = {
                doorController.navigate {
                    activeMatchup = null
                }
            },
            onHome = onHome
        )
        return
    }

    if (inDuelSelect) {
        CatSolosDuelSelectScreen(
            catGroups = catGroups,
            animLoader = animLoader,
            iconLoader = iconLoader,
            wikiIconLoader = wikiIconLoader,
            isMuted = isMuted,
            onToggleMute = onToggleMute,
            onStartBattle = { p1Cat, p1FormIdx, p2Cat, p2FormIdx ->
                doorController.navigate {
                    activeMatchup = DuelMatchupState(
                        p1Cat = p1Cat,
                        p1FormIdx = p1FormIdx,
                        p2Cat = p2Cat,
                        p2FormIdx = p2FormIdx
                    )
                }
            },
            onBack = {
                doorController.navigate {
                    inDuelSelect = false
                }
            },
            onHome = onHome
        )
        return
    }

    val context = LocalContext.current
    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var selectedMode by remember { mutableStateOf(CatSolosMode.DUEL_1V1) }
    var toastText by remember { mutableStateOf<String?>(null) }

    val headerEnter = remember { Animatable(0f) }
    val modeEnters = remember { List(3) { Animatable(0f) } }
    val previewEnter = remember { Animatable(0f) }
    val startEnter = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        previewBitmap = withContext(Dispatchers.IO) {
            loadCatSolosPreviewBitmap(context)
        }
    }

    LaunchedEffect(Unit) {
        delay(180L)
        launch {
            headerEnter.animateTo(
                1f,
                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
            )
        }
        modeEnters.forEachIndexed { idx, anim ->
            launch {
                delay(50L + idx * 75L)
                anim.animateTo(
                    1f,
                    spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow)
                )
            }
        }
        launch {
            delay(110L)
            previewEnter.animateTo(
                1f,
                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
            )
        }
        launch {
            delay(220L)
            startEnter.animateTo(
                1f,
                spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    LaunchedEffect(toastText) {
        if (toastText != null) {
            delay(1700L)
            toastText = null
        }
    }

    val density = LocalDensity.current
    val slideLeftPx = with(density) { 260.dp.toPx() }
    val slideRightPx = with(density) { 300.dp.toPx() }
    val slideBottomPx = with(density) { 90.dp.toPx() }
    val slideTopPx = with(density) { 46.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF472814),
                        Color(0xFF281509),
                        Color(0xFF140904)
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stripeW = 34.dp.toPx()
            val gap = 68.dp.toPx()
            var x = -size.height
            while (x < size.width + size.height) {
                val p = Path().apply {
                    moveTo(x, 0f)
                    lineTo(x + stripeW, 0f)
                    lineTo(x + stripeW - size.height * 0.55f, size.height)
                    lineTo(x - size.height * 0.55f, size.height)
                    close()
                }
                drawPath(p, color = Color(0x0DFFD54F))
                x += gap
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            val hVal = headerEnter.value
            CatSolosTopBar(
                isMuted = isMuted,
                onToggleMute = onToggleMute,
                onBack = onBack,
                onHome = onHome,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .graphicsLayer {
                        translationY = -(1f - hVal) * slideTopPx
                        alpha = hVal.coerceIn(0f, 1f)
                    }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.36f)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                ) {
                    val modes = CatSolosMode.entries
                    modes.forEachIndexed { idx, mode ->
                        val p = modeEnters[idx].value
                        CatSolosModeButton(
                            mode = mode,
                            selected = selectedMode == mode,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .graphicsLayer {
                                    translationX = -(1f - p) * slideLeftPx
                                    alpha = (p * 1.3f).coerceIn(0f, 1f)
                                },
                            onClick = {
                                if (mode.isReady) {
                                    selectedMode = mode
                                } else {
                                    toastText = "${mode.title} — Sắp mở khóa ở phần tiếp theo!"
                                }
                            }
                        )
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(0.64f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    val startBtnHeight = 52.dp
                    val verticalGap = 10.dp
                    val maxCardHeight = (maxHeight - startBtnHeight - verticalGap).coerceAtLeast(100.dp)
                    val idealWidthFromHeight = maxCardHeight * (16f / 9f)
                    val showcaseWidth = minOf(maxWidth, idealWidthFromHeight)

                    val pPrev = previewEnter.value
                    val pStart = startEnter.value

                    Column(
                        modifier = Modifier.width(showcaseWidth),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(verticalGap)
                    ) {
                        CatSolosPreviewScreen16x9(
                            mode = selectedMode,
                            bitmap = previewBitmap,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .graphicsLayer {
                                    translationX = (1f - pPrev) * slideRightPx
                                    alpha = (pPrev * 1.3f).coerceIn(0f, 1f)
                                    scaleX = 0.94f + 0.06f * pPrev
                                    scaleY = 0.94f + 0.06f * pPrev
                                }
                        )

                        CatSolosStartButton(
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .height(startBtnHeight)
                                .graphicsLayer {
                                    translationY = (1f - pStart) * slideBottomPx
                                    alpha = (pStart * 1.3f).coerceIn(0f, 1f)
                                },
                            onClick = {
                                if (selectedMode == CatSolosMode.DUEL_1V1) {
                                    doorController.navigate {
                                        inDuelSelect = true
                                    }
                                } else {
                                    toastText = "${selectedMode.title} — Sắp mở khóa!"
                                }
                            }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = toastText != null,
            enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { -it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 54.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(SOLOS_WOOD_DARK.copy(alpha = 0.95f))
                    .border(2.5.dp, SOLOS_GOLD_MID, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                SolosOutlinedText(
                    text = toastText.orEmpty(),
                    fontSize = 12.sp,
                    fillColor = SOLOS_GOLD_TOP,
                    strokeWidthDp = 2.4.dp
                )
            }
        }
    }
}

@Composable
private fun CatSolosTopBar(
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val skewPx = with(LocalDensity.current) { 10.dp.toPx() }
    val ribbonShape = remember(skewPx) { solosSlantedShape(skewPx) }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SolosSmallActionButton(
                label = "QUAY LẠI",
                bgTop = SOLOS_CREAM_TOP,
                bgBot = SOLOS_CREAM_BOT,
                textColor = SOLOS_INK,
                useOutlineText = false,
                onClick = onBack
            )

            Box {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .offset(x = 2.5.dp, y = 3.dp)
                        .clip(ribbonShape)
                        .background(SOLOS_INK)
                )
                Row(
                    modifier = Modifier
                        .clip(ribbonShape)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(SOLOS_GOLD_TOP, SOLOS_GOLD_MID, SOLOS_GOLD_BOT)
                            )
                        )
                        .border(2.5.dp, SOLOS_INK, ribbonShape)
                        .padding(horizontal = 18.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Canvas(modifier = Modifier.size(18.dp)) {
                        drawSolosFlagIcon(SOLOS_INK, SOLOS_ORANGE_HOT)
                    }
                    SolosOutlinedText(
                        text = "CAT SOLOS",
                        fontSize = 15.sp,
                        fillColor = Color.White,
                        strokeWidthDp = 3.2.dp,
                        letterSpacing = 0.8.sp
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SolosSmallActionButton(
                label = if (isMuted) "TẮT NHẠC" else "NHẠC",
                bgTop = if (isMuted) Color(0xFFB0BEC5) else Color(0xFF81D4FA),
                bgBot = if (isMuted) Color(0xFF546E7A) else Color(0xFF0288D1),
                textColor = Color.White,
                useOutlineText = true,
                onClick = onToggleMute
            )
            SolosSmallActionButton(
                label = "SẢNH",
                bgTop = Color(0xFFFF8A65),
                bgBot = Color(0xFFD84315),
                textColor = Color.White,
                useOutlineText = true,
                onClick = onHome
            )
        }
    }
}

@Composable
private fun SolosSmallActionButton(
    label: String,
    bgTop: Color,
    bgBot: Color,
    textColor: Color,
    useOutlineText: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessHigh),
        label = "solosTopBtn"
    )
    val shift by animateDpAsState(
        targetValue = if (pressed) 2.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "solosTopShift"
    )

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 2.dp, y = 2.5.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SOLOS_INK)
        )
        Box(
            modifier = Modifier
                .height(36.dp)
                .offset(x = shift, y = shift)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.verticalGradient(colors = listOf(bgTop, bgBot)))
                .border(2.4.dp, SOLOS_INK, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            if (useOutlineText) {
                SolosOutlinedText(
                    text = label,
                    fontSize = 11.sp,
                    fillColor = textColor,
                    strokeWidthDp = 2.5.dp
                )
            } else {
                Text(
                    text = label,
                    color = textColor,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CatSolosModeButton(
    mode: CatSolosMode,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    val skewPx = with(density) { 8.dp.toPx() }
    val radiusPx = with(density) { 10.dp.toPx() }
    val shape = remember(skewPx, radiusPx) { solosCardShape(skewPx, radiusPx) }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scope = rememberCoroutineScope()
    val flashAnim = remember { Animatable(0f) }

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessHigh),
        label = "modeBtnScale"
    )
    val pressShift by animateDpAsState(
        targetValue = if (pressed) 2.5.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "modeBtnShift"
    )

    val highlight = maxOf(if (pressed) 1f else 0f, flashAnim.value)
    val borderColor = when {
        highlight > 0.05f -> lerp(SOLOS_INK, Color.White, highlight)
        selected -> SOLOS_GOLD_TOP
        else -> SOLOS_INK
    }
    val borderWidth = if (selected) 3.dp else 2.4.dp

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale * (1f - 0.025f * flashAnim.value)
                scaleY = pressScale * (1f - 0.025f * flashAnim.value)
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    scope.launch {
                        flashAnim.snapTo(1f)
                        flashAnim.animateTo(0f, tween(200, easing = FastOutSlowInEasing))
                    }
                    onClick()
                }
            )
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 3.dp, y = 4.dp)
                .clip(shape)
                .background(SOLOS_INK)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = pressShift, y = pressShift)
                .clip(shape)
                .background(
                    if (selected) {
                        Brush.verticalGradient(
                            colors = listOf(SOLOS_GOLD_TOP, SOLOS_GOLD_MID, SOLOS_GOLD_BOT)
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(SOLOS_WOOD_MID, SOLOS_WOOD_DARK)
                        )
                    }
                )
                .border(borderWidth, borderColor, shape)
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            if (highlight > 0.01f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.White.copy(alpha = 0.25f * highlight))
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) SOLOS_WOOD_DARK else Color(0x661A0F07))
                            .border(
                                2.dp,
                                if (selected) SOLOS_INK else SOLOS_GOLD_MID.copy(alpha = 0.45f),
                                RoundedCornerShape(8.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(18.dp)) {
                            drawSolosModeGlyph(
                                mode = mode,
                                color = if (selected) SOLOS_GOLD_TOP else SOLOS_CREAM_BOT
                            )
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (selected) {
                                SolosOutlinedText(
                                    text = mode.title,
                                    fontSize = 14.sp,
                                    fillColor = Color.White,
                                    strokeWidthDp = 2.8.dp,
                                    textAlign = TextAlign.Start
                                )
                            } else {
                                Text(
                                    text = mode.title,
                                    color = SOLOS_CREAM_TOP,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Text(
                            text = mode.subtitle,
                            color = if (selected) Color(0xFF2B1406) else SOLOS_CREAM_BOT.copy(alpha = 0.78f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (selected) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(SOLOS_WOOD_DARK)
                            .border(1.5.dp, SOLOS_INK, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "▶",
                            color = SOLOS_GOLD_TOP,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x881A0F07))
                            .border(1.dp, SOLOS_GOLD_MID.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = mode.badgeText,
                            color = SOLOS_GOLD_MID.copy(alpha = 0.85f),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatSolosPreviewScreen16x9(
    mode: CatSolosMode,
    bitmap: ImageBitmap?,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "previewSheen")
    val sheenPos by infinite.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, delayMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "previewSheenPos"
    )

    val frameShape = RoundedCornerShape(14.dp)

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 4.dp, y = 5.dp)
                .clip(frameShape)
                .background(SOLOS_INK)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(frameShape)
                .background(SOLOS_WOOD_DARK)
                .border(3.dp, SOLOS_GOLD_MID, frameShape)
                .padding(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF160C06))
                    .border(2.dp, SOLOS_INK, RoundedCornerShape(10.dp))
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = mode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF3E2412),
                                        Color(0xFF241308),
                                        Color(0xFF140904)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SolosOutlinedText(
                                text = "1V1 SOLO ARENA",
                                fontSize = 18.sp,
                                fillColor = SOLOS_GOLD_TOP,
                                strokeWidthDp = 3.dp
                            )
                            Text(
                                text = "assets/battle/cat_solos_1v1.png (16:9)",
                                color = SOLOS_CREAM_BOT.copy(alpha = 0.8f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.34f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xCC120803))
                            )
                        )
                )

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val bandW = size.width * 0.16f
                    val startX = size.width * sheenPos
                    val sheenPath = Path().apply {
                        moveTo(startX, 0f)
                        lineTo(startX + bandW, 0f)
                        lineTo(startX + bandW - size.height * 0.35f, size.height)
                        lineTo(startX - size.height * 0.35f, size.height)
                        close()
                    }
                    drawPath(sheenPath, color = Color(0x1EFFFFFF))
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SOLOS_WOOD_DARK.copy(alpha = 0.90f))
                        .border(1.8.dp, SOLOS_GOLD_MID, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF69F0AE))
                    )
                    Text(
                        text = "CHẾ ĐỘ: ${mode.title.uppercase()}",
                        color = SOLOS_GOLD_TOP,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic
                    )
                }

                Text(
                    text = mode.subtitle,
                    color = SOLOS_CREAM_TOP,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun CatSolosStartButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val skewPx = with(LocalDensity.current) { 14.dp.toPx() }
    val shape = remember(skewPx) { solosSlantedShape(skewPx) }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scope = rememberCoroutineScope()
    val tapFlash = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "solosStartAnim")
    val pulseScale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.028f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "solosStartPulse"
    )
    val sheenPos by infinite.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, delayMillis = 800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "solosStartSheen"
    )

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else pulseScale,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessHigh),
        label = "solosStartPressScale"
    )
    val pressShift by animateDpAsState(
        targetValue = if (pressed) 3.5.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "solosStartShift"
    )

    val highlight = maxOf(if (pressed) 1f else 0f, tapFlash.value)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    scope.launch {
                        tapFlash.snapTo(1f)
                        tapFlash.animateTo(0f, tween(200, easing = FastOutSlowInEasing))
                    }
                    onClick()
                }
            )
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 3.5.dp, y = 4.5.dp)
                .clip(shape)
                .background(SOLOS_INK)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = pressShift, y = pressShift)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(SOLOS_GOLD_TOP, Color(0xFFFF9800), SOLOS_ORANGE_HOT)
                    )
                )
                .border(3.2.dp, lerp(SOLOS_INK, Color.White, highlight * 0.75f), shape)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dotColor = Color(0x30B71C1C)
                val step = 8.dp.toPx()
                for (row in 0..2) {
                    for (col in 0..5) {
                        val cx = 18.dp.toPx() + col * step
                        val cy = size.height - 7.dp.toPx() - row * step * 0.8f
                        val r = (3.0f - col * 0.35f).coerceAtLeast(0.8f).dp.toPx()
                        drawCircle(dotColor, radius = r, center = Offset(cx, cy))
                    }
                }

                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0x66FFFFFF), Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.44f
                    )
                )

                val bandW = size.width * 0.22f
                val startX = size.width * sheenPos
                val sheenPath = Path().apply {
                    moveTo(startX, 0f)
                    lineTo(startX + bandW, 0f)
                    lineTo(startX + bandW - 20.dp.toPx(), size.height)
                    lineTo(startX - 20.dp.toPx(), size.height)
                    close()
                }
                drawPath(sheenPath, color = Color(0x45FFFFFF))
            }

            if (highlight > 0.01f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.White.copy(alpha = 0.28f * highlight))
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(-6f)
                ) {
                    drawSolosSwordsIcon(SOLOS_INK)
                }
                Spacer(modifier = Modifier.width(8.dp))
                SolosOutlinedText(
                    text = "START",
                    fontSize = 22.sp,
                    fillColor = Color.White,
                    strokeWidthDp = 4.dp,
                    shadowOffsetDp = 2.dp,
                    letterSpacing = 1.4.sp
                )
            }
        }
    }
}

@Composable
private fun SolosOutlinedText(
    text: String,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fillColor: Color = Color.White,
    outlineColor: Color = SOLOS_INK,
    strokeWidthDp: Dp = 3.2.dp,
    shadowOffsetDp: Dp = 1.5.dp,
    letterSpacing: TextUnit = 0.5.sp,
    maxLines: Int = 1,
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
            maxLines = maxLines,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
            style = TextStyle(
                color = outlineColor,
                drawStyle = Stroke(width = strokePx, join = StrokeJoin.Round, cap = StrokeCap.Round)
            ),
            modifier = innerPad.offset(x = shadowOffsetDp * 0.55f, y = shadowOffsetDp)
        )
        Text(
            text = text,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            letterSpacing = letterSpacing,
            maxLines = maxLines,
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
            maxLines = maxLines,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
            color = fillColor,
            modifier = innerPad
        )
    }
}

private fun DrawScope.drawSolosFlagIcon(inkColor: Color, fillAccent: Color) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawLine(inkColor, Offset(w * 0.24f, h * 0.14f), Offset(w * 0.24f, h * 0.88f), stroke.width, StrokeCap.Round)
    val flag = Path().apply {
        moveTo(w * 0.26f, h * 0.18f)
        lineTo(w * 0.86f, h * 0.20f)
        lineTo(w * 0.72f, h * 0.38f)
        lineTo(w * 0.86f, h * 0.56f)
        lineTo(w * 0.26f, h * 0.56f)
        close()
    }
    drawPath(flag, color = fillAccent)
    drawPath(flag, color = inkColor, style = stroke)
}

private fun DrawScope.drawSolosSwordsIcon(color: Color) {
    val w = size.width
    val h = size.height
    val thick = (w * 0.15f).coerceAtLeast(2.6f)
    drawLine(color, Offset(w * 0.16f, h * 0.84f), Offset(w * 0.84f, h * 0.16f), thick * 1.15f, StrokeCap.Round)
    drawLine(color, Offset(w * 0.84f, h * 0.84f), Offset(w * 0.16f, h * 0.16f), thick * 1.15f, StrokeCap.Round)
    drawLine(color, Offset(w * 0.12f, h * 0.62f), Offset(w * 0.38f, h * 0.88f), thick, StrokeCap.Round)
    drawLine(color, Offset(w * 0.88f, h * 0.62f), Offset(w * 0.62f, h * 0.88f), thick, StrokeCap.Round)
}

private fun DrawScope.drawSolosModeGlyph(mode: CatSolosMode, color: Color) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (mode) {
        CatSolosMode.DUEL_1V1 -> drawSolosSwordsIcon(color)
        CatSolosMode.STAGE_TIER -> {
            drawLine(color, Offset(w * 0.16f, h * 0.80f), Offset(w * 0.40f, h * 0.80f), stroke.width, StrokeCap.Round)
            drawLine(color, Offset(w * 0.40f, h * 0.80f), Offset(w * 0.40f, h * 0.54f), stroke.width, StrokeCap.Round)
            drawLine(color, Offset(w * 0.40f, h * 0.54f), Offset(w * 0.64f, h * 0.54f), stroke.width, StrokeCap.Round)
            drawLine(color, Offset(w * 0.64f, h * 0.54f), Offset(w * 0.64f, h * 0.26f), stroke.width, StrokeCap.Round)
            drawLine(color, Offset(w * 0.64f, h * 0.26f), Offset(w * 0.86f, h * 0.26f), stroke.width, StrokeCap.Round)
        }
        CatSolosMode.RANKED -> {
            val crown = Path().apply {
                moveTo(w * 0.14f, h * 0.78f)
                lineTo(w * 0.18f, h * 0.30f)
                lineTo(w * 0.38f, h * 0.50f)
                lineTo(w * 0.50f, h * 0.20f)
                lineTo(w * 0.62f, h * 0.50f)
                lineTo(w * 0.82f, h * 0.30f)
                lineTo(w * 0.86f, h * 0.78f)
                close()
            }
            drawPath(crown, color = color, style = stroke)
        }
    }
}
