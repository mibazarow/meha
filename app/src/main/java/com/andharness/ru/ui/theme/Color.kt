package com.andharness.ru.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Brand palette for ANDharness ("Меха").
 *
 * Two coordinated identities:
 * - LIGHT — "warm workshop": warm paper surfaces, brass/gold brand CTA, deep bottle-green as the
 *   readable action/accent role (switches, spinners, links, focus) because gold on paper is too
 *   weak for small interactive ink.
 * - DARK — "ink forest": deep green-black surfaces with a living mint accent, sky and indigo as
 *   supporting hues.
 *
 * Material You / dynamic color stays OFF: this fixed scheme is always used (D4).
 *
 * Material 3 color roles — https://m3.material.io/styles/color/roles
 * Compose M3 theming — https://developer.android.com/develop/ui/compose/designsystems/material3
 */

// --- Dark theme: "ink forest" ----------------------------------------------------------------

private val DarkPrimary = Color(0xFF4ADB8C)
private val DarkOnPrimary = Color(0xFF00391D)
private val DarkPrimaryContainer = Color(0xFF1B5B3B)
private val DarkOnPrimaryContainer = Color(0xFFB6F3D0)
private val DarkInversePrimary = Color(0xFF1D6A45)

private val DarkSecondary = Color(0xFF7BD0F7)
private val DarkOnSecondary = Color(0xFF053344)
private val DarkSecondaryContainer = Color(0xFF164A5E)
private val DarkOnSecondaryContainer = Color(0xFFC7EBFA)

private val DarkTertiary = Color(0xFFA5B4FC)
private val DarkOnTertiary = Color(0xFF1A1F5C)
private val DarkTertiaryContainer = Color(0xFF343B8A)
private val DarkOnTertiaryContainer = Color(0xFFE0E3FF)

private val DarkError = Color(0xFFFFB4AB)
private val DarkOnError = Color(0xFF690005)
private val DarkErrorContainer = Color(0xFF8F1E1C)
private val DarkOnErrorContainer = Color(0xFFFFDAD6)

private val DarkBackground = Color(0xFF0A110D)
private val DarkOnBackground = Color(0xFFE3EBE4)
private val DarkSurface = Color(0xFF0A110D)
private val DarkOnSurface = Color(0xFFE3EBE4)
private val DarkSurfaceDim = Color(0xFF0A110D)
private val DarkSurfaceBright = Color(0xFF2B372F)
private val DarkSurfaceContainerLowest = Color(0xFF050906)
private val DarkSurfaceContainerLow = Color(0xFF101914)
private val DarkSurfaceContainer = Color(0xFF131D17)
private val DarkSurfaceContainerHigh = Color(0xFF19241D)
private val DarkSurfaceContainerHighest = Color(0xFF202C25)
private val DarkSurfaceVariant = Color(0xFF263129)
private val DarkOnSurfaceVariant = Color(0xFFA7B5AA)
private val DarkSurfaceTint = Color(0xFF4ADB8C)
private val DarkInverseSurface = Color(0xFFE3EBE4)
private val DarkInverseOnSurface = Color(0xFF1A221C)
private val DarkOutline = Color(0xFF74847A)
private val DarkOutlineVariant = Color(0xFF3A473E)
private val DarkScrim = Color(0xFF000000)

/** Dark scheme ("ink forest"). */
val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    inversePrimary = DarkInversePrimary,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceDim = DarkSurfaceDim,
    surfaceBright = DarkSurfaceBright,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceTint = DarkSurfaceTint,
    inverseSurface = DarkInverseSurface,
    inverseOnSurface = DarkInverseOnSurface,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    scrim = DarkScrim,
)

// --- Light theme: "warm workshop" (paper + brass gold + bottle green) ------------------------

private val LightPrimary = Color(0xFF1D6A45) // bottle green: readable action ink on paper
private val LightOnPrimary = Color(0xFFFFFFFF)
private val LightPrimaryContainer = Color(0xFFD2EDDD)
private val LightOnPrimaryContainer = Color(0xFF0A3621)
private val LightInversePrimary = Color(0xFF7FD8A5)

private val LightSecondary = Color(0xFF7A5E12) // deep brass
private val LightOnSecondary = Color(0xFFFFFFFF)
private val LightSecondaryContainer = Color(0xFFF7E3A1)
private val LightOnSecondaryContainer = Color(0xFF3C2F00)

private val LightTertiary = Color(0xFF1E6076) // petrol blue
private val LightOnTertiary = Color(0xFFFFFFFF)
private val LightTertiaryContainer = Color(0xFFC9E8F4)
private val LightOnTertiaryContainer = Color(0xFF002B3A)

private val LightError = Color(0xFFB3261E)
private val LightOnError = Color(0xFFFFFFFF)
private val LightErrorContainer = Color(0xFFFBD9D6)
private val LightOnErrorContainer = Color(0xFF410E0B)

private val LightBackground = Color(0xFFF7F2E7)
private val LightOnBackground = Color(0xFF211F16)
private val LightSurface = Color(0xFFF7F2E7)
private val LightOnSurface = Color(0xFF211F16)
private val LightSurfaceDim = Color(0xFFEBE4D3)
private val LightSurfaceBright = Color(0xFFFFFDF7)
private val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
private val LightSurfaceContainerLow = Color(0xFFFFFCF5)
private val LightSurfaceContainer = Color(0xFFFAF5EA)
private val LightSurfaceContainerHigh = Color(0xFFF1EBDC)
private val LightSurfaceContainerHighest = Color(0xFFE9E2D0)
private val LightSurfaceVariant = Color(0xFFEDE6D6)
private val LightOnSurfaceVariant = Color(0xFF625C4B)
private val LightSurfaceTint = Color(0xFF1D6A45)
private val LightInverseSurface = Color(0xFF2B2A21)
private val LightInverseOnSurface = Color(0xFFF7F2E7)
private val LightOutline = Color(0xFF8A826E)
private val LightOutlineVariant = Color(0xFFDAD2BD)
private val LightScrim = Color(0xFF000000)

/** Light scheme ("warm workshop"). */
val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    inversePrimary = LightInversePrimary,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceDim = LightSurfaceDim,
    surfaceBright = LightSurfaceBright,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceTint = LightSurfaceTint,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    scrim = LightScrim,
)

// --- Brand CTA gradients: brass gold (light) and living green (dark). -------------------------

val BrandGreenBright = Color(0xFF6BE8A4)
val BrandGreen = Color(0xFF3BD284)
val BrandGreenDeep = Color(0xFF19A55F)
val OnPrimaryGradient = Color(0xFF04210F)

val BrandGoldBright = Color(0xFFFFE38A)
val BrandGold = Color(0xFFF6C94C)
val BrandGoldDeep = Color(0xFFD9A92E)
val OnBrandGold = Color(0xFF2B281B)

/**
 * Chat bubble pair per theme. Besides the user bubble the pair carries the assistant bubble's
 * surface, ink and hairline border so the bubble look lives with the rest of the theme instead of
 * being re-derived in the screen.
 */
data class BubbleColors(
    val userBackground: Color,
    val userForeground: Color,
    val assistantBackground: Color,
    val assistantForeground: Color,
    val assistantBorder: Color,
)

val DarkBubbleColors = BubbleColors(
    userBackground = Color(0xFF1D4B31), // calm forest green
    userForeground = Color(0xFFEAF5EE),
    assistantBackground = Color(0xFF16211A),
    assistantForeground = Color(0xFFEEF3EE),
    assistantBorder = Color(0xFF2B3A30),
)

val LightBubbleColors = BubbleColors(
    userBackground = BrandGold, // brass gold of the light theme
    userForeground = OnBrandGold,
    assistantBackground = Color(0xFFFFFFFF), // crisp sheet on warm paper
    assistantForeground = Color(0xFF2A271D),
    assistantBorder = Color(0xFFE5DDC9),
)

/** Assistant answer ink on the neutral bubble surface (kept for existing call sites). */
val AssistantBubbleTextDark = Color(0xFFEEF3EE)
val AssistantBubbleTextLight = Color(0xFF2A271D)

/** Calm ink for the transient agent action line. */
val AgentActionTextLight = Color(0xFF55604F)
val AgentActionTextDark = Color(0xFFB4C2B7)

/** Link ink inside assistant answers. */
val ChatLinkLight = Color(0xFF1B5FA8)
val ChatLinkDark = Color(0xFF8AB4F8)

// --- Legacy fixed tokens (kept for source compatibility; used by older call sites) -----------

/** Chat-list zebra band in the LIGHT theme. */
val ChatRowZebraLight = Color(0xFFFFFBF1)

/** Chat-list plain (non-banded) LIGHT row fill. */
val ChatRowZebraPlain = Color(0xFFFFFFFF)

/** Always-dark surface token. */
val AlwaysDarkSurface = Color(0xFF131D17)

/** Light ink on the always-dark surface. */
val AlwaysDarkSurfaceInk = Color(0xFFE3EBE4)

/** Ink for nav icons/labels on the always-dark bar. */
val AlwaysDarkBarInk = Color(0xFFA7B5AA)

/** Accent pill fill on the always-dark bar. */
val AlwaysDarkBarAccent = Color(0xFF4ADB8C)

/** Content colour on the always-dark accent pill. */
val AlwaysDarkBarAccentContent = Color(0xFF00391D)

/** Near-black ink on the forced-white «Обновления» card. */
val UpdatesInkOnWhite = Color(0xFF1A1A1A)

/** Bordeaux fill of the «Все разрешения» tonal button. */
val SpecialAccessButtonFill = Color(0xFF7B1E2B)
