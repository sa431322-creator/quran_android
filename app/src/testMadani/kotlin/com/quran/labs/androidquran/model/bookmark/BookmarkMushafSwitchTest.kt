package com.quran.labs.androidquran.model.bookmark

import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.quran.data.core.QuranInfo
import com.quran.data.page.provider.indopak.IndoPakPageProvider
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.R
import com.quran.labs.androidquran.base.TestApplication
import com.quran.labs.androidquran.widget.BookmarksWidgetListProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@LooperMode(LooperMode.Mode.INSTRUMENTATION_TEST)
@Config(application = TestApplication::class, sdk = [33], qualifiers = "en", shadows = [LegacyFileStat::class])
class BookmarkMushafSwitchTest {
  @Test
  // Tasnim: Shemerly is not registered in Tasnim, so the switch goes to the IndoPak mushaf.
  fun `ayah bookmark moves from Madani to IndoPak without a collection edit`() = runTest {
    val app = ApplicationProvider.getApplicationContext<TestApplication>()
    app.quranSettings.pageType = "madani"
    val widget = BookmarksWidgetListProvider(app)
    val dao = widget.bookmarksDao
    fun refreshedSubtitle(): String {
      widget.onDataSetChanged()
      val row = widget.getViewAt(0).apply(app, null)
      return row.findViewById<TextView>(R.id.sura_meta_data).text.toString()
    }

    val collection = dao.addCollection("Review")
    assertThat(dao.replaceAyahBookmarkCollections(SuraAyah(113, 1), setOf(collection.id))).isTrue()
    // The collection membership can arrive before the bookmark timestamp.
    val bookmark = dao.bookmarksForPage(604)
      .first { bookmarks -> bookmarks.any { it.timestamp > 0 } }
      .single()
    assertThat(refreshedSubtitle()).isEqualTo("Page 604, Juz' 30")

    val indoPakPage = QuranInfo(IndoPakPageProvider().getDataSource()).getPageFromSuraAyah(113, 1)
    assertThat(indoPakPage).isNotEqualTo(604)
    dao.bookmarksForPage(indoPakPage).test {
      assertThat(awaitItem()).isEmpty()
      app.quranSettings.pageType = IndoPakPageProvider.PAGE_TYPE
      assertThat(awaitItem()).containsExactly(bookmark.copy(page = indoPakPage))
      assertThat(dao.bookmarksForPage(604).first()).isEmpty()
      assertThat(refreshedSubtitle()).isEqualTo("Page $indoPakPage, Juz' 30")
    }
  }
}
