package com.hina.tbcbook.ui.story

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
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
 * - Chính giữa: Nút Tạm dừng & đồng hồ đếm ngược 05:00.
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

        // Cụm nút Pause + Thời gian ở giữa
        Column(
            modifier = Modifier.align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PauseBarsButton(onClick = onPauseClick)

            val totalSecInt = ceil(remainingMatchTimeSec).toInt().coerceAtLeast(0)
            val mins = totalSecInt / 60
            val secs = totalSecInt % 60
            val timerText = String.format(Locale.US, "%02d:%02d", mins, secs)
            val isLowTime = totalSecInt <= 30

            TbcOutlinedText(
                text = timerText,
                fontSize = 13.5.sp,
                fillColor = if (isLowTime) Color(0xFFFF5252) else Color.White,
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.6.dp
            )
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
