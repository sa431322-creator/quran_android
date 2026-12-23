package com.quran.data.page.provider.indopak

import com.quran.data.source.DisplaySize
import com.quran.data.source.MushafType
import com.quran.data.source.PageContentType
import com.quran.data.source.PageProvider
import com.quran.data.source.PageSizeCalculator
import com.quran.labs.androidquran.pages.common.madani.MadaniPageProvider
import com.quran.labs.androidquran.pages.data.indopak.IndoPakDataSource
import com.quran.labs.androidquran.pages.madani.R

/**
 * The printed IndoPak mushaf (15 lines) as page images: the scans quran.com's Naskh app shows, with
 * their ayah highlighting database. The pages keep the print's own numbers, 2 to 611; page 1 is
 * its cover, which the reader skips.
 * Audio and the Arabic and translation databases are the classic Madani page type's (they are
 * per ayah, not per page); only the pages differ.
 */
class IndoPakPageProvider(
  private val classic: PageProvider = MadaniPageProvider()
) : PageProvider by classic {

  override fun getDataSource() = dataSource

  override fun getPageContentType(): PageContentType = PageContentType.Image

  /** the images come in one width */
  override fun getPageSizeCalculator(displaySize: DisplaySize): PageSizeCalculator = IndoPakPageSizeCalculator()

  override fun pageType() = PAGE_TYPE

  /** Its own print: page bookmarks are moved between it and the Madinah pages by ayah. */
  override fun mushafType() = MushafType.INDOPAK_15_LINES

  /** the version file inside the images zip (.v3); there are no patches */
  override fun getImageVersion() = 3

  override fun getImagesBaseUrl() = "$BASE_URL/"

  override fun getImagesZipBaseUrl() = "$BASE_URL/zips/"

  override fun getPatchBaseUrl() = "$BASE_URL/patches/v"

  override fun getAyahInfoBaseUrl() = "$BASE_URL/databases/ayahinfo/"

  override fun getImagesDirectoryName() = PAGE_TYPE

  /** where the images zip puts it (and the shared Arabic search database, which the app copies) */
  override fun getAyahInfoDirectoryName() = "$PAGE_TYPE/databases"

  /** its boxes are per ayah and line, not per word */
  override fun ayahInfoDbHasGlyphData() = false

  override fun getPreviewTitle() = R.string.indopak_title

  override fun getPreviewDescription() = R.string.indopak_description

  override fun isSelectable() = true

  companion object {
    const val PAGE_TYPE = "indopak"
    private const val BASE_URL = "https://files.quran.app/hafs/naskh"
    private val dataSource by lazy { IndoPakDataSource() }
  }
}
