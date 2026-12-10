package com.hina.tbcbook.ui.story

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.anim.UnitAnimRenderer
import com.hina.tbcbook.core.assets.IconPackLoader
import com.hina.tbcbook.core.stats.AttackHit
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.core.stats.EnemyUnit
import com.hina.tbcbook.core.stats.StatCalculator
import java.io.File
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

const val SKILL_SELECT_WINDOW_SEC = 10.0f
const val SKILL_ACTIVE_DURATION_SEC = 30.0f
const val SKILL_COOLDOWN_DURATION_SEC = 166.0f

const val RED_BOOK_COOLDOWN_DURATION_SEC = 15.0f
const val MAX_BATTLE_CAT_LEVEL = 30
const val NP_SPAWN_INTERVAL_SEC = 5.0f
const val NP_BLINK_START_SEC = 30.0f
const val NP_LIFETIME_SEC = 40.0f

data class StoryBattleSession(
    val chapterCode: String,
    val chapterTitle: String,
    val stageCode: String,
    val stageTitle: String,
    val isTutorial: Boolean
)

enum class UnitCombatState {
    WALK,
    IDLE,
    ATTACK,
    KNOCKBACK,
    DYING
}

enum class NpUpgradeStep(val label: String, val amount: Int) {
    PLUS_1("+1", 1),
    PLUS_5("+5", 5),
    PLUS_10("+10", 10),
    ALL("ALL", Int.MAX_VALUE)
}

data class DroppedNpItem(
    val id: Long,
    val worldX: Float,
    val spawnDropHeightUnits: Float = 240f,
    val ageSec: Float = 0f
)

data class StoryUnitStats(
    val unitId: Int,
    val formIndex: Int,
    val isEnemy: Boolean,
    val displayName: String,
    val maxHp: Int,
    val moveSpeed: Int,
    val hits: List<AttackHit>,
    val attackRange: Int,
    val knockbacks: Int,
    val tbaFrames: Int,
    val attackTypeMask: Int = 1,
    val cooldownSeconds: Float = 5f,
    val summonCost: Int = 100,
    val level: Int = 1,
    val baseLv1Hp: Int = maxHp,
    val baseLv1Hits: List<AttackHit> = hits,
    val growthCurve: List<Int> = List(20) { 20 }
) {
    val primaryDamage: Int
        get() = hits.sumOf { it.baseDamage }.coerceAtLeast(1)

    val isAreaAttack: Boolean
        get() = (attackTypeMask and 2) != 0

    val isLongDistance: Boolean
        get() = (attackTypeMask and 4) != 0

    val isOmniStrike: Boolean
        get() = (attackTypeMask and 8) != 0

    val slotKey: String
        get() = "${unitId}_${formIndex}"

    fun atBattleLevel(targetLevel: Int): StoryUnitStats {
        val clampedLv = targetLevel.coerceIn(1, MAX_BATTLE_CAT_LEVEL)
        if (clampedLv == level) return this
        val scaledHp = StatCalculator.scaleStat(baseLv1Hp, clampedLv, growthCurve)
            .toInt()
            .coerceAtLeast(1)
        val scaledHits = baseLv1Hits.map { h ->
            h.copy(
                baseDamage = StatCalculator.scaleStat(h.baseDamage, clampedLv, growthCurve)
                    .toInt()
                    .coerceAtLeast(1)
            )
        }
        return copy(
            level = clampedLv,
            maxHp = scaledHp,
            hits = scaledHits
        )
    }
}

data class SummonedStoryUnit(
    val instanceId: Long,
    val stats: StoryUnitStats,
    val worldX: Float,
    val currentHp: Int,
    val remainingKbs: Int,
    val state: UnitCombatState = UnitCombatState.WALK,
    val animFrame: Float = 0f,
    val tbaTimerFrames: Float = 0f,
    val firedHitIndices: Set<Int> = emptySet(),
    val knockbackTimerFrames: Float = 0f,
    val hitFlashFrames: Float = 0f,
    val facingRight: Boolean = true
)

data class ActiveEnemyUnit(
    val instanceId: Long,
    val stats: StoryUnitStats,
    val isBoss: Boolean,
    val worldX: Float,
    val currentHp: Int,
    val remainingKbs: Int,
    val state: UnitCombatState = UnitCombatState.WALK,
    val animFrame: Float = 0f,
    val tbaTimerFrames: Float = 0f,
    val firedHitIndices: Set<Int> = emptySet(),
    val knockbackTimerFrames: Float = 0f,
    val hitFlashFrames: Float = 0f,
    val dyingElapsedSec: Float = 0f
)

data class StoryStageRoster(
    val bossStats: StoryUnitStats,
    val mobPool: List<StoryUnitStats>,
    val mobSpawnIntervalSec: Float
)

data class FloatingCombatText(
    val id: Long,
    val text: String,
    val worldX: Float,
    val offsetY: Float,
    val colorArgb: Int,
    val ageSec: Float = 0f,
    val durationSec: Float = 0.72f
)

/**
 * Trạng thái runtime của Sách Xanh Lam (Blue Skill Book):
 * - balance in [-1f, +1f]:
 *   + balance > 0: Damage đạt tối đa 150% (1.50x), trừ dần HP hiện tại xuống 50%.
 *   + balance < 0: HP đạt tối đa 200% (2.00x), giảm thẳng Damage tối đa -60% (0.40x).
 */
data class StorySkillRuntimeState(
    val isOverlayOpen: Boolean = false,
    val overlayRemainingSec: Float = 0f,
    val draftBalance: Float = 0f,
    val activeBalance: Float = 0f,
    val activeRemainingSec: Float = 0f,
    val cooldownRemainingSec: Float = 0f,
    val hpDrainPerSec: Float = 0f,
    val hpDrainCarry: Float = 0f,
    val activeHpMultiplier: Float = 1f
) {
    val isBuffActive: Boolean
        get() = activeRemainingSec > 0f && activeBalance != 0f

    val isCoolingDown: Boolean
        get() = cooldownRemainingSec > 0f

    val damageMultiplier: Float
        get() = when {
            !isBuffActive -> 1f
            activeBalance > 0f -> 1f + 0.50f * activeBalance
            else -> (1f - 0.60f * (-activeBalance)).coerceAtLeast(0.1f)
        }

    companion object {
        fun computeDamageTotalPercent(balance: Float): Int =
            if (balance >= 0f) 100 + (balance * 50f).roundToInt()
            else 100 - ((-balance) * 60f).roundToInt()

        fun computeHpPercentDisplay(balance: Float): Int =
            if (balance >= 0f) -(balance * 50f).roundToInt()
            else 100 + ((-balance) * 100f).roundToInt()
    }
}

class StoryCombatSfxPlayer(private val context: Context) {

    @Volatile
    var isMuted: Boolean = false

    private val soundPool: SoundPool
    private val hitSoundIds = mutableListOf<Int>()
    private var enemyDieSoundId: Int = 0
    private var cdReadySoundId: Int = 0
    private var cdLockedSoundId: Int = 0
    private var unitBuySoundId: Int = 0
    private var scoreWhooshSoundId: Int = 0
    private var xpStampSoundId: Int = 0
    private var playerKoSoundId: Int = 0
    private var skillOpenSoundId: Int = 0
    private var skillApplySoundId: Int = 0

    private var lastHitPlayMs: Long = 0L
    private var lastLockedPlayMs: Long = 0L
    private var lastWhooshPlayMs: Long = 0L

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(10)
            .setAudioAttributes(attrs)
            .build()

        for (base in listOf("hit_01", "hit_02")) {
            val id = loadFirstMatchingSfx(listOf(base))
            if (id > 0) hitSoundIds.add(id)
        }

        enemyDieSoundId = loadFirstMatchingSfx(listOf("enemy_die", "mob_die", "enemy_death"))
        cdReadySoundId = loadFirstMatchingSfx(listOf("cd_ready", "cooldown_ready", "unit_ready"))
        cdLockedSoundId = loadFirstMatchingSfx(listOf("cd_locked", "cooldown_locked", "unit_locked"))
        unitBuySoundId = loadFirstMatchingSfx(listOf("unit_buy", "buy_unit", "summon_unit"))
        scoreWhooshSoundId = loadFirstMatchingSfx(listOf("score_whoosh", "whoosh", "slide_whoosh"))
        xpStampSoundId = loadFirstMatchingSfx(listOf("xp_stamp", "reward_stamp", "reward_get"))
        playerKoSoundId = loadFirstMatchingSfx(listOf("player_ko", "hero_die", "player_die", "ko_impact"))
        skillOpenSoundId = loadFirstMatchingSfx(listOf("skill_open", "book_open", "skill_select"))
        skillApplySoundId = loadFirstMatchingSfx(listOf("skill_apply", "skill_confirm", "buff_activate"))
    }

    private fun loadFirstMatchingSfx(baseNames: List<String>): Int {
        val dirs = listOf("battle/sfx", "sfx")
        val exts = listOf("ogg", "mp3", "wav", "m4a")
        for (dir in dirs) {
            for (base in baseNames) {
                for (ext in exts) {
                    val path = "$dir/$base.$ext"
                    val loaded = runCatching {
                        context.assets.openFd(path).use { afd ->
                            soundPool.load(afd, 1)
                        }
                    }.getOrDefault(0)
                    if (loaded > 0) return loaded
                }
            }
        }
        return 0
    }

    fun playRandomHitSfx() {
        if (isMuted || hitSoundIds.isEmpty()) return
        val now = SystemClock.uptimeMillis()
        if (now - lastHitPlayMs < 45L) return
        lastHitPlayMs = now

        val chosenId = hitSoundIds[Random.nextInt(hitSoundIds.size)]
        val pitch = 0.95f + Random.nextFloat() * 0.10f
        soundPool.play(chosenId, 0.90f, 0.90f, 1, 0, pitch)
    }

    fun playEnemyDieSfx() {
        if (isMuted || enemyDieSoundId <= 0) return
        val pitch = 0.96f + Random.nextFloat() * 0.08f
        soundPool.play(enemyDieSoundId, 0.94f, 0.94f, 2, 0, pitch)
    }

    fun playCooldownReadySfx() {
        if (isMuted || cdReadySoundId <= 0) return
        soundPool.play(cdReadySoundId, 0.85f, 0.85f, 2, 0, 1.0f)
    }

    fun playCooldownLockedSfx() {
        if (isMuted || cdLockedSoundId <= 0) return
        val now = SystemClock.uptimeMillis()
        if (now - lastLockedPlayMs < 110L) return
        lastLockedPlayMs = now
        soundPool.play(cdLockedSoundId, 0.88f, 0.88f, 2, 0, 1.0f)
    }

    fun playUnitBuySfx(fallbackSummonSfx: () -> Unit) {
        if (isMuted) return
        if (unitBuySoundId > 0) {
            soundPool.play(unitBuySoundId, 0.95f, 0.95f, 3, 0, 1.0f)
        } else {
            fallbackSummonSfx()
        }
    }

    fun playScoreWhooshSfx() {
        if (isMuted || scoreWhooshSoundId <= 0) return
        val now = SystemClock.uptimeMillis()
        if (now - lastWhooshPlayMs < 160L) return
        lastWhooshPlayMs = now
        soundPool.play(scoreWhooshSoundId, 0.92f, 0.92f, 3, 0, 1.0f)
    }

    fun playXpStampSfx() {
        if (isMuted || xpStampSoundId <= 0) return
        soundPool.play(xpStampSoundId, 1.0f, 1.0f, 4, 0, 1.0f)
    }

    fun playPlayerKoSfx() {
        if (isMuted || playerKoSoundId <= 0) return
        soundPool.play(playerKoSoundId, 1.0f, 1.0f, 4, 0, 1.0f)
    }

    fun playSkillOpenSfx(fallbackTap: () -> Unit) {
        if (isMuted) return
        if (skillOpenSoundId > 0) {
            soundPool.play(skillOpenSoundId, 0.95f, 0.95f, 3, 0, 1.0f)
        } else {
            fallbackTap()
        }
    }

    fun playSkillApplySfx(fallbackTap: () -> Unit) {
        if (isMuted) return
        if (skillApplySoundId > 0) {
            soundPool.play(skillApplySoundId, 1.0f, 1.0f, 4, 0, 1.0f)
        } else {
            fallbackTap()
        }
    }

    fun release() {
        runCatching { soundPool.release() }
        hitSoundIds.clear()
    }
}

class StoryBattleMusicPlayer(private val context: Context) {

    @Volatile
    var isMuted: Boolean = false
        set(value) {
            field = value
            applyVolumes()
        }

    private var bgmPlayer: MediaPlayer? = null
    private var outcomePlayer: MediaPlayer? = null

    private val bgmAssetPath: String? = findAssetPath(
        directCandidates = listOf(
            "battle/bgm/battle_bgm.ogg",
            "battle/bgm/battle_bgm.mp3",
            "battle/bgm/battle_bgm.wav",
            "battle/bgm/battle_bgm.m4a",
            "bgm/battle_bgm.ogg",
            "bgm/battle_bgm.mp3",
            "bgm/battle_bgm.wav",
            "bgm/battle_bgm.m4a",
            "bgm/stage_bgm.ogg",
            "bgm/stage_bgm.mp3",
            "bgm/battle.ogg",
            "bgm/battle.mp3"
        ),
        scanDirs = listOf("battle/bgm", "bgm"),
        includeKeywords = listOf("battle", "stage", "bgm", "theme"),
        excludeKeywords = listOf("win", "victory", "lose", "defeat", "lost", "hit_", "tap", "summon")
    )

    private val winAssetPath: String? = findAssetPath(
        directCandidates = listOf(
            "battle/sfx/stage_win.ogg",
            "battle/sfx/stage_win.mp3",
            "battle/sfx/stage_win.wav",
            "battle/sfx/stage_win.m4a",
            "battle/bgm/stage_win.ogg",
            "battle/bgm/stage_win.mp3",
            "sfx/stage_win.ogg",
            "sfx/stage_win.mp3",
            "bgm/stage_win.ogg",
            "bgm/stage_win.mp3",
            "sfx/victory.ogg",
            "sfx/victory.mp3",
            "sfx/win.ogg",
            "sfx/win.mp3"
        ),
        scanDirs = listOf("battle/sfx", "battle/bgm"),
        includeKeywords = listOf("stage_win", "victory", "win"),
        excludeKeywords = listOf("hit_", "tap", "summon")
    )

    private val loseAssetPath: String? = findAssetPath(
        directCandidates = listOf(
            "battle/sfx/stage_lose.ogg",
            "battle/sfx/stage_lose.mp3",
            "battle/sfx/stage_lose.wav",
            "battle/sfx/stage_lose.m4a",
            "battle/bgm/stage_lose.ogg",
            "battle/bgm/stage_lose.mp3",
            "sfx/stage_lose.ogg",
            "sfx/stage_lose.mp3",
            "bgm/stage_lose.ogg",
            "bgm/stage_lose.mp3",
            "sfx/defeat.ogg",
            "sfx/defeat.mp3",
            "sfx/lost.ogg",
            "sfx/lost.mp3",
            "sfx/lose.ogg",
            "sfx/lose.mp3"
        ),
        scanDirs = listOf("battle/sfx", "battle/bgm"),
        includeKeywords = listOf("stage_lose", "defeat", "lost", "lose"),
        excludeKeywords = listOf("hit_", "tap", "summon")
    )

    fun startBattleBgm() {
        stopOutcomeMusic()
        val path = bgmAssetPath ?: return

        runCatching {
            bgmPlayer?.release()
            val mp = MediaPlayer()
            context.assets.openFd(path).use { afd ->
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            mp.isLooping = true
            val vol = if (isMuted) 0f else 0.56f
            mp.setVolume(vol, vol)
            mp.prepare()
            mp.start()
            bgmPlayer = mp
        }
    }

    fun setBattleBgmPaused(paused: Boolean) {
        val mp = bgmPlayer ?: return
        runCatching {
            if (paused) {
                if (mp.isPlaying) mp.pause()
            } else {
                if (!mp.isPlaying) mp.start()
            }
        }
    }

    fun stopBattleBgm() {
        runCatching {
            bgmPlayer?.stop()
            bgmPlayer?.release()
        }
        bgmPlayer = null
    }

    fun playWinMusic() {
        playOutcomeTrack(winAssetPath)
    }

    fun playLoseMusic() {
        playOutcomeTrack(loseAssetPath)
    }

    private fun playOutcomeTrack(path: String?) {
        stopBattleBgm()
        stopOutcomeMusic()
        if (path == null) return

        runCatching {
            val mp = MediaPlayer()
            context.assets.openFd(path).use { afd ->
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            mp.isLooping = false
            val vol = if (isMuted) 0f else 0.95f
            mp.setVolume(vol, vol)
            mp.prepare()
            mp.start()
            outcomePlayer = mp
        }
    }

    fun stopOutcomeMusic() {
        runCatching {
            outcomePlayer?.stop()
            outcomePlayer?.release()
        }
        outcomePlayer = null
    }

    private fun applyVolumes() {
        val bgmVol = if (isMuted) 0f else 0.56f
        val outVol = if (isMuted) 0f else 0.95f
        runCatching { bgmPlayer?.setVolume(bgmVol, bgmVol) }
        runCatching { outcomePlayer?.setVolume(outVol, outVol) }
    }

    fun release() {
        stopBattleBgm()
        stopOutcomeMusic()
    }

    private fun findAssetPath(
        directCandidates: List<String>,
        scanDirs: List<String>,
        includeKeywords: List<String>,
        excludeKeywords: List<String>
    ): String? {
        val audioExts = setOf("ogg", "mp3", "wav", "m4a", "aac")
        for (path in directCandidates) {
            val exists = runCatching {
                context.assets.openFd(path).close()
                true
            }.getOrDefault(false)
            if (exists) return path
        }

        for (dir in scanDirs) {
            val files = runCatching { context.assets.list(dir)?.toList() }.getOrNull().orEmpty()
            val matched = files
                .filter { fn ->
                    val ext = fn.substringAfterLast('.', "").lowercase(Locale.US)
                    val lower = fn.lowercase(Locale.US)
                    ext in audioExts &&
                        includeKeywords.any { lower.contains(it) } &&
                        excludeKeywords.none { lower.contains(it) }
                }
                .sorted()
                .firstOrNull()

            if (matched != null) {
                return if (dir.isEmpty()) matched else "$dir/$matched"
            }
        }

        if (excludeKeywords.contains("win")) {
            for (dir in listOf("battle/bgm", "bgm")) {
                val files = runCatching { context.assets.list(dir)?.toList() }.getOrNull().orEmpty()
                val anyTrack = files
                    .filter { fn ->
                        val ext = fn.substringAfterLast('.', "").lowercase(Locale.US)
                        val lower = fn.lowercase(Locale.US)
                        ext in audioExts && excludeKeywords.none { lower.contains(it) }
                    }
                    .sorted()
                    .firstOrNull()
                if (anyTrack != null) return "$dir/$anyTrack"
            }
        }

        return null
    }
}

object StoryUnitStatsResolver {

    const val BAHAMUT_CAT_ID = 25
    const val BAHAMUT_FORM_2_INDEX = 1

    const val EVA_02_CAT_ID = 414
    const val EVA_02_FORM_1_INDEX = 0

    private val DEFAULT_GROWTH_CURVE = List(20) { 20 }

    private val COOLDOWN_BY_CAT_ID: Map<Int, Float> = mapOf(
        0 to 5f,
        1 to 5f,
        2 to 9f,
        3 to 15f,
        4 to 10f
    )

    private val COST_BY_CAT_ID: Map<Int, Int> = mapOf(
        0 to 100,
        1 to 200,
        2 to 400,
        3 to 800,
        4 to 1000
    )

    private val FALLBACK_CAT_STATS: Map<Pair<Int, Int>, StoryUnitStats> = mapOf(
        (25 to 1) to StoryUnitStats(
            unitId = 25,
            formIndex = 1,
            isEnemy = false,
            displayName = "Crazed Bahamut Cat",
            maxHp = 3200,
            moveSpeed = 6,
            hits = listOf(AttackHit(baseDamage = 5000, hitFrame = 121)),
            attackRange = 450,
            knockbacks = 3,
            tbaFrames = 220,
            attackTypeMask = 2,
            cooldownSeconds = 0f,
            summonCost = 0
        ),
        (414 to 0) to StoryUnitStats(
            unitId = 414,
            formIndex = 0,
            isEnemy = false,
            displayName = "EVA 02",
            maxHp = 2400,
            moveSpeed = 12,
            hits = listOf(AttackHit(baseDamage = 1800, hitFrame = 20)),
            attackRange = 400,
            knockbacks = 4,
            tbaFrames = 90,
            attackTypeMask = 2,
            cooldownSeconds = 60f,
            summonCost = 3000
        ),
        (0 to 0) to StoryUnitStats(
            unitId = 0,
            formIndex = 0,
            isEnemy = false,
            displayName = "Cat",
            maxHp = 100,
            moveSpeed = 10,
            hits = listOf(AttackHit(baseDamage = 8, hitFrame = 8)),
            attackRange = 140,
            knockbacks = 3,
            tbaFrames = 37,
            attackTypeMask = 1,
            cooldownSeconds = 5f,
            summonCost = 100
        ),
        (1 to 0) to StoryUnitStats(
            unitId = 1,
            formIndex = 0,
            isEnemy = false,
            displayName = "Tank Cat",
            maxHp = 400,
            moveSpeed = 8,
            hits = listOf(AttackHit(baseDamage = 2, hitFrame = 8)),
            attackRange = 110,
            knockbacks = 1,
            tbaFrames = 67,
            attackTypeMask = 1,
            cooldownSeconds = 5f,
            summonCost = 200
        ),
        (2 to 0) to StoryUnitStats(
            unitId = 2,
            formIndex = 0,
            isEnemy = false,
            displayName = "Axe Cat",
            maxHp = 200,
            moveSpeed = 12,
            hits = listOf(AttackHit(baseDamage = 25, hitFrame = 8)),
            attackRange = 130,
            knockbacks = 3,
            tbaFrames = 37,
            attackTypeMask = 1,
            cooldownSeconds = 9f,
            summonCost = 400
        ),
        (3 to 0) to StoryUnitStats(
            unitId = 3,
            formIndex = 0,
            isEnemy = false,
            displayName = "Gross Cat",
            maxHp = 400,
            moveSpeed = 10,
            hits = listOf(AttackHit(baseDamage = 50, hitFrame = 13)),
            attackRange = 350,
            knockbacks = 3,
            tbaFrames = 77,
            attackTypeMask = 2,
            cooldownSeconds = 15f,
            summonCost = 800
        ),
        (4 to 0) to StoryUnitStats(
            unitId = 4,
            formIndex = 0,
            isEnemy = false,
            displayName = "Cow Cat",
            maxHp = 500,
            moveSpeed = 30,
            hits = listOf(AttackHit(baseDamage = 15, hitFrame = 5)),
            attackRange = 140,
            knockbacks = 3,
            tbaFrames = 13,
            attackTypeMask = 2,
            cooldownSeconds = 10f,
            summonCost = 1000
        )
    )

    private val FALLBACK_ENEMY_STATS: Map<Int, StoryUnitStats> = mapOf(
        0 to StoryUnitStats(
            unitId = 0,
            formIndex = 0,
            isEnemy = true,
            displayName = "Doge",
            maxHp = 90,
            moveSpeed = 4,
            hits = listOf(AttackHit(baseDamage = 8, hitFrame = 8)),
            attackRange = 110,
            knockbacks = 3,
            tbaFrames = 47,
            attackTypeMask = 1
        ),
        1 to StoryUnitStats(
            unitId = 1,
            formIndex = 0,
            isEnemy = true,
            displayName = "Snache",
            maxHp = 100,
            moveSpeed = 6,
            hits = listOf(AttackHit(baseDamage = 15, hitFrame = 8)),
            attackRange = 110,
            knockbacks = 3,
            tbaFrames = 37,
            attackTypeMask = 1
        ),
        2 to StoryUnitStats(
            unitId = 2,
            formIndex = 0,
            isEnemy = true,
            displayName = "Those Guys",
            maxHp = 140,
            moveSpeed = 5,
            hits = listOf(AttackHit(baseDamage = 20, hitFrame = 8)),
            attackRange = 120,
            knockbacks = 3,
            tbaFrames = 45,
            attackTypeMask = 1
        ),
        3 to StoryUnitStats(
            unitId = 3,
            formIndex = 0,
            isEnemy = true,
            displayName = "Hippoe",
            maxHp = 1000,
            moveSpeed = 1,
            hits = listOf(AttackHit(baseDamage = 100, hitFrame = 25)),
            attackRange = 180,
            knockbacks = 1,
            tbaFrames = 75,
            attackTypeMask = 2
        ),
        4 to StoryUnitStats(
            unitId = 4,
            formIndex = 0,
            isEnemy = true,
            displayName = "Pigge",
            maxHp = 1800,
            moveSpeed = 2,
            hits = listOf(AttackHit(baseDamage = 120, hitFrame = 20)),
            attackRange = 160,
            knockbacks = 2,
            tbaFrames = 65,
            attackTypeMask = 2
        ),
        5 to StoryUnitStats(
            unitId = 5,
            formIndex = 0,
            isEnemy = true,
            displayName = "Le'boin",
            maxHp = 4000,
            moveSpeed = 2,
            hits = listOf(AttackHit(baseDamage = 240, hitFrame = 35)),
            attackRange = 400,
            knockbacks = 2,
            tbaFrames = 95,
            attackTypeMask = 2
        ),
        6 to StoryUnitStats(
            unitId = 6,
            formIndex = 0,
            isEnemy = true,
            displayName = "Kang Roo",
            maxHp = 3500,
            moveSpeed = 8,
            hits = listOf(AttackHit(baseDamage = 140, hitFrame = 10)),
            attackRange = 160,
            knockbacks = 3,
            tbaFrames = 20,
            attackTypeMask = 2
        ),
        18 to StoryUnitStats(
            unitId = 18,
            formIndex = 0,
            isEnemy = true,
            displayName = "Teacher Bun Bun",
            maxHp = 9999,
            moveSpeed = 9,
            hits = listOf(AttackHit(baseDamage = 420, hitFrame = 18)),
            attackRange = 200,
            knockbacks = 5,
            tbaFrames = 24,
            attackTypeMask = 2
        )
    )

    fun resolvePlayerDisplayName(context: Context, explicitUsername: String): String {
        val trimmedExplicit = explicitUsername.trim()
        if (trimmedExplicit.isNotEmpty()) return trimmedExplicit

        val targetKeys = listOf(
            "username",
            "user_name",
            "userName",
            "player_name",
            "playerName",
            "nickname",
            "nick_name",
            "profile_name",
            "profileName",
            "display_name",
            "displayName",
            "tbc_username"
        )

        val prefNames = mutableSetOf(
            "tbc_prefs",
            "story_prefs",
            "user_prefs",
            "app_prefs",
            "profile_prefs",
            "settings",
            "${context.packageName}_preferences"
        )

        runCatching {
            val prefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
            if (prefsDir.exists() && prefsDir.isDirectory) {
                prefsDir.listFiles()?.forEach { file ->
                    if (file.name.endsWith(".xml")) {
                        prefNames.add(file.name.removeSuffix(".xml"))
                    }
                }
            }
        }

        for (prefName in prefNames) {
            val prefs = runCatching {
                context.getSharedPreferences(prefName, Context.MODE_PRIVATE)
            }.getOrNull() ?: continue

            for (key in targetKeys) {
                val value = runCatching { prefs.getString(key, null) }.getOrNull()?.trim()
                if (!value.isNullOrEmpty()) return value
            }

            val allEntries = runCatching { prefs.all }.getOrNull().orEmpty()
            for ((k, v) in allEntries) {
                if (v is String && v.isNotBlank() &&
                    (k.contains("username", ignoreCase = true) ||
                        k.contains("player_name", ignoreCase = true) ||
                        k.contains("nickname", ignoreCase = true))
                ) {
                    return v.trim()
                }
            }
        }

        return "miyakashi11"
    }

    fun resolveBahamutForm2Stats(catGroups: List<CatGroup>): StoryUnitStats {
        val bahamutId = catGroups.firstOrNull { it.id == BAHAMUT_CAT_ID }?.id
            ?: catGroups.firstOrNull { grp ->
                grp.forms.any { f -> f.name.contains("Bahamut", ignoreCase = true) }
            }?.id
            ?: BAHAMUT_CAT_ID

        return resolveCatLevel1Stats(
            catGroups = catGroups,
            catId = bahamutId,
            formIndex = BAHAMUT_FORM_2_INDEX
        )
    }

    fun resolveEva02Form1Stats(catGroups: List<CatGroup>): StoryUnitStats {
        return resolveCatLevel1Stats(
            catGroups = catGroups,
            catId = EVA_02_CAT_ID,
            formIndex = EVA_02_FORM_1_INDEX
        )
    }

    fun resolveFirstFiveNormalCats(catGroups: List<CatGroup>): List<StoryUnitStats> {
        return (0..4).map { catId ->
            resolveCatLevel1Stats(
                catGroups = catGroups,
                catId = catId,
                formIndex = 0
            )
        }
    }

    fun resolveCatAtLevel(
        catGroups: List<CatGroup>,
        catId: Int,
        formIndex: Int,
        level: Int
    ): StoryUnitStats {
        return resolveCatLevel1Stats(
            catGroups = catGroups,
            catId = catId,
            formIndex = formIndex
        ).atBattleLevel(level)
    }

    fun resolveCatLevel1Stats(
        catGroups: List<CatGroup>,
        catId: Int,
        formIndex: Int
    ): StoryUnitStats {
        val fallback = FALLBACK_CAT_STATS[catId to formIndex]
            ?: StoryUnitStats(
                unitId = catId,
                formIndex = formIndex,
                isEnemy = false,
                displayName = String.format(Locale.US, "Cat #%03d", catId),
                maxHp = 100,
                moveSpeed = 10,
                hits = listOf(AttackHit(baseDamage = 10, hitFrame = 8)),
                attackRange = 140,
                knockbacks = 3,
                tbaFrames = 40,
                attackTypeMask = 1,
                cooldownSeconds = COOLDOWN_BY_CAT_ID[catId] ?: 5f,
                summonCost = COST_BY_CAT_ID[catId] ?: 100,
                growthCurve = DEFAULT_GROWTH_CURVE
            )

        val grp = catGroups.firstOrNull { it.id == catId }
        val form = grp?.forms?.getOrNull(formIndex) ?: grp?.forms?.firstOrNull()
        val resolvedCooldown = COOLDOWN_BY_CAT_ID[catId]
            ?: form?.baseCooldownFrames?.takeIf { it > 0 }?.let { (it / 30f).coerceIn(3f, 25f) }
            ?: fallback.cooldownSeconds
        val resolvedCost = COST_BY_CAT_ID[catId]
            ?: form?.baseCostCh1?.takeIf { it > 0 }?.coerceIn(50, MAX_WALLET_COST)
            ?: fallback.summonCost

        if (form == null) return fallback

        val cleanName = StoryScriptRegistry.cleanUnitDisplayName(form.name)
            .takeIf { it.isNotBlank() }
            ?: fallback.displayName

        val validHits = form.hits.filter { it.baseDamage > 0 }
            .ifEmpty { fallback.hits }
        val resolvedHp = form.baseHp.takeIf { it > 0 } ?: fallback.maxHp
        val resolvedCurve = form.curve.ifEmpty { DEFAULT_GROWTH_CURVE }

        return StoryUnitStats(
            unitId = catId,
            formIndex = formIndex,
            isEnemy = false,
            displayName = cleanName,
            maxHp = resolvedHp,
            moveSpeed = form.speed.takeIf { it > 0 } ?: fallback.moveSpeed,
            hits = validHits,
            attackRange = form.range.takeIf { it > 0 } ?: fallback.attackRange,
            knockbacks = form.knockbacks.coerceAtLeast(1),
            tbaFrames = form.tbaFrames.coerceAtLeast(0),
            attackTypeMask = form.attackTypeMask,
            cooldownSeconds = resolvedCooldown,
            summonCost = resolvedCost,
            level = 1,
            baseLv1Hp = resolvedHp,
            baseLv1Hits = validHits,
            growthCurve = resolvedCurve
        )
    }

    fun resolveStageRoster(
        session: StoryBattleSession,
        enemyUnits: List<EnemyUnit>
    ): StoryStageRoster {
        val stageDigits = session.stageCode.filter { it.isDigit() }
        val stageOrdinal = stageDigits.takeLast(1).toIntOrNull() ?: 1

        val blueprint = when {
            session.isTutorial || stageOrdinal <= 1 -> {
                StageBlueprint(
                    bossId = 3,
                    bossHpMult = 6.0f,
                    bossAtkMult = 1.5f,
                    bossSpeedOverride = 1,
                    mobIds = listOf(0, 1),
                    spawnIntervalSec = 5.6f
                )
            }
            stageOrdinal == 2 -> {
                StageBlueprint(
                    bossId = 4,
                    bossHpMult = 3.5f,
                    bossAtkMult = 1.6f,
                    bossSpeedOverride = 2,
                    mobIds = listOf(0, 1, 2),
                    spawnIntervalSec = 5.0f
                )
            }
            stageOrdinal == 3 -> {
                StageBlueprint(
                    bossId = 5,
                    bossHpMult = 2.4f,
                    bossAtkMult = 1.4f,
                    bossSpeedOverride = 2,
                    mobIds = listOf(1, 2),
                    spawnIntervalSec = 4.8f
                )
            }
            else -> {
                StageBlueprint(
                    bossId = 18,
                    bossHpMult = 1.2f,
                    bossAtkMult = 1.0f,
                    bossSpeedOverride = null,
                    mobIds = listOf(0, 1, 2),
                    spawnIntervalSec = 4.5f
                )
            }
        }

        val rawBoss = resolveEnemyStats(enemyUnits, blueprint.bossId)
        val tunedBoss = rawBoss.copy(
            maxHp = (rawBoss.maxHp * blueprint.bossHpMult).toInt().coerceAtLeast(1500),
            moveSpeed = blueprint.bossSpeedOverride ?: rawBoss.moveSpeed,
            hits = rawBoss.hits.map { h ->
                h.copy(baseDamage = (h.baseDamage * blueprint.bossAtkMult).toInt().coerceAtLeast(10))
            }
        )

        val mobs = blueprint.mobIds.map { id -> resolveEnemyStats(enemyUnits, id) }
        return StoryStageRoster(
            bossStats = tunedBoss,
            mobPool = mobs,
            mobSpawnIntervalSec = blueprint.spawnIntervalSec
        )
    }

    private data class StageBlueprint(
        val bossId: Int,
        val bossHpMult: Float,
        val bossAtkMult: Float,
        val bossSpeedOverride: Int?,
        val mobIds: List<Int>,
        val spawnIntervalSec: Float
    )

    fun resolveEnemyStats(
        enemyUnits: List<EnemyUnit>,
        enemyId: Int
    ): StoryUnitStats {
        val fallback = FALLBACK_ENEMY_STATS[enemyId]
            ?: StoryUnitStats(
                unitId = enemyId,
                formIndex = 0,
                isEnemy = true,
                displayName = String.format(Locale.US, "Enemy #%03d", enemyId),
                maxHp = 200,
                moveSpeed = 5,
                hits = listOf(AttackHit(baseDamage = 20, hitFrame = 10)),
                attackRange = 130,
                knockbacks = 3,
                tbaFrames = 45,
                attackTypeMask = 1
            )

        val unit = enemyUnits.firstOrNull { it.id == enemyId } ?: return fallback
        val cleanName = StoryScriptRegistry.cleanUnitDisplayName(unit.name)
            .takeIf { it.isNotBlank() }
            ?: fallback.displayName
        val validHits = unit.hits.filter { it.baseDamage > 0 }
            .ifEmpty { fallback.hits }

        val resolvedSpeed = if (enemyId == 3) {
            1
        } else {
            unit.speed.takeIf { it > 0 } ?: fallback.moveSpeed
        }

        return StoryUnitStats(
            unitId = enemyId,
            formIndex = 0,
            isEnemy = true,
            displayName = cleanName,
            maxHp = unit.baseHp.takeIf { it > 0 } ?: fallback.maxHp,
            moveSpeed = resolvedSpeed,
            hits = validHits,
            attackRange = unit.range.takeIf { it > 0 } ?: fallback.attackRange,
            knockbacks = unit.knockbacks.coerceAtLeast(1),
            tbaFrames = unit.tbaFrames.coerceAtLeast(0),
            attackTypeMask = unit.attackTypeMask
        )
    }

    fun loadUnitIconBitmap(
        context: Context,
        iconLoader: IconPackLoader?,
        animLoader: AnimPackLoader?,
        catId: Int,
        formIndex: Int
    ): ImageBitmap? {
        if (iconLoader != null) {
            val fromLoader = invokeIconLoader(iconLoader, catId, formIndex)
            if (fromLoader != null) return fromLoader
        }

        val formLetter = when (formIndex) {
            0 -> "f"
            1 -> "c"
            2 -> "s"
            else -> "u"
        }
        val id3 = String.format(Locale.US, "%03d", catId)
        val candidates = listOf(
            "icons/uni${id3}_${formLetter}00.png",
            "icons/uni${id3}_${formLetter}.png",
            "icons/${id3}_${formIndex}.png",
            "icons/${id3}_${formLetter}.png",
            "icon/uni${id3}_${formLetter}00.png",
            "icon/${id3}_${formIndex}.png",
            "cat_icons/uni${id3}_${formLetter}00.png",
            "cat_icons/${id3}_${formIndex}.png"
        )
        for (path in candidates) {
            val bmp = runCatching {
                context.assets.open(path).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bmp != null) return bmp.asImageBitmap()
        }

        if (animLoader != null) {
            val bundle = runCatching {
                animLoader.loadCatAnim(catId, formIndex) ?: animLoader.loadCatAnim(catId, 0)
            }.getOrNull()
            if (bundle != null) {
                return renderBundlePortrait(bundle, flipHorizontal = false)
            }
        }

        return null
    }

    fun loadEnemyIconBitmap(
        context: Context,
        animLoader: AnimPackLoader?,
        enemyId: Int
    ): ImageBitmap? {
        val id3 = String.format(Locale.US, "%03d", enemyId)
        val candidates = listOf(
            "icons/edi_${id3}.png",
            "icons/enemy_${id3}.png",
            "icons/e_${id3}.png",
            "icon/edi_${id3}.png"
        )
        for (path in candidates) {
            val bmp = runCatching {
                context.assets.open(path).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bmp != null) return bmp.asImageBitmap()
        }

        if (animLoader != null) {
            val bundle = runCatching { animLoader.loadEnemyAnim(enemyId) }.getOrNull()
            if (bundle != null) {
                return renderBundlePortrait(bundle, flipHorizontal = true)
            }
        }
        return null
    }

    private fun renderBundlePortrait(
        bundle: com.hina.tbcbook.core.anim.UnitAnimBundle,
        flipHorizontal: Boolean
    ): ImageBitmap {
        val idleAnim = bundle.animations[AnimType.IDLE]
            ?: bundle.animations[AnimType.WALK]
            ?: bundle.animations.values.firstOrNull()
        val metrics = UnitAnimRenderer.measureCanonicalMetrics(bundle)
        val bw = metrics.bodyBounds.width().coerceAtLeast(24f)
        val bh = metrics.bodyBounds.height().coerceAtLeast(24f)

        val outW = 110
        val outH = 85
        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val scale = min((outW * 0.82f) / bw, (outH * 0.82f) / bh)
        val centerX = outW * 0.5f
        val originX = if (flipHorizontal) {
            centerX + metrics.anchorOffsetX * scale
        } else {
            centerX - metrics.anchorOffsetX * scale
        }
        val originY = outH * 0.88f - metrics.bodyBounds.bottom * scale

        UnitAnimRenderer.drawUnitFrame(
            canvas = canvas,
            bundle = bundle,
            anim = idleAnim,
            frame = 0f,
            originX = originX,
            originY = originY,
            renderScale = scale,
            flipHorizontal = flipHorizontal,
            paint = paint
        )
        return bmp.asImageBitmap()
    }

    private fun invokeIconLoader(
        loader: IconPackLoader,
        catId: Int,
        formIndex: Int
    ): ImageBitmap? {
        val methods = loader.javaClass.methods.filter { m ->
            val params = m.parameterTypes
            params.size == 2 &&
                (params[0] == Int::class.javaPrimitiveType || params[0] == Int::class.java) &&
                (params[1] == Int::class.javaPrimitiveType || params[1] == Int::class.java) &&
                (m.name.contains("cat", ignoreCase = true) ||
                    m.name.contains("icon", ignoreCase = true) ||
                    m.name.contains("unit", ignoreCase = true))
        }
        for (method in methods) {
            val res = runCatching { method.invoke(loader, catId, formIndex) }.getOrNull()
            if (res is ImageBitmap) return res
            if (res is Bitmap) return res.asImageBitmap()
        }
        return null
    }
}


data class EquippedCatSlot(
    val catId: Int,
    val formIndex: Int
) {
    val slotKey: String
        get() = "${catId}_${formIndex}"
}

/**
 * Lưu trữ bền vững cho hệ thống XP, mở khóa mèo, cấp độ mèo (Lv.1..30)
 * và Đội hình ra trận 5 ô (Formation) dùng chung giữa Sảnh, Formation và Story Mode.
 */
object StoryProgressionManager {
    const val MAX_FORMATION_SLOTS = 5
    const val DEFAULT_STARTING_XP = 5000L

    private const val PREFS_NAME = "hina_tbc_progression_prefs"
    private const val KEY_PLAYER_XP = "player_total_xp"
    private const val KEY_UNLOCKED_IDS = "unlocked_cat_ids"
    private const val KEY_FORMATION_SLOTS = "equipped_formation_slots_v1"
    private const val KEY_CAT_LEVEL_PREFIX = "cat_saved_level_"
    private const val KEY_CAT_FORM_PREFIX = "cat_preferred_form_"

    val DEFAULT_UNLOCKED_CAT_IDS: Set<Int> = setOf(0, 1, 2, 3, 4)

    private val DEFAULT_FORMATION: List<EquippedCatSlot?> = listOf(
        EquippedCatSlot(0, 0),
        EquippedCatSlot(1, 0),
        EquippedCatSlot(2, 0),
        EquippedCatSlot(3, 0),
        EquippedCatSlot(4, 0)
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getXp(context: Context): Long {
        val p = prefs(context)
        if (!p.contains(KEY_PLAYER_XP)) {
            p.edit().putLong(KEY_PLAYER_XP, DEFAULT_STARTING_XP).apply()
            return DEFAULT_STARTING_XP
        }
        return p.getLong(KEY_PLAYER_XP, DEFAULT_STARTING_XP).coerceAtLeast(0L)
    }

    fun setXp(context: Context, value: Long): Long {
        val clamped = value.coerceAtLeast(0L)
        prefs(context).edit().putLong(KEY_PLAYER_XP, clamped).apply()
        return clamped
    }

    fun addXp(context: Context, delta: Long): Long {
        if (delta <= 0L) return getXp(context)
        val next = (getXp(context) + delta).coerceAtMost(999_999_999L)
        prefs(context).edit().putLong(KEY_PLAYER_XP, next).apply()
        return next
    }

    fun spendXp(context: Context, cost: Long): Boolean {
        if (cost <= 0L) return true
        val current = getXp(context)
        if (current < cost) return false
        prefs(context).edit().putLong(KEY_PLAYER_XP, current - cost).apply()
        return true
    }

    fun xpCostForNextLevel(currentLevel: Int): Long {
        val lv = currentLevel.coerceIn(1, MAX_BATTLE_CAT_LEVEL - 1)
        return 400L * lv.toLong()
    }

    /**
     * Tính số cấp tối đa có thể nâng (tối đa `requestedSteps` và không vượt quá Lv.30 / XP hiện có)
     * cùng tổng lượng XP tiêu tốn.
     */
    fun previewXpUpgrade(
        currentLevel: Int,
        requestedSteps: Int,
        availableXp: Long
    ): Pair<Int, Long> {
        var simLv = currentLevel.coerceIn(1, MAX_BATTLE_CAT_LEVEL)
        var remXp = availableXp.coerceAtLeast(0L)
        var gained = 0
        var totalCost = 0L

        while (gained < requestedSteps && simLv < MAX_BATTLE_CAT_LEVEL) {
            val stepCost = xpCostForNextLevel(simLv)
            if (remXp < stepCost) break
            remXp -= stepCost
            totalCost += stepCost
            simLv += 1
            gained += 1
        }
        return gained to totalCost
    }

    fun getCatLevel(context: Context, catId: Int): Int {
        return prefs(context)
            .getInt("$KEY_CAT_LEVEL_PREFIX$catId", 1)
            .coerceIn(1, MAX_BATTLE_CAT_LEVEL)
    }

    fun upgradeCatWithXp(context: Context, catId: Int, requestedSteps: Int): Int {
        val currentLv = getCatLevel(context, catId)
        val currentXp = getXp(context)
        val (gainable, totalCost) = previewXpUpgrade(currentLv, requestedSteps, currentXp)
        if (gainable <= 0 || totalCost <= 0L) return 0
        if (!spendXp(context, totalCost)) return 0
        val newLv = (currentLv + gainable).coerceIn(1, MAX_BATTLE_CAT_LEVEL)
        prefs(context).edit().putInt("$KEY_CAT_LEVEL_PREFIX$catId", newLv).apply()
        return gainable
    }

    fun getUnlockedCatIds(context: Context): Set<Int> {
        val raw = prefs(context).getStringSet(KEY_UNLOCKED_IDS, null)
        if (raw.isNullOrEmpty()) {
            val defaultStrings = DEFAULT_UNLOCKED_CAT_IDS.map { it.toString() }.toSet()
            prefs(context).edit().putStringSet(KEY_UNLOCKED_IDS, defaultStrings).apply()
            return DEFAULT_UNLOCKED_CAT_IDS
        }
        val parsed = raw.mapNotNull { it.toIntOrNull() }.toSet()
        return DEFAULT_UNLOCKED_CAT_IDS + parsed
    }

    fun isCatUnlocked(context: Context, catId: Int): Boolean {
        return catId in getUnlockedCatIds(context)
    }

    fun unlockCat(context: Context, catId: Int) {
        val current = getUnlockedCatIds(context).toMutableSet()
        if (current.add(catId)) {
            prefs(context).edit()
                .putStringSet(KEY_UNLOCKED_IDS, current.map { it.toString() }.toSet())
                .apply()
        }
    }

    fun getUnlockXpCost(rarity: Int): Long = when (rarity) {
        0 -> 500L
        1 -> 1200L
        2 -> 2000L
        3 -> 3500L
        4 -> 6000L
        5 -> 10000L
        else -> 2500L
    }

    fun unlockCatWithXp(context: Context, catId: Int, rarity: Int): Boolean {
        if (isCatUnlocked(context, catId)) return true
        val cost = getUnlockXpCost(rarity)
        if (!spendXp(context, cost)) return false
        unlockCat(context, catId)
        return true
    }

    fun getPreferredForm(context: Context, catId: Int, maxFormIndex: Int): Int {
        val safeMax = maxFormIndex.coerceAtLeast(0)
        return prefs(context)
            .getInt("$KEY_CAT_FORM_PREFIX$catId", 0)
            .coerceIn(0, safeMax)
    }

    fun setPreferredForm(context: Context, catId: Int, formIndex: Int) {
        prefs(context).edit()
            .putInt("$KEY_CAT_FORM_PREFIX$catId", formIndex.coerceAtLeast(0))
            .apply()
    }

    fun getFormation(context: Context): List<EquippedCatSlot?> {
        val raw = prefs(context).getString(KEY_FORMATION_SLOTS, null)
        if (raw.isNullOrBlank()) {
            saveFormation(context, DEFAULT_FORMATION)
            return DEFAULT_FORMATION
        }
        val tokens = raw.split(",")
        val parsed = MutableList<EquippedCatSlot?>(MAX_FORMATION_SLOTS) { idx ->
            val token = tokens.getOrNull(idx)?.trim().orEmpty()
            if (token.isEmpty() || token == "empty") {
                null
            } else {
                val parts = token.split(":")
                val id = parts.getOrNull(0)?.toIntOrNull()
                val form = parts.getOrNull(1)?.toIntOrNull() ?: 0
                if (id != null) EquippedCatSlot(id, form.coerceAtLeast(0)) else null
            }
        }
        if (parsed.all { it == null }) {
            saveFormation(context, DEFAULT_FORMATION)
            return DEFAULT_FORMATION
        }
        return parsed
    }

    fun saveFormation(context: Context, slots: List<EquippedCatSlot?>) {
        val normalized = List(MAX_FORMATION_SLOTS) { idx -> slots.getOrNull(idx) }
        val encoded = normalized.joinToString(",") { slot ->
            if (slot == null) "empty" else "${slot.catId}:${slot.formIndex}"
        }
        prefs(context).edit().putString(KEY_FORMATION_SLOTS, encoded).apply()
    }

    fun equipCatToSlot(
        context: Context,
        targetSlotIndex: Int,
        catId: Int,
        formIndex: Int
    ): List<EquippedCatSlot?> {
        val safeIdx = targetSlotIndex.coerceIn(0, MAX_FORMATION_SLOTS - 1)
        val current = getFormation(context).toMutableList()
        val existingIdx = current.indexOfFirst { it?.catId == catId }
        val incoming = EquippedCatSlot(catId, formIndex.coerceAtLeast(0))

        if (existingIdx >= 0 && existingIdx != safeIdx) {
            val displaced = current[safeIdx]
            current[safeIdx] = incoming
            current[existingIdx] = displaced
        } else {
            current[safeIdx] = incoming
        }
        setPreferredForm(context, catId, formIndex)
        saveFormation(context, current)
        return current
    }

    fun updateEquippedFormIfPresent(
        context: Context,
        catId: Int,
        newFormIndex: Int
    ): List<EquippedCatSlot?> {
        setPreferredForm(context, catId, newFormIndex)
        val current = getFormation(context).toMutableList()
        val idx = current.indexOfFirst { it?.catId == catId }
        if (idx >= 0) {
            current[idx] = EquippedCatSlot(catId, newFormIndex.coerceAtLeast(0))
            saveFormation(context, current)
        }
        return current
    }

    fun removeSlot(context: Context, slotIndex: Int): List<EquippedCatSlot?> {
        val safeIdx = slotIndex.coerceIn(0, MAX_FORMATION_SLOTS - 1)
        val current = getFormation(context).toMutableList()
        val occupiedCount = current.count { it != null }
        if (occupiedCount <= 1 && current[safeIdx] != null) {
            return current
        }
        current[safeIdx] = null
        saveFormation(context, current)
        return current
    }

    /**
     * Trả về danh sách unit trong đội hình ra trận (đã áp dụng Form được chọn và Cấp độ nâng bằng XP).
     */
    fun resolveActiveBattleSquad(
        context: Context,
        catGroups: List<CatGroup>
    ): List<StoryUnitStats> {
        val slots = getFormation(context).filterNotNull()
        if (slots.isEmpty()) {
            return StoryUnitStatsResolver.resolveFirstFiveNormalCats(catGroups)
        }
        return slots.map { slot ->
            val savedLv = getCatLevel(context, slot.catId)
            StoryUnitStatsResolver.resolveCatAtLevel(
                catGroups = catGroups,
                catId = slot.catId,
                formIndex = slot.formIndex,
                level = savedLv
            )
        }
    }
}
