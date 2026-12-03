package com.hina.tbcbook.core.anim

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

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
 * Bộ nạp Animation thống nhất (ưu tiên theo thứ tự):
 * 1) Các gói .zip full tải về trong filesDir/anim_packs/ (không cần giải nén ra máy)
 * 2) Thư mục giải nén rời filesDir/anim/ (nếu có)
 * 3) Gói mẫu assets/anim/anim_sample.zip
 */
class AnimPackLoader(private val context: Context) {

    private val lock = Any()
    private val openZips = mutableListOf<ZipFile>()
    private val entryIndex = HashMap<String, Pair<ZipFile, String>>()
    private val bundleCache = LruCache<String, UnitAnimBundle>(16)

    init {
        reload()
    }

    fun reload() {
        synchronized(lock) {
            bundleCache.evictAll()
            entryIndex.clear()
            openZips.forEach { runCatching { it.close() } }
            openZips.clear()

            // 1. Nạp toàn bộ gói .zip đã tải về từ GitHub Releases trong filesDir/anim_packs/
            val packsDir = File(context.filesDir, "anim_packs")
            val downloadedZips = packsDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".zip", ignoreCase = true) && it.length() > 0L }
                ?.sortedBy { it.name }
                .orEmpty()

            for (file in downloadedZips) {
                val zf = runCatching { ZipFile(file) }.getOrNull() ?: continue
                openZips.add(zf)
                indexZip(zf)
            }

            // 2. Fallback gói mẫu trong assets/anim/ (chỉ bổ sung file nào chưa có)
            val sampleZip = openAssetZip()
            if (sampleZip != null) {
                openZips.add(sampleZip)
                indexZip(sampleZip)
            }
        }
    }

    fun indexedFileCount(): Int = synchronized(lock) { entryIndex.size }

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
        synchronized(lock) {
            bundleCache.get(cacheKey)?.let { return it }
        }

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
        synchronized(lock) {
            bundleCache.put(cacheKey, bundle)
        }
        return bundle
    }

    private fun readBytes(relativePath: String): ByteArray? {
        // 1. Đọc từ danh sách gói .zip đã lập chỉ mục (filesDir/anim_packs + assets fallback)
        val baseName = relativePath.substringAfterLast('/').lowercase(Locale.US)
        synchronized(lock) {
            val hit = entryIndex[baseName]
            if (hit != null) {
                val (zf, entryName) = hit
                val entry = zf.getEntry(entryName)
                if (entry != null) {
                    val bytes = runCatching {
                        zf.getInputStream(entry).use { it.readBytes() }
                    }.getOrNull()
                    if (bytes != null) return bytes
                }
            }
        }

        // 2. Fallback tệp rời trong filesDir/anim/
        val localFile = File(File(context.filesDir, "anim"), relativePath)
        if (localFile.exists() && localFile.length() > 0L) {
            return runCatching { localFile.readBytes() }.getOrNull()
        }

        // 3. Fallback tệp rời trong assets/anim/
        return runCatching {
            context.assets.open("anim/$relativePath").use { it.readBytes() }
        }.getOrNull()
    }

    private fun readText(relativePath: String): String? =
        readBytes(relativePath)?.toString(Charsets.UTF_8)

    private fun indexZip(zf: ZipFile) {
        val entries = zf.entries()
        while (entries.hasMoreElements()) {
            val e = entries.nextElement()
            if (e.isDirectory) continue
            val baseName = e.name
                .substringAfterLast('/')
                .substringAfterLast('\\')
                .lowercase(Locale.US)
            if (baseName.isNotEmpty() && !entryIndex.containsKey(baseName)) {
                entryIndex[baseName] = zf to e.name
            }
        }
    }

    private fun openAssetZip(): ZipFile? {
        val candidates = LinkedHashSet<String>().apply {
            add("anim/anim_sample.zip")
            add("anim/unit-animations-sample.zip")
            add("anim_sample.zip")
            runCatching {
                context.assets.list("anim")?.forEach { name ->
                    if (name.endsWith(".zip", ignoreCase = true)) add("anim/$name")
                }
            }
        }

        for (assetPath in candidates) {
            val outFile = File(context.cacheDir, "anim_sample_v2.zip")
            val copied = runCatching {
                context.assets.open(assetPath).use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
                true
            }.getOrDefault(false)

            if (!copied || outFile.length() == 0L) continue

            val outerZip = runCatching { ZipFile(outFile) }.getOrNull() ?: continue
            val innerZipEntry = findSingleInnerZipEntry(outerZip)
            if (innerZipEntry != null) {
                val innerFile = File(context.cacheDir, "anim_sample_inner_v2.zip")
                val unpacked = runCatching {
                    outerZip.getInputStream(innerZipEntry).use { input ->
                        innerFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    true
                }.getOrDefault(false)
                outerZip.close()
                if (unpacked && innerFile.length() > 0L) {
                    val innerZip = runCatching { ZipFile(innerFile) }.getOrNull()
                    if (innerZip != null) return innerZip
                }
            } else {
                return outerZip
            }
        }
        return null
    }

    private fun findSingleInnerZipEntry(zip: ZipFile): ZipEntry? {
        var found: ZipEntry? = null
        val entries = zip.entries()
        while (entries.hasMoreElements()) {
            val e = entries.nextElement()
            if (e.isDirectory) continue
            if (e.name.endsWith(".zip", ignoreCase = true)) {
                found = e
            } else {
                return null
            }
        }
        return found
    }
}
