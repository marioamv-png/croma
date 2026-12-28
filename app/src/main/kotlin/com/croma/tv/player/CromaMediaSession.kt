package com.croma.tv.player

import android.content.Context
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat

class CromaMediaSession(
    context: Context,
    private val onPlay: () -> Unit,
    private val onPause: () -> Unit,
    private val onFastForward: () -> Unit,
    private val onRewind: () -> Unit,
    private val onNext: () -> Unit,
    private val onPrevious: () -> Unit,
    private val onSeekTo: (Long) -> Unit
) {
    private val session = MediaSessionCompat(context, "CromaTvSession").apply {
        setCallback(object : MediaSessionCompat.Callback() {
            override fun onPlay() = this@CromaMediaSession.onPlay()
            override fun onPause() = this@CromaMediaSession.onPause()
            override fun onFastForward() = this@CromaMediaSession.onFastForward()
            override fun onRewind() = this@CromaMediaSession.onRewind()
            override fun onSkipToNext() = this@CromaMediaSession.onNext()
            override fun onSkipToPrevious() = this@CromaMediaSession.onPrevious()
            override fun onSeekTo(pos: Long) = this@CromaMediaSession.onSeekTo(pos)
        })
        isActive = true
    }

    fun updateState(
        title: String,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
        speed: Float
    ) {
        val state = if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_FAST_FORWARD or
            PlaybackStateCompat.ACTION_REWIND or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_SEEK_TO

        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(state, positionMs, if (isPlaying) speed else 0f)
                .build()
        )
        session.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, durationMs)
                .build()
        )
    }

    fun release() {
        runCatching {
            session.isActive = false
            session.release()
        }
    }
}
