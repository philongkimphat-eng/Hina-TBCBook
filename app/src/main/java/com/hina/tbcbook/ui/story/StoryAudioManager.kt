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
                .setMaxStreams(4)
                .setAudioAttributes(attrs)
                .build()

            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0 && sampleId == storyTapSoundId) {
                    isTapSoundReady = true
                }
            }
            soundPool = pool

            val candidates = LinkedHashSet<String>()
            // 1. Quét tự động mọi file âm thanh trong các thư mục story/sfx
            for (dir in STORY_SFX_DIRS) {
                runCatching {
                    context.assets.list(dir)
                        ?.filter { name ->
                            name.substringAfterLast('.', "").lowercase(Locale.US) in AUDIO_EXTS
                        }
                        ?.sorted()
                        ?.forEach { candidates.add("$dir/$it") }
                }
            }
            // 2. Các tên file phổ biến nếu đặt trong sfx/ hoặc story/
            val extraPaths = listOf(
                "sfx/story_click", "sfx/story_tap", "sfx/vn_click", "sfx/dialogue_click",
                "story/click", "story/tap", "battle/story/click", "battle/story/tap"
            )
            for (base in extraPaths) {
                for (ext in AUDIO_EXTS) candidates.add("$base.$ext")
            }

            for (assetPath in candidates) {
                val directId = runCatching {
                    context.assets.openFd(assetPath).use { afd -> pool.load(afd, 1) }
                }.getOrDefault(0)
                if (directId != 0) {
                    storyTapSoundId = directId
                    break
                }

                val ext = assetPath.substringAfterLast('.', "ogg")
                val cached = ensureCachedAudio(assetPath, "story_tap_sfx.$ext")
                if (cached != null) {
                    val fileId = runCatching { pool.load(cached.absolutePath, 1) }.getOrDefault(0)
                    if (fileId != 0) {
                        storyTapSoundId = fileId
                        break
                    }
                }
            }
        }
    }

    fun playStoryTapSfx() {
        if (isMuted) return
        val pool = soundPool ?: return
        if (storyTapSoundId != 0 && isTapSoundReady) {
            runCatching { pool.play(storyTapSoundId, 0.9f, 0.9f, 1, 0, 1.0f) }
        }
    }

    /**
     * Phát file voice tiếng Nhật tương ứng với voiceKey (vd: "tut_01_1", "01", "voice_1"...)
     */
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
    }

    private fun resolveVoiceAssetPath(voiceKey: String): String? {
        val cleanKey = voiceKey.substringBeforeLast('.').lowercase(Locale.US)
        val digitsOnly = cleanKey.filter { it.isDigit() }

        for (dir in STORY_VOICE_DIRS) {
            val files = runCatching { context.assets.list(dir)?.toList() }.getOrNull().orEmpty()
            if (files.isEmpty()) continue

            // Khớp chính xác tên file (không phân biệt đuôi)
            val exact = files.firstOrNull { fn ->
                val ext = fn.substringAfterLast('.', "").lowercase(Locale.US)
                val base = fn.substringBeforeLast('.').lowercase(Locale.US)
                ext in AUDIO_EXTS && base == cleanKey
            }
            if (exact != null) return "$dir/$exact"

            // Khớp theo hậu tố số nếu user đặt tên kiểu 01.mp3, voice_01.ogg, tut_1.wav...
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
