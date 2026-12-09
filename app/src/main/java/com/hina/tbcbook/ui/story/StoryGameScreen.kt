package com.hina.tbcbook.ui.story

import android.content.Context
import android.graphics.BitmapFactory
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
import com.hina.tbcbook.core.stats.AttackHit
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.core.stats.EnemyUnit
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// Bản đồ mở rộng rộng rãi và đặt Bahamut ở chính giữa sân để chuẩn bị cho các trận đánh 2 hướng
private const val WORLD_WIDTH_UNITS = 7600f
private const val WORLD_CENTER_X = WORLD_WIDTH_UNITS * 0.5f // 3800f
private const val WORLD_SPAWN_LEFT_X = 140f
private const val WORLD_MIN_X = 180f
private const val WORLD_MAX_X = WORLD_WIDTH_UNITS - 180f
private const val BOSS_SPAWN_RIGHT_X = 6300f
private const val MOB_SPAWN_RIGHT_X = 6650f

private const val BOSS_BODY_BLOCK_GAP_PX = 76f
private const val TBC_VIEW_HEIGHT_UNITS = 540f
private const val KNOCKBACK_DURATION_FRAMES = 12f
private const val KNOCKBACK_SPEED_UNITS_PER_SEC = 340f
private const val PLAYER_FATAL_LAUNCH_SPEED_PER_SEC = 1080f
private const val ENEMY_DYING_DURATION_SEC = 2.0f

private const val MAX_WALLET_COST = 1500
private const val COST_REGEN_PER_SEC = 50f
private const val MATCH_TIME_LIMIT_SEC = 300f

private const val BOSS_DEATH_SLOWMO_FACTOR = 0.62f
private const val BLUE_BOOK_OVERLAY_SLOWMO_FACTOR = 0.50f
private const val RED_BOOK_OVERLAY_SLOWMO_FACTOR = 0.25f
private const val BOSS_DEATH_TARGET_ZOOM = 1.58f

private enum class BattleOutcome {
    ONGOING,
    BOSS_DYING_CINEMATIC,
    PLAYER_DYING_CINEMATIC,
    VICTORY,
    DEFEAT_HP,
    DEFEAT_TIMEOUT
}

@Composable
fun StoryGameScreen(
    session: StoryBattleSession,
    catGroups: List<CatGroup>,
    enemyUnits: List<EnemyUnit>,
    animLoader: AnimPackLoader?,
    iconLoader: IconPackLoader?,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onExitToStoryMode: () -> Unit,
    playerUsername: String = ""
) {
    val context = LocalContext.current
    val density = LocalDensity.current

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

    val bahamutStats = remember(catGroups) {
        StoryUnitStatsResolver.resolveBahamutForm2Stats(catGroups)
    }
    val normalCatSlots = remember(catGroups) {
        StoryUnitStatsResolver.resolveFirstFiveNormalCats(catGroups)
    }
    val stageRoster = remember(session, effectiveEnemies) {
        StoryUnitStatsResolver.resolveStageRoster(session, effectiveEnemies)
    }
    val eva02Stats = remember(catGroups) {
        StoryUnitStatsResolver.resolveEva02Form1Stats(catGroups)
    }

    // Nạp 3 tệp PNG (book_blue.png, book_red.png, np_icon.png)
    var skillAssets by remember { mutableStateOf<BattleSkillAssetBundle?>(null) }
    LaunchedEffect(Unit) {
        skillAssets = withContext(Dispatchers.IO) {
            BattleSkillAssetLoader.load(context)
        }
    }

    var battleAttemptSeed by remember { mutableIntStateOf(0) }
    var outcome by remember(battleAttemptSeed) { mutableStateOf(BattleOutcome.ONGOING) }
    var isPaused by remember(battleAttemptSeed) { mutableStateOf(false) }
    var showExitConfirmDialog by remember(battleAttemptSeed) { mutableStateOf(false) }
    var showBossIntroBanner by remember(battleAttemptSeed) { mutableStateOf(true) }
    var isExitingWithBlackout by remember { mutableStateOf(false) }

    LaunchedEffect(battleAttemptSeed) {
        battleMusic.startBattleBgm()
        showBossIntroBanner = true
        delay(2400L)
        showBossIntroBanner = false
    }

    LaunchedEffect(isPaused, outcome) {
        if (outcome == BattleOutcome.ONGOING) {
            battleMusic.setBattleBgmPaused(isPaused)
        }
    }

    var currentWalletCostFloat by remember(battleAttemptSeed) { mutableFloatStateOf(150f) }
    var remainingMatchTimeSec by remember(battleAttemptSeed) { mutableFloatStateOf(MATCH_TIME_LIMIT_SEC) }
    var elapsedVisualSec by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }

    // Trạng thái Sách Xanh Lam (150% DMG / 200% HP, 30s, cooldown 166s)
    var skillState by remember(battleAttemptSeed) { mutableStateOf(StorySkillRuntimeState()) }

    // Trạng thái Sách Đỏ (Nâng cấp 5 slot mèo tối đa Lv.30 bằng NP, slow 0.25x, cooldown 15s)
    var isRedBookOverlayOpen by remember(battleAttemptSeed) { mutableStateOf(false) }
    var redBookCooldownRemainingSec by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }
    var currentMatchNp by remember(battleAttemptSeed) { mutableIntStateOf(0) }
    var selectedNpStep by remember(battleAttemptSeed) { mutableStateOf(NpUpgradeStep.PLUS_1) }
    val catBattleLevels = remember(battleAttemptSeed) {
        mutableStateMapOf(0 to 1, 1 to 1, 2 to 1, 3 to 1, 4 to 1)
    }
    val droppedNpItems = remember(battleAttemptSeed) { mutableStateListOf<DroppedNpItem>() }

    // Trạng thái chiến đấu của Bahamut Form 2 (khởi đầu tại chính giữa sân)
    var playerEffectiveMaxHp by remember(battleAttemptSeed, bahamutStats.maxHp) {
        mutableIntStateOf(bahamutStats.maxHp)
    }
    var playerHp by remember(battleAttemptSeed, bahamutStats.maxHp) {
        mutableIntStateOf(bahamutStats.maxHp)
    }
    var playerRemainingKbs by remember(battleAttemptSeed, bahamutStats.knockbacks) {
        mutableIntStateOf(bahamutStats.knockbacks)
    }
    var playerState by remember(battleAttemptSeed) {
        mutableStateOf(UnitCombatState.IDLE)
    }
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

    val cooldownRemainingMap = remember(battleAttemptSeed) { mutableStateMapOf<Int, Float>() }
    val summonedUnits = remember(battleAttemptSeed) { mutableStateListOf<SummonedStoryUnit>() }
    val activeEnemies = remember(battleAttemptSeed) { mutableStateListOf<ActiveEnemyUnit>() }
    val floatingTexts = remember(battleAttemptSeed) { mutableStateListOf<FloatingCombatText>() }
    var nextInstanceId by remember(battleAttemptSeed) { mutableLongStateOf(10L) }

    LaunchedEffect(battleAttemptSeed, stageRoster.bossStats) {
        activeEnemies.clear()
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

    var basicBgBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        basicBgBitmap = withContext(Dispatchers.IO) {
            loadBasicBattleBackground(context)
        }
    }

    var bahamutBundle by remember(animLoader, bahamutStats.unitId, bahamutStats.formIndex) {
        mutableStateOf<UnitAnimBundle?>(null)
    }
    LaunchedEffect(animLoader, bahamutStats.unitId, bahamutStats.formIndex) {
        if (animLoader == null) return@LaunchedEffect
        bahamutBundle = withContext(Dispatchers.IO) {
            animLoader.loadCatAnim(bahamutStats.unitId, bahamutStats.formIndex)
                ?: animLoader.loadCatAnim(bahamutStats.unitId, 1)
                ?: animLoader.loadCatAnim(bahamutStats.unitId, 0)
        }
    }

    val normalCatBundles = remember { mutableStateMapOf<Int, UnitAnimBundle>() }
    LaunchedEffect(animLoader) {
        normalCatBundles.clear()
        if (animLoader == null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            val map = mutableMapOf<Int, UnitAnimBundle>()
            for (catId in 0..4) {
                val bundle = animLoader.loadCatAnim(catId, 0)
                if (bundle != null) map[catId] = bundle
            }
            map
        }
        normalCatBundles.putAll(loaded)
    }

    val enemyBundles = remember { mutableStateMapOf<Int, UnitAnimBundle>() }
    LaunchedEffect(animLoader, stageRoster) {
        enemyBundles.clear()
        if (animLoader == null) return@LaunchedEffect
        val idsToLoad = buildSet {
            add(stageRoster.bossStats.unitId)
            stageRoster.mobPool.forEach { add(it.unitId) }
        }
        val loaded = withContext(Dispatchers.IO) {
            val map = mutableMapOf<Int, UnitAnimBundle>()
            for (eid in idsToLoad) {
                val bundle = animLoader.loadEnemyAnim(eid)
                if (bundle != null) map[eid] = bundle
            }
            map
        }
        enemyBundles.putAll(loaded)
    }

    var bahamutForm2Icon by remember(iconLoader, animLoader, bahamutStats.unitId) {
        mutableStateOf<ImageBitmap?>(null)
    }
    var bossIcon by remember(animLoader, stageRoster.bossStats.unitId) {
        mutableStateOf<ImageBitmap?>(null)
    }
    var eva02Form1Icon by remember(iconLoader, animLoader) {
        mutableStateOf<ImageBitmap?>(null)
    }
    val normalCatIcons = remember { mutableStateMapOf<Int, ImageBitmap>() }
    LaunchedEffect(iconLoader, animLoader, bahamutStats.unitId, stageRoster.bossStats.unitId) {
        normalCatIcons.clear()
        val (bIcon, eIcon, evaIcon, nIcons) = withContext(Dispatchers.IO) {
            val b = StoryUnitStatsResolver.loadUnitIconBitmap(
                context = context,
                iconLoader = iconLoader,
                animLoader = animLoader,
                catId = bahamutStats.unitId,
                formIndex = bahamutStats.formIndex
            )
            val e = StoryUnitStatsResolver.loadEnemyIconBitmap(
                context = context,
                animLoader = animLoader,
                enemyId = stageRoster.bossStats.unitId
            )
            val eva = StoryUnitStatsResolver.loadUnitIconBitmap(
                context = context,
                iconLoader = iconLoader,
                animLoader = animLoader,
                catId = StoryUnitStatsResolver.EVA_02_CAT_ID,
                formIndex = StoryUnitStatsResolver.EVA_02_FORM_1_INDEX
            )
            val map = mutableMapOf<Int, ImageBitmap>()
            for (catId in 0..4) {
                val ic = StoryUnitStatsResolver.loadUnitIconBitmap(
                    context = context,
                    iconLoader = iconLoader,
                    animLoader = animLoader,
                    catId = catId,
                    formIndex = 0
                )
                if (ic != null) map[catId] = ic
            }
            Quadruple(b, e, eva, map)
        }
        bahamutForm2Icon = bIcon
        bossIcon = eIcon
        eva02Form1Icon = evaIcon
        normalCatIcons.putAll(nIcons)
    }

    var touchMoveDirection by remember(battleAttemptSeed) { mutableIntStateOf(0) }

    val anyBookOverlayOpen = skillState.isOverlayOpen || isRedBookOverlayOpen
    val activeMoveDir = if (outcome == BattleOutcome.ONGOING && !isPaused && !anyBookOverlayOpen) {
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
    }

    val animatedFacingSign by animateFloatAsState(
        targetValue = if (facingRight) 1f else -1f,
        animationSpec = tween(durationMillis = 90, easing = FastOutSlowInEasing),
        label = "bahamutFacingSign"
    )

    // Vòng lặp mô phỏng trận chiến
    LaunchedEffect(battleAttemptSeed, bahamutStats, stageRoster) {
        var lastNanos = 0L
        var mobSpawnTimerSec = 2.6f
        var mobCycleIndex = 0
        var npSpawnTimerSec = NP_SPAWN_INTERVAL_SEC
        val playerCruiseSpeed = bahamutStats.moveSpeed * 15f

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

        fun applyDamageToPlayer(dmg: Int) {
            if (dmg <= 0 || playerHp <= 0 || playerState == UnitCombatState.KNOCKBACK || playerState == UnitCombatState.DYING) {
                return
            }
            combatSfx.playRandomHitSfx()
            val nextHp = (playerHp - dmg).coerceAtLeast(0)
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
                skillState = skillState.copy(isOverlayOpen = false, activeRemainingSec = 0f, activeBalance = 0f)
                outcome = BattleOutcome.PLAYER_DYING_CINEMATIC
                battleMusic.stopBattleBgm()
                return
            }

            val totalKbs = bahamutStats.knockbacks.coerceAtLeast(1)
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

        fun applyDamageToAllyCat(index: Int, dmg: Int) {
            if (index !in summonedUnits.indices || dmg <= 0) return
            val ally = summonedUnits[index]
            if (ally.currentHp <= 0 || ally.state == UnitCombatState.KNOCKBACK) return

            combatSfx.playRandomHitSfx()
            val nextHp = (ally.currentHp - dmg).coerceAtLeast(0)
            spawnFloating("-$dmg", ally.worldX, -76f, android.graphics.Color.rgb(255, 110, 90))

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
            if (enemy.currentHp <= 0 || enemy.state == UnitCombatState.KNOCKBACK || enemy.state == UnitCombatState.DYING) {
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

                    // Hệ số tốc độ môi trường xung quanh:
                    // - Mở Sách Đỏ: chậm 0.25x
                    // - Mở Sách Xanh Lam: chậm 0.50x
                    // - Boss chết: 0.62x
                    val speedFactor = when {
                        outcome == BattleOutcome.BOSS_DYING_CINEMATIC -> BOSS_DEATH_SLOWMO_FACTOR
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
                    val bodyBlockGapWorld = BOSS_BODY_BLOCK_GAP_PX / worldToPixelScale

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

                    if (outcome == BattleOutcome.ONGOING) {
                        // Cập nhật Sách Xanh Lam (10s cửa sổ chọn, 30s hiệu lực, 166s hồi chiêu)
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
                                    playerEffectiveMaxHp = bahamutStats.maxHp
                                    playerHp = (playerHp / mult).roundToInt().coerceIn(1, bahamutStats.maxHp)
                                } else {
                                    playerEffectiveMaxHp = bahamutStats.maxHp
                                    playerHp = playerHp.coerceAtMost(bahamutStats.maxHp)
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

                        // Giảm cooldown 15s của Sách Đỏ
                        if (redBookCooldownRemainingSec > 0f) {
                            val nextRedCd = (redBookCooldownRemainingSec - simDt).coerceAtLeast(0f)
                            redBookCooldownRemainingSec = nextRedCd
                            if (nextRedCd <= 0f) {
                                combatSfx.playCooldownReadySfx()
                            }
                        }

                        // Sinh NP rơi ngẫu nhiên khắp bản đồ mỗi 5 giây, nhấp nháy ở giây 30 và biến mất sau 40 giây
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

                        if (droppedNpItems.isNotEmpty()) {
                            for (i in droppedNpItems.indices.reversed()) {
                                val np = droppedNpItems[i]
                                val nextAge = np.ageSec + simDt
                                if (nextAge >= NP_LIFETIME_SEC) {
                                    droppedNpItems.removeAt(i)
                                    continue
                                }

                                // Tự động lụm nếu Bahamut hoặc mèo đồng minh đi ngang qua
                                val touchedByHero = playerHp > 0 && abs(playerWorldX - np.worldX) <= 72f
                                val touchedByCat = summonedUnits.any { u ->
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

                        // Đếm ngược thời gian trận 05:00 & hồi +50 cost/s
                        val nextTime = (remainingMatchTimeSec - simDt).coerceAtLeast(0f)
                        remainingMatchTimeSec = nextTime
                        if (nextTime <= 0f) {
                            outcome = BattleOutcome.DEFEAT_TIMEOUT
                            battleMusic.playLoseMusic()
                        }

                        currentWalletCostFloat = (currentWalletCostFloat + COST_REGEN_PER_SEC * simDt)
                            .coerceIn(0f, MAX_WALLET_COST.toFloat())

                        // Giảm cooldown của 5 slot Normal Cat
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

                        // Triệu hồi định kỳ quái nhỏ từ mép phải
                        if (stageRoster.mobPool.isNotEmpty()) {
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

                    // 3. Cập nhật Bahamut Form 2
                    if (playerHitFlashFrames > 0f) {
                        playerHitFlashFrames = (playerHitFlashFrames - dtFrames).coerceAtLeast(0f)
                    }
                    if (playerTbaTimerFrames > 0f) {
                        playerTbaTimerFrames = (playerTbaTimerFrames - dtFrames).coerceAtLeast(0f)
                    }

                    val moveDir = currentMoveDirState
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
                                    outcome = BattleOutcome.DEFEAT_HP
                                    battleMusic.playLoseMusic()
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
                                        stats = bahamutStats,
                                        worldToPixelScale = worldToPixelScale,
                                        bidirectional = true
                                    )
                            }

                            if (playerState == UnitCombatState.ATTACK) {
                                val atkAnim = bahamutBundle?.animations?.get(AnimType.ATTACK)
                                val totalAtkFrames = (atkAnim?.totalFrames ?: 145).coerceAtLeast(1)
                                currentAnimFrame += dtFrames

                                bahamutStats.hits.forEachIndexed { hitIdx, hit ->
                                    if (hitIdx !in playerFiredHits && currentAnimFrame >= hit.hitFrame) {
                                        playerFiredHits = playerFiredHits + hitIdx
                                        val aliveTargets = activeEnemies.indices.filter {
                                            activeEnemies[it].currentHp > 0 &&
                                                activeEnemies[it].state != UnitCombatState.DYING
                                        }
                                        val targets = findTargetsForHit(
                                            attackerX = playerWorldX,
                                            facingRight = facingRight,
                                            stats = bahamutStats,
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
                                    playerTbaTimerFrames = bahamutStats.tbaFrames.toFloat()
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
                                val uBundle = normalCatBundles[unit.stats.unitId]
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

                    // 5. Cập nhật Boss & Quái nhỏ
                    if (activeEnemies.isNotEmpty()) {
                        for (i in activeEnemies.indices.reversed()) {
                            if (i !in activeEnemies.indices) continue
                            var enemy = activeEnemies[i]
                            val nextFlash = (enemy.hitFlashFrames - dtFrames).coerceAtLeast(0f)
                            val nextTba = (enemy.tbaTimerFrames - dtFrames).coerceAtLeast(0f)
                            enemy = enemy.copy(hitFlashFrames = nextFlash, tbaTimerFrames = nextTba)

                            if (enemy.state == UnitCombatState.DYING) {
                                val nextDyingSec = enemy.dyingElapsedSec + simDt
                                if (nextDyingSec >= ENEMY_DYING_DURATION_SEC) {
                                    combatSfx.playEnemyDieSfx()
                                    val wasBoss = enemy.isBoss
                                    activeEnemies.removeAt(i)
                                    if (wasBoss &&
                                        (outcome == BattleOutcome.ONGOING || outcome == BattleOutcome.BOSS_DYING_CINEMATIC)
                                    ) {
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
                                val nextX = (enemy.worldX + KNOCKBACK_SPEED_UNITS_PER_SEC * simDt)
                                    .coerceAtMost(WORLD_WIDTH_UNITS + 240f)
                                val nextKb = enemy.knockbackTimerFrames - dtFrames
                                if (nextKb <= 0f) {
                                    activeEnemies[i] = enemy.copy(
                                        worldX = nextX,
                                        state = UnitCombatState.WALK,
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
                            val hasAllyInRange = playerInRange || anyAllyCatInRange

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
                                                if (key == -1) playerWorldX else summonedUnits[key].worldX
                                            }
                                        )
                                        for (key in hitTargets.sortedDescending()) {
                                            if (key == -1) {
                                                applyDamageToPlayer(hit.baseDamage)
                                            } else {
                                                applyDamageToAllyCat(key, hit.baseDamage)
                                            }
                                        }
                                    }
                                }

                                if (nextFrame >= totalAtkFrames) {
                                    activeEnemies[i] = enemy.copy(
                                        state = if (hasAllyInRange) UnitCombatState.IDLE else UnitCombatState.WALK,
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
                            } else {
                                val speedPxPerSec = enemy.stats.moveSpeed * 15f
                                val minAllowedEnemyX = if (enemy.isBoss && playerHp > 0) {
                                    (playerWorldX + bodyBlockGapWorld).coerceAtLeast(WORLD_MIN_X)
                                } else {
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

                    // 6. Camera bám theo Bahamut / Boss
                    if (viewportWidthPx > 0f && viewportHeightPx > 0f) {
                        val dyingBoss = activeEnemies.firstOrNull {
                            it.isBoss && it.state == UnitCombatState.DYING
                        }
                        if (dyingBoss != null || outcome == BattleOutcome.BOSS_DYING_CINEMATIC || outcome == BattleOutcome.VICTORY) {
                            val zoomLerp = (4.6f * rawDt).coerceIn(0f, 1f)
                            cameraZoom += (BOSS_DEATH_TARGET_ZOOM - cameraZoom) * zoomLerp

                            val effectiveScale = (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS) * cameraZoom
                            val visibleWorldWidth = viewportWidthPx / effectiveScale
                            val focusX = dyingBoss?.worldX ?: (cameraWorldX + visibleWorldWidth * 0.5f)
                            val desiredCamX = (focusX - visibleWorldWidth * 0.5f)
                                .coerceIn(0f, (WORLD_WIDTH_UNITS - visibleWorldWidth).coerceAtLeast(0f))
                            val camLerp = (6.8f * rawDt).coerceIn(0f, 1f)
                            cameraWorldX += (desiredCamX - cameraWorldX) * camLerp
                        } else if (outcome == BattleOutcome.PLAYER_DYING_CINEMATIC || outcome == BattleOutcome.DEFEAT_HP) {
                            val zoomLerp = (5.0f * rawDt).coerceIn(0f, 1f)
                            cameraZoom += (1.0f - cameraZoom) * zoomLerp

                            val worldScale = (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS) * cameraZoom
                            val visibleWorldWidth = viewportWidthPx / worldScale
                            val desiredCamX = (playerWorldX - visibleWorldWidth * 0.25f)
                                .coerceIn(0f, (WORLD_WIDTH_UNITS - visibleWorldWidth).coerceAtLeast(0f))
                            val camFollow = (11.0f * rawDt).coerceIn(0f, 1f)
                            cameraWorldX += (desiredCamX - cameraWorldX) * camFollow
                        } else {
                            val zoomLerp = (5.0f * rawDt).coerceIn(0f, 1f)
                            cameraZoom += (1.0f - cameraZoom) * zoomLerp

                            val worldScale = (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS) * cameraZoom
                            val visibleWorldWidth = viewportWidthPx / worldScale
                            val lookAhead = if (facingRight) 90f else -90f
                            val desiredCamX = (playerWorldX - visibleWorldWidth * 0.44f + lookAhead)
                                .coerceIn(0f, (WORLD_WIDTH_UNITS - visibleWorldWidth).coerceAtLeast(0f))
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
        if (isExitingWithBlackout) return@BackHandler
        storyAudio.playStoryTapSfx()
        if (isRedBookOverlayOpen) {
            isRedBookOverlayOpen = false
            redBookCooldownRemainingSec = RED_BOOK_COOLDOWN_DURATION_SEC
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

    val bahamutMetrics = remember(bahamutBundle?.key) {
        bahamutBundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
    }
    val normalCatMetricsMap = remember(normalCatBundles.size) {
        normalCatBundles.mapValues { (_, b) -> UnitAnimRenderer.measureCanonicalMetrics(b) }
    }
    val enemyMetricsMap = remember(enemyBundles.size) {
        enemyBundles.mapValues { (_, b) -> UnitAnimRenderer.measureCanonicalMetrics(b) }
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

    val exitBlackoutAlpha by animateFloatAsState(
        targetValue = if (isExitingWithBlackout) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "exitBlackoutAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF4CA8E0))
    ) {
        // 1. Sân khấu 2D + Chạm nhặt NP rơi hoặc điều khiển di chuyển
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(outcome, isPaused, anyBookOverlayOpen) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (outcome != BattleOutcome.ONGOING || isPaused || anyBookOverlayOpen) {
                            touchMoveDirection = 0
                            return@awaitEachGesture
                        }

                        // Kiểm tra xem người chơi có chạm trúng đồng xu NP đang rơi trên bản đồ không
                        val baseScale = size.height / TBC_VIEW_HEIGHT_UNITS
                        val scale = baseScale * cameraZoom
                        val baseGroundY = size.height * 0.77f
                        val zoomPivotY = size.height * 0.64f
                        val gY = zoomPivotY + (baseGroundY - zoomPivotY) * cameraZoom
                        val tapRadiusPx = 42.dp.toPx()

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

                        touchMoveDirection = if (down.position.x < size.width * 0.5f) -1 else 1
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val activeChange = event.changes.firstOrNull { it.pressed }
                                if (activeChange == null || outcome != BattleOutcome.ONGOING || isPaused || anyBookOverlayOpen) {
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
                    size = androidx.compose.ui.geometry.Size(size.width, size.height - (gY - 8f * scale))
                )
            }

            // Vẽ các đồng xu NP rơi ngẫu nhiên trên bản đồ (nháy từ giây 30, biến mất ở giây 40)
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

                // Bóng tròn trên mặt cỏ
                val shadowScale = (1f - (dropOffsetWorld / 260f)).coerceIn(0.35f, 1f)
                drawOval(
                    color = Color.Black.copy(alpha = 0.28f * shadowScale * blinkAlpha),
                    topLeft = Offset(
                        npScreenX - coinRadiusPx * 0.85f * shadowScale,
                        gY - 4f * scale * shadowScale
                    ),
                    size = androidx.compose.ui.geometry.Size(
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

            // Vẽ các Normal Cat đồng minh
            for (unit in summonedUnits) {
                val uBundle = normalCatBundles[unit.stats.unitId] ?: continue
                val uMetrics = normalCatMetricsMap[unit.stats.unitId] ?: continue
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

            // Vẽ Bahamut Form 2 + Hiệu ứng 3 mũi tên siêu nhỏ nháy trắng xanh luân phiên khi Skill kích hoạt
            val bBundle = bahamutBundle
            val bMetrics = bahamutMetrics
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

            // Vẽ Boss & Quái nhỏ
            for (enemy in activeEnemies) {
                val eBundle = enemyBundles[enemy.stats.unitId] ?: continue
                val eMetrics = enemyMetricsMap[enemy.stats.unitId] ?: continue
                val eScreenX = (enemy.worldX - cameraWorldX) * scale
                if (eScreenX < -420f * cameraZoom || eScreenX > size.width + 420f * cameraZoom) continue

                val enemyScale = if (enemy.isBoss) spriteScale * 1.12f else spriteScale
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

                val eOriginX = eScreenX + eMetrics.anchorOffsetX * enemyScale
                val eOriginY = gY - eMetrics.bodyBounds.bottom * enemyScale - kbJumpY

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

        // 2. HUD góc trên
        AnimatedVisibility(
            visible = !isCinematicOrEndOverlay,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(260)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Cụm bên trái: Bahamut + HP + Cost + Số NP đã nhặt
                Column(
                    modifier = Modifier.align(Alignment.TopStart),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val icon = bahamutForm2Icon
                        if (icon != null) {
                            Image(
                                bitmap = icon,
                                contentDescription = resolvedPlayerName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(width = 56.dp, height = 44.dp)
                            )
                        }

                        val hpRatio = (playerHp.toFloat() / playerEffectiveMaxHp.coerceAtLeast(1).toFloat())
                            .coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            TbcOutlinedText(
                                text = resolvedPlayerName,
                                fontSize = 13.5.sp,
                                fillColor = Color.White,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.6.dp,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.padding(start = 3.dp)
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                TbcOutlinedText(
                                    text = "HP",
                                    fontSize = 10.sp,
                                    fillColor = TbcPalette.GoldTop,
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 2.4.dp,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.padding(start = 3.dp)
                                )

                                Box(
                                    modifier = Modifier
                                        .width(118.dp)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color(0xCC1E0A0A))
                                        .border(1.5.dp, TbcPalette.Ink, RoundedCornerShape(5.dp))
                                        .padding(1.5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(hpRatio)
                                            .clip(RoundedCornerShape(3.5.dp))
                                            .background(
                                                Brush.horizontalGradient(
                                                    colors = if (skillState.activeHpMultiplier > 1f) {
                                                        listOf(Color(0xFF00E5FF), Color(0xFF69F0AE))
                                                    } else {
                                                        listOf(Color(0xFF28DF66), Color(0xFF8CFF52))
                                                    }
                                                )
                                            )
                                    )
                                }

                                TbcOutlinedText(
                                    text = "$playerHp/$playerEffectiveMaxHp",
                                    fontSize = 9.5.sp,
                                    fillColor = Color.White,
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 2.2.dp,
                                    textAlign = TextAlign.Start
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(start = 4.dp)
                    ) {
                        TbcOutlinedText(
                            text = "$currentCostInt / $MAX_WALLET_COST",
                            fontSize = 16.sp,
                            fillColor = Color(0xFFFFEA00),
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 3.dp,
                            textAlign = TextAlign.Start
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val npIcon = skillAssets?.npIconBitmap
                            if (npIcon != null) {
                                Image(
                                    bitmap = npIcon,
                                    contentDescription = "NP",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            TbcOutlinedText(
                                text = "NP $currentMatchNp",
                                fontSize = 13.5.sp,
                                fillColor = Color(0xFFFF80AB),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.5.dp,
                                textAlign = TextAlign.Start
                            )
                        }
                    }
                }

                // Cụm giữa trên: Nút Pause + Bộ đếm 05:00
                Column(
                    modifier = Modifier.align(Alignment.TopCenter),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PauseBarsButton(
                        onClick = {
                            storyAudio.playStoryTapSfx()
                            touchMoveDirection = 0
                            isPaused = !isPaused
                        }
                    )

                    val totalSecInt = ceil(remainingMatchTimeSec).toInt().coerceAtLeast(0)
                    val mins = totalSecInt / 60
                    val secs = totalSecInt % 60
                    val timerText = String.format(Locale.US, "%02d:%02d", mins, secs)
                    val isLowTime = totalSecInt <= 30

                    TbcOutlinedText(
                        text = timerText,
                        fontSize = 13.5.sp,
                        fillColor = if (isLowTime) Color(0xFFFF5252) else Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.6.dp
                    )
                }

                // Cụm bên phải: HP Boss + Icon Boss
                Row(
                    modifier = Modifier.align(Alignment.TopEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val bossHpRatio = (bossCurrentHp.toFloat() / bossMaxHp.toFloat()).coerceIn(0f, 1f)
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            TbcOutlinedText(
                                text = "BOSS",
                                fontSize = 10.sp,
                                fillColor = Color(0xFFFF5252),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.4.dp
                            )
                            TbcOutlinedText(
                                text = stageRoster.bossStats.displayName,
                                fontSize = 12.5.sp,
                                fillColor = Color.White,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.5.dp
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            TbcOutlinedText(
                                text = "$bossCurrentHp/$bossMaxHp",
                                fontSize = 9.5.sp,
                                fillColor = Color.White,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.2.dp
                            )

                            Box(
                                modifier = Modifier
                                    .width(118.dp)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color(0xCC24060A))
                                    .border(1.5.dp, TbcPalette.Ink, RoundedCornerShape(5.dp))
                                    .padding(1.5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .fillMaxHeight()
                                        .fillMaxWidth(bossHpRatio)
                                        .clip(RoundedCornerShape(3.5.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(Color(0xFFFF6E40), Color(0xFFFF1744))
                                            )
                                        )
                                )
                            }

                            TbcOutlinedText(
                                text = "HP",
                                fontSize = 10.sp,
                                fillColor = Color(0xFFFF6E6E),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.4.dp
                            )
                        }
                    }

                    val eIcon = bossIcon
                    if (eIcon != null) {
                        Image(
                            bitmap = eIcon,
                            contentDescription = stageRoster.bossStats.displayName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(width = 50.dp, height = 40.dp)
                        )
                    }
                }
            }
        }

        // Banner cảnh báo Boss đầu trận
        AnimatedVisibility(
            visible = showBossIntroBanner && outcome == BattleOutcome.ONGOING && !isPaused,
            enter = fadeIn(tween(250)) + scaleIn(initialScale = 0.88f),
            exit = fadeOut(tween(350)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 74.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xB821070B))
                    .border(1.8.dp, Color(0xFFFF5252), RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp, vertical = 5.dp)
            ) {
                TbcOutlinedText(
                    text = "BOSS ĐANG TIẾN ĐẾN TỪ PHÍA ĐÔNG: ${stageRoster.bossStats.displayName.uppercase(Locale.US)}",
                    fontSize = 12.sp,
                    fillColor = Color(0xFFFFD54F),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.6.dp
                )
            }
        }

        // 3. Hàng dưới cùng: [Sách Xanh Lam] + [5 Slot Mèo Ở Giữa] + [Sách Đỏ]
        AnimatedVisibility(
            visible = !isCinematicOrEndOverlay,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(260)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Cuốn sách Xanh Lam bên trái slot 1
                NakedBlueBookSlot(
                    bookBitmap = skillAssets?.blueBookBitmap,
                    cooldownRemainingSec = skillState.cooldownRemainingSec,
                    isSkillBuffActive = skillState.isBuffActive,
                    onOpenSkillOverlay = {
                        if (outcome == BattleOutcome.ONGOING && !isPaused && !skillState.isCoolingDown && !isRedBookOverlayOpen) {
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

                // 5 Slot Normal Cat nằm chuẩn ở chính giữa
                normalCatSlots.forEach { baseCatStats ->
                    val currentLv = (catBattleLevels[baseCatStats.unitId] ?: 1).coerceIn(1, MAX_BATTLE_CAT_LEVEL)
                    val leveledStats = baseCatStats.atBattleLevel(currentLv)
                    val remainingSec = cooldownRemainingMap[leveledStats.unitId] ?: 0f
                    val canAfford = currentCostInt >= leveledStats.summonCost

                    Box {
                        NormalCatSummonSlot(
                            stats = leveledStats,
                            icon = normalCatIcons[leveledStats.unitId],
                            remainingCooldownSec = remainingSec,
                            canAfford = canAfford,
                            onLockedTap = {
                                if (outcome == BattleOutcome.ONGOING && !isPaused && remainingSec > 0f) {
                                    combatSfx.playCooldownLockedSfx()
                                }
                            },
                            onSummon = {
                                if (outcome == BattleOutcome.ONGOING &&
                                    !isPaused &&
                                    !anyBookOverlayOpen &&
                                    remainingSec <= 0f &&
                                    currentWalletCostFloat >= leveledStats.summonCost
                                ) {
                                    currentWalletCostFloat = (currentWalletCostFloat - leveledStats.summonCost)
                                        .coerceAtLeast(0f)
                                    cooldownRemainingMap[leveledStats.unitId] = leveledStats.cooldownSeconds
                                    combatSfx.playUnitBuySfx {
                                        storyAudio.playSummonSfx()
                                    }
                                    val allySpawnX = (playerWorldX - 380f).coerceAtLeast(WORLD_MIN_X)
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
                                }
                            }
                        )

                        // Nhãn cấp độ Lv.X trong trận ở góc trên bên trái slot
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 3.dp, top = 2.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xCC1B1008))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            TbcOutlinedText(
                                text = "Lv.$currentLv",
                                fontSize = 8.5.sp,
                                fillColor = if (currentLv >= MAX_BATTLE_CAT_LEVEL) Color(0xFFFFEA00) else Color(0xFF80D8FF),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 1.8.dp
                            )
                        }
                    }
                }

                // Cuốn sách Đỏ bên phải slot 5 (cân đối 5 slot mèo ở chính giữa)
                NakedRedBookSlot(
                    bookBitmap = skillAssets?.redBookBitmap,
                    cooldownRemainingSec = redBookCooldownRemainingSec,
                    isOverlayOpen = isRedBookOverlayOpen,
                    onOpenUpgradeOverlay = {
                        if (outcome == BattleOutcome.ONGOING &&
                            !isPaused &&
                            redBookCooldownRemainingSec <= 0f &&
                            !skillState.isOverlayOpen
                        ) {
                            touchMoveDirection = 0
                            combatSfx.playSkillOpenSfx { storyAudio.playStoryTapSfx() }
                            isRedBookOverlayOpen = true
                        }
                    },
                    onLockedTap = {
                        if (outcome == BattleOutcome.ONGOING && !isPaused) {
                            combatSfx.playCooldownLockedSfx()
                        }
                    }
                )
            }
        }

        // 4A. Lớp điều chỉnh Sách Xanh Lam (Damage tối đa 150% = 1.5x, slow 0.5x)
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
                            // Buff Damage tối đa 150% (1.5x), trừ dần HP hiện tại xuống 50% trong 30s
                            val startHp = playerHp
                            val targetHp = (startHp * (1f - 0.50f * chosen)).roundToInt().coerceAtLeast(1)
                            val drainRate = ((startHp - targetHp).coerceAtLeast(0)) / SKILL_ACTIVE_DURATION_SEC
                            playerEffectiveMaxHp = bahamutStats.maxHp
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
                            // Buff HP tối đa 200%, giảm thẳng Damage tối đa -60% trong 30s
                            val hpMult = 1f + 1.0f * (-chosen)
                            val boostedMax = (bahamutStats.maxHp * hpMult).roundToInt()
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

        // 4B. Bảng nâng cấp Sách Đỏ phong cách The Battle Cats (môi trường chậm 0.25x, đóng lại cooldown 15s)
        if (isRedBookOverlayOpen && outcome == BattleOutcome.ONGOING && !isPaused) {
            RedBookUpgradeOverlay(
                baseCatSlots = normalCatSlots,
                catLevels = catBattleLevels,
                catIcons = normalCatIcons,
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
                        currentMatchNp -= actualGain
                        catBattleLevels[catId] = oldLv + actualGain
                        combatSfx.playSkillApplySfx { storyAudio.playStoryTapSfx() }
                    } else {
                        combatSfx.playCooldownLockedSfx()
                    }
                },
                onConfirmAndClose = {
                    storyAudio.playStoryTapSfx()
                    isRedBookOverlayOpen = false
                    redBookCooldownRemainingSec = RED_BOOK_COOLDOWN_DURATION_SEC
                }
            )
        }

        // 5. Menu Tạm dừng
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

        // 6. Hộp thoại xác nhận Thoát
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
                    battleMusic.stopBattleBgm()
                    onExitToStoryMode()
                }
            )
        }

        // 7. Giao diện Chiến thắng WIN
        if (outcome == BattleOutcome.VICTORY) {
            val computedScore = remember(remainingMatchTimeSec, playerHp, bahamutStats.maxHp) {
                computeVictoryScore(
                    remainingTimeSec = remainingMatchTimeSec,
                    currentHp = playerHp,
                    maxHp = bahamutStats.maxHp
                )
            }
            val computedXp = remember(computedScore) {
                2000 + computedScore * 2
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
                    if (!isExitingWithBlackout) {
                        storyAudio.playStoryTapSfx()
                        isExitingWithBlackout = true
                    }
                }
            )
        }

        // 8. Giao diện Thất bại LOST
        if (outcome == BattleOutcome.DEFEAT_HP || outcome == BattleOutcome.DEFEAT_TIMEOUT) {
            BattleCatsLostOverlay(
                reasonText = if (outcome == BattleOutcome.DEFEAT_TIMEOUT) {
                    "HẾT THỜI GIAN 05:00 • CHƯA HẠ GỤC ĐƯỢC ${stageRoster.bossStats.displayName.uppercase(Locale.US)}"
                } else {
                    "${resolvedPlayerName.uppercase(Locale.US)} ĐÃ BỊ ĐÁNH BẠI TRƯỚC ${stageRoster.bossStats.displayName.uppercase(Locale.US)}"
                },
                onRestart = {
                    storyAudio.playStoryTapSfx()
                    battleAttemptSeed++
                },
                onBackToStageSelect = {
                    storyAudio.playStoryTapSfx()
                    battleMusic.stopOutcomeMusic()
                    onExitToStoryMode()
                }
            )
        }

        // 9. Màn che tối dần sang đen khi nhấn XÁC NHẬN quay về chọn Stage
        if (exitBlackoutAlpha > 0.001f) {
            LaunchedEffect(isExitingWithBlackout) {
                if (isExitingWithBlackout) {
                    delay(440L)
                    battleMusic.stopOutcomeMusic()
                    onExitToStoryMode()
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = exitBlackoutAlpha))
            )
        }
    }
}

private fun computeNpDropOffsetWorld(ageSec: Float, startHeight: Float): Float {
    return when {
        ageSec < 0.62f -> {
            val p = (ageSec / 0.62f).coerceIn(0f, 1f)
            startHeight * (1f - p * p)
        }
        ageSec < 0.86f -> {
            val p = ((ageSec - 0.62f) / 0.24f).coerceIn(0f, 1f)
            sin(p * Math.PI).toFloat() * 26f
        }
        else -> 0f
    }
}

private fun computeVictoryScore(
    remainingTimeSec: Float,
    currentHp: Int,
    maxHp: Int
): Int {
    val safeMaxHp = maxHp.coerceAtLeast(1)
    if (remainingTimeSec >= MATCH_TIME_LIMIT_SEC - 0.1f && currentHp >= safeMaxHp) {
        return 10000
    }
    val timeRatio = (remainingTimeSec / MATCH_TIME_LIMIT_SEC).coerceIn(0f, 1f)
    val hpRatio = (currentHp.toFloat() / safeMaxHp.toFloat()).coerceIn(0f, 1f)
    val weighted = (timeRatio * 0.50f + hpRatio * 0.50f) * 10000f
    return weighted.roundToInt().coerceIn(100, 9999)
}

private fun computeSmoothDyingBouncePx(elapsedSec: Float, scale: Float): Float {
    val t = elapsedSec.coerceIn(0f, ENEMY_DYING_DURATION_SEC)
    return when {
        t < 0.68f -> {
            val p = t / 0.68f
            sin(p * Math.PI).toFloat() * 62f * scale
        }
        t < 1.16f -> {
            val p = (t - 0.68f) / 0.48f
            sin(p * Math.PI).toFloat() * 27f * scale
        }
        t < 1.48f -> {
            val p = (t - 1.16f) / 0.32f
            sin(p * Math.PI).toFloat() * 9f * scale
        }
        else -> 0f
    }
}

private fun resolveBundleAnimation(
    bundle: UnitAnimBundle,
    state: UnitCombatState
) = when (state) {
    UnitCombatState.WALK ->
        bundle.animations[AnimType.WALK]
            ?: bundle.animations[AnimType.IDLE]
            ?: bundle.animations.values.firstOrNull()
    UnitCombatState.IDLE ->
        bundle.animations[AnimType.IDLE]
            ?: bundle.animations[AnimType.WALK]
            ?: bundle.animations.values.firstOrNull()
    UnitCombatState.ATTACK ->
        bundle.animations[AnimType.ATTACK]
            ?: bundle.animations[AnimType.IDLE]
            ?: bundle.animations.values.firstOrNull()
    UnitCombatState.KNOCKBACK,
    UnitCombatState.DYING ->
        bundle.animations[AnimType.KNOCKBACK]
            ?: bundle.animations[AnimType.IDLE]
            ?: bundle.animations.values.firstOrNull()
}

private fun isTargetInAttackRange(
    attackerX: Float,
    targetX: Float,
    facingRight: Boolean,
    stats: StoryUnitStats,
    worldToPixelScale: Float,
    bidirectional: Boolean = false
): Boolean {
    if (bidirectional) {
        val pixelDist = abs(targetX - attackerX) * worldToPixelScale
        return pixelDist <= stats.attackRange.toFloat()
    }
    val signedPixelDist = (if (facingRight) (targetX - attackerX) else (attackerX - targetX)) * worldToPixelScale
    val firstHit = stats.hits.firstOrNull()
    val ldStart = firstHit?.ldStart
    val ldWidth = firstHit?.ldWidth
    return if (ldStart != null && ldWidth != null && ldWidth != 0) {
        val minD = minOf(ldStart, ldStart + ldWidth).toFloat()
        val maxD = maxOf(ldStart, ldStart + ldWidth).toFloat()
        signedPixelDist in minD..maxD
    } else {
        signedPixelDist in -36f..stats.attackRange.toFloat()
    }
}

private fun findTargetsForHit(
    attackerX: Float,
    facingRight: Boolean,
    stats: StoryUnitStats,
    hit: AttackHit,
    worldToPixelScale: Float,
    candidateIndices: List<Int>,
    targetXProvider: (Int) -> Float
): List<Int> {
    if (candidateIndices.isEmpty()) return emptyList()

    val ldStart = hit.ldStart
    val ldWidth = hit.ldWidth
    val useLdBox = ldStart != null && ldWidth != null && ldWidth != 0

    val inBox = candidateIndices.filter { idx ->
        val tx = targetXProvider(idx)
        val signedPixelDist = (if (facingRight) (tx - attackerX) else (attackerX - tx)) * worldToPixelScale
        if (useLdBox) {
            val minD = minOf(ldStart!!, ldStart + ldWidth!!).toFloat()
            val maxD = maxOf(ldStart, ldStart + ldWidth).toFloat()
            signedPixelDist in minD..maxD
        } else {
            signedPixelDist in -42f..stats.attackRange.toFloat()
        }
    }

    if (inBox.isEmpty()) return emptyList()

    val isArea = stats.isAreaAttack || stats.isLongDistance || stats.isOmniStrike
    return if (isArea) {
        inBox
    } else {
        val nearest = inBox.minByOrNull { idx -> abs(targetXProvider(idx) - attackerX) }
        listOfNotNull(nearest)
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

private fun loadBasicBattleBackground(context: Context): ImageBitmap? {
    val imageExts = setOf("png", "jpg", "jpeg", "webp")
    val directCandidates = listOf(
        "bg/bg000.png",
        "bg/bg_000.png",
        "bg/000.png",
        "bg/bg0.png",
        "bg/basic.png",
        "battle/bg/bg000.png",
        "battle/bg/bg_000.png",
        "battle/bg/000.png",
        "battle/bg000.png",
        "backgrounds/bg000.png",
        "backgrounds/000.png",
        "solos/bg000.png",
        "solos/bg.png",
        "bg000.png"
    )

    for (path in directCandidates) {
        val bmp = runCatching {
            context.assets.open(path).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
        if (bmp != null) return bmp.asImageBitmap()
    }

    val scanDirs = listOf("bg", "battle/bg", "battle", "backgrounds", "solos", "")
    for (dir in scanDirs) {
        val files = runCatching { context.assets.list(dir)?.toList() }.getOrNull().orEmpty()
        val matched = files
            .filter { fn ->
                val ext = fn.substringAfterLast('.', "").lowercase(Locale.US)
                val base = fn.substringBeforeLast('.').lowercase(Locale.US)
                ext in imageExts && (base.startsWith("bg") || base == "000" || base.contains("stage"))
            }
            .sorted()
            .firstOrNull()

        if (matched != null) {
            val fullPath = if (dir.isEmpty()) matched else "$dir/$matched"
            val bmp = runCatching {
                context.assets.open(fullPath).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bmp != null) return bmp.asImageBitmap()
        }
    }

    return null
}
