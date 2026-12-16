package com.hina.tbcbook.ui.story

import kotlin.math.abs
import kotlin.random.Random

/**
 * Vai trò hành vi của đồng minh ngoài slot:
 * - COMBAT_ALLY: Đồng minh chiến đấu (đi dạo tự do khi rảnh, tự vào tầm đánh khi thấy địch, đuổi theo khi sắp khuất màn hình).
 * - TUTORIAL_GUIDE: Nhân vật hướng dẫn (đứng yên quan sát, không tấn công, chỉ đuổi theo khi sắp khuất màn hình).
 */
enum class AllyBehaviorRole {
    COMBAT_ALLY,
    TUTORIAL_GUIDE
}

/**
 * Trạng thái AI nội tại của đồng minh ngoài slot
 */
enum class AllyAiMode {
    TUTORIAL_IDLE,
    WANDER,
    CHASE_HERO,
    COMBAT_ENGAGE
}

/**
 * Trạng thái vận hành thời gian thực của một đồng minh ngoài slot
 */
data class StoryAllyRuntimeState(
    val id: String,
    val role: AllyBehaviorRole,
    val stats: StoryUnitStats,
    val worldX: Float,
    val currentHp: Int = stats.maxHp,
    val remainingKbs: Int = stats.knockbacks,
    val combatState: UnitCombatState = UnitCombatState.IDLE,
    val aiMode: AllyAiMode = if (role == AllyBehaviorRole.TUTORIAL_GUIDE) {
        AllyAiMode.TUTORIAL_IDLE
    } else {
        AllyAiMode.WANDER
    },
    val facingRight: Boolean = true,
    val animFrame: Float = 0f,
    val tbaTimerFrames: Float = 0f,
    val firedHitIndices: Set<Int> = emptySet(),
    val knockbackTimerFrames: Float = 0f,
    val hitFlashFrames: Float = 0f,
    val wanderTargetX: Float? = null,
    val idleWaitSec: Float = 0.8f
) {
    val isAlive: Boolean
        get() = currentHp > 0 && combatState != UnitCombatState.DYING
}

/**
 * Sự kiện đòn đánh của đồng minh trúng mục tiêu trong frame hiện tại
 */
data class AllyAttackHitEvent(
    val allyId: String,
    val targetEnemyIndices: List<Int>,
    val rawDamage: Int
)

/**
 * Kết quả cập nhật 1 tick của đồng minh ngoài slot
 */
data class StoryAllyStepResult(
    val state: StoryAllyRuntimeState,
    val hitEvents: List<AllyAttackHitEvent>
)

/**
 * Kết quả khi đồng minh ngoài slot nhận sát thương
 */
data class AllyDamageResult(
    val state: StoryAllyRuntimeState,
    val appliedDamage: Int,
    val triggeredKnockback: Boolean,
    val triggeredDeath: Boolean
)

/**
 * Lõi điều khiển hành vi & animation đồng minh ngoài slot (tái sử dụng cho mọi màn chơi & tutorial)
 */
object StoryAllyBehaviorEngine {

    // Khoảng cách đệm từ mép màn hình để kích hoạt đuổi theo nhân vật chính (tránh khuất hẳn)
    private const val OFFSCREEN_TRIGGER_MARGIN_UNITS = 28f

    // Khoảng cách đệm trong màn hình khi đi dạo ngẫu nhiên (không tự đi sát mép màn hình)
    private const val WANDER_SCREEN_PADDING_UNITS = 115f

    // Sai số chấp nhận khi đã chạy về tới phía sau nhân vật chính
    private const val CHASE_ARRIVAL_TOLERANCE_UNITS = 22f

    // Tỷ lệ quy đổi moveSpeed sang đơn vị thế giới / giây
    private const val MOVE_SPEED_TO_WORLD_UNITS_PER_SEC = 16f

    /**
     * Khởi tạo trạng thái ban đầu cho đồng minh ngoài slot
     */
    fun createInitialState(
        id: String,
        role: AllyBehaviorRole,
        stats: StoryUnitStats,
        spawnX: Float,
        facingRight: Boolean = true
    ): StoryAllyRuntimeState {
        return StoryAllyRuntimeState(
            id = id,
            role = role,
            stats = stats,
            worldX = spawnX.coerceIn(WORLD_MIN_X, WORLD_MAX_X),
            currentHp = stats.maxHp,
            remainingKbs = stats.knockbacks,
            combatState = UnitCombatState.IDLE,
            aiMode = if (role == AllyBehaviorRole.TUTORIAL_GUIDE) {
                AllyAiMode.TUTORIAL_IDLE
            } else {
                AllyAiMode.WANDER
            },
            facingRight = facingRight,
            idleWaitSec = 0.6f + Random.nextFloat() * 0.8f
        )
    }

    /**
     * Áp dụng sát thương, kích hoạt Knockback hoặc K.O cho đồng minh ngoài slot
     */
    fun applyDamage(
        current: StoryAllyRuntimeState,
        rawDamage: Int
    ): AllyDamageResult {
        if (rawDamage <= 0 ||
            current.currentHp <= 0 ||
            current.combatState == UnitCombatState.KNOCKBACK ||
            current.combatState == UnitCombatState.DYING
        ) {
            return AllyDamageResult(
                state = current,
                appliedDamage = 0,
                triggeredKnockback = false,
                triggeredDeath = false
            )
        }

        val nextHp = (current.currentHp - rawDamage).coerceAtLeast(0)
        if (nextHp <= 0) {
            return AllyDamageResult(
                state = current.copy(
                    currentHp = 0,
                    combatState = UnitCombatState.DYING,
                    animFrame = 0f,
                    firedHitIndices = emptySet(),
                    knockbackTimerFrames = 0f,
                    hitFlashFrames = 5f,
                    wanderTargetX = null
                ),
                appliedDamage = rawDamage,
                triggeredKnockback = false,
                triggeredDeath = true
            )
        }

        val totalKbs = current.stats.knockbacks.coerceAtLeast(1)
        val thresholdHp = ((current.remainingKbs - 1).toFloat() / totalKbs.toFloat()) * current.stats.maxHp
        return if (current.remainingKbs > 1 && nextHp <= thresholdHp) {
            AllyDamageResult(
                state = current.copy(
                    currentHp = nextHp,
                    remainingKbs = current.remainingKbs - 1,
                    combatState = UnitCombatState.KNOCKBACK,
                    knockbackTimerFrames = KNOCKBACK_DURATION_FRAMES,
                    animFrame = 0f,
                    firedHitIndices = emptySet(),
                    hitFlashFrames = 5f,
                    wanderTargetX = null
                ),
                appliedDamage = rawDamage,
                triggeredKnockback = true,
                triggeredDeath = false
            )
        } else {
            AllyDamageResult(
                state = current.copy(
                    currentHp = nextHp,
                    hitFlashFrames = 5f
                ),
                appliedDamage = rawDamage,
                triggeredKnockback = false,
                triggeredDeath = false
            )
        }
    }

    /**
     * Cập nhật 1 frame vật lý, AI và hoạt ảnh cho đồng minh ngoài slot
     */
    fun step(
        current: StoryAllyRuntimeState,
        dtSec: Float,
        protagonistX: Float,
        protagonistFacingRight: Boolean,
        isProtagonistMoving: Boolean,
        protagonistMoveSpeed: Int,
        visibleLeftX: Float,
        visibleRightX: Float,
        worldToPixelScale: Float,
        maxAllowedWorldX: Float,
        enemies: List<ActiveEnemyUnit>,
        attackAnimDurationFrames: Float,
        damageMultiplier: Float = 1f,
        escortOffsetUnits: Float = SUPPORT_HERO_ESCORT_OFFSET
    ): StoryAllyStepResult {
        if (dtSec <= 0f) {
            return StoryAllyStepResult(state = current, hitEvents = emptyList())
        }

        val dtFrames = dtSec * 30f
        val safeMaxX = maxAllowedWorldX.coerceIn(WORLD_MIN_X, WORLD_MAX_X)
        val safeScale = worldToPixelScale.coerceAtLeast(0.5f)
        val nextHitFlash = (current.hitFlashFrames - dtFrames).coerceAtLeast(0f)

        // Xử lý trạng thái bị đánh bật (Knockback)
        if (current.combatState == UnitCombatState.KNOCKBACK) {
            val nextKbFrames = current.knockbackTimerFrames - dtFrames
            val pushDir = if (current.facingRight) -1f else 1f
            val nextX = (current.worldX + pushDir * KNOCKBACK_SPEED_UNITS_PER_SEC * dtSec)
                .coerceIn(WORLD_MIN_X, safeMaxX)
            return if (nextKbFrames <= 0f) {
                StoryAllyStepResult(
                    state = current.copy(
                        worldX = nextX,
                        combatState = UnitCombatState.IDLE,
                        knockbackTimerFrames = 0f,
                        hitFlashFrames = nextHitFlash,
                        animFrame = 0f
                    ),
                    hitEvents = emptyList()
                )
            } else {
                StoryAllyStepResult(
                    state = current.copy(
                        worldX = nextX,
                        knockbackTimerFrames = nextKbFrames,
                        hitFlashFrames = nextHitFlash,
                        animFrame = current.animFrame + dtFrames
                    ),
                    hitEvents = emptyList()
                )
            }
        }

        // Xử lý trạng thái gục ngã (Dying)
        if (current.currentHp <= 0 || current.combatState == UnitCombatState.DYING) {
            return StoryAllyStepResult(
                state = current.copy(
                    currentHp = 0,
                    combatState = UnitCombatState.DYING,
                    hitFlashFrames = nextHitFlash,
                    animFrame = current.animFrame + dtFrames
                ),
                hitEvents = emptyList()
            )
        }

        // Kiểm tra ngưỡng chạm mép khuất màn hình
        val isTouchingOffscreen =
            current.worldX <= (visibleLeftX + OFFSCREEN_TRIGGER_MARGIN_UNITS) ||
                current.worldX >= (visibleRightX - OFFSCREEN_TRIGGER_MARGIN_UNITS)

        val baseSpeedUnitsPerSec = current.stats.moveSpeed.coerceAtLeast(4) * MOVE_SPEED_TO_WORLD_UNITS_PER_SEC
        val heroSpeedUnitsPerSec = protagonistMoveSpeed.coerceAtLeast(6) * MOVE_SPEED_TO_WORLD_UNITS_PER_SEC

        // =========================================================================
        // ƯU TIÊN 1 (BƯỚC 2): ĐUỔI THEO NHÂN VẬT CHÍNH KHI CHẠM MÉP KHUẤT MÀN HÌNH
        // =========================================================================
        if (isTouchingOffscreen || current.aiMode == AllyAiMode.CHASE_HERO) {
            val behindSign = if (protagonistFacingRight) -1f else 1f
            val rawAnchorX = protagonistX + behindSign * escortOffsetUnits
            val escortAnchorX = when {
                rawAnchorX < WORLD_MIN_X + 24f ->
                    (protagonistX + escortOffsetUnits).coerceIn(WORLD_MIN_X, safeMaxX)
                rawAnchorX > safeMaxX ->
                    (protagonistX - escortOffsetUnits).coerceIn(WORLD_MIN_X, safeMaxX)
                else -> rawAnchorX.coerceIn(WORLD_MIN_X, safeMaxX)
            }
            val deltaToAnchor = escortAnchorX - current.worldX
            val distToAnchor = abs(deltaToAnchor)

            // Đã chạy về tới phía sau nhân vật chính -> kết thúc rượt đuổi, chuyển về chế độ mặc định
            if (!isTouchingOffscreen && distToAnchor <= CHASE_ARRIVAL_TOLERANCE_UNITS) {
                val restoredMode = if (current.role == AllyBehaviorRole.TUTORIAL_GUIDE) {
                    AllyAiMode.TUTORIAL_IDLE
                } else {
                    AllyAiMode.WANDER
                }
                return StoryAllyStepResult(
                    state = current.copy(
                        worldX = escortAnchorX,
                        aiMode = restoredMode,
                        combatState = UnitCombatState.IDLE,
                        facingRight = protagonistFacingRight,
                        wanderTargetX = null,
                        idleWaitSec = 0.7f + Random.nextFloat() * 1.1f,
                        animFrame = 0f,
                        hitFlashFrames = nextHitFlash
                    ),
                    hitEvents = emptyList()
                )
            }

            // Vẫn đang rượt theo nhân vật chính
            val chaseSpeed = maxOf(baseSpeedUnitsPerSec, heroSpeedUnitsPerSec * 1.18f)
            val stepMove = (chaseSpeed * dtSec).coerceAtMost(distToAnchor)
            val moveSign = if (deltaToAnchor >= 0f) 1f else -1f
            val nextX = (current.worldX + moveSign * stepMove).coerceIn(WORLD_MIN_X, safeMaxX)
            val nextAnim = if (current.combatState == UnitCombatState.WALK) {
                current.animFrame + dtFrames
            } else {
                0f
            }

            return StoryAllyStepResult(
                state = current.copy(
                    worldX = nextX,
                    aiMode = AllyAiMode.CHASE_HERO,
                    combatState = UnitCombatState.WALK,
                    facingRight = deltaToAnchor >= 0f,
                    wanderTargetX = null,
                    firedHitIndices = emptySet(),
                    animFrame = nextAnim,
                    hitFlashFrames = nextHitFlash
                ),
                hitEvents = emptyList()
            )
        }

        // =========================================================================
        // CHẾ ĐỘ HƯỚNG DẪN VIÊN (BƯỚC 4): ĐỨNG YÊN MỘT CHỖ, KHÔNG TẤN CÔNG
        // =========================================================================
        if (current.role == AllyBehaviorRole.TUTORIAL_GUIDE) {
            val lookAtHero = protagonistX >= current.worldX
            val nextAnim = if (current.combatState == UnitCombatState.IDLE) {
                current.animFrame + dtFrames
            } else {
                0f
            }
            return StoryAllyStepResult(
                state = current.copy(
                    aiMode = AllyAiMode.TUTORIAL_IDLE,
                    combatState = UnitCombatState.IDLE,
                    facingRight = lookAtHero,
                    wanderTargetX = null,
                    firedHitIndices = emptySet(),
                    animFrame = nextAnim,
                    hitFlashFrames = nextHitFlash
                ),
                hitEvents = emptyList()
            )
        }

        // =========================================================================
        // ƯU TIÊN 2 (BƯỚC 3): THẤY ĐỊCH TRONG MÀN HÌNH -> TIẾN TỚI RANGE MẶC ĐỊNH & ĐÁNH
        // =========================================================================
        val visibleAliveEnemyIndices = enemies.indices.filter { idx ->
            val e = enemies[idx]
            e.currentHp > 0 &&
                e.state != UnitCombatState.DYING &&
                e.worldX in (visibleLeftX - 30f)..(visibleRightX + 30f)
        }

        if (visibleAliveEnemyIndices.isNotEmpty()) {
            val nearestEnemyIdx = visibleAliveEnemyIndices.minBy { idx ->
                abs(enemies[idx].worldX - current.worldX)
            }
            val targetEnemy = enemies[nearestEnemyIdx]
            val faceEnemyRight = targetEnemy.worldX >= current.worldX

            val inRange = isTargetInAttackRange(
                attackerX = current.worldX,
                targetX = targetEnemy.worldX,
                facingRight = faceEnemyRight,
                stats = current.stats,
                worldToPixelScale = safeScale
            )

            val nextTba = (current.tbaTimerFrames - dtFrames).coerceAtLeast(0f)

            // Đang trong hoạt ảnh tung đòn đánh
            if (current.combatState == UnitCombatState.ATTACK) {
                val prevFrame = current.animFrame
                val newFrame = prevFrame + dtFrames
                val hitEvents = mutableListOf<AllyAttackHitEvent>()
                val newFired = current.firedHitIndices.toMutableSet()

                current.stats.hits.forEachIndexed { hitIdx, hit ->
                    if (hitIdx !in newFired && newFrame >= hit.hitFrame.toFloat()) {
                        newFired.add(hitIdx)
                        val hitTargets = findTargetsForHit(
                            attackerX = current.worldX,
                            facingRight = faceEnemyRight,
                            stats = current.stats,
                            hit = hit,
                            worldToPixelScale = safeScale,
                            candidateIndices = visibleAliveEnemyIndices,
                            targetXProvider = { idx -> enemies[idx].worldX }
                        )
                        if (hitTargets.isNotEmpty()) {
                            val dmg = (hit.baseDamage * damageMultiplier).toInt().coerceAtLeast(1)
                            hitEvents.add(
                                AllyAttackHitEvent(
                                    allyId = current.id,
                                    targetEnemyIndices = hitTargets,
                                    rawDamage = dmg
                                )
                            )
                        }
                    }
                }

                val safeAnimEnd = attackAnimDurationFrames.coerceAtLeast(
                    (current.stats.hits.maxOfOrNull { it.hitFrame } ?: 10).toFloat() + 6f
                )

                return if (newFrame >= safeAnimEnd) {
                    StoryAllyStepResult(
                        state = current.copy(
                            aiMode = AllyAiMode.COMBAT_ENGAGE,
                            combatState = UnitCombatState.IDLE,
                            facingRight = faceEnemyRight,
                            animFrame = 0f,
                            tbaTimerFrames = current.stats.tbaFrames.toFloat(),
                            firedHitIndices = emptySet(),
                            wanderTargetX = null,
                            hitFlashFrames = nextHitFlash
                        ),
                        hitEvents = hitEvents
                    )
                } else {
                    StoryAllyStepResult(
                        state = current.copy(
                            aiMode = AllyAiMode.COMBAT_ENGAGE,
                            combatState = UnitCombatState.ATTACK,
                            facingRight = faceEnemyRight,
                            animFrame = newFrame,
                            tbaTimerFrames = nextTba,
                            firedHitIndices = newFired,
                            wanderTargetX = null,
                            hitFlashFrames = nextHitFlash
                        ),
                        hitEvents = hitEvents
                    )
                }
            }

            // Đã đứng ở vị trí range mặc định của bản thân
            if (inRange) {
                return if (nextTba <= 0f) {
                    StoryAllyStepResult(
                        state = current.copy(
                            aiMode = AllyAiMode.COMBAT_ENGAGE,
                            combatState = UnitCombatState.ATTACK,
                            facingRight = faceEnemyRight,
                            animFrame = 0f,
                            tbaTimerFrames = 0f,
                            firedHitIndices = emptySet(),
                            wanderTargetX = null,
                            hitFlashFrames = nextHitFlash
                        ),
                        hitEvents = emptyList()
                    )
                } else {
                    val nextIdleFrame = if (current.combatState == UnitCombatState.IDLE) {
                        current.animFrame + dtFrames
                    } else {
                        0f
                    }
                    StoryAllyStepResult(
                        state = current.copy(
                            aiMode = AllyAiMode.COMBAT_ENGAGE,
                            combatState = UnitCombatState.IDLE,
                            facingRight = faceEnemyRight,
                            animFrame = nextIdleFrame,
                            tbaTimerFrames = nextTba,
                            wanderTargetX = null,
                            hitFlashFrames = nextHitFlash
                        ),
                        hitEvents = emptyList()
                    )
                }
            }

            // Chưa tới range mặc định -> tiến tới dừng ở rìa attackRange của bản thân
            val rangeWorldUnits = (current.stats.attackRange / safeScale) * 0.90f
            val desiredStopX = if (faceEnemyRight) {
                targetEnemy.worldX - rangeWorldUnits
            } else {
                targetEnemy.worldX + rangeWorldUnits
            }.coerceIn(WORLD_MIN_X, safeMaxX)

            val deltaToStop = desiredStopX - current.worldX
            val stepMove = (baseSpeedUnitsPerSec * dtSec).coerceAtMost(abs(deltaToStop))
            val moveSign = if (deltaToStop >= 0f) 1f else -1f
            val nextX = (current.worldX + moveSign * stepMove).coerceIn(WORLD_MIN_X, safeMaxX)
            val nextWalkFrame = if (current.combatState == UnitCombatState.WALK) {
                current.animFrame + dtFrames
            } else {
                0f
            }

            return StoryAllyStepResult(
                state = current.copy(
                    worldX = nextX,
                    aiMode = AllyAiMode.COMBAT_ENGAGE,
                    combatState = UnitCombatState.WALK,
                    facingRight = faceEnemyRight,
                    animFrame = nextWalkFrame,
                    tbaTimerFrames = nextTba,
                    firedHitIndices = emptySet(),
                    wanderTargetX = null,
                    hitFlashFrames = nextHitFlash
                ),
                hitEvents = emptyList()
            )
        }

        // =========================================================================
        // ƯU TIÊN 3 (BƯỚC 1): ĐI DẠO NGẪU NHIÊN QUANH VỊ TRÍ HIỆN TRÊN MÀN HÌNH
        // =========================================================================
        val safeScreenLeft = (visibleLeftX + WANDER_SCREEN_PADDING_UNITS)
            .coerceIn(WORLD_MIN_X, safeMaxX)
        val safeScreenRight = (visibleRightX - WANDER_SCREEN_PADDING_UNITS)
            .coerceIn(safeScreenLeft, safeMaxX)

        val activeTargetX = current.wanderTargetX?.takeIf { target ->
            target in safeScreenLeft..safeScreenRight
        }

        if (activeTargetX == null) {
            val nextWait = current.idleWaitSec - dtSec
            val nextIdleFrame = if (current.combatState == UnitCombatState.IDLE) {
                current.animFrame + dtFrames
            } else {
                0f
            }

            if (nextWait <= 0f && !isProtagonistMoving && (safeScreenRight - safeScreenLeft) > 80f) {
                var candidateX = safeScreenLeft + Random.nextFloat() * (safeScreenRight - safeScreenLeft)
                if (abs(candidateX - current.worldX) < 65f) {
                    val midScreen = (safeScreenLeft + safeScreenRight) * 0.5f
                    candidateX = if (current.worldX < midScreen) {
                        (current.worldX + 95f).coerceAtMost(safeScreenRight)
                    } else {
                        (current.worldX - 95f).coerceAtLeast(safeScreenLeft)
                    }
                }
                return StoryAllyStepResult(
                    state = current.copy(
                        aiMode = AllyAiMode.WANDER,
                        combatState = UnitCombatState.WALK,
                        facingRight = candidateX >= current.worldX,
                        wanderTargetX = candidateX,
                        idleWaitSec = 0f,
                        animFrame = 0f,
                        hitFlashFrames = nextHitFlash
                    ),
                    hitEvents = emptyList()
                )
            }

            return StoryAllyStepResult(
                state = current.copy(
                    aiMode = AllyAiMode.WANDER,
                    combatState = UnitCombatState.IDLE,
                    wanderTargetX = null,
                    idleWaitSec = nextWait.coerceAtLeast(0f),
                    animFrame = nextIdleFrame,
                    hitFlashFrames = nextHitFlash
                ),
                hitEvents = emptyList()
            )
        } else {
            val delta = activeTargetX - current.worldX
            val dist = abs(delta)
            if (dist <= 10f) {
                return StoryAllyStepResult(
                    state = current.copy(
                        worldX = activeTargetX,
                        aiMode = AllyAiMode.WANDER,
                        combatState = UnitCombatState.IDLE,
                        wanderTargetX = null,
                        idleWaitSec = 1.1f + Random.nextFloat() * 1.9f,
                        animFrame = 0f,
                        hitFlashFrames = nextHitFlash
                    ),
                    hitEvents = emptyList()
                )
            }

            val wanderSpeed = baseSpeedUnitsPerSec * 0.76f
            val stepMove = (wanderSpeed * dtSec).coerceAtMost(dist)
            val moveSign = if (delta >= 0f) 1f else -1f
            val nextX = (current.worldX + moveSign * stepMove).coerceIn(WORLD_MIN_X, safeMaxX)
            val nextWalkFrame = if (current.combatState == UnitCombatState.WALK) {
                current.animFrame + dtFrames
            } else {
                0f
            }

            return StoryAllyStepResult(
                state = current.copy(
                    worldX = nextX,
                    aiMode = AllyAiMode.WANDER,
                    combatState = UnitCombatState.WALK,
                    facingRight = delta >= 0f,
                    wanderTargetX = activeTargetX,
                    animFrame = nextWalkFrame,
                    hitFlashFrames = nextHitFlash
                ),
                hitEvents = emptyList()
            )
        }
    }
}
