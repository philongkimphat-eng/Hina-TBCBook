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
import kotlin.math.sin

// ============================================================================
// 1. NẠP 3 ẢNH PNG: SÁCH XANH LAM (book_blue), SÁCH ĐỎ (book_red), NP (np_icon)
// ============================================================================

data class SkillPngAssetBundle(
    val blueBookBitmap: ImageBitmap?,
    val redBookBitmap: ImageBitmap?,
    val npIconBitmap: ImageBitmap?
)

object SkillPngAssetLoader {

    fun load(context: Context): SkillPngAssetBundle {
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
                "icons/Talent_6.png",
                "np_icon.png"
            )
        )
        return SkillPngAssetBundle(
            blueBookBitmap = blueBook,
            redBookBitmap = redBook,
            npIconBitmap = npIcon
        )
    }

    private fun loadFirstBitmap(context: Context, paths: List<String>): ImageBitmap? {
        for (path in paths) {
            val bmp = runCatching {
                context.assets.open(path).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bmp != null) return bmp.asImageBitmap()
        }
        return null
    }
}

// ============================================================================
// 2. NÚT SÁCH TRẦN TRỤI (KHÔNG VIỀN, KHÔNG KHUNG) + COOLDOWN THANH TIẾN TRÌNH
// ============================================================================

@Composable
fun NakedPngBookSlot(
    bookBitmap: ImageBitmap?,
    fallbackCoverColor: Color,
    fallbackTrimColor: Color,
    contentDescription: String,
    cooldownRemainingSec: Float,
    cooldownDurationSec: Float,
    isActiveHighlight: Boolean,
    onOpenBook: () -> Unit,
    onLockedTap: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val isCoolingDown = cooldownRemainingSec > 0f
    val chargeProgress = if (isCoolingDown) {
        (1f - (cooldownRemainingSec / cooldownDurationSec.coerceAtLeast(0.1f))).coerceIn(0f, 1f)
    } else {
        1f
    }

    val infiniteTransition = rememberInfiniteTransition(label = "bookFloatAnim")
    val bobOffsetDp by infiniteTransition.animateFloat(
        initialValue = -1.8f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bookBob"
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
            .size(width = 60.dp, height = 52.dp)
            .graphicsLayer {
                val s = pressScale * tapBounce.value * (if (isActiveHighlight && !isCoolingDown) 1.06f else 1f)
                scaleX = s
                scaleY = s
                translationY = if (isCoolingDown) 0f else bobOffsetDp.dp.toPx()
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
                        onOpenBook()
                    } else {
                        onLockedTap()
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
                val alpha = if (isCoolingDown) 0.38f else 1f
                drawRoundRect(
                    color = fallbackTrimColor.copy(alpha = alpha),
                    topLeft = Offset(size.width * 0.14f, size.height * 0.10f),
                    size = Size(size.width * 0.72f, size.height * 0.80f),
                    cornerRadius = CornerRadius(6.dp.toPx())
                )
                drawRoundRect(
                    color = fallbackCoverColor.copy(alpha = alpha),
                    topLeft = Offset(size.width * 0.20f, size.height * 0.16f),
                    size = Size(size.width * 0.60f, size.height * 0.68f),
                    cornerRadius = CornerRadius(4.dp.toPx())
                )
            }
        }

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

// ============================================================================
// 3. MÀN HÌNH SÁCH XANH LAM (2 THANH KÉO TRẦN TRỤI ĐỐI NGHỊCH, 10s, CHẬM 0.5x)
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

            // THANH KÉO TRÊN: DAMAGE (tối đa 150% tổng sát thương = 1.5x)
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
                        dmgPercent > 0 -> "${100 + dmgPercent}% DMG (Máu trừ dần xuống ${100 + hpPercentDisplay}% hiện tại)"
                        dmgPercent < 0 -> "${100 + dmgPercent}% DMG"
                        else -> "100% (Mặc định)"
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
                        onBalanceChange(if (abs(nextBalance) < 0.04f) 0f else nextBalance)
                    }
                )
            }

            // THANH KÉO DƯỚI: HP (đối nghịch trực tiếp với Damage)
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
// 4. BẢNG SÁCH ĐỎ (PHONG CÁCH THE BATTLE CATS): NÂNG CẤP 5 SLOT MÈO TRONG TRẬN
// ============================================================================

@Composable
fun RedBookUpgradeOverlay(
    catSlots: List<StoryUnitStats>,
    catIcons: Map<Int, ImageBitmap>,
    npIcon: ImageBitmap?,
    currentNp: Int,
    selectedShortcut: UpgradeShortcutStep,
    onSelectShortcut: (UpgradeShortcutStep) -> Unit,
    onUpgradeCat: (catId: Int, levelsToAdd: Int) -> Unit,
    onConfirmClose: () -> Unit
) {
    val enterProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMedium)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f * enterProgress.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onConfirmClose
            ),
        contentAlignment = Alignment.Center
    ) {
        // Khung bảng phong cách The Battle Cats (viền mực đen dày + vàng hổ phách + nền gỗ tối ấm)
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 760.dp)
                .graphicsLayer {
                    alpha = enterProgress.value
                    scaleX = 0.90f + 0.10f * enterProgress.value
                    scaleY = 0.90f + 0.10f * enterProgress.value
                }
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF3E2411), Color(0xFF241308))
                    )
                )
                .border(3.dp, TbcPalette.Ink, RoundedCornerShape(14.dp))
                .padding(3.dp)
                .border(2.dp, Color(0xFFFFCA28), RoundedCornerShape(11.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Thanh tiêu đề TBC + Số dư NP + Phím tắt mức nâng cấp (+1 / +5 / +10 / ALL)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF5D3416), Color(0xFF7A441B), Color(0xFF5D3416))
                        )
                    )
                    .border(1.5.dp, Color(0xFFFFB300), RoundedCornerShape(9.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    TbcOutlinedText(
                        text = "NÂNG CẤP ĐỘI HÌNH (TRẬN NÀY)",
                        fontSize = 13.5.sp,
                        fillColor = Color(0xFFFFEA00),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.6.dp,
                        textAlign = TextAlign.Start
                    )
                    TbcOutlinedText(
                        text = "Tối đa Lv.30  •  1 NP = +1 Cấp",
                        fontSize = 10.5.sp,
                        fillColor = Color(0xFFFFE082),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.0.dp,
                        textAlign = TextAlign.Start
                    )
                }

                // Cụm phím tắt tự chọn (+1 / +5 / +10 / ALL) + Quỹ NP hiện có
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TbcOutlinedText(
                        text = "PHÍM TẮT:",
                        fontSize = 10.sp,
                        fillColor = Color(0xFFFFD54F),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.0.dp
                    )

                    UpgradeShortcutStep.entries.forEach { step ->
                        val isSelected = selectedShortcut == step
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isSelected) {
                                        Brush.verticalGradient(
                                            listOf(Color(0xFFFFEA00), Color(0xFFFF9800))
                                        )
                                    } else {
                                        Brush.verticalGradient(
                                            listOf(Color(0xFF3A2314), Color(0xFF26160B))
                                        )
                                    }
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = if (isSelected) TbcPalette.Ink else Color(0xFF8D6E63),
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable { onSelectShortcut(step) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            TbcOutlinedText(
                                text = step.label,
                                fontSize = 11.sp,
                                fillColor = if (isSelected) Color.White else Color(0xFFCFD8DC),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.2.dp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Khung hiển thị NP hiện có
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xCC180C05))
                            .border(1.5.dp, Color(0xFFFFCA28), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        NpCoinGraphic(npIcon = npIcon, sizeDp = 18)
                        TbcOutlinedText(
                            text = "$currentNp NP",
                            fontSize = 12.5.sp,
                            fillColor = Color(0xFFFFEA00),
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 2.4.dp
                        )
                    }
                }
            }

            // Hàng 5 thẻ Slot Mèo để nâng cấp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                catSlots.forEach { cat ->
                    val remainingToMax = (MAX_IN_MATCH_CAT_LEVEL - cat.level).coerceAtLeast(0)
                    val desiredAdd = when (selectedShortcut) {
                        UpgradeShortcutStep.ALL -> remainingToMax
                        else -> selectedShortcut.stepAmount
                    }
                    val actualAdd = minOf(desiredAdd, remainingToMax, currentNp.coerceAtLeast(0))
                    val isMaxLevel = cat.level >= MAX_IN_MATCH_CAT_LEVEL
                    val canUpgrade = !isMaxLevel && actualAdd > 0

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFF53331A), Color(0xFF331D0D))
                                )
                            )
                            .border(
                                width = 2.dp,
                                color = if (isMaxLevel) Color(0xFF00E5FF) else Color(0xFFFFB300),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Cấp độ hiện tại (Lv.1 .. Lv.30)
                        TbcOutlinedText(
                            text = if (isMaxLevel) "LV.30 MAX" else "LV.${cat.level} / 30",
                            fontSize = 11.5.sp,
                            fillColor = if (isMaxLevel) Color(0xFF40C4FF) else Color(0xFFFFEA00),
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 2.3.dp
                        )

                        // Khung Icon Mèo chuẩn TBC
                        Box(
                            modifier = Modifier
                                .size(width = 74.dp, height = 56.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(Color(0xFF1F130B))
                                .border(1.5.dp, TbcPalette.Ink, RoundedCornerShape(7.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            val icon = catIcons[cat.unitId]
                            if (icon != null) {
                                Image(
                                    bitmap = icon,
                                    contentDescription = cat.displayName,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(3.dp)
                                )
                            } else {
                                TbcOutlinedText(
                                    text = cat.displayName,
                                    fontSize = 10.sp,
                                    fillColor = Color.White,
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 2.dp
                                )
                            }
                        }

                        // Tên mèo & Chỉ số HP / ATK sau khi tính level
                        TbcOutlinedText(
                            text = cat.displayName,
                            fontSize = 10.5.sp,
                            fillColor = Color.White,
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 2.0.dp
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            TbcOutlinedText(
                                text = "HP: ${cat.maxHp}",
                                fontSize = 9.5.sp,
                                fillColor = Color(0xFF69F0AE),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 1.9.dp
                            )
                            TbcOutlinedText(
                                text = "ATK: ${cat.primaryDamage}",
                                fontSize = 9.5.sp,
                                fillColor = Color(0xFFFF8A65),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 1.9.dp
                            )
                        }

                        // Nút bấm nâng cấp theo phím tắt đã chọn
                        val btnLabel = when {
                            isMaxLevel -> "TỐI ĐA"
                            actualAdd <= 0 -> "+1 (1 NP)"
                            else -> "+$actualAdd LV ($actualAdd NP)"
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    if (canUpgrade) {
                                        Brush.verticalGradient(
                                            listOf(Color(0xFFFFD54F), Color(0xFFFF8F00))
                                        )
                                    } else {
                                        Brush.verticalGradient(
                                            listOf(Color(0xFF453A32), Color(0xFF2B231E))
                                        )
                                    }
                                )
                                .border(
                                    width = 1.6.dp,
                                    color = if (canUpgrade) TbcPalette.Ink else Color(0xFF6D5D52),
                                    shape = RoundedCornerShape(7.dp)
                                )
                                .clickable(enabled = canUpgrade) {
                                    if (canUpgrade) {
                                        onUpgradeCat(cat.unitId, actualAdd)
                                    }
                                }
                                .padding(vertical = 5.dp, horizontal = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (!isMaxLevel) {
                                    NpCoinGraphic(npIcon = npIcon, sizeDp = 13)
                                }
                                TbcOutlinedText(
                                    text = btnLabel,
                                    fontSize = 10.sp,
                                    fillColor = if (canUpgrade) Color.White else Color(0xFF9E9E9E),
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 2.0.dp
                                )
                            }
                        }
                    }
                }
            }

            // Nút XÁC NHẬN quay lại giao diện trận đấu (kích hoạt cooldown 15s cho Sách Đỏ)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFFFFEE58), Color(0xFFFF9100))
                        )
                    )
                    .border(2.2.dp, TbcPalette.Ink, RoundedCornerShape(9.dp))
                    .clickable(onClick = onConfirmClose)
                    .padding(horizontal = 32.dp, vertical = 7.dp),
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

@Composable
fun NpCoinGraphic(
    npIcon: ImageBitmap?,
    sizeDp: Int
) {
    if (npIcon != null) {
        Image(
            bitmap = npIcon,
            contentDescription = "NP",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(sizeDp.dp)
        )
    } else {
        Canvas(modifier = Modifier.size(sizeDp.dp)) {
            drawCircle(color = Color(0xFF1E120A), radius = size.minDimension * 0.50f)
            drawCircle(color = Color(0xFFFFD54F), radius = size.minDimension * 0.43f)
            drawCircle(color = Color(0xFFE53935), radius = size.minDimension * 0.31f)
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
