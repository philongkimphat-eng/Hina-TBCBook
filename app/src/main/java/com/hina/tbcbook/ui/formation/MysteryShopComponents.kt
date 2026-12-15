package com.hina.tbcbook.ui.formation

import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.anim.UnitAnimBundle
import com.hina.tbcbook.core.anim.UnitAnimRenderer
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.common.tbcSlantedShape
import com.hina.tbcbook.ui.story.StoryPlayerPrefs
import kotlin.math.roundToInt

/**
 * Gian quầy của chủ tiệm Nina (Unit 089 Form 2):
 * - Cắt gọn và phóng to nửa thân trên đứng sau bệ quầy gỗ.
 * - Có bong bóng thoại phản ứng mỗi khi vào quầy, đổi lô hàng mới, mua unit hoặc sửa cọc.
 */
@Composable
fun NinaShopkeeperBooth(
    ninaBundle: UnitAnimBundle?,
    ninaIconBmp: ImageBitmap?,
    animFrame: Float,
    dialogueText: String,
    reactionPulseKey: Int,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val unitPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val metrics = remember(ninaBundle?.key) {
        ninaBundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
    }

    val reactionBounce = remember { Animatable(1f) }
    LaunchedEffect(reactionPulseKey) {
        if (reactionPulseKey > 0) {
            reactionBounce.snapTo(0.92f)
            reactionBounce.animateTo(
                1f,
                spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium)
            )
        }
    }

    val skewPx = with(density) { 8.dp.toPx() }
    val namePlateShape = remember(skewPx) { tbcSlantedShape(skewPx) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF3E2110), Color(0xFF241208), Color(0xFF160A04))
                )
            )
            .border(2.4.dp, TbcPalette.GoldMid, RoundedCornerShape(14.dp))
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Mái hiên sọc vàng - đỏ kiểu quầy hàng rong
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(6.dp))
        ) {
            val stripes = 7
            val stripeW = size.width / stripes
            for (i in 0 until stripes) {
                drawRect(
                    color = if (i % 2 == 0) TbcPalette.RedBot else TbcPalette.GoldMid,
                    topLeft = Offset(i * stripeW, 0f),
                    size = Size(stripeW + 1f, size.height)
                )
            }
        }

        // Bong bóng lời thoại của Nina
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = reactionBounce.value
                    scaleY = reactionBounce.value
                }
                .clip(RoundedCornerShape(9.dp))
                .background(TbcPalette.CreamTop)
                .border(1.8.dp, TbcPalette.Ink, RoundedCornerShape(9.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = dialogueText,
                color = TbcPalette.Ink,
                fontSize = 9.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Cửa sổ quầy hàng: chỉ hiển thị nửa thân trên của Nina (089 form 2) phóng to
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFF6D3E1E), Color(0xFF2A1509))
                    )
                )
                .border(1.8.dp, TbcPalette.GoldMid.copy(alpha = 0.65f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.BottomCenter
        ) {
            if (ninaBundle != null && metrics != null) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = reactionBounce.value
                            scaleY = reactionBounce.value
                        }
                ) {
                    val activeAnim = ninaBundle.animations[AnimType.IDLE]
                        ?: ninaBundle.animations[AnimType.WALK]
                        ?: ninaBundle.animations.values.firstOrNull()
                    val totalF = (activeAnim?.totalFrames ?: 1).coerceAtLeast(1)
                    val frame = animFrame % totalF

                    val rawH = metrics.bodyBounds.height().coerceAtLeast(90f)
                    val rawW = metrics.bodyBounds.width().coerceAtLeast(70f)

                    // Chỉ lấy ~54% chiều cao từ đỉnh đầu xuống ngực/eo để show nửa thân trên thật to và rõ
                    val upperPortionH = rawH * 0.54f
                    val scaleByUpperHeight = (size.height * 0.94f) / upperPortionH
                    val scaleByBoothWidth = (size.width * 1.18f) / rawW
                    val ninaScale = minOf(scaleByUpperHeight, scaleByBoothWidth)
                        .coerceIn(0.65f * density.density, 2.25f * density.density)

                    // Đẩy điểm gốc chân (originY) xuống dưới đáy khung để nửa thân dưới khuất sau mặt quầy
                    val waistCropOffsetPx = (rawH * 0.44f) * ninaScale
                    val originX = size.width * 0.50f + metrics.anchorOffsetX * ninaScale
                    val originY = size.height + waistCropOffsetPx - metrics.bodyBounds.bottom * ninaScale

                    drawIntoCanvas { c ->
                        UnitAnimRenderer.drawUnitFrame(
                            canvas = c.nativeCanvas,
                            bundle = ninaBundle,
                            anim = activeAnim,
                            frame = frame,
                            originX = originX,
                            originY = originY,
                            renderScale = ninaScale,
                            flipHorizontal = false,
                            paint = unitPaint
                        )
                    }
                }
            } else if (ninaIconBmp != null) {
                Image(
                    bitmap = ninaIconBmp,
                    contentDescription = MysteryShopRules.SHOPKEEPER_NINA_NAME,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(92.dp)
                        .offset(y = 10.dp)
                )
            } else {
                Text(
                    text = "NINA #089",
                    color = TbcPalette.GoldTop,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // Mặt bàn gỗ quầy hàng che ngang phần eo bên dưới + Bảng tên Nina
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF79431E), Color(0xFF3E1F0B)))
                    )
                    .border(1.6.dp, TbcPalette.Ink),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(namePlateShape)
                        .background(
                            Brush.verticalGradient(listOf(TbcPalette.GoldTop, TbcPalette.GoldBot))
                        )
                        .border(1.5.dp, TbcPalette.Ink, namePlateShape)
                        .padding(horizontal = 12.dp, vertical = 1.dp)
                ) {
                    TbcOutlinedText(
                        text = "NINA • CHỦ QUẦY",
                        fontSize = 9.5.sp,
                        fillColor = Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.2.dp
                    )
                }
            }
        }
    }
}

/**
 * Nút sửa cọc phòng thủ trong Battle với giá 300 Catfood:
 * - Nạp ảnh từ assets/shop/repair_stake.png (hoặc .webp).
 * - Hiển thị HP cọc hiện tại / 10,000 HP và chạy hiệu ứng sáng khi sửa xong.
 */
@Composable
fun StakeRepairActionCard(
    currentStakeHp: Int,
    maxStakeHp: Int = StoryPlayerPrefs.BASE_MAX_HP,
    canAfford: Boolean,
    repairFlashTrigger: Int,
    onClickRepair: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val stakeAssetBitmap = remember {
        runCatching {
            context.assets.open(MysteryShopRules.STAKE_REPAIR_ASSET_PATH).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull() ?: runCatching {
            context.assets.open("shop/repair_stake.webp").use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
    }

    val isFullHp = currentStakeHp >= maxStakeHp
    val hpRatio = (currentStakeHp.toFloat() / maxStakeHp.coerceAtLeast(1)).coerceIn(0f, 1f)

    val flashAnim = remember { Animatable(0f) }
    LaunchedEffect(repairFlashTrigger) {
        if (repairFlashTrigger > 0) {
            flashAnim.snapTo(1f)
            flashAnim.animateTo(0f, tween(durationMillis = 650, easing = FastOutSlowInEasing))
        }
    }

    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessHigh),
        label = "stakeBtnPress"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale + flashAnim.value * 0.05f
                scaleY = pressScale + flashAnim.value * 0.05f
            }
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(
                    if (isFullHp) {
                        listOf(Color(0xFF283529), Color(0xFF151E16))
                    } else {
                        listOf(Color(0xFF4A2A15), Color(0xFF251207))
                    }
                )
            )
            .border(
                width = 2.2.dp,
                color = when {
                    flashAnim.value > 0.05f -> TbcPalette.GreenTop
                    isFullHp -> Color(0xFF66BB6A)
                    canAfford -> TbcPalette.GoldTop
                    else -> TbcPalette.CreamBot.copy(alpha = 0.4f)
                },
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClickRepair
            )
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Khung ảnh cọc do bạn chuẩn bị
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xAA120803))
                    .border(1.6.dp, TbcPalette.GoldMid.copy(alpha = 0.7f), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (stakeAssetBitmap != null) {
                    Image(
                        bitmap = stakeAssetBitmap,
                        contentDescription = "Sửa cọc phòng thủ",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(3.dp)
                    )
                } else {
                    // Dự phòng trực quan nếu chưa thả file vào assets/shop/repair_stake.png
                    Canvas(modifier = Modifier.size(30.dp)) {
                        val stakePath = Path().apply {
                            moveTo(size.width * 0.34f, size.height * 0.12f)
                            lineTo(size.width * 0.66f, size.height * 0.12f)
                            lineTo(size.width * 0.66f, size.height * 0.72f)
                            lineTo(size.width * 0.50f, size.height * 0.94f)
                            lineTo(size.width * 0.34f, size.height * 0.72f)
                            close()
                        }
                        drawPath(stakePath, color = Color(0xFFD7A86E))
                        drawPath(stakePath, color = TbcPalette.Ink, style = Stroke(width = 2.dp.toPx()))
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TbcOutlinedText(
                    text = "SỬA CỌC BATTLE",
                    fontSize = 10.sp,
                    fillColor = TbcPalette.GoldTop,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.2.dp
                )

                // Thanh HP cọc
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF120803))
                        .border(1.dp, TbcPalette.Ink, RoundedCornerShape(4.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(hpRatio)
                            .fillMaxHeight()
                            .background(
                                if (hpRatio > 0.5f) TbcPalette.GreenTop else TbcPalette.OrangeHot
                            )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$currentStakeHp/$maxStakeHp",
                        color = TbcPalette.CreamTop,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                when {
                                    isFullHp -> Color(0xFF2E7D32)
                                    canAfford -> TbcPalette.GoldBot
                                    else -> Color(0xFF546E7A)
                                }
                            )
                            .border(1.2.dp, TbcPalette.Ink, RoundedCornerShape(5.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (isFullHp) "ĐẦY HP" else "${MysteryShopRules.STAKE_REPAIR_CATFOOD_COST} CF",
                            color = Color.White,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }

        if (flashAnim.value > 0.01f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(TbcPalette.GreenTop.copy(alpha = flashAnim.value * 0.35f))
            )
        }
    }
}

/**
 * Hiệu ứng tương tác khi mua unit: Icon unit phóng lên và bay theo đường cong vòng cung
 * thẳng vào huy hiệu Kho Đội Hình ở góc dưới bên trái.
 */
data class FlyingPurchasedUnitFlight(
    val id: Long,
    val catId: Int,
    val unitName: String,
    val startRoot: Offset,
    val targetRoot: Offset
)

@Composable
fun FlyingPurchaseToDeckOverlay(
    flight: FlyingPurchasedUnitFlight?,
    iconBmp: ImageBitmap?,
    onFlightArrived: (FlyingPurchasedUnitFlight) -> Unit
) {
    if (flight == null) return
    val density = LocalDensity.current
    val progress = remember(flight.id) { Animatable(0f) }

    LaunchedEffect(flight.id) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
        )
        onFlightArrived(flight)
    }

    val t = progress.value
    val inv = 1f - t
    // Điểm điều khiển tạo quỹ đạo vòng cung vồng lên cao trước khi lao vào kho
    val arcLiftPx = with(density) { 96.dp.toPx() }
    val control = Offset(
        x = (flight.startRoot.x + flight.targetRoot.x) * 0.5f,
        y = minOf(flight.startRoot.y, flight.targetRoot.y) - arcLiftPx
    )
    val currentPos = Offset(
        x = inv * inv * flight.startRoot.x + 2f * inv * t * control.x + t * t * flight.targetRoot.x,
        y = inv * inv * flight.startRoot.y + 2f * inv * t * control.y + t * t * flight.targetRoot.y
    )
    val scale = if (t < 0.35f) {
        1f + (t / 0.35f) * 0.36f
    } else {
        1.36f - ((t - 0.35f) / 0.65f) * 0.72f
    }
    val halfPx = with(density) { 26.dp.toPx() }

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (currentPos.x - halfPx).roundToInt(),
                    (currentPos.y - halfPx).roundToInt()
                )
            }
            .size(52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = t * 18f
            }
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(TbcPalette.GoldTop.copy(alpha = 0.85f), Color(0x88FF6F00), Color.Transparent)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (iconBmp != null) {
            Image(
                bitmap = iconBmp,
                contentDescription = flight.unitName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(42.dp)
            )
        } else {
            Text(
                text = "#${flight.catId}",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
fun FormationInventoryDockBadge(
    ownedCount: Int,
    bounceTrigger: Int,
    modifier: Modifier = Modifier
) {
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(bounceTrigger) {
        if (bounceTrigger > 0) {
            pulse.snapTo(1.24f)
            pulse.animateTo(
                1f,
                spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium)
            )
        }
    }

    val infinite = rememberInfiniteTransition(label = "deckBadgeGlow")
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "deckGlowAlpha"
    )

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = pulse.value
                scaleY = pulse.value
            }
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(listOf(Color(0xFF3E2412), Color(0xFF1D0E06)))
            )
            .border(
                width = 2.dp,
                color = TbcPalette.GoldTop.copy(alpha = glowAlpha),
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(TbcPalette.GoldMid)
                .border(1.4.dp, TbcPalette.Ink, RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "🎒",
                fontSize = 11.sp
            )
        }

        Column {
            Text(
                text = "KHO FORMATION",
                color = TbcPalette.GoldTop,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "$ownedCount đồng minh",
                color = Color.White,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
