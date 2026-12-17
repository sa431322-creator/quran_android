package com.quran.mobile.feature.livetv.ui

import com.quran.mobile.feature.ads.AdBanner
import com.quran.mobile.feature.ads.AdSlot
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.Rational
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.quran.labs.androidquran.common.ui.core.LocalTasnimPalette
import com.quran.labs.androidquran.common.ui.core.TasnimPaletteProvider
import com.quran.labs.androidquran.common.ui.core.Vazirmatn
import com.quran.mobile.feature.livetv.R
import com.quran.mobile.feature.livetv.data.LiveChannel
import com.quran.mobile.feature.livetv.data.LiveStreamSource
import com.quran.mobile.feature.livetv.ui.common.LiveHeader
import com.quran.mobile.feature.livetv.ui.common.LiveIcons
import com.quran.mobile.feature.livetv.ui.common.ScheduleSection
import com.quran.mobile.feature.livetv.ui.common.rememberOnAirIndex
import com.quran.mobile.feature.livetv.ui.common.SegmentedSwitch

/** The «پخش زندهٔ تصویری» screen from the design canvas (LiveVideo.dc.html). */
@Composable
fun LiveTvScreen(
  channels: List<LiveChannel>,
  onBack: () -> Unit,
  onOpenAudio: () -> Unit,
  initialChannelId: String? = null
) {
  var isFullscreen by rememberSaveable { mutableStateOf(false) }
  // opens on the requested channel (Makkah / Madinah from the start screen), else on our own
  var selectedId by rememberSaveable {
    mutableStateOf(channels.firstOrNull { it.id == initialChannelId }?.id ?: channels.first().id)
  }
  val channel = channels.firstOrNull { it.id == selectedId } ?: channels.first()
  val context = LocalContext.current
  val onAir = rememberOnAirIndex(channel.schedule)
  // the title follows the program the schedule marks as on air
  val programTitle = channel.schedule.getOrNull(onAir)?.title ?: channel.name

  val inPip = rememberInPictureInPicture()
  // in picture in picture the window holds only the video
  val videoOnly = isFullscreen || inPip
  val activity = LocalActivity.current

  FullscreenEffect(isFullscreen)
  BackHandler(enabled = isFullscreen) { isFullscreen = false }

  // the screen's copy is Persian, so lay it out right to left regardless of device locale
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    TasnimPaletteProvider {
      val palette = LocalTasnimPalette.current
      Column(
        modifier = Modifier
          .fillMaxSize()
          .background(if (videoOnly) Color.Black else palette.background)
          .then(
            if (videoOnly) {
              Modifier
            } else {
              Modifier.windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
            }
          )
      ) {
        if (!videoOnly) {
          LiveHeader(onBack = onBack) {
            SegmentedSwitch(
              options = listOf(
                stringResource(R.string.livetv_mode_video),
                stringResource(R.string.livetv_mode_audio)
              ),
              selectedIndex = 0,
              onSelect = { if (it == 1) onOpenAudio() }
            )
          }
        }

        val playerModifier = if (videoOnly) {
          Modifier.fillMaxSize()
        } else {
          Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
        }
        val source = channel.source
        // kept at the same place in the tree so entering fullscreen keeps the same player
        if (source is LiveStreamSource.YouTube) {
          YouTubeLivePlayer(source = source, modifier = playerModifier)
        } else {
          LiveVideoPlayer(
            source = source,
            isFullscreen = isFullscreen,
            onToggleFullscreen = { isFullscreen = !isFullscreen },
            onSubtitlesUnavailable = {
              Toast.makeText(context, R.string.livetv_subtitles_unavailable, Toast.LENGTH_SHORT).show()
            },
            modifier = playerModifier,
            inPictureInPicture = inPip,
            onEnterPictureInPicture = activity
              ?.takeIf { supportsPictureInPicture(it) }
              ?.let { { enterPictureInPicture(it) } }
          )
        }

        if (!videoOnly) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f)
              .verticalScroll(rememberScrollState())
              .padding(bottom = 16.dp)
          ) {
            // ad slot: under the player, away from its controls; never shown in fullscreen
            AdBanner(
              slot = AdSlot.LIVE_TV,
              modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)
            )
            if (channels.size > 1) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(start = 20.dp, end = 20.dp, top = 14.dp),
                contentAlignment = Alignment.Center
              ) {
                SegmentedSwitch(
                  options = channels.map { it.name },
                  selectedIndex = channels.indexOf(channel),
                  onSelect = { selectedId = channels[it].id }
                )
              }
            }
            ProgramInfo(
              title = programTitle,
              onShare = { shareProgram(context, channel, programTitle) },
              // youtube's player cannot carry our control bar, so its fullscreen button is here;
              // back leaves fullscreen
              onFullscreen = if (source is LiveStreamSource.YouTube) {
                { isFullscreen = true }
              } else {
                null
              }
            )
            // only our own channel has a schedule
            if (channel.schedule.isNotEmpty()) {
              ScheduleSection(channel.schedule, onAir)
            }
          }
        }
      }
    }
  }
}

/** Landscape with hidden system bars while fullscreen; back to normal otherwise. */
@Composable
private fun FullscreenEffect(isFullscreen: Boolean) {
  val activity = LocalActivity.current ?: return
  DisposableEffect(activity, isFullscreen) {
    val window = activity.window
    val insetsController = WindowCompat.getInsetsController(window, window.decorView)
    if (isFullscreen) {
      activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
      insetsController.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      insetsController.hide(WindowInsetsCompat.Type.systemBars())
    } else {
      activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
      insetsController.show(WindowInsetsCompat.Type.systemBars())
    }
    onDispose { }
  }
}

/** Whether the activity is in picture in picture now; it follows the window as it changes. */
@Composable
private fun rememberInPictureInPicture(): Boolean {
  val activity = LocalActivity.current as? ComponentActivity
  var inPip by remember(activity) {
    mutableStateOf(Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity?.isInPictureInPictureMode == true)
  }
  DisposableEffect(activity) {
    val listener = Consumer<PictureInPictureModeChangedInfo> {
      inPip = it.isInPictureInPictureMode
    }
    activity?.addOnPictureInPictureModeChangedListener(listener)
    onDispose { activity?.removeOnPictureInPictureModeChangedListener(listener) }
  }
  return inPip
}

private fun supportsPictureInPicture(activity: Activity): Boolean =
  Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
    activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

/** A small 16:9 window over other apps; the broadcast keeps playing in it. */
private fun enterPictureInPicture(activity: Activity) {
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
  val params = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
  runCatching { activity.enterPictureInPictureMode(params) }
}

private fun shareProgram(context: android.content.Context, channel: LiveChannel, program: String) {
  val text = context.getString(R.string.livetv_share_text, channel.name, program)
  val send = Intent(Intent.ACTION_SEND)
    .setType("text/plain")
    .putExtra(Intent.EXTRA_TEXT, text)
  context.startActivity(Intent.createChooser(send, context.getString(R.string.livetv_share)))
}

@Composable
private fun ProgramInfo(title: String, onShare: () -> Unit, onFullscreen: (() -> Unit)?) {
  val palette = LocalTasnimPalette.current
  Row(
    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Text(
      text = title,
      color = palette.ink,
      fontFamily = Vazirmatn,
      fontSize = 18.sp,
      fontWeight = FontWeight.SemiBold,
      lineHeight = 28.sp,
      modifier = Modifier.weight(1f)
    )
    if (onFullscreen != null) {
      OutlinedIconButton(
        onClick = onFullscreen,
        border = BorderStroke(1.dp, palette.outline),
        modifier = Modifier.size(44.dp)
      ) {
        Icon(
          imageVector = LiveIcons.Fullscreen,
          contentDescription = stringResource(R.string.livetv_fullscreen),
          tint = palette.ink,
          modifier = Modifier.size(20.dp)
        )
      }
    }
    OutlinedIconButton(
      onClick = onShare,
      border = BorderStroke(1.dp, palette.outline),
      modifier = Modifier.size(44.dp)
    ) {
      Icon(
        imageVector = LiveIcons.Share,
        contentDescription = stringResource(R.string.livetv_share),
        tint = palette.ink,
        modifier = Modifier.size(20.dp)
      )
    }
  }
}
