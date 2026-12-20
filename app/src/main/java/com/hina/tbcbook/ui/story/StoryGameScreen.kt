package com.hina.tbcbook.ui.story

import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.anim.UnitAnimBundle
import com.hina.tbcbook.core.anim.UnitAnimRenderer
import com.hina.tbcbook.core.assets.IconPackLoader
import com.hina.tbcbook.core.parser.TbcTsvParser
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.core.stats.EnemyUnit
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.creator.CreatorEnemyPickerOverlay
import com.hina.tbcbook.ui.creator.CreatorEnemyPlacementOverlay
import com.hina.tbcbook.ui.creator.CreatorEnemySpawnConfig
import com.hina.tbcbook.ui.creator.formatCreatorEnemyId
import com.hina.tbcbook.ui.formation.FormationRepository
import com.hina.tbcbook.ui.formation.FormationRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun StoryGameScreen(
    session: StoryBattleSession,
    catGroups: List<CatGroup>,
    enemyUnits: List<EnemyUnit>,
    animLoader: AnimPackLoader?,
    iconLoader: IconPackLoader?,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onXpUpdated: (Long) -> Unit = {},
    onExitToStoryMode: () -> Unit,
    playerUsername: String = ""
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val formationRepo = remember(context) { FormationRepository(context) }

    val storyAudio = remember { StoryAudioManager(context) }
    val combatSfx = remember { StoryCombatSfxPlayer(context) }
    val battleMusic = remember { StoryBattleMusicPlayer(context) }

    LaunchedEffect(isMuted) {
        storyAudio.isMuted = isMuted
        combatSfx.isMuted = isMuted
        battleMusic.isMuted = isMuted
    }
    DisposableEffect(Unit) {
        onDispose {
            storyAudio.release()
            combatSfx.release()
            battleMusic.release()
        }
    }

    val resolvedPlayerName = remember(context, playerUsername) {
        StoryUnitStatsResolver.resolvePlayerDisplayName(context, playerUsername)
    }

    var fallbackEnemies by remember { mutableStateOf<List<EnemyUnit>>(emptyList()) }
    LaunchedEffect(enemyUnits.isEmpty()) {
        if (enemyUnits.isEmpty()) {
            fallbackEnemies = withContext(Dispatchers.IO) {
                runCatching {
                    val eTsv = context.assets.open("data/enemy.tsv").bufferedReader().use { it.readText() }
                    val tTsv = context.assets.open("data/tenemy.tsv").bufferedReader().use { it.readText() }
                    TbcTsvParser.parseEnemyDatabase(eTsv, tTsv)
                }.getOrDefault(emptyList())
            }
        }
    }
    val effectiveEnemies = enemyUnits.ifEmpty { fallbackEnemies }

    var battleAttemptSeed by remember { mutableIntStateOf(0) }

    val captainHeroStats = remember(catGroups) {
        StoryUnitStatsResolver.resolveBahamutForm2Stats(catGroups)
    }

    val tutorialGuideStats = remember(catGroups) {
        StoryUnitStatsResolver.resolveCatLevel1Stats(
            catGroups = catGroups,
            catId = TUTORIAL_GUIDE_CAT_ID,
            formIndex = TUTORIAL_GUIDE_FORM_INDEX
        )
    }

    // Mỗi trận mới luôn reset về Level 1 (Form 1) vì quyền năng NP chỉ tồn tại tạm thời trong trận
    val normalCatSlots = remember(context, catGroups, session.isTutorial, battleAttemptSeed) {
        if (session.isTutorial) {
            StoryUnitStatsResolver.resolveFirstFiveNormalCats(catGroups)
        } else {
            StoryProgressionManager.resolveActiveBattleSquad(context, catGroups)
        }
    }

    val stageRoster = remember(session, effectiveEnemies) {
        StoryUnitStatsResolver.resolveStageRoster(session, effectiveEnemies)
    }
    val eva02RewardId = remember(catGroups) {
        FormationRules.resolveEva02Id(catGroups)
    }
    val eva02Stats = remember(catGroups, eva02RewardId) {
        StoryUnitStatsResolver.resolveCatLevel1Stats(
            catGroups = catGroups,
            catId = eva02RewardId,
            formIndex = StoryUnitStatsResolver.EVA_02_FORM_1_INDEX
        )
    }
    val tutorialDogeStats = remember(effectiveEnemies) {
        StoryUnitStatsResolver.resolveEnemyStats(effectiveEnemies, 0)
    }

    var skillAssets by remember { mutableStateOf<BattleSkillAssetBundle?>(null) }
    var baseIconBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var baseTowerBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        val (loadedSkills, loadedBaseIcon, loadedBaseTower) = withContext(Dispatchers.IO) {
            Triple(
                BattleSkillAssetLoader.load(context),
                loadBattleAssetBitmap(
                    context,
                    listOf("battle/base_icon.png", "battle/base_icon.webp", "base_icon.png")
                ),
                loadBattleAssetBitmap(
                    context,
                    listOf("battle/base_tower.png", "battle/base_tower.webp", "base_tower.png")
                )
            )
        }
        skillAssets = loadedSkills
        baseIconBitmap = loadedBaseIcon
        baseTowerBitmap = loadedBaseTower
    }

    var outcome by remember(battleAttemptSeed) { mutableStateOf(BattleOutcome.ONGOING) }
    var isPaused by remember(battleAttemptSeed) { mutableStateOf(false) }
    var showExitConfirmDialog by remember(battleAttemptSeed) { mutableStateOf(false) }
    var showBossIntroBanner by remember(battleAttemptSeed) { mutableStateOf(false) }

    // Trạng thái 30s cuối & Sudden Death (Assassin Bear 120.000% ở 00:00)
    var isTimeout30sCountdownActive by remember(battleAttemptSeed) { mutableStateOf(false) }
    var isTimeoutSuddenDeathTriggered by remember(battleAttemptSeed) { mutableStateOf(false) }
    var suddenDeathBannerElapsedSec by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }

    // Trạng thái Tutorial
    var tutorialState by remember(battleAttemptSeed) {
        mutableStateOf(TutorialRuntimeState(step = TutorialStep.STEP_1_INTRO_DELAY))
    }
    var tutorialCameraFocusX by remember(battleAttemptSeed) { mutableFloatStateOf(WORLD_CENTER_X) }
    var tutorialTypewriterCarry by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }
    var tutorialEndCueStarted by remember(battleAttemptSeed) { mutableStateOf(false) }
    val tutorialStationaryEnemyIds = remember(battleAttemptSeed) { mutableSetOf<Long>() }

    // Trạng thái Base (Cọc Triệu Hồi)
    var baseCurrentHp by remember(battleAttemptSeed) {
        mutableIntStateOf(StoryPlayerPrefs.BASE_MAX_HP)
    }
    var isBasePlaced by remember(battleAttemptSeed) { mutableStateOf(false) }
    var isBasePlacementMode by remember(battleAttemptSeed) { mutableStateOf(false) }
    var isHoldingBaseDrop by remember(battleAttemptSeed) { mutableStateOf(false) }
    var basePreviewWorldX by remember(battleAttemptSeed) { mutableFloatStateOf(WORLD_CENTER_X) }
    var baseCooldownRemainingSec by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }

    var isBaseDestroyed by remember(battleAttemptSeed) { mutableStateOf(false) }
    var baseWorldX by remember(battleAttemptSeed) { mutableFloatStateOf(WORLD_CENTER_X) }
    var baseRiseProgress by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }
    var baseHitFlashFrames by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }
    var baseDestroyElapsedSec by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }

    var baseDustWorldX by remember(battleAttemptSeed) { mutableFloatStateOf(WORLD_CENTER_X) }
    var baseDustElapsedSec by remember(battleAttemptSeed) { mutableFloatStateOf(BASE_DUST_DURATION_SEC) }

    LaunchedEffect(battleAttemptSeed) {
        storyAudio.resetAllTimeoutAudio()
        battleMusic.startBattleBgm()
        showBossIntroBanner = false
    }

    LaunchedEffect(isPaused, outcome) {
        if (outcome == BattleOutcome.ONGOING && !isTimeoutSuddenDeathTriggered) {
            battleMusic.setBattleBgmPaused(isPaused)
            storyAudio.setTimeout30sPaused(isPaused)
        }
    }

    var currentWalletCostFloat by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }
    var remainingMatchTimeSec by remember(battleAttemptSeed) { mutableFloatStateOf(MATCH_TIME_LIMIT_SEC) }
    var elapsedVisualSec by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }

    // Trạng thái Sách Xanh Lam & Sách Đỏ
    var skillState by remember(battleAttemptSeed) { mutableStateOf(StorySkillRuntimeState()) }
    var isRedBookOverlayOpen by remember(battleAttemptSeed) { mutableStateOf(false) }
    var redBookCooldownRemainingSec by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }
    var currentMatchNp by remember(battleAttemptSeed) { mutableIntStateOf(0) }
    var selectedNpStep by remember(battleAttemptSeed) { mutableStateOf(NpUpgradeStep.PLUS_1) }
    val catBattleLevels = remember(battleAttemptSeed, normalCatSlots) {
        mutableStateMapOf<Int, Int>().apply {
            normalCatSlots.forEach { slot ->
                put(slot.unitId, 1)
            }
        }
    }
    val droppedNpItems = remember(battleAttemptSeed) { mutableStateListOf<DroppedNpItem>() }

    val isCreatorMode = session.isCreatorMode
    val creatorScope = rememberCoroutineScope()

    var isCreatorCustomMenuOpen by remember(battleAttemptSeed) { mutableStateOf(false) }
    var pendingCreatorSpawnConfig by remember(battleAttemptSeed) { mutableStateOf<CreatorEnemySpawnConfig?>(null) }
    var isCreatorPlacementMode by remember(battleAttemptSeed) { mutableStateOf(false) }
    var lastCreatorSpawnConfig by remember(battleAttemptSeed) { mutableStateOf<CreatorEnemySpawnConfig?>(null) }
    val creatorEnemyDusts = remember(battleAttemptSeed) { mutableStateListOf<CreatorSpawnDust>() }
    val creatorLoadingIds = remember(battleAttemptSeed) { mutableStateMapOf<Int, Boolean>() }

    // Trạng thái chiến đấu của Đội trưởng (Bahamut)
    var playerEffectiveMaxHp by remember(battleAttemptSeed, captainHeroStats.maxHp) {
        mutableIntStateOf(captainHeroStats.maxHp)
    }
    var playerHp by remember(battleAttemptSeed, captainHeroStats.maxHp) {
        mutableIntStateOf(captainHeroStats.maxHp)
    }
    var playerRemainingKbs by remember(battleAttemptSeed, captainHeroStats.knockbacks) {
        mutableIntStateOf(captainHeroStats.knockbacks)
    }
    var playerState by remember(battleAttemptSeed) { mutableStateOf(UnitCombatState.IDLE) }
    var playerWorldX by remember(battleAttemptSeed) { mutableFloatStateOf(WORLD_CENTER_X) }
    var cameraWorldX by remember(battleAttemptSeed) { mutableFloatStateOf(WORLD_CENTER_X - 480f) }
    var cameraZoom by remember(battleAttemptSeed) { mutableFloatStateOf(1.0f) }
    var velocityX by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }
    var facingRight by remember(battleAttemptSeed) { mutableStateOf(true) }
    var currentAnimFrame by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }
    var playerTbaTimerFrames by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }
    var playerFiredHits by remember(battleAttemptSeed) { mutableStateOf<Set<Int>>(emptySet()) }
    var playerKbTimerFrames by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }
    var playerHitFlashFrames by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }
    var playerKoReachedEdge by remember(battleAttemptSeed) { mutableStateOf(false) }
    var playerKoDarkenProgress by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }

    // Trạng thái lõi hành vi của Hướng dẫn viên Nina (Tutorial Guide)
    var guideAllyState by remember(battleAttemptSeed, tutorialGuideStats) {
        mutableStateOf(
            StoryAllyBehaviorEngine.createInitialState(
                id = "tutorial_guide_089",
                role = AllyBehaviorRole.TUTORIAL_GUIDE,
                stats = tutorialGuideStats,
                spawnX = WORLD_CENTER_X + 170f,
                facingRight = false
            )
        )
    }

    val cooldownRemainingMap = remember(battleAttemptSeed) { mutableStateMapOf<Int, Float>() }
    val summonedUnits = remember(battleAttemptSeed) { mutableStateListOf<SummonedStoryUnit>() }
    val activeEnemies = remember(battleAttemptSeed) { mutableStateListOf<ActiveEnemyUnit>() }
    val floatingTexts = remember(battleAttemptSeed) { mutableStateListOf<FloatingCombatText>() }
    var nextInstanceId by remember(battleAttemptSeed) { mutableLongStateOf(100L) }

    LaunchedEffect(battleAttemptSeed) {
        activeEnemies.clear()
        tutorialStationaryEnemyIds.clear()
    }

    var basicBgBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        basicBgBitmap = withContext(Dispatchers.IO) {
            loadBasicBattleBackground(context)
        }
    }

    val baseAllowedZoneBounds = remember(basicBgBitmap) {
        val bg = basicBgBitmap
        val singleTileWorldWidth = if (bg != null && bg.width > 0 && bg.height > 0) {
            TBC_VIEW_HEIGHT_UNITS * (bg.width.toFloat() / bg.height.toFloat())
        } else {
            TBC_VIEW_HEIGHT_UNITS * 1.8f
        }
        val halfThreeTiles = singleTileWorldWidth * 1.5f
        val minX = (WORLD_CENTER_X - halfThreeTiles).coerceAtLeast(WORLD_MIN_X + 60f)
        val maxX = (WORLD_CENTER_X + halfThreeTiles).coerceAtMost(WORLD_MAX_X - 60f)
        minX to maxX
    }
    val minBaseZoneWorldX = baseAllowedZoneBounds.first
    val maxBaseZoneWorldX = baseAllowedZoneBounds.second

    var captainBundle by remember(animLoader, captainHeroStats.unitId, captainHeroStats.formIndex) {
        mutableStateOf<UnitAnimBundle?>(null)
    }
    LaunchedEffect(animLoader, captainHeroStats.unitId, captainHeroStats.formIndex) {
        if (animLoader == null) return@LaunchedEffect
        captainBundle = withContext(Dispatchers.IO) {
            animLoader.loadCatAnim(captainHeroStats.unitId, captainHeroStats.formIndex)
                ?: animLoader.loadCatAnim(captainHeroStats.unitId, 1)
                ?: animLoader.loadCatAnim(captainHeroStats.unitId, 0)
        }
    }

    var guide089Bundle by remember(animLoader) {
        mutableStateOf<UnitAnimBundle?>(null)
    }
    LaunchedEffect(animLoader) {
        if (animLoader == null) return@LaunchedEffect
        guide089Bundle = withContext(Dispatchers.IO) {
            animLoader.loadCatAnim(TUTORIAL_GUIDE_CAT_ID, TUTORIAL_GUIDE_FORM_INDEX)
                ?: animLoader.loadCatAnim(TUTORIAL_GUIDE_CAT_ID, 2)
                ?: animLoader.loadCatAnim(TUTORIAL_GUIDE_CAT_ID, 0)
        }
    }

    // Tải sẵn toàn bộ Form (Form 1 -> Form 4) cho từng đồng minh trong đội hình
    val normalCatBundlesByForm = remember { mutableStateMapOf<Pair<Int, Int>, UnitAnimBundle>() }
    LaunchedEffect(animLoader, normalCatSlots) {
        normalCatBundlesByForm.clear()
        if (animLoader == null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            val map = mutableMapOf<Pair<Int, Int>, UnitAnimBundle>()
            for (slot in normalCatSlots) {
                val formCount = slot.maxAvailableFormCount.coerceAtLeast(1)
                for (fIdx in 0 until formCount) {
                    val bundle = animLoader.loadCatAnim(slot.unitId, fIdx)
                        ?: animLoader.loadCatAnim(slot.unitId, 0)
                    if (bundle != null) {
                        map[slot.unitId to fIdx] = bundle
                    }
                }
            }
            map
        }
        normalCatBundlesByForm.putAll(loaded)
    }

    val enemyBundles = remember { mutableStateMapOf<Int, UnitAnimBundle>() }
    LaunchedEffect(animLoader, stageRoster, isCreatorMode) {
        enemyBundles.clear()
        if (animLoader == null || isCreatorMode) return@LaunchedEffect
        val idsToLoad = buildSet {
            add(0)
            add(ASSASSIN_BEAR_ENEMY_ID)
            add(stageRoster.bossStats.unitId)
            stageRoster.mobPool.forEach { add(it.unitId) }
        }
        val loaded = withContext(Dispatchers.IO) {
            val map = mutableMapOf<Int, UnitAnimBundle>()
            for (eid in idsToLoad) {
                val bundle = runCatching { animLoader.loadEnemyAnim(eid) }.getOrNull()
                if (bundle != null) map[eid] = bundle
            }
            map
        }
        enemyBundles.putAll(loaded)
    }

    var captainHeroIcon by remember(iconLoader, animLoader, captainHeroStats.unitId, captainHeroStats.formIndex) {
        mutableStateOf<ImageBitmap?>(null)
    }
    var guide089Form2Icon by remember(iconLoader, animLoader) {
        mutableStateOf<ImageBitmap?>(null)
    }
    var bossIcon by remember(animLoader, stageRoster.bossStats.unitId) {
        mutableStateOf<ImageBitmap?>(null)
    }
    var eva02Form1Icon by remember(iconLoader, animLoader, eva02Stats.unitId) {
        mutableStateOf<ImageBitmap?>(null)
    }
    val normalCatIconsByForm = remember { mutableStateMapOf<Pair<Int, Int>, ImageBitmap>() }
    LaunchedEffect(
        iconLoader,
        animLoader,
        captainHeroStats.unitId,
        captainHeroStats.formIndex,
        stageRoster.bossStats.unitId,
        eva02Stats.unitId,
        normalCatSlots
    ) {
        normalCatIconsByForm.clear()
        var b: ImageBitmap? = null
        var g: ImageBitmap? = null
        var e: ImageBitmap? = null
        var eva: ImageBitmap? = null
        val map = mutableMapOf<Pair<Int, Int>, ImageBitmap>()

        withContext(Dispatchers.IO) {
            b = StoryUnitStatsResolver.loadUnitIconBitmap(
                context = context,
                iconLoader = iconLoader,
                animLoader = animLoader,
                catId = captainHeroStats.unitId,
                formIndex = captainHeroStats.formIndex
            )
            g = StoryUnitStatsResolver.loadUnitIconBitmap(
                context = context,
                iconLoader = iconLoader,
                animLoader = animLoader,
                catId = TUTORIAL_GUIDE_CAT_ID,
                formIndex = TUTORIAL_GUIDE_FORM_INDEX
            ) ?: StoryUnitStatsResolver.loadUnitIconBitmap(
                context = context,
                iconLoader = iconLoader,
                animLoader = animLoader,
                catId = TUTORIAL_GUIDE_CAT_ID,
                formIndex = 0
            )
            e = StoryUnitStatsResolver.loadEnemyIconBitmap(
                context = context,
                animLoader = animLoader,
                enemyId = stageRoster.bossStats.unitId
            )
            eva = StoryUnitStatsResolver.loadUnitIconBitmap(
                context = context,
                iconLoader = iconLoader,
                animLoader = animLoader,
                catId = eva02Stats.unitId,
                formIndex = eva02Stats.formIndex
            )
            for (slot in normalCatSlots) {
                val formCount = slot.maxAvailableFormCount.coerceAtLeast(1)
                for (fIdx in 0 until formCount) {
                    val ic = StoryUnitStatsResolver.loadUnitIconBitmap(
                        context = context,
                        iconLoader = iconLoader,
                        animLoader = animLoader,
                        catId = slot.unitId,
                        formIndex = fIdx
                    ) ?: if (fIdx > 0) map[slot.unitId to 0] else null
                    if (ic != null) {
                        map[slot.unitId to fIdx] = ic
                    }
                }
            }
        }
        captainHeroIcon = b
        guide089Form2Icon = g
        bossIcon = e
        eva02Form1Icon = eva
        normalCatIconsByForm.putAll(map)
    }
    var touchMoveDirection by remember(battleAttemptSeed) { mutableIntStateOf(0) }

    val anyCreatorOverlayOpen = isCreatorCustomMenuOpen || isCreatorPlacementMode
    val anyBookOverlayOpen = skillState.isOverlayOpen || isRedBookOverlayOpen || anyCreatorOverlayOpen
    val tutorialCanMove = tutorialState.canPlayerMove
    val activeMoveDir = if (
        outcome == BattleOutcome.ONGOING &&
        !isPaused &&
        !anyBookOverlayOpen &&
        !isBasePlacementMode &&
        tutorialCanMove
    ) {
        touchMoveDirection
    } else {
        0
    }
    val currentMoveDirState by rememberUpdatedState(activeMoveDir)
    val isPausedState by rememberUpdatedState(isPaused)

    var viewportWidthPx by remember { mutableFloatStateOf(0f) }
    var viewportHeightPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(activeMoveDir) {
        if (activeMoveDir < 0) facingRight = false
        if (activeMoveDir > 0) facingRight = true
        if (activeMoveDir != 0 && tutorialState.dismissChatOnMove && tutorialState.isChatboxVisible) {
            tutorialState = tutorialState.copy(
                isChatboxVisible = false,
                dimScreenActive = false,
                guideVisible = true,
                dismissChatOnMove = false
            )
        }
    }

    fun enterTutorialRealBattle(skipped: Boolean) {
        touchMoveDirection = 0
        isPaused = false
        isRedBookOverlayOpen = false
        isBasePlacementMode = false
        isHoldingBaseDrop = false
        isCreatorCustomMenuOpen = false
        isCreatorPlacementMode = false
        pendingCreatorSpawnConfig = null
        creatorEnemyDusts.clear()
        isTimeout30sCountdownActive = false
        isTimeoutSuddenDeathTriggered = false
        suddenDeathBannerElapsedSec = 0f
        storyAudio.resetAllTimeoutAudio()
        skillState = StorySkillRuntimeState()
        cooldownRemainingMap.clear()
        summonedUnits.clear()
        droppedNpItems.clear()
        activeEnemies.clear()
        tutorialStationaryEnemyIds.clear()

        val savedBaseHp = if (isCreatorMode) {
            StoryPlayerPrefs.BASE_MAX_HP
        } else {
            StoryPlayerPrefs.getBaseCurrentHp(context)
        }
        baseCurrentHp = savedBaseHp
        isBaseDestroyed = savedBaseHp <= 0
        baseHitFlashFrames = 0f
        baseDestroyElapsedSec = 0f
        baseCooldownRemainingSec = 0f

        if (skipped) {
            playerWorldX = WORLD_CENTER_X
            playerEffectiveMaxHp = captainHeroStats.maxHp
            playerHp = captainHeroStats.maxHp
            playerRemainingKbs = captainHeroStats.knockbacks
            playerState = UnitCombatState.IDLE
            facingRight = true
            currentAnimFrame = 0f
            playerTbaTimerFrames = 0f
            playerFiredHits = emptySet()
            currentWalletCostFloat = 150f
            remainingMatchTimeSec = MATCH_TIME_LIMIT_SEC
            currentMatchNp = 0
            isBasePlaced = false
            baseRiseProgress = 0f
            normalCatSlots.forEach { slot ->
                catBattleLevels[slot.unitId] = 1
            }
        }

        if (!isCreatorMode) {
            val boss = stageRoster.bossStats
            activeEnemies.add(
                ActiveEnemyUnit(
                    instanceId = 1L,
                    stats = boss,
                    isBoss = true,
                    worldX = BOSS_SPAWN_RIGHT_X,
                    currentHp = boss.maxHp,
                    remainingKbs = boss.knockbacks,
                    state = UnitCombatState.WALK
                )
            )
        }

        tutorialState = TutorialRuntimeState(
            step = TutorialStep.TUTORIAL_REAL_BATTLE,
            stepTimerSec = 0f,
            isSkipped = skipped,
            guideVisible = false,
            guideWalking = false
        )
    }

    LaunchedEffect(battleAttemptSeed, isCreatorMode) {
        if (isCreatorMode) {
            enterTutorialRealBattle(skipped = true)
        }
    }

    fun spawnCreatorEnemyAt(config: CreatorEnemySpawnConfig, targetWorldX: Float) {
        val clampedX = targetWorldX.coerceIn(WORLD_MIN_X, WORLD_MAX_X)
        val formattedId = formatCreatorEnemyId(config.enemyId)

        fun pushNotice(msg: String, colorArgb: Int) {
            floatingTexts.add(
                FloatingCombatText(
                    id = nextInstanceId++,
                    text = msg,
                    worldX = clampedX,
                    offsetY = -126f,
                    colorArgb = colorArgb
                )
            )
            if (floatingTexts.size > 28) floatingTexts.removeAt(0)
        }

        if (creatorLoadingIds[config.enemyId] == true) return

        creatorScope.launch {
            creatorLoadingIds[config.enemyId] = true
            try {
                // Tải & kiểm tra model (bọc lỗi để enemy hỏng không gây crash)
                val cached = enemyBundles[config.enemyId]
                val bundle = cached ?: withContext(Dispatchers.IO) {
                    runCatching { animLoader?.loadEnemyAnim(config.enemyId) }.getOrNull()
                }
                if (bundle == null || bundle.animations.isEmpty()) {
                    pushNotice(
                        "Không tải được model #$formattedId!",
                        android.graphics.Color.rgb(255, 82, 82)
                    )
                    combatSfx.playCooldownLockedSfx()
                    return@launch
                }
                // Kiểm tra luôn metrics trước khi add vào sân
                val validMetrics = withContext(Dispatchers.Default) {
                    runCatching { UnitAnimRenderer.measureCanonicalMetrics(bundle) }.getOrNull()
                }
                if (validMetrics == null) {
                    pushNotice(
                        "Model #$formattedId bị lỗi dữ liệu!",
                        android.graphics.Color.rgb(255, 82, 82)
                    )
                    combatSfx.playCooldownLockedSfx()
                    return@launch
                }
                if (cached == null) {
                    enemyBundles[config.enemyId] = bundle
                }

                // Tính chỉ số theo % HP và % ATK (dùng Double tránh tràn Int)
                val baseStats = runCatching {
                    StoryUnitStatsResolver.resolveEnemyStats(effectiveEnemies, config.enemyId)
                }.getOrElse {
                    pushNotice(
                        "Lỗi chỉ số enemy #$formattedId!",
                        android.graphics.Color.rgb(255, 82, 82)
                    )
                    combatSfx.playCooldownLockedSfx()
                    return@launch
                }

                val finalStats = config.applyMagnification(baseStats)

                activeEnemies.add(
                    ActiveEnemyUnit(
                        instanceId = nextInstanceId++,
                        stats = finalStats,
                        isBoss = false,
                        worldX = clampedX,
                        currentHp = finalStats.maxHp,
                        remainingKbs = finalStats.knockbacks,
                        state = UnitCombatState.IDLE,
                        isLocked = config.isLocked,
                        spawnRiseProgress = 0f
                    )
                )
                creatorEnemyDusts.add(CreatorSpawnDust(worldX = clampedX, elapsedSec = 0f))
                combatSfx.playUnitBuySfx { storyAudio.playSummonSfx() }
                pushNotice(
                    "Đã đặt #${formattedId}${if (config.isLocked) " (LOCK)" else ""}",
                    android.graphics.Color.rgb(0, 229, 255)
                )
            } finally {
                creatorLoadingIds.remove(config.enemyId)
            }
        }
    }

    LaunchedEffect(tutorialState.step) {
        if (tutorialState.step == TutorialStep.TUTORIAL_REAL_BATTLE && !isCreatorMode) {
            showBossIntroBanner = false
            delay(650L)
            showBossIntroBanner = true
            delay(BOSS_WARNING_DURATION_MS)
            showBossIntroBanner = false
        }
    }

    fun openTutorialChatPages(
        pages: List<TutorialChatBoxPage>,
        nextStep: TutorialStep,
        dimScreen: Boolean,
        dismissOnMove: Boolean = false
    ) {
        val firstAction = pages.firstOrNull()?.actionOnEnter ?: TutorialChatAction.NONE
        var shiverNonce = tutorialState.guideShiverNonce
        if (firstAction == TutorialChatAction.GRANT_SLOTS_AND_400_COST) {
            storyAudio.playTutorialPowerGrantSfx()
            currentWalletCostFloat = 400f
        } else if (firstAction == TutorialChatAction.TRIGGER_UNIT089_ALERT_SHIVER) {
            storyAudio.playTutorialAlertSfx()
            shiverNonce += 1
        }
        val guideX = if (tutorialState.guideVisible) {
            tutorialState.guideWorldX
        } else {
            (playerWorldX + 170f).coerceIn(WORLD_MIN_X + 80f, WORLD_MAX_X - 80f)
        }
        val faceHero = playerWorldX > guideX
        facingRight = guideX >= playerWorldX
        tutorialTypewriterCarry = 0f
        guideAllyState = guideAllyState.copy(
            worldX = guideX,
            aiMode = AllyAiMode.TUTORIAL_IDLE,
            combatState = UnitCombatState.IDLE,
            facingRight = faceHero,
            wanderTargetX = null
        )
        tutorialState = tutorialState.copy(
            step = nextStep,
            stepTimerSec = 0f,
            dimScreenActive = dimScreen,
            guideVisible = true,
            guideWorldX = guideX,
            guideFacingRight = faceHero,
            guideWalking = false,
            isChatboxVisible = true,
            chatPages = pages,
            chatPageIndex = 0,
            chatSegmentIndex = 0,
            revealedCharsInSegment = 0,
            dismissChatOnMove = dismissOnMove,
            guideShiverNonce = shiverNonce
        )
    }

    fun handleBaseIconPressed() {
        if (outcome != BattleOutcome.ONGOING || isPaused || anyBookOverlayOpen || isTimeoutSuddenDeathTriggered) return

        if (isBaseDestroyed || baseCurrentHp <= 0) {
            combatSfx.playCooldownLockedSfx()
            floatingTexts.add(
                FloatingCombatText(
                    id = nextInstanceId++,
                    text = "BASE ĐÃ HỎNG • HÃY SỬA TẠI SHOP!",
                    worldX = playerWorldX,
                    offsetY = -124f,
                    colorArgb = android.graphics.Color.rgb(255, 82, 82)
                )
            )
            return
        }

        if (tutorialState.step != TutorialStep.STEP_3_PLACE_BASE &&
            tutorialState.step != TutorialStep.TUTORIAL_REAL_BATTLE
        ) {
            combatSfx.playCooldownLockedSfx()
            return
        }

        if (isBasePlacementMode) {
            storyAudio.playStoryTapSfx()
            isBasePlacementMode = false
            isHoldingBaseDrop = false
            return
        }

        if (!isBasePlaced) {
            touchMoveDirection = 0
            isBasePlacementMode = true
            isHoldingBaseDrop = false
            basePreviewWorldX = playerWorldX.coerceIn(minBaseZoneWorldX, maxBaseZoneWorldX)
            combatSfx.playSkillOpenSfx { storyAudio.playStoryTapSfx() }
            return
        }

        if (baseCooldownRemainingSec > 0f) {
            combatSfx.playCooldownLockedSfx()
            val secLeft = ceil(baseCooldownRemainingSec).toInt().coerceAtLeast(1)
            floatingTexts.add(
                FloatingCombatText(
                    id = nextInstanceId++,
                    text = "CHỜ HỒI THU HỒI (${secLeft}s)",
                    worldX = baseWorldX,
                    offsetY = -132f,
                    colorArgb = android.graphics.Color.rgb(255, 200, 80)
                )
            )
            return
        }

        touchMoveDirection = 0
        isBasePlaced = false
        baseRiseProgress = 0f
        baseDustWorldX = baseWorldX
        baseDustElapsedSec = 0f
        isBasePlacementMode = true
        isHoldingBaseDrop = false
        basePreviewWorldX = playerWorldX.coerceIn(minBaseZoneWorldX, maxBaseZoneWorldX)

        combatSfx.playSkillOpenSfx { storyAudio.playStoryTapSfx() }
        floatingTexts.add(
            FloatingCombatText(
                id = nextInstanceId++,
                text = "THU HỒI BASE ($baseCurrentHp/${StoryPlayerPrefs.BASE_MAX_HP} HP)",
                worldX = baseWorldX,
                offsetY = -126f,
                colorArgb = android.graphics.Color.rgb(128, 222, 234)
            )
        )
    }

    fun commitPlaceBaseAt(targetWorldX: Float) {
        val clampedX = targetWorldX.coerceIn(minBaseZoneWorldX, maxBaseZoneWorldX)
        isBasePlacementMode = false
        isHoldingBaseDrop = false
        isBasePlaced = true
        baseWorldX = clampedX
        baseRiseProgress = 0f
        baseHitFlashFrames = 0f
        baseDestroyElapsedSec = 0f
        baseCooldownRemainingSec = BASE_RECALL_COOLDOWN_SEC
        baseDustWorldX = clampedX
        baseDustElapsedSec = 0f

        combatSfx.playSkillApplySfx { storyAudio.playStoryTapSfx() }
        floatingTexts.add(
            FloatingCombatText(
                id = nextInstanceId++,
                text = "DỰNG BASE!",
                worldX = clampedX,
                offsetY = -132f,
                colorArgb = android.graphics.Color.rgb(255, 224, 90)
            )
        )

        if (tutorialState.step == TutorialStep.STEP_3_PLACE_BASE) {
            openTutorialChatPages(
                pages = StoryTutorialScript.step3BasePlacedPages(),
                nextStep = TutorialStep.STEP_3_BASE_PLACED_DIALOGUE,
                dimScreen = true
            )
        }
    }

    fun handleAdvanceTutorialChat() {
        val st = tutorialState
        val page = st.currentChatPage ?: return
        val currentSeg = page.segments.getOrNull(st.chatSegmentIndex).orEmpty()

        if (st.revealedCharsInSegment < currentSeg.length) {
            tutorialTypewriterCarry = 0f
            tutorialState = st.copy(revealedCharsInSegment = currentSeg.length)
            return
        }

        storyAudio.playStoryTapSfx()
        tutorialTypewriterCarry = 0f

        if (st.chatSegmentIndex + 1 < page.segments.size) {
            tutorialState = st.copy(
                chatSegmentIndex = st.chatSegmentIndex + 1,
                revealedCharsInSegment = 0
            )
            return
        }

        if (st.chatPageIndex + 1 < st.chatPages.size) {
            val nextIdx = st.chatPageIndex + 1
            val nextPage = st.chatPages[nextIdx]
            var shiverNonce = st.guideShiverNonce
            when (nextPage.actionOnEnter) {
                TutorialChatAction.GRANT_SLOTS_AND_400_COST -> {
                    storyAudio.playTutorialPowerGrantSfx()
                    currentWalletCostFloat = 400f
                }
                TutorialChatAction.TRIGGER_UNIT089_ALERT_SHIVER -> {
                    storyAudio.playTutorialAlertSfx()
                    shiverNonce += 1
                }
                TutorialChatAction.NONE -> Unit
            }
            tutorialState = st.copy(
                chatPageIndex = nextIdx,
                chatSegmentIndex = 0,
                revealedCharsInSegment = 0,
                guideShiverNonce = shiverNonce
            )
            return
        }

        when (st.step) {
            TutorialStep.STEP_2_DIALOGUE -> {
                tutorialState = st.copy(
                    step = TutorialStep.STEP_2_FIGHT_DOGE,
                    stepTimerSec = 0f,
                    dimScreenActive = false,
                    guideVisible = true,
                    isChatboxVisible = false,
                    chatPages = emptyList()
                )
            }
            TutorialStep.STEP_3_DIALOGUE -> {
                tutorialState = st.copy(
                    step = TutorialStep.STEP_3_PLACE_BASE,
                    stepTimerSec = 0f,
                    dimScreenActive = false,
                    guideVisible = true,
                    isChatboxVisible = false,
                    chatPages = emptyList()
                )
            }
            TutorialStep.STEP_3_BASE_PLACED_DIALOGUE -> {
                tutorialState = st.copy(
                    step = TutorialStep.STEP_3_SUMMON_AXE_CAT,
                    stepTimerSec = 0f,
                    dimScreenActive = false,
                    guideVisible = true,
                    isChatboxVisible = false,
                    chatPages = emptyList()
                )
            }
            TutorialStep.STEP_3_AXE_DEATH_DIALOGUE -> {
                tutorialState = st.copy(
                    step = TutorialStep.STEP_3_IDLE_5S,
                    stepTimerSec = 0f,
                    dimScreenActive = false,
                    guideVisible = true,
                    isChatboxVisible = false,
                    chatPages = emptyList()
                )
            }
            TutorialStep.STEP_4_NP_DROP_DIALOGUE -> {
                tutorialState = st.copy(
                    step = TutorialStep.STEP_4_COLLECT_NP,
                    stepTimerSec = 0f,
                    dimScreenActive = false,
                    guideVisible = true,
                    isChatboxVisible = false,
                    chatPages = emptyList()
                )
            }
            TutorialStep.STEP_4_EXPLANATION_DIALOGUE -> {
                guideAllyState = guideAllyState.copy(
                    aiMode = AllyAiMode.TUTORIAL_IDLE,
                    combatState = UnitCombatState.WALK,
                    facingRight = true,
                    wanderTargetX = null
                )
                tutorialState = st.copy(
                    step = TutorialStep.STEP_4_UNIT089_EXIT,
                    stepTimerSec = 0f,
                    dimScreenActive = false,
                    guideVisible = true,
                    isChatboxVisible = false,
                    chatPages = emptyList(),
                    guideFacingRight = true,
                    guideWalking = true
                )
            }
            else -> {
                tutorialState = st.copy(
                    dimScreenActive = false,
                    isChatboxVisible = false
                )
            }
        }
    }

    fun handleAdvanceTutorialOutro() {
        val st = tutorialState
        if (st.step != TutorialStep.STEP_5_OUTRO_VN_TEXTBOX || !st.isOutroTextboxVisible) return

        val pages = StoryTutorialScript.step5OutroPages(resolvedPlayerName)
        val pageSegments = pages.getOrNull(st.outroPageIndex).orEmpty()
        val currentSeg = pageSegments.getOrNull(st.outroSegmentIndex).orEmpty()

        if (st.outroRevealedChars < currentSeg.length) {
            tutorialTypewriterCarry = 0f
            tutorialState = st.copy(outroRevealedChars = currentSeg.length)
            return
        }

        storyAudio.playStoryTapSfx()
        tutorialTypewriterCarry = 0f

        if (st.outroSegmentIndex + 1 < pageSegments.size) {
            tutorialState = st.copy(
                outroSegmentIndex = st.outroSegmentIndex + 1,
                outroRevealedChars = 0
            )
            return
        }

        if (st.outroPageIndex + 1 < pages.size) {
            tutorialState = st.copy(
                outroPageIndex = st.outroPageIndex + 1,
                outroSegmentIndex = 0,
                outroRevealedChars = 0
            )
            return
        }

        tutorialState = st.copy(
            step = TutorialStep.STEP_5_BLACK_WAIT_5S,
            stepTimerSec = 0f,
            isOutroTextboxVisible = false
        )
    }

    val animatedFacingSign by animateFloatAsState(
        targetValue = if (facingRight) 1f else -1f,
        animationSpec = tween(durationMillis = 90, easing = FastOutSlowInEasing),
        label = "captainFacingSign"
    )

    // Vòng lặp mô phỏng Tutorial + Pha thực chiến cuối Tutorial
    LaunchedEffect(battleAttemptSeed, captainHeroStats, stageRoster, effectiveEnemies) {
        var lastNanos = 0L
        var mobSpawnTimerSec = 2.6f
        var mobCycleIndex = 0
        var npSpawnTimerSec = NP_SPAWN_INTERVAL_SEC
        val playerCruiseSpeed = captainHeroStats.moveSpeed * 15f

        fun spawnFloating(text: String, worldX: Float, offsetY: Float, colorArgb: Int) {
            floatingTexts.add(
                FloatingCombatText(
                    id = nextInstanceId++,
                    text = text,
                    worldX = worldX,
                    offsetY = offsetY,
                    colorArgb = colorArgb
                )
            )
            if (floatingTexts.size > 28) {
                floatingTexts.removeAt(0)
            }
        }

        fun applyDamageToBase(dmg: Int) {
            if (!isBasePlaced || isBaseDestroyed || baseCurrentHp <= 0 || dmg <= 0) return
            combatSfx.playRandomHitSfx()
            val minHpFloor = if (tutorialState.step != TutorialStep.TUTORIAL_REAL_BATTLE) 1 else 0
            val nextHp = (baseCurrentHp - dmg).coerceAtLeast(minHpFloor)
            baseCurrentHp = nextHp
            baseHitFlashFrames = 5f
            spawnFloating("-$dmg", baseWorldX, -138f, android.graphics.Color.rgb(255, 110, 75))

            if (!isCreatorMode && tutorialState.step == TutorialStep.TUTORIAL_REAL_BATTLE) {
                StoryPlayerPrefs.setBaseCurrentHp(context, nextHp)
            }

            if (nextHp <= 0) {
                isBaseDestroyed = true
                baseDestroyElapsedSec = 0f
                baseCooldownRemainingSec = 0f
                combatSfx.playPlayerKoSfx()
                spawnFloating("BASE ĐÃ BỊ PHÁ HỦY!", baseWorldX, -172f, android.graphics.Color.rgb(255, 64, 64))
            }
        }

        fun applyDamageToPlayer(dmg: Int, bypassKnockbackInvuln: Boolean = false) {
            if (dmg <= 0 || playerHp <= 0 || playerState == UnitCombatState.DYING) {
                return
            }
            if (!bypassKnockbackInvuln && playerState == UnitCombatState.KNOCKBACK) {
                return
            }
            combatSfx.playRandomHitSfx()
            val minHpFloor = if (tutorialState.step != TutorialStep.TUTORIAL_REAL_BATTLE) 1 else 0
            val nextHp = (playerHp - dmg).coerceAtLeast(minHpFloor)
            playerHp = nextHp
            playerHitFlashFrames = 5f
            spawnFloating("-$dmg", playerWorldX, -110f, android.graphics.Color.rgb(255, 75, 75))

            if (nextHp <= 0) {
                combatSfx.playPlayerKoSfx()
                playerState = UnitCombatState.DYING
                facingRight = true
                touchMoveDirection = 0
                currentAnimFrame = 0f
                playerFiredHits = emptySet()
                playerKoReachedEdge = false
                playerKoDarkenProgress = 0f
                isRedBookOverlayOpen = false
                isBasePlacementMode = false
                isHoldingBaseDrop = false
                isTimeout30sCountdownActive = false
                skillState = skillState.copy(isOverlayOpen = false, activeRemainingSec = 0f, activeBalance = 0f)
                outcome = BattleOutcome.PLAYER_DYING_CINEMATIC
                battleMusic.stopBattleBgm()
                return
            }

            val totalKbs = captainHeroStats.knockbacks.coerceAtLeast(1)
            val thresholdHp = ((playerRemainingKbs - 1).toFloat() / totalKbs.toFloat()) * playerEffectiveMaxHp
            if (playerRemainingKbs > 1 && nextHp <= thresholdHp) {
                playerRemainingKbs -= 1
                playerState = UnitCombatState.KNOCKBACK
                playerKbTimerFrames = KNOCKBACK_DURATION_FRAMES
                currentAnimFrame = 0f
                playerFiredHits = emptySet()
                spawnFloating("KB!", playerWorldX, -142f, android.graphics.Color.rgb(255, 224, 90))
            }
        }

        fun applyDamageToAllyCat(index: Int, dmg: Int, bypassKnockbackInvuln: Boolean = false) {
            if (index !in summonedUnits.indices || dmg <= 0) return
            val ally = summonedUnits[index]
            if (ally.currentHp <= 0) return
            if (!bypassKnockbackInvuln && ally.state == UnitCombatState.KNOCKBACK) return

            val effectiveDmg = if (tutorialState.step == TutorialStep.STEP_3_FIGHT_3_DOGES) {
                1
            } else {
                dmg
            }

            combatSfx.playRandomHitSfx()
            val nextHp = (ally.currentHp - effectiveDmg).coerceAtLeast(0)
            spawnFloating("-$effectiveDmg", ally.worldX, -76f, android.graphics.Color.rgb(255, 110, 90))

            if (nextHp <= 0) {
                summonedUnits.removeAt(index)
                return
            }

            val totalKbs = ally.stats.knockbacks.coerceAtLeast(1)
            val thresholdHp = ((ally.remainingKbs - 1).toFloat() / totalKbs.toFloat()) * ally.stats.maxHp
            if (ally.remainingKbs > 1 && nextHp <= thresholdHp) {
                summonedUnits[index] = ally.copy(
                    currentHp = nextHp,
                    remainingKbs = ally.remainingKbs - 1,
                    state = UnitCombatState.KNOCKBACK,
                    animFrame = 0f,
                    firedHitIndices = emptySet(),
                    knockbackTimerFrames = KNOCKBACK_DURATION_FRAMES,
                    hitFlashFrames = 5f
                )
            } else {
                summonedUnits[index] = ally.copy(
                    currentHp = nextHp,
                    hitFlashFrames = 5f
                )
            }
        }

        fun applyDamageToEnemy(index: Int, dmg: Int) {
            if (index !in activeEnemies.indices || dmg <= 0) return
            val enemy = activeEnemies[index]
            if (enemy.spawnRiseProgress < 1f || enemy.currentHp <= 0 || enemy.state == UnitCombatState.KNOCKBACK || enemy.state == UnitCombatState.DYING) {
                return
            }

            combatSfx.playRandomHitSfx()
            val nextHp = (enemy.currentHp - dmg).coerceAtLeast(0)
            val textColor = if (enemy.isBoss) {
                android.graphics.Color.rgb(255, 215, 64)
            } else {
                android.graphics.Color.WHITE
            }
            spawnFloating("-$dmg", enemy.worldX, if (enemy.isBoss) -128f else -78f, textColor)

            if (nextHp <= 0) {
                activeEnemies[index] = enemy.copy(
                    currentHp = 0,
                    state = UnitCombatState.DYING,
                    animFrame = 0f,
                    firedHitIndices = emptySet(),
                    knockbackTimerFrames = 0f,
                    hitFlashFrames = 4f,
                    dyingElapsedSec = 0f
                )
                if (enemy.isBoss && outcome == BattleOutcome.ONGOING) {
                    outcome = BattleOutcome.BOSS_DYING_CINEMATIC
                    touchMoveDirection = 0
                    isRedBookOverlayOpen = false
                    isBasePlacementMode = false
                    isHoldingBaseDrop = false
                    isTimeout30sCountdownActive = false
                    storyAudio.resetAllTimeoutAudio()
                    skillState = skillState.copy(isOverlayOpen = false)
                    battleMusic.stopBattleBgm()
                }
                return
            }

            val totalKbs = enemy.stats.knockbacks.coerceAtLeast(1)
            val thresholdHp = ((enemy.remainingKbs - 1).toFloat() / totalKbs.toFloat()) * enemy.stats.maxHp
            if (enemy.remainingKbs > 1 && nextHp <= thresholdHp) {
                activeEnemies[index] = enemy.copy(
                    currentHp = nextHp,
                    remainingKbs = enemy.remainingKbs - 1,
                    state = UnitCombatState.KNOCKBACK,
                    animFrame = 0f,
                    firedHitIndices = emptySet(),
                    knockbackTimerFrames = KNOCKBACK_DURATION_FRAMES,
                    hitFlashFrames = 5f
                )
                if (enemy.isBoss) {
                    spawnFloating("BOSS KB!", enemy.worldX, -158f, android.graphics.Color.rgb(100, 235, 255))
                }
            } else {
                activeEnemies[index] = enemy.copy(
                    currentHp = nextHp,
                    hitFlashFrames = 5f
                )
            }
        }

        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L && !isPausedState) {
                    val rawDt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    elapsedVisualSec += rawDt

                    if (isTimeoutSuddenDeathTriggered) {
                        suddenDeathBannerElapsedSec += rawDt
                    }

                    val speedFactor = when {
                        outcome == BattleOutcome.BOSS_DYING_CINEMATIC -> BOSS_DEATH_SLOWMO_FACTOR
                        isCreatorCustomMenuOpen -> 0f
                        isCreatorPlacementMode -> BASE_PLACEMENT_SLOWMO_FACTOR
                        isBasePlacementMode -> BASE_PLACEMENT_SLOWMO_FACTOR
                        isRedBookOverlayOpen -> RED_BOOK_OVERLAY_SLOWMO_FACTOR
                        skillState.isOverlayOpen -> BLUE_BOOK_OVERLAY_SLOWMO_FACTOR
                        else -> 1.0f
                    }
                    val simDt = rawDt * speedFactor
                    val dtFrames = simDt * 30f
                    val worldToPixelScale = if (viewportHeightPx > 0f) {
                        (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS).coerceAtLeast(0.5f)
                    } else {
                        1f
                    }
                    val effectiveWorldScale = worldToPixelScale * cameraZoom
                    val visibleWorldWidth = if (viewportWidthPx > 0f && effectiveWorldScale > 0f) {
                        viewportWidthPx / effectiveWorldScale
                    } else {
                        960f
                    }
                    val visibleLeftX = cameraWorldX
                    val visibleRightX = cameraWorldX + visibleWorldWidth
                    val bodyBlockGapWorld = BOSS_BODY_BLOCK_GAP_PX / worldToPixelScale
                    val moveDir = currentMoveDirState

                    if (baseHitFlashFrames > 0f) {
                        baseHitFlashFrames = (baseHitFlashFrames - dtFrames).coerceAtLeast(0f)
                    }
                    if (isBasePlaced && !isBaseDestroyed && baseRiseProgress < 1f) {
                        baseRiseProgress = (baseRiseProgress + simDt / BASE_RISE_DURATION_SEC).coerceIn(0f, 1f)
                    }
                    if (isBaseDestroyed && baseDestroyElapsedSec < BASE_DESTROY_DURATION_SEC) {
                        baseDestroyElapsedSec = (baseDestroyElapsedSec + simDt).coerceAtMost(BASE_DESTROY_DURATION_SEC)
                    }
                    if (baseDustElapsedSec < BASE_DUST_DURATION_SEC) {
                        baseDustElapsedSec = (baseDustElapsedSec + rawDt).coerceAtMost(BASE_DUST_DURATION_SEC)
                    }
                    if (creatorEnemyDusts.isNotEmpty()) {
                        for (dIdx in creatorEnemyDusts.indices.reversed()) {
                            val nextElapsed = creatorEnemyDusts[dIdx].elapsedSec + rawDt
                            if (nextElapsed >= BASE_DUST_DURATION_SEC) {
                                creatorEnemyDusts.removeAt(dIdx)
                            } else {
                                creatorEnemyDusts[dIdx] = creatorEnemyDusts[dIdx].copy(elapsedSec = nextElapsed)
                            }
                        }
                    }
                    if (outcome == BattleOutcome.ONGOING && isBasePlaced && !isBaseDestroyed && baseCooldownRemainingSec > 0f) {
                        val nextBaseCd = (baseCooldownRemainingSec - simDt).coerceAtLeast(0f)
                        baseCooldownRemainingSec = nextBaseCd
                        if (nextBaseCd <= 0f) {
                            combatSfx.playCooldownReadySfx()
                        }
                    }

                    // Hiệu ứng gõ chữ Typewriter của Tutorial
                    val tutNow = tutorialState
                    if (tutNow.isChatboxVisible && tutNow.isCurrentChatSegmentTyping) {
                        tutorialTypewriterCarry += rawDt * TUTORIAL_TYPEWRITER_CHARS_PER_SEC
                        val addChars = tutorialTypewriterCarry.toInt()
                        if (addChars > 0) {
                            tutorialTypewriterCarry -= addChars
                            val maxLen = tutNow.currentChatSegmentText.length
                            tutorialState = tutNow.copy(
                                revealedCharsInSegment = (tutNow.revealedCharsInSegment + addChars).coerceAtMost(maxLen)
                            )
                        }
                    } else if (tutNow.isOutroTextboxVisible) {
                        val pages = StoryTutorialScript.step5OutroPages(resolvedPlayerName)
                        val segText = pages.getOrNull(tutNow.outroPageIndex)?.getOrNull(tutNow.outroSegmentIndex).orEmpty()
                        if (tutNow.outroRevealedChars < segText.length) {
                            tutorialTypewriterCarry += rawDt * TUTORIAL_TYPEWRITER_CHARS_PER_SEC
                            val addChars = tutorialTypewriterCarry.toInt()
                            if (addChars > 0) {
                                tutorialTypewriterCarry -= addChars
                                tutorialState = tutNow.copy(
                                    outroRevealedChars = (tutNow.outroRevealedChars + addChars).coerceAtMost(segText.length)
                                )
                            }
                        }
                    }

                    // State Machine của Tutorial
                    if (outcome == BattleOutcome.ONGOING) {
                        var tut = tutorialState
                        val nextTimer = tut.stepTimerSec + simDt

                        fun updateGuideViaCore(current: TutorialRuntimeState): TutorialRuntimeState {
                            if (!current.guideVisible) return current

                            val curGuide = guideAllyState
                            if (current.isChatboxVisible) {
                                val faceHero = playerWorldX > curGuide.worldX
                                facingRight = curGuide.worldX >= playerWorldX
                                val synced = curGuide.copy(
                                    aiMode = AllyAiMode.TUTORIAL_IDLE,
                                    combatState = UnitCombatState.IDLE,
                                    facingRight = faceHero,
                                    animFrame = curGuide.animFrame + dtFrames,
                                    wanderTargetX = null
                                )
                                guideAllyState = synced
                                return current.copy(
                                    guideWorldX = synced.worldX,
                                    guideFacingRight = faceHero,
                                    guideWalking = false,
                                    guideAnimFrame = synced.animFrame
                                )
                            }

                            val guideAtkFrames = (guide089Bundle?.animations?.get(AnimType.ATTACK)?.totalFrames ?: 24)
                                .toFloat()
                                .coerceAtLeast(1f)

                            val stepResult = StoryAllyBehaviorEngine.step(
                                current = curGuide,
                                dtSec = simDt,
                                protagonistX = playerWorldX,
                                protagonistFacingRight = facingRight,
                                isProtagonistMoving = moveDir != 0,
                                protagonistMoveSpeed = captainHeroStats.moveSpeed,
                                visibleLeftX = visibleLeftX,
                                visibleRightX = visibleRightX,
                                worldToPixelScale = worldToPixelScale,
                                maxAllowedWorldX = WORLD_MAX_X,
                                enemies = emptyList(),
                                attackAnimDurationFrames = guideAtkFrames
                            )
                            val updated = stepResult.state
                            guideAllyState = updated
                            return current.copy(
                                guideWorldX = updated.worldX,
                                guideFacingRight = updated.facingRight,
                                guideWalking = updated.combatState == UnitCombatState.WALK,
                                guideAnimFrame = updated.animFrame
                            )
                        }

                        when (tut.step) {
                            TutorialStep.STEP_1_INTRO_DELAY -> {
                                if (nextTimer >= 3.0f) {
                                    val offscreenRightX = (cameraWorldX + visibleWorldWidth + 260f)
                                        .coerceIn(playerWorldX + 760f, WORLD_MAX_X - 20f)
                                    facingRight = true
                                    guideAllyState = guideAllyState.copy(
                                        worldX = offscreenRightX,
                                        aiMode = AllyAiMode.TUTORIAL_IDLE,
                                        combatState = UnitCombatState.WALK,
                                        facingRight = false,
                                        animFrame = 0f,
                                        wanderTargetX = null
                                    )
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_1_UNIT089_ENTER,
                                        stepTimerSec = 0f,
                                        dimScreenActive = true,
                                        guideVisible = true,
                                        guideWorldX = offscreenRightX,
                                        guideFacingRight = false,
                                        guideWalking = true,
                                        guideAnimFrame = 0f
                                    )
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_1_UNIT089_ENTER -> {
                                val targetX = playerWorldX + 170f
                                val nextX = (tut.guideWorldX - 320f * simDt).coerceAtLeast(targetX)
                                val nextAnim = tut.guideAnimFrame + dtFrames
                                facingRight = true
                                if (nextX <= targetX + 1f) {
                                    guideAllyState = guideAllyState.copy(
                                        worldX = targetX,
                                        aiMode = AllyAiMode.TUTORIAL_IDLE,
                                        combatState = UnitCombatState.IDLE,
                                        facingRight = false,
                                        animFrame = 0f,
                                        wanderTargetX = null
                                    )
                                    tut = tut.copy(
                                        guideWorldX = targetX,
                                        guideWalking = false,
                                        guideFacingRight = false,
                                        guideAnimFrame = 0f
                                    )
                                    tutorialState = tut
                                    openTutorialChatPages(
                                        pages = StoryTutorialScript.step1MovementPages(resolvedPlayerName),
                                        nextStep = TutorialStep.STEP_1_MOVE_PRACTICE,
                                        dimScreen = true,
                                        dismissOnMove = true
                                    )
                                    tut = tutorialState
                                } else {
                                    guideAllyState = guideAllyState.copy(
                                        worldX = nextX,
                                        combatState = UnitCombatState.WALK,
                                        facingRight = false,
                                        animFrame = nextAnim
                                    )
                                    tut = tut.copy(
                                        guideWorldX = nextX,
                                        guideAnimFrame = nextAnim,
                                        stepTimerSec = nextTimer
                                    )
                                }
                            }

                            TutorialStep.STEP_1_MOVE_PRACTICE -> {
                                tut = updateGuideViaCore(tut)
                                if (nextTimer >= 15.0f) {
                                    val safeOffsetWorld = (560f / worldToPixelScale).coerceAtLeast(540f)
                                    val dogeX = (playerWorldX + safeOffsetWorld).coerceIn(WORLD_MIN_X + 300f, WORLD_MAX_X - 300f)
                                    val dogeId = nextInstanceId++
                                    tutorialStationaryEnemyIds.add(dogeId)
                                    activeEnemies.add(
                                        ActiveEnemyUnit(
                                            instanceId = dogeId,
                                            stats = tutorialDogeStats,
                                            isBoss = false,
                                            worldX = dogeX,
                                            currentHp = tutorialDogeStats.maxHp,
                                            remainingKbs = tutorialDogeStats.knockbacks,
                                            state = UnitCombatState.IDLE
                                        )
                                    )
                                    tutorialCameraFocusX = dogeX
                                    touchMoveDirection = 0
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_2_CAMERA_TO_DOGE,
                                        stepTimerSec = 0f,
                                        dimScreenActive = false,
                                        guideVisible = true,
                                        isChatboxVisible = false,
                                        dismissChatOnMove = false
                                    )
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_2_CAMERA_TO_DOGE -> {
                                tut = updateGuideViaCore(tut)
                                if (nextTimer >= 3.0f) {
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_2_CAMERA_RETURN,
                                        stepTimerSec = 0f
                                    )
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_2_CAMERA_RETURN -> {
                                tut = updateGuideViaCore(tut)
                                if (nextTimer >= 0.78f) {
                                    tutorialState = tut
                                    openTutorialChatPages(
                                        pages = StoryTutorialScript.step2DogeIntroPages(resolvedPlayerName),
                                        nextStep = TutorialStep.STEP_2_DIALOGUE,
                                        dimScreen = true
                                    )
                                    tut = tutorialState
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_2_DIALOGUE -> {
                                tut = updateGuideViaCore(tut).copy(stepTimerSec = nextTimer)
                            }

                            TutorialStep.STEP_2_FIGHT_DOGE -> {
                                tut = updateGuideViaCore(tut)
                                val dogeDefeated = activeEnemies.none {
                                    it.currentHp > 0 && it.state != UnitCombatState.DYING
                                }
                                if (dogeDefeated) {
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_2_POST_KILL_DELAY,
                                        stepTimerSec = 0f
                                    )
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_2_POST_KILL_DELAY -> {
                                tut = updateGuideViaCore(tut)
                                if (nextTimer >= 3.0f) {
                                    val baseOffsetWorld = (560f / worldToPixelScale).coerceAtLeast(540f)
                                    val firstDogeX = (playerWorldX + baseOffsetWorld).coerceIn(WORLD_MIN_X + 320f, WORLD_MAX_X - 460f)
                                    val middleDogeX = firstDogeX + 76f
                                    for (k in 0..2) {
                                        val dId = nextInstanceId++
                                        tutorialStationaryEnemyIds.add(dId)
                                        activeEnemies.add(
                                            ActiveEnemyUnit(
                                                instanceId = dId,
                                                stats = tutorialDogeStats,
                                                isBoss = false,
                                                worldX = firstDogeX + k * 76f,
                                                currentHp = tutorialDogeStats.maxHp,
                                                remainingKbs = tutorialDogeStats.knockbacks,
                                                state = UnitCombatState.IDLE
                                            )
                                        )
                                    }
                                    tutorialCameraFocusX = middleDogeX
                                    touchMoveDirection = 0
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_3_CAMERA_TO_3_DOGES,
                                        stepTimerSec = 0f
                                    )
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_3_CAMERA_TO_3_DOGES -> {
                                tut = updateGuideViaCore(tut)
                                if (nextTimer >= 2.0f) {
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_3_CAMERA_RETURN,
                                        stepTimerSec = 0f
                                    )
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_3_CAMERA_RETURN -> {
                                tut = updateGuideViaCore(tut)
                                if (nextTimer >= 0.78f) {
                                    tutorialState = tut
                                    openTutorialChatPages(
                                        pages = StoryTutorialScript.step3PowerGrantPages(),
                                        nextStep = TutorialStep.STEP_3_DIALOGUE,
                                        dimScreen = true
                                    )
                                    tut = tutorialState
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_3_DIALOGUE,
                            TutorialStep.STEP_3_PLACE_BASE,
                            TutorialStep.STEP_3_BASE_PLACED_DIALOGUE,
                            TutorialStep.STEP_3_SUMMON_AXE_CAT -> {
                                tut = updateGuideViaCore(tut).copy(stepTimerSec = nextTimer)
                            }

                            TutorialStep.STEP_3_FIGHT_3_DOGES -> {
                                tut = updateGuideViaCore(tut)
                                val allThreeDogesDead = activeEnemies.none {
                                    it.currentHp > 0 && it.state != UnitCombatState.DYING
                                }
                                if (allThreeDogesDead) {
                                    val axeUnit = summonedUnits.firstOrNull()
                                    if (axeUnit != null) {
                                        combatSfx.playPlayerKoSfx()
                                        spawnFloating("ĐỘT TỬ!", axeUnit.worldX, -76f, android.graphics.Color.rgb(255, 82, 82))
                                        summonedUnits.clear()
                                    }
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_3_AXE_SUDDEN_DEATH_BEAT,
                                        stepTimerSec = 0f
                                    )
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_3_AXE_SUDDEN_DEATH_BEAT -> {
                                tut = updateGuideViaCore(tut)
                                if (nextTimer >= 0.85f) {
                                    tutorialState = tut
                                    openTutorialChatPages(
                                        pages = StoryTutorialScript.step3CostRulePages(resolvedPlayerName),
                                        nextStep = TutorialStep.STEP_3_AXE_DEATH_DIALOGUE,
                                        dimScreen = true
                                    )
                                    tut = tutorialState
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_3_AXE_DEATH_DIALOGUE -> {
                                tut = updateGuideViaCore(tut).copy(stepTimerSec = nextTimer)
                            }

                            TutorialStep.STEP_3_IDLE_5S -> {
                                tut = updateGuideViaCore(tut)
                                if (nextTimer >= 5.0f) {
                                    val npDropX = (playerWorldX + 125f).coerceIn(WORLD_MIN_X + 120f, WORLD_MAX_X - 120f)
                                    droppedNpItems.add(
                                        DroppedNpItem(
                                            id = nextInstanceId++,
                                            worldX = npDropX,
                                            spawnDropHeightUnits = 240f,
                                            ageSec = 0f
                                        )
                                    )
                                    touchMoveDirection = 0
                                    tutorialState = tut
                                    openTutorialChatPages(
                                        pages = StoryTutorialScript.step4NpIntroPages(),
                                        nextStep = TutorialStep.STEP_4_NP_DROP_DIALOGUE,
                                        dimScreen = true
                                    )
                                    tut = tutorialState
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_4_NP_DROP_DIALOGUE -> {
                                tut = updateGuideViaCore(tut).copy(stepTimerSec = nextTimer)
                            }

                            TutorialStep.STEP_4_COLLECT_NP -> {
                                tut = updateGuideViaCore(tut)
                                if (currentMatchNp >= 1) {
                                    touchMoveDirection = 0
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_4_CLICK_RED_BOOK,
                                        stepTimerSec = 0f
                                    )
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_4_CLICK_RED_BOOK,
                            TutorialStep.STEP_4_UPGRADE_IN_RED_BOOK -> {
                                tut = updateGuideViaCore(tut).copy(stepTimerSec = nextTimer)
                            }

                            TutorialStep.STEP_4_RED_BOOK_COOLDOWN_3S -> {
                                tut = updateGuideViaCore(tut)
                                if (nextTimer >= 3.0f) {
                                    touchMoveDirection = 0
                                    tutorialState = tut
                                    openTutorialChatPages(
                                        pages = StoryTutorialScript.step4RedBookAndExitPages(resolvedPlayerName),
                                        nextStep = TutorialStep.STEP_4_EXPLANATION_DIALOGUE,
                                        dimScreen = true
                                    )
                                    tut = tutorialState
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_4_EXPLANATION_DIALOGUE -> {
                                tut = updateGuideViaCore(tut).copy(stepTimerSec = nextTimer)
                            }

                            TutorialStep.STEP_4_UNIT089_EXIT -> {
                                val nextX = tut.guideWorldX + 460f * simDt
                                val nextAnim = tut.guideAnimFrame + dtFrames
                                val exitLimit = cameraWorldX + visibleWorldWidth + 320f
                                if (nextX >= exitLimit || nextTimer >= 8.0f) {
                                    tutorialState = tut
                                    enterTutorialRealBattle(skipped = false)
                                    tut = tutorialState
                                } else {
                                    guideAllyState = guideAllyState.copy(
                                        worldX = nextX,
                                        combatState = UnitCombatState.WALK,
                                        facingRight = true,
                                        animFrame = nextAnim
                                    )
                                    tut = tut.copy(
                                        guideWorldX = nextX,
                                        guideFacingRight = true,
                                        guideWalking = true,
                                        guideAnimFrame = nextAnim,
                                        stepTimerSec = nextTimer
                                    )
                                }
                            }

                            TutorialStep.STEP_5_BLACK_WAIT_5S -> {
                                if (nextTimer >= 5.0f) {
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_5_END_SFX_AND_DOOR,
                                        stepTimerSec = 0f
                                    )
                                    if (!tutorialEndCueStarted) {
                                        tutorialEndCueStarted = true
                                        storyAudio.playTutorialEndCueSfx {
                                            tutorialState = tutorialState.copy(isClosingDoorActive = true)
                                        }
                                    }
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.TUTORIAL_REAL_BATTLE,
                            TutorialStep.STEP_5_OUTRO_VN_TEXTBOX,
                            TutorialStep.STEP_5_END_SFX_AND_DOOR,
                            TutorialStep.COMPLETED -> {
                                tut = tut.copy(stepTimerSec = nextTimer)
                            }
                        }

                        tutorialState = tut
                    }

                    if (floatingTexts.isNotEmpty()) {
                        for (i in floatingTexts.indices.reversed()) {
                            val ft = floatingTexts[i]
                            val nextAge = ft.ageSec + simDt
                            if (nextAge >= ft.durationSec) {
                                floatingTexts.removeAt(i)
                            } else {
                                floatingTexts[i] = ft.copy(
                                    ageSec = nextAge,
                                    offsetY = ft.offsetY - 36f * simDt
                                )
                            }
                        }
                    }

                    val isRealCombatActive = tutorialState.step == TutorialStep.TUTORIAL_REAL_BATTLE

                    if (outcome == BattleOutcome.ONGOING) {
                        if (isRealCombatActive) {
                            var curSkill = skillState
                            var skillChanged = false

                            if (curSkill.isOverlayOpen) {
                                val nextWin = (curSkill.overlayRemainingSec - rawDt).coerceAtLeast(0f)
                                curSkill = if (nextWin <= 0f) {
                                    curSkill.copy(isOverlayOpen = false, overlayRemainingSec = 0f, draftBalance = 0f)
                                } else {
                                    curSkill.copy(overlayRemainingSec = nextWin)
                                }
                                skillChanged = true
                            }

                            if (curSkill.cooldownRemainingSec > 0f) {
                                val nextCd = (curSkill.cooldownRemainingSec - simDt).coerceAtLeast(0f)
                                curSkill = curSkill.copy(cooldownRemainingSec = nextCd)
                                skillChanged = true
                                if (nextCd <= 0f) {
                                    combatSfx.playCooldownReadySfx()
                                }
                            }

                            if (curSkill.activeRemainingSec > 0f) {
                                val nextActive = (curSkill.activeRemainingSec - simDt).coerceAtLeast(0f)
                                if (curSkill.activeBalance > 0f && curSkill.hpDrainPerSec > 0f && playerHp > 1) {
                                    val nextCarry = curSkill.hpDrainCarry + curSkill.hpDrainPerSec * simDt
                                    val drainInt = nextCarry.toInt()
                                    if (drainInt > 0) {
                                        playerHp = (playerHp - drainInt).coerceAtLeast(1)
                                        curSkill = curSkill.copy(hpDrainCarry = nextCarry - drainInt)
                                    } else {
                                        curSkill = curSkill.copy(hpDrainCarry = nextCarry)
                                    }
                                }

                                if (nextActive <= 0f) {
                                    if (curSkill.activeHpMultiplier > 1f) {
                                        val mult = curSkill.activeHpMultiplier
                                        playerEffectiveMaxHp = captainHeroStats.maxHp
                                        playerHp = (playerHp / mult).roundToInt().coerceIn(1, captainHeroStats.maxHp)
                                    } else {
                                        playerEffectiveMaxHp = captainHeroStats.maxHp
                                        playerHp = playerHp.coerceAtMost(captainHeroStats.maxHp)
                                    }
                                    curSkill = curSkill.copy(
                                        activeBalance = 0f,
                                        activeRemainingSec = 0f,
                                        hpDrainPerSec = 0f,
                                        hpDrainCarry = 0f,
                                        activeHpMultiplier = 1f
                                    )
                                } else {
                                    curSkill = curSkill.copy(activeRemainingSec = nextActive)
                                }
                                skillChanged = true
                            }

                            if (skillChanged) {
                                skillState = curSkill
                            }
                        }

                        if (redBookCooldownRemainingSec > 0f) {
                            val nextRedCd = (redBookCooldownRemainingSec - simDt).coerceAtLeast(0f)
                            redBookCooldownRemainingSec = nextRedCd
                            if (nextRedCd <= 0f) {
                                combatSfx.playCooldownReadySfx()
                            }
                        }

                        if (isRealCombatActive && !isTimeoutSuddenDeathTriggered) {
                            npSpawnTimerSec -= simDt
                            if (npSpawnTimerSec <= 0f) {
                                npSpawnTimerSec = NP_SPAWN_INTERVAL_SEC
                                val spawnMinX = WORLD_MIN_X + 80f
                                val spawnMaxX = WORLD_MAX_X - 80f
                                val randomWorldX = spawnMinX + Random.nextFloat() * (spawnMaxX - spawnMinX).coerceAtLeast(100f)
                                droppedNpItems.add(
                                    DroppedNpItem(
                                        id = nextInstanceId++,
                                        worldX = randomWorldX,
                                        spawnDropHeightUnits = 240f,
                                        ageSec = 0f
                                    )
                                )
                            }
                        }

                        if (droppedNpItems.isNotEmpty()) {
                            val keepNpForever = !isRealCombatActive
                            for (i in droppedNpItems.indices.reversed()) {
                                val np = droppedNpItems[i]
                                val nextAge = if (keepNpForever) (np.ageSec + simDt).coerceAtMost(2.0f) else (np.ageSec + simDt)
                                if (!keepNpForever && nextAge >= NP_LIFETIME_SEC) {
                                    droppedNpItems.removeAt(i)
                                    continue
                                }

                                val canCollectNow = tutorialState.step == TutorialStep.STEP_4_COLLECT_NP || isRealCombatActive
                                val touchedByHero = canCollectNow && playerHp > 0 && abs(playerWorldX - np.worldX) <= 72f
                                val touchedByCat = canCollectNow && summonedUnits.any { u ->
                                    u.currentHp > 0 && abs(u.worldX - np.worldX) <= 58f
                                }
                                if (touchedByHero || touchedByCat) {
                                    droppedNpItems.removeAt(i)
                                    currentMatchNp += 1
                                    combatSfx.playXpStampSfx()
                                    spawnFloating("+1 NP", np.worldX, -64f, android.graphics.Color.rgb(255, 224, 64))
                                } else {
                                    droppedNpItems[i] = np.copy(ageSec = nextAge)
                                }
                            }
                        }

                        // Đếm ngược 05:00 -> 30 giây cuối -> 00:00 (IT IS HERE! + Assassin Bear 120.000%)
                        if (isRealCombatActive && !isCreatorMode && !isTimeoutSuddenDeathTriggered) {
                            val nextTime = (remainingMatchTimeSec - simDt).coerceAtLeast(0f)
                            remainingMatchTimeSec = nextTime

                            if (nextTime in 0.001f..TIMEOUT_WARNING_THRESHOLD_SEC && !isTimeout30sCountdownActive) {
                                isTimeout30sCountdownActive = true
                                storyAudio.startTimeout30sSfx()
                            }

                            if (nextTime <= 0f) {
                                isTimeout30sCountdownActive = false
                                isTimeoutSuddenDeathTriggered = true
                                suddenDeathBannerElapsedSec = 0f

                                battleMusic.stopBattleBgm()
                                storyAudio.triggerTimeoutSuddenDeathAudio()

                                isRedBookOverlayOpen = false
                                isBasePlacementMode = false
                                isHoldingBaseDrop = false
                                skillState = skillState.copy(
                                    isOverlayOpen = false,
                                    overlayRemainingSec = 0f,
                                    draftBalance = 0f
                                )

                                // Lấy trực tiếp stat của Assassin Bear (ID 024) từ enemy.tsv / tenemy.tsv và buff 120.000%
                                val buffedAssassin = resolveAssassinBearSuddenDeathStats(effectiveEnemies)
                                activeEnemies.add(
                                    ActiveEnemyUnit(
                                        instanceId = nextInstanceId++,
                                        stats = buffedAssassin,
                                        isBoss = false,
                                        worldX = ASSASSIN_BEAR_SPAWN_RIGHT_X,
                                        currentHp = buffedAssassin.maxHp,
                                        remainingKbs = 1,
                                        state = UnitCombatState.WALK,
                                        isSuddenDeathAssassin = true
                                    )
                                )
                            }
                        }

                        if (tutorialState.isCostRegenActive && !isTimeoutSuddenDeathTriggered) {
                            currentWalletCostFloat = (currentWalletCostFloat + COST_REGEN_PER_SEC * simDt)
                                .coerceIn(0f, MAX_WALLET_COST.toFloat())
                        }

                        if (cooldownRemainingMap.isNotEmpty()) {
                            val keys = cooldownRemainingMap.keys.toList()
                            for (id in keys) {
                                val rem = cooldownRemainingMap[id] ?: continue
                                val next = rem - simDt
                                if (next <= 0f) {
                                    cooldownRemainingMap.remove(id)
                                    combatSfx.playCooldownReadySfx()
                                } else {
                                    cooldownRemainingMap[id] = next
                                }
                            }
                        }

                        if (isRealCombatActive && !isCreatorMode && !isTimeoutSuddenDeathTriggered && stageRoster.mobPool.isNotEmpty()) {
                            mobSpawnTimerSec -= simDt
                            if (mobSpawnTimerSec <= 0f) {
                                val mobStats = stageRoster.mobPool[mobCycleIndex % stageRoster.mobPool.size]
                                mobCycleIndex++
                                mobSpawnTimerSec = stageRoster.mobSpawnIntervalSec
                                activeEnemies.add(
                                    ActiveEnemyUnit(
                                        instanceId = nextInstanceId++,
                                        stats = mobStats,
                                        isBoss = false,
                                        worldX = MOB_SPAWN_RIGHT_X,
                                        currentHp = mobStats.maxHp,
                                        remainingKbs = mobStats.knockbacks,
                                        state = UnitCombatState.WALK
                                    )
                                )
                            }
                        }
                    }

                    val aliveBoss = activeEnemies.firstOrNull {
                        it.isBoss && it.currentHp > 0 && it.state != UnitCombatState.DYING
                    }
                    val maxAllowedPlayerX = if (aliveBoss != null) {
                        (aliveBoss.worldX - bodyBlockGapWorld).coerceIn(WORLD_MIN_X, WORLD_MAX_X)
                    } else {
                        WORLD_MAX_X
                    }

                    // 3. Cập nhật Đội trưởng (Bahamut)
                    if (playerHitFlashFrames > 0f) {
                        playerHitFlashFrames = (playerHitFlashFrames - dtFrames).coerceAtLeast(0f)
                    }
                    if (playerTbaTimerFrames > 0f) {
                        playerTbaTimerFrames = (playerTbaTimerFrames - dtFrames).coerceAtLeast(0f)
                    }

                    when {
                        playerState == UnitCombatState.DYING || outcome == BattleOutcome.PLAYER_DYING_CINEMATIC -> {
                            velocityX = 0f
                            currentAnimFrame += dtFrames
                            if (!playerKoReachedEdge) {
                                val nextX = playerWorldX - PLAYER_FATAL_LAUNCH_SPEED_PER_SEC * rawDt
                                if (nextX <= WORLD_SPAWN_LEFT_X) {
                                    playerWorldX = WORLD_SPAWN_LEFT_X
                                    playerKoReachedEdge = true
                                } else {
                                    playerWorldX = nextX
                                }
                            } else if (outcome == BattleOutcome.PLAYER_DYING_CINEMATIC) {
                                val nextDarken = (playerKoDarkenProgress + rawDt / 0.65f).coerceIn(0f, 1f)
                                playerKoDarkenProgress = nextDarken
                                if (nextDarken >= 1f) {
                                    if (isTimeoutSuddenDeathTriggered) {
                                        outcome = BattleOutcome.DEFEAT_TIMEOUT
                                        // Giữ nguyên tiếng InHere chạy xuyên qua màn hình LOST!
                                    } else {
                                        outcome = BattleOutcome.DEFEAT_HP
                                        battleMusic.playLoseMusic()
                                    }
                                }
                            }
                        }

                        playerState == UnitCombatState.KNOCKBACK -> {
                            velocityX = 0f
                            playerWorldX = (playerWorldX - KNOCKBACK_SPEED_UNITS_PER_SEC * simDt)
                                .coerceIn(WORLD_MIN_X, maxAllowedPlayerX)
                            currentAnimFrame += dtFrames
                            playerKbTimerFrames -= dtFrames
                            if (playerKbTimerFrames <= 0f && outcome == BattleOutcome.ONGOING) {
                                playerState = UnitCombatState.IDLE
                                currentAnimFrame = 0f
                            }
                        }

                        outcome != BattleOutcome.ONGOING -> {
                            velocityX = 0f
                            if (playerState != UnitCombatState.IDLE) {
                                playerState = UnitCombatState.IDLE
                                currentAnimFrame = 0f
                            }
                            currentAnimFrame += dtFrames
                        }

                        moveDir != 0 -> {
                            val targetVel = moveDir * playerCruiseSpeed
                            val blend = (22f * simDt).coerceIn(0f, 1f)
                            velocityX += (targetVel - velocityX) * blend
                            playerWorldX = (playerWorldX + velocityX * simDt)
                                .coerceIn(WORLD_MIN_X, maxAllowedPlayerX)

                            if (playerState != UnitCombatState.WALK) {
                                playerState = UnitCombatState.WALK
                                currentAnimFrame = 0f
                                playerFiredHits = emptySet()
                            } else {
                                currentAnimFrame += dtFrames
                            }
                        }

                        else -> {
                            velocityX = 0f
                            val enemiesInRange = activeEnemies.indices.filter { idx ->
                                val e = activeEnemies[idx]
                                e.currentHp > 0 &&
                                    e.state != UnitCombatState.DYING &&
                                    isTargetInAttackRange(
                                        attackerX = playerWorldX,
                                        targetX = e.worldX,
                                        facingRight = facingRight,
                                        stats = captainHeroStats,
                                        worldToPixelScale = worldToPixelScale,
                                        bidirectional = true
                                    )
                            }

                            if (playerState == UnitCombatState.ATTACK) {
                                val atkAnim = captainBundle?.animations?.get(AnimType.ATTACK)
                                val totalAtkFrames = (atkAnim?.totalFrames ?: 145).coerceAtLeast(1)
                                currentAnimFrame += dtFrames

                                captainHeroStats.hits.forEachIndexed { hitIdx, hit ->
                                    if (hitIdx !in playerFiredHits && currentAnimFrame >= hit.hitFrame) {
                                        playerFiredHits = playerFiredHits + hitIdx
                                        val aliveTargets = activeEnemies.indices.filter {
                                            activeEnemies[it].currentHp > 0 &&
                                                activeEnemies[it].state != UnitCombatState.DYING
                                        }
                                        val targets = findTargetsForHit(
                                            attackerX = playerWorldX,
                                            facingRight = facingRight,
                                            stats = captainHeroStats,
                                            hit = hit,
                                            worldToPixelScale = worldToPixelScale,
                                            candidateIndices = aliveTargets,
                                            targetXProvider = { idx -> activeEnemies[idx].worldX }
                                        )
                                        val effectiveDmg = (hit.baseDamage * skillState.damageMultiplier)
                                            .roundToInt()
                                            .coerceAtLeast(1)
                                        for (tIdx in targets.sortedDescending()) {
                                            applyDamageToEnemy(tIdx, effectiveDmg)
                                        }
                                    }
                                }

                                if (currentAnimFrame >= totalAtkFrames) {
                                    playerState = UnitCombatState.IDLE
                                    currentAnimFrame = 0f
                                    playerFiredHits = emptySet()
                                    playerTbaTimerFrames = captainHeroStats.tbaFrames.toFloat()
                                }
                            } else if (enemiesInRange.isNotEmpty()) {
                                val nearestIdx = enemiesInRange.minByOrNull { idx ->
                                    abs(activeEnemies[idx].worldX - playerWorldX)
                                }
                                if (nearestIdx != null) {
                                    facingRight = activeEnemies[nearestIdx].worldX >= playerWorldX
                                }

                                if (playerTbaTimerFrames <= 0f) {
                                    playerState = UnitCombatState.ATTACK
                                    currentAnimFrame = 0f
                                    playerFiredHits = emptySet()
                                } else {
                                    if (playerState != UnitCombatState.IDLE) {
                                        playerState = UnitCombatState.IDLE
                                        currentAnimFrame = 0f
                                    }
                                    currentAnimFrame += dtFrames
                                }
                            } else {
                                if (playerState != UnitCombatState.IDLE) {
                                    playerState = UnitCombatState.IDLE
                                    currentAnimFrame = 0f
                                }
                                currentAnimFrame += dtFrames
                            }
                        }
                    }

                    // 4. Cập nhật các Normal Cat đồng minh
                    if (summonedUnits.isNotEmpty()) {
                        for (i in summonedUnits.indices.reversed()) {
                            var unit = summonedUnits[i]
                            val nextFlash = (unit.hitFlashFrames - dtFrames).coerceAtLeast(0f)
                            val nextTba = (unit.tbaTimerFrames - dtFrames).coerceAtLeast(0f)
                            unit = unit.copy(hitFlashFrames = nextFlash, tbaTimerFrames = nextTba)

                            if (unit.state == UnitCombatState.KNOCKBACK) {
                                val nextX = (unit.worldX - KNOCKBACK_SPEED_UNITS_PER_SEC * simDt)
                                    .coerceAtLeast(WORLD_MIN_X)
                                val nextKb = unit.knockbackTimerFrames - dtFrames
                                if (nextKb <= 0f) {
                                    summonedUnits[i] = unit.copy(
                                        worldX = nextX,
                                        state = UnitCombatState.WALK,
                                        animFrame = 0f,
                                        knockbackTimerFrames = 0f
                                    )
                                } else {
                                    summonedUnits[i] = unit.copy(
                                        worldX = nextX,
                                        animFrame = unit.animFrame + dtFrames,
                                        knockbackTimerFrames = nextKb
                                    )
                                }
                                continue
                            }

                            if (outcome != BattleOutcome.ONGOING) {
                                summonedUnits[i] = unit.copy(
                                    state = UnitCombatState.IDLE,
                                    animFrame = unit.animFrame + dtFrames
                                )
                                continue
                            }

                            val hasEnemyInRange = activeEnemies.any { e ->
                                e.currentHp > 0 &&
                                    e.state != UnitCombatState.DYING &&
                                    isTargetInAttackRange(
                                        attackerX = unit.worldX,
                                        targetX = e.worldX,
                                        facingRight = true,
                                        stats = unit.stats,
                                        worldToPixelScale = worldToPixelScale
                                    )
                            }

                            if (unit.state == UnitCombatState.ATTACK) {
                                val uBundle = normalCatBundlesByForm[unit.stats.unitId to unit.stats.formIndex]
                                    ?: normalCatBundlesByForm[unit.stats.unitId to 0]
                                val atkAnim = uBundle?.animations?.get(AnimType.ATTACK)
                                val totalAtkFrames = (atkAnim?.totalFrames ?: 24).coerceAtLeast(1)
                                val nextFrame = unit.animFrame + dtFrames
                                var fired = unit.firedHitIndices

                                unit.stats.hits.forEachIndexed { hitIdx, hit ->
                                    if (hitIdx !in fired && nextFrame >= hit.hitFrame) {
                                        fired = fired + hitIdx
                                        val aliveTargets = activeEnemies.indices.filter {
                                            activeEnemies[it].currentHp > 0 &&
                                                activeEnemies[it].state != UnitCombatState.DYING
                                        }
                                        val targets = findTargetsForHit(
                                            attackerX = unit.worldX,
                                            facingRight = true,
                                            stats = unit.stats,
                                            hit = hit,
                                            worldToPixelScale = worldToPixelScale,
                                            candidateIndices = aliveTargets,
                                            targetXProvider = { idx -> activeEnemies[idx].worldX }
                                        )
                                        for (tIdx in targets.sortedDescending()) {
                                            applyDamageToEnemy(tIdx, hit.baseDamage)
                                        }
                                    }
                                }

                                if (nextFrame >= totalAtkFrames) {
                                    summonedUnits[i] = unit.copy(
                                        state = if (hasEnemyInRange) UnitCombatState.IDLE else UnitCombatState.WALK,
                                        animFrame = 0f,
                                        firedHitIndices = emptySet(),
                                        tbaTimerFrames = unit.stats.tbaFrames.toFloat()
                                    )
                                } else {
                                    summonedUnits[i] = unit.copy(
                                        animFrame = nextFrame,
                                        firedHitIndices = fired
                                    )
                                }
                            } else if (hasEnemyInRange) {
                                if (unit.tbaTimerFrames <= 0f) {
                                    summonedUnits[i] = unit.copy(
                                        state = UnitCombatState.ATTACK,
                                        animFrame = 0f,
                                        firedHitIndices = emptySet()
                                    )
                                } else {
                                    summonedUnits[i] = unit.copy(
                                        state = UnitCombatState.IDLE,
                                        animFrame = unit.animFrame + dtFrames
                                    )
                                }
                            } else {
                                val speedPxPerSec = unit.stats.moveSpeed * 15f
                                val nextX = (unit.worldX + speedPxPerSec * simDt).coerceAtMost(maxAllowedPlayerX)
                                if (nextX > WORLD_WIDTH_UNITS + 120f) {
                                    summonedUnits.removeAt(i)
                                } else {
                                    summonedUnits[i] = unit.copy(
                                        worldX = nextX,
                                        state = UnitCombatState.WALK,
                                        animFrame = unit.animFrame + dtFrames
                                    )
                                }
                            }
                        }
                    }

                    // 5. Cập nhật Boss, Quái & Assassin Bear (00:00)
                    if (activeEnemies.isNotEmpty()) {
                        for (i in activeEnemies.indices.reversed()) {
                            if (i !in activeEnemies.indices) continue
                            var enemy = activeEnemies[i]
                            val nextFlash = (enemy.hitFlashFrames - dtFrames).coerceAtLeast(0f)
                            val nextTba = (enemy.tbaTimerFrames - dtFrames).coerceAtLeast(0f)
                            enemy = enemy.copy(hitFlashFrames = nextFlash, tbaTimerFrames = nextTba)

                            if (enemy.spawnRiseProgress < 1f) {
                                val nextRise = (enemy.spawnRiseProgress + simDt / BASE_RISE_DURATION_SEC).coerceIn(0f, 1f)
                                activeEnemies[i] = enemy.copy(
                                    state = UnitCombatState.IDLE,
                                    spawnRiseProgress = nextRise
                                )
                                continue
                            }

                            if (enemy.state == UnitCombatState.DYING) {
                                val nextDyingSec = enemy.dyingElapsedSec + simDt
                                if (nextDyingSec >= ENEMY_DYING_DURATION_SEC) {
                                    combatSfx.playEnemyDieSfx()
                                    val wasBoss = enemy.isBoss
                                    tutorialStationaryEnemyIds.remove(enemy.instanceId)
                                    activeEnemies.removeAt(i)
                                    if (wasBoss &&
                                        (outcome == BattleOutcome.ONGOING || outcome == BattleOutcome.BOSS_DYING_CINEMATIC)
                                    ) {
                                        isTimeout30sCountdownActive = false
                                        isTimeoutSuddenDeathTriggered = false
                                        storyAudio.resetAllTimeoutAudio()
                                        outcome = BattleOutcome.VICTORY
                                        battleMusic.playWinMusic()
                                    }
                                } else {
                                    val slideProgress = (nextDyingSec / 1.55f).coerceIn(0f, 1f)
                                    val slideSpeed = 240f * (1f - slideProgress).pow(1.6f)
                                    val nextX = (enemy.worldX + slideSpeed * simDt)
                                        .coerceAtMost(WORLD_WIDTH_UNITS + 220f)
                                    activeEnemies[i] = enemy.copy(
                                        worldX = nextX,
                                        dyingElapsedSec = nextDyingSec
                                    )
                                }
                                continue
                            }

                            if (enemy.state == UnitCombatState.KNOCKBACK) {
                                val nextX = if (enemy.isLocked) {
                                    enemy.worldX
                                } else {
                                    (enemy.worldX + KNOCKBACK_SPEED_UNITS_PER_SEC * simDt)
                                        .coerceAtMost(WORLD_WIDTH_UNITS + 240f)
                                }
                                val nextKb = enemy.knockbackTimerFrames - dtFrames
                                if (nextKb <= 0f) {
                                    activeEnemies[i] = enemy.copy(
                                        worldX = nextX,
                                        state = UnitCombatState.IDLE,
                                        animFrame = 0f,
                                        knockbackTimerFrames = 0f
                                    )
                                } else {
                                    activeEnemies[i] = enemy.copy(
                                        worldX = nextX,
                                        animFrame = enemy.animFrame + dtFrames,
                                        knockbackTimerFrames = nextKb
                                    )
                                }
                                continue
                            }

                            if (outcome != BattleOutcome.ONGOING) {
                                activeEnemies[i] = enemy.copy(
                                    state = UnitCombatState.IDLE,
                                    animFrame = enemy.animFrame + dtFrames
                                )
                                continue
                            }

                            val isStationaryTutorialEnemy = enemy.instanceId in tutorialStationaryEnemyIds || enemy.isLocked

                            val playerInRange = playerHp > 0 && isTargetInAttackRange(
                                attackerX = enemy.worldX,
                                targetX = playerWorldX,
                                facingRight = false,
                                stats = enemy.stats,
                                worldToPixelScale = worldToPixelScale
                            )
                            val anyAllyCatInRange = summonedUnits.any { ally ->
                                ally.currentHp > 0 && isTargetInAttackRange(
                                    attackerX = enemy.worldX,
                                    targetX = ally.worldX,
                                    facingRight = false,
                                    stats = enemy.stats,
                                    worldToPixelScale = worldToPixelScale
                                )
                            }
                            // Assassin Bear (00:00) bỏ qua cọc Base, lao thẳng vào càn quét đồng minh & người chơi
                            val baseInRange = !enemy.isSuddenDeathAssassin &&
                                isBasePlaced &&
                                !isBaseDestroyed &&
                                baseCurrentHp > 0 &&
                                isTargetInAttackRange(
                                    attackerX = enemy.worldX,
                                    targetX = baseWorldX,
                                    facingRight = false,
                                    stats = enemy.stats,
                                    worldToPixelScale = worldToPixelScale
                                )
                            val hasAllyInRange = playerInRange || anyAllyCatInRange || baseInRange

                            if (enemy.state == UnitCombatState.ATTACK) {
                                val eBundle = enemyBundles[enemy.stats.unitId]
                                val atkAnim = eBundle?.animations?.get(AnimType.ATTACK)
                                val totalAtkFrames = (atkAnim?.totalFrames ?: 30).coerceAtLeast(1)
                                val nextFrame = enemy.animFrame + dtFrames
                                var fired = enemy.firedHitIndices

                                enemy.stats.hits.forEachIndexed { hitIdx, hit ->
                                    if (hitIdx !in fired && nextFrame >= hit.hitFrame) {
                                        fired = fired + hitIdx
                                        val candidateKeys = buildList {
                                            if (playerHp > 0) add(-1)
                                            if (!enemy.isSuddenDeathAssassin &&
                                                isBasePlaced &&
                                                !isBaseDestroyed &&
                                                baseCurrentHp > 0
                                            ) {
                                                add(-3)
                                            }
                                            summonedUnits.indices.forEach { idx ->
                                                if (summonedUnits[idx].currentHp > 0) add(idx)
                                            }
                                        }
                                        val hitTargets = findTargetsForHit(
                                            attackerX = enemy.worldX,
                                            facingRight = false,
                                            stats = enemy.stats,
                                            hit = hit,
                                            worldToPixelScale = worldToPixelScale,
                                            candidateIndices = candidateKeys,
                                            targetXProvider = { key ->
                                                when (key) {
                                                    -1 -> playerWorldX
                                                    -3 -> baseWorldX
                                                    else -> summonedUnits[key].worldX
                                                }
                                            }
                                        )
                                        for (key in hitTargets.sortedDescending()) {
                                            when (key) {
                                                -1 -> applyDamageToPlayer(
                                                    dmg = hit.baseDamage,
                                                    bypassKnockbackInvuln = enemy.isSuddenDeathAssassin
                                                )
                                                -3 -> applyDamageToBase(hit.baseDamage)
                                                else -> applyDamageToAllyCat(
                                                    index = key,
                                                    dmg = hit.baseDamage,
                                                    bypassKnockbackInvuln = enemy.isSuddenDeathAssassin
                                                )
                                            }
                                        }
                                    }
                                }

                                if (nextFrame >= totalAtkFrames) {
                                    activeEnemies[i] = enemy.copy(
                                        state = if (hasAllyInRange || isStationaryTutorialEnemy) UnitCombatState.IDLE else UnitCombatState.WALK,
                                        animFrame = 0f,
                                        firedHitIndices = emptySet(),
                                        tbaTimerFrames = enemy.stats.tbaFrames.toFloat()
                                    )
                                } else {
                                    activeEnemies[i] = enemy.copy(
                                        animFrame = nextFrame,
                                        firedHitIndices = fired
                                    )
                                }
                            } else if (hasAllyInRange) {
                                if (enemy.tbaTimerFrames <= 0f) {
                                    activeEnemies[i] = enemy.copy(
                                        state = UnitCombatState.ATTACK,
                                        animFrame = 0f,
                                        firedHitIndices = emptySet()
                                    )
                                } else {
                                    activeEnemies[i] = enemy.copy(
                                        state = UnitCombatState.IDLE,
                                        animFrame = enemy.animFrame + dtFrames
                                    )
                                }
                            } else if (isStationaryTutorialEnemy) {
                                activeEnemies[i] = enemy.copy(
                                    state = UnitCombatState.IDLE,
                                    animFrame = enemy.animFrame + dtFrames
                                )
                            } else {
                                val speedPxPerSec = enemy.stats.moveSpeed * 15f
                                val minAllowedEnemyX = when {
                                    enemy.isSuddenDeathAssassin && playerHp > 0 ->
                                        (playerWorldX + 28f).coerceAtLeast(WORLD_MIN_X)
                                    enemy.isBoss && playerHp > 0 ->
                                        (playerWorldX + bodyBlockGapWorld).coerceAtLeast(WORLD_MIN_X)
                                    else ->
                                        WORLD_MIN_X - 40f
                                }
                                val nextX = (enemy.worldX - speedPxPerSec * simDt).coerceAtLeast(minAllowedEnemyX)
                                activeEnemies[i] = enemy.copy(
                                    worldX = nextX,
                                    state = UnitCombatState.WALK,
                                    animFrame = enemy.animFrame + dtFrames
                                )
                            }
                        }
                    }

                    // 6. Camera bám theo Đội trưởng / Boss / Điểm lia camera Tutorial
                    if (viewportWidthPx > 0f && viewportHeightPx > 0f && !isCreatorPlacementMode) {
                        val isTutorialPanningToTarget =
                            tutorialState.step == TutorialStep.STEP_2_CAMERA_TO_DOGE ||
                                tutorialState.step == TutorialStep.STEP_3_CAMERA_TO_3_DOGES

                        val dyingBoss = activeEnemies.firstOrNull {
                            it.isBoss && it.state == UnitCombatState.DYING
                        }

                        if (isTutorialPanningToTarget) {
                            val zoomLerp = (5.0f * rawDt).coerceIn(0f, 1f)
                            cameraZoom += (1.0f - cameraZoom) * zoomLerp

                            val worldScale = (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS) * cameraZoom
                            val camVisibleWidth = viewportWidthPx / worldScale
                            val desiredCamX = (tutorialCameraFocusX - camVisibleWidth * 0.50f)
                                .coerceIn(0f, (WORLD_WIDTH_UNITS - camVisibleWidth).coerceAtLeast(0f))
                            val camFollow = (6.2f * rawDt).coerceIn(0f, 1f)
                            cameraWorldX += (desiredCamX - cameraWorldX) * camFollow
                        } else if (dyingBoss != null || outcome == BattleOutcome.BOSS_DYING_CINEMATIC || outcome == BattleOutcome.VICTORY) {
                            val zoomLerp = (4.6f * rawDt).coerceIn(0f, 1f)
                            cameraZoom += (BOSS_DEATH_TARGET_ZOOM - cameraZoom) * zoomLerp

                            val effectiveScale = (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS) * cameraZoom
                            val camVisibleWidth = viewportWidthPx / effectiveScale
                            val focusX = dyingBoss?.worldX ?: (cameraWorldX + camVisibleWidth * 0.5f)
                            val desiredCamX = (focusX - camVisibleWidth * 0.5f)
                                .coerceIn(0f, (WORLD_WIDTH_UNITS - camVisibleWidth).coerceAtLeast(0f))
                            val camLerp = (6.8f * rawDt).coerceIn(0f, 1f)
                            cameraWorldX += (desiredCamX - cameraWorldX) * camLerp
                        } else if (outcome == BattleOutcome.PLAYER_DYING_CINEMATIC || outcome == BattleOutcome.DEFEAT_HP || outcome == BattleOutcome.DEFEAT_TIMEOUT) {
                            val zoomLerp = (5.0f * rawDt).coerceIn(0f, 1f)
                            cameraZoom += (1.0f - cameraZoom) * zoomLerp

                            val worldScale = (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS) * cameraZoom
                            val camVisibleWidth = viewportWidthPx / worldScale
                            val desiredCamX = (playerWorldX - camVisibleWidth * 0.25f)
                                .coerceIn(0f, (WORLD_WIDTH_UNITS - camVisibleWidth).coerceAtLeast(0f))
                            val camFollow = (11.0f * rawDt).coerceIn(0f, 1f)
                            cameraWorldX += (desiredCamX - cameraWorldX) * camFollow
                        } else {
                            val zoomLerp = (5.0f * rawDt).coerceIn(0f, 1f)
                            cameraZoom += (1.0f - cameraZoom) * zoomLerp

                            val worldScale = (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS) * cameraZoom
                            val camVisibleWidth = viewportWidthPx / worldScale
                            val lookAhead = if (facingRight) 90f else -90f
                            val desiredCamX = (playerWorldX - camVisibleWidth * 0.44f + lookAhead)
                                .coerceIn(0f, (WORLD_WIDTH_UNITS - camVisibleWidth).coerceAtLeast(0f))
                            val camFollow = (7.5f * rawDt).coerceIn(0f, 1f)
                            cameraWorldX += (desiredCamX - cameraWorldX) * camFollow
                        }
                    }
                }
                lastNanos = now
            }
        }
    }

    BackHandler(enabled = true) {
        if (tutorialState.isClosingDoorActive) return@BackHandler
        storyAudio.playStoryTapSfx()
        if (isCreatorPlacementMode) {
            isCreatorPlacementMode = false
            pendingCreatorSpawnConfig = null
        } else if (isCreatorCustomMenuOpen) {
            isCreatorCustomMenuOpen = false
        } else if (isBasePlacementMode) {
            isBasePlacementMode = false
            isHoldingBaseDrop = false
        } else if (isRedBookOverlayOpen) {
            if (tutorialState.step == TutorialStep.TUTORIAL_REAL_BATTLE) {
                isRedBookOverlayOpen = false
                redBookCooldownRemainingSec = RED_BOOK_COOLDOWN_DURATION_SEC
            }
        } else if (skillState.isOverlayOpen) {
            skillState = skillState.copy(isOverlayOpen = false, overlayRemainingSec = 0f, draftBalance = 0f)
        } else if (showExitConfirmDialog) {
            showExitConfirmDialog = false
        } else if (isPaused) {
            isPaused = false
        } else if (outcome == BattleOutcome.ONGOING) {
            touchMoveDirection = 0
            isPaused = true
        }
    }

    val unitPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val dyingPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val vaporSmokePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = android.graphics.Color.WHITE
        }
    }
    val dustCloudPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = android.graphics.Color.rgb(235, 224, 200)
        }
    }
    val placeLabelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val placeLabelOutlinePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            style = Paint.Style.STROKE
            color = android.graphics.Color.rgb(18, 10, 5)
        }
    }
    val flashPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(
                floatArrayOf(
                    1.35f, 0.25f, 0.25f, 0f, 55f,
                    0.15f, 0.85f, 0.15f, 0f, 10f,
                    0.15f, 0.15f, 0.85f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
    }
    val damageTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val damageOutlinePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            style = Paint.Style.STROKE
            color = android.graphics.Color.rgb(18, 10, 5)
        }
    }

    val captainMetrics = remember(captainBundle?.key) {
        captainBundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
    }
    val guide089Metrics = remember(guide089Bundle?.key) {
        guide089Bundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
    }
    val normalCatMetricsByForm = remember(normalCatBundlesByForm.size) {
        normalCatBundlesByForm.mapValues { (_, b) -> UnitAnimRenderer.measureCanonicalMetrics(b) }
    }
    val enemyMetricsMap = remember(enemyBundles.keys.toList()) {
        enemyBundles.mapNotNull { (id, bundle) ->
            val metrics = runCatching { UnitAnimRenderer.measureCanonicalMetrics(bundle) }.getOrNull()
            if (metrics != null) id to metrics else null
        }.toMap()
    }

    val baseSpriteScale = if (viewportHeightPx > 0f) {
        (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS * 0.62f)
            .coerceIn(0.45f * density.density, 2.2f * density.density)
    } else {
        1f
    }
    val spriteScale = baseSpriteScale * cameraZoom

    val activeBoss = activeEnemies.firstOrNull { it.isBoss }
    val bossCurrentHp = activeBoss?.currentHp ?: 0
    val bossMaxHp = stageRoster.bossStats.maxHp.coerceAtLeast(1)
    val currentCostInt = currentWalletCostFloat.toInt().coerceIn(0, MAX_WALLET_COST)

    val isCinematicOrEndOverlay =
        outcome == BattleOutcome.BOSS_DYING_CINEMATIC ||
            outcome == BattleOutcome.PLAYER_DYING_CINEMATIC ||
            outcome == BattleOutcome.VICTORY ||
            outcome == BattleOutcome.DEFEAT_HP ||
            outcome == BattleOutcome.DEFEAT_TIMEOUT

    val showTopHud = !isCinematicOrEndOverlay && tutorialState.showTopHudBars
    val showTutorialCostOnly = !isCinematicOrEndOverlay && !tutorialState.showTopHudBars && tutorialState.showCostCounter
    val showBottomBar = !isCinematicOrEndOverlay && (
        tutorialState.showBottomCatSlots ||
            tutorialState.showBlueBook ||
            tutorialState.showRedBook
        )

    val showMiddleRightBaseButton = !isCinematicOrEndOverlay && tutorialState.showBaseButton
    val canSummonFromBase = isBasePlaced && !isBaseDestroyed && baseCurrentHp > 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF4CA8E0))
    ) {
        // 1. Sân khấu 2D + Đặt Base + Nhặt NP + Di chuyển
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(
                    outcome,
                    isPaused,
                    anyBookOverlayOpen,
                    isBasePlacementMode,
                    tutorialCanMove,
                    minBaseZoneWorldX,
                    maxBaseZoneWorldX
                ) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (outcome != BattleOutcome.ONGOING || isPaused || anyBookOverlayOpen) {
                            touchMoveDirection = 0
                            isHoldingBaseDrop = false
                            return@awaitEachGesture
                        }

                        val baseScale = size.height / TBC_VIEW_HEIGHT_UNITS
                        val scale = baseScale * cameraZoom
                        val baseGroundY = size.height * 0.77f
                        val zoomPivotY = size.height * 0.64f
                        val gY = zoomPivotY + (baseGroundY - zoomPivotY) * cameraZoom

                        if (isBasePlacementMode) {
                            touchMoveDirection = 0
                            isHoldingBaseDrop = true
                            val initialRawWorldX = cameraWorldX + (down.position.x / scale)
                            basePreviewWorldX = initialRawWorldX.coerceIn(minBaseZoneWorldX, maxBaseZoneWorldX)

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val activeChange = event.changes.firstOrNull { it.pressed }
                                    if (activeChange == null ||
                                        outcome != BattleOutcome.ONGOING ||
                                        isPaused ||
                                        !isBasePlacementMode
                                    ) {
                                        break
                                    }
                                    val dragRawWorldX = cameraWorldX + (activeChange.position.x / scale)
                                    basePreviewWorldX = dragRawWorldX.coerceIn(minBaseZoneWorldX, maxBaseZoneWorldX)
                                }
                            } finally {
                                if (isBasePlacementMode && outcome == BattleOutcome.ONGOING && !isPaused) {
                                    commitPlaceBaseAt(basePreviewWorldX)
                                } else {
                                    isHoldingBaseDrop = false
                                }
                            }
                            return@awaitEachGesture
                        }

                        val tapRadiusPx = 46.dp.toPx()
                        val canTapNp = tutorialState.step == TutorialStep.STEP_4_COLLECT_NP ||
                            tutorialState.step == TutorialStep.TUTORIAL_REAL_BATTLE

                        if (canTapNp) {
                            var pickedNpIndex = -1
                            for (i in droppedNpItems.indices.reversed()) {
                                val np = droppedNpItems[i]
                                val npScreenX = (np.worldX - cameraWorldX) * scale
                                val dropHeightWorld = computeNpDropOffsetWorld(np.ageSec, np.spawnDropHeightUnits)
                                val npScreenY = gY - (18f + dropHeightWorld) * scale
                                if (hypot(down.position.x - npScreenX, down.position.y - npScreenY) <= tapRadiusPx) {
                                    pickedNpIndex = i
                                    break
                                }
                            }

                            if (pickedNpIndex >= 0) {
                                val picked = droppedNpItems.removeAt(pickedNpIndex)
                                currentMatchNp += 1
                                combatSfx.playXpStampSfx()
                                floatingTexts.add(
                                    FloatingCombatText(
                                        id = nextInstanceId++,
                                        text = "+1 NP",
                                        worldX = picked.worldX,
                                        offsetY = -64f,
                                        colorArgb = android.graphics.Color.rgb(255, 224, 64)
                                    )
                                )
                                touchMoveDirection = 0
                                return@awaitEachGesture
                            }
                        }

                        if (!tutorialCanMove) {
                            touchMoveDirection = 0
                            return@awaitEachGesture
                        }

                        touchMoveDirection = if (down.position.x < size.width * 0.5f) -1 else 1
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val activeChange = event.changes.firstOrNull { it.pressed }
                                if (activeChange == null ||
                                    outcome != BattleOutcome.ONGOING ||
                                    isPaused ||
                                    anyBookOverlayOpen ||
                                    isBasePlacementMode ||
                                    !tutorialCanMove
                                ) {
                                    break
                                }
                                touchMoveDirection =
                                    if (activeChange.position.x < size.width * 0.5f) -1 else 1
                            }
                        } finally {
                            touchMoveDirection = 0
                        }
                    }
                }
        ) {
            viewportWidthPx = size.width
            viewportHeightPx = size.height

            val baseScale = size.height / TBC_VIEW_HEIGHT_UNITS
            val scale = baseScale * cameraZoom
            val baseGroundY = size.height * 0.77f
            val zoomPivotY = size.height * 0.64f
            val gY = zoomPivotY + (baseGroundY - zoomPivotY) * cameraZoom
            val camPx = cameraWorldX * scale

            val bg = basicBgBitmap
            if (bg != null && bg.width > 0 && bg.height > 0) {
                val bgAspect = bg.width.toFloat() / bg.height.toFloat()
                val tileHeight = size.height * cameraZoom
                val tileTopY = (zoomPivotY * (1f - cameraZoom)).roundToInt()
                val tileWidth = (tileHeight * bgAspect).coerceAtLeast(64f)

                val parallaxScroll = camPx * 0.85f
                val firstTileIndex = floor(parallaxScroll / tileWidth).toInt() - 1
                val lastTileIndex = ceil((parallaxScroll + size.width) / tileWidth).toInt() + 1

                for (idx in firstTileIndex..lastTileIndex) {
                    val drawX = (idx * tileWidth - parallaxScroll).roundToInt()
                    drawImage(
                        image = bg,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(bg.width, bg.height),
                        dstOffset = IntOffset(drawX, tileTopY),
                        dstSize = IntSize(ceil(tileWidth).toInt() + 1, ceil(tileHeight).toInt())
                    )
                }
            } else {
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color(0xFF49A6E9),
                        0.68f to Color(0xFFAEE2FF),
                        0.76f to Color(0xFFDFF6FF),
                        1.0f to Color(0xFFDFF6FF)
                    ),
                    size = size
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color(0xFF69B53E),
                        0.22f to Color(0xFF4E942B),
                        1.0f to Color(0xFF3A6F1E)
                    ),
                    topLeft = Offset(0f, gY - 8f * scale),
                    size = Size(size.width, size.height - (gY - 8f * scale))
                )
            }

            // Vẽ đồng xu NP
            val npBmp = skillAssets?.npIconBitmap
            for (np in droppedNpItems) {
                val npScreenX = (np.worldX - cameraWorldX) * scale
                if (npScreenX < -120f || npScreenX > size.width + 120f) continue

                val isBlinking = np.ageSec >= NP_BLINK_START_SEC
                val blinkAlpha = if (isBlinking) {
                    val blinkFreq = 4.5 + ((np.ageSec - NP_BLINK_START_SEC) / 10.0) * 6.0
                    if (sin(np.ageSec * blinkFreq * Math.PI) >= 0.0) 1.0f else 0.22f
                } else {
                    1.0f
                }

                val dropOffsetWorld = computeNpDropOffsetWorld(np.ageSec, np.spawnDropHeightUnits)
                val coinRadiusPx = 15f * scale
                val coinCenterY = gY - coinRadiusPx - dropOffsetWorld * scale

                val shadowScale = (1f - (dropOffsetWorld / 260f)).coerceIn(0.35f, 1f)
                drawOval(
                    color = Color.Black.copy(alpha = 0.28f * shadowScale * blinkAlpha),
                    topLeft = Offset(
                        npScreenX - coinRadiusPx * 0.85f * shadowScale,
                        gY - 4f * scale * shadowScale
                    ),
                    size = Size(
                        coinRadiusPx * 1.7f * shadowScale,
                        7f * scale * shadowScale
                    )
                )

                if (npBmp != null) {
                    val drawSize = (32f * scale).roundToInt().coerceAtLeast(16)
                    drawImage(
                        image = npBmp,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(npBmp.width, npBmp.height),
                        dstOffset = IntOffset(
                            (npScreenX - drawSize * 0.5f).roundToInt(),
                            (coinCenterY - drawSize * 0.5f).roundToInt()
                        ),
                        dstSize = IntSize(drawSize, drawSize),
                        alpha = blinkAlpha
                    )
                } else {
                    drawCircle(
                        color = Color(0xFFFFD600).copy(alpha = blinkAlpha),
                        radius = coinRadiusPx,
                        center = Offset(npScreenX, coinCenterY)
                    )
                    drawCircle(
                        color = Color(0xFFE53935).copy(alpha = blinkAlpha),
                        radius = coinRadiusPx * 0.68f,
                        center = Offset(npScreenX, coinCenterY)
                    )
                }
            }

            // Vẽ Base (Cọc Triệu Hồi)
            if (isBasePlaced && (!isBaseDestroyed || baseDestroyElapsedSec < BASE_DESTROY_DURATION_SEC)) {
                val bScreenX = (baseWorldX - cameraWorldX) * scale
                if (bScreenX > -420f * cameraZoom && bScreenX < size.width + 420f * cameraZoom) {
                    val riseEase = 1f - (1f - baseRiseProgress.coerceIn(0f, 1f)).pow(3f)
                    val destroyP = (baseDestroyElapsedSec / BASE_DESTROY_DURATION_SEC).coerceIn(0f, 1f)

                    val tBmp = baseTowerBitmap
                    val towerH = 252f * scale
                    val towerW = if (tBmp != null && tBmp.width > 0 && tBmp.height > 0) {
                        towerH * (tBmp.width.toFloat() / tBmp.height.toFloat())
                    } else {
                        136f * scale
                    }

                    val sinkOffset = if (isBaseDestroyed) {
                        destroyP * towerH * 0.88f
                    } else {
                        towerH * (1f - riseEase)
                    }
                    val shakeX = if (isBaseDestroyed && destroyP < 0.72f) {
                        sin(destroyP * 52f) * 7f * scale
                    } else if (baseHitFlashFrames > 0f) {
                        sin(baseHitFlashFrames * 2.4f) * 4f * scale
                    } else {
                        0f
                    }
                    val towerAlpha = if (isBaseDestroyed) {
                        (1f - ((destroyP - 0.55f) / 0.45f).coerceIn(0f, 1f))
                    } else {
                        1f
                    }

                    drawOval(
                        color = Color.Black.copy(alpha = 0.36f * riseEase * towerAlpha),
                        topLeft = Offset(bScreenX - towerW * 0.48f, gY - 6f * scale),
                        size = Size(towerW * 0.96f, 13f * scale)
                    )

                    clipRect(
                        left = 0f,
                        top = 0f,
                        right = size.width,
                        bottom = gY + 5f * scale
                    ) {
                        val drawLeft = bScreenX - towerW * 0.5f + shakeX
                        val drawTop = gY - towerH + sinkOffset

                        if (tBmp != null && tBmp.width > 0 && tBmp.height > 0) {
                            drawImage(
                                image = tBmp,
                                srcOffset = IntOffset.Zero,
                                srcSize = IntSize(tBmp.width, tBmp.height),
                                dstOffset = IntOffset(drawLeft.roundToInt(), drawTop.roundToInt()),
                                dstSize = IntSize(towerW.roundToInt().coerceAtLeast(16), towerH.roundToInt().coerceAtLeast(16)),
                                alpha = towerAlpha
                            )
                        } else {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color(0xFF8D5524), Color(0xFF5C3310))
                                ),
                                topLeft = Offset(drawLeft + towerW * 0.22f, drawTop + towerH * 0.16f),
                                size = Size(towerW * 0.56f, towerH * 0.84f),
                                alpha = towerAlpha
                            )
                            drawRect(
                                color = Color(0xFFFFB703),
                                topLeft = Offset(drawLeft + towerW * 0.14f, drawTop + towerH * 0.08f),
                                size = Size(towerW * 0.72f, towerH * 0.14f),
                                alpha = towerAlpha
                            )
                        }
                    }

                    if (isBaseDestroyed) {
                        drawIntoCanvas { composeCanvas ->
                            val native = composeCanvas.nativeCanvas
                            val smokeAlpha = (sin(destroyP * Math.PI).toFloat() * 195f).toInt().coerceIn(0, 200)
                            vaporSmokePaint.alpha = smokeAlpha
                            val riseY = destroyP * 54f * scale
                            val puffR = (18f + destroyP * 24f) * scale
                            native.drawCircle(bScreenX - 28f * scale, gY - 28f * scale - riseY, puffR * 0.9f, vaporSmokePaint)
                            native.drawCircle(bScreenX + 26f * scale, gY - 36f * scale - riseY * 1.1f, puffR * 0.85f, vaporSmokePaint)
                            native.drawCircle(bScreenX, gY - 52f * scale - riseY * 1.25f, puffR * 1.15f, vaporSmokePaint)
                        }
                    } else if (riseEase > 0.65f) {
                        val barW = 92f * scale
                        val barH = 8f * scale
                        val headY = gY - towerH - 16f * scale
                        val hpFrac = (baseCurrentHp.toFloat() / StoryPlayerPrefs.BASE_MAX_HP.toFloat()).coerceIn(0f, 1f)
                        val barColor = when {
                            hpFrac > 0.5f -> Color(0xFFFFC107)
                            hpFrac > 0.25f -> Color(0xFFFF7043)
                            else -> Color(0xFFFF1744)
                        }
                        drawRect(
                            color = Color(0xDD140C06),
                            topLeft = Offset(bScreenX - barW * 0.5f - 2f, headY - 2f),
                            size = Size(barW + 4f, barH + 4f)
                        )
                        drawRect(
                            color = barColor,
                            topLeft = Offset(bScreenX - barW * 0.5f, headY),
                            size = Size(barW * hpFrac, barH)
                        )
                    }
                }
            }

            if (baseDustElapsedSec < BASE_DUST_DURATION_SEC) {
                val dScreenX = (baseDustWorldX - cameraWorldX) * scale
                val p = (baseDustElapsedSec / BASE_DUST_DURATION_SEC).coerceIn(0f, 1f)
                val easeOut = 1f - (1f - p).pow(2.2f)
                val dustAlpha = ((1f - p).pow(1.3f) * 225f).toInt().coerceIn(0, 230)

                drawIntoCanvas { composeCanvas ->
                    val native = composeCanvas.nativeCanvas
                    dustCloudPaint.alpha = dustAlpha
                    for (k in 0 until 10) {
                        val side = if (k % 2 == 0) -1f else 1f
                        val tier = (k / 2) + 1
                        val spreadX = side * (16f + tier * 17f) * easeOut * scale
                        val liftY = (6f + (k % 3) * 10f) * easeOut * scale
                        val radius = ((14f - tier * 1.4f) + easeOut * 11f).coerceAtLeast(6f) * scale
                        native.drawCircle(dScreenX + spreadX, gY - liftY, radius, dustCloudPaint)
                    }
                }
            }

            for (dust in creatorEnemyDusts) {
                val dScreenX = (dust.worldX - cameraWorldX) * scale
                if (dScreenX < -240f || dScreenX > size.width + 240f) continue
                val p = (dust.elapsedSec / BASE_DUST_DURATION_SEC).coerceIn(0f, 1f)
                val easeOut = 1f - (1f - p).pow(2.2f)
                val dustAlpha = ((1f - p).pow(1.3f) * 225f).toInt().coerceIn(0, 230)

                drawIntoCanvas { composeCanvas ->
                    val native = composeCanvas.nativeCanvas
                    dustCloudPaint.alpha = dustAlpha
                    for (k in 0 until 10) {
                        val side = if (k % 2 == 0) -1f else 1f
                        val tier = (k / 2) + 1
                        val spreadX = side * (16f + tier * 17f) * easeOut * scale
                        val liftY = (6f + (k % 3) * 10f) * easeOut * scale
                        val radius = ((14f - tier * 1.4f) + easeOut * 11f).coerceAtLeast(6f) * scale
                        native.drawCircle(dScreenX + spreadX, gY - liftY, radius, dustCloudPaint)
                    }
                }
            }

            // Vẽ Nina (Unit 089 Form 2) hướng dẫn
            val gBundle = guide089Bundle
            val gMetrics = guide089Metrics
            if (tutorialState.guideVisible && gBundle != null && gMetrics != null) {
                val gWorldX = guideAllyState.worldX
                val gScreenX = (gWorldX - cameraWorldX) * scale
                if (gScreenX > -320f && gScreenX < size.width + 320f) {
                    val gCombatState = guideAllyState.combatState
                    val gAnim = resolveBundleAnimation(gBundle, gCombatState)
                    val totalF = (gAnim?.totalFrames ?: 1).coerceAtLeast(1)
                    val rawFrame = guideAllyState.animFrame
                    val renderFrame = rawFrame % totalF
                    val gFlipRight = guideAllyState.facingRight
                    val gOriginX = if (gFlipRight) {
                        gScreenX + gMetrics.anchorOffsetX * spriteScale
                    } else {
                        gScreenX - gMetrics.anchorOffsetX * spriteScale
                    }
                    val gOriginY = gY - gMetrics.bodyBounds.bottom * spriteScale

                    drawIntoCanvas { composeCanvas ->
                        UnitAnimRenderer.drawUnitFrame(
                            canvas = composeCanvas.nativeCanvas,
                            bundle = gBundle,
                            anim = gAnim,
                            frame = renderFrame,
                            originX = gOriginX,
                            originY = gOriginY,
                            renderScale = spriteScale,
                            flipHorizontal = gFlipRight,
                            paint = unitPaint
                        )
                    }
                }
            }

            // Vẽ các Normal Cat đồng minh theo đúng Form hiện tại
            for (unit in summonedUnits) {
                val formKey = unit.stats.unitId to unit.stats.formIndex
                val fallbackKey = unit.stats.unitId to 0
                val uBundle = normalCatBundlesByForm[formKey] ?: normalCatBundlesByForm[fallbackKey] ?: continue
                val uMetrics = normalCatMetricsByForm[formKey] ?: normalCatMetricsByForm[fallbackKey] ?: continue
                val uScreenX = (unit.worldX - cameraWorldX) * scale
                if (uScreenX < -280f * cameraZoom || uScreenX > size.width + 280f * cameraZoom) continue

                val uAnim = resolveBundleAnimation(uBundle, unit.state)
                val totalF = (uAnim?.totalFrames ?: 1).coerceAtLeast(1)
                val renderFrame = if (unit.state == UnitCombatState.ATTACK) {
                    unit.animFrame.coerceIn(0f, (totalF - 0.01f).coerceAtLeast(0f))
                } else {
                    unit.animFrame % totalF
                }

                val kbJumpY = if (unit.state == UnitCombatState.KNOCKBACK) {
                    val p = (1f - (unit.knockbackTimerFrames / KNOCKBACK_DURATION_FRAMES)).coerceIn(0f, 1f)
                    sin(p * Math.PI).toFloat() * 34f * scale
                } else {
                    0f
                }

                val flipRight = unit.facingRight
                val uOriginX = if (flipRight) {
                    uScreenX + uMetrics.anchorOffsetX * spriteScale
                } else {
                    uScreenX - uMetrics.anchorOffsetX * spriteScale
                }
                val uOriginY = gY - uMetrics.bodyBounds.bottom * spriteScale - kbJumpY

                drawIntoCanvas { composeCanvas ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = composeCanvas.nativeCanvas,
                        bundle = uBundle,
                        anim = uAnim,
                        frame = renderFrame,
                        originX = uOriginX,
                        originY = uOriginY,
                        renderScale = spriteScale,
                        flipHorizontal = flipRight,
                        paint = if (unit.hitFlashFrames > 0f) flashPaint else unitPaint
                    )
                }
            }

            // Vẽ Đội trưởng (Bahamut)
            val bBundle = captainBundle
            val bMetrics = captainMetrics
            if (bBundle != null && bMetrics != null) {
                val pScreenX = (playerWorldX - cameraWorldX) * scale
                val activeAnim = resolveBundleAnimation(bBundle, playerState)
                val totalF = (activeAnim?.totalFrames ?: 1).coerceAtLeast(1)
                val renderFrame = if (playerState == UnitCombatState.ATTACK) {
                    currentAnimFrame.coerceIn(0f, (totalF - 0.01f).coerceAtLeast(0f))
                } else {
                    currentAnimFrame % totalF
                }

                val kbJumpY = when (playerState) {
                    UnitCombatState.KNOCKBACK -> {
                        val p = (1f - (playerKbTimerFrames / KNOCKBACK_DURATION_FRAMES)).coerceIn(0f, 1f)
                        sin(p * Math.PI).toFloat() * 44f * scale
                    }
                    UnitCombatState.DYING -> {
                        if (!playerKoReachedEdge) 34f * scale else 0f
                    }
                    else -> 0f
                }

                val flipHorizontal = animatedFacingSign >= 0f
                val originX = if (flipHorizontal) {
                    pScreenX + bMetrics.anchorOffsetX * spriteScale
                } else {
                    pScreenX - bMetrics.anchorOffsetX * spriteScale
                }
                val originY = gY - bMetrics.bodyBounds.bottom * spriteScale - kbJumpY

                drawIntoCanvas { composeCanvas ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = composeCanvas.nativeCanvas,
                        bundle = bBundle,
                        anim = activeAnim,
                        frame = renderFrame,
                        originX = originX,
                        originY = originY,
                        renderScale = spriteScale,
                        flipHorizontal = flipHorizontal,
                        paint = if (playerHitFlashFrames > 0f) flashPaint else unitPaint
                    )
                }

                if (skillState.isBuffActive && playerHp > 0) {
                    val effectAnchorY = gY - (bMetrics.bodyBounds.height() * 0.52f * spriteScale) - kbJumpY
                    drawBahamutSkillEffectArrows(
                        centerX = pScreenX,
                        centerY = effectAnchorY,
                        scale = scale,
                        isDamageBuff = skillState.activeBalance > 0f,
                        timeSec = elapsedVisualSec
                    )
                }
            }

            // Vẽ Boss, Quái & Assassin Bear
            for (enemy in activeEnemies) {
                val eBundle = enemyBundles[enemy.stats.unitId] ?: continue
                val eMetrics = enemyMetricsMap[enemy.stats.unitId] ?: continue
                val eScreenX = (enemy.worldX - cameraWorldX) * scale
                if (eScreenX < -420f * cameraZoom || eScreenX > size.width + 420f * cameraZoom) continue

                val enemyScale = when {
                    enemy.isSuddenDeathAssassin -> spriteScale * 1.18f
                    enemy.isBoss -> spriteScale * 1.12f
                    else -> spriteScale
                }
                val enemyFlipLeft = true

                if (enemy.state == UnitCombatState.DYING) {
                    val kbPoseAnim = eBundle.animations[AnimType.KNOCKBACK]
                        ?: eBundle.animations[AnimType.IDLE]
                        ?: eBundle.animations[AnimType.WALK]
                        ?: eBundle.animations.values.firstOrNull()

                    val t = enemy.dyingElapsedSec.coerceIn(0f, ENEMY_DYING_DURATION_SEC)
                    val bounceHeight = computeSmoothDyingBouncePx(t, scale)

                    val fadeProgress = ((t - 1.25f) / 0.75f).coerceIn(0f, 1f)
                    val smoothFade = fadeProgress * fadeProgress * (3f - 2f * fadeProgress)
                    val alphaInt = ((1f - smoothFade) * 255f).toInt().coerceIn(0, 255)
                    dyingPaint.alpha = alphaInt

                    val eOriginX = eScreenX + eMetrics.anchorOffsetX * enemyScale
                    val eOriginY = gY - eMetrics.bodyBounds.bottom * enemyScale - bounceHeight
                    val bodyHalfH = (eMetrics.bodyBounds.height() * 0.45f * enemyScale).coerceAtLeast(16f)
                    val centerY = gY - bodyHalfH - bounceHeight

                    drawIntoCanvas { composeCanvas ->
                        val native = composeCanvas.nativeCanvas
                        UnitAnimRenderer.drawUnitFrame(
                            canvas = native,
                            bundle = eBundle,
                            anim = kbPoseAnim,
                            frame = 0f,
                            originX = eOriginX,
                            originY = eOriginY,
                            renderScale = enemyScale,
                            flipHorizontal = enemyFlipLeft,
                            paint = dyingPaint
                        )

                        val vaporProgress = ((t - 1.42f) / 0.58f).coerceIn(0f, 1f)
                        if (vaporProgress > 0.02f) {
                            val smokeAlpha = (sin(vaporProgress * Math.PI).toFloat() * 185f)
                                .toInt()
                                .coerceIn(0, 190)
                            vaporSmokePaint.alpha = smokeAlpha
                            val riseY = vaporProgress * 36f * scale
                            val puffR = (10f + vaporProgress * 12f) * scale
                            native.drawCircle(eScreenX - 14f * scale, centerY - riseY, puffR * 0.85f, vaporSmokePaint)
                            native.drawCircle(eScreenX + 12f * scale, centerY - riseY * 1.15f, puffR * 0.75f, vaporSmokePaint)
                            native.drawCircle(eScreenX, centerY - riseY * 1.32f - 6f * scale, puffR, vaporSmokePaint)
                        }
                    }
                    continue
                }

                val eAnim = resolveBundleAnimation(eBundle, enemy.state)
                val totalF = (eAnim?.totalFrames ?: 1).coerceAtLeast(1)
                val renderFrame = if (enemy.state == UnitCombatState.ATTACK) {
                    enemy.animFrame.coerceIn(0f, (totalF - 0.01f).coerceAtLeast(0f))
                } else {
                    enemy.animFrame % totalF
                }

                val kbJumpY = if (enemy.state == UnitCombatState.KNOCKBACK) {
                    val p = (1f - (enemy.knockbackTimerFrames / KNOCKBACK_DURATION_FRAMES)).coerceIn(0f, 1f)
                    sin(p * Math.PI).toFloat() * 38f * scale
                } else {
                    0f
                }

                val riseProgress = enemy.spawnRiseProgress.coerceIn(0f, 1f)
                val riseEase = 1f - (1f - riseProgress).pow(3f)
                val riseSinkPx = if (riseProgress < 1f) {
                    (eMetrics.bodyBounds.height().coerceAtLeast(60f) * enemyScale + 20f * scale) * (1f - riseEase)
                } else {
                    0f
                }
                val eOriginX = eScreenX + eMetrics.anchorOffsetX * enemyScale
                val eOriginY = gY - eMetrics.bodyBounds.bottom * enemyScale - kbJumpY + riseSinkPx

                if (riseProgress < 1f) {
                    clipRect(
                        left = 0f,
                        top = 0f,
                        right = size.width,
                        bottom = gY + 5f * scale
                    ) {
                        drawIntoCanvas { composeCanvas ->
                            UnitAnimRenderer.drawUnitFrame(
                                canvas = composeCanvas.nativeCanvas,
                                bundle = eBundle,
                                anim = eAnim,
                                frame = renderFrame,
                                originX = eOriginX,
                                originY = eOriginY,
                                renderScale = enemyScale,
                                flipHorizontal = enemyFlipLeft,
                                paint = if (enemy.hitFlashFrames > 0f) flashPaint else unitPaint
                            )
                        }
                    }
                } else {
                    drawIntoCanvas { composeCanvas ->
                        UnitAnimRenderer.drawUnitFrame(
                            canvas = composeCanvas.nativeCanvas,
                            bundle = eBundle,
                            anim = eAnim,
                            frame = renderFrame,
                            originX = eOriginX,
                            originY = eOriginY,
                            renderScale = enemyScale,
                            flipHorizontal = enemyFlipLeft,
                            paint = if (enemy.hitFlashFrames > 0f) flashPaint else unitPaint
                        )
                    }
                }
            }

            // Lớp phủ đặt Base
            if (isBasePlacementMode && outcome == BattleOutcome.ONGOING) {
                drawRect(
                    color = Color.Black.copy(alpha = 0.42f),
                    size = size
                )

                val zoneLeftPx = (minBaseZoneWorldX - cameraWorldX) * scale
                val zoneRightPx = (maxBaseZoneWorldX - cameraWorldX) * scale
                val clampedLeft = zoneLeftPx.coerceIn(0f, size.width)
                val clampedRight = zoneRightPx.coerceIn(0f, size.width)

                if (clampedRight > clampedLeft) {
                    val glowPulse = 0.68f + 0.32f * sin(elapsedVisualSec * 6.5f)
                    val zoneW = clampedRight - clampedLeft

                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.55f to Color(0xFFFFD600).copy(alpha = 0.14f * glowPulse),
                            1.0f to Color(0xFFFFEA00).copy(alpha = 0.48f * glowPulse)
                        ),
                        topLeft = Offset(clampedLeft, gY - 120f * scale),
                        size = Size(zoneW, 120f * scale)
                    )

                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color(0xFFFFF59D).copy(alpha = 0.90f * glowPulse),
                            0.35f to Color(0xFFFFD600).copy(alpha = 0.72f * glowPulse),
                            1.0f to Color(0xFFFF9100).copy(alpha = 0.25f)
                        ),
                        topLeft = Offset(clampedLeft, gY - 10f * scale),
                        size = Size(zoneW, 38f * scale)
                    )

                    drawLine(
                        color = Color(0xFFFFFF8D).copy(alpha = 0.95f),
                        start = Offset(clampedLeft, gY - 4f * scale),
                        end = Offset(clampedRight, gY - 4f * scale),
                        strokeWidth = 4.dp.toPx()
                    )

                    if (zoneLeftPx in 0f..size.width) {
                        drawLine(
                            color = Color(0xFFFFEA00).copy(alpha = 0.85f),
                            start = Offset(zoneLeftPx, gY - 76f * scale),
                            end = Offset(zoneLeftPx, gY + 26f * scale),
                            strokeWidth = 3.dp.toPx()
                        )
                    }
                    if (zoneRightPx in 0f..size.width) {
                        drawLine(
                            color = Color(0xFFFFEA00).copy(alpha = 0.85f),
                            start = Offset(zoneRightPx, gY - 76f * scale),
                            end = Offset(zoneRightPx, gY + 26f * scale),
                            strokeWidth = 3.dp.toPx()
                        )
                    }
                }

                if (isHoldingBaseDrop) {
                    val targetScreenX = (basePreviewWorldX - cameraWorldX) * scale
                    val blinkPhase = 0.5f + 0.5f * sin(elapsedVisualSec * 16f)
                    val bounceOffsetY = sin(elapsedVisualSec * 12f) * 6.dp.toPx()

                    val fillCol = if (blinkPhase >= 0.5f) Color(0xFFFF1744) else Color(0xFFFFD600)
                    val rimCol = if (blinkPhase >= 0.5f) Color(0xFFFFD600) else Color(0xFFFF1744)

                    val tipY = gY - 10.dp.toPx() + bounceOffsetY
                    val arrowW = 42.dp.toPx()
                    val arrowH = 48.dp.toPx()
                    val arrowTopY = tipY - arrowH

                    val arrowPath = Path().apply {
                        moveTo(targetScreenX - arrowW * 0.24f, arrowTopY)
                        lineTo(targetScreenX + arrowW * 0.24f, arrowTopY)
                        lineTo(targetScreenX + arrowW * 0.24f, arrowTopY + arrowH * 0.52f)
                        lineTo(targetScreenX + arrowW * 0.50f, arrowTopY + arrowH * 0.52f)
                        lineTo(targetScreenX, tipY)
                        lineTo(targetScreenX - arrowW * 0.50f, arrowTopY + arrowH * 0.52f)
                        lineTo(targetScreenX - arrowW * 0.24f, arrowTopY + arrowH * 0.52f)
                        close()
                    }

                    drawOval(
                        color = fillCol.copy(alpha = 0.65f),
                        topLeft = Offset(targetScreenX - 34.dp.toPx(), gY - 9.dp.toPx()),
                        size = Size(68.dp.toPx(), 18.dp.toPx())
                    )

                    drawPath(
                        path = arrowPath,
                        color = TbcPalette.Ink,
                        style = Stroke(width = 6.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
                    )
                    drawPath(
                        path = arrowPath,
                        color = fillCol
                    )
                    drawPath(
                        path = arrowPath,
                        color = rimCol,
                        style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round)
                    )

                    drawIntoCanvas { composeCanvas ->
                        val native = composeCanvas.nativeCanvas
                        val labelY = arrowTopY - 10.dp.toPx()
                        placeLabelOutlinePaint.textSize = 20.sp.toPx()
                        placeLabelOutlinePaint.strokeWidth = 4.5.dp.toPx()

                        placeLabelPaint.textSize = 20.sp.toPx()
                        placeLabelPaint.color = if (blinkPhase >= 0.5f) {
                            android.graphics.Color.rgb(255, 234, 0)
                        } else {
                            android.graphics.Color.rgb(255, 82, 82)
                        }

                        native.drawText("Đặt", targetScreenX, labelY, placeLabelOutlinePaint)
                        native.drawText("Đặt", targetScreenX, labelY, placeLabelPaint)
                    }
                }
            }

            if (floatingTexts.isNotEmpty()) {
                drawIntoCanvas { composeCanvas ->
                    val native = composeCanvas.nativeCanvas
                    for (ft in floatingTexts) {
                        val sx = (ft.worldX - cameraWorldX) * scale
                        val sy = gY + ft.offsetY * scale
                        val alphaRatio = (1f - (ft.ageSec / ft.durationSec)).coerceIn(0f, 1f)
                        val alphaInt = (alphaRatio * 255f).toInt().coerceIn(0, 255)

                        damageOutlinePaint.textSize = (14f * cameraZoom).sp.toPx()
                        damageOutlinePaint.strokeWidth = 3.2.dp.toPx()
                        damageOutlinePaint.alpha = alphaInt

                        damageTextPaint.textSize = (14f * cameraZoom).sp.toPx()
                        damageTextPaint.color = ft.colorArgb
                        damageTextPaint.alpha = alphaInt

                        native.drawText(ft.text, sx, sy, damageOutlinePaint)
                        native.drawText(ft.text, sx, sy, damageTextPaint)
                    }
                }
            }
        }

        if (outcome == BattleOutcome.PLAYER_DYING_CINEMATIC && playerKoDarkenProgress > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF140A04).copy(alpha = 0.88f * playerKoDarkenProgress))
            )
        }

        AnimatedVisibility(
            visible = isBasePlacementMode && outcome == BattleOutcome.ONGOING && !isPaused,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 74.dp)
        ) {
            TbcOutlinedText(
                text = "NHẤN GIỮ VÀO VÙNG MẶT ĐẤT SÁNG ĐỂ ĐẶT BASE • THẢ TAY ĐỂ DỰNG",
                fontSize = 12.sp,
                fillColor = Color(0xFFFFEA00),
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.8.dp
            )
        }

        AnimatedVisibility(
            visible = showTutorialCostOnly,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 14.dp)
        ) {
            TbcOutlinedText(
                text = "$currentCostInt / $MAX_WALLET_COST",
                fontSize = 18.sp,
                fillColor = Color(0xFFFFEA00),
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 3.dp,
                textAlign = TextAlign.Start
            )
        }

        // 2. HUD góc trên
        AnimatedVisibility(
            visible = showTopHud,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(260)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            StoryBattleTopHud(
                resolvedPlayerName = resolvedPlayerName,
                captainHeroIcon = captainHeroIcon,
                playerHp = playerHp,
                playerEffectiveMaxHp = playerEffectiveMaxHp,
                isHpBuffed = skillState.activeHpMultiplier > 1f,
                leftSupportHeroStats = null,
                supportHp = 0,
                currentCostInt = currentCostInt,
                currentMatchNp = currentMatchNp,
                npIcon = skillAssets?.npIconBitmap,
                remainingMatchTimeSec = remainingMatchTimeSec,
                bossName = if (isCreatorMode) "TỰ DO" else stageRoster.bossStats.displayName,
                bossCurrentHp = if (isCreatorMode) 0 else bossCurrentHp,
                bossMaxHp = if (isCreatorMode) 1 else bossMaxHp,
                bossIcon = if (isCreatorMode) null else bossIcon,
                isCreatorMode = isCreatorMode,
                isCustomMenuOpen = isCreatorCustomMenuOpen,
                onCustomClick = {
                    storyAudio.playStoryTapSfx()
                    touchMoveDirection = 0
                    isBasePlacementMode = false
                    isHoldingBaseDrop = false
                    isRedBookOverlayOpen = false
                    skillState = skillState.copy(isOverlayOpen = false)
                    isCreatorPlacementMode = false
                    pendingCreatorSpawnConfig = null
                    isCreatorCustomMenuOpen = !isCreatorCustomMenuOpen
                },
                onPauseClick = {
                    storyAudio.playStoryTapSfx()
                    touchMoveDirection = 0
                    isPaused = !isPaused
                }
            )
        }

        // Đếm ngược 30 giây cuối & cảnh báo "IT IS HERE!" lúc 00:00
        StoryTimeoutSuddenDeathOverlay(
            remainingMatchTimeSec = remainingMatchTimeSec,
            isActiveBattle = outcome == BattleOutcome.ONGOING && !isPaused,
            isCreatorMode = isCreatorMode
        )

        // Cảnh báo Boss ở pha thực chiến cuối Tutorial
        StoryBossWarningOverlay(
            visible = showBossIntroBanner && outcome == BattleOutcome.ONGOING && !isPaused && !isBasePlacementMode,
            bossName = stageRoster.bossStats.displayName,
            isMuted = isMuted
        )

        // Nút Base bên phải giữa màn hình
        AnimatedVisibility(
            visible = showMiddleRightBaseButton && !isTimeoutSuddenDeathTriggered,
            enter = fadeIn(tween(240)) + scaleIn(initialScale = 0.88f),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (tutorialState.showBaseButtonArrow && !isBasePlacementMode) {
                    TutorialRightPointerBadge(label = "CHẠM ĐỂ ĐẶT!")
                }

                NakedBaseActionButton(
                    iconBitmap = baseIconBitmap,
                    isPlaced = isBasePlaced,
                    isPlacementMode = isBasePlacementMode,
                    isDestroyed = isBaseDestroyed || baseCurrentHp <= 0,
                    cooldownRemainingSec = baseCooldownRemainingSec,
                    onClick = { handleBaseIconPressed() }
                )
            }
        }

        // 3. Hàng dưới cùng: [Sách Xanh Lam] + [5 Slot Mèo Ở Giữa] + [Sách Đỏ]
        AnimatedVisibility(
            visible = showBottomBar && !isTimeoutSuddenDeathTriggered,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(260)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (tutorialState.showBlueBook) {
                    NakedBlueBookSlot(
                        bookBitmap = skillAssets?.blueBookBitmap,
                        cooldownRemainingSec = skillState.cooldownRemainingSec,
                        isSkillBuffActive = skillState.isBuffActive,
                        onOpenSkillOverlay = {
                            if (outcome == BattleOutcome.ONGOING &&
                                !isPaused &&
                                !isBasePlacementMode &&
                                !skillState.isCoolingDown &&
                                !isRedBookOverlayOpen
                            ) {
                                touchMoveDirection = 0
                                combatSfx.playSkillOpenSfx { storyAudio.playStoryTapSfx() }
                                skillState = skillState.copy(
                                    isOverlayOpen = true,
                                    overlayRemainingSec = SKILL_SELECT_WINDOW_SEC,
                                    draftBalance = 0f
                                )
                            }
                        },
                        onLockedTap = {
                            if (outcome == BattleOutcome.ONGOING && !isPaused) {
                                combatSfx.playCooldownLockedSfx()
                            }
                        }
                    )
                }

                if (tutorialState.showBottomCatSlots) {
                    normalCatSlots.forEach { baseCatStats ->
                        val currentLv = (catBattleLevels[baseCatStats.unitId] ?: 1).coerceIn(1, MAX_BATTLE_CAT_LEVEL)
                        val leveledStats = baseCatStats.atBattleLevel(currentLv)
                        val rawRemainingSec = cooldownRemainingMap[leveledStats.unitId] ?: 0f

                        val isTutorialLockedSlot = tutorialState.areAllSlotsDeadLocked ||
                            (tutorialState.isOnlySlot3Summonable && leveledStats.unitId != 2)

                        val effectiveRemainingSec = if (isTutorialLockedSlot) {
                            maxOf(rawRemainingSec, 99f)
                        } else {
                            rawRemainingSec
                        }
                        val canAfford = !isTutorialLockedSlot &&
                            canSummonFromBase &&
                            currentCostInt >= leveledStats.summonCost

                        val currentSlotIcon = normalCatIconsByForm[leveledStats.unitId to leveledStats.formIndex]
                            ?: normalCatIconsByForm[leveledStats.unitId to 0]

                        Box {
                            NormalCatSummonSlot(
                                stats = leveledStats,
                                icon = currentSlotIcon,
                                remainingCooldownSec = effectiveRemainingSec,
                                canAfford = canAfford,
                                onLockedTap = {
                                    if (outcome == BattleOutcome.ONGOING && !isPaused) {
                                        combatSfx.playCooldownLockedSfx()
                                        if (!isTutorialLockedSlot && !canSummonFromBase) {
                                            floatingTexts.add(
                                                FloatingCombatText(
                                                    id = nextInstanceId++,
                                                    text = if (isBaseDestroyed || baseCurrentHp <= 0) {
                                                        "BASE ĐÃ BỊ PHÁ HỦY!"
                                                    } else {
                                                        "HÃY ĐẶT BASE TRƯỚC!"
                                                    },
                                                    worldX = playerWorldX,
                                                    offsetY = -124f,
                                                    colorArgb = android.graphics.Color.rgb(255, 196, 64)
                                                )
                                            )
                                        }
                                    }
                                },
                                onSummon = {
                                    if (outcome == BattleOutcome.ONGOING &&
                                        !isPaused &&
                                        !anyBookOverlayOpen &&
                                        !isBasePlacementMode &&
                                        !isTutorialLockedSlot &&
                                        canSummonFromBase &&
                                        rawRemainingSec <= 0f &&
                                        currentWalletCostFloat >= leveledStats.summonCost
                                    ) {
                                        currentWalletCostFloat = (currentWalletCostFloat - leveledStats.summonCost)
                                            .coerceAtLeast(0f)
                                        cooldownRemainingMap[leveledStats.unitId] = leveledStats.cooldownSeconds
                                        combatSfx.playUnitBuySfx {
                                            storyAudio.playSummonSfx()
                                        }
                                        val allySpawnX = baseWorldX.coerceIn(WORLD_MIN_X, WORLD_MAX_X)
                                        summonedUnits.add(
                                            SummonedStoryUnit(
                                                instanceId = nextInstanceId++,
                                                stats = leveledStats,
                                                worldX = allySpawnX,
                                                currentHp = leveledStats.maxHp,
                                                remainingKbs = leveledStats.knockbacks,
                                                state = UnitCombatState.WALK,
                                                animFrame = 0f,
                                                facingRight = true
                                            )
                                        )

                                        if (tutorialState.step == TutorialStep.STEP_3_SUMMON_AXE_CAT) {
                                            tutorialStationaryEnemyIds.clear()
                                            tutorialState = tutorialState.copy(
                                                step = TutorialStep.STEP_3_FIGHT_3_DOGES,
                                                stepTimerSec = 0f
                                            )
                                        }
                                    } else if (outcome == BattleOutcome.ONGOING &&
                                        !isPaused &&
                                        !anyBookOverlayOpen &&
                                        !isTutorialLockedSlot &&
                                        !canSummonFromBase
                                    ) {
                                        combatSfx.playCooldownLockedSfx()
                                        floatingTexts.add(
                                            FloatingCombatText(
                                                id = nextInstanceId++,
                                                text = if (isBaseDestroyed || baseCurrentHp <= 0) {
                                                    "BASE ĐÃ BỊ PHÁ HỦY!"
                                                } else {
                                                    "HÃY ĐẶT BASE TRƯỚC!"
                                                },
                                                worldX = playerWorldX,
                                                offsetY = -124f,
                                                colorArgb = android.graphics.Color.rgb(255, 196, 64)
                                            )
                                        )
                                    }
                                }
                            )

                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(start = 3.dp, top = 2.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xCC1B1008))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                val formBadgeColor = when {
                                    currentLv >= MAX_BATTLE_CAT_LEVEL -> Color(0xFFFFEA00)
                                    leveledStats.formIndex >= 3 -> Color(0xFFFF80AB)
                                    leveledStats.formIndex == 2 -> Color(0xFF00E5FF)
                                    leveledStats.formIndex == 1 -> Color(0xFFFFD54F)
                                    else -> Color(0xFF80D8FF)
                                }
                                TbcOutlinedText(
                                    text = "Lv.$currentLv F${leveledStats.formIndex + 1}",
                                    fontSize = 8.sp,
                                    fillColor = formBadgeColor,
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 1.8.dp
                                )
                            }

                            if (tutorialState.showSlot3Arrow && leveledStats.unitId == 2) {
                                TutorialBounceArrowBadge(
                                    label = "GỌI MÈO RÌU!",
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .offset(y = (-64).dp)
                                )
                            }
                        }
                    }
                }

                if (tutorialState.showRedBook) {
                    Box {
                        NakedRedBookSlot(
                            bookBitmap = skillAssets?.redBookBitmap,
                            cooldownRemainingSec = redBookCooldownRemainingSec,
                            isOverlayOpen = isRedBookOverlayOpen,
                            onOpenUpgradeOverlay = {
                                if (outcome == BattleOutcome.ONGOING &&
                                    !isPaused &&
                                    !isBasePlacementMode &&
                                    redBookCooldownRemainingSec <= 0f &&
                                    !skillState.isOverlayOpen
                                ) {
                                    touchMoveDirection = 0
                                    combatSfx.playSkillOpenSfx { storyAudio.playStoryTapSfx() }
                                    isRedBookOverlayOpen = true
                                    if (tutorialState.step == TutorialStep.STEP_4_CLICK_RED_BOOK) {
                                        tutorialState = tutorialState.copy(
                                            step = TutorialStep.STEP_4_UPGRADE_IN_RED_BOOK,
                                            stepTimerSec = 0f
                                        )
                                    }
                                }
                            },
                            onLockedTap = {
                                if (outcome == BattleOutcome.ONGOING && !isPaused) {
                                    combatSfx.playCooldownLockedSfx()
                                }
                            }
                        )

                        if (tutorialState.showRedBookArrow) {
                            TutorialBounceArrowBadge(
                                label = "MỞ SÁCH ĐỎ!",
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .offset(y = (-64).dp)
                            )
                        }
                    }
                }
            }
        }

        // 4A. Lớp điều chỉnh Sách Xanh Lam
        if (skillState.isOverlayOpen && outcome == BattleOutcome.ONGOING && !isPaused) {
            SkillAdjustmentOverlay(
                remainingWindowSec = skillState.overlayRemainingSec,
                draftBalance = skillState.draftBalance,
                onBalanceChange = { newBalance ->
                    skillState = skillState.copy(draftBalance = newBalance)
                },
                onCancel = {
                    storyAudio.playStoryTapSfx()
                    skillState = skillState.copy(
                        isOverlayOpen = false,
                        overlayRemainingSec = 0f,
                        draftBalance = 0f
                    )
                },
                onConfirm = {
                    val chosen = skillState.draftBalance
                    if (abs(chosen) < 0.02f) {
                        storyAudio.playStoryTapSfx()
                        skillState = skillState.copy(
                            isOverlayOpen = false,
                            overlayRemainingSec = 0f,
                            draftBalance = 0f
                        )
                    } else {
                        combatSfx.playSkillApplySfx { storyAudio.playStoryTapSfx() }
                        if (chosen > 0f) {
                            val startHp = playerHp
                            val targetHp = (startHp * (1f - 0.50f * chosen)).roundToInt().coerceAtLeast(1)
                            val drainRate = ((startHp - targetHp).coerceAtLeast(0)) / SKILL_ACTIVE_DURATION_SEC
                            playerEffectiveMaxHp = captainHeroStats.maxHp
                            skillState = StorySkillRuntimeState(
                                isOverlayOpen = false,
                                overlayRemainingSec = 0f,
                                draftBalance = 0f,
                                activeBalance = chosen,
                                activeRemainingSec = SKILL_ACTIVE_DURATION_SEC,
                                cooldownRemainingSec = SKILL_COOLDOWN_DURATION_SEC,
                                hpDrainPerSec = drainRate,
                                hpDrainCarry = 0f,
                                activeHpMultiplier = 1f
                            )
                        } else {
                            val hpMult = 1f + 1.0f * (-chosen)
                            val boostedMax = (captainHeroStats.maxHp * hpMult).roundToInt()
                            playerEffectiveMaxHp = boostedMax
                            playerHp = (playerHp * hpMult).roundToInt().coerceIn(1, boostedMax)
                            skillState = StorySkillRuntimeState(
                                isOverlayOpen = false,
                                overlayRemainingSec = 0f,
                                draftBalance = 0f,
                                activeBalance = chosen,
                                activeRemainingSec = SKILL_ACTIVE_DURATION_SEC,
                                cooldownRemainingSec = SKILL_COOLDOWN_DURATION_SEC,
                                hpDrainPerSec = 0f,
                                hpDrainCarry = 0f,
                                activeHpMultiplier = hpMult
                            )
                        }
                    }
                }
            )
        }

        // 4B. Bảng nâng cấp Sách Đỏ (1 NP = +1 Level trong trận, tự đổi Form tại Lv.10 / Lv.30 / Lv.60)
        if (isRedBookOverlayOpen && outcome == BattleOutcome.ONGOING && !isPaused) {
            val activeFormIconsByCatId = remember(
                normalCatSlots,
                catBattleLevels.toMap(),
                normalCatIconsByForm.size
            ) {
                buildMap {
                    for (slot in normalCatSlots) {
                        val lv = (catBattleLevels[slot.unitId] ?: 1).coerceIn(1, MAX_BATTLE_CAT_LEVEL)
                        val formIdx = resolveFormIndexForBattleLevel(lv, slot.maxAvailableFormCount)
                        val bmp = normalCatIconsByForm[slot.unitId to formIdx]
                            ?: normalCatIconsByForm[slot.unitId to 0]
                        if (bmp != null) {
                            put(slot.unitId, bmp)
                        }
                    }
                }
            }

            RedBookUpgradeOverlay(
                baseCatSlots = normalCatSlots,
                catLevels = catBattleLevels,
                catIcons = activeFormIconsByCatId,
                npIcon = skillAssets?.npIconBitmap,
                currentNp = currentMatchNp,
                selectedStep = selectedNpStep,
                onSelectStep = { newStep ->
                    storyAudio.playStoryTapSfx()
                    selectedNpStep = newStep
                },
                onUpgradeCat = { catId, levelsToAdd ->
                    val oldLv = (catBattleLevels[catId] ?: 1).coerceIn(1, MAX_BATTLE_CAT_LEVEL)
                    val actualGain = minOf(levelsToAdd, MAX_BATTLE_CAT_LEVEL - oldLv, currentMatchNp)
                    if (actualGain > 0) {
                        val newLv = oldLv + actualGain
                        currentMatchNp -= actualGain
                        catBattleLevels[catId] = newLv
                        combatSfx.playSkillApplySfx { storyAudio.playStoryTapSfx() }

                        val baseSlot = normalCatSlots.firstOrNull { it.unitId == catId }
                        if (baseSlot != null) {
                            val oldStats = baseSlot.atBattleLevel(oldLv)
                            val upgradedStats = baseSlot.atBattleLevel(newLv)

                            // Đồng bộ các đồng minh cùng unitId đang có mặt trên sân sang Form & chỉ số mới
                            for (idx in summonedUnits.indices) {
                                val u = summonedUnits[idx]
                                if (u.stats.unitId == catId && u.state != UnitCombatState.DYING) {
                                    val hpRatio = (u.currentHp.toFloat() / u.stats.maxHp.coerceAtLeast(1).toFloat())
                                        .coerceIn(0.05f, 1f)
                                    val scaledHp = (upgradedStats.maxHp * hpRatio)
                                        .roundToInt()
                                        .coerceIn(1, upgradedStats.maxHp)
                                    summonedUnits[idx] = u.copy(
                                        stats = upgradedStats,
                                        currentHp = scaledHp,
                                        remainingKbs = u.remainingKbs.coerceAtMost(upgradedStats.knockbacks)
                                    )
                                }
                            }

                            if (upgradedStats.formIndex > oldStats.formIndex) {
                                floatingTexts.add(
                                    FloatingCombatText(
                                        id = nextInstanceId++,
                                        text = "FORM ${upgradedStats.formIndex + 1}: ${upgradedStats.displayName.uppercase(Locale.US)}!",
                                        worldX = playerWorldX,
                                        offsetY = -140f,
                                        colorArgb = android.graphics.Color.rgb(0, 229, 255)
                                    )
                                )
                            }
                        }

                        if (tutorialState.step == TutorialStep.STEP_4_UPGRADE_IN_RED_BOOK) {
                            isRedBookOverlayOpen = false
                            redBookCooldownRemainingSec = RED_BOOK_COOLDOWN_DURATION_SEC
                            tutorialState = tutorialState.copy(
                                step = TutorialStep.STEP_4_RED_BOOK_COOLDOWN_3S,
                                stepTimerSec = 0f
                            )
                        }
                    } else {
                        combatSfx.playCooldownLockedSfx()
                    }
                },
                onConfirmAndClose = {
                    val mustUpgradeFirst =
                        tutorialState.step == TutorialStep.STEP_4_UPGRADE_IN_RED_BOOK &&
                            catBattleLevels.values.all { it <= 1 }
                    if (!mustUpgradeFirst) {
                        storyAudio.playStoryTapSfx()
                        isRedBookOverlayOpen = false
                        redBookCooldownRemainingSec = RED_BOOK_COOLDOWN_DURATION_SEC
                    } else {
                        combatSfx.playCooldownLockedSfx()
                    }
                }
            )
        }

        // 5. Lớp phủ UI của Tutorial
        StoryTutorialOverlayLayer(
            state = tutorialState,
            username = resolvedPlayerName,
            guideIcon = guide089Form2Icon,
            onAdvanceChatTap = { handleAdvanceTutorialChat() },
            onAdvanceOutroTap = { handleAdvanceTutorialOutro() },
            onSkipTutorial = {
                if (tutorialState.isSkipButtonVisible) {
                    storyAudio.playStoryTapSfx()
                    enterTutorialRealBattle(skipped = true)
                }
            },
            onDoorClosedFinished = {
                storyAudio.resetAllTimeoutAudio()
                battleMusic.stopBattleBgm()
                battleMusic.stopOutcomeMusic()
                onExitToStoryMode()
            }
        )

        // 5b. Bảng chọn Custom Enemy (từ Đợt 1)
        if (isCreatorMode && isCreatorCustomMenuOpen && outcome == BattleOutcome.ONGOING && !isPaused) {
            CreatorEnemyPickerOverlay(
                enemyUnits = effectiveEnemies,
                iconLoader = iconLoader,
                animLoader = animLoader,
                initialConfig = lastCreatorSpawnConfig,
                onDismiss = {
                    storyAudio.playStoryTapSfx()
                    isCreatorCustomMenuOpen = false
                },
                onPlaceEnemy = { config ->
                    val normalized = config.normalized()
                    storyAudio.playStoryTapSfx()
                    lastCreatorSpawnConfig = normalized
                    pendingCreatorSpawnConfig = normalized
                    isCreatorCustomMenuOpen = false
                    isCreatorPlacementMode = true
                }
            )
        }

        // 5c. Lớp phủ kéo thả đặt Enemy toàn sân
        val pendingCfg = pendingCreatorSpawnConfig
        if (isCreatorMode && isCreatorPlacementMode && pendingCfg != null && outcome == BattleOutcome.ONGOING && !isPaused) {
            val previewName = remember(pendingCfg.enemyId, effectiveEnemies) {
                effectiveEnemies.firstOrNull { it.id == pendingCfg.enemyId }?.name.orEmpty()
            }
            CreatorEnemyPlacementOverlay(
                config = pendingCfg,
                enemyDisplayName = previewName,
                cameraWorldX = cameraWorldX,
                cameraZoom = cameraZoom,
                onCameraWorldXChange = { nextCamX -> cameraWorldX = nextCamX },
                onConfirmDrop = { dropWorldX ->
                    isCreatorPlacementMode = false
                    pendingCreatorSpawnConfig = null
                    spawnCreatorEnemyAt(pendingCfg, dropWorldX)
                },
                onCancel = {
                    isCreatorPlacementMode = false
                    pendingCreatorSpawnConfig = null
                }
            )
        }

        // 6. Menu Tạm dừng
        AnimatedVisibility(
            visible = isPaused && outcome == BattleOutcome.ONGOING && !showExitConfirmDialog,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.90f),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            StoryPauseDialog(
                isMuted = isMuted,
                onToggleMute = {
                    storyAudio.playStoryTapSfx()
                    onToggleMute()
                },
                onOpenExitConfirm = {
                    storyAudio.playStoryTapSfx()
                    showExitConfirmDialog = true
                },
                onResume = {
                    storyAudio.playStoryTapSfx()
                    isPaused = false
                }
            )
        }

        // 7. Hộp thoại xác nhận Thoát
        AnimatedVisibility(
            visible = showExitConfirmDialog,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.90f),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            StoryExitConfirmDialog(
                onStay = {
                    storyAudio.playStoryTapSfx()
                    showExitConfirmDialog = false
                },
                onConfirmExit = {
                    storyAudio.playStoryTapSfx()
                    showExitConfirmDialog = false
                    isPaused = false
                    storyAudio.resetAllTimeoutAudio()
                    battleMusic.stopBattleBgm()
                    onExitToStoryMode()
                }
            )
        }

        // 8. Giao diện Chiến thắng WIN của Tutorial
        if (outcome == BattleOutcome.VICTORY) {
            val computedScore = remember(remainingMatchTimeSec, playerHp, captainHeroStats.maxHp) {
                computeVictoryScore(
                    remainingTimeSec = remainingMatchTimeSec,
                    currentHp = playerHp,
                    maxHp = captainHeroStats.maxHp
                )
            }
            val computedXp = remember(computedScore) {
                2000 + computedScore * 2
            }

            LaunchedEffect(battleAttemptSeed) {
                val updatedSnap = formationRepo.claimBattleVictoryReward(
                    earnedXp = computedXp,
                    rewardCatId = eva02Stats.unitId,
                    isTutorialStage = true,
                    isChapter2FinalStage = false,
                    allCatGroups = catGroups
                )
                StoryProgressionManager.setXp(context, updatedSnap.totalXp.toLong())
                StoryProgressionManager.unlockCat(context, eva02Stats.unitId)
                onXpUpdated(updatedSnap.totalXp.toLong())
            }

            VictoryResultsOverlay(
                rewardUnitName = eva02Stats.displayName,
                rewardUnitId = eva02Stats.unitId,
                rewardFormNumber = eva02Stats.formIndex + 1,
                rewardIcon = eva02Form1Icon,
                finalScore = computedScore,
                earnedXp = computedXp,
                onPlayWhooshSfx = { combatSfx.playScoreWhooshSfx() },
                onPlayXpStampSfx = { combatSfx.playXpStampSfx() },
                onConfirm = {
                    storyAudio.playStoryTapSfx()
                    battleMusic.stopOutcomeMusic()
                    outcome = BattleOutcome.ONGOING
                    tutorialTypewriterCarry = 0f
                    tutorialState = tutorialState.copy(
                        step = TutorialStep.STEP_5_OUTRO_VN_TEXTBOX,
                        stepTimerSec = 0f,
                        isOutroTextboxVisible = true,
                        outroPageIndex = 0,
                        outroSegmentIndex = 0,
                        outroRevealedChars = 0
                    )
                }
            )
        }

        // 9. Giao diện Thất bại LOST (giữ nguyên âm thanh InHere xuyên qua nếu thua do hết giờ)
        if (outcome == BattleOutcome.DEFEAT_HP || outcome == BattleOutcome.DEFEAT_TIMEOUT) {
            BattleCatsLostOverlay(
                reasonText = if (outcome == BattleOutcome.DEFEAT_TIMEOUT) {
                    "HẾT THỜI GIAN 05:00 • ASSASSIN BEAR ĐÃ XUẤT HIỆN!"
                } else if (isCreatorMode) {
                    "${resolvedPlayerName.uppercase(Locale.US)} ĐÃ BỊ ĐÁNH BẠI"
                } else {
                    "${resolvedPlayerName.uppercase(Locale.US)} ĐÃ BỊ ĐÁNH BẠI TRƯỚC ${stageRoster.bossStats.displayName.uppercase(Locale.US)}"
                },
                onRestart = {
                    storyAudio.playStoryTapSfx()
                    storyAudio.resetAllTimeoutAudio()
                    battleMusic.stopOutcomeMusic()
                    battleAttemptSeed++
                },
                onBackToStageSelect = {
                    storyAudio.playStoryTapSfx()
                    storyAudio.resetAllTimeoutAudio()
                    battleMusic.stopOutcomeMusic()
                    onExitToStoryMode()
                }
            )
        }
    }
}

private data class CreatorSpawnDust(
    val worldX: Float,
    val elapsedSec: Float = 0f
)
