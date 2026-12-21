package com.example.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.Chapters
import com.example.game.GameSnapshot
import com.example.game.TOTAL_LEVELS
import com.example.ui.theme.BlueprintColors
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LobbyView(
    snapshot: GameSnapshot,
    onPlay: () -> Unit,
    onOpenLevels: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit,
    onRequestReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeLevelNumber = (snapshot.highestUnlockedIndex + 1).coerceIn(1, TOTAL_LEVELS)
    val activeChapter = Chapters.forLevelNumber(activeLevelNumber)
    val bgmStatusCd = stringResource(
        if (snapshot.musicEnabled) R.string.bgm_status_on else R.string.bgm_status_off
    )
    val sfxStatusCd = stringResource(R.string.cd_toggle_sfx)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BlueprintColors.PaperCream)
    ) {
        // Live animated blueprint-studio background (moving grid, floating blocks, soft eraser trails)
        AnimatedLobbyBackground(animTime = snapshot.animTime)

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val isLandscape = maxWidth > maxHeight && maxWidth >= 560.dp

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // TOP BAR: Compact rounded pill badges (Total Stars, Current Chapter) + icon-only audio toggles
                LobbyTopBar(
                    totalStars = snapshot.totalStarsEarned,
                    chapterNumber = activeChapter.number,
                    chapterName = stringResource(activeChapter.nameResId),
                    musicEnabled = snapshot.musicEnabled,
                    sfxEnabled = snapshot.sfxEnabled,
                    musicContentDesc = bgmStatusCd,
                    sfxContentDesc = sfxStatusCd,
                    onToggleMusic = onToggleMusic,
                    onToggleSfx = onToggleSfx,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )

                // CENTER HERO CARD (Glassmorphic blueprint-studio card, responsive portrait/landscape)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = if (isLandscape) 8.dp else 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    HeroLobbyCard(
                        isLandscape = isLandscape,
                        continueLevelNumber = activeLevelNumber,
                        chapterShort = stringResource(activeChapter.shortResId),
                        animTime = snapshot.animTime,
                        onPlay = onPlay,
                        onOpenLevels = onOpenLevels,
                        modifier = Modifier.widthIn(max = if (isLandscape) 660.dp else 400.dp)
                    )
                }

                // Subtle bottom footer strip with milestone label & low-profile Reset Progress icon button
                LobbyBottomStrip(
                    totalStars = snapshot.totalStarsEarned,
                    onRequestReset = onRequestReset,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun LobbyTopBar(
    totalStars: Int,
    chapterNumber: Int,
    chapterName: String,
    musicEnabled: Boolean,
    sfxEnabled: Boolean,
    musicContentDesc: String,
    sfxContentDesc: String,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left pill cluster: Total Stars + Current Chapter name
        Row(
            modifier = Modifier.weight(1f, fill = false),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = BlueprintColors.PaperSurface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.5.dp, BlueprintColors.InkCharcoal),
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = BlueprintColors.BoulderAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$totalStars / ${TOTAL_LEVELS * 3}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = BlueprintColors.InkCharcoal,
                        maxLines = 1
                    )
                }
            }

            Surface(
                color = BlueprintColors.SlateTerrain.copy(alpha = 0.92f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.5.dp, BlueprintColors.InkCharcoal),
                shadowElevation = 2.dp
            ) {
                Text(
                    text = stringResource(R.string.lobby_chapter_badge, chapterNumber, chapterName),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = BlueprintColors.PaperSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Right icon-only pill toggles for Music & SFX with crisp active/muted states
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AudioIconTogglePill(
                active = musicEnabled,
                onClick = onToggleMusic,
                testTag = "lobby_music_button",
                contentDesc = musicContentDesc
            ) {
                Icon(
                    imageVector = if (musicEnabled) Icons.Filled.MusicNote else Icons.Filled.MusicOff,
                    contentDescription = null,
                    tint = if (musicEnabled) BlueprintColors.InkCharcoal else BlueprintColors.InkMuted,
                    modifier = Modifier.size(21.dp)
                )
            }
            AudioIconTogglePill(
                active = sfxEnabled,
                onClick = onToggleSfx,
                testTag = "lobby_sfx_button",
                contentDesc = sfxContentDesc
            ) {
                Icon(
                    imageVector = if (sfxEnabled) {
                        Icons.AutoMirrored.Filled.VolumeUp
                    } else {
                        Icons.AutoMirrored.Filled.VolumeOff
                    },
                    contentDescription = null,
                    tint = if (sfxEnabled) BlueprintColors.InkCharcoal else BlueprintColors.InkMuted,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun AudioIconTogglePill(
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    contentDesc: String,
    icon: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .semantics { contentDescription = contentDesc },
        color = if (active) {
            BlueprintColors.PaperSurface.copy(alpha = 0.95f)
        } else {
            BlueprintColors.GridMinor.copy(alpha = 0.90f)
        },
        shape = CircleShape,
        border = BorderStroke(
            width = 1.6.dp,
            color = if (active) BlueprintColors.InkCharcoal else BlueprintColors.InkMuted
        ),
        shadowElevation = if (active) 2.dp else 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            icon()
            // Subtle active/muted status dot in corner for quick visual scanning
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(9.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (active) BlueprintColors.SuccessEmerald else BlueprintColors.TargetCoral)
            )
        }
    }
}

@Composable
private fun HeroLobbyCard(
    isLandscape: Boolean,
    continueLevelNumber: Int,
    chapterShort: String,
    animTime: Float,
    onPlay: () -> Unit,
    onOpenLevels: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxWidth()) {
        // Subtle crisp blueprint drop shadow layer
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 5.dp, y = 7.dp)
                .background(BlueprintColors.CardShadow, RoundedCornerShape(26.dp))
        )

        // Soft glassmorphic cream/slate hero card with thin dark border (#1F2937)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = BlueprintColors.PaperSurface.copy(alpha = 0.88f),
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.8.dp, BlueprintColors.InkCharcoal),
            shadowElevation = 6.dp
        ) {
            Box(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                BlueprintColors.PaperSurface.copy(alpha = 0.94f),
                                BlueprintColors.PaperCream.copy(alpha = 0.82f),
                                BlueprintColors.SlateLight.copy(alpha = 0.14f)
                            )
                        )
                    )
                    .padding(
                        horizontal = if (isLandscape) 28.dp else 24.dp,
                        vertical = if (isLandscape) 22.dp else 30.dp
                    )
            ) {
                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(28.dp)
                    ) {
                        HeroTitleSection(
                            continueLevelNumber = continueLevelNumber,
                            chapterShort = chapterShort,
                            animTime = animTime,
                            modifier = Modifier.weight(1.05f)
                        )
                        HeroActionButtons(
                            onPlay = onPlay,
                            onOpenLevels = onOpenLevels,
                            modifier = Modifier.weight(0.95f)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(22.dp)
                    ) {
                        HeroTitleSection(
                            continueLevelNumber = continueLevelNumber,
                            chapterShort = chapterShort,
                            animTime = animTime,
                            modifier = Modifier.fillMaxWidth()
                        )
                        HeroActionButtons(
                            onPlay = onPlay,
                            onOpenLevels = onOpenLevels,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroTitleSection(
    continueLevelNumber: Int,
    chapterShort: String,
    animTime: Float,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = BlueprintColors.PaperCream,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.2.dp, BlueprintColors.SlateTerrain.copy(alpha = 0.55f))
        ) {
            Text(
                text = "${stringResource(R.string.title_subtitle)} • $chapterShort",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    letterSpacing = 1.1.sp
                ),
                fontWeight = FontWeight.Bold,
                color = BlueprintColors.SlateHatch,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        Text(
            text = stringResource(R.string.title_caps),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 36.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Bold
            ),
            color = BlueprintColors.InkCharcoal,
            textAlign = TextAlign.Center,
            maxLines = 1
        )

        // Tiny animated eraser-swipe accent line underneath the title
        EraserSwipeAccent(
            animTime = animTime,
            modifier = Modifier
                .width(210.dp)
                .height(22.dp)
        )

        Text(
            text = stringResource(R.string.hud_continue_format, continueLevelNumber),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = BlueprintColors.InkMuted,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun EraserSwipeAccent(
    animTime: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val trackH = 6.dp.toPx()
        val cy = size.height * 0.5f
        val left = 8.dp.toPx()
        val right = size.width - 8.dp.toPx()
        val span = right - left

        // Smooth ping-pong wiper phase (0f..1f)
        val wipeT = ((sin(animTime * 2.1f) + 1f) * 0.5f).coerceIn(0f, 1f)
        val wipeX = left + span * wipeT

        // Remaining slate terrain bar being erased
        drawLine(
            color = BlueprintColors.SlateTerrain.copy(alpha = 0.85f),
            start = Offset(wipeX, cy),
            end = Offset(right, cy),
            strokeWidth = trackH,
            cap = StrokeCap.Round
        )
        // Freshly erased dashed blueprint centerline + amber accent behind eraser
        drawLine(
            color = BlueprintColors.BoulderAmber,
            start = Offset(left, cy),
            end = Offset(wipeX, cy),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), -animTime * 18f)
        )
        // Translucent white dashed eraser ring
        val eraserR = 8.5.dp.toPx()
        drawCircle(
            color = BlueprintColors.PaperSurface.copy(alpha = 0.86f),
            radius = eraserR,
            center = Offset(wipeX, cy)
        )
        drawCircle(
            color = BlueprintColors.InkCharcoal,
            radius = eraserR,
            center = Offset(wipeX, cy),
            style = Stroke(
                width = 1.6.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f), animTime * 20f)
            )
        )
    }
}

@Composable
private fun HeroActionButtons(
    onPlay: () -> Unit,
    onOpenLevels: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (playPressed) 0.97f else 1f,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.65f),
        label = "play_press_scale"
    )
    val shadowOffset by animateDpAsState(
        targetValue = if (playPressed) 1.dp else 4.dp,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.7f),
        label = "play_shadow_offset"
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Large tactile amber PLAY button with crisp press animation
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = playScale
                    scaleY = playScale
                }
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = shadowOffset * 0.75f, y = shadowOffset)
                    .background(BlueprintColors.InkCharcoal, RoundedCornerShape(16.dp))
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(
                        interactionSource = playInteraction,
                        indication = androidx.compose.material3.ripple(),
                        onClick = onPlay
                    )
                    .testTag("lobby_play_button"),
                color = BlueprintColors.BoulderAmber,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.2.dp, BlueprintColors.InkCharcoal)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = BlueprintColors.InkCharcoal,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_play),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = BlueprintColors.InkCharcoal
                    )
                }
            }
        }

        // Secondary clean LEVELS (1–100) button
        OutlinedButton(
            onClick = onOpenLevels,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("lobby_levels_button"),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.8.dp, BlueprintColors.InkCharcoal),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = BlueprintColors.PaperSurface.copy(alpha = 0.92f),
                contentColor = BlueprintColors.InkCharcoal
            )
        ) {
            Icon(
                imageVector = Icons.Filled.GridView,
                contentDescription = null,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(9.dp))
            Text(
                text = stringResource(R.string.action_levels),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 14.5.sp,
                    letterSpacing = 0.6.sp
                )
            )
        }
    }
}

@Composable
private fun LobbyBottomStrip(
    totalStars: Int,
    onRequestReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val milestoneRes = when {
        totalStars >= 220 -> R.string.milestone_master
        totalStars >= 140 -> R.string.milestone_architect
        totalStars >= 75 -> R.string.milestone_engineer
        totalStars >= 25 -> R.string.milestone_builder
        else -> R.string.milestone_novice
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = BlueprintColors.PaperSurface.copy(alpha = 0.85f),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.2.dp, BlueprintColors.GridMajor)
        ) {
            Text(
                text = stringResource(milestoneRes),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    letterSpacing = 0.9.sp
                ),
                fontWeight = FontWeight.Bold,
                color = BlueprintColors.InkMuted,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        val resetCd = stringResource(R.string.cd_reset_progress)
        Surface(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onRequestReset)
                .testTag("lobby_reset_progress_button")
                .semantics { contentDescription = resetCd },
            color = BlueprintColors.PaperSurface.copy(alpha = 0.85f),
            shape = CircleShape,
            border = BorderStroke(1.4.dp, BlueprintColors.GridMajor)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = BlueprintColors.TargetCoralDark.copy(alpha = 0.88f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun AnimatedLobbyBackground(animTime: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        // Subtle warm blueprint studio gradient wash
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    BlueprintColors.PaperSurface,
                    BlueprintColors.PaperCream,
                    BlueprintColors.GridMinor.copy(alpha = 0.65f)
                ),
                center = Offset(size.width * 0.5f, size.height * 0.42f),
                radius = maxOf(size.width, size.height) * 0.85f
            )
        )

        // Subtle moving drafting grid (minor + major lines)
        val minor = 36f
        val major = minor * 4f
        val driftX = (animTime * 12f) % major
        val driftY = (animTime * 7f) % major

        var x = -major + driftX
        var idx = 0
        while (x < size.width + major) {
            val isMajor = idx % 4 == 0
            drawLine(
                color = if (isMajor) BlueprintColors.GridMajor.copy(alpha = 0.72f) else BlueprintColors.GridMinor.copy(alpha = 0.82f),
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = if (isMajor) 1.4f else 0.9f
            )
            x += minor
            idx++
        }
        var y = -major + driftY
        var idy = 0
        while (y < size.height + major) {
            val isMajor = idy % 4 == 0
            drawLine(
                color = if (isMajor) BlueprintColors.GridMajor.copy(alpha = 0.72f) else BlueprintColors.GridMinor.copy(alpha = 0.82f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = if (isMajor) 1.4f else 0.9f
            )
            y += minor
            idy++
        }

        // Floating geometric drafting blocks (soft slate-blue with thin dark blueprint outline)
        val b1Center = Offset(size.width * 0.16f, size.height * 0.22f + sin(animTime * 0.72f) * 14f)
        rotate(degrees = -11f + sin(animTime * 0.45f) * 3f, pivot = b1Center) {
            val tl = Offset(b1Center.x - 62f, b1Center.y - 30f)
            drawRoundRect(
                color = BlueprintColors.SlateTerrain.copy(alpha = 0.18f),
                topLeft = tl,
                size = Size(124f, 60f),
                cornerRadius = CornerRadius(10f, 10f)
            )
            drawRoundRect(
                color = BlueprintColors.InkCharcoal.copy(alpha = 0.18f),
                topLeft = tl,
                size = Size(124f, 60f),
                cornerRadius = CornerRadius(10f, 10f),
                style = Stroke(width = 2f)
            )
        }

        val b2Center = Offset(size.width * 0.85f, size.height * 0.76f + cos(animTime * 0.65f) * 16f)
        rotate(degrees = 14f + cos(animTime * 0.40f) * 3.5f, pivot = b2Center) {
            val tl = Offset(b2Center.x - 52f, b2Center.y - 28f)
            drawRoundRect(
                color = BlueprintColors.SlateTerrain.copy(alpha = 0.16f),
                topLeft = tl,
                size = Size(104f, 56f),
                cornerRadius = CornerRadius(10f, 10f)
            )
            drawRoundRect(
                color = BlueprintColors.InkCharcoal.copy(alpha = 0.16f),
                topLeft = tl,
                size = Size(104f, 56f),
                cornerRadius = CornerRadius(10f, 10f),
                style = Stroke(width = 1.8f)
            )
        }

        // Gently drifting amber boulder & coral crosshair accent
        val boulderPos = Offset(size.width * 0.82f, size.height * 0.20f + cos(animTime * 0.9f) * 13f)
        drawCircle(
            color = BlueprintColors.BoulderAmber.copy(alpha = 0.26f),
            radius = 28f,
            center = boulderPos
        )
        drawCircle(
            color = BlueprintColors.InkCharcoal.copy(alpha = 0.18f),
            radius = 28f,
            center = boulderPos,
            style = Stroke(width = 1.8f)
        )

        val targetPos = Offset(size.width * 0.16f, size.height * 0.77f + sin(animTime * 0.8f) * 12f)
        drawCircle(
            color = BlueprintColors.TargetCoral.copy(alpha = 0.18f),
            radius = 26f,
            center = targetPos,
            style = Stroke(width = 3.2f)
        )
        drawCircle(
            color = BlueprintColors.TargetCoral.copy(alpha = 0.22f),
            radius = 11f,
            center = targetPos
        )

        // Soft animated eraser trails sweeping across upper and lower paper space
        val upperT = (sin(animTime * 0.42f) + 1f) * 0.5f
        val upperStart = Offset(size.width * 0.08f, size.height * 0.34f)
        val upperEnd = Offset(size.width * (0.24f + 0.54f * upperT), size.height * (0.30f + 0.05f * cos(animTime * 0.8f)))
        drawLine(
            color = BlueprintColors.PaperSurface.copy(alpha = 0.70f),
            start = upperStart,
            end = upperEnd,
            strokeWidth = 22f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = BlueprintColors.InkCharcoal.copy(alpha = 0.13f),
            start = upperStart,
            end = upperEnd,
            strokeWidth = 2.5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), -animTime * 22f),
            cap = StrokeCap.Round
        )

        val lowerT = (cos(animTime * 0.52f) + 1f) * 0.5f
        val lowerStart = Offset(size.width * 0.88f, size.height * 0.67f)
        val lowerHead = Offset(size.width * (0.18f + 0.56f * lowerT), size.height * (0.69f + 0.04f * sin(animTime * 0.75f)))
        drawLine(
            color = BlueprintColors.InkCharcoal.copy(alpha = 0.14f),
            start = lowerStart,
            end = lowerHead,
            strokeWidth = 4f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 11f), animTime * 26f),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = BlueprintColors.PaperSurface.copy(alpha = 0.65f),
            radius = 24f,
            center = lowerHead
        )
        drawCircle(
            color = BlueprintColors.InkCharcoal.copy(alpha = 0.30f),
            radius = 24f,
            center = lowerHead,
            style = Stroke(
                width = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 7f), animTime * 22f)
            )
        )
    }
}
