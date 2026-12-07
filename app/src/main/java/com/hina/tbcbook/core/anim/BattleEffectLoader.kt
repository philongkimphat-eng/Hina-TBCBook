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
    val charaEntranceAnim: MaAnim?
)

data class CharaWarpPose(
    val offsetY: Float,
    val scaleX: Float,
    val scaleY: Float,
    val alpha: Float
)

/**
 * Đọc hiệu ứng chiến đấu từ thư mục giải nén app/src/main/assets/battle/effects/
 * (tự quét đệ quy mọi thư mục con như effect2/, có fallback đọc từ file .zip trong assets).
 */
object BattleEffectLoader {

    private val DISCRETE_MODS = setOf(0, 1, 2, 3, 13, 14)

    private val DEFAULT_WARP_IMGCUT = """
        [imgcut]
        0
        skill_warp.png
        42
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        0,0,1,1
        1,1,136,22
        1,24,136,22
        40,46,54,16
        25,108,18,10
        45,108,18,10
    """.trimIndent()

    @Volatile
    private var cachedWarpPack: WarpEffectPack? = null

    fun loadWarpEffectPack(context: Context): WarpEffectPack? {
        cachedWarpPack?.let { return it }

        val indexedPaths = indexAssetsRecursively(context, "battle/effects") +
            indexAssetsRecursively(context, "effects")
        val zipEntries = if (indexedPaths.isEmpty()) readWarpEntriesFromAllAssetZips(context) else emptyMap()

        fun readMatchedBytes(predicate: (String) -> Boolean): ByteArray? {
            val assetMatch = indexedPaths.firstOrNull { path ->
                val baseName = path.substringAfterLast('/').lowercase(Locale.US)
                predicate(baseName)
            }
            if (assetMatch != null) {
                val bytes = runCatching {
                    context.assets.open(assetMatch).use { it.readBytes() }
                }.getOrNull()
                if (bytes != null) return bytes
            }

            val zipKey = zipEntries.keys.firstOrNull { predicate(it) }
            if (zipKey != null) return zipEntries[zipKey]
            return null
        }

        fun readMatchedText(predicate: (String) -> Boolean): String? =
            readMatchedBytes(predicate)?.toString(Charsets.UTF_8)

        val pngBytes = readMatchedBytes { name ->
            name == "skill_warp.png" || name == "skill_warp_00.png" || name == "img015.png"
        } ?: readMatchedBytes { name ->
            name.endsWith(".png") && name.contains("warp")
        } ?: return null

        val rawBmp = BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size) ?: return null

        val cutText = readMatchedText { name ->
            name == "skill_warp.imgcut" || name == "skill_warp_00.imgcut" || name == "img015.imgcut"
        } ?: readMatchedText { name ->
            name.endsWith(".imgcut") && name.contains("warp")
        } ?: DEFAULT_WARP_IMGCUT

        val modelText = readMatchedText { name ->
            name == "skill_warp.mamodel" || name == "skill_warp_00.mamodel" || name == "img015.mamodel"
        } ?: readMatchedText { name ->
            name.endsWith(".mamodel") && name.contains("warp") && !name.contains("chara")
        } ?: return null

        val bmp = adjustBitmapScaleForImgCut(rawBmp, cutText)
        val imgCut = runCatching { AnimParser.parseImgCut(cutText) }.getOrNull() ?: return null
        val model = runCatching { AnimParser.parseMaModel(modelText) }.getOrNull() ?: return null

        val warpExitAnim = readMatchedText { name ->
            name == "skill_warp_exit.maanim" ||
                (name.endsWith(".maanim") && name.contains("warp") && name.contains("exit") && !name.contains("chara"))
        }?.let { runCatching { AnimParser.parseMaAnim(it) }.getOrNull() }

        val warpEntranceAnim = readMatchedText { name ->
            name == "skill_warp_entrance.maanim" ||
                (name.endsWith(".maanim") && name.contains("warp") && name.contains("entrance") && !name.contains("chara"))
        }?.let { runCatching { AnimParser.parseMaAnim(it) }.getOrNull() }

        val charaExitAnim = readMatchedText { name ->
            name == "skill_warp_chara_exit.maanim" ||
                (name.endsWith(".maanim") && name.contains("warp") && name.contains("chara") && name.contains("exit"))
        }?.let { runCatching { AnimParser.parseMaAnim(it) }.getOrNull() }

        val charaEntranceAnim = readMatchedText { name ->
            name == "skill_warp_chara_entrance.maanim" ||
                (name.endsWith(".maanim") && name.contains("warp") && name.contains("chara") && name.contains("entrance"))
        }?.let { runCatching { AnimParser.parseMaAnim(it) }.getOrNull() }

        val warpBundle = UnitAnimBundle(
            key = "effect/skill_warp",
            spriteSheet = bmp,
            imgCut = imgCut,
            model = model,
            animations = emptyMap()
        )

        val pack = WarpEffectPack(
            warpBundle = warpBundle,
            warpExitAnim = warpExitAnim,
            warpEntranceAnim = warpEntranceAnim,
            charaExitAnim = charaExitAnim,
            charaEntranceAnim = charaEntranceAnim
        )
        cachedWarpPack = pack
        return pack
    }

    private fun indexAssetsRecursively(context: Context, rootDir: String): List<String> {
        val out = ArrayList<String>()
        fun walk(dir: String) {
            val children = runCatching { context.assets.list(dir) }.getOrNull() ?: return
            for (child in children) {
                val full = if (dir.isEmpty()) child else "$dir/$child"
                val sub = runCatching { context.assets.list(full) }.getOrNull()
                if (!sub.isNullOrEmpty()) {
                    walk(full)
                } else {
                    out.add(full)
                }
            }
        }
        walk(rootDir)
        return out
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
            if (frame < 7f) return CharaWarpPose(offsetY = -260f, scaleX = 0.3f, scaleY = 0.3f, alpha = 0f)
            val t = ((frame - 7f) / 13f).coerceIn(0f, 1f)
            val ease = 1f - (1f - t) * (1f - t)
            return CharaWarpPose(
                offsetY = -260f * (1f - ease),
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

    private fun readWarpEntriesFromAllAssetZips(context: Context): Map<String, ByteArray> {
        val result = HashMap<String, ByteArray>()
        val candidates = listOf(
            "battle-effects.zip",
            "battle_effects.zip",
            "battle/effects/battle-effects.zip",
            "battle/effects/battle_effects.zip"
        )
        for (zipAssetPath in candidates) {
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
                                if (baseName.contains("warp") || baseName.startsWith("img015")) {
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
