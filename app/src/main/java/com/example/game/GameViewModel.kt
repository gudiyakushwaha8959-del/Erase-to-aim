package com.example.game

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class GameViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        private const val PREFS_NAME = "erase_to_aim_progress_v2"
        private const val KEY_MUSIC = "music_enabled"
        private const val KEY_SFX = "sfx_enabled"
        private const val KEY_UNLOCKED = "highest_unlocked"
        private const val KEY_STAR_PREFIX = "level_stars_"

        private const val GRAVITY = 860f
        private const val SUBSTEPS = 4
        private const val MAX_DT = 1f / 30f
        private const val MAX_TRAIL_POINTS = 14
        private const val MAX_CANNON_BALLS = 6
        private const val OUT_OF_INK_DELAY = 2.4f
        private const val HEAVY_ONE_SHOT_SPEED = 760f

        // Playable drafting-sheet interior bounds
        const val PLAY_LEFT = 24f
        const val PLAY_RIGHT = WORLD_WIDTH - 24f
        const val PLAY_TOP = 154f
        const val PLAY_BOTTOM = WORLD_HEIGHT - 36f
    }

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val audio = GameAudioEngine()
    val terrain = DestructibleTerrain()

    val boulders = mutableListOf<BoulderState>()
    val guards = mutableListOf<GuardState>()
    val movingGates = mutableListOf<MovingGateState>()
    val cannons = mutableListOf<CannonState>()
    val particles = mutableListOf<Particle>()
    val ragdolls = mutableListOf<RagdollGuard>()
    val poofs = mutableListOf<PoofEffect>()
    val popups = mutableListOf<FloatingPopup>()

    private var nextBoulderId = 1
    private var inkUsed = 0
    private var currentScore = 0
    private var lastEraseX = 0f
    private var lastEraseY = 0f
    private var hasActiveStroke = false
    private var shakeIntensity = 0f
    private var hitstopTimer = 0f
    private var outOfInkTimer = 0f
    private var winDelayTimer = -1f
    private var gateTime = 0f
    private var animTime = 0f
    private var worldVersion = 0
    private var terrainVersion = 0
    private var highestUnlocked = 0

    private val _snapshot = MutableStateFlow(GameSnapshot())
    val snapshot: StateFlow<GameSnapshot> = _snapshot.asStateFlow()

    val currentLevel: LevelDefinition
        get() = LevelGenerator100.all[_snapshot.value.levelIndex]

    init {
        BGM.init()
        BGM.setMuted(!prefs.getBoolean(KEY_MUSIC, true))
        audio.sfxEnabled = prefs.getBoolean(KEY_SFX, true)
        val starsMap = loadAllStars()
        highestUnlocked = computeHighestUnlocked(starsMap)
        _snapshot.value = GameSnapshot(
            screen = AppScreen.LOBBY,
            levelIndex = highestUnlocked,
            totalLevels = TOTAL_LEVELS,
            chapterNumber = Chapters.forLevelNumber(highestUnlocked + 1).number,
            musicEnabled = !BGM.isMuted(),
            sfxEnabled = audio.sfxEnabled,
            highestUnlockedIndex = highestUnlocked,
            selectedChapterTab = highestUnlocked / 20,
            completedStars = starsMap,
            totalStarsEarned = starsMap.values.sum()
        )
        BGM.setMode(BgmMode.LOBBY)
    }

    fun unlockAudio() {
        BGM.unlock()
    }

    fun onForegroundChanged(isForeground: Boolean) {
        BGM.onForegroundChanged(isForeground)
    }

    fun playFromLobby() {
        loadLevel(highestUnlocked, switchToPlaying = true)
    }

    fun openLobby() {
        hasActiveStroke = false
        val starsMap = loadAllStars()
        _snapshot.value = _snapshot.value.copy(
            screen = AppScreen.LOBBY,
            phase = GamePhase.PLAYING,
            showLevelSelect = false,
            showResetConfirm = false,
            isErasing = false,
            highestUnlockedIndex = highestUnlocked,
            completedStars = starsMap,
            totalStarsEarned = starsMap.values.sum()
        )
        BGM.setMode(BgmMode.LOBBY)
    }

    fun isLevelCompleted(index: Int): Boolean {
        if (index !in 0 until TOTAL_LEVELS) return false
        return prefs.getInt("$KEY_STAR_PREFIX$index", 0) > 0
    }

    fun isLevelUnlocked(index: Int): Boolean {
        if (index == 0) return true
        if (index !in 1 until TOTAL_LEVELS) return false
        return isLevelCompleted(index - 1)
    }

    fun loadLevel(index: Int, switchToPlaying: Boolean = true) {
        val safeIndex = index.coerceIn(0, LevelGenerator100.all.lastIndex)
        if (!isLevelUnlocked(safeIndex)) return
        loadLevelUnchecked(safeIndex, switchToPlaying)
    }

    internal fun loadLevelUnchecked(index: Int, switchToPlaying: Boolean = true) {
        val safeIndex = index.coerceIn(0, LevelGenerator100.all.lastIndex)
        val level = LevelGenerator100.all[safeIndex]

        terrain.load(level.terrainRects)
        boulders.clear()
        guards.clear()
        movingGates.clear()
        cannons.clear()
        particles.clear()
        ragdolls.clear()
        poofs.clear()
        popups.clear()

        nextBoulderId = 1
        level.boulders.forEach { spec ->
            boulders.add(
                BoulderState(
                    id = nextBoulderId++,
                    x = spec.x,
                    y = spec.y,
                    radius = spec.radius,
                    metalRestitution = spec.metalRestitution,
                    terrainRestitution = spec.terrainRestitution
                )
            )
        }
        level.guards.forEachIndexed { idx, spec ->
            guards.add(
                GuardState(
                    id = idx,
                    baseX = spec.x,
                    baseY = spec.y,
                    radius = spec.radius,
                    type = spec.type,
                    patrolRange = spec.patrolRange,
                    patrolSpeed = spec.patrolSpeed
                )
            )
        }
        level.movingGates.forEach { spec ->
            movingGates.add(MovingGateState(spec))
        }
        level.cannons.forEachIndexed { idx, spec ->
            cannons.add(CannonState(id = idx, spec = spec))
        }

        inkUsed = 0
        currentScore = 0
        hasActiveStroke = false
        shakeIntensity = 0f
        hitstopTimer = 0f
        outOfInkTimer = 0f
        winDelayTimer = -1f
        gateTime = 0f
        terrainVersion++
        worldVersion++

        updateCannonSightlines()

        val starsMap = loadAllStars()
        _snapshot.value = GameSnapshot(
            screen = if (switchToPlaying) AppScreen.PLAYING else _snapshot.value.screen,
            levelIndex = safeIndex,
            totalLevels = TOTAL_LEVELS,
            chapterNumber = level.chapterNumber,
            isBossLevel = level.isBoss,
            phase = GamePhase.PLAYING,
            failReason = FailReason.NONE,
            inkRemaining = 1f,
            guardsDefeated = 0,
            guardsTotal = level.guards.size,
            score = 0,
            showTutorial = level.tutorialHint != null,
            isErasing = false,
            eraseRadius = level.eraseRadius,
            musicEnabled = audio.musicEnabled,
            sfxEnabled = audio.sfxEnabled,
            showLevelSelect = false,
            showResetConfirm = false,
            selectedChapterTab = safeIndex / 20,
            highestUnlockedIndex = highestUnlocked,
            completedStars = starsMap,
            totalStarsEarned = starsMap.values.sum(),
            worldVersion = worldVersion,
            terrainVersion = terrainVersion,
            animTime = animTime
        )
        if (switchToPlaying) {
            BGM.setMode(BgmMode.PLAY)
        }
    }

    fun resetLevel() {
        loadLevel(_snapshot.value.levelIndex, switchToPlaying = true)
    }

    fun nextLevel() {
        val current = _snapshot.value.levelIndex
        val next = (current + 1).coerceAtMost(TOTAL_LEVELS - 1)
        if (next == current || !isLevelUnlocked(next)) return
        loadLevel(next, switchToPlaying = true)
    }

    fun pauseGame() {
        if (_snapshot.value.phase == GamePhase.PLAYING && _snapshot.value.screen == AppScreen.PLAYING) {
            hasActiveStroke = false
            _snapshot.value = _snapshot.value.copy(phase = GamePhase.PAUSED, isErasing = false)
            BGM.setMode(BgmMode.NONE)
        }
    }

    fun resumeGame() {
        if (_snapshot.value.phase == GamePhase.PAUSED) {
            _snapshot.value = _snapshot.value.copy(phase = GamePhase.PLAYING)
            BGM.setMode(BgmMode.PLAY)
        }
    }

    fun setShowLevelSelect(show: Boolean) {
        val tab = if (show) _snapshot.value.levelIndex / 20 else _snapshot.value.selectedChapterTab
        _snapshot.value = _snapshot.value.copy(showLevelSelect = show, selectedChapterTab = tab)
    }

    fun selectChapterTab(chapterIdx: Int) {
        _snapshot.value = _snapshot.value.copy(selectedChapterTab = chapterIdx.coerceIn(0, Chapters.all.lastIndex))
    }

    fun setShowResetConfirm(show: Boolean) {
        _snapshot.value = _snapshot.value.copy(showResetConfirm = show)
    }

    fun confirmResetProgress() {
        val editor = prefs.edit()
        for (i in 0 until TOTAL_LEVELS) {
            editor.remove("$KEY_STAR_PREFIX$i")
        }
        editor.putInt(KEY_UNLOCKED, 0)
        editor.apply()
        highestUnlocked = 0
        _snapshot.value = _snapshot.value.copy(
            levelIndex = 0,
            highestUnlockedIndex = 0,
            completedStars = emptyMap(),
            totalStarsEarned = 0,
            selectedChapterTab = 0,
            showResetConfirm = false,
            showLevelSelect = false
        )
    }

    fun toggleMusic() {
        BGM.unlock()
        BGM.setMuted(!BGM.isMuted())
        val updated = !BGM.isMuted()
        prefs.edit().putBoolean(KEY_MUSIC, updated).apply()
        _snapshot.value = _snapshot.value.copy(musicEnabled = updated)
    }

    fun toggleSfx() {
        val updated = !audio.sfxEnabled
        audio.sfxEnabled = updated
        prefs.edit().putBoolean(KEY_SFX, updated).apply()
        _snapshot.value = _snapshot.value.copy(sfxEnabled = updated)
    }

    fun onEraseStart(worldX: Float, worldY: Float) {
        BGM.unlock()
        val s = _snapshot.value
        if (s.screen != AppScreen.PLAYING || s.phase != GamePhase.PLAYING || s.showLevelSelect) return
        hasActiveStroke = true
        lastEraseX = worldX
        lastEraseY = worldY
        performEraseSegment(worldX, worldY, worldX, worldY)
    }

    fun onEraseMove(worldX: Float, worldY: Float) {
        val s = _snapshot.value
        if (s.screen != AppScreen.PLAYING || s.phase != GamePhase.PLAYING || s.showLevelSelect) return
        if (!hasActiveStroke) {
            onEraseStart(worldX, worldY)
            return
        }
        performEraseSegment(lastEraseX, lastEraseY, worldX, worldY)
        lastEraseX = worldX
        lastEraseY = worldY
    }

    fun onEraseEnd() {
        hasActiveStroke = false
        if (_snapshot.value.isErasing) {
            _snapshot.value = _snapshot.value.copy(isErasing = false)
        }
    }

    private fun performEraseSegment(x0: Float, y0: Float, x1: Float, y1: Float) {
        val level = currentLevel
        val remainingCells = (level.inkBudget - inkUsed).coerceAtLeast(0)
        var didErase = false

        if (remainingCells > 0) {
            val erased = terrain.eraseLine(x0, y0, x1, y1, level.eraseRadius) { px, py, count ->
                if (count > 25) {
                    spawnEraseDust(px, py, level.eraseRadius)
                }
            }
            if (erased > 0) {
                didErase = true
                inkUsed = min(level.inkBudget, inkUsed + erased)
                terrainVersion++
                audio.playEraseTick()
                outOfInkTimer = 0f
            }
        }

        val hideTutorial = _snapshot.value.showTutorial && (didErase || hypot(x1 - x0, y1 - y0) > 6f)
        val inkFrac = (1f - inkUsed.toFloat() / level.inkBudget.toFloat()).coerceIn(0f, 1f)

        _snapshot.value = _snapshot.value.copy(
            isErasing = true,
            cursorWorldX = x1,
            cursorWorldY = y1,
            inkRemaining = inkFrac,
            showTutorial = if (hideTutorial) false else _snapshot.value.showTutorial,
            terrainVersion = terrainVersion
        )
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, MAX_DT)
        animTime += dt

        val state = _snapshot.value
        if (state.screen != AppScreen.PLAYING) {
            worldVersion++
            _snapshot.value = state.copy(worldVersion = worldVersion, animTime = animTime)
            return
        }
        if (state.phase == GamePhase.PAUSED || state.showLevelSelect) {
            return
        }

        // Hitstop micro-freeze for juicy comic KO impact!
        if (hitstopTimer > 0f) {
            hitstopTimer = max(0f, hitstopTimer - dt)
            updateEffects(dt * 0.25f)
            worldVersion++
            _snapshot.value = state.copy(
                worldVersion = worldVersion,
                screenShakeX = (Random.nextFloat() * 2f - 1f) * shakeIntensity,
                screenShakeY = (Random.nextFloat() * 2f - 1f) * shakeIntensity,
                animTime = animTime
            )
            return
        }

        val shakeX: Float
        val shakeY: Float
        if (shakeIntensity > 0.12f) {
            shakeX = (Random.nextFloat() * 2f - 1f) * shakeIntensity
            shakeY = (Random.nextFloat() * 2f - 1f) * shakeIntensity
            shakeIntensity *= 0.84f
        } else {
            shakeIntensity = 0f
            shakeX = 0f
            shakeY = 0f
        }

        updateEffects(dt)

        if (state.phase == GamePhase.PLAYING) {
            val level = currentLevel
            gateTime += dt
            updateMovingGates()
            updateGuards(dt)
            updateCannonSightlines()
            updateCannons(dt)

            val allWalls = ArrayList<MetalWall>(level.metalWalls.size + movingGates.size)
            allWalls.addAll(level.metalWalls)
            for (g in movingGates) allWalls.add(g.toMetalWall())

            val subDt = dt / SUBSTEPS
            repeat(SUBSTEPS) {
                stepBoulders(subDt, allWalls, level.hazardPits)
                if (winDelayTimer < 0f && checkHazardPitFailure(level.hazardPits)) {
                    triggerFailure(FailReason.HAZARD_PIT)
                    return
                }
            }

            // Trails & cooldowns
            boulders.forEach { b ->
                b.age += dt
                if (b.soundCooldown > 0f) b.soundCooldown -= dt
                val speed = hypot(b.vx, b.vy)
                if (speed > 65f) {
                    b.trail.add(TrailPoint(b.x, b.y))
                    if (b.trail.size > MAX_TRAIL_POINTS) b.trail.removeAt(0)
                } else if (b.trail.isNotEmpty()) {
                    b.trail.removeAt(0)
                }
            }

            if (boulders.size > level.boulders.size + MAX_CANNON_BALLS) {
                val oldestIdx = boulders.indexOfFirst { it.isCannonBall && it.age > 3.5f }
                if (oldestIdx >= 0) boulders.removeAt(oldestIdx)
            }

            // Victory check
            val defeatedCount = guards.count { !it.alive }
            if (defeatedCount == guards.size && guards.isNotEmpty()) {
                if (winDelayTimer < 0f) {
                    winDelayTimer = 0.65f
                } else {
                    winDelayTimer -= dt
                    if (winDelayTimer <= 0f) {
                        val savedPct = ((1f - inkUsed.toFloat() / level.inkBudget.toFloat()) * 100f)
                            .toInt()
                            .coerceIn(0, 100)
                        val inkFrac = savedPct / 100f
                        val stars = when {
                            inkFrac >= STAR_3_THRESHOLD -> 3
                            inkFrac >= STAR_2_THRESHOLD -> 2
                            else -> 1
                        }
                        val inkBonus = savedPct * 4
                        currentScore += inkBonus
                        saveWinProgress(state.levelIndex, stars)
                        audio.playWin()
                        BGM.setMode(BgmMode.WIN)
                        worldVersion++
                        val starsMap = loadAllStars()
                        _snapshot.value = state.copy(
                            phase = GamePhase.WON,
                            guardsDefeated = defeatedCount,
                            score = currentScore,
                            starsEarned = stars,
                            inkSavedPercent = savedPct,
                            highestUnlockedIndex = highestUnlocked,
                            completedStars = starsMap,
                            totalStarsEarned = starsMap.values.sum(),
                            isErasing = false,
                            worldVersion = worldVersion,
                            screenShakeX = shakeX,
                            screenShakeY = shakeY,
                            animTime = animTime
                        )
                        return
                    }
                }
            } else if (state.inkRemaining <= 0.001f) {
                val anyFastMotion = boulders.any { hypot(it.vx, it.vy) > 55f }
                val anyActiveCannon = cannons.any { it.hasClearSight }
                if (!anyFastMotion && !anyActiveCannon) {
                    outOfInkTimer += dt
                    if (outOfInkTimer >= OUT_OF_INK_DELAY) {
                        triggerFailure(FailReason.OUT_OF_INK)
                        return
                    }
                } else {
                    outOfInkTimer = 0f
                }
            }

            worldVersion++
            _snapshot.value = state.copy(
                guardsDefeated = defeatedCount,
                score = currentScore,
                worldVersion = worldVersion,
                screenShakeX = shakeX,
                screenShakeY = shakeY,
                animTime = animTime
            )
        } else {
            worldVersion++
            _snapshot.value = state.copy(
                worldVersion = worldVersion,
                screenShakeX = shakeX,
                screenShakeY = shakeY,
                animTime = animTime
            )
        }
    }

    private fun triggerFailure(reason: FailReason) {
        audio.playFail()
        shakeIntensity = max(shakeIntensity, 7f)
        worldVersion++
        _snapshot.value = _snapshot.value.copy(
            phase = GamePhase.FAILED,
            failReason = reason,
            guardsDefeated = guards.count { !it.alive },
            isErasing = false,
            worldVersion = worldVersion,
            animTime = animTime
        )
    }

    private fun checkHazardPitFailure(pits: List<HazardPitSpec>): Boolean {
        if (pits.isEmpty()) return false
        for (b in boulders) {
            if (b.isCannonBall) continue
            for (pit in pits) {
                if (b.x >= pit.x + 8f && b.x <= pit.x + pit.width - 8f && b.y + b.radius >= pit.y + 10f) {
                    spawnTargetBurst(b.x, pit.y + 8f, b.radius)
                    return true
                }
            }
        }
        return false
    }

    private fun updateMovingGates() {
        for (gate in movingGates) {
            val s = gate.spec
            val wave = sin(gateTime * s.speedHz * 2f * PI.toFloat() + s.phaseOffset)
            gate.cx = s.cx + s.moveDx * wave
            gate.cy = s.cy + s.moveDy * wave
        }
    }

    private fun updateGuards(dt: Float) {
        for (g in guards) {
            if (!g.alive) {
                if (g.popProgress < 1f) g.popProgress = min(1f, g.popProgress + dt * 3.5f)
                continue
            }
            if (g.hitCooldown > 0f) g.hitCooldown = max(0f, g.hitCooldown - dt)
            if (g.hurtFlash > 0f) g.hurtFlash = max(0f, g.hurtFlash - dt * 3.8f)
            if (g.shieldFlash > 0f) g.shieldFlash = max(0f, g.shieldFlash - dt * 4.2f)

            g.lookPhase += dt
            if (g.patrolRange > 0f) {
                g.x = g.baseX + sin(animTime * g.patrolSpeed + g.id) * g.patrolRange
            }

            // Track eyes toward the nearest boulder/cannonball & raise "!" alert when close
            var nearestDist = Float.MAX_VALUE
            var nearestDx = 0f
            var nearestDy = 0f
            var danger = 0f
            for (b in boulders) {
                val dx = b.x - g.x
                val dy = b.y - g.y
                val dist = hypot(dx, dy)
                if (dist < nearestDist) {
                    nearestDist = dist
                    nearestDx = dx
                    nearestDy = dy
                }
                if (dist < 230f) {
                    val closeness = (1f - dist / 230f).coerceIn(0f, 1f)
                    if (closeness > danger) danger = closeness
                }
            }
            val targetEyeX: Float
            val targetEyeY: Float
            if (nearestDist < Float.MAX_VALUE && nearestDist > 1f) {
                targetEyeX = (nearestDx / nearestDist).coerceIn(-1f, 1f)
                targetEyeY = (nearestDy / nearestDist).coerceIn(-1f, 1f)
            } else {
                targetEyeX = sin(g.lookPhase * 1.4f) * 0.6f
                targetEyeY = 0f
            }
            g.eyeDirX = g.eyeDirX * 0.78f + targetEyeX * 0.22f
            g.eyeDirY = g.eyeDirY * 0.78f + targetEyeY * 0.22f
            g.alertLevel = g.alertLevel * 0.78f + danger * 0.22f
        }
    }

    private fun updateEffects(dt: Float) {
        // Particles
        val pIter = particles.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            p.life -= dt
            if (p.life <= 0f) {
                pIter.remove()
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            if (p.kind != ParticleKind.ERASE_DUST) {
                p.vy += 420f * dt
            } else {
                p.vx *= 0.94f
                p.vy *= 0.94f
            }
        }
        while (particles.size > 160) particles.removeAt(0)

        // Ragdoll guards spinning out after KO
        val rIter = ragdolls.iterator()
        while (rIter.hasNext()) {
            val r = rIter.next()
            r.life -= dt
            if (r.life <= 0f) {
                rIter.remove()
                continue
            }
            r.vy += 760f * dt
            r.x += r.vx * dt
            r.y += r.vy * dt
            r.rotation += r.rotVel * dt
        }

        // Comic POOF bursts
        val poofIter = poofs.iterator()
        while (poofIter.hasNext()) {
            val pf = poofIter.next()
            pf.life -= dt
            if (pf.life <= 0f) poofIter.remove()
        }

        // Floating score popups
        val popIter = popups.iterator()
        while (popIter.hasNext()) {
            val pop = popIter.next()
            pop.life -= dt
            if (pop.life <= 0f) {
                popIter.remove()
                continue
            }
            pop.y -= 58f * dt
        }
    }

    private fun updateCannonSightlines() {
        for (cannon in cannons) {
            val rad = Math.toRadians(cannon.spec.angleDeg.toDouble()).toFloat()
            val dx = cos(rad)
            val dy = sin(rad)
            val muzzleX = cannon.spec.x + dx * 44f
            val muzzleY = cannon.spec.y + dy * 44f

            val distTerrain = terrain.raycast(muzzleX, muzzleY, dx, dy, 680f)
            val distMetal = raycastMetalWalls(muzzleX, muzzleY, dx, dy, distTerrain)
            val dist = min(distTerrain, distMetal)

            cannon.sightEndX = muzzleX + dx * dist
            cannon.sightEndY = muzzleY + dy * dist
            cannon.hasClearSight = dist >= cannon.spec.clearSightThreshold
        }
    }

    private fun raycastMetalWalls(x0: Float, y0: Float, dx: Float, dy: Float, maxDist: Float): Float {
        val walls = currentLevel.metalWalls
        var d = 0f
        while (d < maxDist) {
            val px = x0 + dx * d
            val py = y0 + dy * d
            if (px < PLAY_LEFT || px > PLAY_RIGHT || py < PLAY_TOP || py > PLAY_BOTTOM) return d
            for (wall in walls) {
                val relX = px - wall.cx
                val relY = py - wall.cy
                val lx = relX * wall.cosA + relY * wall.sinA
                val ly = -relX * wall.sinA + relY * wall.cosA
                if (abs(lx) <= wall.halfW && abs(ly) <= wall.halfH) return d
            }
            d += 6f
        }
        return maxDist
    }

    private fun updateCannons(dt: Float) {
        for (cannon in cannons) {
            if (cannon.recoil > 0f) cannon.recoil = max(0f, cannon.recoil - dt * 28f)
            if (!cannon.hasClearSight) {
                cannon.timer = 0.25f
                continue
            }
            cannon.timer -= dt
            if (cannon.timer <= 0f) {
                fireCannon(cannon)
                cannon.timer = cannon.spec.fireInterval
            }
        }
    }

    private fun fireCannon(cannon: CannonState) {
        val spec = cannon.spec
        val rad = Math.toRadians(spec.angleDeg.toDouble()).toFloat()
        val dx = cos(rad)
        val dy = sin(rad)

        val activeBalls = boulders.count { it.isCannonBall }
        if (activeBalls >= MAX_CANNON_BALLS) {
            val idx = boulders.indexOfFirst { it.isCannonBall }
            if (idx >= 0) boulders.removeAt(idx)
        }

        val muzzleX = spec.x + dx * 48f
        val muzzleY = spec.y + dy * 48f
        boulders.add(
            BoulderState(
                id = nextBoulderId++,
                x = muzzleX,
                y = muzzleY,
                vx = dx * spec.shotSpeed,
                vy = dy * spec.shotSpeed,
                radius = spec.shotRadius,
                isCannonBall = true,
                metalRestitution = 0.90f,
                terrainRestitution = 0.36f
            )
        )
        cannon.recoil = 10f
        shakeIntensity = max(shakeIntensity, 4.5f)
        spawnMetalSparks(muzzleX, muzzleY, dx, dy, 6)
        audio.playCannonFire()
    }

    private fun stepBoulders(dt: Float, metalWalls: List<MetalWall>, pits: List<HazardPitSpec>) {
        // 1. Integrate gravity & velocity
        for (b in boulders) {
            b.vy += GRAVITY * dt
            b.vx *= 0.9992f
            b.x += b.vx * dt
            b.y += b.vy * dt
            b.rotation += (b.vx / max(10f, b.radius)) * dt
        }

        // 2. Outer frame bounds
        for (b in boulders) {
            val r = b.radius
            if (b.x - r < PLAY_LEFT) {
                b.x = PLAY_LEFT + r
                if (b.vx < 0f) {
                    if (abs(b.vx) > 220f && b.soundCooldown <= 0f) {
                        audio.playMetalBounce()
                        b.soundCooldown = 0.08f
                    }
                    b.vx = -b.vx * 0.62f
                }
            }
            if (b.x + r > PLAY_RIGHT) {
                b.x = PLAY_RIGHT - r
                if (b.vx > 0f) {
                    if (abs(b.vx) > 220f && b.soundCooldown <= 0f) {
                        audio.playMetalBounce()
                        b.soundCooldown = 0.08f
                    }
                    b.vx = -b.vx * 0.62f
                }
            }
            if (b.y - r < PLAY_TOP) {
                b.y = PLAY_TOP + r
                if (b.vy < 0f) b.vy = -b.vy * 0.5f
            }
            // Skip bottom bounce directly above a hazard pit so boulders visibly plunge in!
            val overPit = !b.isCannonBall && pits.any { b.x >= it.x + 8f && b.x <= it.x + it.width - 8f }
            if (!overPit && b.y + r > PLAY_BOTTOM) {
                b.y = PLAY_BOTTOM - r
                if (b.vy > 0f) {
                    if (b.vy > 260f && b.soundCooldown <= 0f) {
                        audio.playSlateBounce()
                        shakeIntensity = max(shakeIntensity, 2.5f)
                        b.soundCooldown = 0.09f
                    }
                    b.vy = -b.vy * 0.28f
                    b.vx *= 0.97f
                }
            }
        }

        // 3. Static + Moving Metal Walls
        for (b in boulders) {
            for (wall in metalWalls) {
                resolveMetalWallCollision(b, wall)
            }
        }

        // 4. Destructible slate terrain
        for (b in boulders) {
            val hit = terrain.collideCircle(b.x, b.y, b.radius) ?: continue
            b.x += hit.normalX * hit.depth
            b.y += hit.normalY * hit.depth

            val vn = b.vx * hit.normalX + b.vy * hit.normalY
            if (vn < 0f) {
                val e = b.terrainRestitution
                b.vx -= (1f + e) * vn * hit.normalX
                b.vy -= (1f + e) * vn * hit.normalY

                val tx = -hit.normalY
                val ty = hit.normalX
                val vt = b.vx * tx + b.vy * ty
                val drag = if (b.isCannonBall) 0.996f else 0.992f
                b.vx -= vt * (1f - drag) * tx
                b.vy -= vt * (1f - drag) * ty

                if (abs(vn) > 260f && b.soundCooldown <= 0f) {
                    audio.playSlateBounce()
                    b.soundCooldown = 0.1f
                }
            }
        }

        // 5. Boulder-to-boulder collisions
        for (i in 0 until boulders.size) {
            for (j in i + 1 until boulders.size) {
                resolveBoulderPair(boulders[i], boulders[j])
            }
        }

        // 6. Guard collisions (Patrol, Shield, Heavy!)
        for (b in boulders) {
            for (g in guards) {
                if (!g.alive || g.hitCooldown > 0f) continue
                val dx = b.x - g.x
                val dy = b.y - g.y
                val dist = hypot(dx, dy)
                if (dist > b.radius + g.radius * 0.96f) continue

                val nx = if (dist > 0.001f) dx / dist else 0f
                val ny = if (dist > 0.001f) dy / dist else -1f
                val impactSpeed = hypot(b.vx, b.vy)

                // SHIELD GUARD: top dome blocks pure vertical overhead drops!
                // Side hits, low angles, ricochets, or fast diagonal hits cleanly knock them out!
                if (g.type == GuardType.SHIELD && ny < -0.78f && abs(nx) < 0.62f && !b.isCannonBall) {
                    b.y = g.y - (b.radius + g.radius * 0.98f)
                    if (b.vy > 0f) {
                        b.vy = -b.vy * 0.68f
                        b.vx += (if (dx >= 0f) 1f else -1f) * 165f
                    }
                    g.hitCooldown = 0.22f
                    g.shieldFlash = 1f
                    shakeIntensity = max(shakeIntensity, 4f)
                    spawnMetalSparks(g.x + nx * g.radius * 0.7f, g.y - g.radius * 0.7f, nx, ny, 7)
                    popups.add(FloatingPopup(g.x, g.y - g.radius - 16f, "BLOCKED!", isAccent = false))
                    audio.playShieldBlock()
                    continue
                }

                // HEAVY GUARD: 2 HP unless hit by a high-speed slam!
                if (g.type == GuardType.HEAVY && g.hp > 1 && impactSpeed < HEAVY_ONE_SHOT_SPEED) {
                    g.hp -= 1
                    g.armorCracked = true
                    g.hurtFlash = 1f
                    g.hitCooldown = 0.24f
                    val vn = b.vx * nx + b.vy * ny
                    if (vn < 0f) {
                        b.vx -= 1.6f * vn * nx
                        b.vy -= 1.6f * vn * ny
                    }
                    shakeIntensity = max(shakeIntensity, 6.5f)
                    spawnMetalSparks(g.x, g.y, nx, ny, 10)
                    popups.add(FloatingPopup(g.x, g.y - g.radius - 18f, "CRACK!", isAccent = true))
                    currentScore += 50
                    audio.playArmorCrack()
                    continue
                }

                // ELIMINATE GUARD!
                val wasHeavyOneShot = g.type == GuardType.HEAVY && g.hp == g.maxHp
                val pts = when {
                    wasHeavyOneShot -> 350
                    g.type == GuardType.HEAVY -> 200
                    g.type == GuardType.SHIELD -> 150
                    else -> 100
                }
                g.hp = 0
                g.alive = false
                g.popProgress = 0.01f
                currentScore += pts

                // Knockback bounce on the impacting boulder for crisp tactile weight
                val vn = b.vx * nx + b.vy * ny
                if (vn < 0f) {
                    b.vx -= 1.32f * vn * nx
                    b.vy -= 1.32f * vn * ny
                }

                // Spinning ragdoll knockback burst
                val knockVx = (b.vx * -0.45f).coerceIn(-340f, 340f) + if (dx >= 0f) -180f else 180f
                val knockVy = -270f - Random.nextFloat() * 120f
                ragdolls.add(
                    RagdollGuard(
                        x = g.x,
                        y = g.y,
                        vx = knockVx,
                        vy = knockVy,
                        radius = g.radius,
                        type = g.type,
                        rotVel = (if (knockVx >= 0f) 1f else -1f) * (9f + Random.nextFloat() * 5f)
                    )
                )
                poofs.add(PoofEffect(g.x, g.y, g.radius * 1.05f, life = 0.42f, maxLife = 0.42f))
                popups.add(
                    FloatingPopup(
                        x = g.x,
                        y = g.y - g.radius - 14f,
                        text = if (wasHeavyOneShot) "KO! +$pts" else "KO",
                        isAccent = true,
                        life = 0.75f,
                        maxLife = 0.75f
                    )
                )
                spawnTargetBurst(g.x, g.y, g.radius)
                hitstopTimer = 0.048f
                shakeIntensity = max(shakeIntensity, 9f)
                audio.playGuardPoof()
            }
        }
    }

    private fun resolveMetalWallCollision(b: BoulderState, wall: MetalWall) {
        val relX = b.x - wall.cx
        val relY = b.y - wall.cy

        val lx = relX * wall.cosA + relY * wall.sinA
        val ly = -relX * wall.sinA + relY * wall.cosA

        val clampedX = lx.coerceIn(-wall.halfW, wall.halfW)
        val clampedY = ly.coerceIn(-wall.halfH, wall.halfH)

        val dx = lx - clampedX
        val dy = ly - clampedY
        val distSq = dx * dx + dy * dy
        val r = b.radius
        if (distSq >= r * r) return

        val dist = sqrt(distSq)
        val localNx: Float
        val localNy: Float
        val depth: Float

        if (dist > 0.0001f) {
            localNx = dx / dist
            localNy = dy / dist
            depth = r - dist
        } else {
            val overlapX = wall.halfW - abs(lx)
            val overlapY = wall.halfH - abs(ly)
            if (overlapX < overlapY) {
                localNx = if (lx >= 0f) 1f else -1f
                localNy = 0f
                depth = overlapX + r
            } else {
                localNx = 0f
                localNy = if (ly >= 0f) 1f else -1f
                depth = overlapY + r
            }
        }

        val nx = localNx * wall.cosA - localNy * wall.sinA
        val ny = localNx * wall.sinA + localNy * wall.cosA

        b.x += nx * depth
        b.y += ny * depth

        val vn = b.vx * nx + b.vy * ny
        if (vn < 0f) {
            val e = max(b.metalRestitution, wall.restitution)
            b.vx -= (1f + e) * vn * nx
            b.vy -= (1f + e) * vn * ny

            if (abs(vn) > 210f) {
                spawnMetalSparks(b.x - nx * r, b.y - ny * r, nx, ny, 7)
                if (b.soundCooldown <= 0f) {
                    audio.playMetalBounce()
                    shakeIntensity = max(shakeIntensity, min(6f, abs(vn) / 180f))
                    b.soundCooldown = 0.08f
                }
            }
        }
    }

    private fun resolveBoulderPair(a: BoulderState, b: BoulderState) {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val minDist = a.radius + b.radius
        val distSq = dx * dx + dy * dy
        if (distSq >= minDist * minDist || distSq < 0.0001f) return

        val dist = sqrt(distSq)
        val nx = dx / dist
        val ny = dy / dist
        val overlap = (minDist - dist) * 0.5f

        a.x -= nx * overlap
        a.y -= ny * overlap
        b.x += nx * overlap
        b.y += ny * overlap

        val rvx = b.vx - a.vx
        val rvy = b.vy - a.vy
        val velAlongNormal = rvx * nx + rvy * ny
        if (velAlongNormal > 0f) return

        val j = -(1f + 0.65f) * velAlongNormal * 0.5f
        a.vx -= j * nx
        a.vy -= j * ny
        b.vx += j * nx
        b.vy += j * ny
    }

    private fun spawnEraseDust(wx: Float, wy: Float, radius: Float) {
        repeat(2) {
            val angle = Random.nextFloat() * 6.283f
            val dist = Random.nextFloat() * radius * 0.85f
            val speed = 25f + Random.nextFloat() * 75f
            particles.add(
                Particle(
                    x = wx + cos(angle) * dist,
                    y = wy + sin(angle) * dist,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed - 20f,
                    radius = 3.5f + Random.nextFloat() * 4.5f,
                    life = 0.28f + Random.nextFloat() * 0.22f,
                    maxLife = 0.50f,
                    kind = ParticleKind.ERASE_DUST
                )
            )
        }
    }

    private fun spawnMetalSparks(wx: Float, wy: Float, nx: Float, ny: Float, count: Int) {
        repeat(count) {
            val spread = (Random.nextFloat() - 0.5f) * 1.9f
            val speed = 130f + Random.nextFloat() * 210f
            val cosS = cos(spread)
            val sinS = sin(spread)
            val dx = nx * cosS - ny * sinS
            val dy = nx * sinS + ny * cosS
            particles.add(
                Particle(
                    x = wx,
                    y = wy,
                    vx = dx * speed,
                    vy = dy * speed,
                    radius = 3.5f + Random.nextFloat() * 3.5f,
                    life = 0.22f + Random.nextFloat() * 0.16f,
                    maxLife = 0.38f,
                    kind = ParticleKind.METAL_SPARK
                )
            )
        }
    }

    private fun spawnTargetBurst(wx: Float, wy: Float, radius: Float) {
        val count = 7 // 6–8 crisp small spark particles on hit
        repeat(count) { i ->
            val angle = (i.toFloat() / count) * 6.283f + Random.nextFloat() * 0.35f
            val speed = 155f + Random.nextFloat() * 205f
            particles.add(
                Particle(
                    x = wx + cos(angle) * radius * 0.25f,
                    y = wy + sin(angle) * radius * 0.25f,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed - 40f,
                    radius = 3.2f + Random.nextFloat() * 2.8f,
                    life = 0.28f + Random.nextFloat() * 0.16f,
                    maxLife = 0.44f,
                    kind = if (i % 2 == 0) ParticleKind.METAL_SPARK else ParticleKind.STAR_BURST
                )
            )
        }
    }

    private fun loadAllStars(): Map<Int, Int> {
        val map = mutableMapOf<Int, Int>()
        for (i in 0 until TOTAL_LEVELS) {
            val s = prefs.getInt("$KEY_STAR_PREFIX$i", 0)
            if (s > 0) map[i] = s
        }
        return map
    }

    private fun computeHighestUnlocked(starsMap: Map<Int, Int>): Int {
        var unlocked = 0
        for (i in 0 until TOTAL_LEVELS - 1) {
            if ((starsMap[i] ?: 0) > 0) {
                unlocked = i + 1
            } else {
                break
            }
        }
        return unlocked
    }

    private fun saveWinProgress(levelIdx: Int, stars: Int) {
        val editor = prefs.edit()
        val current = prefs.getInt("$KEY_STAR_PREFIX$levelIdx", 0)
        if (stars > current) editor.putInt("$KEY_STAR_PREFIX$levelIdx", stars)
        editor.apply()
        highestUnlocked = computeHighestUnlocked(loadAllStars())
        prefs.edit().putInt(KEY_UNLOCKED, highestUnlocked).apply()
    }

    override fun onCleared() {
        audio.release()
        super.onCleared()
    }
}
