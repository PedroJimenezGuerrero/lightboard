package dev.lightboard.ime

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

class SetupActivity : ComponentActivity() {
    private var step by mutableStateOf(SetupStep.ENABLE)
    private val imeId by lazy { ComponentName(this, LightBoardService::class.java).flattenToString() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SetupScreen(
                        step = step,
                        onEnable = { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
                        onSelect = { getSystemService(InputMethodManager::class.java).showInputMethodPicker() },
                    )
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) refresh()
    }

    private fun refresh() {
        val enabled = getSystemService(InputMethodManager::class.java).enabledInputMethodList
            .map { ComponentName.unflattenFromString(it.id)?.flattenToString() ?: it.id }
        val selected = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.let { ComponentName.unflattenFromString(it)?.flattenToString() ?: it }
        step = setupStep(imeId, enabled, selected)
    }
}

@Composable
private fun SetupScreen(step: SetupStep, onEnable: () -> Unit, onSelect: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        when (step) {
            SetupStep.ENABLE -> {
                Text(stringResource(R.string.setup_enable_body))
                Spacer(Modifier.height(24.dp))
                Button(onClick = onEnable) { Text(stringResource(R.string.setup_enable_button)) }
            }
            SetupStep.SELECT -> {
                Text(stringResource(R.string.setup_select_body))
                Spacer(Modifier.height(24.dp))
                Button(onClick = onSelect) { Text(stringResource(R.string.setup_select_button)) }
            }
            SetupStep.DONE -> {
                Text(stringResource(R.string.setup_done_body))
                Spacer(Modifier.height(24.dp))
                var sample by remember { mutableStateOf("") }
                OutlinedTextField(
                    value = sample,
                    onValueChange = { sample = it },
                    label = { Text(stringResource(R.string.setup_try_label)) },
                )
            }
        }
    }
}
