package com.hina.tbcbook.ui.lobby

import android.content.Context
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.ui.formation.FormationRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class BattleModeCardKind {
    CAT_SOLOS, RANKING, STORY_MODE
}

private data class BattleModeArtworks(
    val catSolos: ImageBitmap? = null,
    val ranking: ImageBitmap? = null,
    val storyMode: ImageBitmap? = null
)

private val TBC_OVERLAY_TOP = Color(0xDE160C05)
private val TBC_OVERLAY_MID = Color(0xE3241409)
private val TBC_OVERLAY_BOT = Color(0xEA140A04)
private val TBC_CARD_TITLE = Color(0xFF231105)
private val TBC_CARD_SUB = Color(0xFF5A381E)

private fun loadFirstMatchingAssetBitmap(context: Context, baseNames: List<String>): ImageBitmap? {
    val folders = listOf("battle/", "story/", "", "lobby/", "images/")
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

private fun loadBattleModeArtworks(context: Context): BattleModeArtworks {
    return BattleModeArtworks(
        catSolos = loadFirstMatchingAssetBitmap(
            context,
            listOf("cat_solos", "catsolos", "cat_solo", "battle_cat_solos", "battle_1")
        ),
        ranking = loadFirstMatchingAssetBitmap(
            context,
            listOf("ranking", "rank", "battle_ranking", "battle_2")
        ),
        storyMode = loadFirstMatchingAssetBitmap(
            context,
            listOf("story_mode", "storymode", "story", "bahamut_story", "custom_map", "custommap", "custom", "battle_3")
        )
    )
}

@Composable
fun MainLobbyScreen(
    catGroups: List<CatGroup>,
    animLoader: AnimPackLoader?,
    lobbyMedia: LobbyMediaManager,
    hasFullAnimPacks: Boolean,
    visitTrigger: Int,
    onOpenDownloads: () -> Unit,
    onOpenCatArmy: () -> Unit = {},
    onOpenShop: () -> Unit = {},
    onOpenFormation: () -> Unit = {},
    onOpenCatSolos: () -> Unit = {},
    onOpenStoryMode: () -> Unit = {}
) {
    val context = LocalContext.current
    val repository = remember(context) { FormationRepository(context) }

    var refreshNonce by remember { mutableIntStateOf(0) }
    val sessionKey = visitTrigger * 1000 + refreshNonce

    // Đồng bộ XP thật, Catfood thật & trạng thái mở khóa SHOP mỗi khi quay lại Sảnh
    var formationSnapshot by remember(visitTrigger, catGroups.size) {
        mutableStateOf(repository.loadSnapshot(catGroups))
    }

    var bgBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var hero by remember { mutableStateOf<LobbyHeroSelection?>(null) }
    var currencyIcons by remember { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    var buttonIcons by remember { mutableStateOf(LobbyButtonIcons()) }
    var battleArtworks by remember { mutableStateOf(BattleModeArtworks()) }
    var isMuted by remember { mutableStateOf(lobbyMedia.isMuted) }
    var toastText by remember { mutableStateOf<String?>(null) }
    var showBattleMenu by remember { mutableStateOf(false) }

    LaunchedEffect(visitTrigger) {
        showBattleMenu = false
        formationSnapshot = repository.loadSnapshot(catGroups)
    }

    LaunchedEffect(Unit) {
        currencyIcons = withContext(Dispatchers.IO) { lobbyMedia.loadCurrencyIcons(maxCount = 2) }
        buttonIcons = withContext(Dispatchers.IO) { lobbyMedia.loadButtonIcons() }
        battleArtworks = withContext(Dispatchers.IO) { loadBattleModeArtworks(context) }
    }

    LaunchedEffect(sessionKey, catGroups.size) {
        val loadedBg = withContext(Dispatchers.IO) { lobbyMedia.loadRandomBackground() }
        val loadedHero = withContext(Dispatchers.IO) {
            lobbyMedia.pickRandomUberOrLegendHero(catGroups, animLoader)
        }
        withContext(Dispatchers.IO) { lobbyMedia.startRandomBgm() }
        bgBitmap = loadedBg
        hero = loadedHero
    }

    LaunchedEffect(toastText) {
        if (toastText != null) {
            delay(1700)
            toastText = null
        }
    }

    fun triggerDeadButton(name: String) {
        toastText = "$name — Sắp mở khóa ở đợt tiếp theo!"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1C130C))
    ) {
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
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF4F3822), Color(0xFF2B1C11), Color(0xFF140C07))
                        )
                    )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x75120A04),
                        0.22f to Color(0x14000000),
                        0.72f to Color(0x18000000),
                        1.0f to Color(0x96140A04)
                    )
                )
        )

        CenterHeroStageLayer(
            hero = hero,
            enterKey = sessionKey
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            LobbyTopComicBar(
                enterKey = sessionKey,
                catIcon = buttonIcons.catIcon,
                currencyIcons = currencyIcons,
                currentXp = formationSnapshot.totalXp,
                currentCatfood = formationSnapshot.catfood,
                isMuted = isMuted,
                hasFullAnimPacks = hasFullAnimPacks,
                onToggleMute = {
                    isMuted = !isMuted
                    lobbyMedia.isMuted = isMuted
                    if (!isMuted) lobbyMedia.playButtonClick()
                },
                onReroll = {
                    lobbyMedia.playButtonClick()
                    refreshNonce++
                },
                onOpenDownloads = {
                    lobbyMedia.playButtonClick()
                    onOpenDownloads()
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
            )

            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(top = 48.dp, bottom = 74.dp)
                    .width(74.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val leftCards = listOf(
                    Triple("MEDAL", Color(0xFFFFCA28), LobbyIconKind.MEDAL),
                    Triple("RANK", Color(0xFFFF8F00), LobbyIconKind.RANK),
                    Triple("BANNER", Color(0xFFEC407A), LobbyIconKind.BANNER),
                    Triple("SEED", Color(0xFF26C6DA), LobbyIconKind.SEED)
                )
                leftCards.forEachIndexed { idx, (label, accent, icon) ->
                    ComicSideSquareButton(
                        label = label,
                        accentColor = accent,
                        icon = icon,
                        enterKey = sessionKey,
                        delayMs = 80 + idx * 65,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 42.dp, max = 56.dp),
                        onClick = {
                            lobbyMedia.playButtonClick()
                            triggerDeadButton(label)
                        }
                    )
                }
            }

            val activeHero = hero
            if (activeHero != null) {
                HeroNamePlate(
                    hero = activeHero,
                    enterKey = sessionKey,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 78.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xD82A170B))
                        .border(2.5.dp, TBC_GOLD_MID, RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    OutlinedComicText(
                        text = "Bấm nút ANIM góc trên để tải Full Animation",
                        fontSize = 13.sp,
                        fillColor = TBC_GOLD_TOP,
                        strokeWidthDp = 2.6.dp
                    )
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(70.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(60.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ComicBottomDockButton(
                        title = "CAT ARMY",
                        icon = LobbyIconKind.CAT_ARMY,
                        customSilhouetteIcon = buttonIcons.catIcon,
                        topColor = TBC_GOLD_TOP,
                        midColor = TBC_GOLD_MID,
                        botColor = TBC_GOLD_BOT,
                        enterKey = sessionKey,
                        delayMs = 140,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = {
                            lobbyMedia.playButtonClick()
                            onOpenCatArmy()
                        }
                    )

                    // Đổi nút thứ 2 thành SHOP (mở khóa qua SHOP_FORCE_UNLOCKED_FOR_TEST hoặc hoàn thành Chap 2)
                    val shopUnlocked = formationSnapshot.isShopUnlocked
                    ComicBottomDockButton(
                        title = "SHOP",
                        icon = LobbyIconKind.SHOP,
                        topColor = Color(0xFF80CBC4),
                        midColor = Color(0xFF00897B),
                        botColor = Color(0xFF004D40),
                        enterKey = sessionKey,
                        delayMs = 185,
                        isLocked = !shopUnlocked,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = {
                            lobbyMedia.playButtonClick()
                            if (shopUnlocked) {
                                onOpenShop()
                            } else {
                                toastText = "SHOP — Hoàn thành Chương 2 để mở khóa!"
                            }
                        }
                    )

                    ComicBottomDockButton(
                        title = "ENEMY",
                        icon = LobbyIconKind.ENEMY,
                        customSilhouetteIcon = buttonIcons.dogIcon,
                        topColor = Color(0xFFFF7961),
                        midColor = Color(0xFFE53935),
                        botColor = Color(0xFFB71C1C),
                        enterKey = sessionKey,
                        delayMs = 210,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = {
                            lobbyMedia.playButtonClick()
                            triggerDeadButton("ENEMY")
                        }
                    )
                    ComicBottomDockButton(
                        title = "STAGE",
                        icon = LobbyIconKind.STAGE,
                        topColor = Color(0xFF69F0AE),
                        midColor = Color(0xFF00C853),
                        botColor = Color(0xFF00796B),
                        enterKey = sessionKey,
                        delayMs = 270,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = {
                            lobbyMedia.playButtonClick()
                            triggerDeadButton("STAGE")
                        }
                    )
                    ComicBottomDockButton(
                        title = "COMBO",
                        icon = LobbyIconKind.COMBO,
                        topColor = Color(0xFF80D8FF),
                        midColor = Color(0xFF039BE5),
                        botColor = Color(0xFF1565C0),
                        enterKey = sessionKey,
                        delayMs = 330,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = {
                            lobbyMedia.playButtonClick()
                            triggerDeadButton("COMBO")
                        }
                    )
                }

                ComicBattlePlayButton(
                    enterKey = sessionKey,
                    delayMs = 110,
                    modifier = Modifier
                        .width(184.dp)
                        .fillMaxHeight(),
                    onClick = {
                        lobbyMedia.playButtonClick()
                        showBattleMenu = true
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = toastText != null,
            enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { -it / 2 },
            exit = fadeOut(tween(200)) + slideOutVertically(tween(200)) { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 54.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(TBC_WOOD_DARK.copy(alpha = 0.94f))
                    .border(2.5.dp, TBC_GOLD_MID, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                OutlinedComicText(
                    text = toastText.orEmpty(),
                    fontSize = 12.sp,
                    fillColor = TBC_GOLD_TOP,
                    strokeWidthDp = 2.4.dp
                )
            }
        }

        BattleModeSelectOverlay(
            visible = showBattleMenu,
            artworks = battleArtworks,
            onDismiss = {
                lobbyMedia.playButtonClick()
                showBattleMenu = false
            },
            onOpenCatSolos = {
                lobbyMedia.playButtonClick()
                onOpenCatSolos()
            },
            onOpenStoryMode = {
                lobbyMedia.playButtonClick()
                onOpenStoryMode()
            },
            onCardTap = { lobbyMedia.playButtonClick() }
        )
    }
}

@Composable
private fun BattleModeSelectOverlay(
    visible: Boolean,
    artworks: BattleModeArtworks,
    onDismiss: () -> Unit,
    onOpenCatSolos: () -> Unit,
    onOpenStoryMode: () -> Unit,
    onCardTap: () -> Unit
) {
    BackHandler(enabled = visible) {
        onDismiss()
    }

    val headerAnim = remember { Animatable(0f) }
    val cardAnims = remember { List(3) { Animatable(0f) } }
    val density = LocalDensity.current
    val slideStartPx = with(density) { 540.dp.toPx() }
    val headerSlidePx = with(density) { 16.dp.toPx() }

    LaunchedEffect(visible) {
        if (visible) {
            headerAnim.snapTo(0f)
            cardAnims.forEach { it.snapTo(0f) }

            launch {
                headerAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                )
            }

            cardAnims.forEachIndexed { idx, anim ->
                launch {
                    delay(40L + idx * 75L)
                    anim.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.74f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
            }
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(150))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(TBC_OVERLAY_TOP, TBC_OVERLAY_MID, TBC_OVERLAY_BOT)
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val hProg = headerAnim.value
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .padding(bottom = 12.dp)
                        .graphicsLayer {
                            alpha = hProg.coerceIn(0f, 1f)
                            translationY = -(1f - hProg) * headerSlidePx
                            scaleX = 0.90f + 0.10f * hProg
                            scaleY = 0.90f + 0.10f * hProg
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(TBC_GOLD_TOP, TBC_GOLD_MID, TBC_GOLD_BOT)
                                )
                            )
                            .border(2.4.dp, TBC_INK, RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(20.dp)) {
                            drawBattleModeHeaderIcon(TBC_INK)
                        }
                    }

                    OutlinedComicText(
                        text = "BATTLE",
                        fontSize = 24.sp,
                        fillColor = TBC_GOLD_TOP,
                        strokeWidthDp = 4.dp,
                        shadowOffsetDp = 2.dp,
                        letterSpacing = 1.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .graphicsLayer {
                            scaleX = hProg.coerceIn(0f, 1f)
                            alpha = hProg.coerceIn(0f, 1f)
                        }
                        .background(TBC_GOLD_MID.copy(alpha = 0.55f))
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val p0 = cardAnims[0].value
                    TbcBattleModeCard(
                        title = "Cat Solos",
                        subtitle = "Solo unit combat & stage clear",
                        kind = BattleModeCardKind.CAT_SOLOS,
                        artwork = artworks.catSolos,
                        accentColor = TBC_GOLD_BOT,
                        fallbackTint = Color(0xFFFFD54F),
                        modifier = Modifier
                            .weight(1f)
                            .height(156.dp)
                            .graphicsLayer {
                                translationX = (1f - p0) * slideStartPx
                                alpha = (p0 * 1.35f).coerceIn(0f, 1f)
                            },
                        onClick = onOpenCatSolos
                    )

                    val p1 = cardAnims[1].value
                    TbcBattleModeCard(
                        title = "Ranking",
                        subtitle = "Compare & rank unit power",
                        kind = BattleModeCardKind.RANKING,
                        artwork = artworks.ranking,
                        accentColor = Color(0xFFE53935),
                        fallbackTint = Color(0xFFFF8A65),
                        modifier = Modifier
                            .weight(1f)
                            .height(156.dp)
                            .graphicsLayer {
                                translationX = (1f - p1) * slideStartPx
                                alpha = (p1 * 1.35f).coerceIn(0f, 1f)
                            },
                        onClick = onCardTap
                    )

                    val p2 = cardAnims[2].value
                    TbcBattleModeCard(
                        title = "Story Mode",
                        subtitle = "Story chapters & chronicles",
                        kind = BattleModeCardKind.STORY_MODE,
                        artwork = artworks.storyMode,
                        accentColor = Color(0xFF00A859),
                        fallbackTint = Color(0xFF81C784),
                        modifier = Modifier
                            .weight(1f)
                            .height(156.dp)
                            .graphicsLayer {
                                translationX = (1f - p2) * slideStartPx
                                alpha = (p2 * 1.35f).coerceIn(0f, 1f)
                            },
                        onClick = onOpenStoryMode
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .graphicsLayer {
                            scaleX = hProg.coerceIn(0f, 1f)
                            alpha = hProg.coerceIn(0f, 1f)
                        }
                        .background(TBC_GOLD_MID.copy(alpha = 0.55f))
                )
            }
        }
    }
}

@Composable
private fun TbcBattleModeCard(
    title: String,
    subtitle: String,
    kind: BattleModeCardKind,
    artwork: ImageBitmap?,
    accentColor: Color,
    fallbackTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    val skewPx = with(density) { 8.dp.toPx() }
    val radiusPx = with(density) { 10.dp.toPx() }
    val cardShape = remember(skewPx, radiusPx) { roundedSlantedCardShape(skewPx, radiusPx) }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scope = rememberCoroutineScope()
    val tapFlash = remember { Animatable(0f) }

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessHigh),
        label = "tbcModeCardScale"
    )
    val pressShift by animateDpAsState(
        targetValue = if (pressed) 3.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "tbcModeCardShift"
    )

    val highlight = maxOf(if (pressed) 1f else 0f, tapFlash.value)
    val dynamicScale = pressScale * (1f - 0.03f * tapFlash.value)
    val dynamicShiftX = pressShift + (2.dp * tapFlash.value)
    val dynamicShiftY = pressShift + (2.5.dp * tapFlash.value)
    val borderColor = lerp(TBC_INK, TBC_GOLD_TOP, highlight)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = dynamicScale
                scaleY = dynamicScale
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    scope.launch {
                        tapFlash.snapTo(1f)
                        tapFlash.animateTo(0f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
                    }
                    onClick()
                }
            )
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 3.dp, y = 4.dp)
                .clip(cardShape)
                .background(TBC_INK)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = dynamicShiftX, y = dynamicShiftY)
                .clip(cardShape)
                .background(TBC_CREAM_TOP)
                .border(2.6.dp, borderColor, cardShape)
        ) {
            if (artwork != null) {
                Image(
                    bitmap = artwork,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.78f)
                        .align(Alignment.BottomCenter)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.66f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    TBC_CREAM_TOP,
                                    fallbackTint.copy(alpha = 0.42f),
                                    fallbackTint.copy(alpha = 0.72f)
                                )
                            )
                        )
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.00f to TBC_CREAM_TOP,
                            0.34f to Color(0xF5FFF8DC),
                            0.55f to Color(0x66FFF8DC),
                            0.85f to Color.Transparent,
                            1.00f to Color.Transparent
                        )
                    )
            )

            if (highlight > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    TBC_GOLD_TOP.copy(alpha = 0.42f * highlight),
                                    TBC_GOLD_MID.copy(alpha = 0.24f * highlight)
                                )
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 15.dp, end = 12.dp, top = 11.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Canvas(modifier = Modifier.size(19.dp)) {
                        drawBattleCardMiniIcon(kind, TBC_CARD_TITLE, accentColor)
                    }

                    Text(
                        text = title,
                        color = TBC_CARD_TITLE,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(11.dp)
                            .background(accentColor)
                    )
                    Text(
                        text = subtitle,
                        color = TBC_CARD_SUB,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawBattleModeHeaderIcon(inkColor: Color) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(width = w * 0.15f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawLine(inkColor, Offset(w * 0.18f, h * 0.82f), Offset(w * 0.82f, h * 0.18f), stroke.width, StrokeCap.Round)
    drawLine(inkColor, Offset(w * 0.82f, h * 0.82f), Offset(w * 0.18f, h * 0.18f), stroke.width, StrokeCap.Round)
    drawLine(inkColor, Offset(w * 0.14f, h * 0.60f), Offset(w * 0.40f, h * 0.86f), stroke.width * 0.85f, StrokeCap.Round)
    drawLine(inkColor, Offset(w * 0.86f, h * 0.60f), Offset(w * 0.60f, h * 0.86f), stroke.width * 0.85f, StrokeCap.Round)
}

private fun DrawScope.drawBattleCardMiniIcon(
    kind: BattleModeCardKind,
    primaryColor: Color,
    accentColor: Color
) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    when (kind) {
        BattleModeCardKind.CAT_SOLOS -> {
            drawLine(primaryColor, Offset(w * 0.24f, h * 0.16f), Offset(w * 0.24f, h * 0.86f), stroke.width, StrokeCap.Round)
            val flag = Path().apply {
                moveTo(w * 0.26f, h * 0.20f)
                lineTo(w * 0.84f, h * 0.20f)
                lineTo(w * 0.72f, h * 0.37f)
                lineTo(w * 0.84f, h * 0.54f)
                lineTo(w * 0.26f, h * 0.54f)
                close()
            }
            drawPath(flag, color = accentColor.copy(alpha = 0.45f))
            drawPath(flag, color = primaryColor, style = stroke)
        }
        BattleModeCardKind.RANKING -> {
            val crown = Path().apply {
                moveTo(w * 0.14f, h * 0.76f)
                lineTo(w * 0.18f, h * 0.30f)
                lineTo(w * 0.38f, h * 0.50f)
                lineTo(w * 0.50f, h * 0.22f)
                lineTo(w * 0.62f, h * 0.50f)
                lineTo(w * 0.82f, h * 0.30f)
                lineTo(w * 0.86f, h * 0.76f)
                close()
            }
            drawPath(crown, color = accentColor.copy(alpha = 0.45f))
            drawPath(crown, color = primaryColor, style = stroke)
        }
        BattleModeCardKind.STORY_MODE -> {
            val leftPage = Path().apply {
                moveTo(w * 0.14f, h * 0.22f)
                lineTo(w * 0.50f, h * 0.30f)
                lineTo(w * 0.50f, h * 0.82f)
                lineTo(w * 0.14f, h * 0.74f)
                close()
            }
            val rightPage = Path().apply {
                moveTo(w * 0.86f, h * 0.22f)
                lineTo(w * 0.50f, h * 0.30f)
                lineTo(w * 0.50f, h * 0.82f)
                lineTo(w * 0.86f, h * 0.74f)
                close()
            }
            drawPath(leftPage, color = accentColor.copy(alpha = 0.40f))
            drawPath(rightPage, color = accentColor.copy(alpha = 0.40f))
            drawPath(leftPage, color = primaryColor, style = stroke)
            drawPath(rightPage, color = primaryColor, style = stroke)
        }
    }
}
