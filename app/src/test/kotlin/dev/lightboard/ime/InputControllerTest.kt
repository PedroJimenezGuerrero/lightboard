package dev.lightboard.ime

import dev.lightboard.keyboard.EnterKind
import dev.lightboard.keyboard.KeyAction
import dev.lightboard.keyboard.KeyAction.SwitchPage
import dev.lightboard.keyboard.KeyAction.Text
import dev.lightboard.keyboard.Page
import dev.lightboard.keyboard.ShiftState
import org.junit.Assert.assertEquals
import org.junit.Test

class InputControllerTest {
    private val calls = mutableListOf<String>()
    private val states = mutableListOf<KeyboardState>()
    private var textBefore = ""
    private var capital = false
    private var now = 0L
    private val editor = object : Editor {
        override fun needsCapital() = capital
        override fun textBefore(count: Int) = textBefore.takeLast(count)
        override fun replaceBefore(count: Int, text: String) { calls.add("replace:$count:$text") }
        override fun commitText(text: String) { calls.add("text:$text") }
        override fun deleteBackward() { calls.add("delete") }
        override fun performEnter(kind: EnterKind) { calls.add("enter:$kind") }
        override fun moveCursor(steps: Int) { calls.add("move:$steps") }
        override fun selectWordsBackward(words: Int) { calls.add("select:$words") }
        override fun deleteSelectedWords() { calls.add("deleteWords") }
    }
    private val controller = InputController(editor, Language.ES, { now }) { states.add(it) }

    @Test fun fieldDecidesThePage() {
        controller.startInput(FieldKind.NUMBER, EnterKind.DONE)
        assertEquals(Page.NUMBER, controller.state.page)
        controller.onShiftDown(0); controller.onShiftUp()
        controller.startInput(FieldKind.TEXT, EnterKind.NEW_LINE)
        assertEquals(Page.LETTERS, controller.state.page)
        assertEquals(ShiftState.OFF, controller.state.shift)
    }

    @Test fun typingConsumesShift() {
        controller.onShiftDown(0); controller.onShiftUp()
        controller.onAction(Text("A"))
        assertEquals(listOf("text:A"), calls)
        assertEquals(ShiftState.OFF, controller.state.shift)
    }

    @Test fun languageCyclesAndSurvivesNewFields() {
        controller.onAction(KeyAction.NextLanguage)
        assertEquals(Language.EN, controller.state.language)
        controller.startInput(FieldKind.TEXT, EnterKind.NEW_LINE)
        assertEquals(Language.EN, controller.state.language)
        controller.onAction(KeyAction.NextLanguage)
        assertEquals(Language.ES, controller.state.language)
    }

    @Test fun spaceAfterSymbolReturnsToLetters() {
        controller.onAction(SwitchPage(Page.SYMBOLS))
        controller.onAction(Text("1"))
        controller.onAction(KeyAction.Space)
        assertEquals(listOf("text:1", "text: "), calls)
        assertEquals(Page.LETTERS, controller.state.page)
    }

    @Test fun spaceAloneStaysOnSymbols() {
        controller.onAction(SwitchPage(Page.SYMBOLS))
        controller.onAction(KeyAction.Space)
        assertEquals(Page.SYMBOLS, controller.state.page)
    }

    @Test fun deleteAndEnterReachTheEditor() {
        controller.startInput(FieldKind.TEXT, EnterKind.SEARCH)
        controller.onAction(KeyAction.Delete)
        controller.onAction(KeyAction.Enter)
        assertEquals(listOf("delete", "enter:SEARCH"), calls)
    }

    @Test fun reportsOnlyChanges() {
        controller.onAction(Text("a"))
        controller.onAction(KeyAction.Delete)
        assertEquals(0, states.size)
        controller.onAction(SwitchPage(Page.SYMBOLS))
        assertEquals(1, states.size)
    }

    @Test fun gesturesReachTheEditorAndKeepShift() {
        controller.onShiftDown(0); controller.onShiftUp()
        controller.onAction(KeyAction.MoveCursor(-2))
        controller.onAction(KeyAction.SelectWordsBackward(3))
        controller.onAction(KeyAction.DeleteSelectedWords)
        assertEquals(listOf("move:-2", "select:3", "deleteWords"), calls)
        assertEquals(ShiftState.ON, controller.state.shift)
    }

    @Test fun shiftOnlyChangesTextOnTheLettersPage() {
        controller.onShiftDown(0); controller.onShiftUp()
        assertEquals(ShiftState.ON, controller.state.textShift)
        controller.onAction(SwitchPage(Page.SYMBOLS))
        assertEquals(ShiftState.OFF, controller.state.textShift) // or π would become Π
    }

    private fun twoSpaces(after: String, gapMs: Long, field: FieldKind = FieldKind.TEXT): String {
        controller.startInput(field, EnterKind.NEW_LINE)
        controller.onAction(KeyAction.Space)
        textBefore = "$after "
        now += gapMs
        controller.onAction(KeyAction.Space)
        return calls.last()
    }

    @Test fun quickDoubleSpaceEndsTheSentence() = assertEquals("replace:1:. ", twoSpaces("hola", 300))

    @Test fun slowDoubleSpaceIsTwoSpaces() = assertEquals("text: ", twoSpaces("hola", 900))

    @Test fun doubleSpaceAfterASignIsTwoSpaces() = assertEquals("text: ", twoSpaces("hola.", 300))

    @Test fun doubleSpaceIsPlainInAddresses() = assertEquals("text: ", twoSpaces("hola", 300, FieldKind.URL))

    @Test fun doubleSpaceCanBeTurnedOff() {
        controller.doubleSpacePeriod = false
        assertEquals("text: ", twoSpaces("hola", 300))
    }

    @Test fun aKeyBetweenSpacesBreaksThePair() {
        controller.onAction(KeyAction.Space); controller.onAction(KeyAction.Delete)
        textBefore = "a "
        controller.onAction(KeyAction.Space)
        assertEquals("text: ", calls.last())
    }

    @Test fun shiftFollowsTheCursor() {
        capital = true
        controller.startInput(FieldKind.TEXT, EnterKind.NEW_LINE)
        assertEquals(ShiftState.ON, controller.state.shift)
        capital = false
        controller.onCursorMoved()
        assertEquals(ShiftState.OFF, controller.state.shift)
        capital = true
        controller.autoCapitalize = false
        controller.onCursorMoved()
        assertEquals(ShiftState.OFF, controller.state.shift)
    }
}
