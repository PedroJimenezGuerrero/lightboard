package dev.lightboard.ime

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Every change is saved at once, and the keyboard follows it while it is open. */
@Composable
fun SettingsScreen(store: PreferenceStore) {
    var preferences by remember { mutableStateOf(store.load()) }
    fun change(new: Preferences) {
        preferences = new
        store.save(new)
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        // Stays on top, so that the keyboard can be tried while changing it.
        var sample by remember { mutableStateOf("") }
        OutlinedTextField(
            value = sample,
            onValueChange = { sample = it },
            label = { Text(stringResource(R.string.setup_done_body)) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Section(R.string.settings_appearance) {
                ThemeChoice(preferences.theme) { change(preferences.copy(theme = it)) }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Option(R.string.option_dynamic_colors, preferences.dynamicColors) {
                        change(preferences.copy(dynamicColors = it))
                    }
                }
                Option(R.string.option_key_borders, preferences.keyBorders) { change(preferences.copy(keyBorders = it)) }
            }
            Section(R.string.settings_size) {
                HeightSlider(preferences.heightPercent) { change(preferences.copy(heightPercent = it)) }
                Option(R.string.option_number_row, preferences.numberRow) { change(preferences.copy(numberRow = it)) }
            }
            Section(R.string.settings_feedback) {
                Option(R.string.option_vibrate, preferences.vibrate) { change(preferences.copy(vibrate = it)) }
                Option(R.string.option_sound, preferences.sound) { change(preferences.copy(sound = it)) }
                Option(R.string.option_preview, preferences.preview) { change(preferences.copy(preview = it)) }
            }
            Section(R.string.settings_typing) {
                Option(R.string.option_auto_capitalize, preferences.autoCapitalize) {
                    change(preferences.copy(autoCapitalize = it))
                }
                Option(R.string.option_double_space, preferences.doubleSpacePeriod) {
                    change(preferences.copy(doubleSpacePeriod = it))
                }
            }
        }
    }
}

@Composable
private fun Section(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp).semantics { heading() },
    )
    Column(content = content)
}

@Composable
private fun Option(@StringRes label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 56.dp).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), Modifier.weight(1f).padding(end = 16.dp))
        Switch(checked, onCheckedChange = null) // the whole row is the switch
    }
}

@Composable
private fun ThemeChoice(selected: ThemeMode, onChange: (ThemeMode) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
        ThemeMode.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = mode == selected,
                onClick = { onChange(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
            ) {
                Text(stringResource(when (mode) {
                    ThemeMode.SYSTEM -> R.string.theme_system
                    ThemeMode.LIGHT -> R.string.theme_light
                    ThemeMode.DARK -> R.string.theme_dark
                }))
            }
        }
    }
}

@Composable
private fun HeightSlider(percent: Int, onChange: (Int) -> Unit) {
    val label = stringResource(R.string.option_height, percent)
    val range = Preferences.HEIGHTS
    Column(Modifier.padding(horizontal = 24.dp)) {
        Text(label)
        Slider(
            value = percent.toFloat(),
            onValueChange = { value -> value.roundToInt().let { if (it != percent) onChange(it) } },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first) / HEIGHT_STEP - 1,
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

private const val HEIGHT_STEP = 10
