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
    private val editor = object : Editor {
        override fun commitText(text: String) { calls.add("text:$text") }
        override fun deleteBackward() { calls.add("delete") }
        override fun performEnter(kind: EnterKind) { calls.add("enter:$kind") }
        override fun moveCursor(steps: Int) { calls.add("move:$steps") }
        override fun selectWordsBackward(words: Int) { calls.add("select:$words") }
        override fun deleteSelectedWords() { calls.add("deleteWords") }
    }
    private val controller = InputController(editor, Language.ES) { states.add(it) }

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
}
