package com.hina.tbcbook.ui.story

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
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
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.hina.tbcbook.ui.common.TbcComicActionButton
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private const val WORLD_WIDTH_UNITS = 5700f
private const val WORLD_SPAWN_LEFT_X = 36f
private const val WORLD_MIN_X = 110f
private const val WORLD_MAX_X = WORLD_WIDTH_UNITS - 120f
private const val BOSS_SPAWN_RIGHT_X = 4600f
private const val MOB_SPAWN_RIGHT_X = 4900f
private const val BOSS_BODY_BLOCK_GAP_PX = 76f
private const val TBC_VIEW_HEIGHT_UNITS = 540f
private const val KNOCKBACK_DURATION_FRAMES = 12f
private const val KNOCKBACK_SPEED_UNITS_PER_SEC = 340f
private const val PLAYER_FATAL_LAUNCH_SPEED_PER_SEC = 1080f
private const val ENEMY_DYING_DURATION_SEC = 2.0f

// Cấu hình Cost & Thời gian trận đấu
private const val MAX_WALLET_COST = 1500
private const val COST_REGEN_PER_SEC = 50f
private const val MATCH_TIME_LIMIT_SEC = 300f // 5 phút tối đa cho mỗi trận

// Hằng số Slow-motion & Zoom khi Boss chết
private const val BOSS_DEATH_SLOWMO_FACTOR = 0.62f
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

    // Lấy username mà người chơi đã đặt
    val resolvedPlayerName = remember(context, playerUsername) {
        StoryUnitStatsResolver.resolvePlayerDisplayName(context, playerUsername)
    }

    // Fallback đọc enemy.tsv nếu caller chưa truyền vào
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

    // 1. Chỉ số gốc của Bahamut Form 2 (ID 25, Form 2)
    val bahamutStats = remember(catGroups) {
        StoryUnitStatsResolver.resolveBahamutForm2Stats(catGroups)
    }

    // 2. Chỉ số Level 1 & Form 1 của 5 Normal Cat đầu tiên (ID 0..4)
    val normalCatSlots = remember(catGroups) {
        StoryUnitStatsResolver.resolveFirstFiveNormalCats(catGroups)
    }

    // 3. Đội hình Boss & Quái nhỏ của màn chơi
    val stageRoster = remember(session, effectiveEnemies) {
        StoryUnitStatsResolver.resolveStageRoster(session, effectiveEnemies)
    }

    // 4. Thông tin & Icon phần thưởng EVA 02 (Form 1 - Unit #414)
    val eva02Stats = remember(catGroups) {
        StoryUnitStatsResolver.resolveEva02Form1Stats(catGroups)
    }

    // Trạng thái trận đấu, tạm dừng & xác nhận thoát
    var battleAttemptSeed by remember { mutableIntStateOf(0) }
    var outcome by remember(battleAttemptSeed) { mutableStateOf(BattleOutcome.ONGOING) }
    var isPaused by remember(battleAttemptSeed) { mutableStateOf(false) }
    var showExitConfirmDialog by remember(battleAttemptSeed) { mutableStateOf(false) }
    var showBossIntroBanner by remember(battleAttemptSeed) { mutableStateOf(true) }
    var isExitingWithBlackout by remember { mutableStateOf(false) }

    // Bật nhạc nền (BGM) khi bắt đầu trận đấu
    LaunchedEffect(battleAttemptSeed) {
        battleMusic.startBattleBgm()
        showBossIntroBanner = true
        delay(2400L)
        showBossIntroBanner = false
    }

    // Đồng bộ tạm dừng BGM khi mở menu tạm dừng
    LaunchedEffect(isPaused, outcome) {
        if (outcome == BattleOutcome.ONGOING) {
            battleMusic.setBattleBgmPaused(isPaused)
        }
    }

    // Cost túi tiền (Max 1500, +50/s) & Thời gian trận đấu (tối đa 5 phút = 300s)
    var currentWalletCostFloat by remember(battleAttemptSeed) { mutableFloatStateOf(150f) }
    var remainingMatchTimeSec by remember(battleAttemptSeed) { mutableFloatStateOf(MATCH_TIME_LIMIT_SEC) }

    // Trạng thái chiến đấu của Bahamut Form 2
    var playerHp by remember(battleAttemptSeed, bahamutStats.maxHp) {
        mutableIntStateOf(bahamutStats.maxHp)
    }
    var playerRemainingKbs by remember(battleAttemptSeed, bahamutStats.knockbacks) {
        mutableIntStateOf(bahamutStats.knockbacks)
    }
    var playerState by remember(battleAttemptSeed) {
        mutableStateOf(UnitCombatState.IDLE)
    }
    var playerWorldX by remember(battleAttemptSeed) { mutableFloatStateOf(460f) }
    var cameraWorldX by remember(battleAttemptSeed) { mutableFloatStateOf(120f) }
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

    // Thời gian cooldown còn lại (giây) của từng slot mèo
    val cooldownRemainingMap = remember(battleAttemptSeed) { mutableStateMapOf<Int, Float>() }

    // Danh sách mèo đồng minh & kẻ địch (Boss + quái nhỏ)
    val summonedUnits = remember(battleAttemptSeed) { mutableStateListOf<SummonedStoryUnit>() }
    val activeEnemies = remember(battleAttemptSeed) { mutableStateListOf<ActiveEnemyUnit>() }
    val floatingTexts = remember(battleAttemptSeed) { mutableStateListOf<FloatingCombatText>() }
    var nextInstanceId by remember(battleAttemptSeed) { mutableLongStateOf(10L) }

    // Khởi tạo Boss ở tận cùng bên phải bản đồ rộng ngay khi bắt đầu trận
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

    // Nạp nền cơ bản
    var basicBgBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        basicBgBitmap = withContext(Dispatchers.IO) {
            loadBasicBattleBackground(context)
        }
    }

    // Nạp animation của Bahamut Form 2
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

    // Nạp animation Form 1 của 5 Normal Cat đầu tiên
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

    // Nạp animation của Boss & Quái nhỏ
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

    // Nạp Icon của Bahamut Form 2, 5 Normal Cat, Boss và EVA 02 Form 1 (#414)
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

    // Điều khiển di chuyển bằng cách chạm nửa màn hình Trái / Phải
    var touchMoveDirection by remember(battleAttemptSeed) { mutableIntStateOf(0) }

    val activeMoveDir = if (outcome == BattleOutcome.ONGOING && !isPaused) {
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

    // Vòng lặp mô phỏng trận chiến (1 range = 1 pixel trên màn hình)
    LaunchedEffect(battleAttemptSeed, bahamutStats, stageRoster) {
        var lastNanos = 0L
        var mobSpawnTimerSec = 2.6f
        var mobCycleIndex = 0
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
                // Nhân vật chính chết: phát âm thanh NGAY KHI MÁU VỀ 0
                combatSfx.playPlayerKoSfx()
                playerState = UnitCombatState.DYING
                facingRight = true
                touchMoveDirection = 0
                currentAnimFrame = 0f
                playerFiredHits = emptySet()
                playerKoReachedEdge = false
                playerKoDarkenProgress = 0f
                outcome = BattleOutcome.PLAYER_DYING_CINEMATIC
                battleMusic.stopBattleBgm()
                return
            }

            val totalKbs = bahamutStats.knockbacks.coerceAtLeast(1)
            val thresholdHp = ((playerRemainingKbs - 1).toFloat() / totalKbs.toFloat()) * bahamutStats.maxHp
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
                // Quái bắt đầu animation nảy & bốc hơi; âm thanh quái chết chỉ vang lên khi bốc hơi xong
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
                    val isBossDyingSlowMo = outcome == BattleOutcome.BOSS_DYING_CINEMATIC
                    val simDt = if (isBossDyingSlowMo) rawDt * BOSS_DEATH_SLOWMO_FACTOR else rawDt
                    val dtFrames = simDt * 30f
                    val worldToPixelScale = if (viewportHeightPx > 0f) {
                        (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS).coerceAtLeast(0.5f)
                    } else {
                        1f
                    }
                    val bodyBlockGapWorld = BOSS_BODY_BLOCK_GAP_PX / worldToPixelScale

                    // Cập nhật popup sát thương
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
                        val nextTime = (remainingMatchTimeSec - rawDt).coerceAtLeast(0f)
                        remainingMatchTimeSec = nextTime
                        if (nextTime <= 0f) {
                            outcome = BattleOutcome.DEFEAT_TIMEOUT
                            battleMusic.playLoseMusic()
                        }

                        currentWalletCostFloat = (currentWalletCostFloat + COST_REGEN_PER_SEC * rawDt)
                            .coerceIn(0f, MAX_WALLET_COST.toFloat())

                        // Giảm cooldown của 5 slot Normal Cat & phát SFX khi hồi xong
                        if (cooldownRemainingMap.isNotEmpty()) {
                            val keys = cooldownRemainingMap.keys.toList()
                            for (id in keys) {
                                val rem = cooldownRemainingMap[id] ?: continue
                                val next = rem - rawDt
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
                            mobSpawnTimerSec -= rawDt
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
                        // Nhân vật chính chết: bị knockback lao thẳng lùi đến tận cuối cùng map bên trái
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
                                        for (tIdx in targets.sortedDescending()) {
                                            applyDamageToEnemy(tIdx, hit.baseDamage)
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
                                    .coerceAtLeast(WORLD_SPAWN_LEFT_X)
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
                                    // Quái đã hoàn toàn bốc hơi -> lúc này mới phát âm thanh quái chết!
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

                    // 6. Camera bám theo Bahamut (hoặc zoom vào Boss khi Boss chết / bám theo Bahamut văng về mép trái)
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
                            val lookAhead = if (facingRight) 115f else -70f
                            val desiredCamX = (playerWorldX - visibleWorldWidth * 0.36f + lookAhead)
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
        if (showExitConfirmDialog) {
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
        // 1. Sân khấu 2D + Lớp cảm ứng chạm nửa màn hình Trái / Phải để di chuyển
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(outcome, isPaused) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (outcome != BattleOutcome.ONGOING || isPaused) {
                            touchMoveDirection = 0
                            return@awaitEachGesture
                        }
                        touchMoveDirection = if (down.position.x < size.width * 0.5f) -1 else 1
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val activeChange = event.changes.firstOrNull { it.pressed }
                                if (activeChange == null || outcome != BattleOutcome.ONGOING || isPaused) {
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

            // Vẽ nền cơ bản cuộn ngang đồng bộ với mức zoom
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

            // Vẽ Bahamut Form 2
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
            }

            // Vẽ Boss & Quái nhỏ (quay mặt sang trái khi đi sang trái)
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

            // Vẽ popup sát thương & KB nổi lên khi giao chiến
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

        // Lớp tối dần màn hình tông ấm nâu đen khi nhân vật chính bị văng tới mép trái bản đồ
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
                // CỤM BÊN TRÁI: BAHAMUT (TÊN = USERNAME) + HP + CHỈ SỐ COST #### / #### TO RÕ DƯỚI ICON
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

                        val hpRatio = (playerHp.toFloat() / bahamutStats.maxHp.coerceAtLeast(1).toFloat())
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
                                                    colors = listOf(Color(0xFF28DF66), Color(0xFF8CFF52))
                                                )
                                            )
                                    )
                                }

                                TbcOutlinedText(
                                    text = "$playerHp/${bahamutStats.maxHp}",
                                    fontSize = 9.5.sp,
                                    fillColor = Color.White,
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 2.2.dp,
                                    textAlign = TextAlign.Start
                                )
                            }
                        }
                    }

                    TbcOutlinedText(
                        text = "$currentCostInt / $MAX_WALLET_COST",
                        fontSize = 16.sp,
                        fillColor = Color(0xFFFFEA00),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 3.dp,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }

                // CỤM CHÍNH GIỮA BÊN TRÊN: NÚT 2 DẤU GẠCH DỌC (||) + BỘ ĐẾM NGƯỢC 05:00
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

                // CỤM BÊN PHẢI: THANH HP BOSS + ICON BOSS ĐẨY SÁT SANG PHẢI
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

        // Banner cảnh báo Boss xuất hiện đầu trận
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

        // 3. Hàng 5 slot Normal Cat nguyên bản (không viền, chỉ kèm giá Cost) ở giữa cạnh dưới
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
                normalCatSlots.forEach { catStats ->
                    val remainingSec = cooldownRemainingMap[catStats.unitId] ?: 0f
                    val canAfford = currentCostInt >= catStats.summonCost
                    NormalCatSummonSlot(
                        stats = catStats,
                        icon = normalCatIcons[catStats.unitId],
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
                                remainingSec <= 0f &&
                                currentWalletCostFloat >= catStats.summonCost
                            ) {
                                currentWalletCostFloat = (currentWalletCostFloat - catStats.summonCost)
                                    .coerceAtLeast(0f)
                                cooldownRemainingMap[catStats.unitId] = catStats.cooldownSeconds
                                combatSfx.playUnitBuySfx {
                                    storyAudio.playSummonSfx()
                                }
                                summonedUnits.add(
                                    SummonedStoryUnit(
                                        instanceId = nextInstanceId++,
                                        stats = catStats,
                                        worldX = WORLD_SPAWN_LEFT_X,
                                        currentHp = catStats.maxHp,
                                        remainingKbs = catStats.knockbacks,
                                        state = UnitCombatState.WALK,
                                        animFrame = 0f,
                                        facingRight = true
                                    )
                                )
                            }
                        }
                    )
                }
            }
        }

        // 4. Menu Tạm dừng khi nhấn vào nút 2 dấu gạch dọc (||)
        AnimatedVisibility(
            visible = isPaused && outcome == BattleOutcome.ONGOING && !showExitConfirmDialog,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.90f),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 270.dp, max = 330.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xF0291A09), Color(0xF0140C04))
                        )
                    )
                    .border(2.5.dp, TbcPalette.GoldTop, RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TbcOutlinedText(
                    text = "TẠM DỪNG",
                    fontSize = 22.sp,
                    fillColor = TbcPalette.GoldTop,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 3.2.dp
                )

                TbcComicActionButton(
                    label = if (isMuted) "ÂM THANH: TẮT" else "ÂM THANH: BẬT",
                    onClick = {
                        storyAudio.playStoryTapSfx()
                        onToggleMute()
                    },
                    topColor = TbcPalette.CreamTop,
                    botColor = TbcPalette.CreamBot,
                    textColor = Color.White,
                    fontSize = 13.sp,
                    cornerRadius = 10.dp,
                    horizontalPadding = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                )

                TbcComicActionButton(
                    label = "THOÁT",
                    onClick = {
                        storyAudio.playStoryTapSfx()
                        showExitConfirmDialog = true
                    },
                    topColor = Color(0xFFFF7043),
                    botColor = Color(0xFFD32F2F),
                    textColor = Color.White,
                    fontSize = 13.sp,
                    cornerRadius = 10.dp,
                    horizontalPadding = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                )

                TbcComicActionButton(
                    label = "TIẾP TỤC",
                    onClick = {
                        storyAudio.playStoryTapSfx()
                        isPaused = false
                    },
                    topColor = TbcPalette.GoldTop,
                    botColor = TbcPalette.OrangeHot,
                    textColor = Color.White,
                    fontSize = 13.sp,
                    cornerRadius = 10.dp,
                    horizontalPadding = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                )
            }
        }

        // 5. Hộp thoại thông báo xác nhận khi nhấn nút Thoát
        AnimatedVisibility(
            visible = showExitConfirmDialog,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.90f),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 290.dp, max = 360.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xF52A0A0E), Color(0xF5140507))
                        )
                    )
                    .border(2.5.dp, Color(0xFFFF5252), RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TbcOutlinedText(
                    text = "THÔNG BÁO",
                    fontSize = 21.sp,
                    fillColor = Color(0xFFFFD54F),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 3.2.dp
                )

                Text(
                    text = "Bạn có chắc muốn thoát trận đấu và quay về sảnh không?",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TbcComicActionButton(
                        label = "Ở LẠI",
                        onClick = {
                            storyAudio.playStoryTapSfx()
                            showExitConfirmDialog = false
                        },
                        topColor = TbcPalette.CreamTop,
                        botColor = TbcPalette.CreamBot,
                        textColor = Color.White,
                        fontSize = 12.sp,
                        cornerRadius = 10.dp,
                        horizontalPadding = 18.dp,
                        modifier = Modifier.height(36.dp)
                    )

                    TbcComicActionButton(
                        label = "ĐỒNG Ý THOÁT",
                        onClick = {
                            storyAudio.playStoryTapSfx()
                            showExitConfirmDialog = false
                            isPaused = false
                            battleMusic.stopBattleBgm()
                            onExitToStoryMode()
                        },
                        topColor = Color(0xFFFF7043),
                        botColor = Color(0xFFD32F2F),
                        textColor = Color.White,
                        fontSize = 12.sp,
                        cornerRadius = 10.dp,
                        horizontalPadding = 16.dp,
                        modifier = Modifier.height(36.dp)
                    )
                }
            }
        }

        // 6. Giao diện Chiến thắng WIN hoành tráng + Nút XÁC NHẬN tĩnh không animation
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

        // 7. Giao diện Thất bại LOST giữ nguyên bố cục nhưng đồng bộ tông màu The Battle Cats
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

        // 8. Màn che tối dần sang đen khi nhấn XÁC NHẬN quay về giao diện chọn Stage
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

/**
 * Tính điểm SCORE (0 -> 10000):
 * - Thắng với đủ 5 phút (300s) và đầy máu = 10000 điểm.
 * - Giảm tỷ lệ theo thời gian tiêu tốn (50%) và lượng máu đã mất (50%).
 */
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

/**
 * Giao diện Chiến thắng WIN ấn tượng:
 * - Tia hào quang mặt trời xoay, vòng sóng xung kích bung tỏa, flash ánh kim và rung nhẹ khi chữ WIN đập xuống.
 * - Danh sách phần thưởng EVA 02 (Form 1) trượt vào giữa 2 đường kẻ ngang (không đóng khung).
 * - Điểm SCORE chạy từng số nhanh (chạm 1 lần để nhảy thẳng tới tổng điểm).
 * - XP đóng dấu mạnh kèm âm thanh nhận thưởng + nút XÁC NHẬN tĩnh (không animation).
 */
@Composable
private fun VictoryResultsOverlay(
    rewardUnitName: String,
    rewardUnitId: Int,
    rewardFormNumber: Int,
    rewardIcon: ImageBitmap?,
    finalScore: Int,
    earnedXp: Int,
    onPlayWhooshSfx: () -> Unit,
    onPlayXpStampSfx: () -> Unit,
    onConfirm: () -> Unit
) {
    val density = LocalDensity.current

    val backdropAlpha = remember { Animatable(0f) }
    val impactFlashAlpha = remember { Animatable(0f) }
    val shockwaveProgress = remember { Animatable(0f) }
    val winScale = remember { Animatable(3.1f) }
    val winAlpha = remember { Animatable(0f) }
    val winShake = remember { Animatable(0f) }
    val winSlideUpProgress = remember { Animatable(0f) }

    val listDividerAlpha = remember { Animatable(0f) }
    val rewardSlideProgress = remember { Animatable(0f) }
    val scoreRollProgress = remember { Animatable(0f) }
    val xpStampScale = remember { Animatable(2.85f) }
    val xpStampAlpha = remember { Animatable(0f) }

    var isSkippedToFinal by remember { mutableStateOf(false) }
    var xpStampedDone by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "winResultsEpicGlow")
    val auraPulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraPulse"
    )
    val sunbeamRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sunbeamRotation"
    )
    val sparkleCycle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sparkleCycle"
    )

    LaunchedEffect(isSkippedToFinal) {
        if (isSkippedToFinal) {
            backdropAlpha.snapTo(0.86f)
            impactFlashAlpha.snapTo(0f)
            shockwaveProgress.snapTo(1f)
            winAlpha.snapTo(1f)
            winScale.snapTo(1f)
            winShake.snapTo(0f)
            winSlideUpProgress.snapTo(1f)
            listDividerAlpha.snapTo(1f)
            rewardSlideProgress.snapTo(1f)
            scoreRollProgress.snapTo(1f)
            if (!xpStampedDone) {
                xpStampedDone = true
                xpStampAlpha.snapTo(1f)
                xpStampScale.snapTo(1.22f)
                onPlayXpStampSfx()
                xpStampScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessHigh)
                )
            }
            return@LaunchedEffect
        }

        // Bước 1: Màn hình tối lại + Chữ WIN đập mạnh từ trên xuống kèm flash & vòng sóng xung kích
        launch {
            backdropAlpha.animateTo(0.86f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            winAlpha.animateTo(1f, tween(140))
        }
        winScale.animateTo(
            targetValue = 1.0f,
            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
        )
        // Khoảnh khắc đập xuống
        launch {
            impactFlashAlpha.snapTo(0.55f)
            impactFlashAlpha.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
        }
        launch {
            shockwaveProgress.snapTo(0f)
            shockwaveProgress.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
        }
        launch {
            winShake.snapTo(1f)
            winShake.animateTo(0f, tween(280, easing = LinearEasing))
        }
        delay(680L)

        // Bước 2: Chữ WIN trượt lên trên + hiện tiêu đề RESULTS và 2 đường kẻ ngang
        onPlayWhooshSfx()
        launch {
            winSlideUpProgress.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        }
        delay(220L)
        listDividerAlpha.animateTo(1f, tween(280))

        // Bước 3: Phần thưởng EVA 02 (Form 1) trượt ngang mượt mà vào danh sách
        onPlayWhooshSfx()
        rewardSlideProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
        )

        // Bước 4: Điểm SCORE chạy từng số nhanh (~3.4 giây)
        onPlayWhooshSfx()
        scoreRollProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 3400, easing = FastOutSlowInEasing)
        )

        // Bước 5: Đập số XP nhận được xuống như đóng dấu + âm thanh nhận phần thưởng
        if (!xpStampedDone) {
            xpStampedDone = true
            xpStampAlpha.snapTo(1f)
            onPlayXpStampSfx()
            xpStampScale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessHigh)
            )
        }
    }

    val displayedScore = (finalScore * scoreRollProgress.value).roundToInt().coerceIn(0, finalScore)
    val slideOffsetPx = with(density) { (-118).dp.toPx() } * winSlideUpProgress.value
    val winFinalScale = winScale.value * (1f - 0.14f * winSlideUpProgress.value)
    val rewardSlideOffsetX = with(density) { 120.dp.toPx() } * (1f - rewardSlideProgress.value)
    val shakeJitterX = sin(winShake.value * Math.PI * 6.0).toFloat() * 9f * winShake.value
    val shakeJitterY = cos(winShake.value * Math.PI * 5.0).toFloat() * 6f * winShake.value

    val tapInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1A0F03).copy(alpha = backdropAlpha.value),
                        Color(0xFF0E0702).copy(alpha = (backdropAlpha.value + 0.06f).coerceIn(0f, 1f))
                    )
                )
            )
            .clickable(
                interactionSource = tapInteraction,
                indication = null,
                onClick = {
                    if (!xpStampedDone && !isSkippedToFinal) {
                        isSkippedToFinal = true
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        // Hạt sáng vàng lấp lánh bay lên toàn màn hình
        Canvas(modifier = Modifier.fillMaxSize()) {
            val particleCount = 24
            for (i in 0 until particleCount) {
                val seed = (i * 73 + 19) % 100
                val xRatio = seed / 100f
                val phase = (sparkleCycle + (i * 0.137f)) % 1f
                val px = size.width * xRatio + sin(phase * Math.PI * 2.0 + i).toFloat() * 14.dp.toPx()
                val py = size.height * (1.05f - phase * 1.15f)
                val alpha = (sin(phase * Math.PI).toFloat() * 0.72f).coerceIn(0f, 1f)
                val r = (2.2f + (i % 3) * 1.2f).dp.toPx()
                drawCircle(
                    color = if (i % 2 == 0) Color(0xFFFFEA00).copy(alpha = alpha) else Color(0xFFFFAB40).copy(alpha = alpha),
                    radius = r,
                    center = Offset(px, py)
                )
            }
        }

        // 1. Cụm chữ WIN hoành tráng ở giữa -> trượt lên trên cùng
        Box(
            modifier = Modifier.graphicsLayer {
                translationX = shakeJitterX
                translationY = slideOffsetPx + shakeJitterY
                scaleX = winFinalScale
                scaleY = winFinalScale
                alpha = winAlpha.value
            },
            contentAlignment = Alignment.Center
        ) {
            // Tia hào quang mặt trời xoay + 2 vòng sóng xung kích bung tỏa
            Canvas(
                modifier = Modifier
                    .size(280.dp)
                    .graphicsLayer {
                        scaleX = auraPulse
                        scaleY = auraPulse
                    }
            ) {
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val maxR = size.minDimension * 0.5f

                // Radial glow ấm rực rỡ
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xCCFFE57F),
                            Color(0x55FF9100),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxR
                    ),
                    radius = maxR,
                    center = center
                )

                // 16 tia sáng mặt trời xoay
                rotate(degrees = sunbeamRotation, pivot = center) {
                    val rayCount = 16
                    for (rIdx in 0 until rayCount) {
                        val angleDeg = rIdx * (360f / rayCount)
                        rotate(degrees = angleDeg, pivot = center) {
                            drawLine(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x66FFF59D),
                                        Color.Transparent
                                    ),
                                    startY = center.y,
                                    endY = center.y - maxR * 0.96f
                                ),
                                start = center,
                                end = Offset(center.x, center.y - maxR * 0.96f),
                                strokeWidth = 8.dp.toPx()
                            )
                        }
                    }
                }

                // 2 vòng sóng xung kích bung ra lúc WIN đập xuống
                val sw = shockwaveProgress.value
                if (sw in 0.01f..0.99f) {
                    val ringAlpha = (1f - sw).pow(1.4f) * 0.85f
                    drawCircle(
                        color = Color(0xFFFFEA00).copy(alpha = ringAlpha),
                        radius = maxR * (0.28f + sw * 0.72f),
                        center = center,
                        style = Stroke(width = (5f * (1f - sw) + 1.5f).dp.toPx())
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = ringAlpha * 0.75f),
                        radius = maxR * (0.18f + sw * 0.54f),
                        center = center,
                        style = Stroke(width = (3f * (1f - sw) + 1f).dp.toPx())
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TbcOutlinedText(
                    text = "★",
                    fontSize = 30.sp,
                    fillColor = Color(0xFFFFAB00),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 3.4.dp
                )
                TbcOutlinedText(
                    text = "WIN",
                    fontSize = 60.sp,
                    fillColor = Color(0xFFFFEA00),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 5.0.dp
                )
                TbcOutlinedText(
                    text = "★",
                    fontSize = 30.sp,
                    fillColor = Color(0xFFFFAB00),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 3.4.dp
                )
            }
        }

        // 2. Bố cục danh sách kết quả không đóng khung (RESULTS -> Đường kẻ -> Phần thưởng -> Đường kẻ -> SCORE -> XP)
        Column(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .padding(top = 44.dp)
                .graphicsLayer {
                    alpha = listDividerAlpha.value
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TbcOutlinedText(
                text = "RESULTS",
                fontSize = 14.sp,
                fillColor = Color(0xFFFFE082),
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.4.dp
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Đường kẻ ngang trên
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                TbcPalette.GoldTop,
                                Color.Transparent
                            )
                        )
                    )
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Hàng phần thưởng trượt ngang rõ ràng, KHÔNG đóng khung
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .graphicsLayer {
                        translationX = rewardSlideOffsetX
                        alpha = rewardSlideProgress.value
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (rewardIcon != null) {
                        Image(
                            bitmap = rewardIcon,
                            contentDescription = "$rewardUnitName (Form $rewardFormNumber)",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(width = 52.dp, height = 40.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF5252)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$rewardUnitId",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    TbcOutlinedText(
                        text = "$rewardUnitName (Form $rewardFormNumber)",
                        fontSize = 16.sp,
                        fillColor = Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.6.dp,
                        textAlign = TextAlign.Start
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TbcOutlinedText(
                        text = "#${String.format(Locale.US, "%03d", rewardUnitId)}",
                        fontSize = 14.sp,
                        fillColor = Color(0xFFFFE082),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.4.dp
                    )
                    TbcOutlinedText(
                        text = "NEW",
                        fontSize = 14.sp,
                        fillColor = Color(0xFFFFD54F),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.4.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Đường kẻ ngang dưới
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                TbcPalette.GoldTop,
                                Color.Transparent
                            )
                        )
                    )
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Dòng SCORE chạy từng số nhanh
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TbcOutlinedText(
                    text = "SCORE:",
                    fontSize = 16.sp,
                    fillColor = Color(0xFFFFE082),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.6.dp
                )
                TbcOutlinedText(
                    text = "$displayedScore",
                    fontSize = 23.sp,
                    fillColor = Color.White,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 3.0.dp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Dòng XP đập xuống như đóng dấu (mặc định 2000 XP + SCORE * 2)
            Row(
                modifier = Modifier.graphicsLayer {
                    scaleX = xpStampScale.value
                    scaleY = xpStampScale.value
                    alpha = xpStampAlpha.value
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TbcOutlinedText(
                    text = "XP NHẬN ĐƯỢC:",
                    fontSize = 18.sp,
                    fillColor = Color.White,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.8.dp
                )
                TbcOutlinedText(
                    text = "+$earnedXp XP",
                    fontSize = 28.sp,
                    fillColor = Color(0xFFFFD54F),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 3.4.dp
                )
            }
        }

        // Flash ánh kim thoáng qua lúc chữ WIN đập xuống
        if (impactFlashAlpha.value > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFFFF8E1).copy(alpha = impactFlashAlpha.value))
            )
        }

        // 3. Nút XÁC NHẬN tĩnh ở góc dưới bên phải — KHÔNG có animation
        if (xpStampedDone) {
            StaticVictoryConfirmButton(
                label = "XÁC NHẬN",
                onClick = onConfirm,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 22.dp, bottom = 18.dp)
                    .height(38.dp)
            )
        }
    }
}

/**
 * Nút XÁC NHẬN tĩnh hoàn toàn (không scale/fade/bounce animation) theo phong cách comic của The Battle Cats.
 */
@Composable
private fun StaticVictoryConfirmButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val staticInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(TbcPalette.GoldTop, TbcPalette.OrangeHot)
                )
            )
            .border(2.4.dp, TbcPalette.Ink, RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = staticInteraction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        TbcOutlinedText(
            text = label,
            fontSize = 14.sp,
            fillColor = Color.White,
            outlineColor = TbcPalette.Ink,
            strokeWidthDp = 2.6.dp
        )
    }
}

/**
 * Giao diện Thất bại LOST giữ nguyên bố cục khung thẻ + 2 nút bên dưới,
 * nhưng dùng tông màu chủ đạo của The Battle Cats (Nâu gỗ đậm, Vàng hổ phách, Đỏ cam & Viền mực đen).
 */
@Composable
private fun BattleCatsLostOverlay(
    reasonText: String,
    onRestart: () -> Unit,
    onBackToStageSelect: () -> Unit
) {
    val panelAlpha = remember { Animatable(0f) }
    val bannerScale = remember { Animatable(0.92f) }

    LaunchedEffect(Unit) {
        launch {
            panelAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        bannerScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xE81A0E06),
                        Color(0xF2261408),
                        Color(0xF6120803)
                    )
                )
            )
            .graphicsLayer { alpha = panelAlpha.value },
        contentAlignment = Alignment.Center
    ) {
        // Dải họa tiết chéo mờ tông vàng hổ phách đặc trưng của The Battle Cats
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stripeColor = Color(0x12FFB300)
            val step = 42.dp.toPx()
            var x = -size.height
            while (x < size.width + size.height) {
                drawLine(
                    color = stripeColor,
                    start = Offset(x, 0f),
                    end = Offset(x + size.height * 0.65f, size.height),
                    strokeWidth = 10.dp.toPx()
                )
                x += step
            }
        }

        Column(
            modifier = Modifier
                .widthIn(min = 340.dp, max = 460.dp)
                .graphicsLayer {
                    scaleX = bannerScale.value
                    scaleY = bannerScale.value
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Nhãn nhỏ phía trên
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 5.dp)
                        .background(Color(0xFFE53935))
                        .border(1.dp, TbcPalette.Ink)
                )
                TbcOutlinedText(
                    text = "MISSION FAILED",
                    fontSize = 12.sp,
                    fillColor = TbcPalette.GoldTop,
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.4.dp
                )
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 5.dp)
                        .background(Color(0xFFE53935))
                        .border(1.dp, TbcPalette.Ink)
                )
            }

            // Bảng tiêu đề LOST giữ nguyên bố cục, tông màu comic The Battle Cats
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xF5381D0C),
                                Color(0xF5211005)
                            )
                        )
                    )
                    .border(2.8.dp, TbcPalette.Ink, RoundedCornerShape(12.dp))
                    .padding(2.dp)
                    .border(1.5.dp, TbcPalette.GoldTop, RoundedCornerShape(10.dp))
            ) {
                // Thanh nhấn đỏ viền mực bên cạnh trái
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(8.dp)
                        .height(76.dp)
                        .background(Color(0xFFE53935))
                        .border(1.2.dp, TbcPalette.Ink)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TbcOutlinedText(
                        text = "LOST",
                        fontSize = 44.sp,
                        fillColor = Color(0xFFFF5252),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 4.2.dp
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .height(1.8.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        TbcPalette.GoldTop,
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    TbcOutlinedText(
                        text = reasonText,
                        fontSize = 11.5.sp,
                        fillColor = Color(0xFFFFF3E0),
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.2.dp
                    )
                }
            }

            // Hàng 2 nút QUAY LẠI & RESTART giữ nguyên vị trí, dùng nút comic của The Battle Cats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TbcComicActionButton(
                    label = "QUAY LẠI",
                    onClick = onBackToStageSelect,
                    topColor = TbcPalette.CreamTop,
                    botColor = TbcPalette.CreamBot,
                    textColor = Color.White,
                    fontSize = 13.5.sp,
                    cornerRadius = 10.dp,
                    horizontalPadding = 16.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                )

                TbcComicActionButton(
                    label = "RESTART",
                    onClick = onRestart,
                    topColor = TbcPalette.GoldTop,
                    botColor = TbcPalette.OrangeHot,
                    textColor = Color.White,
                    fontSize = 13.5.sp,
                    cornerRadius = 10.dp,
                    horizontalPadding = 16.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                )
            }
        }
    }
}

/**
 * Quỹ đạo nảy knockback 3 nhịp thấp dần mượt mà trong đúng 2.0 giây (không xoay tròn).
 */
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

@Composable
private fun PauseBarsButton(
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessHigh),
        label = "pauseBarsScale"
    )

    Box(
        modifier = Modifier
            .size(width = 42.dp, height = 32.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(9.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(TbcPalette.GoldTop, TbcPalette.OrangeHot)
                )
            )
            .border(2.2.dp, TbcPalette.Ink, RoundedCornerShape(9.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.5.dp)
                    .height(15.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(Color.White)
                    .border(1.dp, TbcPalette.Ink, RoundedCornerShape(1.5.dp))
            )
            Box(
                modifier = Modifier
                    .width(4.5.dp)
                    .height(15.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(Color.White)
                    .border(1.dp, TbcPalette.Ink, RoundedCornerShape(1.5.dp))
            )
        }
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

@Composable
private fun NormalCatSummonSlot(
    stats: StoryUnitStats,
    icon: ImageBitmap?,
    remainingCooldownSec: Float,
    canAfford: Boolean,
    onLockedTap: () -> Unit,
    onSummon: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val isCoolingDown = remainingCooldownSec > 0f
    val isReady = !isCoolingDown && canAfford
    val chargeProgress = if (isCoolingDown && stats.cooldownSeconds > 0f) {
        (1f - (remainingCooldownSec / stats.cooldownSeconds)).coerceIn(0f, 1f)
    } else {
        1f
    }

    val tapPulseScale = remember { Animatable(1f) }
    val holdScale by animateFloatAsState(
        targetValue = if (pressed && isReady) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessHigh),
        label = "catSlotHoldScale"
    )
    val combinedScale = holdScale * tapPulseScale.value

    val dimIconColorFilter = remember {
        val matrix = ColorMatrix().apply {
            setToScale(0.42f, 0.42f, 0.42f, 1f)
        }
        ColorFilter.colorMatrix(matrix)
    }

    Box(
        modifier = Modifier
            .size(width = 64.dp, height = 50.dp)
            .graphicsLayer {
                scaleX = combinedScale
                scaleY = combinedScale
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    if (isReady) {
                        scope.launch {
                            tapPulseScale.stop()
                            tapPulseScale.snapTo(0.84f)
                            tapPulseScale.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = 0.46f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                        onSummon()
                    } else if (isCoolingDown) {
                        onLockedTap()
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = stats.displayName,
                contentScale = ContentScale.Fit,
                colorFilter = if (!isReady) dimIconColorFilter else null,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = String.format(Locale.US, "%03d", stats.unitId),
                color = if (!isReady) Color.Gray else Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 2.dp, bottom = if (isCoolingDown) 6.dp else 0.dp)
        ) {
            TbcOutlinedText(
                text = "${stats.summonCost}",
                fontSize = 10.sp,
                fillColor = if (canAfford) Color(0xFFFFEA00) else Color(0xFFFF6E6E),
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 2.3.dp
            )
        }

        if (isCoolingDown) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 3.dp, vertical = 1.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.Black)
                    .border(0.8.dp, Color(0xFF141824), RoundedCornerShape(2.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(chargeProgress)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFF0077FF), Color(0xFF29D4FF))
                            )
                        )
                )
            }
        }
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
