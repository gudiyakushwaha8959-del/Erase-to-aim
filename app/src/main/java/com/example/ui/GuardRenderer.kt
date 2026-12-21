package com.example.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.game.FloatingPopup
import com.example.game.GuardState
import com.example.game.GuardType
import com.example.game.PoofEffect
import com.example.game.RagdollGuard
import com.example.ui.theme.BlueprintColors
import com.example.ui.theme.DisplayFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val OUTLINE_COLOR = BlueprintColors.GuardOutline // #111827

/**
 * Draws the 3 distinct vector-path guards with crisp #111827 outlines:
 * 1. Patrol Guard — red helmet/visor, compact body, breathing bob, eye tracking, "!" bubble
 * 2. Shield Guard — same silhouette with curved metallic shield arc on top/front
 * 3. Heavy Guard — wider armored silhouette with segmented HP bar/pips
 */
fun DrawScope.drawGuard(guard: GuardState, time: Float) {
    if (!guard.alive) return

    val r = guard.radius
    val isHeavy = guard.type == GuardType.HEAVY
    val isShield = guard.type == GuardType.SHIELD

    // Subtle breathing bob
    val breathe = sin(time * 3.5f + guard.id * 1.3f)
    val bobY = breathe * 2.6f
    val cx = guard.x
    val cy = guard.y + bobY

    // Grounded shadow oval
    drawOval(
        color = BlueprintColors.CardShadow,
        topLeft = Offset(cx - r * (if (isHeavy) 0.92f else 0.70f), guard.y + r * 0.76f),
        size = Size(r * (if (isHeavy) 1.84f else 1.40f), r * 0.26f)
    )

    // Vector boots (two crisp trapezoid/pill feet)
    val footSpread = r * (if (isHeavy) 0.42f else 0.30f)
    val footW = r * (if (isHeavy) 0.40f else 0.32f)
    val footH = r * 0.22f
    listOf(-1f, 1f).forEach { side ->
        val boot = Path().apply {
            val bx = cx + side * footSpread
            val topY = guard.y + r * 0.62f
            moveTo(bx - footW * 0.45f, topY)
            lineTo(bx + footW * 0.45f, topY)
            lineTo(bx + footW * 0.56f, topY + footH)
            lineTo(bx - footW * 0.56f, topY + footH)
            close()
        }
        drawPath(boot, OUTLINE_COLOR)
    }

    // Small vector torso path (wider armored chest plate for Heavy Guard)
    val shoulderHalf = r * (if (isHeavy) 0.86f else 0.56f)
    val waistHalf = r * (if (isHeavy) 0.72f else 0.46f)
    val torsoTop = cy + r * 0.04f
    val torsoBottom = cy + r * 0.66f
    val torsoFill = when {
        guard.hurtFlash > 0.2f -> Color.White
        isHeavy -> BlueprintColors.HeavyShoulder
        else -> BlueprintColors.CannonBody
    }
    val torsoPath = Path().apply {
        moveTo(cx - shoulderHalf, torsoTop + 6f)
        lineTo(cx + shoulderHalf, torsoTop + 6f)
        lineTo(cx + waistHalf, torsoBottom)
        lineTo(cx - waistHalf, torsoBottom)
        close()
    }
    drawPath(torsoPath, torsoFill)
    // Crisp chest buckle/armor plate detail
    val platePath = Path().apply {
        moveTo(cx - waistHalf * 0.58f, torsoTop + 14f)
        lineTo(cx + waistHalf * 0.58f, torsoTop + 14f)
        lineTo(cx + waistHalf * 0.42f, torsoBottom - 10f)
        lineTo(cx - waistHalf * 0.42f, torsoBottom - 10f)
        close()
    }
    drawPath(platePath, if (isHeavy) BlueprintColors.HeavyArmor else BlueprintColors.TargetCoral)
    drawPath(platePath, OUTLINE_COLOR, style = Stroke(width = 2.6f, join = StrokeJoin.Round))
    drawPath(torsoPath, OUTLINE_COLOR, style = Stroke(width = 4f, join = StrokeJoin.Round))

    // Heavy Guard chunky angled shoulder pauldrons
    if (isHeavy) {
        val pauldronFill = if (guard.hurtFlash > 0.2f) Color.White else BlueprintColors.HeavyArmor
        listOf(-1f, 1f).forEach { side ->
            val pPath = Path().apply {
                moveTo(cx + side * r * 0.58f, torsoTop - 8f)
                lineTo(cx + side * r * 1.06f, torsoTop + 6f)
                lineTo(cx + side * r * 1.02f, torsoTop + r * 0.44f)
                lineTo(cx + side * r * 0.64f, torsoTop + r * 0.36f)
                close()
            }
            drawPath(pPath, pauldronFill)
            drawPath(pPath, OUTLINE_COLOR, style = Stroke(width = 3.8f, join = StrokeJoin.Round))
        }
    }

    // Vector Helmet Path (iconic rounded crest dome + brim!)
    val helmetHalfW = r * (if (isHeavy) 0.78f else 0.68f)
    val helmetTop = cy - r * 0.76f
    val helmetBottom = cy + r * 0.16f
    val helmetFill = when {
        guard.hurtFlash > 0.2f -> Color.White
        isHeavy -> BlueprintColors.HeavyArmor
        else -> BlueprintColors.TargetCoral
    }
    val helmetPath = Path().apply {
        moveTo(cx - helmetHalfW, helmetBottom - 6f)
        quadraticTo(cx - helmetHalfW * 0.98f, helmetTop, cx, helmetTop)
        quadraticTo(cx + helmetHalfW * 0.98f, helmetTop, cx + helmetHalfW, helmetBottom - 6f)
        lineTo(cx + helmetHalfW * 0.88f, helmetBottom)
        lineTo(cx - helmetHalfW * 0.88f, helmetBottom)
        close()
    }
    drawPath(helmetPath, helmetFill)

    // Helmet crest ridge (taller armored crest on Heavy Guard)
    val crestPath = Path().apply {
        val cw = r * (if (isHeavy) 0.22f else 0.14f)
        moveTo(cx - cw, helmetTop + 6f)
        lineTo(cx - cw * 0.65f, helmetTop - (if (isHeavy) 12f else 7f))
        lineTo(cx + cw * 0.65f, helmetTop - (if (isHeavy) 12f else 7f))
        lineTo(cx + cw, helmetTop + 6f)
        close()
    }
    drawPath(crestPath, if (isHeavy) BlueprintColors.HeavyShoulder else BlueprintColors.TargetCoralDark)
    drawPath(crestPath, OUTLINE_COLOR, style = Stroke(width = 3.2f, join = StrokeJoin.Round))

    // Subtle specular rim arc inside helmet
    drawLine(
        color = BlueprintColors.TargetCoralLight.copy(alpha = 0.68f),
        start = Offset(cx - helmetHalfW * 0.56f, helmetTop + r * 0.18f),
        end = Offset(cx - helmetHalfW * 0.18f, helmetTop + r * 0.11f),
        strokeWidth = 3.5f,
        cap = StrokeCap.Round
    )
    drawPath(helmetPath, OUTLINE_COLOR, style = Stroke(width = 4.2f, join = StrokeJoin.Round))

    // Dark recessed Visor slit path with live nearest-boulder eye tracking!
    val visorHalfW = helmetHalfW * 0.72f
    val visorTop = cy - r * 0.34f
    val visorBottom = cy + r * 0.04f
    val visorPath = Path().apply {
        moveTo(cx - visorHalfW, visorTop + 4f)
        lineTo(cx + visorHalfW, visorTop + 4f)
        lineTo(cx + visorHalfW * 0.90f, visorBottom)
        lineTo(cx - visorHalfW * 0.90f, visorBottom)
        close()
    }
    drawPath(visorPath, BlueprintColors.GuardVisor)
    drawPath(visorPath, OUTLINE_COLOR, style = Stroke(width = 2.6f, join = StrokeJoin.Round))

    // Tracking eyes following nearest boulder/ball
    val lookX = guard.eyeDirX * r * 0.13f
    val lookY = guard.eyeDirY * r * 0.055f
    val eyeY = (visorTop + visorBottom) * 0.5f + 1.5f + lookY
    val eyeHalfGap = visorHalfW * 0.36f
    val eyeR = if (guard.alertLevel > 0.35f) 4.6f else 3.7f
    val eyeColor = if (guard.alertLevel > 0.35f) {
        BlueprintColors.BoulderAmberBright
    } else {
        BlueprintColors.GuardVisorGlint
    }
    drawCircle(eyeColor, eyeR, Offset(cx - eyeHalfGap + lookX, eyeY))
    drawCircle(eyeColor, eyeR, Offset(cx + eyeHalfGap + lookX, eyeY))

    // Heavy Guard armor crack after first slow hit
    if (guard.armorCracked) {
        val crack = Path().apply {
            moveTo(cx - r * 0.32f, helmetTop + 10f)
            lineTo(cx - r * 0.06f, cy - r * 0.20f)
            lineTo(cx + r * 0.18f, cy + r * 0.02f)
            lineTo(cx + r * 0.06f, cy + r * 0.26f)
        }
        drawPath(crack, BlueprintColors.TargetRingCream, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
    }

    // SHIELD GUARD: crisp curved metallic shield arc protecting top/upper-front!
    if (isShield) {
        val shieldFill = if (guard.shieldFlash > 0.15f) Color.White else BlueprintColors.GuardShield
        val shieldBaseY = helmetTop + 18f
        val shieldPath = Path().apply {
            moveTo(cx - r * 1.06f, shieldBaseY + 12f)
            quadraticTo(cx, helmetTop - r * 0.62f, cx + r * 1.06f, shieldBaseY + 12f)
            lineTo(cx + r * 0.90f, shieldBaseY + 26f)
            quadraticTo(cx, helmetTop - r * 0.24f, cx - r * 0.90f, shieldBaseY + 26f)
            close()
        }
        drawPath(shieldPath, shieldFill)
        // Metallic sheen arc highlight
        val sheen = Path().apply {
            moveTo(cx - r * 0.66f, shieldBaseY - 4f)
            quadraticTo(cx, helmetTop - r * 0.40f, cx + r * 0.66f, shieldBaseY - 4f)
        }
        drawPath(sheen, BlueprintColors.GuardShieldEdge, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
        drawPath(shieldPath, OUTLINE_COLOR, style = Stroke(width = 4.2f, join = StrokeJoin.Round))
        // Center boss rivet
        drawCircle(BlueprintColors.BoulderAmber, 4.5f, Offset(cx, helmetTop - r * 0.06f))
        drawCircle(OUTLINE_COLOR, 4.5f, Offset(cx, helmetTop - r * 0.06f), style = Stroke(width = 2.2f))
    }

    // HEAVY GUARD: clean compact segmented HP bar + crisp pips above helmet
    if (isHeavy) {
        val barW = r * 1.18f
        val barH = 12f
        val barX = cx - barW * 0.5f
        val barY = helmetTop - 32f
        drawRoundRect(
            color = BlueprintColors.PaperSurface,
            topLeft = Offset(barX, barY),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(4f, 4f)
        )
        val segGap = 3f
        val segW = (barW - segGap * (guard.maxHp + 1)) / guard.maxHp
        for (i in 0 until guard.maxHp) {
            val active = i < guard.hp
            drawRoundRect(
                color = if (active) BlueprintColors.BoulderAmber else BlueprintColors.GridMinor,
                topLeft = Offset(barX + segGap + i * (segW + segGap), barY + 2.5f),
                size = Size(segW, barH - 5f),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
        drawRoundRect(
            color = OUTLINE_COLOR,
            topLeft = Offset(barX, barY),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(4f, 4f),
            style = Stroke(width = 2.6f)
        )
    }

    // Subtle animated "!" speech bubble when a boulder gets close
    if (guard.alertLevel > 0.25f) {
        val alpha = ((guard.alertLevel - 0.22f) / 0.45f).coerceIn(0f, 1f)
        val topAnchor = helmetTop - (if (isShield) 44f else if (isHeavy) 48f else 28f)
        val bounce = sin(time * 24f) * 3f
        val bx = cx + r * 0.62f
        val by = topAnchor + bounce

        val bubble = Path().apply {
            moveTo(bx - 13f, by - 14f)
            lineTo(bx + 13f, by - 14f)
            quadraticTo(bx + 16f, by - 14f, bx + 16f, by - 10f)
            lineTo(bx + 16f, by + 6f)
            quadraticTo(bx + 16f, by + 10f, bx + 12f, by + 10f)
            lineTo(bx - 2f, by + 10f)
            lineTo(bx - 8f, by + 17f)
            lineTo(bx - 7f, by + 10f)
            lineTo(bx - 12f, by + 10f)
            quadraticTo(bx - 16f, by + 10f, bx - 16f, by + 6f)
            lineTo(bx - 16f, by - 10f)
            quadraticTo(bx - 16f, by - 14f, bx - 13f, by - 14f)
            close()
        }
        drawPath(bubble, BlueprintColors.BoulderAmberBright.copy(alpha = alpha))
        drawPath(bubble, OUTLINE_COLOR.copy(alpha = alpha), style = Stroke(width = 3f, join = StrokeJoin.Round))
        drawLine(
            color = OUTLINE_COLOR.copy(alpha = alpha),
            start = Offset(bx, by - 9f),
            end = Offset(bx, by),
            strokeWidth = 3.8f,
            cap = StrokeCap.Round
        )
        drawCircle(OUTLINE_COLOR.copy(alpha = alpha), 2.3f, Offset(bx, by + 5.2f))
    }
}

fun DrawScope.drawRagdollGuard(ragdoll: RagdollGuard) {
    val alpha = (ragdoll.life / ragdoll.maxLife).coerceIn(0f, 1f)
    val r = ragdoll.radius
    val deg = (ragdoll.rotation * 180f / PI.toFloat())
    val fill = if (ragdoll.type == GuardType.HEAVY) BlueprintColors.HeavyArmor else BlueprintColors.TargetCoral

    rotate(degrees = deg, pivot = Offset(ragdoll.x, ragdoll.y)) {
        val hw = r * 0.60f
        val helmet = Path().apply {
            moveTo(ragdoll.x - hw, ragdoll.y + r * 0.25f)
            quadraticTo(ragdoll.x - hw, ragdoll.y - r * 0.65f, ragdoll.x, ragdoll.y - r * 0.65f)
            quadraticTo(ragdoll.x + hw, ragdoll.y - r * 0.65f, ragdoll.x + hw, ragdoll.y + r * 0.25f)
            close()
        }
        drawPath(helmet, fill.copy(alpha = alpha))
        drawPath(helmet, OUTLINE_COLOR.copy(alpha = alpha), style = Stroke(width = 3.5f, join = StrokeJoin.Round))

        // Comic knocked-out X eyes
        val eyeY = ragdoll.y - r * 0.14f
        val exOff = r * 0.20f
        listOf(-exOff, exOff).forEach { ox ->
            drawLine(
                Color.White.copy(alpha = alpha),
                Offset(ragdoll.x + ox - 5f, eyeY - 5f),
                Offset(ragdoll.x + ox + 5f, eyeY + 5f),
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
            drawLine(
                Color.White.copy(alpha = alpha),
                Offset(ragdoll.x + ox + 5f, eyeY - 5f),
                Offset(ragdoll.x + ox - 5f, eyeY + 5f),
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
        }
    }
}

fun DrawScope.drawPoofEffect(poof: PoofEffect, textMeasurer: TextMeasurer) {
    val progress = 1f - (poof.life / poof.maxLife).coerceIn(0f, 1f)
    val alpha = (1f - progress).coerceIn(0f, 1f)
    val radius = poof.baseRadius * (0.68f + progress * 0.72f)

    // Clean comic starburst KO badge path
    val points = 12
    val burst = Path().apply {
        for (i in 0 until points) {
            val angle = (i.toFloat() / points) * 6.283f + progress * 0.25f
            val dist = if (i % 2 == 0) radius * 1.05f else radius * 0.72f
            val px = poof.x + cos(angle) * dist
            val py = poof.y + sin(angle) * dist
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }
    drawPath(burst, BlueprintColors.PaperSurface.copy(alpha = alpha * 0.94f))
    drawPath(burst, OUTLINE_COLOR.copy(alpha = alpha * 0.9f), style = Stroke(width = 3.2f, join = StrokeJoin.Round))

    // Crisp clean "KO" lettering
    val measured = textMeasurer.measure(
        text = "KO",
        style = TextStyle(
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            color = BlueprintColors.TargetCoral
        )
    )
    drawText(
        textLayoutResult = measured,
        topLeft = Offset(poof.x - measured.size.width * 0.5f, poof.y - measured.size.height * 0.5f),
        alpha = alpha
    )
}

fun DrawScope.drawFloatingPopup(popup: FloatingPopup, textMeasurer: TextMeasurer) {
    val alpha = (popup.life / popup.maxLife).coerceIn(0f, 1f)
    val measured = textMeasurer.measure(
        text = popup.text,
        style = TextStyle(
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (popup.isAccent) 24.sp else 19.sp,
            color = if (popup.isAccent) BlueprintColors.BoulderAmberDeep else OUTLINE_COLOR
        )
    )
    val x = popup.x - measured.size.width * 0.5f
    val y = popup.y - measured.size.height * 0.5f
    drawRoundRect(
        color = BlueprintColors.PaperSurface.copy(alpha = alpha * 0.88f),
        topLeft = Offset(x - 8f, y - 3f),
        size = Size(measured.size.width + 16f, measured.size.height + 6f),
        cornerRadius = CornerRadius(8f, 8f)
    )
    drawText(textLayoutResult = measured, topLeft = Offset(x, y), alpha = alpha)
}
