package dev.lightboard.ime

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.inputmethodservice.InputMethodService
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import dev.lightboard.keyboard.KeyAction
import dev.lightboard.keyboard.KeyboardTheme
import dev.lightboard.keyboard.KeyboardView
import java.util.Locale

class LightBoardService : InputMethodService() {
    private lateinit var prefs: SharedPreferences
    private lateinit var repository: LayoutRepository
    private lateinit var controller: InputController
    private var keyboard: KeyboardView? = null
    private var savedLanguage: Language? = null

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        repository = LayoutRepository(assets)
        val stored = prefs.getString(KEY_LANGUAGE, null)?.let { tag -> Language.entries.firstOrNull { it.tag == tag } }
        val initial = stored ?: if (Locale.getDefault().language == "es") Language.ES else Language.EN
        controller = InputController(
            InputConnectionEditor({ currentInputConnection }, { currentInputEditorInfo }),
            initial,
        ) { state -> onStateChanged(state) }
        savedLanguage = initial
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
            v.setPadding(0, 0, 0, insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom)
            insets
        }
        keyboard = view
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val input = info ?: return
        controller.startInput(fieldKind(input.inputType), enterKind(input.imeOptions, input.inputType))
        render(controller.state)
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
        render(controller.state)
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
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        view.render(
            repository.get(state.language, state.page, state.field),
            state.shift,
            state.enter,
            state.language.displayName,
            Locale.forLanguageTag(state.language.tag),
            if (night) KeyboardTheme.DARK else KeyboardTheme.LIGHT,
        )
    }

    private fun showPicker() {
        getSystemService(InputMethodManager::class.java).showInputMethodPicker()
    }

    private companion object {
        const val PREFS = "lightboard"
        const val KEY_LANGUAGE = "language"
    }
}
