package com.quran.labs.androidquran.ui.fragment

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.fragment.app.FragmentManager
import androidx.preference.PreferenceManager
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.quran.labs.androidquran.R

/**
 * Tasnim: what each color of the tajweed mushaf means. Opened from the mushaf menu while the pages
 * are in tajweed, and once by itself the first time the reader turns tajweed on. The colors are the
 * tajweed fonts' own (QPC V4, first palette), read from the fonts' CPAL table.
 */
class TajweedLegendSheet : BottomSheetDialogFragment() {

  private class Rule(@ColorRes val color: Int, @StringRes val name: Int, @StringRes val body: Int)

  override fun onCreateView(
    inflater: LayoutInflater,
    container: ViewGroup?,
    savedInstanceState: Bundle?
  ): View = inflater.inflate(R.layout.tasnim_tajweed_legend_sheet, container, false)

  override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    val rows = view.findViewById<LinearLayout>(R.id.tajweed_legend_rows)
    val inflater = LayoutInflater.from(view.context)
    RULES.forEach { rule ->
      val row = inflater.inflate(R.layout.tasnim_tajweed_legend_row, rows, false)
      row.findViewById<View>(R.id.tajweed_legend_dot).backgroundTintList =
        ColorStateList.valueOf(ContextCompat.getColor(view.context, rule.color))
      row.findViewById<TextView>(R.id.tajweed_legend_name).apply {
        setText(rule.name)
        setTextColor(ContextCompat.getColor(view.context, rule.color))
      }
      row.findViewById<TextView>(R.id.tajweed_legend_body).setText(rule.body)
      rows.addView(row)
    }
    view.findViewById<View>(R.id.tajweed_legend_close).apply {
      setOnClickListener { dismiss() }
      // TV: the remote starts on the close button
      requestFocus()
    }
  }

  override fun onStart() {
    super.onStart()
    val sheet = (dialog as? BottomSheetDialog)
      ?.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet) ?: return
    // the layout draws its own rounded background
    sheet.setBackgroundColor(Color.TRANSPARENT)
    BottomSheetBehavior.from(sheet).apply {
      state = BottomSheetBehavior.STATE_EXPANDED
      skipCollapsed = true
    }
  }

  companion object {
    const val TAG = "TajweedLegendSheet"
    private const val KEY_SEEN = "tasnim_tajweed_legend_seen"

    private val RULES = listOf(
      Rule(
        R.color.tasnim_tajweed_madd_lazim,
        R.string.tasnim_tajweed_madd_lazim,
        R.string.tasnim_tajweed_madd_lazim_body
      ),
      Rule(
        R.color.tasnim_tajweed_madd_wajib,
        R.string.tasnim_tajweed_madd_wajib,
        R.string.tasnim_tajweed_madd_wajib_body
      ),
      Rule(
        R.color.tasnim_tajweed_madd_jaiz,
        R.string.tasnim_tajweed_madd_jaiz,
        R.string.tasnim_tajweed_madd_jaiz_body
      ),
      Rule(
        R.color.tasnim_tajweed_madd_tabii,
        R.string.tasnim_tajweed_madd_tabii,
        R.string.tasnim_tajweed_madd_tabii_body
      ),
      Rule(
        R.color.tasnim_tajweed_ghunnah,
        R.string.tasnim_tajweed_ghunnah,
        R.string.tasnim_tajweed_ghunnah_body
      ),
      Rule(
        R.color.tasnim_tajweed_qalqalah,
        R.string.tasnim_tajweed_qalqalah,
        R.string.tasnim_tajweed_qalqalah_body
      ),
      Rule(
        R.color.tasnim_tajweed_tafkhim,
        R.string.tasnim_tajweed_tafkhim,
        R.string.tasnim_tajweed_tafkhim_body
      ),
      Rule(
        R.color.tasnim_tajweed_silent,
        R.string.tasnim_tajweed_silent,
        R.string.tasnim_tajweed_silent_body
      )
    )

    /** Shows the sheet unless it is already open. */
    fun show(fragmentManager: FragmentManager) {
      if (fragmentManager.findFragmentByTag(TAG) == null) {
        TajweedLegendSheet().show(fragmentManager, TAG)
      }
    }

    /** Shows the sheet the first time tajweed is on, never again after that. */
    fun showOnce(context: Context, fragmentManager: FragmentManager) {
      val preferences = PreferenceManager.getDefaultSharedPreferences(context)
      if (preferences.getBoolean(KEY_SEEN, false)) return
      preferences.edit { putBoolean(KEY_SEEN, true) }
      show(fragmentManager)
    }
  }
}
