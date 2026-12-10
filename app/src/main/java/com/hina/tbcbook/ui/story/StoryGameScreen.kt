1400f
                                    }
                                    val offscreenRightX = (cameraWorldX + visibleWorldWidth + 260f)
                                        .coerceIn(playerWorldX + 760f, WORLD_MAX_X - 20f)
                                    facingRight = true
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_1_UNIT089_ENTER,
                                        stepTimerSec = 0f,
                                        dimScreenActive = true,
                                        guideVisible = true,
                                        guideWorldX = offscreenRightX,
                                        guideFacingRight = false,
                                        guideWalking = true
                                    )
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_1_UNIT089_ENTER -> {
                                val targetX = playerWorldX + 170f
                                val nextX = (tut.guideWorldX - 320f * simDt).coerceAtLeast(targetX)
                                facingRight = true
                                if (nextX <= targetX + 1f) {
                                    tut = tut.copy(
                                        guideWorldX = targetX,
                                        guideWalking = false,
                                        guideFacingRight = false
                                    )
                                    tutorialState = tut
                                    openTutorialChatPages(
                                        pages = StoryTutorialScript.step1MovementPages(resolvedPlayerName),
                                        nextStep = TutorialStep.STEP_1_MOVE_PRACTICE,
                                        dimScreen = true,
                                        dismissOnMove = true
                                    )
                                    tut = tutorialState
                                } else {
                                    tut = tut.copy(guideWorldX = nextX, stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_1_MOVE_PRACTICE -> {
                                tut = updateGuideCompanionPose(tut)
                                if (nextTimer >= 15.0f) {
                                    val safeOffsetWorld = (560f / worldToPixelScale).coerceAtLeast(540f)
                                    val dogeX = (playerWorldX + safeOffsetWorld).coerceIn(WORLD_MIN_X + 300f, WORLD_MAX_X - 300f)
                                    val dogeId = nextInstanceId++
                                    tutorialStationaryEnemyIds.add(dogeId)
                                    activeEnemies.add(
                                        ActiveEnemyUnit(
                                            instanceId = dogeId,
                                            stats = tutorialDogeStats,
                                            isBoss = false,
                                            worldX = dogeX,
                                            currentHp = tutorialDogeStats.maxHp,
                                            remainingKbs = tutorialDogeStats.knockbacks,
                                            state = UnitCombatState.IDLE
                                        )
                                    )
                                    tutorialCameraFocusX = dogeX
                                    touchMoveDirection = 0
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_2_CAMERA_TO_DOGE,
                                        stepTimerSec = 0f,
                                        dimScreenActive = false,
                                        guideVisible = true,
                                        isChatboxVisible = false,
                                        dismissChatOnMove = false
                                    )
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_2_CAMERA_TO_DOGE -> {
                                tut = updateGuideCompanionPose(tut)
                                if (nextTimer >= 3.0f) {
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_2_CAMERA_RETURN,
                                        stepTimerSec = 0f
                                    )
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_2_CAMERA_RETURN -> {
                                tut = updateGuideCompanionPose(tut)
                                if (nextTimer >= 0.78f) {
                                    tutorialState = tut
                                    openTutorialChatPages(
                                        pages = StoryTutorialScript.step2DogeIntroPages(resolvedPlayerName),
                                        nextStep = TutorialStep.STEP_2_DIALOGUE,
                                        dimScreen = true
                                    )
                                    tut = tutorialState
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_2_DIALOGUE -> {
                                tut = updateGuideCompanionPose(tut).copy(stepTimerSec = nextTimer)
                            }

                            TutorialStep.STEP_2_FIGHT_DOGE -> {
                                tut = updateGuideCompanionPose(tut)
                                val dogeDefeated = activeEnemies.none {
                                    it.currentHp > 0 && it.state != UnitCombatState.DYING
                                }
                                if (dogeDefeated) {
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_2_POST_KILL_DELAY,
                                        stepTimerSec = 0f
                                    )
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_2_POST_KILL_DELAY -> {
                                tut = updateGuideCompanionPose(tut)
                                if (nextTimer >= 3.0f) {
                                    val baseOffsetWorld = (560f / worldToPixelScale).coerceAtLeast(540f)
                                    val firstDogeX = (playerWorldX + baseOffsetWorld).coerceIn(WORLD_MIN_X + 320f, WORLD_MAX_X - 460f)
                                    val middleDogeX = firstDogeX + 76f
                                    for (k in 0..2) {
                                        val dId = nextInstanceId++
                                        tutorialStationaryEnemyIds.add(dId)
                                        activeEnemies.add(
                                            ActiveEnemyUnit(
                                                instanceId = dId,
                                                stats = tutorialDogeStats,
                                                isBoss = false,
                                                worldX = firstDogeX + k * 76f,
                                                currentHp = tutorialDogeStats.maxHp,
                                                remainingKbs = tutorialDogeStats.knockbacks,
                                                state = UnitCombatState.IDLE
                                            )
                                        )
                                    }
                                    tutorialCameraFocusX = middleDogeX
                                    touchMoveDirection = 0
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_3_CAMERA_TO_3_DOGES,
                                        stepTimerSec = 0f
                                    )
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_3_CAMERA_TO_3_DOGES -> {
                                tut = updateGuideCompanionPose(tut)
                                if (nextTimer >= 2.0f) {
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_3_CAMERA_RETURN,
                                        stepTimerSec = 0f
                                    )
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_3_CAMERA_RETURN -> {
                                tut = updateGuideCompanionPose(tut)
                                if (nextTimer >= 0.78f) {
                                    tutorialState = tut
                                    openTutorialChatPages(
                                        pages = StoryTutorialScript.step3PowerGrantPages(),
                                        nextStep = TutorialStep.STEP_3_DIALOGUE,
                                        dimScreen = true
                                    )
                                    tut = tutorialState
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_3_DIALOGUE,
                            TutorialStep.STEP_3_SUMMON_AXE_CAT -> {
                                tut = updateGuideCompanionPose(tut).copy(stepTimerSec = nextTimer)
                            }

                            TutorialStep.STEP_3_FIGHT_3_DOGES -> {
                                tut = updateGuideCompanionPose(tut)
                                val allThreeDogesDead = activeEnemies.none {
                                    it.currentHp > 0 && it.state != UnitCombatState.DYING
                                }
                                if (allThreeDogesDead) {
                                    val axeUnit = summonedUnits.firstOrNull()
                                    if (axeUnit != null) {
                                        combatSfx.playPlayerKoSfx()
                                        spawnFloating("ĐỘT TỬ!", axeUnit.worldX, -76f, android.graphics.Color.rgb(255, 82, 82))
                                        summonedUnits.clear()
                                    }
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_3_AXE_SUDDEN_DEATH_BEAT,
                                        stepTimerSec = 0f
                                    )
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_3_AXE_SUDDEN_DEATH_BEAT -> {
                                tut = updateGuideCompanionPose(tut)
                                if (nextTimer >= 0.85f) {
                                    tutorialState = tut
                                    openTutorialChatPages(
                                        pages = StoryTutorialScript.step3CostRulePages(resolvedPlayerName),
                                        nextStep = TutorialStep.STEP_3_AXE_DEATH_DIALOGUE,
                                        dimScreen = true
                                    )
                                    tut = tutorialState
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_3_AXE_DEATH_DIALOGUE -> {
                                tut = updateGuideCompanionPose(tut).copy(stepTimerSec = nextTimer)
                            }

                            TutorialStep.STEP_3_IDLE_5S -> {
                                tut = updateGuideCompanionPose(tut)
                                if (nextTimer >= 5.0f) {
                                    val npDropX = (playerWorldX + 125f).coerceIn(WORLD_MIN_X + 120f, WORLD_MAX_X - 120f)
                                    droppedNpItems.add(
                                        DroppedNpItem(
                                            id = nextInstanceId++,
                                            worldX = npDropX,
                                            spawnDropHeightUnits = 240f,
                                            ageSec = 0f
                                        )
                                    )
                                    touchMoveDirection = 0
                                    tutorialState = tut
                                    openTutorialChatPages(
                                        pages = StoryTutorialScript.step4NpIntroPages(),
                                        nextStep = TutorialStep.STEP_4_NP_DROP_DIALOGUE,
                                        dimScreen = true
                                    )
                                    tut = tutorialState
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_4_NP_DROP_DIALOGUE -> {
                                tut = updateGuideCompanionPose(tut).copy(stepTimerSec = nextTimer)
                            }

                            TutorialStep.STEP_4_COLLECT_NP -> {
                                tut = updateGuideCompanionPose(tut)
                                if (currentMatchNp >= 1) {
                                    touchMoveDirection = 0
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_4_CLICK_RED_BOOK,
                                        stepTimerSec = 0f
                                    )
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_4_CLICK_RED_BOOK,
                            TutorialStep.STEP_4_UPGRADE_IN_RED_BOOK -> {
                                tut = updateGuideCompanionPose(tut).copy(stepTimerSec = nextTimer)
                            }

                            TutorialStep.STEP_4_RED_BOOK_COOLDOWN_3S -> {
                                tut = updateGuideCompanionPose(tut)
                                if (nextTimer >= 3.0f) {
                                    touchMoveDirection = 0
                                    tutorialState = tut
                                    openTutorialChatPages(
                                        pages = StoryTutorialScript.step4RedBookAndExitPages(resolvedPlayerName),
                                        nextStep = TutorialStep.STEP_4_EXPLANATION_DIALOGUE,
                                        dimScreen = true
                                    )
                                    tut = tutorialState
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.STEP_4_EXPLANATION_DIALOGUE -> {
                                tut = updateGuideCompanionPose(tut).copy(stepTimerSec = nextTimer)
                            }

                            TutorialStep.STEP_4_UNIT089_EXIT -> {
                                val nextX = tut.guideWorldX + 460f * simDt
                                val visibleWorldWidth = if (viewportWidthPx > 0f && worldToPixelScale > 0f) {
                                    viewportWidthPx / worldToPixelScale
                                } else {
                                    1400f
                                }
                                val exitLimit = cameraWorldX + visibleWorldWidth + 320f
                                if (nextX >= exitLimit || nextTimer >= 8.0f) {
                                    tutorialState = tut
                                    enterRealHippoeBattle(skipped = false)
                                    tut = tutorialState
                                } else {
                                    tut = tut.copy(
                                        guideWorldX = nextX,
                                        guideFacingRight = true,
                                        guideWalking = true,
                                        stepTimerSec = nextTimer
                                    )
                                }
                            }

                            TutorialStep.STEP_5_BLACK_WAIT_5S -> {
                                if (nextTimer >= 5.0f) {
                                    tut = tut.copy(
                                        step = TutorialStep.STEP_5_END_SFX_AND_DOOR,
                                        stepTimerSec = 0f
                                    )
                                    if (!tutorialEndCueStarted) {
                                        tutorialEndCueStarted = true
                                        storyAudio.playTutorialEndCueSfx {
                                            tutorialState = tutorialState.copy(isClosingDoorActive = true)
                                        }
                                    }
                                } else {
                                    tut = tut.copy(stepTimerSec = nextTimer)
                                }
                            }

                            TutorialStep.TUTORIAL_REAL_BATTLE,
                            TutorialStep.STEP_5_OUTRO_VN_TEXTBOX,
                            TutorialStep.STEP_5_END_SFX_AND_DOOR,
                            TutorialStep.COMPLETED -> {
                                tut = tut.copy(stepTimerSec = nextTimer)
                            }
                        }

                        tutorialState = tut
                    }

                    if (floatingTexts.isNotEmpty()) {
                        for (i in floatingTexts.indices.reversed()) {
                            val ft = floatingTexts[i]
                            val nextAge = ft.ageSec + simDt
                            if (nextAge >= ft.durationSec) {
                                floatingTexts.removeAt(i)
                            } else {
                                floatingTexts[i] = ft.copy(
                                    ageSec = nextAge,
                                    offsetY = ft.offsetY - 36f * simDt
                                )
                            }
                        }
                    }

                    val isRealCombatActive = !isTutorialMode || tutorialState.step == TutorialStep.TUTORIAL_REAL_BATTLE

                    if (outcome == BattleOutcome.ONGOING) {
                        if (isRealCombatActive) {
                            var curSkill = skillState
                            var skillChanged = false

                            if (curSkill.isOverlayOpen) {
                                val nextWin = (curSkill.overlayRemainingSec - rawDt).coerceAtLeast(0f)
                                curSkill = if (nextWin <= 0f) {
                                    curSkill.copy(isOverlayOpen = false, overlayRemainingSec = 0f, draftBalance = 0f)
                                } else {
                                    curSkill.copy(overlayRemainingSec = nextWin)
                                }
                                skillChanged = true
                            }

                            if (curSkill.cooldownRemainingSec > 0f) {
                                val nextCd = (curSkill.cooldownRemainingSec - simDt).coerceAtLeast(0f)
                                curSkill = curSkill.copy(cooldownRemainingSec = nextCd)
                                skillChanged = true
                                if (nextCd <= 0f) {
                                    combatSfx.playCooldownReadySfx()
                                }
                            }

                            if (curSkill.activeRemainingSec > 0f) {
                                val nextActive = (curSkill.activeRemainingSec - simDt).coerceAtLeast(0f)
                                if (curSkill.activeBalance > 0f && curSkill.hpDrainPerSec > 0f && playerHp > 1) {
                                    val nextCarry = curSkill.hpDrainCarry + curSkill.hpDrainPerSec * simDt
                                    val drainInt = nextCarry.toInt()
                                    if (drainInt > 0) {
                                        playerHp = (playerHp - drainInt).coerceAtLeast(1)
                                        curSkill = curSkill.copy(hpDrainCarry = nextCarry - drainInt)
                                    } else {
                                        curSkill = curSkill.copy(hpDrainCarry = nextCarry)
                                    }
                                }

                                if (nextActive <= 0f) {
                                    if (curSkill.activeHpMultiplier > 1f) {
                                        val mult = curSkill.activeHpMultiplier
                                        playerEffectiveMaxHp = bahamutStats.maxHp
                                        playerHp = (playerHp / mult).roundToInt().coerceIn(1, bahamutStats.maxHp)
                                    } else {
                                        playerEffectiveMaxHp = bahamutStats.maxHp
                                        playerHp = playerHp.coerceAtMost(bahamutStats.maxHp)
                                    }
                                    curSkill = curSkill.copy(
                                        activeBalance = 0f,
                                        activeRemainingSec = 0f,
                                        hpDrainPerSec = 0f,
                                        hpDrainCarry = 0f,
                                        activeHpMultiplier = 1f
                                    )
                                } else {
                                    curSkill = curSkill.copy(activeRemainingSec = nextActive)
                                }
                                skillChanged = true
                            }

                            if (skillChanged) {
                                skillState = curSkill
                            }
                        }

                        if (redBookCooldownRemainingSec > 0f) {
                            val nextRedCd = (redBookCooldownRemainingSec - simDt).coerceAtLeast(0f)
                            redBookCooldownRemainingSec = nextRedCd
                            if (nextRedCd <= 0f) {
                                combatSfx.playCooldownReadySfx()
                            }
                        }

                        if (isRealCombatActive) {
                            npSpawnTimerSec -= simDt
                            if (npSpawnTimerSec <= 0f) {
                                npSpawnTimerSec = NP_SPAWN_INTERVAL_SEC
                                val spawnMinX = WORLD_MIN_X + 80f
                                val spawnMaxX = WORLD_MAX_X - 80f
                                val randomWorldX = spawnMinX + Random.nextFloat() * (spawnMaxX - spawnMinX).coerceAtLeast(100f)
                                droppedNpItems.add(
                                    DroppedNpItem(
                                        id = nextInstanceId++,
                                        worldX = randomWorldX,
                                        spawnDropHeightUnits = 240f,
                                        ageSec = 0f
                                    )
                                )
                            }
                        }

                        if (droppedNpItems.isNotEmpty()) {
                            val keepNpForever = isTutorialMode && !isRealCombatActive
                            for (i in droppedNpItems.indices.reversed()) {
                                val np = droppedNpItems[i]
                                val nextAge = if (keepNpForever) (np.ageSec + simDt).coerceAtMost(2.0f) else (np.ageSec + simDt)
                                if (!keepNpForever && nextAge >= NP_LIFETIME_SEC) {
                                    droppedNpItems.removeAt(i)
                                    continue
                                }

                                val canCollectNow = !isTutorialMode ||
                                    tutorialState.step == TutorialStep.STEP_4_COLLECT_NP ||
                                    isRealCombatActive

                                val touchedByHero = canCollectNow && playerHp > 0 && abs(playerWorldX - np.worldX) <= 72f
                                val touchedByCat = canCollectNow && summonedUnits.any { u ->
                                    u.currentHp > 0 && abs(u.worldX - np.worldX) <= 58f
                                }
                                if (touchedByHero || touchedByCat) {
                                    droppedNpItems.removeAt(i)
                                    currentMatchNp += 1
                                    combatSfx.playXpStampSfx()
                                    spawnFloating("+1 NP", np.worldX, -64f, android.graphics.Color.rgb(255, 224, 64))
                                } else {
                                    droppedNpItems[i] = np.copy(ageSec = nextAge)
                                }
                            }
                        }

                        if (isRealCombatActive) {
                            val nextTime = (remainingMatchTimeSec - simDt).coerceAtLeast(0f)
                            remainingMatchTimeSec = nextTime
                            if (nextTime <= 0f) {
                                outcome = BattleOutcome.DEFEAT_TIMEOUT
                                battleMusic.playLoseMusic()
                            }
                        }

                        if (!isTutorialMode || tutorialState.isCostRegenActive) {
                            currentWalletCostFloat = (currentWalletCostFloat + COST_REGEN_PER_SEC * simDt)
                                .coerceIn(0f, MAX_WALLET_COST.toFloat())
                        }

                        if (cooldownRemainingMap.isNotEmpty()) {
                            val keys = cooldownRemainingMap.keys.toList()
                            for (id in keys) {
                                val rem = cooldownRemainingMap[id] ?: continue
                                val next = rem - simDt
                                if (next <= 0f) {
                                    cooldownRemainingMap.remove(id)
                                    combatSfx.playCooldownReadySfx()
                                } else {
                                    cooldownRemainingMap[id] = next
                                }
                            }
                        }

                        if (isRealCombatActive && stageRoster.mobPool.isNotEmpty()) {
                            mobSpawnTimerSec -= simDt
                            if (mobSpawnTimerSec <= 0f) {
                                val mobStats = stageRoster.mobPool[mobCycleIndex % stageRoster.mobPool.size]
                                mobCycleIndex++
                                mobSpawnTimerSec = stageRoster.mobSpawnIntervalSec
                                activeEnemies.add(
                                    ActiveEnemyUnit(
                                        instanceId = nextInstanceId++,
                                        stats = mobStats,
                                        isBoss = false,
                                        worldX = MOB_SPAWN_RIGHT_X,
                                        currentHp = mobStats.maxHp,
                                        remainingKbs = mobStats.knockbacks,
                                        state = UnitCombatState.WALK
                                    )
                                )
                            }
                        }
                    }

                    val aliveBoss = activeEnemies.firstOrNull {
                        it.isBoss && it.currentHp > 0 && it.state != UnitCombatState.DYING
                    }
                    val maxAllowedPlayerX = if (aliveBoss != null) {
                        (aliveBoss.worldX - bodyBlockGapWorld).coerceIn(WORLD_MIN_X, WORLD_MAX_X)
                    } else {
                        WORLD_MAX_X
                    }

                    // 3. Cập nhật Bahamut Form 2
                    if (playerHitFlashFrames > 0f) {
                        playerHitFlashFrames = (playerHitFlashFrames - dtFrames).coerceAtLeast(0f)
                    }
                    if (playerTbaTimerFrames > 0f) {
                        playerTbaTimerFrames = (playerTbaTimerFrames - dtFrames).coerceAtLeast(0f)
                    }

                    val moveDir = currentMoveDirState
                    when {
                        playerState == UnitCombatState.DYING || outcome == BattleOutcome.PLAYER_DYING_CINEMATIC -> {
                            velocityX = 0f
                            currentAnimFrame += dtFrames
                            if (!playerKoReachedEdge) {
                                val nextX = playerWorldX - PLAYER_FATAL_LAUNCH_SPEED_PER_SEC * rawDt
                                if (nextX <= WORLD_SPAWN_LEFT_X) {
                                    playerWorldX = WORLD_SPAWN_LEFT_X
                                    playerKoReachedEdge = true
                                } else {
                                    playerWorldX = nextX
                                }
                            } else if (outcome == BattleOutcome.PLAYER_DYING_CINEMATIC) {
                                val nextDarken = (playerKoDarkenProgress + rawDt / 0.65f).coerceIn(0f, 1f)
                                playerKoDarkenProgress = nextDarken
                                if (nextDarken >= 1f) {
                                    outcome = BattleOutcome.DEFEAT_HP
                                    battleMusic.playLoseMusic()
                                }
                            }
                        }

                        playerState == UnitCombatState.KNOCKBACK -> {
                            velocityX = 0f
                            playerWorldX = (playerWorldX - KNOCKBACK_SPEED_UNITS_PER_SEC * simDt)
                                .coerceIn(WORLD_MIN_X, maxAllowedPlayerX)
                            currentAnimFrame += dtFrames
                            playerKbTimerFrames -= dtFrames
                            if (playerKbTimerFrames <= 0f && outcome == BattleOutcome.ONGOING) {
                                playerState = UnitCombatState.IDLE
                                currentAnimFrame = 0f
                            }
                        }

                        outcome != BattleOutcome.ONGOING -> {
                            velocityX = 0f
                            if (playerState != UnitCombatState.IDLE) {
                                playerState = UnitCombatState.IDLE
                                currentAnimFrame = 0f
                            }
                            currentAnimFrame += dtFrames
                        }

                        moveDir != 0 -> {
                            val targetVel = moveDir * playerCruiseSpeed
                            val blend = (22f * simDt).coerceIn(0f, 1f)
                            velocityX += (targetVel - velocityX) * blend
                            playerWorldX = (playerWorldX + velocityX * simDt)
                                .coerceIn(WORLD_MIN_X, maxAllowedPlayerX)

                            if (playerState != UnitCombatState.WALK) {
                                playerState = UnitCombatState.WALK
                                currentAnimFrame = 0f
                                playerFiredHits = emptySet()
                            } else {
                                currentAnimFrame += dtFrames
                            }
                        }

                        else -> {
                            velocityX = 0f
                            val enemiesInRange = activeEnemies.indices.filter { idx ->
                                val e = activeEnemies[idx]
                                e.currentHp > 0 &&
                                    e.state != UnitCombatState.DYING &&
                                    isTargetInAttackRange(
                                        attackerX = playerWorldX,
                                        targetX = e.worldX,
                                        facingRight = facingRight,
                                        stats = bahamutStats,
                                        worldToPixelScale = worldToPixelScale,
                                        bidirectional = true
                                    )
                            }

                            if (playerState == UnitCombatState.ATTACK) {
                                val atkAnim = bahamutBundle?.animations?.get(AnimType.ATTACK)
                                val totalAtkFrames = (atkAnim?.totalFrames ?: 145).coerceAtLeast(1)
                                currentAnimFrame += dtFrames

                                bahamutStats.hits.forEachIndexed { hitIdx, hit ->
                                    if (hitIdx !in playerFiredHits && currentAnimFrame >= hit.hitFrame) {
                                        playerFiredHits = playerFiredHits + hitIdx
                                        val aliveTargets = activeEnemies.indices.filter {
                                            activeEnemies[it].currentHp > 0 &&
                                                activeEnemies[it].state != UnitCombatState.DYING
                                        }
                                        val targets = findTargetsForHit(
                                            attackerX = playerWorldX,
                                            facingRight = facingRight,
                                            stats = bahamutStats,
                                            hit = hit,
                                            worldToPixelScale = worldToPixelScale,
                                            candidateIndices = aliveTargets,
                                            targetXProvider = { idx -> activeEnemies[idx].worldX }
                                        )
                                        val effectiveDmg = (hit.baseDamage * skillState.damageMultiplier)
                                            .roundToInt()
                                            .coerceAtLeast(1)
                                        for (tIdx in targets.sortedDescending()) {
                                            applyDamageToEnemy(tIdx, effectiveDmg)
                                        }
                                    }
                                }

                                if (currentAnimFrame >= totalAtkFrames) {
                                    playerState = UnitCombatState.IDLE
                                    currentAnimFrame = 0f
                                    playerFiredHits = emptySet()
                                    playerTbaTimerFrames = bahamutStats.tbaFrames.toFloat()
                                }
                            } else if (enemiesInRange.isNotEmpty()) {
                                val nearestIdx = enemiesInRange.minByOrNull { idx ->
                                    abs(activeEnemies[idx].worldX - playerWorldX)
                                }
                                if (nearestIdx != null) {
                                    facingRight = activeEnemies[nearestIdx].worldX >= playerWorldX
                                }

                                if (playerTbaTimerFrames <= 0f) {
                                    playerState = UnitCombatState.ATTACK
                                    currentAnimFrame = 0f
                                    playerFiredHits = emptySet()
                                } else {
                                    if (playerState != UnitCombatState.IDLE) {
                                        playerState = UnitCombatState.IDLE
                                        currentAnimFrame = 0f
                                    }
                                    currentAnimFrame += dtFrames
                                }
                            } else {
                                if (playerState != UnitCombatState.IDLE) {
                                    playerState = UnitCombatState.IDLE
                                    currentAnimFrame = 0f
                                }
                                currentAnimFrame += dtFrames
                            }
                        }
                    }

                    // 4. Cập nhật các Normal Cat đồng minh
                    if (summonedUnits.isNotEmpty()) {
                        for (i in summonedUnits.indices.reversed()) {
                            var unit = summonedUnits[i]
                            val nextFlash = (unit.hitFlashFrames - dtFrames).coerceAtLeast(0f)
                            val nextTba = (unit.tbaTimerFrames - dtFrames).coerceAtLeast(0f)
                            unit = unit.copy(hitFlashFrames = nextFlash, tbaTimerFrames = nextTba)

                            if (unit.state == UnitCombatState.KNOCKBACK) {
                                val nextX = (unit.worldX - KNOCKBACK_SPEED_UNITS_PER_SEC * simDt)
                                    .coerceAtLeast(WORLD_MIN_X)
                                val nextKb = unit.knockbackTimerFrames - dtFrames
                                if (nextKb <= 0f) {
                                    summonedUnits[i] = unit.copy(
                                        worldX = nextX,
                                        state = UnitCombatState.WALK,
                                        animFrame = 0f,
                                        knockbackTimerFrames = 0f
                                    )
                                } else {
                                    summonedUnits[i] = unit.copy(
                                        worldX = nextX,
                                        animFrame = unit.animFrame + dtFrames,
                                        knockbackTimerFrames = nextKb
                                    )
                                }
                                continue
                            }

                            if (outcome != BattleOutcome.ONGOING) {
                                summonedUnits[i] = unit.copy(
                                    state = UnitCombatState.IDLE,
                                    animFrame = unit.animFrame + dtFrames
                                )
                                continue
                            }

                            val hasEnemyInRange = activeEnemies.any { e ->
                                e.currentHp > 0 &&
                                    e.state != UnitCombatState.DYING &&
                                    isTargetInAttackRange(
                                        attackerX = unit.worldX,
                                        targetX = e.worldX,
                                        facingRight = true,
                                        stats = unit.stats,
                                        worldToPixelScale = worldToPixelScale
                                    )
                            }

                            if (unit.state == UnitCombatState.ATTACK) {
                                val uBundle = normalCatBundles[unit.stats.unitId]
                                val atkAnim = uBundle?.animations?.get(AnimType.ATTACK)
                                val totalAtkFrames = (atkAnim?.totalFrames ?: 24).coerceAtLeast(1)
                                val nextFrame = unit.animFrame + dtFrames
                                var fired = unit.firedHitIndices

                                unit.stats.hits.forEachIndexed { hitIdx, hit ->
                                    if (hitIdx !in fired && nextFrame >= hit.hitFrame) {
                                        fired = fired + hitIdx
                                        val aliveTargets = activeEnemies.indices.filter {
                                            activeEnemies[it].currentHp > 0 &&
                                                activeEnemies[it].state != UnitCombatState.DYING
                                        }
                                        val targets = findTargetsForHit(
                                            attackerX = unit.worldX,
                                            facingRight = true,
                                            stats = unit.stats,
                                            hit = hit,
                                            worldToPixelScale = worldToPixelScale,
                                            candidateIndices = aliveTargets,
                                            targetXProvider = { idx -> activeEnemies[idx].worldX }
                                        )
                                        for (tIdx in targets.sortedDescending()) {
                                            applyDamageToEnemy(tIdx, hit.baseDamage)
                                        }
                                    }
                                }

                                if (nextFrame >= totalAtkFrames) {
                                    summonedUnits[i] = unit.copy(
                                        state = if (hasEnemyInRange) UnitCombatState.IDLE else UnitCombatState.WALK,
                                        animFrame = 0f,
                                        firedHitIndices = emptySet(),
                                        tbaTimerFrames = unit.stats.tbaFrames.toFloat()
                                    )
                                } else {
                                    summonedUnits[i] = unit.copy(
                                        animFrame = nextFrame,
                                        firedHitIndices = fired
                                    )
                                }
                            } else if (hasEnemyInRange) {
                                if (unit.tbaTimerFrames <= 0f) {
                                    summonedUnits[i] = unit.copy(
                                        state = UnitCombatState.ATTACK,
                                        animFrame = 0f,
                                        firedHitIndices = emptySet()
                                    )
                                } else {
                                    summonedUnits[i] = unit.copy(
                                        state = UnitCombatState.IDLE,
                                        animFrame = unit.animFrame + dtFrames
                                    )
                                }
                            } else {
                                val speedPxPerSec = unit.stats.moveSpeed * 15f
                                val nextX = (unit.worldX + speedPxPerSec * simDt).coerceAtMost(maxAllowedPlayerX)
                                if (nextX > WORLD_WIDTH_UNITS + 120f) {
                                    summonedUnits.removeAt(i)
                                } else {
                                    summonedUnits[i] = unit.copy(
                                        worldX = nextX,
                                        state = UnitCombatState.WALK,
                                        animFrame = unit.animFrame + dtFrames
                                    )
                                }
                            }
                        }
                    }

                    // 5. Cập nhật Boss & Quái nhỏ
                    if (activeEnemies.isNotEmpty()) {
                        for (i in activeEnemies.indices.reversed()) {
                            if (i !in activeEnemies.indices) continue
                            var enemy = activeEnemies[i]
                            val nextFlash = (enemy.hitFlashFrames - dtFrames).coerceAtLeast(0f)
                            val nextTba = (enemy.tbaTimerFrames - dtFrames).coerceAtLeast(0f)
                            enemy = enemy.copy(hitFlashFrames = nextFlash, tbaTimerFrames = nextTba)

                            if (enemy.state == UnitCombatState.DYING) {
                                val nextDyingSec = enemy.dyingElapsedSec + simDt
                                if (nextDyingSec >= ENEMY_DYING_DURATION_SEC) {
                                    combatSfx.playEnemyDieSfx()
                                    val wasBoss = enemy.isBoss
                                    tutorialStationaryEnemyIds.remove(enemy.instanceId)
                                    activeEnemies.removeAt(i)
                                    if (wasBoss &&
                                        (outcome == BattleOutcome.ONGOING || outcome == BattleOutcome.BOSS_DYING_CINEMATIC)
                                    ) {
                                        outcome = BattleOutcome.VICTORY
                                        battleMusic.playWinMusic()
                                    }
                                } else {
                                    val slideProgress = (nextDyingSec / 1.55f).coerceIn(0f, 1f)
                                    val slideSpeed = 240f * (1f - slideProgress).pow(1.6f)
                                    val nextX = (enemy.worldX + slideSpeed * simDt)
                                        .coerceAtMost(WORLD_WIDTH_UNITS + 220f)
                                    activeEnemies[i] = enemy.copy(
                                        worldX = nextX,
                                        dyingElapsedSec = nextDyingSec
                                    )
                                }
                                continue
                            }

                            if (enemy.state == UnitCombatState.KNOCKBACK) {
                                val nextX = (enemy.worldX + KNOCKBACK_SPEED_UNITS_PER_SEC * simDt)
                                    .coerceAtMost(WORLD_WIDTH_UNITS + 240f)
                                val nextKb = enemy.knockbackTimerFrames - dtFrames
                                if (nextKb <= 0f) {
                                    activeEnemies[i] = enemy.copy(
                                        worldX = nextX,
                                        state = UnitCombatState.IDLE,
                                        animFrame = 0f,
                                        knockbackTimerFrames = 0f
                                    )
                                } else {
                                    activeEnemies[i] = enemy.copy(
                                        worldX = nextX,
                                        animFrame = enemy.animFrame + dtFrames,
                                        knockbackTimerFrames = nextKb
                                    )
                                }
                                continue
                            }

                            if (outcome != BattleOutcome.ONGOING) {
                                activeEnemies[i] = enemy.copy(
                                    state = UnitCombatState.IDLE,
                                    animFrame = enemy.animFrame + dtFrames
                                )
                                continue
                            }

                            val isStationaryTutorialEnemy = enemy.instanceId in tutorialStationaryEnemyIds

                            val playerInRange = playerHp > 0 && isTargetInAttackRange(
                                attackerX = enemy.worldX,
                                targetX = playerWorldX,
                                facingRight = false,
                                stats = enemy.stats,
                                worldToPixelScale = worldToPixelScale
                            )
                            val anyAllyCatInRange = summonedUnits.any { ally ->
                                ally.currentHp > 0 && isTargetInAttackRange(
                                    attackerX = enemy.worldX,
                                    targetX = ally.worldX,
                                    facingRight = false,
                                    stats = enemy.stats,
                                    worldToPixelScale = worldToPixelScale
                                )
                            }
                            val hasAllyInRange = playerInRange || anyAllyCatInRange

                            if (enemy.state == UnitCombatState.ATTACK) {
                                val eBundle = enemyBundles[enemy.stats.unitId]
                                val atkAnim = eBundle?.animations?.get(AnimType.ATTACK)
                                val totalAtkFrames = (atkAnim?.totalFrames ?: 30).coerceAtLeast(1)
                                val nextFrame = enemy.animFrame + dtFrames
                                var fired = enemy.firedHitIndices

                                enemy.stats.hits.forEachIndexed { hitIdx, hit ->
                                    if (hitIdx !in fired && nextFrame >= hit.hitFrame) {
                                        fired = fired + hitIdx
                                        val candidateKeys = buildList {
                                            if (playerHp > 0) add(-1)
                                            summonedUnits.indices.forEach { idx ->
                                                if (summonedUnits[idx].currentHp > 0) add(idx)
                                            }
                                        }
                                        val hitTargets = findTargetsForHit(
                                            attackerX = enemy.worldX,
                                            facingRight = false,
                                            stats = enemy.stats,
                                            hit = hit,
                                            worldToPixelScale = worldToPixelScale,
                                            candidateIndices = candidateKeys,
                                            targetXProvider = { key ->
                                                if (key == -1) playerWorldX else summonedUnits[key].worldX
                                            }
                                        )
                                        for (key in hitTargets.sortedDescending()) {
                                            if (key == -1) {
                                                applyDamageToPlayer(hit.baseDamage)
                                            } else {
                                                applyDamageToAllyCat(key, hit.baseDamage)
                                            }
                                        }
                                    }
                                }

                                if (nextFrame >= totalAtkFrames) {
                                    activeEnemies[i] = enemy.copy(
                                        state = if (hasAllyInRange || isStationaryTutorialEnemy) UnitCombatState.IDLE else UnitCombatState.WALK,
                                        animFrame = 0f,
                                        firedHitIndices = emptySet(),
                                        tbaTimerFrames = enemy.stats.tbaFrames.toFloat()
                                    )
                                } else {
                                    activeEnemies[i] = enemy.copy(
                                        animFrame = nextFrame,
                                        firedHitIndices = fired
                                    )
                                }
                            } else if (hasAllyInRange) {
                                if (enemy.tbaTimerFrames <= 0f) {
                                    activeEnemies[i] = enemy.copy(
                                        state = UnitCombatState.ATTACK,
                                        animFrame = 0f,
                                        firedHitIndices = emptySet()
                                    )
                                } else {
                                    activeEnemies[i] = enemy.copy(
                                        state = UnitCombatState.IDLE,
                                        animFrame = enemy.animFrame + dtFrames
                                    )
                                }
                            } else if (isStationaryTutorialEnemy) {
                                activeEnemies[i] = enemy.copy(
                                    state = UnitCombatState.IDLE,
                                    animFrame = enemy.animFrame + dtFrames
                                )
                            } else {
                                val speedPxPerSec = enemy.stats.moveSpeed * 15f
                                val minAllowedEnemyX = if (enemy.isBoss && playerHp > 0) {
                                    (playerWorldX + bodyBlockGapWorld).coerceAtLeast(WORLD_MIN_X)
                                } else {
                                    WORLD_MIN_X - 40f
                                }
                                val nextX = (enemy.worldX - speedPxPerSec * simDt).coerceAtLeast(minAllowedEnemyX)
                                activeEnemies[i] = enemy.copy(
                                    worldX = nextX,
                                    state = UnitCombatState.WALK,
                                    animFrame = enemy.animFrame + dtFrames
                                )
                            }
                        }
                    }

                    // 6. Camera bám theo Bahamut / Boss / Điểm lia camera Tutorial
                    if (viewportWidthPx > 0f && viewportHeightPx > 0f) {
                        val isTutorialPanningToTarget = isTutorialMode &&
                            (tutorialState.step == TutorialStep.STEP_2_CAMERA_TO_DOGE ||
                                tutorialState.step == TutorialStep.STEP_3_CAMERA_TO_3_DOGES)

                        val dyingBoss = activeEnemies.firstOrNull {
                            it.isBoss && it.state == UnitCombatState.DYING
                        }

                        if (isTutorialPanningToTarget) {
                            val zoomLerp = (5.0f * rawDt).coerceIn(0f, 1f)
                            cameraZoom += (1.0f - cameraZoom) * zoomLerp

                            val worldScale = (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS) * cameraZoom
                            val visibleWorldWidth = viewportWidthPx / worldScale
                            val desiredCamX = (tutorialCameraFocusX - visibleWorldWidth * 0.50f)
                                .coerceIn(0f, (WORLD_WIDTH_UNITS - visibleWorldWidth).coerceAtLeast(0f))
                            val camFollow = (6.2f * rawDt).coerceIn(0f, 1f)
                            cameraWorldX += (desiredCamX - cameraWorldX) * camFollow
                        } else if (dyingBoss != null || outcome == BattleOutcome.BOSS_DYING_CINEMATIC || outcome == BattleOutcome.VICTORY) {
                            val zoomLerp = (4.6f * rawDt).coerceIn(0f, 1f)
                            cameraZoom += (BOSS_DEATH_TARGET_ZOOM - cameraZoom) * zoomLerp

                            val effectiveScale = (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS) * cameraZoom
                            val visibleWorldWidth = viewportWidthPx / effectiveScale
                            val focusX = dyingBoss?.worldX ?: (cameraWorldX + visibleWorldWidth * 0.5f)
                            val desiredCamX = (focusX - visibleWorldWidth * 0.5f)
                                .coerceIn(0f, (WORLD_WIDTH_UNITS - visibleWorldWidth).coerceAtLeast(0f))
                            val camLerp = (6.8f * rawDt).coerceIn(0f, 1f)
                            cameraWorldX += (desiredCamX - cameraWorldX) * camLerp
                        } else if (outcome == BattleOutcome.PLAYER_DYING_CINEMATIC || outcome == BattleOutcome.DEFEAT_HP) {
                            val zoomLerp = (5.0f * rawDt).coerceIn(0f, 1f)
                            cameraZoom += (1.0f - cameraZoom) * zoomLerp

                            val worldScale = (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS) * cameraZoom
                            val visibleWorldWidth = viewportWidthPx / worldScale
                            val desiredCamX = (playerWorldX - visibleWorldWidth * 0.25f)
                                .coerceIn(0f, (WORLD_WIDTH_UNITS - visibleWorldWidth).coerceAtLeast(0f))
                            val camFollow = (11.0f * rawDt).coerceIn(0f, 1f)
                            cameraWorldX += (desiredCamX - cameraWorldX) * camFollow
                        } else {
                            val zoomLerp = (5.0f * rawDt).coerceIn(0f, 1f)
                            cameraZoom += (1.0f - cameraZoom) * zoomLerp

                            val worldScale = (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS) * cameraZoom
                            val visibleWorldWidth = viewportWidthPx / worldScale
                            val lookAhead = if (facingRight) 90f else -90f
                            val desiredCamX = (playerWorldX - visibleWorldWidth * 0.44f + lookAhead)
                                .coerceIn(0f, (WORLD_WIDTH_UNITS - visibleWorldWidth).coerceAtLeast(0f))
                            val camFollow = (7.5f * rawDt).coerceIn(0f, 1f)
                            cameraWorldX += (desiredCamX - cameraWorldX) * camFollow
                        }
                    }
                }
                lastNanos = now
            }
        }
    }

    BackHandler(enabled = true) {
        if (isExitingWithBlackout || tutorialState.isClosingDoorActive) return@BackHandler
        storyAudio.playStoryTapSfx()
        if (isRedBookOverlayOpen) {
            if (!isTutorialMode || tutorialState.step == TutorialStep.TUTORIAL_REAL_BATTLE) {
                isRedBookOverlayOpen = false
                redBookCooldownRemainingSec = RED_BOOK_COOLDOWN_DURATION_SEC
            }
        } else if (skillState.isOverlayOpen) {
            skillState = skillState.copy(isOverlayOpen = false, overlayRemainingSec = 0f, draftBalance = 0f)
        } else if (showExitConfirmDialog) {
            showExitConfirmDialog = false
        } else if (isPaused) {
            isPaused = false
        } else if (outcome == BattleOutcome.ONGOING) {
            touchMoveDirection = 0
            isPaused = true
        }
    }

    val unitPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val dyingPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val vaporSmokePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = android.graphics.Color.WHITE
        }
    }
    val flashPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(
                floatArrayOf(
                    1.35f, 0.25f, 0.25f, 0f, 55f,
                    0.15f, 0.85f, 0.15f, 0f, 10f,
                    0.15f, 0.15f, 0.85f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
    }
    val damageTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val damageOutlinePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            style = Paint.Style.STROKE
            color = android.graphics.Color.rgb(18, 10, 5)
        }
    }

    val bahamutMetrics = remember(bahamutBundle?.key) {
        bahamutBundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
    }
    val guide089Metrics = remember(guide089Bundle?.key) {
        guide089Bundle?.let { UnitAnimRenderer.measureCanonicalMetrics(it) }
    }
    val normalCatMetricsMap = remember(normalCatBundles.size) {
        normalCatBundles.mapValues { (_, b) -> UnitAnimRenderer.measureCanonicalMetrics(b) }
    }
    val enemyMetricsMap = remember(enemyBundles.size) {
        enemyBundles.mapValues { (_, b) -> UnitAnimRenderer.measureCanonicalMetrics(b) }
    }

    val baseSpriteScale = if (viewportHeightPx > 0f) {
        (viewportHeightPx / TBC_VIEW_HEIGHT_UNITS * 0.62f)
            .coerceIn(0.45f * density.density, 2.2f * density.density)
    } else {
        1f
    }
    val spriteScale = baseSpriteScale * cameraZoom

    val activeBoss = activeEnemies.firstOrNull { it.isBoss }
    val bossCurrentHp = activeBoss?.currentHp ?: 0
    val bossMaxHp = stageRoster.bossStats.maxHp.coerceAtLeast(1)
    val currentCostInt = currentWalletCostFloat.toInt().coerceIn(0, MAX_WALLET_COST)

    val isCinematicOrEndOverlay =
        outcome == BattleOutcome.BOSS_DYING_CINEMATIC ||
            outcome == BattleOutcome.PLAYER_DYING_CINEMATIC ||
            outcome == BattleOutcome.VICTORY ||
            outcome == BattleOutcome.DEFEAT_HP ||
            outcome == BattleOutcome.DEFEAT_TIMEOUT

    val showTopHud = !isCinematicOrEndOverlay && (!isTutorialMode || tutorialState.showTopHudBars)
    val showTutorialCostOnly = !isCinematicOrEndOverlay && isTutorialMode && !tutorialState.showTopHudBars && tutorialState.showCostCounter
    val showBottomBar = !isCinematicOrEndOverlay && (!isTutorialMode ||
        tutorialState.showBottomCatSlots ||
        tutorialState.showBlueBook ||
        tutorialState.showRedBook)

    val exitBlackoutAlpha by animateFloatAsState(
        targetValue = if (isExitingWithBlackout) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "exitBlackoutAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF4CA8E0))
    ) {
        // 1. Sân khấu 2D + Chạm nhặt NP rơi hoặc điều khiển di chuyển
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(outcome, isPaused, anyBookOverlayOpen, tutorialCanMove) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (outcome != BattleOutcome.ONGOING || isPaused || anyBookOverlayOpen) {
                            touchMoveDirection = 0
                            return@awaitEachGesture
                        }

                        val baseScale = size.height / TBC_VIEW_HEIGHT_UNITS
                        val scale = baseScale * cameraZoom
                        val baseGroundY = size.height * 0.77f
                        val zoomPivotY = size.height * 0.64f
                        val gY = zoomPivotY + (baseGroundY - zoomPivotY) * cameraZoom
                        val tapRadiusPx = 46.dp.toPx()

                        val canTapNp = !isTutorialMode ||
                            tutorialState.step == TutorialStep.STEP_4_COLLECT_NP ||
                            tutorialState.step == TutorialStep.TUTORIAL_REAL_BATTLE

                        if (canTapNp) {
                            var pickedNpIndex = -1
                            for (i in droppedNpItems.indices.reversed()) {
                                val np = droppedNpItems[i]
                                val npScreenX = (np.worldX - cameraWorldX) * scale
                                val dropHeightWorld = computeNpDropOffsetWorld(np.ageSec, np.spawnDropHeightUnits)
                                val npScreenY = gY - (18f + dropHeightWorld) * scale
                                if (hypot(down.position.x - npScreenX, down.position.y - npScreenY) <= tapRadiusPx) {
                                    pickedNpIndex = i
                                    break
                                }
                            }

                            if (pickedNpIndex >= 0) {
                                val picked = droppedNpItems.removeAt(pickedNpIndex)
                                currentMatchNp += 1
                                combatSfx.playXpStampSfx()
                                floatingTexts.add(
                                    FloatingCombatText(
                                        id = nextInstanceId++,
                                        text = "+1 NP",
                                        worldX = picked.worldX,
                                        offsetY = -64f,
                                        colorArgb = android.graphics.Color.rgb(255, 224, 64)
                                    )
                                )
                                touchMoveDirection = 0
                                return@awaitEachGesture
                            }
                        }

                        if (!tutorialCanMove) {
                            touchMoveDirection = 0
                            return@awaitEachGesture
                        }

                        touchMoveDirection = if (down.position.x < size.width * 0.5f) -1 else 1
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val activeChange = event.changes.firstOrNull { it.pressed }
                                if (activeChange == null ||
                                    outcome != BattleOutcome.ONGOING ||
                                    isPaused ||
                                    anyBookOverlayOpen ||
                                    !tutorialCanMove
                                ) {
                                    break
                                }
                                touchMoveDirection =
                                    if (activeChange.position.x < size.width * 0.5f) -1 else 1
                            }
                        } finally {
                            touchMoveDirection = 0
                        }
                    }
                }
        ) {
            viewportWidthPx = size.width
            viewportHeightPx = size.height

            val baseScale = size.height / TBC_VIEW_HEIGHT_UNITS
            val scale = baseScale * cameraZoom
            val baseGroundY = size.height * 0.77f
            val zoomPivotY = size.height * 0.64f
            val gY = zoomPivotY + (baseGroundY - zoomPivotY) * cameraZoom
            val camPx = cameraWorldX * scale

            val bg = basicBgBitmap
            if (bg != null && bg.width > 0 && bg.height > 0) {
                val bgAspect = bg.width.toFloat() / bg.height.toFloat()
                val tileHeight = size.height * cameraZoom
                val tileTopY = (zoomPivotY * (1f - cameraZoom)).roundToInt()
                val tileWidth = (tileHeight * bgAspect).coerceAtLeast(64f)

                val parallaxScroll = camPx * 0.85f
                val firstTileIndex = floor(parallaxScroll / tileWidth).toInt() - 1
                val lastTileIndex = ceil((parallaxScroll + size.width) / tileWidth).toInt() + 1

                for (idx in firstTileIndex..lastTileIndex) {
                    val drawX = (idx * tileWidth - parallaxScroll).roundToInt()
                    drawImage(
                        image = bg,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(bg.width, bg.height),
                        dstOffset = IntOffset(drawX, tileTopY),
                        dstSize = IntSize(ceil(tileWidth).toInt() + 1, ceil(tileHeight).toInt())
                    )
                }
            } else {
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color(0xFF49A6E9),
                        0.68f to Color(0xFFAEE2FF),
                        0.76f to Color(0xFFDFF6FF),
                        1.0f to Color(0xFFDFF6FF)
                    ),
                    size = size
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color(0xFF69B53E),
                        0.22f to Color(0xFF4E942B),
                        1.0f to Color(0xFF3A6F1E)
                    ),
                    topLeft = Offset(0f, gY - 8f * scale),
                    size = androidx.compose.ui.geometry.Size(size.width, size.height - (gY - 8f * scale))
                )
            }

            // Vẽ các đồng xu NP rơi trên bản đồ
            val npBmp = skillAssets?.npIconBitmap
            for (np in droppedNpItems) {
                val npScreenX = (np.worldX - cameraWorldX) * scale
                if (npScreenX < -120f || npScreenX > size.width + 120f) continue

                val isBlinking = np.ageSec >= NP_BLINK_START_SEC
                val blinkAlpha = if (isBlinking) {
                    val blinkFreq = 4.5 + ((np.ageSec - NP_BLINK_START_SEC) / 10.0) * 6.0
                    if (sin(np.ageSec * blinkFreq * Math.PI) >= 0.0) 1.0f else 0.22f
                } else {
                    1.0f
                }

                val dropOffsetWorld = computeNpDropOffsetWorld(np.ageSec, np.spawnDropHeightUnits)
                val coinRadiusPx = 15f * scale
                val coinCenterY = gY - coinRadiusPx - dropOffsetWorld * scale

                val shadowScale = (1f - (dropOffsetWorld / 260f)).coerceIn(0.35f, 1f)
                drawOval(
                    color = Color.Black.copy(alpha = 0.28f * shadowScale * blinkAlpha),
                    topLeft = Offset(
                        npScreenX - coinRadiusPx * 0.85f * shadowScale,
                        gY - 4f * scale * shadowScale
                    ),
                    size = androidx.compose.ui.geometry.Size(
                        coinRadiusPx * 1.7f * shadowScale,
                        7f * scale * shadowScale
                    )
                )

                if (npBmp != null) {
                    val drawSize = (32f * scale).roundToInt().coerceAtLeast(16)
                    drawImage(
                        image = npBmp,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(npBmp.width, npBmp.height),
                        dstOffset = IntOffset(
                            (npScreenX - drawSize * 0.5f).roundToInt(),
                            (coinCenterY - drawSize * 0.5f).roundToInt()
                        ),
                        dstSize = IntSize(drawSize, drawSize),
                        alpha = blinkAlpha
                    )
                } else {
                    drawCircle(
                        color = Color(0xFFFFD600).copy(alpha = blinkAlpha),
                        radius = coinRadiusPx,
                        center = Offset(npScreenX, coinCenterY)
                    )
                    drawCircle(
                        color = Color(0xFFE53935).copy(alpha = blinkAlpha),
                        radius = coinRadiusPx * 0.68f,
                        center = Offset(npScreenX, coinCenterY)
                    )
                }
            }

            // Vẽ ??? (Unit 089 Form 2) hướng dẫn trên sân đấu
            val gBundle = guide089Bundle
            val gMetrics = guide089Metrics
            if (isTutorialMode && tutorialState.guideVisible && gBundle != null && gMetrics != null) {
                val gScreenX = (tutorialState.guideWorldX - cameraWorldX) * scale
                if (gScreenX > -320f && gScreenX < size.width + 320f) {
                    val gAnim = if (tutorialState.guideWalking) {
                        gBundle.animations[AnimType.WALK]
                            ?: gBundle.animations[AnimType.IDLE]
                            ?: gBundle.animations.values.firstOrNull()
                    } else {
                        gBundle.animations[AnimType.IDLE]
                            ?: gBundle.animations[AnimType.WALK]
                            ?: gBundle.animations.values.firstOrNull()
                    }
                    val totalF = (gAnim?.totalFrames ?: 1).coerceAtLeast(1)
                    val renderFrame = tutorialState.guideAnimFrame % totalF
                    val gFlipRight = tutorialState.guideFacingRight
                    val gOriginX = if (gFlipRight) {
                        gScreenX + gMetrics.anchorOffsetX * spriteScale
                    } else {
                        gScreenX - gMetrics.anchorOffsetX * spriteScale
                    }
                    val gOriginY = gY - gMetrics.bodyBounds.bottom * spriteScale

                    drawIntoCanvas { composeCanvas ->
                        UnitAnimRenderer.drawUnitFrame(
                            canvas = composeCanvas.nativeCanvas,
                            bundle = gBundle,
                            anim = gAnim,
                            frame = renderFrame,
                            originX = gOriginX,
                            originY = gOriginY,
                            renderScale = spriteScale,
                            flipHorizontal = gFlipRight,
                            paint = unitPaint
                        )
                    }
                }
            }

            // Vẽ các Normal Cat đồng minh
            for (unit in summonedUnits) {
                val uBundle = normalCatBundles[unit.stats.unitId] ?: continue
                val uMetrics = normalCatMetricsMap[unit.stats.unitId] ?: continue
                val uScreenX = (unit.worldX - cameraWorldX) * scale
                if (uScreenX < -280f * cameraZoom || uScreenX > size.width + 280f * cameraZoom) continue

                val uAnim = resolveBundleAnimation(uBundle, unit.state)
                val totalF = (uAnim?.totalFrames ?: 1).coerceAtLeast(1)
                val renderFrame = if (unit.state == UnitCombatState.ATTACK) {
                    unit.animFrame.coerceIn(0f, (totalF - 0.01f).coerceAtLeast(0f))
                } else {
                    unit.animFrame % totalF
                }

                val kbJumpY = if (unit.state == UnitCombatState.KNOCKBACK) {
                    val p = (1f - (unit.knockbackTimerFrames / KNOCKBACK_DURATION_FRAMES)).coerceIn(0f, 1f)
                    sin(p * Math.PI).toFloat() * 34f * scale
                } else {
                    0f
                }

                val flipRight = unit.facingRight
                val uOriginX = if (flipRight) {
                    uScreenX + uMetrics.anchorOffsetX * spriteScale
                } else {
                    uScreenX - uMetrics.anchorOffsetX * spriteScale
                }
                val uOriginY = gY - uMetrics.bodyBounds.bottom * spriteScale - kbJumpY

                drawIntoCanvas { composeCanvas ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = composeCanvas.nativeCanvas,
                        bundle = uBundle,
                        anim = uAnim,
                        frame = renderFrame,
                        originX = uOriginX,
                        originY = uOriginY,
                        renderScale = spriteScale,
                        flipHorizontal = flipRight,
                        paint = if (unit.hitFlashFrames > 0f) flashPaint else unitPaint
                    )
                }
            }

            // Vẽ Bahamut Form 2
            val bBundle = bahamutBundle
            val bMetrics = bahamutMetrics
            if (bBundle != null && bMetrics != null) {
                val pScreenX = (playerWorldX - cameraWorldX) * scale
                val activeAnim = resolveBundleAnimation(bBundle, playerState)
                val totalF = (activeAnim?.totalFrames ?: 1).coerceAtLeast(1)
                val renderFrame = if (playerState == UnitCombatState.ATTACK) {
                    currentAnimFrame.coerceIn(0f, (totalF - 0.01f).coerceAtLeast(0f))
                } else {
                    currentAnimFrame % totalF
                }

                val kbJumpY = when (playerState) {
                    UnitCombatState.KNOCKBACK -> {
                        val p = (1f - (playerKbTimerFrames / KNOCKBACK_DURATION_FRAMES)).coerceIn(0f, 1f)
                        sin(p * Math.PI).toFloat() * 44f * scale
                    }
                    UnitCombatState.DYING -> {
                        if (!playerKoReachedEdge) 34f * scale else 0f
                    }
                    else -> 0f
                }

                val flipHorizontal = animatedFacingSign >= 0f
                val originX = if (flipHorizontal) {
                    pScreenX + bMetrics.anchorOffsetX * spriteScale
                } else {
                    pScreenX - bMetrics.anchorOffsetX * spriteScale
                }
                val originY = gY - bMetrics.bodyBounds.bottom * spriteScale - kbJumpY

                drawIntoCanvas { composeCanvas ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = composeCanvas.nativeCanvas,
                        bundle = bBundle,
                        anim = activeAnim,
                        frame = renderFrame,
                        originX = originX,
                        originY = originY,
                        renderScale = spriteScale,
                        flipHorizontal = flipHorizontal,
                        paint = if (playerHitFlashFrames > 0f) flashPaint else unitPaint
                    )
                }

                if (skillState.isBuffActive && playerHp > 0) {
                    val effectAnchorY = gY - (bMetrics.bodyBounds.height() * 0.52f * spriteScale) - kbJumpY
                    drawBahamutSkillEffectArrows(
                        centerX = pScreenX,
                        centerY = effectAnchorY,
                        scale = scale,
                        isDamageBuff = skillState.activeBalance > 0f,
                        timeSec = elapsedVisualSec
                    )
                }
            }

            // Vẽ Boss & Quái nhỏ
            for (enemy in activeEnemies) {
                val eBundle = enemyBundles[enemy.stats.unitId] ?: continue
                val eMetrics = enemyMetricsMap[enemy.stats.unitId] ?: continue
                val eScreenX = (enemy.worldX - cameraWorldX) * scale
                if (eScreenX < -420f * cameraZoom || eScreenX > size.width + 420f * cameraZoom) continue

                val enemyScale = if (enemy.isBoss) spriteScale * 1.12f else spriteScale
                val enemyFlipLeft = true

                if (enemy.state == UnitCombatState.DYING) {
                    val kbPoseAnim = eBundle.animations[AnimType.KNOCKBACK]
                        ?: eBundle.animations[AnimType.IDLE]
                        ?: eBundle.animations[AnimType.WALK]
                        ?: eBundle.animations.values.firstOrNull()

                    val t = enemy.dyingElapsedSec.coerceIn(0f, ENEMY_DYING_DURATION_SEC)
                    val bounceHeight = computeSmoothDyingBouncePx(t, scale)

                    val fadeProgress = ((t - 1.25f) / 0.75f).coerceIn(0f, 1f)
                    val smoothFade = fadeProgress * fadeProgress * (3f - 2f * fadeProgress)
                    val alphaInt = ((1f - smoothFade) * 255f).toInt().coerceIn(0, 255)
                    dyingPaint.alpha = alphaInt

                    val eOriginX = eScreenX + eMetrics.anchorOffsetX * enemyScale
                    val eOriginY = gY - eMetrics.bodyBounds.bottom * enemyScale - bounceHeight
                    val bodyHalfH = (eMetrics.bodyBounds.height() * 0.45f * enemyScale).coerceAtLeast(16f)
                    val centerY = gY - bodyHalfH - bounceHeight

                    drawIntoCanvas { composeCanvas ->
                        val native = composeCanvas.nativeCanvas
                        UnitAnimRenderer.drawUnitFrame(
                            canvas = native,
                            bundle = eBundle,
                            anim = kbPoseAnim,
                            frame = 0f,
                            originX = eOriginX,
                            originY = eOriginY,
                            renderScale = enemyScale,
                            flipHorizontal = enemyFlipLeft,
                            paint = dyingPaint
                        )

                        val vaporProgress = ((t - 1.42f) / 0.58f).coerceIn(0f, 1f)
                        if (vaporProgress > 0.02f) {
                            val smokeAlpha = (sin(vaporProgress * Math.PI).toFloat() * 185f)
                                .toInt()
                                .coerceIn(0, 190)
                            vaporSmokePaint.alpha = smokeAlpha
                            val riseY = vaporProgress * 36f * scale
                            val puffR = (10f + vaporProgress * 12f) * scale
                            native.drawCircle(eScreenX - 14f * scale, centerY - riseY, puffR * 0.85f, vaporSmokePaint)
                            native.drawCircle(eScreenX + 12f * scale, centerY - riseY * 1.15f, puffR * 0.75f, vaporSmokePaint)
                            native.drawCircle(eScreenX, centerY - riseY * 1.32f - 6f * scale, puffR, vaporSmokePaint)
                        }
                    }
                    continue
                }

                val eAnim = resolveBundleAnimation(eBundle, enemy.state)
                val totalF = (eAnim?.totalFrames ?: 1).coerceAtLeast(1)
                val renderFrame = if (enemy.state == UnitCombatState.ATTACK) {
                    enemy.animFrame.coerceIn(0f, (totalF - 0.01f).coerceAtLeast(0f))
                } else {
                    enemy.animFrame % totalF
                }

                val kbJumpY = if (enemy.state == UnitCombatState.KNOCKBACK) {
                    val p = (1f - (enemy.knockbackTimerFrames / KNOCKBACK_DURATION_FRAMES)).coerceIn(0f, 1f)
                    sin(p * Math.PI).toFloat() * 38f * scale
                } else {
                    0f
                }

                val eOriginX = eScreenX + eMetrics.anchorOffsetX * enemyScale
                val eOriginY = gY - eMetrics.bodyBounds.bottom * enemyScale - kbJumpY

                drawIntoCanvas { composeCanvas ->
                    UnitAnimRenderer.drawUnitFrame(
                        canvas = composeCanvas.nativeCanvas,
                        bundle = eBundle,
                        anim = eAnim,
                        frame = renderFrame,
                        originX = eOriginX,
                        originY = eOriginY,
                        renderScale = enemyScale,
                        flipHorizontal = enemyFlipLeft,
                        paint = if (enemy.hitFlashFrames > 0f) flashPaint else unitPaint
                    )
                }
            }

            if (floatingTexts.isNotEmpty()) {
                drawIntoCanvas { composeCanvas ->
                    val native = composeCanvas.nativeCanvas
                    for (ft in floatingTexts) {
                        val sx = (ft.worldX - cameraWorldX) * scale
                        val sy = gY + ft.offsetY * scale
                        val alphaRatio = (1f - (ft.ageSec / ft.durationSec)).coerceIn(0f, 1f)
                        val alphaInt = (alphaRatio * 255f).toInt().coerceIn(0, 255)

                        damageOutlinePaint.textSize = (14f * cameraZoom).sp.toPx()
                        damageOutlinePaint.strokeWidth = 3.2.dp.toPx()
                        damageOutlinePaint.alpha = alphaInt

                        damageTextPaint.textSize = (14f * cameraZoom).sp.toPx()
                        damageTextPaint.color = ft.colorArgb
                        damageTextPaint.alpha = alphaInt

                        native.drawText(ft.text, sx, sy, damageOutlinePaint)
                        native.drawText(ft.text, sx, sy, damageTextPaint)
                    }
                }
            }
        }

        if (outcome == BattleOutcome.PLAYER_DYING_CINEMATIC && playerKoDarkenProgress > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF140A04).copy(alpha = 0.88f * playerKoDarkenProgress))
            )
        }

        // Chỉ số Cost riêng cho Bước 3 & 4 của Tutorial
        AnimatedVisibility(
            visible = showTutorialCostOnly,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 14.dp)
        ) {
            TbcOutlinedText(
                text = "$currentCostInt / $MAX_WALLET_COST",
                fontSize = 18.sp,
                fillColor = Color(0xFFFFEA00),
                outlineColor = TbcPalette.Ink,
                strokeWidthDp = 3.dp,
                textAlign = TextAlign.Start
            )
        }

        // 2. HUD góc trên
        AnimatedVisibility(
            visible = showTopHud,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(260)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.align(Alignment.TopStart),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val icon = bahamutForm2Icon
                        if (icon != null) {
                            Image(
                                bitmap = icon,
                                contentDescription = resolvedPlayerName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(width = 56.dp, height = 44.dp)
                            )
                        }

                        val hpRatio = (playerHp.toFloat() / playerEffectiveMaxHp.coerceAtLeast(1).toFloat())
                            .coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            TbcOutlinedText(
                                text = resolvedPlayerName,
                                fontSize = 13.5.sp,
                                fillColor = Color.White,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.6.dp,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.padding(start = 3.dp)
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                TbcOutlinedText(
                                    text = "HP",
                                    fontSize = 10.sp,
                                    fillColor = TbcPalette.GoldTop,
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 2.4.dp,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.padding(start = 3.dp)
                                )

                                Box(
                                    modifier = Modifier
                                        .width(118.dp)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color(0xCC1E0A0A))
                                        .border(1.5.dp, TbcPalette.Ink, RoundedCornerShape(5.dp))
                                        .padding(1.5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(hpRatio)
                                            .clip(RoundedCornerShape(3.5.dp))
                                            .background(
                                                Brush.horizontalGradient(
                                                    colors = if (skillState.activeHpMultiplier > 1f) {
                                                        listOf(Color(0xFF00E5FF), Color(0xFF69F0AE))
                                                    } else {
                                                        listOf(Color(0xFF28DF66), Color(0xFF8CFF52))
                                                    }
                                                )
                                            )
                                    )
                                }

                                TbcOutlinedText(
                                    text = "$playerHp/$playerEffectiveMaxHp",
                                    fontSize = 9.5.sp,
                                    fillColor = Color.White,
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 2.2.dp,
                                    textAlign = TextAlign.Start
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(start = 4.dp)
                    ) {
                        TbcOutlinedText(
                            text = "$currentCostInt / $MAX_WALLET_COST",
                            fontSize = 16.sp,
                            fillColor = Color(0xFFFFEA00),
                            outlineColor = TbcPalette.Ink,
                            strokeWidthDp = 3.dp,
                            textAlign = TextAlign.Start
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val npIcon = skillAssets?.npIconBitmap
                            if (npIcon != null) {
                                Image(
                                    bitmap = npIcon,
                                    contentDescription = "NP",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            TbcOutlinedText(
                                text = "NP $currentMatchNp",
                                fontSize = 13.5.sp,
                                fillColor = Color(0xFFFF80AB),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.5.dp,
                                textAlign = TextAlign.Start
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.align(Alignment.TopCenter),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PauseBarsButton(
                        onClick = {
                            storyAudio.playStoryTapSfx()
                            touchMoveDirection = 0
                            isPaused = !isPaused
                        }
                    )

                    val totalSecInt = ceil(remainingMatchTimeSec).toInt().coerceAtLeast(0)
                    val mins = totalSecInt / 60
                    val secs = totalSecInt % 60
                    val timerText = String.format(Locale.US, "%02d:%02d", mins, secs)
                    val isLowTime = totalSecInt <= 30

                    TbcOutlinedText(
                        text = timerText,
                        fontSize = 13.5.sp,
                        fillColor = if (isLowTime) Color(0xFFFF5252) else Color.White,
                        outlineColor = TbcPalette.Ink,
                        strokeWidthDp = 2.6.dp
                    )
                }

                Row(
                    modifier = Modifier.align(Alignment.TopEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val bossHpRatio = (bossCurrentHp.toFloat() / bossMaxHp.toFloat()).coerceIn(0f, 1f)
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            TbcOutlinedText(
                                text = "BOSS",
                                fontSize = 10.sp,
                                fillColor = Color(0xFFFF5252),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.4.dp
                            )
                            TbcOutlinedText(
                                text = stageRoster.bossStats.displayName,
                                fontSize = 12.5.sp,
                                fillColor = Color.White,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.5.dp
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            TbcOutlinedText(
                                text = "$bossCurrentHp/$bossMaxHp",
                                fontSize = 9.5.sp,
                                fillColor = Color.White,
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.2.dp
                            )

                            Box(
                                modifier = Modifier
                                    .width(118.dp)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color(0xCC24060A))
                                    .border(1.5.dp, TbcPalette.Ink, RoundedCornerShape(5.dp))
                                    .padding(1.5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .fillMaxHeight()
                                        .fillMaxWidth(bossHpRatio)
                                        .clip(RoundedCornerShape(3.5.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(Color(0xFFFF6E40), Color(0xFFFF1744))
                                            )
                                        )
                                )
                            }

                            TbcOutlinedText(
                                text = "HP",
                                fontSize = 10.sp,
                                fillColor = Color(0xFFFF6E6E),
                                outlineColor = TbcPalette.Ink,
                                strokeWidthDp = 2.4.dp
                            )
                        }
                    }

                    val eIcon = bossIcon
                    if (eIcon != null) {
                        Image(
                            bitmap = eIcon,
                            contentDescription = stageRoster.bossStats.displayName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(width = 50.dp, height = 40.dp)
                        )
                    }
                }
            }
        }

        // Banner cảnh báo Boss đầu trận
        AnimatedVisibility(
            visible = showBossIntroBanner && outcome == BattleOutcome.ONGOING && !isPaused,
            enter = fadeIn(tween(250)) + scaleIn(initialScale = 0.88f),
            exit = fadeOut(tween(350)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 74.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xB821070B))
                    .border(1.8.dp, Color(0xFFFF5252), RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp, vertical = 5.dp)
            ) {
                TbcOutlinedText(
                    text = "BOSS ĐANG TIẾN ĐẾN TỪ PHÍA ĐÔNG: ${stageRoster.bossStats.displayName.uppercase(Locale.US)}",
                    fontSize = 12.sp,
                    fillColor = Color(0xFFFFD54F),
                    outlineColor = TbcPalette.Ink,
                    strokeWidthDp = 2.6.dp
                )
            }
        }

        // 3. Hàng dưới cùng: [Sách Xanh Lam] + [5 Slot Mèo Ở Giữa] + [Sách Đỏ]
        AnimatedVisibility(
            visible = showBottomBar,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(260)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isTutorialMode || tutorialState.showBlueBook) {
                    NakedBlueBookSlot(
                        bookBitmap = skillAssets?.blueBookBitmap,
                        cooldownRemainingSec = skillState.cooldownRemainingSec,
                        isSkillBuffActive = skillState.isBuffActive,
                        onOpenSkillOverlay = {
                            if (outcome == BattleOutcome.ONGOING && !isPaused && !skillState.isCoolingDown && !isRedBookOverlayOpen) {
                                touchMoveDirection = 0
                                combatSfx.playSkillOpenSfx { storyAudio.playStoryTapSfx() }
                                skillState = skillState.copy(
                                    isOverlayOpen = true,
                                    overlayRemainingSec = SKILL_SELECT_WINDOW_SEC,
                                    draftBalance = 0f
                                )
                            }
                        },
                        onLockedTap = {
                            if (outcome == BattleOutcome.ONGOING && !isPaused) {
                                combatSfx.playCooldownLockedSfx()
                            }
                        }
                    )
                }

                if (!isTutorialMode || tutorialState.showBottomCatSlots) {
                    normalCatSlots.forEach { baseCatStats ->
                        val currentLv = (catBattleLevels[baseCatStats.unitId] ?: baseCatStats.level).coerceIn(1, MAX_BATTLE_CAT_LEVEL)
                        val leveledStats = baseCatStats.atBattleLevel(currentLv)
                        val rawRemainingSec = cooldownRemainingMap[leveledStats.unitId] ?: 0f

                        val isTutorialLockedSlot = isTutorialMode && (
                            tutorialState.areAllSlotsDeadLocked ||
                                (tutorialState.isOnlySlot3Summonable && leveledStats.unitId != 2)
                            )

                        val effectiveRemainingSec = if (isTutorialLockedSlot) {
                            maxOf(rawRemainingSec, 99f)
                        } else {
                            rawRemainingSec
                        }
                        val canAfford = !isTutorialLockedSlot && currentCostInt >= leveledStats.summonCost

                        Box {
                            NormalCatSummonSlot(
                                stats = leveledStats,
                                icon = normalCatIcons[leveledStats.unitId],
                                remainingCooldownSec = effectiveRemainingSec,
                                canAfford = canAfford,
                                onLockedTap = {
                                    if (outcome == BattleOutcome.ONGOING && !isPaused && effectiveRemainingSec > 0f) {
                                        combatSfx.playCooldownLockedSfx()
                                    }
                                },
                                onSummon = {
                                    if (outcome == BattleOutcome.ONGOING &&
                                        !isPaused &&
                                        !anyBookOverlayOpen &&
                                        !isTutorialLockedSlot &&
                                        rawRemainingSec <= 0f &&
                                        currentWalletCostFloat >= leveledStats.summonCost
                                    ) {
                                        currentWalletCostFloat = (currentWalletCostFloat - leveledStats.summonCost)
                                            .coerceAtLeast(0f)
                                        cooldownRemainingMap[leveledStats.unitId] = leveledStats.cooldownSeconds
                                        combatSfx.playUnitBuySfx {
                                            storyAudio.playSummonSfx()
                                        }
                                        val allySpawnX = (playerWorldX - 240f).coerceAtLeast(WORLD_MIN_X)
                                        summonedUnits.add(
                                            SummonedStoryUnit(
                                                instanceId = nextInstanceId++,
                                                stats = leveledStats,
                                                worldX = allySpawnX,
                                                currentHp = leveledStats.maxHp,
                                                remainingKbs = leveledStats.knockbacks,
                                                state = UnitCombatState.WALK,
                                                animFrame = 0f,
                                                facingRight = true
                                            )
                                        )

                                        if (isTutorialMode && tutorialState.step == TutorialStep.STEP_3_SUMMON_AXE_CAT) {
                                            tutorialStationaryEnemyIds.clear()
                                            tutorialState = tutorialState.copy(
                                                step = TutorialStep.STEP_3_FIGHT_3_DOGES,
                                                stepTimerSec = 0f
                                            )
                                        }
                                    }
                                }
                            )

                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(start = 3.dp, top = 2.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xCC1B1008))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                TbcOutlinedText(
                                    text = "Lv.$currentLv",
                                    fontSize = 8.5.sp,
                                    fillColor = if (currentLv >= MAX_BATTLE_CAT_LEVEL) Color(0xFFFFEA00) else Color(0xFF80D8FF),
                                    outlineColor = TbcPalette.Ink,
                                    strokeWidthDp = 1.8.dp
                                )
                            }

                            // Mũi tên gắn thẳng vào chính giữa phía trên Slot 3 (Axe Cat)
                            if (isTutorialMode && tutorialState.showSlot3Arrow && leveledStats.unitId == 2) {
                                TutorialBounceArrowBadge(
                                    label = "GỌI MÈO RÌU!",
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .offset(y = (-64).dp)
                                )
                            }
                        }
                    }
                }

                // Cuốn sách Đỏ bên phải slot 5 + Mũi tên gắn thẳng chính giữa Sách Đỏ
                if (!isTutorialMode || tutorialState.showRedBook) {
                    Box {
                        NakedRedBookSlot(
                            bookBitmap = skillAssets?.redBookBitmap,
                            cooldownRemainingSec = redBookCooldownRemainingSec,
                            isOverlayOpen = isRedBookOverlayOpen,
                            onOpenUpgradeOverlay = {
                                if (outcome == BattleOutcome.ONGOING &&
                                    !isPaused &&
                                    redBookCooldownRemainingSec <= 0f &&
                                    !skillState.isOverlayOpen
                                ) {
                                    touchMoveDirection = 0
                                    combatSfx.playSkillOpenSfx { storyAudio.playStoryTapSfx() }
                                    isRedBookOverlayOpen = true
                                    if (isTutorialMode && tutorialState.step == TutorialStep.STEP_4_CLICK_RED_BOOK) {
                                        tutorialState = tutorialState.copy(
                                            step = TutorialStep.STEP_4_UPGRADE_IN_RED_BOOK,
                                            stepTimerSec = 0f
                                        )
                                    }
                                }
                            },
                            onLockedTap = {
                                if (outcome == BattleOutcome.ONGOING && !isPaused) {
                                    combatSfx.playCooldownLockedSfx()
                                }
                            }
                        )

                        if (isTutorialMode && tutorialState.showRedBookArrow) {
                            TutorialBounceArrowBadge(
                                label = "MỞ SÁCH ĐỎ!",
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .offset(y = (-64).dp)
                            )
                        }
                    }
                }
            }
        }

        // 4A. Lớp điều chỉnh Sách Xanh Lam
        if (skillState.isOverlayOpen && outcome == BattleOutcome.ONGOING && !isPaused) {
            SkillAdjustmentOverlay(
                remainingWindowSec = skillState.overlayRemainingSec,
                draftBalance = skillState.draftBalance,
                onBalanceChange = { newBalance ->
                    skillState = skillState.copy(draftBalance = newBalance)
                },
                onCancel = {
                    storyAudio.playStoryTapSfx()
                    skillState = skillState.copy(
                        isOverlayOpen = false,
                        overlayRemainingSec = 0f,
                        draftBalance = 0f
                    )
                },
                onConfirm = {
                    val chosen = skillState.draftBalance
                    if (abs(chosen) < 0.02f) {
                        storyAudio.playStoryTapSfx()
                        skillState = skillState.copy(
                            isOverlayOpen = false,
                            overlayRemainingSec = 0f,
                            draftBalance = 0f
                        )
                    } else {
                        combatSfx.playSkillApplySfx { storyAudio.playStoryTapSfx() }
                        if (chosen > 0f) {
                            val startHp = playerHp
                            val targetHp = (startHp * (1f - 0.50f * chosen)).roundToInt().coerceAtLeast(1)
                            val drainRate = ((startHp - targetHp).coerceAtLeast(0)) / SKILL_ACTIVE_DURATION_SEC
                            playerEffectiveMaxHp = bahamutStats.maxHp
                            skillState = StorySkillRuntimeState(
                                isOverlayOpen = false,
                                overlayRemainingSec = 0f,
                                draftBalance = 0f,
                                activeBalance = chosen,
                                activeRemainingSec = SKILL_ACTIVE_DURATION_SEC,
                                cooldownRemainingSec = SKILL_COOLDOWN_DURATION_SEC,
                                hpDrainPerSec = drainRate,
                                hpDrainCarry = 0f,
                                activeHpMultiplier = 1f
                            )
                        } else {
                            val hpMult = 1f + 1.0f * (-chosen)
                            val boostedMax = (bahamutStats.maxHp * hpMult).roundToInt()
                            playerEffectiveMaxHp = boostedMax
                            playerHp = (playerHp * hpMult).roundToInt().coerceIn(1, boostedMax)
                            skillState = StorySkillRuntimeState(
                                isOverlayOpen = false,
                                overlayRemainingSec = 0f,
                                draftBalance = 0f,
                                activeBalance = chosen,
                                activeRemainingSec = SKILL_ACTIVE_DURATION_SEC,
                                cooldownRemainingSec = SKILL_COOLDOWN_DURATION_SEC,
                                hpDrainPerSec = 0f,
                                hpDrainCarry = 0f,
                                activeHpMultiplier = hpMult
                            )
                        }
                    }
                }
            )
        }

        // 4B. Bảng nâng cấp Sách Đỏ
        if (isRedBookOverlayOpen && outcome == BattleOutcome.ONGOING && !isPaused) {
            RedBookUpgradeOverlay(
                baseCatSlots = normalCatSlots,
                catLevels = catBattleLevels,
                catIcons = normalCatIcons,
                npIcon = skillAssets?.npIconBitmap,
                currentNp = currentMatchNp,
                selectedStep = selectedNpStep,
                onSelectStep = { newStep ->
                    storyAudio.playStoryTapSfx()
                    selectedNpStep = newStep
                },
                onUpgradeCat = { catId, levelsToAdd ->
                    val oldLv = (catBattleLevels[catId] ?: 1).coerceIn(1, MAX_BATTLE_CAT_LEVEL)
                    val actualGain = minOf(levelsToAdd, MAX_BATTLE_CAT_LEVEL - oldLv, currentMatchNp)
                    if (actualGain > 0) {
                        currentMatchNp -= actualGain
                        catBattleLevels[catId] = oldLv + actualGain
                        combatSfx.playSkillApplySfx { storyAudio.playStoryTapSfx() }

                        if (isTutorialMode && tutorialState.step == TutorialStep.STEP_4_UPGRADE_IN_RED_BOOK) {
                            isRedBookOverlayOpen = false
                            redBookCooldownRemainingSec = RED_BOOK_COOLDOWN_DURATION_SEC
                            tutorialState = tutorialState.copy(
                                step = TutorialStep.STEP_4_RED_BOOK_COOLDOWN_3S,
                                stepTimerSec = 0f
                            )
                        }
                    } else {
                        combatSfx.playCooldownLockedSfx()
                    }
                },
                onConfirmAndClose = {
                    val mustUpgradeFirst = isTutorialMode &&
                        tutorialState.step == TutorialStep.STEP_4_UPGRADE_IN_RED_BOOK &&
                        catBattleLevels.values.all { it <= 1 }
                    if (!mustUpgradeFirst) {
                        storyAudio.playStoryTapSfx()
                        isRedBookOverlayOpen = false
                        redBookCooldownRemainingSec = RED_BOOK_COOLDOWN_DURATION_SEC
                    } else {
                        combatSfx.playCooldownLockedSfx()
                    }
                }
            )
        }

        // 5. Lớp phủ UI của Tutorial
        if (isTutorialMode) {
            StoryTutorialOverlayLayer(
                state = tutorialState,
                username = resolvedPlayerName,
                guideIcon = guide089Form2Icon,
                onAdvanceChatTap = { handleAdvanceTutorialChat() },
                onAdvanceOutroTap = { handleAdvanceTutorialOutro() },
                onSkipTutorial = {
                    if (tutorialState.isSkipButtonVisible) {
                        storyAudio.playStoryTapSfx()
                        enterRealHippoeBattle(skipped = true)
                    }
                },
                onDoorClosedFinished = {
                    battleMusic.stopBattleBgm()
                    battleMusic.stopOutcomeMusic()
                    onExitToStoryMode()
                }
            )
        }

        // 6. Menu Tạm dừng
        AnimatedVisibility(
            visible = isPaused && outcome == BattleOutcome.ONGOING && !showExitConfirmDialog,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.90f),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            StoryPauseDialog(
                isMuted = isMuted,
                onToggleMute = {
                    storyAudio.playStoryTapSfx()
                    onToggleMute()
                },
                onOpenExitConfirm = {
                    storyAudio.playStoryTapSfx()
                    showExitConfirmDialog = true
                },
                onResume = {
                    storyAudio.playStoryTapSfx()
                    isPaused = false
                }
            )
        }

        // 7. Hộp thoại xác nhận Thoát
        AnimatedVisibility(
            visible = showExitConfirmDialog,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.90f),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            StoryExitConfirmDialog(
                onStay = {
                    storyAudio.playStoryTapSfx()
                    showExitConfirmDialog = false
                },
                onConfirmExit = {
                    storyAudio.playStoryTapSfx()
                    showExitConfirmDialog = false
                    isPaused = false
                    battleMusic.stopBattleBgm()
                    onExitToStoryMode()
                }
            )
        }

        // 8. Giao diện Chiến thắng WIN
        if (outcome == BattleOutcome.VICTORY) {
            val computedScore = remember(remainingMatchTimeSec, playerHp, bahamutStats.maxHp) {
                computeVictoryScore(
                    remainingTimeSec = remainingMatchTimeSec,
                    currentHp = playerHp,
                    maxHp = bahamutStats.maxHp
                )
            }
            val computedXp = remember(computedScore) {
                2000 + computedScore * 2
            }

            LaunchedEffect(battleAttemptSeed) {
                val updatedXp = StoryProgressionManager.addXp(context, computedXp.toLong())
                StoryProgressionManager.unlockCat(context, eva02Stats.unitId)
                onXpUpdated(updatedXp)
            }

            VictoryResultsOverlay(
                rewardUnitName = eva02Stats.displayName,
                rewardUnitId = eva02Stats.unitId,
                rewardFormNumber = eva02Stats.formIndex + 1,
                rewardIcon = eva02Form1Icon,
                finalScore = computedScore,
                earnedXp = computedXp,
                onPlayWhooshSfx = { combatSfx.playScoreWhooshSfx() },
                onPlayXpStampSfx = { combatSfx.playXpStampSfx() },
                onConfirm = {
                    storyAudio.playStoryTapSfx()
                    if (isTutorialMode) {
                        battleMusic.stopOutcomeMusic()
                        outcome = BattleOutcome.ONGOING
                        tutorialTypewriterCarry = 0f
                        tutorialState = tutorialState.copy(
                            step = TutorialStep.STEP_5_OUTRO_VN_TEXTBOX,
                            stepTimerSec = 0f,
                            isOutroTextboxVisible = true,
                            outroPageIndex = 0,
                            outroSegmentIndex = 0,
                            outroRevealedChars = 0
                        )
                    } else if (!isExitingWithBlackout) {
                        isExitingWithBlackout = true
                    }
                }
            )
        }

        // 9. Giao diện Thất bại LOST
        if (outcome == BattleOutcome.DEFEAT_HP || outcome == BattleOutcome.DEFEAT_TIMEOUT) {
            BattleCatsLostOverlay(
                reasonText = if (outcome == BattleOutcome.DEFEAT_TIMEOUT) {
                    "HẾT THỜI GIAN 05:00 • CHƯA HẠ GỤC ĐƯỢC ${stageRoster.bossStats.displayName.uppercase(Locale.US)}"
                } else {
                    "${resolvedPlayerName.uppercase(Locale.US)} ĐÃ BỊ ĐÁNH BẠI TRƯỚC ${stageRoster.bossStats.displayName.uppercase(Locale.US)}"
                },
                onRestart = {
                    storyAudio.playStoryTapSfx()
                    battleAttemptSeed++
                },
                onBackToStageSelect = {
                    storyAudio.playStoryTapSfx()
                    battleMusic.stopOutcomeMusic()
                    onExitToStoryMode()
                }
            )
        }

        // 10. Màn che tối dần sang đen khi nhấn XÁC NHẬN quay về chọn Stage (chế độ thường)
        if (exitBlackoutAlpha > 0.001f) {
            LaunchedEffect(isExitingWithBlackout) {
                if (isExitingWithBlackout) {
                    delay(440L)
                    battleMusic.stopOutcomeMusic()
                    onExitToStoryMode()
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = exitBlackoutAlpha))
            )
        }
    }
}

private fun computeNpDropOffsetWorld(ageSec: Float, startHeight: Float): Float {
    return when {
        ageSec < 0.62f -> {
            val p = (ageSec / 0.62f).coerceIn(0f, 1f)
            startHeight * (1f - p * p)
        }
        ageSec < 0.86f -> {
            val p = ((ageSec - 0.62f) / 0.24f).coerceIn(0f, 1f)
            sin(p * Math.PI).toFloat() * 26f
        }
        else -> 0f
    }
}

private fun computeVictoryScore(
    remainingTimeSec: Float,
    currentHp: Int,
    maxHp: Int
): Int {
    val safeMaxHp = maxHp.coerceAtLeast(1)
    if (remainingTimeSec >= MATCH_TIME_LIMIT_SEC - 0.1f && currentHp >= safeMaxHp) {
        return 10000
    }
    val timeRatio = (remainingTimeSec / MATCH_TIME_LIMIT_SEC).coerceIn(0f, 1f)
    val hpRatio = (currentHp.toFloat() / safeMaxHp.toFloat()).coerceIn(0f, 1f)
    val weighted = (timeRatio * 0.50f + hpRatio * 0.50f) * 10000f
    return weighted.roundToInt().coerceIn(100, 9999)
}

private fun computeSmoothDyingBouncePx(elapsedSec: Float, scale: Float): Float {
    val t = elapsedSec.coerceIn(0f, ENEMY_DYING_DURATION_SEC)
    return when {
        t < 0.68f -> {
            val p = t / 0.68f
            sin(p * Math.PI).toFloat() * 62f * scale
        }
        t < 1.16f -> {
            val p = (t - 0.68f) / 0.48f
            sin(p * Math.PI).toFloat() * 27f * scale
        }
        t < 1.48f -> {
            val p = (t - 1.16f) / 0.32f
            sin(p * Math.PI).toFloat() * 9f * scale
        }
        else -> 0f
    }
}

private fun resolveBundleAnimation(
    bundle: UnitAnimBundle,
    state: UnitCombatState
) = when (state) {
    UnitCombatState.WALK ->
        bundle.animations[AnimType.WALK]
            ?: bundle.animations[AnimType.IDLE]
            ?: bundle.animations.values.firstOrNull()
    UnitCombatState.IDLE ->
        bundle.animations[AnimType.IDLE]
            ?: bundle.animations[AnimType.WALK]
            ?: bundle.animations.values.firstOrNull()
    UnitCombatState.ATTACK ->
        bundle.animations[AnimType.ATTACK]
            ?: bundle.animations[AnimType.IDLE]
            ?: bundle.animations.values.firstOrNull()
    UnitCombatState.KNOCKBACK,
    UnitCombatState.DYING ->
        bundle.animations[AnimType.KNOCKBACK]
            ?: bundle.animations[AnimType.IDLE]
            ?: bundle.animations.values.firstOrNull()
}

private fun isTargetInAttackRange(
    attackerX: Float,
    targetX: Float,
    facingRight: Boolean,
    stats: StoryUnitStats,
    worldToPixelScale: Float,
    bidirectional: Boolean = false
): Boolean {
    if (bidirectional) {
        val pixelDist = abs(targetX - attackerX) * worldToPixelScale
        return pixelDist <= stats.attackRange.toFloat()
    }
    val signedPixelDist = (if (facingRight) (targetX - attackerX) else (attackerX - targetX)) * worldToPixelScale
    val firstHit = stats.hits.firstOrNull()
    val ldStart = firstHit?.ldStart
    val ldWidth = firstHit?.ldWidth
    return if (ldStart != null && ldWidth != null && ldWidth != 0) {
        val minD = minOf(ldStart, ldStart + ldWidth).toFloat()
        val maxD = maxOf(ldStart, ldStart + ldWidth).toFloat()
        signedPixelDist in minD..maxD
    } else {
        signedPixelDist in -36f..stats.attackRange.toFloat()
    }
}

private fun findTargetsForHit(
    attackerX: Float,
    facingRight: Boolean,
    stats: StoryUnitStats,
    hit: AttackHit,
    worldToPixelScale: Float,
    candidateIndices: List<Int>,
    targetXProvider: (Int) -> Float
): List<Int> {
    if (candidateIndices.isEmpty()) return emptyList()

    val ldStart = hit.ldStart
    val ldWidth = hit.ldWidth
    val useLdBox = ldStart != null && ldWidth != null && ldWidth != 0

    val inBox = candidateIndices.filter { idx ->
        val tx = targetXProvider(idx)
        val signedPixelDist = (if (facingRight) (tx - attackerX) else (attackerX - tx)) * worldToPixelScale
        if (useLdBox) {
            val minD = minOf(ldStart!!, ldStart + ldWidth!!).toFloat()
            val maxD = maxOf(ldStart, ldStart + ldWidth).toFloat()
            signedPixelDist in minD..maxD
        } else {
            signedPixelDist in -42f..stats.attackRange.toFloat()
        }
    }

    if (inBox.isEmpty()) return emptyList()

    val isArea = stats.isAreaAttack || stats.isLongDistance || stats.isOmniStrike
    return if (isArea) {
        inBox
    } else {
        val nearest = inBox.minByOrNull { idx -> abs(targetXProvider(idx) - attackerX) }
        listOfNotNull(nearest)
    }
}

private data class Quintuple<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E
)

private fun loadBasicBattleBackground(context: Context): ImageBitmap? {
    val imageExts = setOf("png", "jpg", "jpeg", "webp")
    val directCandidates = listOf(
        "bg/bg000.png",
        "bg/bg_000.png",
        "bg/000.png",
        "bg/bg0.png",
        "bg/basic.png",
        "battle/bg/bg000.png",
        "battle/bg/bg_000.png",
        "battle/bg/000.png",
        "battle/bg000.png",
        "backgrounds/bg000.png",
        "backgrounds/000.png",
        "solos/bg000.png",
        "solos/bg.png",
        "bg000.png"
    )

    for (path in directCandidates) {
        val bmp = runCatching {
            context.assets.open(path).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
        if (bmp != null) return bmp.asImageBitmap()
    }

    val scanDirs = listOf("bg", "battle/bg", "battle", "backgrounds", "solos", "")
    for (dir in scanDirs) {
        val files = runCatching { context.assets.list(dir)?.toList() }.getOrNull().orEmpty()
        val matched = files
            .filter { fn ->
                val ext = fn.substringAfterLast('.', "").lowercase(Locale.US)
                val base = fn.substringBeforeLast('.').lowercase(Locale.US)
                ext in imageExts && (base.startsWith("bg") || base == "000" || base.contains("stage"))
            }
            .sorted()
            .firstOrNull()

        if (matched != null) {
            val fullPath = if (dir.isEmpty()) matched else "$dir/$matched"
            val bmp = runCatching {
                context.assets.open(fullPath).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bmp != null) return bmp.asImageBitmap()
        }
    }

    return null
}
