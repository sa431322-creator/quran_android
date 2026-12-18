package com.quran.mobile.bookmark.migration

import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.data.model.bookmark.Bookmark
import com.quran.data.model.bookmark.RecentPage
import com.quran.data.model.collection.OldPageBookmarksCollection
import com.quran.mobile.bookmark.importdata.MobileSyncImportBookmark
import com.quran.mobile.bookmark.importdata.MobileSyncImportCollection
import com.quran.mobile.bookmark.importdata.MobileSyncImportCollectionBookmark
import com.quran.mobile.bookmark.importdata.MobileSyncImportData
import com.quran.mobile.bookmark.importdata.MobileSyncImportReadingSession
import com.quran.mobile.bookmark.legacy.LegacyBookmarkIds
import com.quran.mobile.bookmark.time.legacyTimestampMillis

class LegacyBookmarkMigrationNormalizer(
  private val quranInfo: QuranInfo
) {
  fun normalize(snapshot: LegacyBookmarksSnapshot): MobileSyncImportData {
    val collectionState = CollectionState.from(snapshot.tags)
    val bookmarkState = linkedMapOf<SuraAyah, BookmarkState>()

    snapshot.bookmarks.forEach { bookmark ->
      val normalizedBookmark = normalizeBookmark(bookmark) ?: return@forEach
      val tagNames = bookmark.tags.mapNotNull { tagId ->
        collectionState.nameForLegacyTagId[tagId]
      }
      val collectionNames = if (normalizedBookmark.fromPageBookmark) {
        collectionState.addIfAbsent(OldPageBookmarksCollection.NAME, normalizedBookmark.timestamp)
        tagNames + OldPageBookmarksCollection.NAME
      } else {
        tagNames
      }
      val state = bookmarkState.getOrPut(normalizedBookmark.suraAyah) { BookmarkState() }
      // Tasnim: a bookmarked page stays a Favorite too, as before upstream's 5f324d8dc
      // (it is also in Old Page Bookmarks)
      state.addFavorite(normalizedBookmark.timestamp, normalizedBookmark.fromPageBookmark)
      collectionNames.forEach { name -> state.addCollection(name, normalizedBookmark.timestamp) }
    }

    return MobileSyncImportData(
      bookmarks = bookmarkState.mapNotNull { (suraAyah, state) ->
        state.favoriteTimestamp?.let { MobileSyncImportBookmark(suraAyah.sura, suraAyah.ayah, it) }
      },
      collections = collectionState.collections.values.toList(),
      collectionBookmarks = bookmarkState.flatMap { (suraAyah, state) ->
        state.collectionTimestamps.map { (collectionName, timestamp) ->
          MobileSyncImportCollectionBookmark(
            collectionName = collectionName,
            sura = suraAyah.sura,
            ayah = suraAyah.ayah,
            timestampMillis = timestamp
          )
        }
      },
      readingSessions = normalizeRecentPages(snapshot.recentPages)
    )
  }

  private fun normalizeBookmark(bookmark: Bookmark): NormalizedBookmark? {
    val timestamp = bookmark.timestamp.legacyTimestampMillis()
    return if (bookmark.isPageBookmark()) {
      val page = bookmark.page
      if (!quranInfo.isValidPage(page)) return null
      val bounds = quranInfo.getPageBounds(page)
      NormalizedBookmark(
        suraAyah = SuraAyah(bounds[0], bounds[1]),
        timestamp = timestamp,
        fromPageBookmark = true
      )
    } else {
      val sura = bookmark.sura ?: return null
      val ayah = bookmark.ayah ?: return null
      validPageForSuraAyah(sura, ayah) ?: return null
      NormalizedBookmark(
        suraAyah = SuraAyah(sura, ayah),
        timestamp = timestamp,
        fromPageBookmark = false
      )
    }
  }

  private fun normalizeRecentPages(recentPages: List<RecentPage>): List<MobileSyncImportReadingSession> {
    val sessions = linkedMapOf<SuraAyah, MobileSyncImportReadingSession>()
    recentPages.forEach { recentPage ->
      if (!quranInfo.isValidPage(recentPage.page)) return@forEach
      val bounds = quranInfo.getPageBounds(recentPage.page)
      val suraAyah = SuraAyah(bounds[0], bounds[1])
      sessions.getOrPut(suraAyah) {
        val timestamp = recentPage.timestamp
        MobileSyncImportReadingSession(
          sura = suraAyah.sura,
          ayah = suraAyah.ayah,
          timestampMillis = timestamp.toEpochMilliseconds()
        )
      }
    }
    return sessions.values.toList()
  }

  private fun validPageForSuraAyah(sura: Int, ayah: Int): Int? {
    val numberOfAyahs = quranInfo.getNumberOfAyahs(sura)
    if (ayah !in 1..numberOfAyahs) return null
    return quranInfo.getPageFromSuraAyah(sura, ayah)
      .takeIf { page -> quranInfo.isValidPage(page) }
  }

  private data class NormalizedBookmark(
    val suraAyah: SuraAyah,
    val timestamp: Long,
    val fromPageBookmark: Boolean
  )

  private class BookmarkState {
    var favoriteTimestamp: Long? = null
      private set
    val collectionTimestamps = linkedMapOf<String, Long>()

    // Tasnim: a page bookmark is a Favorite too, but an ayah's own bookmark keeps its date
    private var favoriteFromPage = false

    fun addFavorite(timestamp: Long, fromPage: Boolean = false) {
      val current = favoriteTimestamp
      if (current == null || (favoriteFromPage && !fromPage) || (favoriteFromPage == fromPage && timestamp > current)) {
        favoriteTimestamp = timestamp
        favoriteFromPage = fromPage
      }
    }

    fun addCollection(name: String, timestamp: Long) {
      collectionTimestamps[name] = maxOf(timestamp, collectionTimestamps[name] ?: timestamp)
    }
  }

  private data class CollectionState(
    val nameForLegacyTagId: MutableMap<String, String> = mutableMapOf(),
    val collections: LinkedHashMap<String, MobileSyncImportCollection> = linkedMapOf()
  ) {
    fun addIfAbsent(name: String, timestampMillis: Long) {
      collections.getOrPut(name) { MobileSyncImportCollection(name, timestampMillis) }
    }

    companion object {
      fun from(tags: List<LegacyBookmarkTag>): CollectionState {
        val state = CollectionState()
        tags.sortedBy { tag -> tag.id }.forEach { tag ->
          val name = tag.name
          if (name.isBlank()) return@forEach
          state.nameForLegacyTagId[LegacyBookmarkIds.tagId(tag.id)] = name
          state.addIfAbsent(name, tag.timestamp.legacyTimestampMillis())
        }
        return state
      }
    }
  }
}
