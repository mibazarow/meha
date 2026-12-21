package com.andharness.ru.ui.chats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andharness.ru.R
import com.andharness.ru.ui.theme.BrandGold
import com.andharness.ru.ui.theme.BrandGoldBright
import com.andharness.ru.ui.theme.BrandGoldDeep
import com.andharness.ru.ui.theme.BrandGreen
import com.andharness.ru.ui.theme.BrandGreenBright
import com.andharness.ru.ui.theme.BrandGreenDeep
import com.andharness.ru.ui.theme.OnBrandGold
import com.andharness.ru.ui.theme.OnPrimaryGradient

private val VoiceCardLightBrush = Brush.linearGradient(
    0f to Color(0xFF173D2B),
    0.55f to Color(0xFF122F20),
    1f to Color(0xFF0D2418)
)

private val VoiceCardDarkBrush = Brush.linearGradient(
    0f to Color(0xFF214434),
    0.55f to Color(0xFF173023),
    1f to Color(0xFF102117)
)

private val VoiceMicLightBrush = Brush.linearGradient(
    0f to BrandGoldBright, 0.55f to BrandGold, 1f to BrandGoldDeep
)

private val VoiceMicDarkBrush = Brush.linearGradient(
    0f to BrandGreenBright, 0.55f to BrandGreen, 1f to BrandGreenDeep
)

/**
 * The always-pinned voice-mode entry above the chat search. Instead of a pale tinted row it is a
 * rich "night forest" card: a deep green gradient surface with a hairline sheen, a brand-gradient
 * mic badge (brass gold on the light theme, living mint on the dark theme) and a compact waveform
 * glyph that reads as «voice» at a glance. It has no pin/delete actions — the chat is always
 * pinned and non-deletable — and the whole card opens the voice screen.
 */
@Composable
internal fun VoiceChatCard(
    row: ChatListRow,
    now: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val cardBrush = if (dark) VoiceCardDarkBrush else VoiceCardLightBrush
    val micBrush = if (dark) VoiceMicDarkBrush else VoiceMicLightBrush
    val accent = if (dark) BrandGreen else BrandGold
    val micInk = if (dark) OnPrimaryGradient else OnBrandGold
    val ink = Color(0xFFF2F7F1)
    val muted = if (dark) Color(0xFFAEC4B4) else Color(0xFFB9CFC0)
    val shape = RoundedCornerShape(22.dp)
    val lastActivityAt = row.lastMessage?.createdAt ?: row.chat.updatedAt

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(shape)
            .background(cardBrush, shape)
            .border(
                width = 1.dp,
                color = if (dark) BrandGreen.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.12f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .testTag("voice_chat_row")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Soft halo + gradient mic badge.
            Box(
                modifier = Modifier.size(46.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(accent.copy(alpha = 0.16f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(micBrush, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mic),
                        contentDescription = null,
                        tint = micInk,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = row.chat.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = chatPreviewText(row.lastMessage),
                        style = MaterialTheme.typography.bodyMedium,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatChatListTime(lastActivityAt, now),
                        style = MaterialTheme.typography.labelSmall,
                        color = muted,
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            VoiceWaveGlyph(
                color = accent,
                modifier = Modifier.size(width = 30.dp, height = 24.dp)
            )
        }
    }
}

/** Five rounded equalizer bars — a quiet "voice" signifier on the card's trailing edge. */
@Composable
private fun VoiceWaveGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val levels = floatArrayOf(0.35f, 0.7f, 1f, 0.55f, 0.85f)
        val gap = size.width / (levels.size * 2 - 1)
        val barWidth = gap
        levels.forEachIndexed { index, level ->
            val height = size.height * level
            drawRoundRect(
                color = color,
                topLeft = Offset(index * barWidth * 2f, (size.height - height) / 2f),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
