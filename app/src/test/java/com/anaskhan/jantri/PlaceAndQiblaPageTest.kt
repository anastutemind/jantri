package com.anaskhan.jantri

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.core.Compass
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.ui.PlacePage
import com.anaskhan.jantri.ui.QiblaPage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The place page and the compass say the right thing in every design, and never point anywhere they are not sure of. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h900dp-xhdpi")
class PlaceAndQiblaPageTest {
    @get:Rule val rule = createComposeRule()
    private val panjim = Settings(placeName = "Panjim, Goa", lat = 15.4989, lng = 73.8278, placeAsked = true, placeIsGuess = false)

    @Test fun `the compass in Zameen`() = compass(Design.ZAMEEN)
    @Test fun `the compass in Tasbih`() = compass(Design.TASBIH)
    @Test fun `the compass in Zeena`() = compass(Design.ZEENA)
    @Test fun `the compass in Saaya`() = compass(Design.SAAYA)
    @Test fun `the compass in Saahul`() = compass(Design.SAAHUL)

    private fun compass(design: Design) {
        val now = mutableStateOf(Compass(Compass.State.WAITING)); val at = mutableStateOf(panjim); var place = 0
        rule.setContent { Stage(true, design) { Column(Modifier.verticalScroll(rememberScrollState())) { QiblaPage(at.value, now, {}, { place++ }, 24.dp) } } }
        fun shows(c: Compass, words: String, description: Boolean = false) {
            rule.runOnIdle { now.value = c }; rule.waitForIdle()
            (if (description) rule.onNodeWithContentDescription(words) else rule.onNodeWithText(words)).assertIsDisplayed()
        }
        rule.onNodeWithText("One moment").assertIsDisplayed()
        shows(Compass(Compass.State.SURE, 247.6f), "Turn right, a little more", true)
        shows(Compass(Compass.State.SURE, 295f), "Turn left, almost there", true)
        shows(Compass(Compass.State.SURE, 284f), "Facing the qibla")
        shows(Compass(Compass.State.SURE, 105f), "Turn around")
        shows(Compass(Compass.State.UNSURE, 284f), "Not sure yet")
        rule.onNodeWithText("Facing the qibla").assertDoesNotExist()
        shows(Compass(Compass.State.NONE), "286° from north")
        // A place nobody has chosen gives no direction, whatever the compass says.
        rule.runOnIdle { at.value = panjim.copy(placeIsGuess = true) }
        shows(Compass(Compass.State.SURE, 284f), "Where are you?")
        rule.onNodeWithText("Facing the qibla").assertDoesNotExist()
        rule.onNodeWithText("Set your place").performClick(); rule.runOnIdle { assertEquals(1, place) }
    }

    @Test fun `the place page keeps every way to set a place`() {
        val at = mutableStateOf(panjim); var opened = 0
        rule.setContent { Stage(false, Design.TASBIH) { Column(Modifier.verticalScroll(rememberScrollState())) { PlacePage(at.value, { at.value = it }, {}, { opened++ }, 24.dp) } } }
        rule.onNodeWithText("Panjim").assertIsDisplayed()
        rule.onNodeWithText("Find your town").assertIsDisplayed()
        rule.onNodeWithContentDescription("Use my current location").assertIsDisplayed()
        // The box it opens has two fields to type in, which this test machine never finishes laying out; the phone walk opens it.
        rule.onNodeWithText("Edit", substring = true).assertHasClickAction()
        rule.onNodeWithText("Qibla from here", substring = true).performClick(); rule.runOnIdle { assertEquals(1, opened) }
    }
}
