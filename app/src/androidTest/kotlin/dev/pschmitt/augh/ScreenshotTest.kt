package dev.pschmitt.augh

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.ClassRule
import org.junit.Test
import org.junit.runner.RunWith
import tools.fastlane.screengrab.Screengrab
import tools.fastlane.screengrab.UiAutomatorScreenshotStrategy
import tools.fastlane.screengrab.locale.LocaleTestRule

/**
 * Captures Play Store listing screenshots (en-US only, see fastlane/Screengrabfile): the pile, a
 * sign being edited, and the sign held up.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotTest {
    companion object {
        @get:ClassRule @JvmStatic val localeTestRule = LocaleTestRule()
    }

    /** Menus, page changes and rotations have to be over before a picture is taken. */
    private fun capture(name: String) {
        device.waitForIdle()
        Thread.sleep(900)
        Screengrab.screenshot(name)
    }

    @Test
    fun captureStoreScreenshots() {
        Screengrab.setDefaultScreenshotStrategy(UiAutomatorScreenshotStrategy())
        saveSigns(TEST_SIGNS)
        ActivityScenario.launch(MainActivity::class.java).use {
            findText("New sign")
            capture("01_home")

            tapDesc("Edit PLEASE WAIT")
            findText("Show it")
            capture("02_editor")

            tapText("Letters")
            capture("03_letters")

            tapText("Motion")
            capture("04_motion")

            tapText("Show it")
            findText("Close")
            capture("05_present")
        }
    }
}
