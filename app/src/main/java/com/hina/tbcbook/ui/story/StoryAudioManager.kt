package com.hina.tbcbook.ui.story

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import java.io.File
import java.util.Locale

class StoryAudioManager(private val context: Context) {

    companion object {
        private val AUDIO_EXTS = setOf("ogg", "mp3", "wav", "m4a")
        private val STORY_SFX_DIRS = listOf(
            "story/sfx",
            "battle/story/sfx",
            "sfx/story"
        )
        private val STORY_VOICE_DIRS = listOf(
            "story/voice",
            "battle/story/voice",
            "voice/story",
            "story/voices",
            "battle/story/voices"
        )
    }

    private var soundPool: SoundPool? = null
    private var storyTapSoundId: Int = 0
    private var isTapSoundReady: Boolean = false
    private var storySummonSoundId: Int = 0
    private var isSummonSoundReady: Boolean = false
    private var voicePlayer: MediaPlayer? = null

    var isMuted: Boolean = false
        set(value) {
            field = value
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
                .setMaxStreams(6)
                .setAudioAttributes(attrs)
                .build()

            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    if (sampleId == storyTapSoundId) isTapSoundReady = true
                    if (sampleId == storySummonSoundId) isSummonSoundReady = true
                }
            }
            soundPool = pool

            val discoveredFiles = mutableListOf<String>()
            for (dir in STORY_SFX_DIRS) {
                runCatching {
                    context.assets.list(dir)
                        ?.filter { name ->
                            name.substringAfterLast('.', "").lowercase(Locale.US) in AUDIO_EXTS
                        }
                        ?.sorted()
                        ?.forEach { discoveredFiles.add("$dir/$it") }
                }
            }

            // 1. Nạp SFX bấm nút chung của Story
            val tapCandidates = LinkedHashSet<String>()
            discoveredFiles.filterNot { path ->
                val base = path.substringAfterLast('/').substringBeforeLast('.').lowercase(Locale.US)
                base.contains("summon") || base.contains("deploy") || base.contains("spawn")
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

            // 2. Nạp SFX triệu hồi mèo (ưu tiên file summon/deploy/spawn hoặc file SFX khác trong story/sfx)
            val summonCandidates = LinkedHashSet<String>()
            discoveredFiles.filter { path ->
                val base = path.substringAfterLast('/').substringBeforeLast('.').lowercase(Locale.US)
                base.contains("summon") || base.contains("deploy") || base.contains("spawn") || base.contains("cat")
            }.forEach { summonCandidates.add(it) }

            discoveredFiles.filter { it != loadedTapPath }.forEach { summonCandidates.add(it) }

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
        }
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
        stopVoice()
        runCatching { soundPool?.release() }
        soundPool = null
        storyTapSoundId = 0
        isTapSoundReady = false
        storySummonSoundId = 0
        isSummonSoundReady = false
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
