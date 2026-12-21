package com.andharness.ru.inbound

import android.app.PendingIntent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.andharness.ru.R

/**
 * Quick Settings tile «Голос»: one tap opens the pinned voice chat and starts listening
 * immediately (same flow as the system assistant gesture). Long-press uses the standard app tile
 * preferences declared on MainActivity.
 */
class VoiceChatTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = getString(R.string.tile_voice_label)
            icon = Icon.createWithResource(this@VoiceChatTileService, R.drawable.ic_mic)
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = InboundIntents.voiceChat(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(
                this,
                REQUEST_VOICE_CHAT,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private companion object {
        const val REQUEST_VOICE_CHAT = 1002
    }
}
