package com.example.player

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import com.example.MainActivity
import com.example.R
import com.example.data.local.TrackEntity

/**
 * Coordinates Media3 playback notification channels, provider configuration, lock-screen deep linking,
 * and user privacy filtering for MediaSession metadata and artwork.
 */
object MediaNotificationManager {

    const val CHANNEL_ID = "velvetwave_playback"
    const val NOTIFICATION_ID = 0x4570
    const val EXTRA_OPEN_NOW_PLAYING = "com.example.extra.OPEN_NOW_PLAYING"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_playback),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notification_channel_playback_desc)
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    @OptIn(UnstableApi::class)
    fun buildNotificationProvider(context: Context): MediaNotification.Provider {
        createNotificationChannel(context)
        return DefaultMediaNotificationProvider.Builder(context)
            .setChannelId(CHANNEL_ID)
            .setChannelName(R.string.notification_channel_playback)
            .setNotificationId(NOTIFICATION_ID)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notification_music)
            }
    }

    fun buildSessionActivityIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            putExtra(EXTRA_OPEN_NOW_PLAYING, true)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    fun buildMediaItem(
        track: TrackEntity,
        showTrackInfo: Boolean = true,
        showAlbumArtwork: Boolean = true,
        hiddenTitle: String = "VelvetWave Playback",
        hiddenArtist: String = "Local audio active"
    ): MediaItem {
        val mediaUri = runCatching { track.audioUri.toUri() }.getOrDefault(Uri.EMPTY)
        val artworkUri = if (
            showTrackInfo &&
            showAlbumArtwork &&
            (track.artworkKey.startsWith("file://") || track.artworkKey.startsWith("content://"))
        ) {
            runCatching { track.artworkKey.toUri() }.getOrNull()
        } else {
            null
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(if (showTrackInfo) track.title else hiddenTitle)
            .setArtist(if (showTrackInfo) track.artist else hiddenArtist)
            .setAlbumTitle(if (showTrackInfo) track.album else "")
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .apply {
                if (artworkUri != null) setArtworkUri(artworkUri)
            }
            .build()

        val requestMetadata = MediaItem.RequestMetadata.Builder()
            .setMediaUri(mediaUri)
            .build()

        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(mediaUri)
            .setRequestMetadata(requestMetadata)
            .setMediaMetadata(metadata)
            .build()
    }
}
