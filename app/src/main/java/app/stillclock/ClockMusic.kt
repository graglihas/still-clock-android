package app.stillclock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import java.io.IOException

@Composable
internal fun ClockMusic(preferences: ClockPreferences, volume: Int, visible: Boolean) {
    val context = LocalContext.current.applicationContext
    val source = preferences.musicSource
    val localUri = preferences.localMusicUri.takeIf { source == MusicSource.Local }
    if (!visible || source == MusicSource.Off || (source == MusicSource.Local && localUri == null)) return

    val playback = remember(context, source, localUri) {
        ClockMusicPlayback(context, source, localUri?.let(Uri::parse))
    }
    DisposableEffect(playback) {
        playback.prepare(volume)
        onDispose { playback.release() }
    }
    SideEffect { playback.setVolume(volume) }
}

private class ClockMusicPlayback(
    private val context: Context,
    private val source: MusicSource,
    private val localUri: Uri?,
) {
    private val audioManager = requireNotNull(context.getSystemService(AudioManager::class.java))
    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private var mediaPlayer: MediaPlayer? = null
    private var volume = 100
    private var prepared = false
    private var focusRequested = false
    private var receiverRegistered = false

    private val interruptionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            release()
        }
    }
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(audioAttributes)
        .setAcceptsDelayedFocusGain(true)
        .setWillPauseWhenDucked(true)
        .setOnAudioFocusChangeListener(::onFocusChange, Handler(Looper.getMainLooper()))
        .build()

    fun prepare(volume: Int) {
        this.volume = volume
        try {
            val player = MediaPlayer()
            mediaPlayer = player
            player.setAudioAttributes(audioAttributes)
            player.setOnPreparedListener { prepared ->
                if (mediaPlayer === prepared) onPrepared(prepared)
            }
            player.setOnErrorListener { failedPlayer, what, extra ->
                if (mediaPlayer === failedPlayer) reportError("MediaPlayer error $what/$extra")
                true
            }
            when (source) {
                MusicSource.Stillwater -> setResource(player, R.raw.stillwater_keys)
                MusicSource.Evening -> setResource(player, R.raw.evening_strings)
                MusicSource.Rain -> setResource(player, R.raw.gentle_rain)
                MusicSource.Local -> player.setDataSource(context, requireNotNull(localUri))
                MusicSource.Off -> return
            }
            ContextCompat.registerReceiver(
                context,
                interruptionReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY).apply { addAction(Intent.ACTION_SCREEN_OFF) },
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
            player.prepareAsync()
        } catch (error: IOException) {
            reportError("Unable to open music", error)
        } catch (error: RuntimeException) {
            reportError("Unable to prepare music", error)
        }
    }

    fun setVolume(volume: Int) {
        if (this.volume == volume) return
        this.volume = volume
        val player = mediaPlayer ?: return
        if (prepared) {
            try {
                applyVolume(player)
            } catch (error: IllegalStateException) {
                reportError("Unable to change music volume", error)
            }
        }
    }

    fun release() {
        val player = mediaPlayer
        mediaPlayer = null
        prepared = false
        player?.release()
        if (focusRequested) {
            focusRequested = false
            audioManager.abandonAudioFocusRequest(focusRequest)
        }
        if (receiverRegistered) {
            receiverRegistered = false
            context.unregisterReceiver(interruptionReceiver)
        }
    }

    private fun setResource(player: MediaPlayer, resource: Int) {
        requireNotNull(context.resources.openRawResourceFd(resource)).use { audio ->
            player.setDataSource(audio.fileDescriptor, audio.startOffset, audio.length)
        }
    }

    private fun applyVolume(player: MediaPlayer) {
        val gain = volume / 100f
        player.setVolume(gain, gain)
    }

    private fun onPrepared(player: MediaPlayer) {
        try {
            prepared = true
            applyVolume(player)
            player.isLooping = true
            val result = audioManager.requestAudioFocus(focusRequest)
            focusRequested = result != AudioManager.AUDIOFOCUS_REQUEST_FAILED
            when (result) {
                AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> player.start()
                AudioManager.AUDIOFOCUS_REQUEST_FAILED -> release()
            }
        } catch (error: RuntimeException) {
            reportError("Unable to start music", error)
        }
    }

    private fun onFocusChange(change: Int) {
        val player = mediaPlayer ?: return
        try {
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> player.start()
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> if (player.isPlaying) player.pause()
                AudioManager.AUDIOFOCUS_LOSS -> release()
            }
        } catch (error: IllegalStateException) {
            reportError("Unable to change playback", error)
        }
    }

    private fun reportError(message: String, error: Throwable? = null) {
        Log.w("StillClockMusic", message, error)
        release()
        val feedback = if (source == MusicSource.Local) {
            "Couldn’t play this audio file. Choose another in Clock settings."
        } else {
            "Couldn’t play the selected track."
        }
        Toast.makeText(context, feedback, Toast.LENGTH_SHORT).show()
    }
}