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
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.assets.AbilityIconKey
import com.hina.tbcbook.core.assets.TraitIconKey
import com.hina.tbcbook.core.assets.WikiIconLoader
import com.hina.tbcbook.ui.lobby.LobbyMediaManager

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

/**
 * Modifier clickable kèm âm thanh bấm nút chuẩn toàn game.
 */
fun Modifier.tbcSoundClickable(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val context = LocalContext.current
    this.clickable(enabled = enabled) {
        LobbyMediaManager.playButtonClick(context)
        onClick()
    }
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
fun TbcTraitIconBadge(
    trait: TraitIconKey,
    wikiIconLoader: WikiIconLoader?,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val bmp = remember(trait, wikiIconLoader) { wikiIconLoader?.getTraitIcon(trait) }
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = trait.label,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
        return
    }

    val (code, bgTop, bgBot, textCol) = when (trait) {
        TraitIconKey.RED -> Quad("Red", Color(0xFFFF5252), Color(0xFFD50000), Color.White)
        TraitIconKey.FLOATING -> Quad("Flt", Color(0xFF81C784), Color(0xFF2E7D32), Color.White)
        TraitIconKey.BLACK -> Quad("Blk", Color(0xFF455A64), Color(0xFF1C2428), Color.White)
        TraitIconKey.METAL -> Quad("Mtl", Color(0xFFCFD8DC), Color(0xFF607D8B), Color.White)
        TraitIconKey.ANGEL -> Quad("Ang", Color(0xFFFFEE58), Color(0xFFF9A825), Color.White)
        TraitIconKey.ALIEN -> Quad("Aln", Color(0xFF4DD0E1), Color(0xFF00838F), Color.White)
        TraitIconKey.ZOMBIE -> Quad("Z", Color(0xFFBA68C8), Color(0xFF6A1B9A), Color.White)
        TraitIconKey.RELIC -> Quad("Re", Color(0xFF9CCC65), Color(0xFF558B2F), Color.White)
        TraitIconKey.AKU -> Quad("Aku", Color(0xFF42A5F5), Color(0xFF1565C0), Color.White)
        TraitIconKey.TRAITLESS -> Quad("None", Color(0xFFB0BEC5), Color(0xFF78909C), Color.White)
        TraitIconKey.BEHEMOTH -> Quad("Bhm", Color(0xFFFFE57F), Color(0xFFC79100), TbcPalette.Ink)
        TraitIconKey.COLOSSUS -> Quad("Col", Color(0xFFFFE57F), Color(0xFFC79100), TbcPalette.Ink)
        TraitIconKey.SAGE -> Quad("Sag", Color(0xFFFFE57F), Color(0xFFC79100), TbcPalette.Ink)
        TraitIconKey.WITCH -> Quad("Wtc", Color(0xFFFFE57F), Color(0xFFC79100), TbcPalette.Ink)
        TraitIconKey.EVA_ANGEL -> Quad("EVA", Color(0xFFFFE57F), Color(0xFFC79100), TbcPalette.Ink)
        TraitIconKey.SUPERVILLAIN -> Quad("SV", Color(0xFFFFE57F), Color(0xFFC79100), TbcPalette.Ink)
    }

    val shape = RoundedCornerShape(5.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
            .border(1.8.dp, TbcPalette.Ink, shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = code,
            color = textCol,
            fontSize = (size.value * (if (code.length >= 4) 0.30f else 0.36f)).sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun TbcAbilityIconBadge(
    ability: AbilityIconKey,
    wikiIconLoader: WikiIconLoader?,
    size: Dp = 22.dp,
    modifier: Modifier = Modifier
) {
    val bmp = remember(ability, wikiIconLoader) { wikiIconLoader?.getAbilityIcon(ability) }
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = ability.label,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
        return
    }

    val code = when (ability) {
        AbilityIconKey.SINGLE_TARGET -> "1T"
        AbilityIconKey.AREA_ATTACK -> "Area"
        AbilityIconKey.LONG_DISTANCE -> "LD"
        AbilityIconKey.OMNI_STRIKE -> "Omn"
        AbilityIconKey.MULTI_HIT -> "MH"
        AbilityIconKey.ATTACKS_ONLY -> "Tgt"
        AbilityIconKey.STRONG_AGAINST -> "Str"
        AbilityIconKey.MASSIVE_DAMAGE -> "Mas"
        AbilityIconKey.INSANE_DAMAGE -> "Ins"
        AbilityIconKey.RESISTANT -> "Res"
        AbilityIconKey.INSANELY_TOUGH -> "Tgh"
        AbilityIconKey.BASE_DESTROYER -> "Base"
        AbilityIconKey.METAL_TRAIT_ABILITY -> "Mtl"
        AbilityIconKey.KNOCKBACK -> "KB"
        AbilityIconKey.FREEZE -> "Frz"
        AbilityIconKey.SLOW -> "Slw"
        AbilityIconKey.WEAKEN -> "Wkn"
        AbilityIconKey.CURSE -> "Crs"
        AbilityIconKey.WARP -> "Wrp"
        AbilityIconKey.TOXIC -> "Tox"
        AbilityIconKey.CRITICAL -> "Crit"
        AbilityIconKey.SAVAGE_BLOW -> "SB"
        AbilityIconKey.STRENGTHEN -> "ATK↑"
        AbilityIconKey.SURVIVE -> "1HP"
        AbilityIconKey.DODGE -> "Ddg"
        AbilityIconKey.EXTRA_MONEY -> "2x$"
        AbilityIconKey.ZOMBIE_KILLER -> "ZK"
        AbilityIconKey.SOULSTRIKE -> "SlS"
        AbilityIconKey.BARRIER -> "Bar"
        AbilityIconKey.BARRIER_BREAKER -> "BB"
        AbilityIconKey.AKU_SHIELD -> "Shd"
        AbilityIconKey.SHIELD_PIERCE -> "SP"
        AbilityIconKey.WAVE -> "Wv"
        AbilityIconKey.MINI_WAVE -> "mWv"
        AbilityIconKey.WAVE_BLOCKER -> "WBl"
        AbilityIconKey.SURGE -> "Srg"
        AbilityIconKey.MINI_SURGE -> "mSg"
        AbilityIconKey.COUNTER_SURGE -> "CSg"
        AbilityIconKey.DEATH_SURGE -> "DSg"
        AbilityIconKey.EXPLOSION -> "Exp"
        AbilityIconKey.CONJURE -> "Cnj"
        AbilityIconKey.BURROW -> "Bur"
        AbilityIconKey.REVIVE -> "Rev"
        AbilityIconKey.KAMIKAZE -> "Kmk"
        AbilityIconKey.BEHEMOTH_SLAYER -> "BhS"
        AbilityIconKey.COLOSSUS_SLAYER -> "CoS"
        AbilityIconKey.SAGE_SLAYER -> "SgS"
        AbilityIconKey.WITCH_KILLER -> "WtK"
        AbilityIconKey.EVA_ANGEL_KILLER -> "EvK"
        AbilityIconKey.SUPERVILLAIN_SLAYER -> "SvS"
        AbilityIconKey.IMMUNE_KNOCKBACK -> "×KB"
        AbilityIconKey.IMMUNE_FREEZE -> "×Frz"
        AbilityIconKey.IMMUNE_SLOW -> "×Slw"
        AbilityIconKey.IMMUNE_WEAKEN -> "×Wk"
        AbilityIconKey.IMMUNE_CURSE -> "×Crs"
        AbilityIconKey.IMMUNE_WARP -> "×Wrp"
        AbilityIconKey.IMMUNE_TOXIC -> "×Tox"
        AbilityIconKey.IMMUNE_WAVE -> "×Wv"
        AbilityIconKey.IMMUNE_SURGE -> "×Srg"
        AbilityIconKey.IMMUNE_EXPLOSION -> "×Exp"
        AbilityIconKey.IMMUNE_BOSS_WAVE -> "×BW"
        AbilityIconKey.RESIST_KNOCKBACK -> "rKB"
        AbilityIconKey.RESIST_FREEZE -> "rFrz"
        AbilityIconKey.RESIST_SLOW -> "rSlw"
        AbilityIconKey.RESIST_WEAKEN -> "rWk"
        AbilityIconKey.RESIST_CURSE -> "rCrs"
        AbilityIconKey.RESIST_WAVE -> "rWv"
        AbilityIconKey.RESIST_SURGE -> "rSrg"
        AbilityIconKey.RESIST_TOXIC -> "rTox"
        AbilityIconKey.ATTACK_UP -> "ATK+"
        AbilityIconKey.DEFENSE_UP -> "HP+"
        AbilityIconKey.MOVE_SPEED_UP -> "SPD+"
        AbilityIconKey.COST_DOWN -> "$-"
        AbilityIconKey.RECHARGE_DOWN -> "CD-"
    }

    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(Color(0xFFFFF59D), Color(0xFFD4AF37), Color(0xFF9E7B10)))
            )
            .border(1.6.dp, TbcPalette.Ink, shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = code,
            color = TbcPalette.Ink,
            fontSize = (size.value * (if (code.length >= 4) 0.27f else 0.34f)).sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            softWrap = false
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun TbcCurrencySlotCompact(
    iconBitmap: ImageBitmap?,
    modifier: Modifier = Modifier
) {
    val skewPx = with(LocalDensity.current) { 8.dp.toPx() }
    val shape = remember(skewPx) { tbcSlantedShape(skewPx) }

    Box(
        modifier = modifier
            .width(88.dp)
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

/**
 * Nút phong cách Comic Battle Cats: tự phát âm thanh bấm nút dùng chung trên toàn game.
 */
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
    horizontalPadding: Dp = 10.dp,
    enabled: Boolean = true
) {
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "tbcBtnScale"
    )
    val shift by animateDpAsState(
        targetValue = if (pressed && enabled) 1.8.dp else 0.dp,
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
            .drawBehind {
                val r = cornerRadius.toPx()
                drawRoundRect(
                    color = TbcPalette.Ink,
                    topLeft = Offset(1.5.dp.toPx(), 2.2.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(r, r)
                )
            }
            .offset(x = shift, y = shift)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topColor, botColor)))
            .border(2.2.dp, TbcPalette.Ink, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = {
                    LobbyMediaManager.playButtonClick(context)
                    onClick()
                }
            )
            .padding(horizontal = horizontalPadding, vertical = 3.dp),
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
                horizontalPadding = 8.dp,
                modifier = Modifier.size(width = 38.dp, height = 30.dp)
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
                fontSize = 11.sp,
                cornerRadius = 10.dp,
                horizontalPadding = 10.dp,
                modifier = Modifier.height(30.dp)
            )
        }
    }
}
