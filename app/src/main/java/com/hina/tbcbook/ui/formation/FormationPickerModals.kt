package com.hina.tbcbook.ui.formation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.ui.common.TbcComicActionButton
import com.hina.tbcbook.ui.common.TbcOutlinedText
import com.hina.tbcbook.ui.common.TbcPalette
import com.hina.tbcbook.ui.lobby.LobbyMediaManager
import com.hina.tbcbook.ui.story.StoryUnitStatsResolver

/**
 * Bảng chọn Đồng Minh Slot (hiển thị dạng icon) khi chạm vào ngẫu nhiên 1 trong 5 slot bên dưới.
 * - Đồng minh chưa có từ ??? (Shop) tạm thời chưa làm nên để trống.
 */
@Composable
fun CatSlotAllyPickerModal(
    targetSlotIndex: Int,
    snapshot: PlayerFormationSnapshot,
    catGroups: List<CatGroup>,
    iconCache: Map<String, ImageBitmap>,
    onEnsureIcon: suspend (Int, Int) -> Unit,
    onEquipCatToSlot: (catId: Int, formIndex: Int) -> Unit,
    onClearTargetSlot: () -> Unit,
    onRequestUnlockNormalCat: (catId: Int) -> Unit,
    onInspectUnit: (catId: Int, formIndex: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(CatStorageRarityTab.NORMAL) }
    val currentSlot = snapshot.catSlots.firstOrNull { it.slotIndex == targetSlotIndex }

    val storageUnits = remember(catGroups, activeTab, snapshot.unlockedCatIds) {
        val baseGroups = if (catGroups.isNotEmpty()) {
            catGroups
        } else {
            (0..5).map { id ->
                val st = StoryUnitStatsResolver.resolveCatLevel1Stats(emptyList(), id, 0)
                CatGroup(
                    id = id,
                    rarity = 0,
                    forms = listOf(
                        com.hina.tbcbook.core.stats.CatForm(
                            id = id,
                            formIndex = 0,
                            name = st.displayName,
                            rarity = 0,
                            curveId = 0,
                            curve = st.growthCurve,
                            baseHp = st.maxHp,
                            hits = st.hits,
                            speed = st.moveSpeed,
                            range = st.attackRange,
                            knockbacks = st.knockbacks,
                            baseCostCh1 = st.summonCost,
                            baseCooldownFrames = (st.cooldownSeconds * 30f).toInt(),
                            backswingFrames = 0,
                            tbaFrames = st.tbaFrames,
                            baseAttackFrequency = st.tbaFrames
                        )
                    )
                )
            }
        }

        val visibleInTab = baseGroups.filter { grp ->
            grp.rarity == activeTab.rarityCode &&
                FormationRules.shouldShowInCatStorage(grp, snapshot.unlockedCatIds, baseGroups)
        }

        if (activeTab == CatStorageRarityTab.NORMAL) {
            FormationRules.sortNormalCatsWithBirdFirst(visibleInTab, snapshot.unlockedCatIds)
        } else {
            visibleInTab.sortedBy { it.id }
        }
    }

    LaunchedEffect(storageUnits) {
        storageUnits.take(80).forEach { grp ->
            onEnsureIcon(grp.id, 0)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB80E0703))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .fillMaxHeight(0.82f)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(listOf(TbcPalette.WoodMid, TbcPalette.WoodDark))
                )
                .border(3.dp, TbcPalette.GoldMid, RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Tiêu đề bảng + Nút Gỡ ô hiện tại + Nút Đóng
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(TbcPalette.GoldMid)
                            .border(1.8.dp, TbcPalette.Ink, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "SLOT ${targetSlotIndex + 1}",
                            color = TbcPalette.Ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    TbcOutlinedText(
                        text = "CHỌN ĐỒNG MINH SLOT",
                        fontSize = 14.sp,
                        fillColor = TbcPalette.GoldTop,
                        strokeWidthDp = 2.8.dp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (currentSlot?.isOccupied == true) {
                        TbcComicActionButton(
                            label = "GỠ KHỎI SLOT",
                            onClick = onClearTargetSlot,
                            topColor = TbcPalette.RedTop,
                            botColor = TbcPalette.RedBot,
                            textColor = Color.White,
                            fontSize = 10.sp,
                            cornerRadius = 8.dp,
                            horizontalPadding = 10.dp,
                            modifier = Modifier.height(30.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(TbcPalette.RedBot)
                            .border(2.dp, TbcPalette.Ink, CircleShape)
                            .clickable {
                                LobbyMediaManager.playButtonClick(context)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✕", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    }
                }
            }

            // Thanh Tab độ hiếm
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(CatStorageRarityTab.entries) { tab ->
                    val isSelected = activeTab == tab
                    val tabColor = TbcPalette.rarityColor(tab.rarityCode)
                    Box(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) tabColor else TbcPalette.PanelDark)
                            .border(
                                width = if (isSelected) 2.2.dp else 1.4.dp,
                                color = if (isSelected) TbcPalette.Ink else tabColor.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                LobbyMediaManager.playButtonClick(context)
                                activeTab = tab
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            color = if (isSelected) TbcPalette.Ink else TbcPalette.CreamTop,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            // Lưới Icon Đồng Minh Slot đang có
            if (storageUnits.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x66120803))
                        .border(1.5.dp, TbcPalette.CreamBot.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Chưa có đồng minh nào ở mục ${activeTab.label}",
                        color = TbcPalette.CreamBot.copy(alpha = 0.78f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 86.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x66120803))
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(storageUnits, key = { it.id }) { grp ->
                        val isUnlocked = grp.id in snapshot.unlockedCatIds
                        val equippedIdx = snapshot.catSlots.indexOfFirst { it.catId == grp.id }
                        val preferredForm = if (equippedIdx >= 0) {
                            snapshot.catSlots[equippedIdx].formIndex
                        } else {
                            0
                        }
                        val iconBmp = iconCache["${grp.id}_$preferredForm"] ?: iconCache["${grp.id}_0"]
                        val unitName = grp.forms.getOrNull(preferredForm)?.name
                            ?: grp.forms.firstOrNull()?.name
                            ?: "#${grp.id}"

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (equippedIdx == targetSlotIndex) Color(0x5500C853)
                                    else Color(0x881E120B)
                                )
                                .border(
                                    width = if (equippedIdx == targetSlotIndex) 2.dp else 1.2.dp,
                                    color = if (equippedIdx == targetSlotIndex) TbcPalette.GreenTop
                                    else TbcPalette.GoldMid.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    if (!isUnlocked && activeTab == CatStorageRarityTab.NORMAL) {
                                        LobbyMediaManager.playButtonClick(context)
                                        onRequestUnlockNormalCat(grp.id)
                                    } else if (isUnlocked) {
                                        LobbyMediaManager.playEquipSfx(context)
                                        onEquipCatToSlot(grp.id, preferredForm)
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 5.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(50.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (iconBmp != null) {
                                    Image(
                                        bitmap = iconBmp,
                                        contentDescription = unitName,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .alpha(if (isUnlocked) 1f else 0.42f)
                                    )
                                } else {
                                    Text(
                                        text = "#${grp.id}",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }

                                if (equippedIdx >= 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(TbcPalette.GreenBot)
                                            .border(1.dp, TbcPalette.Ink, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 0.5.dp)
                                    ) {
                                        Text(
                                            text = "S${equippedIdx + 1}",
                                            color = Color.White,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                            }

                            Text(
                                text = unitName,
                                color = if (isUnlocked) Color.White else TbcPalette.CreamBot,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )

                            if (!isUnlocked && activeTab == CatStorageRarityTab.NORMAL) {
                                Text(
                                    text = "🔒 5,000 XP",
                                    color = TbcPalette.GoldTop,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Black
                                )
                            } else {
                                Text(
                                    text = "Chi tiết",
                                    color = TbcPalette.BlueTop,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        LobbyMediaManager.playButtonClick(context)
                                        onInspectUnit(grp.id, preferredForm)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Bảng chọn Nhân Vật Đồng Minh đứng khi chạm vào 1 trong 3 nhân vật ở trung tâm màn hình
 */
@Composable
fun HeroAllyPickerModal(
    targetHeroSlotIndex: Int,
    snapshot: PlayerFormationSnapshot,
    catGroups: List<CatGroup>,
    iconCache: Map<String, ImageBitmap>,
    playerUsername: String,
    onEquipHeroToSlot: (catId: Int, formIndex: Int) -> Unit,
    onClearHeroSlot: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val targetSlot = snapshot.heroSlots.firstOrNull { it.slotIndex == targetHeroSlotIndex }
    val selectableHeroes = remember(snapshot.unlockedCatIds, catGroups) {
        FormationRules.resolveSelectableHeroPool(snapshot.unlockedCatIds, catGroups)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB80E0703))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(420.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(listOf(TbcPalette.WoodMid, TbcPalette.WoodDark))
                )
                .border(3.dp, TbcPalette.GoldMid, RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val title = when (targetHeroSlotIndex) {
                    FormationRules.HERO_SLOT_LEFT -> "ĐỔI ĐỒNG MINH Ô TRÁI"
                    FormationRules.HERO_SLOT_CENTER -> "ĐỔI NHÂN VẬT TRUNG TÂM"
                    else -> "ĐỔI ĐỒNG MINH Ô PHẢI"
                }
                TbcOutlinedText(
                    text = title,
                    fontSize = 14.sp,
                    fillColor = TbcPalette.GoldTop,
                    strokeWidthDp = 2.8.dp
                )

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(TbcPalette.RedBot)
                        .border(2.dp, TbcPalette.Ink, CircleShape)
                        .clickable {
                            LobbyMediaManager.playButtonClick(context)
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("✕", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                selectableHeroes.forEach { (heroId, heroForm) ->
                    val isEquippedHere = targetSlot?.catId == heroId && targetSlot.formIndex == heroForm
                    val equippedElsewhere = snapshot.heroSlots.any {
                        it.slotIndex != targetHeroSlotIndex && it.catId == heroId
                    }
                    val iconBmp = iconCache["${heroId}_$heroForm"] ?: iconCache["${heroId}_0"]
                    val grp = catGroups.firstOrNull { it.id == heroId }
                    val rawName = grp?.forms?.getOrNull(heroForm)?.name
                        ?: grp?.forms?.firstOrNull()?.name
                        ?: if (heroId == FormationRules.DEFAULT_BAHAMUT_ID) "Crazed Bahamut Cat" else "Eva Unit-02"
                    val displayTitle = if (heroId == FormationRules.DEFAULT_BAHAMUT_ID) {
                        "$playerUsername ($rawName)"
                    } else {
                        rawName
                    }
                    val stats = remember(catGroups, heroId, heroForm) {
                        StoryUnitStatsResolver.resolveCatLevel1Stats(catGroups, heroId, heroForm)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                if (isEquippedHere) Color(0x6600C853) else Color(0x991A0F07)
                            )
                            .border(
                                width = if (isEquippedHere) 2.4.dp else 1.6.dp,
                                color = if (isEquippedHere) TbcPalette.GreenTop else TbcPalette.GoldMid.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(11.dp)
                            )
                            .clickable {
                                LobbyMediaManager.playEquipSfx(context)
                                onEquipHeroToSlot(heroId, heroForm)
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(50.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (iconBmp != null) {
                                Image(
                                    bitmap = iconBmp,
                                    contentDescription = displayTitle,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text("#$heroId", color = Color.White, fontWeight = FontWeight.Black)
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayTitle,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Lv.1 • HP ${stats.maxHp} • ATK ${stats.primaryDamage}",
                                color = TbcPalette.CreamTop,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = when {
                                isEquippedHere -> "ĐANG ĐỨNG"
                                equippedElsewhere -> "HOÁN ĐỔI"
                                else -> "LẮP VÀO"
                            },
                            color = if (isEquippedHere) TbcPalette.GreenTop else TbcPalette.GoldTop,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            if (targetSlot?.isOccupied == true && snapshot.equippedHeroCount > 1) {
                TbcComicActionButton(
                    label = "GỠ KHỎI VỊ TRÍ NÀY",
                    onClick = onClearHeroSlot,
                    topColor = TbcPalette.RedTop,
                    botColor = TbcPalette.RedBot,
                    textColor = Color.White,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                )
            }
        }
    }
}

/**
 * Hộp thoại mở khóa mèo Normal bằng 5,000 XP
 */
@Composable
fun UnlockNormalCatModal(
    catId: Int,
    unitName: String,
    totalXp: Int,
    iconBmp: ImageBitmap?,
    onConfirmBuy: () -> Unit,
    onDismiss: () -> Unit
) {
    val cost = FormationRules.getNormalCatUnlockCost(catId)
    val canAfford = totalXp >= cost

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB80E0703))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(340.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(TbcPalette.WoodMid, TbcPalette.WoodDark)))
                .border(2.8.dp, TbcPalette.GoldMid, RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TbcOutlinedText(
                text = "MỞ KHÓA ĐỒNG MINH",
                fontSize = 15.sp,
                fillColor = TbcPalette.GoldTop,
                strokeWidthDp = 2.8.dp
            )

            if (iconBmp != null) {
                Image(
                    bitmap = iconBmp,
                    contentDescription = unitName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(66.dp)
                )
            }

            Text(
                text = unitName,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black
            )

            Text(
                text = "Chi phí mở khóa: 5,000 XP (Chỉ số cố định Lv.1 gốc)",
                color = TbcPalette.CreamTop,
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TbcComicActionButton(
                    label = "HỦY",
                    onClick = onDismiss,
                    topColor = Color(0xFF90A4AE),
                    botColor = Color(0xFF455A64),
                    fontSize = 11.5.sp,
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                )
                TbcComicActionButton(
                    label = if (canAfford) "MUA • 5,000 XP" else "KHÔNG ĐỦ XP",
                    onClick = onConfirmBuy,
                    enabled = canAfford,
                    topColor = TbcPalette.GoldTop,
                    botColor = TbcPalette.GoldBot,
                    fontSize = 11.5.sp,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(36.dp)
                )
            }
        }
    }
}

/**
 * Hộp thoại xem chỉ số Level 1 gốc & đổi Form
 */
@Composable
fun UnitStatsFormInspectModal(
    catId: Int,
    formIndex: Int,
    catGroups: List<CatGroup>,
    iconCache: Map<String, ImageBitmap>,
    onEnsureIcon: suspend (Int, Int) -> Unit,
    onChangeForm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val grp = catGroups.firstOrNull { it.id == catId }
    val formsCount = (grp?.forms?.size ?: 1).coerceAtLeast(1)
    val safeForm = formIndex.coerceIn(0, formsCount - 1)
    val stats = remember(catGroups, catId, safeForm) {
        StoryUnitStatsResolver.resolveCatLevel1Stats(catGroups, catId, safeForm)
    }
    val iconBmp = iconCache["${catId}_$safeForm"] ?: iconCache["${catId}_0"]

    LaunchedEffect(catId, safeForm) {
        onEnsureIcon(catId, safeForm)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB80E0703))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(360.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(TbcPalette.WoodMid, TbcPalette.WoodDark)))
                .border(2.8.dp, TbcPalette.GoldMid, RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TbcOutlinedText(
                    text = "${stats.displayName} (Lv.1)",
                    fontSize = 13.5.sp,
                    fillColor = TbcPalette.GoldTop,
                    strokeWidthDp = 2.6.dp
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(TbcPalette.RedBot)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("✕", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            }

            if (iconBmp != null) {
                Image(
                    bitmap = iconBmp,
                    contentDescription = stats.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(64.dp)
                )
            }

            Text(
                text = "HP: ${stats.maxHp} • ATK: ${stats.primaryDamage} • Range: ${stats.attackRange} • Cost: $${stats.summonCost}",
                color = TbcPalette.CreamTop,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            if (formsCount > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (f in 0 until formsCount.coerceAtMost(4)) {
                        val selected = f == safeForm
                        TbcComicActionButton(
                            label = "Form ${f + 1}",
                            onClick = { onChangeForm(f) },
                            topColor = if (selected) TbcPalette.GoldTop else TbcPalette.CreamTop,
                            botColor = if (selected) TbcPalette.GoldBot else TbcPalette.CreamBot,
                            textColor = if (selected) Color.White else TbcPalette.Ink,
                            fontSize = 10.sp,
                            cornerRadius = 7.dp,
                            horizontalPadding = 10.dp,
                            modifier = Modifier.height(30.dp)
                        )
                    }
                }
            }
        }
    }
}
