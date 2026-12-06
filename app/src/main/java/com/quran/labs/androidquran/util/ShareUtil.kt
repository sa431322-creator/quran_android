package com.quran.labs.androidquran.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.R
import com.quran.labs.androidquran.data.QuranDisplayData
import com.quran.labs.androidquran.tasnim.TasnimConfigRepository
import com.quran.mobile.feature.share.R as ShareR
import dev.zacsweers.metro.Inject
import java.text.NumberFormat

/**
 * Tasnim's share helpers. Upstream's sharing lives in `:feature:share` (AyahSharer); this adds what
 * Tasnim shares differently: a link to get Tasnim instead of quran.com, and the mushaf page.
 */
class ShareUtil @Inject internal constructor(
  private val quranDisplayData: QuranDisplayData,
  private val quranInfo: QuranInfo,
  private val configRepository: TasnimConfigRepository
) {

  /**
   * Shares the ayah range with a link to get Tasnim (there is no Tasnim web page per ayah, so this
   * replaces upstream's quran.com link).
   */
  fun shareAyahLink(activity: Activity, start: SuraAyah, end: SuraAyah) {
    val label = rangeLabel(activity, start, end)
    val text = activity.getString(R.string.tasnim_share_link_message, label, appLink(activity))
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, text)
      putExtra(Intent.EXTRA_TITLE, label)
    }
    activity.startActivity(Intent.createChooser(intent, activity.getString(ShareR.string.share_ayah)))
  }

  /**
   * Where to get Tasnim: the update link set in the Tasnim admin panel, else the website, else
   * the app's store page, always as a web address (a store app link can't be opened everywhere).
   */
  fun appLink(context: Context): String {
    val config = configRepository.cached()
    val link = config.update.url?.takeIf { it.isNotBlank() }
      ?: config.links.website?.takeIf { it.isNotBlank() }
      ?: "https://play.google.com/store/apps/details?id=${context.packageName}"
    return if (link.startsWith("market://details")) {
      "https://play.google.com/store/apps/" + link.removePrefix("market://")
    } else {
      link
    }
  }

  /**
   * Adds the mushaf page to the text upstream's AyahSharer made: inside the "[sura: ayah]" label
   * after the Arabic text, or after the "-sura, ayah" reference that ends a translation-only text.
   */
  fun withPageLabel(context: Context, text: String, start: SuraAyah, end: SuraAyah?): String {
    val label = pageLabel(context, start, end)
    val labelStart = text.indexOf("}\n[")
    val labelEnd = if (labelStart >= 0) text.indexOf(']', labelStart) else -1
    return if (labelEnd >= 0) {
      text.substring(0, labelEnd) + label + text.substring(labelEnd)
    } else {
      text + label
    }
  }

  /** "سوره بقره: ۲۵۵" or "سوره بقره: ۲۵۵-۲۵۷", or "سوره بقره: ۲۸۶ - سوره آل عمران: ۳" across suras. */
  fun rangeLabel(context: Context, start: SuraAyah, end: SuraAyah): String {
    val numberFormat = NumberFormat.getIntegerInstance(context.resources.configuration.locales[0])
    return buildString {
      append(quranDisplayData.getSuraName(context, start.sura, true))
      append(": ")
      append(numberFormat.format(start.ayah))
      if (end != start) {
        if (end.sura != start.sura) {
          append(" - ")
          append(quranDisplayData.getSuraName(context, end.sura, true))
          append(": ")
        } else {
          append("-")
        }
        append(numberFormat.format(end.ayah))
      }
    }
  }

  /**
   * The page (or pages) of the mushaf the shared ayahs are on, as " — صفحه ۴۲" or
   * " — صفحه ۴۲-۴۳", appended inside the sura label.
   */
  internal fun pageLabel(context: Context, start: SuraAyah, end: SuraAyah?): String {
    val numberFormat = NumberFormat.getIntegerInstance(context.resources.configuration.locales[0])
    val startPage = quranInfo.getPageFromSuraAyah(start.sura, start.ayah)
    val endPage = end?.let { quranInfo.getPageFromSuraAyah(it.sura, it.ayah) } ?: startPage
    val pages = if (endPage > startPage) {
      numberFormat.format(startPage) + "-" + numberFormat.format(endPage)
    } else {
      numberFormat.format(startPage)
    }
    return " — " + context.getString(R.string.tasnim_share_page, pages)
  }
}
