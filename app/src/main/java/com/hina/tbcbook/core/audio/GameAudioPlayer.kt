package com.hina.tbcbook.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import java.io.File
import java.util.Locale
import java.util.zip.ZipFile

/**
 * Trình phát BGM (MediaPlayer, hỗ trợ loop) và SFX (SoundPool, độ trễ thấp)
 * đọc trực tiếp từ các gói .zip tải về trong filesDir/audio_packs/.
 */
class GameAudioPlayer(private val context: Context) {

    private val lock = Any()
    private val openZips = mutableListOf<ZipFile>()
    private val entryIndex = HashMap<String, Pair<ZipFile, String>>() // filename -> (zip, entryPath)
    private val tmpCacheDir: File = File(context.cacheDir, "audio_tmp").apply { mkdirs() }

    private var bgmPlayer: MediaPlayer? = null
    private var currentBgmId: Int? = null
    var bgmVolume: Float = 0.8f
        set(value) {
            field = value.coerceIn(0f, 1f)
            runCatching { bgmPlayer?.setVolume(field, field) }
        }
    var sfxVolume: Float = 1.0f
        set(value) {
            field = value.coerceIn(0f, 1f)
        }

    private val loadedSfxIds = HashMap<Int, Int>() // sfxNumber -> SoundPool soundId
    private val pendingPlaySoundIds = HashSet<Int>()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
        .apply {
            setOnLoadCompleteListener { pool, sampleId, status ->
                if (status == 0) {
                    val shouldPlay = synchronized(lock) { pendingPlaySoundIds.remove(sampleId) }
                    if (shouldPlay) {
                        pool.play(sampleId, sfxVolume, sfxVolume, 1, 0, 1f)
                    }
                }
            }
        }

    init {
        reload()
    }

    fun reload() {
        synchronized(lock) {
            entryIndex.clear()
            openZips.forEach { runCatching { it.close() } }
            openZips.clear()

            val packsDir = File(context.filesDir, "audio_packs")
            val zips = packsDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".zip", ignoreCase = true) && it.length() > 0L }
                ?.sortedBy { it.name }
                .orEmpty()

            for (file in zips) {
                val zf = runCatching { ZipFile(file) }.getOrNull() ?: continue
                openZips.add(zf)
                val entries = zf.entries()
                while (entries.hasMoreElements()) {
                    val e = entries.nextElement()
                    if (e.isDirectory) continue
                    val base = e.name.substringAfterLast('/').lowercase(Locale.US)
                    if (base.isNotEmpty() && !entryIndex.containsKey(base)) {
                        entryIndex[base] = zf to e.name
                    }
                }
            }
        }
    }

    fun listAvailableBgmIds(): List<Int> = synchronized(lock) {
        val re = Regex("^(\\d{3})\\.(ogg|mp3|wav|m4a)$")
        entryIndex.keys
            .mapNotNull { re.matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }
            .distinct()
            .sorted()
    }

    fun listAvailableSfxIds(): List<Int> = synchronized(lock) {
        val re = Regex("^snd(\\d+)\\.(ogg|mp3|wav|m4a)$")
        entryIndex.keys
            .mapNotNull { re.matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }
            .distinct()
            .sorted()
    }

    fun playBgm(bgmId: Int, looping: Boolean = true): Boolean {
        val base = String.format(Locale.US, "%03d", bgmId)
        val file = extractToTmpCache(listOf("$base.ogg", "$base.mp3", "$base.wav", "$base.m4a"))
            ?: return false

        stopBgm()
        return runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(file.absolutePath)
                isLooping = looping
                setVolume(bgmVolume, bgmVolume)
                prepare()
                start()
            }
            bgmPlayer = mp
            currentBgmId = bgmId
            true
        }.getOrDefault(false)
    }

    fun pauseBgm() {
        runCatching { if (bgmPlayer?.isPlaying == true) bgmPlayer?.pause() }
    }

    fun resumeBgm() {
        runCatching { if (bgmPlayer?.isPlaying == false) bgmPlayer?.start() }
    }

    fun stopBgm() {
        runCatching {
            bgmPlayer?.stop()
            bgmPlayer?.release()
        }
        bgmPlayer = null
        currentBgmId = null
    }

    fun isBgmPlaying(): Boolean = runCatching { bgmPlayer?.isPlaying == true }.getOrDefault(false)

    fun activeBgmId(): Int? = currentBgmId

    fun playSfx(sfxId: Int): Boolean {
        val loaded = synchronized(lock) { loadedSfxIds[sfxId] }
        if (loaded != null) {
            soundPool.play(loaded, sfxVolume, sfxVolume, 1, 0, 1f)
            return true
        }

        val padded = String.format(Locale.US, "snd%03d", sfxId)
        val raw = "snd$sfxId"
        val file = extractToTmpCache(
            listOf("$padded.ogg", "$raw.ogg", "$padded.wav", "$raw.wav", "$padded.mp3", "$raw.mp3")
        ) ?: return false

        val soundId = soundPool.load(file.absolutePath, 1)
        if (soundId <= 0) return false
        synchronized(lock) {
            loadedSfxIds[sfxId] = soundId
            pendingPlaySoundIds.add(soundId)
        }
        return true
    }

    fun release() {
        stopBgm()
        runCatching { soundPool.release() }
        synchronized(lock) {
            openZips.forEach { runCatching { it.close() } }
            openZips.clear()
            entryIndex.clear()
            loadedSfxIds.clear()
            pendingPlaySoundIds.clear()
        }
    }

    private fun extractToTmpCache(candidateFilenames: List<String>): File? {
        val match = synchronized(lock) {
            candidateFilenames.firstNotNullOfOrNull { name ->
                entryIndex[name.lowercase(Locale.US)]?.let { name.lowercase(Locale.US) to it }
            }
        } ?: return null

        val (filename, pair) = match
        val (zip, entryPath) = pair
        val cachedFile = File(tmpCacheDir, filename)
        if (cachedFile.exists() && cachedFile.length() > 0L) {
            return cachedFile
        }

        val entry = zip.getEntry(entryPath) ?: return null
        return runCatching {
            zip.getInputStream(entry).use { input ->
                cachedFile.outputStream().use { output -> input.copyTo(output) }
            }
            cachedFile
        }.getOrNull()
    }
}
