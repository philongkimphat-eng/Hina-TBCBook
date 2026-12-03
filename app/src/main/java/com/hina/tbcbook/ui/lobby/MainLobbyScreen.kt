package com.hina.tbcbook.ui.lobby

import android.graphics.Paint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.anim.UnitAnimRenderer
import com.hina.tbcbook.core.stats.CatGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.min

private enum class LobbyIconKind {
    BATTLE, CAT_ARMY, ENEMY, STAGE, COMBO, MEDAL, RANK, BANNER, SEED
}

private fun cutCornerShape(cutDp: Dp): Shape = GenericShape { size, _ ->
    val c = min(size.width, size.height) * 0.20f
    val cut = c.coerceAtMost(cutDp.value * 3f)
    moveTo(cut, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width, size.height - cut)
    lineTo(size.width - cut, size.height)
    lineTo(0f, size.height)
    lineTo(0f, cut)
    close()
}

@Composable
fun MainLobbyScreen(
    catGroups: List<CatGroup>,
    animLoader: AnimPackLoader?,
    lobbyMedia: LobbyMediaManager,
    hasFullAnimPacks: Boolean,
    visitTrigger: Int,
    onOpenDownloads: () -> Unit
) {
    var refreshNonce by remember { mutableIntStateOf(0) }
    val sessionKey = visitTrigger * 1000 + refreshNonce

    var bgBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var hero by remember { mutableStateOf<LobbyHeroSelection?>(null) }
    var currentBgmName by remember { mutableStateOf<String?>(null) }
    var isMuted by remember { mutableStateOf(lobbyMedia.isMuted) }
    var toastText by remember { mutableStateOf<String?>(null) }

    // Mỗi lần quay lại giao diện chính (hoặc bấm đổi ngẫu nhiên): đổi nền, nhạc nền & Uber/Legend
    LaunchedEffect(sessionKey, catGroups.size) {
        val loadedBg = withContext(Dispatchers.IO) { lobbyMedia.loadRandomBackground() }
        val loadedHero = withContext(Dispatchers.IO) {
            lobbyMedia.pickRandomUberOrLegendHero(catGroups, animLoader)
        }
        val bgmName = withContext(Dispatchers.IO) { lobbyMedia.startRandomBgm() }
        bgBitmap = loadedBg
        hero = loadedHero
        currentBgmName = bgmName
    }

    // Tự ẩn thông báo sau 1.6 giây khi bấm nút chết
    LaunchedEffect(toastText) {
        if (toastText != null) {
            delay(1600)
            toastText = null
        }
    }

    fun triggerDeadButton(name: String) {
        toastText = "$name — Chưa mở (sẽ hoàn thiện ở đợt tiếp theo)"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0E1A))
    ) {
        // 1. Ảnh nền ngẫu nhiên (từ assets/lobby/bg/) hoặc nền sci-fi dự phòng
        val bg = bgBitmap
        if (bg != null) {
            Image(
                bitmap = bg,
                contentDescription = "Lobby Background",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF0F1B33), Color(0xFF1A2947), Color(0xFF0B1020))
                        )
                    )
            )
        }

        // Lớp phủ mờ nhẹ hai bên giúp nút chữ sáng rõ trên mọi ảnh nền
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0x99060A14),
                        0.28f to Color(0x22060A14),
                        0.60f to Color(0x33060A14),
                        1.0f to Color(0xB8060A14)
                    )
                )
        )

        // 2. Bố cục chính: Thanh HUD trên + 3 vùng ngang (Cột trái | Nhân vật | Cụm nút phải)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            LobbyTopHudBar(
                enterKey = sessionKey,
                bgmTitle = currentBgmName,
                isMuted = isMuted,
                hasFullAnimPacks = hasFullAnimPacks,
                onToggleMute = {
                    isMuted = !isMuted
                    lobbyMedia.isMuted = isMuted
                },
                onReroll = { refreshNonce++ },
                onOpenDownloads = onOpenDownloads
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // CỘT TRÁI: 4 nút chức năng phụ trượt từ ngoài mép trái vào
                Column(
                    modifier = Modifier
                        .width(126.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
                ) {
                    val leftButtons = listOf(
                        Triple("MEDAL", "Huy chương", LobbyIconKind.MEDAL),
                        Triple("RANK", "User Rank", LobbyIconKind.RANK),
                        Triple("BANNER", "Sự kiện", LobbyIconKind.BANNER),
                        Triple("SEED", "Tra Seed", LobbyIconKind.SEED)
                    )
                    leftButtons.forEachIndexed { idx, (title, sub, icon) ->
                        LobbyRailButton(
                            title = title,
                            subtitle = sub,
                            icon = icon,
                            enterKey = sessionKey,
                            delayMs = 90 + idx * 65,
                            onClick = { triggerDeadButton(title) }
                        )
                    }
                }

                // GIỮA-TRÁI: Vùng riêng cho nhân vật Uber/Legend (clipToBounds chặn che nút 100%)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 8.dp)
                        .clipToBounds(),
                    contentAlignment = Alignment.Center
                ) {
                    LobbyHeroStage(
                        hero = hero,
                        lobbyMedia = lobbyMedia,
                        enterKey = sessionKey
                    )
                }

                // CỤM PHẢI: Nút BATTLE nổi bật nhất + lưới 2x2 (Cat Army, Enemy, Stage, Combo)
                Column(
                    modifier = Modifier
                        .width(292.dp)
                        .fillMaxHeight()
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Nút BATTLE quan trọng nhất
                    LobbyBattleHeroButton(
                        enterKey = sessionKey,
                        delayMs = 80,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1.28f),
                        onClick = { triggerDeadButton("BATTLE") }
                    )

                    // Hàng 2: Cat Army & Enemy
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LobbyCommandTile(
                            title = "CAT ARMY",
                            subtitle = "Kho Mèo",
                            icon = LobbyIconKind.CAT_ARMY,
                            accentStart = Color(0xFF00B4DB),
                            accentEnd = Color(0xFF005AA7),
                            enterKey = sessionKey,
                            delayMs = 170,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = { triggerDeadButton("CAT ARMY") }
                        )
                        LobbyCommandTile(
                            title = "ENEMY",
                            subtitle = "Từ điển Quái",
                            icon = LobbyIconKind.ENEMY,
                            accentStart = Color(0xFFE53935),
                            accentEnd = Color(0xFF7B1FA2),
                            enterKey = sessionKey,
                            delayMs = 230,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = { triggerDeadButton("ENEMY") }
                        )
                    }

                    // Hàng 3: Stage & Combo
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LobbyCommandTile(
                            title = "STAGE",
                            subtitle = "Màn chơi",
                            icon = LobbyIconKind.STAGE,
                            accentStart = Color(0xFF00C896),
                            accentEnd = Color(0xFF00695C),
                            enterKey = sessionKey,
                            delayMs = 290,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = { triggerDeadButton("STAGE") }
                        )
                        LobbyCommandTile(
                            title = "COMBO",
                            subtitle = "Cat Combo",
                            icon = LobbyIconKind.COMBO,
                            accentStart = Color(0xFFFFB300),
                            accentEnd = Color(0xFFE65100),
                            enterKey = sessionKey,
                            delayMs = 350,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = { triggerDeadButton("COMBO") }
                        )
                    }
                }
            }
        }

        // 3. Thông báo phản hồi mượt phía dưới khi nhấn các nút chết
        AnimatedVisibility(
            visible = toastText != null,
            enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
            exit = fadeOut(tween(220)) + slideOutVertically(tween(220)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xDD101624))
                    .border(1.dp, Color(0x8864D2FF), RoundedCornerShape(20.dp))
                    .padding(horizontal = 18.dp, vertical = 7.dp)
            ) {
                Text(
                    text = toastText.orEmpty(),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun LobbyTopHudBar(
    enterKey: Int,
    bgmTitle: String?,
    isMuted: Boolean,
    hasFullAnimPacks: Boolean,
    onToggleMute: () -> Unit,
    onReroll: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    val progress = remember(enterKey) { Animatable(0f) }
    val density = LocalDensity.current

    LaunchedEffect(enterKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
        )
    }

    val slideY = with(density) { (-(1f - progress.value) * 34.dp.toPx()) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .graphicsLayer {
                translationY = slideY
                alpha = progress.value
            },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Góc trên-trái: Nhãn hệ thống
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xAA0C1322))
                .border(1.dp, Color(0x664FC3F7), RoundedCornerShape(6.dp))
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF4FC3F7))
            )
            Text(
                text = "HINA TBCBOOK",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.4.sp
            )
            if (!bgmTitle.isNullOrBlank()) {
                Text(
                    text = "• ♪ $bgmTitle",
                    color = Color(0xCC9AD8FF),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 170.dp)
                )
            }
        }

        // Góc trên-phải: Các nút tiện ích nhỏ (Âm thanh, Đổi ngẫu nhiên, Gói tài nguyên)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HudPillButton(
                label = if (isMuted) "Nhạc: Tắt" else "Nhạc: Bật",
                accent = if (isMuted) Color(0xFF90A4AE) else Color(0xFF4FC3F7),
                onClick = onToggleMute
            )
            HudPillButton(
                label = "Đổi ngẫu nhiên",
                accent = Color(0xFFFFCA28),
                onClick = onReroll
            )
            HudPillButton(
                label = if (hasFullAnimPacks) "Gói Anim ✓" else "Tải Full Anim",
                accent = if (hasFullAnimPacks) Color(0xFF66BB6A) else Color(0xFFFF7043),
                onClick = onOpenDownloads
            )
        }
    }
}

@Composable
private fun HudPillButton(
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "hudPillScale"
    )

    Box(
        modifier = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xB80C1322))
            .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun LobbyHeroStage(
    hero: LobbyHeroSelection?,
    lobbyMedia: LobbyMediaManager,
    enterKey: Int
) {
    val appear = remember(enterKey, hero?.bundle?.key) { Animatable(0f) }
    val density = LocalDensity.current

    LaunchedEffect(enterKey, hero?.bundle?.key) {
        appear.snapTo(0f)
        delay(120)
        appear.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing)
        )
    }

    if (hero == null) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x770A101E))
                .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text(
                text = "Chưa có gói Animation.\nBấm \"Tải Full Anim\" ở góc trên để hiện Uber / Legend.",
                color = Color(0xCCFFFFFF),
                fontSize = 12.sp
            )
        }
        return
    }

    val bundle = hero.bundle
    val idleAnim = remember(bundle.key) {
        bundle.animations[AnimType.IDLE]
            ?: bundle.animations[AnimType.WALK]
            ?: bundle.animations.values.firstOrNull()
    }
    val bounds = remember(bundle.key) { lobbyMedia.estimateVisualBounds(bundle) }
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

    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val risePx = with(density) { (1f - appear.value) * 24.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = appear.value
                translationY = risePx
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Quầng sáng mềm dưới chân nhân vật
            val glowW = size.width * 0.52f
            val glowH = 22f
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x554FC3F7), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.87f),
                    radius = glowW * 0.55f
                ),
                topLeft = Offset(size.width * 0.5f - glowW * 0.5f, size.height * 0.87f - glowH * 0.5f),
                size = Size(glowW, glowH)
            )

            // Tự tính tỉ lệ vừa khung giữa-trái, không bao giờ tràn sang che nút
            val availW = size.width * 0.86f
            val availH = size.height * 0.78f
            val fitScale = min(availW / bounds.width, availH / bounds.height).coerceIn(0.25f, 1.85f)

            // Lật ngang để Cat hướng mặt về phía trung tâm/cụm nút bên phải
            val originX = size.width * 0.5f + bounds.centerX * fitScale
            val originY = size.height * 0.86f - bounds.maxY * fitScale

            drawIntoCanvas { composeCanvas ->
                UnitAnimRenderer.drawUnitFrame(
                    canvas = composeCanvas.nativeCanvas,
                    bundle = bundle,
                    anim = idleAnim,
                    frame = currentFrame,
                    originX = originX,
                    originY = originY,
                    renderScale = fitScale,
                    flipHorizontal = true,
                    paint = paint
                )
            }
        }

        // Bảng tên nhỏ của Uber/Legend đặt sát đáy khung
        val badgeColor = if (hero.rarityLabel == "LEGEND") Color(0xFFCE93D8) else Color(0xFFFFCA28)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xAA080D18))
                .border(1.dp, badgeColor.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = hero.rarityLabel,
                color = badgeColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp
            )
            Text(
                text = hero.name,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 180.dp)
            )
        }
    }
}

@Composable
private fun LobbyRailButton(
    title: String,
    subtitle: String,
    icon: LobbyIconKind,
    enterKey: Int,
    delayMs: Int,
    onClick: () -> Unit
) {
    val enterProgress = remember(enterKey) { Animatable(0f) }
    val density = LocalDensity.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    LaunchedEffect(enterKey) {
        enterProgress.snapTo(0f)
        delay(delayMs.toLong())
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessLow)
        )
    }

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessMedium),
        label = "railScale"
    )
    val slideOffsetPx = with(density) { (-(1f - enterProgress.value) * 145.dp.toPx()) }
    val shape = remember { cutCornerShape(10.dp) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .graphicsLayer {
                translationX = slideOffsetPx
                alpha = enterProgress.value.coerceIn(0f, 1f)
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color(0xD8121D33), Color(0xBB0D1628))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0xCC64D2FF), Color(0x44FFFFFF))
                ),
                shape = shape
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        // Hiệu ứng lóe sáng nhẹ khi nhấn giữ
        if (pressed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x3364D2FF))
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(0x334FC3F7))
                    .border(1.dp, Color(0x8864D2FF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(16.dp)) {
                    drawLobbyGlyph(icon, Color(0xFFE1F5FE))
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.7.sp,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    color = Color(0xB8B0D4F1),
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LobbyBattleHeroButton(
    enterKey: Int,
    delayMs: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val enterProgress = remember(enterKey) { Animatable(0f) }
    val density = LocalDensity.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    LaunchedEffect(enterKey) {
        enterProgress.snapTo(0f)
        delay(delayMs.toLong())
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessLow)
        )
    }

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium),
        label = "battleScale"
    )

    val pulseTransition = rememberInfiniteTransition(label = "battlePulse")
    val glowAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "battleGlow"
    )

    val slideOffsetPx = with(density) { ((1f - enterProgress.value) * 210.dp.toPx()) }
    val shape = remember { cutCornerShape(16.dp) }

    Box(
        modifier = modifier
            .graphicsLayer {
                translationX = slideOffsetPx
                alpha = enterProgress.value.coerceIn(0f, 1f)
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFFFF6D00), Color(0xFFE53935), Color(0xFFB71C1C))
                )
            )
            .border(
                width = 2.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFFFFEE58).copy(alpha = glowAlpha),
                        Color(0xFFFFFFFF).copy(alpha = glowAlpha),
                        Color(0xFFFF9100).copy(alpha = glowAlpha)
                    )
                ),
                shape = shape
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        // Vệt trang trí chéo kiểu HUD game hành động
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stripe = Path().apply {
                moveTo(size.width * 0.62f, 0f)
                lineTo(size.width * 0.80f, 0f)
                lineTo(size.width * 0.64f, size.height)
                lineTo(size.width * 0.46f, size.height)
                close()
            }
            drawPath(stripe, color = Color(0x22FFFFFF))
        }

        if (pressed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x33FFFFFF))
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = "PRIORITY",
                    color = Color(0xFFFFF59D),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "BATTLE",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.5.sp
                )
                Text(
                    text = "Mô phỏng chiến trường",
                    color = Color(0xE6FFE0B2),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color(0x33FFFFFF))
                    .border(1.5.dp, Color(0xBBFFF59D), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(30.dp)) {
                    drawLobbyGlyph(LobbyIconKind.BATTLE, Color.White)
                }
            }
        }
    }
}

@Composable
private fun LobbyCommandTile(
    title: String,
    subtitle: String,
    icon: LobbyIconKind,
    accentStart: Color,
    accentEnd: Color,
    enterKey: Int,
    delayMs: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val enterProgress = remember(enterKey) { Animatable(0f) }
    val density = LocalDensity.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    LaunchedEffect(enterKey) {
        enterProgress.snapTo(0f)
        delay(delayMs.toLong())
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessLow)
        )
    }

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessMedium),
        label = "tileScale"
    )
    val slideOffsetPx = with(density) { ((1f - enterProgress.value) * 190.dp.toPx()) }
    val shape = remember { cutCornerShape(12.dp) }

    Box(
        modifier = modifier
            .graphicsLayer {
                translationX = slideOffsetPx
                alpha = enterProgress.value.coerceIn(0f, 1f)
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accentStart.copy(alpha = 0.85f),
                        accentEnd.copy(alpha = 0.90f)
                    )
                )
            )
            .border(1.2.dp, Color(0x99FFFFFF), shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        // Nhấn chìm tối nhẹ phần đáy cho chữ tương phản tốt
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to Color(0x77000000)
                    )
                )
        )

        if (pressed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x33FFFFFF))
            )
        }

        // Biểu tượng chìm trang trí góc trên-phải
        Canvas(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 10.dp)
                .size(26.dp)
                .alpha(0.85f)
        ) {
            drawLobbyGlyph(icon, Color.White)
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 11.dp, vertical = 9.dp)
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                maxLines = 1
            )
            Text(
                text = subtitle,
                color = Color(0xDDFFFFFF),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun DrawScope.drawLobbyGlyph(kind: LobbyIconKind, color: Color) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(width = (w * 0.11f).coerceAtLeast(2.2f))

    when (kind) {
        LobbyIconKind.BATTLE -> {
            // Hai thanh kiếm bắt chéo
            drawLine(color, Offset(w * 0.18f, h * 0.82f), Offset(w * 0.82f, h * 0.18f), stroke.width)
            drawLine(color, Offset(w * 0.82f, h * 0.82f), Offset(w * 0.18f, h * 0.18f), stroke.width)
            drawLine(color, Offset(w * 0.14f, h * 0.64f), Offset(w * 0.36f, h * 0.86f), stroke.width * 0.9f)
            drawLine(color, Offset(w * 0.86f, h * 0.64f), Offset(w * 0.64f, h * 0.86f), stroke.width * 0.9f)
        }
        LobbyIconKind.CAT_ARMY -> {
            // Đầu mèo tối giản
            val path = Path().apply {
                moveTo(w * 0.18f, h * 0.45f)
                lineTo(w * 0.22f, h * 0.15f)
                lineTo(w * 0.42f, h * 0.32f)
                lineTo(w * 0.58f, h * 0.32f)
                lineTo(w * 0.78f, h * 0.15f)
                lineTo(w * 0.82f, h * 0.45f)
                lineTo(w * 0.74f, h * 0.82f)
                lineTo(w * 0.26f, h * 0.82f)
                close()
            }
            drawPath(path, color = color, style = stroke)
            drawCircle(color, radius = w * 0.06f, center = Offset(w * 0.38f, h * 0.56f))
            drawCircle(color, radius = w * 0.06f, center = Offset(w * 0.62f, h * 0.56f))
        }
        LobbyIconKind.ENEMY -> {
            // Sừng quái & mắt dữ
            val shield = Path().apply {
                moveTo(w * 0.18f, h * 0.25f)
                lineTo(w * 0.50f, h * 0.14f)
                lineTo(w * 0.82f, h * 0.25f)
                lineTo(w * 0.75f, h * 0.78f)
                lineTo(w * 0.50f, h * 0.88f)
                lineTo(w * 0.25f, h * 0.78f)
                close()
            }
            drawPath(shield, color = color, style = stroke)
            drawLine(color, Offset(w * 0.32f, h * 0.46f), Offset(w * 0.46f, h * 0.54f), stroke.width)
            drawLine(color, Offset(w * 0.68f, h * 0.46f), Offset(w * 0.54f, h * 0.54f), stroke.width)
        }
        LobbyIconKind.STAGE -> {
            // Cờ bản đồ màn chơi
            drawLine(color, Offset(w * 0.24f, h * 0.16f), Offset(w * 0.24f, h * 0.86f), stroke.width)
            val flag = Path().apply {
                moveTo(w * 0.24f, h * 0.20f)
                lineTo(w * 0.82f, h * 0.34f)
                lineTo(w * 0.24f, h * 0.52f)
                close()
            }
            drawPath(flag, color = color)
        }
        LobbyIconKind.COMBO -> {
            // 3 vòng liên kết Combo
            drawCircle(color, radius = w * 0.18f, center = Offset(w * 0.30f, h * 0.62f), style = stroke)
            drawCircle(color, radius = w * 0.18f, center = Offset(w * 0.70f, h * 0.62f), style = stroke)
            drawCircle(color, radius = w * 0.18f, center = Offset(w * 0.50f, h * 0.32f), style = stroke)
        }
        LobbyIconKind.MEDAL -> {
            // Huy chương
            drawCircle(color, radius = w * 0.28f, center = Offset(w * 0.50f, h * 0.56f), style = stroke)
            drawLine(color, Offset(w * 0.36f, h * 0.14f), Offset(w * 0.50f, h * 0.30f), stroke.width)
            drawLine(color, Offset(w * 0.64f, h * 0.14f), Offset(w * 0.50f, h * 0.30f), stroke.width)
        }
        LobbyIconKind.RANK -> {
            // Vương miện User Rank
            val crown = Path().apply {
                moveTo(w * 0.14f, h * 0.76f)
                lineTo(w * 0.18f, h * 0.30f)
                lineTo(w * 0.38f, h * 0.52f)
                lineTo(w * 0.50f, h * 0.22f)
                lineTo(w * 0.62f, h * 0.52f)
                lineTo(w * 0.82f, h * 0.30f)
                lineTo(w * 0.86f, h * 0.76f)
                close()
            }
            drawPath(crown, color = color, style = stroke)
        }
        LobbyIconKind.BANNER -> {
            // Ngôi sao sự kiện Gacha / Banner
            val diamond = Path().apply {
                moveTo(w * 0.50f, h * 0.10f)
                lineTo(w * 0.64f, h * 0.38f)
                lineTo(w * 0.90f, h * 0.50f)
                lineTo(w * 0.64f, h * 0.62f)
                lineTo(w * 0.50f, h * 0.90f)
                lineTo(w * 0.36f, h * 0.62f)
                lineTo(w * 0.10f, h * 0.50f)
                lineTo(w * 0.36f, h * 0.38f)
                close()
            }
            drawPath(diamond, color = color, style = stroke)
        }
        LobbyIconKind.SEED -> {
            // Lăng kính / xí ngầu tra Seed
            drawRect(color, topLeft = Offset(w * 0.18f, h * 0.18f), size = Size(w * 0.64f, h * 0.64f), style = stroke)
            drawCircle(color, radius = w * 0.07f, center = Offset(w * 0.36f, h * 0.36f))
            drawCircle(color, radius = w * 0.07f, center = Offset(w * 0.64f, h * 0.64f))
            drawCircle(color, radius = w * 0.07f, center = Offset(w * 0.50f, h * 0.50f))
        }
    }
}
