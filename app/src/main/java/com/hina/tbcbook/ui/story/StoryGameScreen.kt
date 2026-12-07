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
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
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
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

// Mở rộng bản đồ gấp 3 lần hiện tại (1900 -> 5700)
private const val WORLD_WIDTH_UNITS = 5700f
private const val WORLD_SPAWN_LEFT_X = 36f
private const val WORLD_MIN_X = 110f
private const val WORLD_MAX_X = WORLD_WIDTH_UNITS - 120f
private const val BOSS_SPAWN_RIGHT_X = 4600f
private const val MOB_SPAWN_RIGHT_X = 4900f
private const val BOSS_BODY_BLOCK_GAP = 76f
private const val TBC_VIEW_HEIGHT_UNITS = 540f
private const val KNOCKBACK_DURATION_FRAMES = 12f
private const val KNOCKBACK_SPEED_UNITS_PER_SEC = 340f
private const val ENEMY_DYING_DURATION_SEC = 2.0f

private enum class BattleOutcome {
    ONGOING,
    VICTORY,
    DEFEAT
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
    onExitToStoryMode: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    val storyAudio = remember { StoryAudioManager(context) }
    val combatSfx = remember { StoryCombatSfxPlayer(context) }

    LaunchedEffect(isMuted) {
        storyAudio.isMuted = isMuted
        combatSfx.isMuted = isMuted
    }
    DisposableEffect(Unit) {
        onDispose {
            storyAudio.release()
            combatSfx.release()
        }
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

    // Biến đếm khởi động lại màn chơi khi bấm Chơi lại / Thử lại
    var battleAttemptSeed by remember { mutableIntStateOf(0) }
    var outcome by remember(battleAttemptSeed) { mutableStateOf(BattleOutcome.ONGOING) }
    var showBossIntroBanner by remember(battleAttemptSeed) { mutableStateOf(true) }

    LaunchedEffect(battleAttemptSeed) {
        showBossIntroBanner = true
        delay(2400L)
        showBossIntroBanner = false
    }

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
    var velocityX by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }
    var facingRight by remember(battleAttemptSeed) { mutableStateOf(true) }
    var currentAnimFrame by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }
    var playerTbaTimerFrames by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }
    var playerFiredHits by remember(battleAttemptSeed) { mutableStateOf<Set<Int>>(emptySet()) }
    var playerKbTimerFrames by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }
    var playerHitFlashFrames by remember(battleAttemptSeed) { mutableFloatStateOf(0f) }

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

    // Nạp Icon nguyên bản của Bahamut Form 2, 5 Normal Cat và Boss
    var bahamutForm2Icon by remember(iconLoader, animLoader, bahamutStats.unitId) {
        mutableStateOf<ImageBitmap?>(null)
    }
    var bossIcon by remember(animLoader, stageRoster.bossStats.unitId) {
        mutableStateOf<ImageBitmap?>(null)
    }
    val normalCatIcons = remember { mutableStateMapOf<Int, ImageBitmap>() }
    LaunchedEffect(iconLoader, animLoader, bahamutStats.unitId, stageRoster.bossStats.unitId) {
        normalCatIcons.clear()
        val (bIcon, eIcon, nIcons) = withContext(Dispatchers.IO) {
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
            Triple(b, e, map)
        }
        bahamutForm2Icon = bIcon
        bossIcon = eIcon
        normalCatIcons.putAll(nIcons)
    }

    // Trạng thái nhấn giữ nút di chuyển Trái / Phải
    var isLeftPressed by remember(battleAttemptSeed) { mutableStateOf(false) }
    var isRightPressed by remember(battleAttemptSeed) { mutableStateOf(false) }
    var lastPressedDirection by remember(battleAttemptSeed) { mutableIntStateOf(0) }

    val activeMoveDir = if (outcome == BattleOutcome.ONGOING) {
        when {
            isLeftPressed && isRightPressed -> lastPressedDirection
            isLeftPressed -> -1
            isRightPressed -> 1
            else -> 0
        }
    } else {
        0
    }
    val currentMoveDirState by rememberUpdatedState(activeMoveDir)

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

    // Vòng lặp mô phỏng trận chiến chuẩn The Battle Cats (30 FPS logic)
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
            if (dmg <= 0 || playerHp <= 0 || playerState == UnitCombatState.KNOCKBACK) return
            combatSfx.playRandomHitSfx()
            val nextHp = (playerHp - dmg).coerceAtLeast(0)
            playerHp = nextHp
            playerHitFlashFrames = 5f
            spawnFloating("-$dmg", playerWorldX, -110f, android.graphics.Color.rgb(255, 75, 75))

            if (nextHp <= 0) {
                playerState = UnitCombatState.KNOCKBACK
                playerKbTimerFrames = KNOCKBACK_DURATION_FRAMES * 1.6f
                outcome = BattleOutcome.DEFEAT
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
                // Quái chết chuyển sang trạng thái lăn lông lốc nguyên vẹn trên đất trong 2 giây rồi bốc hơi
                activeEnemies[index] = enemy.copy(
                    currentHp = 0,
                    state = UnitCombatState.DYING,
                    animFrame = 0f,
                    firedHitIndices = emptySet(),
                    knockbackTimerFrames = 0f,
                    hitFlashFrames = 4f,
                    dyingElapsedSec = 0f
                )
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
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val dtFrames = dt * 30f

                    // Cập nhật popup sát thương
                    if (floatingTexts.isNotEmpty()) {
                        for (i in floatingTexts.indices.reversed()) {
                            val ft = floatingTexts[i]
                            val nextAge = ft.ageSec + dt
                            if (nextAge >= ft.durationSec) {
                                floatingTexts.removeAt(i)
                            } else {
                                floatingTexts[i] = ft.copy(
                                    ageSec = nextAge,
                                    offsetY = ft.offsetY - 36f * dt
                                )
                            }
                        }
                    }

                    if (outcome == BattleOutcome.ONGOING) {
                        // 1. Giảm cooldown của 5 slot Normal Cat
                        if (cooldownRemainingMap.isNotEmpty()) {
                            val keys = cooldownRemainingMap.keys.toList()
                            for (id in keys) {
                                val rem = cooldownRemainingMap[id] ?: continue
                                val next = rem - dt
                                if (next <= 0f) cooldownRemainingMap.remove(id)
                                else cooldownRemainingMap[id] = next
                            }
                        }

                        // 2. Triệu hồi định kỳ quái nhỏ từ mép phải để ngáng chân
                        if (stageRoster.mobPool.isNotEmpty()) {
                            mobSpawnTimerSec -= dt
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

                    // Tìm tọa độ Boss còn sống để chặn Bahamut không đi xuyên qua Boss
                    val aliveBoss = activeEnemies.firstOrNull {
                        it.isBoss && it.currentHp > 0 && it.state != UnitCombatState.DYING
                    }
                    val maxAllowedPlayerX = if (aliveBoss != null) {
                        (aliveBoss.worldX - BOSS_BODY_BLOCK_GAP).coerceIn(WORLD_MIN_X, WORLD_MAX_X)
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
                        playerState == UnitCombatState.KNOCKBACK -> {
                            velocityX = 0f
                            playerWorldX = (playerWorldX - KNOCKBACK_SPEED_UNITS_PER_SEC * dt)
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
                            val blend = (22f * dt).coerceIn(0f, 1f)
                            velocityX += (targetVel - velocityX) * blend
                            playerWorldX = (playerWorldX + velocityX * dt)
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
                                        facingRight = true,
                                        stats = bahamutStats,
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
                                val nextX = (unit.worldX - KNOCKBACK_SPEED_UNITS_PER_SEC * dt)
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
                                        stats = unit.stats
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
                                val nextX = (unit.worldX + speedPxPerSec * dt).coerceAtMost(maxAllowedPlayerX)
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

                    // 5. Cập nhật Boss & Quái nhỏ (tiến sang trái -> đánh -> KB -> DYING lăn lông lốc 2s rồi bốc hơi)
                    if (activeEnemies.isNotEmpty()) {
                        for (i in activeEnemies.indices.reversed()) {
                            if (i !in activeEnemies.indices) continue
                            var enemy = activeEnemies[i]
                            val nextFlash = (enemy.hitFlashFrames - dtFrames).coerceAtLeast(0f)
                            val nextTba = (enemy.tbaTimerFrames - dtFrames).coerceAtLeast(0f)
                            enemy = enemy.copy(hitFlashFrames = nextFlash, tbaTimerFrames = nextTba)

                            // Xử lý quái chết: lăn lông lốc trên mặt đất 2.0 giây rồi bốc hơi
                            if (enemy.state == UnitCombatState.DYING) {
                                val nextDyingSec = enemy.dyingElapsedSec + dt
                                if (nextDyingSec >= ENEMY_DYING_DURATION_SEC) {
                                    val wasBoss = enemy.isBoss
                                    activeEnemies.removeAt(i)
                                    if (wasBoss && outcome == BattleOutcome.ONGOING) {
                                        outcome = BattleOutcome.VICTORY
                                    }
                                } else {
                                    // Lăn trượt về bên phải theo quán tính giảm dần trong 1.35s đầu
                                    val slideProgress = (nextDyingSec / 1.35f).coerceIn(0f, 1f)
                                    val slideSpeed = 230f * (1f - slideProgress).pow(1.4f)
                                    val nextX = (enemy.worldX + slideSpeed * dt)
                                        .coerceAtMost(WORLD_WIDTH_UNITS + 200f)
                                    activeEnemies[i] = enemy.copy(
                                        worldX = nextX,
                                        dyingElapsedSec = nextDyingSec
                                    )
                                }
                                continue
                            }

                            if (enemy.state == UnitCombatState.KNOCKBACK) {
                                val nextX = (enemy.worldX + KNOCKBACK_SPEED_UNITS_PER_SEC * dt)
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
                                stats = enemy.stats
                            )
                            val anyAllyCatInRange = summonedUnits.any { ally ->
                                ally.currentHp > 0 && isTargetInAttackRange(
                                    attackerX = enemy.worldX,
                                    targetX = ally.worldX,
                                    facingRight = false,
                                    stats = enemy.stats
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
                                    (playerWorldX + BOSS_BODY_BLOCK_GAP).coerceAtLeast(WORLD_MIN_X)
                                } else {
                                    WORLD_MIN_X - 40f
                                }
                                val nextX = (enemy.worldX - speedPxPerSec * dt).coerceAtLeast(minAllowedEnemyX)
                                activeEnemies[i] = enemy.copy(
                                    worldX = nextX,
                                    state = UnitCombatState.WALK,
                                    animFrame = enemy.animFrame + dtFrames
                                )
                            }
                        }
                    }

                    // 6. Camera bám theo Bahamut & mở rộng tầm nhìn về phía Boss
                    if (viewportWidthPx > 0f && viewportHeightPx > 0f) {
                        val worldScale = viewportHeightPx / TBC_VIEW_HEIGHT_UNITS
                        val visibleWorldWidth = viewportWidthPx / worldScale
                        val lookAhead = if (facingRight) 115f else -70f
                        val desiredCamX = (playerWorldX - visibleWorldWidth * 0.36f + lookAhead)
                            .coerceIn(0f, (WORLD_WIDTH_UNITS - visibleWorldWidth).coerceAtLeast(0f))
                        val camFollow = (7.5f * dt).coerceIn(0f, 1f)
                        cameraWorldX += (desiredCamX - cameraWorldX) * camFollow
                    }
                }
                lastNanos = now
            }
        }
    }

    BackHandler(enabled = true) {
        storyAudio.playStoryTapSfx()
        onExitToStoryMode()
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

    val spriteScale = if (viewportHeightPx > 0f) {
        (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS * 0.62f)
            .coerceIn(0.45f * density.density, 2.2f * density.density)
    } else {
        1f
    }

    val activeBoss = activeEnemies.firstOrNull { it.isBoss }
    val bossCurrentHp = activeBoss?.currentHp ?: 0
    val bossMaxHp = stageRoster.bossStats.maxHp.coerceAtLeast(1)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF4CA8E0))
    ) {
        // 1. Sân khấu 2D: Nền cơ bản + Normal Cats + Bahamut Form 2 + Boss & Quái nhỏ + Số sát thương
        Canvas(modifier = Modifier.fillMaxSize()) {
            viewportWidthPx = size.width
            viewportHeightPx = size.height

            val scale = size.height / TBC_VIEW_HEIGHT_UNITS
            val gY = size.height * 0.77f
            val camPx = cameraWorldX * scale

            // Vẽ nền cơ bản cuộn ngang
            val bg = basicBgBitmap
            if (bg != null && bg.width > 0 && bg.height > 0) {
                val bgAspect = bg.width.toFloat() / bg.height.toFloat()
                val tileHeight = size.height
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
                        dstOffset = IntOffset(drawX, 0),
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
                if (uScreenX < -240f || uScreenX > size.width + 240f) continue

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

                val kbJumpY = if (playerState == UnitCombatState.KNOCKBACK) {
                    val p = (1f - (playerKbTimerFrames / KNOCKBACK_DURATION_FRAMES)).coerceIn(0f, 1f)
                    sin(p * Math.PI).toFloat() * 44f * scale
                } else {
                    0f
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

            // Vẽ Boss & Quái nhỏ (flipHorizontal = true để luôn quay mặt sang BÊN TRÁI khi đi sang trái)
            for (enemy in activeEnemies) {
                val eBundle = enemyBundles[enemy.stats.unitId] ?: continue
                val eMetrics = enemyMetricsMap[enemy.stats.unitId] ?: continue
                val eScreenX = (enemy.worldX - cameraWorldX) * scale
                if (eScreenX < -360f || eScreenX > size.width + 360f) continue

                val enemyScale = if (enemy.isBoss) spriteScale * 1.12f else spriteScale
                val enemyFlipLeft = true

                if (enemy.state == UnitCombatState.DYING) {
                    // Giữ nguyên khung hình frame 0 của IDLE (tư thế nguyên vẹn không vỡ khớp) và lăn tròn trên đất 2 giây
                    val poseAnim = eBundle.animations[AnimType.IDLE]
                        ?: eBundle.animations[AnimType.WALK]
                        ?: eBundle.animations.values.firstOrNull()

                    val rollPhase = (enemy.dyingElapsedSec / 1.35f).coerceIn(0f, 1f)
                    val bounceHeight = abs(sin(rollPhase * Math.PI * 2.0)).toFloat() * 26f * scale * (1f - rollPhase)
                    val bodyHalfH = (eMetrics.bodyBounds.height() * 0.45f * enemyScale).coerceAtLeast(16f)
                    val rollRotationDeg = rollPhase * 540f

                    val vaporProgress = ((enemy.dyingElapsedSec - 1.40f) / 0.60f).coerceIn(0f, 1f)
                    val alphaInt = ((1f - vaporProgress) * 255f).toInt().coerceIn(0, 255)
                    dyingPaint.alpha = alphaInt

                    val eOriginX = eScreenX + eMetrics.anchorOffsetX * enemyScale
                    val eOriginY = gY - eMetrics.bodyBounds.bottom * enemyScale - bounceHeight
                    val pivotCenterX = eScreenX
                    val pivotCenterY = gY - bodyHalfH - bounceHeight

                    drawIntoCanvas { composeCanvas ->
                        val native = composeCanvas.nativeCanvas
                        native.save()
                        native.rotate(rollRotationDeg, pivotCenterX, pivotCenterY)
                        UnitAnimRenderer.drawUnitFrame(
                            canvas = native,
                            bundle = eBundle,
                            anim = poseAnim,
                            frame = 0f,
                            originX = eOriginX,
                            originY = eOriginY,
                            renderScale = enemyScale,
                            flipHorizontal = enemyFlipLeft,
                            paint = dyingPaint
                        )
                        native.restore()

                        // Hiệu ứng khói trắng bốc hơi ở 0.6 giây cuối
                        if (vaporProgress > 0.02f) {
                            val smokeAlpha = (sin(vaporProgress * Math.PI).toFloat() * 210f)
                                .toInt()
                                .coerceIn(0, 220)
                            vaporSmokePaint.alpha = smokeAlpha
                            val riseY = vaporProgress * 44f * scale
                            val puffR = (12f + vaporProgress * 14f) * scale
                            native.drawCircle(pivotCenterX - 16f * scale, pivotCenterY - riseY, puffR * 0.85f, vaporSmokePaint)
                            native.drawCircle(pivotCenterX + 14f * scale, pivotCenterY - riseY * 1.15f, puffR * 0.75f, vaporSmokePaint)
                            native.drawCircle(pivotCenterX, pivotCenterY - riseY * 1.35f - 8f * scale, puffR, vaporSmokePaint)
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

                        damageOutlinePaint.textSize = 14.sp.toPx()
                        damageOutlinePaint.strokeWidth = 3.2.dp.toPx()
                        damageOutlinePaint.alpha = alphaInt

                        damageTextPaint.textSize = 14.sp.toPx()
                        damageTextPaint.color = ft.colorArgb
                        damageTextPaint.alpha = alphaInt

                        native.drawText(ft.text, sx, sy, damageOutlinePaint)
                        native.drawText(ft.text, sx, sy, damageTextPaint)
                    }
                }
            }
        }

        // 2. HUD góc trên
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // CỤM BÊN TRÁI: BAHAMUT FORM 2
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val icon = bahamutForm2Icon
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = bahamutStats.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(width = 56.dp, height = 44.dp)
                    )
                }

                val hpRatio = (playerHp.toFloat() / bahamutStats.maxHp.coerceAtLeast(1).toFloat())
                    .coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    TbcOutlinedText(
                        text = bahamutStats.displayName,
                        fontSize = 13.sp,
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

            // CỤM BÊN PHẢI: THANH MÁU BOSS + ICON BOSS TRẦN TRỤI + NÚT HỆ THỐNG
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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

                Row(
                    modifier = Modifier.graphicsLayer { alpha = 0.85f },
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TbcComicActionButton(
                        label = if (isMuted) "🔇" else "🔊",
                        onClick = {
                            storyAudio.playStoryTapSfx()
                            onToggleMute()
                        },
                        topColor = TbcPalette.CreamTop,
                        botColor = TbcPalette.CreamBot,
                        textColor = Color.White,
                        fontSize = 11.5.sp,
                        cornerRadius = 9.dp,
                        horizontalPadding = 10.dp,
                        modifier = Modifier.height(30.dp)
                    )

                    TbcComicActionButton(
                        label = "THOÁT",
                        onClick = {
                            storyAudio.playStoryTapSfx()
                            onExitToStoryMode()
                        },
                        topColor = TbcPalette.GoldTop,
                        botColor = TbcPalette.OrangeHot,
                        textColor = Color.White,
                        fontSize = 11.sp,
                        cornerRadius = 9.dp,
                        horizontalPadding = 12.dp,
                        modifier = Modifier.height(30.dp)
                    )
                }
            }
        }

        // Banner cảnh báo Boss xuất hiện đầu trận
        AnimatedVisibility(
            visible = showBossIntroBanner && outcome == BattleOutcome.ONGOING,
            enter = fadeIn(tween(250)) + scaleIn(initialScale = 0.88f),
            exit = fadeOut(tween(350)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xB821070B))
                    .border(1.8.dp, Color(0xFFFF5252), RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp, vertical = 5.dp)
            ) {
                TbcOutlinedText(
                    text = "⚠ BOSS ĐANG TIẾN ĐẾN TỪ PHÍA ĐÔNG: ${stageRoster.bossStats.displayName.uppercase(Locale.US)}",
                    fontSize = 12.sp,
                    fillColor = Color(0xFFFFD54F),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.6.dp
                )
            }
        }

        // 3. Bộ nút di chuyển Trái / Phải đơn giản ở góc dưới bên trái
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SimpleArrowPadButton(
                arrow = "◀",
                isPressed = isLeftPressed,
                onPressChanged = { pressed ->
                    if (pressed && !isLeftPressed) {
                        lastPressedDirection = -1
                    }
                    isLeftPressed = pressed
                }
            )

            SimpleArrowPadButton(
                arrow = "▶",
                isPressed = isRightPressed,
                onPressChanged = { pressed ->
                    if (pressed && !isRightPressed) {
                        lastPressedDirection = 1
                    }
                    isRightPressed = pressed
                }
            )
        }

        // 4. Hàng 5 icon Normal Cat nguyên bản (không khung) góc dưới bên phải kèm Cooldown
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            normalCatSlots.forEach { catStats ->
                val remainingSec = cooldownRemainingMap[catStats.unitId] ?: 0f
                NormalCatSummonSlot(
                    stats = catStats,
                    icon = normalCatIcons[catStats.unitId],
                    remainingCooldownSec = remainingSec,
                    onSummon = {
                        if (outcome == BattleOutcome.ONGOING && remainingSec <= 0f) {
                            cooldownRemainingMap[catStats.unitId] = catStats.cooldownSeconds
                            storyAudio.playSummonSfx()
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

        // 5. Bảng kết quả Chiến thắng / Thất bại
        AnimatedVisibility(
            visible = outcome != BattleOutcome.ONGOING,
            enter = fadeIn(tween(260)) + scaleIn(initialScale = 0.86f),
            exit = fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            val isVictory = outcome == BattleOutcome.VICTORY
            Column(
                modifier = Modifier
                    .widthIn(min = 290.dp, max = 360.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            if (isVictory) listOf(Color(0xEE2B1B09), Color(0xEE140C04))
                            else listOf(Color(0xEE2A0A0E), Color(0xEE140507))
                        )
                    )
                    .border(
                        width = 2.5.dp,
                        color = if (isVictory) TbcPalette.GoldTop else Color(0xFFFF5252),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TbcOutlinedText(
                    text = if (isVictory) "CHIẾN THẮNG!" else "THẤT BẠI!",
                    fontSize = 24.sp,
                    fillColor = if (isVictory) TbcPalette.GoldTop else Color(0xFFFF5252),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 3.6.dp
                )

                Text(
                    text = if (isVictory) {
                        "Bạn đã hạ gục ${stageRoster.bossStats.displayName}!"
                    } else {
                        "${bahamutStats.displayName} đã bị hạ gục trước ${stageRoster.bossStats.displayName}."
                    },
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TbcComicActionButton(
                        label = if (isVictory) "CHƠI LẠI" else "THỬ LẠI",
                        onClick = {
                            storyAudio.playStoryTapSfx()
                            battleAttemptSeed++
                        },
                        topColor = TbcPalette.CreamTop,
                        botColor = TbcPalette.CreamBot,
                        textColor = Color.White,
                        fontSize = 12.sp,
                        cornerRadius = 10.dp,
                        horizontalPadding = 16.dp,
                        modifier = Modifier.height(36.dp)
                    )

                    TbcComicActionButton(
                        label = if (isVictory) "TIẾP TỤC" else "THOÁT",
                        onClick = {
                            storyAudio.playStoryTapSfx()
                            onExitToStoryMode()
                        },
                        topColor = TbcPalette.GoldTop,
                        botColor = TbcPalette.OrangeHot,
                        textColor = Color.White,
                        fontSize = 12.sp,
                        cornerRadius = 10.dp,
                        horizontalPadding = 18.dp,
                        modifier = Modifier.height(36.dp)
                    )
                }
            }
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
    UnitCombatState.IDLE,
    UnitCombatState.DYING ->
        bundle.animations[AnimType.IDLE]
            ?: bundle.animations[AnimType.WALK]
            ?: bundle.animations.values.firstOrNull()
    UnitCombatState.ATTACK ->
        bundle.animations[AnimType.ATTACK]
            ?: bundle.animations[AnimType.IDLE]
            ?: bundle.animations.values.firstOrNull()
    UnitCombatState.KNOCKBACK ->
        bundle.animations[AnimType.KNOCKBACK]
            ?: bundle.animations[AnimType.IDLE]
            ?: bundle.animations.values.firstOrNull()
}

private fun isTargetInAttackRange(
    attackerX: Float,
    targetX: Float,
    facingRight: Boolean,
    stats: StoryUnitStats,
    bidirectional: Boolean = false
): Boolean {
    if (bidirectional) {
        return abs(targetX - attackerX) <= stats.attackRange
    }
    val signedDist = if (facingRight) (targetX - attackerX) else (attackerX - targetX)
    val firstHit = stats.hits.firstOrNull()
    val ldStart = firstHit?.ldStart
    val ldWidth = firstHit?.ldWidth
    return if (ldStart != null && ldWidth != null && ldWidth != 0) {
        val minD = minOf(ldStart, ldStart + ldWidth).toFloat()
        val maxD = maxOf(ldStart, ldStart + ldWidth).toFloat()
        signedDist in minD..maxD
    } else {
        signedDist in -36f..stats.attackRange.toFloat()
    }
}

private fun findTargetsForHit(
    attackerX: Float,
    facingRight: Boolean,
    stats: StoryUnitStats,
    hit: AttackHit,
    candidateIndices: List<Int>,
    targetXProvider: (Int) -> Float
): List<Int> {
    if (candidateIndices.isEmpty()) return emptyList()

    val ldStart = hit.ldStart
    val ldWidth = hit.ldWidth
    val useLdBox = ldStart != null && ldWidth != null && ldWidth != 0

    val inBox = candidateIndices.filter { idx ->
        val tx = targetXProvider(idx)
        val signedDist = if (facingRight) (tx - attackerX) else (attackerX - tx)
        if (useLdBox) {
            val minD = minOf(ldStart!!, ldStart + ldWidth!!).toFloat()
            val maxD = maxOf(ldStart, ldStart + ldWidth).toFloat()
            signedDist in minD..maxD
        } else {
            signedDist in -42f..stats.attackRange.toFloat()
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
private fun SimpleArrowPadButton(
    arrow: String,
    isPressed: Boolean,
    onPressChanged: (Boolean) -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessHigh),
        label = "simplePadScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 0.55f,
        animationSpec = tween(durationMillis = 100),
        label = "simplePadAlpha"
    )

    Box(
        modifier = Modifier
            .size(width = 64.dp, height = 46.dp)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(10.dp))
            .background(if (isPressed) Color(0xCC3B220E) else Color(0x99160E07))
            .border(
                width = 1.8.dp,
                color = if (isPressed) TbcPalette.GoldTop else TbcPalette.GoldMid.copy(alpha = 0.8f),
                shape = RoundedCornerShape(10.dp)
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onPressChanged(true)
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        onPressChanged(false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = arrow,
            color = if (isPressed) TbcPalette.GoldTop else Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black
        )
    }
}

@Composable
private fun NormalCatSummonSlot(
    stats: StoryUnitStats,
    icon: ImageBitmap?,
    remainingCooldownSec: Float,
    onSummon: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val isCoolingDown = remainingCooldownSec > 0f
    val chargeProgress = if (isCoolingDown && stats.cooldownSeconds > 0f) {
        (1f - (remainingCooldownSec / stats.cooldownSeconds)).coerceIn(0f, 1f)
    } else {
        1f
    }

    val tapPulseScale = remember { Animatable(1f) }
    val holdScale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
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
            .size(width = 60.dp, height = 46.dp)
            .graphicsLayer {
                scaleX = combinedScale
                scaleY = combinedScale
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    if (!isCoolingDown) {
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
                colorFilter = if (isCoolingDown) dimIconColorFilter else null,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = String.format(Locale.US, "%03d", stats.unitId),
                color = if (isCoolingDown) Color.Gray else Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        }

        if (isCoolingDown) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .height(6.dp)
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
