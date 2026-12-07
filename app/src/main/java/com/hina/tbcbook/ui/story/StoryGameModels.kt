package com.hina.tbcbook.ui.story

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.anim.UnitAnimRenderer
import com.hina.tbcbook.core.assets.IconPackLoader
import com.hina.tbcbook.core.stats.CatGroup
import java.util.Locale
import kotlin.math.min

data class StoryBattleSession(
    val chapterCode: String,
    val chapterTitle: String,
    val stageCode: String,
    val stageTitle: String,
    val isTutorial: Boolean
)

data class StoryUnitStats(
    val catId: Int,
    val formIndex: Int,
    val displayName: String,
    val maxHp: Int,
    val moveSpeed: Int,
    val attackDamage: Int,
    val attackRange: Int,
    val knockbacks: Int,
    val tbaFrames: Int,
    val cooldownSeconds: Float = 5f
)

data class SummonedStoryUnit(
    val instanceId: Long,
    val stats: StoryUnitStats,
    val worldX: Float,
    val currentHp: Int,
    val animFrame: Float = 0f,
    val facingRight: Boolean = true
)

object StoryUnitStatsResolver {

    const val BAHAMUT_CAT_ID = 25
    const val BAHAMUT_FORM_2_INDEX = 1

    private val COOLDOWN_BY_CAT_ID: Map<Int, Float> = mapOf(
        0 to 5f,   // Cat: 5s
        1 to 5f,   // Tank Cat: 5s
        2 to 9f,   // Axe Cat: 9s
        3 to 15f,  // Gross Cat: 15s
        4 to 10f   // Cow Cat: 10s
    )

    private val FALLBACK_STATS_BY_ID_AND_FORM: Map<Pair<Int, Int>, StoryUnitStats> = mapOf(
        // Bahamut Form 2 (Crazed Bahamut Cat - Level 1 base)
        (25 to 1) to StoryUnitStats(
            catId = 25,
            formIndex = 1,
            displayName = "Crazed Bahamut Cat",
            maxHp = 3200,
            moveSpeed = 6,
            attackDamage = 5000,
            attackRange = 450,
            knockbacks = 3,
            tbaFrames = 220,
            cooldownSeconds = 0f
        ),
        // 5 Normal Cat đầu tiên (Form 1 - Level 1 base)
        (0 to 0) to StoryUnitStats(
            catId = 0,
            formIndex = 0,
            displayName = "Cat",
            maxHp = 100,
            moveSpeed = 10,
            attackDamage = 8,
            attackRange = 140,
            knockbacks = 3,
            tbaFrames = 37,
            cooldownSeconds = 5f
        ),
        (1 to 0) to StoryUnitStats(
            catId = 1,
            formIndex = 0,
            displayName = "Tank Cat",
            maxHp = 400,
            moveSpeed = 8,
            attackDamage = 2,
            attackRange = 110,
            knockbacks = 1,
            tbaFrames = 67,
            cooldownSeconds = 5f
        ),
        (2 to 0) to StoryUnitStats(
            catId = 2,
            formIndex = 0,
            displayName = "Axe Cat",
            maxHp = 200,
            moveSpeed = 12,
            attackDamage = 25,
            attackRange = 130,
            knockbacks = 3,
            tbaFrames = 37,
            cooldownSeconds = 9f
        ),
        (3 to 0) to StoryUnitStats(
            catId = 3,
            formIndex = 0,
            displayName = "Gross Cat",
            maxHp = 400,
            moveSpeed = 10,
            attackDamage = 50,
            attackRange = 350,
            knockbacks = 3,
            tbaFrames = 77,
            cooldownSeconds = 15f
        ),
        (4 to 0) to StoryUnitStats(
            catId = 4,
            formIndex = 0,
            displayName = "Cow Cat",
            maxHp = 500,
            moveSpeed = 30,
            attackDamage = 15,
            attackRange = 140,
            knockbacks = 3,
            tbaFrames = 13,
            cooldownSeconds = 10f
        )
    )

    fun resolveBahamutForm2Stats(
        context: Context,
        catGroups: List<CatGroup>
    ): StoryUnitStats {
        val bahamutId = catGroups.firstOrNull { it.id == BAHAMUT_CAT_ID }?.id
            ?: catGroups.firstOrNull { grp ->
                grp.forms.any { f -> f.name.contains("Bahamut", ignoreCase = true) }
            }?.id
            ?: BAHAMUT_CAT_ID

        return resolveUnitLevel1Stats(
            context = context,
            catGroups = catGroups,
            catId = bahamutId,
            formIndex = BAHAMUT_FORM_2_INDEX
        )
    }

    /**
     * Lấy 5 Normal Cat đầu tiên (ID 0..4, Form 1 -> formIndex = 0, chỉ số Level 1 & thời gian cooldown riêng)
     */
    fun resolveFirstFiveNormalCats(
        context: Context,
        catGroups: List<CatGroup>
    ): List<StoryUnitStats> {
        return (0..4).map { catId ->
            resolveUnitLevel1Stats(
                context = context,
                catGroups = catGroups,
                catId = catId,
                formIndex = 0
            )
        }
    }

    fun resolveUnitLevel1Stats(
        context: Context,
        catGroups: List<CatGroup>,
        catId: Int,
        formIndex: Int
    ): StoryUnitStats {
        val fallback = FALLBACK_STATS_BY_ID_AND_FORM[catId to formIndex]
            ?: StoryUnitStats(
                catId = catId,
                formIndex = formIndex,
                displayName = String.format(Locale.US, "Cat #%03d", catId),
                maxHp = 100,
                moveSpeed = 10,
                attackDamage = 10,
                attackRange = 140,
                knockbacks = 3,
                tbaFrames = 40,
                cooldownSeconds = COOLDOWN_BY_CAT_ID[catId] ?: 5f
            )

        val grp = catGroups.firstOrNull { it.id == catId }
        val form = grp?.forms?.getOrNull(formIndex) ?: grp?.forms?.firstOrNull()

        val cleanName = form?.name
            ?.let { StoryScriptRegistry.cleanUnitDisplayName(it) }
            ?.takeIf { it.isNotBlank() }
            ?: fallback.displayName

        var hp = 0
        var speed = 0
        var atk = 0
        var range = 0
        var kb = 0
        var tba = 0

        if (form != null) {
            hp = readIntField(form, "hp", "baseHp", "health", "maxHp")
            speed = readIntField(form, "speed", "moveSpeed", "spd")
            atk = readIntField(form, "atk", "attack", "damage", "baseAtk")
            range = readIntField(form, "range", "attackRange", "rng")
            kb = readIntField(form, "kb", "knockback", "knockbacks")
            tba = readIntField(form, "tba", "attackFreq", "tbaFrames")
        }

        if (hp <= 0 || speed <= 0) {
            val tsvParsed = parseFromCatStatTsv(context, catId, formIndex)
            if (tsvParsed != null) {
                if (hp <= 0) hp = tsvParsed.maxHp
                if (speed <= 0) speed = tsvParsed.moveSpeed
                if (atk <= 0) atk = tsvParsed.attackDamage
                if (range <= 0) range = tsvParsed.attackRange
                if (kb <= 0) kb = tsvParsed.knockbacks
                if (tba <= 0) tba = tsvParsed.tbaFrames
            }
        }

        val resolvedCooldown = COOLDOWN_BY_CAT_ID[catId] ?: fallback.cooldownSeconds

        return StoryUnitStats(
            catId = catId,
            formIndex = formIndex,
            displayName = cleanName,
            maxHp = if (hp > 0) hp else fallback.maxHp,
            moveSpeed = if (speed > 0) speed else fallback.moveSpeed,
            attackDamage = if (atk > 0) atk else fallback.attackDamage,
            attackRange = if (range > 0) range else fallback.attackRange,
            knockbacks = if (kb > 0) kb else fallback.knockbacks,
            tbaFrames = if (tba > 0) tba else fallback.tbaFrames,
            cooldownSeconds = resolvedCooldown
        )
    }

    /**
     * Nạp icon unit nguyên bản (đã có viền sẵn trong tài nguyên game).
     */
    fun loadUnitIconBitmap(
        context: Context,
        iconLoader: IconPackLoader?,
        animLoader: AnimPackLoader?,
        catId: Int,
        formIndex: Int
    ): ImageBitmap? {
        if (iconLoader != null) {
            val fromLoader = invokeIconLoader(iconLoader, catId, formIndex)
            if (fromLoader != null) return fromLoader
        }

        val formLetter = when (formIndex) {
            0 -> "f"
            1 -> "c"
            2 -> "s"
            else -> "u"
        }
        val id3 = String.format(Locale.US, "%03d", catId)
        val candidates = listOf(
            "icons/uni${id3}_${formLetter}00.png",
            "icons/uni${id3}_${formLetter}.png",
            "icons/${id3}_${formIndex}.png",
            "icons/${id3}_${formLetter}.png",
            "icon/uni${id3}_${formLetter}00.png",
            "icon/${id3}_${formIndex}.png",
            "cat_icons/uni${id3}_${formLetter}00.png",
            "cat_icons/${id3}_${formIndex}.png"
        )
        for (path in candidates) {
            val bmp = runCatching {
                context.assets.open(path).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bmp != null) return bmp.asImageBitmap()
        }

        if (animLoader != null) {
            val bundle = runCatching {
                animLoader.loadCatAnim(catId, formIndex) ?: animLoader.loadCatAnim(catId, 0)
            }.getOrNull()
            if (bundle != null) {
                val idleAnim = bundle.animations[AnimType.IDLE]
                    ?: bundle.animations.values.firstOrNull()
                val metrics = UnitAnimRenderer.measureCanonicalMetrics(bundle)
                val bw = metrics.bodyBounds.width().coerceAtLeast(24f)
                val bh = metrics.bodyBounds.height().coerceAtLeast(24f)

                val outW = 110
                val outH = 85
                val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

                val scale = min((outW * 0.82f) / bw, (outH * 0.82f) / bh)
                val centerX = outW * 0.5f
                val originX = centerX - metrics.anchorOffsetX * scale
                val originY = outH * 0.88f - metrics.bodyBounds.bottom * scale

                UnitAnimRenderer.drawUnitFrame(
                    canvas = canvas,
                    bundle = bundle,
                    anim = idleAnim,
                    frame = 0f,
                    originX = originX,
                    originY = originY,
                    renderScale = scale,
                    flipHorizontal = false,
                    paint = paint
                )
                return bmp.asImageBitmap()
            }
        }

        return null
    }

    private fun invokeIconLoader(
        loader: IconPackLoader,
        catId: Int,
        formIndex: Int
    ): ImageBitmap? {
        val methods = loader.javaClass.methods.filter { m ->
            val params = m.parameterTypes
            params.size == 2 &&
                (params[0] == Int::class.javaPrimitiveType || params[0] == Int::class.java) &&
                (params[1] == Int::class.javaPrimitiveType || params[1] == Int::class.java) &&
                (m.name.contains("cat", ignoreCase = true) ||
                    m.name.contains("icon", ignoreCase = true) ||
                    m.name.contains("unit", ignoreCase = true))
        }
        for (method in methods) {
            val res = runCatching { method.invoke(loader, catId, formIndex) }.getOrNull()
            if (res is ImageBitmap) return res
            if (res is Bitmap) return res.asImageBitmap()
        }
        return null
    }

    private fun readIntField(target: Any, vararg names: String): Int {
        val cls = target.javaClass
        for (name in names) {
            val value = runCatching {
                val field = cls.declaredFields.firstOrNull { it.name.equals(name, ignoreCase = true) }
                    ?: return@runCatching 0
                field.isAccessible = true
                when (val raw = field.get(target)) {
                    is Int -> raw
                    is Long -> raw.toInt()
                    is Float -> raw.toInt()
                    is Double -> raw.toInt()
                    is String -> raw.trim().toIntOrNull() ?: 0
                    else -> 0
                }
            }.getOrDefault(0)
            if (value > 0) return value
        }
        return 0
    }

    private fun parseFromCatStatTsv(
        context: Context,
        catId: Int,
        formIndex: Int
    ): StoryUnitStats? {
        return runCatching {
            val lines = context.assets.open("data/catstat.tsv")
                .bufferedReader()
                .use { it.readLines() }
                .filter { it.isNotBlank() && !it.startsWith("#") }

            val directLine = lines.firstOrNull { line ->
                val cols = line.split('\t', ',')
                cols.size >= 8 &&
                    cols[0].trim().toIntOrNull() == catId &&
                    cols[1].trim().toIntOrNull() == formIndex
            }

            if (directLine != null) {
                val cols = directLine.split('\t', ',').map { it.trim() }
                val hp = cols.getOrNull(2)?.toIntOrNull() ?: 0
                val kb = cols.getOrNull(3)?.toIntOrNull() ?: 0
                val spd = cols.getOrNull(4)?.toIntOrNull() ?: 0
                val atk = cols.getOrNull(5)?.toIntOrNull() ?: 0
                val tba = cols.getOrNull(6)?.toIntOrNull() ?: 0
                val rng = cols.getOrNull(7)?.toIntOrNull() ?: 0
                if (hp > 0 && spd > 0) {
                    return@runCatching StoryUnitStats(
                        catId = catId,
                        formIndex = formIndex,
                        displayName = "",
                        maxHp = hp,
                        knockbacks = kb.coerceAtLeast(1),
                        moveSpeed = spd,
                        attackDamage = atk.coerceAtLeast(1),
                        tbaFrames = tba.coerceAtLeast(1),
                        attackRange = rng.coerceAtLeast(1)
                    )
                }
            }

            val rowIndex = catId * 3 + formIndex
            val positionalLine = lines.getOrNull(rowIndex) ?: return@runCatching null
            val cols = positionalLine.split('\t', ',').map { it.trim() }
            val hp = cols.getOrNull(0)?.toIntOrNull() ?: 0
            val kb = cols.getOrNull(1)?.toIntOrNull() ?: 0
            val spd = cols.getOrNull(2)?.toIntOrNull() ?: 0
            val atk = cols.getOrNull(3)?.toIntOrNull() ?: 0
            val tba = cols.getOrNull(4)?.toIntOrNull() ?: 0
            val rng = cols.getOrNull(5)?.toIntOrNull() ?: 0

            if (hp > 0 && spd > 0) {
                StoryUnitStats(
                    catId = catId,
                    formIndex = formIndex,
                    displayName = "",
                    maxHp = hp,
                    knockbacks = kb.coerceAtLeast(1),
                    moveSpeed = spd,
                    attackDamage = atk.coerceAtLeast(1),
                    tbaFrames = tba.coerceAtLeast(1),
                    attackRange = rng.coerceAtLeast(1)
                )
            } else {
                null
            }
        }.getOrNull()
    }
}
