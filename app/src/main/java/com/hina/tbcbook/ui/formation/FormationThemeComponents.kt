package com.hina.tbcbook.ui.formation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.ui.common.TbcComicActionButton
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.common.tbcSlantedShape
import java.text.NumberFormat
import java.util.Locale

enum class CatStorageRarityTab(val rarityCode: Int, val label: String) {
    NORMAL(0, "Normal"),
    SPECIAL(1, "Special"),
    RARE(2, "Rare"),
    SUPER_RARE(3, "Super Rare"),
    UBER_RARE(4, "Uber Rare"),
    LEGEND_RARE(5, "Legend Rare")
}

/**
 * Nền họa tiết sọc chéo Nâu - Vàng đồng bộ 100% với StoryModeScreen & toàn bộ game
 */
@Composable
fun FormationComicBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(
            Brush.radialGradient(
                colors = listOf(
                    Color(0xFF522E17),
                    TbcPalette.WoodDark,
                    Color(0xFF140904)
                )
            )
        )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stripeW = 32.dp.toPx()
            val gap = 68.dp.toPx()
            var x = -size.height
            while (x < size.width + size.height) {
                val p = Path().apply {
                    moveTo(x, 0f)
                    lineTo(x + stripeW, 0f)
                    lineTo(x + stripeW - size.height * 0.52f, size.height)
                    lineTo(x - size.height * 0.52f, size.height)
                    close()
                }
                drawPath(p, color = Color(0x0EFFD54F))
                x += gap
            }
        }
    }
}

/**
 * Thanh Top Bar chuẩn phong cách Battle Cats / Story Mode
 */
@Composable
fun FormationTopComicBar(
    totalXp: Int,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onConfirmDone: () -> Unit,
    onCancelBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val skewPx = with(LocalDensity.current) { 10.dp.toPx() }
    val ribbonShape = remember(skewPx) { tbcSlantedShape(skewPx) }
    val formattedXp = remember(totalXp) {
        NumberFormat.getNumberInstance(Locale.US).format(totalXp)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Cụm trái: Nút Quay lại + Ribbon ĐỘI HÌNH + Khung XP
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TbcComicActionButton(
                label = "QUAY LẠI",
                onClick = onCancelBack,
                topColor = TbcPalette.CreamTop,
                botColor = TbcPalette.CreamBot,
                textColor = TbcPalette.Ink,
                fontSize = 11.sp,
                cornerRadius = 9.dp,
                horizontalPadding = 11.dp,
                modifier = Modifier.height(34.dp)
            )

            Box {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .offset(x = 2.dp, y = 2.5.dp)
                        .clip(ribbonShape)
                        .background(TbcPalette.Ink)
                )
                Box(
                    modifier = Modifier
                        .clip(ribbonShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(TbcPalette.GoldTop, TbcPalette.GoldMid, TbcPalette.GoldBot)
                            )
                        )
                        .border(2.4.dp, TbcPalette.Ink, ribbonShape)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    TbcOutlinedText(
                        text = "FORMATION • ĐỘI HÌNH",
                        fontSize = 13.5.sp,
                        fillColor = Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 3.dp
                    )
                }
            }

            // Bảng XP
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(TbcPalette.WoodDark)
                    .border(2.dp, TbcPalette.GoldMid, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "XP",
                    color = TbcPalette.GoldTop,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black
                )
                TbcOutlinedText(
                    text = formattedXp,
                    fontSize = 12.sp,
                    fillColor = Color.White,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.2.dp
                )
            }
        }

        // Cụm phải: Âm thanh + Nút Lưu đội hình
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TbcComicActionButton(
                label = if (isMuted) "TẮT NHẠC" else "NHẠC",
                onClick = onToggleMute,
                topColor = if (isMuted) Color(0xFFB0BEC5) else TbcPalette.BlueTop,
                botColor = if (isMuted) Color(0xFF546E7A) else TbcPalette.BlueBot,
                textColor = Color.White,
                fontSize = 11.sp,
                cornerRadius = 9.dp,
                horizontalPadding = 11.dp,
                modifier = Modifier.height(34.dp)
            )

            TbcComicActionButton(
                label = "✓ XÁC NHẬN",
                onClick = onConfirmDone,
                topColor = TbcPalette.GreenTop,
                botColor = TbcPalette.GreenBot,
                textColor = Color.White,
                fontSize = 11.5.sp,
                cornerRadius = 9.dp,
                horizontalPadding = 13.dp,
                modifier = Modifier.height(34.dp)
            )
        }
    }
}
