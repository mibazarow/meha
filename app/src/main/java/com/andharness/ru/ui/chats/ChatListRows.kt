package com.andharness.ru.ui.chats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andharness.ru.R
import com.andharness.ru.data.db.entity.MessageEntity
import com.andharness.ru.domain.chat.ChatSearchResult
import com.andharness.ru.domain.formatting.collapseWhitespace

/**
 * Cross-chat search results. Each row reuses the chat-row look (monogram avatar + bold title) but
 * shows the matched [ChatSearchResult.snippet] as its secondary line.
 */
@Composable
internal fun ChatSearchResults(
    results: List<ChatSearchResult>,
    isSearching: Boolean,
    onChatClick: (Long) -> Unit
) {
    when {
        results.isNotEmpty() -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 6.dp)
        ) {
            itemsIndexed(items = results, key = { _, result -> result.chatId }) { _, result ->
                ChatSearchResultRow(
                    result = result,
                    onClick = { onChatClick(result.chatId) }
                )
            }
        }

        !isSearching -> Box(modifier = Modifier.fillMaxSize()) {
            Text(
                text = stringResource(R.string.chat_search_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

/** One search-result row: monogram avatar, title, matched snippet. Tapping opens the chat. */
@Composable
private fun ChatSearchResultRow(
    result: ChatSearchResult,
    onClick: () -> Unit
) {
    val titleMatch = stringResource(R.string.chat_search_title_match)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("chat_search_result_row"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChatMonogram(title = result.title, size = 42)
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = result.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = result.snippet.ifBlank { titleMatch },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * One chat row: a tinted monogram avatar, the chat title (SemiBold) over a one-line preview, and a
 * trailing column with the relative time above the pin/delete actions. Rows sit on the plain
 * background with hairline separators added by the list, replacing the old edge-to-edge zebra
 * stripes.
 */
@Composable
internal fun ChatListRow(
    row: ChatListRow,
    now: Long,
    onClick: () -> Unit,
    onPin: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val chat = row.chat
    val isPinned = chat.pinnedAt > 0L
    val lastActivityAt = row.lastMessage?.createdAt ?: chat.updatedAt

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
            .testTag("chat_list_row"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChatMonogram(title = chat.title, size = 46, pinned = isPinned)
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = chat.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = chatPreviewText(row.lastMessage),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = formatChatListTime(lastActivityAt, now),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(end = 8.dp)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RowIconAction(
                    painter = painterResource(
                        if (isPinned) R.drawable.ic_pin else R.drawable.ic_pin_outline
                    ),
                    contentDescription = if (isPinned) {
                        stringResource(R.string.chat_unpin_cd)
                    } else {
                        stringResource(R.string.chat_pin_cd)
                    },
                    tint = if (isPinned) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    },
                    onClick = onPin
                )
                RowIconAction(
                    painter = rememberVectorPainter(Icons.Filled.Delete),
                    contentDescription = stringResource(R.string.chat_delete_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    onClick = onRequestDelete
                )
            }
        }
    }
}

/**
 * Tinted round monogram for a chat / search result: the first letter of the title on one of the
 * theme's three container tones picked deterministically from the title, so the list has gentle
 * visual anchors without hardcoded colours.
 */
@Composable
private fun ChatMonogram(
    title: String,
    size: Int,
    pinned: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val tone = (title.hashCode().let { if (it == Int.MIN_VALUE) 0 else kotlin.math.abs(it) }) % 3
    val container = if (pinned) {
        scheme.primaryContainer
    } else {
        when (tone) {
            0 -> scheme.primaryContainer
            1 -> scheme.secondaryContainer
            else -> scheme.tertiaryContainer
        }
    }
    val ink = if (pinned) {
        scheme.onPrimaryContainer
    } else {
        when (tone) {
            0 -> scheme.onPrimaryContainer
            1 -> scheme.onSecondaryContainer
            else -> scheme.onTertiaryContainer
        }
    }
    val letter = title.trim().firstOrNull()?.uppercaseChar()?.toString().orEmpty()
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(container, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = (size * 0.42f).sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = ink,
            modifier = Modifier.clearAndSetSemantics { }
        )
    }
}

/**
 * An always-visible row action: a 20dp glyph in a 48dp accessible touch target; the nested click
 * consumes the tap so it never opens the chat.
 */
@Composable
private fun RowIconAction(
    painter: Painter,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * One-line preview of [lastMessage]: newlines/whitespace are collapsed so the row stays a single
 * line, the «Вы: » prefix marks the user's own last message, and an empty/absent message shows a
 * subtle placeholder.
 */
@Composable
internal fun chatPreviewText(lastMessage: MessageEntity?): String {
    val noMessages = stringResource(R.string.chat_no_messages)
    if (lastMessage == null) return noMessages
    val content = collapseWhitespace(lastMessage.content)
    if (content.isEmpty()) return noMessages
    return if (lastMessage.role == "user") {
        stringResource(R.string.chat_preview_you_prefix, content)
    } else {
        content
    }
}
