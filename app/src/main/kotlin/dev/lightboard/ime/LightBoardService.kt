package dev.lightboard.ime

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.SystemClock
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.inputmethodservice.InputMethodService
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import dev.lightboard.keyboard.KeyAction
import dev.lightboard.keyboard.KeyboardTheme
import dev.lightboard.keyboard.KeyboardView
import dev.lightboard.keyboard.Page
import java.util.Locale

class LightBoardService : InputMethodService() {
    private lateinit var prefs: SharedPreferences
    private lateinit var store: PreferenceStore
    private lateinit var theme: KeyboardTheme
    private var preferences = Preferences()
    private lateinit var repository: LayoutRepository
    private lateinit var controller: InputController
    private var keyboard: KeyboardView? = null
    private var savedLanguage: Language? = null
    // Kept in a field: SharedPreferences only holds listeners weakly.
    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key != KEY_LANGUAGE) {
            loadPreferences()
            render(controller.state)
        }
    }
    private var currentField: Triple<Int, Int, Int>? = null

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        store = PreferenceStore(prefs)
        repository = LayoutRepository(assets)
        val stored = prefs.getString(KEY_LANGUAGE, null)?.let { tag -> Language.entries.firstOrNull { it.tag == tag } }
        val initial = stored ?: if (Locale.getDefault().language == "es") Language.ES else Language.EN
        controller = InputController(
            InputConnectionEditor({ currentInputConnection }, { currentInputEditorInfo }),
            initial,
            SystemClock::uptimeMillis,
        ) { state -> onStateChanged(state) }
        savedLanguage = initial
        loadPreferences()
        prefs.registerOnSharedPreferenceChangeListener(preferenceListener)
    }

    override fun onDestroy() {
        prefs.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        val view = KeyboardView(this)
        view.listener = object : KeyboardView.Listener {
            override fun onAction(action: KeyAction) {
                if (action == KeyAction.ShowImePicker) showPicker() else controller.onAction(action)
            }

            override fun onShiftDown(timeMs: Long) = controller.onShiftDown(timeMs)
            override fun onShiftUp() = controller.onShiftUp()
        }
        // The keys stay clear of the navigation bar, which sits below the keyboard.
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            if (v.paddingBottom != bottom) {
                v.setPadding(0, 0, 0, bottom)
                v.post { v.requestLayout() } // insets can arrive mid-layout, when a request is dropped
            }
            insets
        }
        keyboard = view
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        loadPreferences()
        val input = info ?: return
        // Apps restart input on the same field when they rewrite its text; shift and page must survive.
        val field = Triple(input.inputType, input.imeOptions, input.fieldId)
        if (!restarting || field != currentField) {
            currentField = field
            keyboard?.cancelTouches()
            controller.startInput(fieldKind(input.inputType), enterKind(input.imeOptions, input.inputType))
        }
        render(controller.state)
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int, candidatesStart: Int, candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        controller.onCursorMoved()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        keyboard?.cancelTouches()
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        keyboard?.cancelTouches()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        loadPreferences() // the system may have switched between light and dark
        render(controller.state)
    }

    private fun loadPreferences() {
        preferences = store.load()
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        theme = keyboardTheme(this, preferences, night == Configuration.UI_MODE_NIGHT_YES)
        controller.autoCapitalize = preferences.autoCapitalize
        controller.doubleSpacePeriod =
            preferences.doubleSpacePeriod && !isPassword(currentInputEditorInfo?.inputType ?: 0)
    }

    private fun onStateChanged(state: KeyboardState) {
        if (state.language != savedLanguage) {
            savedLanguage = state.language
            prefs.edit().putString(KEY_LANGUAGE, state.language.tag).apply()
        }
        render(state)
    }

    private fun render(state: KeyboardState) {
        val view = keyboard ?: return
        view.rowCount = if (preferences.numberRow) 5 else 4
        view.heightPercent = preferences.heightPercent
        view.feedback.vibrate = preferences.vibrate
        view.feedback.sound = preferences.sound
        // The number pads have keys big enough to see around the finger.
        view.previewEnabled = preferences.preview && !isPassword(currentInputEditorInfo?.inputType ?: 0) &&
            state.page != Page.NUMBER && state.page != Page.PHONE
        view.render(
            repository.get(state.language, state.page, state.field, preferences.numberRow),
            state.textShift,
            state.enter,
            state.language.displayName,
            Locale.forLanguageTag(state.language.tag),
            theme,
        )
        // The system draws its own buttons under the keys; without this they are white on white.
        val lightBar = ColorUtils.calculateLuminance(theme.background) > 0.5
        window.window?.let { WindowCompat.getInsetsController(it, it.decorView).isAppearanceLightNavigationBars = lightBar }
    }

    private fun showPicker() {
        getSystemService(InputMethodManager::class.java).showInputMethodPicker()
    }

    companion object {
        const val PREFS = "lightboard"
        private const val KEY_LANGUAGE = "language"
    }
}
