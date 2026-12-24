package com.quran.labs.androidquran.ui

import android.Manifest
import android.app.SearchManager
import android.content.ComponentName
import android.content.DialogInterface
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.preference.PreferenceManager
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.FrameLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewpager.widget.NonRestoringViewPager
import androidx.viewpager.widget.ViewPager
import androidx.viewpager.widget.ViewPager.OnPageChangeListener
import androidx.viewpager.widget.ViewPager.SimpleOnPageChangeListener
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import com.quran.data.page.provider.indopak.IndoPakPageProvider
import com.quran.labs.androidquran.pages.data.indopak.IndoPakDataSource
import com.quran.labs.androidquran.pages.data.madaniv2.MadaniV2DataSource
import com.quran.data.page.provider.madani.MadaniV2PageProvider
import com.quran.data.core.QuranInfo
import com.quran.data.dao.BookmarksDao
import com.quran.data.model.Page
import com.quran.data.model.SuraAyah
import com.quran.data.model.bookmark.ReadingBookmarkTarget
import com.quran.data.model.selection.AyahSelection
import com.quran.data.model.selection.SelectionIndicator
import com.quran.data.model.selection.SelectionRectangle
import com.quran.data.model.selection.endSuraAyah
import com.quran.data.model.selection.selectionIndicator
import com.quran.data.model.selection.startSuraAyah
import com.quran.data.model.selection.withXScroll
import com.quran.labs.androidquran.common.ui.core.isTv
import com.quran.labs.androidquran.tasnim.TasnimTvMushaf
import com.quran.labs.androidquran.BuildConfig
import com.quran.labs.androidquran.HelpActivity
import com.quran.labs.androidquran.QuranApplication
import com.quran.labs.androidquran.QuranPreferenceActivity
import com.quran.labs.androidquran.R
import com.quran.labs.androidquran.SearchActivity
import com.quran.labs.androidquran.common.audio.model.QariItem
import com.quran.labs.androidquran.common.audio.model.QariItem.Companion.fromQari
import com.quran.labs.androidquran.common.audio.model.playback.AudioRequest
import com.quran.labs.androidquran.common.audio.repository.AudioStatusRepository
import com.quran.labs.androidquran.common.audio.repository.CurrentQariManager
import com.quran.labs.androidquran.common.ui.core.BottomToastHost
import com.quran.labs.androidquran.data.Constants
import com.quran.labs.androidquran.data.QuranDataProvider
import com.quran.labs.androidquran.data.QuranDisplayData
import com.quran.labs.androidquran.di.component.activity.PagerActivityComponent
import com.quran.labs.androidquran.feature.reading.bridge.AudioStatusRepositoryBridge
import com.quran.labs.androidquran.feature.reading.bridge.DownloadBridge
import com.quran.labs.androidquran.feature.reading.bridge.ReadingEventPresenterBridge
import com.quran.labs.androidquran.feature.reading.presenter.AudioPresenter
import com.quran.labs.androidquran.feature.reading.presenter.AudioPresenterScreen
import com.quran.labs.androidquran.feature.reading.presenter.ReadingBookmarkChange
import com.quran.labs.androidquran.feature.reading.presenter.ReadingBookmarkPresenter
import com.quran.labs.androidquran.feature.reading.presenter.RecentPagePresenter
import com.quran.labs.androidquran.feature.reading.presenter.recitation.PagerActivityRecitationPresenter
import com.quran.labs.androidquran.model.bookmark.LegacyBookmarksMigrator
import com.quran.labs.androidquran.presenter.data.QuranEventLogger
import com.quran.labs.androidquran.presenter.translationlist.TranslationListPresenter
import com.quran.labs.androidquran.service.AudioService
import com.quran.labs.androidquran.service.QuranDownloadService
import com.quran.labs.androidquran.service.util.PermissionUtil.buildPostPermissionDialog
import com.quran.labs.androidquran.service.util.PermissionUtil.canRequestPostNotificationPermission
import com.quran.labs.androidquran.service.util.PermissionUtil.havePostNotificationPermission
import com.quran.labs.androidquran.service.util.ServiceIntentHelper.getDownloadIntent
import com.quran.labs.androidquran.ui.fragment.AddTagDialog
import com.quran.labs.androidquran.ui.fragment.AyahShareSheet
import com.quran.labs.androidquran.feature.share.ShareComposerActivity
import com.quran.labs.androidquran.ui.fragment.JumpFragment
import com.quran.labs.androidquran.ui.fragment.SuraJumpSheet
import com.quran.labs.androidquran.ui.fragment.TabletFragment
import com.quran.labs.androidquran.ui.fragment.TajweedLegendSheet
import com.quran.labs.androidquran.ui.fragment.TagBookmarkDialog.OnBookmarkTagsUpdateListener
import com.quran.labs.androidquran.ui.fragment.TranslationFragment
import com.quran.labs.androidquran.ui.helpers.AyahSelectedListener
import com.quran.labs.androidquran.ui.helpers.AyahTracker
import com.quran.labs.androidquran.ui.helpers.JumpDestination
import com.quran.labs.androidquran.ui.helpers.QuranDisplayHelper
import com.quran.labs.androidquran.ui.helpers.QuranNavigator
import com.quran.labs.androidquran.ui.helpers.QuranPage
import com.quran.labs.androidquran.ui.helpers.QuranPageAdapter
import com.quran.labs.androidquran.ui.helpers.SlidingPagerAdapter
import com.quran.labs.androidquran.ui.listener.AudioBarListener
import com.quran.labs.androidquran.ui.cards.AyahCardsActions
import com.quran.labs.androidquran.ui.cards.ReaderAyahCards
import com.quran.labs.androidquran.ui.mushaf.ReaderScrollPages
import com.quran.labs.androidquran.ui.mushaf.ScrollPagesActions
import com.quran.labs.androidquran.ui.mushaf.TextMushaf
import com.quran.labs.androidquran.ui.readingbookmark.createReadingBookmarkToastView
import com.quran.labs.androidquran.ui.util.ToastCompat.makeText
import com.quran.labs.androidquran.ui.util.TranslationsSpinnerAdapter
import com.quran.labs.androidquran.util.AudioUtils
import com.quran.labs.androidquran.util.OrientationLockUtils
import com.quran.labs.androidquran.util.QuranFileUtils
import com.quran.labs.androidquran.util.QuranScreenInfo
import com.quran.labs.androidquran.util.QuranSettings
import com.quran.labs.androidquran.util.ShareUtil
import com.quran.labs.androidquran.util.QuranUtils
import com.quran.labs.androidquran.view.IconPageIndicator
import com.quran.labs.androidquran.view.PageFrameHost
import com.quran.labs.androidquran.ui.mushaf.MushafMenuActions
import com.quran.labs.androidquran.ui.mushaf.MushafMenuState
import com.quran.labs.androidquran.ui.mushaf.MushafMenuView
import com.quran.mobile.feature.pagetheme.PageTheme
import com.quran.mobile.feature.pagetheme.PageThemeConstants
import com.quran.labs.androidquran.view.QuranSpinner
import com.quran.labs.androidquran.view.SlidingUpPanelLayout
import com.quran.mobile.common.download.DownloadInfoStreams
import com.quran.mobile.feature.mushaf.data.MushafEdition
import com.quran.mobile.feature.mushaf.data.ayahKey
import com.quran.mobile.feature.mushaf.data.ayahKeyAyah
import com.quran.mobile.feature.mushaf.data.ayahKeySura
import com.quran.mobile.feature.mushaf.ui.MushafAyahBounds
import com.quran.mobile.feature.mushaf.ui.MushafPageLabels
import com.quran.mobile.persiantafsir.data.PersianTafsirRepository
import com.quran.mobile.di.AyahActionFragmentProvider
import com.quran.mobile.di.QuranReadingActivityComponent
import com.quran.mobile.di.QuranReadingActivityComponentProvider
import com.quran.mobile.di.QuranReadingPageComponent
import com.quran.mobile.di.QuranReadingPageComponentProvider
import com.quran.mobile.feature.audiobar.AudioBarInjector
import com.quran.mobile.feature.audiobar.AudioBarWrapper
import com.quran.mobile.feature.audiobar.presenter.AudioBarEventRepository
import com.quran.mobile.feature.ayahbookmark.AyahBookmarkWrapper
import com.quran.mobile.feature.ayahbookmark.di.AyahBookmarkWrapperInjector
import com.quran.mobile.feature.ayahbookmark.readingbookmark.ReadingBookmarkSheetWrapper
import com.quran.mobile.feature.ayahbookmark.readingbookmark.di.ReadingBookmarkSheetWrapperInjector
import com.quran.mobile.feature.ayahmenu.AyahMenuAction
import com.quran.mobile.feature.ayahmenu.AyahMenuWrapper
import com.quran.mobile.feature.ayahmenu.PageBookmarkWrapper
import com.quran.mobile.feature.pagetheme.PageThemeSheetWrapper
import com.quran.mobile.feature.qarilist.QariListWrapper
import com.quran.mobile.feature.qarilist.di.QariListWrapperInjector
import com.quran.mobile.feature.share.AyahShareText
import com.quran.mobile.feature.share.AyahSharer
import com.quran.mobile.feature.share.R as ShareR
import com.quran.mobile.feature.sync.SignInReminder
import com.quran.mobile.translation.model.LocalTranslation
import com.quran.mobile.translation.verse.QuranAyahInfo
import com.quran.page.common.data.QuranNaming
import com.quran.page.common.factory.PageViewFactoryProvider
import com.quran.reading.common.ReadingEventPresenter
import dev.zacsweers.metro.Inject
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.disposables.CompositeDisposable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.lang.ref.WeakReference
import java.util.concurrent.CancellationException
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import androidx.core.view.doOnLayout

/**
 * Activity that displays the Quran (in Arabic or translation mode).
 *
 *
 * Essentially, this activity consists of a [ViewPager] of Quran pages (using [ ]).
 * [AudioService] is used to handle playing audio, and this is synced with
 * the display of the Quran.
 */
class PagerActivity : AppCompatActivity(), AudioBarListener, OnBookmarkTagsUpdateListener,
  AyahSelectedListener, JumpDestination, QuranReadingActivityComponentProvider,
  QuranReadingPageComponentProvider, QariListWrapperInjector,
  AudioBarInjector, AyahBookmarkWrapperInjector, ReadingBookmarkSheetWrapperInjector,
  ActivityCompat.OnRequestPermissionsResultCallback, AudioPresenterScreen,
  ReadingBookmarkPresenter.Screen, SuraJumpSheet.Host, AyahShareSheet.Host, PageFrameHost,
  com.quran.labs.androidquran.ui.translation.TranslationAyahActions {
  private var lastPopupTime: Long = 0
  private var isActionBarHidden = true
  private var shouldReconnect = false
  private var showingTranslation = false
  private var needsPermissionToDownloadOver3g = true
  private var promptDialog: AlertDialog? = null
  private var isDualPages = false
  private var promptedForExtraDownload = false
  private var isFoldableDeviceOpenAndVertical = false

  private var readingBookmarkToastView: View? = null
  private val bottomToastHost by lazy { BottomToastHost(this, audioStatusBar) }

  private var translationNames: Array<String> = emptyArray()
  private var translations: List<LocalTranslation>? = null
  private var activeTranslationsFilesNames: Set<String?>? = null
  private var translationsSpinnerAdapter: TranslationsSpinnerAdapter? = null

  private lateinit var audioStatusBar: AudioBarWrapper
  private lateinit var viewPager: ViewPager
  private val themePreferencesListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
    if (key in PAGE_COLOR_PREFERENCES) {
      refreshQuranPages()
      if (ayahCards.isShowing) updateAyahCardsSettings()
      if (scrollPages.isShowing) updateScrollPagesSettings()
    } else if (key in TEXT_SIZE_PREFERENCES) {
      // the ayah and translation text sizes: the translation pages, the cards and the panel
      refreshQuranPages()
      if (ayahCards.isShowing) updateAyahCardsSettings()
      supportFragmentManager.fragments
        .filterIsInstance<com.quran.labs.androidquran.ui.fragment.AyahActionFragment>()
        .forEach { it.onTextSizeChanged() }
    }
  }
  private lateinit var pagerAdapter: QuranPageAdapter
  private lateinit var slidingPanel: SlidingUpPanelLayout
  private lateinit var slidingPager: ViewPager
  private lateinit var slidingPagerAdapter: SlidingPagerAdapter
  private lateinit var translationsSpinner: QuranSpinner
  private lateinit var overlay: FrameLayout
  private lateinit var toolBarArea: View

  // the ayah cards (Phase 2 of docs/text-mushaf/PLAN.md), over the pages
  private val ayahCards by lazy {
    ReaderAyahCards({ viewPager }, { sura -> quranDisplayData.getSuraName(this, sura, true) }, AyahCardsHandler())
  }

  // the text pages one under the other: read scrolling, or moving on their own (auto-scroll)
  private val scrollPages by lazy {
    ReaderScrollPages(
      pages = { viewPager },
      labels = { page ->
        MushafPageLabels(
          suraName = quranDisplayData.getSuraNameFromPage(this, page, true),
          juz = quranDisplayData.getJuzDisplayStringForPage(this, page),
          pageNumber = QuranUtils.getLocalizedNumber(page)
        )
      },
      suraName = { sura -> quranDisplayData.getSuraName(this, sura, true) },
      actions = ScrollPagesHandler()
    )
  }

  private lateinit var pageSliderArea: View
  private lateinit var pageSlider: SeekBar
  private lateinit var pageSliderBubble: TextView
  private var isDraggingPageSlider = false

  private var requestPermissionLauncher: ActivityResultLauncher<String>? = null

  private var isSplitScreen = false

  private lateinit var onClearAyahModeBackCallback: OnBackPressedCallback
  private val tvBarsBackCallback = TasnimTvMushaf.barsBackCallback { toggleActionBarVisibility(false) }
  private lateinit var onAyahCardsBackCallback: OnBackPressedCallback
  private lateinit var onAutoScrollBackCallback: OnBackPressedCallback
  private var persianTextJob: Job? = null
  private lateinit var onShowingTranslationBackCallback: OnBackPressedCallback
  private lateinit var onEndSessionBackCallback: OnBackPressedCallback

  private var lastSelectedTranslationAyah: QuranAyahInfo? = null

  @Inject lateinit var quranNavigator: QuranNavigator

  @Inject lateinit var bookmarksDao: BookmarksDao
  @Inject lateinit var recentPagePresenter: RecentPagePresenter
  @Inject lateinit var readingBookmarkPresenter: ReadingBookmarkPresenter
  @Inject lateinit var legacyBookmarksMigrator: LegacyBookmarksMigrator
  @Inject lateinit var signInReminder: SignInReminder
  @Inject lateinit var quranSettings: QuranSettings
  @Inject lateinit var quranNaming: QuranNaming
  @Inject lateinit var quranScreenInfo: QuranScreenInfo
  @Inject lateinit var shareUtil: ShareUtil
  @Inject lateinit var shareAnalytics: com.quran.labs.androidquran.feature.share.ShareAnalytics
  @Inject lateinit var ayahSharer: AyahSharer
  @Inject lateinit var audioUtils: AudioUtils
  @Inject override lateinit var quranDisplayData: QuranDisplayData
  @Inject override lateinit var quranInfo: QuranInfo
  @Inject lateinit var quranFileUtils: QuranFileUtils
  @Inject lateinit var audioPresenter: AudioPresenter
  @Inject lateinit var quranEventLogger: QuranEventLogger
  @Inject lateinit var audioStatusRepository: AudioStatusRepository
  @Inject lateinit var persianTafsirRepository: PersianTafsirRepository
  @Inject lateinit var readingEventPresenter: ReadingEventPresenter
  @Inject lateinit var pageProviderFactoryProvider: PageViewFactoryProvider
  @Inject lateinit var additionalAyahPanels: Set<@JvmSuppressWildcards AyahActionFragmentProvider>
  @Inject lateinit var pagerActivityRecitationPresenter: PagerActivityRecitationPresenter
  @Inject lateinit var translationListPresenter: TranslationListPresenter
  @Inject lateinit var audioBarEventRepository: AudioBarEventRepository
  @Inject lateinit var downloadInfoStreams: DownloadInfoStreams
  @Inject lateinit var qariManager: CurrentQariManager
  @Inject lateinit var downloadBridge: DownloadBridge

  private lateinit var audioStatusRepositoryBridge: AudioStatusRepositoryBridge
  private lateinit var readingEventPresenterBridge: ReadingEventPresenterBridge
  private lateinit var windowInsetsController: WindowInsetsControllerCompat

  private var translationJob: Job? = null
  private lateinit var compositeDisposable: CompositeDisposable
  private val foregroundDisposable = CompositeDisposable()
  private val scope = MainScope()

  /**
   * The page last asked for. With two pages on the screen the pager only knows their pair, so the
   * scrolling pages, which show one page at a time, start from this one.
   */
  private var requestedPage = 0

  /** The scrolling pages moving to another page, which may be in the pair the pager is on. */
  private val scrolledPages =
    MutableSharedFlow<Int>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

  val pagerActivityComponent: PagerActivityComponent by lazy {
    (application as QuranApplication)
      .applicationComponent
      .activityComponentFactory()
      .generate(this)
      .pagerActivityComponentFactory()
      .generate(this)
  }

  private val handler = PagerHandler(this)

  private class PagerHandler(activity: PagerActivity) : Handler(Looper.getMainLooper()) {
    private val activity = WeakReference(activity)

    override fun handleMessage(msg: Message) {
      val activity = activity.get()
      if (activity != null) {
        if (msg.what == MSG_HIDE_ACTIONBAR) {
          // TV: not while the remote is in the bars (phase 4)
          if (!activity.isTv() || TasnimTvMushaf.mayAutoHide(activity.currentFocus, activity.tvReadingSurface())) {
            activity.toggleActionBarVisibility(false)
          }
        } else {
          super.handleMessage(msg)
        }
      }
    }
  }

  public override fun onCreate(savedInstanceState: Bundle?) {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    super.onCreate(savedInstanceState)

    // field injection
    pagerActivityComponent.inject(this)

    isFoldableDeviceOpenAndVertical =
      savedInstanceState?.getBoolean(LAST_FOLDING_STATE, isFoldableDeviceOpenAndVertical)
        ?: isFoldableDeviceOpenAndVertical

    lifecycleScope.launch {
      lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
        WindowInfoTracker.getOrCreate(this@PagerActivity)
          .windowLayoutInfo(this@PagerActivity)
          .map { it.displayFeatures }
          .collectLatest {
            val foldingFeatures = it.filterIsInstance<FoldingFeature>().firstOrNull()
            if (foldingFeatures != null) {
              val localState =
                foldingFeatures.orientation == FoldingFeature.Orientation.VERTICAL &&
                    (foldingFeatures.state == FoldingFeature.State.FLAT || foldingFeatures.state == FoldingFeature.State.HALF_OPENED)
              if (isFoldableDeviceOpenAndVertical != localState) {
                isFoldableDeviceOpenAndVertical = localState
                updateDualPageMode()
              }
            } else if (isFoldableDeviceOpenAndVertical) {
              // this else case suggests that the device is not open and vertical, otherwise
              // we'd have some information given via the folding features.
              isFoldableDeviceOpenAndVertical = false
              updateDualPageMode()
            }
          }
      }
    }

    setContentView(R.layout.quran_page_activity_slider)

    val lightStatusBar = resources.getBoolean(R.bool.light_navigation_bar)
    windowInsetsController = WindowInsetsControllerCompat(
      window, findViewById<ViewGroup>(R.id.sliding_panel)
    ).apply {
      isAppearanceLightStatusBars = lightStatusBar
      isAppearanceLightNavigationBars = lightStatusBar
    }
    registerBackPressedCallbacks()
    initialize(savedInstanceState)
    requestPermissionLauncher =
      registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean? ->
        audioPresenter.onPostNotificationsPermissionResponse(
          isGranted!!
        )
      }

    // read the list of translations
    requestTranslationsList()

    downloadBridge.subscribeToDownloads {
      onDownloadSuccess()
    }

  }

  private fun updateDualPageMode() {
    val lastIsDualPages = isDualPages
    val nextIsDualPages = QuranUtils.isDualPages(this, quranScreenInfo, isFoldableDeviceOpenAndVertical)
    if (lastIsDualPages != nextIsDualPages) {
      // due to the conversion after setting the adapter, we need this page to be
      // the page _before_ we switched from dual to single or vice versa. otherwise,
      // we end up double-converting the page.
      //
      // might be worth trying later to undo this and just remove the conversion below.
      val page = currentPage
      readingEventPresenterBridge.clearMenuForSelection()
      isDualPages = nextIsDualPages

      pagerAdapter = QuranPageAdapter(
        supportFragmentManager,
        isDualPages,
        showingTranslation,
        quranInfo,
        isSplitScreen,
        pageProviderFactoryProvider.providePageViewFactory(quranSettings.pageType)
      )
      viewPager.adapter = pagerAdapter
      // when going from two page per screen to one or vice versa, we adjust the page number,
      // such that the first page is always selected (the scrolling pages are on one exact page).
      val curPage = if (scrollPages.isShowing) {
        page
      } else if (isDualPageVisible) {
        quranInfo.mapSinglePageToDualPage(page)
      } else {
        quranInfo.mapDualPageToSinglePage(page)
      }

      val pageIndex = quranInfo.getPositionFromPage(curPage, isDualPageVisible)
      viewPager.setCurrentItem(pageIndex)
      supportInvalidateOptionsMenu()
    }
  }

  private fun initialize(savedInstanceState: Bundle?) {
    var shouldAdjustPageNumber = false
    isDualPages = QuranUtils.isDualPages(this, quranScreenInfo, isFoldableDeviceOpenAndVertical)
    isSplitScreen = quranSettings.isQuranSplitWithTranslation
    audioStatusRepositoryBridge = AudioStatusRepositoryBridge(
      audioStatusRepository,
      audioBarEventRepository,
      { suraAyah: SuraAyah? ->
        onAudioPlaybackAyahChanged(suraAyah)
      },
      this,
      pagerActivityRecitationPresenter
    )
    readingEventPresenterBridge = ReadingEventPresenterBridge(
      readingEventPresenter,
      {
        onPageClicked()
      },
      handleSelection = { ayahSelection: AyahSelection ->
        onAyahSelectionChanged(ayahSelection)
      }
    )

    // remove the window background to avoid overdraw. note that, per Romain's blog, this is
    // acceptable (as long as we don't set the background color to null in the theme, since
    // that is used to generate preview windows).
    window.setBackgroundDrawable(null)

    var page = -1
    isActionBarHidden = true
    if (savedInstanceState != null) {
      // a restored reader skips QuranDataActivity
      lifecycleScope.launch { legacyBookmarksMigrator.migrateIfNeeded() }
      Timber.d("non-null saved instance state!")
      page = savedInstanceState.getInt(LAST_READ_PAGE, -1)
      recentPagePresenter.restoreSessionId(savedInstanceState.getString(LAST_READING_SESSION_ID))
      showingTranslation = savedInstanceState
        .getBoolean(LAST_READING_MODE_IS_TRANSLATION, false)
      if (savedInstanceState.containsKey(LAST_ACTIONBAR_STATE)) {
        isActionBarHidden = !savedInstanceState.getBoolean(LAST_ACTIONBAR_STATE)
      }
      val lastWasDualPages = savedInstanceState.getBoolean(LAST_WAS_DUAL_PAGES, isDualPages)
      shouldAdjustPageNumber = (lastWasDualPages != isDualPages)
    } else {
      val intent = intent
      val extras = intent.extras
      if (extras != null) {
        page = extras.getInt("page", Constants.PAGES_FIRST)
        showingTranslation =
          extras.getBoolean(EXTRA_JUMP_TO_TRANSLATION, showingTranslation)
        val highlightedSura = extras.getInt(EXTRA_HIGHLIGHT_SURA, -1)
        val highlightedAyah = extras.getInt(EXTRA_HIGHLIGHT_AYAH, -1)

        if (highlightedSura > -1 && highlightedAyah > -1) {
          readingEventPresenterBridge.setSelection(
            highlightedSura,
            highlightedAyah,
            true
          )
        }
      }
    }
    onShowingTranslationBackCallback.isEnabled = showingTranslation

    compositeDisposable = CompositeDisposable()

    audioStatusBar = findViewById(R.id.audio_area)

    toolBarArea = findViewById(R.id.toolbar_area)
    translationsSpinner = findViewById(R.id.spinner)
    overlay = findViewById(R.id.overlay)

    ViewCompat.setOnApplyWindowInsetsListener(toolBarArea) { view, windowInsets ->
      val insets = windowInsets.getInsets(
        WindowInsetsCompat.Type.statusBars() or
            WindowInsetsCompat.Type.displayCutout() or
            WindowInsetsCompat.Type.navigationBars()
      )
      view.updatePadding(insets.left, insets.top, insets.right, 0)
      windowInsets
    }

    val toolbar = findViewById<Toolbar>(R.id.toolbar)
    setSupportActionBar(toolbar)

    supportActionBar?.setDisplayShowHomeEnabled(true)
    supportActionBar?.setDisplayHomeAsUpEnabled(true)
    // tapping the sura name opens the sura / juz list
    toolbar.setOnClickListener { showSuraJumpSheet() }
    // a reader already on tajweed (from before the colors guide existed) sees it once too
    if (savedInstanceState == null && pagesMode() == ReaderMode.TAJWEED) {
      handler.post { TajweedLegendSheet.showOnce(this, supportFragmentManager) }
    }

    initAyahActionPanel()
    if (savedInstanceState?.getBoolean(LAST_SHOWING_AYAH_CARDS) == true) {
      // after onCreate (the pages are set up below) and once the bars are laid out, for the
      // cards' insets
      handler.post { toolBarArea.doOnLayout { openAyahCards() } }
    }
    if (savedInstanceState?.getBoolean(LAST_AUTO_SCROLLING) == true) {
      // after onCreate (the pages are set up below): carries on from the page it had reached
      handler.post { startAutoScroll() }
    }

    if (showingTranslation && translationNames.isNotEmpty()) {
      updateActionBarSpinner()
    } else {
      updateActionBarTitle(page)
    }

    lastPopupTime = System.currentTimeMillis()
    pagerAdapter = QuranPageAdapter(
      supportFragmentManager,
      isDualPages,
      showingTranslation,
      quranInfo,
      isSplitScreen,
      pageProviderFactoryProvider.providePageViewFactory(quranSettings.pageType)
    )
    findViewById<AyahMenuWrapper>(R.id.ayah_menu).bind(this, BuildConfig.FLAVOR != "qaloon", ::onAyahMenuAction)

    val nonRestoringViewPager = findViewById<NonRestoringViewPager>(R.id.quran_pager)
    nonRestoringViewPager.setIsDualPagesInLandscape(
      QuranUtils.isDualPagesInLandscape(this, quranScreenInfo)
    )

    viewPager = nonRestoringViewPager
    viewPager.setAdapter(pagerAdapter)

    val onPageChangeListener: OnPageChangeListener = object : OnPageChangeListener {
      override fun onPageScrollStateChanged(state: Int) {
      }

      override fun onPageScrolled(
        position: Int,
        positionOffset: Float,
        positionOffsetPixels: Int
      ) {
        val currentSelection = readingEventPresenter.currentAyahSelection()
        val selectionIndicator =
          currentSelection.selectionIndicator()
        val suraAyah = currentSelection.startSuraAyah()
        if (selectionIndicator !== SelectionIndicator.None && selectionIndicator !== SelectionIndicator.ScrollOnly && suraAyah != null) {
          val startPage = quranInfo.getPageFromSuraAyah(suraAyah.sura, suraAyah.ayah)
          val barPos = quranInfo.getPositionFromPage(startPage, isDualPageVisible)
          if (abs(barPos - position) <= 1) {
            val offset = (barPos - position) * viewPager.width - positionOffsetPixels
            readingEventPresenterBridge.withSelectionIndicator(selectionIndicator.withXScroll(offset.toFloat()))
          } else {
            readingEventPresenterBridge.clearSelectedAyah()
          }
        }
      }

      override fun onPageSelected(position: Int) {
        Timber.d("onPageSelected(): %d", position)
        val page = readerPageAt(position)

        if (quranSettings.shouldDisplayMarkerPopup()) {
          lastPopupTime = QuranDisplayHelper.displayMarkerPopup(
            this@PagerActivity, quranInfo, page, isDualPageVisible, lastPopupTime
          )
        }

        if (!showingTranslation) {
          updateActionBarTitle(page)
        } else {
          refreshActionBarSpinner()
        }
        updatePageSlider(page)

        // If we're more than 1 page away from ayah selection end ayah mode
        val suraAyah: SuraAyah? = selectionStart
        if (suraAyah != null) {
          val startPage = quranInfo.getPageFromSuraAyah(suraAyah.sura, suraAyah.ayah)
          val ayahPos = quranInfo.getPositionFromPage(startPage, isDualPageVisible)
          if (abs((ayahPos - position).toDouble()) > 1) {
            endAyahMode()
          }
        }

        // the reader went to another page by other means (a jump, the recitation): the
        // scrolling pages follow. Their own page is already this one when they brought it here
        if (scrollPages.isShowing &&
          quranInfo.getPositionFromPage(scrollPages.state.currentPage, isDualPageVisible) != position
        ) {
          scrollPages.showPage(page)
        }
      }
    }
    viewPager.addOnPageChangeListener(onPageChangeListener)
    initPageSlider()

    setUiVisibilityListener()
    audioStatusBar.visibility = View.VISIBLE
    toggleActionBarVisibility(true)

    requestedPage = page
    // the page saved by the scrolling pages is the exact one
    if (shouldAdjustPageNumber && !ReaderScrollPages.isScrollReading(this)) {
      // when going from two page per screen to one or vice versa, we adjust the page number,
      // such that the first page is always selected.
      val curPage = if (isDualPageVisible) {
        quranInfo.mapSinglePageToDualPage(page)
      } else {
        quranInfo.mapDualPageToSinglePage(page)
      }
      page = curPage
    }

    val pageIndex = quranInfo.getPositionFromPage(page, isDualPageVisible)
    viewPager.setCurrentItem(pageIndex)
    updatePageSlider(page)
    if (page == 0) {
      onPageChangeListener.onPageSelected(0)
    }

    // just got created, need to reconnect to service
    shouldReconnect = true

    // enforce orientation lock
    if (quranSettings.isLockOrientation &&
      OrientationLockUtils.isOrientationLockSupported(resources.configuration)
    ) {
      val current = resources.configuration.orientation
      if (quranSettings.isLandscapeOrientation) {
        if (current == Configuration.ORIENTATION_PORTRAIT) {
          requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
          return
        }
      } else if (current == Configuration.ORIENTATION_LANDSCAPE) {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        return
      }
    }

    quranEventLogger.logAnalytics(isDualPages, showingTranslation, isSplitScreen)

    // Setup recitation (if enabled)
    pagerActivityRecitationPresenter.bind(
      this, PagerActivityRecitationPresenter.Bridge(
        { isDualPageVisible },
        { currentPage },
        { ayah: SuraAyah -> ensurePage(ayah.sura, ayah.ayah) },
        { sliderPage: Int ->
          val position = slidingPagerAdapter.getPagePositionForOrder(sliderPage)
          if (position >= 0) showSlider(position)
        }
      ))
  }

  private fun registerBackPressedCallbacks() {
    val isSessionEnabled = false
    onEndSessionBackCallback = object : OnBackPressedCallback(isSessionEnabled) {
      override fun handleOnBackPressed() {
        onSessionEnd()
      }
    }
    onBackPressedDispatcher.addCallback(this, onEndSessionBackCallback)

    onShowingTranslationBackCallback = object : OnBackPressedCallback(showingTranslation) {
      override fun handleOnBackPressed() {
        switchToQuran()
      }
    }
    onBackPressedDispatcher.addCallback(this, onShowingTranslationBackCallback)

    // after the translation's and before the ayah mode's: a selected ayah is cleared first
    onAyahCardsBackCallback = object : OnBackPressedCallback(false) {
      override fun handleOnBackPressed() {
        hideAyahCards()
      }
    }
    onBackPressedDispatcher.addCallback(this, onAyahCardsBackCallback)

    onAutoScrollBackCallback = object : OnBackPressedCallback(false) {
      override fun handleOnBackPressed() {
        stopAutoScroll()
      }
    }
    onBackPressedDispatcher.addCallback(this, onAutoScrollBackCallback)

    onClearAyahModeBackCallback = object : OnBackPressedCallback(selectionStart != null) {
      override fun handleOnBackPressed() {
        endAyahMode()
      }
    }
    onBackPressedDispatcher.addCallback(this, onClearAyahModeBackCallback)

    // TV: back hides the reader's bars before it leaves (phase 4)
    if (isTv()) onBackPressedDispatcher.addCallback(this, tvBarsBackCallback)
  }

  override fun onRequestPermissionsResult(
    requestCode: Int, permissions: Array<String>, grantResults: IntArray
  ) {
    pagerActivityRecitationPresenter.onPermissionsResult(requestCode, grantResults)
    super.onRequestPermissionsResult(requestCode, permissions, grantResults)
  }

  private val isDualPageVisible: Boolean
    get() = isDualPages && !(isSplitScreen && showingTranslation)

  private fun shouldUpdatePageNumber(): Boolean {
    return isDualPages && isSplitScreen
  }

  private val currentPageFlow: Flow<Int> =
    callbackFlow {
      val pageChangedListener: OnPageChangeListener =
        object : SimpleOnPageChangeListener() {
          override fun onPageSelected(position: Int) {
            trySend(readerPageAt(position))
          }
        }
      viewPager.addOnPageChangeListener(pageChangedListener)
      awaitClose { viewPager.removeOnPageChangeListener(pageChangedListener) }
    }
      .onStart { emit(currentPage) }
      .let { merge(it, scrolledPages) }
      .buffer(onBufferOverflow = BufferOverflow.DROP_OLDEST)
      .shareIn(scope, SharingStarted.Eagerly, 1)

  private fun initAyahActionPanel() {
    slidingPanel = findViewById(R.id.sliding_panel)
    val slidingLayout =
      slidingPanel.findViewById<ViewGroup>(R.id.sliding_layout)
    slidingPager = slidingPanel
      .findViewById(R.id.sliding_layout_pager)
    val slidingPageIndicator =
      slidingPanel
        .findViewById<IconPageIndicator>(R.id.sliding_pager_indicator)

    // Find close button and set listener
    val closeButton = slidingPanel
      .findViewById<View>(R.id.sliding_menu_close)
    closeButton.setOnClickListener { v: View? -> endAyahMode() }

    // Create and set fragment pager adapter
    slidingPagerAdapter = SlidingPagerAdapter(
      supportFragmentManager,
      QuranUtils.isRtl(),
      additionalAyahPanels
    )
    slidingPager.setAdapter(slidingPagerAdapter)

    // Attach the view pager to the action bar
    slidingPageIndicator.setViewPager(slidingPager)

    // Set sliding layout parameters
    val displayHeight = resources.displayMetrics.heightPixels
    slidingLayout.layoutParams.height = (displayHeight * PANEL_MAX_HEIGHT).toInt()
    slidingPanel.setEnableDragViewTouchEvents(true)
    slidingPanel.setPanelSlideListener(SlidingPanelListener())
    slidingLayout.visibility = View.GONE

    // When clicking any menu items, expand the panel
    slidingPageIndicator.setOnClickListener { v: View? ->
      if (!slidingPanel.isExpanded) {
        slidingPanel.expandPane()
      }
    }
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    // TV: back from a sheet or dialog, the remote returns to the page (phase 4)
    if (hasFocus && isTv()) TasnimTvMushaf.keepFocus(isActionBarHidden, currentFocus, tvReadingSurface(), overlay, viewPager)
    if (hasFocus) {
      handler.sendEmptyMessageDelayed(MSG_HIDE_ACTIONBAR, DEFAULT_HIDE_AFTER_TIME)
    } else {
      handler.removeMessages(MSG_HIDE_ACTIONBAR)
    }
  }

  private fun onPageClicked() {
    toggleActionBar()
  }

  private fun onAudioPlaybackAyahChanged(suraAyah: SuraAyah?) {
    ayahCards.onPlaybackAyah(suraAyah)
    scrollPages.onPlaybackAyah(suraAyah)
    if (suraAyah != null) {
      // continue to snap back to the page when the playback ayah changes
      ensurePage(suraAyah.sura, suraAyah.ayah)
    }
  }

  private fun onAyahSelectionChanged(ayahSelection: AyahSelection) {
    val haveSelection = ayahSelection !== AyahSelection.None
    val currentSelection = ayahSelection.selectionIndicator()
    if (currentSelection is SelectionIndicator.None && haveSelection) {
      viewPager.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    ayahCards.onSelection(if (haveSelection) ayahSelection.startSuraAyah() else null)
    scrollPages.onSelection(if (haveSelection) ayahSelection.startSuraAyah() else null)
    if (haveSelection) {
      updateSelectedTranslationAyah(ayahSelection.startSuraAyah())
      onClearAyahModeBackCallback.isEnabled = selectionStart != null
    } else {
      endAyahMode()
      onClearAyahModeBackCallback.isEnabled = false
    }
  }

  private fun setUiVisibility(isVisible: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      setUiVisibilityR(isVisible)
    } else {
      setUiVisibilityKitKat(isVisible)
    }
  }

  private fun setUiVisibilityR(isVisible: Boolean) {
    if (isVisible) {
      windowInsetsController.show(
        WindowInsetsCompat.Type.statusBars() or
            WindowInsetsCompat.Type.navigationBars()
      )
    } else {
      windowInsetsController.hide(
        WindowInsetsCompat.Type.statusBars() or
            WindowInsetsCompat.Type.navigationBars()
      )
      windowInsetsController.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    // TV has no system bars to report back, so the bars follow the remote directly (phase 4)
    if ((Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInMultiWindowMode) || isTv()) {
      animateToolBar(isVisible)
    }
  }

  private fun setUiVisibilityKitKat(isVisible: Boolean) {
    var flags = (View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
    if (!isVisible) {
      flags = flags or (View.SYSTEM_UI_FLAG_LOW_PROFILE
          or View.SYSTEM_UI_FLAG_FULLSCREEN
          or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
          or View.SYSTEM_UI_FLAG_IMMERSIVE)
    }
    viewPager.systemUiVisibility = flags

    // TV has no system bars to report back, so the bars follow the remote directly (phase 4)
    if ((Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInMultiWindowMode) || isTv()) {
      animateToolBar(isVisible)
    }
  }

  private fun setUiVisibilityListener() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      ViewCompat.setOnApplyWindowInsetsListener(window.decorView) { _, insets ->
        val isStatusBarVisible = insets.isVisible(WindowInsetsCompat.Type.statusBars())
        // on devices with "hide full screen indicator" or "hide the bottom bar,"
        // this always returns false, which causes the touches to not work.
        val isNavigationBarVisible = insets.isVisible(WindowInsetsCompat.Type.navigationBars())

        // as a fix for the aforementioned point, make either one's visibility suggest
        // visibility (instead of requiring both to agree).
        val isVisible = isStatusBarVisible || isNavigationBarVisible

        // TV: no system bars, so this would always hide the bars; the remote drives them there
        if (!isTv()) animateToolBar(isVisible)
        insets
      }
    } else {
      viewPager.setOnSystemUiVisibilityChangeListener { flags: Int ->
        val visible = (flags and View.SYSTEM_UI_FLAG_FULLSCREEN) == 0
        // TV: no system bars; the remote drives the bars there
        if (!isTv()) animateToolBar(visible)
      }
    }
  }

  private fun clearUiVisibilityListener() {
    viewPager.setOnSystemUiVisibilityChangeListener(null)
  }

  private fun animateToolBar(visible: Boolean) {
    isActionBarHidden = !visible
    // TV: hidden bars can't keep the remote's focus, and back hides shown ones (phase 4)
    if (isTv()) {
      TasnimTvMushaf.keepFocus(isActionBarHidden, currentFocus, tvReadingSurface(), overlay, viewPager)
      TasnimTvMushaf.onBarsShown(tvBarsBackCallback, visible)
    }
    ayahCards.state.barsVisible = visible

    // animate toolbar
    toolBarArea.animate()
      .translationY((if (visible) 0 else -toolBarArea.height).toFloat())
      .setDuration(250)
      .start()

    // and audio bar
    audioStatusBar.animate()
      .translationY((if (visible) 0 else audioStatusBar.height).toFloat())
      .setDuration(250)
      .start()

    // and the page slider, which sits just above the audio bar
    pageSliderArea.animate()
      .translationY(pageSliderTranslation(visible))
      .setDuration(250)
      .start()
  }

  private fun pageSliderTranslation(visible: Boolean): Float {
    return if (visible) {
      -audioStatusBar.height.toFloat()
    } else {
      // layoutParams holds the fixed height, which is known even before the first layout
      val params = pageSliderArea.layoutParams as ViewGroup.MarginLayoutParams
      (params.height + params.bottomMargin).toFloat()
    }
  }

  private fun initPageSlider() {
    pageSliderArea = findViewById(R.id.page_slider_area)
    pageSlider = findViewById(R.id.page_slider)
    pageSliderBubble = findViewById(R.id.page_slider_bubble)
    val firstPage = 1 + quranInfo.skip
    findViewById<TextView>(R.id.page_slider_first).text = QuranUtils.getLocalizedNumber(firstPage)
    findViewById<TextView>(R.id.page_slider_last).text =
      QuranUtils.getLocalizedNumber(quranInfo.numberOfPages)
    pageSlider.max = quranInfo.numberOfPages - firstPage

    // the audio bar's height changes (e.g. while playing), so keep the slider above it
    audioStatusBar.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
      if (bottom - top != oldBottom - oldTop) {
        pageSliderArea.translationY = pageSliderTranslation(!isActionBarHidden)
        pageSliderBubble.translationY = -audioStatusBar.height.toFloat()
      }
    }

    pageSlider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
      override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
        if (fromUser) {
          val page = progress + firstPage
          pageSliderBubble.text = quranDisplayData.getSuraNameFromPage(this@PagerActivity, page, true) +
              " · " + quranDisplayData.getPageSubtitle(this@PagerActivity, page)
        }
      }

      override fun onStartTrackingTouch(seekBar: SeekBar) {
        isDraggingPageSlider = true
        handler.removeMessages(MSG_HIDE_ACTIONBAR)
        pageSliderBubble.translationY = -audioStatusBar.height.toFloat()
        onProgressChanged(seekBar, seekBar.progress, true)
        pageSliderBubble.visibility = View.VISIBLE
      }

      override fun onStopTrackingTouch(seekBar: SeekBar) {
        isDraggingPageSlider = false
        pageSliderBubble.visibility = View.GONE
        val page = seekBar.progress + firstPage
        goToPage(page)
      }
    })
  }

  private fun updatePageSlider(page: Int) {
    if (!isDraggingPageSlider) {
      pageSlider.progress = page - 1 - quranInfo.skip
    }
  }

  private fun showSuraJumpSheet() {
    if (supportFragmentManager.findFragmentByTag(SuraJumpSheet.TAG) == null) {
      SuraJumpSheet.newInstance(currentPage).show(supportFragmentManager, SuraJumpSheet.TAG)
    }
  }

  /** TV: what is being read, where the remote's focus belongs when the bars are hidden. */
  private fun tvReadingSurface(): View = ayahCards.focusView ?: viewPager

  override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    // TV: the remote's menu key opens the mushaf menu, not the bar's overflow (phase 4)
    if (isTv() && TasnimTvMushaf.interceptMenuKey(event, overlay, ::onPageFrameMenu)) return true
    if (isTv() && event.action == KeyEvent.ACTION_DOWN && scrollPages.isShowing &&
      overlay.visibility != View.VISIBLE &&
      TasnimTvMushaf.onScrollPagesKey(
        event.keyCode, currentFocus, viewPager, scrollPages::scrollByKey, scrollPages::turnPage
      )
    ) {
      return true
    }
    if (isTv() && event.action == KeyEvent.ACTION_DOWN &&
      TasnimTvMushaf.moveIntoSurface(event.keyCode, currentFocus, tvReadingSurface(), viewPager)
    ) {
      return true
    }
    return super.dispatchKeyEvent(event)
  }

  override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
    // TV remote (docs/tv/PLAN.md, phase 4): bars on center, recitation on play
    if (isTv() && TasnimTvMushaf.onReaderKeyDown(
        keyCode, event, currentFocus, viewPager,
        hasAudio = audioStatusRepositoryBridge.audioRequest() != null,
        toggleBars = {
          toggleActionBar()
          TasnimTvMushaf.focusBars(!isActionBarHidden, toolBarArea, tvReadingSurface())
        },
        play = ::onPlayPressed
      )
    ) {
      return true
    }
    val navigate = (audioStatusRepositoryBridge.audioRequest() == null
        && quranSettings.navigateWithVolumeKeys())
    if (navigate && keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
      viewPager.currentItem -= 1
      return true
    } else if (navigate && keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
      viewPager.currentItem += 1
      return true
    }
    return super.onKeyDown(keyCode, event)
  }

  override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
    return (((keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
        keyCode == KeyEvent.KEYCODE_VOLUME_UP) && (
        audioStatusRepositoryBridge.audioRequest() == null) &&
        PreferenceManager.getDefaultSharedPreferences(this)
          .getBoolean(Constants.PREF_USE_VOLUME_KEY_NAV, false))
        || super.onKeyUp(keyCode, event))
  }

  public override fun onResume() {
    super.onResume()
    // TV: a paused radio must not keep the remote's media keys here (phase 4)
    if (isTv()) TasnimTvMushaf.onReaderResume(this)
    quranSettings.registerPreferencesListener(themePreferencesListener)
    refreshQuranPages()
    // the text size or page colors may have changed in the settings
    if (ayahCards.isShowing) updateAyahCardsSettings()
    if (scrollPages.isShowing) updateScrollPagesSettings()
    // the reading layout or the page type may have changed, or the translations were not there
    syncScrollReading()

    audioPresenter.bind(this)
    recentPagePresenter.bind(currentPageFlow)
    readingBookmarkPresenter.bind(this)

    if (shouldReconnect) {
      foregroundDisposable.add(
        Completable.timer(500, TimeUnit.MILLISECONDS)
          .observeOn(AndroidSchedulers.mainThread())
          .subscribe {
            try {
              startService(
                audioUtils.getAudioIntent(
                  this@PagerActivity,
                  AudioService.ACTION_CONNECT
                )
              )
            } catch (ise: IllegalStateException) {
              // we're likely in the background, so ignore.
            }
            shouldReconnect = false
          })
    }
  }

  override fun inject(audioBarWrapper: AudioBarWrapper) {
    pagerActivityComponent.inject(audioBarWrapper)
  }

  override fun injectQariListWrapper(qariListWrapper: QariListWrapper) {
    pagerActivityComponent.inject(qariListWrapper)
  }

  override fun injectAyahBookmarkWrapper(ayahBookmarkWrapper: AyahBookmarkWrapper) {
    pagerActivityComponent.inject(ayahBookmarkWrapper)
  }

  override fun injectReadingBookmarkSheetWrapper(
    readingBookmarkSheetWrapper: ReadingBookmarkSheetWrapper
  ) {
    pagerActivityComponent.inject(readingBookmarkSheetWrapper)
  }

  override fun provideQuranReadingActivityComponent(): QuranReadingActivityComponent {
    return pagerActivityComponent
  }

  override fun provideQuranReadingPageComponent(vararg pages: Int): QuranReadingPageComponent {
    return pagerActivityComponent
      .quranPageComponentFactory()
      .generate(pages)
  }

  private fun canShowUi(): Boolean {
    return !isFinishing && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
  }

  fun showGetRequiredFilesDialog() {
    if (canShowUi() && promptDialog == null) {
      val builder = AlertDialog.Builder(this)
      builder.setMessage(R.string.download_extra_data)
        .setPositiveButton(
          R.string.downloadPrompt_ok
        ) { dialog: DialogInterface, _: Int ->
          scope.launch { downloadRequiredFiles() }
          dialog.dismiss()
          promptDialog = null
        }
        .setNegativeButton(
          R.string.downloadPrompt_no
        ) { dialog: DialogInterface, _: Int ->
          dialog.dismiss()
          promptDialog = null
        }
      val dialog = builder.create()
      promptDialog = dialog
      dialog.show()
    }
  }

  private suspend fun downloadRequiredFiles() {
    val hasArabicDatabase = withContext(Dispatchers.IO) {
      quranFileUtils.hasArabicSearchDatabase()
    }

    if (canShowUi()) {
      var downloadType = QuranDownloadService.DOWNLOAD_TYPE_AUDIO
      if (audioStatusRepositoryBridge.audioRequest() == null) {
        // if we're not playing any audio, use audio download bar as our progress bar
        if (isActionBarHidden) {
          toggleActionBar()
        }
      } else {
        // if audio is playing, let's not disrupt it - do this using a
        // different type so the broadcast receiver ignores it.
        downloadType = QuranDownloadService.DOWNLOAD_TYPE_ARABIC_SEARCH_DB
      }

      var haveDownload = false
      if (!quranFileUtils.haveAyaPositionFile()) {
        var url = quranFileUtils.ayaPositionFileUrl
        if (isDualPages) {
          url = quranFileUtils.getAyaPositionFileUrl(
            quranScreenInfo.tabletWidthParam
          )
        }
        val destination = quranFileUtils.quranAyahDatabaseDirectory
        // start the download
        val notificationTitle = getString(R.string.highlighting_database)
        val intent = getDownloadIntent(
          this, url,
          destination.absolutePath, notificationTitle, AUDIO_DOWNLOAD_KEY,
          downloadType
        )
        Timber.d("starting service to download ayah position file")
        startService(intent)

        haveDownload = true
      }

      if (!hasArabicDatabase) {
        val url = quranFileUtils.arabicSearchDatabaseUrl

        // show "downloading required files" unless we already showed that for
        // highlighting database, in which case show "downloading search data"
        var notificationTitle = getString(R.string.highlighting_database)
        if (haveDownload) {
          notificationTitle = getString(R.string.search_data)
        }

        val extension = if (url.endsWith(".zip")) ".zip" else ""
        val intent = getDownloadIntent(
          this, url,
          quranFileUtils.getQuranDatabaseDirectory().absolutePath, notificationTitle,
          AUDIO_DOWNLOAD_KEY, downloadType
        )
        intent.putExtra(
          QuranDownloadService.EXTRA_OUTPUT_FILE_NAME,
          QuranDataProvider.QURAN_ARABIC_DATABASE + extension
        )
        Timber.d("starting service to download arabic database")
        startService(intent)
      }

      if (downloadType != QuranDownloadService.DOWNLOAD_TYPE_AUDIO) {
        // if audio is playing, just show a status notification
        makeText(
          this, com.quran.mobile.common.download.R.string.downloading,
          Toast.LENGTH_SHORT
        ).show()
      }
    }
  }

  public override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)

    val extras = intent.extras
    if (extras != null) {
      val page = extras.getInt("page", Constants.PAGES_FIRST)

      val currentValue = showingTranslation
      showingTranslation = extras.getBoolean(EXTRA_JUMP_TO_TRANSLATION, showingTranslation)
      val highlightedSura = extras.getInt(EXTRA_HIGHLIGHT_SURA, -1)
      val highlightedAyah = extras.getInt(EXTRA_HIGHLIGHT_AYAH, -1)
      if (highlightedSura > 0 && highlightedAyah > 0) {
        readingEventPresenterBridge.setSelection(highlightedSura, highlightedAyah, true)
      }

      if (showingTranslation != currentValue) {
        if (showingTranslation) {
          pagerAdapter.setTranslationMode()
          updateActionBarSpinner()
          onShowingTranslationBackCallback.isEnabled = true
        } else {
          pagerAdapter.setQuranMode()
          updateActionBarTitle(page)
          onShowingTranslationBackCallback.isEnabled = false
        }

        supportInvalidateOptionsMenu()
      }

      if (highlightedAyah > 0 && highlightedSura > 0) {
        val highlightedPage = quranInfo.getPageFromSuraAyah(highlightedSura, highlightedAyah)
        if (quranInfo.isValidPage(highlightedPage)) {
          recentPagePresenter.onJump(visitedPage(highlightedPage))
        }
        // this will jump to the right page automagically
        ensurePage(highlightedSura, highlightedAyah)
      } else {
        recentPagePresenter.onJump(visitedPage(page))
        goToPage(page)
      }

      setIntent(intent)
    }
  }

  /** The page a jump to [page] counts as: the first of its pair, unless one page is read at a time. */
  private fun visitedPage(page: Int): Int = if (scrollPages.isShowing) {
    page
  } else {
    quranInfo.getPageFromPosition(
      quranInfo.getPositionFromPage(page, isDualPageVisible), isDualPageVisible
    )
  }

  override fun jumpTo(page: Int) {
    quranNavigator.jumpTo(Page(page))
  }

  override fun jumpToAndHighlight(page: Int, sura: Int, ayah: Int) {
    quranNavigator.jumpTo(SuraAyah(sura, ayah))
  }

  public override fun onPause() {
    quranSettings.unregisterPreferencesListener(themePreferencesListener)
    foregroundDisposable.clear()
    promptDialog?.dismiss()
    promptDialog = null
    recentPagePresenter.unbind()
    readingBookmarkPresenter.unbind(this)
    quranSettings.wasShowingTranslation = pagerAdapter.isShowingTranslation
    if (scrollPages.isShowing) scrollPages.pause()

    super.onPause()
  }

  override fun onStop() {
    // the activity will be paused when requesting notification
    // permissions, which will otherwise break audio presenter.
    audioPresenter.unbind(this)
    super.onStop()
  }

  override fun onDestroy() {
    Timber.d("onDestroy()")
    clearUiVisibilityListener()

    translationJob?.cancel(CancellationException())
    compositeDisposable.dispose()
    audioStatusRepositoryBridge.dispose()
    readingEventPresenterBridge.dispose()
    downloadBridge.unsubscribe()
    handler.removeCallbacksAndMessages(null)
    scope.cancel()
    super.onDestroy()
  }

  private fun onSessionEnd() {
    onEndSessionBackCallback.isEnabled = false
    pagerActivityRecitationPresenter.onSessionEnd()
  }

  public override fun onSaveInstanceState(state: Bundle) {
    val lastPage = currentPage
    state.putInt(LAST_READ_PAGE, lastPage)
    state.putString(LAST_READING_SESSION_ID, recentPagePresenter.sessionId)
    state.putBoolean(LAST_READING_MODE_IS_TRANSLATION, showingTranslation)
    state.putBoolean(LAST_ACTIONBAR_STATE, isActionBarHidden)
    state.putBoolean(LAST_SHOWING_AYAH_CARDS, ayahCards.isShowing)
    state.putBoolean(LAST_AUTO_SCROLLING, scrollPages.isAutoScrolling)
    state.putBoolean(LAST_WAS_DUAL_PAGES, isDualPages)
    state.putBoolean(LAST_FOLDING_STATE, isFoldableDeviceOpenAndVertical)
    super.onSaveInstanceState(state)
  }

  override fun onCreateOptionsMenu(menu: Menu): Boolean {
    super.onCreateOptionsMenu(menu)
    val inflater = menuInflater
    inflater.inflate(R.menu.quran_menu, menu)
    val item = menu.findItem(R.id.search)
    val searchView = item.actionView as SearchView
    val searchManager = getSystemService(SEARCH_SERVICE) as SearchManager
    searchView.queryHint = getString(R.string.search_hint)
    searchView.setSearchableInfo(
      searchManager.getSearchableInfo(
        ComponentName(this, SearchActivity::class.java)
      )
    )

    val bookmarkItem = menu.findItem(R.id.favorite_item)
    (bookmarkItem.actionView as PageBookmarkWrapper).bind(
      provider = this,
      label = bookmarkItem.title.toString(),
      targets = currentPageFlow.map { currentPageTarget() },
      onShowOthers = ::showReadingBookmarkSheet
    )
    return true
  }

  override fun onPrepareOptionsMenu(menu: Menu): Boolean {
    super.onPrepareOptionsMenu(menu)

    val quran = menu.findItem(R.id.goto_quran)
    val translation = menu.findItem(R.id.goto_translation)
    if (quran != null && translation != null) {
      // the globe (mushaf, tajweed, translations and tafsirs) moved to the page frame's menu
      // («قرآن، ترجمه و تفسیر»), so it is no longer on the bar
      translation.isVisible = false
      quran.isVisible = showingTranslation
    }

    // auto-scroll, the reading layout, search and the page's color are in the page frame's
    // menu now; the bar's overflow keeps only the jump, the settings and the help
    menu.findItem(R.id.auto_scroll)?.isVisible = false
    menu.findItem(R.id.reading_layout)?.isVisible = false
    menu.findItem(R.id.search)?.isVisible = false
    menu.findItem(R.id.page_theme)?.isVisible = false

    // hidden only when the system ignores app orientation requests
    menu.findItem(R.id.rotate_screen)?.isVisible =
      OrientationLockUtils.isOrientationLockSupported(resources.configuration)
    // TV: the mushaf menu on the bar, no rotate button (phase 4)
    if (isTv()) TasnimTvMushaf.prepareReaderMenu(this, menu)
    return true
  }

  override fun onOptionsItemSelected(item: MenuItem): Boolean {
    val itemId = item.itemId
    if (itemId == R.id.tasnim_tv_mushaf_menu) {
      onPageFrameMenu()
      return true
    } else if (itemId == R.id.goto_quran) {
      switchToQuran()
      return true
    } else if (itemId == R.id.goto_translation) {
      showReaderModeMenu()
      return true
    } else if (itemId == R.id.page_theme) {
      showPageThemeSheet()
      return true
    } else if (itemId == R.id.auto_scroll) {
      startAutoScroll()
      return true
    } else if (itemId == R.id.reading_layout) {
      ReaderScrollPages.setScrollReading(this, !ReaderScrollPages.isScrollReading(this))
      syncScrollReading()
      supportInvalidateOptionsMenu()
      return true
    } else if (itemId == R.id.rotate_screen) {
      // works even when the phone's auto-rotate is off
      val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
      if (quranSettings.isLockOrientation) {
        // keep the locked orientation in sync so the next launch doesn't undo the tap
        PreferenceManager.getDefaultSharedPreferences(this).edit()
          .putBoolean(Constants.PREF_LANDSCAPE_ORIENTATION, !isLandscape)
          .apply()
      }
      requestedOrientation = if (isLandscape) {
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
      } else {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
      }
      return true
    } else if (itemId == R.id.settings) {
      val i = Intent(this, QuranPreferenceActivity::class.java)
      startActivity(i)
      return true
    } else if (itemId == R.id.help) {
      val i = Intent(this, HelpActivity::class.java)
      startActivity(i)
      return true
    } else if (itemId == android.R.id.home) {
      onSessionEnd()
      finish()
      return true
    } else if (itemId == R.id.jump) {
      val fm = supportFragmentManager
      val jumpDialog = JumpFragment()
      jumpDialog.show(fm, JumpFragment.TAG)
      return true
    }
    return super.onOptionsItemSelected(item)
  }

  private fun refreshQuranPages() {
    val pos = viewPager.currentItem
    val start = if (pos == 0) 0 else pos - 1
    val end = if (pos == pagerAdapter.count - 1) pos else pos + 1
    for (i in start..end) {
      val f = pagerAdapter.getFragmentIfExists(i)
      if (f is QuranPage) {
        (f as QuranPage).updateView()
      }
    }
  }

  private fun switchToQuran() {
    if (selectionStart != null) {
      endAyahMode()
    }
    val page = currentPage
    // set first, since shrinking the adapter can select another position
    showingTranslation = false
    pagerAdapter.setQuranMode()
    onShowingTranslationBackCallback.isEnabled = false
    if (shouldUpdatePageNumber()) {
      val position = quranInfo.getPositionFromPage(page, true)
      viewPager.currentItem = position
    }

    supportInvalidateOptionsMenu()
    updateActionBarTitle(page)
    syncScrollReading()
  }

  private fun switchToTranslation() {
    if (selectionStart != null) {
      endAyahMode()
    }
    hideScrollPages()

    if (translations!!.isEmpty()) {
      startTranslationManager()
    } else {
      val page = currentPage
      pagerAdapter.setTranslationMode()
      showingTranslation = true
      onShowingTranslationBackCallback.isEnabled = true
      if (shouldUpdatePageNumber()) {
        val position = quranInfo.getPositionFromPage(page, false)
        viewPager.currentItem = position
      }
      supportInvalidateOptionsMenu()
      updateActionBarSpinner()
    }

    scope.launch {
      val hasArabicDatabase = withContext(Dispatchers.IO) {
        quranFileUtils.hasArabicSearchDatabase()
      }
      if (!canShowUi()) {
        return@launch
      }
      if (!hasArabicDatabase && !promptedForExtraDownload) {
        promptedForExtraDownload = true
        showGetRequiredFilesDialog()
      }
    }
  }

  fun startTranslationManager() {
    startActivity(Intent(this, TranslationManagerActivity::class.java))
  }

  private val translationItemChangedListener =
    TranslationsSpinnerAdapter.OnSelectionChangedListener { selectedItems: Set<String?>? ->
      quranSettings.activeTranslations = selectedItems
      val pos = viewPager.currentItem - 1
      for (count in 0..2) {
        if (pos + count < 0) {
          continue
        }
        val f = pagerAdapter.getFragmentIfExists(pos + count)
        if (f is TranslationFragment) {
          f.refresh()
        } else if (f is TabletFragment) {
          f.refresh()
        }
      }
    }

  override fun onAddTagSelected() {
    val fm = supportFragmentManager
    val dialog = AddTagDialog()
    dialog.show(fm, AddTagDialog.TAG)
  }

  private fun updateActionBarTitle(page: Int) {
    val sura = quranDisplayData.getSuraNameFromPage(this, page, true)
    val actionBar = supportActionBar
    if (actionBar != null) {
      translationsSpinner.visibility = View.GONE
      actionBar.setDisplayShowTitleEnabled(true)
      // the arrow hints that the title opens the sura list
      actionBar.title = if (sura.isEmpty()) sura else "$sura ▾"
      val desc = quranDisplayData.getPageSubtitle(this, page)
      actionBar.subtitle = desc
    }
  }

  private fun refreshActionBarSpinner() {
    if (translationsSpinnerAdapter != null) {
      translationsSpinnerAdapter!!.notifyDataSetChanged()
    } else {
      updateActionBarSpinner()
    }
  }

  private val currentPage: Int
    get() = readerPageAt(viewPager.currentItem)

  /**
   * The page being read when the pager is at [position]: the first of the two on the screen, or
   * with the scrolling pages the very page they are on (or are asked to go to).
   */
  private fun readerPageAt(position: Int): Int {
    val scrolledPage = if (scrollPages.isShowing) {
      listOf(scrollPages.state.currentPage, requestedPage).firstOrNull { isPageAt(it, position) }
    } else {
      null
    }
    return scrolledPage ?: quranInfo.getPageFromPosition(position, isDualPageVisible)
  }

  private fun isPageAt(page: Int, position: Int): Boolean =
    quranInfo.isValidPage(page) &&
      quranInfo.getPositionFromPage(page, isDualPageVisible) == position

  /** Goes to [page], also when it is the other page of the pair the pager is already on. */
  private fun goToPage(page: Int) {
    requestedPage = page
    val position = quranInfo.getPositionFromPage(page, isDualPageVisible)
    if (position != viewPager.currentItem) {
      viewPager.currentItem = position
    } else if (scrollPages.isShowing && scrollPages.state.currentPage != page) {
      scrollPages.showPage(page)
    }
  }

  private fun updateActionBarSpinner() {
    if (translationNames.isEmpty()) {
      val page = currentPage
      updateActionBarTitle(page)
      return
    }

    if (translationsSpinnerAdapter == null) {
      translationsSpinnerAdapter = object : TranslationsSpinnerAdapter(
        this,
        R.layout.translation_ab_spinner_item, translationNames, translations,
        if (activeTranslationsFilesNames == null) quranSettings.activeTranslations else activeTranslationsFilesNames,
        translationItemChangedListener
      ) {
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
          val type = super.getItemViewType(position)
          val view = super.getView(position, convertView, parent)
          if (type == 0) {
            val holder = view.tag as SpinnerHolder
            val page: Int = currentPage

            val sura =
              quranDisplayData.getSuraNameFromPage(this@PagerActivity, page, true)
            holder.title.text = sura
            holder.title.setTextColor(ResourcesCompat.getColor(resources, R.color.toolbar_text, null))
            val desc = quranDisplayData.getPageSubtitle(this@PagerActivity, page)
            holder.subtitle.text = desc
            holder.subtitle.visibility = View.VISIBLE
            holder.subtitle.setTextColor(ResourcesCompat.getColor(resources, R.color.toolbar_secondary_text, null))
          }
          return view
        }
      }
      translationsSpinner.adapter = translationsSpinnerAdapter
    }

    val actionBar = supportActionBar
    if (actionBar != null) {
      actionBar.setDisplayShowTitleEnabled(false)
      translationsSpinner.visibility = View.VISIBLE
    }
  }

  private fun onDownloadSuccess() {
    refreshQuranPages()
    audioPresenter.onDownloadSuccess()
  }

  fun toggleActionBarVisibility(visible: Boolean) {
    if (visible == isActionBarHidden) {
      toggleActionBar()
    }
  }

  fun toggleActionBar() {
    if (isActionBarHidden) {
      setUiVisibility(true)

      isActionBarHidden = false
    } else {
      handler.removeMessages(MSG_HIDE_ACTIONBAR)
      setUiVisibility(false)

      isActionBarHidden = true
    }
  }

  private fun ensurePage(sura: Int, ayah: Int) {
    val page = quranInfo.getPageFromSuraAyah(sura, ayah)
    if (quranInfo.isValidPage(page)) {
      goToPage(page)
    }
  }

  private fun requestTranslationsList() {
    translationJob =
      translationListPresenter.registerForTranslations { titles: Array<String>, updatedTranslations: List<LocalTranslation> ->
        var currentActiveTranslationsFilesNames = quranSettings.activeTranslations
        if (currentActiveTranslationsFilesNames.isEmpty() && updatedTranslations.isNotEmpty()) {
          currentActiveTranslationsFilesNames = HashSet()
          val items = updatedTranslations.size
          for (i in 0 until items) {
            currentActiveTranslationsFilesNames.add(updatedTranslations[i].filename)
          }
        }
        activeTranslationsFilesNames = currentActiveTranslationsFilesNames

        if (translationsSpinnerAdapter != null) {
          translationsSpinnerAdapter!!
            .updateItems(titles, updatedTranslations, activeTranslationsFilesNames)
        }
        translationNames = titles
        translations = updatedTranslations
        if (showingTranslation) {
          // Since translation items have changed, need to
          updateActionBarSpinner()
        }
      }
  }

  override fun showReadingBookmarkChangedToast(
    change: ReadingBookmarkChange,
    isEducation: Boolean,
    onUndo: () -> Unit,
    onDismiss: () -> Unit
  ) {
    val toastView = createReadingBookmarkToastView(
      this,
      change,
      isEducation,
      quranNaming,
      onUndo = onUndo,
      onDismiss = onDismiss
    )
    readingBookmarkToastView = toastView
    bottomToastHost.show(toastView)
  }

  override fun dismissReadingBookmarkChangedToast() {
    readingBookmarkToastView?.let(bottomToastHost::dismiss)
    readingBookmarkToastView = null
  }

  // region Audio playback
  private fun currentQariItem(): QariItem {
    return fromQari(this, qariManager.currentQari())
  }

  override fun onContinuePlaybackPressed() {
    handlePlayback(null)
  }

  override fun onPlayPressed() {
    val page = currentPage

    // log the event
    quranEventLogger.logAudioPlayback(
      QuranEventLogger.AudioPlaybackSource.PAGE,
      currentQariItem(), isDualPages, showingTranslation, isSplitScreen
    )

    val startSura = quranDisplayData.safelyGetSuraOnPage(page)
    val startAyah = quranInfo.getFirstAyahOnPage(page)
    val startingSuraList = quranInfo.getListOfSurahWithStartingOnPage(page)
    if (startingSuraList.isEmpty() ||
      (startingSuraList.size == 1 && startingSuraList[0] == startSura)
    ) {
      playFromAyah(startSura, startAyah)
    } else {
      promptForMultipleChoicePlay(page, startSura, startAyah, startingSuraList)
    }
  }

  private fun playFromAyah(startSura: Int, startAyah: Int) {
    val page = quranInfo.getPageFromSuraAyah(startSura, startAyah)
    val start = SuraAyah(startSura, startAyah)
    val end = selectionEnd
    // handle the case of multiple ayat being selected and play them as a range if so
    val ending = if ((end == null || start == end || start.after(end))) null else end
    playFromAyah(start, ending, page, 0, 0, ending != null, 1.0f)
  }

  fun playFromAyah(
    start: SuraAyah,
    end: SuraAyah?,
    page: Int,
    verseRepeat: Int,
    rangeRepeat: Int,
    enforceRange: Boolean,
    playbackSpeed: Float
  ) {
    val ending = end
      ?: audioUtils.getLastAyahToPlay(
        start, page,
        quranSettings.preferredDownloadAmount, isDualPageVisible
      )

    if (ending != null) {
      Timber.d(
        "playFromAyah - " + start + ", ending: " +
            ending + " - original: " + end + " -- " +
            quranSettings.preferredDownloadAmount
      )
      val item = currentQariItem()
      val shouldStream = quranSettings.shouldStream()
      audioPresenter.play(
        start,
        ending,
        item,
        verseRepeat,
        rangeRepeat,
        enforceRange,
        playbackSpeed,
        shouldStream
      )
    }
  }

  override fun handleRequiredDownload(downloadIntent: Intent?) {
    var needsPermission = needsPermissionToDownloadOver3g
    if (needsPermission) {
      if (QuranUtils.isOnWifiNetwork(this)) {
        Timber.d("on wifi, don't need permission for download...")
        needsPermission = false
      }
    }

    if (needsPermission) {
      downloadInfoStreams.requestDownloadNetworkPermission()
    } else if (!havePostNotificationPermission(this)) {
      if (canRequestPostNotificationPermission(this)) {
        promptDialog = buildPostPermissionDialog(
          this,
          {
            promptDialog = null
            requestPermissionLauncher!!.launch(Manifest.permission.POST_NOTIFICATIONS)
          }, {
            proceedWithDownload(downloadIntent)
            promptDialog = null
          })
        promptDialog!!.show()
      } else {
        requestPermissionLauncher!!.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    } else {
      proceedWithDownload(downloadIntent)
    }
  }

  override fun proceedWithDownload(downloadIntent: Intent?) {
    if (isActionBarHidden) {
      toggleActionBar()
    }
    downloadInfoStreams.downloadRequested()
    Timber.d("starting service in handleRequiredDownload")
    startService(downloadIntent)
  }

  override fun handlePlayback(request: AudioRequest?) {
    needsPermissionToDownloadOver3g = true
    val intent = Intent(this, AudioService::class.java)
    intent.setAction(AudioService.ACTION_PLAYBACK)
    if (request != null) {
      intent.putExtra(AudioService.EXTRA_PLAY_INFO, request)
    }

    Timber.d("starting service for audio playback")
    startService(intent)
  }

  override fun onPausePressed() {
    startService(
      audioUtils.getAudioIntent(
        this, AudioService.ACTION_PAUSE
      )
    )
  }

  override fun setPlaybackSpeed(speed: Float) {
    val lastAudioRequest = audioStatusRepositoryBridge.audioRequest()
    if (lastAudioRequest != null) {
      val updatedAudioRequest = lastAudioRequest.copy(playbackSpeed = speed)

      val i = Intent(this, AudioService::class.java)
      i.setAction(AudioService.ACTION_UPDATE_SETTINGS)
      i.putExtra(AudioService.EXTRA_PLAY_INFO, updatedAudioRequest)
      startService(i)
    }
  }

  override fun onNextPressed() {
    startService(
      audioUtils.getAudioIntent(
        this,
        AudioService.ACTION_SKIP
      )
    )
  }

  override fun onPreviousPressed() {
    startService(
      audioUtils.getAudioIntent(
        this,
        AudioService.ACTION_REWIND
      )
    )
  }

  override fun onAudioSettingsPressed() {
    showSlider(slidingPagerAdapter.getPagePosition(SlidingPagerAdapter.AUDIO_PAGE))
  }

  override fun onShowQariList() {
    val page = currentPage
    val start = selectionStart
    val end = selectionEnd

    val startSura = quranDisplayData.safelyGetSuraOnPage(page)
    val startAyah = quranInfo.getFirstAyahOnPage(page)

    val starting = start ?: SuraAyah(startSura, startAyah)
    val ending = end
      ?: audioUtils.getLastAyahToPlay(
        starting, page,
        quranSettings.preferredDownloadAmount, isDualPageVisible
      )!!
    val qariListWrapper = QariListWrapper(this, starting, ending)
    overlay.removeAllViews()
    overlay.addView(
      qariListWrapper,
      ViewGroup.LayoutParams.MATCH_PARENT,
      ViewGroup.LayoutParams.MATCH_PARENT
    )
    overlay.visibility = View.VISIBLE
    toggleActionBarVisibility(false)
  }

  private fun currentPageTarget(): ReadingBookmarkTarget.Page {
    val page = currentPage
    val otherPage = (page + 1).takeIf {
      isDualPageVisible && !scrollPages.isShowing && quranInfo.isValidPage(it)
    }
    return ReadingBookmarkTarget.Page(page, otherPage)
  }

  private fun showReadingBookmarkSheet(target: ReadingBookmarkTarget) {
    val readingBookmarkSheetWrapper = ReadingBookmarkSheetWrapper(
      context = this,
      target = target,
      onDismissed = {
        overlay.removeAllViews()
        overlay.visibility = View.GONE
        toggleActionBarVisibility(true)
      }
    )
    overlay.removeAllViews()
    overlay.addView(
      readingBookmarkSheetWrapper,
      ViewGroup.LayoutParams.MATCH_PARENT,
      ViewGroup.LayoutParams.MATCH_PARENT
    )
    overlay.visibility = View.VISIBLE
    toggleActionBarVisibility(false)
  }

  // ---- the ornamental page frame's buttons ----------------------------------------------------

  override fun onPageFrameTranslations() = startTranslationManager()

  // ---- an ayah's buttons on the translation pages ----------------------------------------------

  override fun onShareAyah(suraAyah: SuraAyah) = showAyahShareSheet(suraAyah, suraAyah)

  override fun onPlayAyah(suraAyah: SuraAyah) = playFromAyah(suraAyah.sura, suraAyah.ayah)

  override fun onBookmarkAyah(suraAyah: SuraAyah) = showAyahBookmarkSheet(suraAyah)

  override fun onPageFrameSearch() {
    startActivity(Intent(this, SearchActivity::class.java))
  }

  /** The mushaf's settings menu, sliding in from the right over the page. */
  override fun onPageFrameMenu() {
    val state = MushafMenuState(
      canScrollPages = canScrollPages(),
      isScrollReading = ReaderScrollPages.isScrollReading(this),
      nightMode = quranSettings.isNightMode,
      pageTheme = PageTheme.fromKey(quranSettings.pageTheme),
      showTextSize = showingTranslation || ayahCards.isShowing,
      ayahTextSize = quranSettings.ayahTextSize,
      translationTextSize = quranSettings.translationTextSize,
      isIndoPak = quranSettings.pageType == IndoPakPageProvider.PAGE_TYPE,
      showTajweedLegend = !showingTranslation && pagesMode() == ReaderMode.TAJWEED
    )
    val actions = object : MushafMenuActions {
      override fun onScrollReading(scroll: Boolean) {
        ReaderScrollPages.setScrollReading(this@PagerActivity, scroll)
        syncScrollReading()
        supportInvalidateOptionsMenu()
      }

      override fun onMushafEdition(indoPak: Boolean) = switchEdition(indoPak)

      override fun onReadingMode() = showReaderModeMenu()
      override fun onTajweedLegend() = TajweedLegendSheet.show(supportFragmentManager)
      override fun onTranslations() = startTranslationManager()
      override fun onAutoScroll() = startAutoScroll()
      override fun onIndex() = showSuraJumpSheet()
      override fun onSearch() = onPageFrameSearch()
      override fun onAudio() {
        toggleActionBarVisibility(true)
        // TV: the remote goes to the bars, where the audio bar is (phase 4)
        if (isTv()) TasnimTvMushaf.focusBars(true, toolBarArea, tvReadingSurface())
      }

      override fun onNightMode(night: Boolean) {
        quranSettings.pageAppearance =
          if (night) PageThemeConstants.PAGE_APPEARANCE_DARK else PageThemeConstants.PAGE_APPEARANCE_LIGHT
      }

      override fun onPageTheme(theme: PageTheme) {
        quranSettings.pageTheme = theme.storageKey
        // a paper color is seen by day: leave night for it, but keep an automatic appearance
        if (quranSettings.pageAppearance == PageThemeConstants.PAGE_APPEARANCE_DARK) {
          quranSettings.pageAppearance = PageThemeConstants.PAGE_APPEARANCE_LIGHT
        }
      }

      override fun onMorePageThemes() = showPageThemeSheet()
      override fun onAyahTextSize(size: Int) {
        quranSettings.ayahTextSize = size
      }

      override fun onTranslationTextSize(size: Int) {
        quranSettings.translationTextSize = size
      }
      override fun onBookmarkPage() = showReadingBookmarkSheet(ReadingBookmarkTarget.Page(currentPage))
      override fun onSettings() {
        startActivity(Intent(this@PagerActivity, QuranPreferenceActivity::class.java))
      }
    }
    val menu = MushafMenuView(this, state, actions) {
      overlay.removeAllViews()
      overlay.visibility = View.GONE
    }
    overlay.removeAllViews()
    overlay.addView(menu, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    overlay.visibility = View.VISIBLE
    toggleActionBarVisibility(false)
  }

  private fun showPageThemeSheet() {
    val pageThemeSheetWrapper = PageThemeSheetWrapper(this, quranSettings) {
      overlay.removeAllViews()
      overlay.visibility = View.GONE
      toggleActionBarVisibility(true)
    }
    overlay.removeAllViews()
    overlay.addView(
      pageThemeSheetWrapper,
      ViewGroup.LayoutParams.MATCH_PARENT,
      ViewGroup.LayoutParams.MATCH_PARENT
    )
    overlay.visibility = View.VISIBLE
    toggleActionBarVisibility(false)
  }

  private fun showAyahBookmarkSheet(suraAyah: SuraAyah) {
    val ayahBookmarkWrapper = AyahBookmarkWrapper(
      context = this,
      currentAyah = suraAyah,
      onCollectionCreated = { signInReminder.showAfterCreatingCollection(this, bottomToastHost) },
      onDismissed = {
        overlay.removeAllViews()
        overlay.visibility = View.GONE
        toggleActionBarVisibility(true)
      }
    )
    overlay.removeAllViews()
    overlay.addView(
      ayahBookmarkWrapper,
      ViewGroup.LayoutParams.MATCH_PARENT,
      ViewGroup.LayoutParams.MATCH_PARENT
    )
    overlay.visibility = View.VISIBLE
    toggleActionBarVisibility(false)
  }

  fun updatePlayOptions(
    rangeRepeat: Int,
    verseRepeat: Int,
    enforceRange: Boolean,
    playbackSpeed: Float
  ): Boolean {
    val lastAudioRequest = audioStatusRepositoryBridge.audioRequest()
    if (lastAudioRequest != null) {
      val updatedAudioRequest = lastAudioRequest.copy(
        repeatInfo = verseRepeat,
        rangeRepeatInfo = rangeRepeat,
        enforceBounds = enforceRange,
        playbackSpeed = playbackSpeed
      )
      val i = Intent(this, AudioService::class.java)
      i.setAction(AudioService.ACTION_UPDATE_SETTINGS)
      i.putExtra(AudioService.EXTRA_PLAY_INFO, updatedAudioRequest)
      startService(i)
      return true
    } else {
      return false
    }
  }

  override fun setRepeatCount(repeatCount: Int) {
    val lastAudioRequest = audioStatusRepositoryBridge.audioRequest()
    if (lastAudioRequest != null) {
      val updatedAudioRequest = lastAudioRequest.copy(repeatInfo = repeatCount)

      val i = Intent(this, AudioService::class.java)
      i.setAction(AudioService.ACTION_UPDATE_SETTINGS)
      i.putExtra(AudioService.EXTRA_PLAY_INFO, updatedAudioRequest)
      startService(i)
    }
  }

  override fun onStopPressed() {
    startService(audioUtils.getAudioIntent(this, AudioService.ACTION_STOP))
  }

  override fun onCancelPressed(cancelDownload: Boolean) {
    if (cancelDownload) {
      needsPermissionToDownloadOver3g = true

      val i = Intent(this, QuranDownloadService::class.java)
      i.setAction(QuranDownloadService.ACTION_CANCEL_DOWNLOADS)
      startService(i)
    } else {
      startService(audioUtils.getAudioIntent(this, AudioService.ACTION_STOP))
    }
  }

  override fun onAcceptPressed() {
    needsPermissionToDownloadOver3g = false
    audioPresenter.onDownloadPermissionGranted()
  }

  //endregion

  private val selectionStart: SuraAyah?
    // region Ayah selection
    get() {
      val currentSelection = readingEventPresenter.currentAyahSelection()
      return currentSelection.startSuraAyah()
    }

  private val selectionEnd: SuraAyah?
    get() {
      val currentSelection = readingEventPresenter.currentAyahSelection()
      return currentSelection.endSuraAyah()
    }

  val lastAudioRequest: AudioRequest?
    get() = audioStatusRepositoryBridge.audioRequest()

  fun endAyahMode() {
    readingEventPresenterBridge.clearSelectedAyah()
    slidingPanel.collapsePane()
  }

  //endregion
  private fun updateSelectedTranslationAyah(start: SuraAyah?) {
    val ayahTracker = resolveCurrentTracker()
    if (ayahTracker != null) {
      lastSelectedTranslationAyah = ayahTracker.getQuranAyahInfo(start!!.sura, start.ayah)
    }
  }

  private fun resolveCurrentTracker(): AyahTracker? {
    val position = viewPager.currentItem
    val f = pagerAdapter.getFragmentIfExists(position)
    return if (f is QuranPage && f.isVisible) {
      (f as QuranPage).getAyahTracker()
    } else {
      null
    }
  }

  private fun onAyahMenuAction(action: AyahMenuAction) {
    when (action) {
      is AyahMenuAction.Play -> {
        quranEventLogger.logAudioPlayback(
          QuranEventLogger.AudioPlaybackSource.AYAH,
          currentQariItem(), isDualPages, showingTranslation, isSplitScreen
        )
        playFromAyah(action.start.sura, action.start.ayah)
        toggleActionBarVisibility(true)
      }
      AyahMenuAction.ShowTranslation -> {
        showSlider(slidingPagerAdapter.getPagePosition(SlidingPagerAdapter.TRANSLATION_PAGE))
        return
      }
      AyahMenuAction.Recite -> {
        onEndSessionBackCallback.isEnabled = true
        pagerActivityRecitationPresenter.onRecitationPressed()
      }
      is AyahMenuAction.Copy -> {
        shareAnalytics.logShare("copy", action.start, action.end)
        shareAyah(action.start, action.end, isCopy = true)
      }
      is AyahMenuAction.ShareLink -> shareAyahLink(action.start, action.end)
      is AyahMenuAction.ShareText -> shareAyah(action.start, action.end, isCopy = false)
      is AyahMenuAction.ShowReadingBookmarks -> showReadingBookmarkSheet(ReadingBookmarkTarget.Ayah(action.ayah))
      is AyahMenuAction.ShowCollections -> showAyahBookmarkSheet(action.ayah)
      // Tasnim
      AyahMenuAction.ShowPersianTafsir -> {
        showSlider(slidingPagerAdapter.getPagePositionForOrder(SlidingPagerAdapter.PERSIAN_TAFSIR_PAGE))
        return
      }
      is AyahMenuAction.OpenShareSheet -> showAyahShareSheet(action.start, action.end)
    }
    endAyahMode()
  }

  private fun shareAyah(start: SuraAyah, end: SuraAyah, isCopy: Boolean) {
    val translation = if (showingTranslation && !translations.isNullOrEmpty()) {
      updateSelectedTranslationAyah(start)
      lastSelectedTranslationAyah
    } else null

    scope.launch {
      val result = ayahSharer.prepareText(this@PagerActivity, start, end, translation)
      if (!canShowUi()) return@launch
      when (result) {
        AyahShareText.MissingDatabase -> showGetRequiredFilesDialog()
        AyahShareText.Empty -> Unit
        is AyahShareText.Ready -> {
          // Tasnim: the mushaf page goes inside the sura label
          val text = shareUtil.withPageLabel(
            this@PagerActivity, result.text, start, if (translation != null) null else end
          )
          if (isCopy) {
            AyahShareText.Ready(text).copyToClipboard(this@PagerActivity, getString(R.string.app_name))
            makeText(this@PagerActivity, ShareR.string.ayah_copied_popup, Toast.LENGTH_SHORT).show()
          } else {
            AyahShareText.Ready(text).share(this@PagerActivity)
          }
        }
      }
    }
  }

  fun shareAyahLink(start: SuraAyah, end: SuraAyah) {
    // Tasnim: a link to get Tasnim instead of upstream's quran.com link
    if (canShowUi()) shareUtil.shareAyahLink(this, start, end)
  }

  private fun showAyahShareSheet(start: SuraAyah, end: SuraAyah) {
    if (supportFragmentManager.findFragmentByTag(AyahShareSheet.TAG) == null) {
      AyahShareSheet.newInstance(start, end).show(supportFragmentManager, AyahShareSheet.TAG)
    }
  }

  override fun ayahShareTitle(start: SuraAyah, end: SuraAyah): String =
    shareUtil.rangeLabel(this, start, end)

  /** The composer needs the Arabic text database, like sharing the text does. */
  private fun openShareComposer(start: SuraAyah, end: SuraAyah, audio: Boolean) {
    scope.launch {
      val hasArabicDatabase = withContext(Dispatchers.IO) { quranFileUtils.hasArabicSearchDatabase() }
      if (!canShowUi()) return@launch
      if (hasArabicDatabase) {
        startActivity(ShareComposerActivity.intent(this@PagerActivity, start, end, audio))
      } else {
        showGetRequiredFilesDialog()
      }
    }
  }

  override fun onAyahShareOption(option: AyahShareSheet.Option, start: SuraAyah, end: SuraAyah) {
    // the composer logs what it makes itself
    when (option) {
      AyahShareSheet.Option.TEXT -> shareAnalytics.logShare("text", start, end)
      AyahShareSheet.Option.COPY -> shareAnalytics.logShare("copy", start, end)
      AyahShareSheet.Option.LINK -> shareAnalytics.logShare("link", start, end)
      else -> Unit
    }
    when (option) {
      AyahShareSheet.Option.TEXT -> shareAyah(start, end, false)
      AyahShareSheet.Option.IMAGE -> openShareComposer(start, end, audio = false)
      AyahShareSheet.Option.AUDIO -> openShareComposer(start, end, audio = true)
      AyahShareSheet.Option.COPY -> shareAyah(start, end, true)
      AyahShareSheet.Option.LINK -> shareAyahLink(start, end)
    }
  }

  private enum class ReaderMode { MUSHAF, PERSIAN, TAJWEED }

  /**
   * The globe icon's menu: how to read (mushaf, tajweed, Persian translation and tafsir) and the
   * other translations and tafsirs. The Persian choice shows the ayah cards (each ayah with its
   * Persian text) at the selected ayah or the first ayah on the page. The mushaf and tajweed
   * choices draw the reader's own text pages plain or in tajweed colors: both mushafs hold the
   * same ayahs on every page, so the reader stays where it is. Tajweed needs the text pages, so it
   * is not offered with page images.
   */
  private fun showReaderModeMenu() {
    val anchor = findViewById<View>(R.id.goto_translation) ?: findViewById(R.id.toolbar)
    val popup = PopupMenu(this, anchor)
    val menu = popup.menu
    val mode = currentMode()
    val group = 1
    menu.add(group, MENU_MODE_MUSHAF, 0, R.string.tasnim_reader_mushaf)
      .setChecked(!showingTranslation && mode == ReaderMode.MUSHAF)
    if (hasTextPages()) {
      menu.add(group, MENU_MODE_TAJWEED, 1, R.string.tasnim_reader_tajweed)
        .setChecked(!showingTranslation && mode == ReaderMode.TAJWEED)
    }
    menu.add(group, MENU_MODE_PERSIAN, 2, R.string.tasnim_reader_persian)
      .setChecked(!showingTranslation && mode == ReaderMode.PERSIAN)
    menu.add(group, MENU_MODE_TRANSLATIONS, 3, R.string.tasnim_reader_translations)
      .setChecked(showingTranslation)
    menu.setGroupCheckable(group, true, true)
    popup.setOnMenuItemClickListener { item ->
      when (item.itemId) {
        MENU_MODE_MUSHAF -> showPages(tajweed = false)
        MENU_MODE_TAJWEED -> showPages(tajweed = true)
        MENU_MODE_PERSIAN -> {
          if (showingTranslation) switchToQuran()
          openAyahCards()
        }
        MENU_MODE_TRANSLATIONS -> translations?.let {
          if (ayahCards.isShowing) hideAyahCards()
          quranEventLogger.switchToTranslationMode(it.size)
          switchToTranslation()
        }
      }
      true
    }
    popup.show()
  }

  /**
   * The mushaf menu's «مصحف مدینه / مصحف هندی» switch: back to the Madinah page type the reader
   * left (text or images), or on to the IndoPak page images.
   */
  private fun switchEdition(indoPak: Boolean) {
    val onIndoPak = quranSettings.pageType == IndoPakPageProvider.PAGE_TYPE
    if (indoPak == onIndoPak) return
    if (indoPak) {
      TextMushaf.rememberMadinahPageType(this, quranSettings.pageType)
      switchMushaf(IndoPakPageProvider.PAGE_TYPE)
    } else {
      switchMushaf(TextMushaf.madinahPageType(this))
    }
  }

  /**
   * Opens [pageType]'s pages at the ayah the reader is on (the selected ayah, or the page's first):
   * the two prints number their pages differently, so the page is found again by ayah. The page
   * type is read when the app's screens are built, so the reader starts again over a fresh home.
   */
  private fun switchMushaf(pageType: String) {
    // the scrolling layer may be ahead of the pager underneath it
    val readerPage = currentPage
    val start = selectionStart
      ?: switchedAyah()
      ?: quranInfo.getPageBounds(readerPage).let { SuraAyah(it[0], it[1]) }
    val target = QuranInfo(
      if (pageType == IndoPakPageProvider.PAGE_TYPE) IndoPakDataSource() else MadaniV2DataSource()
    )
    val page = target.getPageFromSuraAyah(start.sura, start.ayah)
    quranSettings.pageType = pageType
    val home = Intent(this, TasnimLaunchActivity::class.java)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    val reader = Intent(this, PagerActivity::class.java)
      .putExtra("page", page)
      .putExtra(EXTRA_SWITCHED_SURA, start.sura)
      .putExtra(EXTRA_SWITCHED_AYAH, start.ayah)
    startActivities(arrayOf(home, reader))
    finish()
  }

  /**
   * The ayah this print was opened at by [switchMushaf], while the reader is still on its page:
   * switching back returns to where the reader was, not to the page of this page's first ayah.
   */
  private fun switchedAyah(): SuraAyah? {
    val sura = intent.getIntExtra(EXTRA_SWITCHED_SURA, 0)
    val ayah = intent.getIntExtra(EXTRA_SWITCHED_AYAH, 0)
    if (sura < 1 || ayah < 1) return null
    val page = quranInfo.getPageFromSuraAyah(sura, ayah)
    val onItsPage =
      if (scrollPages.isShowing) page == currentPage else isPageAt(page, viewPager.currentItem)
    return if (onItsPage) SuraAyah(sura, ayah) else null
  }

  /** The reader's own pages, plain or in tajweed colors. */
  private fun showPages(tajweed: Boolean) {
    if (slidingPanel.isPaneVisible) {
      slidingPanel.collapsePane()
    }
    if (showingTranslation) switchToQuran()
    hideAyahCards()
    setPagesMode(tajweed)
    // the first time tajweed is on, say what its colors mean
    if (tajweed && hasTextPages()) TajweedLegendSheet.showOnce(this, supportFragmentManager)
  }

  private fun hasTextPages() = quranSettings.pageType == MadaniV2PageProvider.PAGE_TYPE

  /** What is on screen: the cards, or the pages plain or in tajweed. */
  private fun currentMode(): ReaderMode = if (ayahCards.isShowing) ReaderMode.PERSIAN else pagesMode()

  /** How the pages are drawn (plain or tajweed). */
  private fun pagesMode(): ReaderMode =
    if (hasTextPages() && TextMushaf.isTajweed(this)) ReaderMode.TAJWEED else ReaderMode.MUSHAF

  private fun setPagesMode(tajweed: Boolean) {
    if (hasTextPages()) TextMushaf.setTajweed(this, tajweed)
  }

  /** The ayah cards, at the selected ayah or the first ayah on the page, under the reader's bars. */
  private fun openAyahCards() {
    if (slidingPanel.isPaneVisible) {
      slidingPanel.collapsePane()
    }
    hideScrollPages()
    val start = selectionStart ?: quranInfo.getPageBounds(currentPage).let { SuraAyah(it[0], it[1]) }
    // the bars come up over the cards (the tabs and the audio bar are the cards' controls)
    handler.removeMessages(MSG_HIDE_ACTIONBAR)
    toggleActionBarVisibility(true)
    ayahCards.state.barsVisible = !isActionBarHidden
    updateAyahCardsSettings()
    // the cards follow the pages' drawing (plain or tajweed); with page images, the plain mushaf
    val repository = if (hasTextPages()) {
      TextMushaf.repository(this)
    } else {
      TextMushaf.repository(this, MushafEdition.PLAIN_V2)
    }
    ayahCards.show(start, repository, toolBarArea.height, audioStatusBar.height + pageSliderArea.height)
    showAyahCardsFrameLabels(start.sura, start.ayah)
    onAyahCardsBackCallback.isEnabled = true
    // TV: the remote goes into the cards (phase 4)
    if (isTv()) TasnimTvMushaf.keepFocus(isActionBarHidden, currentFocus, tvReadingSurface(), overlay, viewPager)
    // the whole Quran's text, loaded once (not again while a load is still running)
    if (ayahCards.state.persian == null && persianTextJob?.isActive != true) {
      persianTextJob = lifecycleScope.launch {
        ayahCards.state.persian = persianTafsirRepository.tafsir(SuraAyah(1, 1), SuraAyah(114, 6))
          ?.associate { ayahKey(it.suraAyah.sura, it.suraAyah.ayah) to it.text }
      }
    }
  }

  /** Whether the scrolling pages can stand in for the reader's pages now. */
  private fun canScrollPages() = hasTextPages() && !showingTranslation && !ayahCards.isShowing

  /**
   * Shows or hides the scrolling pages for how the mushaf is set to be read (scrolling or turning
   * pages); auto-scroll keeps them up until it is closed.
   */
  private fun syncScrollReading() {
    val wanted = canScrollPages() && ReaderScrollPages.isScrollReading(this)
    if (wanted && !scrollPages.isShowing) {
      showScrollPages()
    } else if (!wanted && scrollPages.isShowing && !scrollPages.isAutoScrolling) {
      hideScrollPages()
    }
  }

  private fun showScrollPages() {
    updateScrollPagesSettings()
    scrollPages.state.lastPage = quranInfo.numberOfPages
    scrollPages.onSelection(selectionStart)
    val page = requestedPage.takeIf { isPageAt(it, viewPager.currentItem) } ?: currentPage
    scrollPages.show(page)
    onScrolledTo(page)
  }

  /** Back to the reader's pages, on the page the text had reached. */
  private fun hideScrollPages() {
    if (!scrollPages.isShowing) return
    val page = scrollPages.state.currentPage
    showPageBehindScrollPages(page)
    scrollPages.hide()
    requestedPage = page
    scrolledPages.tryEmit(currentPage)
    onAutoScrollBackCallback.isEnabled = false
  }

  /**
   * The text pages one under the other, moving up on their own from where the reader is, plain or
   * in tajweed colors as the reader's pages are; the reader's bars step aside for the text.
   */
  private fun startAutoScroll() {
    if (!hasTextPages() || showingTranslation) return
    if (slidingPanel.isPaneVisible) {
      slidingPanel.collapsePane()
    }
    if (selectionStart != null) {
      endAyahMode()
    }
    if (ayahCards.isShowing) {
      hideAyahCards()
    }
    handler.removeMessages(MSG_HIDE_ACTIONBAR)
    toggleActionBarVisibility(false)
    if (!scrollPages.isShowing) showScrollPages()
    scrollPages.startAuto()
    onAutoScrollBackCallback.isEnabled = true
  }

  /** Auto-scroll ends: on to reading by hand where the text is, scrolling or on the reader's pages. */
  private fun stopAutoScroll() {
    if (!scrollPages.isAutoScrolling) return
    scrollPages.stopAuto()
    onAutoScrollBackCallback.isEnabled = false
    syncScrollReading()
  }

  private fun showPageBehindScrollPages(page: Int) {
    val position = quranInfo.getPositionFromPage(page, isDualPageVisible)
    if (position != viewPager.currentItem) {
      viewPager.setCurrentItem(position, false)
    }
  }

  /** The bars and the last read page follow the scrolling pages, also within the pager's pair. */
  private fun onScrolledTo(page: Int) {
    requestedPage = page
    updateActionBarTitle(page)
    updatePageSlider(page)
    scrolledPages.tryEmit(page)
  }

  private fun updateScrollPagesSettings() {
    scrollPages.updateSettings(
      nightMode = quranSettings.isNightMode,
      nightBrightness = quranSettings.pageTextBrightness,
      // the page theme's paper (or the night background), as behind the pages
      paper = quranSettings.pageThemeBackgroundColor
    )
  }

  /** What the scrolling pages ask of the reader: the same as a touch on one of its pages. */
  private inner class ScrollPagesHandler : ScrollPagesActions {
    override fun onPage(page: Int) {
      showPageBehindScrollPages(page)
      onScrolledTo(page)
    }

    override fun onTap() {
      if (scrollPages.state.auto) {
        // the reader's bars may have come back with the system's: the text has the screen again
        if (!isActionBarHidden) toggleActionBarVisibility(false)
      } else if (selectionStart != null) {
        endAyahMode()
      } else {
        toggleActionBar()
      }
    }

    override fun onAyahLongPress(key: Int, bounds: MushafAyahBounds) {
      // the ayah toolbar over the ayah, placed like a page's: relative to the pages' view
      val location = IntArray(2)
      viewPager.getLocationInWindow(location)
      fun androidx.compose.ui.geometry.Rect.relative() = SelectionRectangle(
        left - location[0], top - location[1], right - location[0], bottom - location[1]
      )
      viewPager.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
      readingEventPresenter.onAyahSelection(
        AyahSelection.Ayah(
          SuraAyah(ayahKeySura(key), ayahKeyAyah(key)),
          SelectionIndicator.SelectedItemPosition(bounds.first.relative(), bounds.last.relative())
        )
      )
    }

    // the ayah's toolbar would stay where the ayah was: it closes as the text moves on
    override fun onDrag() {
      if (selectionStart != null && !slidingPanel.isPaneVisible) {
        readingEventPresenterBridge.clearSelectedAyah()
      }
    }

    override fun onSpeedChanged(speed: Int) = Unit

    override fun onCloseAuto() = stopAutoScroll()
  }

  /** The ayah cards' frame: the sura, juz and page number of the ayah at the top. */
  private fun showAyahCardsFrameLabels(sura: Int, ayah: Int) {
    val page = quranInfo.getPageFromSuraAyah(sura, ayah)
    ayahCards.setFrameLabels(
      quranDisplayData.getSuraName(this, sura, true),
      quranDisplayData.getJuzDisplayStringForPage(this, page),
      QuranUtils.getLocalizedNumber(page)
    )
  }

  private fun hideAyahCards() {
    ayahCards.hide()
    onAyahCardsBackCallback.isEnabled = false
    syncScrollReading()
  }

  private fun updateAyahCardsSettings() {
    ayahCards.updateSettings(
      nightMode = quranSettings.isNightMode,
      nightBrightness = quranSettings.pageTextBrightness,
      // the page theme's paper (or the night background), as behind the pages
      paper = quranSettings.pageThemeBackgroundColor,
      textSize = quranSettings.translationTextSize,
      ayahTextSize = quranSettings.ayahTextSize,
      columns = if (resources.configuration.screenWidthDp >= TWO_COLUMN_CARDS_DP) 2 else 1
    )
  }

  /** What the ayah cards ask of the reader: the same actions as its pages and ayah toolbar. */
  private inner class AyahCardsHandler : AyahCardsActions {
    override fun onTap() = toggleActionBar()

    override fun onPlay(sura: Int, ayah: Int) = playFromAyah(sura, ayah)

    override fun onBookmark(sura: Int, ayah: Int) = showAyahBookmarkSheet(SuraAyah(sura, ayah))

    override fun onShare(sura: Int, ayah: Int) {
      val suraAyah = SuraAyah(sura, ayah)
      showAyahShareSheet(suraAyah, suraAyah)
    }

    override fun onLongPress(sura: Int, ayah: Int, bounds: androidx.compose.ui.geometry.Rect) {
      // the ayah toolbar over the card, placed like a page's: relative to the pages' view
      val location = IntArray(2)
      viewPager.getLocationInWindow(location)
      val card = SelectionRectangle(
        bounds.left - location[0], bounds.top - location[1],
        bounds.right - location[0], bounds.bottom - location[1]
      )
      viewPager.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
      readingEventPresenter.onAyahSelection(
        AyahSelection.Ayah(SuraAyah(sura, ayah), SelectionIndicator.SelectedItemPosition(card, card))
      )
    }

    // the pages follow the cards, so the title, slider, last page and the tabs agree with them
    override fun onTopAyah(sura: Int, ayah: Int, byUser: Boolean) {
      // a card's ayah toolbar closes as the reader scrolls the cards on; turning the hidden pages
      // would move it as if it were on a page. The cards' own scrolls (opening at the selected
      // ayah, following the recitation) keep it
      if (byUser && selectionStart != null && !slidingPanel.isPaneVisible) {
        readingEventPresenterBridge.clearSelectedAyah()
      }
      showAyahCardsFrameLabels(sura, ayah)
      ensurePage(sura, ayah)
    }

    override fun onShowAllChanged(showAll: Boolean) = Unit
  }

  private fun showSlider(sliderPage: Int) {
    readingEventPresenterBridge.clearMenuForSelection()
    if (selectionStart == null && lastAudioRequest == null) {
      // start from the same ayah as the play button
      val page = currentPage
      readingEventPresenter.setDetailsPanelAyah(
        SuraAyah(quranDisplayData.safelyGetSuraOnPage(page), quranInfo.getFirstAyahOnPage(page))
      )
    }
    slidingPager.currentItem = sliderPage
    slidingPanel.showPane()
    // TODO there's got to be a better way than this hack
    // The issue is that smoothScrollTo returns if mCanSlide is false
    // and it's false when the panel is GONE and showPane only calls
    // requestLayout, and only in onLayout does mCanSlide become true.
    // So by posting this later it gives time for onLayout to run.
    handler.post { slidingPanel.expandPane() }
  }

  private fun promptForMultipleChoicePlay(
    page: Int, startSura: Int, startAyah: Int, startingSuraList: List<Int>
  ) {
    val adapter = ArrayAdapter<String>(this, android.R.layout.select_dialog_item)
    startingSuraList
      .map { quranDisplayData.getSuraName(this, it, false) }
      .onEach { adapter.add(it) }

    val suraList = if (startSura != startingSuraList[0]) {
      adapter.insert(getString(R.string.starting_page_label), 0)
      listOf(startSura) + startingSuraList
    } else {
      startingSuraList
    }

    val builder = AlertDialog.Builder(this)
      .setTitle(getString(R.string.playback_prompt_title))
      .setAdapter(adapter) { dialog: DialogInterface, i: Int ->
        if (i == 0) {
          playFromAyah(startSura, startAyah)
        } else {
          playFromAyah(suraList[i], 1)
        }
        dialog.dismiss()
        promptDialog = null
      }
    promptDialog = builder.create()
    promptDialog!!.show()
  }

  private inner class SlidingPanelListener : SlidingUpPanelLayout.PanelSlideListener {
    override fun onPanelSlide(panel: View, slideOffset: Float) {
    }

    override fun onPanelCollapsed(panel: View) {
      if (selectionStart != null) {
        endAyahMode()
      }
      slidingPanel.hidePane()
      readingEventPresenter.onPanelClosed()
      onClearAyahModeBackCallback.isEnabled = false
    }

    override fun onPanelExpanded(panel: View) {
      readingEventPresenter.onPanelOpened()
      onClearAyahModeBackCallback.isEnabled = true
    }

    override fun onPanelAnchored(panel: View) {
    }
  }

  companion object {
    private const val MENU_MODE_MUSHAF = 1
    private const val MENU_MODE_TAJWEED = 2
    private const val MENU_MODE_PERSIAN = 3
    private const val MENU_MODE_TRANSLATIONS = 4
    private val TEXT_SIZE_PREFERENCES = setOf(
      Constants.PREF_AYAH_TEXT_SIZE,
      Constants.PREF_TRANSLATION_TEXT_SIZE
    )
    private val PAGE_COLOR_PREFERENCES = setOf(
      Constants.PREF_PAGE_THEME,
      Constants.PREF_PAGE_APPEARANCE,
      Constants.PREF_APP_THEME,
      Constants.PREF_NIGHT_MODE_TEXT_BRIGHTNESS,
      Constants.PREF_NIGHT_MODE_BACKGROUND_BRIGHTNESS,
      Constants.PREF_USE_OLD_BACKGROUND
    )
    private const val AUDIO_DOWNLOAD_KEY = "AUDIO_DOWNLOAD_KEY"
    private const val LAST_READ_PAGE = "LAST_READ_PAGE"
    private const val LAST_READING_SESSION_ID = "LAST_READING_SESSION_ID"
    private const val LAST_READING_MODE_IS_TRANSLATION = "LAST_READING_MODE_IS_TRANSLATION"
    private const val LAST_ACTIONBAR_STATE = "LAST_ACTIONBAR_STATE"
    private const val LAST_SHOWING_AYAH_CARDS = "LAST_SHOWING_AYAH_CARDS"
    private const val LAST_AUTO_SCROLLING = "LAST_AUTO_SCROLLING"
    private const val LAST_FOLDING_STATE = "LAST_FOLDING_STATE"

    const val EXTRA_JUMP_TO_TRANSLATION: String = "jumpToTranslation"
    const val EXTRA_HIGHLIGHT_SURA: String = "highlightSura"
    const val EXTRA_HIGHLIGHT_AYAH: String = "highlightAyah"
    private const val EXTRA_SWITCHED_SURA = "switchedSura"
    private const val EXTRA_SWITCHED_AYAH = "switchedAyah"
    const val LAST_WAS_DUAL_PAGES: String = "wasDualPages"

    private const val DEFAULT_HIDE_AFTER_TIME: Long = 2000

    /** tablets this wide (10" in landscape and up) show the ayah cards in two columns */
    private const val TWO_COLUMN_CARDS_DP = 840

    const val MSG_HIDE_ACTIONBAR: Int = 1

    // AYAH ACTION PANEL STUFF
    // Max height of sliding panel (% of screen)
    private const val PANEL_MAX_HEIGHT = 0.6f
  }
}
