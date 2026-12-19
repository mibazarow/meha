package com.andharness.ru.ui.chats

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andharness.ru.R
import com.andharness.ru.ui.components.AppDurationFastMillis
import com.andharness.ru.ui.components.AppEasingOut
import com.andharness.ru.ui.theme.BrandGold
import com.andharness.ru.ui.theme.BrandGoldBright
import com.andharness.ru.ui.theme.BrandGoldDeep
import com.andharness.ru.ui.theme.BrandGreen
import com.andharness.ru.ui.theme.BrandGreenBright
import com.andharness.ru.ui.theme.BrandGreenDeep
import com.andharness.ru.ui.theme.OnBrandGold
import com.andharness.ru.ui.theme.OnPrimaryGradient

private val LightDockBrush = Brush.linearGradient(
    0f to BrandGoldBright, 0.55f to BrandGold, 1f to BrandGoldDeep
)

private val DarkDockBrush = Brush.linearGradient(
    0f to BrandGreenBright, 0.55f to BrandGreen, 1f to BrandGreenDeep
)

/**
 * Floating bottom dock of the chat list: three destinations (Настройки, Провайдеры, База) plus the
 * brand-gradient «Новый чат» pill. Unlike the old always-dark bar, the dock follows the active
 * theme: a softly elevated tonal surface with a hairline border (warm cream on paper, deep forest
 * in dark) so it belongs to the same surface family as the rest of the app. The accent pill keeps
 * the brass-gold gradient on the light theme and the living-green gradient on the dark one.
 */
@Composable
internal fun ChatListBottomBar(
    onOpenSettings: () -> Unit,
    onOpenProvider: () -> Unit,
    onOpenHome: () -> Unit,
    onNewChat: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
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
                ChatListBottomBarItem(
                    icon = rememberVectorPainter(Icons.Filled.Settings),
                    label = stringResource(R.string.settings_title),
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f)
                )
                ChatListBottomBarItem(
                    icon = rememberVectorPainter(Icons.Filled.Build),
                    label = stringResource(R.string.provider_title),
                    onClick = onOpenProvider,
                    modifier = Modifier.weight(1f)
                )
                ChatListBottomBarItem(
                    icon = painterResource(R.drawable.ic_sections),
                    label = stringResource(R.string.chat_nav_base),
                    onClick = onOpenHome,
                    modifier = Modifier.weight(1f)
                )
                NewChatPillButton(onClick = onNewChat)
            }
        }
    }
}

@Composable
private fun NewChatPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = stringResource(R.string.chat_new_chat)
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = tween(AppDurationFastMillis, easing = AppEasingOut),
        label = "newChatPress"
    )
    Box(
        modifier = modifier
            .height(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (dark) DarkDockBrush else LightDockBrush, CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag("new_chat_button")
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = if (dark) OnPrimaryGradient else OnBrandGold,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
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

@Composable
private fun ChatListBottomBarItem(
    icon: Painter,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 0.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
