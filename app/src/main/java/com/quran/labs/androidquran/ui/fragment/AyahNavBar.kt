package com.quran.labs.androidquran.ui.fragment

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.R
import com.quran.labs.androidquran.common.ui.core.Vazirmatn
import com.quran.labs.androidquran.util.QuranUtils

/**
 * The bar under the translation and tafsir text: one pill with «آیهٔ قبل», where the reader is
 * («آیهٔ ۳ از ۴۳») and «آیهٔ بعد». It has its own place under the text, so a long translation
 * never runs under it. Persian reads right to left: the previous ayah is on the right.
 */
@Composable
fun AyahNavBar(
  position: String?,
  hasPrevious: Boolean,
  hasNext: Boolean,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  modifier: Modifier = Modifier
) {
  val primary = colorResource(R.color.tasnim_primary)
  val onPrimary = colorResource(R.color.tasnim_on_primary)
  val gold = colorResource(R.color.tasnim_ayah_nav_arrow)
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    Column(modifier.fillMaxWidth()) {
      HorizontalDivider(thickness = 0.5.dp, color = colorResource(R.color.tasnim_border))
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 10.dp)
          .height(44.dp)
          .clip(RoundedCornerShape(22.dp))
          .background(primary),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        NavHalf("›", stringResource(R.string.tasnim_ayah_nav_previous), hasPrevious, gold, onPrimary,
          arrowFirst = true, onClick = onPrevious)
        Text(
          text = position.orEmpty(),
          color = onPrimary.copy(alpha = 0.8f),
          fontFamily = Vazirmatn,
          fontSize = 13.sp
        )
        NavHalf("‹", stringResource(R.string.tasnim_ayah_nav_next), hasNext, gold, onPrimary,
          arrowFirst = false, onClick = onNext)
      }
    }
  }
}

@Composable
private fun NavHalf(
  arrow: String,
  label: String,
  enabled: Boolean,
  arrowColor: androidx.compose.ui.graphics.Color,
  textColor: androidx.compose.ui.graphics.Color,
  arrowFirst: Boolean,
  onClick: () -> Unit
) {
  Box(
    modifier = Modifier
      .fillMaxHeight()
      .clickable(enabled = enabled, onClick = onClick)
      .alpha(if (enabled) 1f else 0.4f)
      .padding(horizontal = 16.dp),
    contentAlignment = Alignment.Center
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      val arrowText = @Composable {
        Text(arrow, color = arrowColor, fontSize = 22.sp, fontWeight = FontWeight.Medium)
      }
      if (arrowFirst) arrowText()
      Text(
        text = label,
        color = textColor,
        fontFamily = Vazirmatn,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(horizontal = 6.dp)
      )
      if (!arrowFirst) arrowText()
    }
  }
}

/** «آیهٔ ۳ از ۴۳», or «آیات ۳ تا ۵ از ۴۳» for a range in one sura. */
fun ayahNavPosition(context: Context, quranInfo: QuranInfo, start: SuraAyah, end: SuraAyah): String {
  val count = QuranUtils.getLocalizedNumber(quranInfo.getNumberOfAyahs(end.sura))
  return if (start == end || start.sura != end.sura) {
    context.getString(R.string.tasnim_ayah_nav_position, QuranUtils.getLocalizedNumber(end.ayah), count)
  } else {
    context.getString(
      R.string.tasnim_ayah_nav_range,
      QuranUtils.getLocalizedNumber(start.ayah),
      QuranUtils.getLocalizedNumber(end.ayah),
      count
    )
  }
}

/** Not before the Quran's first ayah, nor after its last. */
fun hasPreviousAyah(end: SuraAyah?) = end != null && !(end.sura == 1 && end.ayah == 1)

fun hasNextAyah(quranInfo: QuranInfo, end: SuraAyah?) =
  end != null && !(end.sura == 114 && end.ayah == quranInfo.getNumberOfAyahs(114))
