package dev.pschmitt.augh

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

private fun sign(id: Long, pair: ColorPair, vararg texts: String) =
    Sign(id, texts.map { Page(it, Look().with(pair)) })

/** Made-up signs, one per kind of stripe. */
internal val TEST_SIGNS =
    Library(
        signs =
            listOf(
                Sign(
                    1,
                    listOf(
                        Page("PLEASE WAIT", Look().with(COLOR_PAIRS[0])),
                        Page("BACK IN 5", Look().with(COLOR_PAIRS[1])),
                        Page("THANKS!", Look().with(COLOR_PAIRS[2])),
                    ),
                    tapAction = TapAction.NEXT_PAGE,
                ),
                sign(2, COLOR_PAIRS[2], "one sec…"),
                sign(3, COLOR_PAIRS[5], "TAXI!"),
                sign(4, COLOR_PAIRS[3], "HAPPY BIRTHDAY", "Cake is in the kitchen"),
                sign(5, COLOR_PAIRS[1], "LOUDER"),
                sign(6, COLOR_PAIRS[4], "ARRIVALS: GRANDMA"),
            ),
        currentId = 1,
    )

internal fun saveSigns(library: Library) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    // Android explains full screen once, in front of the first sign shown
    device.executeShellCommand("settings put secure immersive_mode_confirmations confirmed")
    instrumentation.runOnMainSync {
        LibraryStore.get(instrumentation.targetContext).update { library }
    }
}

internal val savedSigns: Library
    get() = LibraryStore.get(InstrumentationRegistry.getInstrumentation().targetContext).library

internal val device: UiDevice
    get() = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

/** The first wait can be long: a cold emulator takes its time for the first frame. */
internal fun find(selector: BySelector, timeout: Long = 30_000): UiObject2 =
    checkNotNull(device.wait(Until.findObject(selector), timeout)) { "Not on screen: $selector" }

internal fun findText(text: String) = find(By.text(text))

internal fun findDesc(description: String) = find(By.desc(description))

/** Compose may replace what was found before it is tapped. */
private fun tap(selector: BySelector) {
    repeat(4) {
        try {
            return find(selector).click()
        } catch (_: StaleObjectException) {
            Thread.sleep(200)
        }
    }
    find(selector).click()
}

internal fun tapText(text: String) = tap(By.text(text))

internal fun tapDesc(description: String) = tap(By.desc(description))
