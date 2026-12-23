package com.quran.data.page.provider.indopak

import com.quran.data.source.PageSizeCalculator

internal class IndoPakPageSizeCalculator : PageSizeCalculator {

  override fun getWidthParameter() = "1280"

  override fun getTabletWidthParameter() = getWidthParameter()

  override fun setOverrideParameter(parameter: String) {
    // the pages come in one width only
  }
}
