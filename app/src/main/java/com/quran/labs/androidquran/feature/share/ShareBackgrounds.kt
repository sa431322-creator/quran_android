package com.quran.labs.androidquran.feature.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.annotation.DrawableRes
import com.quran.labs.androidquran.R
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

/** Colors a card uses on top of its background. */
data class SharePalette(
  /** the background's main color, which video cards fade toward between ayahs */
  val base: Int,
  /** the drifting light of videos, and how strongly it shows */
  val light: Int,
  val lightAlpha: Float = 0.35f,
  val frame: Int,
  val text: Int,
  val muted: Int,
  val panel: Int,
  val badge: Int
)

/**
 * A photo background and whether it is tinted navy or warm gold so the text stays readable: one
 * built into the app ([res]) or one added in the control panel and downloaded ([file], [remoteId]).
 */
data class SharePhoto(
  @DrawableRes val res: Int = 0,
  val gold: Boolean,
  val file: File? = null,
  val remoteId: Int? = null
)

/**
 * The card backgrounds: sky and nature photos (Pexels, free to use) under a navy (#0B1426) or warm
 * gold tint that darkens toward the bottom; the text and ornaments on top are in Tasnim gold (#D4AF37).
 * The built-in photos come first, then those added in the control panel ([setRemote]).
 */
object ShareBackgrounds {
  private const val NAVY = 0xFF0B1426.toInt()
  private const val GOLD = 0xFFD4AF37.toInt()
  private const val GOLD_SHADOW = 0xFF1C1407.toInt()

  /**
   * Pexels photo ids, in order: 813269, 1252890, 1624496, 1431822, 531756, 1525041, 1287145,
   * 1631677, 1032650, 189349, 1323550, 1001435, 847402, 2440061, 247599.
   */
  private val PHOTOS = listOf(
    SharePhoto(R.drawable.share_bg_photo_12, gold = false), // crescent among stars
    SharePhoto(R.drawable.share_bg_photo_1, gold = false), // milky way
    SharePhoto(R.drawable.share_bg_photo_15, gold = false), // mountain under stars
    SharePhoto(R.drawable.share_bg_photo_2, gold = false), // clouds and sun rays
    SharePhoto(R.drawable.share_bg_photo_14, gold = false), // white clouds
    SharePhoto(R.drawable.share_bg_photo_3, gold = false), // mountain lake
    SharePhoto(R.drawable.share_bg_photo_13, gold = false), // snowy peaks and moon
    SharePhoto(R.drawable.share_bg_photo_7, gold = false), // calm sea
    SharePhoto(R.drawable.share_bg_photo_8, gold = true), // sunset over the sea
    SharePhoto(R.drawable.share_bg_photo_9, gold = true), // waves at sunset
    SharePhoto(R.drawable.share_bg_photo_4, gold = true), // sunset over mountains
    SharePhoto(R.drawable.share_bg_photo_10, gold = true), // desert dunes
    SharePhoto(R.drawable.share_bg_photo_11, gold = false), // desert at night
    SharePhoto(R.drawable.share_bg_photo_5, gold = true), // misty forest
    SharePhoto(R.drawable.share_bg_photo_6, gold = true) // green terraces
  )

  /** How many photos are built into the app; panel backgrounds start at this index. */
  val BUILT_IN = PHOTOS.size

  @Volatile private var remote: List<SharePhoto> = emptyList()

  /** Built-in photos plus the panel's downloaded ones. */
  val COUNT: Int get() = BUILT_IN + remote.size

  fun photo(index: Int): SharePhoto {
    val extra = remote
    val i = index.mod(BUILT_IN + extra.size)
    return if (i < BUILT_IN) PHOTOS[i] else extra[i - BUILT_IN]
  }

  /** Sets the control panel's backgrounds shown after the built-in ones. */
  fun setRemote(backgrounds: List<RemoteShareBackground>) {
    remote = backgrounds.map { SharePhoto(gold = it.gold, file = it.file, remoteId = it.id) }
  }

  /** The panel id of background [index], or null for a built-in photo. */
  fun remoteId(index: Int): Int? = if (index in BUILT_IN until COUNT) photo(index).remoteId else null

  /** The index of the panel background [id], or null when it is not (or no longer) there. */
  fun indexOfRemote(id: Int): Int? =
    remote.indexOfFirst { it.remoteId == id }.takeIf { it >= 0 }?.let { BUILT_IN + it }

  fun palette(index: Int): SharePalette {
    val gold = photo(index).gold
    return SharePalette(
      base = if (gold) GOLD_SHADOW else NAVY, light = GOLD,
      frame = GOLD, text = 0xFFFBF6EA.toInt(), muted = 0xFFE3D8BC.toInt(),
      panel = 0x47000000, badge = if (gold) 0x991C1407.toInt() else 0x990B1426.toInt()
    )
  }

  /** Draws background [index] from its decoded [photoBitmap] (a plain tint until it is ready). */
  fun draw(canvas: Canvas, index: Int, width: Int, height: Int, photoBitmap: Bitmap?) {
    val w = width.toFloat()
    val h = height.toFloat()
    val gold = photo(index).gold
    if (photoBitmap == null) {
      canvas.drawColor(if (gold) GOLD_SHADOW else NAVY)
    } else {
      // crop to fill the card
      val scale = maxOf(w / photoBitmap.width, h / photoBitmap.height)
      val bw = photoBitmap.width * scale
      val bh = photoBitmap.height * scale
      val dst = RectF((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2)
      canvas.drawBitmap(photoBitmap, null, dst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    }
    // darker toward the bottom, where the ayah, tafsir and info line sit
    val tint = if (gold) {
      intArrayOf(withAlpha(0xFF281C08.toInt(), 77), withAlpha(0xFF3C2A0A.toInt(), 128), withAlpha(0xFF140E04.toInt(), 235))
    } else {
      intArrayOf(withAlpha(NAVY, 115), withAlpha(NAVY, 77), withAlpha(NAVY, 184), withAlpha(NAVY, 242))
    }
    val stops = if (gold) floatArrayOf(0f, 0.45f, 1f) else floatArrayOf(0f, 0.3f, 0.6f, 1f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = LinearGradient(0f, 0f, 0f, h, tint, stops, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w, h, paint)
  }

  /** An eight-pointed star (two squares turned 45° from each other) centred on [cx], [cy]. */
  fun star(cx: Float, cy: Float, outer: Float, inner: Float): Path {
    val path = Path()
    for (i in 0 until 16) {
      val radius = if (i % 2 == 0) outer else inner
      val angle = Math.PI / 8 * i - Math.PI / 2
      val x = cx + (radius * cos(angle)).toFloat()
      val y = cy + (radius * sin(angle)).toFloat()
      if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
  }

  private fun withAlpha(color: Int, alpha: Int): Int =
    (color and 0x00FFFFFF) or (alpha shl 24)
}
