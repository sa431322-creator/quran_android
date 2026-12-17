package com.quran.labs.androidquran.feature.share

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.quran.data.model.SuraAyah
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(application = Application::class, sdk = [33])
@RunWith(RobolectricTestRunner::class)
class ShareCardRendererTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()

  private fun content(verses: Int, tafsir: String?) = ShareCardContent(
    suraTitle = "سوره بقره",
    verses = (1..verses).map { ShareVerse(SuraAyah(2, it), "بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ ".repeat(6), tafsir) },
    rangeLabel = "سوره بقره: ۱-$verses",
    pageLabel = "صفحه ۲",
    juzLabel = "جزء ۱",
    tafsirSourceName = tafsir?.let { "تفسیر فارسی" },
    downloadLink = "tasnim.app"
  )

  @Test
  fun `every size renders at its full resolution`() {
    val renderer = ShareCardRenderer(context)
    ShareAspect.entries.forEach { aspect ->
      val bitmap = renderer.render(content(1, null), ShareCardOptions(aspect = aspect))
      assertThat(bitmap.width).isEqualTo(aspect.width)
      assertThat(bitmap.height).isEqualTo(aspect.height)
    }
  }

  @Test
  fun `a long passage with tafsir still renders on every background`() {
    val renderer = ShareCardRenderer(context)
    val long = content(20, "متن تفسیر بلند ".repeat(80))
    for (background in 0 until ShareBackgrounds.COUNT) {
      val bitmap = renderer.render(long, ShareCardOptions(background = background, showTafsir = true), scale = 0.5f)
      assertThat(bitmap.width).isEqualTo(540)
    }
  }

  @Test
  fun `a whole passage renders with one ayah highlighted`() {
    val renderer = ShareCardRenderer(context)
    val bitmap = renderer.render(content(7, null), ShareCardOptions(aspect = ShareAspect.STORY), highlight = SuraAyah(2, 3))
    assertThat(bitmap.height).isEqualTo(1920)
  }

  @Test
  fun `a passage keeps one text size for every highlighted ayah`() {
    val renderer = ShareCardRenderer(context)
    val passage = content(7, "تفسیر ".repeat(40))
    val size = renderer.arabicSizeFor(passage, ShareCardOptions(showTafsir = true), SuraAyah(2, 1))
    assertThat(size).isAtLeast(24f)
    val bitmap = renderer.render(passage, ShareCardOptions(showTafsir = true), highlight = SuraAyah(2, 5), arabicSize = size)
    assertThat(bitmap.width).isEqualTo(1080)
  }

  @Test
  fun `the reader's text size scales a short ayah`() {
    val renderer = ShareCardRenderer(context)
    val short = content(1, null).let { it.copy(verses = it.verses.map { v -> v.copy(arabic = "ٱلۡحَمۡدُ لِلَّهِ") }) }
    val normal = renderer.arabicSizeFor(short, ShareCardOptions(), null)
    val bigger = renderer.arabicSizeFor(short, ShareCardOptions(textScale = 1.5f), null)
    val smaller = renderer.arabicSizeFor(short, ShareCardOptions(textScale = 0.7f), null)
    assertThat(bigger).isGreaterThan(normal)
    assertThat(smaller).isLessThan(normal)
  }

  @Test
  fun `panel backgrounds come after the built-in photos and keep their place by id`() {
    val dir = java.nio.file.Files.createTempDirectory("bg").toFile()
    try {
      ShareBackgrounds.setRemote(
        listOf(
          RemoteShareBackground(7, java.io.File(dir, "7-0123abcd.webp"), gold = true),
          RemoteShareBackground(3, java.io.File(dir, "3-89abcdef.webp"), gold = false)
        )
      )
      val first = ShareBackgrounds.BUILT_IN
      assertThat(ShareBackgrounds.COUNT).isEqualTo(first + 2)
      assertThat(ShareBackgrounds.remoteId(first + 1)).isEqualTo(3)
      assertThat(ShareBackgrounds.remoteId(0)).isNull()
      assertThat(ShareBackgrounds.indexOfRemote(7)).isEqualTo(first)
      assertThat(ShareBackgrounds.indexOfRemote(99)).isNull()
      assertThat(ShareBackgrounds.palette(first)).isEqualTo(ShareBackgrounds.palette(8)) // gold
      // its photo is not on disk: the card still renders, on the plain tint
      val bitmap = ShareCardRenderer(context).render(content(1, null), ShareCardOptions(background = first))
      assertThat(bitmap.width).isEqualTo(1080)
    } finally {
      ShareBackgrounds.setRemote(emptyList())
      dir.deleteRecursively()
    }
  }

  @Test
  fun `video qualities render 720, 1080 and 1440 wide at even sizes`() {
    val renderer = ShareCardRenderer(context)
    val expected = mapOf(
      ShareVideoQuality.STANDARD to listOf(720 to 720, 720 to 900, 720 to 1280),
      ShareVideoQuality.HIGH to listOf(1080 to 1080, 1080 to 1350, 1080 to 1920),
      ShareVideoQuality.HIGHEST to listOf(1440 to 1440, 1440 to 1800, 1440 to 2560)
    )
    expected.forEach { (quality, sizes) ->
      ShareAspect.entries.zip(sizes).forEach { (aspect, size) ->
        assertThat(quality.width(aspect) to quality.height(aspect)).isEqualTo(size)
        val bitmap = renderer.render(content(1, null), ShareCardOptions(aspect = aspect), scale = quality.scale)
        assertThat(bitmap.width to bitmap.height).isEqualTo(size)
        bitmap.recycle()
      }
    }
  }

  @Test
  fun `without an encoder that fits 1440, only 720 and 1080 are offered`() {
    // Robolectric has no video encoders
    assertThat(ShareVideoSupport.supported())
      .containsExactly(ShareVideoQuality.STANDARD, ShareVideoQuality.HIGH).inOrder()
  }

  @Test
  fun `ayah numbers use Arabic-Indic digits and tafsir numbers Persian digits`() {
    assertThat(ShareCardRenderer.arabicDigits(255)).isEqualTo("٢٥٥")
    assertThat(ShareCardRenderer.persianDigits(255)).isEqualTo("۲۵۵")
  }
}
