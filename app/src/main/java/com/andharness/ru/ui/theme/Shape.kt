package com.andharness.ru.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Corner scale of the "warm workshop" system: soft rounded fields and cards.
 * Outlined text fields pick up [Shapes.extraSmall], cards/buttons follow [Shapes.medium] and
 * [Shapes.large], and the floating docks/composer use [Shapes.extraLarge].
 */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(14.dp), // outlined text fields
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Fully rounded pill (`--r-pill: 999px`), e.g. for chips and segmented controls. */
val PillShape = RoundedCornerShape(percent = 50)
