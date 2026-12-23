package com.quran.labs.androidquran.pages.data.indopak

import com.google.common.truth.Truth.assertThat
import com.quran.data.core.QuranInfo
import org.junit.Test

/** The tables use the print's own page numbers, so they match the image files and their boxes. */
class IndoPakDataSourceTest {
  private val dataSource = IndoPakDataSource()
  private val quranInfo = QuranInfo(dataSource)

  @Test
  fun `pages run from 2 to 611 after the cover`() {
    assertThat(dataSource.pagesToSkip).isEqualTo(1)
    assertThat(quranInfo.isValidPage(1)).isFalse()
    assertThat(quranInfo.isValidPage(2)).isTrue()
    assertThat(quranInfo.isValidPage(611)).isTrue()
    assertThat(quranInfo.isValidPage(612)).isFalse()
    assertThat(dataSource.suraForPageArray).hasLength(611)
    assertThat(dataSource.ayahForPageArray).hasLength(611)
    assertThat(dataSource.quarterStartByPage).hasLength(611)
  }

  @Test
  fun `known ayahs are on their printed pages`() {
    assertThat(quranInfo.getPageFromSuraAyah(1, 1)).isEqualTo(2)
    assertThat(quranInfo.getPageFromSuraAyah(2, 1)).isEqualTo(3)
    // 6:73 runs over onto page 138; it belongs to the page it starts on
    assertThat(quranInfo.getPageFromSuraAyah(6, 73)).isEqualTo(137)
    assertThat(quranInfo.getPageFromSuraAyah(6, 74)).isEqualTo(138)
    assertThat(quranInfo.getPageFromSuraAyah(114, 6)).isEqualTo(611)
  }

  @Test
  fun `the pages hold every ayah once and in order`() {
    var next = 1
    for (page in 2..611) {
      val bounds = quranInfo.getPageBounds(page)
      assertThat(quranInfo.getAyahId(bounds[0], bounds[1])).isEqualTo(next)
      next = quranInfo.getAyahId(bounds[2], bounds[3]) + 1
    }
    assertThat(next).isEqualTo(6237)
  }
}
