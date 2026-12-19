package com.andharness.ru.ui.chats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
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
@OptIn(ExperimentalFoundationApi::class)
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
    var menuOpen by remember { mutableStateOf(false) }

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isPinned) {
                    Icon(
                        painter = painterResource(R.drawable.ic_pin),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = chatPreviewText(row.lastMessage),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatChatListTime(lastActivityAt, now),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        // Secondary actions live behind a long-press instead of two always-visible buttons, so the
        // title and preview own the full row width. Long-press is also exposed to TalkBack as a
        // custom action, and the row's click still opens the chat.
        val actionsLabel = stringResource(R.string.chat_row_actions_cd)
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { menuOpen = true },
                    onLongClickLabel = actionsLabel
                )
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(actionsLabel) {
                            menuOpen = true
                            true
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_more_vert),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(18.dp)
            )
            RowActionsMenu(
                expanded = menuOpen,
                isPinned = isPinned,
                onDismiss = { menuOpen = false },
                onPin = {
                    menuOpen = false
                    onPin()
                },
                onDelete = {
                    menuOpen = false
                    onRequestDelete()
                }
            )
        }
    }
}

/**
 * Long-press menu of a chat row: Pin / Unpin and Delete. Delete opens the existing confirmation
 * dialog (the destructive action keeps the `error` role).
 */
@Composable
private fun RowActionsMenu(
    expanded: Boolean,
    isPinned: Boolean,
    onDismiss: () -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    androidx.compose.material3.DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = modifier
    ) {
        androidx.compose.material3.DropdownMenuItem(
            text = {
                Text(
                    stringResource(
                        if (isPinned) R.string.chat_unpin_cd else R.string.chat_pin_cd
                    )
                )
            },
            leadingIcon = {
                Icon(
                    painter = painterResource(
                        if (isPinned) R.drawable.ic_pin else R.drawable.ic_pin_outline
                    ),
                    contentDescription = null
                )
            },
            onClick = onPin
        )
        androidx.compose.material3.DropdownMenuItem(
            text = {
                Text(
                    stringResource(R.string.settings_delete),
                    color = MaterialTheme.colorScheme.error
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            onClick = onDelete
        )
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
