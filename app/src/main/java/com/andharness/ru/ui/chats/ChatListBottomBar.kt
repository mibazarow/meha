package com.andharness.ru.ui.chats

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import com.andharness.ru.R
import com.andharness.ru.ui.components.AppDock
import com.andharness.ru.ui.components.AppDockAccent
import com.andharness.ru.ui.components.AppDockItem

/**
 * Bottom dock of the chat list: Настройки / Провайдеры / База plus the brand-gradient «Новый чат»
 * pill. Geometry and styling live in [AppDock], shared with the Home hub so primary navigation
 * stays in the same thumb-friendly place across screens.
 */
@Composable
internal fun ChatListBottomBar(
    onOpenSettings: () -> Unit,
    onOpenProvider: () -> Unit,
    onOpenHome: () -> Unit,
    onNewChat: () -> Unit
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
            ),
            AppDockItem(
                icon = painterResource(R.drawable.ic_sections),
                label = stringResource(R.string.chat_nav_base),
                onClick = onOpenHome
            )
        ),
        accent = AppDockAccent(
            icon = rememberVectorPainter(Icons.Filled.Add),
            label = stringResource(R.string.chat_new_chat),
            onClick = onNewChat
        )
    )
}
