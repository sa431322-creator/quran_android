package com.quran.data.page.provider.indopak

import com.quran.data.source.MushafType
import com.quran.data.source.PageContentType
import com.quran.data.source.PageProvider
import com.quran.labs.androidquran.pages.common.madani.MadaniPageProvider
import com.quran.labs.androidquran.pages.data.indopak.IndoPakDataSource
import com.quran.labs.androidquran.pages.madani.R

/**
 * The IndoPak mushaf (15 lines, 610 pages), drawn as text in the IndoPak Nastaleeq font.
 * Audio and the Arabic and translation databases are the classic Madani page type's (they are
 * per ayah, not per page); only the pages differ.
 */
class IndoPakPageProvider(
  private val classic: PageProvider = MadaniPageProvider()
) : PageProvider by classic {

  override fun getDataSource() = dataSource

  override fun getPageContentType(): PageContentType = PageContentType.Text

  override fun pageType() = PAGE_TYPE

  /** Its own print: page bookmarks are moved between it and the Madinah pages by ayah. */
  override fun mushafType() = MushafType.INDOPAK_15_LINES

  override fun getPreviewTitle() = R.string.indopak_title

  override fun getPreviewDescription() = R.string.indopak_description

  override fun isSelectable() = true

  companion object {
    const val PAGE_TYPE = "indopak"
    private val dataSource by lazy { IndoPakDataSource() }
  }
}
