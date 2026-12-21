package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.Chapters
import com.example.game.FailReason
import com.example.game.GameSnapshot
import com.example.game.LevelGenerator100
import com.example.game.TOTAL_LEVELS
import com.example.ui.theme.BlueprintColors

@Composable
fun BlueprintModalFrame(
    modifier: Modifier = Modifier,
    maxWidthDp: Int = 380,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier.widthIn(max = maxWidthDp.dp).fillMaxWidth()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 6.dp, y = 6.dp)
                .background(BlueprintColors.InkCharcoal, RoundedCornerShape(18.dp))
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = BlueprintColors.PaperSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(2.5.dp, BlueprintColors.InkCharcoal)
        ) {
            content()
        }
    }
}

@Composable
fun WinOverlayCard(
    snapshot: GameSnapshot,
    onReplay: () -> Unit,
    onNext: () -> Unit,
    onLobby: () -> Unit
) {
    val isFinalLevel = snapshot.levelIndex == TOTAL_LEVELS - 1

    BlueprintModalFrame(modifier = Modifier.testTag("win_overlay_card")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isFinalLevel) stringResource(R.string.win_all_title) else stringResource(R.string.win_title),
                style = MaterialTheme.typography.headlineSmall,
                color = BlueprintColors.InkCharcoal,
                textAlign = TextAlign.Center
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 1..3) {
                    val filled = i <= snapshot.starsEarned
                    Icon(
                        imageVector = if (filled) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = null,
                        tint = if (filled) BlueprintColors.BoulderAmber else BlueprintColors.GridMajor,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = BlueprintColors.SuccessBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, BlueprintColors.SuccessEmerald)
                ) {
                    Text(
                        text = stringResource(R.string.win_ink_saved_format, snapshot.inkSavedPercent),
                        style = MaterialTheme.typography.labelMedium,
                        color = BlueprintColors.InkCharcoal,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Surface(
                    color = BlueprintColors.PaperCream,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, BlueprintColors.InkCharcoal)
                ) {
                    Text(
                        text = stringResource(R.string.hud_score_format, snapshot.score),
                        style = MaterialTheme.typography.labelMedium,
                        color = BlueprintColors.InkCharcoal,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = if (isFinalLevel) onLobby else onNext,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("win_next_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BlueprintColors.BoulderAmber,
                    contentColor = BlueprintColors.InkCharcoal
                ),
                border = BorderStroke(2.dp, BlueprintColors.InkCharcoal)
            ) {
                Text(
                    text = if (isFinalLevel) stringResource(R.string.action_lobby) else stringResource(R.string.action_next_level),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onReplay,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("win_replay_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(2.dp, BlueprintColors.InkCharcoal)
                ) {
                    Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_retry), style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onLobby,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("win_lobby_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(2.dp, BlueprintColors.InkCharcoal)
                ) {
                    Icon(Icons.Filled.Home, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_lobby), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun FailureOverlayCard(
    reason: FailReason,
    onRetry: () -> Unit,
    onLobby: () -> Unit
) {
    val isPit = reason == FailReason.HAZARD_PIT
    BlueprintModalFrame(modifier = Modifier.testTag("failure_overlay_card")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(BlueprintColors.TargetCoralLight),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isPit) "!" else "0%",
                    style = MaterialTheme.typography.titleMedium,
                    color = BlueprintColors.InkCharcoal
                )
            }
            Text(
                text = stringResource(if (isPit) R.string.fail_hazard_pit_title else R.string.fail_out_of_ink_title),
                style = MaterialTheme.typography.headlineSmall,
                color = BlueprintColors.InkCharcoal
            )
            Text(
                text = stringResource(if (isPit) R.string.fail_hazard_pit_subtitle else R.string.fail_out_of_ink_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = BlueprintColors.InkMuted,
                textAlign = TextAlign.Center
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onLobby,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("fail_lobby_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(2.dp, BlueprintColors.InkCharcoal)
                ) {
                    Text(stringResource(R.string.action_lobby), style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onRetry,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag("fail_retry_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BlueprintColors.InkCharcoal,
                        contentColor = BlueprintColors.PaperCream
                    )
                ) {
                    Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_retry), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun PauseOverlayCard(
    snapshot: GameSnapshot,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onLobby: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit
) {
    BlueprintModalFrame(modifier = Modifier.testTag("pause_overlay_card")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.pause_title),
                style = MaterialTheme.typography.headlineSmall,
                color = BlueprintColors.InkCharcoal
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val bgmPauseText = stringResource(
                    if (snapshot.musicEnabled) R.string.bgm_status_on else R.string.bgm_status_off
                )
                OutlinedButton(
                    onClick = onToggleMusic,
                    modifier = Modifier.weight(1.2f).height(48.dp).testTag("pause_music_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.8.dp, BlueprintColors.InkCharcoal),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (snapshot.musicEnabled) BlueprintColors.PaperCream else BlueprintColors.GridMinor
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(
                        if (snapshot.musicEnabled) Icons.Filled.MusicNote else Icons.Filled.MusicOff,
                        null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(bgmPauseText, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onToggleSfx,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("pause_sfx_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.8.dp, BlueprintColors.InkCharcoal),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (snapshot.sfxEnabled) BlueprintColors.PaperCream else BlueprintColors.GridMinor
                    )
                ) {
                    Icon(
                        if (snapshot.sfxEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.setting_sfx), style = MaterialTheme.typography.labelMedium)
                }
            }
            Button(
                onClick = onResume,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pause_resume_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(2.dp, BlueprintColors.InkCharcoal),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BlueprintColors.BoulderAmber,
                    contentColor = BlueprintColors.InkCharcoal
                )
            ) {
                Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.labelLarge)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("pause_retry_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(2.dp, BlueprintColors.InkCharcoal)
                ) {
                    Text(stringResource(R.string.action_retry), style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onLobby,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("pause_lobby_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(2.dp, BlueprintColors.InkCharcoal)
                ) {
                    Text(stringResource(R.string.action_lobby), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun ResetConfirmCard(
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    BlueprintModalFrame(modifier = Modifier.testTag("reset_confirm_card")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.reset_dialog_title),
                style = MaterialTheme.typography.headlineSmall,
                color = BlueprintColors.InkCharcoal
            )
            Text(
                text = stringResource(R.string.reset_dialog_body),
                style = MaterialTheme.typography.bodyMedium,
                color = BlueprintColors.InkMuted,
                textAlign = TextAlign.Center
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("reset_cancel_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(2.dp, BlueprintColors.InkCharcoal)
                ) {
                    Text(stringResource(R.string.action_cancel), style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("reset_confirm_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BlueprintColors.TargetCoral,
                        contentColor = BlueprintColors.PaperSurface
                    ),
                    border = BorderStroke(2.dp, BlueprintColors.InkCharcoal)
                ) {
                    Text(stringResource(R.string.action_confirm_reset), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun LevelSelect100Card(
    snapshot: GameSnapshot,
    onSelectChapter: (Int) -> Unit,
    onSelectLevel: (Int) -> Unit,
    onClose: () -> Unit
) {
    val activeChapter = Chapters.all[snapshot.selectedChapterTab.coerceIn(0, Chapters.all.lastIndex)]
    val chapterLevels = LevelGenerator100.all.subList(activeChapter.startLevel - 1, activeChapter.endLevel)

    BlueprintModalFrame(modifier = Modifier.testTag("level_select_card"), maxWidthDp = 420) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.level_select_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = BlueprintColors.InkCharcoal
                    )
                    Text(
                        text = "${stringResource(activeChapter.nameResId)} · ${stringResource(R.string.hud_stars_total_format, snapshot.totalStarsEarned, TOTAL_LEVELS * 3)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = BlueprintColors.InkMuted
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_levels_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = BlueprintColors.InkCharcoal
                    )
                }
            }

            // 5 Chapter tabs (CH 1 .. CH 5)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Chapters.all.forEachIndexed { idx, ch ->
                    val selected = idx == snapshot.selectedChapterTab
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectChapter(idx) }
                            .testTag("chapter_tab_${ch.number}"),
                        color = if (selected) BlueprintColors.InkCharcoal else BlueprintColors.PaperCream,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, BlueprintColors.InkCharcoal)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.chapter_tab_format, ch.number),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) BlueprintColors.BoulderAmberBright else BlueprintColors.InkCharcoal
                            )
                            Text(
                                text = "${ch.startLevel}-${ch.endLevel}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = if (selected) BlueprintColors.PaperCream else BlueprintColors.InkMuted
                            )
                        }
                    }
                }
            }

            // 20-level paginated grid for selected chapter
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                contentPadding = PaddingValues(2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(320.dp)
            ) {
                items(chapterLevels) { level ->
                    val idx = level.number - 1
                    val unlocked = idx == 0 || (snapshot.completedStars[idx - 1] ?: 0) > 0
                    val isCurrent = idx == snapshot.levelIndex
                    val stars = snapshot.completedStars[idx] ?: 0
                    val bgColor = when {
                        !unlocked -> BlueprintColors.GridMinor
                        isCurrent -> BlueprintColors.BoulderAmberBright
                        level.isBoss -> BlueprintColors.TargetCoralLight
                        else -> BlueprintColors.PaperCream
                    }

                    Surface(
                        modifier = Modifier
                            .height(58.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = unlocked) { onSelectLevel(idx) }
                            .testTag("level_tile_${level.number}"),
                        color = bgColor,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            width = if (isCurrent) 2.2.dp else 1.4.dp,
                            color = if (unlocked) BlueprintColors.InkCharcoal else BlueprintColors.GridMajor
                        )
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (unlocked) {
                                Text(
                                    text = "${level.number}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = BlueprintColors.InkCharcoal
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                    for (s in 1..3) {
                                        Icon(
                                            imageVector = if (s <= stars) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                            contentDescription = null,
                                            tint = if (s <= stars) {
                                                if (isCurrent) BlueprintColors.InkCharcoal else BlueprintColors.BoulderAmber
                                            } else {
                                                BlueprintColors.GridMajor
                                            },
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = stringResource(R.string.cd_locked_level),
                                    tint = BlueprintColors.InkFaint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
