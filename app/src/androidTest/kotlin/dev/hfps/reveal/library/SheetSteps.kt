package dev.hfps.reveal.library

import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.espresso.Espresso

/** Sheets are windows of their own: Back goes to the one that has the focus, which comes a little after it shows. */
object SheetSteps {
    /** Waits until the window that shows [tag] has the focus: what is typed or pressed next goes to it. */
    fun ComposeTestRule.waitForFocus(tag: String, timeoutMs: Long = 20_000L) = waitUntil(timeoutMs) {
        onAllNodes(hasTestTag(tag)).fetchSemanticsNodes(atLeastOneRootRequired = false).any {
            (it.root as? ViewRootForTest)?.view?.hasWindowFocus() == true
        }
    }

    /** Back, once the sheet that shows [tag] would take it; waits until it is gone. */
    fun ComposeTestRule.closeSheet(tag: String, timeoutMs: Long = 20_000L) {
        waitForFocus(tag, timeoutMs)
        Espresso.pressBack()
        waitUntil(timeoutMs) {
            onAllNodes(hasTestTag(tag)).fetchSemanticsNodes(atLeastOneRootRequired = false).isEmpty()
        }
    }
}
