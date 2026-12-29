package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Aurora Cyber-Glass 2.0 Design System (harmonized with deep cosmic aurora artwork)
val ArtyBg = Color(0xFF05070D)
val ArtySurface = Color(0xD90C1324) // translucent sapphire glass
val ArtySurfaceAlt = Color(0xE3131D35)
val ArtySurfaceOpaque = Color(0xFF0D1324)
val ArtyGlass = Color(0xEE0B1326) // rich frosted overlay glass
val ArtyGlassBorder = Color(0x479AD8FF) // starlight cyan-white glass edge
val ArtyHairline = Color(0xFF20304C)
val ArtyHairlineBright = Color(0xFF3E5A88)

val ArtyLime = Color(0xFFD2FF3A)
val ArtyLimeDim = Color(0x28D2FF3A)
val ArtyCyan = Color(0xFF47CFFF)
val ArtyCyanDim = Color(0x2847CFFF)
val ArtyViolet = Color(0xFFA78BFA)
val ArtyVioletDim = Color(0x2BA78BFA)
val ArtyGold = Color(0xFFFBBF24)
val ArtyGoldDim = Color(0x28FBBF24)
val ArtyPink = Color(0xFFFF5CA8)
val ArtyCoral = Color(0xFFFF6B4A)
val ArtyIce = Color(0xFF7CE8FF)

val ArtyText = Color(0xFFF6F9FF)
val ArtyMuted = Color(0xFF93A5C2)
val ArtyError = Color(0xFFFF4B5C)
val ArtyErrorDim = Color(0x28FF4B5C)
val ArtyWarn = Color(0xFFF59E0B)
val ArtyWarnDim = Color(0x28F59E0B)
val ArtySuccess = Color(0xFF34D399)
val ArtySuccessDim = Color(0x2834D399)

val ArtyAuroraBrush: Brush = Brush.linearGradient(
    colors = listOf(ArtyCyan, ArtyViolet, ArtyLime)
)

val ArtyOrbRingBrush: Brush = Brush.sweepGradient(
    colors = listOf(ArtyCyan, ArtyViolet, ArtyGold, ArtyLime, ArtyCyan)
)

val ArtyNeonBrush: Brush = Brush.sweepGradient(
    colors = listOf(ArtyPink, ArtyViolet, ArtyCyan, ArtyLime, ArtyPink)
)

val ArtySolarBrush: Brush = Brush.sweepGradient(
    colors = listOf(ArtyGold, ArtyCoral, ArtyPink, ArtyLime, ArtyGold)
)

val ArtyIceBrush: Brush = Brush.sweepGradient(
    colors = listOf(ArtyIce, ArtyCyan, ArtyViolet, ArtyText, ArtyIce)
)

val ArtyAlertBrush: Brush = Brush.sweepGradient(
    colors = listOf(ArtyError, ArtyCoral, ArtyGold, ArtyPink, ArtyError)
)

// Syntax Highlighting Palette
val SyntaxKeyword = Color(0xFFD2FF3A)
val SyntaxString = Color(0xFF34D399)
val SyntaxType = Color(0xFF47CFFF)
val SyntaxDecorator = Color(0xFFFBBF24)
val SyntaxComment = Color(0xFF617596)
val SyntaxNumber = Color(0xFFF472B6)
val SyntaxTag = Color(0xFFFF8A65)

// Collaborator Accent Palette
val PeerColors = listOf(
    Color(0xFF47CFFF),
    Color(0xFFFF5E8E),
    Color(0xFFFBBF24),
    Color(0xFF34D399),
    Color(0xFFA78BFA),
)
