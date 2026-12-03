package com.hina.tbcbook.ui.catarmy

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hina.tbcbook.core.assets.AbilityIconKey
import com.hina.tbcbook.core.assets.IconPackLoader
import com.hina.tbcbook.core.assets.TraitAbilityIconMapper
import com.hina.tbcbook.core.assets.TraitIconKey
import com.hina.tbcbook.core.assets.WikiIconLoader
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.core.stats.StatCalculator
import com.hina.tbcbook.ui.common.TbcComicActionButton
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.common.TbcTopSubScreenBar
import com.hina.tbcbook.ui.common.tbcSlantedShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class RarityTab(val label: String, val rarityCode: Int?) {
    NORMAL("Normal", 0),
    SPECIAL("Special", 1),
    RARE("Rare", 2),
    SUPER_RARE("Super", 3),
    UBER("Uber", 4),
    LEGEND("Legend", 5),
    ALL("All", null)
}

private enum class CatSortMode(val label: String) {
    ID_ASC("ID ↑"),
    ID_DESC("ID ↓"),
    NAME_ASC("A-Z")
}

private data class CatFilterIndex(
    val traitsBase: Set<TraitIconKey>,
    val traitsWithTalents: Set<TraitIconKey>,
    val abilitiesBase: Set<AbilityIconKey>,
    val abilitiesWithTalents: Set<AbilityIconKey>,
    val searchableNamesLower: List<String>
)

private val FILTERABLE_TRAITS = listOf(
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

private val FILTERABLE_ATTACK_TYPES = listOf(
    AbilityIconKey.SINGLE_TARGET,
    AbilityIconKey.AREA_ATTACK,
    AbilityIconKey.LONG_DISTANCE,
    AbilityIconKey.OMNI_STRIKE,
    AbilityIconKey.MULTI_HIT
)

private val FILTERABLE_EFFECTS = listOf(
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

private val FILTERABLE_ABILITIES = listOf(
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

private fun buildCatFilterIndex(group: CatGroup): CatFilterIndex {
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

        // Gộp thêm các immunityMask chuẩn (bit của battlecatsinfo) nếu có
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

    return CatFilterIndex(
        traitsBase = traitsBase,
        traitsWithTalents = traitsTal,
        abilitiesBase = abilitiesBase,
        abilitiesWithTalents = abilitiesTal,
        searchableNamesLower = names
    )
}

@Composable
fun CatArmyListScreen(
    catGroups: List<CatGroup>,
    iconLoader: IconPackLoader?,
    wikiIconLoader: WikiIconLoader?,
    currencyIcons: List<ImageBitmap>,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onSelectCat: (selected: CatGroup, currentList: List<CatGroup>) -> Unit
) {
    // Mặc định mở ở Normal để mượt 100%, không bị giật lag khi vừa bấm vào
    var selectedRarity by remember { mutableStateOf(RarityTab.NORMAL) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(CatSortMode.ID_ASC) }

    var filterDialogOpen by remember { mutableStateOf(false) }
    var selectedTraits by remember { mutableStateOf<Set<TraitIconKey>>(emptySet()) }
    var selectedAbilities by remember { mutableStateOf<Set<AbilityIconKey>>(emptySet()) }
    var includeTalentsInFilter by remember { mutableStateOf(true) }
    var matchAllFilters by remember { mutableStateOf(true) }

    // Lập chỉ mục lọc một lần duy nhất trên nền IO để lọc 700+ mèo trong vài mili-giây
    val filterIndexMap by produceState>(initialValue = emptyMap(), key1 = catGroups) {
        value = withContext(Dispatchers.Default) {
            catGroups.associate { g -> g.id to buildCatFilterIndex(g) }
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
        matchAllFilters,
        sortMode
    ) {
        val q = searchQuery.trim().lowercase(Locale.US)
        val qInt = q.removePrefix("#").toIntOrNull()
        val hasQuery = q.isNotEmpty()
        val hasTagFilter = selectedTraits.isNotEmpty() || selectedAbilities.isNotEmpty()

        val list = catGroups.filter { group ->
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

                val traitOk = if (selectedTraits.isEmpty()) {
                    true
                } else if (matchAllFilters) {
                    selectedTraits.all { it in unitTraits }
                } else {
                    selectedTraits.any { it in unitTraits }
                }

                val abilOk = if (selectedAbilities.isEmpty()) {
                    true
                } else if (matchAllFilters) {
                    selectedAbilities.all { it in unitAbilities }
                } else {
                    selectedAbilities.any { it in unitAbilities }
                }

                if (!traitOk || !abilOk) return@filter false
            }
            true
        }

        when (sortMode) {
            CatSortMode.ID_ASC -> list.sortedBy { it.id }
            CatSortMode.ID_DESC -> list.sortedByDescending { it.id }
            CatSortMode.NAME_ASC -> list.sortedBy {
                it.forms.firstOrNull()?.name?.lowercase(Locale.US).orEmpty()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF3E2614), Color(0xFF26150B), Color(0xFF190E07))
                )
            )
    ) {
        // 1. Thanh điều hướng trên cùng
        TbcTopSubScreenBar(
            title = "CAT ARMY",
            subtitle = "${filteredCats.size} Units",
            currencyIcons = currencyIcons,
            onBack = onBack,
            onHome = onHome
        )

        // 2. Khung danh sách chính phong cách Blue Archive × Battle Cats
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(TbcPalette.WoodDark)
                .border(3.dp, TbcPalette.Ink, RoundedCornerShape(14.dp))
        ) {
            // A. Thanh tiêu đề + Tab Rarity + Nút Tìm kiếm + Nút Lọc (vị trí nút Lv.) + Nút Sắp xếp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(TbcPalette.WoodLight, TbcPalette.WoodMid))
                    )
                    .border(width = 1.5.dp, color = TbcPalette.Ink)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TbcOutlinedText(
                    text = "Cat List",
                    fontSize = 14.sp,
                    fillColor = TbcPalette.GoldTop,
                    strokeWidthDp = 2.8.dp
                )

                // Thanh chọn Rarity (Normal mặc định)
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(RarityTab.entries) { tab ->
                        RarityRibbonTab(
                            label = tab.label,
                            selected = selectedRarity == tab,
                            accent = tab.rarityCode?.let { TbcPalette.rarityColor(it) } ?: TbcPalette.GoldMid,
                            onClick = { selectedRarity = tab }
                        )
                    }
                }

                // Nút Tìm kiếm (ID / Tên)
                val hasSearch = searchQuery.isNotBlank()
                TbcComicActionButton(
                    label = if (hasSearch) "🔍*" else "🔍",
                    onClick = { searchVisible = !searchVisible },
                    topColor = if (searchVisible || hasSearch) TbcPalette.GoldTop else TbcPalette.CreamTop,
                    botColor = if (searchVisible || hasSearch) TbcPalette.GoldBot else TbcPalette.CreamBot,
                    textColor = Color.White,
                    fontSize = 13.sp,
                    cornerRadius = 8.dp,
                    modifier = Modifier.size(width = 38.dp, height = 30.dp)
                )

                // Nút Bộ lọc Trait / Effect / Ability (đặt đúng vị trí nút Lv. trong ảnh mẫu)
                TbcComicActionButton(
                    label = if (activeFilterCount > 0) "Lọc ($activeFilterCount)" else "Trait / Effect",
                    onClick = { filterDialogOpen = true },
                    topColor = if (activeFilterCount > 0) TbcPalette.OrangeHot else TbcPalette.GoldTop,
                    botColor = if (activeFilterCount > 0) Color(0xFFB71C1C) else TbcPalette.GoldBot,
                    fontSize = 11.sp,
                    cornerRadius = 8.dp,
                    modifier = Modifier.height(30.dp).widthIn(min = 104.dp)
                )

                // Nút Sắp xếp
                TbcComicActionButton(
                    label = sortMode.label,
                    onClick = {
                        sortMode = when (sortMode) {
                            CatSortMode.ID_ASC -> CatSortMode.ID_DESC
                            CatSortMode.ID_DESC -> CatSortMode.NAME_ASC
                            CatSortMode.NAME_ASC -> CatSortMode.ID_ASC
                        }
                    },
                    topColor = TbcPalette.CreamTop,
                    botColor = TbcPalette.CreamBot,
                    textColor = TbcPalette.GoldTop,
                    fontSize = 10.5.sp,
                    cornerRadius = 8.dp,
                    modifier = Modifier.size(width = 52.dp, height = 30.dp)
                )
            }

            // B. Ô nhập tìm kiếm (mở trượt mượt khi bấm nút kính lúp)
            AnimatedVisibility(
                visible = searchVisible || searchQuery.isNotBlank(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF231309))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(TbcPalette.CreamTop)
                            .border(2.dp, TbcPalette.Ink, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Nhập ID (vd: 0, 45, 359) hoặc tên Cat...",
                                color = Color(0x884E2C16),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = TbcPalette.Ink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            cursorBrush = SolidColor(TbcPalette.OrangeHot),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (searchQuery.isNotBlank()) {
                        TbcComicActionButton(
                            label = "Xóa",
                            onClick = { searchQuery = "" },
                            topColor = TbcPalette.RedTop,
                            botColor = TbcPalette.RedBot,
                            fontSize = 11.sp,
                            modifier = Modifier.size(width = 54.dp, height = 32.dp)
                        )
                    }

                    if (selectedRarity != RarityTab.ALL && searchQuery.isNotBlank()) {
                        TbcComicActionButton(
                            label = "Tìm ở All",
                            onClick = { selectedRarity = RarityTab.ALL },
                            topColor = TbcPalette.GoldTop,
                            botColor = TbcPalette.GoldBot,
                            fontSize = 11.sp,
                            modifier = Modifier.height(32.dp)
                        )
                    }
                }
            }

            // C. Dải chip nhỏ hiện các bộ lọc đang bật (nếu có) để xem nhanh & gỡ nhanh
            if (activeFilterCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF211208))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        items(selectedTraits.toList()) { tr ->
                            ActiveFilterChip(
                                label = tr.label,
                                color = TbcPalette.GoldMid,
                                onRemove = { selectedTraits = selectedTraits - tr }
                            )
                        }
                        items(selectedAbilities.toList()) { ab ->
                            ActiveFilterChip(
                                label = ab.label,
                                color = Color(0xFF4FC3F7),
                                onRemove = { selectedAbilities = selectedAbilities - ab }
                            )
                        }
                    }
                    Text(
                        text = "Xóa lọc",
                        color = Color(0xFFFF8A65),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clickable {
                                selectedTraits = emptySet()
                                selectedAbilities = emptySet()
                            }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }

            // D. Lưới hiển thị các thẻ Cat (Icon + Tên)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFFFDF3D2), Color(0xFFEDD69D)))
                    )
                    .padding(8.dp)
            ) {
                if (filteredCats.isEmpty()) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TbcOutlinedText(
                            text = "Không tìm thấy Cat nào trùng khớp!",
                            fontSize = 15.sp,
                            fillColor = TbcPalette.GoldTop,
                            strokeWidthDp = 3.dp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (selectedRarity != RarityTab.ALL) {
                                TbcComicActionButton(
                                    label = "Mở rộng sang All",
                                    onClick = { selectedRarity = RarityTab.ALL },
                                    modifier = Modifier.height(34.dp)
                                )
                            }
                            if (activeFilterCount > 0 || searchQuery.isNotBlank()) {
                                TbcComicActionButton(
                                    label = "Đặt lại bộ lọc",
                                    onClick = {
                                        searchQuery = ""
                                        selectedTraits = emptySet()
                                        selectedAbilities = emptySet()
                                    },
                                    topColor = TbcPalette.RedTop,
                                    botColor = TbcPalette.RedBot,
                                    modifier = Modifier.height(34.dp)
                                )
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 116.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredCats, key = { it.id }) { group ->
                            val qLower = searchQuery.trim().lowercase(Locale.US)
                            val displayFormIdx = remember(group.id, qLower) {
                                if (qLower.isNotEmpty()) {
                                    val idx = group.forms.indexOfFirst {
                                        it.name.lowercase(Locale.US).contains(qLower)
                                    }
                                    if (idx >= 0) idx else 0
                                } else 0
                            }
                            CatArmyGridCard(
                                group = group,
                                displayFormIndex = displayFormIdx,
                                iconLoader = iconLoader,
                                onClick = { onSelectCat(group, filteredCats) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Hộp thoại chọn bộ lọc Trait Target / Effect / Ability (mở từ nút ở vị trí Lv.)
    if (filterDialogOpen) {
        CatFilterModalDialog(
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
                if (selectedRarity != RarityTab.ALL && (selectedTraits.isNotEmpty() || selectedAbilities.isNotEmpty())) {
                    selectedRarity = RarityTab.ALL
                }
                filterDialogOpen = false
            },
            onDismiss = { filterDialogOpen = false }
        )
    }
}

@Composable
private fun RarityRibbonTab(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val skewPx = with(LocalDensity.current) { 7.dp.toPx() }
    val shape = remember(skewPx) { tbcSlantedShape(skewPx) }

    Box(
        modifier = Modifier
            .height(28.dp)
            .clip(shape)
            .background(
                if (selected) {
                    Brush.verticalGradient(listOf(TbcPalette.GoldTop, TbcPalette.GoldBot))
                } else {
                    Brush.verticalGradient(listOf(Color(0xFF3A2010), Color(0xFF241208)))
                }
            )
            .border(
                width = if (selected) 2.2.dp else 1.4.dp,
                color = if (selected) TbcPalette.Ink else accent.copy(alpha = 0.65f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            TbcOutlinedText(
                text = label,
                fontSize = 11.sp,
                fillColor = Color.White,
                strokeWidthDp = 2.6.dp
            )
        } else {
            Text(
                text = label,
                color = TbcPalette.CreamTop,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ActiveFilterChip(
    label: String,
    color: Color,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.22f))
            .border(1.2.dp, color, RoundedCornerShape(10.dp))
            .clickable(onClick = onRemove)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(text = label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(text = "×", color = color, fontSize = 11.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun CatArmyGridCard(
    group: CatGroup,
    displayFormIndex: Int,
    iconLoader: IconPackLoader?,
    onClick: () -> Unit
) {
    val form = group.forms.getOrNull(displayFormIndex) ?: group.forms.firstOrNull() ?: return
    val rarityColor = TbcPalette.rarityColor(group.rarity)

    // Nạp icon bất đồng bộ trên IO để cuộn danh sách không bao giờ bị khựng
    val iconBitmap by produceState<ImageBitmap?>(initialValue = null, group.id, displayFormIndex, iconLoader) {
        value = withContext(Dispatchers.IO) {
            iconLoader?.getCatIcon(group.id, displayFormIndex)
        }
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "catCardScale"
    )
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        // Bóng cứng lệch comic
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 2.dp, y = 3.dp)
                .clip(shape)
                .background(Color(0x881A0F07))
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(TbcPalette.CreamTop)
                .border(2.2.dp, TbcPalette.Ink, shape)
        ) {
            // Khung ảnh Icon Unit
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF472C19), Color(0xFF28160B))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                val bmp = iconBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = form.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                } else {
                    Text(
                        text = "#${group.id}",
                        color = TbcPalette.GoldTop,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                // Mã ID góc trên-trái
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(3.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xCC1A0F07))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "#%03d", group.id),
                        color = TbcPalette.GoldTop,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                // Dấu chấm độ hiếm & số form góc trên-phải
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(rarityColor)
                        .border(1.2.dp, TbcPalette.Ink, RoundedCornerShape(5.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "${group.forms.size}F",
                        color = TbcPalette.Ink,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            // Dải tên Unit đậm dễ đọc ở đáy thẻ
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .background(
                        Brush.verticalGradient(listOf(TbcPalette.CreamTop, TbcPalette.CreamMid))
                    )
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = form.name,
                    color = TbcPalette.Ink,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatFilterModalDialog(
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
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(16.dp))
                .background(TbcPalette.WoodDark)
                .border(3.dp, TbcPalette.Ink, RoundedCornerShape(16.dp))
        ) {
            // Tiêu đề hộp lọc
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(TbcPalette.WoodLight, TbcPalette.WoodMid)))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TbcOutlinedText(
                    text = "BỘ LỌC TRAIT • EFFECT • ABILITY",
                    fontSize = 14.sp,
                    fillColor = TbcPalette.GoldTop,
                    strokeWidthDp = 3.dp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TbcComicActionButton(
                        label = if (includeTalents) "Gồm Talent: BẬT" else "Gồm Talent: TẮT",
                        onClick = onToggleIncludeTalents,
                        topColor = if (includeTalents) TbcPalette.GreenTop else Color(0xFFB0BEC5),
                        botColor = if (includeTalents) TbcPalette.GreenBot else Color(0xFF546E7A),
                        fontSize = 10.sp,
                        modifier = Modifier.height(28.dp)
                    )
                    TbcComicActionButton(
                        label = if (matchAll) "Chế độ: Khớp TẤT CẢ" else "Chế độ: Khớp BẤT KỲ",
                        onClick = onToggleMatchAll,
                        topColor = TbcPalette.BlueTop,
                        botColor = TbcPalette.BlueBot,
                        fontSize = 10.sp,
                        modifier = Modifier.height(28.dp)
                    )
                }
            }

            // Nội dung cuộn chọn Trait / Kiểu đánh / Effect / Ability
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(TbcPalette.CreamTop)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterSectionHeader("1. Trait Target")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FILTERABLE_TRAITS.forEach { trait ->
                        val icon = remember(trait, wikiIconLoader) { wikiIconLoader?.getTraitIcon(trait) }
                        FilterOptionButton(
                            label = trait.label,
                            icon = icon,
                            selected = trait in selectedTraits,
                            onClick = { onToggleTrait(trait) }
                        )
                    }
                }

                FilterSectionHeader("2. Kiểu tấn công")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FILTERABLE_ATTACK_TYPES.forEach { ab ->
                        val icon = remember(ab, wikiIconLoader) { wikiIconLoader?.getAbilityIcon(ab) }
                        FilterOptionButton(
                            label = ab.label,
                            icon = icon,
                            selected = ab in selectedAbilities,
                            onClick = { onToggleAbility(ab) }
                        )
                    }
                }

                FilterSectionHeader("3. Effect & Khống chế")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FILTERABLE_EFFECTS.forEach { ab ->
                        val icon = remember(ab, wikiIconLoader) { wikiIconLoader?.getAbilityIcon(ab) }
                        FilterOptionButton(
                            label = ab.label,
                            icon = icon,
                            selected = ab in selectedAbilities,
                            onClick = { onToggleAbility(ab) }
                        )
                    }
                }

                FilterSectionHeader("4. Ability • Slayer • Miễn nhiễm")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FILTERABLE_ABILITIES.forEach { ab ->
                        val icon = remember(ab, wikiIconLoader) { wikiIconLoader?.getAbilityIcon(ab) }
                        FilterOptionButton(
                            label = ab.label,
                            icon = icon,
                            selected = ab in selectedAbilities,
                            onClick = { onToggleAbility(ab) }
                        )
                    }
                }
            }

            // Thanh nút đáy hộp lọc
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TbcPalette.WoodDark)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TbcComicActionButton(
                    label = "Xóa tất cả",
                    onClick = onClearAll,
                    topColor = TbcPalette.RedTop,
                    botColor = TbcPalette.RedBot,
                    fontSize = 11.5.sp,
                    modifier = Modifier.height(34.dp)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TbcComicActionButton(
                        label = "Áp dụng (Tab hiện tại)",
                        onClick = onDismiss,
                        topColor = TbcPalette.CreamTop,
                        botColor = TbcPalette.CreamBot,
                        textColor = TbcPalette.GoldTop,
                        fontSize = 11.5.sp,
                        modifier = Modifier.height(34.dp)
                    )
                    TbcComicActionButton(
                        label = "Tìm trong ALL",
                        onClick = onSwitchToAllAndClose,
                        topColor = TbcPalette.GoldTop,
                        botColor = TbcPalette.GoldBot,
                        fontSize = 12.sp,
                        modifier = Modifier.height(34.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterSectionHeader(title: String) {
    Text(
        text = title,
        color = TbcPalette.WoodDark,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Black
    )
}

@Composable
private fun FilterOptionButton(
    label: String,
    icon: ImageBitmap?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(
                if (selected) {
                    Brush.verticalGradient(listOf(TbcPalette.GoldTop, TbcPalette.GoldMid))
                } else {
                    Brush.verticalGradient(listOf(Color.White, TbcPalette.CreamMid))
                }
            )
            .border(
                width = if (selected) 2.2.dp else 1.4.dp,
                color = if (selected) TbcPalette.OrangeHot else TbcPalette.WoodMid,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = label,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = label,
            color = TbcPalette.Ink,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
            maxLines = 1
        )
    }
}
