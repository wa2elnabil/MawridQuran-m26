package com.mawrid.quran.audio

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.mawrid.quran.MawridQuranApp
import com.mawrid.quran.ui.MainActivity
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Wraps ExoPlayer so that:
 *  - the notification / lock screen shows "Surah name" + "Ayah N · Reciter" and updates per ayah
 *  - headset / notification next-previous move one AYAH (a surah is a single continuous item)
 */
@androidx.media3.common.util.UnstableApi
private class QuranPlayer(player: Player) : ForwardingPlayer(player) {

    private val listeners = CopyOnWriteArraySet<Player.Listener>()

    init {
        PlaybackBridge.onMetadataChanged = {
            val md = getMediaMetadata()
            listeners.forEach { it.onMediaMetadataChanged(md) }
        }
    }

    override fun addListener(listener: Player.Listener) {
        listeners.add(listener)
        super.addListener(listener)
    }

    override fun removeListener(listener: Player.Listener) {
        listeners.remove(listener)
        super.removeListener(listener)
    }

    override fun getMediaMetadata(): MediaMetadata {
        val np = PlaybackBridge.nowPlaying ?: return super.getMediaMetadata()
        return super.getMediaMetadata().buildUpon()
            .setTitle(np.title)
            .setArtist(np.subtitle)
            .setDisplayTitle(np.title)
            .setSubtitle(np.subtitle)
            .build()
    }

    override fun getAvailableCommands(): Player.Commands =
        super.getAvailableCommands().buildUpon()
            .addAll(
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM
            ).build()

    override fun isCommandAvailable(command: Int): Boolean = when (command) {
        Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_PREVIOUS,
        Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> true
        else -> super.isCommandAvailable(command)
    }

    override fun hasNextMediaItem(): Boolean = true
    override fun hasPreviousMediaItem(): Boolean = true

    override fun seekToNext() { PlaybackBridge.onSkip?.invoke(1) }
    override fun seekToPrevious() { PlaybackBridge.onSkip?.invoke(-1) }
    override fun seekToNextMediaItem() { PlaybackBridge.onSkip?.invoke(1) }
    override fun seekToPreviousMediaItem() { PlaybackBridge.onSkip?.invoke(-1) }
}

/** Foreground media service (Media3 MediaSessionService): lock-screen controls, headset buttons, background audio. */
@androidx.media3.common.util.UnstableApi
class QuranPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var exo: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        exo = player

        val activityIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        mediaSession = MediaSession.Builder(this, QuranPlayer(player))
            .setSessionActivity(activityIntent)
            .build()

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelId(MawridQuranApp.CHANNEL_ID)
                .build()
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = mediaSession?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        PlaybackBridge.onMetadataChanged = null
        mediaSession?.run {
            release()
            mediaSession = null
        }
        exo?.release()
        exo = null
        super.onDestroy()
    }
}
