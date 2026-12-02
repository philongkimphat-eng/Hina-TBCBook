package com.hina.tbcbook.core.anim

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File
import java.util.Locale
import java.util.zip.ZipFile

/**
 * Bộ phân tích định dạng chuẩn của Battle Cats:
 * - .imgcut  (tọa độ cắt sprite)
 * - .mamodel (cây khung xương cha -> con, z-order, tâm xoay)
 * - .maanim  (keyframe 30 FPS theo từng thuộc tính)
 */
object AnimParser {

    fun parseImgCut(rawText: String): ImgCut {
        val lines = rawText.replace("\uFEFF", "").split(Regex("\\r?\\n"))
        val imageName = lines.getOrNull(2)?.trim().orEmpty()
        val count = lines.getOrNull(3)?.trim()?.toIntOrNull() ?: 0
        val cuts = ArrayList<ImgCutRect>(count.coerceAtLeast(0))

        for (i in 0 until count) {
            val line = lines.getOrNull(4 + i)?.trim().orEmpty()
            if (line.isEmpty()) {
                cuts.add(ImgCutRect(0, 0, 0, 0))
                continue
            }
            val cols = line.split(',')
            cuts.add(
                ImgCutRect(
                    x = cols.intAt(0),
                    y = cols.intAt(1),
                    w = cols.intAt(2),
                    h = cols.intAt(3),
                    name = cols.getOrNull(4)?.trim().orEmpty()
                )
            )
        }
        return ImgCut(imageName = imageName, cuts = cuts)
    }

    fun parseMaModel(rawText: String): MaModel {
        val lines = rawText.replace("\uFEFF", "").split(Regex("\\r?\\n"))
        val partCount = lines.getOrNull(2)?.trim()?.toIntOrNull() ?: 0
        val parts = ArrayList<MaModelPart>(partCount.coerceAtLeast(0))

        for (i in 0 until partCount) {
            val line = lines.getOrNull(3 + i)?.trim().orEmpty()
            val cols = line.split(',')
            parts.add(
                MaModelPart(
                    index = i,
                    parentId = cols.intAt(0, -1),
                    unitId = cols.intAt(1, -1),
                    imgcutId = cols.intAt(2, -1),
                    zDepth = cols.intAt(3, 0),
                    x = cols.intAt(4, 0),
                    y = cols.intAt(5, 0),
                    pivotX = cols.intAt(6, 0),
                    pivotY = cols.intAt(7, 0),
                    scaleX = cols.intAt(8, 1000),
                    scaleY = cols.intAt(9, 1000),
                    rotation = cols.intAt(10, 0),
                    opacity = cols.intAt(11, 1000),
                    glow = cols.intAt(12, 0),
                    name = cols.getOrNull(13)?.trim().orEmpty()
                )
            )
        }

        val unitCols = lines.getOrNull(3 + partCount)?.trim()?.split(',').orEmpty()
        val scaleUnit = unitCols.intAt(0, 1000).coerceAtLeast(1)
        val angleUnit = unitCols.intAt(1, 3600).coerceAtLeast(1)
        val opacityUnit = unitCols.intAt(2, 1000).coerceAtLeast(1)

        return MaModel(
            parts = parts,
            scaleUnit = scaleUnit,
            angleUnit = angleUnit,
            opacityUnit = opacityUnit
        )
    }

    fun parseMaAnim(rawText: String): MaAnim {
        val lines = rawText.replace("\uFEFF", "").split(Regex("\\r?\\n"))
        val trackCount = lines.getOrNull(2)?.trim()?.toIntOrNull() ?: 0
        val tracks = ArrayList<MaAnimTrack>(trackCount.coerceAtLeast(0))

        var cursor = 3
        var maxFrame = 1

        for (t in 0 until trackCount) {
            while (cursor < lines.size && lines[cursor].isBlank()) cursor++
            if (cursor >= lines.size) break

            val headerCols = lines[cursor].trim().split(',')
            val partId = headerCols.intAt(0, 0)
            val modId = headerCols.intAt(1, 0)
            val loop = headerCols.intAt(2, 1)
            cursor++

            val kfCount = lines.getOrNull(cursor)?.trim()?.toIntOrNull() ?: 0
            cursor++

            val keyframes = ArrayList<MaAnimKeyframe>(kfCount.coerceAtLeast(0))
            for (k in 0 until kfCount) {
                val kfLine = lines.getOrNull(cursor + k)?.trim().orEmpty()
                if (kfLine.isEmpty()) continue
                val c = kfLine.split(',')
                val frame = c.intAt(0, 0)
                if (frame > maxFrame) maxFrame = frame
                keyframes.add(
                    MaAnimKeyframe(
                        frame = frame,
                        value = c.intAt(1, 0),
                        easeMode = c.intAt(2, 0),
                        easePower = c.intAt(3, 0)
                    )
                )
            }
            cursor += kfCount

            if (keyframes.isNotEmpty()) {
                keyframes.sortBy { it.frame }
                tracks.add(
                    MaAnimTrack(
                        partId = partId,
                        modId = modId,
                        loop = loop,
                        keyframes = keyframes
                    )
                )
            }
        }

        return MaAnim(tracks = tracks, totalFrames = maxFrame.coerceAtLeast(1))
    }

    private fun List<String>.intAt(index: Int, default: Int = 0): Int =
        getOrNull(index)?.trim()?.toIntOrNull() ?: default
}

/**
 * Bộ nạp gói Animation hỗ trợ song song:
 * 1) Thư mục offline tải về trong filesDir/anim/ (cho cơ chế tải gói giống BCU sau này)
 * 2) Tệp mẫu app/src/main/assets/anim/anim_sample.zip
 */
class AnimPackLoader(private val context: Context) {

    private val sampleZip: ZipFile? = openAssetZip("anim/anim_sample.zip", "anim_sample_v1.zip")
    private val bundleCache = LruCache<String, UnitAnimBundle>(12)

    fun loadCatAnim(catId: Int, formIndex: Int): UnitAnimBundle? {
        val formChar = when (formIndex) {
            0 -> 'f'
            1 -> 'c'
            2 -> 's'
            3 -> 'u'
            else -> 'f'
        }
        val prefix = String.format(Locale.US, "%03d_%c", catId, formChar)
        return loadBundle(folder = "cats/$prefix", prefix = prefix)
    }

    fun loadEnemyAnim(enemyId: Int): UnitAnimBundle? {
        val prefix = String.format(Locale.US, "%03d_e", enemyId)
        return loadBundle(folder = "enemies/$prefix", prefix = prefix)
    }

    private fun loadBundle(folder: String, prefix: String): UnitAnimBundle? {
        val cacheKey = "$folder/$prefix"
        bundleCache.get(cacheKey)?.let { return it }

        val pngBytes = readBytes("$folder/$prefix.png") ?: return null
        val cutText = readText("$folder/$prefix.imgcut") ?: return null
        val modelText = readText("$folder/$prefix.mamodel") ?: return null

        val bmp = BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size) ?: return null
        val imgCut = AnimParser.parseImgCut(cutText)
        val model = AnimParser.parseMaModel(modelText)

        val animMap = LinkedHashMap<AnimType, MaAnim>()
        for (type in AnimType.entries) {
            val animText = readText("$folder/$prefix${type.code}.maanim") ?: continue
            animMap[type] = AnimParser.parseMaAnim(animText)
        }

        val bundle = UnitAnimBundle(
            key = cacheKey,
            spriteSheet = bmp,
            imgCut = imgCut,
            model = model,
            animations = animMap
        )
        bundleCache.put(cacheKey, bundle)
        return bundle
    }

    private fun readBytes(relativePath: String): ByteArray? {
        // Ưu tiên tệp đã tải về bộ nhớ máy (filesDir/anim/...)
        val localFile = File(File(context.filesDir, "anim"), relativePath)
        if (localFile.exists() && localFile.length() > 0L) {
            return runCatching { localFile.readBytes() }.getOrNull()
        }
        // Fallback sang gói mẫu trong assets/anim/anim_sample.zip
        val zip = sampleZip ?: return null
        val entry = zip.getEntry(relativePath) ?: return null
        return runCatching {
            zip.getInputStream(entry).use { it.readBytes() }
        }.getOrNull()
    }

    private fun readText(relativePath: String): String? =
        readBytes(relativePath)?.toString(Charsets.UTF_8)

    private fun openAssetZip(assetPath: String, cacheName: String): ZipFile? {
        return try {
            val outFile = File(context.cacheDir, cacheName)
            if (!outFile.exists() || outFile.length() == 0L) {
                context.assets.open(assetPath).use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
            }
            ZipFile(outFile)
        } catch (_: Exception) {
            null
        }
    }
}
