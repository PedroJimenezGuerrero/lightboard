package dev.lightboard.ime

import org.junit.Assert.assertEquals
import org.junit.Test

class SetupStepTest {
    private val me = "dev.lightboard.ime/dev.lightboard.ime.LightBoardService"
    private val other = "com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME"

    @Test fun notEnabledNeedsEnabling() = assertEquals(SetupStep.ENABLE, setupStep(me, listOf(other), me))
    @Test fun enabledButNotSelectedNeedsSelecting() = assertEquals(SetupStep.SELECT, setupStep(me, listOf(me, other), other))
    @Test fun enabledWithNoSelectionNeedsSelecting() = assertEquals(SetupStep.SELECT, setupStep(me, listOf(me), null))
    @Test fun enabledAndSelectedIsDone() = assertEquals(SetupStep.DONE, setupStep(me, listOf(me, other), me))
}
