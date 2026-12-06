package com.quran.mobile.feature.ayahmenu

import com.quran.data.model.SuraAyah

sealed interface AyahMenuAction {
  data class Play(val start: SuraAyah, val end: SuraAyah) : AyahMenuAction
  data object ShowTranslation : AyahMenuAction
  data class Copy(val start: SuraAyah, val end: SuraAyah) : AyahMenuAction
  data class ShareLink(val start: SuraAyah, val end: SuraAyah) : AyahMenuAction
  data class ShareText(val start: SuraAyah, val end: SuraAyah) : AyahMenuAction
  data object Recite : AyahMenuAction
  data class ShowReadingBookmarks(val ayah: SuraAyah) : AyahMenuAction
  data class ShowCollections(val ayah: SuraAyah) : AyahMenuAction

  // Tasnim: the Persian tafsir panel, and Tasnim's share sheet (text, image, audio, copy, link)
  data object ShowPersianTafsir : AyahMenuAction
  data class OpenShareSheet(val start: SuraAyah, val end: SuraAyah) : AyahMenuAction
}
