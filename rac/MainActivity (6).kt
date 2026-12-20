package com.hina.tbcbook

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.AnimPackManager
import com.hina.tbcbook.core.assets.IconPackLoader
import com.hina.tbcbook.core.assets.WikiIconLoader
import com.hina.tbcbook.core.parser.ComboTsvParser
import com.hina.tbcbook.core.parser.TbcTsvParser
import com.hina.tbcbook.core.stats.CatCombo
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.core.stats.EnemyUnit
import com.hina.tbcbook.ui.AnimDownloadScreen
import com.hina.tbcbook.ui.battle.CatSolosScreen
import com.hina.tbcbook.ui.catarmy.CatArmyListScreen
import com.hina.tbcbook.ui.catarmy.CatDetailScreen
import com.hina.tbcbook.ui.components.BattleDoorTransitionHost
import com.hina.tbcbook.ui.components.rememberBattleDoorController
import com.hina.tbcbook.ui.formation.FormationScreen
import com.hina.tbcbook.ui.lobby.LobbyMediaManager
import com.hina.tbcbook.ui.lobby.MainLobbyScreen
import com.hina.tbcbook.ui.lobby.SplashIntroScreen
import com.hina.tbcbook.ui.story.BahamutStoryChapter
import com.hina.tbcbook.ui.story.StoryBattleSession
import com.hina.tbcbook.ui.story.StoryGameScreen
import com.hina.tbcbook.ui.story.StoryModeScreen
import com.hina.tbcbook.ui.story.StoryScriptRegistry
import com.hina.tbcbook.ui.story.StoryStageNode
import com.hina.tbcbook.ui.story.StoryVnScreen
import com.hina.tbcbook.ui.story.StoryVnScript
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private enum class AppStage {
    SPLASH,
    ANIM_DOWNLOAD,
    LOBBY,
    FORMATION,
    CAT_ARMY_LIST,
    CAT_DETAIL,
    CAT_SOLOS,
    STORY_MODE,
    STORY_VN,
    STORY_GAME
}

private enum class ActiveAudioZone {
    NONE,
    LOBBY,
    CAT_ARMY,
    FORMATION
}

private data class LoadedAppCore(
    val catGroups: List<CatGroup>,
    val enemyUnits: List<EnemyUnit>,
    val catCombos: List<CatCombo>,
    val animLoader: AnimPackLoader?,
    val iconLoader: IconPackLoader?,
    val wikiIconLoader: WikiIconLoader?,
    val currencyIcons: List<ImageBitmap>,
    val hasFullPacks: Boolean
)

class MainActivity : ComponentActivity() {

    companion object {
        private const val CRASH_LOG_FILE = "last_crash.txt"

        @Volatile
        private var crashHandlerInstalled = false
    }

    private var lobbyMediaManager: LobbyMediaManager? = null
    private var activeAudioZone: ActiveAudioZone = ActiveAudioZone.NONE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installCrashLogger()

        val media = LobbyMediaManager(applicationContext)
        lobbyMediaManager = media

        val crashFile = File(filesDir, CRASH_LOG_FILE)
        val previousCrashLog = runCatching {
            if (crashFile.exists() && crashFile.length() > 0L) {
                crashFile.readText(Charsets.UTF_8)
            } else null
        }.getOrNull()

        // Kích hoạt DebugCfBuff nếu tệp DebugCfBuff.kt tồn tại (xóa tệp đó là tự tắt)
        runCatching {
            Class.forName("com.hina.tbcbook.DebugCfBuff")
                .getMethod("apply", Context::class.java)
                .invoke(null, this)
        }

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HinaTbcBookRoot(
                        lobbyMedia = media,
                        initialCrashLog = previousCrashLog,
                        onClearCrashLog = { runCatching { crashFile.delete() } },
                        onAudioZoneChanged = { zone -> activeAudioZone = zone }
                    )
                }
            }
        }

        window.decorView.post {
            runCatching { enableImmersiveFullscreen() }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            runCatching { enableImmersiveFullscreen() }
        }
    }

    override fun onPause() {
        super.onPause()
        runCatching { lobbyMediaManager?.pauseBgm() }
    }

    override fun onResume() {
        super.onResume()
        if (activeAudioZone != ActiveAudioZone.NONE) {
            runCatching { lobbyMediaManager?.resumeBgm() }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching { lobbyMediaManager?.stopBgm() }
    }

    private fun installCrashLogger() {
        if (crashHandlerInstalled) return
        crashHandlerInstalled = true
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                File(filesDir, CRASH_LOG_FILE).writeText(
                    "Thread: ${thread.name}\n\n${throwable.stackTraceToString()}",
                    Charsets.UTF_8
                )
            }
            prev?.uncaughtException(thread, throwable)
        }
    }

    @Suppress("DEPRECATION")
    private fun enableImmersiveFullscreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let { controller ->
                controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        }
    }
}

@Composable
private fun HinaTbcBookRoot(
    lobbyMedia: LobbyMediaManager,
    initialCrashLog: String?,
    onClearCrashLog: () -> Unit,
    onAudioZoneChanged: (ActiveAudioZone) -> Unit
) {
    val context = LocalContext.current
    val animPackManager = remember { AnimPackManager(context) }
    val doorController = rememberBattleDoorController()

    var crashLog by remember { mutableStateOf(initialCrashLog) }
    var stage by remember { mutableStateOf(AppStage.SPLASH) }
    var isCoreLoading by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(lobbyMedia.isMuted) }
    var catGroups by remember { mutableStateOf<List<CatGroup>>(emptyList()) }
    var enemyUnits by remember { mutableStateOf<List<EnemyUnit>>(emptyList()) }
    var catCombos by remember { mutableStateOf<List<CatCombo>>(emptyList()) }
    var animLoader by remember { mutableStateOf<AnimPackLoader?>(null) }
    var iconLoader by remember { mutableStateOf<IconPackLoader?>(null) }
    var wikiIconLoader by remember { mutableStateOf<WikiIconLoader?>(null) }
    var currencyIcons by remember { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    var hasFullPacks by remember {
        mutableStateOf(runCatching { animPackManager.hasCompleteLocalPacks() }.getOrDefault(false))
    }
    var lobbyVisitTrigger by remember { mutableIntStateOf(0) }
    var storyModeRefreshTrigger by remember { mutableIntStateOf(0) }

    // Đánh dấu mở Formation từ nút STORY MODE màu vàng để quay lại đúng StoryModeScreen
    var returnToStoryModeAfterFormation by remember { mutableStateOf(false) }

    var activeCatList by remember { mutableStateOf<List<CatGroup>>(emptyList()) }
    var selectedCatIndex by remember { mutableIntStateOf(0) }

    var activeVnScript by remember { mutableStateOf<StoryVnScript?>(null) }
    var activeGameSession by remember { mutableStateOf<StoryBattleSession?>(null) }
    var returnToChapterSelect by remember { mutableStateOf(false) }

    val toggleMute: () -> Unit = {
        val next = !isMuted
        isMuted = next
        lobbyMedia.isMuted = next
    }

    LaunchedEffect(Unit) {
        isCoreLoading = true
        val loaded = withContext(Dispatchers.IO) {
            fun readAsset(path: String): String =
                context.assets.open(path).bufferedReader().use { it.readText() }

            val cats = runCatching {
                TbcTsvParser.parseCatDatabase(
                    catTsv = readAsset("data/cat.tsv"),
                    catStatTsv = readAsset("data/catstat.tsv"),
                    tcatTsv = readAsset("data/tcat.tsv")
                )
            }.getOrDefault(emptyList())

            val enemies = runCatching {
                TbcTsvParser.parseEnemyDatabase(
                    enemyTsv = readAsset("data/enemy.tsv"),
                    tenemyTsv = readAsset("data/tenemy.tsv")
                )
            }.getOrDefault(emptyList())

            val combos = runCatching {
                ComboTsvParser.parseCombos(
                    combosTsv = readAsset("data/combos.tsv"),
                    tcomboTsv = readAsset("data/tcombo.tsv")
                )
            }.getOrDefault(emptyList())

            LoadedAppCore(
                catGroups = cats,
                enemyUnits = enemies,
                catCombos = combos,
                animLoader = runCatching { AnimPackLoader(context) }.getOrNull(),
                iconLoader = runCatching { IconPackLoader(context) }.getOrNull(),
                wikiIconLoader = runCatching { WikiIconLoader(context) }.getOrNull(),
                currencyIcons = runCatching { lobbyMedia.loadCurrencyIcons(maxCount = 2) }.getOrDefault(emptyList()),
                hasFullPacks = runCatching { animPackManager.hasCompleteLocalPacks() }.getOrDefault(false)
            )
        }
        catGroups = loaded.catGroups
        enemyUnits = loaded.enemyUnits
        catCombos = loaded.catCombos
        animLoader = loaded.animLoader
        iconLoader = loaded.iconLoader
        wikiIconLoader = loaded.wikiIconLoader
        currencyIcons = loaded.currencyIcons
        hasFullPacks = loaded.hasFullPacks
        isCoreLoading = false
        lobbyVisitTrigger++
    }

    LaunchedEffect(stage, crashLog) {
        if (crashLog != null) {
            onAudioZoneChanged(ActiveAudioZone.NONE)
            runCatching { lobbyMedia.pauseBgm() }
            return@LaunchedEffect
        }
        when (stage) {
            AppStage.LOBBY, AppStage.CAT_SOLOS -> {
                onAudioZoneChanged(ActiveAudioZone.LOBBY)
            }
            AppStage.FORMATION -> {
                onAudioZoneChanged(ActiveAudioZone.FORMATION)
                withContext(Dispatchers.IO) {
                    runCatching { lobbyMedia.startFormationBgm() }
                }
            }
            AppStage.CAT_ARMY_LIST, AppStage.CAT_DETAIL -> {
                onAudioZoneChanged(ActiveAudioZone.CAT_ARMY)
                withContext(Dispatchers.IO) {
                    runCatching { lobbyMedia.startCatArmyBgm() }
                }
            }
            AppStage.STORY_MODE,
            AppStage.STORY_VN,
            AppStage.STORY_GAME,
            AppStage.SPLASH,
            AppStage.ANIM_DOWNLOAD -> {
                onAudioZoneChanged(ActiveAudioZone.NONE)
                runCatching { lobbyMedia.stopBgm() }
            }
        }
    }

    BackHandler(enabled = doorController.isTransitioning) {}

    BackHandler(
        enabled = !doorController.isTransitioning &&
            (stage == AppStage.CAT_DETAIL ||
                stage == AppStage.CAT_ARMY_LIST ||
                stage == AppStage.FORMATION ||
                stage == AppStage.CAT_SOLOS ||
                stage == AppStage.STORY_MODE)
    ) {
        when (stage) {
            AppStage.CAT_DETAIL -> {
                doorController.navigate {
                    stage = AppStage.CAT_ARMY_LIST
                }
            }
            AppStage.FORMATION -> {
                doorController.navigate(isTargetLoading = { isCoreLoading }) {
                    if (returnToStoryModeAfterFormation) {
                        returnToStoryModeAfterFormation = false
                        returnToChapterSelect = false
                        storyModeRefreshTrigger++
                        stage = AppStage.STORY_MODE
                    } else {
                        lobbyVisitTrigger++
                        stage = AppStage.LOBBY
                    }
                }
            }
            AppStage.CAT_ARMY_LIST,
            AppStage.CAT_SOLOS,
            AppStage.STORY_MODE -> {
                doorController.navigate(isTargetLoading = { isCoreLoading }) {
                    returnToStoryModeAfterFormation = false
                    returnToChapterSelect = false
                    lobbyVisitTrigger++
                    stage = AppStage.LOBBY
                }
            }
            else -> Unit
        }
    }

    val activeLog = crashLog
    if (activeLog != null) {
        CrashLogScreen(
            logText = activeLog,
            onContinue = {
                onClearCrashLog()
                crashLog = null
            }
        )
        return
    }

    BattleDoorTransitionHost(
        controller = doorController,
        closeDurationMs = 340,
        openDurationMs = 340,
        minClosedHoldMs = 70L
    ) {
        when (stage) {
            AppStage.SPLASH -> {
                SplashIntroScreen(
                    onFinished = {
                        val complete = runCatching {
                            animPackManager.hasCompleteLocalPacks()
                        }.getOrDefault(false)
                        hasFullPacks = complete
                        if (complete) {
                            doorController.navigate(isTargetLoading = { isCoreLoading }) {
                                lobbyVisitTrigger++
                                stage = AppStage.LOBBY
                            }
                        } else {
                            doorController.navigate {
                                stage = AppStage.ANIM_DOWNLOAD
                            }
                        }
                    }
                )
            }

            AppStage.ANIM_DOWNLOAD -> {
                AnimDownloadScreen(
                    packManager = animPackManager,
                    onCompleted = {
                        runCatching { animLoader?.reload() }
                        hasFullPacks = runCatching {
                            animPackManager.hasCompleteLocalPacks()
                        }.getOrDefault(false)
                        doorController.navigate(isTargetLoading = { isCoreLoading }) {
                            lobbyVisitTrigger++
                            stage = AppStage.LOBBY
                        }
                    },
                    onSkip = {
                        doorController.navigate(isTargetLoading = { isCoreLoading }) {
                            lobbyVisitTrigger++
                            stage = AppStage.LOBBY
                        }
                    }
                )
            }

            AppStage.LOBBY -> {
                MainLobbyScreen(
                    catGroups = catGroups,
                    animLoader = animLoader,
                    lobbyMedia = lobbyMedia,
                    hasFullAnimPacks = hasFullPacks,
                    visitTrigger = lobbyVisitTrigger,
                    onOpenDownloads = {
                        doorController.navigate {
                            stage = AppStage.ANIM_DOWNLOAD
                        }
                    },
                    onOpenCatArmy = {
                        doorController.navigate(isTargetLoading = { isCoreLoading }) {
                            stage = AppStage.CAT_ARMY_LIST
                        }
                    },
                    onOpenFormation = {
                        doorController.navigate(isTargetLoading = { isCoreLoading }) {
                            returnToStoryModeAfterFormation = false
                            stage = AppStage.FORMATION
                        }
                    },
                    onOpenCatSolos = {
                        doorController.navigate {
                            lobbyVisitTrigger++
                            stage = AppStage.CAT_SOLOS
                        }
                    },
                    onOpenStoryMode = {
                        doorController.navigate(isTargetLoading = { isCoreLoading }) {
                            returnToChapterSelect = false
                            storyModeRefreshTrigger++
                            stage = AppStage.STORY_MODE
                        }
                    }
                )
            }

            AppStage.FORMATION -> {
                FormationScreen(
                    catGroups = catGroups,
                    animLoader = animLoader,
                    iconLoader = iconLoader,
                    wikiIconLoader = wikiIconLoader,
                    isMuted = isMuted,
                    onToggleMute = toggleMute,
                    onBack = {
                        doorController.navigate(isTargetLoading = { isCoreLoading }) {
                            if (returnToStoryModeAfterFormation) {
                                returnToStoryModeAfterFormation = false
                                returnToChapterSelect = false
                                storyModeRefreshTrigger++
                                stage = AppStage.STORY_MODE
                            } else {
                                lobbyVisitTrigger++
                                stage = AppStage.LOBBY
                            }
                        }
                    },
                    onHome = {
                        doorController.navigate(isTargetLoading = { isCoreLoading }) {
                            returnToStoryModeAfterFormation = false
                            returnToChapterSelect = false
                            lobbyVisitTrigger++
                            stage = AppStage.LOBBY
                        }
                    },
                    onConfirmProceed = {
                        doorController.navigate(isTargetLoading = { isCoreLoading }) {
                            if (returnToStoryModeAfterFormation) {
                                returnToStoryModeAfterFormation = false
                                returnToChapterSelect = false
                                storyModeRefreshTrigger++
                                stage = AppStage.STORY_MODE
                            } else {
                                lobbyVisitTrigger++
                                stage = AppStage.LOBBY
                            }
                        }
                    }
                )
            }

            AppStage.CAT_SOLOS -> {
                CatSolosScreen(
                    catGroups = catGroups,
                    animLoader = animLoader,
                    iconLoader = iconLoader,
                    wikiIconLoader = wikiIconLoader,
                    doorController = doorController,
                    isMuted = isMuted,
                    onToggleMute = toggleMute,
                    onBack = {
                        doorController.navigate(isTargetLoading = { isCoreLoading }) {
                            lobbyVisitTrigger++
                            stage = AppStage.LOBBY
                        }
                    },
                    onHome = {
                        doorController.navigate(isTargetLoading = { isCoreLoading }) {
                            lobbyVisitTrigger++
                            stage = AppStage.LOBBY
                        }
                    }
                )
            }

            AppStage.STORY_MODE -> {
                StoryModeScreen(
                    doorController = doorController,
                    startInChapterSelect = returnToChapterSelect,
                    refreshTrigger = storyModeRefreshTrigger,
                    isMuted = isMuted,
                    onToggleMute = toggleMute,
                    onLaunchStage = { chapter: BahamutStoryChapter, stageNode: StoryStageNode ->
                        val normalizedCode = stageNode.code.trim()
                        if (normalizedCode == "1.1" || normalizedCode == "1-1") {
                            val session = StoryBattleSession(
                                chapterCode = chapter.codeLabel,
                                chapterTitle = chapter.title,
                                stageCode = "1.1",
                                stageTitle = stageNode.name,
                                isTutorial = false
                            )
                            doorController.navigate {
                                activeGameSession = session
                                returnToChapterSelect = true
                                stage = AppStage.STORY_GAME
                            }
                        } else {
                            val script = StoryScriptRegistry.getScriptForStage(
                                chapterCode = chapter.codeLabel,
                                chapterTitle = chapter.title,
                                stageCode = stageNode.code,
                                stageTitle = stageNode.name,
                                isTutorial = stageNode.isTutorial
                            )
                            doorController.navigate {
                                activeVnScript = script
                                returnToChapterSelect = true
                                stage = AppStage.STORY_VN
                            }
                        }
                    },
                    onBack = {
                        doorController.navigate(isTargetLoading = { isCoreLoading }) {
                            returnToChapterSelect = false
                            lobbyVisitTrigger++
                            stage = AppStage.LOBBY
                        }
                    },
                    onHome = {
                        doorController.navigate(isTargetLoading = { isCoreLoading }) {
                            returnToChapterSelect = false
                            lobbyVisitTrigger++
                            stage = AppStage.LOBBY
                        }
                    },
                    onOpenFormation = {
                        returnToStoryModeAfterFormation = true
                        stage = AppStage.FORMATION
                    },
                    onOpenCreatorMode = {
                        val session = StoryBattleSession(
                            chapterCode = "CUSTOM",
                            chapterTitle = "Creator Mode",
                            stageCode = "SANDBOX",
                            stageTitle = "Sân tập tự do",
                            isTutorial = false,
                            isCreatorMode = true
                        )
                        doorController.navigate(isTargetLoading = { isCoreLoading }) {
                            activeGameSession = session
                            returnToChapterSelect = false
                            stage = AppStage.STORY_GAME
                        }
                    }
                )
            }

            AppStage.STORY_VN -> {
                val script = activeVnScript
                if (script == null) {
                    stage = AppStage.STORY_MODE
                } else {
                    StoryVnScreen(
                        script = script,
                        catGroups = catGroups,
                        animLoader = animLoader,
                        isMuted = isMuted,
                        onFinishVn = { _ ->
                            val session = StoryBattleSession(
                                chapterCode = script.chapterCode,
                                chapterTitle = script.chapterTitle,
                                stageCode = script.stageCode,
                                stageTitle = script.stageTitle,
                                isTutorial = script.isTutorialOnly
                            )
                            doorController.navigate {
                                activeGameSession = session
                                returnToChapterSelect = true
                                stage = AppStage.STORY_GAME
                            }
                        },
                        onExitToChapterList = {
                            doorController.navigate {
                                returnToChapterSelect = true
                                stage = AppStage.STORY_MODE
                            }
                        }
                    )
                }
            }

            AppStage.STORY_GAME -> {
                val session = activeGameSession
                if (session == null) {
                    stage = AppStage.STORY_MODE
                } else {
                    StoryGameScreen(
                        session = session,
                        catGroups = catGroups,
                        enemyUnits = enemyUnits,
                        animLoader = animLoader,
                        iconLoader = iconLoader,
                        isMuted = isMuted,
                        onToggleMute = toggleMute,
                        onXpUpdated = { lobbyVisitTrigger++ },
                        onExitToStoryMode = {
                            doorController.navigate {
                                lobbyVisitTrigger++
                                storyModeRefreshTrigger++
                                returnToChapterSelect = !session.isCreatorMode
                                stage = AppStage.STORY_MODE
                            }
                        }
                    )
                }
            }

            AppStage.CAT_ARMY_LIST -> {
                CatArmyListScreen(
                    catGroups = catGroups,
                    iconLoader = iconLoader,
                    wikiIconLoader = wikiIconLoader,
                    currencyIcons = currencyIcons,
                    isMuted = isMuted,
                    onToggleMute = toggleMute,
                    onBack = {
                        doorController.navigate(isTargetLoading = { isCoreLoading }) {
                            lobbyVisitTrigger++
                            stage = AppStage.LOBBY
                        }
                    },
                    onHome = {
                        doorController.navigate(isTargetLoading = { isCoreLoading }) {
                            lobbyVisitTrigger++
                            stage = AppStage.LOBBY
                        }
                    },
                    onSelectCat = { selected, currentList ->
                        val list = if (currentList.isNotEmpty()) currentList else catGroups
                        val targetIdx = list.indexOfFirst { it.id == selected.id }.coerceAtLeast(0)
                        doorController.navigate {
                            activeCatList = list
                            selectedCatIndex = targetIdx
                            stage = AppStage.CAT_DETAIL
                        }
                    }
                )
            }

            AppStage.CAT_DETAIL -> {
                val list = if (activeCatList.isNotEmpty()) activeCatList else catGroups
                val currentCat = list.getOrNull(selectedCatIndex)
                if (currentCat == null) {
                    stage = AppStage.CAT_ARMY_LIST
                } else {
                    CatDetailScreen(
                        catGroup = currentCat,
                        allCombos = catCombos,
                        iconLoader = iconLoader,
                        wikiIconLoader = wikiIconLoader,
                        animLoader = animLoader,
                        currencyIcons = currencyIcons,
                        isMuted = isMuted,
                        onToggleMute = toggleMute,
                        hasPrev = selectedCatIndex > 0,
                        hasNext = selectedCatIndex < list.lastIndex,
                        onPrevCat = { if (selectedCatIndex > 0) selectedCatIndex-- },
                        onNextCat = { if (selectedCatIndex < list.lastIndex) selectedCatIndex++ },
                        onBack = {
                            doorController.navigate {
                                stage = AppStage.CAT_ARMY_LIST
                            }
                        },
                        onHome = {
                            doorController.navigate(isTargetLoading = { isCoreLoading }) {
                                lobbyVisitTrigger++
                                stage = AppStage.LOBBY
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CrashLogScreen(
    logText: String,
    onContinue: () -> Unit
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Phát hiện lỗi crash ở lần mở trước",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFFF6E6E)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("HinaTBCBookCrash", logText))
                    copied = true
                }
            ) {
                Text(if (copied) "Đã copy lỗi!" else "Copy toàn bộ lỗi")
            }
            OutlinedButton(onClick = onContinue) {
                Text("Xóa log & Thử vào app")
            }
        }
        Surface(
            color = Color(0xFF141720),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Text(
                text = logText,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = Color(0xFFFFCDD2),
                modifier = Modifier
                    .padding(10.dp)
                    .verticalScroll(rememberScrollState())
            )
        }
    }
}
