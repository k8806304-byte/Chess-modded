package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Studio Warm Espresso / Obsidian Dark Surface Palette
val StudioBgDark = Color(0xFF131110)
val StudioSurfaceDark = Color(0xFF1C1917)
val StudioSurfaceVariantDark = Color(0xFF282320)
val StudioOutlineDark = Color(0xFF3E3631)

// Studio Warm Parchment Light Surface Palette
val StudioBgLight = Color(0xFFF6F2EA)
val StudioSurfaceLight = Color(0xFFFFFFFF)
val StudioSurfaceVariantLight = Color(0xFFEDE6DA)
val StudioOutlineLight = Color(0xFFD4C9B8)

// Accent Tokens
val AmberGold = Color(0xFFE3A73B)
val AmberGoldDark = Color(0xFF9C6D16)
val SageEmerald = Color(0xFF6B9E78)
val CheckCrimson = Color(0xFFD94A4A)
val IvoryText = Color(0xFFF5EFE6)
val MutedStone = Color(0xFFA69C91)
val EspressoText = Color(0xFF1F1A17)
val MutedUmber = Color(0xFF6D6259)

// Chess Piece Colors (Staunton Ivory & Obsidian)
val WhitePieceFill = Color(0xFFFAF5EC)
val WhitePieceStroke = Color(0xFF2B221B)
val WhitePieceDetail = Color(0xFFCBBBA4)

val BlackPieceFill = Color(0xFF25201D)
val BlackPieceStroke = Color(0xFF0E0C0B)
val BlackPieceDetail = Color(0xFFB5A794)

val BluePieceFill = Color(0xFF2F6FED)
val BluePieceStroke = Color(0xFF0F2557)
val BluePieceDetail = Color(0xFFBFD6FF)

val GreenPieceFill = Color(0xFF2E9E5B)
val GreenPieceStroke = Color(0xFF0E3B20)
val GreenPieceDetail = Color(0xFFC2F2D3)

val RedPieceFill = Color(0xFFDC4343)
val RedPieceStroke = Color(0xFF541212)
val RedPieceDetail = Color(0xFFFFC7C7)

val SkyBluePieceFill = Color(0xFF27B3E8)
val SkyBluePieceStroke = Color(0xFF0B3F57)
val SkyBluePieceDetail = Color(0xFFD1F3FF)

enum class BoardThemeOption(
  val label: String,
  val lightSquare: Color,
  val darkSquare: Color,
  val borderColor: Color,
  val selectedTint: Color,
  val lastMoveTint: Color,
) {
  WALNUT(
    label = "Walnut",
    lightSquare = Color(0xFFEDD9B9),
    darkSquare = Color(0xFF9E6B47),
    borderColor = Color(0xFF4A3121),
    selectedTint = Color(0x88E3A73B),
    lastMoveTint = Color(0x55E3A73B),
  ),
  SAGE(
    label = "Sage",
    lightSquare = Color(0xFFEEEED2),
    darkSquare = Color(0xFF769656),
    borderColor = Color(0xFF394D29),
    selectedTint = Color(0x88F6F669),
    lastMoveTint = Color(0x55BACA2B),
  ),
  SLATE(
    label = "Slate",
    lightSquare = Color(0xFFDEE3E6),
    darkSquare = Color(0xFF647B8C),
    borderColor = Color(0xFF2E3B46),
    selectedTint = Color(0x884DB6AC),
    lastMoveTint = Color(0x5578C2D4),
  ),
  ROSEWOOD(
    label = "Rosewood",
    lightSquare = Color(0xFFF0DEC9),
    darkSquare = Color(0xFF8C443B),
    borderColor = Color(0xFF471E1A),
    selectedTint = Color(0x88E8B34A),
    lastMoveTint = Color(0x55E8B34A),
  ),
  CRIMSON(
    label = "Crimson",
    lightSquare = Color(0xFFF5E6E4),
    darkSquare = Color(0xFFB33939),
    borderColor = Color(0xFF4F1313),
    selectedTint = Color(0x88F9CA24),
    lastMoveTint = Color(0x55F9CA24),
  ),
  AMETHYST(
    label = "Amethyst",
    lightSquare = Color(0xFFEBE4F5),
    darkSquare = Color(0xFF6C4F8E),
    borderColor = Color(0xFF33204A),
    selectedTint = Color(0x88F4C430),
    lastMoveTint = Color(0x55C084FC),
  ),
  GLACIER(
    label = "Glacier",
    lightSquare = Color(0xFFEAF6FA),
    darkSquare = Color(0xFF3B82A6),
    borderColor = Color(0xFF153B52),
    selectedTint = Color(0x8822D3EE),
    lastMoveTint = Color(0x5538BDF8),
  ),
}
