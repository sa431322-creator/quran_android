package com.quran.labs.androidquran.view

import android.content.Context
import android.graphics.PointF
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.content.ContextCompat
import com.quran.labs.androidquran.ui.helpers.AyahSelectedListener
import com.quran.labs.androidquran.ui.util.PageController
import com.quran.labs.androidquran.util.QuranSettings
import com.quran.labs.androidquran.common.ui.core.isTv
import kotlin.math.hypot

/**
 * Layout class for a single Arabic page of the Quran, with margins/background.
 * <p>
 * Note that the image of the Quran page to be displayed is set by users of this class by calling
 * {@link #getImageView()} and calling the appropriate methods on that view.
 */
open class QuranImagePageLayout(context: Context) : QuranPageLayout(context) {

  private lateinit var imageView: HighlightingImageView
  private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
  private var longPressPoint: PointF? = null
  private var isDragging = false

  init {
    this.initialize()
    imageView.setFramed(isFramed)
    imageView.setPageInfoHidden(isPrintWithOwnFrame())
  }

  // the mushaf's page in its ornamental frame (a single portrait page)
  override fun shouldShowFrame(): Boolean = true

  override fun isPrintWithOwnFrame(): Boolean = QuranSettings.getInstance(context).isIndoPakPrint

  override fun generateContentView(context: Context, isLandscape: Boolean): View {
    imageView = HighlightingImageView(context).apply {
      adjustViewBounds = true
      setIsScrollable(isLandscape && shouldWrapWithScrollView(), isLandscape)
    }
    return imageView
  }

  override fun updateView(quranSettings: QuranSettings) {
    super.updateView(quranSettings)
    // the day paper behind the image, as QuranPageLayout draws it
    imageView.setPagePaperColor(
      if (quranSettings.isLightPage && quranSettings.useOldBackground()) {
        ContextCompat.getColor(context, com.quran.mobile.feature.pagetheme.R.color.page_background)
      } else {
        quranSettings.dayPageBackgroundColor
      }
    )
    imageView.setNightMode(
      quranSettings.isNightMode,
      quranSettings.pageTextBrightness,
      quranSettings.nightModeBackgroundBrightness
    )
  }

  override fun setPageController(controller: PageController?, pageNumber: Int, skips: Int) {
    super.setPageController(controller, pageNumber, skips)
    val gestureDetector = GestureDetector(context, PageGestureDetector())
    val gestureListener = OnTouchListener { _, event ->
      handleLongPressDrag(event)
      gestureDetector.onTouchEvent(event)
    }
    imageView.setOnTouchListener(gestureListener)
    imageView.isClickable = true
    imageView.isLongClickable = true
    // TV: a clickable image would take the remote's focus from the pager, and with it the center
    // key (the bars) and the first press of an arrow
    if (context.isTv()) imageView.isFocusable = false
  }

  fun getImageView(): HighlightingImageView = imageView

  // GestureDetector doesn't report any movement after a long press
  private fun handleLongPressDrag(event: MotionEvent) {
    val start = longPressPoint ?: return
    when (event.actionMasked) {
      MotionEvent.ACTION_MOVE -> {
        isDragging = isDragging || hypot(event.x - start.x, event.y - start.y) > touchSlop
        if (isDragging) {
          pageController.handleTouchEvent(
            event,
            AyahSelectedListener.EventType.LONG_PRESS_DRAG,
            pageNumber
          )
        }
      }
      MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
        longPressPoint = null
        isDragging = false
        pageController.handleTouchEvent(
          event,
          AyahSelectedListener.EventType.LONG_PRESS_END,
          pageNumber
        )
      }
    }
  }

  inner class PageGestureDetector : GestureDetector.SimpleOnGestureListener() {
    override fun onDown(e: MotionEvent): Boolean = true

    override fun onSingleTapUp(event: MotionEvent): Boolean {
      return pageController.handleTouchEvent(
        event,
        AyahSelectedListener.EventType.SINGLE_TAP,
        pageNumber
      )
    }

    override fun onDoubleTap(event: MotionEvent): Boolean {
      return pageController.handleTouchEvent(
        event,
        AyahSelectedListener.EventType.DOUBLE_TAP,
        pageNumber
      )
    }

    override fun onLongPress(event: MotionEvent) {
      longPressPoint = PointF(event.x, event.y)
      imageView.parent.requestDisallowInterceptTouchEvent(true)
      pageController.handleTouchEvent(
        event,
        AyahSelectedListener.EventType.LONG_PRESS,
        pageNumber
      )
    }
  }
}
