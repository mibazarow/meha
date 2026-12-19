package com.andharness.ru.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andharness.ru.ui.theme.BrandGold
import com.andharness.ru.ui.theme.BrandGoldBright
import com.andharness.ru.ui.theme.BrandGoldDeep
import com.andharness.ru.ui.theme.BrandGreen
import com.andharness.ru.ui.theme.BrandGreenBright
import com.andharness.ru.ui.theme.BrandGreenDeep
import com.andharness.ru.ui.theme.OnBrandGold
import com.andharness.ru.ui.theme.OnPrimaryGradient

private val MarkLightBrush = Brush.linearGradient(
    0f to BrandGoldBright, 0.55f to BrandGold, 1f to BrandGoldDeep
)

private val MarkDarkBrush = Brush.linearGradient(
    0f to BrandGreenBright, 0.55f to BrandGreen, 1f to BrandGreenDeep
)

/**
 * The "Меха" brand mark: a rounded-square tile with the brass-gold gradient (light theme) or the
 * living-green gradient (dark theme) and a bold "М" monogram in the matching ink. Used as the
 * assistant avatar in the chat, the wordmark glyph in the chat-list header and the hero emblem of
 * empty states, so the app has one recognizable face that is not an emoji or a stock icon.
 */
@Composable
fun MehaMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    contentDescription: String? = null
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val shape = RoundedCornerShape(size * 0.32f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(if (dark) MarkDarkBrush else MarkLightBrush, shape)
            .then(
                if (contentDescription != null) {
                    Modifier
                } else {
                    Modifier.clearAndSetSemantics { }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "М",
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = (size.value * 0.5f).sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (dark) OnPrimaryGradient else OnBrandGold,
            modifier = Modifier.clearAndSetSemantics { }
        )
    }
}
