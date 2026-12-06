package com.quran.labs.androidquran.feature.share

import android.content.Context
import android.graphics.BitmapFactory
import androidx.core.util.AtomicFile
import com.quran.common.networking.ReachableUrl
import com.quran.data.constant.DependencyInjectionConstants
import com.quran.data.di.AppScope
import com.quran.mobile.di.qualifier.ApplicationContext
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

// The extra share-card backgrounds from the Tasnim server (tasneem-backend ADR 0017,
// GET /api/v1/share-backgrounds). Field names match the server JSON.

@JsonClass(generateAdapter = true)
data class ServerShareBackground(val id: Int, val imageUrl: String, val tint: String = "navy")

@JsonClass(generateAdapter = true)
data class ServerShareBackgroundList(val items: List<ServerShareBackground> = emptyList())

/** A background added in the control panel, with its photo already on the phone. */
data class RemoteShareBackground(val id: Int, val file: File, val gold: Boolean)

/**
 * Keeps the panel's share backgrounds in filesDir/share_backgrounds: the server's last list
 * (with its ETag) and one WebP per background. Only backgrounds whose photo is fully downloaded
 * are offered, so a card never shows an empty background. Without a server (release builds
 * until one is set) there are none, and the built-in photos are all the app shows.
 */
@SingleIn(AppScope::class)
class ShareBackgroundsRepository internal constructor(
  private val client: OkHttpClient?,
  private val baseUrl: String,
  private val dir: File,
  /** whether a downloaded file is a picture Android can show */
  private val isImage: (File) -> Boolean = ::decodable
) {

  @Inject
  constructor(
    @ApplicationContext context: Context,
    okHttpClient: OkHttpClient,
    @Named(DependencyInjectionConstants.TASNIM_API_BASE_URL) baseUrl: String
  ) : this(
    okHttpClient.takeIf { baseUrl.isNotBlank() },
    baseUrl,
    File(context.filesDir, "share_backgrounds")
  )

  private val adapter = Moshi.Builder().build().adapter(ServerShareBackgroundList::class.java)
  private val listFile = AtomicFile(File(dir, "list.json"))
  private val etagFile = File(dir, "etag.txt")
  private val server = baseUrl.toHttpUrlOrNull()
  /** one refresh at a time: a second one would delete the first one's partial downloads */
  private val refreshing = Mutex()

  /** The backgrounds saved at the last refresh whose photos are on the phone. Instant. */
  fun cached(): List<RemoteShareBackground> {
    if (client == null) return emptyList()
    return savedList().mapNotNull { item ->
      val file = fileFor(item) ?: return@mapNotNull null
      if (file.isFile) RemoteShareBackground(item.id, file, gold = item.tint == "gold") else null
    }
  }

  /**
   * Asks the server for the list (sending the saved ETag), downloads photos not yet on the phone
   * and removes those no longer listed. On any failure it keeps what it had. Returns [cached].
   */
  suspend fun refresh(): List<RemoteShareBackground> = refreshing.withLock { refreshLocked() }

  private suspend fun refreshLocked(): List<RemoteShareBackground> = withContext(Dispatchers.IO) {
    val http = client ?: return@withContext emptyList()
    val url = server?.newBuilder()?.addPathSegments("api/v1/share-backgrounds")?.build()
      ?: return@withContext cached()
    dir.mkdirs()
    try {
      val etag = etagFile.takeIf { it.isFile && listFile.baseFile.isFile }?.readText()
      val request = Request.Builder().url(url).apply {
        if (!etag.isNullOrBlank()) header("If-None-Match", etag)
      }.build()
      http.newCall(request).execute().use { res ->
        if (res.isSuccessful && res.code != 304) {
          val body = res.body.string()
          adapter.fromJson(body) ?: return@use // refuse an answer we cannot read
          write(listFile, body)
          etagFile.writeText(res.header("ETag").orEmpty())
        }
      }
      val wanted = savedList()
      for (item in wanted) download(http, item)
      val keep = wanted.mapNotNull { fileFor(it)?.name }.toSet() + setOf("list.json", "etag.txt")
      dir.listFiles()?.filter { it.name !in keep }?.forEach { it.delete() }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      // offline or a bad answer: keep the saved list and photos
    }
    cached()
  }

  private fun savedList(): List<ServerShareBackground> =
    runCatching { listFile.readFully() }.getOrNull()
      ?.let { runCatching { adapter.fromJson(String(it)) }.getOrNull() }
      ?.items.orEmpty()

  /** The photo's file, named as on the server (`{id}-{sha8}.webp`); null for an unexpected name. */
  private fun fileFor(item: ServerShareBackground): File? {
    val name = item.imageUrl.toHttpUrlOrNull()?.pathSegments?.lastOrNull() ?: return null
    return if (FILE_NAME.matches(name)) File(dir, name) else null
  }

  private fun download(http: OkHttpClient, item: ServerShareBackground) {
    val file = fileFor(item) ?: return
    if (file.isFile) return
    val url = ReachableUrl.of(item.imageUrl, server).toHttpUrlOrNull() ?: return
    val part = File(dir, "${file.name}.part")
    try {
      http.newCall(Request.Builder().url(url).build()).execute().use { res ->
        if (!res.isSuccessful) return
        val bytes = res.body.byteStream().use { readAtMost(it, MAX_IMAGE_BYTES) } ?: return
        part.writeBytes(bytes)
      }
      if (isImage(part)) part.renameTo(file)
    } finally {
      part.delete()
    }
  }

  private fun write(file: AtomicFile, text: String) {
    val out = file.startWrite()
    try {
      out.write(text.toByteArray())
      file.finishWrite(out)
    } catch (e: Exception) {
      file.failWrite(out)
      throw e
    }
  }

  internal companion object {
    private fun decodable(file: File): Boolean {
      val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.path, o)
      return o.outWidth > 0 && o.outHeight > 0
    }

    private val FILE_NAME = Regex("""\d{1,9}-[0-9a-f]{8}\.webp""")
    const val MAX_IMAGE_BYTES = 8 * 1024 * 1024

    /** The whole stream, or null when it is longer than [max] bytes. */
    fun readAtMost(input: java.io.InputStream, max: Int): ByteArray? {
      val out = java.io.ByteArrayOutputStream()
      val buf = ByteArray(16 * 1024)
      while (true) {
        val n = input.read(buf)
        if (n < 0) return out.toByteArray()
        if (out.size() + n > max) return null
        out.write(buf, 0, n)
      }
    }
  }
}
