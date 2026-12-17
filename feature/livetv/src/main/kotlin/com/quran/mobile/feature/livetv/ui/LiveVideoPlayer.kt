package com.quran.mobile.feature.livetv.ui

import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.quran.mobile.feature.livetv.LiveTvActivity
import com.quran.mobile.feature.livetv.R
import com.quran.mobile.feature.livetv.data.LiveStreamSource
import com.quran.mobile.feature.livetv.player.LivePlayerController
import com.quran.mobile.feature.livetv.player.LivePlayerState
import com.quran.mobile.feature.livetv.ui.common.LiveIcons
import kotlinx.coroutines.delay

/**
 * The live video surface with its overlays: «زنده» badge, logo watermark
 * and a control bar (play/pause, volume, quality, Persian subtitles, picture in picture,
 * fullscreen). Live TV has no seek bar. The bar fades out after [CONTROLS_TIMEOUT_MS] untouched
 * while the video plays, and a tap on the picture brings it back; it stays while the video is
 * paused, loading or failed, while the quality menu is open and while a screen reader is on.
 * In picture in picture only the video shows.
 *
 * The volume button opens a slider for the phone's media volume beside it, and a long press
 * mutes. When the side buttons move the volume while the bar is hidden, a level shows for
 * [LEVEL_TIMEOUT_MS].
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
  val volume = rememberMediaVolume()
  var volumeOpen by remember { mutableStateOf(false) }
  var showLevel by remember { mutableStateOf(false) }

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

  // the slider folds away with the bar
  LaunchedEffect(controlsVisible) { if (!controlsVisible) volumeOpen = false }
  // the side buttons moved the volume: raising it ends a mute, and the level shows a moment
  LaunchedEffect(volume?.changes) {
    val volume = volume ?: return@LaunchedEffect
    if (volume.changes == 0) return@LaunchedEffect
    if (isMuted && volume.level > 0f) controller.toggleMute()
    if (!controlsVisible) {
      showLevel = true
      delay(LEVEL_TIMEOUT_MS)
    }
    showLevel = false
  }
  val heardLevel = if (isMuted) 0f else volume?.level ?: 1f
  // while this player is on screen its own level answers the side buttons
  val liveActivity = LocalActivity.current as? LiveTvActivity
  DisposableEffect(liveActivity, volume != null) {
    val owner = liveActivity?.takeIf { volume != null }
    owner?.let { it.volumeLevelShown++ }
    onDispose { owner?.let { it.volumeLevelShown-- } }
  }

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

    AnimatedVisibility(
      visible = showLevel && !controlsVisible,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier
        .align(Alignment.CenterEnd)
        .padding(16.dp)
    ) {
      VolumeLevel(heardLevel)
    }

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
        if (volume == null) {
          ControlButton(
            icon = if (isMuted) LiveIcons.VolumeOff else LiveIcons.Volume,
            label = stringResource(if (isMuted) R.string.livetv_unmute else R.string.livetv_mute),
            onClick = { touched(); controller.toggleMute() }
          )
        } else {
          VolumeControl(
            level = heardLevel,
            open = volumeOpen,
            muted = isMuted,
            onToggle = { touched(); volumeOpen = !volumeOpen },
            onToggleMute = { touched(); controller.toggleMute() },
            onLevel = {
              touched()
              if (isMuted && it > 0f) controller.toggleMute()
              volume.set(it)
            }
          )
        }
        // empty room between the left and right buttons; the open slider grows into it
        Spacer(modifier = Modifier.weight(1f))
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

/** How long the level shows after the side buttons change the volume. */
private const val LEVEL_TIMEOUT_MS = 2_000L

private fun volumeIcon(level: Float) = when {
  level <= 0f -> LiveIcons.VolumeOff
  level < 0.4f -> LiveIcons.VolumeLow
  else -> LiveIcons.Volume
}

/** The volume icon (tap opens the slider, a long press mutes) and the slider beside it. */
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VolumeControl(
  level: Float,
  open: Boolean,
  muted: Boolean,
  onToggle: () -> Unit,
  onToggleMute: () -> Unit,
  onLevel: (Float) -> Unit
) {
  val palette = LocalTasnimPalette.current
  val label = stringResource(R.string.livetv_volume)
  val muteLabel = stringResource(if (muted) R.string.livetv_unmute else R.string.livetv_mute)
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .clip(RoundedCornerShape(22.dp))
      .background(if (open) Color.White.copy(alpha = 0.12f) else Color.Transparent)
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(44.dp)
        .combinedClickable(
          role = Role.Button,
          onClickLabel = label,
          onLongClickLabel = muteLabel,
          onLongClick = onToggleMute,
          onClick = onToggle
        )
    ) {
      Icon(
        imageVector = volumeIcon(level),
        contentDescription = label,
        tint = palette.onPrimary,
        modifier = Modifier.size(22.dp)
      )
    }
    AnimatedVisibility(visible = open, enter = expandHorizontally(), exit = shrinkHorizontally()) {
      // a thin gold line and a small white dot, not Material's thick pill
      val sliderState = remember { SliderState(value = level) }
      SideEffect { sliderState.value = level }
      Slider(
        state = sliderState,
        onValueChange = onLevel,
        thumb = {
          Box(
            Modifier
              .size(14.dp)
              .clip(CircleShape)
              .background(Color.White)
          )
        },
        track = { state ->
          Box(
            Modifier
              .fillMaxWidth()
              .height(4.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(Color.White.copy(alpha = 0.3f))
          ) {
            Box(
              Modifier
                .fillMaxWidth(state.value.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(palette.gold)
            )
          }
        },
        modifier = Modifier
          .width(120.dp)
          .padding(end = 12.dp)
      )
    }
  }
}

/** A small upright level over the video, for the side buttons. */
@Composable
private fun VolumeLevel(level: Float) {
  val palette = LocalTasnimPalette.current
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .clip(RoundedCornerShape(18.dp))
      .background(Color.Black.copy(alpha = 0.6f))
      .padding(horizontal = 15.dp, vertical = 10.dp)
  ) {
    Box(
      contentAlignment = Alignment.BottomCenter,
      modifier = Modifier
        .width(5.dp)
        .height(80.dp)
        .clip(RoundedCornerShape(3.dp))
        .background(Color.White.copy(alpha = 0.3f))
    ) {
      Box(
        Modifier
          .fillMaxWidth()
          .fillMaxHeight(level.coerceIn(0f, 1f))
          .background(palette.gold)
      )
    }
    Spacer(Modifier.height(8.dp))
    Icon(
      imageVector = volumeIcon(level),
      contentDescription = null,
      tint = palette.onPrimary,
      modifier = Modifier.size(18.dp)
    )
  }
}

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
