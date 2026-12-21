package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.AppScreen
import com.example.game.Chapters
import com.example.game.GamePhase
import com.example.game.GameSnapshot
import com.example.game.GameViewModel
import com.example.game.STAR_2_THRESHOLD
import com.example.game.STAR_3_THRESHOLD
import com.example.ui.theme.BlueprintColors

@Composable
fun GameScreen(viewModel: GameViewModel) {
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nowNanos ->
                if (lastNanos != 0L) {
                    val dt = (nowNanos - lastNanos) / 1_000_000_000f
                    viewModel.step(dt)
                }
                lastNanos = nowNanos
            }
        }
    }

    // System back button hierarchy
    BackHandler(enabled = snapshot.showResetConfirm) {
        viewModel.setShowResetConfirm(false)
    }
    BackHandler(enabled = !snapshot.showResetConfirm && snapshot.showLevelSelect) {
        viewModel.setShowLevelSelect(false)
    }
    BackHandler(enabled = !snapshot.showResetConfirm && !snapshot.showLevelSelect && snapshot.screen == AppScreen.PLAYING) {
        if (snapshot.phase == GamePhase.PAUSED) {
            viewModel.resumeGame()
        } else {
            viewModel.openLobby()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BlueprintColors.PaperCream)
            .pointerInput(viewModel) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.pressed }) {
                            viewModel.unlockAudio()
                        }
                    }
                }
            }
    ) {
        if (snapshot.screen == AppScreen.LOBBY) {
            LobbyView(
                snapshot = snapshot,
                onPlay = { viewModel.playFromLobby() },
                onOpenLevels = { viewModel.setShowLevelSelect(true) },
                onToggleMusic = { viewModel.toggleMusic() },
                onToggleSfx = { viewModel.toggleSfx() },
                onRequestReset = { viewModel.setShowResetConfirm(true) }
            )
        } else {
            // Live physics gameplay board
            GameCanvas(
                viewModel = viewModel,
                snapshot = snapshot,
                modifier = Modifier.fillMaxSize()
            )

            // Minimal release-ready top drafting HUD + compact BGM status toggle
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TopDraftingHud(
                    snapshot = snapshot,
                    onOpenLevels = { viewModel.setShowLevelSelect(true) },
                    onRetry = { viewModel.resetLevel() },
                    onPause = { viewModel.pauseGame() },
                    onLobby = { viewModel.openLobby() }
                )

                val bgmLabel = stringResource(
                    if (snapshot.musicEnabled) R.string.bgm_status_on else R.string.bgm_status_off
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.End)
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { viewModel.toggleMusic() }
                        .testTag("hud_music_toggle_button")
                        .semantics { contentDescription = bgmLabel },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = if (snapshot.musicEnabled) {
                            BlueprintColors.PaperSurface.copy(alpha = 0.94f)
                        } else {
                            BlueprintColors.GridMinor.copy(alpha = 0.94f)
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, BlueprintColors.InkCharcoal)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (snapshot.musicEnabled) Icons.Filled.MusicNote else Icons.Filled.MusicOff,
                                contentDescription = null,
                                tint = BlueprintColors.InkCharcoal,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = bgmLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = BlueprintColors.InkCharcoal
                            )
                        }
                    }
                }
            }
        }

        // Pause Overlay
        AnimatedVisibility(
            visible = snapshot.screen == AppScreen.PLAYING && snapshot.phase == GamePhase.PAUSED && !snapshot.showLevelSelect,
            enter = fadeIn() + scaleIn(initialScale = 0.90f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier.fillMaxSize().background(BlueprintColors.Scrim).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                PauseOverlayCard(
                    snapshot = snapshot,
                    onResume = { viewModel.resumeGame() },
                    onRetry = { viewModel.resetLevel() },
                    onLobby = { viewModel.openLobby() },
                    onToggleMusic = { viewModel.toggleMusic() },
                    onToggleSfx = { viewModel.toggleSfx() }
                )
            }
        }

        // Win Overlay
        AnimatedVisibility(
            visible = snapshot.screen == AppScreen.PLAYING && snapshot.phase == GamePhase.WON && !snapshot.showLevelSelect,
            enter = fadeIn() + scaleIn(
                initialScale = 0.88f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
            ),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier.fillMaxSize().background(BlueprintColors.Scrim).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                WinOverlayCard(
                    snapshot = snapshot,
                    onReplay = { viewModel.resetLevel() },
                    onNext = { viewModel.nextLevel() },
                    onLobby = { viewModel.openLobby() }
                )
            }
        }

        // Failure Overlay (Out of Ink or Hazard Pit)
        AnimatedVisibility(
            visible = snapshot.screen == AppScreen.PLAYING && snapshot.phase == GamePhase.FAILED && !snapshot.showLevelSelect,
            enter = fadeIn() + scaleIn(initialScale = 0.90f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier.fillMaxSize().background(BlueprintColors.Scrim).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                FailureOverlayCard(
                    reason = snapshot.failReason,
                    onRetry = { viewModel.resetLevel() },
                    onLobby = { viewModel.openLobby() }
                )
            }
        }

        // Paginated 1–100 Blueprint Level Selector
        AnimatedVisibility(
            visible = snapshot.showLevelSelect,
            enter = fadeIn() + scaleIn(initialScale = 0.94f),
            exit = fadeOut() + scaleOut(targetScale = 0.96f),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BlueprintColors.Scrim)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                LevelSelect100Card(
                    snapshot = snapshot,
                    onSelectChapter = { ch -> viewModel.selectChapterTab(ch) },
                    onSelectLevel = { idx -> viewModel.loadLevel(idx, switchToPlaying = true) },
                    onClose = { viewModel.setShowLevelSelect(false) }
                )
            }
        }

        // Reset Progress Confirmation Dialog
        AnimatedVisibility(
            visible = snapshot.showResetConfirm,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.94f),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier.fillMaxSize().background(BlueprintColors.Scrim).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                ResetConfirmCard(
                    onCancel = { viewModel.setShowResetConfirm(false) },
                    onConfirm = { viewModel.confirmResetProgress() }
                )
            }
        }
    }
}

@Composable
private fun TopDraftingHud(
    snapshot: GameSnapshot,
    onOpenLevels: () -> Unit,
    onRetry: () -> Unit,
    onPause: () -> Unit,
    onLobby: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedInk by animateFloatAsState(
        targetValue = snapshot.inkRemaining,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "ink_bar"
    )
    val inkPercent = (snapshot.inkRemaining * 100f).toInt().coerceIn(0, 100)
    val chapter = Chapters.forLevelNumber(snapshot.levelIndex + 1)
    val inkColor = when {
        snapshot.inkRemaining < STAR_2_THRESHOLD -> BlueprintColors.TargetCoral
        snapshot.inkRemaining < STAR_3_THRESHOLD -> BlueprintColors.BoulderAmber
        else -> BlueprintColors.SlateTerrain
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("top_hud_bar"),
        color = BlueprintColors.PaperSurface.copy(alpha = 0.97f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(2.dp, BlueprintColors.InkCharcoal),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Top-left: LVL X/100 + chapter badge
            Surface(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenLevels)
                    .testTag("hud_level_button"),
                color = if (snapshot.isBossLevel) BlueprintColors.TargetCoralLight else BlueprintColors.PaperCream,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.5.dp, BlueprintColors.InkCharcoal)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.hud_level_format, snapshot.levelIndex + 1, snapshot.totalLevels),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.Bold,
                        color = BlueprintColors.InkCharcoal,
                        maxLines = 1
                    )
                    Text(
                        text = "CH${chapter.number} · ${stringResource(chapter.shortResId)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                        color = BlueprintColors.InkMuted,
                        maxLines = 1
                    )
                }
            }

            // Top-center: INK meter with star threshold tick marks!
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
                    .testTag("ink_meter"),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(BlueprintColors.TargetCoral)
                                .border(1.dp, BlueprintColors.InkCharcoal, CircleShape)
                        )
                        Text(
                            text = "${snapshot.guardsDefeated}/${snapshot.guardsTotal}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = BlueprintColors.InkCharcoal
                        )
                    }
                    Text(
                        text = "${stringResource(R.string.hud_ink_label)} $inkPercent%",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = if (snapshot.inkRemaining < STAR_2_THRESHOLD) BlueprintColors.TargetCoral else BlueprintColors.InkCharcoal,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Ink track with crisp 2-star (22%) and 3-star (45%) threshold ruler marks
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(11.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(BlueprintColors.GridMinor)
                        .border(1.5.dp, BlueprintColors.InkCharcoal, RoundedCornerShape(5.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedInk.coerceIn(0f, 1f))
                            .background(inkColor)
                    )
                    // 2★ threshold tick
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(STAR_2_THRESHOLD))
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(BlueprintColors.PaperSurface)
                        )
                        Box(modifier = Modifier.weight(STAR_3_THRESHOLD - STAR_2_THRESHOLD))
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(BlueprintColors.BoulderAmberBright)
                        )
                        Box(modifier = Modifier.weight(1f - STAR_3_THRESHOLD))
                    }
                }
            }

            // Top-right: RETRY, PAUSE, LOBBY (all full 48dp accessible IconButtons)
            val resetCd = stringResource(R.string.cd_reset_level)
            IconButton(
                onClick = onRetry,
                modifier = Modifier.testTag("reset_button").semantics { contentDescription = resetCd }
            ) {
                Icon(Icons.Filled.Refresh, null, tint = BlueprintColors.InkCharcoal, modifier = Modifier.size(21.dp))
            }
            val pauseCd = stringResource(R.string.cd_pause_game)
            IconButton(
                onClick = onPause,
                modifier = Modifier.testTag("pause_button").semantics { contentDescription = pauseCd }
            ) {
                Icon(Icons.Filled.Pause, null, tint = BlueprintColors.InkCharcoal, modifier = Modifier.size(21.dp))
            }
            val lobbyCd = stringResource(R.string.cd_open_lobby)
            IconButton(
                onClick = onLobby,
                modifier = Modifier.testTag("lobby_button").semantics { contentDescription = lobbyCd }
            ) {
                Icon(Icons.Filled.Home, null, tint = BlueprintColors.InkCharcoal, modifier = Modifier.size(21.dp))
            }
        }
    }
}
