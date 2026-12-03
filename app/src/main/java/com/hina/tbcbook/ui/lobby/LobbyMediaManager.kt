package com.hina.tbcbook.ui.lobby

import android.content.Context
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.UnitAnimBundle
import com.hina.tbcbook.core.stats.CatGroup
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

data class LobbyHeroSelection(
    val catId: Int,
    val formIndex: Int,
    val name: String,
    val rarityLabel: String,
    val bundle: UnitAnimBundle
)

data class UnitVisualBounds(
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float
) {
    val width: Float get() = (maxX - minX).coerceAtLeast(32f)
    val height: Float get() = (maxY - minY).coerceAtLeast(32f)
    val centerX: Float get() = (minX + maxX) * 0.5f
}

class LobbyMediaManager(private val context: Context) {

    companion object {
        private const val BG_ASSET_DIR = "lobby/bg"
        private const val BGM_ASSET_DIR = "lobby/bgm"
        private val IMAGE_EXTS = setOf("png", "jpg", "jpeg", "webp")
        private val AUDIO_EXTS = setOf("mp3", "ogg", "wav", "m4a")
    }

    private var mediaPlayer: MediaPlayer? = null
    private var currentTrackName: String? = null
    private var lastBgFile: String? = null
    private var lastBgmFile: String? = null
    private var lastHeroCatId: Int? = null

    var isMuted: Boolean = false
        set(value) {
            field = value
            val vol = if (value) 0f else 0.75f
            runCatching { mediaPlayer?.setVolume(vol, vol) }
        }

    fun listBackgroundFiles(): List<String> = runCatching {
        context.assets.list(BG_ASSET_DIR)
            ?.filter { name ->
                val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
                ext in IMAGE_EXTS
            }
            ?.sorted()
            .orEmpty()
    }.getOrDefault(emptyList())

    fun listBgmFiles(): List<String> = runCatching {
        context.assets.list(BGM_ASSET_DIR)
            ?.filter { name ->
                val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
                ext in AUDIO_EXTS
            }
            ?.sorted()
            .orEmpty()
    }.getOrDefault(emptyList())

    fun loadRandomBackground(): ImageBitmap? {
        val files = listBackgroundFiles()
        if (files.isEmpty()) return null
        val pool = if (files.size > 1 && lastBgFile != null) {
            files.filter { it != lastBgFile }
        } else files
        val chosen = pool[Random.nextInt(pool.size)]
        lastBgFile = chosen
        return decodeSampledAssetImage("$BG_ASSET_DIR/$chosen", reqWidth = 1920, reqHeight = 1080)
    }

    fun startRandomBgm(): String? {
        val files = listBgmFiles()
        if (files.isEmpty()) return null
        val pool = if (files.size > 1 && lastBgmFile != null) {
            files.filter { it != lastBgmFile }
        } else files
        val chosen = pool[Random.nextInt(pool.size)]
        lastBgmFile = chosen

        val cachedFile = ensureCachedAudio("$BGM_ASSET_DIR/$chosen", chosen) ?: return null
        stopBgm()

        return runCatching {
            val vol = if (isMuted) 0f else 0.75f
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(cachedFile.absolutePath)
                isLooping = true
                setVolume(vol, vol)
                prepare()
                start()
            }
            mediaPlayer = mp
            currentTrackName = chosen.substringBeforeLast('.')
            currentTrackName
        }.getOrNull()
    }

    fun pauseBgm() {
        runCatching { if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause() }
    }

    fun resumeBgm() {
        runCatching { if (mediaPlayer?.isPlaying == false) mediaPlayer?.start() }
    }

    fun stopBgm() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        currentTrackName = null
    }

    fun currentBgmTitle(): String? = currentTrackName

    /**
     * Chọn ngẫu nhiên 1 Uber Rare (rarity == 4) hoặc Legend Rare (rarity == 5)
     * có sẵn dữ liệu animation trong gói. Nếu máy chưa tải gói full thì fallback
     * sang bất kỳ unit nào có sẵn trong gói mẫu để khung nhân vật không bị trống.
     */
    fun pickRandomUberOrLegendHero(
        catGroups: List<CatGroup>,
        animLoader: AnimPackLoader?
    ): LobbyHeroSelection? {
        if (animLoader == null || catGroups.isEmpty()) return null

        val highTier = catGroups
            .filter { it.rarity == 4 || it.rarity == 5 }
            .shuffled()

        val orderedHighTier = if (highTier.size > 1 && lastHeroCatId != null) {
            highTier.filter { it.id != lastHeroCatId } + highTier.filter { it.id == lastHeroCatId }
        } else highTier

        // Thử chọn ngẫu nhiên trong nhóm Uber & Legend trước
        for (group in orderedHighTier) {
            val formIndices = group.forms.indices.shuffled()
            for (fIdx in formIndices) {
                val bundle = animLoader.loadCatAnim(group.id, fIdx) ?: continue
                lastHeroCatId = group.id
                val form = group.forms[fIdx]
                return LobbyHeroSelection(
                    catId = group.id,
                    formIndex = fIdx,
                    name = form.name,
                    rarityLabel = if (group.rarity == 5) "LEGEND" else "UBER",
                    bundle = bundle
                )
            }
        }

        // Fallback khi người dùng chưa tải gói Full Animation (chỉ có anim_sample.zip)
        for (group in catGroups.take(10).shuffled()) {
            for (fIdx in group.forms.indices.shuffled()) {
                val bundle = animLoader.loadCatAnim(group.id, fIdx) ?: continue
                val form = group.forms[fIdx]
                return LobbyHeroSelection(
                    catId = group.id,
                    formIndex = fIdx,
                    name = form.name,
                    rarityLabel = form.rarityLabel.uppercase(Locale.US),
                    bundle = bundle
                )
            }
        }

        return null
    }

    /**
     * Ước lượng khung bao thực tế của unit từ .mamodel + .imgcut để tự co giãn vừa vùng
     * hiển thị bên trái, tránh tình trạng Uber/Legend cỡ lớn tràn sang che nút.
     */
    fun estimateVisualBounds(bundle: UnitAnimBundle): UnitVisualBounds {
        val model = bundle.model
        val parts = model.parts
        val cuts = bundle.imgCut.cuts
        if (parts.isEmpty() || cuts.isEmpty()) {
            return UnitVisualBounds(-80f, 80f, -180f, 10f)
        }

        val scaleUnit = model.scaleUnit.toFloat()
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        fun worldTransform(idx: Int, depth: Int): FloatArray {
            if (idx !in parts.indices || depth > 48) {
                return floatArrayOf(0f, 0f, 1f, 1f)
            }
            val p = parts[idx]
            val hasParent = p.parentId in parts.indices && p.parentId != idx
            val parentTf = if (hasParent) worldTransform(p.parentId, depth + 1) else floatArrayOf(0f, 0f, 1f, 1f)
            val parentPivotX = if (hasParent) parts[p.parentId].pivotX.toFloat() else 0f
            val parentPivotY = if (hasParent) parts[p.parentId].pivotY.toFloat() else 0f

            val wx = parentTf[0] + (p.x - parentPivotX) * parentTf[2]
            val wy = parentTf[1] + (p.y - parentPivotY) * parentTf[3]
            val wsx = parentTf[2] * (p.scaleX / scaleUnit)
            val wsy = parentTf[3] * (p.scaleY / scaleUnit)
            return floatArrayOf(wx, wy, wsx, wsy)
        }

        for (i in parts.indices) {
            val p = parts[i]
            if (p.opacity <= 0) continue
            val cut = cuts.getOrNull(p.imgcutId) ?: continue
            if (cut.w <= 0 || cut.h <= 0) continue

            val tf = worldTransform(i, 0)
            val wx = tf[0]
            val wy = tf[1]
            val sx = tf[2]
            val sy = tf[3]
            if (sx == 0f || sy == 0f) continue

            val x1 = wx - p.pivotX * sx
            val x2 = x1 + cut.w * sx
            val y1 = wy - p.pivotY * sy
            val y2 = y1 + cut.h * sy

            minX = min(minX, min(x1, x2))
            maxX = max(maxX, max(x1, x2))
            minY = min(minY, min(y1, y2))
            maxY = max(maxY, max(y1, y2))
        }

        if (!minX.isFinite() || !maxX.isFinite() || !minY.isFinite() || !maxY.isFinite()) {
            return UnitVisualBounds(-80f, 80f, -180f, 10f)
        }
        return UnitVisualBounds(minX = minX, maxX = maxX, minY = minY, maxY = maxY)
    }

    private fun ensureCachedAudio(assetPath: String, filename: String): File? {
        val dir = File(context.cacheDir, "lobby_bgm").apply { mkdirs() }
        val out = File(dir, filename)
        if (out.exists() && out.length() > 0L) return out
        return runCatching {
            context.assets.open(assetPath).use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            }
            out
        }.getOrNull()
    }

    private fun decodeSampledAssetImage(assetPath: String, reqWidth: Int, reqHeight: Int): ImageBitmap? {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, opts) }

            var inSample = 1
            while ((opts.outWidth / inSample) > reqWidth * 2 || (opts.outHeight / inSample) > reqHeight * 2) {
                inSample *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = inSample }
            context.assets.open(assetPath).use {
                BitmapFactory.decodeStream(it, null, decodeOpts)?.asImageBitmap()
            }
        }.getOrNull()
    }
}
