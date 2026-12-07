package com.quran.labs.androidquran

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * Tasnim's interface is Persian only. Whatever the app language became (an old "Arabic mode"
 * choice, or "System default" picked from Android's app-language screen on an Arabic or English
 * phone), switch it back to Persian (which also gives Persian digits).
 *
 * Checked when the app starts and whenever any screen is created, so widgets, shortcuts,
 * notifications and deep links that skip [QuranDataActivity] are covered too.
 */
object TasnimPersianLocale {
  private const val PERSIAN = "fa"

  fun install(application: Application) {
    enforce()
    application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
      override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = enforce()
      override fun onActivityStarted(activity: Activity) = Unit
      override fun onActivityResumed(activity: Activity) = Unit
      override fun onActivityPaused(activity: Activity) = Unit
      override fun onActivityStopped(activity: Activity) = Unit
      override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
      override fun onActivityDestroyed(activity: Activity) = Unit
    })
  }

  private fun enforce() {
    if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != PERSIAN) {
      AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(PERSIAN))
    }
  }
}
