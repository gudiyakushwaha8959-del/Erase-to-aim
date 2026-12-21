package com.example.game

import kotlin.random.Random

/**
 * Deterministic 100-level generator featuring a smooth, gradual 5-tier difficulty curve:
 * - Levels  1–10 (Onboarding): Very easy, generous ink, wide openings, 1–2 Patrol Guards, zero pits.
 * - Levels 11–25 (Easy-Medium): 1–2 angled metal ricochet bumpers, slight terrain, 2–3 Patrol Guards.
 * - Levels 26–45 (Medium): Shield Guards introduced with Patrol Guards, fair narrowing gaps & ink.
 * - Levels 46–70 (Medium-Hard): One feature added at a time — Heavy Guards (46+), multi-boulder
 *   chains (53+), and hazard pits at bottom (60+).
 * - Levels 71–100 (Hard / Master): Combined Patrol + Shield + Heavy Guards, moving/timed gates,
 *   dual ricochets, hazard pits, and tighter 3-star ink budgets.
 *
 * Every template guarantees an unobstructed carve corridor from each boulder/cannon to the guards.
 */
object LevelGenerator100 {
    val all: List<LevelDefinition> by lazy {
        List(TOTAL_LEVELS) { idx -> buildLevel(idx + 1) }
    }

    private fun buildLevel(number: Int): LevelDefinition {
        // Handcrafted signature intro levels 1–6 (verified physics solvability)
        return when (number) {
            1 -> level1TutorialDrop()
            2 -> level2Ramp()
            3 -> level3Ricochet()
            4 -> level4Split()
            5 -> level5CannonSightline()
            6 -> level6DraftFinale()
            else -> {
                val chapter = Chapters.forLevelNumber(number).number
                val rng = Random(number * 7919L + chapter * 131L)
                when (number) {
                    in 7..10 -> buildOnboardingBand(number, chapter, rng)
                    in 11..25 -> buildEasyMediumBand(number, chapter, rng)
                    in 26..45 -> buildMediumBand(number, chapter, rng)
                    in 46..70 -> buildMediumHardBand(number, chapter, rng)
                    else -> buildMasterBand(number, chapter, rng)
                }
            }
        }
    }

    private fun smoothInk(level: Int, startLevel: Int, endLevel: Int, startInk: Int, endInk: Int): Int {
        val t = ((level - startLevel).toFloat() / (endLevel - startLevel).coerceAtLeast(1).toFloat())
            .coerceIn(0f, 1f)
        return (startInk + (endInk - startInk) * t).toInt()
    }

    // -------------------------------------------------------------------------
    // Handcrafted Early Levels (1–6)
    // -------------------------------------------------------------------------

    private fun level1TutorialDrop() = LevelDefinition(
        number = 1,
        chapterNumber = 1,
        inkBudget = 19500,
        eraseRadius = 54f,
        terrainRects = listOf(TerrainRect(x = 136f, y = 512f, width = 448f, height = 152f)),
        metalWalls = listOf(
            MetalWall(cx = 114f, cy = 588f, width = 44f, height = 152f),
            MetalWall(cx = 606f, cy = 588f, width = 44f, height = 152f)
        ),
        boulders = listOf(BoulderSpec(x = 360f, y = 472f, radius = 38f)),
        guards = listOf(GuardSpec(x = 360f, y = 965f, radius = 44f, type = GuardType.PATROL)),
        tutorialHint = TutorialHint(360f, 492f, 360f, 690f, 52f)
    )

    private fun level2Ramp() = LevelDefinition(
        number = 2,
        chapterNumber = 1,
        inkBudget = 33000,
        eraseRadius = 52f,
        terrainRects = listOf(TerrainRect(x = 74f, y = 352f, width = 540f, height = 318f)),
        metalWalls = listOf(
            MetalWall(cx = 192f, cy = 716f, width = 236f, height = 26f),
            MetalWall(cx = 310f, cy = 975f, width = 26f, height = 510f),
            MetalWall(cx = 515f, cy = 1098f, width = 370f, height = 24f)
        ),
        boulders = listOf(BoulderSpec(x = 178f, y = 314f, radius = 34f)),
        guards = listOf(GuardSpec(x = 585f, y = 1020f, radius = 44f, type = GuardType.PATROL))
    )

    private fun level3Ricochet() = LevelDefinition(
        number = 3,
        chapterNumber = 1,
        inkBudget = 32000,
        eraseRadius = 54f,
        terrainRects = listOf(
            TerrainRect(x = 68f, y = 312f, width = 256f, height = 186f),
            TerrainRect(x = 352f, y = 686f, width = 68f, height = 270f)
        ),
        metalWalls = listOf(
            MetalWall(cx = 182f, cy = 878f, width = 220f, height = 28f, angleDeg = 35f, restitution = 0.90f),
            MetalWall(cx = 532f, cy = 636f, width = 268f, height = 28f),
            MetalWall(cx = 548f, cy = 966f, width = 256f, height = 24f)
        ),
        boulders = listOf(BoulderSpec(x = 182f, y = 276f, radius = 32f, metalRestitution = 0.90f)),
        guards = listOf(GuardSpec(x = 558f, y = 824f, radius = 44f, type = GuardType.PATROL))
    )

    private fun level4Split() = LevelDefinition(
        number = 4,
        chapterNumber = 1,
        inkBudget = 43000,
        eraseRadius = 52f,
        terrainRects = listOf(
            TerrainRect(x = 76f, y = 318f, width = 568f, height = 152f),
            TerrainRect(x = 76f, y = 576f, width = 568f, height = 224f)
        ),
        metalWalls = listOf(
            MetalWall(cx = 148f, cy = 708f, width = 128f, height = 24f, angleDeg = 22f),
            MetalWall(cx = 572f, cy = 708f, width = 128f, height = 24f, angleDeg = -22f),
            MetalWall(cx = 360f, cy = 1020f, width = 26f, height = 430f)
        ),
        boulders = listOf(
            BoulderSpec(x = 176f, y = 282f, radius = 32f),
            BoulderSpec(x = 544f, y = 282f, radius = 32f)
        ),
        guards = listOf(
            GuardSpec(x = 265f, y = 995f, radius = 42f, type = GuardType.PATROL),
            GuardSpec(x = 455f, y = 995f, radius = 42f, type = GuardType.PATROL)
        )
    )

    private fun level5CannonSightline() = LevelDefinition(
        number = 5,
        chapterNumber = 1,
        inkBudget = 44000,
        eraseRadius = 52f,
        terrainRects = listOf(
            TerrainRect(x = 196f, y = 250f, width = 184f, height = 240f),
            TerrainRect(x = 240f, y = 786f, width = 394f, height = 224f)
        ),
        metalWalls = listOf(
            MetalWall(cx = 602f, cy = 448f, width = 172f, height = 28f, angleDeg = 55f, restitution = 0.90f),
            MetalWall(cx = 130f, cy = 786f, width = 132f, height = 24f)
        ),
        boulders = emptyList(),
        guards = listOf(
            GuardSpec(x = 582f, y = 678f, radius = 44f, type = GuardType.PATROL),
            GuardSpec(x = 195f, y = 1122f, radius = 46f, type = GuardType.PATROL)
        ),
        cannons = listOf(CannonSpec(x = 92f, y = 358f, angleDeg = 0f, fireInterval = 1.65f, shotSpeed = 980f))
    )

    private fun level6DraftFinale() = LevelDefinition(
        number = 6,
        chapterNumber = 1,
        inkBudget = 45000,
        eraseRadius = 52f,
        terrainRects = listOf(
            TerrainRect(x = 186f, y = 186f, width = 168f, height = 196f),
            TerrainRect(x = 468f, y = 648f, width = 70f, height = 190f),
            TerrainRect(x = 66f, y = 556f, width = 234f, height = 208f)
        ),
        metalWalls = listOf(
            MetalWall(cx = 600f, cy = 318f, width = 164f, height = 26f, angleDeg = 54f, restitution = 0.90f),
            MetalWall(cx = 604f, cy = 776f, width = 168f, height = 26f, angleDeg = -38f, restitution = 0.88f),
            MetalWall(cx = 136f, cy = 838f, width = 148f, height = 24f),
            MetalWall(cx = 360f, cy = 1045f, width = 24f, height = 340f)
        ),
        boulders = listOf(BoulderSpec(x = 182f, y = 516f, radius = 34f)),
        guards = listOf(
            GuardSpec(x = 602f, y = 536f, radius = 40f, type = GuardType.PATROL),
            GuardSpec(x = 396f, y = 738f, radius = 40f, type = GuardType.PATROL),
            GuardSpec(x = 244f, y = 1046f, radius = 42f, type = GuardType.PATROL)
        ),
        cannons = listOf(CannonSpec(x = 92f, y = 282f, angleDeg = -10f, fireInterval = 1.85f, shotSpeed = 880f))
    )

    // -------------------------------------------------------------------------
    // Band 1 (7–10): Onboarding — Very easy, generous ink, 1–2 Patrol Guards, zero pits
    // -------------------------------------------------------------------------

    private fun buildOnboardingBand(number: Int, chapter: Int, rng: Random): LevelDefinition {
        val mirror = number % 2 == 0
        return when (number) {
            7 -> templateSimpleDrop(
                number, chapter, rng, GuardType.PATROL, offsetX = 0f,
                doubleGuard = false, inkBudget = 32000, eraseRadius = 54f, allowPatrolMove = false
            )
            8 -> templateDiagonalRamp(
                number, chapter, mirror = false, GuardType.PATROL,
                inkBudget = 38000, eraseRadius = 54f
            )
            9 -> templateSimpleDrop(
                number, chapter, rng, GuardType.PATROL, offsetX = if (mirror) 90f else -90f,
                doubleGuard = true, inkBudget = 34000, eraseRadius = 54f, allowPatrolMove = false
            )
            else -> templateTwinDrop(
                number, chapter, GuardType.PATROL, GuardType.PATROL,
                inkBudget = 44000, eraseRadius = 54f
            )
        }
    }

    // -------------------------------------------------------------------------
    // Band 2 (11–25): Easy-Medium — 1–2 angled bumpers, slight obstacles, 2–3 Patrol Guards
    // -------------------------------------------------------------------------

    private fun buildEasyMediumBand(number: Int, chapter: Int, rng: Random): LevelDefinition {
        val mirror = number % 2 == 0
        val isBoss = number == 20
        val baseInk = smoothInk(number, 11, 25, 42000, 34000)

        if (isBoss) {
            return templateTwinCannonDrop(
                number, chapter, hasShield = false, hasHeavy = false,
                hasPits = false, hasGates = false, isBoss = true,
                inkBudget = 43000, eraseRadius = 52f
            )
        }
        return when ((number - 11) % 4) {
            0 -> templateSideRicochetDouble(
                number, chapter, GuardType.PATROL, GuardType.PATROL,
                isBoss = false, inkBudget = baseInk + 4000, eraseRadius = 52f, addThirdPatrol = number >= 15
            )
            1 -> templateCannonRicochet(
                number, chapter, mirror, GuardType.PATROL,
                inkBudget = baseInk + 2500, eraseRadius = 52f, extraPatrol = number >= 16
            )
            2 -> templateTwinDrop(
                number, chapter, GuardType.PATROL, GuardType.PATROL,
                inkBudget = baseInk + 3000, eraseRadius = 52f, thirdPatrol = number >= 17
            )
            else -> templateStaggeredDrop(
                number, chapter, mirror, GuardType.PATROL,
                inkBudget = baseInk, eraseRadius = 52f, extraPatrol = true
            )
        }
    }

    // -------------------------------------------------------------------------
    // Band 3 (26–45): Medium — Smoothly introduce Shield Guards alongside Patrol Guards
    // -------------------------------------------------------------------------

    private fun buildMediumBand(number: Int, chapter: Int, rng: Random): LevelDefinition {
        val mirror = number % 2 == 1
        val isBoss = number == 40
        val baseInk = smoothInk(number, 26, 45, 39000, 31500)
        val dualShield = number >= 34

        if (isBoss) {
            return templateSideRicochetDouble(
                number, chapter, GuardType.SHIELD, GuardType.PATROL,
                isBoss = true, inkBudget = 40000, eraseRadius = 50f, bossThirdType = GuardType.SHIELD
            )
        }
        return when ((number - 26) % 4) {
            0 -> templateSideRicochet(
                number, chapter, mirror, guardType = GuardType.SHIELD,
                inkBudget = baseInk, eraseRadius = 52f
            )
            1 -> templateCannonRicochet(
                number, chapter, mirror, GuardType.SHIELD,
                inkBudget = baseInk + 2500, eraseRadius = 50f, extraPatrol = number >= 32
            )
            2 -> templateSideRicochetDouble(
                number, chapter, GuardType.SHIELD,
                if (dualShield) GuardType.SHIELD else GuardType.PATROL,
                isBoss = false, inkBudget = baseInk + 4500, eraseRadius = 50f
            )
            else -> templateDiagonalRamp(
                number, chapter, mirror, GuardType.SHIELD,
                inkBudget = baseInk + 1500, eraseRadius = 50f
            )
        }
    }

    // -------------------------------------------------------------------------
    // Band 4 (46–70): Medium-Hard — One new feature every few levels:
    //   46–52: Heavy Guards (2-hit)
    //   53–59: Multi-boulder chain reactions + Heavy Guards
    //   60–70: Hazard pits introduced cleanly at bottom
    // -------------------------------------------------------------------------

    private fun buildMediumHardBand(number: Int, chapter: Int, rng: Random): LevelDefinition {
        val mirror = number % 2 == 0
        val isBoss = number == 60
        val baseInk = smoothInk(number, 46, 70, 38000, 29500)
        val chainsEnabled = number >= 53
        val pitsEnabled = number >= 60

        if (isBoss) {
            return templateTwinCannonDrop(
                number, chapter, hasShield = true, hasHeavy = true,
                hasPits = true, hasGates = false, isBoss = true,
                inkBudget = 43000, eraseRadius = 50f
            )
        }

        if (!chainsEnabled) {
            // 46–52: Heavy Guards focus (no pits, no moving gates yet)
            return when ((number - 46) % 3) {
                0 -> templateSimpleDrop(
                    number, chapter, rng, GuardType.HEAVY,
                    offsetX = if (mirror) 105f else -105f,
                    doubleGuard = true, inkBudget = baseInk, eraseRadius = 50f
                )
                1 -> templateDiagonalRamp(
                    number, chapter, mirror, GuardType.HEAVY,
                    inkBudget = baseInk + 2000, eraseRadius = 50f
                )
                else -> templateSideRicochet(
                    number, chapter, mirror, guardType = GuardType.HEAVY,
                    inkBudget = baseInk + 1500, eraseRadius = 50f
                )
            }
        }

        if (!pitsEnabled) {
            // 53–59: Add multi-boulder / cannon chain reactions (no pits yet)
            return when ((number - 53) % 3) {
                0 -> templateTwinDrop(
                    number, chapter, GuardType.HEAVY, GuardType.SHIELD,
                    inkBudget = baseInk + 4000, eraseRadius = 50f
                )
                1 -> templateCannonChain(
                    number, chapter, mirror, GuardType.HEAVY, GuardType.PATROL,
                    inkBudget = baseInk + 5000, eraseRadius = 50f, addGate = false, addPit = false
                )
                else -> templateSideRicochetDouble(
                    number, chapter, GuardType.HEAVY, GuardType.SHIELD,
                    isBoss = false, inkBudget = baseInk + 4500, eraseRadius = 50f
                )
            }
        }

        // 60–70: Introduce hazard pits at the bottom (moving gates still reserved for 71+)
        return when ((number - 60) % 4) {
            0 -> templateHazardRamp(
                number, chapter, mirror, GuardType.HEAVY,
                inkBudget = baseInk + 2500, eraseRadius = 48f, addGate = false
            )
            1 -> templateSideRicochet(
                number, chapter, mirror, GuardType.SHIELD,
                inkBudget = baseInk + 1500, eraseRadius = 50f, addGate = false, addPit = true
            )
            2 -> templateCannonChain(
                number, chapter, mirror, GuardType.HEAVY, GuardType.SHIELD,
                inkBudget = baseInk + 5500, eraseRadius = 48f, addGate = false, addPit = true
            )
            else -> templateTwinCannonDrop(
                number, chapter, hasShield = true, hasHeavy = true,
                hasPits = true, hasGates = false, isBoss = false,
                inkBudget = baseInk + 6500, eraseRadius = 48f
            )
        }
    }

    // -------------------------------------------------------------------------
    // Band 5 (71–100): Hard / Master — Patrol + Shield + Heavy, moving gates, dual ricochets
    // -------------------------------------------------------------------------

    private fun buildMasterBand(number: Int, chapter: Int, rng: Random): LevelDefinition {
        val mirror = number % 2 == 1
        val isBoss = number == 80 || number == 95 || number == 100
        val gateSpeed = smoothInk(number, 71, 100, 36, 52) / 100f // 0.36 Hz -> 0.52 Hz smoothly
        val baseInk = smoothInk(number, 71, 100, 34500, 26500)

        if (number == 95 || number == 100) {
            return templateMasterBoss(number, isFinal = number == 100, gateSpeed = gateSpeed)
        }
        if (number == 80) {
            return templateTwinCannonDrop(
                number, chapter, hasShield = true, hasHeavy = true,
                hasPits = true, hasGates = true, isBoss = true,
                inkBudget = 41500, eraseRadius = 48f, gateSpeed = gateSpeed
            )
        }

        // 71–77: Introduce moving gates gently with familiar layouts
        if (number <= 77) {
            return when ((number - 71) % 3) {
                0 -> templateMovingGateDrop(
                    number, chapter, mirror, GuardType.PATROL,
                    inkBudget = baseInk, eraseRadius = 48f, gateSpeed = gateSpeed
                )
                1 -> templateHazardRamp(
                    number, chapter, mirror, GuardType.SHIELD,
                    inkBudget = baseInk + 1500, eraseRadius = 48f, addGate = true, gateSpeed = gateSpeed
                )
                else -> templateCannonRicochet(
                    number, chapter, mirror, GuardType.HEAVY,
                    inkBudget = baseInk + 2500, eraseRadius = 48f, addGate = true, gateSpeed = gateSpeed
                )
            }
        }

        // 78–100: Full combined mastery gauntlets (dual ricochets, moving gates, pits, all 3 guard types)
        return when ((number - 78) % 4) {
            0 -> templateTwinCannonDrop(
                number, chapter, hasShield = true, hasHeavy = true,
                hasPits = true, hasGates = true, isBoss = isBoss,
                inkBudget = (baseInk + 9000).coerceAtLeast(38000), eraseRadius = 48f, gateSpeed = gateSpeed
            )
            1 -> templateHazardRamp(
                number, chapter, mirror, GuardType.HEAVY,
                inkBudget = baseInk + 1500, eraseRadius = 46f, addGate = true, gateSpeed = gateSpeed
            )
            2 -> templateSideRicochetDouble(
                number, chapter, GuardType.SHIELD, GuardType.HEAVY,
                isBoss = false, inkBudget = baseInk + 8000, eraseRadius = 48f, addGate = true, gateSpeed = gateSpeed
            )
            else -> templateCannonChain(
                number, chapter, mirror, GuardType.HEAVY, GuardType.SHIELD,
                inkBudget = baseInk + 7500, eraseRadius = 48f, addGate = true, addPit = true, gateSpeed = gateSpeed
            )
        }
    }

    // -------------------------------------------------------------------------
    // Safe Verified Parametric Templates (unobstructed carve corridors)
    // -------------------------------------------------------------------------

    private fun templateSimpleDrop(
        number: Int,
        chapter: Int,
        rng: Random,
        guardType: GuardType,
        offsetX: Float,
        doubleGuard: Boolean = false,
        inkBudget: Int = 26000,
        eraseRadius: Float = 50f,
        allowPatrolMove: Boolean = true
    ): LevelDefinition {
        val bx = (360f + offsetX + rng.nextInt(-28, 29)).coerceIn(190f, 530f)
        val slabY = 445f + rng.nextInt(0, 68)
        val slabH = 148f + rng.nextInt(0, 58)
        val guards = mutableListOf(
            GuardSpec(
                x = bx,
                y = 985f,
                radius = if (guardType == GuardType.HEAVY) 44f else 42f,
                type = guardType,
                patrolRange = if (!doubleGuard && allowPatrolMove && number >= 10) 42f else 0f
            )
        )
        if (doubleGuard) {
            guards.add(
                GuardSpec(
                    x = bx,
                    y = 842f,
                    radius = 38f,
                    type = GuardType.PATROL
                )
            )
        }
        return LevelDefinition(
            number = number,
            chapterNumber = chapter,
            inkBudget = inkBudget,
            eraseRadius = eraseRadius,
            terrainRects = listOf(TerrainRect(x = 84f, y = slabY, width = 552f, height = slabH)),
            metalWalls = listOf(
                MetalWall(cx = 64f, cy = slabY + slabH * 0.5f, width = 36f, height = slabH),
                MetalWall(cx = 656f, cy = slabY + slabH * 0.5f, width = 36f, height = slabH)
            ),
            boulders = listOf(BoulderSpec(x = bx, y = slabY - 40f, radius = 36f)),
            guards = guards
        )
    }

    private fun templateDiagonalRamp(
        number: Int,
        chapter: Int,
        mirror: Boolean,
        guardType: GuardType,
        inkBudget: Int,
        eraseRadius: Float = 50f
    ): LevelDefinition {
        val startX = if (mirror) 542f else 178f
        val targetX = if (mirror) 145f else 575f
        val shieldCx = if (mirror) 528f else 192f
        val divCx = if (mirror) 410f else 310f
        val floorCx = if (mirror) 205f else 515f
        val guardR = if (guardType == GuardType.HEAVY) 44f else 42f

        return LevelDefinition(
            number = number,
            chapterNumber = chapter,
            inkBudget = inkBudget.coerceAtLeast(25000),
            eraseRadius = eraseRadius,
            terrainRects = listOf(TerrainRect(x = 76f, y = 352f, width = 568f, height = 304f)),
            metalWalls = listOf(
                MetalWall(cx = shieldCx, cy = 708f, width = 224f, height = 26f),
                MetalWall(cx = divCx, cy = 968f, width = 26f, height = 500f),
                MetalWall(cx = floorCx, cy = 1098f, width = 370f, height = 24f)
            ),
            boulders = listOf(BoulderSpec(x = startX, y = 314f, radius = 34f)),
            guards = listOf(GuardSpec(x = targetX, y = 1018f, radius = guardR, type = guardType))
        )
    }

    private fun templateStaggeredDrop(
        number: Int,
        chapter: Int,
        mirror: Boolean,
        guardType: GuardType,
        inkBudget: Int,
        eraseRadius: Float = 50f,
        extraPatrol: Boolean = false
    ): LevelDefinition {
        val bx = if (mirror) 510f else 210f
        val guardX = if (mirror) 295f else 425f
        val guards = mutableListOf(
            GuardSpec(x = guardX, y = 1016f, radius = 42f, type = guardType, patrolRange = 32f)
        )
        if (extraPatrol) {
            guards.add(
                GuardSpec(
                    x = if (mirror) 410f else 310f,
                    y = 895f,
                    radius = 38f,
                    type = GuardType.PATROL
                )
            )
        }
        return LevelDefinition(
            number = number,
            chapterNumber = chapter,
            inkBudget = inkBudget,
            eraseRadius = eraseRadius,
            terrainRects = listOf(
                TerrainRect(x = 72f, y = 330f, width = 576f, height = 148f),
                TerrainRect(x = 72f, y = 620f, width = 576f, height = 180f)
            ),
            metalWalls = listOf(
                MetalWall(
                    cx = if (mirror) 525f else 195f,
                    cy = 710f,
                    width = 152f,
                    height = 24f,
                    angleDeg = if (mirror) -24f else 24f
                ),
                MetalWall(cx = 360f, cy = 1096f, width = 620f, height = 24f)
            ),
            boulders = listOf(BoulderSpec(x = bx, y = 290f, radius = 34f)),
            guards = guards
        )
    }

    private fun templateTwinDrop(
        number: Int,
        chapter: Int,
        leftType: GuardType,
        rightType: GuardType,
        inkBudget: Int,
        eraseRadius: Float = 50f,
        thirdPatrol: Boolean = false
    ): LevelDefinition {
        val guards = mutableListOf(
            GuardSpec(x = 265f, y = 995f, radius = if (leftType == GuardType.HEAVY) 44f else 42f, type = leftType),
            GuardSpec(x = 455f, y = 995f, radius = if (rightType == GuardType.HEAVY) 44f else 42f, type = rightType)
        )
        if (thirdPatrol) {
            guards.add(GuardSpec(x = 225f, y = 865f, radius = 38f, type = GuardType.PATROL))
        }
        return LevelDefinition(
            number = number,
            chapterNumber = chapter,
            inkBudget = inkBudget,
            eraseRadius = eraseRadius,
            terrainRects = listOf(
                TerrainRect(x = 76f, y = 318f, width = 568f, height = 152f),
                TerrainRect(x = 76f, y = 576f, width = 568f, height = 224f)
            ),
            metalWalls = listOf(
                MetalWall(cx = 148f, cy = 708f, width = 128f, height = 24f, angleDeg = 22f),
                MetalWall(cx = 572f, cy = 708f, width = 128f, height = 24f, angleDeg = -22f),
                MetalWall(cx = 360f, cy = 1020f, width = 26f, height = 430f)
            ),
            boulders = listOf(
                BoulderSpec(x = 176f, y = 282f, radius = 32f),
                BoulderSpec(x = 544f, y = 282f, radius = 32f)
            ),
            guards = guards
        )
    }

    private fun templateSideRicochet(
        number: Int,
        chapter: Int,
        mirror: Boolean,
        guardType: GuardType,
        inkBudget: Int,
        eraseRadius: Float = 52f,
        addGate: Boolean = false,
        addPit: Boolean = false,
        gateSpeed: Float = 0.42f
    ): LevelDefinition {
        val bx = if (mirror) 538f else 182f
        val defAngle = if (mirror) -35f else 35f
        val slabX = if (mirror) 396f else 68f
        val pillarX = if (mirror) 300f else 352f
        val roofCx = if (mirror) 188f else 532f
        val floorCx = if (mirror) 172f else 548f
        val guardX = if (mirror) 162f else 558f

        val gates = if (addGate) {
            listOf(MovingGateSpec(cx = 360f, cy = 830f, width = 24f, height = 108f, moveDx = 0f, moveDy = 86f, speedHz = gateSpeed))
        } else {
            emptyList()
        }
        val pits = if (addPit) {
            listOf(HazardPitSpec(x = 290f, y = WORLD_HEIGHT - 74f, width = 140f))
        } else {
            emptyList()
        }

        return LevelDefinition(
            number = number,
            chapterNumber = chapter,
            inkBudget = inkBudget,
            eraseRadius = eraseRadius,
            terrainRects = listOf(
                TerrainRect(x = slabX, y = 312f, width = 256f, height = 186f),
                TerrainRect(x = pillarX, y = 686f, width = 68f, height = 270f)
            ),
            metalWalls = listOf(
                MetalWall(cx = bx, cy = 878f, width = 220f, height = 28f, angleDeg = defAngle, restitution = 0.90f),
                MetalWall(cx = roofCx, cy = 636f, width = 268f, height = 28f),
                MetalWall(cx = floorCx, cy = 966f, width = 256f, height = 24f)
            ),
            movingGates = gates,
            hazardPits = pits,
            boulders = listOf(BoulderSpec(x = bx, y = 276f, radius = 32f, metalRestitution = 0.90f)),
            guards = listOf(GuardSpec(x = guardX, y = 824f, radius = 44f, type = guardType))
        )
    }

    private fun templateSideRicochetDouble(
        number: Int,
        chapter: Int,
        leftType: GuardType,
        rightType: GuardType,
        isBoss: Boolean,
        inkBudget: Int,
        eraseRadius: Float = 50f,
        addGate: Boolean = false,
        gateSpeed: Float = 0.42f,
        addThirdPatrol: Boolean = false,
        bossThirdType: GuardType = GuardType.HEAVY
    ): LevelDefinition {
        val gates = if (addGate) {
            listOf(MovingGateSpec(cx = 360f, cy = 680f, width = 92f, height = 24f, moveDx = 90f, moveDy = 0f, speedHz = gateSpeed))
        } else {
            emptyList()
        }
        val guards = mutableListOf(
            GuardSpec(x = 305f, y = 865f, radius = 40f, type = leftType),
            GuardSpec(x = 415f, y = 865f, radius = 40f, type = rightType)
        )
        if (isBoss) {
            guards.add(GuardSpec(x = 360f, y = 1045f, radius = 42f, type = bossThirdType))
        } else if (addThirdPatrol) {
            guards.add(GuardSpec(x = 360f, y = 1045f, radius = 38f, type = GuardType.PATROL))
        }
        return LevelDefinition(
            number = number,
            chapterNumber = chapter,
            isBoss = isBoss,
            inkBudget = inkBudget,
            eraseRadius = eraseRadius,
            terrainRects = listOf(
                TerrainRect(x = 68f, y = 304f, width = 220f, height = 166f),
                TerrainRect(x = 432f, y = 304f, width = 220f, height = 166f)
            ),
            metalWalls = listOf(
                MetalWall(cx = 160f, cy = 890f, width = 200f, height = 26f, angleDeg = 36f, restitution = 0.90f),
                MetalWall(cx = 560f, cy = 890f, width = 200f, height = 26f, angleDeg = -36f, restitution = 0.90f),
                MetalWall(cx = 360f, cy = 1138f, width = 460f, height = 24f)
            ),
            movingGates = gates,
            boulders = listOf(
                BoulderSpec(x = 160f, y = 268f, radius = 32f, metalRestitution = 0.90f),
                BoulderSpec(x = 560f, y = 268f, radius = 32f, metalRestitution = 0.90f)
            ),
            guards = guards
        )
    }

    private fun templateCannonRicochet(
        number: Int,
        chapter: Int,
        mirror: Boolean,
        guardType: GuardType,
        inkBudget: Int,
        eraseRadius: Float = 50f,
        addGate: Boolean = false,
        gateSpeed: Float = 0.44f,
        extraPatrol: Boolean = false
    ): LevelDefinition {
        val cannonX = if (mirror) 628f else 92f
        val cannonAngle = if (mirror) 180f else 0f
        val barrierX = if (mirror) 340f else 196f
        val bumperCx = if (mirror) 118f else 602f
        val bumperAngle = if (mirror) -55f else 55f
        val guard1X = if (mirror) 138f else 582f
        val lowerSlabX = if (mirror) 86f else 240f
        val guard2X = if (mirror) 525f else 195f
        val roofCx = if (mirror) 590f else 130f

        val gates = if (addGate) {
            listOf(MovingGateSpec(cx = 360f, cy = 620f, width = 100f, height = 24f, moveDx = 95f, moveDy = 0f, speedHz = gateSpeed))
        } else {
            emptyList()
        }
        val guards = mutableListOf(
            GuardSpec(x = guard1X, y = 678f, radius = 44f, type = guardType),
            GuardSpec(x = guard2X, y = 1122f, radius = 44f, type = GuardType.PATROL)
        )
        if (extraPatrol) {
            guards.add(
                GuardSpec(
                    x = if (mirror) 265f else 455f,
                    y = 950f,
                    radius = 38f,
                    type = GuardType.PATROL
                )
            )
        }

        return LevelDefinition(
            number = number,
            chapterNumber = chapter,
            inkBudget = inkBudget,
            eraseRadius = eraseRadius,
            terrainRects = listOf(
                TerrainRect(x = barrierX, y = 250f, width = 184f, height = 240f),
                TerrainRect(x = lowerSlabX, y = 786f, width = 394f, height = 224f)
            ),
            metalWalls = listOf(
                MetalWall(cx = bumperCx, cy = 448f, width = 172f, height = 28f, angleDeg = bumperAngle, restitution = 0.90f),
                MetalWall(cx = roofCx, cy = 786f, width = 132f, height = 24f)
            ),
            movingGates = gates,
            boulders = emptyList(),
            guards = guards,
            cannons = listOf(CannonSpec(x = cannonX, y = 358f, angleDeg = cannonAngle, fireInterval = 1.65f, shotSpeed = 980f))
        )
    }

    private fun templateCannonChain(
        number: Int,
        chapter: Int,
        mirror: Boolean,
        guard1Type: GuardType,
        guard2Type: GuardType,
        inkBudget: Int,
        eraseRadius: Float = 50f,
        addGate: Boolean = false,
        addPit: Boolean = false,
        gateSpeed: Float = 0.46f
    ): LevelDefinition {
        val gates = if (addGate) {
            listOf(MovingGateSpec(cx = 360f, cy = 920f, width = 90f, height = 22f, moveDx = 80f, moveDy = 0f, speedHz = gateSpeed))
        } else {
            emptyList()
        }
        val pits = if (addPit) {
            listOf(HazardPitSpec(x = 420f, y = WORLD_HEIGHT - 74f, width = 220f))
        } else {
            emptyList()
        }

        return LevelDefinition(
            number = number,
            chapterNumber = chapter,
            inkBudget = inkBudget,
            eraseRadius = eraseRadius,
            terrainRects = listOf(
                TerrainRect(x = 186f, y = 186f, width = 168f, height = 196f),
                TerrainRect(x = 468f, y = 648f, width = 70f, height = 190f),
                TerrainRect(x = 66f, y = 556f, width = 234f, height = 208f)
            ),
            metalWalls = listOf(
                MetalWall(cx = 600f, cy = 318f, width = 164f, height = 26f, angleDeg = 54f, restitution = 0.90f),
                MetalWall(cx = 604f, cy = 776f, width = 168f, height = 26f, angleDeg = -38f, restitution = 0.88f),
                MetalWall(cx = 136f, cy = 838f, width = 148f, height = 24f),
                MetalWall(cx = 360f, cy = 1045f, width = 24f, height = 340f)
            ),
            movingGates = gates,
            hazardPits = pits,
            boulders = listOf(BoulderSpec(x = 182f, y = 516f, radius = 34f)),
            guards = listOf(
                GuardSpec(x = 602f, y = 536f, radius = 40f, type = guard1Type),
                GuardSpec(x = 396f, y = 738f, radius = 40f, type = if (mirror) guard2Type else GuardType.PATROL),
                GuardSpec(x = 244f, y = 1046f, radius = 42f, type = guard2Type)
            ),
            cannons = listOf(CannonSpec(x = 92f, y = 282f, angleDeg = -10f, fireInterval = 1.80f, shotSpeed = 880f))
        )
    }

    private fun templateMovingGateDrop(
        number: Int,
        chapter: Int,
        mirror: Boolean,
        guardType: GuardType,
        inkBudget: Int,
        eraseRadius: Float = 48f,
        gateSpeed: Float = 0.40f
    ): LevelDefinition {
        val bx = if (mirror) 495f else 225f
        val pitX = if (mirror) 80f else 440f
        return LevelDefinition(
            number = number,
            chapterNumber = chapter,
            inkBudget = inkBudget,
            eraseRadius = eraseRadius,
            terrainRects = listOf(TerrainRect(x = 76f, y = 410f, width = 568f, height = 176f)),
            metalWalls = listOf(
                MetalWall(cx = bx, cy = 1068f, width = 250f, height = 24f)
            ),
            movingGates = listOf(
                MovingGateSpec(cx = 360f, cy = 760f, width = 180f, height = 26f, moveDx = 140f, moveDy = 0f, speedHz = gateSpeed)
            ),
            hazardPits = listOf(HazardPitSpec(x = pitX, y = WORLD_HEIGHT - 74f, width = 200f)),
            boulders = listOf(BoulderSpec(x = bx, y = 370f, radius = 36f)),
            guards = listOf(GuardSpec(x = bx, y = 985f, radius = if (guardType == GuardType.HEAVY) 44f else 40f, type = guardType))
        )
    }

    private fun templateHazardRamp(
        number: Int,
        chapter: Int,
        mirror: Boolean,
        guardType: GuardType,
        inkBudget: Int,
        eraseRadius: Float = 48f,
        addGate: Boolean = false,
        gateSpeed: Float = 0.42f
    ): LevelDefinition {
        val startX = if (mirror) 542f else 178f
        val targetX = if (mirror) 145f else 575f
        val shieldCx = if (mirror) 528f else 192f
        val divCx = if (mirror) 410f else 310f
        val floorCx = if (mirror) 205f else 515f
        val pitX = if (mirror) 435f else 48f

        val gates = if (addGate) {
            listOf(MovingGateSpec(cx = 360f, cy = 815f, width = 110f, height = 22f, moveDx = 0f, moveDy = 72f, speedHz = gateSpeed))
        } else {
            emptyList()
        }

        return LevelDefinition(
            number = number,
            chapterNumber = chapter,
            inkBudget = inkBudget,
            eraseRadius = eraseRadius,
            terrainRects = listOf(TerrainRect(x = 76f, y = 352f, width = 568f, height = 304f)),
            metalWalls = listOf(
                MetalWall(cx = shieldCx, cy = 708f, width = 224f, height = 26f),
                MetalWall(cx = divCx, cy = 968f, width = 26f, height = 500f),
                MetalWall(cx = floorCx, cy = 1098f, width = 370f, height = 24f)
            ),
            movingGates = gates,
            hazardPits = listOf(HazardPitSpec(x = pitX, y = WORLD_HEIGHT - 74f, width = 236f)),
            boulders = listOf(BoulderSpec(x = startX, y = 314f, radius = 34f)),
            guards = listOf(GuardSpec(x = targetX, y = 1018f, radius = 44f, type = guardType))
        )
    }

    private fun templateTwinCannonDrop(
        number: Int,
        chapter: Int,
        hasShield: Boolean,
        hasHeavy: Boolean,
        hasPits: Boolean,
        hasGates: Boolean,
        isBoss: Boolean,
        inkBudget: Int = 43000,
        eraseRadius: Float = 50f,
        gateSpeed: Float = 0.45f
    ): LevelDefinition {
        val g1 = if (hasHeavy) GuardType.HEAVY else GuardType.PATROL
        val g2 = if (hasShield) GuardType.SHIELD else GuardType.PATROL
        val g3 = if (hasHeavy) GuardType.HEAVY else GuardType.PATROL

        return LevelDefinition(
            number = number,
            chapterNumber = chapter,
            isBoss = isBoss,
            inkBudget = inkBudget,
            eraseRadius = eraseRadius,
            terrainRects = listOf(
                TerrainRect(x = 186f, y = 186f, width = 168f, height = 196f),
                TerrainRect(x = 468f, y = 648f, width = 70f, height = 190f),
                TerrainRect(x = 66f, y = 556f, width = 234f, height = 208f)
            ),
            metalWalls = listOf(
                MetalWall(cx = 600f, cy = 318f, width = 164f, height = 26f, angleDeg = 54f, restitution = 0.90f),
                MetalWall(cx = 604f, cy = 776f, width = 168f, height = 26f, angleDeg = -38f, restitution = 0.88f),
                MetalWall(cx = 136f, cy = 838f, width = 148f, height = 24f),
                MetalWall(cx = 360f, cy = 1045f, width = 24f, height = 340f)
            ),
            movingGates = if (hasGates) {
                listOf(MovingGateSpec(cx = 435f, cy = 935f, width = 90f, height = 22f, moveDx = 70f, moveDy = 0f, speedHz = gateSpeed))
            } else {
                emptyList()
            },
            hazardPits = if (hasPits) {
                listOf(HazardPitSpec(x = 460f, y = WORLD_HEIGHT - 74f, width = 196f))
            } else {
                emptyList()
            },
            boulders = listOf(BoulderSpec(x = 182f, y = 516f, radius = 34f)),
            guards = listOf(
                GuardSpec(x = 602f, y = 536f, radius = 40f, type = g1),
                GuardSpec(x = 396f, y = 738f, radius = 40f, type = g2),
                GuardSpec(x = 244f, y = 1046f, radius = 42f, type = g3)
            ),
            cannons = listOf(CannonSpec(x = 92f, y = 282f, angleDeg = -10f, fireInterval = 1.80f, shotSpeed = 880f))
        )
    }

    private fun templateMasterBoss(number: Int, isFinal: Boolean, gateSpeed: Float): LevelDefinition {
        return LevelDefinition(
            number = number,
            chapterNumber = 5,
            isBoss = true,
            inkBudget = if (isFinal) 45000 else 43000,
            eraseRadius = 48f,
            terrainRects = listOf(
                TerrainRect(x = 186f, y = 186f, width = 168f, height = 196f),
                TerrainRect(x = 468f, y = 648f, width = 70f, height = 190f),
                TerrainRect(x = 66f, y = 556f, width = 234f, height = 208f)
            ),
            metalWalls = listOf(
                MetalWall(cx = 600f, cy = 318f, width = 164f, height = 26f, angleDeg = 54f, restitution = 0.90f),
                MetalWall(cx = 604f, cy = 776f, width = 168f, height = 26f, angleDeg = -38f, restitution = 0.88f),
                MetalWall(cx = 136f, cy = 838f, width = 148f, height = 24f),
                MetalWall(cx = 360f, cy = 1045f, width = 24f, height = 340f)
            ),
            movingGates = listOf(
                MovingGateSpec(cx = 435f, cy = 940f, width = 94f, height = 22f, moveDx = 76f, moveDy = 0f, speedHz = gateSpeed)
            ),
            hazardPits = listOf(
                HazardPitSpec(x = 440f, y = WORLD_HEIGHT - 74f, width = 220f)
            ),
            boulders = listOf(BoulderSpec(x = 182f, y = 516f, radius = 34f)),
            guards = listOf(
                GuardSpec(x = 602f, y = 536f, radius = 42f, type = GuardType.HEAVY),
                GuardSpec(x = 396f, y = 738f, radius = 40f, type = GuardType.SHIELD),
                GuardSpec(x = 244f, y = 1046f, radius = 44f, type = GuardType.HEAVY)
            ),
            cannons = listOf(CannonSpec(x = 92f, y = 282f, angleDeg = -10f, fireInterval = 1.65f, shotSpeed = 880f))
        )
    }
}
