package com.quran.labs.androidquran.feature.share

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat

/**
 * Which video qualities this phone's H.264 encoder can make. Some cheaper phones stop at
 * 1920 pixels, so the 1440-wide quality is offered only where every card size fits, upright or
 * turned (the exporter falls back to a turned picture when an encoder takes only landscape).
 */
object ShareVideoSupport {

  fun supported(): List<ShareVideoQuality> {
    val encoders = runCatching {
      MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { info ->
        info.isEncoder && info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) }
      }
    }.getOrDefault(emptyList())
    return ShareVideoQuality.entries.filter { quality ->
      // 1080 is what the app has always made: never hide it
      quality != ShareVideoQuality.HIGHEST || ShareAspect.entries.all { aspect ->
        fits(encoders, quality.width(aspect), quality.height(aspect))
      }
    }
  }

  private fun fits(encoders: List<MediaCodecInfo>, width: Int, height: Int): Boolean =
    encoders.any { info ->
      val caps = runCatching {
        info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC).videoCapabilities
      }.getOrNull() ?: return@any false
      caps.isSizeSupported(width, height) || caps.isSizeSupported(height, width)
    }
}
