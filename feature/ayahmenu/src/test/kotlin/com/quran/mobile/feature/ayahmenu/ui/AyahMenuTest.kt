package com.quran.mobile.feature.ayahmenu.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.quran.data.model.SuraAyah
import com.quran.data.model.selection.SelectionIndicator
import com.quran.mobile.feature.ayahmenu.state.AyahMenuEvent
import com.quran.mobile.feature.ayahmenu.state.AyahMenuState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w427dp-h952dp")
class AyahMenuTest {
  @get:Rule val compose = createComposeRule()

  private val events = mutableListOf<AyahMenuEvent>()
  private val state = mutableStateOf(menuFor(SuraAyah(2, 33)))

  private fun menuFor(ayah: SuraAyah) = AyahMenuState.Visible(
    start = ayah,
    end = ayah,
    position = SelectionIndicator.None,
    eventSink = { events += it }
  )

  // Tasnim: share opens Tasnim's share sheet (outside the menu) instead of the link/text options
  @Test
  fun `share asks for Tasnim's share sheet`() {
    compose.setContent { AyahMenu(state.value) }

    compose.onNodeWithText("Share").performClick()
    compose.onNodeWithText("Play").assertIsDisplayed()
    compose.runOnIdle { assertThat(events).containsExactly(AyahMenuEvent.OpenShareSheet) }
  }

  @Test
  fun `the Persian tafsir row asks for the tafsir`() {
    compose.setContent { AyahMenu(state.value) }

    compose.onNodeWithText("Persian tafsir").performClick()
    compose.runOnIdle { assertThat(events).containsExactly(AyahMenuEvent.ShowPersianTafsir) }
  }

  @Test
  fun `selecting another ayah leaves the share options`() {
    compose.setContent { AyahMenu(state.value) }
    compose.onNodeWithText("Share").performClick()

    state.value = menuFor(SuraAyah(2, 34))

    compose.onNodeWithText("Play").assertIsDisplayed()
  }
}
