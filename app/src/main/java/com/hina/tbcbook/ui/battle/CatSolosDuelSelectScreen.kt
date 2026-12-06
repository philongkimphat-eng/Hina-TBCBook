package com.hina.tbcbook.ui.battle

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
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
private val P1_DARK = Color(0xFF004D61)
private val P2_COLOR = Color(0xFFFF3D57)
private val P2_DARK = Color(0xFF5C0A18)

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
    onHome: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var phase by remember { mutableStateOf(DuelSelectPhase.SELECTING) }
    var activeSlot by remember { mutableStateOf(SelectSlot.P1) }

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

    // Trạng thái trượt từ góc khuất màn hình vào vị trí đứng (0f = ngoài màn hình -> 1f = tại vị trí đứng)
    val p1SlideProgress = remember { Animatable(0f) }
    val p2SlideProgress = remember { Animatable(0f) }
    var p1IsWalkingIn by remember { mutableStateOf(true) }
    var p2IsWalkingIn by remember { mutableStateOf(true) }

    // Trạng thái va chạm (Clash) và rung màn hình
    val clashChargeProgress = remember { Animatable(0f) }
    val clashBurstProgress = remember { Animatable(0f) }
    val shakeIntensity = remember { Animatable(0f) }
    var clashFrameCount by remember { mutableIntStateOf(0) }

    // Ảnh meme "Đang trong quá trình xây dựng..."
    var memeBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        memeBitmap = withContext(Dispatchers.IO) {
            loadWipMemeBitmap(context)
        }
    }

    // Nạp bundle animation cho P1 & P2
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

    // Khi chọn mèo P1 -> trượt từ mép trái vào với WALK animation, đến nơi chuyển sang IDLE
    LaunchedEffect(p1Cat?.id, p1FormIdx) {
        if (p1Cat == null) return@LaunchedEffect
        p1IsWalkingIn = true
        p1SlideProgress.snapTo(0f)
        p1SlideProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
        )
        p1IsWalkingIn = false
    }

    // Khi chọn mèo P2 -> trượt từ mép phải vào với WALK animation, đến nơi chuyển sang IDLE
    LaunchedEffect(p2Cat?.id, p2FormIdx) {
        if (p2Cat == null) return@LaunchedEffect
        p2IsWalkingIn = true
        p2SlideProgress.snapTo(0f)
        p2SlideProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
        )
        p2IsWalkingIn = false
    }

    // Bộ lọc & tìm kiếm giống bên Cat Army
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

    // Trigger chuỗi va chạm sặc sỡ + rung màn hình -> chuyển sang Meme WIP
    fun triggerClashSequence() {
        if (phase != DuelSelectPhase.SELECTING || p1Cat == null || p2Cat == null) return
        scope.launch {
            phase = DuelSelectPhase.CLASHING
            clashChargeProgress.snapTo(0f)
            clashBurstProgress.snapTo(0f)
            shakeIntensity.snapTo(0f)

            // 1. Hai bên lao thẳng vào tâm va chạm
            clashChargeProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )

            // 2. Bùng nổ hiệu ứng sặc sỡ + Rung màn hình dữ dội
            launch {
                clashBurstProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 1250, easing = FastOutSlowInEasing)
                )
            }
            launch {
                shakeIntensity.snapTo(1f)
                shakeIntensity.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 950, easing = LinearEasing)
                )
            }

            delay(1300L)
            phase = DuelSelectPhase.MEME_WIP
        }
    }

    // Nhịp 30 FPS điều khiển frame animation của cả 2 mèo & hiệu ứng
    var animClockFrames by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(phase) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    animClockFrames += dt * 30f
                    if (phase == DuelSelectPhase.CLASHING) {
                        clashFrameCount++
                    }
                }
                lastNanos = now
            }
        }
    }

    val density = LocalDensity.current
    val shakeAmpPx = with(density) { 18.dp.toPx() } * shakeIntensity.value
    val shakeOffsetX = if (shakeAmpPx > 0.1f) {
        sin(clashFrameCount * 2.3f) * shakeAmpPx
    } else 0f
    val shakeOffsetY = if (shakeAmpPx > 0.1f) {
        cos(clashFrameCount * 3.1f) * shakeAmpPx * 0.7f
    } else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05060A))
            .graphicsLayer {
                translationX = shakeOffsetX
                translationY = shakeOffsetY
            }
    ) {
        // 1. NỀN ĐEN VỚI CÁC DẢI NĂNG LƯỢNG LAO VÚT LÊN PHÍA TRƯỚC (KIỂU RƠI NGƯỢC / HYPER-TUNNEL)
        RisingEnergyBackgroundCanvas(
            clashBoost = if (phase == DuelSelectPhase.CLASHING) 1f else 0f,
            modifier = Modifier.fillMaxSize()
        )

        // 2. SÂN KHẤU ĐỐI ĐẦU 1P (TRÁI) VS 2P (PHẢI) & HIỆU ỨNG VA CHẠM SẶC SỠ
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

        // 3. LỚP GIAO DIỆN CHỌN NHÂN VẬT (ẨN KHI ĐANG VA CHẠM / XEM MEME)
        if (phase != DuelSelectPhase.MEME_WIP) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // A. Thanh Top Bar & Bảng tên 1P vs 2P (kiểu Bloody Roar 2)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DuelSelectTopBar(
                        activeSlot = activeSlot,
                        isMuted = isMuted,
                        onSelectSlot = { activeSlot = it },
                        onToggleMute = onToggleMute,
                        onBack = onBack,
                        onHome = onHome
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        // Thẻ thông tin P1 bên trái
                        FighterBannerCard(
                            slotLabel = "1P",
                            accentColor = P1_COLOR,
                            darkBg = P1_DARK,
                            catGroup = p1Cat,
                            formIndex = p1FormIdx,
                            isLocked = p1Locked,
                            isActiveSlot = activeSlot == SelectSlot.P1,
                            alignRight = false,
                            onActivateSlot = { activeSlot = SelectSlot.P1 },
                            onCycleForm = {
                                val count = p1Cat?.forms?.size ?: 1
                                if (count > 1) {
                                    p1FormIdx = (p1FormIdx + 1) % count
                                    p1Locked = false
                                }
                            },
                            onToggleLock = {
                                p1Locked = !p1Locked
                                if (p1Locked && !p2Locked) {
                                    activeSlot = SelectSlot.P2
                                }
                            },
                            modifier = Modifier.widthIn(max = 260.dp)
                        )

                        // Chữ VS ở giữa
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            SolosDuelOutlinedText(
                                text = "CHARACTER SELECT",
                                fontSize = 10.sp,
                                fillColor = Color(0xFFFFE082),
                                strokeWidthDp = 2.4.dp,
                                letterSpacing = 1.sp
                            )
                            SolosDuelOutlinedText(
                                text = "VS",
                                fontSize = 24.sp,
                                fillColor = Color.White,
                                outlineColor = Color(0xFFB71C1C),
                                strokeWidthDp = 4.dp,
                                letterSpacing = 1.5.sp
                            )
                        }

                        // Thẻ thông tin P2 bên phải
                        FighterBannerCard(
                            slotLabel = "2P",
                            accentColor = P2_COLOR,
                            darkBg = P2_DARK,
                            catGroup = p2Cat,
                            formIndex = p2FormIdx,
                            isLocked = p2Locked,
                            isActiveSlot = activeSlot == SelectSlot.P2,
                            alignRight = true,
                            onActivateSlot = { activeSlot = SelectSlot.P2 },
                            onCycleForm = {
                                val count = p2Cat?.forms?.size ?: 1
                                if (count > 1) {
                                    p2FormIdx = (p2FormIdx + 1) % count
                                    p2Locked = false
                                }
                            },
                            onToggleLock = {
                                p2Locked = !p2Locked
                                if (p2Locked && !p1Locked) {
                                    activeSlot = SelectSlot.P1
                                }
                            },
                            modifier = Modifier.widthIn(max = 260.dp)
                        )
                    }
                }

                // B. KHU CHỌN NHỎ GỌN (< 50% MÀN HÌNH NGANG) ĐẶT Ở GIỮA PHÍA DƯỚI
                if (phase == DuelSelectPhase.SELECTING) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        // Nút FIGHT bùng cháy khi 2 bên đã sẵn sàng
                        val bothReady = p1Cat != null && p2Cat != null
                        if (bothReady) {
                            val bothLocked = p1Locked && p2Locked
                            TbcComicActionButton(
                                label = if (bothLocked) "⚡ FIGHT! (VA CHẠM NGAY) ⚡" else "⚔ CHỐT & VÀO TRẬN 1V1",
                                onClick = {
                                    p1Locked = true
                                    p2Locked = true
                                    triggerClashSequence()
                                },
                                topColor = if (bothLocked) Color(0xFFFF5252) else TbcPalette.GoldTop,
                                botColor = if (bothLocked) Color(0xFFB71C1C) else TbcPalette.OrangeHot,
                                fontSize = 12.sp,
                                cornerRadius = 10.dp,
                                horizontalPadding = 16.dp,
                                modifier = Modifier.height(34.dp)
                            )
                        }

                        // Hộp chọn chiếm tối đa 47% chiều rộng màn hình ngang để 2 mèo 2 bên luôn lộ rõ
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
                            onSelectRarity = { selectedRarity = it },
                            onToggleSearch = { searchVisible = !searchVisible },
                            onSearchQueryChange = { searchQuery = it },
                            onOpenFilterDialog = { filterDialogOpen = true },
                            onResetFilter = {
                                searchQuery = ""
                                selectedTraits = emptySet()
                                selectedAbilities = emptySet()
                                selectedRarity = DuelRarityTab.ALL
                            },
                            onPickCat = { group ->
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
                                .fillMaxWidth(0.47f)
                                .height(if (searchVisible || searchQuery.isNotBlank()) 176.dp else 144.dp)
                        )
                    }
                }
            }
        }

        // 4. MÀN HÌNH MEME SIÊU BỰA "ĐANG TRONG QUÁ TRÌNH XÂY DỰNG..." SAU KHI VA CHẠM
        AnimatedVisibility(
            visible = phase == DuelSelectPhase.MEME_WIP,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(200))
        ) {
            MemeWipOverlayScreen(
                memeBitmap = memeBitmap,
                p1Name = p1Cat?.forms?.getOrNull(p1FormIdx)?.name ?: "Cat 1P",
                p2Name = p2Cat?.forms?.getOrNull(p2FormIdx)?.name ?: "Cat 2P",
                onPickAgain = {
                    p1Locked = false
                    p2Locked = false
                    phase = DuelSelectPhase.SELECTING
                },
                onBackToModes = onBack
            )
        }
    }

    // Hộp thoại bộ lọc Trait / Effect / Ability giống hệt bên Cat Army
    if (filterDialogOpen) {
        DuelCatFilterModalDialog(
            selectedTraits = selectedTraits,
            selectedAbilities = selectedAbilities,
            includeTalents = includeTalentsInFilter,
            matchAll = matchAllFilters,
            wikiIconLoader = wikiIconLoader,
            onToggleTrait = { key ->
                selectedTraits = if (key in selectedTraits) selectedTraits - key else selectedTraits + key
            },
            onToggleAbility = { key ->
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

/**
 * Nền đen với các dải ánh sáng / vệt năng lượng lao vút lên phía trước (giống rơi tự do tốc độ cao).
 */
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

        // Nền đen sâu + hào quang 2 phe trái (Cyan) - phải (Crimson)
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

        // Các dải năng lượng lao từ đáy lên đỉnh màn hình (tạo cảm giác đang rơi xuống vực sâu)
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

        // Sàn năng lượng phát sáng dưới chân 2 đấu sĩ
        val groundY = h * 0.64f
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    P1_COLOR.copy(alpha = 0.7f),
                    Color(0xFFFFE75A),
                    P2_COLOR.copy(alpha = 0.7f),
                    Color.Transparent
                )
            ),
            start = Offset(w * 0.04f, groundY),
            end = Offset(w * 0.96f, groundY),
            strokeWidth = 2.5.dp.toPx()
        )
    }
}

/**
 * Sân khấu vẽ hoạt ảnh 1P (trái -> quay phải) & 2P (phải -> quay trái) + hiệu ứng va chạm sặc sỡ.
 */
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
        val groundY = h * 0.635f

        // Vị trí đứng chuẩn: P1 ở bên trái (19% màn hình), P2 ở bên phải (81% màn hình)
        val p1StandX = w * 0.19f
        val p2StandX = w * 0.81f
        val p1StartOffX = -w * 0.18f
        val p2StartOffX = w * 1.18f

        val centerX = w * 0.50f
        val p1ClashX = centerX - w * 0.045f
        val p2ClashX = centerX + w * 0.045f

        val p1X = when (phase) {
            DuelSelectPhase.SELECTING -> p1StartOffX + (p1StandX - p1StartOffX) * p1SlideProgress
            else -> p1StandX + (p1ClashX - p1StandX) * clashCharge
        }
        val p2X = when (phase) {
            DuelSelectPhase.SELECTING -> p2StartOffX + (p2StandX - p2StartOffX) * p2SlideProgress
            else -> p2StandX + (p2ClashX - p2StandX) * clashCharge
        }

        // Bục hào quang dưới chân P1 và P2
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

        // Vẽ P1 (Mèo gốc hướng sang trái -> flipHorizontal = true để quay mặt sang phải đối diện P2)
        if (p1Bundle != null) {
            val animType = when {
                phase != DuelSelectPhase.SELECTING && clashCharge >= 0.72f -> AnimType.ATTACK
                phase != DuelSelectPhase.SELECTING || p1IsWalkingIn -> AnimType.WALK
                else -> AnimType.IDLE
            }
            val anim = p1Bundle.animations[animType]
                ?: p1Bundle.animations[AnimType.IDLE]
                ?: p1Bundle.animations[AnimType.WALK]
            val bounds = UnitAnimRenderer.measureAnimBounds(p1Bundle, anim)
            val bw = bounds.width().coerceAtLeast(36f)
            val bh = bounds.height().coerceAtLeast(36f)
            val scale = min((w * 0.25f) / bw, (h * 0.40f) / bh)
                .coerceIn(0.32f * density, 1.45f * density)

            val total = (anim?.totalFrames ?: 1).coerceAtLeast(1)
            val frame = if (animType == AnimType.ATTACK) {
                ((clashBurst * total * 1.4f) % total)
            } else {
                (clockFrames % total)
            }

            // Khi flipHorizontal = true, gốc X cần cộng bounds.centerX() * scale để thân mèo nằm đúng tâm p1X
            val originX = p1X + bounds.centerX() * scale
            val originY = groundY - bounds.bottom * scale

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

        // Vẽ P2 (Mèo gốc hướng sang trái -> flipHorizontal = false để quay mặt sang trái đối diện P1)
        if (p2Bundle != null) {
            val animType = when {
                phase != DuelSelectPhase.SELECTING && clashCharge >= 0.72f -> AnimType.ATTACK
                phase != DuelSelectPhase.SELECTING || p2IsWalkingIn -> AnimType.WALK
                else -> AnimType.IDLE
            }
            val anim = p2Bundle.animations[animType]
                ?: p2Bundle.animations[AnimType.IDLE]
                ?: p2Bundle.animations[AnimType.WALK]
            val bounds = UnitAnimRenderer.measureAnimBounds(p2Bundle, anim)
            val bw = bounds.width().coerceAtLeast(36f)
            val bh = bounds.height().coerceAtLeast(36f)
            val scale = min((w * 0.25f) / bw, (h * 0.40f) / bh)
                .coerceIn(0.32f * density, 1.45f * density)

            val total = (anim?.totalFrames ?: 1).coerceAtLeast(1)
            val frame = if (animType == AnimType.ATTACK) {
                ((clashBurst * total * 1.4f) % total)
            } else {
                ((clockFrames + 7f) % total)
            }

            val originX = p2X - bounds.centerX() * scale
            val originY = groundY - bounds.bottom * scale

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

        // Hiệu ứng va chạm bùng nổ sặc sỡ khi 2 mèo lao vào nhau
        if (phase == DuelSelectPhase.CLASHING && clashBurst > 0.01f) {
            val impactY = groundY - h * 0.14f
            val t = clashBurst.coerceIn(0f, 1f)
            val fade = (1f - t * 0.85f).coerceIn(0f, 1f)

            // Chớp sáng toàn màn hình ở khoảnh khắc chạm trán
            if (t < 0.22f) {
                val flashAlpha = ((0.22f - t) / 0.22f) * 0.65f
                drawRect(Color.White.copy(alpha = flashAlpha))
            }

            // 3 vòng sóng xung kích đa sắc (Vàng -> Cyan -> Đỏ hồng)
            val ringColors = listOf(Color(0xFFFFEA00), Color(0xFF00E5FF), Color(0xFFFF1744))
            ringColors.forEachIndexed { idx, col ->
                val ringRadius = (40.dp.toPx() + t * w * (0.42f + idx * 0.12f))
                drawCircle(
                    color = col.copy(alpha = fade * 0.85f),
                    radius = ringRadius,
                    center = Offset(centerX, impactY),
                    style = Stroke(width = (10f - idx * 2.5f).dp.toPx() * fade.coerceAtLeast(0.2f))
                )
            }

            // 24 tia năng lượng & mảnh vỡ sặc sỡ bắn tung tóe 360 độ
            val rayColors = listOf(
                Color(0xFFFFEA00),
                Color(0xFF00E5FF),
                Color(0xFFFF3D57),
                Color(0xFF76FF03),
                Color(0xFFE040FB),
                Color.White
            )
            val rayCount = 24
            for (i in 0 until rayCount) {
                val angle = (i * (360.0 / rayCount) + t * 25.0) * (PI / 180.0)
                val innerR = 16.dp.toPx() + t * w * 0.12f
                val outerR = innerR + (65.dp.toPx() + (i % 4) * 28.dp.toPx()) * (0.4f + t * 0.9f)
                val pStart = Offset(
                    x = centerX + (cos(angle) * innerR).toFloat(),
                    y = impactY + (sin(angle) * innerR).toFloat()
                )
                val pEnd = Offset(
                    x = centerX + (cos(angle) * outerR).toFloat(),
                    y = impactY + (sin(angle) * outerR).toFloat()
                )
                drawLine(
                    color = rayColors[i % rayColors.size].copy(alpha = fade),
                    start = pStart,
                    end = pEnd,
                    strokeWidth = (4.5f + (i % 3) * 2f).dp.toPx() * fade.coerceAtLeast(0.25f),
                    cap = StrokeCap.Round
                )
            }

            // Lõi cầu năng lượng rực sáng tại điểm va chạm
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = fade),
                        Color(0xFFFFD600).copy(alpha = fade * 0.85f),
                        Color(0xFFFF1744).copy(alpha = fade * 0.45f),
                        Color.Transparent
                    ),
                    center = Offset(centerX, impactY),
                    radius = 95.dp.toPx() * (0.6f + t * 0.6f)
                ),
                radius = 95.dp.toPx() * (0.6f + t * 0.6f),
                center = Offset(centerX, impactY)
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFighterPedestal(
    cx: Float,
    cy: Float,
    accent: Color,
    isActive: Boolean
) {
    val rx = 68.dp.toPx()
    val ry = 14.dp.toPx()
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                accent.copy(alpha = if (isActive) 0.55f else 0.25f),
                accent.copy(alpha = 0.08f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = rx
        ),
        topLeft = Offset(cx - rx, cy - ry),
        size = Size(rx * 2f, ry * 2f)
    )
    drawOval(
        color = accent.copy(alpha = if (isActive) 0.9f else 0.4f),
        topLeft = Offset(cx - rx * 0.72f, cy - ry * 0.55f),
        size = Size(rx * 1.44f, ry * 1.1f),
        style = Stroke(width = if (isActive) 2.5.dp.toPx() else 1.4.dp.toPx())
    )
}

@Composable
private fun DuelSelectTopBar(
    activeSlot: SelectSlot,
    isMuted: Boolean,
    onSelectSlot: (SelectSlot) -> Unit,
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
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TbcComicActionButton(
                label = "◀ QUAY LẠI",
                onClick = onBack,
                topColor = TbcPalette.CreamTop,
                botColor = TbcPalette.CreamBot,
                textColor = TbcPalette.Ink,
                fontSize = 10.5.sp,
                cornerRadius = 8.dp,
                horizontalPadding = 9.dp,
                modifier = Modifier.height(30.dp)
            )

            // Nút chuyển nhanh đang chọn cho 1P hay 2P
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xCC111622))
                    .border(1.5.dp, Color(0x55FFFFFF), RoundedCornerShape(8.dp))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SlotSwitchChip(
                    label = "CHỌN 1P",
                    selected = activeSlot == SelectSlot.P1,
                    accent = P1_COLOR,
                    onClick = { onSelectSlot(SelectSlot.P1) }
                )
                SlotSwitchChip(
                    label = "CHỌN 2P",
                    selected = activeSlot == SelectSlot.P2,
                    accent = P2_COLOR,
                    onClick = { onSelectSlot(SelectSlot.P2) }
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TbcComicActionButton(
                label = if (isMuted) "🔇" else "🔊",
                onClick = onToggleMute,
                topColor = if (isMuted) Color(0xFFB0BEC5) else Color(0xFF81D4FA),
                botColor = if (isMuted) Color(0xFF546E7A) else Color(0xFF0288D1),
                fontSize = 11.sp,
                cornerRadius = 8.dp,
                horizontalPadding = 8.dp,
                modifier = Modifier.height(30.dp)
            )
            TbcComicActionButton(
                label = "SẢNH",
                onClick = onHome,
                topColor = Color(0xFFFF8A65),
                botColor = Color(0xFFD84315),
                fontSize = 10.5.sp,
                cornerRadius = 8.dp,
                horizontalPadding = 9.dp,
                modifier = Modifier.height(30.dp)
            )
        }
    }
}

@Composable
private fun SlotSwitchChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(24.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) accent else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF071018) else Color.White.copy(alpha = 0.78f),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Black
        )
    }
}

@Composable
private fun FighterBannerCard(
    slotLabel: String,
    accentColor: Color,
    darkBg: Color,
    catGroup: CatGroup?,
    formIndex: Int,
    isLocked: Boolean,
    isActiveSlot: Boolean,
    alignRight: Boolean,
    onActivateSlot: () -> Unit,
    onCycleForm: () -> Unit,
    onToggleLock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val form = catGroup?.forms?.getOrNull(formIndex) ?: catGroup?.forms?.firstOrNull()
    val formTag = when (formIndex) {
        0 -> "Normal"
        1 -> "Evolved"
        2 -> "True"
        3 -> "Ultra"
        else -> "Form ${formIndex + 1}"
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.horizontalGradient(
                    colors = if (alignRight) listOf(Color(0xAA0C101A), darkBg.copy(alpha = 0.92f))
                    else listOf(darkBg.copy(alpha = 0.92f), Color(0xAA0C101A))
                )
            )
            .border(
                width = if (isActiveSlot) 2.2.dp else 1.2.dp,
                color = if (isActiveSlot) accentColor else accentColor.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onActivateSlot)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalAlignment = if (alignRight) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(accentColor)
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = slotLabel,
                    color = Color(0xFF061018),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black
                )
            }

            SolosDuelOutlinedText(
                text = form?.name ?: "Chưa chọn",
                fontSize = 13.5.sp,
                fillColor = if (isLocked) TbcPalette.GoldTop else Color.White,
                strokeWidthDp = 2.6.dp,
                textAlign = if (alignRight) TextAlign.End else TextAlign.Start
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if ((catGroup?.forms?.size ?: 0) > 1) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0x55FFFFFF))
                        .clickable(onClick = onCycleForm)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "↻ $formTag",
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (isLocked) Color(0xFF00E676) else Color(0xFFFFB703))
                    .clickable(onClick = onToggleLock)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (isLocked) "✓ ĐÃ CHỐT" else "CHỐT $slotLabel",
                    color = Color(0xFF0A120D),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

/**
 * Hộp chọn nhân vật gọn (< 50% bề ngang màn hình), đầy đủ Search + Rarity + Lọc Trait/Effect
 * giống Cat Army và lưới 2 hàng trượt ngang.
 */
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
        // Hàng 1: Rarity tabs + nút Search + nút Lọc Trait/Eff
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

            // Nút Search
            Box(
                modifier = Modifier
                    .height(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (searchVisible || searchQuery.isNotBlank()) TbcPalette.GoldTop else Color(0xFF2A3246))
                    .clickable(onClick = onToggleSearch)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "🔍",
                    fontSize = 10.sp
                )
            }

            // Nút Bộ lọc Trait / Effect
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

        // Thanh nhập Search (trượt mở khi bấm 🔍)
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
                            .clickable { onSearchQueryChange("") }
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("×", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        // Lưới 2 hàng trượt ngang (LazyHorizontalGrid fixed 2 rows)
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

/**
 * Màn hình hiện tấm Meme "Đang trong quá trình xây dựng..." ngay sau cú va chạm của 1P & 2P.
 */
@Composable
private fun MemeWipOverlayScreen(
    memeBitmap: ImageBitmap?,
    p1Name: String,
    p2Name: String,
    onPickAgain: () -> Unit,
    onBackToModes: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEA080A10))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .clip(RoundedCornerShape(16.dp))
                .background(TbcPalette.WoodDark)
                .border(3.dp, TbcPalette.GoldMid, RoundedCornerShape(16.dp))
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SolosDuelOutlinedText(
                text = "$p1Name  ⚡ VS ⚡  $p2Name",
                fontSize = 13.sp,
                fillColor = TbcPalette.GoldTop,
                strokeWidthDp = 2.6.dp
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF141822))
                    .border(2.dp, TbcPalette.Ink, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (memeBitmap != null) {
                    Image(
                        bitmap = memeBitmap,
                        contentDescription = "Đang trong quá trình xây dựng",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Khung meme dự phòng cực bựa nếu chưa copy ảnh meme_wip.png vào assets/battle/
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "🚧 🐱 🔨",
                            fontSize = 36.sp
                        )
                        SolosDuelOutlinedText(
                            text = "ĐANG TRONG QUÁ TRÌNH XÂY DỰNG...",
                            fontSize = 18.sp,
                            fillColor = TbcPalette.GoldTop,
                            strokeWidthDp = 3.2.dp
                        )
                        Text(
                            text = "Đặt ảnh meme của bạn vào:\napp/src/main/assets/battle/meme_wip.png (hoặc .jpg)",
                            color = TbcPalette.CreamTop,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TbcComicActionButton(
                    label = "↻ CHỌN LẠI KÈO KHÁC",
                    onClick = onPickAgain,
                    topColor = TbcPalette.GoldTop,
                    botColor = TbcPalette.GoldBot,
                    fontSize = 12.sp,
                    modifier = Modifier.height(36.dp)
                )
                TbcComicActionButton(
                    label = "VỀ MENU SOLOS",
                    onClick = onBackToModes,
                    topColor = TbcPalette.CreamTop,
                    botColor = TbcPalette.CreamBot,
                    textColor = TbcPalette.Ink,
                    fontSize = 12.sp,
                    modifier = Modifier.height(36.dp)
                )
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
    outlineColor: Color = Color(0xFF140A04),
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
