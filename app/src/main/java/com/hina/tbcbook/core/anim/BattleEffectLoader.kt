package com.hina.tbcbook.core.anim

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.BufferedInputStream
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WarpEffectPack(
    val warpBundle: UnitAnimBundle,
    val warpExitAnim: MaAnim?,
    val warpEntranceAnim: MaAnim?,
    val charaExitAnim: MaAnim?,
    val charaEntranceAnim: MaAnim?,
    val debugStatus: String = ""
)

data class CharaWarpPose(
    val offsetY: Float,
    val scaleX: Float,
    val scaleY: Float,
    val alpha: Float
)

object BattleEffectLoader {

    private val DISCRETE_MODS = setOf(0, 1, 2, 3, 13, 14)

    @Volatile
    private var cachedWarpPack: WarpEffectPack? = null

    fun loadWarpEffectPack(context: Context): WarpEffectPack? {
        cachedWarpPack?.let { return it }

        val entries = readWarpEntriesFromAllAssetZips(context)

        fun readFileBytes(folder: String, fileName: String): ByteArray? {
            val key = fileName.lowercase(Locale.US)
            entries[key]?.let { return it }

            val looseRoots = listOf(
                "battle/effects/$fileName",
                "battle/effects/$folder/$fileName",
                "battle/effects/battle_effects/$fileName",
                "battle/effects/battle_effects/$folder/$fileName",
                "battle/$fileName",
                "effects/$fileName",
                "effects/$folder/$fileName",
                "$folder/$fileName",
                fileName
            )
            for (path in looseRoots) {
                val bytes = runCatching {
                    context.assets.open(path).use { it.readBytes() }
                }.getOrNull()
                if (bytes != null) return bytes
            }
            return null
        }

        fun readWarpSpriteBytes(): ByteArray? {
            val spriteCandidates = listOf(
                "skill_warp.png",
                "skill_warp_00.png",
                "warp.png",
                "img015.png"
            )
            for (name in spriteCandidates) {
                readFileBytes("skill_warp", name)?.let { return it }
            }
            val zipPngKey = entries.keys.firstOrNull { it.endsWith(".png") && it.contains("warp") }
            if (zipPngKey != null) return entries[zipPngKey]

            val scanDirs = listOf("battle/effects", "battle/effects/skill_warp", "battle", "effects", "")
            for (dir in scanDirs) {
                val files = runCatching { context.assets.list(dir) }.getOrNull() ?: continue
                val match = files.firstOrNull {
                    it.endsWith(".png", ignoreCase = true) &&
                        (it.contains("warp", ignoreCase = true) || it.equals("img015.png", ignoreCase = true))
                } ?: continue
                val fullPath = if (dir.isEmpty()) match else "$dir/$match"
                val bytes = runCatching { context.assets.open(fullPath).use { it.readBytes() } }.getOrNull()
                if (bytes != null) return bytes
            }
            return null
        }

        fun readFileTextBySuffix(folder: String, preferredName: String, suffix: String, mustContain: String? = null): String? {
            readFileBytes(folder, preferredName)?.let { return it.toString(Charsets.UTF_8) }

            val zipKey = entries.keys.firstOrNull { k ->
                k.endsWith(suffix) && (mustContain == null || k.contains(mustContain))
            }
            if (zipKey != null) {
                return entries[zipKey]?.toString(Charsets.UTF_8)
            }

            val scanDirs = listOf("battle/effects", "battle/effects/$folder", "battle", "effects", "")
            for (dir in scanDirs) {
                val files = runCatching { context.assets.list(dir) }.getOrNull() ?: continue
                val match = files.firstOrNull { name ->
                    val low = name.lowercase(Locale.US)
                    low.contains("warp") && low.endsWith(suffix) && (mustContain == null || low.contains(mustContain))
                } ?: continue
                val fullPath = if (dir.isEmpty()) match else "$dir/$match"
                val text = runCatching {
                    context.assets.open(fullPath).use { it.readBytes().toString(Charsets.UTF_8) }
                }.getOrNull()
                if (text != null) return text
            }
            return null
        }

        val pngBytes = readWarpSpriteBytes() ?: return null
        val rawBmp = BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size) ?: return null

        val cutText = readFileTextBySuffix("skill_warp", "skill_warp.imgcut", ".imgcut")
        val modelText = readFileTextBySuffix("skill_warp", "skill_warp.mamodel", ".mamodel")

        val bmp = if (cutText != null) adjustBitmapScaleForImgCut(rawBmp, cutText) else rawBmp
        val imgCut = cutText?.let { runCatching { AnimParser.parseImgCut(it) }.getOrNull() }
        val model = modelText?.let { runCatching { AnimParser.parseMaModel(it) }.getOrNull() }

        val warpExitAnim = readFileTextBySuffix("skill_warp_exit", "skill_warp_exit.maanim", ".maanim", "exit")
            ?.let { runCatching { AnimParser.parseMaAnim(it) }.getOrNull() }
        val warpEntranceAnim = readFileTextBySuffix("skill_warp_entrance", "skill_warp_entrance.maanim", ".maanim", "entrance")
            ?.let { runCatching { AnimParser.parseMaAnim(it) }.getOrNull() }
        val charaExitAnim = readFileTextBySuffix("skill_warp_chara_exit", "skill_warp_chara_exit.maanim", ".maanim", "chara_exit")
            ?.let { runCatching { AnimParser.parseMaAnim(it) }.getOrNull() }
        val charaEntranceAnim = readFileTextBySuffix("skill_warp_chara_entrance", "skill_warp_chara_entrance.maanim", ".maanim", "chara_entrance")
            ?.let { runCatching { AnimParser.parseMaAnim(it) }.getOrNull() }

        val status = buildString {
            append("PNG(${bmp.width}x${bmp.height})")
            append(if (imgCut != null) " +Cut" else " -NoCut")
            append(if (model != null) " +Model" else " -NoModel")
            append(if (warpExitAnim != null) " +ExitAnim" else " -NoExitAnim")
        }

        val dummyCut = imgCut ?: AnimParser.parseImgCut("[imgcut]\n0\nskill_warp.png\n1\n0,0,${bmp.width / 2},${bmp.height / 4}\n")
        val dummyModel = model ?: AnimParser.parseMaModel("[mamodel]\n0\n1\n-1,-1,0,0,0,0,0,0,1000,1000,0,1000,0,0\n1000,30,100\n")

        val warpBundle = UnitAnimBundle(
            key = "effect/skill_warp",
            spriteSheet = bmp,
            imgCut = dummyCut,
            model = dummyModel,
            animations = emptyMap()
        )

        val pack = WarpEffectPack(
            warpBundle = warpBundle,
            warpExitAnim = if (imgCut != null && model != null) warpExitAnim else null,
            warpEntranceAnim = if (imgCut != null && model != null) warpEntranceAnim else null,
            charaExitAnim = charaExitAnim,
            charaEntranceAnim = charaEntranceAnim,
            debugStatus = status
        )
        cachedWarpPack = pack
        return pack
    }

    private fun adjustBitmapScaleForImgCut(bmp: Bitmap, cutText: String): Bitmap {
        var maxRight = 0
        var maxBottom = 0
        for (rawLine in cutText.lines()) {
            val parts = rawLine.trim().split(',')
            if (parts.size >= 4) {
                val x = parts[0].trim().toIntOrNull() ?: continue
                val y = parts[1].trim().toIntOrNull() ?: continue
                val w = parts[2].trim().toIntOrNull() ?: continue
                val h = parts[3].trim().toIntOrNull() ?: continue
                if (x + w > maxRight) maxRight = x + w
                if (y + h > maxBottom) maxBottom = y + h
            }
        }
        if (maxRight <= bmp.width && maxBottom <= bmp.height) return bmp
        val targetW = if (maxRight > bmp.width) bmp.width * 2 else bmp.width
        val targetH = if (maxBottom > bmp.height) bmp.height * 2 else bmp.height
        return runCatching {
            Bitmap.createScaledBitmap(bmp, targetW.coerceAtLeast(maxRight), targetH.coerceAtLeast(maxBottom), true)
        }.getOrDefault(bmp)
    }

    fun evaluateCharaWarp(charaExitAnim: MaAnim?, frame: Float): CharaWarpPose {
        if (charaExitAnim == null) {
            if (frame < 7f) return CharaWarpPose(offsetY = -320f, scaleX = 0.3f, scaleY = 0.3f, alpha = 0f)
            val t = ((frame - 7f) / 13f).coerceIn(0f, 1f)
            val ease = 1f - (1f - t) * (1f - t)
            return CharaWarpPose(
                offsetY = -320f * (1f - ease),
                scaleX = 0.3f + 0.7f * ease,
                scaleY = 0.3f + 0.7f * ease,
                alpha = 1f
            )
        }

        if (frame >= charaExitAnim.totalFrames.toFloat()) {
            return CharaWarpPose(offsetY = 0f, scaleX = 1f, scaleY = 1f, alpha = 1f)
        }

        var offsetY = 0f
        var mulGlobal = 1f
        var mulScaleX = 1f
        var mulScaleY = 1f
        var alpha = 1f

        for (track in charaExitAnim.tracks) {
            if (track.partId != 1) continue
            val value = evaluateTrack(track, frame) ?: continue
            when (track.modId) {
                5 -> offsetY = value
                8, 52 -> mulGlobal = value / 1000f
                9 -> mulScaleX = value / 1000f
                10 -> mulScaleY = value / 1000f
                12 -> alpha = (value / 1000f).coerceIn(0f, 1f)
            }
        }

        return CharaWarpPose(
            offsetY = offsetY,
            scaleX = (mulGlobal * mulScaleX).coerceAtLeast(0.01f),
            scaleY = (mulGlobal * mulScaleY).coerceAtLeast(0.01f),
            alpha = alpha
        )
    }

    private fun findAllZipAssetPaths(context: Context): List<String> {
        val candidates = LinkedHashSet<String>().apply {
            add("battle_effects.zip")
            add("battle-effects.zip")
            add("battle/effects/battle_effects.zip")
            add("battle/effects/battle-effects.zip")
            add("battle/battle_effects.zip")
            add("effects/battle_effects.zip")
        }

        val scanDirs = listOf("", "battle", "battle/effects", "effects", "anim", "anims")
        for (dir in scanDirs) {
            val names = runCatching { context.assets.list(dir) }.getOrNull() ?: continue
            for (name in names) {
                if (name.endsWith(".zip", ignoreCase = true)) {
                    candidates.add(if (dir.isEmpty()) name else "$dir/$name")
                }
            }
        }
        return candidates.toList()
    }

    private fun readWarpEntriesFromAllAssetZips(context: Context): Map<String, ByteArray> {
        val result = HashMap<String, ByteArray>()
        for (zipAssetPath in findAllZipAssetPaths(context)) {
            runCatching {
                context.assets.open(zipAssetPath).use { rawIn ->
                    ZipInputStream(BufferedInputStream(rawIn, 64 * 1024)).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory) {
                                val baseName = entry.name
                                    .substringAfterLast('/')
                                    .substringAfterLast('\\')
                                    .lowercase(Locale.US)
                                if (baseName.contains("warp")) {
                                    result[baseName] = zis.readBytes()
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                }
            }
            if (result.isNotEmpty()) return result
        }
        return result
    }

    private fun evaluateTrack(track: MaAnimTrack, frame: Float): Float? {
        val kfs = track.keyframes
        if (kfs.isEmpty()) return null

        val first = kfs.first().frame
        if (frame <= first || kfs.size == 1) {
            return kfs[0].value.toFloat()
        }

        val last = kfs.last().frame
        val span = last - first

        val localFrame = when {
            span <= 0 -> first.toFloat()
            track.loop == -1 -> first + ((frame - first) % span)
            track.loop > 1 -> {
                val totalSpan = span * track.loop
                if (frame < first + totalSpan) first + ((frame - first) % span) else last.toFloat()
            }
            else -> frame.coerceAtMost(last.toFloat())
        }

        if (localFrame >= last) return kfs.last().value.toFloat()

        var idx = 0
        for (i in 0 until kfs.lastIndex) {
            if (localFrame >= kfs[i].frame && localFrame < kfs[i + 1].frame) {
                idx = i
                break
            }
        }

        val k0 = kfs[idx]
        val k1 = kfs[idx + 1]
        if (track.modId in DISCRETE_MODS || k0.easeMode == 1) {
            return k0.value.toFloat()
        }

        val dt = (k1.frame - k0.frame).toFloat()
        if (dt <= 0f) return k0.value.toFloat()
        val t = ((localFrame - k0.frame) / dt).coerceIn(0f, 1f)

        return when (k0.easeMode) {
            2 -> {
                val p = k0.easePower
                val factor = when {
                    p > 0 -> (1.0 - sqrt(max(0.0, 1.0 - t.toDouble().pow(p.toDouble())))).toFloat()
                    p < 0 -> sqrt(max(0.0, 1.0 - (1.0 - t.toDouble()).pow((-p).toDouble()))).toFloat()
                    else -> t
                }
                k0.value + (k1.value - k0.value) * factor
            }
            3 -> evaluateLagrange(kfs, idx, localFrame)
            4 -> {
                val p = k0.easePower
                val factor = when {
                    p > 0 -> (1.0 - cos(PI * t.toDouble() * 0.5)).toFloat()
                    p < 0 -> sin(PI * t.toDouble() * 0.5).toFloat()
                    else -> ((1.0 - cos(PI * t.toDouble())) * 0.5).toFloat()
                }
                k0.value + (k1.value - k0.value) * factor
            }
            else -> k0.value + (k1.value - k0.value) * t
        }
    }

    private fun evaluateLagrange(kfs: List<MaAnimKeyframe>, idx: Int, x: Float): Float {
        var lo = idx
        while (lo > 0 && kfs[lo - 1].easeMode == 3) lo--
        var hi = idx
        while (hi < kfs.lastIndex && kfs[hi].easeMode == 3) hi++

        var sum = 0.0
        for (i in lo..hi) {
            val xi = kfs[i].frame.toDouble()
            var term = kfs[i].value.toDouble()
            for (j in lo..hi) {
                if (i == j) continue
                val xj = kfs[j].frame.toDouble()
                val denom = xi - xj
                if (denom != 0.0) {
                    term *= (x.toDouble() - xj) / denom
                }
            }
            sum += term
        }
        return sum.toFloat()
    }
}
