package com.hina.tbcbook.ui.battle

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.AnimType
import com.hina.tbcbook.core.anim.UnitAnimBundle
import com.hina.tbcbook.core.anim.UnitAnimRenderer
import com.hina.tbcbook.core.assets.AbilityIconKey
import com.hina.tbcbook.core.assets.IconPackLoader
import com.hina.tbcbook.core.assets.TraitAbilityIconMapper
import com.hina.tbcbook.core.assets.TraitIconKey
import com.hina.tbcbook.core.assets.WikiIconLoader
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.core.stats.StatCalculator
import com.hina.tbcbook.ui.common.TbcAbilityIconBadge
import com.hina.tbcbook.ui.common.TbcComicActionButton
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.common.TbcTraitIconBadge
import com.hina.tbcbook.ui.common.tbcSlantedShape
import com.hina.tbcbook.ui.lobby.LobbyMediaManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private enum class SelectSlot { P1, P2 }

private enum class DuelSelectPhase {
    SELECTING,
    CLASHING,
    MEME_WIP
}

private enum class DuelRarityTab(val label: String, val rarityCode: Int?) {
    NORMAL("Normal", 0),
    SPECIAL("Special", 1),
    RARE("Rare", 2),
    SUPER("Super", 3),
    UBER("Uber", 4),
    LEGEND("Legend", 5),
    ALL("All", null)
}

private data class DuelCatFilterIndex(
    val traitsBase: Set<TraitIconKey>,
    val traitsWithTalents: Set<TraitIconKey>,
    val abilitiesBase: Set<AbilityIconKey>,
    val abilitiesWithTalents: Set<AbilityIconKey>,
    val searchableNamesLower: List<String>
)

private data class EnergyStreak(
    val xRatio: Float,
    val widthRatio: Float,
    val lengthRatio: Float,
    val speedMult: Float,
    val phaseOffset: Float,
    val color: Color
)

private val DUEL_TRAITS = listOf(
    TraitIconKey.RED,
    TraitIconKey.FLOATING,
    TraitIconKey.BLACK,
    TraitIconKey.METAL,
    TraitIconKey.ANGEL,
    TraitIconKey.ALIEN,
    TraitIconKey.ZOMBIE,
    TraitIconKey.RELIC,
    TraitIconKey.AKU,
    TraitIconKey.TRAITLESS,
    TraitIconKey.BEHEMOTH,
    TraitIconKey.COLOSSUS,
    TraitIconKey.SAGE,
    TraitIconKey.WITCH,
    TraitIconKey.EVA_ANGEL
)

private val DUEL_ATTACK_TYPES = listOf(
    AbilityIconKey.SINGLE_TARGET,
    AbilityIconKey.AREA_ATTACK,
    AbilityIconKey.LONG_DISTANCE,
    AbilityIconKey.OMNI_STRIKE,
    AbilityIconKey.MULTI_HIT
)

private val DUEL_EFFECTS = listOf(
    AbilityIconKey.STRONG_AGAINST,
    AbilityIconKey.MASSIVE_DAMAGE,
    AbilityIconKey.INSANE_DAMAGE,
    AbilityIconKey.RESISTANT,
    AbilityIconKey.INSANELY_TOUGH,
    AbilityIconKey.ATTACKS_ONLY,
    AbilityIconKey.KNOCKBACK,
    AbilityIconKey.FREEZE,
    AbilityIconKey.SLOW,
    AbilityIconKey.WEAKEN,
    AbilityIconKey.CURSE,
    AbilityIconKey.DODGE
)

private val DUEL_ABILITIES = listOf(
    AbilityIconKey.STRENGTHEN,
    AbilityIconKey.SURVIVE,
    AbilityIconKey.CRITICAL,
    AbilityIconKey.SAVAGE_BLOW,
    AbilityIconKey.WAVE,
    AbilityIconKey.MINI_WAVE,
    AbilityIconKey.WAVE_BLOCKER,
    AbilityIconKey.SURGE,
    AbilityIconKey.MINI_SURGE,
    AbilityIconKey.COUNTER_SURGE,
    AbilityIconKey.EXPLOSION,
    AbilityIconKey.CONJURE,
    AbilityIconKey.ZOMBIE_KILLER,
    AbilityIconKey.SOULSTRIKE,
    AbilityIconKey.BARRIER_BREAKER,
    AbilityIconKey.SHIELD_PIERCE,
    AbilityIconKey.EXTRA_MONEY,
    AbilityIconKey.BASE_DESTROYER,
    AbilityIconKey.BEHEMOTH_SLAYER,
    AbilityIconKey.COLOSSUS_SLAYER,
    AbilityIconKey.SAGE_SLAYER,
    AbilityIconKey.WITCH_KILLER,
    AbilityIconKey.EVA_ANGEL_KILLER,
    AbilityIconKey.IMMUNE_WAVE,
    AbilityIconKey.IMMUNE_SURGE,
    AbilityIconKey.IMMUNE_FREEZE,
    AbilityIconKey.IMMUNE_SLOW,
    AbilityIconKey.IMMUNE_WEAKEN,
    AbilityIconKey.IMMUNE_KNOCKBACK,
    AbilityIconKey.IMMUNE_CURSE,
    AbilityIconKey.IMMUNE_WARP,
    AbilityIconKey.IMMUNE_TOXIC,
    AbilityIconKey.IMMUNE_EXPLOSION
)

private val P1_COLOR = Color(0xFF00E5FF)
private val P1_DARK = Color(0xFF003647)
private val P2_COLOR = Color(0xFFFF3D57)
private val P2_DARK = Color(0xFF470813)
private val ARCADE_INK = Color(0xFF120A05)

// ───────────── Clash impact: thông số chỉnh nhanh ─────────────
/** Tổng thời gian effect nổ (ms). Sau khoảng này mới chuyển sang màn meme. */
private const val CLASH_BURST_MS = 1100
/** Khựng hình lúc va chạm (ms): unit + hạt đứng yên, chỉ có flash. Tạo cảm giác "đấm" trúng. */
private const val CLASH_HITSTOP_MS = 70
/** Thời gian rung màn hình (ms), tính từ lúc hết hit-stop. */
private const val CLASH_SHAKE_MS = 750
private const val CLASH_TAU = 6.2831855f

private val CLASH_HOT_WHITE = Color(0xFFFFF8E1)
private val CLASH_GOLD = Color(0xFFFFC21A)
private val CLASH_ORANGE = Color(0xFFFF6A00)
private val CLASH_OUTLINE = Color(0xFFFF4A00)
private val CLASH_SPARK_COLORS = listOf(
    Color(0xFFFFE066), // vàng kim
    Color(0xFFFF9A3D), // cam
    Color(0xFF9BF6FF)  // xanh băng (màu P1)
)

private fun clashHash01(n: Int): Float {
    var x = n * 374761393 + 668265263
    x = (x xor (x ushr 13)) * 1274126177
    x = x xor (x ushr 16)
    return (x and 0xFFFFFF) / 16777215f
}

private fun easeOutCubic(x: Float): Float {
    val k = 1f - x.coerceIn(0f, 1f)
    return 1f - k * k * k
}

private fun easeOutBack(x: Float): Float {
    val c1 = 2.0f
    val c3 = c1 + 1f
    val k = x.coerceIn(0f, 1f) - 1f
    return 1f + c3 * k * k * k + c1 * k * k
}

/** Độ lùi của unit sau va chạm: bật ra nhanh rồi dịch lại một phần. [ts] = giây sau hit-stop. */
private fun clashRecoil(ts: Float): Float {
    val kick = easeOutCubic(ts / 0.14f)
    val s = ((ts - 0.14f) / 0.6f).coerceIn(0f, 1f)
    return kick * (1f - 0.6f * s * s * (3f - 2f * s))
}

private val FORM_ROMAN_SYMBOLS = listOf("I", "II", "III", "IV", "V")

private fun buildDuelCatFilterIndex(group: CatGroup): DuelCatFilterIndex {
    val traitsBase = HashSet<TraitIconKey>()
    val traitsTal = HashSet<TraitIconKey>()
    val abilitiesBase = HashSet<AbilityIconKey>()
    val abilitiesTal = HashSet<AbilityIconKey>()

    for (form in group.forms) {
        val baseBadges = TraitAbilityIconMapper.resolveCatBadges(
            cat = form,
            effectiveTraits = form.traits,
            activeTalentEffects = emptyList(),
            includeAttackShape = true
        )
        traitsBase.addAll(baseBadges.traits)
        abilitiesBase.addAll(baseBadges.abilities)

        val imm = form.immunityMask
        if ((imm and (1 shl 0)) != 0) abilitiesBase.add(AbilityIconKey.IMMUNE_WEAKEN)
        if ((imm and (1 shl 1)) != 0) abilitiesBase.add(AbilityIconKey.IMMUNE_FREEZE)
        if ((imm and (1 shl 2)) != 0) abilitiesBase.add(AbilityIconKey.IMMUNE_SLOW)
        if ((imm and (1 shl 3)) != 0) abilitiesBase.add(AbilityIconKey.IMMUNE_KNOCKBACK)
        if ((imm and (1 shl 4)) != 0) abilitiesBase.add(AbilityIconKey.IMMUNE_WAVE)
        if ((imm and (1 shl 5)) != 0) abilitiesBase.add(AbilityIconKey.IMMUNE_WARP)
        if ((imm and (1 shl 6)) != 0) abilitiesBase.add(AbilityIconKey.IMMUNE_CURSE)
        if ((imm and (1 shl 7)) != 0) abilitiesBase.add(AbilityIconKey.IMMUNE_TOXIC)
        if ((imm and (1 shl 8)) != 0) abilitiesBase.add(AbilityIconKey.IMMUNE_SURGE)
        if ((imm and (1 shl 9)) != 0) abilitiesBase.add(AbilityIconKey.IMMUNE_BOSS_WAVE)
        if ((imm and (1 shl 10)) != 0) abilitiesBase.add(AbilityIconKey.IMMUNE_EXPLOSION)
    }

    traitsTal.addAll(traitsBase)
    abilitiesTal.addAll(abilitiesBase)

    val firstTalents = group.forms.firstOrNull()?.talents.orEmpty()
    for (t in firstTalents) {
        when (t.id) {
            33 -> traitsTal.add(TraitIconKey.RED)
            34 -> traitsTal.add(TraitIconKey.FLOATING)
            35 -> traitsTal.add(TraitIconKey.BLACK)
            36 -> traitsTal.add(TraitIconKey.METAL)
            37 -> traitsTal.add(TraitIconKey.ANGEL)
            38 -> traitsTal.add(TraitIconKey.ALIEN)
            39 -> traitsTal.add(TraitIconKey.ZOMBIE)
            40 -> traitsTal.add(TraitIconKey.RELIC)
            41 -> traitsTal.add(TraitIconKey.TRAITLESS)
            57 -> traitsTal.add(TraitIconKey.AKU)
            else -> {
                val tName = StatCalculator.talentDisplayName(t.id)
                TraitAbilityIconMapper.resolveSingleAbility(tName)?.let { abilitiesTal.add(it) }
            }
        }
    }

    val names = group.forms.flatMap { listOf(it.name.lowercase(Locale.US), it.nameJp.lowercase(Locale.US)) }
        .filter { it.isNotBlank() }

    return DuelCatFilterIndex(
        traitsBase = traitsBase,
        traitsWithTalents = traitsTal,
        abilitiesBase = abilitiesBase,
        abilitiesWithTalents = abilitiesTal,
        searchableNamesLower = names
    )
}

private fun loadWipMemeBitmap(context: Context): ImageBitmap? {
    val folders = listOf("battle/", "battle/cat_solos/", "meme/", "images/", "")
    val names = listOf(
        "meme_wip",
        "wip_meme",
        "under_construction",
        "dang_xay_dung",
        "meme_building",
        "meme"
    )
    val exts = listOf(".png", ".jpg", ".jpeg", ".webp")
    for (folder in folders) {
        for (name in names) {
            for (ext in exts) {
                try {
                    context.assets.open("$folder$name$ext").use { ins ->
                        val bmp = BitmapFactory.decodeStream(ins)
                        if (bmp != null) return bmp.asImageBitmap()
                    }
                } catch (_: Exception) {
                }
            }
        }
    }
    return null
}

@Composable
fun CatSolosDuelSelectScreen(
    catGroups: List<CatGroup>,
    animLoader: AnimPackLoader?,
    iconLoader: IconPackLoader?,
    wikiIconLoader: WikiIconLoader?,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    lobbyMedia: LobbyMediaManager? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activeMedia = remember(lobbyMedia) { lobbyMedia ?: LobbyMediaManager.getOrCreate(context) }

    // Bật nhạc nền riêng của màn hình Pick 1v1 và đồng bộ trạng thái mute
    LaunchedEffect(Unit) {
        activeMedia.isMuted = isMuted
        withContext(Dispatchers.IO) {
            activeMedia.startDuelSelectBgm()
        }
    }

    LaunchedEffect(isMuted) {
        activeMedia.isMuted = isMuted
    }

    var phase by remember { mutableStateOf(DuelSelectPhase.SELECTING) }
    var activeSlot by remember { mutableStateOf(SelectSlot.P1) }

    BackHandler(enabled = phase == DuelSelectPhase.MEME_WIP) {
        activeMedia.playButtonClick()
        phase = DuelSelectPhase.SELECTING
    }

    val defaultP1 = remember(catGroups) {
        catGroups.firstOrNull { it.id == 0 } ?: catGroups.firstOrNull()
    }
    val defaultP2 = remember(catGroups) {
        catGroups.firstOrNull { it.id == 1 } ?: catGroups.getOrNull(1) ?: defaultP1
    }

    var p1Cat by remember(defaultP1) { mutableStateOf(defaultP1) }
    var p1FormIdx by remember { mutableIntStateOf(0) }
    var p1Locked by remember { mutableStateOf(false) }

    var p2Cat by remember(defaultP2) { mutableStateOf(defaultP2) }
    var p2FormIdx by remember { mutableIntStateOf(0) }
    var p2Locked by remember { mutableStateOf(false) }

    val p1SlideProgress = remember { Animatable(0f) }
    val p2SlideProgress = remember { Animatable(0f) }
    var p1IsWalkingIn by remember { mutableStateOf(true) }
    var p2IsWalkingIn by remember { mutableStateOf(true) }

    val clashChargeProgress = remember { Animatable(0f) }
    val clashBurstProgress = remember { Animatable(0f) }
    val shakeIntensity = remember { Animatable(0f) }

    var memeBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        memeBitmap = withContext(Dispatchers.IO) {
            loadWipMemeBitmap(context)
        }
    }

    var p1Bundle by remember { mutableStateOf<UnitAnimBundle?>(null) }
    LaunchedEffect(p1Cat?.id, p1FormIdx, animLoader) {
        val cat = p1Cat
        if (cat == null || animLoader == null) {
            p1Bundle = null
        } else {
            val safeForm = p1FormIdx.coerceIn(0, cat.forms.lastIndex.coerceAtLeast(0))
            p1Bundle = withContext(Dispatchers.IO) {
                animLoader.loadCatAnim(cat.id, safeForm)
            }
        }
    }

    var p2Bundle by remember { mutableStateOf<UnitAnimBundle?>(null) }
    LaunchedEffect(p2Cat?.id, p2FormIdx, animLoader) {
        val cat = p2Cat
        if (cat == null || animLoader == null) {
            p2Bundle = null
        } else {
            val safeForm = p2FormIdx.coerceIn(0, cat.forms.lastIndex.coerceAtLeast(0))
            p2Bundle = withContext(Dispatchers.IO) {
                animLoader.loadCatAnim(cat.id, safeForm)
            }
        }
    }

    LaunchedEffect(p1Cat?.id, p1FormIdx) {
        if (p1Cat == null) return@LaunchedEffect
        p1IsWalkingIn = true
        p1SlideProgress.snapTo(0f)
        p1SlideProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 660, easing = FastOutSlowInEasing)
        )
        p1IsWalkingIn = false
    }

    LaunchedEffect(p2Cat?.id, p2FormIdx) {
        if (p2Cat == null) return@LaunchedEffect
        p2IsWalkingIn = true
        p2SlideProgress.snapTo(0f)
        p2SlideProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 660, easing = FastOutSlowInEasing)
        )
        p2IsWalkingIn = false
    }

    var selectedRarity by remember { mutableStateOf(DuelRarityTab.NORMAL) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var filterDialogOpen by remember { mutableStateOf(false) }
    var selectedTraits by remember { mutableStateOf(emptySet<TraitIconKey>()) }
    var selectedAbilities by remember { mutableStateOf(emptySet<AbilityIconKey>()) }
    var includeTalentsInFilter by remember { mutableStateOf(true) }
    var matchAllFilters by remember { mutableStateOf(true) }

    var filterIndexMap by remember { mutableStateOf(emptyMap<Int, DuelCatFilterIndex>()) }
    LaunchedEffect(catGroups) {
        filterIndexMap = withContext(Dispatchers.Default) {
            catGroups.associate { g -> g.id to buildDuelCatFilterIndex(g) }
        }
    }

    val activeFilterCount = selectedTraits.size + selectedAbilities.size

    val filteredCats = remember(
        catGroups,
        filterIndexMap,
        selectedRarity,
        searchQuery,
        selectedTraits,
        selectedAbilities,
        includeTalentsInFilter,
        matchAllFilters
    ) {
        val q = searchQuery.trim().lowercase(Locale.US)
        val qInt = q.removePrefix("#").toIntOrNull()
        val hasQuery = q.isNotEmpty()
        val hasTagFilter = selectedTraits.isNotEmpty() || selectedAbilities.isNotEmpty()

        catGroups.filter { group ->
            if (selectedRarity.rarityCode != null && group.rarity != selectedRarity.rarityCode) {
                return@filter false
            }
            val idx = filterIndexMap[group.id]
            if (hasQuery) {
                val idStr = group.id.toString()
                val paddedId = String.format(Locale.US, "%03d", group.id)
                val idMatch = (qInt != null && group.id == qInt) || idStr.contains(q) || paddedId.contains(q)
                val nameMatch = idx?.searchableNamesLower?.any { it.contains(q) }
                    ?: group.forms.any { it.name.lowercase(Locale.US).contains(q) }
                if (!idMatch && !nameMatch) return@filter false
            }
            if (hasTagFilter && idx != null) {
                val unitTraits = if (includeTalentsInFilter) idx.traitsWithTalents else idx.traitsBase
                val unitAbilities = if (includeTalentsInFilter) idx.abilitiesWithTalents else idx.abilitiesBase

                val traitOk = if (selectedTraits.isEmpty()) true
                else if (matchAllFilters) selectedTraits.all { it in unitTraits }
                else selectedTraits.any { it in unitTraits }

                val abilOk = if (selectedAbilities.isEmpty()) true
                else if (matchAllFilters) selectedAbilities.all { it in unitAbilities }
                else selectedAbilities.any { it in unitAbilities }

                if (!traitOk || !abilOk) return@filter false
            }
            true
        }.sortedBy { it.id }
    }

    // Trigger chuỗi va chạm + SFX va chạm + rung màn hình -> bung ảnh meme toàn màn hình
    fun triggerClashSequence() {
        if (phase != DuelSelectPhase.SELECTING || p1Cat == null || p2Cat == null) return
        scope.launch {
            p1IsWalkingIn = false
            p2IsWalkingIn = false
            phase = DuelSelectPhase.CLASHING
            clashChargeProgress.snapTo(0f)
            clashBurstProgress.snapTo(0f)
            shakeIntensity.snapTo(0f)

            // 1. Hai bên lao thẳng vào tâm va chạm từ vị trí hiện tại
            clashChargeProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing)
            )

            // 2. Phát Sound Effect va chạm đúng khoảnh khắc đụng nhau
            activeMedia.playClashSfx()

            // 3. Bùng nổ effect tuyến tính theo thời gian thật (hit-stop nằm trong phần vẽ)
            launch {
                clashBurstProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = CLASH_BURST_MS, easing = LinearEasing)
                )
            }
            // Rung màn hình bắt đầu ngay sau hit-stop
            launch {
                delay(CLASH_HITSTOP_MS.toLong())
                shakeIntensity.snapTo(1f)
                shakeIntensity.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = CLASH_SHAKE_MS, easing = LinearEasing)
                )
            }

            delay(CLASH_BURST_MS.toLong())
            phase = DuelSelectPhase.MEME_WIP
        }
    }

    var animClockFrames by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    animClockFrames += dt * 30f
                }
                lastNanos = now
            }
        }
    }

    val density = LocalDensity.current
    // Chuẩn hóa pha rung theo animClockFrames (30fps) để 60Hz và 120Hz rung đồng đều như nhau
    val shakeAmp = shakeIntensity.value * shakeIntensity.value
    val shakeAmpPx = with(density) { 22.dp.toPx() } * shakeAmp
    val shakePhase = animClockFrames * 2.1f
    val shakeOffsetX = if (shakeAmpPx > 0.1f) {
        sin(shakePhase) * shakeAmpPx
    } else 0f
    val shakeOffsetY = if (shakeAmpPx > 0.1f) {
        cos(shakePhase * 1.35f) * shakeAmpPx * 0.75f
    } else 0f
    val shakeRotation = if (shakeAmpPx > 0.1f) sin(shakePhase * 0.7f) * 1.3f * shakeAmp else 0f
    val shakeZoom = 1f + 0.04f * shakeAmp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05060A))
            .graphicsLayer {
                translationX = shakeOffsetX
                translationY = shakeOffsetY
                rotationZ = shakeRotation
                scaleX = shakeZoom
                scaleY = shakeZoom
            }
    ) {
        RisingEnergyBackgroundCanvas(
            clashBoost = if (phase == DuelSelectPhase.CLASHING) 1f else 0f,
            modifier = Modifier.fillMaxSize()
        )

        DuelStageArenaCanvas(
            p1Bundle = p1Bundle,
            p2Bundle = p2Bundle,
            p1SlideProgress = p1SlideProgress.value,
            p2SlideProgress = p2SlideProgress.value,
            p1IsWalkingIn = p1IsWalkingIn,
            p2IsWalkingIn = p2IsWalkingIn,
            p1Locked = p1Locked,
            p2Locked = p2Locked,
            activeSlot = activeSlot,
            phase = phase,
            clashCharge = clashChargeProgress.value,
            clashBurst = clashBurstProgress.value,
            clockFrames = animClockFrames,
            modifier = Modifier.fillMaxSize()
        )

        if (phase != DuelSelectPhase.MEME_WIP) {
            val p1Form = p1Cat?.forms?.getOrNull(p1FormIdx) ?: p1Cat?.forms?.firstOrNull()
            val p2Form = p2Cat?.forms?.getOrNull(p2FormIdx) ?: p2Cat?.forms?.firstOrNull()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    DuelSelectTopBar(
                        isMuted = isMuted,
                        onToggleMute = {
                            val nextMuted = !isMuted
                            activeMedia.isMuted = nextMuted
                            if (!nextMuted) activeMedia.playButtonClick()
                            onToggleMute()
                        },
                        onBack = {
                            activeMedia.playButtonClick()
                            onBack()
                        },
                        onHome = {
                            activeMedia.playButtonClick()
                            onHome()
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FighterNamePlate(
                            slotSymbol = "1P",
                            unitName = p1Form?.name ?: "---",
                            accentColor = P1_COLOR,
                            darkBg = P1_DARK,
                            isActiveSlot = activeSlot == SelectSlot.P1,
                            isLocked = p1Locked,
                            alignRight = false,
                            onClick = {
                                activeMedia.playButtonClick()
                                activeSlot = SelectSlot.P1
                            },
                            modifier = Modifier.widthIn(max = 260.dp)
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            SolosDuelOutlinedText(
                                text = "CHARACTER SELECT",
                                fontSize = 9.5.sp,
                                fillColor = Color(0xFFFFE082),
                                strokeWidthDp = 2.2.dp,
                                letterSpacing = 1.sp
                            )
                            SolosDuelOutlinedText(
                                text = "VS",
                                fontSize = 23.sp,
                                fillColor = Color.White,
                                outlineColor = Color(0xFFB71C1C),
                                strokeWidthDp = 3.8.dp,
                                letterSpacing = 1.5.sp
                            )
                        }

                        FighterNamePlate(
                            slotSymbol = "2P",
                            unitName = p2Form?.name ?: "---",
                            accentColor = P2_COLOR,
                            darkBg = P2_DARK,
                            isActiveSlot = activeSlot == SelectSlot.P2,
                            isLocked = p2Locked,
                            alignRight = true,
                            onClick = {
                                activeMedia.playButtonClick()
                                activeSlot = SelectSlot.P2
                            },
                            modifier = Modifier.widthIn(max = 260.dp)
                        )
                    }
                }

                // Dải nút tròn / vuông arcade trải dọc mép trái (1P)
                ArcadeVerticalControlRail(
                    slotSymbol = "1P",
                    accentColor = P1_COLOR,
                    formCount = (p1Cat?.forms?.size ?: 1).coerceAtLeast(1),
                    selectedFormIdx = p1FormIdx,
                    isSlotActive = activeSlot == SelectSlot.P1,
                    isLocked = p1Locked,
                    onSelectSlot = {
                        activeMedia.playButtonClick()
                        activeSlot = SelectSlot.P1
                    },
                    onSelectForm = { idx ->
                        activeMedia.playButtonClick()
                        activeSlot = SelectSlot.P1
                        p1FormIdx = idx
                        p1Locked = false
                    },
                    onToggleLock = {
                        activeMedia.playButtonClick()
                        activeSlot = SelectSlot.P1
                        p1Locked = !p1Locked
                        if (p1Locked && !p2Locked) {
                            activeSlot = SelectSlot.P2
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(top = 44.dp)
                )

                // Dải nút tròn / vuông arcade trải dọc mép phải (2P)
                ArcadeVerticalControlRail(
                    slotSymbol = "2P",
                    accentColor = P2_COLOR,
                    formCount = (p2Cat?.forms?.size ?: 1).coerceAtLeast(1),
                    selectedFormIdx = p2FormIdx,
                    isSlotActive = activeSlot == SelectSlot.P2,
                    isLocked = p2Locked,
                    onSelectSlot = {
                        activeMedia.playButtonClick()
                        activeSlot = SelectSlot.P2
                    },
                    onSelectForm = { idx ->
                        activeMedia.playButtonClick()
                        activeSlot = SelectSlot.P2
                        p2FormIdx = idx
                        p2Locked = false
                    },
                    onToggleLock = {
                        activeMedia.playButtonClick()
                        activeSlot = SelectSlot.P2
                        p2Locked = !p2Locked
                        if (p2Locked && !p1Locked) {
                            activeSlot = SelectSlot.P1
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(top = 44.dp)
                )

                if (phase == DuelSelectPhase.SELECTING) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val bothReady = p1Cat != null && p2Cat != null
                        if (bothReady) {
                            val bothLocked = p1Locked && p2Locked
                            ArcadeStatStartButton(
                                label = "Stat",
                                isSuperHot = bothLocked,
                                onClick = {
                                    activeMedia.playButtonClick()
                                    p1Locked = true
                                    p2Locked = true
                                    triggerClashSequence()
                                },
                                modifier = Modifier
                                    .width(146.dp)
                                    .height(36.dp)
                            )
                        }

                        CompactTwoRowCatRosterBox(
                            filteredCats = filteredCats,
                            selectedRarity = selectedRarity,
                            searchVisible = searchVisible,
                            searchQuery = searchQuery,
                            activeFilterCount = activeFilterCount,
                            activeSlot = activeSlot,
                            p1CatId = p1Cat?.id,
                            p2CatId = p2Cat?.id,
                            iconLoader = iconLoader,
                            onSelectRarity = {
                                activeMedia.playButtonClick()
                                selectedRarity = it
                            },
                            onToggleSearch = {
                                activeMedia.playButtonClick()
                                searchVisible = !searchVisible
                            },
                            onSearchQueryChange = { searchQuery = it },
                            onClearSearch = {
                                activeMedia.playButtonClick()
                                searchQuery = ""
                            },
                            onOpenFilterDialog = {
                                activeMedia.playButtonClick()
                                filterDialogOpen = true
                            },
                            onResetFilter = {
                                activeMedia.playButtonClick()
                                searchQuery = ""
                                selectedTraits = emptySet()
                                selectedAbilities = emptySet()
                                selectedRarity = DuelRarityTab.ALL
                            },
                            onPickCat = { group ->
                                activeMedia.playButtonClick()
                                val qLower = searchQuery.trim().lowercase(Locale.US)
                                val matchedForm = if (qLower.isNotEmpty()) {
                                    group.forms.indexOfFirst {
                                        it.name.lowercase(Locale.US).contains(qLower)
                                    }.coerceAtLeast(0)
                                } else 0

                                if (activeSlot == SelectSlot.P1) {
                                    p1Cat = group
                                    p1FormIdx = matchedForm
                                    p1Locked = false
                                } else {
                                    p2Cat = group
                                    p2FormIdx = matchedForm
                                    p2Locked = false
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth(0.45f)
                                .height(if (searchVisible || searchQuery.isNotBlank()) 172.dp else 140.dp)
                        )
                    }
                }
            }
        }

        if (phase == DuelSelectPhase.MEME_WIP) {
            FullScreenInstantMemeOverlay(
                memeBitmap = memeBitmap,
                onDismissToPick = {
                    activeMedia.playButtonClick()
                    p1Locked = false
                    p2Locked = false
                    phase = DuelSelectPhase.SELECTING
                }
            )
        }
    }

    if (filterDialogOpen) {
        DuelCatFilterModalDialog(
            selectedTraits = selectedTraits,
            selectedAbilities = selectedAbilities,
            includeTalents = includeTalentsInFilter,
            matchAll = matchAllFilters,
            wikiIconLoader = wikiIconLoader,
            onToggleTrait = { key ->
                activeMedia.playButtonClick()
                selectedTraits = if (key in selectedTraits) selectedTraits - key else selectedTraits + key
            },
            onToggleAbility = { key ->
                activeMedia.playButtonClick()
                selectedAbilities = if (key in selectedAbilities) selectedAbilities - key else selectedAbilities + key
            },
            onToggleIncludeTalents = { includeTalentsInFilter = !includeTalentsInFilter },
            onToggleMatchAll = { matchAllFilters = !matchAllFilters },
            onClearAll = {
                selectedTraits = emptySet()
                selectedAbilities = emptySet()
            },
            onSwitchToAllAndClose = {
                if (selectedRarity != DuelRarityTab.ALL && (selectedTraits.isNotEmpty() || selectedAbilities.isNotEmpty())) {
                    selectedRarity = DuelRarityTab.ALL
                }
                filterDialogOpen = false
            },
            onDismiss = { filterDialogOpen = false }
        )
    }
}

@Composable
private fun RisingEnergyBackgroundCanvas(
    clashBoost: Float,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "risingStreaks")
    val progress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "risingStreaksProgress"
    )

    val streaks = remember {
        val colors = listOf(
            Color(0x6600E5FF),
            Color(0x55FF3D57),
            Color(0x55FFD54F),
            Color(0x447C4DFF),
            Color(0x66FFFFFF)
        )
        List(38) { i ->
            val seed1 = ((i * 73 + 19) % 100) / 100f
            val seed2 = ((i * 41 + 7) % 100) / 100f
            val seed3 = ((i * 97 + 31) % 100) / 100f
            EnergyStreak(
                xRatio = seed1,
                widthRatio = 0.0022f + seed2 * 0.0055f,
                lengthRatio = 0.14f + seed3 * 0.30f,
                speedMult = 1f + (i % 3),
                phaseOffset = seed2,
                color = colors[i % colors.size]
            )
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF040508),
                    Color(0xFF0A0D16),
                    Color(0xFF120A14)
                )
            )
        )

        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0x2800E5FF),
                    Color.Transparent,
                    Color(0x28FF3D57)
                )
            )
        )

        val speedBoost = 1f + clashBoost * 1.4f
        for (st in streaks) {
            val cycle = (progress * st.speedMult * speedBoost + st.phaseOffset) % 1f
            val streakLen = h * st.lengthRatio * (1f + clashBoost * 0.5f)
            val headY = h + streakLen - cycle * (h + streakLen * 2f)
            val tailY = headY + streakLen
            val cx = w * st.xRatio
            val strokeW = (w * st.widthRatio).coerceAtLeast(1.5f)

            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        st.color,
                        Color.White.copy(alpha = (st.color.alpha * 1.3f).coerceAtMost(0.85f))
                    ),
                    startY = tailY,
                    endY = headY
                ),
                start = Offset(cx, tailY),
                end = Offset(cx, headY),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }

        val groundY = h * 0.855f
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    P1_COLOR.copy(alpha = 0.72f),
                    Color(0xFFFFE75A),
                    P2_COLOR.copy(alpha = 0.72f),
                    Color.Transparent
                )
            ),
            start = Offset(w * 0.04f, groundY),
            end = Offset(w * 0.96f, groundY),
            strokeWidth = 2.5.dp.toPx()
        )
    }
}

@Composable
private fun DuelStageArenaCanvas(
    p1Bundle: UnitAnimBundle?,
    p2Bundle: UnitAnimBundle?,
    p1SlideProgress: Float,
    p2SlideProgress: Float,
    p1IsWalkingIn: Boolean,
    p2IsWalkingIn: Boolean,
    p1Locked: Boolean,
    p2Locked: Boolean,
    activeSlot: SelectSlot,
    phase: DuelSelectPhase,
    clashCharge: Float,
    clashBurst: Float,
    clockFrames: Float,
    modifier: Modifier = Modifier
) {
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val groundY = h * 0.855f

        val p1StandX = w * 0.175f
        val p2StandX = w * 0.825f
        val p1StartOffX = -w * 0.22f
        val p2StartOffX = w * 1.22f

        val centerX = w * 0.50f
        val p1ClashX = centerX - w * 0.05f
        val p2ClashX = centerX + w * 0.05f

        // Thời gian (giây) kể từ lúc va chạm. clashSec gồm cả hit-stop; postSec thì không
        // (bằng 0 trong lúc khựng hình nên unit đứng yên đúng khoảnh khắc đó).
        val burstSeconds = CLASH_BURST_MS / 1000f
        val hitStopSeconds = CLASH_HITSTOP_MS / 1000f
        val clashSec = if (phase == DuelSelectPhase.CLASHING) clashBurst * burstSeconds else 0f
        val postSec = (clashSec - hitStopSeconds).coerceAtLeast(0f)
        val recoilPx = w * 0.055f * clashRecoil(postSec)

        // Tính điểm xuất phát thực tế của từng mèo để dù bấm Stat giữa lúc đang đi bộ ra cũng lao tới mượt mà
        val p1BaseX = p1StartOffX + (p1StandX - p1StartOffX) * p1SlideProgress
        val p2BaseX = p2StartOffX + (p2StandX - p2StartOffX) * p2SlideProgress

        val p1X = when (phase) {
            DuelSelectPhase.SELECTING -> p1BaseX
            else -> p1BaseX + (p1ClashX - p1BaseX) * clashCharge - recoilPx
        }
        val p2X = when (phase) {
            DuelSelectPhase.SELECTING -> p2BaseX
            else -> p2BaseX + (p2ClashX - p2BaseX) * clashCharge + recoilPx
        }
        val impactY = groundY - h * 0.22f

        // Chu kỳ vung đòn 1 lần duy nhất: lấy đà khi lao vào (0.0 -> 0.25), khựng đúng điểm chạm lúc hit-stop,
        // vung hết đòn trong 0.48s sau va chạm rồi trở về dáng IDLE khi bật lùi.
        val preImpactProgress = ((clashCharge - 0.72f) / 0.28f).coerceIn(0f, 1f) * 0.25f
        val attackCycle = preImpactProgress + (postSec / 0.48f) * 0.75f
        val isSingleAttackActive = phase == DuelSelectPhase.CLASHING &&
            clashCharge >= 0.72f &&
            attackCycle < 1.0f

        // Hit-flash: unit trắng lóa trong ~0.14s đầu
        val hitFlash = (1f - clashSec / 0.14f).coerceIn(0f, 1f)
        paint.colorFilter = if (clashSec > 0f && hitFlash > 0.01f) {
            PorterDuffColorFilter(
                android.graphics.Color.argb((hitFlash * 215f).toInt(), 255, 255, 255),
                PorterDuff.Mode.SRC_ATOP
            )
        } else null

        drawFighterPedestal(
            cx = p1X,
            cy = groundY + 4.dp.toPx(),
            accent = P1_COLOR,
            isActive = activeSlot == SelectSlot.P1 || p1Locked
        )
        drawFighterPedestal(
            cx = p2X,
            cy = groundY + 4.dp.toPx(),
            accent = P2_COLOR,
            isActive = activeSlot == SelectSlot.P2 || p2Locked
        )

        // Lớp effect nằm SAU lưng unit: ánh sáng nền + sóng xung kích sát mặt đất
        if (phase == DuelSelectPhase.CLASHING && clashSec > 0f) {
            drawClashImpactBack(centerX, impactY, groundY, clashSec)
        }

        if (p1Bundle != null) {
            val animType = when {
                isSingleAttackActive -> AnimType.ATTACK
                phase == DuelSelectPhase.CLASHING && clashCharge < 0.72f -> AnimType.WALK
                phase == DuelSelectPhase.SELECTING && p1IsWalkingIn -> AnimType.WALK
                else -> AnimType.IDLE
            }
            val anim = p1Bundle.animations[animType]
                ?: p1Bundle.animations[AnimType.IDLE]
                ?: p1Bundle.animations[AnimType.WALK]

            val metrics = UnitAnimRenderer.measureCanonicalMetrics(p1Bundle)
            val body = metrics.bodyBounds
            val bw = body.width().coerceAtLeast(36f)
            val bh = body.height().coerceAtLeast(36f)
            val scale = min((w * 0.28f) / bw, (h * 0.56f) / bh)
                .coerceIn(0.48f * density, 2.20f * density)

            val total = (anim?.totalFrames ?: 1).coerceAtLeast(1)
            val frame = if (animType == AnimType.ATTACK) {
                (attackCycle.coerceIn(0f, 1f) * (total - 1).coerceAtLeast(0))
            } else {
                (clockFrames % total)
            }

            val originX = p1X + metrics.anchorOffsetX * scale
            val originY = groundY - metrics.footOffsetY * scale

            drawIntoCanvas { canvas ->
                UnitAnimRenderer.drawUnitFrame(
                    canvas = canvas.nativeCanvas,
                    bundle = p1Bundle,
                    anim = anim,
                    frame = frame,
                    originX = originX,
                    originY = originY,
                    renderScale = scale,
                    flipHorizontal = true,
                    paint = paint
                )
            }
        }

        if (p2Bundle != null) {
            val animType = when {
                isSingleAttackActive -> AnimType.ATTACK
                phase == DuelSelectPhase.CLASHING && clashCharge < 0.72f -> AnimType.WALK
                phase == DuelSelectPhase.SELECTING && p2IsWalkingIn -> AnimType.WALK
                else -> AnimType.IDLE
            }
            val anim = p2Bundle.animations[animType]
                ?: p2Bundle.animations[AnimType.IDLE]
                ?: p2Bundle.animations[AnimType.WALK]

            val metrics = UnitAnimRenderer.measureCanonicalMetrics(p2Bundle)
            val body = metrics.bodyBounds
            val bw = body.width().coerceAtLeast(36f)
            val bh = body.height().coerceAtLeast(36f)
            val scale = min((w * 0.28f) / bw, (h * 0.56f) / bh)
                .coerceIn(0.48f * density, 2.20f * density)

            val total = (anim?.totalFrames ?: 1).coerceAtLeast(1)
            val frame = if (animType == AnimType.ATTACK) {
                (attackCycle.coerceIn(0f, 1f) * (total - 1).coerceAtLeast(0))
            } else {
                ((clockFrames + 7f) % total)
            }

            val originX = p2X - metrics.anchorOffsetX * scale
            val originY = groundY - metrics.footOffsetY * scale

            drawIntoCanvas { canvas ->
                UnitAnimRenderer.drawUnitFrame(
                    canvas = canvas.nativeCanvas,
                    bundle = p2Bundle,
                    anim = anim,
                    frame = frame,
                    originX = originX,
                    originY = originY,
                    renderScale = scale,
                    flipHorizontal = false,
                    paint = paint
                )
            }
        }

        // Lớp effect nằm TRƯỚC mặt unit: flash, sao comic, tia, sóng xung kích, tia lửa, tàn lửa
        if (phase == DuelSelectPhase.CLASHING && clashSec > 0f) {
            drawClashImpactFront(centerX, impactY, groundY, clashSec)
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════
//  CLASH IMPACT EFFECT
//  sec = giây kể từ lúc va chạm (đã gồm hit-stop). Mọi thứ là hàm thuần của sec,
//  không giữ state nên không cần thêm biến nào trong Composable.
//  Dùng BlendMode.Plus (cộng sáng) cho mọi thứ phát sáng -> rực chứ không bị "xám đục"
//  như phủ trắng alpha lên nền tối.
// ═══════════════════════════════════════════════════════════════════════

/** Phần nằm SAU lưng unit: ánh sáng nền hai màu P1/P2 + sóng xung kích sát mặt đất. */
private fun DrawScope.drawClashImpactBack(
    centerX: Float,
    impactY: Float,
    groundY: Float,
    sec: Float
) {
    val w = size.width
    val ts = (sec - CLASH_HITSTOP_MS / 1000f).coerceAtLeast(0f)

    // 1. Ánh sáng nền: nửa trái xanh (P1), nửa phải đỏ (P2). Cộng lại ở giữa ra trắng-hồng nóng.
    val glow = (1f - sec / 0.55f).coerceIn(0f, 1f)
    if (glow > 0f) {
        val a = glow * glow
        val r = w * (0.20f + 0.12f * easeOutCubic(ts / 0.4f))
        val offX = w * 0.05f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(P1_COLOR.copy(alpha = 0.60f * a), Color.Transparent),
                center = Offset(centerX - offX, impactY),
                radius = r
            ),
            radius = r,
            center = Offset(centerX - offX, impactY),
            blendMode = BlendMode.Plus
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(P2_COLOR.copy(alpha = 0.60f * a), Color.Transparent),
                center = Offset(centerX + offX, impactY),
                radius = r
            ),
            radius = r,
            center = Offset(centerX + offX, impactY),
            blendMode = BlendMode.Plus
        )
    }

    // 2. Sóng xung kích dẹt trên mặt đất (elip, xanh -> trắng -> đỏ), hai lớp lệch nhịp
    val cy = groundY + 4.dp.toPx()
    for (k in 0..1) {
        val life = 0.55f + k * 0.10f
        val p = (ts - k * 0.07f) / life
        if (p <= 0f || p >= 1f) continue
        val rx = w * (0.06f + (0.50f - k * 0.12f) * easeOutCubic(p))
        val ry = rx * 0.16f
        val a = 1f - p
        drawOval(
            brush = Brush.horizontalGradient(
                colors = listOf(P1_COLOR, Color.White, P2_COLOR),
                startX = centerX - rx,
                endX = centerX + rx
            ),
            topLeft = Offset(centerX - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
            alpha = 0.95f * a,
            style = Stroke(width = 14.dp.toPx() * (1f - p) + 2.dp.toPx()),
            blendMode = BlendMode.Plus
        )
    }
}

/** Phần nằm TRƯỚC mặt unit: lõi sáng, sao comic, tia nhọn, sóng tròn, tia lửa, tàn lửa. */
private fun DrawScope.drawClashImpactFront(
    centerX: Float,
    impactY: Float,
    groundY: Float,
    sec: Float
) {
    val w = size.width
    val h = size.height
    val hitStop = CLASH_HITSTOP_MS / 1000f
    val ts = (sec - hitStop).coerceAtLeast(0f)
    val c = Offset(centerX, impactY)

    // 1. Chớp sáng toàn màn: radial (tâm sáng, rìa tối) + CỘNG sáng
    val screenA = (1f - sec / 0.12f).coerceIn(0f, 1f)
    if (screenA > 0f) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFF3C4).copy(alpha = 0.60f * screenA),
                    Color(0xFFFF9A3D).copy(alpha = 0.16f * screenA),
                    Color.Transparent
                ),
                center = c,
                radius = max(w, size.height) * 0.9f
            ),
            blendMode = BlendMode.Plus
        )
    }

    // 2. Lõi sáng trắng-nóng: bung to rất nhanh (~0.1s), phai dần trong ~0.4s.
    val coreA = (1f - sec / 0.40f).coerceIn(0f, 1f)
    if (coreA > 0f) {
        val r = 120.dp.toPx() * (0.45f + 0.85f * easeOutCubic(sec / 0.10f) + 0.25f * (ts / 0.4f).coerceIn(0f, 1f))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = coreA),
                    CLASH_HOT_WHITE.copy(alpha = 0.95f * coreA),
                    CLASH_GOLD.copy(alpha = 0.55f * coreA),
                    CLASH_ORANGE.copy(alpha = 0.18f * coreA),
                    Color.Transparent
                ),
                center = c,
                radius = r
            ),
            radius = r,
            center = c,
            blendMode = BlendMode.Plus
        )
    }

    // 3. Sao "POW" kiểu comic (hợp phong cách Battle Cats): nảy ra có overshoot, giữ ngắn rồi tắt.
    val starLife = 0.34f
    if (sec < starLife) {
        val p = sec / starLife
        val fadeOut = (1f - (p - 0.55f) / 0.45f).coerceIn(0f, 1f)
        val rBase = 105.dp.toPx() * easeOutBack(sec / 0.09f) * (1f + 0.18f * p)
        val spikes = 14
        val star = Path()
        for (i in 0 until spikes * 2) {
            val isSpike = i % 2 == 0
            val ang = CLASH_TAU * i / (spikes * 2) + sec * 0.5f
            val rr = if (isSpike) rBase * (0.72f + 0.55f * clashHash01(i * 7 + 3)) else rBase * 0.46f
            val x = centerX + cos(ang) * rr
            val y = impactY + sin(ang) * rr
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
        star.close()
        drawPath(
            path = star,
            brush = Brush.radialGradient(
                colors = listOf(Color.White, CLASH_HOT_WHITE, CLASH_GOLD, CLASH_ORANGE),
                center = c,
                radius = (rBase * 1.2f).coerceAtLeast(1f)
            ),
            alpha = 0.97f * fadeOut
        )
        drawPath(
            path = star,
            color = CLASH_OUTLINE,
            alpha = fadeOut,
            style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Miter)
        )
    }

    // 4. Tia nhọn (tam giác thon) toả ra, dài ngắn lệch nhau, xen trắng/vàng
    val rayLife = 0.50f
    if (sec < rayLife) {
        val p = sec / rayLife
        val a = 1f - p
        val path = Path()
        val rayCount = 18
        for (i in 0 until rayCount) {
            val hs = clashHash01(i * 13 + 5)
            val ang = CLASH_TAU * i / rayCount + (hs - 0.5f) * 0.25f
            val r0 = 30.dp.toPx() + easeOutCubic(ts / 0.45f) * w * 0.10f
            val len = w * (0.10f + 0.20f * hs) * easeOutCubic(sec / 0.16f) * (1f - 0.5f * p)
            val r1 = r0 + len
            val half = 0.05f + 0.03f * hs
            path.reset()
            path.moveTo(centerX + cos(ang - half) * r0, impactY + sin(ang - half) * r0)
            path.lineTo(centerX + cos(ang) * r1, impactY + sin(ang) * r1)
            path.lineTo(centerX + cos(ang + half) * r0, impactY + sin(ang + half) * r0)
            path.close()
            drawPath(
                path = path,
                color = if (i % 2 == 0) Color.White else CLASH_GOLD,
                alpha = 0.9f * a,
                blendMode = BlendMode.Plus
            )
        }
    }

    // 5. Sóng xung kích tròn: dày -> mỏng khi nở; 3 lớp (quầng, thân gradient xanh-trắng-đỏ, lõi trắng)
    for (k in 0..1) {
        val life = 0.50f - k * 0.08f
        val p = (ts - k * 0.06f) / life
        if (p <= 0f || p >= 1f) continue
        val a = 1f - p
        val rad = 36.dp.toPx() + easeOutCubic(p) * w * (0.52f - k * 0.17f)
        val th = 28.dp.toPx() * (1f - p) * (1f - 0.3f * k) + 3.dp.toPx()
        val body = Brush.horizontalGradient(
            colors = listOf(P1_COLOR, Color.White, P2_COLOR),
            startX = centerX - rad,
            endX = centerX + rad
        )
        drawCircle(
            brush = body, radius = rad, center = c,
            alpha = 0.22f * a, style = Stroke(width = th * 2.4f), blendMode = BlendMode.Plus
        )
        drawCircle(
            brush = body, radius = rad, center = c,
            alpha = 0.85f * a, style = Stroke(width = th), blendMode = BlendMode.Plus
        )
        drawCircle(
            color = Color.White, radius = rad, center = c,
            alpha = 0.90f * a, style = Stroke(width = th * 0.28f), blendMode = BlendMode.Plus
        )
    }

    // 6. Tia lửa: vật lý giải tích (có lực cản + trọng lực + nảy nhẹ khi chạm đất), vẽ thành vệt sáng.
    if (ts > 0f) {
        val g = h * 1.9f
        val drag = 3.0f
        val groundLimit = groundY + 2.dp.toPx()
        val sparkCount = 60
        for (i in 0 until sparkCount) {
            val h1 = clashHash01(i * 3 + 101)
            val h2 = clashHash01(i * 5 + 211)
            val h3 = clashHash01(i * 11 + 307)
            val life = 0.45f + 0.50f * h3
            if (ts >= life) continue

            val ang = -CLASH_TAU * (0.02f + 0.46f * h1)
            val speed = w * (0.45f + 1.05f * h2) * (0.75f + 0.25f * abs(cos(ang)))
            val vx = cos(ang) * speed
            val vy = sin(ang) * speed

            fun posAt(tt: Float): Offset {
                val k = (1f - exp(-drag * tt)) / drag
                val x = centerX + vx * k
                var y = impactY + vy * k + 0.5f * g * tt * tt
                if (y > groundLimit) y = groundLimit - (y - groundLimit) * 0.4f
                return Offset(x, y)
            }

            val head = posAt(ts)
            val tail = posAt((ts - 0.09f).coerceAtLeast(0f))
            val a = 1f - ts / life
            val width = (2.6.dp.toPx() + 2.8.dp.toPx() * h2) * (0.35f + 0.65f * a)
            val tint = CLASH_SPARK_COLORS[i % CLASH_SPARK_COLORS.size]

            drawLine(
                color = tint, start = tail, end = head, strokeWidth = width * 2.4f,
                cap = StrokeCap.Round, alpha = 0.30f * a, blendMode = BlendMode.Plus
            )
            drawLine(
                color = CLASH_HOT_WHITE, start = tail, end = head, strokeWidth = width,
                cap = StrokeCap.Round, alpha = a, blendMode = BlendMode.Plus
            )
        }

        // 7. Tàn lửa: chấm sáng to hơn, bay chậm lên rồi rơi nhẹ, nhấp nháy
        val emberCount = 16
        for (i in 0 until emberCount) {
            val h1 = clashHash01(i * 17 + 401)
            val h2 = clashHash01(i * 19 + 503)
            val h3 = clashHash01(i * 23 + 601)
            val life = 0.70f + 0.40f * h3
            if (ts >= life) continue

            val ang = -CLASH_TAU * (0.04f + 0.42f * h1)
            val v = w * (0.12f + 0.34f * h2)
            val dist = (1f - exp(-2.2f * ts)) / 2.2f
            val x = centerX + cos(ang) * v * dist + sin(ts * 7f + i) * 5.dp.toPx()
            val y = impactY + sin(ang) * v * dist + 0.5f * (h * 0.35f) * ts * ts
            val flicker = 0.65f + 0.35f * sin(ts * 30f + i * 1.7f)
            val a = (1f - ts / life) * flicker
            val r = (2.5f + 4f * h3).dp.toPx() * (1f - 0.6f * ts / life)
            val tint = if (i % 2 == 0) CLASH_GOLD else CLASH_ORANGE
            drawCircle(color = tint, radius = r * 3f, center = Offset(x, y), alpha = 0.25f * a, blendMode = BlendMode.Plus)
            drawCircle(color = CLASH_HOT_WHITE, radius = r, center = Offset(x, y), alpha = a, blendMode = BlendMode.Plus)
        }
    }
}

private fun DrawScope.drawFighterPedestal(
    cx: Float,
    cy: Float,
    accent: Color,
    isActive: Boolean
) {
    val rx = 86.dp.toPx()
    val ry = 16.dp.toPx()
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                accent.copy(alpha = if (isActive) 0.58f else 0.28f),
                accent.copy(alpha = 0.10f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = rx
        ),
        topLeft = Offset(cx - rx, cy - ry),
        size = Size(rx * 2f, ry * 2f)
    )
    drawOval(
        color = accent.copy(alpha = if (isActive) 0.92f else 0.45f),
        topLeft = Offset(cx - rx * 0.74f, cy - ry * 0.55f),
        size = Size(rx * 1.48f, ry * 1.1f),
        style = Stroke(width = if (isActive) 2.6.dp.toPx() else 1.5.dp.toPx())
    )
}

@Composable
private fun DuelSelectTopBar(
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArcadeTopPillButton(
            label = "◄ QUAY LẠI",
            bgTop = TbcPalette.CreamTop,
            bgBot = TbcPalette.CreamBot,
            fillColor = Color.White,
            onClick = onBack
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArcadeTopPillButton(
                label = if (isMuted) "MUTE" else "BGM",
                bgTop = if (isMuted) Color(0xFFB0BEC5) else Color(0xFF4FC3F7),
                bgBot = if (isMuted) Color(0xFF546E7A) else Color(0xFF0277BD),
                fillColor = Color.White,
                onClick = onToggleMute
            )
            ArcadeTopPillButton(
                label = "SẢNH",
                bgTop = Color(0xFFFF8A65),
                bgBot = Color(0xFFD84315),
                fillColor = Color.White,
                onClick = onHome
            )
        }
    }
}

@Composable
private fun ArcadeTopPillButton(
    label: String,
    bgTop: Color,
    bgBot: Color,
    fillColor: Color,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessHigh),
        label = "topPillScale"
    )

    Box(
        modifier = Modifier
            .height(30.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(8.dp))
            .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
            .border(2.dp, ARCADE_INK, RoundedCornerShape(8.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        SolosDuelOutlinedText(
            text = label,
            fontSize = 10.5.sp,
            fillColor = fillColor,
            strokeWidthDp = 2.4.dp
        )
    }
}

@Composable
private fun FighterNamePlate(
    slotSymbol: String,
    unitName: String,
    accentColor: Color,
    darkBg: Color,
    isActiveSlot: Boolean,
    isLocked: Boolean,
    alignRight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val skewPx = with(LocalDensity.current) { 9.dp.toPx() }
    val shape = remember(skewPx) { tbcSlantedShape(skewPx) }

    Row(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = if (alignRight) listOf(Color(0x990A0D16), darkBg.copy(alpha = 0.94f))
                    else listOf(darkBg.copy(alpha = 0.94f), Color(0x990A0D16))
                )
            )
            .border(
                width = if (isActiveSlot) 2.2.dp else 1.2.dp,
                color = if (isLocked) Color(0xFF00E676) else if (isActiveSlot) accentColor else accentColor.copy(alpha = 0.45f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        if (!alignRight) {
            Text(
                text = slotSymbol,
                color = accentColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic
            )
        }

        SolosDuelOutlinedText(
            text = unitName,
            fontSize = 13.sp,
            fillColor = if (isLocked) TbcPalette.GoldTop else Color.White,
            strokeWidthDp = 2.5.dp,
            textAlign = if (alignRight) TextAlign.End else TextAlign.Start
        )

        if (alignRight) {
            Text(
                text = slotSymbol,
                color = accentColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic
            )
        }
    }
}

@Composable
private fun ArcadeVerticalControlRail(
    slotSymbol: String,
    accentColor: Color,
    formCount: Int,
    selectedFormIdx: Int,
    isSlotActive: Boolean,
    isLocked: Boolean,
    onSelectSlot: () -> Unit,
    onSelectForm: (Int) -> Unit,
    onToggleLock: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x990B0E17))
            .border(1.4.dp, accentColor.copy(alpha = if (isSlotActive) 0.7f else 0.28f), RoundedCornerShape(22.dp))
            .padding(horizontal = 5.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ArcadeSymbolicButton(
            symbol = slotSymbol,
            isSelected = isSlotActive,
            activeBgTop = accentColor,
            activeBgBot = accentColor.copy(alpha = 0.75f),
            activeTextColor = Color(0xFF061018),
            shape = CircleShape,
            size = 34.dp,
            fontSize = 11.sp,
            onClick = onSelectSlot
        )

        Box(
            modifier = Modifier
                .width(18.dp)
                .height(1.5.dp)
                .background(accentColor.copy(alpha = 0.35f))
        )

        for (idx in 0 until formCount.coerceAtMost(5)) {
            val roman = FORM_ROMAN_SYMBOLS.getOrElse(idx) { "${idx + 1}" }
            val isFormSel = selectedFormIdx == idx
            ArcadeSymbolicButton(
                symbol = roman,
                isSelected = isFormSel,
                activeBgTop = TbcPalette.GoldTop,
                activeBgBot = TbcPalette.GoldBot,
                activeTextColor = ARCADE_INK,
                shape = RoundedCornerShape(8.dp),
                size = 30.dp,
                fontSize = 11.sp,
                onClick = { onSelectForm(idx) }
            )
        }

        Box(
            modifier = Modifier
                .width(18.dp)
                .height(1.5.dp)
                .background(accentColor.copy(alpha = 0.35f))
        )

        ArcadeSymbolicButton(
            symbol = if (isLocked) "✓" else "◎",
            isSelected = isLocked,
            activeBgTop = Color(0xFF69F0AE),
            activeBgBot = Color(0xFF00C853),
            activeTextColor = Color(0xFF041A0E),
            shape = CircleShape,
            size = 34.dp,
            fontSize = 14.sp,
            onClick = onToggleLock
        )
    }
}

@Composable
private fun ArcadeSymbolicButton(
    symbol: String,
    isSelected: Boolean,
    activeBgTop: Color,
    activeBgBot: Color,
    activeTextColor: Color,
    shape: Shape,
    size: Dp,
    fontSize: TextUnit,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessHigh),
        label = "arcadeSymbolBtn"
    )
    val shift by animateDpAsState(
        targetValue = if (pressed) 1.5.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "arcadeSymbolShift"
    )

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 1.5.dp, y = 2.dp)
                .clip(shape)
                .background(ARCADE_INK)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = shift, y = shift)
                .clip(shape)
                .background(
                    if (isSelected) {
                        Brush.verticalGradient(listOf(activeBgTop, activeBgBot))
                    } else {
                        Brush.verticalGradient(listOf(Color(0xFF283044), Color(0xFF161B26)))
                    }
                )
                .border(
                    width = if (isSelected) 2.dp else 1.2.dp,
                    color = if (isSelected) Color.White else Color(0x55FFFFFF),
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = symbol,
                color = if (isSelected) activeTextColor else Color.White.copy(alpha = 0.78f),
                fontSize = fontSize,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ArcadeStatStartButton(
    label: String,
    isSuperHot: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val skewPx = with(LocalDensity.current) { 12.dp.toPx() }
    val shape = remember(skewPx) { tbcSlantedShape(skewPx) }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val infinite = rememberInfiniteTransition(label = "statBtnPulse")
    val pulse by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isSuperHot) 1.055f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "statPulseVal"
    )

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else pulse,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessHigh),
        label = "statPressScale"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 2.5.dp, y = 3.dp)
                .clip(shape)
                .background(ARCADE_INK)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = if (isSuperHot) {
                            listOf(Color(0xFFFFEA00), Color(0xFFFF6D00), Color(0xFFD50000))
                        } else {
                            listOf(TbcPalette.GoldTop, Color(0xFFFF9800), TbcPalette.OrangeHot)
                        }
                    )
                )
                .border(2.4.dp, if (isSuperHot) Color.White else ARCADE_INK, shape),
            contentAlignment = Alignment.Center
        ) {
            SolosDuelOutlinedText(
                text = label,
                fontSize = 16.sp,
                fillColor = Color.White,
                strokeWidthDp = 3.2.dp,
                letterSpacing = 1.2.sp
            )
        }
    }
}

@Composable
private fun CompactTwoRowCatRosterBox(
    filteredCats: List<CatGroup>,
    selectedRarity: DuelRarityTab,
    searchVisible: Boolean,
    searchQuery: String,
    activeFilterCount: Int,
    activeSlot: SelectSlot,
    p1CatId: Int?,
    p2CatId: Int?,
    iconLoader: IconPackLoader?,
    onSelectRarity: (DuelRarityTab) -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onOpenFilterDialog: () -> Unit,
    onResetFilter: () -> Unit,
    onPickCat: (CatGroup) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeAccent = if (activeSlot == SelectSlot.P1) P1_COLOR else P2_COLOR

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xE6141824))
            .border(2.dp, activeAccent.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(DuelRarityTab.entries) { tab ->
                    val isSel = selectedRarity == tab
                    val skewPx = with(LocalDensity.current) { 5.dp.toPx() }
                    val shape = remember(skewPx) { tbcSlantedShape(skewPx) }
                    Box(
                        modifier = Modifier
                            .height(22.dp)
                            .clip(shape)
                            .background(
                                if (isSel) TbcPalette.GoldMid else Color(0xFF262D3F)
                            )
                            .border(
                                1.dp,
                                if (isSel) Color.White else Color(0x44FFFFFF),
                                shape
                            )
                            .clickable { onSelectRarity(tab) }
                            .padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            color = if (isSel) Color(0xFF140C04) else Color.White.copy(alpha = 0.85f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .height(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (searchVisible || searchQuery.isNotBlank()) TbcPalette.GoldTop else Color(0xFF2A3246))
                    .clickable(onClick = onToggleSearch)
                    .padding(horizontal = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Tìm",
                    color = if (searchVisible || searchQuery.isNotBlank()) ARCADE_INK else Color.White,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black
                )
            }

            Box(
                modifier = Modifier
                    .height(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (activeFilterCount > 0) TbcPalette.OrangeHot else Color(0xFF2A3246))
                    .clickable(onClick = onOpenFilterDialog)
                    .padding(horizontal = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (activeFilterCount > 0) "Lọc($activeFilterCount)" else "Lọc",
                    color = Color.White,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        AnimatedVisibility(
            visible = searchVisible || searchQuery.isNotBlank(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(TbcPalette.CreamTop)
                        .padding(horizontal = 7.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Tìm ID hoặc tên Cat...",
                            color = Color(0x884E2C16),
                            fontSize = 10.sp
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = TbcPalette.Ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        cursorBrush = SolidColor(TbcPalette.OrangeHot),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .height(24.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(TbcPalette.RedBot)
                            .clickable(onClick = onClearSearch)
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("×", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        if (filteredCats.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Không có Cat khớp lọc",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 10.5.sp
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(TbcPalette.GoldMid)
                            .clickable(onClick = onResetFilter)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text("Reset", color = TbcPalette.Ink, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        } else {
            LazyHorizontalGrid(
                rows = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(filteredCats, key = { it.id }) { group ->
                    val qLower = searchQuery.trim().lowercase(Locale.US)
                    val displayForm = remember(group.id, qLower) {
                        if (qLower.isNotEmpty()) {
                            group.forms.indexOfFirst {
                                it.name.lowercase(Locale.US).contains(qLower)
                            }.coerceAtLeast(0)
                        } else 0
                    }

                    CompactRosterCell(
                        group = group,
                        displayFormIndex = displayForm,
                        isP1 = group.id == p1CatId,
                        isP2 = group.id == p2CatId,
                        iconLoader = iconLoader,
                        onClick = { onPickCat(group) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactRosterCell(
    group: CatGroup,
    displayFormIndex: Int,
    isP1: Boolean,
    isP2: Boolean,
    iconLoader: IconPackLoader?,
    onClick: () -> Unit
) {
    var iconBitmap by remember(group.id, displayFormIndex, iconLoader) {
        mutableStateOf<ImageBitmap?>(null)
    }
    LaunchedEffect(group.id, displayFormIndex, iconLoader) {
        iconBitmap = withContext(Dispatchers.IO) {
            iconLoader?.getCatIcon(group.id, displayFormIndex)
        }
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessHigh),
        label = "rosterCellScale"
    )

    val borderBrush = when {
        isP1 && isP2 -> Brush.horizontalGradient(listOf(P1_COLOR, P2_COLOR))
        isP1 -> SolidColor(P1_COLOR)
        isP2 -> SolidColor(P2_COLOR)
        else -> SolidColor(Color(0x44FFFFFF))
    }

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .aspectRatio(110f / 85f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(7.dp))
            .background(Color(0xFF1F2636))
            .border(
                width = if (isP1 || isP2) 2.2.dp else 1.dp,
                brush = borderBrush,
                shape = RoundedCornerShape(7.dp)
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        val bmp = iconBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = group.forms.firstOrNull()?.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp)
            )
        } else {
            Text(
                text = String.format(Locale.US, "#%03d", group.id),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (isP1) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(P1_COLOR, RoundedCornerShape(bottomEnd = 5.dp))
                    .padding(horizontal = 3.dp)
            ) {
                Text("1P", color = Color(0xFF041016), fontSize = 8.sp, fontWeight = FontWeight.Black)
            }
        }
        if (isP2) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .background(P2_COLOR, RoundedCornerShape(topStart = 5.dp))
                    .padding(horizontal = 3.dp)
            ) {
                Text("2P", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun FullScreenInstantMemeOverlay(
    memeBitmap: ImageBitmap?,
    onDismissToPick: () -> Unit
) {
    val tapInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = tapInteraction,
                indication = null,
                onClick = onDismissToPick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (memeBitmap != null) {
            Image(
                bitmap = memeBitmap,
                contentDescription = "Đang trong quá trình xây dựng",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFFFFD600), Color(0xFFFF9100))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    SolosDuelOutlinedText(
                        text = "ĐANG TRONG QUÁ TRÌNH XÂY DỰNG...",
                        fontSize = 24.sp,
                        fillColor = Color.White,
                        strokeWidthDp = 4.dp
                    )
                    Text(
                        text = "Đặt ảnh vào app/src/main/assets/battle/meme_wip.png\n(Chạm bất kỳ chỗ nào để quay lại chọn mèo)",
                        color = ARCADE_INK,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DuelCatFilterModalDialog(
    selectedTraits: Set<TraitIconKey>,
    selectedAbilities: Set<AbilityIconKey>,
    includeTalents: Boolean,
    matchAll: Boolean,
    wikiIconLoader: WikiIconLoader?,
    onToggleTrait: (TraitIconKey) -> Unit,
    onToggleAbility: (AbilityIconKey) -> Unit,
    onToggleIncludeTalents: () -> Unit,
    onToggleMatchAll: () -> Unit,
    onClearAll: () -> Unit,
    onSwitchToAllAndClose: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .fillMaxHeight(0.86f)
                .clip(RoundedCornerShape(16.dp))
                .background(TbcPalette.WoodDark)
                .border(3.dp, TbcPalette.Ink, RoundedCornerShape(16.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(TbcPalette.WoodLight, TbcPalette.WoodMid)))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TbcOutlinedText(
                    text = "BỘ LỌC TRAIT • EFFECT • ABILITY",
                    fontSize = 13.sp,
                    fillColor = TbcPalette.GoldTop,
                    strokeWidthDp = 2.8.dp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TbcComicActionButton(
                        label = if (includeTalents) "Talent: BẬT" else "Talent: TẮT",
                        onClick = onToggleIncludeTalents,
                        topColor = if (includeTalents) TbcPalette.GreenTop else Color(0xFFB0BEC5),
                        botColor = if (includeTalents) TbcPalette.GreenBot else Color(0xFF546E7A),
                        fontSize = 10.sp,
                        horizontalPadding = 8.dp,
                        modifier = Modifier.height(28.dp)
                    )
                    TbcComicActionButton(
                        label = if (matchAll) "Khớp TẤT CẢ" else "Khớp BẤT KỲ",
                        onClick = onToggleMatchAll,
                        topColor = TbcPalette.BlueTop,
                        botColor = TbcPalette.BlueBot,
                        fontSize = 10.sp,
                        horizontalPadding = 8.dp,
                        modifier = Modifier.height(28.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(TbcPalette.CreamTop)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("1. Trait Target", color = TbcPalette.WoodDark, fontSize = 12.sp, fontWeight = FontWeight.Black)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DUEL_TRAITS.forEach { trait ->
                        DuelFilterChipBtn(
                            label = trait.label,
                            selected = trait in selectedTraits,
                            onClick = { onToggleTrait(trait) }
                        ) {
                            TbcTraitIconBadge(trait = trait, wikiIconLoader = wikiIconLoader, size = 18.dp)
                        }
                    }
                }

                Text("2. Kiểu tấn công", color = TbcPalette.WoodDark, fontSize = 12.sp, fontWeight = FontWeight.Black)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DUEL_ATTACK_TYPES.forEach { ab ->
                        DuelFilterChipBtn(
                            label = ab.label,
                            selected = ab in selectedAbilities,
                            onClick = { onToggleAbility(ab) }
                        ) {
                            TbcAbilityIconBadge(ability = ab, wikiIconLoader = wikiIconLoader, size = 18.dp)
                        }
                    }
                }

                Text("3. Effect & Khống chế", color = TbcPalette.WoodDark, fontSize = 12.sp, fontWeight = FontWeight.Black)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DUEL_EFFECTS.forEach { ab ->
                        DuelFilterChipBtn(
                            label = ab.label,
                            selected = ab in selectedAbilities,
                            onClick = { onToggleAbility(ab) }
                        ) {
                            TbcAbilityIconBadge(ability = ab, wikiIconLoader = wikiIconLoader, size = 18.dp)
                        }
                    }
                }

                Text("4. Ability • Slayer • Miễn nhiễm", color = TbcPalette.WoodDark, fontSize = 12.sp, fontWeight = FontWeight.Black)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DUEL_ABILITIES.forEach { ab ->
                        DuelFilterChipBtn(
                            label = ab.label,
                            selected = ab in selectedAbilities,
                            onClick = { onToggleAbility(ab) }
                        ) {
                            TbcAbilityIconBadge(ability = ab, wikiIconLoader = wikiIconLoader, size = 18.dp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TbcPalette.WoodDark)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TbcComicActionButton(
                    label = "Xóa tất cả",
                    onClick = onClearAll,
                    topColor = TbcPalette.RedTop,
                    botColor = TbcPalette.RedBot,
                    fontSize = 11.sp,
                    horizontalPadding = 12.dp,
                    modifier = Modifier.height(32.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TbcComicActionButton(
                        label = "Áp dụng",
                        onClick = onDismiss,
                        topColor = TbcPalette.CreamTop,
                        botColor = TbcPalette.CreamBot,
                        textColor = TbcPalette.GoldTop,
                        fontSize = 11.sp,
                        horizontalPadding = 12.dp,
                        modifier = Modifier.height(32.dp)
                    )
                    TbcComicActionButton(
                        label = "Tìm trong ALL",
                        onClick = onSwitchToAllAndClose,
                        topColor = TbcPalette.GoldTop,
                        botColor = TbcPalette.GoldBot,
                        fontSize = 11.5.sp,
                        horizontalPadding = 12.dp,
                        modifier = Modifier.height(32.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DuelFilterChipBtn(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    iconContent: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(
                if (selected) Brush.verticalGradient(listOf(TbcPalette.GoldTop, TbcPalette.GoldMid))
                else Brush.verticalGradient(listOf(Color.White, TbcPalette.CreamMid))
            )
            .border(
                width = if (selected) 2.2.dp else 1.4.dp,
                color = if (selected) TbcPalette.OrangeHot else TbcPalette.WoodMid,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        iconContent()
        Text(
            text = label,
            color = TbcPalette.Ink,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun SolosDuelOutlinedText(
    text: String,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fillColor: Color = Color.White,
    outlineColor: Color = ARCADE_INK,
    strokeWidthDp: Dp = 2.8.dp,
    letterSpacing: TextUnit = 0.4.sp,
    textAlign: TextAlign = TextAlign.Center
) {
    val strokePx = with(LocalDensity.current) { strokeWidthDp.toPx() }
    val innerPad = Modifier.padding(horizontal = 2.dp, vertical = 1.dp)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = text,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            letterSpacing = letterSpacing,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
            style = TextStyle(
                color = outlineColor,
                drawStyle = Stroke(width = strokePx, join = StrokeJoin.Round, cap = StrokeCap.Round)
            ),
            modifier = innerPad
        )
        Text(
            text = text,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            letterSpacing = letterSpacing,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
            color = fillColor,
            modifier = innerPad
        )
    }
}
