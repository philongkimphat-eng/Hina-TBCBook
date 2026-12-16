package com.hina.tbcbook.ui.story

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import java.io.File
import java.util.Locale

class StoryAudioManager(private val context: Context) {

    companion object {
        private val AUDIO_EXTS = setOf("ogg", "mp3", "wav", "m4a")
        private val STORY_SFX_DIRS = listOf(
            "story/sfx",
            "battle/story/sfx",
            "sfx/story",
            "battle/sfx",
            "sfx"
        )
        private val STORY_VOICE_DIRS = listOf(
            "story/voice",
            "battle/story/voice",
            "voice/story",
            "story/voices",
            "battle/story/voices",
            "story/sfx",
            "sfx"
        )
        private val TIMEOUT_EXTRA_DIRS = listOf(
            "story/sfx",
            "story/bgm",
            "story/voice",
            "battle/story/sfx",
            "battle/bgm",
            "sfx",
            "bgm"
        )
    }

    private var soundPool: SoundPool? = null
    private var storyTapSoundId: Int = 0
    private var isTapSoundReady: Boolean = false
    private var storySummonSoundId: Int = 0
    private var isSummonSoundReady: Boolean = false

    private var tutorialPowerGrantSoundId: Int = 0
    private var isPowerGrantReady: Boolean = false
    private var tutorialAlertSoundId: Int = 0
    private var isAlertReady: Boolean = false
    private var tutorialEndCueAssetPath: String? = null

    // 3 tài nguyên âm thanh cho sự kiện hết giờ (30s -> 00:00 -> InHere + Voice)
    private var timeout30sAssetPath: String? = null
    private var timeoutInHereAssetPath: String? = null
    private var timeoutVoiceAssetPath: String? = null

    private var timeout30sPlayer: MediaPlayer? = null
    private var isTimeout30sStartedThisRun: Boolean = false
    private var inHerePlayer: MediaPlayer? = null
    private var timeoutVoicePlayer: MediaPlayer? = null

    private var voicePlayer: MediaPlayer? = null
    private var endCuePlayer: MediaPlayer? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    var isMuted: Boolean = false
        set(value) {
            field = value
            val vol = if (value) 0f else 1f
            runCatching { timeout30sPlayer?.setVolume(vol, vol) }
            runCatching { inHerePlayer?.setVolume(vol, vol) }
            runCatching { timeoutVoicePlayer?.setVolume(vol, vol) }
            if (value) stopVoice()
        }

    init {
        initStorySfx()
    }

    private fun initStorySfx() {
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val pool = SoundPool.Builder()
                .setMaxStreams(8)
                .setAudioAttributes(attrs)
                .build()

            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    when (sampleId) {
                        storyTapSoundId -> isTapSoundReady = true
                        storySummonSoundId -> isSummonSoundReady = true
                        tutorialPowerGrantSoundId -> isPowerGrantReady = true
                        tutorialAlertSoundId -> isAlertReady = true
                    }
                }
            }
            soundPool = pool

            val storyPriorityDirs = listOf("story/sfx", "battle/story/sfx", "sfx/story")
            val storyDiscovered = mutableListOf<String>()
            for (dir in storyPriorityDirs) {
                runCatching {
                    context.assets.list(dir)
                        ?.filter { name ->
                            name.substringAfterLast('.', "").lowercase(Locale.US) in AUDIO_EXTS
                        }
                        ?.sorted()
                        ?.forEach { storyDiscovered.add("$dir/$it") }
                }
            }

            val allDiscovered = mutableListOf<String>()
            for (dir in STORY_SFX_DIRS) {
                runCatching {
                    context.assets.list(dir)
                        ?.filter { name ->
                            name.substringAfterLast('.', "").lowercase(Locale.US) in AUDIO_EXTS
                        }
                        ?.sorted()
                        ?.forEach { allDiscovered.add("$dir/$it") }
                }
            }

            val allTimeoutDiscovered = LinkedHashSet<String>()
            for (dir in TIMEOUT_EXTRA_DIRS) {
                runCatching {
                    context.assets.list(dir)
                        ?.filter { name ->
                            name.substringAfterLast('.', "").lowercase(Locale.US) in AUDIO_EXTS
                        }
                        ?.sorted()
                        ?.forEach { allTimeoutDiscovered.add("$dir/$it") }
                }
            }
            val timeoutPoolFiles = allTimeoutDiscovered.toList()

            // Dò 3 tệp âm thanh sự kiện hết giờ (30s, InHere, Voice)
            timeout30sAssetPath = findMatchingTutorialAsset(
                allFiles = timeoutPoolFiles,
                explicitBaseNames = listOf(
                    "timeout_30s", "30_second", "30_seconds", "30second", "30seconds",
                    "30sec", "30s", "countdown_30", "timer_30"
                ),
                keywords = listOf("30_sec", "30sec", "30_s", "thirty", "countdown"),
                fallbackIndexed = null
            )

            timeoutInHereAssetPath = findMatchingTutorialAsset(
                allFiles = timeoutPoolFiles,
                explicitBaseNames = listOf(
                    "timeout_inhere", "inhere", "in_here", "it_is_here", "itishere", "overtime_inhere"
                ),
                keywords = listOf("inhere", "in_here", "it_is_here", "itishere"),
                fallbackIndexed = null
            )

            timeoutVoiceAssetPath = findMatchingTutorialAsset(
                allFiles = timeoutPoolFiles,
                explicitBaseNames = listOf(
                    "timeout_voice", "inhere_voice", "assassin_voice", "timeup_voice",
                    "overtime_voice", "voice_timeout", "voice_inhere"
                ),
                keywords = listOf("timeout_voice", "inhere_voice", "assassin_voice", "timeover", "time_over", "timeup", "time_up"),
                fallbackIndexed = null
            )

            // Loại trừ các tệp timeout/inhere để không bị nhận nhầm làm tiếng bấm nút
            fun isTimeoutFile(path: String): Boolean {
                val base = path.substringAfterLast('/').substringBeforeLast('.').lowercase(Locale.US)
                return base.contains("inhere") || base.contains("in_here") ||
                    base.contains("30sec") || base.contains("30_sec") || base.contains("timeout")
            }

            // 1. Nạp SFX bấm nút chung của Story (dùng cho cả Textbox và Chatbox)
            val tapCandidates = LinkedHashSet<String>()
            storyDiscovered.filterNot { path ->
                val base = path.substringAfterLast('/').substringBeforeLast('.').lowercase(Locale.US)
                isTimeoutFile(path) ||
                    base.contains("summon") || base.contains("deploy") || base.contains("spawn") ||
                    base.contains("tutorial") || base.contains("tut_")
            }.forEach { tapCandidates.add(it) }

            val extraTapPaths = listOf(
                "sfx/story_click", "sfx/story_tap", "sfx/vn_click", "sfx/dialogue_click",
                "story/click", "story/tap", "battle/story/click", "battle/story/tap"
            )
            for (base in extraTapPaths) {
                for (ext in AUDIO_EXTS) tapCandidates.add("$base.$ext")
            }

            var loadedTapPath: String? = null
            for (assetPath in tapCandidates) {
                val id = loadAssetIntoPool(pool, assetPath, "story_tap_sfx")
                if (id != 0) {
                    storyTapSoundId = id
                    loadedTapPath = assetPath
                    break
                }
            }

            // 2. Nạp SFX triệu hồi mèo
            val summonCandidates = LinkedHashSet<String>()
            storyDiscovered.filter { path ->
                val base = path.substringAfterLast('/').substringBeforeLast('.').lowercase(Locale.US)
                !isTimeoutFile(path) && (
                    base.contains("summon") || base.contains("deploy") || base.contains("spawn") || base.contains("cat")
                    )
            }.forEach { summonCandidates.add(it) }

            storyDiscovered.filter { it != loadedTapPath && !isTimeoutFile(it) }.forEach { summonCandidates.add(it) }

            val extraSummonPaths = listOf(
                "sfx/story_summon", "sfx/cat_summon", "sfx/deploy", "sfx/spawn",
                "story/summon", "battle/story/summon"
            )
            for (base in extraSummonPaths) {
                for (ext in AUDIO_EXTS) summonCandidates.add("$base.$ext")
            }

            for (assetPath in summonCandidates) {
                val id = loadAssetIntoPool(pool, assetPath, "story_summon_sfx")
                if (id != 0) {
                    storySummonSoundId = id
                    break
                }
            }

            // 3. Nạp 3 SFX của Tutorial
            val tutorialIndexed = allDiscovered.filter { path ->
                val base = path.substringAfterLast('/').substringBeforeLast('.').lowercase(Locale.US)
                !isTimeoutFile(path) && (base.startsWith("tutorial_") || base.startsWith("tut_"))
            }.sorted()

            val powerPath = findMatchingTutorialAsset(
                allFiles = allDiscovered.filterNot(::isTimeoutFile),
                explicitBaseNames = listOf(
                    "tutorial_power_grant", "tutorial_power", "tut_power", "power_grant", "tutorial_1", "tut_1"
                ),
                keywords = listOf("power", "grant", "magic", "unlock", "slot"),
                fallbackIndexed = tutorialIndexed.getOrNull(0)
            )
            if (powerPath != null) {
                tutorialPowerGrantSoundId = loadAssetIntoPool(pool, powerPath, "tut_power_sfx")
            }

            val alertPath = findMatchingTutorialAsset(
                allFiles = allDiscovered.filterNot(::isTimeoutFile),
                explicitBaseNames = listOf(
                    "tutorial_alert", "tut_alert", "tutorial_shock", "tut_shock", "tutorial_2", "tut_2"
                ),
                keywords = listOf("alert", "shock", "call", "phone", "notif", "ring", "warn", "startle"),
                fallbackIndexed = tutorialIndexed.getOrNull(1)
            )
            if (alertPath != null) {
                tutorialAlertSoundId = loadAssetIntoPool(pool, alertPath, "tut_alert_sfx")
            }

            tutorialEndCueAssetPath = findMatchingTutorialAsset(
                allFiles = allDiscovered.filterNot(::isTimeoutFile),
                explicitBaseNames = listOf(
                    "tutorial_end_cue", "tutorial_end", "tut_end", "tutorial_sleep", "tut_sleep", "tutorial_3", "tut_3"
                ),
                keywords = listOf("end", "sleep", "door", "outro", "final", "cue", "close"),
                fallbackIndexed = tutorialIndexed.getOrNull(2)
            )
        }
    }

    private fun findMatchingTutorialAsset(
        allFiles: List<String>,
        explicitBaseNames: List<String>,
        keywords: List<String>,
        fallbackIndexed: String?
    ): String? {
        for (explicit in explicitBaseNames) {
            val found = allFiles.firstOrNull { path ->
                val base = path.substringAfterLast('/').substringBeforeLast('.').lowercase(Locale.US)
                base == explicit
            }
            if (found != null) return found
        }

        val byKeyword = allFiles.firstOrNull { path ->
            val base = path.substringAfterLast('/').substringBeforeLast('.').lowercase(Locale.US)
            keywords.any { kw -> base.contains(kw) }
        }
        if (byKeyword != null) return byKeyword

        return fallbackIndexed
    }

    private fun loadAssetIntoPool(pool: SoundPool, assetPath: String, cachePrefix: String): Int {
        val directId = runCatching {
            context.assets.openFd(assetPath).use { afd -> pool.load(afd, 1) }
        }.getOrDefault(0)
        if (directId != 0) return directId

        val ext = assetPath.substringAfterLast('.', "ogg")
        val cached = ensureCachedAudio(assetPath, "$cachePrefix.$ext") ?: return 0
        return runCatching { pool.load(cached.absolutePath, 1) }.getOrDefault(0)
    }

    fun playStoryTapSfx() {
        if (isMuted) return
        val pool = soundPool ?: return
        if (storyTapSoundId != 0 && isTapSoundReady) {
            runCatching { pool.play(storyTapSoundId, 0.9f, 0.9f, 1, 0, 1.0f) }
        }
    }

    fun playSummonSfx() {
        if (isMuted) return
        val pool = soundPool ?: return
        if (storySummonSoundId != 0 && isSummonSoundReady) {
            runCatching { pool.play(storySummonSoundId, 0.95f, 0.95f, 1, 0, 1.0f) }
        } else if (storyTapSoundId != 0 && isTapSoundReady) {
            runCatching { pool.play(storyTapSoundId, 0.9f, 0.9f, 1, 0, 1.0f) }
        }
    }

    fun playTutorialPowerGrantSfx() {
        if (isMuted) return
        val pool = soundPool ?: return
        if (tutorialPowerGrantSoundId != 0 && isPowerGrantReady) {
            runCatching { pool.play(tutorialPowerGrantSoundId, 1.0f, 1.0f, 3, 0, 1.0f) }
        } else {
            playStoryTapSfx()
        }
    }

    fun playTutorialAlertSfx() {
        if (isMuted) return
        val pool = soundPool ?: return
        if (tutorialAlertSoundId != 0 && isAlertReady) {
            runCatching { pool.play(tutorialAlertSoundId, 1.0f, 1.0f, 3, 0, 1.0f) }
        } else {
            playStoryTapSfx()
        }
    }

    // =========================================================================
    // ÂM THANH ĐẾM NGƯỢC 30S CUỐI & SỰ KIỆN HẾT GIỜ (INHERE + VOICE)
    // =========================================================================

    /**
     * Phát SFX 30 giây cuối đúng 1 lần duy nhất từ 00:30 đến 00:00.
     */
    fun startTimeout30sSfx() {
        if (isTimeout30sStartedThisRun) return
        isTimeout30sStartedThisRun = true
        stopTimeout30sPlayerOnly()

        val path = timeout30sAssetPath ?: return
        val ext = path.substringAfterLast('.', "ogg")
        val cached = ensureCachedAudio(path, "timeout_30s.$ext") ?: return

        runCatching {
            val vol = if (isMuted) 0f else 1.0f
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(cached.absolutePath)
                isLooping = false
                setVolume(vol, vol)
                setOnCompletionListener { player ->
                    runCatching { player.release() }
                    if (timeout30sPlayer === player) timeout30sPlayer = null
                }
                prepare()
                start()
            }
            timeout30sPlayer = mp
        }
    }

    fun setTimeout30sPaused(paused: Boolean) {
        runCatching {
            val mp = timeout30sPlayer ?: return
            if (paused && mp.isPlaying) {
                mp.pause()
            } else if (!paused && !mp.isPlaying) {
                mp.start()
            }
        }
    }

    private fun stopTimeout30sPlayerOnly() {
        runCatching {
            timeout30sPlayer?.stop()
            timeout30sPlayer?.release()
        }
        timeout30sPlayer = null
    }

    /**
     * Kích hoạt khi đồng hồ chạm 00:00:
     * - Dừng SFX 30s (nếu còn).
     * - Phát âm thanh InHere lặp liên tục cho đến khi người chơi bấm Restart hoặc Quay về menu.
     * - Phát giọng nói (timeout_voice) đồng thời.
     */
    fun triggerTimeoutSuddenDeathAudio() {
        stopTimeout30sPlayerOnly()

        if (inHerePlayer == null) {
            val inHerePath = timeoutInHereAssetPath
            if (inHerePath != null) {
                val ext = inHerePath.substringAfterLast('.', "ogg")
                val cached = ensureCachedAudio(inHerePath, "timeout_inhere.$ext")
                if (cached != null) {
                    runCatching {
                        val vol = if (isMuted) 0f else 1.0f
                        val mp = MediaPlayer().apply {
                            setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_GAME)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                    .build()
                            )
                            setDataSource(cached.absolutePath)
                            isLooping = true
                            setVolume(vol, vol)
                            prepare()
                            start()
                        }
                        inHerePlayer = mp
                    }
                }
            }
        }

        val vPath = timeoutVoiceAssetPath
        if (vPath != null) {
            stopTimeoutVoiceOnly()
            val ext = vPath.substringAfterLast('.', "ogg")
            val cached = ensureCachedAudio(vPath, "timeout_voice.$ext")
            if (cached != null) {
                runCatching {
                    val vol = if (isMuted) 0f else 1.0f
                    val mp = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        setDataSource(cached.absolutePath)
                        isLooping = false
                        setVolume(vol, vol)
                        setOnCompletionListener { player ->
                            runCatching { player.release() }
                            if (timeoutVoicePlayer === player) timeoutVoicePlayer = null
                        }
                        prepare()
                        start()
                    }
                    timeoutVoicePlayer = mp
                }
            }
        }
    }

    private fun stopTimeoutVoiceOnly() {
        runCatching {
            timeoutVoicePlayer?.stop()
            timeoutVoicePlayer?.release()
        }
        timeoutVoicePlayer = null
    }

    /**
     * Chỉ gọi khi người chơi bấm Restart, Quay về menu, hoặc thoát màn hình chiến đấu.
     * Không gọi khi người chơi vừa bị hạ gục để âm thanh InHere vẫn chạy trên màn hình thua.
     */
    fun resetAllTimeoutAudio() {
        isTimeout30sStartedThisRun = false
        stopTimeout30sPlayerOnly()
        stopTimeoutVoiceOnly()
        runCatching {
            inHerePlayer?.stop()
            inHerePlayer?.release()
        }
        inHerePlayer = null
    }

    /**
     * Phát âm thanh kết thúc ở Bước 5; ngay khi phát xong sẽ gọi [onFinished] để kéo đóng cửa.
     */
    fun playTutorialEndCueSfx(onFinished: () -> Unit) {
        stopEndCue()
        val path = tutorialEndCueAssetPath
        if (isMuted || path == null) {
            mainHandler.postDelayed({ onFinished() }, 900L)
            return
        }

        val ext = path.substringAfterLast('.', "ogg")
        val cachedFile = ensureCachedAudio(path, "tut_end_cue.$ext")
        if (cachedFile == null) {
            mainHandler.postDelayed({ onFinished() }, 900L)
            return
        }

        var completed = false
        fun notifyOnce() {
            if (!completed) {
                completed = true
                onFinished()
            }
        }

        val started = runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(cachedFile.absolutePath)
                isLooping = false
                setVolume(1.0f, 1.0f)
                setOnCompletionListener { player ->
                    runCatching { player.release() }
                    if (endCuePlayer === player) endCuePlayer = null
                    mainHandler.post { notifyOnce() }
                }
                setOnErrorListener { player, _, _ ->
                    runCatching { player.release() }
                    if (endCuePlayer === player) endCuePlayer = null
                    mainHandler.post { notifyOnce() }
                    true
                }
                prepare()
                start()
            }
            endCuePlayer = mp
            val safeWatchdogMs = (mp.duration.takeIf { it > 0 } ?: 2000).toLong() + 350L
            mainHandler.postDelayed({ notifyOnce() }, safeWatchdogMs)
            true
        }.getOrDefault(false)

        if (!started) {
            mainHandler.postDelayed({ notifyOnce() }, 900L)
        }
    }

    private fun stopEndCue() {
        runCatching {
            endCuePlayer?.stop()
            endCuePlayer?.release()
        }
        endCuePlayer = null
    }

    fun playVoice(voiceKey: String?) {
        stopVoice()
        if (isMuted || voiceKey.isNullOrBlank()) return

        val assetPath = resolveVoiceAssetPath(voiceKey) ?: return
        val ext = assetPath.substringAfterLast('.', "ogg")
        val safeCacheName = "voice_${voiceKey.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.$ext"
        val cachedFile = ensureCachedAudio(assetPath, safeCacheName) ?: return

        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(cachedFile.absolutePath)
                isLooping = false
                setVolume(1.0f, 1.0f)
                setOnCompletionListener { player ->
                    runCatching { player.release() }
                    if (voicePlayer === player) voicePlayer = null
                }
                prepare()
                start()
            }
            voicePlayer = mp
        }
    }

    fun stopVoice() {
        runCatching {
            voicePlayer?.stop()
            voicePlayer?.release()
        }
        voicePlayer = null
    }

    fun release() {
        mainHandler.removeCallbacksAndMessages(null)
        resetAllTimeoutAudio()
        stopVoice()
        stopEndCue()
        runCatching { soundPool?.release() }
        soundPool = null
        storyTapSoundId = 0
        isTapSoundReady = false
        storySummonSoundId = 0
        isSummonSoundReady = false
        tutorialPowerGrantSoundId = 0
        isPowerGrantReady = false
        tutorialAlertSoundId = 0
        isAlertReady = false
    }

    private fun resolveVoiceAssetPath(voiceKey: String): String? {
        val cleanKey = voiceKey.substringBeforeLast('.').lowercase(Locale.US)
        val digitsOnly = cleanKey.filter { it.isDigit() }

        for (dir in STORY_VOICE_DIRS) {
            val files = runCatching { context.assets.list(dir)?.toList() }.getOrNull().orEmpty()
            if (files.isEmpty()) continue

            val exact = files.firstOrNull { fn ->
                val ext = fn.substringAfterLast('.', "").lowercase(Locale.US)
                val base = fn.substringBeforeLast('.').lowercase(Locale.US)
                ext in AUDIO_EXTS && base == cleanKey
            }
            if (exact != null) return "$dir/$exact"

            if (digitsOnly.isNotEmpty()) {
                val byNumber = files.firstOrNull { fn ->
                    val ext = fn.substringAfterLast('.', "").lowercase(Locale.US)
                    val baseDigits = fn.substringBeforeLast('.').filter { it.isDigit() }
                    ext in AUDIO_EXTS && baseDigits.isNotEmpty() &&
                        baseDigits.toIntOrNull() == digitsOnly.toIntOrNull()
                }
                if (byNumber != null) return "$dir/$byNumber"
            }
        }
        return null
    }

    private fun ensureCachedAudio(assetPath: String, cacheFileName: String): File? {
        val dir = File(context.cacheDir, "story_audio").apply { mkdirs() }
        val out = File(dir, cacheFileName)
        if (out.exists() && out.length() > 0L) return out
        return runCatching {
            context.assets.open(assetPath).use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            }
            out
        }.getOrNull()
    }
}
