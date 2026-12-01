package com.quran.data.page.provider

import com.google.common.truth.Truth.assertThat
import com.quran.data.source.MushafType
import org.junit.Test

class QuranDataModuleMushafTypeTest {

  // Tasnim registers the classic Madani page type, its two Madinah V2 page types and the IndoPak trial
  @Test
  fun `each page type names the mushaf whose page numbers it uses`() {
    val mushafTypes = mapOf(
      "madani" to QuranDataModule.provideMadaniPageSet(),
      "madani_v2" to QuranDataModule.provideMadaniV2PageSet(),
      "madani_v2_images" to QuranDataModule.provideMadaniV2ImagesPageSet("https://example.invalid"),
      "indopak" to QuranDataModule.provideIndoPakPageSet()
    ).mapValues { (_, pageProvider) -> pageProvider.mushafType() }

    assertThat(mushafTypes).containsExactly(
      "madani", MushafType.MADANI_1405,
      "madani_v2", MushafType.MADANI_1405,
      "madani_v2_images", MushafType.MADANI_1405,
      "indopak", MushafType.INDOPAK_15_LINES
    )
  }
}
