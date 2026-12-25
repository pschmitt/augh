package dev.pschmitt.augh

import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.Until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivitySmokeTest {
    private fun intent(action: String) =
        Intent(action)
            .setClass(
                InstrumentationRegistry.getInstrumentation().targetContext,
                MainActivity::class.java,
            )

    private fun waitUntil(what: String, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Timed out: $what" }
            Thread.sleep(100)
        }
    }

    @Test
    fun aNewSignIsWrittenShownAndKept() {
        saveSigns(Library())
        ActivityScenario.launch(MainActivity::class.java).use {
            tapText("New sign")
            waitUntil("written") {
                try {
                    find(By.clazz("android.widget.EditText")).text = "HELLO THERE"
                } catch (_: StaleObjectException) {
                    // Typed into again below
                }
                Thread.sleep(300)
                savedSigns.signs.singleOrNull()?.page?.text == "HELLO THERE"
            }
            tapText("Done")
            tapText("Show it")
            findText("Close")
            findText("HELLO THERE")
            tapText("Close")
            tapText("My signs")
            findText("New sign")
            findDesc("Edit HELLO THERE")
        }
        assertEquals(listOf("HELLO THERE"), savedSigns.signs.map { it.page.text })
        assertEquals(listOf("HELLO THERE"), savedSigns.recentTexts)
    }

    @Test
    fun aSignLeftEmptyIsNotKept() {
        saveSigns(TEST_SIGNS)
        ActivityScenario.launch(MainActivity::class.java).use {
            tapText("New sign")
            tapText("Done")
            tapText("My signs")
            findText("New sign")
        }
        assertEquals(TEST_SIGNS.signs, savedSigns.signs)
    }

    @Test
    fun aDeletedSignCanBeBroughtBack() {
        saveSigns(TEST_SIGNS)
        ActivityScenario.launch(MainActivity::class.java).use {
            tapDesc("More for PLEASE WAIT")
            tapText("Delete")
            findText("Sign deleted")
            waitUntil("deleted") { savedSigns.sign(1) == null }
            tapText("Undo")
            waitUntil("restored") { savedSigns.signs == TEST_SIGNS.signs }
        }
    }

    @Test
    fun pagesAreMovedAndDeletedWithoutDragging() {
        saveSigns(TEST_SIGNS)
        fun texts() = savedSigns.sign(1)?.pages?.map { it.text }
        ActivityScenario.launch(MainActivity::class.java).use {
            tapDesc("Edit PLEASE WAIT")
            tapDesc("Page options")
            tapText("Move right")
            waitUntil("moved") { texts() == listOf("BACK IN 5", "PLEASE WAIT", "THANKS!") }
            tapDesc("Page options")
            tapText("Delete page")
            waitUntil("deleted") { texts() == listOf("BACK IN 5", "THANKS!") }
            tapText("Undo")
            waitUntil("restored") { texts() == listOf("BACK IN 5", "PLEASE WAIT", "THANKS!") }
        }
    }

    @Test
    fun aShownSignIsSwipedFromPageToPage() {
        saveSigns(TEST_SIGNS)
        fun swipe(left: Boolean) {
            val (from, to) = if (left) 0.7f to 0.3f else 0.3f to 0.7f
            val y = device.displayHeight / 2
            val width = device.displayWidth
            device.swipe((width * from).toInt(), y, (width * to).toInt(), y, 12)
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            tapText("PLEASE WAIT")
            findDesc("Page 1 of 3")
            device.waitForIdle()
            swipe(left = true)
            findDesc("Page 2 of 3")
            swipe(left = true)
            findDesc("Page 3 of 3")
            swipe(left = false)
            findDesc("Page 2 of 3")
            tapText("Close")
            findText("New sign")
        }
    }

    @Test
    fun anotherAppPresentsWithoutTouchingTheSavedSigns() {
        saveSigns(TEST_SIGNS)
        val present =
            intent(AughIntents.ACTION_PRESENT)
                .putExtra(AughIntents.EXTRA_PAGES, arrayOf("FROM OUTSIDE", "SECOND"))
                .putExtra(AughIntents.EXTRA_BACKGROUND, "MINT")
        ActivityScenario.launch<MainActivity>(present).use { scenario ->
            findText("FROM OUTSIDE")
            scenario.onActivity { it.startActivity(intent(AughIntents.ACTION_NEXT_PAGE)) }
            findText("SECOND")
            // The saved tap action goes to the next page, and there is none
            scenario.onActivity { it.startActivity(intent(AughIntents.ACTION_TRIGGER_ACTION)) }
            assertTrue(device.wait(Until.hasObject(By.desc("Page 2 of 2")), 10_000))
            tapText("Close")
            findText("New sign")
        }
        assertEquals(TEST_SIGNS, savedSigns)
    }
}
