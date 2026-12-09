package com.hina.tbcbook.ui.story

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sin

// ============================================================================
// 1. NẠP 3 ẢNH PNG TỪ ASSETS (SÁCH XANH LAM, SÁCH ĐỎ, ĐỒNG XU NP)
// ============================================================================

data class BattleSkillAssetBundle(
    val blueBookBitmap: ImageBitmap?,
    val redBookBitmap: ImageBitmap?,
    val npIconBitmap: ImageBitmap?
)

object BattleSkillAssetLoader {

    fun load(context: Context): BattleSkillAssetBundle {
        val blueBook = loadFirstBitmap(
            context,
            listOf(
                "battle/skill/book_blue.png",
                "skill/book_blue.png",
                "icons/book_blue.png",
                "book_blue.png"
            )
        )
        val redBook = loadFirstBitmap(
            context,
            listOf(
                "battle/skill/book_red.png",
                "skill/book_red.png",
                "icons/book_red.png",
                "book_red.png"
            )
        )
        val npIcon = loadFirstBitmap(
            context,
            listOf(
                "battle/skill/np_icon.png",
                "skill/np_icon.png",
                "icons/np_icon.png",
                "np_icon.png"
            )
        )
        return BattleSkillAssetBundle(
            blueBookBitmap = blueBook,
            redBookBitmap = redBook,
            npIconBitmap = npIcon
        )
    }

    private fun loadFirstBitmap(context: Context, paths: List<String>): ImageBitmap? {
        for (p in paths) {
            val bmp = runCatching {
                context.assets.open(p).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bmp != null) return bmp.asImageBitmap()
        }
        return null
    }
}

// ============================================================================
// 2. NÚT SÁCH XANH LAM (BÊN TRÁI SLOT 1) & SÁCH ĐỎ (BÊN PHẢI SLOT 5) TRẦN TRỤI
// ============================================================================

@Composable
fun NakedBlueBookSlot(
    bookBitmap: ImageBitmap?,
    cooldownRemainingSec: Float,
    isSkillBuffActive: Boolean,
    onOpenSkillOverlay: () -> Unit,
    onLockedTap: () -> Unit
) {
    NakedBookPngButton(
        bookBitmap = bookBitmap,
        fallbackCoverColor = Color(0xFF00B8D4),
        fallbackSpineColor = Color(0xFF006064),
        contentDescription = "Sách Kỹ Năng Xanh Lam",
        cooldownRemainingSec = cooldownRemainingSec,
        totalCooldownSec = SKILL_COOLDOWN_DURATION_SEC,
        activeGlow = isSkillBuffActive,
        barGradientColors = listOf(Color(0xFF00B0FF), Color(0xFF00E5FF)),
        showCooldownSecondsText = false,
        onReadyClick = onOpenSkillOverlay,
        onLockedClick = onLockedTap
    )
}

@Composable
fun NakedRedBookSlot(
    bookBitmap: ImageBitmap?,
    cooldownRemainingSec: Float,
    isOverlayOpen: Boolean,
    onOpenUpgradeOverlay: () -> Unit,
    onLockedTap: () -> Unit
) {
    NakedBookPngButton(
        bookBitmap = bookBitmap,
        fallbackCoverColor = Color(0xFFFF1744),
        fallbackSpineColor = Color(0xFF880E4F),
        contentDescription = "Sách Nâng Cấp Đỏ",
        cooldownRemainingSec = cooldownRemainingSec,
        totalCooldownSec = RED_BOOK_COOLDOWN_DURATION_SEC,
        activeGlow = isOverlayOpen,
        barGradientColors = listOf(Color(0xFFFF5252), Color(0xFFFFD740)),
        showCooldownSecondsText = true,
        onReadyClick = onOpenUpgradeOverlay,
        onLockedClick = onLockedTap
    )
}

@Composable
private fun NakedBookPngButton(
    bookBitmap: ImageBitmap?,
    fallbackCoverColor: Color,
    fallbackSpineColor: Color,
    contentDescription: String,
    cooldownRemainingSec: Float,
    totalCooldownSec: Float,
    activeGlow: Boolean,
    barGradientColors: List<Color>,
    showCooldownSecondsText: Boolean,
    onReadyClick: () -> Unit,
    onLockedClick: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val isCoolingDown = cooldownRemainingSec > 0f
    val chargeProgress = if (isCoolingDown) {
        (1f - (cooldownRemainingSec / totalCooldownSec.coerceAtLeast(1f))).coerceIn(0f, 1f)
    } else {
        1f
    }

    val infiniteTransition = rememberInfiniteTransition(label = "bookFloatAnim")
    val hoverOffsetY by infiniteTransition.animateFloat(
        initialValue = -1.8f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bookHoverY"
    )

    val tapBounce = remember { Animatable(1f) }
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !isCoolingDown) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessHigh),
        label = "bookPress"
    )

    val dimFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix().apply {
                setToScale(0.36f, 0.36f, 0.36f, 1f)
            }
        )
    }

    Box(
        modifier = Modifier
            .size(width = 62.dp, height = 52.dp)
            .graphicsLayer {
                val s = pressScale * tapBounce.value
                scaleX = s
                scaleY = s
                translationY = if (isCoolingDown) 0f else hoverOffsetY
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
                        onReadyClick()
                    } else {
                        onLockedClick()
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (bookBitmap != null) {
            Image(
                bitmap = bookBitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                colorFilter = if (isCoolingDown) dimFilter else null,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (isCoolingDown) 6.dp else 0.dp)
            )
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (isCoolingDown) 6.dp else 0.dp)
            ) {
                val alpha = if (isCoolingDown) 0.42f else 1f
                drawRoundRect(
                    color = fallbackCoverColor.copy(alpha = alpha),
                    topLeft = Offset(size.width * 0.16f, size.height * 0.14f),
                    size = Size(size.width * 0.68f, size.height * 0.72f),
                    cornerRadius = CornerRadius(6.dp.toPx())
                )
                drawRoundRect(
                    color = fallbackSpineColor.copy(alpha = alpha),
                    topLeft = Offset(size.width * 0.22f, size.height * 0.20f),
                    size = Size(size.width * 0.56f, size.height * 0.60f),
                    cornerRadius = CornerRadius(4.dp.toPx())
                )
            }
        }

        if (activeGlow && !isCoolingDown) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.22f),
                    radius = size.minDimension * 0.46f,
                    center = center
                )
            }
        }

        if (isCoolingDown) {
            if (showCooldownSecondsText) {
                val secInt = ceil(cooldownRemainingSec).toInt().coerceAtLeast(1)
                TbcOutlinedText(
                    text = "${secInt}s",
                    fontSize = 12.sp,
                    fillColor = Color(0xFFFFEA00),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.5.dp,
                    modifier = Modifier.padding(bottom = 5.dp)
                )
            }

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
                        .background(Brush.horizontalGradient(colors = barGradientColors))
                )
            }
        }
    }
}

// ============================================================================
// 3. MÀN HÌNH ĐIỀU CHỈNH SÁCH XANH LAM (DAMAGE TỐI ĐA 150% = 1.5x, SLOW 0.5x)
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

    val dmgTotalPercent = StorySkillRuntimeState.computeDamageTotalPercent(draftBalance)
    val hpPercentDisplay = StorySkillRuntimeState.computeHpPercentDisplay(draftBalance)

    val topSliderNormalized = ((draftBalance + 1f) * 0.5f).coerceIn(0f, 1f)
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
                    onClick = {}
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TbcOutlinedText(
                text = String.format(Locale.US, "ĐIỀU CHỈNH CHỈ SỐ  •  %.1fs", remainingWindowSec.coerceAtLeast(0f)),
                fontSize = 14.sp,
                fillColor = if (remainingWindowSec <= 3f) Color(0xFFFF5252) else Color(0xFFFFEA00),
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.6.dp
            )

            // THANH KÉO TRÊN: DAMAGE (100% -> 150% tổng sát thương = 1.5x)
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
                        draftBalance > 0.01f -> "$dmgTotalPercent% DMG (Máu trừ dần xuống ${100 + hpPercentDisplay}% hiện tại)"
                        draftBalance < -0.01f -> "${dmgTotalPercent - 100}% DMG"
                        else -> "100% (Mặc định)"
                    }
                    TbcOutlinedText(
                        text = dmgLabel,
                        fontSize = 13.sp,
                        fillColor = if (draftBalance > 0.01f) Color(0xFFFFD54F) else if (draftBalance < -0.01f) Color(0xFFFF6E6E) else Color.White,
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
                        onBalanceChange(if (abs(nextBalance) < 0.04f) 0f else nextBalance)
                    }
                )
            }

            // THANH KÉO DƯỚI: HP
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
                        hpPercentDisplay > 100 -> "$hpPercentDisplay% HP (Giảm thẳng ${100 - dmgTotalPercent}% DMG)"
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
                        onBalanceChange(if (abs(nextBalance) < 0.04f) 0f else nextBalance)
                    }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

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

            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(0f, cy - trackH * 0.5f),
                size = Size(size.width, trackH),
                cornerRadius = CornerRadius(trackH * 0.5f)
            )

            if (thumbX > 1f) {
                drawRoundRect(
                    brush = activeTrackBrush,
                    topLeft = Offset(0f, cy - trackH * 0.5f),
                    size = Size(thumbX, trackH),
                    cornerRadius = CornerRadius(trackH * 0.5f)
                )
            }

            drawCircle(
                color = Color.White.copy(alpha = 0.75f),
                radius = 2.5.dp.toPx(),
                center = Offset(size.width * 0.5f, cy)
            )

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
// 4. BẢNG NÂNG CẤP SÁCH ĐỎ PHONG CÁCH THE BATTLE CATS (TỐI ĐA LV.30, DÙNG NP)
// ============================================================================

@Composable
fun RedBookUpgradeOverlay(
    baseCatSlots: List<StoryUnitStats>,
    catLevels: Map<Int, Int>,
    catIcons: Map<Int, ImageBitmap>,
    npIcon: ImageBitmap?,
    currentNp: Int,
    selectedStep: NpUpgradeStep,
    onSelectStep: (NpUpgradeStep) -> Unit,
    onUpgradeCat: (catId: Int, levelsToAdd: Int) -> Unit,
    onConfirmAndClose: () -> Unit
) {
    val enterProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f * enterProgress.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onConfirmAndClose
            ),
        contentAlignment = Alignment.Center
    ) {
        // Khung bảng vàng cam cổ điển The Battle Cats
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .graphicsLayer {
                    alpha = enterProgress.value
                    scaleX = 0.92f + 0.08f * enterProgress.value
                    scaleY = 0.92f + 0.08f * enterProgress.value
                }
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFFFFD859),
                            Color(0xFFF3B229),
                            Color(0xFFD98719)
                        )
                    )
                )
                .border(3.dp, TbcPalette.Ink, RoundedCornerShape(14.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // HÀNG TRÊN: TIÊU ĐỀ + SỐ NP HIỆN CÓ + PHÍM TẮT (+1 / +5 / +10 / ALL)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    TbcOutlinedText(
                        text = "NÂNG CẤP ĐỘI HÌNH",
                        fontSize = 14.5.sp,
                        fillColor = Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.8.dp
                    )
                    TbcOutlinedText(
                        text = "Chỉ hiệu lực trong trận này • Tối đa Lv.$MAX_BATTLE_CAT_LEVEL",
                        fontSize = 9.5.sp,
                        fillColor = Color(0xFFFFF59D),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.1.dp
                    )
                }

                // Hiển thị số lượng NP hiện có
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0xCC2A1405))
                        .border(2.dp, TbcPalette.Ink, RoundedCornerShape(9.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NpCoinBadge(npIcon = npIcon, sizeDp = 20)
                    TbcOutlinedText(
                        text = "NP: $currentNp",
                        fontSize = 13.5.sp,
                        fillColor = Color(0xFFFFEA00),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.5.dp
                    )
                }

                // Phím tắt mức nâng cấp (+1 / +5 / +10 / ALL)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TbcOutlinedText(
                        text = "MỨC:",
                        fontSize = 10.sp,
                        fillColor = Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.2.dp
                    )
                    NpUpgradeStep.entries.forEach { step ->
                        val isSelected = selectedStep == step
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    if (isSelected) {
                                        Brush.verticalGradient(
                                            listOf(Color(0xFFFF5252), Color(0xFFD50000))
                                        )
                                    } else {
                                        Brush.verticalGradient(
                                            listOf(Color(0xFF5D4037), Color(0xFF3E2723))
                                        )
                                    }
                                )
                                .border(
                                    width = if (isSelected) 2.dp else 1.5.dp,
                                    color = if (isSelected) Color(0xFFFFEA00) else TbcPalette.Ink,
                                    shape = RoundedCornerShape(7.dp)
                                )
                                .clickable { onSelectStep(step) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            TbcOutlinedText(
                                text = step.label,
                                fontSize = 11.sp,
                                fillColor = if (isSelected) Color(0xFFFFEA00) else Color.White,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.2.dp
                            )
                        }
                    }
                }
            }

            // HÀNG GIỮA: 5 SLOT MÈO NÂNG CẤP
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                baseCatSlots.forEach { baseStats ->
                    val currentLv = (catLevels[baseStats.unitId] ?: 1).coerceIn(1, MAX_BATTLE_CAT_LEVEL)
                    val isMax = currentLv >= MAX_BATTLE_CAT_LEVEL
                    val remainToMax = (MAX_BATTLE_CAT_LEVEL - currentLv).coerceAtLeast(0)
                    val affordableLevels = minOf(selectedStep.amount, remainToMax, currentNp).coerceAtLeast(0)
                    val canUpgrade = !isMax && affordableLevels > 0

                    val curStats = baseStats.atBattleLevel(currentLv)
                    val previewLv = if (canUpgrade) currentLv + affordableLevels else currentLv
                    val nextStats = baseStats.atBattleLevel(previewLv)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFFFF7E0))
                            .border(2.dp, TbcPalette.Ink, RoundedCornerShape(10.dp))
                            .padding(horizontal = 5.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Nhãn Level hiện tại
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (isMax) Color(0xFFD50000) else Color(0xFF3E2723))
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            TbcOutlinedText(
                                text = if (isMax) "Lv.$currentLv (MAX)" else "Lv.$currentLv / $MAX_BATTLE_CAT_LEVEL",
                                fontSize = 10.sp,
                                fillColor = if (isMax) Color(0xFFFFEA00) else Color.White,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.0.dp
                            )
                        }

                        // Icon mèo
                        val icon = catIcons[baseStats.unitId]
                        if (icon != null) {
                            Image(
                                bitmap = icon,
                                contentDescription = baseStats.displayName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(width = 58.dp, height = 42.dp)
                            )
                        } else {
                            Box(modifier = Modifier.size(width = 58.dp, height = 42.dp))
                        }

                        // Tên mèo
                        TbcOutlinedText(
                            text = baseStats.displayName,
                            fontSize = 10.sp,
                            fillColor = Color.White,
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 2.1.dp,
                            textAlign = TextAlign.Center
                        )

                        // Chỉ số HP & ATK
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color(0xFFE7D3A3))
                                .padding(horizontal = 4.dp, vertical = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            val hpText = if (canUpgrade) {
                                "HP ${curStats.maxHp}→${nextStats.maxHp}"
                            } else {
                                "HP ${curStats.maxHp}"
                            }
                            val atkText = if (canUpgrade) {
                                "ATK ${curStats.primaryDamage}→${nextStats.primaryDamage}"
                            } else {
                                "ATK ${curStats.primaryDamage}"
                            }
                            TbcOutlinedText(
                                text = hpText,
                                fontSize = 8.5.sp,
                                fillColor = Color(0xFF69F0AE),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 1.9.dp
                            )
                            TbcOutlinedText(
                                text = atkText,
                                fontSize = 8.5.sp,
                                fillColor = Color(0xFFFFD54F),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 1.9.dp
                            )
                        }

                        // Nút nâng cấp tiêu tốn NP
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(30.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    if (canUpgrade) {
                                        Brush.verticalGradient(
                                            listOf(Color(0xFFFFEE58), Color(0xFFFFA000))
                                        )
                                    } else {
                                        Brush.verticalGradient(
                                            listOf(Color(0xFF78909C), Color(0xFF455A64))
                                        )
                                    }
                                )
                                .border(2.dp, TbcPalette.Ink, RoundedCornerShape(7.dp))
                                .clickable(enabled = canUpgrade) {
                                    onUpgradeCat(baseStats.unitId, affordableLevels)
                                }
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isMax) {
                                TbcOutlinedText(
                                    text = "ĐẠT TỐI ĐA",
                                    fontSize = 9.5.sp,
                                    fillColor = Color(0xFFCFD8DC),
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 2.0.dp
                                )
                            } else {
                                val displayGain = if (affordableLevels > 0) {
                                    affordableLevels
                                } else {
                                    minOf(selectedStep.amount, remainToMax).coerceAtLeast(1)
                                }
                                NpCoinBadge(npIcon = npIcon, sizeDp = 14)
                                Spacer(modifier = Modifier.width(3.dp))
                                TbcOutlinedText(
                                    text = "+${displayGain}Lv ($displayGain)",
                                    fontSize = 9.5.sp,
                                    fillColor = if (canUpgrade) Color.White else Color(0xFFFF8A80),
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 2.1.dp
                                )
                            }
                        }
                    }
                }
            }

            // HÀNG DƯỚI: NÚT XÁC NHẬN QUAY LẠI TRẬN ĐẤU (KÍCH HOẠT COOLDOWN 15s)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF69F0AE), Color(0xFF00C853))
                            )
                        )
                        .border(2.5.dp, TbcPalette.Ink, RoundedCornerShape(10.dp))
                        .clickable { onConfirmAndClose() }
                        .padding(horizontal = 28.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    TbcOutlinedText(
                        text = "XÁC NHẬN",
                        fontSize = 15.sp,
                        fillColor = Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.8.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun NpCoinBadge(npIcon: ImageBitmap?, sizeDp: Int) {
    if (npIcon != null) {
        Image(
            bitmap = npIcon,
            contentDescription = "NP",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(sizeDp.dp)
        )
    } else {
        Canvas(modifier = Modifier.size(sizeDp.dp)) {
            drawCircle(color = Color(0xFFFFD600))
            drawCircle(color = Color(0xFFE53935), radius = size.minDimension * 0.34f)
        }
    }
}

// ============================================================================
// 5. HIỆU ỨNG 3 MŨI TÊN SIÊU NHỎ NHÁY TRẮNG - XANH LUÂN PHIÊN TRÊN BAHAMUT (30s)
// ============================================================================

fun DrawScope.drawBahamutSkillEffectArrows(
    centerX: Float,
    centerY: Float,
    scale: Float,
    isDamageBuff: Boolean,
    timeSec: Float
) {
    val blinkPhase = ((timeSec * 6.5f).toInt() % 2) == 0
    val arrowColor = if (blinkPhase) Color.White else Color(0xFF29E7FF)
    val glowColor = if (blinkPhase) Color(0x8829E7FF) else Color(0x88FFFFFF)

    val floatOffset = sin(timeSec * 5.0 * PI).toFloat() * 3.5f * scale
    val spacingX = 11f * scale
    val halfW = 3.4f * scale
    val arrowH = 4.8f * scale
    val dirSign = -1f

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
