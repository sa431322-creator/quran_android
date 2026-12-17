package com.quran.labs.androidquran.feature.share

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.lifecycle.lifecycleScope
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.QuranApplication
import com.quran.labs.androidquran.R
import com.quran.labs.androidquran.common.audio.model.QariItem
import com.quran.labs.androidquran.common.audio.repository.CurrentQariManager
import com.quran.labs.androidquran.common.ui.core.QuranIcons
import com.quran.labs.androidquran.common.ui.core.QuranTheme
import com.quran.labs.androidquran.util.AudioUtils
import com.quran.labs.androidquran.util.QuranUtils
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import timber.log.Timber
import java.io.File

/**
 * Tasnim: makes a shareable card of the selected ayahs, with a Quranic frame, one of five
 * backgrounds, the sura / ayah / page / juz, and optionally the Persian tafsir or a translation.
 * The card is shared as an image, or as a video (or audio) with the chosen qari's recitation.
 * See `docs/share-feature-plan.md`.
 */
class ShareComposerActivity : ComponentActivity() {

  @Inject lateinit var loader: ShareContentLoader
  @Inject lateinit var clipBuilder: RecitationClipBuilder
  @Inject lateinit var audioUtils: AudioUtils
  @Inject lateinit var currentQariManager: CurrentQariManager
  @Inject lateinit var shareAnalytics: ShareAnalytics
  @Inject lateinit var backgroundsRepository: ShareBackgroundsRepository

  private lateinit var renderer: ShareCardRenderer
  private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

  // screen state
  private var options by mutableStateOf(ShareCardOptions())
  /** the card's text under the ayah is always Tasnim's Persian tafsir */
  private val sources: List<TafsirSource> = listOf(TafsirSource.Persian)
  private var mode by mutableStateOf(ShareMode.IMAGE)
  private var wholePage by mutableStateOf(false)
  private var content by mutableStateOf<ShareCardContent?>(null)
  private var missingText by mutableStateOf(false)
  private var preview by mutableStateOf<Bitmap?>(null)
  private var qaris by mutableStateOf<List<QariItem>>(emptyList())
  private var qari by mutableStateOf<QariItem?>(null)
  private var progress by mutableStateOf<ExportProgress?>(null)
  private var errorMessage by mutableStateOf<String?>(null)
  /** bumped when the control panel's backgrounds change, so the picker redraws its swatches */
  private var backgroundsVersion by mutableStateOf(0)
  private var remoteBackgrounds: List<RemoteShareBackground> = emptyList()
  /** the video qualities this phone's encoder can make; 1440 appears once it is checked */
  private var videoQualities by mutableStateOf(listOf(ShareVideoQuality.STANDARD, ShareVideoQuality.HIGH))

  private var exportJob: Job? = null
  private var loadJob: Job? = null

  private var start by mutableStateOf(SuraAyah(1, 1))
  /** the last ayah of the card, moved by the + and − buttons */
  private var end by mutableStateOf(SuraAyah(1, 1))

  /** What the composer makes; each shows only the settings it uses. */
  private enum class ShareMode { IMAGE, VIDEO, AUDIO }

  private sealed interface ExportProgress {
    data class Preparing(val done: Int, val total: Int) : ExportProgress
    data class Rendering(val percent: Int) : ExportProgress
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    (application as QuranApplication).applicationComponent.inject(this)
    renderer = ShareCardRenderer(this)

    start = SuraAyah(intent.getIntExtra(EXTRA_START_SURA, 1), intent.getIntExtra(EXTRA_START_AYAH, 1))
    end = SuraAyah(intent.getIntExtra(EXTRA_END_SURA, start.sura), intent.getIntExtra(EXTRA_END_AYAH, start.ayah))
    val audioFirst = intent.getBooleanExtra(EXTRA_AUDIO, false)
    remoteBackgrounds = backgroundsRepository.cached()
    ShareBackgrounds.setRemote(remoteBackgrounds)
    options = loadOptions().copy(tafsirKey = TafsirSource.Persian.key)
    wholePage = prefs.getBoolean(KEY_WHOLE_PAGE, false)
    // the ayah menu's recitation entry opens on video; otherwise the last mode used
    mode = if (audioFirst) {
      ShareMode.VIDEO
    } else {
      ShareMode.entries.getOrNull(prefs.getInt(KEY_MODE, 0)) ?: ShareMode.IMAGE
    }
    reloadContent()
    lifecycleScope.launch {
      val fresh = backgroundsRepository.refresh()
      // an export renders by background index: let it finish on the list it started with
      while (exportJob?.isActive == true) exportJob?.join()
      applyRemoteBackgrounds(fresh)
    }
    lifecycleScope.launch { videoQualities = withContext(Dispatchers.Default) { ShareVideoSupport.supported() } }
    lifecycleScope.launch(Dispatchers.IO) {
      clipBuilder.trimCache()
      val list = audioUtils.getQariList(this@ShareComposerActivity)
      val currentId = currentQariManager.currentQariId()
      withContext(Dispatchers.Main) {
        qaris = list
        qari = list.firstOrNull { it.id == currentId } ?: list.firstOrNull()
      }
    }

    enableEdgeToEdge()
    setContent {
      QuranTheme {
        ComposerScreen()
      }
    }
  }


  /** New panel backgrounds from the server; the chosen one stays chosen if it is still there. */
  private fun applyRemoteBackgrounds(fresh: List<RemoteShareBackground>) {
    if (fresh == remoteBackgrounds) return
    remoteBackgrounds = fresh
    val chosenId = ShareBackgrounds.remoteId(options.background)
    ShareBackgrounds.setRemote(fresh)
    val index = when {
      chosenId != null -> ShareBackgrounds.indexOfRemote(chosenId) ?: 0
      else -> options.background
    }
    backgroundsVersion++
    // the preview redraws when the index moves (the chosen panel background moved or was deleted)
    updateOptions(options.copy(background = index))
  }

  private fun range(): Pair<SuraAyah, SuraAyah> =
    if (wholePage) loader.pageRange(start) else start to end

  private fun reloadContent() {
    // quick taps on + and − start loads one after another: only the newest may land
    loadJob?.cancel()
    loadJob = lifecycleScope.launch {
      val (from, to) = range()
      val loaded = loader.load(from, to, sources, options.tafsirKey.takeIf { options.showTafsir })
      missingText = loaded == null
      content = loaded
    }
  }

  private fun updateOptions(updated: ShareCardOptions) {
    val reload = updated.showTafsir != options.showTafsir || updated.tafsirKey != options.tafsirKey
    options = updated
    saveOptions(updated)
    if (reload) reloadContent()
  }

  private fun changeMode(newMode: ShareMode) {
    mode = newMode
    prefs.edit { putInt(KEY_MODE, newMode.ordinal) }
  }

  @Composable
  private fun ComposerScreen() {
    val currentContent = content
    LaunchedEffect(currentContent, options) {
      if (currentContent != null) {
        preview = withContext(Dispatchers.Default) {
          renderer.render(currentContent, options, scale = PREVIEW_SCALE)
        }
      }
    }

    // a Surface, not a background: it also sets the text and icon colour (onSurface),
    // which otherwise stays black on the dark screen
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
    Column(
      Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
        IconButton(onClick = { finish() }) {
          Icon(QuranIcons.ArrowBack, contentDescription = null)
        }
        Text(
          stringResource(R.string.tasnim_share_composer_title),
          style = MaterialTheme.typography.titleMedium
        )
      }

      Column(
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp)
      ) {
        ModeTabs()
        Spacer(Modifier.height(12.dp))
        // the audio file has no picture, so it has no card to preview
        if (mode != ShareMode.AUDIO) PreviewBox()
        RangeStepper()
        Spacer(Modifier.height(16.dp))

        when (mode) {
          ShareMode.IMAGE -> ImageActions()
          ShareMode.VIDEO -> RecitationActions(video = true)
          ShareMode.AUDIO -> RecitationActions(video = false)
        }

        if (mode != ShareMode.AUDIO) {
          SectionTitle(R.string.tasnim_share_size)
          ChipRow(
            listOf(
              ShareAspect.SQUARE to R.string.tasnim_share_size_square,
              ShareAspect.PORTRAIT to R.string.tasnim_share_size_portrait,
              ShareAspect.STORY to R.string.tasnim_share_size_story
            ),
            selected = options.aspect
          ) { updateOptions(options.copy(aspect = it)) }

          if (mode == ShareMode.VIDEO) {
            SectionTitle(R.string.tasnim_share_video_quality)
            ChipRow(
              videoQualities.map { it to qualityLabel(it) },
              selected = videoQuality()
            ) { updateOptions(options.copy(videoQuality = it)) }
          }

          SectionTitle(R.string.tasnim_share_background)
          BackgroundPicker()

          SectionTitle(R.string.tasnim_share_text_size)
          TextSizeSlider()
        }

        if (mode == ShareMode.AUDIO) Spacer(Modifier.height(8.dp)) else SectionTitle(R.string.tasnim_share_show)
        ToggleRow(R.string.tasnim_share_whole_page, wholePage) {
          wholePage = it
          prefs.edit { putBoolean(KEY_WHOLE_PAGE, it) }
          reloadContent()
        }
        if (mode != ShareMode.AUDIO) {
          ToggleRow(R.string.tasnim_share_show_sura, options.showSuraName) {
            updateOptions(options.copy(showSuraName = it))
          }
          ToggleRow(R.string.tasnim_share_show_ayah_numbers, options.showAyahNumbers) {
            updateOptions(options.copy(showAyahNumbers = it))
          }
          ToggleRow(R.string.tasnim_share_show_page, options.showPage) {
            updateOptions(options.copy(showPage = it))
          }
          ToggleRow(R.string.tasnim_share_show_juz, options.showJuz) {
            updateOptions(options.copy(showJuz = it))
          }
          ToggleRow(R.string.tasnim_share_show_tafsir, options.showTafsir) {
            updateOptions(options.copy(showTafsir = it))
          }
        }
        if (mode == ShareMode.VIDEO) {
          ToggleRow(R.string.tasnim_share_video_motion, options.videoMotion) {
            updateOptions(options.copy(videoMotion = it))
          }
          ToggleRow(R.string.tasnim_share_video_all_ayahs, options.videoAllAyahs) {
            updateOptions(options.copy(videoAllAyahs = it))
          }
        }
        Spacer(Modifier.height(24.dp))
      }
    }
    }

    progress?.let { ExportDialog(it) }
    errorMessage?.let { message ->
      AlertDialog(
        onDismissRequest = { errorMessage = null },
        confirmButton = { TextButton(onClick = { errorMessage = null }) { Text(stringResource(android.R.string.ok)) } },
        text = { Text(message) }
      )
    }
  }

  @Composable
  private fun PreviewBox() {
    val bitmap = preview
    Box(
      Modifier
        .fillMaxWidth()
        .heightIn(max = 460.dp),
      contentAlignment = Alignment.Center
    ) {
      when {
        missingText -> Text(
          stringResource(R.string.tasnim_share_no_text),
          modifier = Modifier.padding(32.dp),
          style = MaterialTheme.typography.bodyMedium
        )
        bitmap == null -> CircularProgressIndicator(Modifier.padding(64.dp))
        else -> Image(
          bitmap = bitmap.asImageBitmap(),
          contentDescription = content?.rangeLabel,
          modifier = Modifier
            .aspectRatio(bitmap.width.toFloat() / bitmap.height)
            .clip(RoundedCornerShape(12.dp))
        )
      }
    }
  }

  /** − and + around the range: drop the last ayah or add the next one, without going back to the mushaf. */
  @Composable
  private fun RangeStepper() {
    val (from, to) = range()
    val count = loader.ayahCount(from, to)
    val next = loader.nextAyah(to)
    Row(
      Modifier
        .fillMaxWidth()
        .padding(top = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center
    ) {
      OutlinedIconButton(
        onClick = { loader.previousAyah(to)?.let { changeEnd(it) } },
        enabled = count > 1
      ) {
        Text("−", style = MaterialTheme.typography.titleLarge)
      }
      Text(
        content?.rangeLabel ?: "…",
        style = MaterialTheme.typography.titleSmall,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
          .weight(1f, fill = false)
          .padding(horizontal = 16.dp)
      )
      OutlinedIconButton(
        onClick = { next?.let { changeEnd(it) } },
        enabled = next != null && count < MAX_CARD_AYAHS
      ) {
        Text("+", style = MaterialTheme.typography.titleLarge)
      }
    }
  }

  /** Moves the last ayah; on a whole-page card this starts from that page's ayahs and ends whole-page. */
  private fun changeEnd(newEnd: SuraAyah) {
    if (wholePage) {
      start = range().first
      wholePage = false
      prefs.edit { putBoolean(KEY_WHOLE_PAGE, false) }
    }
    end = newEnd
    reloadContent()
  }

  @Composable
  private fun ImageActions() {
    val ready = content != null
    Button(onClick = { shareImage() }, enabled = ready, modifier = Modifier.fillMaxWidth()) {
      Text(stringResource(R.string.tasnim_share_image))
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      OutlinedButton(
        onClick = { saveImage() },
        enabled = ready,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
      ) {
        Text(stringResource(R.string.tasnim_share_save))
      }
    }
  }

  @Composable
  private fun ModeTabs() {
    ChipRow(
      listOf(
        ShareMode.IMAGE to R.string.tasnim_share_mode_image,
        ShareMode.VIDEO to R.string.tasnim_share_mode_video,
        ShareMode.AUDIO to R.string.tasnim_share_mode_audio
      ),
      selected = mode
    ) { changeMode(it) }
  }

  /** The reciter and the one button of video or audio mode, with the length limit above them. */
  @Composable
  private fun RecitationActions(video: Boolean) {
    Text(
      stringResource(R.string.tasnim_share_recitation_hint),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(8.dp))
    QariPicker()
    Spacer(Modifier.height(8.dp))
    Button(
      onClick = { exportRecitation(video = video) },
      enabled = content != null && qari != null,
      modifier = Modifier.fillMaxWidth()
    ) {
      Text(stringResource(if (video) R.string.tasnim_share_video else R.string.tasnim_share_audio))
    }
  }

  @Composable
  private fun QariPicker() {
    var expanded by remember { mutableStateOf(false) }
    Box {
      OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
        Text(
          stringResource(R.string.tasnim_share_qari) + ": " + (qari?.name ?: "…"),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        qaris.forEach { item ->
          DropdownMenuItem(
            text = { Text(item.name) },
            onClick = {
              qari = item
              expanded = false
            }
          )
        }
      }
    }
  }

  @Composable
  private fun BackgroundPicker() {
    // decoded off the main thread: the panel can add any number of photos
    val thumbnails by produceState(emptyList<Bitmap>(), backgroundsVersion) {
      value = withContext(Dispatchers.Default) {
        (0 until ShareBackgrounds.COUNT).map { renderer.thumbnail(it, 160) }
      }
    }
    Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
      thumbnails.forEachIndexed { index, thumbnail ->
        val selected = index == options.background
        Image(
          bitmap = thumbnail.asImageBitmap(),
          contentDescription = null,
          modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(
              BorderStroke(if (selected) 3.dp else 1.dp, if (selected) GOLD else Color.Gray.copy(alpha = 0.4f)),
              RoundedCornerShape(10.dp)
            )
            .clickable { updateOptions(options.copy(background = index)) }
        )
      }
    }
  }

  @Composable
  private fun <T> ChipRow(items: List<Pair<T, Int>>, selected: T, onSelect: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items.forEach { (value, label) ->
        FilterChip(
          selected = value == selected,
          onClick = { onSelect(value) },
          label = { Text(stringResource(label)) },
          // unselected chips default to the grey onSurfaceVariant: keep every label as bright as the rest
          colors = FilterChipDefaults.filterChipColors(labelColor = MaterialTheme.colorScheme.onSurface)
        )
      }
    }
  }

  /** The ayah and tafsir text size, in steps of 10% from [MIN_TEXT_SCALE] to [MAX_TEXT_SCALE]. */
  @Composable
  private fun TextSizeSlider() {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text("آ", style = MaterialTheme.typography.bodySmall)
      Slider(
        value = options.textScale,
        onValueChange = { value ->
          // the slider snaps to its steps; round so the saved value is exact
          val snapped = (value * 10).roundToInt() / 10f
          if (snapped != options.textScale) updateOptions(options.copy(textScale = snapped))
        },
        valueRange = MIN_TEXT_SCALE..MAX_TEXT_SCALE,
        steps = ((MAX_TEXT_SCALE - MIN_TEXT_SCALE) * 10).roundToInt() - 1,
        modifier = Modifier
          .weight(1f)
          .padding(horizontal = 8.dp)
      )
      Text("آ", style = MaterialTheme.typography.titleLarge)
      Text(
        QuranUtils.getLocalizedNumber((options.textScale * 100).roundToInt()) + "٪",
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(start = 12.dp)
      )
    }
  }

  @Composable
  private fun ToggleRow(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
      Modifier
        .fillMaxWidth()
        .clickable { onChange(!checked) }
        .padding(vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(stringResource(label), modifier = Modifier.weight(1f))
      Switch(checked = checked, onCheckedChange = onChange)
    }
  }

  @Composable
  private fun SectionTitle(label: Int) {
    Text(
      stringResource(label),
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.padding(top = 18.dp, bottom = 8.dp)
    )
  }

  @Composable
  private fun ExportDialog(state: ExportProgress) {
    AlertDialog(
      onDismissRequest = {},
      confirmButton = {},
      dismissButton = { TextButton(onClick = { cancelExport() }) { Text(stringResource(R.string.tasnim_share_cancel)) } },
      text = {
        Column {
          when (state) {
            is ExportProgress.Preparing -> {
              Text(
                stringResource(
                  R.string.tasnim_share_preparing,
                  QuranUtils.getLocalizedNumber(state.done),
                  QuranUtils.getLocalizedNumber(state.total)
                )
              )
              Spacer(Modifier.height(12.dp))
              LinearProgressIndicator(
                progress = { if (state.total == 0) 0f else state.done.toFloat() / state.total },
                modifier = Modifier.fillMaxWidth()
              )
            }
            is ExportProgress.Rendering -> {
              Text(stringResource(R.string.tasnim_share_rendering, QuranUtils.getLocalizedNumber(state.percent)))
              Spacer(Modifier.height(12.dp))
              LinearProgressIndicator(progress = { state.percent / 100f }, modifier = Modifier.fillMaxWidth())
            }
          }
        }
      }
    )
  }

  // --- actions

  private fun shareImage() {
    val current = content ?: return
    logShare("image", current)
    lifecycleScope.launch {
      val file = withContext(Dispatchers.IO) {
        val bitmap = renderer.render(current, options)
        val file = File(shareDirectory(), "tasnim_${fileStem(current)}.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        file
      }
      sendFile(file, "image/png")
    }
  }

  private fun saveImage() {
    val current = content ?: return
    logShare("save", current)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
    lifecycleScope.launch {
      val saved = withContext(Dispatchers.IO) {
        runCatching {
          val bitmap = renderer.render(current, options)
          val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "tasnim_${fileStem(current)}_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Tasnim")
          }
          val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("no uri")
          contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            ?: error("no stream")
          bitmap.recycle()
        }.isSuccess
      }
      Toast.makeText(
        this@ShareComposerActivity,
        if (saved) R.string.tasnim_share_saved else R.string.tasnim_share_save_failed,
        Toast.LENGTH_SHORT
      ).show()
    }
  }

  private fun qualityLabel(quality: ShareVideoQuality): Int = when (quality) {
    ShareVideoQuality.STANDARD -> R.string.tasnim_share_video_quality_standard
    ShareVideoQuality.HIGH -> R.string.tasnim_share_video_quality_high
    ShareVideoQuality.HIGHEST -> R.string.tasnim_share_video_quality_highest
  }

  /** The chosen quality, or 1080 when this phone cannot make the one saved (e.g. a restored backup). */
  private fun videoQuality(): ShareVideoQuality =
    options.videoQuality.takeIf { it in videoQualities } ?: ShareVideoQuality.HIGH

  private fun exportRecitation(video: Boolean) {
    val selectedQari = qari ?: return
    if (exportJob?.isActive == true) return
    exportJob = lifecycleScope.launch {
      window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      try {
        // at most one page: ayahs past the first page of the selection are left out
        val (from, selectedTo) = range()
        val pageEnd = loader.pageRange(from).second
        val to = if (selectedTo > pageEnd) pageEnd else selectedTo
        if (to != selectedTo) toast(R.string.tasnim_share_page_limited)

        progress = ExportProgress.Preparing(0, 1)
        val allSegments = clipBuilder.build(selectedQari, from, to) { done, total ->
          lifecycleScope.launch(Dispatchers.Main) {
            // a late update must not replace the rendering step that follows
            if (progress is ExportProgress.Preparing) progress = ExportProgress.Preparing(done, total)
          }
        }
        val segments = limitDuration(allSegments)
        if (segments.size < allSegments.size) toast(R.string.tasnim_share_trimmed)
        if (segments.isEmpty()) error("no recitation")
        val lastAyah = segments.last().ayah

        progress = ExportProgress.Rendering(0)
        val exporter = RecitationExporter(this@ShareComposerActivity)
        val directory = shareDirectory()
        val cardOptions = options
        val stem = "tasnim_${from.sura}_${from.ayah}-${lastAyah.ayah}"
        val output = File(directory, if (video) "$stem.mp4" else "$stem.m4a")

        // draws the cards at [quality]'s size and joins them with the recitation
        suspend fun make(quality: ShareVideoQuality) {
          val frames = if (video) {
            val allAyahs = cardOptions.videoAllAyahs
            val tafsirKey = cardOptions.tafsirKey.takeIf { cardOptions.showTafsir }
            val loaded = loader.load(from, lastAyah, sources, tafsirKey) ?: error("no text")
            // with every ayah on screen, each frame shows the recited ayah's tafsir; the ayahs keep
            // the size that fits next to the longest one, so the text does not jump between frames
            val passageArabicSize = if (allAyahs) {
              val longest = loaded.verses.maxByOrNull { it.tafsir?.length ?: 0 }?.suraAyah
              withContext(Dispatchers.Default) { renderer.arabicSizeFor(loaded, cardOptions, longest) }
            } else {
              null
            }
            val byAyah = loaded.verses.associateBy { it.suraAyah }
            val frameDirectory = File(directory, "frames")
            exporter.clearFrames(frameDirectory)
            // one card per ayah, written and freed one at a time so long pages fit in memory
            val cards = LinkedHashMap<SuraAyah, File>()
            segments.map { it.ayah }.distinct().forEachIndexed { index, ayah ->
              val verse = byAyah[ayah] ?: loaded.verses.first()
              val bitmap = withContext(Dispatchers.Default) {
                if (allAyahs) {
                  renderer.render(
                    loaded, cardOptions, scale = quality.scale, highlight = ayah, arabicSize = passageArabicSize
                  )
                } else {
                  renderer.render(loader.forVerse(loaded, verse), cardOptions, scale = quality.scale)
                }
              }
              cards[ayah] = exporter.writeFrame(bitmap, frameDirectory, index)
              bitmap.recycle()
            }
            segments.map { cards.getValue(it.ayah) }
          } else {
            null
          }

          val effects = if (frames != null && cardOptions.videoMotion) {
            val palette = ShareBackgrounds.palette(cardOptions.background)
            ShareVideoEffects.forVideo(
              cardBoundaries(segments, frames), palette.base, palette.light, palette.lightAlpha
            )
          } else {
            emptyList()
          }
          exporter.export(segments, frames, effects, output) { percent ->
            progress = ExportProgress.Rendering(percent)
          }
        }

        val quality = if (video) videoQuality() else ShareVideoQuality.HIGH
        var made = quality
        try {
          make(quality)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          // the encoder check can be wrong on some phones: make the usual 1080 video instead
          if (quality != ShareVideoQuality.HIGHEST) throw e
          Timber.w(e, "1440 video export failed; trying 1080")
          toast(R.string.tasnim_share_video_quality_fallback)
          progress = ExportProgress.Rendering(0)
          made = ShareVideoQuality.HIGH
          make(made)
        }
        progress = null
        shareAnalytics.logShare(
          if (video) "video" else "audio", from, lastAyah, cardOptions.copy(videoQuality = made)
        )
        sendFile(output, if (video) "video/mp4" else "audio/mp4")
      } catch (e: CancellationException) {
        throw e
      } catch (e: RecitationException) {
        errorMessage = getString(
          if (e.reason == RecitationException.Reason.NO_TIMINGS) R.string.tasnim_share_error_timings
          else R.string.tasnim_share_error_download
        )
      } catch (e: Exception) {
        Timber.e(e, "ayah share export failed")
        val noSpace = generateSequence<Throwable>(e) { it.cause }
          .any { it.message?.contains("ENOSPC") == true || it.message?.contains("No space left") == true }
        errorMessage = getString(if (noSpace) R.string.tasnim_share_error_space else R.string.tasnim_share_error_export)
      } finally {
        progress = null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      }
    }
  }

  private fun cancelExport() {
    exportJob?.cancel()
    progress = null
  }

  /** When each card starts and the video ends, in ms; a card shown for two segments counts once. */
  private fun cardBoundaries(segments: List<RecitationSegment>, frames: List<File>): List<Long> {
    val boundaries = mutableListOf(0L)
    var time = 0L
    segments.forEachIndexed { index, segment ->
      if (index > 0 && frames[index] != frames[index - 1]) boundaries += time
      time += segment.durationMs
    }
    boundaries += time
    return boundaries
  }

  /** Keeps whole ayahs up to [MAX_RECITATION_MS]; always at least the first ayah. */
  private fun limitDuration(segments: List<RecitationSegment>): List<RecitationSegment> {
    var total = 0L
    val kept = mutableListOf<RecitationSegment>()
    for (ayah in segments.map { it.ayah }.distinct()) {
      val parts = segments.filter { it.ayah == ayah }
      val length = parts.sumOf { it.durationMs }
      if (kept.isNotEmpty() && total + length > MAX_RECITATION_MS) break
      kept += parts
      total += length
    }
    return kept
  }

  private fun logShare(kind: String, content: ShareCardContent) =
    shareAnalytics.logShare(kind, content.verses.first().suraAyah, content.verses.last().suraAyah, options)

  private fun sendFile(file: File, mimeType: String) {
    val uri: Uri = FileProvider.getUriForFile(this, getString(R.string.file_authority), file)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = mimeType
      putExtra(Intent.EXTRA_STREAM, uri)
      content?.let { putExtra(Intent.EXTRA_TEXT, it.rangeLabel) }
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    startActivity(Intent.createChooser(intent, getString(R.string.tasnim_share_composer_title)))
  }

  private fun shareDirectory(): File = File(cacheDir, "share").apply { mkdirs() }

  private fun fileStem(content: ShareCardContent): String {
    val first = content.verses.first().suraAyah
    val last = content.verses.last().suraAyah
    return "${first.sura}_${first.ayah}-${last.ayah}"
  }

  private fun toast(message: Int) =
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

  private fun loadOptions(): ShareCardOptions {
    val defaults = ShareCardOptions()
    return ShareCardOptions(
      aspect = runCatching { ShareAspect.valueOf(prefs.getString(KEY_ASPECT, null) ?: "") }
        .getOrDefault(defaults.aspect),
      background = savedBackground(defaults.background),
      showSuraName = prefs.getBoolean(KEY_SURA, defaults.showSuraName),
      showAyahNumbers = prefs.getBoolean(KEY_AYAH_NUMBERS, defaults.showAyahNumbers),
      showPage = prefs.getBoolean(KEY_PAGE, defaults.showPage),
      showJuz = prefs.getBoolean(KEY_JUZ, defaults.showJuz),
      showTafsir = prefs.getBoolean(KEY_TAFSIR, defaults.showTafsir),
      tafsirKey = prefs.getString(KEY_TAFSIR_SOURCE, null) ?: defaults.tafsirKey,
      textScale = prefs.getFloat(KEY_TEXT_SCALE, defaults.textScale).coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE),
      videoMotion = prefs.getBoolean(KEY_VIDEO_MOTION, defaults.videoMotion),
      videoAllAyahs = prefs.getBoolean(KEY_VIDEO_ALL_AYAHS, defaults.videoAllAyahs),
      videoQuality = runCatching { ShareVideoQuality.valueOf(prefs.getString(KEY_VIDEO_QUALITY, null) ?: "") }
        .getOrDefault(defaults.videoQuality)
    )
  }

  /**
   * A panel background is saved by its server id (its place in the list can change); one that was
   * deleted since falls back to the first built-in photo.
   */
  private fun savedBackground(default: Int): Int {
    if (prefs.contains(KEY_BACKGROUND_REMOTE)) {
      return ShareBackgrounds.indexOfRemote(prefs.getInt(KEY_BACKGROUND_REMOTE, -1)) ?: 0
    }
    return prefs.getInt(KEY_BACKGROUND, default).mod(ShareBackgrounds.BUILT_IN)
  }

  private fun saveOptions(options: ShareCardOptions) {
    prefs.edit {
      putString(KEY_ASPECT, options.aspect.name)
      val remoteId = ShareBackgrounds.remoteId(options.background)
      putInt(KEY_BACKGROUND, if (remoteId == null) options.background else 0)
      if (remoteId == null) remove(KEY_BACKGROUND_REMOTE) else putInt(KEY_BACKGROUND_REMOTE, remoteId)
      putBoolean(KEY_SURA, options.showSuraName)
      putBoolean(KEY_AYAH_NUMBERS, options.showAyahNumbers)
      putBoolean(KEY_PAGE, options.showPage)
      putBoolean(KEY_JUZ, options.showJuz)
      putBoolean(KEY_TAFSIR, options.showTafsir)
      putString(KEY_TAFSIR_SOURCE, options.tafsirKey)
      putFloat(KEY_TEXT_SCALE, options.textScale)
      putBoolean(KEY_VIDEO_MOTION, options.videoMotion)
      putBoolean(KEY_VIDEO_ALL_AYAHS, options.videoAllAyahs)
      putString(KEY_VIDEO_QUALITY, options.videoQuality.name)
    }
  }

  companion object {
    private const val EXTRA_START_SURA = "start_sura"
    private const val EXTRA_START_AYAH = "start_ayah"
    private const val EXTRA_END_SURA = "end_sura"
    private const val EXTRA_END_AYAH = "end_ayah"
    private const val EXTRA_AUDIO = "audio"
    private const val KEY_WHOLE_PAGE = "whole_page"
    private const val KEY_MODE = "mode"

    private const val PREFS = "tasnim_share"
    private const val KEY_ASPECT = "aspect"
    private const val KEY_BACKGROUND = "background"
    private const val KEY_BACKGROUND_REMOTE = "background_remote_id"
    private const val KEY_SURA = "show_sura"
    private const val KEY_AYAH_NUMBERS = "show_ayah_numbers"
    private const val KEY_PAGE = "show_page"
    private const val KEY_JUZ = "show_juz"
    private const val KEY_TAFSIR = "show_tafsir"
    private const val KEY_TAFSIR_SOURCE = "tafsir_source"
    private const val KEY_VIDEO_MOTION = "video_motion"
    private const val KEY_VIDEO_ALL_AYAHS = "video_all_ayahs"
    private const val KEY_VIDEO_QUALITY = "video_quality"
    private const val KEY_TEXT_SCALE = "text_scale"
    private const val MIN_TEXT_SCALE = 0.7f
    private const val MAX_TEXT_SCALE = 1.5f

    private const val PREVIEW_SCALE = 0.5f
    /** the most ayahs the + button builds a card from; past this the text gets too small to read */
    private const val MAX_CARD_AYAHS = 30
    private const val MAX_RECITATION_MS = 3 * 60 * 1000L
    private val GOLD = Color(0xFFD4AF37)

    fun intent(context: Context, start: SuraAyah, end: SuraAyah, audio: Boolean): Intent =
      Intent(context, ShareComposerActivity::class.java).apply {
        putExtra(EXTRA_START_SURA, start.sura)
        putExtra(EXTRA_START_AYAH, start.ayah)
        putExtra(EXTRA_END_SURA, end.sura)
        putExtra(EXTRA_END_AYAH, end.ayah)
        putExtra(EXTRA_AUDIO, audio)
      }
  }
}
