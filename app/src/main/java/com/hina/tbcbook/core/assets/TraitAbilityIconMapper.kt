package com.hina.tbcbook.core.assets

import com.hina.tbcbook.core.stats.CatForm
import com.hina.tbcbook.core.stats.EnemyUnit
import java.util.Locale

enum class TraitIconKey(val label: String, val fileAliases: List<String>) {
    RED("Red", listOf("redtraiticon", "red_trait_icon", "red")),
    FLOATING("Floating", listOf("floatingtraiticon", "floating_trait_icon", "floating")),
    BLACK("Black", listOf("blacktraiticon", "black_trait_icon", "black")),
    METAL("Metal", listOf("metaltraiticon", "metal_trait_icon", "metal")),
    ANGEL("Angel", listOf("angeltraiticon", "angel_trait_icon", "angel")),
    ALIEN("Alien", listOf("alientraiticon", "alien_trait_icon", "alien")),
    ZOMBIE("Zombie", listOf("zombietraiticon", "zombie_trait_icon", "zombie")),
    RELIC("Relic", listOf("relictraiticon", "relic_trait_icon", "relic")),
    AKU("Aku", listOf("akutraiticon", "aku_trait_icon", "aku")),
    TRAITLESS("Traitless", listOf("traitlesstraiticon", "traitless_trait_icon", "traitless", "white")),
    BEHEMOTH("Behemoth", listOf("behemothtraiticon", "beasttraiticon", "beautraiticon", "behemoth")),
    COLOSSUS("Colossus", listOf("colossustraiticon", "barontraiticon", "colossus")),
    SAGE("Sage", listOf("sagetraiticon", "sage_trait_icon", "sage")),
    WITCH("Witch", listOf("witchtraiticon", "witch_trait_icon", "witch")),
    EVA_ANGEL("EVA Angel", listOf("evaangeltraiticon", "eva_angel_trait_icon", "evaangel")),
    SUPERVILLAIN("Supervillain", listOf("kaijintraiticon", "supervillaintraiticon", "kaijin"))
}

enum class AbilityIconKey(val label: String, val fileAliases: List<String>) {
    // Kiểu tấn công
    SINGLE_TARGET("Single Target", listOf("single_target", "singletarget", "single_attack")),
    AREA_ATTACK("Area Attack", listOf("area_attack", "areaattack")),
    LONG_DISTANCE("Long Distance", listOf("long_distance", "longdistance")),
    OMNI_STRIKE("Omni Strike", listOf("omni_strike", "omnistrike")),
    MULTI_HIT("Multi-Hit", listOf("multi_hit", "multihit")),
    ATTACKS_ONLY("Target Only", listOf("attacks_only", "attacksonly", "target_only")),

    // Nhân sát thương / chống chịu theo hệ
    STRONG_AGAINST("Strong Against", listOf("strong_against", "strongagainst", "strong")),
    MASSIVE_DAMAGE("Massive Damage", listOf("massive_damage", "massivedamage")),
    INSANE_DAMAGE("Insane Damage", listOf("insane_damage", "insanedamage")),
    RESISTANT("Resistant", listOf("resistant", "tough")),
    INSANELY_TOUGH("Insanely Tough", listOf("insanely_tough", "insanelytough")),
    BASE_DESTROYER("Base Destroyer", listOf("base_destroyer", "basedestroyer")),
    METAL_TRAIT_ABILITY("Metal", listOf("metal", "metallic")),

    // Khống chế & sát thương đặc biệt
    KNOCKBACK("Knockback", listOf("knockback")),
    FREEZE("Freeze", listOf("freeze")),
    SLOW("Slow", listOf("slow")),
    WEAKEN("Weaken", listOf("weaken")),
    CURSE("Curse", listOf("curse")),
    WARP("Warp", listOf("warp")),
    TOXIC("Toxic", listOf("toxic")),
    CRITICAL("Critical", listOf("critical", "crit")),
    SAVAGE_BLOW("Savage Blow", listOf("savage_blow", "savageblow")),
    STRENGTHEN("Strengthen", listOf("strengthen")),
    SURVIVE("Survive", listOf("survive", "survive_lethal")),
    DODGE("Dodge", listOf("dodge", "dodge_attack")),
    EXTRA_MONEY("Extra Money", listOf("extra_money", "extramoney", "double_bounty")),
    ZOMBIE_KILLER("Zombie Killer", listOf("zombie_killer", "zombiekiller")),
    SOULSTRIKE("Soulstrike", listOf("soulstrike", "soul_strike")),
    BARRIER("Barrier", listOf("barrier")),
    BARRIER_BREAKER("Barrier Breaker", listOf("barrier_breaker", "barrierbreaker")),
    AKU_SHIELD("Aku Shield", listOf("aku_shield", "akushield", "shield")),
    SHIELD_PIERCE("Shield Piercing", listOf("shield_piercing", "shieldpiercing", "shield_pierce", "shield_breaker")),
    WAVE("Wave", listOf("wave_attack", "waveattack", "wave")),
    MINI_WAVE("Mini-Wave", listOf("mini_wave", "miniwave")),
    WAVE_BLOCKER("Wave Blocker", listOf("wave_blocker", "waveblocker", "wave_shield", "waveshield")),
    SURGE("Surge", listOf("surge_attack", "surgeattack", "surge")),
    MINI_SURGE("Mini-Surge", listOf("mini_surge", "minisurge")),
    COUNTER_SURGE("Counter-Surge", listOf("counter_surge", "countersurge")),
    DEATH_SURGE("Death Surge", listOf("death_surge", "deathsurge")),
    EXPLOSION("Explosion", listOf("explosion", "blast", "explosion_attack")),
    CONJURE("Conjure", listOf("conjure", "spirit", "summon")),
    BURROW("Burrow", listOf("burrow")),
    REVIVE("Revive", listOf("revive")),
    KAMIKAZE("Kamikaze", listOf("kamikaze")),

    // Slayer / Killer
    BEHEMOTH_SLAYER("Behemoth Slayer", listOf("behemoth_slayer", "behemothslayer", "beast_slayer")),
    COLOSSUS_SLAYER("Colossus Slayer", listOf("colossus_slayer", "colossusslayer", "baronkillerability", "baron_killer")),
    SAGE_SLAYER("Sage Slayer", listOf("sage_slayer", "sageslayer")),
    WITCH_KILLER("Witch Killer", listOf("witch_killer", "witchkiller")),
    EVA_ANGEL_KILLER("EVA Angel Killer", listOf("eva_angel_killer", "evaangelkiller", "epicability2")),
    SUPERVILLAIN_SLAYER("Supervillain Slayer", listOf("supervillain_slayer", "kaijin_slayer", "kaijinslayer")),

    // Miễn nhiễm (Immunity)
    IMMUNE_KNOCKBACK("Immune to Knockback", listOf("knockback_immunity", "immune_to_knockback", "knockbackimmunity")),
    IMMUNE_FREEZE("Immune to Freeze", listOf("freeze_immunity", "immune_to_freeze", "freezeimmunity")),
    IMMUNE_SLOW("Immune to Slow", listOf("slow_immunity", "immune_to_slow", "slowimmunity")),
    IMMUNE_WEAKEN("Immune to Weaken", listOf("weaken_immunity", "immune_to_weaken", "weakenimmunity")),
    IMMUNE_CURSE("Immune to Curse", listOf("curse_immunity", "immune_to_curse", "curseimmunity", "epicability1")),
    IMMUNE_WARP("Warp Blocker", listOf("warp_blocker", "warp_immunity", "immune_to_warp", "warpblocker")),
    IMMUNE_TOXIC("Immune to Toxic", listOf("toxic_immunity", "immune_to_toxic", "toxicimmunity")),
    IMMUNE_WAVE("Immune to Waves", listOf("immune_to_waves", "wave_immunity", "immunetowaves")),
    IMMUNE_SURGE("Immune to Surge", listOf("surge_immunity", "immune_to_surge", "surgeimmunity")),
    IMMUNE_EXPLOSION("Immune to Explosion", listOf("explosion_immunity", "immune_to_explosion", "blast_immunity")),
    IMMUNE_BOSS_WAVE("Immune to Boss Wave", listOf("immune_to_boss_shockwave", "boss_wave_immunity", "shockwave_immunity")),

    // Kháng hiệu ứng & Talent chỉ số
    RESIST_KNOCKBACK("Resist Knockback", listOf("resist_knockback", "improvedknockbackability", "improved_knockback")),
    RESIST_FREEZE("Resist Freeze", listOf("resist_freeze", "resistfreeze")),
    RESIST_SLOW("Resist Slow", listOf("resist_slow", "resistslow")),
    RESIST_WEAKEN("Resist Weaken", listOf("resist_weaken", "resistweaken")),
    RESIST_CURSE("Resist Curse", listOf("resist_curse", "resistcurse")),
    RESIST_WAVE("Resist Waves", listOf("resist_wave", "resist_waves", "resistwave")),
    RESIST_SURGE("Resist Surge", listOf("resist_surge", "resistsurge")),
    RESIST_TOXIC("Resist Toxic", listOf("resist_toxic", "resisttoxic")),
    ATTACK_UP("Attack Up", listOf("attackupability", "attack_up", "atk_up")),
    DEFENSE_UP("Defense Up", listOf("defenseupability", "defense_up", "hp_up")),
    MOVE_SPEED_UP("Move Speed Up", listOf("move_speed_up", "movespeedup", "speedupability")),
    COST_DOWN("Cost Down", listOf("costdownability", "cost_down")),
    RECHARGE_DOWN("Recover Speed Up", listOf("attackfrequpability", "recover_speed_up", "recharge_down"))
}

data class UnitBadgeSet(
    val traits: List<TraitIconKey>,
    val abilities: List<AbilityIconKey>
)

object TraitAbilityIconMapper {

    fun resolveTraits(traitNames: List<String>): List<TraitIconKey> {
        val out = LinkedHashSet<TraitIconKey>()
        for (raw in traitNames) {
            resolveSingleTrait(raw)?.let { out.add(it) }
        }
        return out.toList()
    }

    fun resolveSingleTrait(raw: String): TraitIconKey? {
        val s = raw.trim().lowercase(Locale.US)
        if (s.isEmpty()) return null
        return when {
            "eva" in s -> TraitIconKey.EVA_ANGEL
            "red" in s -> TraitIconKey.RED
            "float" in s -> TraitIconKey.FLOATING
            "black" in s -> TraitIconKey.BLACK
            "metal" in s -> TraitIconKey.METAL
            "angel" in s -> TraitIconKey.ANGEL
            "alien" in s -> TraitIconKey.ALIEN
            "zombie" in s -> TraitIconKey.ZOMBIE
            "relic" in s -> TraitIconKey.RELIC
            "aku" in s -> TraitIconKey.AKU
            "traitless" in s || "white" in s || "none" == s -> TraitIconKey.TRAITLESS
            "behemoth" in s || "beast" in s -> TraitIconKey.BEHEMOTH
            "colossus" in s || "baron" in s -> TraitIconKey.COLOSSUS
            "sage" in s -> TraitIconKey.SAGE
            "witch" in s -> TraitIconKey.WITCH
            "supervillain" in s || "kaijin" in s -> TraitIconKey.SUPERVILLAIN
            else -> null
        }
    }

    fun resolveCatBadges(
        cat: CatForm,
        effectiveTraits: List<String>,
        activeTalentEffects: List<String> = emptyList(),
        includeAttackShape: Boolean = true
    ): UnitBadgeSet {
        val traitList = resolveTraits(effectiveTraits)
        val combinedAbilities = buildList {
            addAll(cat.abilities)
            addAll(activeTalentEffects)
        }
        val abilityList = resolveAbilities(
            abilityTexts = combinedAbilities,
            isAreaAttack = cat.isAreaAttack,
            isLongDistance = cat.isLongDistance,
            isOmniStrike = cat.isOmniStrike,
            hitCount = cat.hits.size,
            includeAttackShape = includeAttackShape
        )
        return UnitBadgeSet(traits = traitList, abilities = abilityList)
    }

    fun resolveEnemyBadges(
        enemy: EnemyUnit,
        includeAttackShape: Boolean = true
    ): UnitBadgeSet {
        val traitList = resolveTraits(enemy.traits)
        val abilityList = resolveAbilities(
            abilityTexts = enemy.abilities,
            isAreaAttack = enemy.isAreaAttack,
            isLongDistance = enemy.isLongDistance,
            isOmniStrike = enemy.isOmniStrike,
            hitCount = enemy.hits.size,
            includeAttackShape = includeAttackShape
        )
        return UnitBadgeSet(traits = traitList, abilities = abilityList)
    }

    fun resolveAbilities(
        abilityTexts: List<String>,
        isAreaAttack: Boolean,
        isLongDistance: Boolean,
        isOmniStrike: Boolean,
        hitCount: Int,
        includeAttackShape: Boolean = true
    ): List<AbilityIconKey> {
        val out = LinkedHashSet<AbilityIconKey>()
        if (includeAttackShape) {
            out.add(if (isAreaAttack) AbilityIconKey.AREA_ATTACK else AbilityIconKey.SINGLE_TARGET)
            if (isLongDistance) out.add(AbilityIconKey.LONG_DISTANCE)
            if (isOmniStrike) out.add(AbilityIconKey.OMNI_STRIKE)
            if (hitCount > 1) out.add(AbilityIconKey.MULTI_HIT)
        }
        for (raw in abilityTexts) {
            resolveSingleAbility(raw)?.let { out.add(it) }
        }
        return out.toList()
    }

    fun resolveSingleAbility(rawText: String): AbilityIconKey? {
        val s = rawText.trim().lowercase(Locale.US)
        if (s.isEmpty()) return null

        // 1. Nhóm miễn nhiễm (Immune / Blocker) — kiểm tra trước để không nhầm với hiệu ứng gây ra
        if ("immune" in s || "immunity" in s || "blocker" in s) {
            return when {
                "wave blocker" in s || "wave shield" in s -> AbilityIconKey.WAVE_BLOCKER
                "boss" in s && "wave" in s -> AbilityIconKey.IMMUNE_BOSS_WAVE
                "wave" in s -> AbilityIconKey.IMMUNE_WAVE
                "surge" in s -> AbilityIconKey.IMMUNE_SURGE
                "explosion" in s || "blast" in s -> AbilityIconKey.IMMUNE_EXPLOSION
                "freeze" in s -> AbilityIconKey.IMMUNE_FREEZE
                "slow" in s -> AbilityIconKey.IMMUNE_SLOW
                "weaken" in s -> AbilityIconKey.IMMUNE_WEAKEN
                "knockback" in s || "kb" in s -> AbilityIconKey.IMMUNE_KNOCKBACK
                "curse" in s -> AbilityIconKey.IMMUNE_CURSE
                "warp" in s -> AbilityIconKey.IMMUNE_WARP
                "toxic" in s -> AbilityIconKey.IMMUNE_TOXIC
                else -> null
            }
        }

        // 2. Nhóm kháng hiệu ứng (Resist CC / Wave / Surge) — phân biệt rõ với "Resistant" theo hệ
        if (s.startsWith("resist ") || s.contains("resist ")) {
            return when {
                "freeze" in s -> AbilityIconKey.RESIST_FREEZE
                "slow" in s -> AbilityIconKey.RESIST_SLOW
                "weaken" in s -> AbilityIconKey.RESIST_WEAKEN
                "knockback" in s -> AbilityIconKey.RESIST_KNOCKBACK
                "curse" in s -> AbilityIconKey.RESIST_CURSE
                "wave" in s -> AbilityIconKey.RESIST_WAVE
                "surge" in s -> AbilityIconKey.RESIST_SURGE
                "toxic" in s -> AbilityIconKey.RESIST_TOXIC
                else -> null
            }
        }

        // 3. Hiệu ứng nhân sát thương / chống chịu / slayer
        return when {
            "insane damage" in s -> AbilityIconKey.INSANE_DAMAGE
            "massive damage" in s -> AbilityIconKey.MASSIVE_DAMAGE
            "insanely tough" in s -> AbilityIconKey.INSANELY_TOUGH
            "resistant" in s -> AbilityIconKey.RESISTANT
            "strong" in s -> AbilityIconKey.STRONG_AGAINST
            "attacks only" in s || "target only" in s -> AbilityIconKey.ATTACKS_ONLY
            "base destroyer" in s -> AbilityIconKey.BASE_DESTROYER

            "behemoth slayer" in s -> AbilityIconKey.BEHEMOTH_SLAYER
            "colossus slayer" in s || "baron killer" in s -> AbilityIconKey.COLOSSUS_SLAYER
            "sage slayer" in s -> AbilityIconKey.SAGE_SLAYER
            "witch killer" in s -> AbilityIconKey.WITCH_KILLER
            "eva" in s && "killer" in s -> AbilityIconKey.EVA_ANGEL_KILLER
            "kaijin" in s || "supervillain" in s -> AbilityIconKey.SUPERVILLAIN_SLAYER

            // 4. Sóng / Surge / Nổ / Conjure
            "mini-wave" in s || "mini wave" in s -> AbilityIconKey.MINI_WAVE
            "wave" in s -> AbilityIconKey.WAVE
            "counter-surge" in s || "counter surge" in s -> AbilityIconKey.COUNTER_SURGE
            "death surge" in s || "deathsurge" in s -> AbilityIconKey.DEATH_SURGE
            "mini-surge" in s || "mini surge" in s -> AbilityIconKey.MINI_SURGE
            "surge" in s -> AbilityIconKey.SURGE
            "explosion" in s || "blast" in s -> AbilityIconKey.EXPLOSION
            "conjure" in s || "spirit" in s -> AbilityIconKey.CONJURE

            // 5. Barrier / Shield / Zombie / Combat procs
            "barrier breaker" in s -> AbilityIconKey.BARRIER_BREAKER
            "barrier" in s -> AbilityIconKey.BARRIER
            "shield pierc" in s || "shield break" in s -> AbilityIconKey.SHIELD_PIERCE
            "aku shield" in s || "shield" in s -> AbilityIconKey.AKU_SHIELD
            "zombie killer" in s -> AbilityIconKey.ZOMBIE_KILLER
            "soulstrike" in s || "soul strike" in s -> AbilityIconKey.SOULSTRIKE
            "savage blow" in s -> AbilityIconKey.SAVAGE_BLOW
            "crit" in s -> AbilityIconKey.CRITICAL
            "strengthen" in s -> AbilityIconKey.STRENGTHEN
            "survive" in s -> AbilityIconKey.SURVIVE
            "dodge" in s -> AbilityIconKey.DODGE
            "extra money" in s || "bounty" in s -> AbilityIconKey.EXTRA_MONEY
            "knockback" in s -> AbilityIconKey.KNOCKBACK
            "freeze" in s -> AbilityIconKey.FREEZE
            "slow" in s -> AbilityIconKey.SLOW
            "weaken" in s -> AbilityIconKey.WEAKEN
            "curse" in s -> AbilityIconKey.CURSE
            "warp" in s -> AbilityIconKey.WARP
            "toxic" in s -> AbilityIconKey.TOXIC
            "burrow" in s -> AbilityIconKey.BURROW
            "revive" in s -> AbilityIconKey.REVIVE
            "kamikaze" in s -> AbilityIconKey.KAMIKAZE
            "metal" == s || "metallic" in s -> AbilityIconKey.METAL_TRAIT_ABILITY

            // 6. Nhóm Talent chỉ số
            "attack buff" in s || "attack up" in s -> AbilityIconKey.ATTACK_UP
            "defense buff" in s || "defense up" in s -> AbilityIconKey.DEFENSE_UP
            "move speed" in s -> AbilityIconKey.MOVE_SPEED_UP
            "cost down" in s -> AbilityIconKey.COST_DOWN
            "recover speed" in s || "recharge" in s -> AbilityIconKey.RECHARGE_DOWN
            else -> null
        }
    }
}
