package com.andharness.ru.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

private val LightAccentBrush = Brush.linearGradient(
    0f to BrandGoldBright, 0.55f to BrandGold, 1f to BrandGoldDeep
)

private val DarkAccentBrush = Brush.linearGradient(
    0f to BrandGreenBright, 0.55f to BrandGreen, 1f to BrandGreenDeep
)

/** One quiet destination in the floating dock. */
data class AppDockItem(
    val icon: Painter,
    val label: String,
    val onClick: () -> Unit,
    val active: Boolean = false
)

/** The single brand-gradient pill at the end of the dock. */
data class AppDockAccent(
    val icon: Painter,
    val label: String,
    val onClick: () -> Unit
)

/**
 * The floating bottom dock shared by the chat list and the Home hub: a softly elevated tonal
 * surface with a hairline border, quiet icon+label destinations and one brand-gradient accent
 * pill. Keeping the same geometry on both screens means the primary navigation never moves under
 * the thumb.
 *
 * At large system font scales (>1.15) the tiny destination labels are dropped and only the icons
 * remain (with content descriptions), so Russian labels cannot ellipsize into unreadable stubs.
 */
@Composable
fun AppDock(
    items: List<AppDockItem>,
    modifier: Modifier = Modifier,
    accent: AppDockAccent? = null
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .padding(top = 6.dp)
            .navigationBarsPadding()
            .padding(bottom = 10.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            shape = RoundedCornerShape(30.dp),
            color = scheme.surfaceContainerHigh,
            contentColor = scheme.onSurface,
            border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.8f)),
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    DockNavItem(item = item, modifier = Modifier.weight(1f))
                }
                accent?.let { DockAccentButton(accent = it) }
            }
        }
    }
}

@Composable
private fun DockNavItem(
    item: AppDockItem,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    val showLabel = fontScale <= 1.15f
    val tint = if (item.active) scheme.primary else scheme.onSurfaceVariant
    Column(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = item.onClick)
            .then(if (showLabel) Modifier else Modifier.semantics {
                contentDescription = item.label
            })
            .padding(horizontal = 0.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = item.icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        if (showLabel) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DockAccentButton(accent: AppDockAccent) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = tween(AppDurationFastMillis, easing = AppEasingOut),
        label = "dockAccentPress"
    )
    Box(
        modifier = Modifier
            .height(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (dark) DarkAccentBrush else LightAccentBrush, CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = accent.onClick)
            .semantics { contentDescription = accent.label }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = accent.icon,
                contentDescription = null,
                tint = if (dark) OnPrimaryGradient else OnBrandGold,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = accent.label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (dark) OnPrimaryGradient else OnBrandGold,
                maxLines = 1
            )
        }
    }
}
