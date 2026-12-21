package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.game.AppScreen
import com.example.game.BGM
import com.example.game.BgmMode
import com.example.game.FailReason
import com.example.game.GamePhase
import com.example.game.GameViewModel
import com.example.game.GuardType
import com.example.game.LevelGenerator100
import com.example.game.TOTAL_LEVELS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EraseToAimPhysicsTest {

    private fun newVm(): GameViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = GameViewModel(app)
        vm.confirmResetProgress()
        return vm
    }

    private fun stepSeconds(vm: GameViewModel, seconds: Float) {
        val dt = 1f / 60f
        val frames = (seconds / dt).toInt()
        repeat(frames) { vm.step(dt) }
    }

    private fun swipe(vm: GameViewModel, x0: Float, y0: Float, x1: Float, y1: Float, steps: Int = 28) {
        vm.onEraseStart(x0, y0)
        for (i in 1..steps) {
            val t = i.toFloat() / steps.toFloat()
            vm.onEraseMove(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t)
        }
        vm.onEraseEnd()
    }

    @Test
    fun generatorProducesExactly100ValidProgressiveLevels() {
        val all = LevelGenerator100.all
        assertEquals(TOTAL_LEVELS, all.size)
        for (i in all.indices) {
            val lvl = all[i]
            assertEquals("Level number mismatch", i + 1, lvl.number)
            assertEquals("Chapter mismatch for level ${lvl.number}", (i / 20) + 1, lvl.chapterNumber)
            assertTrue("Level ${lvl.number} must have >=1 guard", lvl.guards.isNotEmpty())
            assertTrue("Level ${lvl.number} must have positive inkBudget", lvl.inkBudget > 0)
            assertTrue("Level ${lvl.number} must have boulder or cannon", lvl.boulders.isNotEmpty() || lvl.cannons.isNotEmpty())
        }
        assertTrue("Levels 1-10 must have zero hazard pits", all.take(10).all { it.hazardPits.isEmpty() })
        assertTrue("Levels 1-25 must have only Patrol guards", all.take(25).all { l -> l.guards.all { it.type == GuardType.PATROL } })
        assertTrue("Levels 1-45 must have no Heavy guards", all.take(45).all { l -> l.guards.none { it.type == GuardType.HEAVY } })
        assertTrue("Levels 1-59 must have no hazard pits", all.take(59).all { it.hazardPits.isEmpty() })
        assertTrue("Levels 1-70 must have no moving gates", all.take(70).all { it.movingGates.isEmpty() })
        assertTrue("Shield guards must appear from Level 26+", all.drop(25).any { l -> l.guards.any { it.type == GuardType.SHIELD } })
        assertTrue("Heavy guards must appear from Level 46+", all.drop(45).any { l -> l.guards.any { it.type == GuardType.HEAVY } })
        assertTrue("Hazard pits must appear from Level 60+", all.drop(59).any { it.hazardPits.isNotEmpty() })
        assertTrue("Moving gates must appear from Level 71+", all.drop(70).any { it.movingGates.isNotEmpty() })
    }

    @Test
    fun sampleLevelsNeverSolveThemselvesWithoutErasing() {
        val vm = newVm()
        val samples = listOf(0, 1, 2, 3, 4, 5, 19, 20, 39, 40, 50, 59, 60, 79, 80, 94, 99)
        for (idx in samples) {
            vm.loadLevelUnchecked(idx, switchToPlaying = true)
            stepSeconds(vm, 2.0f)
            assertEquals("Level ${idx + 1} auto-solved!", GamePhase.PLAYING, vm.snapshot.value.phase)
            assertEquals("Level ${idx + 1} defeated a guard without erasing!", 0, vm.snapshot.value.guardsDefeated)
        }
    }

    @Test
    fun cannotAdvanceOrLoadLevelWithoutCompletingPrevious() {
        val vm = newVm()
        vm.loadLevel(0)
        assertEquals(0, vm.snapshot.value.levelIndex)
        assertTrue(vm.isLevelUnlocked(0))
        assertFalse(vm.isLevelUnlocked(1))
        assertFalse(vm.isLevelUnlocked(5))

        // Attempt to skip ahead via loadLevel or nextLevel before beating Level 1
        vm.loadLevel(1)
        assertEquals("loadLevel must block Level 2 before Level 1 is cleared", 0, vm.snapshot.value.levelIndex)
        vm.loadLevel(10)
        assertEquals("loadLevel must block Level 11 before previous levels are cleared", 0, vm.snapshot.value.levelIndex)
        vm.nextLevel()
        assertEquals("nextLevel must block advancing before Level 1 is cleared", 0, vm.snapshot.value.levelIndex)

        // Complete Level 1 -> Level 2 unlocks, Level 3 stays locked
        swipe(vm, 360f, 495f, 360f, 680f)
        stepSeconds(vm, 3.0f)
        assertEquals(GamePhase.WON, vm.snapshot.value.phase)
        assertTrue(vm.isLevelUnlocked(1))
        assertFalse(vm.isLevelUnlocked(2))

        vm.nextLevel()
        assertEquals("nextLevel should advance to Level 2 after beating Level 1", 1, vm.snapshot.value.levelIndex)
        vm.nextLevel()
        assertEquals("nextLevel must block Level 3 before Level 2 is cleared", 1, vm.snapshot.value.levelIndex)
    }

    @Test
    fun lobbyAndProgressResetFlowWorks() {
        val vm = newVm()
        assertEquals(AppScreen.LOBBY, vm.snapshot.value.screen)
        vm.playFromLobby()
        assertEquals(AppScreen.PLAYING, vm.snapshot.value.screen)
        assertTrue(vm.snapshot.value.showTutorial)

        swipe(vm, 360f, 495f, 360f, 680f)
        assertFalse(vm.snapshot.value.showTutorial)
        stepSeconds(vm, 3.0f)
        assertEquals(GamePhase.WON, vm.snapshot.value.phase)
        assertTrue("Clearing Level 1 must unlock Level 2", vm.snapshot.value.highestUnlockedIndex >= 1)
        assertTrue("Earned stars must be > 0", vm.snapshot.value.totalStarsEarned >= 1)

        vm.confirmResetProgress()
        assertEquals(0, vm.snapshot.value.highestUnlockedIndex)
        assertEquals(0, vm.snapshot.value.totalStarsEarned)
    }

    @Test
    fun handcraftedLevels1Through6AllSolveCleanly() {
        val vm = newVm()

        // L1 Drop
        vm.loadLevel(0)
        swipe(vm, 360f, 495f, 360f, 680f)
        stepSeconds(vm, 3.0f)
        assertEquals("L1 failed", GamePhase.WON, vm.snapshot.value.phase)

        // L2 Ramp
        vm.loadLevel(1)
        swipe(vm, 178f, 345f, 520f, 680f, steps = 40)
        stepSeconds(vm, 4.0f)
        assertEquals("L2 failed", GamePhase.WON, vm.snapshot.value.phase)

        // L3 Ricochet
        vm.loadLevel(2)
        swipe(vm, 182f, 306f, 182f, 510f)
        swipe(vm, 342f, 804f, 430f, 804f)
        stepSeconds(vm, 3.5f)
        assertEquals("L3 failed", GamePhase.WON, vm.snapshot.value.phase)

        // L4 Split
        vm.loadLevel(3)
        swipe(vm, 176f, 314f, 176f, 480f)
        swipe(vm, 176f, 565f, 265f, 810f)
        swipe(vm, 544f, 314f, 544f, 480f)
        swipe(vm, 544f, 565f, 455f, 810f)
        stepSeconds(vm, 4.0f)
        assertEquals("L4 failed", GamePhase.WON, vm.snapshot.value.phase)

        // L5 Cannon Sightline
        vm.loadLevel(4)
        swipe(vm, 180f, 358f, 405f, 358f)
        swipe(vm, 578f, 770f, 225f, 1020f, steps = 40)
        stepSeconds(vm, 6.0f)
        assertEquals("L5 failed", GamePhase.WON, vm.snapshot.value.phase)

        // L6 Draft Finale
        vm.loadLevel(5)
        swipe(vm, 175f, 270f, 365f, 240f)
        swipe(vm, 455f, 745f, 550f, 745f)
        swipe(vm, 182f, 545f, 250f, 775f)
        stepSeconds(vm, 6.0f)
        assertEquals("L6 failed", GamePhase.WON, vm.snapshot.value.phase)
    }

    @Test
    fun shieldGuardBlocksTopDropAndDefeatedFromSide() {
        val vm = newVm()
        // Level 26 introduces Shield Guards with side ricochet
        vm.loadLevelUnchecked(25)
        val guard = vm.guards.first()
        assertEquals(GuardType.SHIELD, guard.type)

        // Place boulder directly overhead and drop gently onto shield
        val b = vm.boulders.first()
        b.x = guard.x
        b.y = guard.y - 100f
        b.vx = 0f
        b.vy = 220f
        stepSeconds(vm, 0.4f)
        assertTrue("Shield Guard should survive vertical top drop!", guard.alive)

        // Now hit from side horizontally
        b.x = guard.x - 90f
        b.y = guard.y
        b.vx = 520f
        b.vy = 0f
        guard.hitCooldown = 0f
        stepSeconds(vm, 0.35f)
        assertFalse("Shield Guard must be defeated by a side hit!", guard.alive)
    }

    @Test
    fun heavyGuardCracksOnSlowHitAndDefeatsOnSecond() {
        val vm = newVm()
        // Level 51 introduces Heavy Guard
        vm.loadLevelUnchecked(50)
        val heavy = vm.guards.first { it.type == GuardType.HEAVY }
        assertEquals(2, heavy.hp)

        val b = vm.boulders.first()
        b.x = heavy.x
        b.y = heavy.y - 100f
        b.vx = 0f
        b.vy = 320f // slow hit (< 760)
        stepSeconds(vm, 0.25f)
        assertTrue("Heavy guard must survive first slow hit", heavy.alive)
        assertEquals(1, heavy.hp)
        assertTrue(heavy.armorCracked)

        // Second hit eliminates heavy guard
        b.x = heavy.x
        b.y = heavy.y - 95f
        b.vx = 0f
        b.vy = 380f
        heavy.hitCooldown = 0f
        stepSeconds(vm, 0.35f)
        assertFalse("Heavy guard must fall on second hit", heavy.alive)
    }

    @Test
    fun hazardPitTriggersFailureWhenBoulderFallsIn() {
        val vm = newVm()
        // Level 61 introduces moving gates & hazard pits
        vm.loadLevelUnchecked(60)
        val pit = vm.currentLevel.hazardPits.first()
        val b = vm.boulders.first()
        b.x = pit.x + pit.width * 0.5f
        b.y = pit.y - 60f
        b.vx = 0f
        b.vy = 300f
        stepSeconds(vm, 0.6f)
        assertEquals(GamePhase.FAILED, vm.snapshot.value.phase)
        assertEquals(FailReason.HAZARD_PIT, vm.snapshot.value.failReason)
    }

    @Test
    fun bgmEngineApiAndModeTransitionsWork() {
        BGM.init()
        assertTrue(BGM.isInitialized())

        // Verify all three procedural kalimba/marimba loops synthesize non-silent audio
        val lobbyPcm = BGM.synthLobbyLoop()
        val playPcm = BGM.synthPlayLoop()
        val winPcm = BGM.synthWinLoop()
        assertTrue("Lobby PCM must be non-empty", lobbyPcm.isNotEmpty())
        assertTrue("Play PCM must be non-empty", playPcm.isNotEmpty())
        assertTrue("Win PCM must be non-empty", winPcm.isNotEmpty())
        assertTrue("Lobby PCM must contain audible signal", lobbyPcm.any { it.toInt() != 0 })
        assertTrue("Play PCM must contain audible signal", playPcm.any { it.toInt() != 0 })
        assertTrue("Win PCM must contain audible signal", winPcm.any { it.toInt() != 0 })

        // Verify string & enum mode switching
        BGM.setMode("lobby")
        assertEquals(BgmMode.LOBBY, BGM.getMode())
        BGM.setMode("play")
        assertEquals(BgmMode.PLAY, BGM.getMode())
        BGM.setMode("win")
        assertEquals(BgmMode.WIN, BGM.getMode())

        // Verify mute/unmute
        BGM.setMuted(true)
        assertTrue(BGM.isMuted())
        BGM.setMuted(false)
        assertFalse(BGM.isMuted())

        // Verify GameViewModel wiring: lobby -> play -> win + toggleMusic + unlock
        val vm = newVm()
        assertEquals(BgmMode.LOBBY, BGM.getMode())

        vm.playFromLobby()
        assertEquals(BgmMode.PLAY, BGM.getMode())

        vm.unlockAudio()
        assertTrue(BGM.isUnlocked())

        val before = BGM.isMuted()
        vm.toggleMusic()
        assertEquals(!before, BGM.isMuted())
        assertEquals(!BGM.isMuted(), vm.snapshot.value.musicEnabled)
        vm.toggleMusic()
        assertEquals(before, BGM.isMuted())
        assertEquals(!BGM.isMuted(), vm.snapshot.value.musicEnabled)

        // Pause / Resume
        vm.pauseGame()
        assertEquals(BgmMode.NONE, BGM.getMode())
        vm.resumeGame()
        assertEquals(BgmMode.PLAY, BGM.getMode())

        // Clearing Level 1 switches BGM to WIN
        swipe(vm, 360f, 495f, 360f, 680f)
        stepSeconds(vm, 3.0f)
        assertEquals(GamePhase.WON, vm.snapshot.value.phase)
        assertEquals(BgmMode.WIN, BGM.getMode())

        // Returning to Lobby switches BGM back to LOBBY
        vm.openLobby()
        assertEquals(BgmMode.LOBBY, BGM.getMode())
    }
}
