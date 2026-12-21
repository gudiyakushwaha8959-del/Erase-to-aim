package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Blueprint / Drafting-paper aesthetic tokens
object BlueprintColors {
    val PaperCream = Color(0xFFF7F3E8)
    val PaperSurface = Color(0xFFFDFBF5)
    val GridMinor = Color(0xFFE6DFCE)
    val GridMajor = Color(0xFFD8CFBA)

    val InkCharcoal = Color(0xFF1F2937)
    val InkMuted = Color(0xFF4B5563)
    val InkFaint = Color(0xFF9CA3AF)

    val SlateTerrain = Color(0xFF64748B)
    val SlateHatch = Color(0xFF4B5C71)
    val SlateLight = Color(0xFF94A3B8)

    val MetalWall = Color(0xFF1F2937)
    val MetalHighlight = Color(0xFF374151)
    val MetalRivet = Color(0xFF6B7280)

    val TargetCoral = Color(0xFFEF4444)
    val TargetCoralDark = Color(0xFFB91C1C)
    val TargetCoralLight = Color(0xFFFCA5A5)
    val TargetRingCream = Color(0xFFFEF2F2)

    val GuardOutline = Color(0xFF111827)
    val GuardVisor = Color(0xFF111827)
    val GuardVisorGlint = Color(0xFF93C5FD)
    val GuardShield = Color(0xFF64748B)
    val GuardShieldEdge = Color(0xFFCBD5E1)
    val HeavyArmor = Color(0xFF991B1B)
    val HeavyShoulder = Color(0xFF475569)

    val BoulderAmber = Color(0xFFF59E0B)
    val BoulderAmberBright = Color(0xFFFCD34D)
    val BoulderAmberDeep = Color(0xFFD97706)

    val CannonBody = Color(0xFF334155)
    val CannonAccent = Color(0xFF475569)

    val HazardStripeA = Color(0xFFEF4444)
    val HazardStripeB = Color(0xFF1F2937)
    val HazardPitBg = Color(0x33EF4444)

    val MovingGateBody = Color(0xFF0F172A)
    val MovingGateTrack = Color(0x551F2937)
    val MovingGateAccent = Color(0xFFF59E0B)

    val SuccessEmerald = Color(0xFF10B981)
    val SuccessBg = Color(0xFFECFDF5)

    val EraserFill = Color(0x66FFFFFF)
    val EraserOutline = Color(0xCC1F2937)

    val CardShadow = Color(0x281F2937)
    val Scrim = Color(0x661F2937)
}

// Color ints matching ARGB for pixel-buffer terrain rendering
object BlueprintColorInts {
    const val TRANSPARENT = 0x00000000
    const val OUTLINE = 0xFF1F2937.toInt()
    const val SLATE_BASE = 0xFF64748B.toInt()
    const val SLATE_HATCH = 0xFF516176.toInt()
}
