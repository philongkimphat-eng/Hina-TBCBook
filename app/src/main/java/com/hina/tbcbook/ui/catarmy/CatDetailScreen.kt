package com.hina.tbcbook.ui.catarmy

import android.graphics.Paint
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import com.hina.tbcbook.core.stats.CatCombo
import com.hina.tbcbook.core.stats.CatComboScheme
import com.hina.tbcbook.core.stats.CatForm
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.core.stats.CatStatContext
import com.hina.tbcbook.core.stats.ComboAggregate
import com.hina.tbcbook.core.stats.ComputedCatStats
import com.hina.tbcbook.core.stats.ComputedCcEffect
import com.hina.tbcbook.core.stats.EffectCalculator
import com.hina.tbcbook.core.stats.EffectKind
import com.hina.tbcbook.core.stats.EffectToggleState
import com.hina.tbcbook.core.stats.EffectiveStatResult
import com.hina.tbcbook.core.stats.EquippedOrb
import com.hina.tbcbook.core.stats.ExplosionMode
import com.hina.tbcbook.core.stats.OrbCategory
import com.hina.tbcbook.core.stats.OrbRank
import com.hina.tbcbook.core.stats.OrbType
import com.hina.tbcbook.core.stats.StatCalculator
import com.hina.tbcbook.core.stats.TalentOrbScheme
import com.hina.tbcbook.core.stats.UnitEffectProfile
import com.hina.tbcbook.ui.common.TbcAbilityIconBadge
import com.hina.tbcbook.ui.common.TbcComicActionButton
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.common.TbcTopSubScreenBar
import com.hina.tbcbook.ui.common.TbcTraitIconBadge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.min

private enum class CatDetailTab(val label: String) {
    BASIC_INFO("Basic Info"),
    EFFECT_LEVEL("Effect & Lv"),
    ORB_COMBO("Orb & Combo")
}

private data class AbilityDisplayRow(
    val iconKey: AbilityIconKey,
    val description: String,
    val isTalent: Boolean = false,
    val traitIconKey: TraitIconKey? = null,
    val talentId: Int? = null
)

private fun formStageLabel(formIndex: Int): String = when (formIndex) {
    0 -> "Normal"
    1 -> "Evolved"
    2 -> "True"
    3 -> "Ultra"
    else -> "Form ${formIndex + 1}"
}

private fun fmtNum(v: Long): String = String.format(Locale.US, "%,d", v)
private fun fmtNum(v: Int): String = String.format(Locale.US, "%,d", v)
private fun fmtMult(v: Double): String = String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')

private fun animSortRank(type: AnimType): Int {
    val c = type.code.lowercase(Locale.US)
    val l = type.label.lowercase(Locale.US)
    return when {
        c.endsWith("01") || "idle" in l -> 0
        c.endsWith("00") || "walk" in l -> 1
        c.endsWith("02") || "attack" in l || "atk" in l -> 2
        c.endsWith("03") || "kb" in l || "knock" in l -> 3
        else -> 10
    }
}

private fun isCoreCatAnim(type: AnimType): Boolean = animSortRank(type) <= 3

private fun animShortButtonLabel(type: AnimType): String {
    val c = type.code.lowercase(Locale.US)
    val l = type.label.lowercase(Locale.US)
    return when {
        c.endsWith("01") || "idle" in l -> "Idle"
        c.endsWith("00") || "walk" in l -> "Walk"
        c.endsWith("02") || "attack" in l || "atk" in l -> "Attack"
        c.endsWith("03") || "kb" in l || "knock" in l -> "KB"
        else -> type.label
    }
}

private fun talentIdToTargetTrait(talentId: Int): TraitIconKey? = when (talentId) {
    33 -> TraitIconKey.RED
    34 -> TraitIconKey.FLOATING
    35 -> TraitIconKey.BLACK
    36 -> TraitIconKey.METAL
    37 -> TraitIconKey.ANGEL
    38 -> TraitIconKey.ALIEN
    39 -> TraitIconKey.ZOMBIE
    40 -> TraitIconKey.RELIC
    41 -> TraitIconKey.TRAITLESS
    57 -> TraitIconKey.AKU
    else -> null
}

private fun effectKindToAbilityIcon(kind: EffectKind): AbilityIconKey = when (kind) {
    EffectKind.STRONG_AGAINST -> AbilityIconKey.STRONG_AGAINST
    EffectKind.MASSIVE_DAMAGE -> AbilityIconKey.MASSIVE_DAMAGE
    EffectKind.INSANE_DAMAGE -> AbilityIconKey.INSANE_DAMAGE
    EffectKind.RESISTANT -> AbilityIconKey.RESISTANT
    EffectKind.INSANELY_TOUGH -> AbilityIconKey.INSANELY_TOUGH
    EffectKind.BEHEMOTH_SLAYER -> AbilityIconKey.BEHEMOTH_SLAYER
    EffectKind.SAGE_SLAYER -> AbilityIconKey.SAGE_SLAYER
    EffectKind.COLOSSUS_SLAYER -> AbilityIconKey.COLOSSUS_SLAYER
    EffectKind.WITCH_KILLER -> AbilityIconKey.WITCH_KILLER
    EffectKind.EVA_ANGEL_KILLER -> AbilityIconKey.EVA_ANGEL_KILLER
    EffectKind.KAIJIN_SLAYER -> AbilityIconKey.SUPERVILLAIN_SLAYER
    EffectKind.BASE_DESTROYER -> AbilityIconKey.BASE_DESTROYER
    EffectKind.STRENGTHEN -> AbilityIconKey.STRENGTHEN
    EffectKind.CRITICAL -> AbilityIconKey.CRITICAL
    EffectKind.SAVAGE_BLOW -> AbilityIconKey.SAVAGE_BLOW
    EffectKind.WAVE -> AbilityIconKey.WAVE
    EffectKind.MINI_WAVE -> AbilityIconKey.MINI_WAVE
    EffectKind.SURGE -> AbilityIconKey.SURGE
    EffectKind.MINI_SURGE -> AbilityIconKey.MINI_SURGE
    EffectKind.EXPLOSION -> AbilityIconKey.EXPLOSION
    EffectKind.BERSERKER_ORB, EffectKind.ATTACK_UP_ORB -> AbilityIconKey.ATTACK_UP
    EffectKind.DEFENSE_UP_ORB -> AbilityIconKey.DEFENSE_UP
}

@Composable
private fun TalentIconBadge(
    talentId: Int,
    fallbackAbility: AbilityIconKey,
    wikiIconLoader: WikiIconLoader?,
    size: Dp = 22.dp
) {
    val targetTrait = talentIdToTargetTrait(talentId)
    if (targetTrait != null) {
        TbcTraitIconBadge(trait = targetTrait, wikiIconLoader = wikiIconLoader, size = size)
        return
    }
    val directBmp = remember(talentId, wikiIconLoader) { wikiIconLoader?.getTalentIconById(talentId) }
    if (directBmp != null) {
        Image(
            bitmap = directBmp,
            contentDescription = StatCalculator.talentDisplayName(talentId),
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(size)
        )
        return
    }
    TbcAbilityIconBadge(ability = fallbackAbility, wikiIconLoader = wikiIconLoader, size = size)
}

private fun buildAbilityDisplayRows(
    catForm: CatForm,
    talentLevels: Map<Int, Int>,
    effective: EffectiveStatResult,
    ccEffects: List<ComputedCcEffect>,
    useAverageProc: Boolean
): List<AbilityDisplayRow> {
    val rows = mutableListOf<AbilityDisplayRow>()

    val fs = catForm.hits.joinToString("/") { "${it.hitFrame}f" }
    rows.add(
        AbilityDisplayRow(
            iconKey = if (catForm.isAreaAttack) AbilityIconKey.AREA_ATTACK else AbilityIconKey.SINGLE_TARGET,
            description = (if (catForm.isAreaAttack) "Tấn công diện rộng" else "Đánh đơn mục tiêu") +
                " • Foreswing $fs • Backswing ${catForm.backswingFrames}f"
        )
    )

    val ldHit = catForm.hits.firstOrNull { it.ldStart != null && it.ldWidth != null }
    val ldRangeText = if (ldHit != null) {
        val s = ldHit.ldStart!!
        val e = s + ldHit.ldWidth!!
        " [${minOf(s, e)}..${maxOf(s, e)}]"
    } else ""

    if (catForm.isOmniStrike) {
        rows.add(
            AbilityDisplayRow(
                iconKey = AbilityIconKey.OMNI_STRIKE,
                description = "Đánh xuyên tâm (Omni Strike)$ldRangeText"
            )
        )
    } else if (catForm.isLongDistance) {
        rows.add(
            AbilityDisplayRow(
                iconKey = AbilityIconKey.LONG_DISTANCE,
                description = "Tầm đánh xa (Long Distance)$ldRangeText"
            )
        )
    }

    if (effective.hits.size > 1) {
        val hitNums = effective.hits.joinToString(" + ") { h ->
            fmtNum(if (useAverageProc) h.averageDamage else h.maxDamage)
        }
        rows.add(
            AbilityDisplayRow(
                iconKey = AbilityIconKey.MULTI_HIT,
                description = "Đánh ${effective.hits.size} nhịp: $hitNums"
            )
        )
    }

    val ccByName = ccEffects.associateBy { it.name.lowercase(Locale.US) }
    if (catForm.rawAbilities.isNotBlank()) {
        for (token in catForm.rawAbilities.split('|')) {
            val trimmed = token.trim()
            if (trimmed.isEmpty()) continue
            val sep = trimmed.indexOfFirst { it == '@' || it == '&' }
            val id = (if (sep < 0) trimmed else trimmed.substring(0, sep)).toIntOrNull() ?: continue
            val p = if (sep < 0) emptyList() else trimmed.substring(sep + 1).split('!').mapNotNull { it.toIntOrNull() }
            fun at(i: Int) = p.getOrElse(i) { 0 }

            val row = when (id) {
                1 -> AbilityDisplayRow(
                    AbilityIconKey.STRENGTHEN,
                    "Tăng +${at(1)}% sát thương khi máu ≤ ${at(0)}%"
                )
                2 -> AbilityDisplayRow(
                    AbilityIconKey.SURVIVE,
                    "${at(0)}% tỉ lệ sống sót với 1 HP sau đòn chí tử"
                )
                3 -> AbilityDisplayRow(
                    AbilityIconKey.BASE_DESTROYER,
                    "Gây nhân 4 lần sát thương lên thành địch"
                )
                4 -> AbilityDisplayRow(
                    AbilityIconKey.CRITICAL,
                    "${at(0)}% tỉ lệ chí mạng (nhân 2 sát thương, xuyên Metal)"
                )
                5 -> AbilityDisplayRow(
                    AbilityIconKey.ZOMBIE_KILLER,
                    "Kết liễu Zombie (ngăn không cho hồi sinh)"
                )
                6 -> AbilityDisplayRow(
                    AbilityIconKey.SOULSTRIKE,
                    "Tấn công được xác Zombie đang nằm trên sân"
                )
                7 -> AbilityDisplayRow(
                    AbilityIconKey.BARRIER_BREAKER,
                    "${at(0)}% tỉ lệ phá vỡ Barrier của địch"
                )
                8 -> AbilityDisplayRow(
                    AbilityIconKey.SHIELD_PIERCE,
                    "${at(0)}% tỉ lệ xuyên phá Aku Shield"
                )
                9 -> {
                    val mult = fmtMult(1.0 + at(1) / 100.0)
                    AbilityDisplayRow(
                        AbilityIconKey.SAVAGE_BLOW,
                        "${at(0)}% tỉ lệ gây nhân $mult lần sát thương (+${at(1)}%)"
                    )
                }
                10 -> AbilityDisplayRow(
                    AbilityIconKey.EXTRA_MONEY,
                    "Nhận nhân 2 lần tiền khi hạ gục địch"
                )
                11 -> AbilityDisplayRow(
                    AbilityIconKey.METAL_TRAIT_ABILITY,
                    "Cơ thể Metal: nhận tối đa 1 sát thương mỗi đòn (trừ Crit)"
                )
                12 -> AbilityDisplayRow(
                    AbilityIconKey.MINI_WAVE,
                    "${at(0)}% tỉ lệ tạo Mini-Wave Lv.${at(1)} (gây 20% sát thương)"
                )
                13 -> AbilityDisplayRow(
                    AbilityIconKey.WAVE,
                    "${at(0)}% tỉ lệ tạo sóng Wave Lv.${at(1)} (100% sát thương)"
                )
                14 -> AbilityDisplayRow(
                    AbilityIconKey.MINI_SURGE,
                    "${at(0)}% tỉ lệ tạo Mini-Surge Lv.${at(3)} tại [${at(1)}..${at(2)}]"
                )
                15 -> AbilityDisplayRow(
                    AbilityIconKey.SURGE,
                    "${at(0)}% tỉ lệ tạo Surge Lv.${at(3)} tại [${at(1)}..${at(2)}]"
                )
                16 -> AbilityDisplayRow(
                    AbilityIconKey.WAVE_BLOCKER,
                    "Chặn hoàn toàn sóng Wave của địch"
                )
                17 -> AbilityDisplayRow(
                    AbilityIconKey.COLOSSUS_SLAYER,
                    "Khắc chế Colossus (x1.6 sát thương, nhận 0.7x sát thương)"
                )
                18 -> AbilityDisplayRow(
                    AbilityIconKey.BEHEMOTH_SLAYER,
                    "Khắc chế Behemoth (x2.5 DMG, chịu 0.6x, né ${at(0)}% / ${StatCalculator.formatSec(at(1))})"
                )
                19 -> AbilityDisplayRow(
                    AbilityIconKey.WITCH_KILLER,
                    "Khắc chế Witch (x5 sát thương, nhận 0.1x sát thương)"
                )
                20 -> AbilityDisplayRow(
                    AbilityIconKey.EVA_ANGEL_KILLER,
                    "Khắc chế EVA Angel (x5 sát thương, nhận 0.2x sát thương)"
                )
                21 -> {
                    val cc = ccByName["weaken"]
                    val trStr = cc?.let { " • Treasure: ${StatCalculator.formatSec(it.treasureFrames)}" }.orEmpty()
                    AbilityDisplayRow(
                        AbilityIconKey.WEAKEN,
                        "${at(0)}% tỉ lệ giảm ATK địch xuống ${at(1)}% trong ${StatCalculator.formatSec(at(2))}$trStr"
                    )
                }
                22 -> {
                    val cc = ccByName["freeze"]
                    val trStr = cc?.let { " • Treasure: ${StatCalculator.formatSec(it.treasureFrames)}" }.orEmpty()
                    AbilityDisplayRow(
                        AbilityIconKey.FREEZE,
                        "${at(0)}% tỉ lệ đóng băng trong ${StatCalculator.formatSec(at(1))}$trStr"
                    )
                }
                23 -> {
                    val cc = ccByName["slow"]
                    val trStr = cc?.let { " • Treasure: ${StatCalculator.formatSec(it.treasureFrames)}" }.orEmpty()
                    AbilityDisplayRow(
                        AbilityIconKey.SLOW,
                        "${at(0)}% tỉ lệ làm chậm trong ${StatCalculator.formatSec(at(1))}$trStr"
                    )
                }
                24 -> AbilityDisplayRow(
                    AbilityIconKey.ATTACKS_ONLY,
                    "Chỉ tấn công các hệ mục tiêu"
                )
                25 -> AbilityDisplayRow(
                    AbilityIconKey.STRONG_AGAINST,
                    "Mạnh trước hệ mục tiêu (x1.5–1.8 DMG, chịu 0.5–0.4x)"
                )
                26 -> AbilityDisplayRow(
                    AbilityIconKey.RESISTANT,
                    "Chống chịu tốt trước hệ mục tiêu (chịu 1/4 – 1/5 sát thương)"
                )
                27 -> AbilityDisplayRow(
                    AbilityIconKey.INSANELY_TOUGH,
                    "Siêu chống chịu trước hệ mục tiêu (chịu 1/6 – 1/7 sát thương)"
                )
                28 -> AbilityDisplayRow(
                    AbilityIconKey.MASSIVE_DAMAGE,
                    "Gây sát thương lớn lên hệ mục tiêu (x3 – x4 DMG)"
                )
                29 -> AbilityDisplayRow(
                    AbilityIconKey.INSANE_DAMAGE,
                    "Gây sát thương cực đại lên hệ mục tiêu (x5 – x6 DMG)"
                )
                30 -> AbilityDisplayRow(
                    AbilityIconKey.KNOCKBACK,
                    "${at(0)}% tỉ lệ đẩy lùi hệ mục tiêu"
                )
                31 -> AbilityDisplayRow(
                    AbilityIconKey.WARP,
                    "${at(0)}% tỉ lệ dịch chuyển địch trong ${StatCalculator.formatSec(at(1))}"
                )
                32 -> AbilityDisplayRow(
                    AbilityIconKey.DODGE,
                    "${at(0)}% tỉ lệ né đòn trong ${StatCalculator.formatSec(at(1))}"
                )
                33 -> AbilityDisplayRow(
                    AbilityIconKey.CURSE,
                    "${at(0)}% tỉ lệ nguyền rủa vô hiệu hóa hiệu ứng trong ${StatCalculator.formatSec(at(1))}"
                )
                40 -> AbilityDisplayRow(
                    AbilityIconKey.COUNTER_SURGE,
                    "Phản ngược sóng Surge từ địch"
                )
                41 -> AbilityDisplayRow(
                    AbilityIconKey.DEATH_SURGE,
                    "${at(0)}% tỉ lệ tạo Surge Lv.${at(3)} khi bị hạ gục"
                )
                42 -> AbilityDisplayRow(
                    AbilityIconKey.SAGE_SLAYER,
                    "Khắc chế Sage (x1.2 DMG, chịu 0.5x, giảm 70% khống chế)"
                )
                43 -> AbilityDisplayRow(
                    AbilityIconKey.CONJURE,
                    "Triệu hồi linh hồn hỗ trợ (Spirit #${at(0)})"
                )
                44 -> AbilityDisplayRow(
                    AbilityIconKey.CRITICAL,
                    "Metal Killer: trừ ${at(0)}% HP hiện tại của địch Metal"
                )
                45 -> AbilityDisplayRow(
                    AbilityIconKey.EXPLOSION,
                    "${at(0)}% tỉ lệ tạo vụ nổ tại khoảng cách ${at(1)}"
                )
                else -> null
            }
            if (row != null) rows.add(row)
        }
    }

    val imm = catForm.immunityMask
    val immPairs = listOf(
        (1 shl 0) to (AbilityIconKey.IMMUNE_WEAKEN to "Miễn nhiễm giảm sát thương (Weaken)"),
        (1 shl 1) to (AbilityIconKey.IMMUNE_FREEZE to "Miễn nhiễm đóng băng (Freeze)"),
        (1 shl 2) to (AbilityIconKey.IMMUNE_SLOW to "Miễn nhiễm làm chậm (Slow)"),
        (1 shl 3) to (AbilityIconKey.IMMUNE_KNOCKBACK to "Miễn nhiễm đẩy lùi (Knockback)"),
        (1 shl 4) to (AbilityIconKey.IMMUNE_WAVE to "Miễn nhiễm sóng Wave"),
        (1 shl 5) to (AbilityIconKey.IMMUNE_WARP to "Miễn nhiễm dịch chuyển (Warp)"),
        (1 shl 6) to (AbilityIconKey.IMMUNE_CURSE to "Miễn nhiễm nguyền rủa (Curse)"),
        (1 shl 7) to (AbilityIconKey.IMMUNE_TOXIC to "Miễn nhiễm độc (Toxic)"),
        (1 shl 8) to (AbilityIconKey.IMMUNE_SURGE to "Miễn nhiễm Surge"),
        (1 shl 9) to (AbilityIconKey.IMMUNE_BOSS_WAVE to "Miễn nhiễm sóng Boss Shockwave"),
        (1 shl 10) to (AbilityIconKey.IMMUNE_EXPLOSION to "Miễn nhiễm vụ nổ (Explosion)")
    )
    for ((bit, pair) in immPairs) {
        if ((imm and bit) != 0) {
            rows.add(AbilityDisplayRow(iconKey = pair.first, description = pair.second))
        }
    }

    if (catForm.formIndex >= 2) {
        for (talent in catForm.talents) {
            val lv = talentLevels[talent.id] ?: 0
            if (lv <= 0) continue
            val tag = if (talent.isUltra) "[Ultra] " else ""
            val desc = tag + StatCalculator.describeTalentAtLevel(talent, lv, catForm)
            val targetTrait = talentIdToTargetTrait(talent.id)
            val fallbackIcon = TraitAbilityIconMapper.resolveSingleAbility(
                StatCalculator.talentDisplayName(talent.id)
            ) ?: AbilityIconKey.ATTACK_UP

            rows.add(
                AbilityDisplayRow(
                    iconKey = fallbackIcon,
                    description = desc,
                    isTalent = true,
                    traitIconKey = targetTrait,
                    talentId = talent.id
                )
            )
        }
    }

    return rows
}

@Composable
fun CatDetailScreen(
    catGroup: CatGroup,
    allCombos: List<CatCombo>,
    iconLoader: IconPackLoader?,
    wikiIconLoader: WikiIconLoader?,
    animLoader: AnimPackLoader?,
    currencyIcons: List<ImageBitmap>,
    isMuted: Boolean = false,
    onToggleMute: () -> Unit = {},
    hasPrev: Boolean,
    hasNext: Boolean,
    onPrevCat: () -> Unit,
    onNextCat: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    var formIndex by remember(catGroup.id) { mutableIntStateOf(0) }
    val safeFormIdx = formIndex.coerceIn(0, (catGroup.forms.size - 1).coerceAtLeast(0))
    val currentForm = catGroup.forms.getOrNull(safeFormIdx) ?: catGroup.forms.first()

    val maxTotalLevel = (currentForm.maxBaseLevel + currentForm.maxPlusLevel).coerceAtLeast(50)
    var level by remember(catGroup.id) {
        mutableIntStateOf(30.coerceAtMost(maxTotalLevel))
    }
    var chapterCostTier by remember(catGroup.id) { mutableIntStateOf(1) }
    var talentLevels by remember(catGroup.id) { mutableStateOf(emptyMap<Int, Int>()) }
    var equippedOrbs by remember(catGroup.id) { mutableStateOf(listOf<EquippedOrb?>(null, null)) }
    var activeComboIds by remember(catGroup.id) { mutableStateOf(emptySet<Int>()) }
    var effectToggle by remember(catGroup.id) { mutableStateOf(EffectToggleState()) }
    var useAverageProc by remember(catGroup.id) { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(CatDetailTab.BASIC_INFO) }

    val noSlot: Int? = null
    var editingOrbSlot by remember(catGroup.id) { mutableStateOf(noSlot) }

    val noBitmap: ImageBitmap? = null
    var formIcon by remember(catGroup.id, safeFormIdx, iconLoader) { mutableStateOf(noBitmap) }
    LaunchedEffect(catGroup.id, safeFormIdx, iconLoader) {
        formIcon = withContext(Dispatchers.IO) { iconLoader?.getCatIcon(catGroup.id, safeFormIdx) }
    }

    val noBundle: UnitAnimBundle? = null
    var animBundle by remember(catGroup.id, safeFormIdx, animLoader) { mutableStateOf(noBundle) }
    LaunchedEffect(catGroup.id, safeFormIdx, animLoader) {
        animBundle = withContext(Dispatchers.IO) { animLoader?.loadCatAnim(catGroup.id, safeFormIdx) }
    }

    var selectedAnimType by remember(catGroup.id, safeFormIdx) { mutableStateOf(AnimType.WALK) }

    val statCtx = remember(level, chapterCostTier, talentLevels) {
        CatStatContext(
            level = level.coerceIn(1, maxTotalLevel),
            chapterCostTier = chapterCostTier,
            talentLevels = talentLevels
        )
    }

    val activeCombos = remember(allCombos, activeComboIds) {
        if (activeComboIds.isEmpty()) emptyList()
        else allCombos.filter { it.id in activeComboIds }
    }
    val comboAgg = remember(activeCombos, catGroup.id) {
        CatComboScheme.aggregateForUnit(activeCombos, targetCatId = catGroup.id)
    }

    val coreFlags = remember(currentForm, statCtx) {
        EffectCalculator.detectCoreEffectFlags(currentForm, statCtx)
    }

    val activeOrbsList = remember(equippedOrbs, currentForm.orbCount) {
        equippedOrbs.take(currentForm.orbCount.coerceAtLeast(0)).filterNotNull()
    }
    val orbAgg = remember(activeOrbsList, safeFormIdx, currentForm.orbCount, coreFlags) {
        TalentOrbScheme.aggregate(
            orbs = activeOrbsList,
            formIndex = safeFormIdx,
            maxSlots = currentForm.orbCount,
            hasStrongAgainst = coreFlags.first,
            hasMassiveDamage = coreFlags.second,
            hasResistant = coreFlags.third
        )
    }

    val computedStats = remember(currentForm, statCtx, comboAgg, orbAgg) {
        StatCalculator.computeCat(currentForm, statCtx, comboAgg, orbAgg)
    }

    val effectProfile = remember(currentForm, statCtx, computedStats, comboAgg, orbAgg) {
        EffectCalculator.extractCatProfile(currentForm, statCtx, computedStats, comboAgg, orbAgg)
    }

    LaunchedEffect(catGroup.id, safeFormIdx) {
        effectToggle = effectToggle.copy(
            useFruitTreasure = effectProfile.defaultUseFruitTreasure,
            enabledEffects = effectToggle.enabledEffects.intersect(effectProfile.availableEffects.toSet())
        )
    }

    val effectiveResult = remember(computedStats, effectProfile, effectToggle, comboAgg, orbAgg) {
        EffectCalculator.computeEffectiveStats(
            baseHp = computedStats.hp,
            hits = computedStats.hits,
            attackCycleFrames = computedStats.attackCycleFrames,
            profile = effectProfile,
            toggle = effectToggle,
            includeAttackOrbBonus = EffectKind.ATTACK_UP_ORB in effectToggle.enabledEffects,
            combo = comboAgg,
            orb = orbAgg
        )
    }

    val ccEffects = remember(currentForm, statCtx, computedStats, comboAgg, orbAgg) {
        StatCalculator.computeCatCcEffects(currentForm, statCtx, computedStats, comboAgg, orbAgg)
    }

    val traitIconKeys = remember(computedStats.effectiveTraits) {
        TraitAbilityIconMapper.resolveTraits(computedStats.effectiveTraits)
    }

    val abilityRows = remember(currentForm, talentLevels, effectiveResult, ccEffects, useAverageProc) {
        buildAbilityDisplayRows(currentForm, talentLevels, effectiveResult, ccEffects, useAverageProc)
    }

    val isBuffedHp = effectiveResult.effectiveHp != effectiveResult.baseHp.toLong() ||
        comboAgg.unitDefenseUpPct > 0 || orbAgg.legendBoostPct > 0 || (talentLevels[32] ?: 0) > 0 || (talentLevels[72] ?: 0) > 0
    val isBuffedDmg = effectiveResult.totalMaxDamage != effectiveResult.totalBaseDamage ||
        comboAgg.unitAttackUpPct > 0 || orbAgg.legendBoostPct > 0 || (talentLevels[31] ?: 0) > 0 || (talentLevels[71] ?: 0) > 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF422714), Color(0xFF28160B), Color(0xFF1A0E07))
                )
            )
    ) {
        TbcTopSubScreenBar(
            title = "CAT ARMY",
            subtitle = String.format(Locale.US, "#%03d • %s", catGroup.id, currentForm.rarityLabel),
            currencyIcons = currencyIcons,
            onBack = onBack,
            onHome = onHome
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CatAnimationStageColumn(
                    catForm = currentForm,
                    formCount = catGroup.forms.size,
                    level = level,
                    bundle = animBundle,
                    selectedAnimType = selectedAnimType,
                    onSelectAnimType = { selectedAnimType = it },
                    isMuted = isMuted,
                    onToggleMute = onToggleMute,
                    hasPrev = hasPrev,
                    onPrevCat = onPrevCat,
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight()
                )

                Column(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        CatDetailTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val badgeCount = when (tab) {
                                CatDetailTab.BASIC_INFO -> 0
                                CatDetailTab.EFFECT_LEVEL ->
                                    effectToggle.enabledEffects.size + talentLevels.values.count { it > 0 }
                                CatDetailTab.ORB_COMBO ->
                                    activeOrbsList.size + activeComboIds.size
                            }
                            DetailPanelTab(
                                label = if (badgeCount > 0) "${tab.label} ($badgeCount)" else tab.label,
                                selected = selected,
                                onClick = { activeTab = tab },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(if (selected) 1f else 0.88f)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp, topEnd = 6.dp))
                            .background(
                                Brush.verticalGradient(listOf(TbcPalette.CreamTop, TbcPalette.CreamMid))
                            )
                            .border(
                                2.6.dp,
                                TbcPalette.Ink,
                                RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp, topEnd = 6.dp)
                            )
                    ) {
                        when (activeTab) {
                            CatDetailTab.BASIC_INFO -> {
                                BasicInfoTabContent(
                                    catForm = currentForm,
                                    formCount = catGroup.forms.size,
                                    formIcon = formIcon,
                                    computed = computedStats,
                                    effective = effectiveResult,
                                    traitIcons = traitIconKeys,
                                    abilityRows = abilityRows,
                                    wikiIconLoader = wikiIconLoader,
                                    useAverageProc = useAverageProc,
                                    onToggleAvgProc = { useAverageProc = !useAverageProc },
                                    isBuffedHp = isBuffedHp,
                                    isBuffedDmg = isBuffedDmg,
                                    activeEffectCount = effectToggle.enabledEffects.size,
                                    activeOrbCount = activeOrbsList.size,
                                    activeComboCount = activeComboIds.size,
                                    onCycleForm = {
                                        if (catGroup.forms.size > 1) {
                                            formIndex = (safeFormIdx + 1) % catGroup.forms.size
                                        }
                                    }
                                )
                            }

                            CatDetailTab.EFFECT_LEVEL -> {
                                EffectAndLevelTabContent(
                                    catForm = currentForm,
                                    level = level,
                                    maxLevel = maxTotalLevel,
                                    chapterCostTier = chapterCostTier,
                                    onLevelChange = { level = it.coerceIn(1, maxTotalLevel) },
                                    onChapterChange = { chapterCostTier = it },
                                    profile = effectProfile,
                                    toggle = effectToggle,
                                    combo = comboAgg,
                                    orb = orbAgg,
                                    wikiIconLoader = wikiIconLoader,
                                    onToggleChange = { effectToggle = it },
                                    talentLevels = talentLevels,
                                    onTalentLevelChange = { tid, newLv ->
                                        val next = talentLevels.toMutableMap()
                                        if (newLv <= 0) next.remove(tid) else next[tid] = newLv
                                        talentLevels = next
                                    },
                                    onUnlockTrueForm = {
                                        if (catGroup.forms.size >= 3) formIndex = 2
                                    }
                                )
                            }

                            CatDetailTab.ORB_COMBO -> {
                                OrbAndComboTabContent(
                                    catForm = currentForm,
                                    catGroup = catGroup,
                                    equippedOrbs = equippedOrbs,
                                    allCombos = allCombos,
                                    activeComboIds = activeComboIds,
                                    onOpenOrbSlot = { slot -> editingOrbSlot = slot },
                                    onClearOrbSlot = { slot ->
                                        val next = equippedOrbs.toMutableList()
                                        if (slot in next.indices) next[slot] = null
                                        equippedOrbs = next
                                    },
                                    onToggleCombo = { comboId ->
                                        activeComboIds = if (comboId in activeComboIds) {
                                            activeComboIds - comboId
                                        } else {
                                            activeComboIds + comboId
                                        }
                                    },
                                    onClearAllCombos = { activeComboIds = emptySet() },
                                    onSwitchToTrueForm = {
                                        if (catGroup.forms.size >= 3) formIndex = 2
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (hasNext) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset(x = 2.dp)
                        .size(width = 26.dp, height = 46.dp)
                        .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp))
                        .background(Color(0xD82B160A))
                        .border(2.dp, TbcPalette.GoldMid, RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp))
                        .clickable(onClick = onNextCat),
                    contentAlignment = Alignment.Center
                ) {
                    TbcOutlinedText(text = "›", fontSize = 22.sp, fillColor = TbcPalette.GoldTop, strokeWidthDp = 2.5.dp)
                }
            }
        }
    }

    val slotIdx = editingOrbSlot
    if (slotIdx != null) {
        OrbPickerModalDialog(
            slotIndex = slotIdx,
            currentOrb = equippedOrbs.getOrNull(slotIdx),
            hasStrong = coreFlags.first,
            hasMassive = coreFlags.second,
            hasResistant = coreFlags.third,
            onSelectOrb = { chosen ->
                val next = equippedOrbs.toMutableList()
                while (next.size <= slotIdx) next.add(null)
                next[slotIdx] = chosen
                equippedOrbs = next

                val autoEnableKind = when (chosen?.type) {
                    OrbType.ATTACK_UP -> EffectKind.ATTACK_UP_ORB
                    OrbType.DEFENSE_UP -> EffectKind.DEFENSE_UP_ORB
                    OrbType.BERSERKER -> EffectKind.BERSERKER_ORB
                    OrbType.COLOSSUS_SLAYER -> EffectKind.COLOSSUS_SLAYER
                    else -> null
                }
                if (autoEnableKind != null) {
                    effectToggle = effectToggle.copy(
                        enabledEffects = effectToggle.enabledEffects + autoEnableKind
                    )
                }
                editingOrbSlot = null
            },
            onDismiss = { editingOrbSlot = null }
        )
    }
}

@Composable
private fun CatAnimationStageColumn(
    catForm: CatForm,
    formCount: Int,
    level: Int,
    bundle: UnitAnimBundle?,
    selectedAnimType: AnimType,
    onSelectAnimType: (AnimType) -> Unit,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    hasPrev: Boolean,
    onPrevCat: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Mặc định quay mặt sang TRÁI chuẩn game The Battle Cats
    var flipHorizontal by remember(catForm.id, catForm.formIndex) { mutableStateOf(false) }

    val availableAnimTypes = remember(bundle?.key) {
        val list = if (bundle == null) {
            AnimType.entries.filter { isCoreCatAnim(it) }.sortedBy { animSortRank(it) }
        } else {
            AnimType.entries
                .filter { it in bundle.animations && isCoreCatAnim(it) }
                .sortedBy { animSortRank(it) }
        }
        if (list.isEmpty()) listOf(AnimType.IDLE, AnimType.WALK) else list
    }

    val effectiveAnimType = remember(availableAnimTypes, selectedAnimType) {
        if (selectedAnimType in availableAnimTypes) selectedAnimType
        else availableAnimTypes.firstOrNull { it == AnimType.WALK } ?: availableAnimTypes.first()
    }

    val activeAnim = bundle?.animations?.get(effectiveAnimType)
    val totalFrames = (activeAnim?.totalFrames ?: 1).coerceAtLeast(1)
    val bounds = remember(bundle?.key, effectiveAnimType) {
        if (bundle != null) UnitAnimRenderer.measureAnimBounds(bundle, activeAnim) else null
    }

    var currentFrame by remember(bundle?.key, effectiveAnimType) { mutableFloatStateOf(0f) }

    LaunchedEffect(bundle?.key, effectiveAnimType, activeAnim) {
        currentFrame = 0f
        if (activeAnim == null) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    var next = currentFrame + dt * 30f
                    if (next >= totalFrames) next %= totalFrames
                    currentFrame = next
                }
                lastNanos = now
            }
        }
    }

    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF5D3A1F), Color(0xFF331D0F), Color(0xFF1C0F08))
                )
            )
            .border(2.6.dp, TbcPalette.Ink, RoundedCornerShape(14.dp))
            .clipToBounds()
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val groundY = size.height - 46.dp.toPx()
            val stageTop = 42.dp.toPx()
            val stageH = (groundY - stageTop).coerceAtLeast(size.height * 0.56f)

            val glowW = size.width * 0.64f
            val glowH = 18.dp.toPx()
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x88FFD54F), Color(0x33FF8F00), Color.Transparent),
                    center = Offset(size.width * 0.5f, groundY),
                    radius = (glowW * 0.52f).coerceAtLeast(1f)
                ),
                topLeft = Offset(size.width * 0.5f - glowW * 0.5f, groundY - glowH * 0.5f),
                size = Size(glowW, glowH)
            )

            drawLine(
                color = Color(0x44FFE082),
                start = Offset(size.width * 0.12f, groundY),
                end = Offset(size.width * 0.88f, groundY),
                strokeWidth = 2f
            )

            if (bundle != null && bounds != null) {
                val bw = bounds.width().coerceAtLeast(32f)
                val bh = bounds.height().coerceAtLeast(32f)
                val scale = min((size.width * 0.86f) / bw, (stageH * 0.94f) / bh)
                    .coerceIn(0.24f * density, 1.55f * density)

                val originX = if (flipHorizontal) {
                    size.width * 0.5f + bounds.centerX() * scale
                } else {
                    size.width * 0.5f - bounds.centerX() * scale
                }
                val originY = groundY - bounds.bottom * scale

                drawIntoCanvas { composeCanvas ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = composeCanvas.nativeCanvas,
                        bundle = bundle,
                        anim = activeAnim,
                        frame = currentFrame,
                        originX = originX,
                        originY = originY,
                        renderScale = scale,
                        flipHorizontal = flipHorizontal,
                        paint = paint
                    )
                }
            }
        }

        if (bundle == null) {
            Text(
                text = "Chưa có dữ liệu Animation cho form này",
                color = Color(0xBBFFF3C4),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            availableAnimTypes.forEach { type ->
                val isSelected = type == effectiveAnimType
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            if (isSelected) {
                                Brush.verticalGradient(listOf(TbcPalette.GoldTop, TbcPalette.GoldBot))
                            } else {
                                Brush.verticalGradient(listOf(Color(0xCC3A2010), Color(0xCC1E1008)))
                            }
                        )
                        .border(
                            width = if (isSelected) 2.dp else 1.2.dp,
                            color = if (isSelected) TbcPalette.Ink else TbcPalette.GoldMid.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(7.dp)
                        )
                        .clickable { onSelectAnimType(type) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = animShortButtonLabel(type),
                        color = if (isSelected) TbcPalette.Ink else TbcPalette.CreamTop,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            // Nút phụ nhỏ để lật hướng khi muốn soi góc khác
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(
                        if (flipHorizontal) {
                            Brush.verticalGradient(listOf(TbcPalette.BlueTop, TbcPalette.BlueBot))
                        } else {
                            Brush.verticalGradient(listOf(Color(0xCC3A2010), Color(0xCC1E1008)))
                        }
                    )
                    .border(
                        width = 1.2.dp,
                        color = TbcPalette.GoldMid.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(7.dp)
                    )
                    .clickable { flipHorizontal = !flipHorizontal }
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "⇄",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black
                )
            }

            // Nút bật / tắt nhạc nền Cat Army
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(
                        if (isMuted) {
                            Brush.verticalGradient(listOf(Color(0xCC546E7A), Color(0xCC263238)))
                        } else {
                            Brush.verticalGradient(listOf(TbcPalette.BlueTop, TbcPalette.BlueBot))
                        }
                    )
                    .border(
                        width = 1.2.dp,
                        color = TbcPalette.GoldMid.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(7.dp)
                    )
                    .clickable { onToggleMute() }
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isMuted) "🔇" else "🔊",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        if (hasPrev) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(width = 24.dp, height = 44.dp)
                    .clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
                    .background(Color(0xC82B160A))
                    .border(1.8.dp, TbcPalette.GoldMid, RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
                    .clickable(onClick = onPrevCat),
                contentAlignment = Alignment.Center
            ) {
                TbcOutlinedText(text = "‹", fontSize = 20.sp, fillColor = TbcPalette.GoldTop, strokeWidthDp = 2.2.dp)
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(34.dp)
                .background(Color(0xD81A0E07))
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(TbcPalette.OrangeHot)
                    .border(1.2.dp, TbcPalette.Ink, RoundedCornerShape(5.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "Lv.$level",
                    color = Color.White,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black
                )
            }

            TbcOutlinedText(
                text = catForm.name,
                fontSize = 13.5.sp,
                fillColor = TbcPalette.GoldTop,
                strokeWidthDp = 2.6.dp,
                textAlign = TextAlign.Start,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(TbcPalette.rarityColor(catForm.rarity))
                    .border(1.2.dp, TbcPalette.Ink, RoundedCornerShape(5.dp))
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "${formStageLabel(catForm.formIndex)} ${catForm.formIndex + 1}/$formCount",
                    color = TbcPalette.Ink,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun DetailPanelTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) {
                    Brush.verticalGradient(listOf(TbcPalette.GoldTop, TbcPalette.GoldMid))
                } else {
                    Brush.verticalGradient(listOf(TbcPalette.WoodMid, TbcPalette.WoodDark))
                }
            )
            .border(
                width = if (selected) 2.4.dp else 1.6.dp,
                color = TbcPalette.Ink,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            TbcOutlinedText(
                text = label,
                fontSize = 11.5.sp,
                fillColor = Color.White,
                strokeWidthDp = 2.6.dp
            )
        } else {
            Text(
                text = label,
                color = TbcPalette.CreamTop,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BasicInfoTabContent(
    catForm: CatForm,
    formCount: Int,
    formIcon: ImageBitmap?,
    computed: ComputedCatStats,
    effective: EffectiveStatResult,
    traitIcons: List<TraitIconKey>,
    abilityRows: List<AbilityDisplayRow>,
    wikiIconLoader: WikiIconLoader?,
    useAverageProc: Boolean,
    onToggleAvgProc: () -> Unit,
    isBuffedHp: Boolean,
    isBuffedDmg: Boolean,
    activeEffectCount: Int,
    activeOrbCount: Int,
    activeComboCount: Int,
    onCycleForm: () -> Unit
) {
    val shownDamage = if (useAverageProc) effective.totalAverageDamage else effective.totalMaxDamage
    val shownDps = if (useAverageProc) effective.averageDps else effective.maxDps

    val formBtnInteraction = remember { MutableInteractionSource() }
    val formBtnPressed by formBtnInteraction.collectIsPressedAsState()
    val formBtnScale by animateFloatAsState(
        targetValue = if (formBtnPressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium),
        label = "formIconScale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(7.dp))
                .background(Brush.horizontalGradient(listOf(TbcPalette.WoodMid, TbcPalette.WoodDark)))
                .border(1.6.dp, TbcPalette.Ink, RoundedCornerShape(7.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TbcOutlinedText(text = "STATS", fontSize = 12.sp, fillColor = TbcPalette.GoldTop, strokeWidthDp = 2.4.dp)
                val activeTags = buildList {
                    if (activeEffectCount > 0) add("+$activeEffectCount Eff")
                    if (activeOrbCount > 0) add("+$activeOrbCount Orb")
                    if (activeComboCount > 0) add("+$activeComboCount Combo")
                }
                if (activeTags.isNotEmpty()) {
                    Text(
                        text = activeTags.joinToString(" • "),
                        color = TbcPalette.GreenTop,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            if (effective.hasProbabilisticEffect) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (useAverageProc) Color(0xFF0288D1) else TbcPalette.OrangeHot)
                        .border(1.2.dp, TbcPalette.Ink, RoundedCornerShape(6.dp))
                        .clickable(onClick = onToggleAvgProc)
                        .padding(horizontal = 7.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = if (useAverageProc) "Chế độ: Trung bình" else "Chế độ: Nổ Max",
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    StatDirectCell(
                        label = "HP",
                        value = fmtNum(effective.effectiveHp),
                        highlighted = isBuffedHp,
                        modifier = Modifier.weight(1f)
                    )
                    StatDirectCell(
                        label = "DMG",
                        value = fmtNum(shownDamage),
                        highlighted = isBuffedDmg,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    StatDirectCell(
                        label = "DPS",
                        value = fmtNum(shownDps),
                        highlighted = isBuffedDmg,
                        modifier = Modifier.weight(1f)
                    )
                    StatDirectCell(
                        label = "RANGE",
                        value = fmtNum(catForm.range),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(102.dp)
                    .aspectRatio(110f / 85f)
                    .graphicsLayer {
                        scaleX = formBtnScale
                        scaleY = formBtnScale
                    }
                    .clickable(
                        enabled = formCount > 1,
                        interactionSource = formBtnInteraction,
                        indication = null,
                        onClick = onCycleForm
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (formIcon != null) {
                    Image(
                        bitmap = formIcon,
                        contentDescription = catForm.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = "Form ${catForm.formIndex + 1}",
                        color = TbcPalette.WoodDark,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            CompactSubStatBox("COST", "${fmtNum(computed.deployCost)}¢", Modifier.weight(1f))
            CompactSubStatBox("CD", StatCalculator.formatSec(computed.rechargeFrames), Modifier.weight(1f))
            CompactSubStatBox("SPD", "${computed.speed}", Modifier.weight(1f))
            CompactSubStatBox("KB", "${computed.knockbacks}", Modifier.weight(1f))
            CompactSubStatBox("FREQ", StatCalculator.formatSec(computed.attackCycleFrames), Modifier.weight(1f))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(Color.White.copy(alpha = 0.82f))
                .border(1.6.dp, TbcPalette.WoodMid, RoundedCornerShape(9.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (traitIcons.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    traitIcons.forEach { tr ->
                        TbcTraitIconBadge(
                            trait = tr,
                            wikiIconLoader = wikiIconLoader,
                            size = 25.dp
                        )
                    }
                }
            }

            abilityRows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    when {
                        row.traitIconKey != null -> {
                            TbcTraitIconBadge(
                                trait = row.traitIconKey,
                                wikiIconLoader = wikiIconLoader,
                                size = 22.dp
                            )
                        }
                        row.talentId != null -> {
                            TalentIconBadge(
                                talentId = row.talentId,
                                fallbackAbility = row.iconKey,
                                wikiIconLoader = wikiIconLoader,
                                size = 22.dp
                            )
                        }
                        else -> {
                            TbcAbilityIconBadge(
                                ability = row.iconKey,
                                wikiIconLoader = wikiIconLoader,
                                size = 22.dp
                            )
                        }
                    }
                    Text(
                        text = row.description,
                        color = if (row.isTalent) Color(0xFF6A1B9A) else TbcPalette.Ink,
                        fontSize = 11.sp,
                        fontWeight = if (row.isTalent) FontWeight.ExtraBold else FontWeight.Bold,
                        lineHeight = 14.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatDirectCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlighted) Color(0xFFFFF0B8) else Color.White.copy(alpha = 0.85f))
            .border(
                width = if (highlighted) 2.dp else 1.5.dp,
                color = if (highlighted) TbcPalette.OrangeHot else TbcPalette.WoodMid,
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = TbcPalette.WoodMid,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Black
        )
        Text(
            text = value,
            color = if (highlighted) Color(0xFFD84315) else TbcPalette.Ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1
        )
    }
}

@Composable
private fun CompactSubStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(Color.White.copy(alpha = 0.82f))
            .border(1.4.dp, TbcPalette.WoodMid, RoundedCornerShape(7.dp))
            .padding(vertical = 4.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, color = TbcPalette.WoodMid, fontSize = 8.5.sp, fontWeight = FontWeight.Black)
        Text(
            text = value,
            color = TbcPalette.Ink,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

@Composable
private fun EffectAndLevelTabContent(
    catForm: CatForm,
    level: Int,
    maxLevel: Int,
    chapterCostTier: Int,
    onLevelChange: (Int) -> Unit,
    onChapterChange: (Int) -> Unit,
    profile: UnitEffectProfile,
    toggle: EffectToggleState,
    combo: ComboAggregate,
    orb: com.hina.tbcbook.core.stats.OrbAggregate,
    wikiIconLoader: WikiIconLoader?,
    onToggleChange: (EffectToggleState) -> Unit,
    talentLevels: Map<Int, Int>,
    onTalentLevelChange: (Int, Int) -> Unit,
    onUnlockTrueForm: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(Color.White.copy(alpha = 0.82f))
                .border(1.8.dp, TbcPalette.WoodMid, RoundedCornerShape(9.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LEVEL: $level / $maxLevel",
                    color = TbcPalette.Ink,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Black
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(-10 to "-10", -1 to "-1", 1 to "+1", 10 to "+10").forEach { (delta, lbl) ->
                        SmallGoldPill(lbl) { onLevelChange(level + delta) }
                    }
                    SmallGoldPill("30") { onLevelChange(30) }
                    SmallGoldPill("50") { onLevelChange(50) }
                }
            }

            Slider(
                value = level.toFloat(),
                onValueChange = { onLevelChange(it.toInt()) },
                valueRange = 1f..maxLevel.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = TbcPalette.OrangeHot,
                    activeTrackColor = TbcPalette.GoldBot,
                    inactiveTrackColor = TbcPalette.CreamBot
                ),
                modifier = Modifier.height(22.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Giá tiền:", color = TbcPalette.WoodDark, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                listOf(0 to "Ch1", 1 to "Ch2 / SoL", 2 to "Ch3").forEach { (tier, lbl) ->
                    val sel = chapterCostTier == tier
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (sel) TbcPalette.GoldMid else TbcPalette.CreamMid)
                            .border(1.4.dp, TbcPalette.Ink, RoundedCornerShape(6.dp))
                            .clickable { onChapterChange(tier) }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(lbl, color = TbcPalette.Ink, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(Color.White.copy(alpha = 0.82f))
                .border(1.8.dp, TbcPalette.WoodMid, RoundedCornerShape(9.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ÁP DỤNG EFFECT / ABILITY VÀO CHỈ SỐ",
                    color = TbcPalette.WoodDark,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black
                )
                if (profile.hasTraitDependentEffect) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (toggle.useFruitTreasure) Color(0xFF2E7D32) else Color(0xFF5D4037))
                            .clickable {
                                onToggleChange(toggle.copy(useFruitTreasure = !toggle.useFruitTreasure))
                            }
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (toggle.useFruitTreasure) "Treasure: 300%" else "Không Treasure",
                            color = Color.White,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (profile.availableEffects.isEmpty()) {
                Text(
                    text = "Unit này không có Effect/Ability nhân HP hoặc sát thương.",
                    color = Color(0xFF6D4C41),
                    fontSize = 10.5.sp
                )
            } else {
                profile.availableEffects.forEach { kind ->
                    val checked = kind in toggle.enabledEffects
                    val abIconKey = effectKindToAbilityIcon(kind)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (checked) Color(0xFFFFECB3) else Color(0xFFF9F3E0))
                            .border(
                                1.2.dp,
                                if (checked) TbcPalette.OrangeHot else Color(0x554E2C16),
                                RoundedCornerShape(7.dp)
                            )
                            .clickable {
                                val next = if (checked) toggle.enabledEffects - kind else toggle.enabledEffects + kind
                                onToggleChange(toggle.copy(enabledEffects = next))
                            }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TbcAbilityIconBadge(
                                ability = abIconKey,
                                wikiIconLoader = wikiIconLoader,
                                size = 21.dp
                            )
                            Text(
                                text = EffectCalculator.effectLabel(kind, profile, toggle, combo, orb),
                                color = TbcPalette.Ink,
                                fontSize = 11.sp,
                                fontWeight = if (checked) FontWeight.Black else FontWeight.Bold,
                                maxLines = 2
                            )
                        }
                        Switch(
                            checked = checked,
                            onCheckedChange = { on ->
                                val next = if (on) toggle.enabledEffects + kind else toggle.enabledEffects - kind
                                onToggleChange(toggle.copy(enabledEffects = next))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = TbcPalette.OrangeHot
                            ),
                            modifier = Modifier.height(28.dp)
                        )
                    }
                }

                if (profile.explosionChancePct > 0 && EffectKind.EXPLOSION in toggle.enabledEffects) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            ExplosionMode.CENTER_ONLY to "Tâm nổ (x2)",
                            ExplosionMode.FULL_THREE_WAVES to "3 Sóng nổ (x3.1)"
                        ).forEach { (mode, lbl) ->
                            val sel = toggle.explosionMode == mode
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (sel) TbcPalette.OrangeHot else TbcPalette.CreamMid)
                                    .clickable { onToggleChange(toggle.copy(explosionMode = mode)) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    lbl,
                                    color = if (sel) Color.White else TbcPalette.Ink,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        if (catForm.talents.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color.White.copy(alpha = 0.82f))
                    .border(1.8.dp, TbcPalette.WoodMid, RoundedCornerShape(9.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TALENTS (${catForm.talents.size})",
                        color = TbcPalette.WoodDark,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black
                    )
                    if (catForm.formIndex < 2) {
                        SmallGoldPill("Chuyển True Form") { onUnlockTrueForm() }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            SmallGoldPill("Max All") {
                                catForm.talents.forEach { t -> onTalentLevelChange(t.id, t.maxLevel) }
                            }
                            SmallGoldPill("Tắt hết") {
                                catForm.talents.forEach { t -> onTalentLevelChange(t.id, 0) }
                            }
                        }
                    }
                }

                if (catForm.formIndex < 2) {
                    Text(
                        text = "Talent chỉ có hiệu lực từ True Form (Form 3) trở lên.",
                        color = Color(0xFFBF360C),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    catForm.talents.forEach { talent ->
                        val curLv = talentLevels[talent.id] ?: 0
                        val talName = StatCalculator.talentDisplayName(talent.id)
                        val fallbackIcon = remember(talent.id) {
                            TraitAbilityIconMapper.resolveSingleAbility(talName) ?: AbilityIconKey.ATTACK_UP
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (curLv > 0) Color(0xFFFFECB3) else Color(0xFFF9F3E0))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TalentIconBadge(
                                    talentId = talent.id,
                                    fallbackAbility = fallbackIcon,
                                    wikiIconLoader = wikiIconLoader,
                                    size = 20.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = (if (talent.isUltra) "[Ultra] " else "") + talName,
                                        color = if (talent.isUltra) Color(0xFF6A1B9A) else TbcPalette.Ink,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    Text(
                                        text = StatCalculator.describeTalentAtLevel(talent, curLv, catForm),
                                        color = Color(0xFF4E342E),
                                        fontSize = 9.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (talent.maxLevel <= 1) {
                                    Switch(
                                        checked = curLv > 0,
                                        onCheckedChange = { onTalentLevelChange(talent.id, if (it) 1 else 0) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = TbcPalette.OrangeHot
                                        ),
                                        modifier = Modifier.height(26.dp)
                                    )
                                } else {
                                    SmallGoldPill("-") { onTalentLevelChange(talent.id, (curLv - 1).coerceAtLeast(0)) }
                                    Text(
                                        text = "$curLv/${talent.maxLevel}",
                                        color = TbcPalette.Ink,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.width(34.dp),
                                        textAlign = TextAlign.Center
                                    )
                                    SmallGoldPill("+") {
                                        onTalentLevelChange(talent.id, (curLv + 1).coerceAtMost(talent.maxLevel))
                                    }
                                    SmallGoldPill("M") { onTalentLevelChange(talent.id, talent.maxLevel) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrbAndComboTabContent(
    catForm: CatForm,
    catGroup: CatGroup,
    equippedOrbs: List<EquippedOrb?>,
    allCombos: List<CatCombo>,
    activeComboIds: Set<Int>,
    onOpenOrbSlot: (Int) -> Unit,
    onClearOrbSlot: (Int) -> Unit,
    onToggleCombo: (Int) -> Unit,
    onClearAllCombos: () -> Unit,
    onSwitchToTrueForm: () -> Unit
) {
    var comboSearch by remember { mutableStateOf("") }
    var onlyUnitCombos by remember { mutableStateOf(false) }

    val displayedCombos = remember(allCombos, comboSearch, onlyUnitCombos, catGroup.id, activeComboIds) {
        val q = comboSearch.trim().lowercase(Locale.US)
        val filtered = allCombos.filter { c ->
            if (onlyUnitCombos && c.units.none { it.catId == catGroup.id }) return@filter false
            if (q.isNotEmpty()) {
                val hit = c.name.lowercase(Locale.US).contains(q) ||
                    c.typeNameEn.lowercase(Locale.US).contains(q)
                if (!hit) return@filter false
            }
            true
        }
        filtered.sortedWith(
            compareByDescending<CatCombo> { it.id in activeComboIds }
                .thenByDescending { it.units.any { u -> u.catId == catGroup.id } }
                .thenBy { it.typeId }
        ).take(80)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(Color.White.copy(alpha = 0.85f))
                .border(1.8.dp, TbcPalette.WoodMid, RoundedCornerShape(9.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TALENT ORBS (${catForm.orbCount} ô)",
                    color = TbcPalette.WoodDark,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black
                )
                if (catForm.orbCount > 0 && catForm.formIndex < 2) {
                    SmallGoldPill("Sang True Form") { onSwitchToTrueForm() }
                }
            }

            if (catForm.orbCount <= 0) {
                Text(
                    text = "Unit này chưa có ô Talent Orb.",
                    color = Color(0xFF6D4C41),
                    fontSize = 10.5.sp
                )
            } else if (catForm.formIndex < 2) {
                Text(
                    text = "Talent Orb mở khóa từ True Form (Form 3) trở lên.",
                    color = Color(0xFFBF360C),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (slot in 0 until catForm.orbCount) {
                        val orb = equippedOrbs.getOrNull(slot)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (orb != null) Color(0xFFFFECB3) else Color(0xFFF3E5C0))
                                .border(
                                    1.6.dp,
                                    if (orb != null) TbcPalette.OrangeHot else TbcPalette.WoodMid,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onOpenOrbSlot(slot) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = orb?.shortLabel() ?: "+ Gắn Orb Ô ${slot + 1}",
                                    color = TbcPalette.Ink,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (orb != null) {
                                    Text(
                                        text = orb.type.formatEffect(orb.rank),
                                        color = Color(0xFF5D4037),
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (orb != null) {
                                Text(
                                    text = "×",
                                    color = Color(0xFFC62828),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier
                                        .clickable { onClearOrbSlot(slot) }
                                        .padding(start = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(9.dp))
                .background(Color.White.copy(alpha = 0.85f))
                .border(1.8.dp, TbcPalette.WoodMid, RoundedCornerShape(9.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CAT COMBOS (Đang bật: ${activeComboIds.size})",
                    color = TbcPalette.WoodDark,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    SmallGoldPill(if (onlyUnitCombos) "Mọi Combo" else "Của Cat này") {
                        onlyUnitCombos = !onlyUnitCombos
                    }
                    if (activeComboIds.isNotEmpty()) {
                        SmallGoldPill("Tắt hết") { onClearAllCombos() }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(TbcPalette.CreamTop)
                    .border(1.5.dp, TbcPalette.WoodMid, RoundedCornerShape(7.dp))
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (comboSearch.isEmpty()) {
                    Text(
                        text = "Tìm Combo (vd: Attack, Defense, Research, Strong, Biobone...)",
                        color = Color(0x884E2C16),
                        fontSize = 10.5.sp
                    )
                }
                BasicTextField(
                    value = comboSearch,
                    onValueChange = { comboSearch = it },
                    singleLine = true,
                    textStyle = TextStyle(color = TbcPalette.Ink, fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                    cursorBrush = SolidColor(TbcPalette.OrangeHot),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (allCombos.isEmpty()) {
                Text(
                    text = "Chưa nạp dữ liệu Cat Combo (combos.tsv).",
                    color = Color(0xFF6D4C41),
                    fontSize = 10.5.sp
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(displayedCombos, key = { it.id }) { combo ->
                        val active = combo.id in activeComboIds
                        val hasThisCat = combo.units.any { it.catId == catGroup.id }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (active) Color(0xFFFFECB3) else Color(0xFFFDF8E7))
                                .border(
                                    1.2.dp,
                                    if (active) TbcPalette.OrangeHot else Color(0x444E2C16),
                                    RoundedCornerShape(7.dp)
                                )
                                .clickable { onToggleCombo(combo.id) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = (if (hasThisCat) "★ " else "") + combo.name,
                                    color = TbcPalette.Ink,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Black else FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${combo.typeNameEn} (${combo.levelLabel}) • ${combo.formattedBonus}",
                                    color = Color(0xFFBF360C),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = active,
                                onCheckedChange = { onToggleCombo(combo.id) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = TbcPalette.OrangeHot
                                ),
                                modifier = Modifier.height(26.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrbPickerModalDialog(
    slotIndex: Int,
    currentOrb: EquippedOrb?,
    hasStrong: Boolean,
    hasMassive: Boolean,
    hasResistant: Boolean,
    onSelectOrb: (EquippedOrb?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedRank by remember { mutableStateOf(currentOrb?.rank ?: OrbRank.S) }
    val eligibleOrbs = remember(hasStrong, hasMassive, hasResistant) {
        OrbType.entries.filter { it.isEligibleFor(hasStrong, hasMassive, hasResistant) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .fillMaxHeight(0.84f)
                .clip(RoundedCornerShape(14.dp))
                .background(TbcPalette.WoodDark)
                .border(3.dp, TbcPalette.Ink, RoundedCornerShape(14.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(TbcPalette.WoodLight, TbcPalette.WoodMid)))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TbcOutlinedText(
                    text = "CHỌN TALENT ORB — Ô ${slotIndex + 1}",
                    fontSize = 13.5.sp,
                    fillColor = TbcPalette.GoldTop,
                    strokeWidthDp = 2.8.dp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OrbRank.entries.forEach { rank ->
                        val sel = selectedRank == rank
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (sel) TbcPalette.GoldMid else TbcPalette.WoodDark)
                                .border(1.8.dp, TbcPalette.Ink, CircleShape)
                                .clickable { selectedRank = rank },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = rank.label,
                                color = if (sel) TbcPalette.Ink else TbcPalette.CreamTop,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(TbcPalette.CreamTop)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                OrbCategory.entries.forEach { category ->
                    val itemsInCat = eligibleOrbs.filter { it.category == category }
                    if (itemsInCat.isNotEmpty()) {
                        item(key = "cat_${category.name}") {
                            Text(
                                text = category.label,
                                color = TbcPalette.WoodDark,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                            )
                        }
                        items(itemsInCat, key = { it.name }) { orbType ->
                            val isCurrent = currentOrb?.type == orbType
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isCurrent) Color(0xFFFFECB3) else Color.White)
                                    .border(
                                        1.5.dp,
                                        if (isCurrent) TbcPalette.OrangeHot else TbcPalette.WoodMid,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onSelectOrb(EquippedOrb(orbType, selectedRank)) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${orbType.displayName} [${selectedRank.label}]",
                                    color = TbcPalette.Ink,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = orbType.formatEffect(selectedRank),
                                    color = Color(0xFFBF360C),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TbcPalette.WoodDark)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TbcComicActionButton(
                    label = "Tháo Orb ô này",
                    onClick = { onSelectOrb(null) },
                    topColor = TbcPalette.RedTop,
                    botColor = TbcPalette.RedBot,
                    fontSize = 11.sp,
                    horizontalPadding = 12.dp,
                    modifier = Modifier.height(32.dp)
                )
                TbcComicActionButton(
                    label = "Đóng",
                    onClick = onDismiss,
                    horizontalPadding = 14.dp,
                    modifier = Modifier.height(32.dp)
                )
            }
        }
    }
}

@Composable
private fun SmallGoldPill(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.verticalGradient(listOf(TbcPalette.GoldTop, TbcPalette.GoldBot)))
            .border(1.4.dp, TbcPalette.Ink, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = TbcPalette.Ink,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Black
        )
    }
}
```[cite: 29, 30]
