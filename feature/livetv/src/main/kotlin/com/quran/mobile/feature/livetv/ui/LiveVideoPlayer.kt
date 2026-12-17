package com.quran.mobile.feature.livetv.ui

import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.quran.labs.androidquran.common.ui.core.LocalTasnimPalette
import com.quran.labs.androidquran.common.ui.core.Vazirmatn
import com.quran.mobile.feature.livetv.R
import com.quran.mobile.feature.livetv.data.LiveStreamSource
import com.quran.mobile.feature.livetv.player.LivePlayerController
import com.quran.mobile.feature.livetv.player.LivePlayerState
import com.quran.mobile.feature.livetv.ui.common.LiveIcons
import kotlinx.coroutines.delay

/**
 * The live video surface with its overlays: «زنده» badge, logo watermark
 * and a control bar (play/pause, mute, quality, Persian subtitles, picture in picture,
 * fullscreen). Live TV has no seek bar. The bar fades out after [CONTROLS_TIMEOUT_MS] untouched
 * while the video plays, and a tap on the picture brings it back; it stays while the video is
 * paused, loading or failed, while the quality menu is open and while a screen reader is on.
 * In picture in picture only the video shows.
 *
 * The player exists only while the screen is started (see [LivePlayerSurface]).
 */
@Composable
fun LiveVideoPlayer(
  source: LiveStreamSource,
  isFullscreen: Boolean,
  onToggleFullscreen: () -> Unit,
  onSubtitlesUnavailable: () -> Unit,
  modifier: Modifier = Modifier,
  inPictureInPicture: Boolean = false,
  /** null where the device has no picture in picture */
  onEnterPictureInPicture: (() -> Unit)? = null
) {
  val context = LocalContext.current
  val palette = LocalTasnimPalette.current
  val controller = remember(source) { LivePlayerController(context, source) }
  val state by controller.state.collectAsState()
  val isMuted by controller.isMuted.collectAsState()
  val subtitlesEnabled by controller.subtitlesEnabled.collectAsState()
  val hasSubtitles by controller.hasSubtitles.collectAsState()
  val qualities by controller.qualities.collectAsState()
  val quality by controller.quality.collectAsState()

  var controlsVisible by remember { mutableStateOf(true) }
  // bumped by every touch, so the countdown starts again
  var touches by remember { mutableIntStateOf(0) }
  var qualityMenuOpen by remember { mutableStateOf(false) }
  val screenReader = remember(context) {
    (context.getSystemService(AccessibilityManager::class.java))?.isTouchExplorationEnabled == true
  }
  val holdControls = state != LivePlayerState.Playing || qualityMenuOpen || screenReader
  LaunchedEffect(controlsVisible, touches, holdControls) {
    if (holdControls) {
      controlsVisible = true
    } else if (controlsVisible) {
      delay(CONTROLS_TIMEOUT_MS)
      controlsVisible = false
    }
  }
  val touched = { touches++ }

  Box(
    modifier = modifier
      .background(palette.videoBackground)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        enabled = !inPictureInPicture
      ) {
        controlsVisible = !controlsVisible
        touched()
      }
  ) {
    LivePlayerSurface(controller = controller, modifier = Modifier.fillMaxSize())

    when (state) {
      LivePlayerState.Buffering -> CircularProgressIndicator(
        color = palette.onVideo,
        modifier = Modifier.align(Alignment.Center)
      )
      is LivePlayerState.Error -> Column(
        modifier = Modifier.align(Alignment.Center),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Text(
          text = stringResource(R.string.livetv_error),
          color = palette.onVideo,
          fontFamily = Vazirmatn
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = controller::retry) {
          Text(
            text = stringResource(R.string.livetv_retry),
            color = palette.onVideo,
            fontFamily = Vazirmatn
          )
        }
      }
      LivePlayerState.Playing, LivePlayerState.Paused -> Unit
    }

    if (inPictureInPicture) return@Box

    // the watermark sits on the left of the rtl screen, as on the design
    Image(
      painter = painterResource(R.drawable.livetv_logo),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .align(Alignment.TopEnd)
        .padding(12.dp)
        .size(34.dp)
        .clip(CircleShape)
        .alpha(0.85f)
    )

    LiveBadge(
      modifier = Modifier
        .align(Alignment.TopStart)
        .padding(12.dp),
      pulsing = state == LivePlayerState.Playing
    )

    AnimatedVisibility(
      visible = controlsVisible,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.BottomCenter)
    ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        // keeps the controls readable over bright video
        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
        .padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 4.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        val paused = state == LivePlayerState.Paused
        ControlButton(
          icon = if (paused) LiveIcons.Play else LiveIcons.Pause,
          label = stringResource(if (paused) R.string.livetv_play else R.string.livetv_pause),
          onClick = { touched(); controller.togglePlayPause() },
          enabled = state !is LivePlayerState.Error
        )
        ControlButton(
          icon = if (isMuted) LiveIcons.VolumeOff else LiveIcons.Volume,
          label = stringResource(if (isMuted) R.string.livetv_unmute else R.string.livetv_mute),
          onClick = { touched(); controller.toggleMute() }
        )
        Text(
          text = stringResource(R.string.livetv_title),
          color = palette.onVideo,
          fontFamily = Vazirmatn,
          fontSize = 12.sp,
          modifier = Modifier.weight(1f)
        )
        // only a stream with more than one picture size has something to choose
        if (qualities.size > 1) {
          Box {
            TextButton(onClick = { touched(); qualityMenuOpen = true }) {
              Text(
                text = qualityLabel(quality),
                color = palette.onVideo,
                fontFamily = Vazirmatn,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
              )
            }
            DropdownMenu(expanded = qualityMenuOpen, onDismissRequest = { qualityMenuOpen = false }) {
              (listOf<Int?>(null) + qualities).forEach { height ->
                DropdownMenuItem(
                  text = {
                    Text(
                      text = qualityLabel(height),
                      fontFamily = Vazirmatn,
                      fontWeight = if (height == quality) FontWeight.Bold else FontWeight.Normal
                    )
                  },
                  onClick = {
                    controller.setQuality(height)
                    qualityMenuOpen = false
                    touched()
                  }
                )
              }
            }
          }
        }
        val subtitlesState = stringResource(
          if (subtitlesEnabled) R.string.livetv_state_on else R.string.livetv_state_off
        )
        ControlButton(
          icon = LiveIcons.Subtitles,
          label = stringResource(R.string.livetv_subtitles),
          onClick = {
            touched()
            // a stream without subtitle tracks would make the toggle look broken
            if (!subtitlesEnabled && !hasSubtitles) onSubtitlesUnavailable()
            controller.toggleSubtitles()
          },
          dimmed = !subtitlesEnabled,
          modifier = Modifier.semantics { stateDescription = subtitlesState }
        )
        if (onEnterPictureInPicture != null) {
          ControlButton(
            icon = LiveIcons.PictureInPicture,
            label = stringResource(R.string.livetv_picture_in_picture),
            onClick = onEnterPictureInPicture,
            enabled = state !is LivePlayerState.Error
          )
        }
        ControlButton(
          icon = if (isFullscreen) LiveIcons.FullscreenExit else LiveIcons.Fullscreen,
          label = stringResource(
            if (isFullscreen) R.string.livetv_exit_fullscreen else R.string.livetv_fullscreen
          ),
          onClick = { touched(); onToggleFullscreen() }
        )
      }
    }
    }
  }
}

/** How long the control bar stays after the last touch while the video plays. */
private const val CONTROLS_TIMEOUT_MS = 3_000L

@Composable
private fun qualityLabel(height: Int?): String =
  if (height == null) {
    stringResource(R.string.livetv_quality_auto)
  } else {
    stringResource(R.string.livetv_quality_height, persianDigits(height))
  }

private fun persianDigits(number: Int): String =
  number.toString().map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")

/**
 * Only the video picture of [controller]'s player, shared by the phone and TV screens.
 * The player is built on ON_START and released on ON_STOP and when this leaves the screen;
 * the screen is kept awake only while video is actually playing. The picture never takes
 * focus, so a TV remote stays on the screen's own controls.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun LivePlayerSurface(controller: LivePlayerController, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val playerView = remember {
    PlayerView(context).apply {
      // live tv has no seek bar, fast-forward or rewind; the controls are drawn in compose
      useController = false
      resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
      setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
      isFocusable = false
      descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
    }
  }
  val state by controller.state.collectAsState()

  DisposableEffect(lifecycleOwner, controller) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> playerView.player = controller.initialize()
        Lifecycle.Event.ON_STOP -> {
          playerView.player = null
          controller.release()
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      playerView.player = null
      controller.release()
    }
  }

  AndroidView(
    factory = { playerView },
    update = { it.keepScreenOn = state == LivePlayerState.Playing },
    modifier = modifier
  )
}

@Composable
private fun ControlButton(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  dimmed: Boolean = false
) {
  val tint = LocalTasnimPalette.current.onPrimary
  IconButton(onClick = onClick, enabled = enabled, modifier = modifier.size(44.dp)) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = tint.copy(alpha = if (dimmed || !enabled) 0.55f else 1f),
      modifier = Modifier.size(22.dp)
    )
  }
}
