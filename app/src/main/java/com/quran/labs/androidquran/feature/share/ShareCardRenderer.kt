package com.quran.labs.androidquran.feature.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.R
import com.quran.labs.androidquran.ui.util.TypefaceManager
import com.quran.labs.androidquran.util.QuranUtils

/**
 * Draws a share card: background photo, the sura name, the ayahs (in the app's
 * Uthmani text font, read only: the mushaf fonts are not changed), an optional tafsir panel, an
 * info line (sura, ayah, page, juz) and the Tasnim logo with the download link.
 *
 * The same renderer makes the composer's preview, the shared image and every frame of a video.
 */
class ShareCardRenderer(context: Context) {
  private val appContext = context.applicationContext
  private val arabicTypeface: Typeface = TypefaceManager.getUthmaniTypeface(appContext)
  private val uiTypeface: Typeface =
    ResourcesCompat.getFont(appContext, com.quran.mobile.common.ui.core.R.font.tasnim_ui)
      ?: Typeface.DEFAULT
  private val uiMediumTypeface: Typeface =
    ResourcesCompat.getFont(appContext, com.quran.mobile.common.ui.core.R.font.tasnim_ui_medium)
      ?: Typeface.DEFAULT_BOLD
  /** Titr Bold (Sharif FarsiWeb, GPL; license in assets/licenses) for the card's titles */
  private val titleTypeface: Typeface =
    ResourcesCompat.getFont(appContext, R.font.titr_bold) ?: uiMediumTypeface
  /** The last photo background decoded at full size, kept for the frames of a video. */
  private var photoCache: Pair<SharePhoto, Bitmap>? = null

  private fun photoBitmap(index: Int, sampleSize: Int = 1): Bitmap? {
    val photo = ShareBackgrounds.photo(index)
    if (sampleSize == 1) photoCache?.let { (cached, bitmap) -> if (cached == photo) return bitmap }
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val decoded = if (photo.file != null) {
      // a panel background: its file can be gone after a refresh, then the plain tint shows
      runCatching { BitmapFactory.decodeFile(photo.file.path, opts) }.getOrNull()
    } else {
      BitmapFactory.decodeResource(appContext.resources, photo.res, opts)
    } ?: return null
    if (sampleSize == 1) photoCache = photo to decoded
    return decoded
  }

  private val logo: Bitmap? by lazy {
    BitmapFactory.decodeResource(appContext.resources, R.drawable.tasnim_logo)
  }

  /**
   * Renders at the card's full size, or scaled down by [scale] for previews. With [highlight],
   * that ayah is drawn in full color and the others dimmed (a video frame of a whole passage), and
   * only its tafsir is shown. [arabicSize] fixes the ayah text size, so the frames of one video
   * keep the same text size whatever the length of each ayah's tafsir.
   */
  fun render(
    content: ShareCardContent,
    options: ShareCardOptions,
    scale: Float = 1f,
    highlight: SuraAyah? = null,
    arabicSize: Float? = null
  ): Bitmap = renderSized(content, options, scale, highlight, arabicSize).first

  /**
   * The ayah text size that fits when [highlight] is the ayah with the longest tafsir, to pass to
   * [render] for every frame of a passage.
   */
  fun arabicSizeFor(content: ShareCardContent, options: ShareCardOptions, highlight: SuraAyah?): Float {
    // the size comes from the text layout, so a tiny bitmap is enough
    val (bitmap, size) = renderSized(content, options, scale = 0.05f, highlight = highlight, arabicSize = null)
    bitmap.recycle()
    return size
  }

  private fun renderSized(
    content: ShareCardContent,
    options: ShareCardOptions,
    scale: Float,
    highlight: SuraAyah?,
    arabicSize: Float?
  ): Pair<Bitmap, Float> {
    // rounded, so 2/3 and 4/3 of the card give exact even sizes (720, 1440) for the video encoder
    val width = Math.round(options.aspect.width * scale).coerceAtLeast(1)
    val height = Math.round(options.aspect.height * scale).coerceAtLeast(1)
    val bitmap = createBitmap(width, height)
    val canvas = Canvas(bitmap)
    canvas.scale(scale, scale)
    val used = draw(canvas, content, options, highlight, arabicSize)
    return bitmap to used
  }

  /** A small swatch of background [index] for the picker. */
  fun thumbnail(index: Int, size: Int): Bitmap {
    val bitmap = createBitmap(size, size)
    ShareBackgrounds.draw(Canvas(bitmap), index, size, size, photoBitmap(index, sampleSize = 8))
    return bitmap
  }

  /** Draws the card and returns the ayah text size it used. */
  private fun draw(
    canvas: Canvas,
    content: ShareCardContent,
    options: ShareCardOptions,
    highlight: SuraAyah?,
    fixedArabicSize: Float?
  ): Float {
    val w = options.aspect.width.toFloat()
    val h = options.aspect.height.toFloat()
    val palette = ShareBackgrounds.palette(options.background)
    ShareBackgrounds.draw(
      canvas, options.background, options.aspect.width, options.aspect.height,
      photoBitmap(options.background)
    )

    // no frame over the photo; text keeps the margins the frame used to have
    val margin = 44f
    val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      color = palette.frame
    }
    val outer = RectF(margin, margin, w - margin, h - margin)
    val inner = RectF(outer.left + 14f, outer.top + 14f, outer.right - 14f, outer.bottom - 14f)
    val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.frame }

    val contentLeft = inner.left + 44f
    val contentRight = inner.right - 44f
    val contentWidth = (contentRight - contentLeft).toInt()
    var top = inner.top + 36f

    // header: the sura name in a gold-edged cartouche
    if (options.showSuraName) {
      val titlePaint = textPaint(titleTypeface, 46f, palette.frame)
      val titleWidth = titlePaint.measureText(content.suraTitle)
      val boxWidth = titleWidth + 120f
      val boxHeight = 84f
      val box = RectF(w / 2 - boxWidth / 2, top, w / 2 + boxWidth / 2, top + boxHeight)
      val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.badge }
      canvas.drawRoundRect(box, boxHeight / 2, boxHeight / 2, fill)
      framePaint.strokeWidth = 3f
      canvas.drawRoundRect(box, boxHeight / 2, boxHeight / 2, framePaint)
      canvas.drawPath(ShareBackgrounds.star(box.left + 34f, box.centerY(), 12f, 6f), starPaint)
      canvas.drawPath(ShareBackgrounds.star(box.right - 34f, box.centerY(), 12f, 6f), starPaint)
      val baseline = box.centerY() - (titlePaint.descent() + titlePaint.ascent()) / 2
      canvas.drawText(content.suraTitle, w / 2 - titleWidth / 2, baseline, titlePaint)
      top = box.bottom + 40f
    }

    // footer, from the bottom up: logo and link, then the info line
    var bottom = inner.bottom - 28f
    val linkPaint = textPaint(uiTypeface, 26f, palette.muted)
    val logoSize = 60f
    val maxLinkWidth = inner.width() - 2 * 28f - logoSize - 16f
    while (linkPaint.textSize > 14f && linkPaint.measureText(content.downloadLink) > maxLinkWidth) {
      linkPaint.textSize -= 1f
    }
    val linkText = TextUtils.ellipsize(content.downloadLink, linkPaint, maxLinkWidth, TextUtils.TruncateAt.END).toString()
    val linkWidth = linkPaint.measureText(linkText)
    val rowWidth = logoSize + 16f + linkWidth
    val rowLeft = w / 2 - rowWidth / 2
    val rowTop = bottom - logoSize
    logo?.let {
      canvas.drawBitmap(it, null, RectF(rowLeft, rowTop, rowLeft + logoSize, bottom), Paint(Paint.FILTER_BITMAP_FLAG))
    }
    val linkBaseline = rowTop + logoSize / 2 - (linkPaint.descent() + linkPaint.ascent()) / 2
    canvas.drawText(linkText, rowLeft + logoSize + 16f, linkBaseline, linkPaint)
    bottom = rowTop - 18f

    val info = listOfNotNull(
      infoRange(content, options),
      content.pageLabel.takeIf { options.showPage },
      content.juzLabel.takeIf { options.showJuz }
    ).joinToString("  ·  ")
    val infoPaint = textPaint(titleTypeface, 32f, palette.text)
    val infoLayout = layout(info, infoPaint, contentWidth, Layout.Alignment.ALIGN_CENTER, maxLines = 2)
    bottom -= infoLayout.height
    drawLayout(canvas, infoLayout, contentLeft, bottom)
    // a thin gold rule between the body and the info line
    val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.frame; strokeWidth = 2f }
    bottom -= 22f
    canvas.drawLine(w / 2 - 120f, bottom, w / 2 + 120f, bottom, rulePaint)
    canvas.drawPath(ShareBackgrounds.star(w / 2, bottom, 10f, 5f), starPaint)
    bottom -= 30f

    // body: the ayahs, and the tafsir panel under them
    val available = bottom - top
    val arabic = arabicText(content, options, highlight, palette.text)
    val tafsir = if (options.showTafsir) tafsirText(content, options, highlight) else null
    val panelPadding = 28f
    val tafsirWidth = (contentWidth - 2 * panelPadding).toInt()

    // taller cards have room for bigger text; long passages shrink from here until they fit
    // the reader's text size scales both; long passages still shrink until they fit
    var arabicSize = fixedArabicSize ?: ((80f * h / 1080f).coerceIn(80f, 110f) * options.textScale)
    var tafsirSize = 34f * options.textScale
    var arabicLayout: StaticLayout
    var tafsirLayout: StaticLayout? = null
    var sourceLayout: StaticLayout? = null
    while (true) {
      arabicLayout = layout(
        arabic, textPaint(arabicTypeface, arabicSize, palette.text), contentWidth,
        Layout.Alignment.ALIGN_CENTER, spacing = 1.45f
      )
      if (tafsir != null) {
        tafsirLayout = layout(
          tafsir, textPaint(uiTypeface, tafsirSize, palette.text), tafsirWidth,
          Layout.Alignment.ALIGN_NORMAL, spacing = 1.3f
        )
        sourceLayout = content.tafsirSourceName?.let {
          layout(it, textPaint(titleTypeface, 24f, palette.muted), tafsirWidth, Layout.Alignment.ALIGN_NORMAL)
        }
      }
      val total = arabicLayout.height + tafsirBlockHeight(tafsirLayout, sourceLayout, panelPadding)
      if (total <= available) break
      when {
        // the tafsir gives way first, then the ayah, which is cut only as a last resort
        tafsir != null && tafsirSize > 26f -> tafsirSize -= 1f
        fixedArabicSize == null && arabicSize > MIN_ARABIC_SIZE ->
          arabicSize -= if (arabicSize > 40f) 2f else 1f
        tafsir != null && tafsirSize > 20f -> tafsirSize -= 1f
        else -> {
          // still too long at the smallest sizes: cut the end with an ellipsis
          val tafsirShare = if (tafsir != null) 0.4f else 0f
          val arabicPaint = textPaint(arabicTypeface, arabicSize, palette.text)
          arabicLayout = layout(
            arabic, arabicPaint, contentWidth, Layout.Alignment.ALIGN_CENTER, spacing = 1.45f,
            maxLines = linesThatFit(arabicLayout, available * (1 - tafsirShare))
          )
          if (tafsir != null && tafsirLayout != null) {
            val tafsirRoom = available - arabicLayout.height -
                tafsirBlockHeight(null, sourceLayout, panelPadding)
            tafsirLayout = layout(
              tafsir, textPaint(uiTypeface, tafsirSize, palette.text), tafsirWidth,
              Layout.Alignment.ALIGN_NORMAL, spacing = 1.3f,
              maxLines = linesThatFit(tafsirLayout, tafsirRoom)
            )
          }
          break
        }
      }
    }

    val bodyHeight = arabicLayout.height + tafsirBlockHeight(tafsirLayout, sourceLayout, panelPadding)
    var y = top + ((available - bodyHeight) / 2).coerceAtLeast(0f)
    drawLayout(canvas, arabicLayout, contentLeft, y)
    y += arabicLayout.height
    if (tafsirLayout != null) {
      y += TAFSIR_GAP
      val panelHeight = tafsirBlockHeight(tafsirLayout, sourceLayout, panelPadding) - TAFSIR_GAP
      val panel = RectF(contentLeft, y, contentRight, y + panelHeight)
      val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.panel }
      canvas.drawRoundRect(panel, 24f, 24f, panelPaint)
      drawLayout(canvas, tafsirLayout, contentLeft + panelPadding, y + panelPadding)
      sourceLayout?.let {
        drawLayout(canvas, it, contentLeft + panelPadding, y + panelPadding + tafsirLayout.height + 10f)
      }
    }
    return arabicSize
  }

  private fun tafsirBlockHeight(tafsir: StaticLayout?, source: StaticLayout?, padding: Float): Float {
    if (tafsir == null) return 0f
    return TAFSIR_GAP + padding * 2 + tafsir.height + (source?.let { it.height + 10f } ?: 0f)
  }

  private fun arabicText(
    content: ShareCardContent,
    options: ShareCardOptions,
    highlight: SuraAyah?,
    textColor: Int
  ): CharSequence {
    val builder = SpannableStringBuilder()
    content.verses.forEachIndexed { index, verse ->
      if (index > 0) builder.append(' ')
      val start = builder.length
      builder.append(verse.arabic)
      if (options.showAyahNumbers) {
        // the Uthmani font draws Arabic-Indic digits as the ornate end-of-ayah mark
        // a no-break space keeps the mark on the line of the ayah's last word
        builder.append(' ').append(arabicDigits(verse.suraAyah.ayah))
      }
      if (highlight != null && verse.suraAyah != highlight) {
        val dimmed = (textColor and 0x00FFFFFF) or (DIMMED_ALPHA shl 24)
        builder.setSpan(ForegroundColorSpan(dimmed), start, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      }
    }
    return builder
  }

  private fun tafsirText(content: ShareCardContent, options: ShareCardOptions, highlight: SuraAyah?): String? {
    if (highlight != null) {
      return content.verses.firstOrNull { it.suraAyah == highlight }?.tafsir?.trim()?.takeIf { it.isNotEmpty() }
    }
    // ayahs explained together share one text: show it once
    var previous: String? = null
    val parts = content.verses.filter { verse ->
      val same = verse.tafsir != null && verse.tafsir == previous
      previous = verse.tafsir
      !same
    }.mapNotNull { verse ->
      verse.tafsir?.takeIf { it.isNotBlank() }?.let { text ->
        if (options.showAyahNumbers && content.verses.size > 1) {
          "(" + persianDigits(verse.suraAyah.ayah) + ") " + text.trim()
        } else {
          text.trim()
        }
      }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" ")
  }

  /**
   * The range for the info line. With the sura name in the header frame it says only the ayah
   * numbers, so the name is not shown twice; a range across two suras keeps its full label,
   * since bare numbers would not say which ayah belongs to which sura.
   */
  private fun infoRange(content: ShareCardContent, options: ShareCardOptions): String {
    val first = content.verses.first().suraAyah
    val last = content.verses.last().suraAyah
    if (!options.showSuraName || first.sura != last.sura) return content.rangeLabel
    val from = QuranUtils.getLocalizedNumber(first.ayah)
    return if (first.ayah == last.ayah) {
      appContext.getString(R.string.tasnim_share_info_ayah, from)
    } else {
      appContext.getString(R.string.tasnim_share_info_ayahs, from, QuranUtils.getLocalizedNumber(last.ayah))
    }
  }

  private fun textPaint(typeface: Typeface, size: Float, color: Int) =
    TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      this.typeface = typeface
      textSize = size
      this.color = color
    }

  private fun layout(
    text: CharSequence,
    paint: TextPaint,
    width: Int,
    alignment: Layout.Alignment,
    spacing: Float = 1f,
    maxLines: Int = Int.MAX_VALUE
  ): StaticLayout =
    StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
      .setAlignment(alignment)
      .setTextDirection(TextDirectionHeuristics.RTL)
      .setLineSpacing(0f, spacing)
      .setIncludePad(true)
      .setMaxLines(maxLines.coerceAtLeast(1))
      .setEllipsize(TextUtils.TruncateAt.END)
      .build()

  private fun linesThatFit(layout: StaticLayout, height: Float): Int {
    var lines = 0
    while (lines < layout.lineCount && layout.getLineBottom(lines) <= height) lines++
    return lines.coerceAtLeast(1)
  }

  private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
    canvas.save()
    canvas.translate(x, y)
    layout.draw(canvas)
    canvas.restore()
  }

  companion object {
    private const val TAFSIR_GAP = 36f
    private const val DIMMED_ALPHA = 0x59
    private const val MIN_ARABIC_SIZE = 24f

    fun arabicDigits(number: Int): String =
      number.toString().map { '٠' + (it - '0') }.joinToString("")

    fun persianDigits(number: Int): String =
      number.toString().map { '۰' + (it - '0') }.joinToString("")
  }
}
