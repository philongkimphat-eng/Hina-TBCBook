package com.hina.tbcbook.ui.story.stages

import android.content.Context
import android.media.MediaPlayer

/**
 * Trình phát BGM và SFX riêng cho các phân cảnh cốt truyện (Cutscene).
 */
class StoryCutsceneAudioPlayer(private val context: Context) {

    private var bgmPlayer: MediaPlayer? = null
    private var currentBgmBasePath: String? = null
    private val activeSfxPlayers = mutableSetOf<MediaPlayer>()

    var isMuted: Boolean = false
        set(value) {
            field = value
            val vol = if (value) 0f else 1f
            runCatching { bgmPlayer?.setVolume(vol, vol) }
        }

    fun playBgm(basePathWithoutExt: String, loop: Boolean = true) {
        if (currentBgmBasePath == basePathWithoutExt && bgmPlayer != null) {
            runCatching {
                if (bgmPlayer?.isPlaying != true) bgmPlayer?.start()
            }
            return
        }
        stopBgm()
        val player = createMediaPlayerFromCandidates(
            buildAssetCandidates(basePathWithoutExt, listOf("ogg", "mp3", "m4a", "wav"))
        ) ?: return

        currentBgmBasePath = basePathWithoutExt
        bgmPlayer = player.apply {
            isLooping = loop
            val vol = if (isMuted) 0f else 0.85f
            setVolume(vol, vol)
            runCatching { start() }
        }
    }

    fun stopBgm() {
        runCatching {
            if (bgmPlayer?.isPlaying == true) bgmPlayer?.stop()
            bgmPlayer?.release()
        }
        bgmPlayer = null
        currentBgmBasePath = null
    }

    fun playSfx(basePathWithoutExt: String, volume: Float = 1.0f) {
        if (isMuted) return
        val player = createMediaPlayerFromCandidates(
            buildAssetCandidates(basePathWithoutExt, listOf("ogg", "mp3", "wav", "m4a"))
        ) ?: return

        activeSfxPlayers.add(player)
        player.apply {
            val v = volume.coerceIn(0f, 1f)
            setVolume(v, v)
            setOnCompletionListener { mp ->
                activeSfxPlayers.remove(mp)
                runCatching { mp.release() }
            }
            setOnErrorListener { mp, _, _ ->
                activeSfxPlayers.remove(mp)
                runCatching { mp.release() }
                true
            }
            runCatching { start() }
        }
    }

    fun release() {
        stopBgm()
        val copy = activeSfxPlayers.toList()
        activeSfxPlayers.clear()
        for (mp in copy) {
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
    }

    private fun buildAssetCandidates(basePath: String, extensions: List<String>): List<String> {
        val clean = basePath.substringBeforeLast('.')
        return extensions.map { ext -> "$clean.$ext" }
    }

    private fun createMediaPlayerFromCandidates(candidates: List<String>): MediaPlayer? {
        for (assetPath in candidates) {
            val player = runCatching {
                val afd = context.assets.openFd(assetPath)
                MediaPlayer().apply {
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                    prepare()
                }
            }.getOrNull()
            if (player != null) return player
        }
        return null
    }
}
