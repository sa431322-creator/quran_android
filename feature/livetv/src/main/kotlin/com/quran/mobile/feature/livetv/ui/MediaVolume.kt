package com.quran.mobile.feature.livetv.ui

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * The phone's media volume (the one its side buttons change), read and set as 0..1.
 * [changes] counts every change that did not come from [set], so the screen can show
 * the level when the side buttons move it.
 */
@Stable
class MediaVolume internal constructor(private val audioManager: AudioManager) {
  private val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

  var level by mutableFloatStateOf(read())
    private set

  var changes by mutableIntStateOf(0)
    private set

  /** Sets the media volume without the system's own volume panel. */
  fun set(value: Float) {
    val steps = (value.coerceIn(0f, 1f) * max).let { Math.round(it) }
    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, steps, 0)
    level = value.coerceIn(0f, 1f)
  }

  internal fun refresh() {
    val now = read()
    // set() already holds the slider's own value; only an outside change counts
    if (Math.round(now * max) != Math.round(level * max)) {
      level = now
      changes++
    }
  }

  private fun read(): Float = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
}

/** The media volume, kept in step with the system while this is on screen. */
@Composable
fun rememberMediaVolume(): MediaVolume? {
  val context = LocalContext.current
  val volume = remember(context) {
    (context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.let(::MediaVolume)
  } ?: return null
  DisposableEffect(context, volume) {
    // volume changes are written to the system settings, so watching them catches the side
    // buttons, the system panel and other apps alike
    val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
      override fun onChange(selfChange: Boolean) = volume.refresh()
    }
    context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
    onDispose { context.contentResolver.unregisterContentObserver(observer) }
  }
  return volume
}
