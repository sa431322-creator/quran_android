package com.quran.labs.androidquran.feature.share

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ShareBackgroundsRepositoryTest {
  @get:Rule val tmp = TemporaryFolder()
  private val server = MockWebServer()
  private var list = """{"items":[]}"""
  private var etag = "W/\"1\""
  private val photoRequests = mutableListOf<String>()

  init {
    server.dispatcher = object : Dispatcher() {
      override fun dispatch(request: RecordedRequest): MockResponse {
        val path = request.path.orEmpty()
        return when {
          path == "/api/v1/share-backgrounds" ->
            if (request.getHeader("If-None-Match") == etag) MockResponse().setResponseCode(304)
            else MockResponse().setBody(list).setHeader("ETag", etag)
          path.startsWith("/files/share-backgrounds/") -> {
            photoRequests += path
            MockResponse().setBody(Buffer().write(byteArrayOf(1, 2, 3)))
          }
          else -> MockResponse().setResponseCode(404)
        }
      }
    }
  }

  @After fun tearDown() = server.shutdown()

  private fun base() = server.url("/").toString()

  /** The server names its files with `localhost` (as a dev server does); the app rewrites that. */
  private fun item(id: Int, hash: String, tint: String = "navy") =
    """{"id":$id,"imageUrl":"http://localhost:${server.port}/files/share-backgrounds/$id-$hash.webp","thumbUrl":"x","tint":"$tint"}"""

  private fun repo(baseUrl: String = base(), client: OkHttpClient? = OkHttpClient()) =
    ShareBackgroundsRepository(client, baseUrl, tmp.root, isImage = { it.length() > 0 })

  @Test
  fun `downloads the listed photos and offers them in order`() = runTest {
    list = """{"items":[${item(7, "0123abcd", "gold")},${item(3, "89abcdef")}]}"""
    val repo = repo()
    assertThat(repo.cached()).isEmpty()

    val got = repo.refresh()
    assertThat(got.map { it.id }).containsExactly(7, 3).inOrder()
    assertThat(got.map { it.gold }).containsExactly(true, false).inOrder()
    assertThat(got.first().file.name).isEqualTo("7-0123abcd.webp")
    assertThat(repo.cached()).isEqualTo(got)
  }

  @Test
  fun `an unchanged list downloads nothing again`() = runTest {
    list = """{"items":[${item(7, "0123abcd")}]}"""
    val repo = repo()
    repo.refresh()
    repo.refresh()
    assertThat(photoRequests).hasSize(1)
    assertThat(repo.cached().map { it.id }).containsExactly(7)
  }

  @Test
  fun `a background deleted in the panel goes, with its file`() = runTest {
    list = """{"items":[${item(7, "0123abcd")},${item(3, "89abcdef")}]}"""
    val repo = repo()
    repo.refresh()
    list = """{"items":[${item(3, "89abcdef")}]}"""
    etag = "W/\"2\""
    assertThat(repo.refresh().map { it.id }).containsExactly(3)
    assertThat(tmp.root.list()!!.toList()).doesNotContain("7-0123abcd.webp")
  }

  @Test
  fun `offline keeps what it had`() = runTest {
    list = """{"items":[${item(7, "0123abcd")}]}"""
    repo().refresh()
    server.shutdown()
    assertThat(repo().refresh().map { it.id }).containsExactly(7)
  }

  @Test
  fun `skips odd file names and a broken answer`() = runTest {
    list = """{"items":[{"id":1,"imageUrl":"http://localhost/files/share-backgrounds/..%2Fx.webp","tint":"navy"}]}"""
    assertThat(repo().refresh()).isEmpty()
    list = "not json"
    etag = "W/\"2\""
    assertThat(repo().refresh()).isEmpty()
  }

  @Test
  fun `without a server there are none`() = runTest {
    assertThat(repo(baseUrl = "", client = null).refresh()).isEmpty()
  }
}
