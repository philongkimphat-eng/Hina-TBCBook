package com.hina.tbcbook.ui.lobby

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.anim.UnitAnimRenderer
import com.hina.tbcbook.core.stats.CatGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

private enum class LobbyIconKind {
    BATTLE, CAT_ARMY, ENEMY, STAGE, COMBO, MEDAL, RANK, BANNER, SEED, MUSIC, REROLL, PACK
}

private enum class BattleModeCardKind {
    CAT_SOLOS, RANKING, STORY_MODE
}

private data class BattleModeArtworks(
    val catSolos: ImageBitmap? = null,
    val ranking: ImageBitmap? = null,
    val storyMode: ImageBitmap? = null
)

private val TBC_INK = Color(0xFF1A0F07)
private val TBC_GOLD_TOP = Color(0xFFFFE75A)
private val TBC_GOLD_MID = Color(0xFFFFB703)
private val TBC_GOLD_BOT = Color(0xFFF07C00)
private val TBC_ORANGE_HOT = Color(0xFFFF5E00)
private val TBC_WOOD_DARK = Color(0xFF3A2010)
private val TBC_WOOD_MID = Color(0xFF5A341B)
private val TBC_CREAM_TOP = Color(0xFFFFF8DC)
private val TBC_CREAM_BOT = Color(0xFFEED89B)

private val TBC_OVERLAY_TOP = Color(0xDE160C05)
private val TBC_OVERLAY_MID = Color(0xE3241409)
private val TBC_OVERLAY_BOT = Color(0xEA140A04)
private val TBC_CARD_TITLE = Color(0xFF231105)
private val TBC_CARD_SUB = Color(0xFF5A381E)

private fun slantedRibbonShape(skewPx: Float): Shape = GenericShape { size, _ ->
    val s = skewPx.coerceIn(0f, size.width * 0.20f)
    moveTo(s, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - s, size.height)
    lineTo(0f, size.height)
    close()
}

private fun roundedSlantedCardShape(skewPx: Float, radiusPx: Float): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val s = skewPx.coerceIn(0f, w * 0.12f)
    val r = radiusPx.coerceIn(0f, min(w, h) * 0.2f)

    val tlX = s; val tlY = 0f
    val trX = w; val trY = 0f
    val brX = w - s; val brY = h
    val blX = 0f; val blY = h

    moveTo(tlX + r, tlY)
    lineTo(trX - r, trY)
    quadraticTo(trX, trY, trX - (s / h) * r, trY + r)
    lineTo(brX + (s / h) * r, brY - r)
    quadraticTo(brX, brY, brX - r, brY)
    lineTo(blX + r, blY)
    quadraticTo(blX, blY, blX + (s / h) * r, blY - r)
    lineTo(tlX - (s / h) * r, tlY + r)
    quadraticTo(tlX, tlY, tlX + r, tlY)
    close()
}

private fun comicCardShape(tiltPx: Float): Shape = GenericShape { size, _ ->
    val t = tiltPx.coerceIn(0f, size.width * 0.14f)
    moveTo(t * 0.35f, 0f)
    lineTo(size.width, t * 0.45f)
    lineTo(size.width - t * 0.55f, size.height)
    lineTo(0f, size.height - t * 0.35f)
    close()
}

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
    onOpenCatSolos: () -> Unit = {},
    onOpenStoryMode: () -> Unit = {}
) {
    val context = LocalContext.current
    var refreshNonce by remember { mutableIntStateOf(0) }
    val sessionKey = visitTrigger * 1000 + refreshNonce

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
            delay(1600)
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
                        delayMs = 150,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = {
                            lobbyMedia.playButtonClick()
                            onOpenCatArmy()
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

@Composable
private fun WhiteOutlinedSilhouetteIcon(
    bitmap: ImageBitmap,
    modifier: Modifier = Modifier,
    outlineColor: Color = TBC_INK,
    outlineWidthDp: Dp = 1.6.dp
) {
    val outlineFilter = remember(outlineColor) {
        ColorFilter.tint(outlineColor, BlendMode.SrcIn)
    }
    val whiteFilter = remember {
        ColorFilter.tint(Color.White, BlendMode.SrcIn)
    }
    val diag = outlineWidthDp * 0.72f

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        val offsets = listOf(
            -outlineWidthDp to 0.dp,
            outlineWidthDp to 0.dp,
            0.dp to -outlineWidthDp,
            0.dp to outlineWidthDp,
            -diag to -diag,
            diag to -diag,
            -diag to diag,
            diag to diag
        )
        for ((ox, oy) in offsets) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = outlineFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(outlineWidthDp)
                    .offset(x = ox, y = oy)
            )
        }
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = whiteFilter,
            modifier = Modifier
                .fillMaxSize()
                .padding(outlineWidthDp)
        )
    }
}

@Composable
private fun CenterHeroStageLayer(
    hero: LobbyHeroSelection?,
    enterKey: Int
) {
    val infinite = rememberInfiniteTransition(label = "stageAmbiance")
    val ambientPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambientPhase"
    )
    val spotlightPulse by infinite.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "spotlightPulse"
    )

    val bundle = hero?.bundle
    val idleAnim = remember(bundle?.key) {
        bundle?.animations?.get(AnimType.IDLE)
            ?: bundle?.animations?.get(AnimType.WALK)
            ?: bundle?.animations?.values?.firstOrNull()
    }
    val bounds = remember(bundle?.key, idleAnim) {
        if (bundle != null) UnitAnimRenderer.measureAnimBounds(bundle, idleAnim) else null
    }
    val totalFrames = (idleAnim?.totalFrames ?: 1).coerceAtLeast(1)

    val appear = remember(enterKey, bundle?.key) { Animatable(0f) }
    var currentFrame by remember(bundle?.key) { mutableFloatStateOf(0f) }

    LaunchedEffect(enterKey, bundle?.key) {
        appear.snapTo(0f)
        delay(80)
        appear.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessLow)
        )
    }

    LaunchedEffect(bundle?.key, idleAnim) {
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

    Canvas(modifier = Modifier.fillMaxSize()) {
        val stageCenterX = size.width * 0.50f
        val topSafe = 54.dp.toPx()
        val groundY = size.height - 98.dp.toPx()
        val openHeight = (groundY - topSafe).coerceAtLeast(size.height * 0.50f)
        val frameHalfW = (size.width * 0.30f).coerceAtLeast(130.dp.toPx())

        val cornerLen = 16.dp.toPx()
        val bracketStroke = 2.2.dp.toPx()
        val bracketColor = Color(0x80FFF3C4)
        val bLeft = stageCenterX - frameHalfW
        val bRight = stageCenterX + frameHalfW
        val bTop = topSafe + 6.dp.toPx()
        val bBot = groundY + 12.dp.toPx()

        drawLine(bracketColor, Offset(bLeft, bTop), Offset(bLeft + cornerLen, bTop), bracketStroke)
        drawLine(bracketColor, Offset(bLeft, bTop), Offset(bLeft, bTop + cornerLen), bracketStroke)
        drawLine(bracketColor, Offset(bRight, bTop), Offset(bRight - cornerLen, bTop), bracketStroke)
        drawLine(bracketColor, Offset(bRight, bTop), Offset(bRight, bTop + cornerLen), bracketStroke)
        drawLine(bracketColor, Offset(bLeft, bBot), Offset(bLeft + cornerLen, bBot), bracketStroke)
        drawLine(bracketColor, Offset(bLeft, bBot), Offset(bLeft, bBot - cornerLen), bracketStroke)
        drawLine(bracketColor, Offset(bRight, bBot), Offset(bRight - cornerLen, bBot), bracketStroke)
        drawLine(bracketColor, Offset(bRight, bBot), Offset(bRight, bBot - cornerLen), bracketStroke)

        val glowW = (frameHalfW * 1.15f).coerceAtLeast(120f)
        val glowH = 22.dp.toPx()
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x99FFD54F).copy(alpha = 0.60f * spotlightPulse),
                    Color(0x44FF8F00),
                    Color.Transparent
                ),
                center = Offset(stageCenterX, groundY),
                radius = (glowW * 0.54f).coerceAtLeast(1f)
            ),
            topLeft = Offset(stageCenterX - glowW * 0.5f, groundY - glowH * 0.5f),
            size = Size(glowW, glowH)
        )

        for (i in 0 until 8) {
            val frac = (ambientPhase + i * 0.135f) % 1f
            val px = stageCenterX + ((i % 4) - 1.5f) * (frameHalfW * 0.45f) +
                sin((frac * 2.0 * PI + i).toDouble()).toFloat() * 14.dp.toPx()
            val py = groundY - frac * openHeight * 0.88f
            val alpha = (sin(frac * PI).toFloat() * 0.65f).coerceIn(0f, 0.7f)
            val radius = (2.2f + (i % 3) * 1.1f).dp.toPx()
            drawCircle(
                color = if (i % 2 == 0) TBC_GOLD_TOP.copy(alpha = alpha) else Color.White.copy(alpha = alpha),
                radius = radius,
                center = Offset(px, py)
            )
        }

        if (bundle != null && bounds != null) {
            val bw = bounds.width().coerceAtLeast(32f)
            val bh = bounds.height().coerceAtLeast(32f)
            val targetW = size.width * 0.54f
            val targetH = openHeight * 0.96f
            val baseScale = min(targetW / bw, targetH / bh)
                .coerceIn(0.24f * this.density, 1.60f * this.density)
            val animatedScale = baseScale * (0.86f + 0.14f * appear.value)

            val originX = stageCenterX - bounds.centerX() * animatedScale
            val originY = groundY - bounds.bottom * animatedScale

            drawIntoCanvas { composeCanvas ->
                UnitAnimRenderer.drawUnitFrame(
                    canvas = composeCanvas.nativeCanvas,
                    bundle = bundle,
                    anim = idleAnim,
                    frame = currentFrame,
                    originX = originX,
                    originY = originY,
                    renderScale = animatedScale,
                    flipHorizontal = false,
                    paint = paint
                )
            }
        }
    }
}

@Composable
private fun HeroNamePlate(
    hero: LobbyHeroSelection,
    enterKey: Int,
    modifier: Modifier = Modifier
) {
    val enter = remember(enterKey, hero.bundle.key) { Animatable(0f) }
    val skewPx = with(LocalDensity.current) { 10.dp.toPx() }
    val shape = remember(skewPx) { slantedRibbonShape(skewPx) }

    LaunchedEffect(enterKey, hero.bundle.key) {
        enter.snapTo(0f)
        delay(180)
        enter.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow))
    }

    val isLegend = hero.rarityLabel == "LEGEND"
    val badgeBg = if (isLegend) Color(0xFF9C27B0) else Color(0xFFFF8F00)

    Box(
        modifier = modifier.graphicsLayer {
            alpha = enter.value.coerceIn(0f, 1f)
            scaleX = 0.85f + 0.15f * enter.value
            scaleY = 0.85f + 0.15f * enter.value
        }
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 2.dp, y = 3.dp)
                .clip(shape)
                .background(TBC_INK)
        )
        Row(
            modifier = Modifier
                .clip(shape)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(TBC_WOOD_DARK, Color(0xE6281509), TBC_WOOD_DARK)
                    )
                )
                .border(2.2.dp, TBC_INK, shape)
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(badgeBg)
                    .border(1.5.dp, TBC_INK, RoundedCornerShape(5.dp))
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                OutlinedComicText(
                    text = hero.rarityLabel,
                    fontSize = 10.sp,
                    fillColor = Color.White,
                    strokeWidthDp = 2.2.dp
                )
            }
            OutlinedComicText(
                text = hero.name,
                fontSize = 13.sp,
                fillColor = TBC_GOLD_TOP,
                strokeWidthDp = 2.8.dp,
                modifier = Modifier.widthIn(max = 220.dp)
            )
        }
    }
}

@Composable
private fun LobbyTopComicBar(
    enterKey: Int,
    catIcon: ImageBitmap?,
    currencyIcons: List<ImageBitmap>,
    isMuted: Boolean,
    hasFullAnimPacks: Boolean,
    onToggleMute: () -> Unit,
    onReroll: () -> Unit,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier
) {
    val enter = remember(enterKey) { Animatable(0f) }
    val density = LocalDensity.current

    LaunchedEffect(enterKey) {
        enter.snapTo(0f)
        enter.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
        )
    }

    val slideY = with(density) { (-(1f - enter.value) * 44.dp.toPx()) }

    Row(
        modifier = modifier
            .height(46.dp)
            .graphicsLayer {
                translationY = slideY
                alpha = enter.value.coerceIn(0f, 1f)
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        LobbyBrandRibbon(catIcon = catIcon)

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CurrencySlotBar(iconBitmap = currencyIcons.getOrNull(0))
            CurrencySlotBar(iconBitmap = currencyIcons.getOrNull(1))
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TopComicIconButton(
                label = if (isMuted) "TẮT" else "NHẠC",
                icon = LobbyIconKind.MUSIC,
                bgTop = if (isMuted) Color(0xFFB0BEC5) else Color(0xFF81D4FA),
                bgBot = if (isMuted) Color(0xFF546E7A) else Color(0xFF0288D1),
                onClick = onToggleMute
            )
            TopComicIconButton(
                label = "ĐỔI",
                icon = LobbyIconKind.REROLL,
                bgTop = TBC_GOLD_TOP,
                bgBot = TBC_GOLD_BOT,
                onClick = onReroll
            )
            TopComicIconButton(
                label = if (hasFullAnimPacks) "ANIM" else "TẢI",
                icon = LobbyIconKind.PACK,
                bgTop = if (hasFullAnimPacks) Color(0xFF81C784) else Color(0xFFFF8A65),
                bgBot = if (hasFullAnimPacks) Color(0xFF2E7D32) else Color(0xFFD84315),
                showAlertDot = !hasFullAnimPacks,
                onClick = onOpenDownloads
            )
        }
    }
}

@Composable
private fun LobbyBrandRibbon(catIcon: ImageBitmap?) {
    val skewPx = with(LocalDensity.current) { 10.dp.toPx() }
    val shape = remember(skewPx) { slantedRibbonShape(skewPx) }

    Box(contentAlignment = Alignment.CenterStart) {
        Box(modifier = Modifier.padding(start = 24.dp)) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = 2.5.dp, y = 3.dp)
                    .clip(shape)
                    .background(TBC_INK)
            )
            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFFFF8F00), Color(0xFFE65100))
                        )
                    )
                    .border(2.5.dp, TBC_INK, shape)
                    .padding(start = 24.dp, end = 16.dp, top = 5.dp, bottom = 5.dp)
            ) {
                OutlinedComicText(
                    text = "HINA TBCBOOK",
                    fontSize = 14.sp,
                    fillColor = Color.White,
                    strokeWidthDp = 3.2.dp,
                    letterSpacing = 0.8.sp
                )
            }
        }

        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(colors = listOf(Color(0xFFFFB703), Color(0xFFE65100)))
                )
                .border(3.dp, TBC_INK, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (catIcon != null) {
                WhiteOutlinedSilhouetteIcon(
                    bitmap = catIcon,
                    outlineWidthDp = 1.6.dp,
                    modifier = Modifier.size(30.dp)
                )
            } else {
                Canvas(modifier = Modifier.size(24.dp)) {
                    drawComicGlyph(LobbyIconKind.CAT_ARMY, TBC_INK)
                }
            }
        }
    }
}

@Composable
private fun CurrencySlotBar(iconBitmap: ImageBitmap?) {
    val skewPx = with(LocalDensity.current) { 9.dp.toPx() }
    val shape = remember(skewPx) { slantedRibbonShape(skewPx) }

    Box(
        modifier = Modifier
            .width(106.dp)
            .height(34.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, top = 2.dp, bottom = 2.dp)
                .offset(x = 2.dp, y = 2.5.dp)
                .clip(shape)
                .background(TBC_INK)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, top = 2.dp, bottom = 2.dp)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(TBC_WOOD_MID, TBC_WOOD_DARK)
                    )
                )
                .border(2.4.dp, TBC_INK, shape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color(0x44FFE082))
            )
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (iconBitmap == null) TBC_WOOD_DARK else Color.Transparent)
                .border(
                    width = if (iconBitmap == null) 2.dp else 0.dp,
                    color = if (iconBitmap == null) TBC_GOLD_MID else Color.Transparent,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = "Currency Icon",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun TopComicIconButton(
    label: String,
    icon: LobbyIconKind,
    bgTop: Color,
    bgBot: Color,
    showAlertDot: Boolean = false,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
        label = "topBtnScale"
    )

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .height(36.dp)
                .widthIn(min = 58.dp)
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = 1.5.dp, y = 2.5.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TBC_INK)
            )
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.verticalGradient(colors = listOf(bgTop, bgBot)))
                    .border(2.4.dp, TBC_INK, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Canvas(modifier = Modifier.size(15.dp)) {
                    drawComicGlyph(icon, TBC_INK)
                }
                OutlinedComicText(
                    text = label,
                    fontSize = 10.5.sp,
                    fillColor = Color.White,
                    strokeWidthDp = 2.5.dp
                )
            }
        }

        if (showAlertDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-3).dp)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF1744))
                    .border(1.8.dp, TBC_INK, CircleShape)
            )
        }
    }
}

@Composable
private fun ComicSideSquareButton(
    label: String,
    accentColor: Color,
    icon: LobbyIconKind,
    enterKey: Int,
    delayMs: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val enter = remember(enterKey) { Animatable(0f) }
    val density = LocalDensity.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    LaunchedEffect(enterKey) {
        enter.snapTo(0f)
        delay(delayMs.toLong())
        enter.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow)
        )
    }

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
        label = "sideScale"
    )
    val pressShift by animateDpAsState(
        targetValue = if (pressed) 2.5.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "sideShift"
    )
    val slideX = with(density) { (-(1f - enter.value) * 110.dp.toPx()) }
    val tiltPx = with(density) { 6.dp.toPx() }
    val shape = remember(tiltPx) { comicCardShape(tiltPx) }

    Box(
        modifier = modifier
            .graphicsLayer {
                translationX = slideX
                alpha = enter.value.coerceIn(0f, 1f)
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 2.5.dp, y = 3.5.dp)
                .clip(shape)
                .background(TBC_INK)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = pressShift, y = pressShift)
                .clip(shape)
                .background(
                    Brush.verticalGradient(colors = listOf(TBC_CREAM_TOP, TBC_CREAM_BOT))
                )
                .border(2.6.dp, TBC_INK, shape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(accentColor)
            )

            Canvas(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-4).dp)
                    .size(21.dp)
            ) {
                drawComicGlyph(icon, TBC_INK)
            }

            OutlinedComicText(
                text = label,
                fontSize = 10.5.sp,
                fillColor = Color.White,
                strokeWidthDp = 2.8.dp,
                letterSpacing = 0.4.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 1.dp)
            )
        }
    }
}

@Composable
private fun ComicBottomDockButton(
    title: String,
    icon: LobbyIconKind,
    topColor: Color,
    midColor: Color,
    botColor: Color,
    enterKey: Int,
    delayMs: Int,
    modifier: Modifier = Modifier,
    customSilhouetteIcon: ImageBitmap? = null,
    onClick: () -> Unit
) {
    val enter = remember(enterKey) { Animatable(0f) }
    val density = LocalDensity.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    LaunchedEffect(enterKey) {
        enter.snapTo(0f)
        delay(delayMs.toLong())
        enter.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessLow)
        )
    }

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
        label = "dockScale"
    )
    val pressShift by animateDpAsState(
        targetValue = if (pressed) 3.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "dockShift"
    )
    val slideY = with(density) { ((1f - enter.value) * 90.dp.toPx()) }
    val skewPx = with(density) { 10.dp.toPx() }
    val shape = remember(skewPx) { slantedRibbonShape(skewPx) }

    Box(
        modifier = modifier
            .graphicsLayer {
                translationY = slideY
                alpha = enter.value.coerceIn(0f, 1f)
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 2.5.dp, y = 4.dp)
                .clip(shape)
                .background(TBC_INK)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = pressShift, y = pressShift)
                .clip(shape)
                .background(
                    Brush.verticalGradient(colors = listOf(topColor, midColor, botColor))
                )
                .border(3.dp, TBC_INK, shape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.36f)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x55FFFFFF), Color.Transparent)
                        )
                    )
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                val stripe = Path().apply {
                    moveTo(size.width * 0.72f, 0f)
                    lineTo(size.width * 0.90f, 0f)
                    lineTo(size.width * 0.76f, size.height)
                    lineTo(size.width * 0.58f, size.height)
                    close()
                }
                drawPath(stripe, color = Color(0x1EFFFFFF))
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (customSilhouetteIcon != null) {
                    WhiteOutlinedSilhouetteIcon(
                        bitmap = customSilhouetteIcon,
                        outlineWidthDp = 1.6.dp,
                        modifier = Modifier.size(27.dp)
                    )
                } else {
                    Canvas(modifier = Modifier.size(20.dp)) {
                        drawComicGlyph(icon, TBC_INK)
                    }
                }
                Spacer(modifier = Modifier.height(1.dp))
                OutlinedComicText(
                    text = title,
                    fontSize = 12.sp,
                    fillColor = Color.White,
                    strokeWidthDp = 3.2.dp,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

@Composable
private fun ComicBattlePlayButton(
    enterKey: Int,
    delayMs: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val enter = remember(enterKey) { Animatable(0f) }
    val density = LocalDensity.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    LaunchedEffect(enterKey) {
        enter.snapTo(0f)
        delay(delayMs.toLong())
        enter.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessLow)
        )
    }

    val infinite = rememberInfiniteTransition(label = "battleAnim")
    val breathScale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.032f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "battleBreath"
    )
    val sheenPos by infinite.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, delayMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "battleSheen"
    )

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else breathScale,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium),
        label = "battlePressScale"
    )
    val pressShift by animateDpAsState(
        targetValue = if (pressed) 3.5.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "battleShift"
    )
    val slideX = with(density) { ((1f - enter.value) * 200.dp.toPx()) }
    val skewPx = with(density) { 15.dp.toPx() }
    val shape = remember(skewPx) { slantedRibbonShape(skewPx) }

    Box(
        modifier = modifier
            .graphicsLayer {
                translationX = slideX
                alpha = enter.value.coerceIn(0f, 1f)
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 3.5.dp, y = 5.dp)
                .clip(shape)
                .background(TBC_INK)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = pressShift, y = pressShift)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(TBC_GOLD_TOP, Color(0xFFFF9800), TBC_ORANGE_HOT)
                    )
                )
                .border(3.5.dp, TBC_INK, shape)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dotColor = Color(0x33B71C1C)
                val step = 9.dp.toPx()
                for (row in 0..3) {
                    for (col in 0..5) {
                        val cx = 14.dp.toPx() + col * step
                        val cy = size.height - 8.dp.toPx() - row * step * 0.8f
                        val r = (3.2f - col * 0.35f).coerceAtLeast(0.8f).dp.toPx()
                        drawCircle(dotColor, radius = r, center = Offset(cx, cy))
                    }
                }

                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0x70FFFFFF), Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.42f
                    )
                )

                val bandW = size.width * 0.24f
                val startX = size.width * sheenPos
                val sheenPath = Path().apply {
                    moveTo(startX, 0f)
                    lineTo(startX + bandW, 0f)
                    lineTo(startX + bandW - 22.dp.toPx(), size.height)
                    lineTo(startX - 22.dp.toPx(), size.height)
                    close()
                }
                drawPath(sheenPath, color = Color(0x48FFFFFF))
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(28.dp)
                        .rotate(-6f)
                ) {
                    drawComicGlyph(LobbyIconKind.BATTLE, TBC_INK)
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedComicText(
                    text = "BATTLE",
                    fontSize = 25.sp,
                    fillColor = Color.White,
                    strokeWidthDp = 4.5.dp,
                    shadowOffsetDp = 2.4.dp,
                    letterSpacing = 1.2.sp
                )
            }
        }
    }
}

@Composable
private fun OutlinedComicText(
    text: String,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fillColor: Color = Color.White,
    outlineColor: Color = TBC_INK,
    strokeWidthDp: Dp = 3.4.dp,
    shadowOffsetDp: Dp = 1.6.dp,
    letterSpacing: TextUnit = 0.5.sp,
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
            softWrap = false,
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
            softWrap = false,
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
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
            color = fillColor,
            modifier = innerPad
        )
    }
}

private fun DrawScope.drawComicGlyph(kind: LobbyIconKind, color: Color) {
    val w = size.width
    val h = size.height
    val thick = (w * 0.14f).coerceAtLeast(2.6f)
    val stroke = Stroke(width = thick, cap = StrokeCap.Round, join = StrokeJoin.Round)

    when (kind) {
        LobbyIconKind.BATTLE -> {
            drawLine(color, Offset(w * 0.16f, h * 0.84f), Offset(w * 0.84f, h * 0.16f), thick * 1.15f, StrokeCap.Round)
            drawLine(color, Offset(w * 0.84f, h * 0.84f), Offset(w * 0.16f, h * 0.16f), thick * 1.15f, StrokeCap.Round)
            drawLine(color, Offset(w * 0.12f, h * 0.62f), Offset(w * 0.38f, h * 0.88f), thick, StrokeCap.Round)
            drawLine(color, Offset(w * 0.88f, h * 0.62f), Offset(w * 0.62f, h * 0.88f), thick, StrokeCap.Round)
        }
        LobbyIconKind.CAT_ARMY -> {
            val cat = Path().apply {
                moveTo(w * 0.14f, h * 0.46f)
                lineTo(w * 0.20f, h * 0.12f)
                lineTo(w * 0.40f, h * 0.30f)
                lineTo(w * 0.60f, h * 0.30f)
                lineTo(w * 0.80f, h * 0.12f)
                lineTo(w * 0.86f, h * 0.46f)
                lineTo(w * 0.78f, h * 0.86f)
                lineTo(w * 0.22f, h * 0.86f)
                close()
            }
            drawPath(cat, color = Color.White)
            drawPath(cat, color = color, style = stroke)
        }
        LobbyIconKind.ENEMY -> {
            val dog = Path().apply {
                moveTo(w * 0.16f, h * 0.30f)
                lineTo(w * 0.32f, h * 0.14f)
                lineTo(w * 0.68f, h * 0.14f)
                lineTo(w * 0.84f, h * 0.30f)
                lineTo(w * 0.80f, h * 0.84f)
                lineTo(w * 0.20f, h * 0.84f)
                close()
            }
            drawPath(dog, color = Color.White)
            drawPath(dog, color = color, style = stroke)
        }
        LobbyIconKind.STAGE -> {
            drawLine(color, Offset(w * 0.22f, h * 0.14f), Offset(w * 0.22f, h * 0.88f), thick * 1.1f, StrokeCap.Round)
            val flag = Path().apply {
                moveTo(w * 0.22f, h * 0.18f)
                lineTo(w * 0.86f, h * 0.35f)
                lineTo(w * 0.22f, h * 0.54f)
                close()
            }
            drawPath(flag, color = Color.White)
            drawPath(flag, color = color, style = stroke)
        }
        LobbyIconKind.COMBO -> {
            drawCircle(Color.White, radius = w * 0.19f, center = Offset(w * 0.28f, h * 0.64f))
            drawCircle(color, radius = w * 0.19f, center = Offset(w * 0.28f, h * 0.64f), style = stroke)
            drawCircle(Color.White, radius = w * 0.19f, center = Offset(w * 0.72f, h * 0.64f))
            drawCircle(color, radius = w * 0.19f, center = Offset(w * 0.72f, h * 0.64f), style = stroke)
            drawCircle(Color.White, radius = w * 0.19f, center = Offset(w * 0.50f, h * 0.30f))
            drawCircle(color, radius = w * 0.19f, center = Offset(w * 0.50f, h * 0.30f), style = stroke)
        }
        LobbyIconKind.MEDAL -> {
            drawLine(color, Offset(w * 0.32f, h * 0.12f), Offset(w * 0.50f, h * 0.34f), thick * 1.1f, StrokeCap.Round)
            drawLine(color, Offset(w * 0.68f, h * 0.12f), Offset(w * 0.50f, h * 0.34f), thick * 1.1f, StrokeCap.Round)
            drawCircle(TBC_GOLD_TOP, radius = w * 0.28f, center = Offset(w * 0.50f, h * 0.60f))
            drawCircle(color, radius = w * 0.28f, center = Offset(w * 0.50f, h * 0.60f), style = stroke)
        }
        LobbyIconKind.RANK -> {
            val crown = Path().apply {
                moveTo(w * 0.12f, h * 0.78f)
                lineTo(w * 0.16f, h * 0.28f)
                lineTo(w * 0.38f, h * 0.50f)
                lineTo(w * 0.50f, h * 0.18f)
                lineTo(w * 0.62f, h * 0.50f)
                lineTo(w * 0.84f, h * 0.28f)
                lineTo(w * 0.88f, h * 0.78f)
                close()
            }
            drawPath(crown, color = TBC_GOLD_TOP)
            drawPath(crown, color = color, style = stroke)
        }
        LobbyIconKind.BANNER -> {
            val star = Path().apply {
                moveTo(w * 0.50f, h * 0.10f)
                lineTo(w * 0.64f, h * 0.36f)
                lineTo(w * 0.90f, h * 0.50f)
                lineTo(w * 0.64f, h * 0.64f)
                lineTo(w * 0.50f, h * 0.90f)
                lineTo(w * 0.36f, h * 0.64f)
                lineTo(w * 0.10f, h * 0.50f)
                lineTo(w * 0.36f, h * 0.36f)
                close()
            }
            drawPath(star, color = Color(0xFFFF80AB))
            drawPath(star, color = color, style = stroke)
        }
        LobbyIconKind.SEED -> {
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.16f, h * 0.16f),
                size = Size(w * 0.68f, h * 0.68f),
                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.16f, h * 0.16f),
                size = Size(w * 0.68f, h * 0.68f),
                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                style = stroke
            )
            drawCircle(color, radius = w * 0.08f, center = Offset(w * 0.36f, h * 0.36f))
            drawCircle(color, radius = w * 0.08f, center = Offset(w * 0.64f, h * 0.64f))
            drawCircle(color, radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.50f))
        }
        LobbyIconKind.MUSIC -> {
            drawLine(color, Offset(w * 0.42f, h * 0.72f), Offset(w * 0.42f, h * 0.22f), thick, StrokeCap.Round)
            drawLine(color, Offset(w * 0.80f, h * 0.64f), Offset(w * 0.80f, h * 0.16f), thick, StrokeCap.Round)
            drawLine(color, Offset(w * 0.42f, h * 0.22f), Offset(w * 0.80f, h * 0.16f), thick * 1.1f, StrokeCap.Round)
            drawCircle(color, radius = w * 0.13f, center = Offset(w * 0.30f, h * 0.74f))
            drawCircle(color, radius = w * 0.13f, center = Offset(w * 0.68f, h * 0.66f))
        }
        LobbyIconKind.REROLL -> {
            drawArc(
                color = color,
                startAngle = 30f,
                sweepAngle = 290f,
                useCenter = false,
                topLeft = Offset(w * 0.16f, h * 0.16f),
                size = Size(w * 0.68f, h * 0.68f),
                style = stroke
            )
            val arrow = Path().apply {
                moveTo(w * 0.74f, h * 0.14f)
                lineTo(w * 0.88f, h * 0.36f)
                lineTo(w * 0.62f, h * 0.34f)
                close()
            }
            drawPath(arrow, color = color)
        }
        LobbyIconKind.PACK -> {
            drawLine(color, Offset(w * 0.50f, h * 0.14f), Offset(w * 0.50f, h * 0.64f), thick * 1.1f, StrokeCap.Round)
            drawLine(color, Offset(w * 0.28f, h * 0.46f), Offset(w * 0.50f, h * 0.68f), thick * 1.1f, StrokeCap.Round)
            drawLine(color, Offset(w * 0.72f, h * 0.46f), Offset(w * 0.50f, h * 0.68f), thick * 1.1f, StrokeCap.Round)
            drawLine(color, Offset(w * 0.18f, h * 0.84f), Offset(w * 0.82f, h * 0.84f), thick * 1.1f, StrokeCap.Round)
        }
    }
}
