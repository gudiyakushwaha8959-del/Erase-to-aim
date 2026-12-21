package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.BoulderState
import com.example.game.CannonState
import com.example.game.GameSnapshot
import com.example.game.GameViewModel
import com.example.game.HazardPitSpec
import com.example.game.MetalWall
import com.example.game.MovingGateState
import com.example.game.Particle
import com.example.game.ParticleKind
import com.example.game.TutorialHint
import com.example.game.WORLD_HEIGHT
import com.example.game.WORLD_WIDTH
import com.example.ui.theme.BlueprintColors
import com.example.ui.theme.DisplayFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun GameCanvas(
    viewModel: GameViewModel,
    snapshot: GameSnapshot,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val dragHintLabel = stringResource(R.string.tutorial_drag_hint)
    val canvasCd = stringResource(R.string.cd_game_canvas)

    val terrainBitmap = remember(snapshot.terrainVersion) {
        viewModel.terrain.bitmap.asImageBitmap()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        val scale = if (widthPx > 0f && heightPx > 0f) {
            min(widthPx / WORLD_WIDTH, heightPx / WORLD_HEIGHT)
        } else {
            1f
        }
        val offsetX = (widthPx - WORLD_WIDTH * scale) * 0.5f
        val offsetY = (heightPx - WORLD_HEIGHT * scale) * 0.5f

        val level = viewModel.currentLevel

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("game_canvas")
                .semantics { contentDescription = canvasCd }
                .pointerInput(scale, offsetX, offsetY, snapshot.levelIndex, snapshot.showLevelSelect, snapshot.phase) {
                    if (scale <= 0f) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val wx0 = (down.position.x - offsetX) / scale
                        val wy0 = (down.position.y - offsetY) / scale
                        viewModel.onEraseStart(wx0, wy0)
                        down.consume()

                        drag(down.id) { change ->
                            val wx = (change.position.x - offsetX) / scale
                            val wy = (change.position.y - offsetY) / scale
                            viewModel.onEraseMove(wx, wy)
                            change.consume()
                        }
                        viewModel.onEraseEnd()
                    }
                }
        ) {
            val tick = snapshot.worldVersion
            val tVer = snapshot.terrainVersion
            if (tick < 0 && tVer < 0) return@Canvas

            drawDraftingBackground(scale = scale, offsetX = offsetX, offsetY = offsetY)

            withTransform({
                translate(
                    left = offsetX + snapshot.screenShakeX * scale,
                    top = offsetY + snapshot.screenShakeY * scale
                )
                scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
            }) {
                drawPlayfieldFrame()

                // Hazard pits at bottom
                level.hazardPits.forEach { pit ->
                    drawHazardPit(pit, snapshot.animTime)
                }

                // Moving gate track rails
                viewModel.movingGates.forEach { gate ->
                    drawMovingGateTrack(gate)
                }

                // Live cannon sightlines
                viewModel.cannons.forEach { cannon ->
                    drawCannonSightline(cannon, snapshot.animTime)
                }

                // Destructible hatched slate-blue terrain
                drawImage(
                    image = terrainBitmap,
                    dstSize = IntSize(WORLD_WIDTH.toInt(), WORLD_HEIGHT.toInt())
                )

                // Static indestructible steel walls
                level.metalWalls.forEach { wall ->
                    drawMetalWall(wall)
                }

                // Moving metal gates
                viewModel.movingGates.forEach { gate ->
                    drawMovingGate(gate)
                }

                // Animated expressive Guards (Patrol / Shield / Heavy)
                viewModel.guards.forEach { guard ->
                    drawGuard(guard, snapshot.animTime)
                }

                // Cannons
                viewModel.cannons.forEach { cannon ->
                    drawCannon(cannon)
                }

                // Boulders & cannonballs with fading golden trails
                viewModel.boulders.forEach { boulder ->
                    drawBoulderTrail(boulder)
                }
                viewModel.boulders.forEach { boulder ->
                    drawBoulder(boulder)
                }

                // Knocked-out spinning ragdoll guards
                viewModel.ragdolls.forEach { ragdoll ->
                    drawRagdollGuard(ragdoll)
                }

                // Particles (dust, sparks, coral shards, stars)
                viewModel.particles.forEach { particle ->
                    drawParticle(particle)
                }

                // Comic POOF! cloud bursts
                viewModel.poofs.forEach { poof ->
                    drawPoofEffect(poof, textMeasurer)
                }

                // Floating score/feedback popups
                viewModel.popups.forEach { popup ->
                    drawFloatingPopup(popup, textMeasurer)
                }

                // Instant Level-1 animated drag-hint tutorial
                if (snapshot.showTutorial) {
                    level.tutorialHint?.let { hint ->
                        drawTutorialHint(
                            hint = hint,
                            time = snapshot.animTime,
                            label = dragHintLabel,
                            textMeasurer = textMeasurer
                        )
                    }
                }

                // Crisp dashed eraser cursor showing exact erase radius
                if (snapshot.isErasing) {
                    drawEraserCursor(
                        x = snapshot.cursorWorldX,
                        y = snapshot.cursorWorldY,
                        radius = snapshot.eraseRadius,
                        time = snapshot.animTime
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawDraftingBackground(scale: Float, offsetX: Float, offsetY: Float) {
    drawRect(color = BlueprintColors.PaperCream)

    val minorStep = 40f * scale
    val majorStep = 160f * scale
    if (minorStep < 6f) return

    val startX = ((offsetX % minorStep) + minorStep) % minorStep
    val startY = ((offsetY % minorStep) + minorStep) % minorStep

    var x = startX
    while (x < size.width) {
        drawLine(BlueprintColors.GridMinor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += minorStep
    }
    var y = startY
    while (y < size.height) {
        drawLine(BlueprintColors.GridMinor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += minorStep
    }

    val startMajorX = ((offsetX % majorStep) + majorStep) % majorStep
    val startMajorY = ((offsetY % majorStep) + majorStep) % majorStep
    var mx = startMajorX
    while (mx < size.width) {
        drawLine(BlueprintColors.GridMajor, Offset(mx, 0f), Offset(mx, size.height), strokeWidth = 1.5f)
        mx += majorStep
    }
    var my = startMajorY
    while (my < size.height) {
        drawLine(BlueprintColors.GridMajor, Offset(0f, my), Offset(size.width, my), strokeWidth = 1.5f)
        my += majorStep
    }
}

private fun DrawScope.drawPlayfieldFrame() {
    val left = GameViewModel.PLAY_LEFT
    val top = GameViewModel.PLAY_TOP
    val right = GameViewModel.PLAY_RIGHT
    val bottom = GameViewModel.PLAY_BOTTOM

    drawRoundRect(
        color = BlueprintColors.InkCharcoal,
        topLeft = Offset(left, top),
        size = Size(right - left, bottom - top),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(width = 4.5f)
    )

    var ty = top + 80f
    while (ty < bottom - 40f) {
        drawLine(BlueprintColors.GridMajor, Offset(left + 4f, ty), Offset(left + 14f, ty), strokeWidth = 2f)
        drawLine(BlueprintColors.GridMajor, Offset(right - 14f, ty), Offset(right - 4f, ty), strokeWidth = 2f)
        ty += 80f
    }
}

private fun DrawScope.drawHazardPit(pit: HazardPitSpec, time: Float) {
    // Open danger trench fill
    drawRect(
        color = BlueprintColors.HazardPitBg,
        topLeft = Offset(pit.x, pit.y),
        size = Size(pit.width, pit.height)
    )
    // Crisp scrolling diagonal warning stripes clipped inside pit rectangle
    val stripeSpacing = 24f
    val shift = (time * 28f) % stripeSpacing
    clipRect(left = pit.x, top = pit.y, right = pit.x + pit.width, bottom = pit.y + pit.height) {
        var sx = pit.x - pit.height - stripeSpacing + shift
        while (sx < pit.x + pit.width + pit.height) {
            drawLine(
                color = BlueprintColors.HazardStripeA.copy(alpha = 0.72f),
                start = Offset(sx, pit.y + pit.height),
                end = Offset(sx + pit.height, pit.y),
                strokeWidth = 9f
            )
            sx += stripeSpacing
        }
    }
    drawRect(
        color = BlueprintColors.HazardStripeB,
        topLeft = Offset(pit.x, pit.y),
        size = Size(pit.width, pit.height),
        style = Stroke(width = 3.2f)
    )
}

private fun DrawScope.drawMovingGateTrack(gate: MovingGateState) {
    val s = gate.spec
    drawLine(
        color = BlueprintColors.MovingGateTrack,
        start = Offset(s.cx - s.moveDx, s.cy - s.moveDy),
        end = Offset(s.cx + s.moveDx, s.cy + s.moveDy),
        strokeWidth = 4f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
        cap = StrokeCap.Round
    )
    drawCircle(BlueprintColors.InkCharcoal.copy(alpha = 0.45f), 5f, Offset(s.cx - s.moveDx, s.cy - s.moveDy))
    drawCircle(BlueprintColors.InkCharcoal.copy(alpha = 0.45f), 5f, Offset(s.cx + s.moveDx, s.cy + s.moveDy))
}

private fun DrawScope.drawMovingGate(gate: MovingGateState) {
    val w = gate.spec.width
    val h = gate.spec.height
    val tl = Offset(gate.cx - w * 0.5f, gate.cy - h * 0.5f)
    drawRoundRect(
        color = BlueprintColors.CardShadow,
        topLeft = Offset(tl.x + 4f, tl.y + 4f),
        size = Size(w, h),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawRoundRect(
        color = BlueprintColors.MovingGateBody,
        topLeft = tl,
        size = Size(w, h),
        cornerRadius = CornerRadius(6f, 6f)
    )
    // Bright amber accent stripe distinguishes moving gates from static steel
    if (w >= h) {
        drawLine(
            color = BlueprintColors.MovingGateAccent,
            start = Offset(tl.x + 12f, gate.cy),
            end = Offset(tl.x + w - 12f, gate.cy),
            strokeWidth = 4f,
            cap = StrokeCap.Round
        )
    } else {
        drawLine(
            color = BlueprintColors.MovingGateAccent,
            start = Offset(gate.cx, tl.y + 12f),
            end = Offset(gate.cx, tl.y + h - 12f),
            strokeWidth = 4f,
            cap = StrokeCap.Round
        )
    }
    drawRoundRect(
        color = BlueprintColors.InkCharcoal,
        topLeft = tl,
        size = Size(w, h),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(width = 3.5f)
    )
}

private fun DrawScope.drawMetalWall(wall: MetalWall) {
    rotate(degrees = wall.angleDeg, pivot = Offset(wall.cx, wall.cy)) {
        val topLeft = Offset(wall.cx - wall.halfW, wall.cy - wall.halfH)
        val wallSize = Size(wall.width, wall.height)

        drawRoundRect(
            color = BlueprintColors.CardShadow,
            topLeft = Offset(topLeft.x + 5f, topLeft.y + 5f),
            size = wallSize,
            cornerRadius = CornerRadius(5f, 5f)
        )
        drawRoundRect(
            color = BlueprintColors.MetalWall,
            topLeft = topLeft,
            size = wallSize,
            cornerRadius = CornerRadius(5f, 5f)
        )
        drawLine(
            color = BlueprintColors.MetalHighlight,
            start = Offset(topLeft.x + 8f, topLeft.y + 5f),
            end = Offset(topLeft.x + wall.width - 8f, topLeft.y + 5f),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
        if (wall.width >= 60f) {
            drawCircle(BlueprintColors.MetalRivet, 3.2f, Offset(topLeft.x + 14f, wall.cy))
            drawCircle(BlueprintColors.MetalRivet, 3.2f, Offset(topLeft.x + wall.width - 14f, wall.cy))
        } else if (wall.height >= 60f) {
            drawCircle(BlueprintColors.MetalRivet, 3.2f, Offset(wall.cx, topLeft.y + 14f))
            drawCircle(BlueprintColors.MetalRivet, 3.2f, Offset(wall.cx, topLeft.y + wall.height - 14f))
        }
    }
}

private fun DrawScope.drawCannonSightline(cannon: CannonState, time: Float) {
    val rad = Math.toRadians(cannon.spec.angleDeg.toDouble()).toFloat()
    val startX = cannon.spec.x + cos(rad) * 44f
    val startY = cannon.spec.y + sin(rad) * 44f
    val dashPhase = -time * if (cannon.hasClearSight) 95f else 25f
    val dashColor = if (cannon.hasClearSight) {
        BlueprintColors.BoulderAmber.copy(alpha = 0.72f)
    } else {
        BlueprintColors.InkCharcoal.copy(alpha = 0.25f)
    }

    drawLine(
        color = dashColor,
        start = Offset(startX, startY),
        end = Offset(cannon.sightEndX, cannon.sightEndY),
        strokeWidth = if (cannon.hasClearSight) 4f else 3f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), dashPhase),
        cap = StrokeCap.Round
    )
    drawCircle(dashColor, if (cannon.hasClearSight) 6f else 4.5f, Offset(cannon.sightEndX, cannon.sightEndY))
}

private fun DrawScope.drawCannon(cannon: CannonState) {
    val spec = cannon.spec
    val center = Offset(spec.x, spec.y)

    rotate(degrees = spec.angleDeg, pivot = center) {
        val recoil = cannon.recoil
        val barrelTL = Offset(spec.x - 10f - recoil, spec.y - 20f)
        drawRoundRect(BlueprintColors.CannonBody, barrelTL, Size(58f, 40f), CornerRadius(6f, 6f))
        drawRoundRect(BlueprintColors.InkCharcoal, barrelTL, Size(58f, 40f), CornerRadius(6f, 6f), style = Stroke(4f))
        drawRect(BlueprintColors.BoulderAmber, Offset(spec.x + 36f - recoil, spec.y - 22f), Size(12f, 44f))
        drawRect(BlueprintColors.InkCharcoal, Offset(spec.x + 36f - recoil, spec.y - 22f), Size(12f, 44f), style = Stroke(3.5f))
    }

    drawCircle(BlueprintColors.CardShadow, 30f, Offset(center.x + 4f, center.y + 4f))
    drawCircle(BlueprintColors.CannonAccent, 30f, center)
    drawCircle(BlueprintColors.InkCharcoal, 30f, center, style = Stroke(4.2f))
    drawCircle(if (cannon.hasClearSight) BlueprintColors.BoulderAmberBright else BlueprintColors.SlateLight, 10f, center)
    drawCircle(BlueprintColors.InkCharcoal, 10f, center, style = Stroke(2.8f))
}

private fun DrawScope.drawBoulderTrail(boulder: BoulderState) {
    val trail = boulder.trail
    if (trail.size < 2) return
    for (i in trail.indices) {
        val frac = (i + 1).toFloat() / trail.size.toFloat()
        drawCircle(
            color = BlueprintColors.BoulderAmberBright.copy(alpha = frac * 0.34f),
            radius = boulder.radius * (0.28f + frac * 0.56f),
            center = Offset(trail[i].x, trail[i].y)
        )
    }
}

private fun DrawScope.drawBoulder(boulder: BoulderState) {
    val center = Offset(boulder.x, boulder.y)
    val r = boulder.radius

    drawCircle(BlueprintColors.CardShadow, r, Offset(center.x + 4f, center.y + 4f))
    drawCircle(BlueprintColors.BoulderAmber, r, center)

    val deg = (boulder.rotation * 180f / PI.toFloat())
    rotate(degrees = deg, pivot = center) {
        drawCircle(BlueprintColors.BoulderAmberDeep.copy(alpha = 0.35f), r * 0.62f, center, style = Stroke(3f))
        drawLine(
            BlueprintColors.BoulderAmberDeep.copy(alpha = 0.45f),
            Offset(center.x - r * 0.52f, center.y),
            Offset(center.x + r * 0.52f, center.y),
            strokeWidth = 2.5f,
            cap = StrokeCap.Round
        )
    }

    drawCircle(BlueprintColors.BoulderAmberBright, r * 0.24f, Offset(center.x - r * 0.30f, center.y - r * 0.32f))
    drawCircle(BlueprintColors.InkCharcoal, r, center, style = Stroke(4.2f))
}

private fun DrawScope.drawParticle(p: Particle) {
    val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
    val color = when (p.kind) {
        ParticleKind.ERASE_DUST -> BlueprintColors.SlateLight.copy(alpha = alpha * 0.78f)
        ParticleKind.METAL_SPARK -> BlueprintColors.BoulderAmberBright.copy(alpha = alpha)
        ParticleKind.TARGET_POP -> BlueprintColors.TargetCoral.copy(alpha = alpha)
        ParticleKind.STAR_BURST -> BlueprintColors.BoulderAmber.copy(alpha = alpha)
    }
    if (p.kind == ParticleKind.STAR_BURST) {
        val sr = p.radius * (0.6f + alpha * 0.6f)
        val star = Path().apply {
            for (i in 0 until 8) {
                val rad = (i * 45.0) * PI / 180.0
                val dist = if (i % 2 == 0) sr * 1.35f else sr * 0.5f
                val px = p.x + cos(rad).toFloat() * dist
                val py = p.y + sin(rad).toFloat() * dist
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawPath(star, color)
        drawPath(star, BlueprintColors.InkCharcoal.copy(alpha = alpha * 0.7f), style = Stroke(1.8f))
    } else {
        drawCircle(color, p.radius * (0.45f + alpha * 0.55f), Offset(p.x, p.y))
    }
}

private fun DrawScope.drawEraserCursor(x: Float, y: Float, radius: Float, time: Float) {
    val center = Offset(x, y)
    drawCircle(BlueprintColors.EraserFill, radius, center)
    drawCircle(
        color = BlueprintColors.EraserOutline,
        radius = radius,
        center = center,
        style = Stroke(width = 3.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), time * 36f))
    )
    drawCircle(BlueprintColors.InkCharcoal.copy(alpha = 0.7f), 4f, center)
}

private fun DrawScope.drawTutorialHint(
    hint: TutorialHint,
    time: Float,
    label: String,
    textMeasurer: TextMeasurer
) {
    val cycle = (time % 1.75f) / 1.75f
    val eased = when {
        cycle < 0.14f -> 0f
        cycle > 0.80f -> 1f
        else -> {
            val u = (cycle - 0.14f) / 0.66f
            u * u * (3f - 2f * u)
        }
    }
    val alpha = when {
        cycle < 0.12f -> cycle / 0.12f
        cycle > 0.84f -> (1f - cycle) / 0.16f
        else -> 1f
    }.coerceIn(0f, 1f)

    val currX = hint.startX + (hint.endX - hint.startX) * eased
    val currY = hint.startY + (hint.endY - hint.startY) * eased

    drawLine(
        color = BlueprintColors.PaperCream.copy(alpha = 0.85f * alpha),
        start = Offset(hint.startX, hint.startY),
        end = Offset(hint.endX, hint.endY),
        strokeWidth = 6f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), -time * 28f),
        cap = StrokeCap.Round
    )
    drawCircle(Color.White.copy(alpha = 0.42f * alpha), hint.radius, Offset(currX, currY))
    drawCircle(
        color = BlueprintColors.InkCharcoal.copy(alpha = 0.9f * alpha),
        radius = hint.radius,
        center = Offset(currX, currY),
        style = Stroke(width = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), time * 30f))
    )

    val chevron = Path().apply {
        moveTo(currX + hint.radius * 0.45f, currY + hint.radius * 0.18f)
        lineTo(currX + hint.radius * 0.72f, currY + hint.radius * 0.88f)
        lineTo(currX + hint.radius * 0.88f, currY + hint.radius * 0.62f)
        lineTo(currX + hint.radius * 1.16f, currY + hint.radius * 0.56f)
        close()
    }
    drawPath(chevron, BlueprintColors.PaperSurface.copy(alpha = alpha))
    drawPath(chevron, BlueprintColors.InkCharcoal.copy(alpha = alpha), style = Stroke(3.5f, join = StrokeJoin.Round))

    val measured = textMeasurer.measure(
        text = label,
        style = TextStyle(
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            color = BlueprintColors.InkCharcoal
        )
    )
    val pillW = measured.size.width + 32f
    val pillH = measured.size.height + 16f
    val pillX = hint.startX + hint.radius + 26f
    val pillY = (hint.startY + hint.endY) * 0.5f - pillH * 0.5f

    drawRoundRect(BlueprintColors.CardShadow.copy(alpha = 0.2f * alpha), Offset(pillX + 3f, pillY + 3f), Size(pillW, pillH), CornerRadius(12f, 12f))
    drawRoundRect(BlueprintColors.PaperSurface.copy(alpha = 0.96f * alpha), Offset(pillX, pillY), Size(pillW, pillH), CornerRadius(12f, 12f))
    drawRoundRect(BlueprintColors.InkCharcoal.copy(alpha = alpha), Offset(pillX, pillY), Size(pillW, pillH), CornerRadius(12f, 12f), style = Stroke(3f))
    drawText(measured, topLeft = Offset(pillX + 16f, pillY + 8f), alpha = alpha)
}
