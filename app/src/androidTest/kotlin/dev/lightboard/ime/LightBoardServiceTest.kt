package dev.lightboard.ime

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.os.ParcelFileDescriptor
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import android.view.inspector.WindowInspector
import android.widget.EditText
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import dev.lightboard.keyboard.KeyAction
import dev.lightboard.keyboard.KeyboardGeometry
import dev.lightboard.keyboard.KeyboardView
import dev.lightboard.keyboard.Page
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LightBoardServiceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val target = instrumentation.targetContext
    private val ime = "dev.lightboard.ime/.LightBoardService"
    private var previousIme: String? = null
    private val prefs = target.getSharedPreferences("lightboard", Context.MODE_PRIVATE)
    private var previousPrefs: Map<String, *> = emptyMap<String, Any>()

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }

    @Before fun enableKeyboard() {
        // Settings are read back by the assertions below; this only prepares them.
        previousIme = Settings.Secure.getString(target.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        // English letters, so the taps below land on the keys this test expects.
        previousPrefs = HashMap(prefs.all)
        // The owner may have LightBoard set up differently; the tests expect the defaults.
        prefs.edit().clear().putString("language", "en").commit()
        // The system registers a freshly installed IME a moment later; wait for it.
        val deadline = System.currentTimeMillis() + 15_000
        while (!shell("ime list -a -s").contains(ime) && System.currentTimeMillis() < deadline) Thread.sleep(300)
        shell("ime enable $ime")
        shell("ime set $ime")
        check(shell("settings get secure default_input_method").trim() == ime) { "could not select LightBoard" }
    }

    @After fun restoreKeyboard() {
        previousIme?.let { shell("ime set $it") }
        val edit = prefs.edit().clear()
        for ((key, value) in previousPrefs) when (value) {
            is String -> edit.putString(key, value)
            is Boolean -> edit.putBoolean(key, value)
            is Int -> edit.putInt(key, value)
        }
        edit.commit()
    }

    /** Top and height of the keyboard window, taken from the IME insets of the host screen. */
    private fun keyboardWindow(scenario: ActivityScenario<HostActivity>): Pair<Int, Int> {
        var result: Pair<Int, Int>? = null
        val deadline = System.currentTimeMillis() + 8_000
        while (result == null && System.currentTimeMillis() < deadline) {
            scenario.onActivity { activity ->
                if (!activity.hasWindowFocus()) return@onActivity
                val insets = ViewCompat.getRootWindowInsets(activity.window.decorView) ?: return@onActivity
                if (insets.isVisible(WindowInsetsCompat.Type.ime())) {
                    val height = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
                    result = activity.resources.displayMetrics.heightPixels - height to height
                }
            }
            if (result == null) Thread.sleep(200)
        }
        return requireNotNull(result) { "keyboard did not appear" }
    }

    private fun keyCenter(scenario: ActivityScenario<HostActivity>, action: KeyAction): Pair<Int, Int> {
        var navBottom = 0
        scenario.onActivity { activity ->
            navBottom = ViewCompat.getRootWindowInsets(activity.window.decorView)
                ?.getInsets(WindowInsetsCompat.Type.systemBars())?.bottom ?: 0
        }
        val (top, height) = keyboardWindow(scenario)
        val displayWidth = instrumentation.targetContext.resources.displayMetrics.widthPixels
        val layout = LayoutRepository(target.assets).get(Language.EN, Page.LETTERS, FieldKind.TEXT)
        val geometry = KeyboardGeometry(layout, displayWidth.toFloat(), (height - navBottom).toFloat())
        val key = geometry.keys.first { it.key.action == action }
        return (key.left + key.right).toInt() / 2 to top + ((key.top + key.bottom) / 2).toInt()
    }

    private fun tap(scenario: ActivityScenario<HostActivity>, action: KeyAction) {
        val (x, y) = keyCenter(scenario, action)
        tapAt(x, y)
        Thread.sleep(60)
    }

    private fun text(scenario: ActivityScenario<HostActivity>, pick: (HostActivity) -> EditText): String {
        var value = ""
        scenario.onActivity { value = pick(it).text.toString() }
        return value
    }

    /** Focuses a field and asks for the keyboard, as a tap on the field would. */
    private fun focus(scenario: ActivityScenario<HostActivity>, pick: (HostActivity) -> EditText) {
        scenario.onActivity { activity ->
            val view = pick(activity)
            view.requestFocus()
            activity.getSystemService(InputMethodManager::class.java).showSoftInput(view, 0)
        }
    }

    private fun tapAt(x: Int, y: Int) {
        val now = SystemClock.uptimeMillis()
        instrumentation.sendPointerSync(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x.toFloat(), y.toFloat(), 0))
        instrumentation.sendPointerSync(MotionEvent.obtain(now, now + 60, MotionEvent.ACTION_UP, x.toFloat(), y.toFloat(), 0))
    }

    @Test fun typedLettersAppearInField() {
        ActivityScenario.launch(HostActivity::class.java).use { scenario ->
            focus(scenario) { it.first }
            keyboardWindow(scenario)
            for (letter in listOf("h", "o", "l", "a")) tap(scenario, KeyAction.Text(letter))
            tap(scenario, KeyAction.Space) // bottom row: must sit above the navigation bar
            Thread.sleep(300)
            assertEquals("hola ", text(scenario) { it.first })
        }
    }

    @Test fun holdingDeleteStopsWhenFocusMoves() {
        ActivityScenario.launch(HostActivity::class.java).use { scenario ->
            focus(scenario) { it.first }
            keyboardWindow(scenario)
            for (letter in listOf("h", "o", "l", "a")) tap(scenario, KeyAction.Text(letter))
            scenario.onActivity { it.second.setText("untouched"); it.second.setSelection(9) }
            val (x, y) = keyCenter(scenario, KeyAction.Delete)
            val start = SystemClock.uptimeMillis()
            instrumentation.sendPointerSync(MotionEvent.obtain(start, start, MotionEvent.ACTION_DOWN, x.toFloat(), y.toFloat(), 0))
            Thread.sleep(600) // repeat has started
            focus(scenario) { it.second }
            Thread.sleep(300)
            val end = SystemClock.uptimeMillis()
            instrumentation.sendPointerSync(MotionEvent.obtain(start, end, MotionEvent.ACTION_UP, x.toFloat(), y.toFloat(), 0))
            Thread.sleep(300)
            assertEquals("untouched", text(scenario) { it.second })
            assertTrue(text(scenario) { it.first }.length < 4)
        }
    }

    @Test fun capsLockSurvivesAnInputRestart() {
        ActivityScenario.launch(HostActivity::class.java).use { scenario ->
            focus(scenario) { it.first }
            keyboardWindow(scenario)
            Thread.sleep(500)
            tap(scenario, KeyAction.Shift); tap(scenario, KeyAction.Shift)
            tap(scenario, KeyAction.Text("a"))
            scenario.onActivity { it.getSystemService(InputMethodManager::class.java).restartInput(it.first) }
            Thread.sleep(500)
            tap(scenario, KeyAction.Text("a"))
            Thread.sleep(300)
            assertEquals("AA", text(scenario) { it.first })
        }
    }

    /** Four full-height rows above the navigation bar. */
    private fun assertKeyboardFits(scenario: ActivityScenario<HostActivity>, moment: String) {
        focus(scenario) { it.first }
        keyboardWindow(scenario)
        Thread.sleep(700)
        scenario.onActivity { activity ->
            val view = WindowInspector.getGlobalWindowViews().firstNotNullOf(::findKeyboard)
            val bar = ViewCompat.getRootWindowInsets(activity.window.decorView)!!
                .getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            assertTrue("$moment: padding ${view.paddingBottom}, bar $bar", view.paddingBottom >= bar)
            val row = (54 * activity.resources.displayMetrics.density).toInt()
            assertEquals("$moment: rows", 4 * row, view.keysHeight())
        }
    }

    private fun findKeyboard(view: View): KeyboardView? = when (view) {
        is KeyboardView -> view.takeIf { it.isShown }
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { findKeyboard(view.getChildAt(it)) }
        else -> null
    }

    @Test fun keyboardFitsAfterThemeChanges() {
        val night = shell("cmd uimode night").trim().substringAfterLast(' ')
        try {
            ActivityScenario.launch(HostActivity::class.java).use { assertKeyboardFits(it, "first show") }
            for (mode in listOf("no", "yes")) {
                shell("cmd uimode night $mode")
                Thread.sleep(1000)
                ActivityScenario.launch(HostActivity::class.java).use { assertKeyboardFits(it, "night $mode") }
            }
        } finally {
            shell("cmd uimode night $night")
        }
    }

    private fun swipe(from: Pair<Int, Int>, dx: Int) {
        val start = SystemClock.uptimeMillis()
        fun send(action: Int, x: Int) = instrumentation.sendPointerSync(MotionEvent.obtain(
            start, SystemClock.uptimeMillis(), action, x.toFloat(), from.second.toFloat(), 0))
        send(MotionEvent.ACTION_DOWN, from.first)
        for (i in 1..8) send(MotionEvent.ACTION_MOVE, from.first + dx * i / 8)
        send(MotionEvent.ACTION_UP, from.first + dx)
        Thread.sleep(300)
    }

    /** Centre of a key on screen, asked to the keyboard itself, which runs in this process. */
    private fun keyOnScreen(action: KeyAction): Pair<Int, Int> {
        var result: Pair<Int, Int>? = null
        val deadline = System.currentTimeMillis() + 8_000
        while (result == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(300)
            instrumentation.runOnMainSync {
                val view = WindowInspector.getGlobalWindowViews().firstNotNullOfOrNull(::findKeyboard)
                if (view == null || view.height == 0) return@runOnMainSync
                val layout = LayoutRepository(target.assets).get(Language.EN, Page.LETTERS, FieldKind.TEXT)
                val geometry = KeyboardGeometry(layout, view.width.toFloat(), (view.height - view.paddingBottom).toFloat())
                val key = geometry.keys.first { it.key.action == action }
                val origin = IntArray(2).also(view::getLocationOnScreen)
                result = origin[0] + ((key.left + key.right) / 2).toInt() to origin[1] + ((key.top + key.bottom) / 2).toInt()
            }
        }
        return requireNotNull(result) { "keyboard did not appear" }
    }

    /** Browsers answer the keyboard through their own code, not through EditText. */
    @Test fun gesturesWorkInAWebPage() {
        val report = File(target.filesDir, WebHostActivity.REPORT).apply { delete() }
        fun waitFor(expected: String) {
            val deadline = System.currentTimeMillis() + 3_000
            fun read() = if (report.exists()) report.readText() else null
            while (read() != expected && System.currentTimeMillis() < deadline) Thread.sleep(100)
            assertEquals(expected, read())
        }
        try {
            target.startActivity(Intent(target, WebHostActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            val unit = target.resources.displayMetrics.widthPixels / 10
            swipe(keyOnScreen(KeyAction.Delete), -unit * 13 / 10)
            waitFor("uno ")
            swipe(keyOnScreen(KeyAction.Space), -unit)
            keyOnScreen(KeyAction.Text("j")).let { (x, y) -> tapAt(x, y) }
            waitFor("unoj ")
        } finally {
            shell("input keyevent HOME")
            report.delete()
        }
    }

    /** The letters shown enlarged while pressing "t" (first row) and "h". */
    private fun previewsWhilePressing(inputType: Int): List<String?> {
        val shown = mutableListOf<String?>()
        ActivityScenario.launch(HostActivity::class.java).use { scenario ->
            scenario.onActivity { it.first.inputType = inputType }
            focus(scenario) { it.first }
            keyboardWindow(scenario)
            Thread.sleep(400)
            for (letter in listOf("t", "h")) {
                val (x, y) = keyOnScreen(KeyAction.Text(letter))
                val start = SystemClock.uptimeMillis()
                instrumentation.sendPointerSync(MotionEvent.obtain(start, start, MotionEvent.ACTION_DOWN, x.toFloat(), y.toFloat(), 0))
                Thread.sleep(100)
                instrumentation.runOnMainSync {
                    shown += WindowInspector.getGlobalWindowViews().firstNotNullOf(::findKeyboard).previewedText
                }
                instrumentation.sendPointerSync(MotionEvent.obtain(
                    start, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, x.toFloat(), y.toFloat(), 0))
            }
        }
        return shown
    }

    @Test fun pressedKeyIsEnlargedExceptInPasswords() {
        assertEquals(listOf("t", "h"), previewsWhilePressing(InputType.TYPE_CLASS_TEXT))
        assertEquals(listOf(null, null), previewsWhilePressing(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD))
    }

    @Test fun themeChoiceAppliesTheNextTimeTheKeyboardOpens() {
        for (mode in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            val chosen = Preferences(theme = mode, keyBorders = false)
            PreferenceStore(prefs).save(chosen)
            ActivityScenario.launch(HostActivity::class.java).use { scenario ->
                focus(scenario) { it.first }
                keyboardWindow(scenario)
                Thread.sleep(300)
                scenario.onActivity {
                    val view = WindowInspector.getGlobalWindowViews().firstNotNullOf(::findKeyboard)
                    assertEquals(keyboardTheme(target, chosen, mode == ThemeMode.DARK), view.theme)
                }
            }
        }
    }

    private fun KeyboardView.keysHeight() = height - paddingBottom

    @Test fun sentencesStartWithACapital() {
        ActivityScenario.launch(HostActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.first.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            }
            focus(scenario) { it.first }
            keyboardWindow(scenario)
            Thread.sleep(400)
            for (letter in listOf("h", "o", "l", "a")) tap(scenario, KeyAction.Text(letter))
            tap(scenario, KeyAction.Space); tap(scenario, KeyAction.Space) // becomes ". "
            tap(scenario, KeyAction.Text("o")); tap(scenario, KeyAction.Text("k"))
            Thread.sleep(300)
            assertEquals("Hola. Ok", text(scenario) { it.first })
        }
    }

    @Test fun sizeOptionsChangeTheHeightAndNeverPassHalfTheScreen() {
        val metrics = target.resources.displayMetrics
        fun heightWith(preferences: Preferences): Int {
            PreferenceStore(prefs).save(preferences)
            var height = 0
            ActivityScenario.launch(HostActivity::class.java).use { scenario ->
                focus(scenario) { it.first }
                keyboardWindow(scenario)
                Thread.sleep(500)
                scenario.onActivity {
                    height = WindowInspector.getGlobalWindowViews().firstNotNullOf(::findKeyboard).keysHeight()
                }
            }
            return height
        }
        fun rows(count: Int, percent: Int) = count * (54 * metrics.density * percent / 100).toInt()
        assertEquals(rows(4, 80), heightWith(Preferences(heightPercent = 80)))
        assertEquals(minOf(rows(5, 130), metrics.heightPixels / 2),
            heightWith(Preferences(numberRow = true, heightPercent = 130)))
    }

    @Test fun changesApplyToTheOpenKeyboard() {
        ActivityScenario.launch(HostActivity::class.java).use { scenario ->
            focus(scenario) { it.first }
            keyboardWindow(scenario)
            Thread.sleep(300)
            val chosen = Preferences(theme = ThemeMode.LIGHT, heightPercent = 120)
            scenario.onActivity { PreferenceStore(prefs).save(chosen) }
            Thread.sleep(500)
            scenario.onActivity {
                val view = WindowInspector.getGlobalWindowViews().firstNotNullOf(::findKeyboard)
                assertEquals(keyboardTheme(target, chosen, false), view.theme)
                assertEquals(4 * (54 * target.resources.displayMetrics.density * 120 / 100).toInt(), view.keysHeight())
            }
        }
    }

    private fun nodes(root: AccessibilityNodeInfo?): Sequence<AccessibilityNodeInfo> = sequence {
        if (root == null) return@sequence
        yield(root)
        for (i in 0 until root.childCount) yieldAll(nodes(root.getChild(i)))
    }

    /** Clicks the option with this label, scrolling down to it if needed. */
    private fun click(label: String) {
        val automation = instrumentation.uiAutomation
        repeat(12) {
            val all = nodes(automation.rootInActiveWindow).toList()
            var node = all.firstOrNull { it.text?.toString() == label && it.isVisibleToUser }
            while (node != null && !node.isClickable) node = node.parent
            if (node != null) {
                node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                Thread.sleep(150)
                return
            }
            all.firstOrNull { it.isScrollable }?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            Thread.sleep(300)
        }
        throw AssertionError("no option called $label")
    }

    @Test fun everyOptionSavesItsOwnValue() {
        val store = PreferenceStore(prefs)
        ActivityScenario.launch(SetupActivity::class.java).use {
            var expected = Preferences()
            fun change(label: Int, next: Preferences) {
                click(target.getString(label))
                assertEquals(target.getString(label), next, store.load())
                expected = next
            }
            change(R.string.theme_dark, expected.copy(theme = ThemeMode.DARK))
            change(R.string.theme_light, expected.copy(theme = ThemeMode.LIGHT))
            change(R.string.theme_system, expected.copy(theme = ThemeMode.SYSTEM))
            change(R.string.option_dynamic_colors, expected.copy(dynamicColors = false))
            change(R.string.option_key_borders, expected.copy(keyBorders = false))
            change(R.string.option_number_row, expected.copy(numberRow = true))
            change(R.string.option_vibrate, expected.copy(vibrate = false))
            change(R.string.option_sound, expected.copy(sound = true))
            change(R.string.option_preview, expected.copy(preview = false))
            change(R.string.option_auto_capitalize, expected.copy(autoCapitalize = false))
            change(R.string.option_double_space, expected.copy(doubleSpacePeriod = false))
        }
    }
}
