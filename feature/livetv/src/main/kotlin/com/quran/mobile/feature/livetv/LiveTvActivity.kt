package com.quran.mobile.feature.livetv

import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.view.KeyEvent
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.quran.labs.androidquran.common.ui.core.QuranTheme
import com.quran.labs.androidquran.common.ui.core.isTv
import com.quran.mobile.feature.livetv.ui.tv.LiveTvTvScreen
import com.quran.mobile.di.QuranApplicationComponentProvider
import com.quran.mobile.feature.livetv.data.ConfiguredLiveChannelRepository
import com.quran.mobile.feature.livetv.data.LiveAvailability
import com.quran.mobile.feature.livetv.data.LiveChannelRepository
import com.quran.mobile.feature.livetv.di.LiveTvComponentInterface
import com.quran.mobile.feature.livetv.radio.RadioActivity
import com.quran.mobile.feature.livetv.ui.LiveTvScreen
import com.quran.mobile.feature.livetv.ui.UnavailableScreen
import androidx.compose.runtime.CompositionLocalProvider
import com.quran.mobile.feature.ads.AdProvider
import com.quran.mobile.feature.ads.LocalAdProvider
import dev.zacsweers.metro.Inject

class LiveTvActivity : AppCompatActivity() {

  companion object {
    /**
     * Opens on this channel (one of the repository's ids) instead of our own; an id that is not
     * in the list (no link in the panel) falls back to the usual first channel.
     */
    const val EXTRA_CHANNEL_ID = "channel_id"
    const val CHANNEL_MAKKAH = ConfiguredLiveChannelRepository.QURAN_ID
    const val CHANNEL_MADINAH = ConfiguredLiveChannelRepository.SUNNAH_ID
  }

  @Inject
  lateinit var liveChannelRepository: LiveChannelRepository

  @Inject
  lateinit var liveAvailability: LiveAvailability

  @Inject
  lateinit var adProvider: AdProvider

  /**
   * How many of our own players with a volume level are on screen; while one is, the side
   * buttons go to it instead of the system's panel (a YouTube channel has none).
   */
  internal var volumeLevelShown = 0

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    val injector = (application as? QuranApplicationComponentProvider)
      ?.provideQuranApplicationComponent() as? LiveTvComponentInterface
    injector?.liveTvComponentFactory()?.generate()?.inject(this)

    val channels = liveChannelRepository.channels()

    enableEdgeToEdge()

    if (!liveAvailability.isLiveAvailable() || channels.isEmpty()) {
      setContent {
        QuranTheme {
          UnavailableScreen(
            message = getString(R.string.livetv_unavailable_video),
            onBack = onBackPressedDispatcher::onBackPressed
          )
        }
      }
      return
    }

    val initialChannelId = intent.getStringExtra(EXTRA_CHANNEL_ID)
    val openAudio = {
      // the switch swaps screens rather than stacking them
      startActivity(Intent(this, RadioActivity::class.java).putExtra(RadioActivity.EXTRA_PLAY, true))
      finish()
    }
    setContent {
      QuranTheme {
        if (isTv()) {
          // full screen and driven by the remote (docs/tv/PLAN.md, phase 1); no ads on TV
          LiveTvTvScreen(
            channels = channels,
            onOpenAudio = openAudio,
            initialChannelId = initialChannelId
          )
        } else {
          CompositionLocalProvider(LocalAdProvider provides adProvider) {
            LiveTvScreen(
              channels = channels,
              onBack = onBackPressedDispatcher::onBackPressed,
              onOpenAudio = openAudio,
              initialChannelId = initialChannelId
            )
          }
        }
      }
    }
  }

  /**
   * On the phone the side buttons change the media volume quietly, and the player shows the
   * level on the video instead of the system's panel over it.
   */
  override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    val up = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
    val down = event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
    val audioManager = getSystemService(AudioManager::class.java)
    if (volumeLevelShown > 0 && (up || down) && audioManager != null && !isInPictureInPictureMode) {
      if (event.action == KeyEvent.ACTION_DOWN) {
        audioManager.adjustStreamVolume(
          AudioManager.STREAM_MUSIC,
          if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
          0
        )
      }
      return true
    }
    return super.dispatchKeyEvent(event)
  }
}
