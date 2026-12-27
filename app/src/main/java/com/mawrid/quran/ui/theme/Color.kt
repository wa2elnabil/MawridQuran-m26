package com.mawrid.quran.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Mawrid application colour tokens (UI chrome only).
 *
 * Vision: deep emerald, warm ivory, parchment, restrained antique gold.
 * All six themes keep distinct identities but share the same Islamic
 * manuscript vocabulary. Quran mushaf rendering does not read these tokens
 * for glyph colour except via MaterialTheme surface roles in soft washes.
 */

// Shared gold accents (restrained — not flashy)
val GoldAntique = Color(0xFFB8973A)
val GoldSoft = Color(0xFFD4B56A)
val GoldDeep = Color(0xFF8B6914)
val Ivory = Color(0xFFFBF6EB)
val Parchment = Color(0xFFF3E8D4)
val EmeraldDeep = Color(0xFF0F3D32)
val EmeraldMid = Color(0xFF1B5E4A)
val EmeraldSoft = Color(0xFF2E7D5B)

// -----------------------------------------------------------------------------
// Madinah Cream — ivory + emerald + gold
// -----------------------------------------------------------------------------

val CreamBg = Color(0xFFF7F1E6)
val CreamSurface = Color(0xFFFFFBF3)
val CreamPrimary = EmeraldMid
val CreamOnPrimary = Color(0xFFFFFFFF)
val CreamSecondary = GoldDeep
val CreamHighlight = Color(0x281B5E4A)

val CreamSurfaceVariant = Color(0xFFECE3D2)
val CreamOnSurface = Color(0xFF1F2A24)
val CreamOnSurfaceVariant = Color(0xFF5A6258)
val CreamOutline = Color(0xFF9A8F7A)
val CreamError = Color(0xFFBA1A1A)

// -----------------------------------------------------------------------------
// Classic White — cool ivory with emerald primary (was pure blue)
// -----------------------------------------------------------------------------

val WhiteBg = Color(0xFFF8F7F4)
val WhiteSurface = Color(0xFFFFFFFF)
val WhitePrimary = Color(0xFF145A45)
val WhiteOnPrimary = Color(0xFFFFFFFF)
val WhiteSecondary = Color(0xFF8B7355)
val WhiteHighlight = Color(0x28145A45)

val WhiteSurfaceVariant = Color(0xFFECEAE4)
val WhiteOnSurface = Color(0xFF1A1C19)
val WhiteOnSurfaceVariant = Color(0xFF454843)
val WhiteOutline = Color(0xFF757872)
val WhiteError = Color(0xFFBA1A1A)

// -----------------------------------------------------------------------------
// Sepia — parchment manuscript (default)
// -----------------------------------------------------------------------------

val SepiaBg = Color(0xFFE6D7B6)
val SepiaSurface = Color(0xFFF2E6CC)
val SepiaPrimary = Color(0xFF3E2A1F)
val SepiaOnPrimary = Color(0xFFFFF6E8)
val SepiaSecondary = Color(0xFF8B6914)
val SepiaHighlight = Color(0x283E2A1F)

val SepiaSurfaceVariant = Color(0xFFD9C9A8)
val SepiaOnSurface = Color(0xFF241810)
val SepiaOnSurfaceVariant = Color(0xFF5A4638)
val SepiaOutline = Color(0xFF6F5B4A)
val SepiaError = Color(0xFFBA1A1A)

// -----------------------------------------------------------------------------
// Emerald Night — deep mosque green
// -----------------------------------------------------------------------------

val EmeraldBg = Color(0xFF071814)
val EmeraldSurface = Color(0xFF0F2A22)
val EmeraldPrimary = Color(0xFF6BCB8A)
val EmeraldOnPrimary = Color(0xFF00331F)
val EmeraldSecondary = GoldSoft
val EmeraldHighlight = Color(0x286BCB8A)

val EmeraldSurfaceVariant = Color(0xFF1A3A30)
val EmeraldOnSurface = Color(0xFFE3F0EA)
val EmeraldOnSurfaceVariant = Color(0xFFB0C8BC)
val EmeraldOutline = Color(0xFF6F8A7C)
val EmeraldError = Color(0xFFFFB4AB)

// -----------------------------------------------------------------------------
// [Slate] Dark — charcoal with emerald/gold, less clinical blue
// -----------------------------------------------------------------------------

val SlateBg = Color(0xFF141816)
val SlateSurface = Color(0xFF1E2420)
val SlatePrimary = Color(0xFF7DCEA0)
val SlateOnPrimary = Color(0xFF003822)
val SlateSecondary = GoldSoft
val SlateHighlight = Color(0x287DCEA0)

val SlateSurfaceVariant = Color(0xFF2A322C)
val SlateOnSurface = Color(0xFFE4E8E4)
val SlateOnSurfaceVariant = Color(0xFFB8C0B8)
val SlateOutline = Color(0xFF7A847A)
val SlateError = Color(0xFFFFB4AB)

// -----------------------------------------------------------------------------
// AMOLED Black — pure black with emerald + muted gold
// -----------------------------------------------------------------------------

val AmoledBg = Color(0xFF000000)
val AmoledSurface = Color(0xFF0A0C0B)
val AmoledPrimary = Color(0xFF69F0AE)
val AmoledOnPrimary = Color(0xFF00331A)
val AmoledSecondary = Color(0xFFC9B27A)
val AmoledHighlight = Color(0x2869F0AE)

val AmoledSurfaceVariant = Color(0xFF161A18)
val AmoledOnSurface = Color(0xFFE8EAE8)
val AmoledOnSurfaceVariant = Color(0xFFB5B8B5)
val AmoledOutline = Color(0xFF6E736E)
val AmoledError = Color(0xFFFFB4AB)
