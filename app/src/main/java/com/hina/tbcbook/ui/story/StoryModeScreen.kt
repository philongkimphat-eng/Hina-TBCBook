package com.hina.tbcbook.ui.story

import android.content.Context
import android.graphics.BitmapFactory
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.components.BattleDoorController
import com.hina.tbcbook.ui.formation.FormationRepository
import com.hina.tbcbook.ui.lobby.LobbyMediaManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Lưu tiến độ hoàn thành từng ải/chương của Story Mode và đồng bộ isChapter2Clear sang FormationRepository
 */
object StoryChapterProgressTracker {
    private const val PREFS_NAME = "hina_tbc_story_chapter_progress_v1"
    private const val KEY_CLEARED_STAGES = "cleared_stage_codes"
    private const val KEY_CHAPTER_1_CLEAR = "is_chapter_1_clear"
    private const val KEY_CHAPTER_2_CLEAR = "is_chapter_2_clear"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getClearedStageCodes(context: Context): Set<String> {
        return prefs(context).getStringSet(KEY_CLEARED_STAGES, emptySet()).orEmpty()
    }

    fun isStageCleared(context: Context, stageCode: String): Boolean {
        return stageCode in getClearedStageCodes(context)
    }

    fun isChapter1Cleared(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_CHAPTER_1_CLEAR, false)
    }

    fun isChapter2Cleared(context: Context): Boolean {
        val repoCleared = FormationRepository(context).loadSnapshot().isChapter2Clear
        return repoCleared || prefs(context).getBoolean(KEY_CHAPTER_2_CLEAR, false)
    }

    fun markStageCleared(context: Context, chapterCode: String, stageCode: String) {
        val current = getClearedStageCodes(context).toMutableSet()
        current.add(stageCode)

        val ch1Done = isChapter1Cleared(context)
        val ch2Done = isChapter2Cleared(context)

        prefs(context).edit()
            .putStringSet(KEY_CLEARED_STAGES, current)
            .putBoolean(KEY_CHAPTER_1_CLEAR, ch1Done)
            .putBoolean(KEY_CHAPTER_2_CLEAR, ch2Done)
            .apply()

        if (ch2Done) {
            FormationRepository(context).markChapter2Clear(true)
        }
    }

    fun markChapter2Cleared(context: Context) {
        prefs(context).edit()
            .putBoolean(KEY_CHAPTER_2_CLEAR, true)
            .apply()
        FormationRepository(context).markChapter2Clear(true)
    }
}

private enum class StoryCampaignEntry(
    val title: String,
    val subtitle: String,
    val badgeText: String,
    val isReady: Boolean
) {
    BAHAMUT_ADVENTURE(
        title = "Bahamut phiêu lưu ký",
        subtitle = "Hành trình thức tỉnh của Bahamut Cat",
        badgeText = "SẴN SÀNG",
        isReady = true
    ),
    CREATOR_MODE(
        title = "Creator Mode",
        subtitle = "Sân tập tự do & đặt enemy",
        badgeText = "SANDBOX",
        isReady = true
    ),
    LOCKED_SLOT_3(
        title = "Chưa mở",
        subtitle = "Nội dung đang được khóa",
        badgeText = "CHƯA MỞ",
        isReady = false
    )
}

data class StoryStageNode(
    val code: String,
    val name: String,
    val energyLabel: String,
    val isBoss: Boolean = false,
    val isTutorial: Boolean = false
)

data class BahamutStoryChapter(
    val index: Int,
    val codeLabel: String,
    val actRoman: String,
    val title: String,
    val synopsis: String,
    val difficultyStars: Int,
    val rewardLabel: String,
    val accentTop: Color,
    val accentBot: Color,
    val isUnlocked: Boolean,
    val stages: List<StoryStageNode>
)

private val CH1_STAGES: List<StoryStageNode> = listOf(
    StoryStageNode(
        code = "Tutorial",
        name = "Thức Tỉnh Trong Bóng Tối",
        energyLabel = "Hướng dẫn",
        isBoss = false,
        isTutorial = true
    ),
    StoryStageNode(
        code = "1.1",
        name = "Mở đầu",
        energyLabel = "Chương 1.1",
        isBoss = false,
        isTutorial = false
    )
)

private val BAHAMUT_CHAPTERS = listOf(
    BahamutStoryChapter(
        index = 1,
        codeLabel = "CH.01",
        actRoman = "ACT I",
        title = "KHỞI NGUYÊN HẮC ÁM",
        synopsis = "Phong ấn cổ đại rạn nứt giữa vùng đất hoang tàn. Bahamut Cat thức giấc và bắt đầu bước chân đầu tiên đi tìm lại ký ức sức mạnh.",
        difficultyStars = 1,
        rewardLabel = "Eva Unit-02 & Ô Trái",
        accentTop = Color(0xFFFFE75A),
        accentBot = Color(0xFFFF6D00),
        isUnlocked = true,
        stages = CH1_STAGES
    ),
    BahamutStoryChapter(
        index = 2,
        codeLabel = "CH.02",
        actRoman = "ACT II",
        title = "LÔI ĐÌNH PHÁ XIỀNG",
        synopsis = "Vượt qua Đại Lục Bão Tố nơi sấm sét giáng xuống không ngừng, giải phóng nguồn năng lượng hắc ám và mở khóa cửa hàng SHOP.",
        difficultyStars = 2,
        rewardLabel = "Mở khóa SHOP",
        accentTop = Color(0xFF80D8FF),
        accentBot = Color(0xFF1565C0),
        isUnlocked = false,
        stages = emptyList()
    ),
    BahamutStoryChapter(
        index = 3,
        codeLabel = "CH.03",
        actRoman = "ACT III",
        title = "HƯ KHÔNG THỨC TỈNH",
        synopsis = "Bầu trời nứt toác trước đội quân ngoài hành tinh. Sức mạnh nguyên thủy của Crazed Bahamut đứng trước thử thách sinh tử.",
        difficultyStars = 3,
        rewardLabel = "Void Crystal",
        accentTop = Color(0xFFEA80FC),
        accentBot = Color(0xFF7B1FA2),
        isUnlocked = false,
        stages = emptyList()
    ),
    BahamutStoryChapter(
        index = 4,
        codeLabel = "CH.04",
        actRoman = "ACT IV",
        title = "THIÊN KHẢI RỒNG THẦN",
        synopsis = "Chương cuối trên đỉnh Tháp Khởi Nguyên — nơi định mệnh của Bahamut và quân đoàn Mèo được viết lại.",
        difficultyStars = 3,
        rewardLabel = "Awakened Crown",
        accentTop = Color(0xFFFF8A80),
        accentBot = Color(0xFFC62828),
        isUnlocked = false,
        stages = emptyList()
    )
)

private fun storySlantedShape(skewPx: Float): Shape = GenericShape { size, _ ->
    val s = skewPx.coerceIn(0f, size.width * 0.18f)
    moveTo(s, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - s, size.height)
    lineTo(0f, size.height)
    close()
}

private fun storyCardShape(skewPx: Float, radiusPx: Float): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val s = skewPx.coerceIn(0f, w * 0.10f)
    val r = radiusPx.coerceIn(0f, min(w, h) * 0.2f)

    moveTo(s + r, 0f)
    lineTo(w - r, 0f)
    quadraticTo(w, 0f, w - (s / h) * r, r)
    lineTo(w - s + (s / h) * r, h - r)
    quadraticTo(w - s, h, w - s - r, h)
    lineTo(r, h)
    quadraticTo(0f, h, (s / h) * r, h - r)
    lineTo(s - (s / h) * r, r)
    quadraticTo(s, 0f, s + r, 0f)
    close()
}

private fun loadStoryPreviewBitmap(context: Context): ImageBitmap? {
    val folders = listOf("battle/story/", "story/", "battle/", "images/", "")
    val baseNames = listOf(
        "bahamut_adventure",
        "bahamut_story",
        "story_bahamut",
        "story_preview",
        "story_mode_preview",
        "bahamut"
    )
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

private fun loadChapterArtBitmap(context: Context, chapterIndex: Int): ImageBitmap? {
    val folders = listOf("battle/story/", "story/", "battle/", "")
    val baseNames = listOf(
        "bahamut_ch$chapterIndex",
        "chapter_$chapterIndex",
        "story_ch$chapterIndex"
    )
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

@Composable
fun StoryModeScreen(
    doorController: BattleDoorController,
    startInChapterSelect: Boolean = false,
    refreshTrigger: Int = 0,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onLaunchStage: (BahamutStoryChapter, StoryStageNode) -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onOpenFormation: () -> Unit = {},
    onOpenCreatorMode: () -> Unit = {}
) {
    val context = LocalContext.current
    var inChapterSelect by remember { mutableStateOf(startInChapterSelect) }

    if (inChapterSelect) {
        BahamutChapterSelectScreen(
            refreshTrigger = refreshTrigger,
            isMuted = isMuted,
            onToggleMute = onToggleMute,
            onLaunchStage = onLaunchStage,
            onBackToStoryList = {
                doorController.navigate {
                    inChapterSelect = false
                }
            },
            onHome = onHome
        )
        return
    }

    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var selectedEntry by remember { mutableStateOf(StoryCampaignEntry.BAHAMUT_ADVENTURE) }
    var toastText by remember { mutableStateOf<String?>(null) }

    val headerEnter = remember { Animatable(0f) }
    val modeEnters = remember { List(3) { Animatable(0f) } }
    val previewEnter = remember { Animatable(0f) }
    val startEnter = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        previewBitmap = withContext(Dispatchers.IO) {
            loadStoryPreviewBitmap(context)
        }
    }

    LaunchedEffect(Unit) {
        delay(180L)
        launch {
            headerEnter.animateTo(
                1f,
                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
            )
        }
        modeEnters.forEachIndexed { idx, anim ->
            launch {
                delay(50L + idx * 75L)
                anim.animateTo(
                    1f,
                    spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow)
                )
            }
        }
        launch {
            delay(110L)
            previewEnter.animateTo(
                1f,
                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
            )
        }
        launch {
            delay(220L)
            startEnter.animateTo(
                1f,
                spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    LaunchedEffect(toastText) {
        if (toastText != null) {
            delay(1700L)
            toastText = null
        }
    }

    val density = LocalDensity.current
    val slideLeftPx = with(density) { 260.dp.toPx() }
    val slideRightPx = with(density) { 300.dp.toPx() }
    val slideBottomPx = with(density) { 90.dp.toPx() }
    val slideTopPx = with(density) { 46.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF472814),
                        Color(0xFF281509),
                        Color(0xFF140904)
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stripeW = 34.dp.toPx()
            val gap = 68.dp.toPx()
            var x = -size.height
            while (x < size.width + size.height) {
                val p = Path().apply {
                    moveTo(x, 0f)
                    lineTo(x + stripeW, 0f)
                    lineTo(x + stripeW - size.height * 0.55f, size.height)
                    lineTo(x - size.height * 0.55f, size.height)
                    close()
                }
                drawPath(p, color = Color(0x0DFFD54F))
                x += gap
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            val hVal = headerEnter.value
            StoryTopBar(
                ribbonTitle = "STORY MODE",
                subBadge = null,
                isMuted = isMuted,
                onToggleMute = onToggleMute,
                onBack = onBack,
                onHome = onHome,
                onRibbonClick = {
                    LobbyMediaManager.playButtonClick(context)
                    doorController.navigate {
                        onOpenFormation()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .graphicsLayer {
                        translationY = -(1f - hVal) * slideTopPx
                        alpha = hVal.coerceIn(0f, 1f)
                    }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.36f)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                ) {
                    val entries = StoryCampaignEntry.entries
                    entries.forEachIndexed { idx, entry ->
                        val p = modeEnters[idx].value
                        StoryCampaignButton(
                            entry = entry,
                            selected = selectedEntry == entry,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .graphicsLayer {
                                    translationX = -(1f - p) * slideLeftPx
                                    alpha = (p * 1.3f).coerceIn(0f, 1f)
                                },
                            onClick = {
                                LobbyMediaManager.playButtonClick(context)
                                if (entry.isReady) {
                                    selectedEntry = entry
                                } else {
                                    toastText = "Mục này hiện chưa mở!"
                                }
                            }
                        )
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(0.64f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    val startBtnHeight = 52.dp
                    val verticalGap = 10.dp
                    val maxCardHeight = (maxHeight - startBtnHeight - verticalGap).coerceAtLeast(100.dp)
                    val idealWidthFromHeight = maxCardHeight * (16f / 9f)
                    val showcaseWidth = minOf(maxWidth, idealWidthFromHeight)

                    val pPrev = previewEnter.value
                    val pStart = startEnter.value

                    Column(
                        modifier = Modifier.width(showcaseWidth),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(verticalGap)
                    ) {
                        StoryPreviewScreen16x9(
                            entry = selectedEntry,
                            bitmap = previewBitmap,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .graphicsLayer {
                                    translationX = (1f - pPrev) * slideRightPx
                                    alpha = (pPrev * 1.3f).coerceIn(0f, 1f)
                                    scaleX = 0.94f + 0.06f * pPrev
                                    scaleY = 0.94f + 0.06f * pPrev
                                }
                        )

                        StoryStartButton(
                            label = "START",
                            enabled = selectedEntry.isReady,
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .height(startBtnHeight)
                                .graphicsLayer {
                                    translationY = (1f - pStart) * slideBottomPx
                                    alpha = (pStart * 1.3f).coerceIn(0f, 1f)
                                },
                            onClick = {
                                LobbyMediaManager.playButtonClick(context)
                                when (selectedEntry) {
                                    StoryCampaignEntry.BAHAMUT_ADVENTURE -> {
                                        doorController.navigate {
                                            inChapterSelect = true
                                        }
                                    }
                                    StoryCampaignEntry.CREATOR_MODE -> {
                                        onOpenCreatorMode()
                                    }
                                    else -> {
                                        toastText = "Mục này hiện chưa mở!"
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = toastText != null,
            enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { -it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 54.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(TbcPalette.WoodDark.copy(alpha = 0.95f))
                    .border(2.5.dp, TbcPalette.GoldMid, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                StoryOutlinedText(
                    text = toastText.orEmpty(),
                    fontSize = 12.sp,
                    fillColor = TbcPalette.GoldTop,
                    strokeWidthDp = 2.4.dp
                )
            }
        }
    }
}

@Composable
private fun BahamutChapterSelectScreen(
    refreshTrigger: Int,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onLaunchStage: (BahamutStoryChapter, StoryStageNode) -> Unit,
    onBackToStoryList: () -> Unit,
    onHome: () -> Unit
) {
    val context = LocalContext.current
    val repository = remember(context) { FormationRepository(context) }

    var formationSnapshot by remember(refreshTrigger) {
        mutableStateOf(repository.loadSnapshot())
    }
    var clearedStages by remember(refreshTrigger) {
        mutableStateOf(StoryChapterProgressTracker.getClearedStageCodes(context))
    }
    var isChapter1Cleared by remember(refreshTrigger) {
        mutableStateOf(StoryChapterProgressTracker.isChapter1Cleared(context))
    }
    var isChapter2Cleared by remember(refreshTrigger) {
        mutableStateOf(StoryChapterProgressTracker.isChapter2Cleared(context))
    }

    LaunchedEffect(refreshTrigger) {
        formationSnapshot = repository.loadSnapshot()
        clearedStages = StoryChapterProgressTracker.getClearedStageCodes(context)
        isChapter1Cleared = StoryChapterProgressTracker.isChapter1Cleared(context)
        isChapter2Cleared = StoryChapterProgressTracker.isChapter2Cleared(context)
    }

    val chapters = remember(formationSnapshot.tutorialRewardClaimed, isChapter1Cleared, isChapter2Cleared) {
        BAHAMUT_CHAPTERS.map { ch ->
            when (ch.index) {
                1 -> ch.copy(isUnlocked = true)
                2 -> ch.copy(
                    isUnlocked = formationSnapshot.tutorialRewardClaimed ||
                        isChapter1Cleared ||
                        isChapter2Cleared
                )
                else -> ch
            }
        }
    }

    var selectedIdx by remember { mutableIntStateOf(0) }
    var stageSheetChapter by remember { mutableStateOf<BahamutStoryChapter?>(null) }
    var toastText by remember { mutableStateOf<String?>(null) }
    var chapterArts by remember { mutableStateOf(emptyMap<Int, ImageBitmap>()) }
    var heroBanner by remember { mutableStateOf<ImageBitmap?>(null) }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    BackHandler(enabled = stageSheetChapter != null) {
        LobbyMediaManager.playButtonClick(context)
        stageSheetChapter = null
    }

    BackHandler(enabled = stageSheetChapter == null) {
        LobbyMediaManager.playButtonClick(context)
        onBackToStoryList()
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            heroBanner = loadStoryPreviewBitmap(context)
            val map = HashMap<Int, ImageBitmap>()
            for (ch in BAHAMUT_CHAPTERS) {
                loadChapterArtBitmap(context, ch.index)?.let { map[ch.index] = it }
            }
            chapterArts = map
        }
    }

    LaunchedEffect(toastText) {
        if (toastText != null) {
            delay(1700L)
            toastText = null
        }
    }

    val infinite = rememberInfiniteTransition(label = "hi3TbcBg")
    val radarSpin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 36000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarSpin"
    )

    val selectedChapter = chapters.getOrElse(selectedIdx) { chapters.first() }
    val density = LocalDensity.current
    val infoSkewPx = with(density) { 10.dp.toPx() }
    val infoRadiusPx = with(density) { 10.dp.toPx() }
    val infoCardShape = remember(infoSkewPx, infoRadiusPx) { storyCardShape(infoSkewPx, infoRadiusPx) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF4C2B15),
                        Color(0xFF281408),
                        Color(0xFF120803)
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val stripeW = 30.dp.toPx()
            val gap = 74.dp.toPx()
            var x = -h
            while (x < w + h) {
                val p = Path().apply {
                    moveTo(x, 0f)
                    lineTo(x + stripeW, 0f)
                    lineTo(x + stripeW - h * 0.45f, h)
                    lineTo(x - h * 0.45f, h)
                    close()
                }
                drawPath(p, color = Color(0x0AFFD54F))
                x += gap
            }

            val cx = w * 0.50f
            val cy = h * 0.46f
            val rOuter = min(w, h) * 0.44f
            val rInner = rOuter * 0.72f
            drawCircle(
                color = TbcPalette.GoldMid.copy(alpha = 0.14f),
                radius = rOuter,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = TbcPalette.GoldTop.copy(alpha = 0.10f),
                radius = rInner,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx())
            )
            for (i in 0 until 12) {
                val deg = radarSpin + i * 30f
                val rad = deg * (PI.toFloat() / 180f)
                val p1 = Offset(cx + cos(rad) * (rOuter - 8.dp.toPx()), cy + sin(rad) * (rOuter - 8.dp.toPx()))
                val p2 = Offset(cx + cos(rad) * (rOuter + 6.dp.toPx()), cy + sin(rad) * (rOuter + 6.dp.toPx()))
                drawLine(
                    color = TbcPalette.GoldTop.copy(alpha = 0.25f),
                    start = p1,
                    end = p2,
                    strokeWidth = 2.dp.toPx()
                )
            }

            val railY = h * 0.44f
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        TbcPalette.GoldMid.copy(alpha = 0.55f),
                        TbcPalette.GoldTop.copy(alpha = 0.85f),
                        TbcPalette.GoldMid.copy(alpha = 0.55f),
                        Color.Transparent
                    )
                ),
                start = Offset(0f, railY),
                end = Offset(w, railY),
                strokeWidth = 2.5.dp.toPx()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            StoryTopBar(
                ribbonTitle = "BAHAMUT PHIÊU LƯU KÝ",
                subBadge = if (isChapter2Cleared) "CH.02 CLEAR • SHOP MỞ" else "STORY CHAPTERS",
                isMuted = isMuted,
                onToggleMute = onToggleMute,
                onBack = onBackToStoryList,
                onHome = onHome,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            )

            LazyRow(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 6.dp),
                contentPadding = PaddingValues(horizontal = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(chapters) { idx, chapter ->
                    val isSelected = idx == selectedIdx
                    val isChapterCompleted = when (chapter.index) {
                        1 -> isChapter1Cleared
                        2 -> isChapter2Cleared
                        else -> false
                    }
                    Hi3TbcChapterCard(
                        chapter = chapter,
                        artwork = chapterArts[chapter.index]
                            ?: if (chapter.index == 1) heroBanner else null,
                        isSelected = isSelected,
                        isCompleted = isChapterCompleted,
                        onClick = {
                            LobbyMediaManager.playButtonClick(context)
                            selectedIdx = idx
                            scope.launch {
                                listState.animateScrollToItem(idx)
                            }
                            if (!chapter.isUnlocked) {
                                toastText = if (chapter.index == 2) {
                                    "Hoàn thành Tutorial để mở Chương 2!"
                                } else {
                                    "${chapter.codeLabel}: ${chapter.title} — Chưa mở!"
                                }
                            }
                        }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .offset(x = 3.dp, y = 4.dp)
                            .clip(infoCardShape)
                            .background(TbcPalette.Ink)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(infoCardShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        TbcPalette.WoodDark.copy(alpha = 0.96f),
                                        TbcPalette.WoodMid.copy(alpha = 0.92f)
                                    )
                                )
                            )
                            .border(2.4.dp, TbcPalette.GoldMid, infoCardShape)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(
                                            if (selectedChapter.isUnlocked) TbcPalette.GoldMid
                                            else Color(0xFF455A64)
                                        )
                                        .border(1.4.dp, TbcPalette.Ink, RoundedCornerShape(5.dp))
                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "${selectedChapter.codeLabel} • ${selectedChapter.actRoman}",
                                        color = if (selectedChapter.isUnlocked) TbcPalette.Ink else Color.White,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }

                                StoryOutlinedText(
                                    text = selectedChapter.title,
                                    fontSize = 14.sp,
                                    fillColor = TbcPalette.GoldTop,
                                    strokeWidthDp = 2.6.dp,
                                    textAlign = TextAlign.Start
                                )
                            }

                            Text(
                                text = selectedChapter.synopsis,
                                color = TbcPalette.CreamTop.copy(alpha = 0.92f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                lineHeight = 13.sp,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val starsText = "★".repeat(selectedChapter.difficultyStars) +
                                "☆".repeat((3 - selectedChapter.difficultyStars).coerceAtLeast(0))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0x991A0F07))
                                    .border(1.2.dp, TbcPalette.GoldMid.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Độ khó: $starsText",
                                    color = TbcPalette.GoldTop,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0x991A0F07))
                                    .border(1.2.dp, TbcPalette.CreamBot.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                val stageSummary = when {
                                    !selectedChapter.isUnlocked -> "Chưa mở khóa"
                                    selectedChapter.index == 1 -> "Tutorial • 1.1 Mở đầu"
                                    selectedChapter.index == 2 -> if (isChapter2Cleared) "ĐÃ XONG • SHOP MỞ" else "Đang cập nhật"
                                    else -> "Sắp ra mắt"
                                }
                                Text(
                                    text = stageSummary,
                                    color = if (selectedChapter.index == 2 && isChapter2Cleared) Color(0xFF69F0AE) else TbcPalette.CreamTop,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                StoryStartButton(
                    label = if (selectedChapter.isUnlocked) "VÀO CHƯƠNG" else "CHƯA MỞ",
                    enabled = selectedChapter.isUnlocked,
                    modifier = Modifier
                        .width(210.dp)
                        .height(58.dp),
                    onClick = {
                        LobbyMediaManager.playButtonClick(context)
                        if (selectedChapter.isUnlocked) {
                            stageSheetChapter = selectedChapter
                        } else {
                            toastText = "${selectedChapter.codeLabel} hiện chưa mở!"
                        }
                    }
                )
            }
        }

        val activeStageChapter = stageSheetChapter
        if (activeStageChapter != null) {
            ChapterStagePreviewOverlay(
                chapter = activeStageChapter,
                clearedStages = clearedStages,
                isChapter2Cleared = isChapter2Cleared,
                onSelectStage = { st ->
                    LobbyMediaManager.playButtonClick(context)
                    stageSheetChapter = null
                    onLaunchStage(activeStageChapter, st)
                },
                onCompleteChapter2Quickly = if (activeStageChapter.index == 2 && !isChapter2Cleared) {
                    {
                        LobbyMediaManager.playUpgradeSfx(context)
                        StoryChapterProgressTracker.markChapter2Cleared(context)
                        formationSnapshot = repository.loadSnapshot()
                        isChapter2Cleared = true
                        toastText = "Đã hoàn thành Chương 2 • Đã mở khóa SHOP ở Sảnh!"
                    }
                } else {
                    null
                },
                onClose = {
                    LobbyMediaManager.playButtonClick(context)
                    stageSheetChapter = null
                }
            )
        }

        AnimatedVisibility(
            visible = toastText != null,
            enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { -it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 54.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(TbcPalette.WoodDark.copy(alpha = 0.95f))
                    .border(2.5.dp, TbcPalette.GoldMid, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                StoryOutlinedText(
                    text = toastText.orEmpty(),
                    fontSize = 12.sp,
                    fillColor = TbcPalette.GoldTop,
                    strokeWidthDp = 2.4.dp
                )
            }
        }
    }
}

@Composable
private fun Hi3TbcChapterCard(
    chapter: BahamutStoryChapter,
    artwork: ImageBitmap?,
    isSelected: Boolean,
    isCompleted: Boolean,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    val skewPx = with(density) { 14.dp.toPx() }
    val radiusPx = with(density) { 12.dp.toPx() }
    val cardShape = remember(skewPx, radiusPx) { storyCardShape(skewPx, radiusPx) }

    val focusScale by animateFloatAsState(
        targetValue = if (isSelected) 1.05f else 0.94f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "chapterFocusScale"
    )

    val borderColor = when {
        isSelected && chapter.isUnlocked -> TbcPalette.GoldTop
        isSelected -> Color(0xFFB0BEC5)
        isCompleted -> Color(0xFF00E676)
        chapter.isUnlocked -> TbcPalette.GoldMid.copy(alpha = 0.65f)
        else -> TbcPalette.Ink
    }

    Box(
        modifier = Modifier
            .width(236.dp)
            .fillMaxHeight(0.92f)
            .graphicsLayer {
                scaleX = focusScale
                scaleY = focusScale
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 4.dp, y = 5.dp)
                .clip(cardShape)
                .background(TbcPalette.Ink)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(cardShape)
                .background(TbcPalette.WoodDark)
                .border(if (isSelected) 3.2.dp else 2.2.dp, borderColor, cardShape)
        ) {
            if (artwork != null) {
                Image(
                    bitmap = artwork,
                    contentDescription = chapter.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    chapter.accentTop.copy(alpha = if (chapter.isUnlocked) 0.35f else 0.14f),
                                    TbcPalette.WoodMid,
                                    TbcPalette.WoodDark
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(86.dp)) {
                        drawChapterEmblem(
                            chapterIndex = chapter.index,
                            primary = if (chapter.isUnlocked) chapter.accentTop else Color(0xFF90A4AE),
                            secondary = chapter.accentBot
                        )
                    }
                }
            }

            if (!chapter.isUnlocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x990D0704))
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0xB8140A04),
                            0.35f to Color.Transparent,
                            0.62f to Color(0x55140A04),
                            1.0f to Color(0xEC140A04)
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (chapter.isUnlocked) TbcPalette.GoldMid else Color(0xFF37474F)
                        )
                        .border(1.6.dp, TbcPalette.Ink, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = chapter.codeLabel,
                        color = if (chapter.isUnlocked) TbcPalette.Ink else Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            when {
                                isCompleted -> Color(0xDD00695C)
                                chapter.isUnlocked -> Color(0xCC1B5E20)
                                else -> Color(0xCC263238)
                            }
                        )
                        .border(
                            1.4.dp,
                            when {
                                isCompleted -> TbcPalette.GoldTop
                                chapter.isUnlocked -> Color(0xFF69F0AE)
                                else -> Color(0x88CFD8DC)
                            },
                            RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = when {
                            isCompleted -> "✓ HOÀN THÀNH"
                            chapter.isUnlocked -> "MỞ KHÓA"
                            else -> "CHƯA MỞ"
                        },
                        color = when {
                            isCompleted -> TbcPalette.GoldTop
                            chapter.isUnlocked -> Color(0xFFB9F6CA)
                            else -> Color(0xFFCFD8DC)
                        },
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 18.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = chapter.actRoman,
                    color = if (chapter.isUnlocked) TbcPalette.GoldTop else Color(0xFFB0BEC5),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic
                )
                StoryOutlinedText(
                    text = chapter.title,
                    fontSize = 13.5.sp,
                    fillColor = if (chapter.isUnlocked) Color.White else Color(0xFFCFD8DC),
                    strokeWidthDp = 2.6.dp,
                    textAlign = TextAlign.Start
                )
            }
        }
    }
}

@Composable
private fun ChapterStagePreviewOverlay(
    chapter: BahamutStoryChapter,
    clearedStages: Set<String>,
    isChapter2Cleared: Boolean,
    onSelectStage: (StoryStageNode) -> Unit,
    onCompleteChapter2Quickly: (() -> Unit)?,
    onClose: () -> Unit
) {
    val density = LocalDensity.current
    val skewPx = with(density) { 10.dp.toPx() }
    val cardShape = remember(skewPx) { storySlantedShape(skewPx) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9120803))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(TbcPalette.WoodMid, TbcPalette.WoodDark)
                    )
                )
                .border(3.dp, TbcPalette.GoldMid, RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(TbcPalette.GoldMid)
                            .border(1.8.dp, TbcPalette.Ink, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = chapter.codeLabel,
                            color = TbcPalette.Ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    val stageRangeTitle = if (chapter.index == 1) {
                        "${chapter.title} (Tutorial • 1.1)"
                    } else {
                        chapter.title
                    }
                    StoryOutlinedText(
                        text = stageRangeTitle,
                        fontSize = 14.5.sp,
                        fillColor = TbcPalette.GoldTop,
                        strokeWidthDp = 3.dp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onCompleteChapter2Quickly != null) {
                        StorySmallActionButton(
                            label = "HOÀN THÀNH CHAP 2",
                            bgTop = Color(0xFF69F0AE),
                            bgBot = Color(0xFF00897B),
                            textColor = Color.White,
                            useOutlineText = true,
                            onClick = onCompleteChapter2Quickly
                        )
                    } else if (chapter.index == 2 && isChapter2Cleared) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(Color(0xFF004D40))
                                .border(1.5.dp, Color(0xFF69F0AE), RoundedCornerShape(7.dp))
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "✓ CHAP 2 CLEAR",
                                color = Color(0xFF69F0AE),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    StorySmallActionButton(
                        label = "ĐÓNG",
                        bgTop = TbcPalette.RedTop,
                        bgBot = TbcPalette.RedBot,
                        textColor = Color.White,
                        useOutlineText = true,
                        onClick = onClose
                    )
                }
            }

            if (chapter.stages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Các màn chơi của chương này đang được phát triển.",
                        color = TbcPalette.CreamTop.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(chapter.stages) { st ->
                        val isCleared = st.code in clearedStages
                        val cardBrush = when {
                            st.isTutorial -> Brush.verticalGradient(
                                listOf(TbcPalette.GoldTop, TbcPalette.GoldMid, TbcPalette.GoldBot)
                            )
                            st.isBoss -> Brush.verticalGradient(
                                listOf(Color(0xFFFF7961), Color(0xFFB71C1C))
                            )
                            else -> Brush.verticalGradient(
                                listOf(TbcPalette.CreamTop, TbcPalette.CreamBot)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(176.dp)
                                .height(102.dp)
                                .clip(cardShape)
                                .background(cardBrush)
                                .border(
                                    width = if (isCleared) 2.8.dp else 2.4.dp,
                                    color = if (isCleared) Color(0xFF00E676) else TbcPalette.Ink,
                                    shape = cardShape
                                )
                                .clickable { onSelectStage(st) }
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isCleared) "✓ ${st.code}" else st.code,
                                        color = when {
                                            st.isTutorial -> TbcPalette.Ink
                                            st.isBoss -> TbcPalette.GoldTop
                                            else -> TbcPalette.OrangeHot
                                        },
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(
                                                when {
                                                    st.isTutorial -> TbcPalette.WoodDark
                                                    st.isBoss -> Color(0x881A0F07)
                                                    else -> Color(0x221A0F07)
                                                }
                                            )
                                            .padding(horizontal = 6.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = st.energyLabel,
                                            color = when {
                                                st.isTutorial -> TbcPalette.GoldTop
                                                st.isBoss -> Color.White
                                                else -> TbcPalette.WoodMid
                                            },
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }

                                Text(
                                    text = st.name,
                                    color = when {
                                        st.isTutorial -> TbcPalette.Ink
                                        st.isBoss -> Color.White
                                        else -> TbcPalette.Ink
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryTopBar(
    ribbonTitle: String,
    subBadge: String?,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onRibbonClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val skewPx = with(LocalDensity.current) { 10.dp.toPx() }
    val ribbonShape = remember(skewPx) { storySlantedShape(skewPx) }

    val ribbonInteraction = remember { MutableInteractionSource() }
    val ribbonPressed by ribbonInteraction.collectIsPressedAsState()
    val ribbonScale by animateFloatAsState(
        targetValue = if (ribbonPressed && onRibbonClick != null) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessHigh),
        label = "storyRibbonScale"
    )
    val ribbonShift by animateDpAsState(
        targetValue = if (ribbonPressed && onRibbonClick != null) 2.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "storyRibbonShift"
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StorySmallActionButton(
                label = "QUAY LẠI",
                bgTop = TbcPalette.CreamTop,
                bgBot = TbcPalette.CreamBot,
                textColor = TbcPalette.Ink,
                useOutlineText = false,
                onClick = {
                    LobbyMediaManager.playButtonClick(context)
                    onBack()
                }
            )

            Box(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = ribbonScale
                        scaleY = ribbonScale
                    }
                    .then(
                        if (onRibbonClick != null) {
                            Modifier.clickable(
                                interactionSource = ribbonInteraction,
                                indication = null,
                                onClick = onRibbonClick
                            )
                        } else {
                            Modifier
                        }
                    )
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .offset(x = 2.5.dp, y = 3.dp)
                        .clip(ribbonShape)
                        .background(TbcPalette.Ink)
                )
                Row(
                    modifier = Modifier
                        .offset(x = ribbonShift, y = ribbonShift)
                        .clip(ribbonShape)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(TbcPalette.GoldTop, TbcPalette.GoldMid, TbcPalette.GoldBot)
                            )
                        )
                        .border(2.5.dp, TbcPalette.Ink, ribbonShape)
                        .padding(horizontal = 18.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Canvas(modifier = Modifier.size(18.dp)) {
                        drawStoryBookIcon(TbcPalette.Ink, TbcPalette.OrangeHot)
                    }
                    StoryOutlinedText(
                        text = ribbonTitle,
                        fontSize = 14.5.sp,
                        fillColor = Color.White,
                        strokeWidthDp = 3.2.dp,
                        letterSpacing = 0.8.sp
                    )
                }
            }

            if (!subBadge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(TbcPalette.WoodDark)
                        .border(1.6.dp, TbcPalette.GoldMid, RoundedCornerShape(7.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = subBadge,
                        color = TbcPalette.GoldTop,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StorySmallActionButton(
                label = if (isMuted) "TẮT NHẠC" else "NHẠC",
                bgTop = if (isMuted) Color(0xFFB0BEC5) else Color(0xFF81D4FA),
                bgBot = if (isMuted) Color(0xFF546E7A) else Color(0xFF0288D1),
                textColor = Color.White,
                useOutlineText = true,
                onClick = {
                    LobbyMediaManager.playButtonClick(context)
                    onToggleMute()
                }
            )
            StorySmallActionButton(
                label = "SẢNH",
                bgTop = Color(0xFFFF8A65),
                bgBot = Color(0xFFD84315),
                textColor = Color.White,
                useOutlineText = true,
                onClick = {
                    LobbyMediaManager.playButtonClick(context)
                    onHome()
                }
            )
        }
    }
}

@Composable
private fun StorySmallActionButton(
    label: String,
    bgTop: Color,
    bgBot: Color,
    textColor: Color,
    useOutlineText: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessHigh),
        label = "storyTopBtn"
    )
    val shift by animateDpAsState(
        targetValue = if (pressed) 2.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "storyTopShift"
    )

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 2.dp, y = 2.5.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(TbcPalette.Ink)
        )
        Box(
            modifier = Modifier
                .height(36.dp)
                .offset(x = shift, y = shift)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.verticalGradient(colors = listOf(bgTop, bgBot)))
                .border(2.4.dp, TbcPalette.Ink, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            if (useOutlineText) {
                StoryOutlinedText(
                    text = label,
                    fontSize = 11.sp,
                    fillColor = textColor,
                    strokeWidthDp = 2.5.dp
                )
            } else {
                Text(
                    text = label,
                    color = textColor,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun StoryCampaignButton(
    entry: StoryCampaignEntry,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    val skewPx = with(density) { 8.dp.toPx() }
    val radiusPx = with(density) { 10.dp.toPx() }
    val shape = remember(skewPx, radiusPx) { storyCardShape(skewPx, radiusPx) }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scope = rememberCoroutineScope()
    val flashAnim = remember { Animatable(0f) }

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessHigh),
        label = "storyModeScale"
    )
    val pressShift by animateDpAsState(
        targetValue = if (pressed) 2.5.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "storyModeShift"
    )

    val highlight = maxOf(if (pressed) 1f else 0f, flashAnim.value)
    val borderColor = when {
        highlight > 0.05f -> lerp(TbcPalette.Ink, Color.White, highlight)
        selected -> TbcPalette.GoldTop
        else -> TbcPalette.Ink
    }
    val borderWidth = if (selected) 3.dp else 2.4.dp

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale * (1f - 0.025f * flashAnim.value)
                scaleY = pressScale * (1f - 0.025f * flashAnim.value)
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    scope.launch {
                        flashAnim.snapTo(1f)
                        flashAnim.animateTo(0f, tween(200, easing = FastOutSlowInEasing))
                    }
                    onClick()
                }
            )
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 3.dp, y = 4.dp)
                .clip(shape)
                .background(TbcPalette.Ink)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = pressShift, y = pressShift)
                .clip(shape)
                .background(
                    if (selected) {
                        Brush.verticalGradient(
                            colors = listOf(TbcPalette.GoldTop, TbcPalette.GoldMid, TbcPalette.GoldBot)
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(TbcPalette.WoodMid, TbcPalette.WoodDark)
                        )
                    }
                )
                .border(borderWidth, borderColor, shape)
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            if (highlight > 0.01f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.White.copy(alpha = 0.25f * highlight))
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) TbcPalette.WoodDark else Color(0x661A0F07))
                            .border(
                                2.dp,
                                if (selected) TbcPalette.Ink else TbcPalette.GoldMid.copy(alpha = 0.45f),
                                RoundedCornerShape(8.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(18.dp)) {
                            if (entry.isReady) {
                                drawStoryDragonGlyph(if (selected) TbcPalette.GoldTop else TbcPalette.CreamBot)
                            } else {
                                drawStoryLockGlyph(TbcPalette.CreamBot.copy(alpha = 0.75f))
                            }
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (selected) {
                            StoryOutlinedText(
                                text = entry.title,
                                fontSize = 13.5.sp,
                                fillColor = Color.White,
                                strokeWidthDp = 2.8.dp,
                                textAlign = TextAlign.Start
                            )
                        } else {
                            Text(
                                text = entry.title,
                                color = TbcPalette.CreamTop.copy(alpha = if (entry.isReady) 1f else 0.72f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = entry.subtitle,
                            color = if (selected) Color(0xFF2B1406) else TbcPalette.CreamBot.copy(alpha = 0.72f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (selected) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(TbcPalette.WoodDark)
                            .border(1.5.dp, TbcPalette.Ink, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "▶",
                            color = TbcPalette.GoldTop,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x881A0F07))
                            .border(1.dp, TbcPalette.GoldMid.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = entry.badgeText,
                            color = TbcPalette.GoldMid.copy(alpha = 0.85f),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryPreviewScreen16x9(
    entry: StoryCampaignEntry,
    bitmap: ImageBitmap?,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "storyPreviewSheen")
    val sheenPos by infinite.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, delayMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "storyPreviewSheenPos"
    )

    val frameShape = RoundedCornerShape(14.dp)

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 4.dp, y = 5.dp)
                .clip(frameShape)
                .background(TbcPalette.Ink)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(frameShape)
                .background(TbcPalette.WoodDark)
                .border(3.dp, TbcPalette.GoldMid, frameShape)
                .padding(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF160C06))
                    .border(2.dp, TbcPalette.Ink, RoundedCornerShape(10.dp))
            ) {
                if (entry == StoryCampaignEntry.CREATOR_MODE) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF1A2636),
                                        Color(0xFF101926),
                                        Color(0xFF0A0F18)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 18.dp)
                        ) {
                            StoryOutlinedText(
                                text = "CREATOR MODE",
                                fontSize = 20.sp,
                                fillColor = Color(0xFF00E5FF),
                                strokeWidthDp = 3.2.dp
                            )
                            Text(
                                text = "Chọn bất kỳ enemy • Chỉnh % HP / % ATK • Khóa vị trí LOCK",
                                color = Color(0xFFCFD8DC),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = entry.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF3E2412),
                                        Color(0xFF241308),
                                        Color(0xFF140904)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            StoryOutlinedText(
                                text = "BAHAMUT PHIÊU LƯU KÝ",
                                fontSize = 17.sp,
                                fillColor = TbcPalette.GoldTop,
                                strokeWidthDp = 3.dp
                            )
                            Text(
                                text = "assets/battle/story/bahamut_adventure.png (16:9)",
                                color = TbcPalette.CreamBot.copy(alpha = 0.8f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.34f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xCC120803))
                            )
                        )
                )

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val bandW = size.width * 0.16f
                    val startX = size.width * sheenPos
                    val sheenPath = Path().apply {
                        moveTo(startX, 0f)
                        lineTo(startX + bandW, 0f)
                        lineTo(startX + bandW - size.height * 0.35f, size.height)
                        lineTo(startX - size.height * 0.35f, size.height)
                        close()
                    }
                    drawPath(sheenPath, color = Color(0x1EFFFFFF))
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(TbcPalette.WoodDark.copy(alpha = 0.90f))
                        .border(1.8.dp, TbcPalette.GoldMid, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (entry == StoryCampaignEntry.CREATOR_MODE) Color(0xFF00E5FF)
                                else Color(0xFF69F0AE)
                            )
                    )
                    Text(
                        text = if (entry == StoryCampaignEntry.CREATOR_MODE) {
                            "CHẾ ĐỘ: ${entry.title.uppercase()}"
                        } else {
                            "TRUYỆN: ${entry.title.uppercase()}"
                        },
                        color = TbcPalette.GoldTop,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic
                    )
                }

                Text(
                    text = entry.subtitle,
                    color = TbcPalette.CreamTop,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun StoryStartButton(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val skewPx = with(LocalDensity.current) { 14.dp.toPx() }
    val shape = remember(skewPx) { storySlantedShape(skewPx) }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scope = rememberCoroutineScope()
    val tapFlash = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "storyStartAnim")
    val pulseScale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = if (enabled) 1.028f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "storyStartPulse"
    )
    val sheenPos by infinite.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, delayMillis = 800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "storyStartSheen"
    )

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else pulseScale,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessHigh),
        label = "storyStartPressScale"
    )
    val pressShift by animateDpAsState(
        targetValue = if (pressed) 3.5.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "storyStartShift"
    )

    val highlight = maxOf(if (pressed) 1f else 0f, tapFlash.value)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    scope.launch {
                        tapFlash.snapTo(1f)
                        tapFlash.animateTo(0f, tween(200, easing = FastOutSlowInEasing))
                    }
                    onClick()
                }
            )
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 3.5.dp, y = 4.5.dp)
                .clip(shape)
                .background(TbcPalette.Ink)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = pressShift, y = pressShift)
                .clip(shape)
                .background(
                    if (enabled) {
                        Brush.verticalGradient(
                            colors = listOf(TbcPalette.GoldTop, Color(0xFFFF9800), TbcPalette.OrangeHot)
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF607D8B), Color(0xFF37474F), Color(0xFF263238))
                        )
                    }
                )
                .border(3.2.dp, lerp(TbcPalette.Ink, Color.White, highlight * 0.75f), shape)
        ) {
            if (enabled) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dotColor = Color(0x30B71C1C)
                    val step = 8.dp.toPx()
                    for (row in 0..2) {
                        for (col in 0..5) {
                            val cx = 18.dp.toPx() + col * step
                            val cy = size.height - 7.dp.toPx() - row * step * 0.8f
                            val r = (3.0f - col * 0.35f).coerceAtLeast(0.8f).dp.toPx()
                            drawCircle(dotColor, radius = r, center = Offset(cx, cy))
                        }
                    }

                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0x66FFFFFF), Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.44f
                        )
                    )

                    val bandW = size.width * 0.22f
                    val startX = size.width * sheenPos
                    val sheenPath = Path().apply {
                        moveTo(startX, 0f)
                        lineTo(startX + bandW, 0f)
                        lineTo(startX + bandW - 20.dp.toPx(), size.height)
                        lineTo(startX - 20.dp.toPx(), size.height)
                        close()
                    }
                    drawPath(sheenPath, color = Color(0x45FFFFFF))
                }
            }

            if (highlight > 0.01f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.White.copy(alpha = 0.28f * highlight))
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(if (enabled) -6f else 0f)
                ) {
                    if (enabled) {
                        drawStoryBookIcon(TbcPalette.Ink, Color.White)
                    } else {
                        drawStoryLockGlyph(Color.White)
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                StoryOutlinedText(
                    text = label,
                    fontSize = 19.sp,
                    fillColor = Color.White,
                    strokeWidthDp = 3.8.dp,
                    shadowOffsetDp = 2.dp,
                    letterSpacing = 1.2.sp
                )
            }
        }
    }
}

@Composable
private fun StoryOutlinedText(
    text: String,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fillColor: Color = Color.White,
    outlineColor: Color = TbcPalette.Ink,
    strokeWidthDp: Dp = 3.2.dp,
    shadowOffsetDp: Dp = 1.5.dp,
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

private fun DrawScope.drawStoryBookIcon(inkColor: Color, pageFill: Color) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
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
    drawPath(leftPage, color = pageFill)
    drawPath(rightPage, color = pageFill)
    drawPath(leftPage, color = inkColor, style = stroke)
    drawPath(rightPage, color = inkColor, style = stroke)
}

private fun DrawScope.drawStoryDragonGlyph(color: Color) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val wing = Path().apply {
        moveTo(w * 0.16f, h * 0.74f)
        lineTo(w * 0.26f, h * 0.24f)
        lineTo(w * 0.50f, h * 0.44f)
        lineTo(w * 0.74f, h * 0.24f)
        lineTo(w * 0.84f, h * 0.74f)
        lineTo(w * 0.50f, h * 0.62f)
        close()
    }
    drawPath(wing, color = color, style = stroke)
}

private fun DrawScope.drawStoryLockGlyph(color: Color) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawArc(
        color = color,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(w * 0.28f, h * 0.16f),
        size = androidx.compose.ui.geometry.Size(w * 0.44f, h * 0.42f),
        style = stroke
    )
    drawRect(
        color = color,
        topLeft = Offset(w * 0.22f, h * 0.42f),
        size = androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.42f),
        style = stroke
    )
}

private fun DrawScope.drawChapterEmblem(
    chapterIndex: Int,
    primary: Color,
    secondary: Color
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val stroke = Stroke(width = w * 0.06f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    drawCircle(
        color = secondary.copy(alpha = 0.35f),
        radius = w * 0.44f,
        center = Offset(cx, cy)
    )
    drawCircle(
        color = primary,
        radius = w * 0.44f,
        center = Offset(cx, cy),
        style = stroke
    )

    when (chapterIndex) {
        1 -> drawStoryDragonGlyph(primary)
        2 -> {
            val bolt = Path().apply {
                moveTo(w * 0.56f, h * 0.18f)
                lineTo(w * 0.32f, h * 0.52f)
                lineTo(w * 0.50f, h * 0.52f)
                lineTo(w * 0.42f, h * 0.82f)
                lineTo(w * 0.68f, h * 0.46f)
                lineTo(w * 0.50f, h * 0.46f)
                close()
            }
            drawPath(bolt, color = primary)
        }
        3 -> {
            drawCircle(color = primary, radius = w * 0.24f, center = Offset(cx, cy), style = stroke)
            drawCircle(color = primary, radius = w * 0.10f, center = Offset(cx, cy))
        }
        else -> {
            val crown = Path().apply {
                moveTo(w * 0.24f, h * 0.68f)
                lineTo(w * 0.28f, h * 0.36f)
                lineTo(w * 0.42f, h * 0.50f)
                lineTo(w * 0.50f, h * 0.28f)
                lineTo(w * 0.58f, h * 0.50f)
                lineTo(w * 0.72f, h * 0.36f)
                lineTo(w * 0.76f, h * 0.68f)
                close()
            }
            drawPath(crown, color = primary)
        }
    }
}
