package com.quran.labs.androidquran.pages.common.madani.upgrade

import android.content.Context
import com.quran.common.upgrade.PreferencesUpgrade
import com.quran.data.dao.Settings
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

class MadaniPreferencesUpgrade @Inject constructor(private val settings: Settings): PreferencesUpgrade {

  private val scope = MainScope()

  override fun upgrade(context: Context, from: Int, to: Int): Boolean {
    scope.launch(Dispatchers.Main.immediate) {
      // Tasnim: the old "Arabic mode" migration is gone; the interface is Persian only.
      if (from <= 3441) {
        settings.setAyahTextSize(settings.translationTextSize())
      }
    }
    return true
  }
}
