package com.youssef.chouf

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The real screens, rendered to PNG on the JVM.
 *
 * This is not a claim that the app works on a phone: it proves what is drawn, in which order, in
 * Arabic, right to left, at a Pixel 7 size. Video playback, the glass backdrop sampling, the
 * status bar insets and touch behaviour are not in here, because a JVM render cannot show them.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ScreenshotTest {

    @get:Rule
    val rule = createComposeRule()

    @Composable
    private fun Frame(content: @Composable () -> Unit) {
        ChoufTheme {
            // The JVM renderer cannot compile the lens shader, and a device below Android 13
            // cannot run it either: both get the fill-only tier, which is what these images show.
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                Glass.EffectsEnabled provides false
            ) {
                content()
            }
        }
    }

    @Test
    fun theHomeTab() {
        rule.setContent { Frame { ChoufApp() } }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/screenshots/01_home.png")
    }

    @Test
    fun theReelsTab() {
        // An empty feed on purpose: this renders the screen's own chrome - the title, the field,
        // the add button - without asking the network for anything.
        rule.setContent { Frame { ReelsScreen(seeded = emptyList()) } }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/screenshots/02_reels.png")
    }

    @Test
    fun theRecentTab() {
        rule.setContent { Frame { RecentScreen() } }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/screenshots/03_recent.png")
    }

    @Test
    fun tappingATabChangesTheScreen() {
        rule.setContent { Frame { ChoufApp() } }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/screenshots/04_before_the_tap.png")

        rule.onNodeWithTag("tab_2").performClick()
        rule.waitForIdle()

        rule.onRoot().captureRoboImage("build/screenshots/05_after_the_tap.png")
    }
}
