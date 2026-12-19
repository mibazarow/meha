package com.andharness.ru.ui.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import com.andharness.ru.R
import com.andharness.ru.ui.components.AppDock
import com.andharness.ru.ui.components.AppDockAccent
import com.andharness.ru.ui.components.AppDockItem

/**
 * The Home hub keeps the same floating dock as the chat list so the main navigation is always in
 * the same thumb zone: the two settings destinations stay quiet, while the brand-gradient «Чаты»
 * pill leads back to the conversation list. On Home the accent is navigation (Chats) because the
 * hub is reached from that same dock; creating a new chat remains one tap away on the list.
 */
@Composable
internal fun HomeBottomBar(
    onOpenChats: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProvider: () -> Unit
) {
    AppDock(
        items = listOf(
            AppDockItem(
                icon = rememberVectorPainter(Icons.Filled.Settings),
                label = stringResource(R.string.settings_title),
                onClick = onOpenSettings
            ),
            AppDockItem(
                icon = rememberVectorPainter(Icons.Filled.Build),
                label = stringResource(R.string.provider_title),
                onClick = onOpenProvider
            )
        ),
        accent = AppDockAccent(
            icon = rememberVectorPainter(Icons.AutoMirrored.Filled.List),
            label = stringResource(R.string.home_row_chats),
            onClick = onOpenChats
        )
    )
}
