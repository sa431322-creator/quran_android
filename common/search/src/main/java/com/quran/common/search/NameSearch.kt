package com.quran.common.search

import java.text.Normalizer

/**
 * Normalizes names for substring matching, ignoring case, marks, and separators.
 * Callers should treat an empty normalized query as having no matches.
 */
fun normalizeNameForSearch(name: String): String {
  // Preserve letters from other Arabic-script languages while stripping Unicode marks.
  return Normalizer.normalize(name, Normalizer.Form.NFKD)
    .lowercase()
    .replace('ى', 'ا')
    // Tasnim: fold Persian keheh and yeh to their Arabic forms, and teh marbuta to heh, so
    // "الكهف" typed on an Arabic keyboard finds the Persian name "الکهف" and "بقره" finds "البقرة".
    // A word-final Persian yeh stands for alef maksura ("الضحی" = "الضحى"), so it folds like it.
    .replace(FINAL_PERSIAN_YEH, "ا")
    .replace('ک', 'ك')
    .replace('ی', 'ي')
    .replace('ة', 'ه')
    .filter { it.isLetterOrDigit() && it != 'ʿ' && it != 'ʾ' && it != 'ـ' }
}

private val FINAL_PERSIAN_YEH = Regex("ی(?!\\p{M}*\\p{L})")
