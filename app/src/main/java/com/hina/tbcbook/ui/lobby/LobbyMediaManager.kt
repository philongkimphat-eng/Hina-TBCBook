package com.hina.tbcbook.ui.lobby

import android.content.Context
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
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

data class LobbyButtonIcons(
    val catIcon: ImageBitmap? = null,
    val dogIcon: ImageBitmap? = null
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
        private const val CAT_ARMY_BGM_DIR = "lobby/CatstatTheme"
        private const val FORMATION_BGM_DIR = "lobby/FormationTheme"
        private const val DUEL_SELECT_BGM_DIR = "battle/bgm"
        private const val DUEL_SFX_DIR = "battle/sfx"
        private const val GLOBAL_SFX_DIR = "sfx"
        private const val CURRENCY_ASSET_DIR = "lobby/currency"
        private const val BUTTON_ICON_ASSET_DIR = "lobby/icons"

        private val IMAGE_EXTS = setOf("png", "jpg", "jpeg", "webp")
        private val AUDIO_EXTS = setOf("mp3", "ogg", "wav", "m4a")

        @Volatile
        private var sharedInstance: LobbyMediaManager? = null

        @Volatile
        var globalMuted: Boolean = false

        fun getOrCreate(context: Context): LobbyMediaManager {
            return sharedInstance ?: synchronized(this) {
                sharedInstance ?: LobbyMediaManager(context.applicationContext).also {
                    sharedInstance = it
                }
            }
        }

        fun playButtonClick(context: Context) {
            getOrCreate(context).playButtonClick()
        }

        fun playClashSfx(context: Context) {
            getOrCreate(context).playClashSfx()
        }

        fun playUpgradeSfx(context: Context) {
            getOrCreate(context).playUpgradeSfx()
        }

        fun playEquipSfx(context: Context) {
            getOrCreate(context).playEquipSfx()
        }
    }

    private var mediaPlayer: MediaPlayer? = null
    private var currentTrackName: String? = null
    private var currentZoneKey: String? = null
    private var lastBgFile: String? = null
    private var lastBgmFile: String? = null
    private var lastHeroCatId: Int? = null

    private var soundPool: SoundPool? = null
    private var clickSoundId: Int = 0
    private var clashSoundId: Int = 0
    private var upgradeSoundId: Int = 0
    private var equipSoundId: Int = 0
    private val loadedSoundIds = HashSet<Int>()

    var isMuted: Boolean = globalMuted
        set(value) {
            field = value
            globalMuted = value
            val vol = if (value) 0f else 0.75f
            runCatching { mediaPlayer?.setVolume(vol, vol) }
        }

    init {
        if (sharedInstance == null) {
            sharedInstance = this
        }
        initSoundEffects()
    }

    private fun initSoundEffects() {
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
                    synchronized(loadedSoundIds) {
                        loadedSoundIds.add(sampleId)
                    }
                }
            }

            soundPool = pool
            clickSoundId = loadSfxFromCandidates(pool, findButtonClickSfxCandidates(), "sfx_click")
            clashSoundId = loadSfxFromCandidates(pool, findClashSfxCandidates(), "sfx_clash")
            upgradeSoundId = loadSfxFromCandidates(pool, findUpgradeSfxCandidates(), "sfx_upgrade")
            equipSoundId = loadSfxFromCandidates(pool, findEquipSfxCandidates(), "sfx_equip")
        }
    }

    private fun findButtonClickSfxCandidates(): List<String> {
        val list = LinkedHashSet<String>()
        val dirs = listOf(GLOBAL_SFX_DIR, "audio", "lobby/sfx")
        for (dir in dirs) {
            runCatching {
                context.assets.list(dir)
                    ?.filter { name ->
                        val low = name.lowercase(Locale.US)
                        val ext = low.substringAfterLast('.', "")
                        ext in AUDIO_EXTS && "clash" !in low && "impact" !in low && "bgm" !in low
                    }
                    ?.sorted()
                    ?.forEach { list.add("$dir/$it") }
            }
        }
        val names = listOf("click", "button", "btn", "tap", "select", "ui_click")
        val folders = listOf("$GLOBAL_SFX_DIR/", "audio/", "lobby/sfx/", "")
        for (folder in folders) {
            for (n in names) {
                for (ext in AUDIO_EXTS) {
                    list.add("$folder$n.$ext")
                }
            }
        }
        return list.toList()
    }

    private fun findClashSfxCandidates(): List<String> {
        val list = LinkedHashSet<String>()
        val dirs = listOf(DUEL_SFX_DIR, GLOBAL_SFX_DIR, "audio", "battle")
        for (dir in dirs) {
            runCatching {
                context.assets.list(dir)
                    ?.filter { name ->
                        val low = name.lowercase(Locale.US)
                        val ext = low.substringAfterLast('.', "")
                        val isClash = dir == DUEL_SFX_DIR ||
                            "clash" in low || "impact" in low || "hit" in low || "boom" in low || "va_cham" in low
                        ext in AUDIO_EXTS && isClash && "click" !in low && "button" !in low
                    }
                    ?.sorted()
                    ?.forEach { list.add("$dir/$it") }
            }
        }
        val names = listOf("clash", "clash_sfx", "impact", "hit", "va_cham", "boom")
        val folders = listOf("$DUEL_SFX_DIR/", "battle/", "$GLOBAL_SFX_DIR/", "audio/", "")
        for (folder in folders) {
            for (n in names) {
                for (ext in AUDIO_EXTS) {
                    list.add("$folder$n.$ext")
                }
            }
        }
        return list.toList()
    }

    private fun findUpgradeSfxCandidates(): List<String> {
        val list = LinkedHashSet<String>()
        val names = listOf("upgrade", "level_up", "levelup", "xp_stamp", "skill_apply", "powerup")
        val folders = listOf("$GLOBAL_SFX_DIR/", "lobby/sfx/", "$DUEL_SFX_DIR/", "audio/", "")
        for (folder in folders) {
            for (n in names) {
                for (ext in AUDIO_EXTS) {
                    list.add("$folder$n.$ext")
                }
            }
        }
        return list.toList()
    }

    private fun findEquipSfxCandidates(): List<String> {
        val list = LinkedHashSet<String>()
        val names = listOf("equip", "slot_equip", "unit_buy", "summon_unit", "select", "click")
        val folders = listOf("$GLOBAL_SFX_DIR/", "lobby/sfx/", "$DUEL_SFX_DIR/", "audio/", "")
        for (folder in folders) {
            for (n in names) {
                for (ext in AUDIO_EXTS) {
                    list.add("$folder$n.$ext")
                }
            }
        }
        return list.toList()
    }

    private fun loadSfxFromCandidates(pool: SoundPool, candidates: List<String>, cachePrefix: String): Int {
        for (assetPath in candidates) {
            val directId = runCatching {
                context.assets.openFd(assetPath).use { afd ->
                    pool.load(afd, 1)
                }
            }.getOrDefault(0)
            if (directId != 0) return directId

            val ext = assetPath.substringAfterLast('.', "mp3")
            val cached = ensureCachedAudio(assetPath, "${cachePrefix}.$ext")
            if (cached != null) {
                val fileId = runCatching { pool.load(cached.absolutePath, 1) }.getOrDefault(0)
                if (fileId != 0) return fileId
            }
        }
        return 0
    }

    fun playButtonClick() {
        if (isMuted || globalMuted) return
        val pool = soundPool ?: return
        val id = clickSoundId
        if (id == 0) return
        val ready = synchronized(loadedSoundIds) { id in loadedSoundIds }
        if (ready) {
            runCatching { pool.play(id, 0.85f, 0.85f, 1, 0, 1.0f) }
        }
    }

    fun playClashSfx() {
        if (isMuted || globalMuted) return
        val pool = soundPool ?: return
        val id = clashSoundId
        if (id == 0) return
        val ready = synchronized(loadedSoundIds) { id in loadedSoundIds }
        if (ready) {
            runCatching { pool.play(id, 1.0f, 1.0f, 2, 0, 1.0f) }
        }
    }

    fun playUpgradeSfx() {
        if (isMuted || globalMuted) return
        val pool = soundPool ?: return
        val id = if (upgradeSoundId != 0) upgradeSoundId else clickSoundId
        if (id == 0) return
        val ready = synchronized(loadedSoundIds) { id in loadedSoundIds }
        if (ready) {
            runCatching { pool.play(id, 0.95f, 0.95f, 2, 0, 1.05f) }
        }
    }

    fun playEquipSfx() {
        if (isMuted || globalMuted) return
        val pool = soundPool ?: return
        val id = if (equipSoundId != 0) equipSoundId else clickSoundId
        if (id == 0) return
        val ready = synchronized(loadedSoundIds) { id in loadedSoundIds }
        if (ready) {
            runCatching { pool.play(id, 0.90f, 0.90f, 2, 0, 1.0f) }
        }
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
                val low = name.lowercase(Locale.US)
                val ext = low.substringAfterLast('.', "")
                ext in AUDIO_EXTS && !low.contains("catstattheme") && !low.contains("duel")
            }
            ?.sorted()
            .orEmpty()
    }.getOrDefault(emptyList())

    fun loadCurrencyIcons(maxCount: Int = 2): List<ImageBitmap> {
        val files = runCatching {
            context.assets.list(CURRENCY_ASSET_DIR)
                ?.filter { name ->
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
                    ext in IMAGE_EXTS
                }
                ?.sorted()
                .orEmpty()
        }.getOrDefault(emptyList())

        return files.take(maxCount).mapNotNull { file ->
            decodeSampledAssetImage("$CURRENCY_ASSET_DIR/$file", reqWidth = 128, reqHeight = 128)
        }
    }

    fun loadButtonIcons(): LobbyButtonIcons {
        val files = runCatching {
            context.assets.list(BUTTON_ICON_ASSET_DIR)
                ?.filter { name ->
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
                    ext in IMAGE_EXTS
                }
                ?.sorted()
                .orEmpty()
        }.getOrDefault(emptyList())

        if (files.isEmpty()) return LobbyButtonIcons()

        val catFile = files.firstOrNull { fn ->
            val low = fn.lowercase(Locale.US)
            "cat" in low || "meo" in low
        } ?: files.getOrNull(0)

        val dogFile = files.firstOrNull { fn ->
            val low = fn.lowercase(Locale.US)
            fn != catFile && ("dog" in low || "cho" in low || "enemy" in low)
        } ?: files.firstOrNull { it != catFile }

        val catBmp = catFile?.let {
            decodeSampledAssetImage("$BUTTON_ICON_ASSET_DIR/$it", reqWidth = 256, reqHeight = 256)
        }
        val dogBmp = dogFile?.let {
            decodeSampledAssetImage("$BUTTON_ICON_ASSET_DIR/$it", reqWidth = 256, reqHeight = 256)
        }
        return LobbyButtonIcons(catIcon = catBmp, dogIcon = dogBmp)
    }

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
        return playLoopingFile(
            file = cachedFile,
            trackTitle = chosen.substringBeforeLast('.'),
            zoneKey = "LOBBY:$chosen"
        )
    }

    /**
     * Phát nhạc nền riêng cho màn hình Pick 1v1 (Cat Solos Duel Select).
     * Nếu đang phát sẵn thì giữ nguyên vị trí nhạc, không khởi động lại từ đầu.
     */
    fun startDuelSelectBgm(): String? {
        val existing = mediaPlayer
        if (currentZoneKey == "DUEL_SELECT" && existing != null) {
            val vol = if (isMuted) 0f else 0.75f
            runCatching {
                existing.setVolume(vol, vol)
                if (!existing.isPlaying) existing.start()
            }
            return currentTrackName
        }

        val candidates = LinkedHashSet<Pair<String, String>>()
        runCatching {
            context.assets.list(DUEL_SELECT_BGM_DIR)
                ?.filter { name ->
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
                    ext in AUDIO_EXTS
                }
                ?.sorted()
                ?.forEach { fileName ->
                    candidates.add("$DUEL_SELECT_BGM_DIR/$fileName" to "duelselect_$fileName")
                }
        }
        val names = listOf("duel_select", "pick_bgm", "cat_solos_select", "solos_pick", "character_select")
        val folders = listOf("$DUEL_SELECT_BGM_DIR/", "battle/", "lobby/", "audio/")
        for (folder in folders) {
            for (n in names) {
                for (ext in AUDIO_EXTS) {
                    candidates.add("$folder$n.$ext" to "duelselect_$n.$ext")
                }
            }
        }

        var cachedFile: File? = null
        var title = "DuelSelectTheme"
        for ((assetPath, cacheName) in candidates) {
            cachedFile = ensureCachedAudio(assetPath, cacheName)
            if (cachedFile != null) {
                title = assetPath.substringAfterLast('/').substringBeforeLast('.')
                break
            }
        }
        val readyFile = cachedFile ?: return null

        return playLoopingFile(
            file = readyFile,
            trackTitle = title,
            zoneKey = "DUEL_SELECT"
        )
    }

    /**
     * Phát nhạc nền cho màn hình Formation (Đội hình & Nâng cấp XP).
     * Ưu tiên nhạc riêng trong lobby/FormationTheme nếu có, nếu không tự động dùng CatstatTheme.
     */
    fun startFormationBgm(): String? {
        val existing = mediaPlayer
        if ((currentZoneKey == "FORMATION" || currentZoneKey == "CAT_ARMY") && existing != null) {
            val vol = if (isMuted) 0f else 0.75f
            runCatching {
                existing.setVolume(vol, vol)
                if (!existing.isPlaying) existing.start()
            }
            return currentTrackName
        }

        val candidates = LinkedHashSet<Pair<String, String>>()
        for (dir in listOf(FORMATION_BGM_DIR, "lobby/formation")) {
            runCatching {
                context.assets.list(dir)
                    ?.filter { name ->
                        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
                        ext in AUDIO_EXTS
                    }
                    ?.sorted()
                    ?.forEach { fileName ->
                        candidates.add("$dir/$fileName" to "formation_$fileName")
                    }
            }
        }
        var cachedFile: File? = null
        var title = "FormationTheme"
        for ((assetPath, cacheName) in candidates) {
            cachedFile = ensureCachedAudio(assetPath, cacheName)
            if (cachedFile != null) {
                title = assetPath.substringAfterLast('/').substringBeforeLast('.')
                break
            }
        }
        if (cachedFile != null) {
            return playLoopingFile(
                file = cachedFile,
                trackTitle = title,
                zoneKey = "FORMATION"
            )
        }
        return startCatArmyBgm()
    }

    /**
     * Phát nhạc nền CatstatTheme.mp3 cho toàn bộ khu vực Cat Army (List + Detail).
     * Nếu đang phát sẵn thì giữ nguyên vị trí nhạc, không khởi động lại từ đầu.
     */
    fun startCatArmyBgm(): String? {
        val existing = mediaPlayer
        if (currentZoneKey == "CAT_ARMY" && existing != null) {
            val vol = if (isMuted) 0f else 0.75f
            runCatching {
                existing.setVolume(vol, vol)
                if (!existing.isPlaying) existing.start()
            }
            return currentTrackName
        }

        val candidates = LinkedHashSet<Pair<String, String>>()
        runCatching {
            context.assets.list(CAT_ARMY_BGM_DIR)
                ?.filter { name ->
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
                    ext in AUDIO_EXTS
                }
                ?.sorted()
                ?.forEach { fileName ->
                    candidates.add("$CAT_ARMY_BGM_DIR/$fileName" to "catarmy_$fileName")
                }
        }
        candidates.add("$CAT_ARMY_BGM_DIR/CatstatTheme.mp3" to "catarmy_CatstatTheme.mp3")
        candidates.add("lobby/CatstatTheme.mp3" to "catarmy_CatstatTheme.mp3")
        candidates.add("$BGM_ASSET_DIR/CatstatTheme.mp3" to "catarmy_CatstatTheme.mp3")

        var cachedFile: File? = null
        for ((assetPath, cacheName) in candidates) {
            cachedFile = ensureCachedAudio(assetPath, cacheName)
            if (cachedFile != null) break
        }
        val readyFile = cachedFile ?: return null

        return playLoopingFile(
            file = readyFile,
            trackTitle = "CatstatTheme",
            zoneKey = "CAT_ARMY"
        )
    }

    private fun playLoopingFile(file: File, trackTitle: String, zoneKey: String): String? {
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
                setDataSource(file.absolutePath)
                isLooping = true
                setVolume(vol, vol)
                prepare()
                start()
            }
            mediaPlayer = mp
            currentTrackName = trackTitle
            currentZoneKey = zoneKey
            trackTitle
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
        currentZoneKey = null
    }

    fun currentBgmTitle(): String? = currentTrackName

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

            val wx = parentTf[0] + p.x * parentTf[2]
            val wy = parentTf[1] + p.y * parentTf[3]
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
