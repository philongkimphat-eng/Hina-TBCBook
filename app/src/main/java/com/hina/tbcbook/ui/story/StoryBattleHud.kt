package com.hina.tbcbook.ui.story

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import java.util.Locale
import kotlin.math.ceil

/**
 * Thanh HUD góc trên của chế độ Story (dùng chung cho mọi chương):
 * - Góc trái: Đội trưởng, đồng minh hỗ trợ, thanh HP, ví Cost và số NP hiện có.
 * - Chính giữa: Nút Tạm dừng & đồng hồ đếm ngược (hoặc --/-- kèm nút CUSTOM ở Creator Mode).
 * - Góc phải: Tên Boss, thanh HP Boss và icon Boss.
 */
@Composable
fun StoryBattleTopHud(
    resolvedPlayerName: String,
    captainHeroIcon: ImageBitmap?,
    playerHp: Int,
    playerEffectiveMaxHp: Int,
    isHpBuffed: Boolean,
    leftSupportHeroStats: StoryUnitStats?,
    supportHp: Int,
    currentCostInt: Int,
    currentMatchNp: Int,
    npIcon: ImageBitmap?,
    remainingMatchTimeSec: Float,
    bossName: String,
    bossCurrentHp: Int,
    bossMaxHp: Int,
    bossIcon: ImageBitmap?,
    onPauseClick: () -> Unit,
    isCreatorMode: Boolean = false,
    isCustomMenuOpen: Boolean = false,
    onCustomClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxWidth()) {
        // Cụm thông tin người chơi bên trái
        Column(
            modifier = Modifier.align(Alignment.TopStart),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (captainHeroIcon != null) {
                    Image(
                        bitmap = captainHeroIcon,
                        contentDescription = resolvedPlayerName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(width = 56.dp, height = 44.dp)
                    )
                }

                val hpRatio = (playerHp.toFloat() / playerEffectiveMaxHp.coerceAtLeast(1).toFloat())
                    .coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TbcOutlinedText(
                            text = resolvedPlayerName,
                            fontSize = 13.5.sp,
                            fillColor = Color.White,
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 2.6.dp,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.padding(start = 3.dp)
                        )
                        if (leftSupportHeroStats != null) {
                            TbcOutlinedText(
                                text = if (supportHp > 0) "+${leftSupportHeroStats.displayName}" else "SUP K.O",
                                fontSize = 9.5.sp,
                                fillColor = if (supportHp > 0) Color(0xFF00E5FF) else Color(0xFFFF6E6E),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.dp
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        TbcOutlinedText(
                            text = "HP",
                            fontSize = 10.sp,
                            fillColor = TbcPalette.GoldTop,
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 2.4.dp,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.padding(start = 3.dp)
                        )

                        Box(
                            modifier = Modifier
                                .width(118.dp)
                                .height(10.dp)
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
                                            colors = if (isHpBuffed) {
                                                listOf(Color(0xFF00E5FF), Color(0xFF69F0AE))
                                            } else {
                                                listOf(Color(0xFF28DF66), Color(0xFF8CFF52))
                                            }
                                        )
                                    )
                            )
                        }

                        TbcOutlinedText(
                            text = "$playerHp/$playerEffectiveMaxHp",
                            fontSize = 9.5.sp,
                            fillColor = Color.White,
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 2.2.dp,
                            textAlign = TextAlign.Start
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(start = 4.dp)
            ) {
                TbcOutlinedText(
                    text = "$currentCostInt / $MAX_WALLET_COST",
                    fontSize = 16.sp,
                    fillColor = Color(0xFFFFEA00),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 3.dp,
                    textAlign = TextAlign.Start
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (npIcon != null) {
                        Image(
                            bitmap = npIcon,
                            contentDescription = "NP",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    TbcOutlinedText(
                        text = "NP $currentMatchNp",
                        fontSize = 13.5.sp,
                        fillColor = Color(0xFFFF80AB),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.5.dp,
                        textAlign = TextAlign.Start
                    )
                }
            }
        }

        // Cụm nút Pause + Thời gian (hoặc --/-- kèm nút CUSTOM ở Creator Mode) ở giữa
        Column(
            modifier = Modifier.align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PauseBarsButton(onClick = onPauseClick)

            if (isCreatorMode) {
                TbcOutlinedText(
                    text = "--/--",
                    fontSize = 13.5.sp,
                    fillColor = Color(0xFFB2EBF2),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.6.dp
                )

                CreatorCustomHudButton(
                    isActive = isCustomMenuOpen,
                    onClick = onCustomClick
                )
            } else {
                val totalSecInt = ceil(remainingMatchTimeSec).toInt().coerceAtLeast(0)
                val mins = totalSecInt / 60
                val secs = totalSecInt % 60
                val timerText = String.format(Locale.US, "%02d:%02d", mins, secs)
                val isTimedOut = remainingMatchTimeSec <= 0f
                val isLowTime = totalSecInt <= 30

                TbcOutlinedText(
                    text = timerText,
                    fontSize = if (isTimedOut) 15.5.sp else 13.5.sp,
                    fillColor = when {
                        isTimedOut -> Color(0xFFFF1744)
                        isLowTime -> Color(0xFFFF5252)
                        else -> Color.White
                    },
                    outlineColor = if (isTimedOut) Color(0xFF280000) else TbcPalette.Ink,
                    strokeWidthDp = if (isTimedOut) 3.4.dp else 2.6.dp
                )
            }
        }

        // Cụm thông tin Boss bên phải
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val bossHpRatio = (bossCurrentHp.toFloat() / bossMaxHp.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    TbcOutlinedText(
                        text = "BOSS",
                        fontSize = 10.sp,
                        fillColor = Color(0xFFFF5252),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.4.dp
                    )
                    TbcOutlinedText(
                        text = bossName,
                        fontSize = 12.5.sp,
                        fillColor = Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.5.dp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    TbcOutlinedText(
                        text = "$bossCurrentHp/$bossMaxHp",
                        fontSize = 9.5.sp,
                        fillColor = Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.2.dp
                    )

                    Box(
                        modifier = Modifier
                            .width(118.dp)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xCC24060A))
                            .border(1.5.dp, TbcPalette.Ink, RoundedCornerShape(5.dp))
                            .padding(1.5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .fillMaxWidth(bossHpRatio)
                                .clip(RoundedCornerShape(3.5.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color(0xFFFF6E40), Color(0xFFFF1744))
                                    )
                                )
                        )
                    }

                    TbcOutlinedText(
                        text = "HP",
                        fontSize = 10.sp,
                        fillColor = Color(0xFFFF6E6E),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.4.dp
                    )
                }
            }

            if (bossIcon != null) {
                Image(
                    bitmap = bossIcon,
                    contentDescription = bossName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(width = 50.dp, height = 40.dp)
                )
            }
        }
    }
}

/**
 * Hiệu ứng thị giác khi đếm ngược 30 giây cuối & khi hết giờ (00:00):
 * - Từ 30s -> 01s: Viền màn hình nháy mờ đen-đỏ (Vignette) đều và chậm rãi, mờ dần vào tâm màn hình.
 * - Khi chạm 00:00: Viền màn hình giữ sắc đen-đỏ u ám, đồng thời dòng chữ "IT IS HERE!"
 *   (không khung, chữ đỏ-đen đậm) nháy cực nhanh ở chính giữa màn hình.
 */
@Composable
fun StoryTimeoutSuddenDeathOverlay(
    remainingMatchTimeSec: Float,
    isActiveBattle: Boolean,
    isCreatorMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (isCreatorMode) return

    val isWarningPhase = isActiveBattle &&
        remainingMatchTimeSec > 0f &&
        remainingMatchTimeSec <= TIMEOUT_WARNING_THRESHOLD_SEC
    val isTimedOutPhase = isActiveBattle && remainingMatchTimeSec <= 0f

    if (!isWarningPhase && !isTimedOutPhase) return

    val infiniteTransition = rememberInfiniteTransition(label = "timeoutVignetteTransition")

    // Nhịp thở chậm đều cho viền đen-đỏ (chu kỳ ~2.4 giây)
    val slowVignettePulse by infiniteTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "slowVignettePulse"
    )

    // Nhịp nháy cực nhanh cho dòng chữ "IT IS HERE!" ở giữa màn hình
    val fastTextBlink by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 65, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fastItIsHereBlink"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Viền màn hình nháy mờ đen-đỏ từ ngoài mép mờ dần vào trong
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pulseAlpha = if (isTimedOutPhase) {
                0.78f + 0.16f * slowVignettePulse
            } else {
                slowVignettePulse
            }

            val edgeBlack = Color(0xFF070000).copy(alpha = (0.76f * pulseAlpha).coerceIn(0f, 0.92f))
            val innerBloodRed = Color(0xFF8E0000).copy(alpha = (0.54f * pulseAlpha).coerceIn(0f, 0.78f))
            val edgeDepthX = size.width * 0.22f
            val edgeDepthY = size.height * 0.26f

            // Viền trên
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to edgeBlack,
                    0.48f to innerBloodRed,
                    1.0f to Color.Transparent,
                    startY = 0f,
                    endY = edgeDepthY
                ),
                topLeft = Offset.Zero,
                size = Size(size.width, edgeDepthY)
            )
            // Viền dưới
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.52f to innerBloodRed,
                    1.0f to edgeBlack,
                    startY = size.height - edgeDepthY,
                    endY = size.height
                ),
                topLeft = Offset(0f, size.height - edgeDepthY),
                size = Size(size.width, edgeDepthY)
            )
            // Viền trái
            drawRect(
                brush = Brush.horizontalGradient(
                    0.0f to edgeBlack,
                    0.48f to innerBloodRed,
                    1.0f to Color.Transparent,
                    startX = 0f,
                    endX = edgeDepthX
                ),
                topLeft = Offset.Zero,
                size = Size(edgeDepthX, size.height)
            )
            // Viền phải
            drawRect(
                brush = Brush.horizontalGradient(
                    0.0f to Color.Transparent,
                    0.52f to innerBloodRed,
                    1.0f to edgeBlack,
                    startX = size.width - edgeDepthX,
                    endX = size.width
                ),
                topLeft = Offset(size.width - edgeDepthX, 0f),
                size = Size(edgeDepthX, size.height)
            )
        }

        // Dòng chữ "IT IS HERE!" đỏ đen đậm, không khung, nháy cực nhanh ở giữa màn hình
        if (isTimedOutPhase) {
            val isBrightFlash = fastTextBlink >= 0.5f
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .alpha(if (isBrightFlash) 1f else 0.14f)
            ) {
                TbcOutlinedText(
                    text = "IT IS HERE!",
                    fontSize = 36.sp,
                    fillColor = if (isBrightFlash) Color(0xFFD50000) else Color(0xFF4A0000),
                    outlineColor = Color(0xFF090000),
                    strokeWidthDp = 4.5.dp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
internal fun NakedBaseActionButton(
    iconBitmap: ImageBitmap?,
    isPlaced: Boolean,
    isPlacementMode: Boolean,
    isDestroyed: Boolean,
    cooldownRemainingSec: Float,
    onClick: () -> Unit
) {
    val isCoolingDown = isPlaced && !isDestroyed && cooldownRemainingSec > 0f
    val cooldownFraction = if (isCoolingDown) {
        (cooldownRemainingSec / BASE_RECALL_COOLDOWN_SEC).coerceIn(0f, 1f)
    } else {
        0f
    }

    val darkTintFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix().apply {
                setToScale(0.45f, 0.45f, 0.45f, 1f)
            }
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .alpha(if (isDestroyed) 0.45f else 1f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier.size(60.dp),
            contentAlignment = Alignment.Center
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = "Base",
                    contentScale = ContentScale.Fit,
                    colorFilter = if (isDestroyed || isCoolingDown) darkTintFilter else null,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                TbcOutlinedText(
                    text = "BASE",
                    fontSize = 14.sp,
                    fillColor = if (isDestroyed || isCoolingDown) Color.Gray else TbcPalette.GoldTop,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.6.dp
                )
            }

            if (isCoolingDown) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    TbcOutlinedText(
                        text = "${ceil(cooldownRemainingSec).toInt()}s",
                        fontSize = 11.sp,
                        fillColor = Color(0xFFFFD54F),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.4.dp
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xDD140C06))
                            .border(1.dp, TbcPalette.Ink, RoundedCornerShape(3.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(1f - cooldownFraction)
                                .background(Color(0xFF00E5FF))
                        )
                    }
                }
            }
        }

        if (isDestroyed) {
            TbcOutlinedText(
                text = "HỎNG",
                fontSize = 9.5.sp,
                fillColor = Color(0xFFFF5252),
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.2.dp
            )
        } else if (isPlacementMode) {
            TbcOutlinedText(
                text = "HỦY",
                fontSize = 9.5.sp,
                fillColor = Color(0xFFFF8A80),
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.2.dp
            )
        } else if (isPlaced && !isCoolingDown) {
            TbcOutlinedText(
                text = "THU HỒI",
                fontSize = 9.5.sp,
                fillColor = Color(0xFF69F0AE),
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.2.dp
            )
        }
    }
}

@Composable
fun BattleCatSlotCard(
    stats: StoryUnitStats,
    iconBitmap: ImageBitmap?,
    currentCostInt: Int,
    cooldownRemainingSec: Float,
    isBasePlaced: Boolean,
    isBaseDestroyed: Boolean,
    isDeadLocked: Boolean,
    onSummonClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCoolingDown = cooldownRemainingSec > 0f
    val canAfford = currentCostInt >= stats.summonCost
    val isEnabled = isBasePlaced && !isBaseDestroyed && !isDeadLocked && !isCoolingDown && canAfford
    val cdFraction = if (isCoolingDown && stats.cooldownSeconds > 0f) {
        (cooldownRemainingSec / stats.cooldownSeconds).coerceIn(0f, 1f)
    } else {
        0f
    }

    val darkFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix().apply { setToScale(0.42f, 0.42f, 0.42f, 1f) }
        )
    }

    Box(
        modifier = modifier
            .size(width = 78.dp, height = 64.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(
                    colors = if (isEnabled) {
                        listOf(Color(0xFF4E342E), Color(0xFF261611))
                    } else {
                        listOf(Color(0xFF262220), Color(0xFF141110))
                    }
                )
            )
            .border(
                width = 2.dp,
                color = when {
                    stats.formIndex >= 3 -> Color(0xFFFF4081)
                    stats.formIndex == 2 -> Color(0xFF00E5FF)
                    stats.formIndex == 1 -> TbcPalette.GoldTop
                    isEnabled -> TbcPalette.GoldMid
                    else -> Color(0xFF5D4037)
                },
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onSummonClick
            )
            .padding(4.dp)
    ) {
        if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap,
                contentDescription = stats.displayName,
                contentScale = ContentScale.Fit,
                colorFilter = if (!isEnabled) darkFilter else null,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxSize()
                    .padding(bottom = 10.dp)
            )
        }

        // Nhãn Level & Form ở góc trên trái
        TbcOutlinedText(
            text = "Lv.${stats.level} F${stats.formIndex + 1}",
            fontSize = 8.5.sp,
            fillColor = when (stats.formIndex) {
                0 -> Color.White
                1 -> TbcPalette.GoldTop
                2 -> Color(0xFF00E5FF)
                else -> Color(0xFFFF80AB)
            },
            outlineColor = TbcPalette.Ink,
            strokeWidthDp = 1.8.dp,
            modifier = Modifier.align(Alignment.TopStart)
        )

        // Giá triệu hồi góc dưới phải
        TbcOutlinedText(
            text = "${stats.summonCost}¢",
            fontSize = 10.5.sp,
            fillColor = if (canAfford) Color(0xFFFFEA00) else Color(0xFFFF6E6E),
            outlineColor = TbcPalette.Ink,
            strokeWidthDp = 2.dp,
            modifier = Modifier.align(Alignment.BottomEnd)
        )

        // Thanh hồi chiêu
        if (isCoolingDown) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(2.5.dp))
                    .background(Color(0xCC000000))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(1f - cdFraction)
                        .background(Color(0xFF00E5FF))
                )
            }
        }
    }
}

@Composable
fun RedBookUpgradeOverlay(
    squadStats: List<StoryUnitStats>,
    iconsByFormKey: Map<String, ImageBitmap>,
    currentMatchNp: Int,
    selectedStep: NpUpgradeStep,
    onSelectStep: (NpUpgradeStep) -> Unit,
    onUpgradeSlot: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xB8090404))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .fillMaxHeight(0.86f)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF3E1216), Color(0xFF1F080A))
                    )
                )
                .border(2.5.dp, TbcPalette.GoldTop, RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header Sách Đỏ + Bộ chọn mức NP (+1 / +5 / +10 / ALL)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    TbcOutlinedText(
                        text = "SÁCH ĐỎ — NÂNG CẤP TRONG TRẬN",
                        fontSize = 14.sp,
                        fillColor = TbcPalette.GoldTop,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.4.dp
                    )
                    TbcOutlinedText(
                        text = "1 NP = +1 LV (Reset về Lv.1 khi sang trận mới)",
                        fontSize = 9.5.sp,
                        fillColor = Color(0xFFFFCDD2),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 1.8.dp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TbcOutlinedText(
                        text = "NP: $currentMatchNp",
                        fontSize = 13.5.sp,
                        fillColor = Color(0xFFFF80AB),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.4.dp
                    )

                    NpUpgradeStep.entries.forEach { step ->
                        val active = step == selectedStep
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (active) TbcPalette.GoldTop else Color(0xFF4A181D))
                                .border(1.5.dp, TbcPalette.Ink, RoundedCornerShape(7.dp))
                                .clickable { onSelectStep(step) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            TbcOutlinedText(
                                text = step.label,
                                fontSize = 10.sp,
                                fillColor = if (active) Color.White else Color(0xFFFFCDD2),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 1.8.dp
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color(0xFFB71C1C))
                            .border(1.5.dp, TbcPalette.GoldTop, RoundedCornerShape(7.dp))
                            .clickable(onClick = onClose)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        TbcOutlinedText(
                            text = "ĐÓNG",
                            fontSize = 10.sp,
                            fillColor = Color.White,
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 1.8.dp
                        )
                    }
                }
            }

            // Danh sách 5 slot đồng minh
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                squadStats.forEachIndexed { index, unit ->
                    val npToSpend = computeNpSpendForStep(unit, selectedStep, currentMatchNp)
                    val previewStats = if (npToSpend > 0) {
                        unit.atBattleLevel(unit.level + npToSpend)
                    } else {
                        unit
                    }
                    val willEvolve = previewStats.formIndex > unit.formIndex
                    val displayUnit = if (willEvolve) previewStats else unit
                    val iconBmp = iconsByFormKey["${displayUnit.unitId}_${displayUnit.formIndex}"]
                        ?: iconsByFormKey["${unit.unitId}_0"]

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xCC2B0D10))
                            .border(
                                width = 1.5.dp,
                                color = if (willEvolve) Color(0xFF00E5FF) else Color(0xFF7B242C),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (iconBmp != null) {
                            Image(
                                bitmap = iconBmp,
                                contentDescription = displayUnit.displayName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(width = 52.dp, height = 42.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TbcOutlinedText(
                                    text = "${unit.displayName} (Lv.${unit.level} • Form ${unit.formIndex + 1}/${unit.maxAvailableFormCount})",
                                    fontSize = 11.5.sp,
                                    fillColor = Color.White,
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 2.dp
                                )
                                if (willEvolve) {
                                    TbcOutlinedText(
                                        text = "→ Form ${previewStats.formIndex + 1}: ${previewStats.displayName}!",
                                        fontSize = 10.sp,
                                        fillColor = Color(0xFF00E5FF),
                                        outlineColor = TbcPalette.Ink,
                                        strokeWidthDp = 1.8.dp
                                    )
                                }
                            }

                            TbcOutlinedText(
                                text = "HP ${unit.maxHp} → ${previewStats.maxHp} | DMG ${unit.primaryDamage} → ${previewStats.primaryDamage} | Cost ${previewStats.summonCost}¢",
                                fontSize = 9.5.sp,
                                fillColor = Color(0xFFFFE082),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 1.6.dp
                            )

                            TbcOutlinedText(
                                text = resolveEvolutionStatusLabel(unit),
                                fontSize = 9.sp,
                                fillColor = Color(0xFFB2EBF2),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 1.5.dp
                            )
                        }

                        val canUpgrade = npToSpend > 0
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (canUpgrade) Color(0xFF2E7D32) else Color(0xFF424242)
                                )
                                .border(1.5.dp, TbcPalette.Ink, RoundedCornerShape(8.dp))
                                .clickable(enabled = canUpgrade) { onUpgradeSlot(index) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            TbcOutlinedText(
                                text = if (unit.level >= MAX_BATTLE_CAT_LEVEL) {
                                    "MAX LV"
                                } else if (canUpgrade) {
                                    "+$npToSpend LV ($npToSpend NP)"
                                } else {
                                    "CẦN NP"
                                },
                                fontSize = 10.sp,
                                fillColor = Color.White,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 1.8.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorCustomHudButton(
    isActive: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .padding(top = 1.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                Brush.verticalGradient(
                    colors = if (isActive) {
                        listOf(TbcPalette.GoldTop, TbcPalette.GoldMid)
                    } else {
                        listOf(Color(0xFF00ACC1), Color(0xFF006064))
                    }
                )
            )
            .border(
                width = 2.dp,
                color = if (isActive) Color.White else TbcPalette.Ink,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 3.5.dp),
        contentAlignment = Alignment.Center
    ) {
        TbcOutlinedText(
            text = "CUSTOM",
            fontSize = 10.sp,
            fillColor = Color.White,
            outlineColor = TbcPalette.Ink,
            strokeWidthDp = 2.0.dp
        )
    }
}
