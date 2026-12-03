package com.hina.tbcbook.ui.common

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object TbcPalette {
    val Ink = Color(0xFF1A0F07)
    val GoldTop = Color(0xFFFFE75A)
    val GoldMid = Color(0xFFFFB703)
    val GoldBot = Color(0xFFF07C00)
    val OrangeHot = Color(0xFFFF5E00)
    val WoodDark = Color(0xFF2B160A)
    val WoodMid = Color(0xFF4E2C16)
    val WoodLight = Color(0xFF734424)
    val CreamTop = Color(0xFFFFF8E1)
    val CreamMid = Color(0xFFF7E7B4)
    val CreamBot = Color(0xFFE8CC84)
    val PanelDark = Color(0xFF1E120B)
    val GreenTop = Color(0xFF69F0AE)
    val GreenBot = Color(0xFF00897B)
    val RedTop = Color(0xFFFF7961)
    val RedBot = Color(0xFFC62828)
    val BlueTop = Color(0xFF80D8FF)
    val BlueBot = Color(0xFF1565C0)
    val PurpleTop = Color(0xFFEA80FC)
    val PurpleBot = Color(0xFF7B1FA2)

    fun rarityColor(rarity: Int): Color = when (rarity) {
        0 -> Color(0xFF90A4AE) // Normal
        1 -> Color(0xFF42A5F5) // Special
        2 -> Color(0xFF66BB6A) // Rare
        3 -> Color(0xFFFFA726) // Super Rare
        4 -> Color(0xFFFFCA28) // Uber Rare
        5 -> Color(0xFFAB47BC) // Legend Rare
        else -> Color(0xFFB0BEC5)
    }

    fun rarityShortLabel(rarity: Int): String = when (rarity) {
        0 -> "Normal"
        1 -> "Special"
        2 -> "Rare"
        3 -> "Super Rare"
        4 -> "Uber"
        5 -> "Legend"
        else -> "Other"
    }
}

fun tbcSlantedShape(skewPx: Float): Shape = GenericShape { size, _ ->
    val s = skewPx.coerceIn(0f, size.width * 0.22f)
    moveTo(s, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - s, size.height)
    lineTo(0f, size.height)
    close()
}

@Composable
fun TbcOutlinedText(
    text: String,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fillColor: Color = Color.White,
    outlineColor: Color = TbcPalette.Ink,
    strokeWidthDp: Dp = 3.dp,
    shadowOffsetDp: Dp = 1.4.dp,
    letterSpacing: TextUnit = 0.4.sp,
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
            softWrap = maxLines > 1,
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
            softWrap = maxLines > 1,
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
            softWrap = maxLines > 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
            color = fillColor,
            modifier = innerPad
        )
    }
}

@Composable
fun TbcCurrencySlotCompact(
    iconBitmap: ImageBitmap?,
    modifier: Modifier = Modifier
) {
    val skewPx = with(LocalDensity.current) { 8.dp.toPx() }
    val shape = remember(skewPx) { tbcSlantedShape(skewPx) }

    Box(
        modifier = modifier
            .width(92.dp)
            .height(30.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 10.dp, top = 2.dp, bottom = 2.dp)
                .offset(x = 1.5.dp, y = 2.dp)
                .clip(shape)
                .background(TbcPalette.Ink)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 10.dp, top = 2.dp, bottom = 2.dp)
                .clip(shape)
                .background(
                    Brush.verticalGradient(listOf(TbcPalette.WoodMid, TbcPalette.WoodDark))
                )
                .border(2.dp, TbcPalette.Ink, shape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color(0x40FFE082))
            )
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (iconBitmap == null) TbcPalette.WoodDark else Color.Transparent)
                .border(
                    width = if (iconBitmap == null) 1.8.dp else 0.dp,
                    color = if (iconBitmap == null) TbcPalette.GoldMid else Color.Transparent,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = "Currency",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun TbcComicActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    topColor: Color = TbcPalette.GoldTop,
    botColor: Color = TbcPalette.GoldBot,
    textColor: Color = Color.White,
    fontSize: TextUnit = 12.sp,
    cornerRadius: Dp = 10.dp,
    enabled: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "tbcBtnScale"
    )
    val shift by animateDpAsState(
        targetValue = if (pressed && enabled) 2.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "tbcBtnShift"
    )
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.5f
            }
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 1.5.dp, y = 2.5.dp)
                .clip(shape)
                .background(TbcPalette.Ink)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = shift, y = shift)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(topColor, botColor)))
                .border(2.2.dp, TbcPalette.Ink, shape)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            TbcOutlinedText(
                text = label,
                fontSize = fontSize,
                fillColor = textColor,
                strokeWidthDp = 2.6.dp
            )
        }
    }
}

@Composable
fun TbcTopSubScreenBar(
    title: String,
    subtitle: String? = null,
    currencyIcons: List<ImageBitmap>,
    onBack: () -> Unit,
    onHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .background(
                Brush.verticalGradient(listOf(Color(0xF23C2111), Color(0xF2241208)))
            )
            .border(width = 1.5.dp, color = TbcPalette.Ink)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TbcComicActionButton(
                label = "◀",
                onClick = onBack,
                topColor = TbcPalette.GoldTop,
                botColor = TbcPalette.GoldBot,
                fontSize = 13.sp,
                cornerRadius = 18.dp,
                modifier = Modifier.size(width = 40.dp, height = 30.dp)
            )
            TbcOutlinedText(
                text = title,
                fontSize = 16.sp,
                fillColor = TbcPalette.GoldTop,
                strokeWidthDp = 3.2.dp,
                letterSpacing = 0.8.sp
            )
            if (!subtitle.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(TbcPalette.WoodDark)
                        .border(1.5.dp, TbcPalette.GoldMid, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = subtitle,
                        color = TbcPalette.CreamTop,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TbcCurrencySlotCompact(iconBitmap = currencyIcons.getOrNull(0))
            TbcCurrencySlotCompact(iconBitmap = currencyIcons.getOrNull(1))
            TbcComicActionButton(
                label = "HOME",
                onClick = onHome,
                topColor = TbcPalette.CreamTop,
                botColor = TbcPalette.CreamBot,
                textColor = TbcPalette.GoldTop,
                fontSize = 10.5.sp,
                cornerRadius = 10.dp,
                modifier = Modifier.size(width = 58.dp, height = 30.dp)
            )
        }
    }
}
