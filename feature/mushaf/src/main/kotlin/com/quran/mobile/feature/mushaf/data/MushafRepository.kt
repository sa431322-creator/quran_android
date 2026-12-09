package com.quran.mobile.feature.mushaf.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Which fonts and page layout a text mushaf uses. The King Fahd (QPC) editions are 604 pages of
 * 15 lines with a font per page, every word one glyph of it; the IndoPak edition is 610 pages of
 * 15 lines in one font that shapes its words from their letters.
 */
enum class MushafEdition(
  internal val pagesAsset: String,
  internal val fontBaseUrl: String,
  internal val fontDirectory: String,
  /** whether the Tasnim server keeps a copy of these fonts */
  internal val hasTasnimCopy: Boolean,
  /** the one font of every page, in the app's assets; null for a font per page, downloaded */
  internal val bundledFont: String? = null,
  /**
   * The file the bundled font is copied to: named for its version, so an app update that ships
   * another font copies it again instead of keeping the old copy.
   */
  internal val bundledFontFile: String? = null,
  /** the basmala row's text in the edition's own font; null for the Uthmani basmala font */
  val basmala: String? = null,
  /** how its lines are sized and justified */
  val lineMetrics: MushafLineMetrics = MushafLineMetrics.QPC,
  /** how its page around the text is drawn */
  val design: MushafPageDesign = MushafPageDesign.TASNIM
) {
  /** QPC V4 (1441H) with tajweed colors */
  TAJWEED_V4(
    "mushaf/v4/pages.json",
    "https://static-cdn.tarteel.ai/qul/fonts/quran_fonts/v4-tajweed/ttf",
    "tajweed/v4",
    hasTasnimCopy = true
  ),

  /** QPC V2 (1421H), the Madinah mushaf: the reader's text pages, all 604. */
  PLAIN_V2(
    "mushaf/v2/pages.json",
    "https://static-cdn.tarteel.ai/qul/fonts/quran_fonts/v2/ttf",
    "mushaf/v2",
    hasTasnimCopy = false
  ),

  /**
   * The IndoPak mushaf, 15 lines (Qudratullah print, 610 pages), in QUL's IndoPak Nastaleeq
   * (Hanafi) font: a trial.
   */
  INDOPAK(
    "mushaf/indopak/pages.json",
    fontBaseUrl = "",
    fontDirectory = "mushaf/indopak",
    hasTasnimCopy = false,
    bundledFont = "mushaf/indopak/font.ttf",
    bundledFontFile = "indopak-nastaleeq-hanafi-4.2.2.ttf",
    basmala = "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِیْمِ",
    lineMetrics = MushafLineMetrics.INDOPAK,
    design = MushafPageDesign.INDOPAK_PRINT
  )
}

/** How a page is drawn around its text. */
enum class MushafPageDesign {
  /** Tasnim's own: a teal and gilt band for a sura's header, gilt medallions for ayah ends */
  TASNIM,

  /**
   * The IndoPak print's: its lines ruled off from each other inside a plain border, a sura's
   * name written in its row, and the font's own ring with the ayah's number at an ayah's end.
   */
  INDOPAK_PRINT
}

/**
 * How wide a full line of an edition's font runs, in em of its text size: the page's text is
 * sized for [lineEm] across the page, lines wider than [typicalLineEm] are shrunk to it (or, with
 * [minGapEm], shrunk only as far as keeps that space between their words), and lines narrower
 * than [justifyThreshold] of the page are centered instead of justified.
 */
data class MushafLineMetrics(
  val lineEm: Float,
  val typicalLineEm: Float,
  val justifyThreshold: Float,
  val minGapEm: Float = 0f
) {
  companion object {
    /** A full line of a QPC V4 page usually measures about 16.2 em of glyphs. */
    val QPC = MushafLineMetrics(lineEm = 17.4f, typicalLineEm = 16.4f, justifyThreshold = 0.85f)

    /**
     * IndoPak lines vary more (11.6 em to 16.2 em of glyphs for 90% of them; the print fills them
     * with wider spaces), so fuller lines are justified down to a lower fill, and a line too full
     * for the page is shrunk only as far as keeps a fifth of an em between its words.
     */
    val INDOPAK = MushafLineMetrics(lineEm = 17.6f, typicalLineEm = 17.6f, justifyThreshold = 0.6f, minGapEm = 0.2f)
  }
}

/**
 * Page layout from assets, and the per-page QPC fonts (from QUL, Tarteel's CDN),
 * downloaded the first time a page is opened and kept in app storage.
 */
class MushafRepository(
  context: Context,
  fallbackBaseUrl: String,
  val edition: MushafEdition = MushafEdition.TAJWEED_V4
) {
  private val appContext = context.applicationContext
  private val fallbackBaseUrl = if (edition.hasTasnimCopy) fallbackBaseUrl else ""
  private val fontDirectory = File(appContext.filesDir, edition.fontDirectory)
  // one lock per page: a slow download never holds up another page's font
  private val pageLocks = ConcurrentHashMap<Int, Mutex>()

  /** Parsed once per process, so rotating the screen does not parse the asset again. */
  suspend fun data(): MushafData = loadMutex.withLock {
    loaded[edition] ?: withContext(Dispatchers.IO) { readData() }.also { loaded[edition] = it }
  }

  fun cachedFont(page: Int): File? = fontFile(page).takeIf { it.isFile }

  /** Returns the page's font, downloading it (or copying the bundled one) when it is not stored yet. */
  suspend fun font(page: Int): File {
    cachedFont(page)?.let { return it }
    edition.bundledFont?.let { asset ->
      return pageLocks.getOrPut(0) { Mutex() }.withLock {
        cachedFont(page) ?: withContext(Dispatchers.IO) { copyBundled(asset) }
      }
    }
    return pageLocks.getOrPut(page) { Mutex() }.withLock {
      cachedFont(page) ?: withContext(Dispatchers.IO) { download(page) }
    }
  }

  private fun fontFile(page: Int) =
    edition.bundledFontFile?.let { File(fontDirectory, it) } ?: File(fontDirectory, "p$page.ttf")

  /** The bundled font as a file (a Compose font from a file can be shared by every page). */
  private fun copyBundled(asset: String): File {
    fontDirectory.mkdirs()
    val target = fontFile(0)
    val temp = File(fontDirectory, "${target.name}.part")
    appContext.assets.open(asset).use { input -> temp.outputStream().use { input.copyTo(it) } }
    if (!temp.renameTo(target)) {
      temp.delete()
      throw IOException("could not store the bundled font")
    }
    // an older version's copy is not read again
    fontDirectory.listFiles()?.filter { it.name.endsWith(".ttf") && it != target }?.forEach { it.delete() }
    return target
  }

  /**
   * Tarteel first; when that fails, the copy on the Tasnim server (when the build names one).
   * After Tarteel failed, the copy is asked first for a while instead of waiting for its timeout
   * again on every page.
   */
  private fun download(page: Int): File {
    val primary = "${edition.fontBaseUrl}/p$page.ttf"
    val fallbackUrl = tajweedFontFallbackUrl(fallbackBaseUrl, page) ?: return download(page, primary)
    val tarteelDown = System.currentTimeMillis() - tarteelFailedAt < TARTEEL_DOWN_MS
    val (first, second) = if (tarteelDown) fallbackUrl to primary else primary to fallbackUrl
    return try {
      download(page, first).also { if (first == primary) tarteelFailedAt = 0L }
    } catch (e: IOException) {
      if (first == primary) tarteelFailedAt = System.currentTimeMillis()
      try {
        download(page, second)
      } catch (secondError: IOException) {
        e.addSuppressed(secondError)
        throw e
      }
    }
  }

  private fun download(page: Int, url: String): File {
    fontDirectory.mkdirs()
    val target = fontFile(page)
    val temp = File(fontDirectory, "p$page.ttf.part")
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
      connection.connectTimeout = TIMEOUT_MS
      connection.readTimeout = TIMEOUT_MS
      if (connection.responseCode != HttpURLConnection.HTTP_OK) {
        throw IOException("font $page: HTTP ${connection.responseCode}")
      }
      connection.inputStream.use { input -> temp.outputStream().use { input.copyTo(it) } }
    } finally {
      connection.disconnect()
    }
    if (!isTrueType(temp) || !temp.renameTo(target)) {
      temp.delete()
      throw IOException("font $page: not a valid font")
    }
    return target
  }

  private fun isTrueType(file: File): Boolean {
    if (file.length() < MIN_FONT_BYTES) return false
    val header = ByteArray(4)
    file.inputStream().use { if (it.read(header) != 4) return false }
    return header.contentEquals(byteArrayOf(0, 1, 0, 0))
  }

  private fun readData(): MushafData {
    val text = appContext.assets.open(edition.pagesAsset).bufferedReader().use { it.readText() }
    val pageArray = JSONObject(text).getJSONArray("pages")
    val raw = List(pageArray.length()) { index ->
      val page = pageArray.getJSONObject(index)
      val lines = page.getJSONArray("l")
      val starts = page.getJSONArray("h")
      val first = page.getJSONArray("f")
      RawMushafPage(
        page = page.getInt("p"),
        sura = page.getInt("s"),
        juz = page.getInt("j"),
        firstAyah = first.getInt(0) to first.getInt(1),
        lines = (0 until lines.length()).associate { i ->
          val line = lines.getJSONArray(i)
          line.getInt(0) to line.getString(1).split('|')
        },
        suraStarts = List(starts.length()) { i ->
          val start = starts.getJSONArray(i)
          start.getInt(0) to start.getInt(1)
        },
        wordAyahs = buildList {
          val runs = page.getJSONArray("w")
          for (i in 0 until runs.length()) {
            val run = runs.getJSONArray(i)
            repeat(run.getInt(2)) { add(ayahKey(run.getInt(0), run.getInt(1))) }
          }
        }
      )
    }
    val pages = buildMushafPages(raw)
    return MushafData(pages, suraHeaderPages(pages))
  }

  companion object {
    private val loadMutex = Mutex()
    private val loaded = HashMap<MushafEdition, MushafData>()

    private const val TARTEEL_DOWN_MS = 5 * 60 * 1000L

    /** When a Tarteel download last failed (shared by every page and screen); 0 = working. */
    @Volatile private var tarteelFailedAt = 0L

    private const val TIMEOUT_MS = 20_000
    private const val MIN_FONT_BYTES = 1_000L
  }
}

class MushafData(val pages: List<MushafPage>, val suraHeaderPages: Map<Int, Int>) {
  /** each ayah's words with their pages, for drawing an ayah on its own (the ayah cards) */
  val ayahs: Map<Int, List<AyahGlyph>> by lazy { ayahGlyphs(pages) }
}

/** The Tasnim server's copy of a page's font, or null without a Tasnim server. */
internal fun tajweedFontFallbackUrl(baseUrl: String, page: Int): String? {
  val base = baseUrl.trim().ifBlank { return null }
  return "${base.removeSuffix("/")}/data/qul/v4-tajweed/ttf/p$page.ttf"
}
