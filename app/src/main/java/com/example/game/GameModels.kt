package com.example.game

import androidx.annotation.StringRes
import com.example.R
import kotlin.math.cos
import kotlin.math.sin

const val WORLD_WIDTH = 720f
const val WORLD_HEIGHT = 1280f
const val TOTAL_LEVELS = 100
const val STAR_2_THRESHOLD = 0.22f
const val STAR_3_THRESHOLD = 0.45f

enum class AppScreen {
    LOBBY,
    PLAYING
}

enum class GuardType {
    PATROL,
    SHIELD,
    HEAVY
}

enum class FailReason {
    NONE,
    OUT_OF_INK,
    HAZARD_PIT
}

data class ChapterInfo(
    val number: Int,
    val startLevel: Int, // 1-based inclusive
    val endLevel: Int,   // 1-based inclusive
    @StringRes val nameResId: Int,
    @StringRes val shortResId: Int
)

object Chapters {
    val all = listOf(
        ChapterInfo(1, 1, 20, R.string.chapter_1_name, R.string.chapter_1_short),
        ChapterInfo(2, 21, 40, R.string.chapter_2_name, R.string.chapter_2_short),
        ChapterInfo(3, 41, 60, R.string.chapter_3_name, R.string.chapter_3_short),
        ChapterInfo(4, 61, 80, R.string.chapter_4_name, R.string.chapter_4_short),
        ChapterInfo(5, 81, 100, R.string.chapter_5_name, R.string.chapter_5_short)
    )

    fun forLevelNumber(number: Int): ChapterInfo {
        val idx = ((number - 1) / 20).coerceIn(0, all.lastIndex)
        return all[idx]
    }
}

data class TerrainRect(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
)

data class MetalWall(
    val cx: Float,
    val cy: Float,
    val width: Float,
    val height: Float,
    val angleDeg: Float = 0f,
    val restitution: Float = 0.85f
) {
    private val rad = Math.toRadians(angleDeg.toDouble()).toFloat()
    val cosA: Float = cos(rad)
    val sinA: Float = sin(rad)
    val halfW: Float = width * 0.5f
    val halfH: Float = height * 0.5f
}

data class MovingGateSpec(
    val cx: Float,
    val cy: Float,
    val width: Float,
    val height: Float,
    val moveDx: Float,
    val moveDy: Float,
    val speedHz: Float,
    val phaseOffset: Float = 0f
)

data class MovingGateState(
    val spec: MovingGateSpec,
    var cx: Float = spec.cx,
    var cy: Float = spec.cy
) {
    fun toMetalWall(): MetalWall = MetalWall(
        cx = cx,
        cy = cy,
        width = spec.width,
        height = spec.height,
        angleDeg = 0f,
        restitution = 0.86f
    )
}

data class HazardPitSpec(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float = 38f
)

data class BoulderSpec(
    val x: Float,
    val y: Float,
    val radius: Float,
    val metalRestitution: Float = 0.85f,
    val terrainRestitution: Float = 0.25f
)

data class GuardSpec(
    val x: Float,
    val y: Float,
    val radius: Float = 38f,
    val type: GuardType = GuardType.PATROL,
    val patrolRange: Float = 0f,
    val patrolSpeed: Float = 1.2f
)

data class CannonSpec(
    val x: Float,
    val y: Float,
    val angleDeg: Float,
    val fireInterval: Float = 1.65f,
    val shotSpeed: Float = 940f,
    val shotRadius: Float = 22f,
    val clearSightThreshold: Float = 86f
)

data class TutorialHint(
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val radius: Float
)

data class LevelDefinition(
    val number: Int,
    val chapterNumber: Int,
    val isBoss: Boolean = false,
    val inkBudget: Int,
    val eraseRadius: Float,
    val terrainRects: List<TerrainRect>,
    val metalWalls: List<MetalWall>,
    val movingGates: List<MovingGateSpec> = emptyList(),
    val hazardPits: List<HazardPitSpec> = emptyList(),
    val boulders: List<BoulderSpec>,
    val guards: List<GuardSpec>,
    val cannons: List<CannonSpec> = emptyList(),
    val tutorialHint: TutorialHint? = null
)

data class TrailPoint(val x: Float, val y: Float)

data class BoulderState(
    val id: Int,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    val radius: Float,
    val isCannonBall: Boolean = false,
    val metalRestitution: Float = 0.85f,
    val terrainRestitution: Float = 0.25f,
    var rotation: Float = 0f,
    var age: Float = 0f,
    var soundCooldown: Float = 0f,
    val trail: MutableList<TrailPoint> = mutableListOf()
)

data class GuardState(
    val id: Int,
    val baseX: Float,
    val baseY: Float,
    var x: Float = baseX,
    var y: Float = baseY,
    val radius: Float,
    val type: GuardType,
    val patrolRange: Float,
    val patrolSpeed: Float,
    val maxHp: Int = if (type == GuardType.HEAVY) 2 else 1,
    var hp: Int = maxHp,
    var alive: Boolean = true,
    var hitCooldown: Float = 0f,
    var lookPhase: Float = id * 1.4f,
    var eyeDirX: Float = 0f,
    var eyeDirY: Float = 0f,
    var alertLevel: Float = 0f,
    var hurtFlash: Float = 0f,
    var armorCracked: Boolean = false,
    var popProgress: Float = 0f,
    var shieldFlash: Float = 0f
)

data class RagdollGuard(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val type: GuardType,
    var rotation: Float = 0f,
    var rotVel: Float = 10f,
    var life: Float = 0.65f,
    val maxLife: Float = 0.65f
)

data class PoofEffect(
    val x: Float,
    val y: Float,
    val baseRadius: Float,
    var life: Float = 0.45f,
    val maxLife: Float = 0.45f
)

data class FloatingPopup(
    var x: Float,
    var y: Float,
    val text: String,
    val isAccent: Boolean = false,
    var life: Float = 0.85f,
    val maxLife: Float = 0.85f
)

data class CannonState(
    val id: Int,
    val spec: CannonSpec,
    var timer: Float = 0.4f,
    var recoil: Float = 0f,
    var hasClearSight: Boolean = false,
    var sightEndX: Float = spec.x,
    var sightEndY: Float = spec.y
)

enum class ParticleKind {
    ERASE_DUST,
    METAL_SPARK,
    TARGET_POP,
    STAR_BURST
}

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    var life: Float,
    val maxLife: Float,
    val kind: ParticleKind
)

enum class GamePhase {
    PLAYING,
    PAUSED,
    WON,
    FAILED
}

data class GameSnapshot(
    val screen: AppScreen = AppScreen.LOBBY,
    val levelIndex: Int = 0,
    val totalLevels: Int = TOTAL_LEVELS,
    val chapterNumber: Int = 1,
    val isBossLevel: Boolean = false,
    val phase: GamePhase = GamePhase.PLAYING,
    val failReason: FailReason = FailReason.NONE,
    val inkRemaining: Float = 1f,
    val guardsDefeated: Int = 0,
    val guardsTotal: Int = 1,
    val score: Int = 0,
    val showTutorial: Boolean = true,
    val isErasing: Boolean = false,
    val cursorWorldX: Float = 0f,
    val cursorWorldY: Float = 0f,
    val eraseRadius: Float = 48f,
    val starsEarned: Int = 0,
    val inkSavedPercent: Int = 0,
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val showLevelSelect: Boolean = false,
    val showResetConfirm: Boolean = false,
    val selectedChapterTab: Int = 0,
    val highestUnlockedIndex: Int = 0,
    val completedStars: Map<Int, Int> = emptyMap(),
    val totalStarsEarned: Int = 0,
    val worldVersion: Int = 0,
    val terrainVersion: Int = 0,
    val screenShakeX: Float = 0f,
    val screenShakeY: Float = 0f,
    val animTime: Float = 0f
)
