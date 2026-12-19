package com.ember.reader.ui.reader.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ember.reader.R
import com.ember.reader.core.model.DayNightThemes
import com.ember.reader.core.model.ThemeColors
import com.ember.reader.ui.theme.EmberTheme

/** Reads `#RRGGBB` (the `#` optional) as an opaque ARGB color; null if it is not one. */
internal fun parseHexColor(text: String): Long? {
    val hex = text.trim().removePrefix("#")
    if (hex.length != 6 || !hex.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
    return 0xFF000000L or hex.toLong(16)
}

/** Writes an ARGB color as `#RRGGBB`, without its alpha. */
internal fun formatHexColor(color: Long): String = "#%06X".format(color and 0xFFFFFF)

private val BACKGROUND_PRESETS = listOf(
    0xFFFFFFFF, 0xFFF4F4F4, 0xFFE4E4E4, 0xFFF1E8D0, 0xFFE8F0E0, 0xFFDDE6EE,
    0xFF000000, 0xFF121212, 0xFF1E1E1E, 0xFF282828, 0xFF1A1410, 0xFF0F1A20,
)

private val TEXT_PRESETS = listOf(
    0xFF000000, 0xFF303030, 0xFF5B4636, 0xFF2E3440, 0xFF4A4A4A, 0xFF1B3A4B,
    0xFFFFFFFF, 0xFFD0D0D0, 0xFFFFB000, 0xFFE0A060, 0xFFFF8C40, 0xFFB0C8A0,
)

private enum class ColorTarget { BACKGROUND, TEXT }

/** Edits the two colors of a custom theme, with a preview of a page in them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeColorsDialog(
    title: String,
    initial: ThemeColors,
    onConfirm: (ThemeColors) -> Unit,
    onDismiss: () -> Unit,
) {
    var colors by remember { mutableStateOf(initial) }
    var target by remember { mutableStateOf(ColorTarget.BACKGROUND) }
    val current = if (target == ColorTarget.BACKGROUND) colors.background else colors.text
    fun setCurrent(color: Long) {
        colors = if (target == ColorTarget.BACKGROUND) colors.copy(background = color) else colors.copy(text = color)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                // Preview: a bit of a page in the two colors
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(colors.background))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.theme_colors_sample),
                        color = Color(colors.text),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                ReaderChoicePills(
                    options = ColorTarget.entries,
                    isSelected = { it == target },
                    onSelect = { target = it },
                    labelOf = {
                        if (it == ColorTarget.BACKGROUND) "Background" else "Text"
                    },
                )
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val presets = if (target == ColorTarget.BACKGROUND) BACKGROUND_PRESETS else TEXT_PRESETS
                    presets.forEach { preset ->
                        val selected = preset == current
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(preset))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = CircleShape,
                                )
                                .clickable { setCurrent(preset) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                // Keyed on the color so a preset or a slider rewrites the field.
                HexColorField(color = current, onColor = ::setCurrent)
                Spacer(modifier = Modifier.height(8.dp))
                HsvSliders(color = current, onColor = ::setCurrent)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(colors) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun HexColorField(color: Long, onColor: (Long) -> Unit) {
    var text by remember(color) { mutableStateOf(formatHexColor(color)) }
    val valid = parseHexColor(text) != null
    OutlinedTextField(
        value = text,
        onValueChange = { input ->
            text = input
            parseHexColor(input)?.let(onColor)
        },
        label = { Text("Hex (#RRGGBB)") },
        isError = !valid,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            keyboardType = KeyboardType.Ascii,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Hue, saturation and brightness sliders: a color picker that fits in a dialog. */
@Composable
private fun HsvSliders(color: Long, onColor: (Long) -> Unit) {
    // Kept apart from the color so the hue survives dragging saturation down to gray.
    var hsv by remember { mutableStateOf(FloatArray(3)) }
    var lastColor by remember { mutableStateOf<Long?>(null) }
    if (lastColor != color) {
        val fresh = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toInt(), fresh)
        // A gray has no hue of its own: keep the one the sliders had.
        if (fresh[1] == 0f) fresh[0] = hsv[0]
        hsv = fresh
        lastColor = color
    }
    fun update(index: Int, value: Float) {
        val next = hsv.copyOf().also { it[index] = value }
        hsv = next
        val argb = android.graphics.Color.HSVToColor(next).toLong() and 0xFFFFFFFFL
        lastColor = argb
        onColor(argb)
    }
    Text("Hue", style = MaterialTheme.typography.labelMedium)
    Slider(value = hsv[0], onValueChange = { update(0, it) }, valueRange = 0f..360f)
    Text("Saturation", style = MaterialTheme.typography.labelMedium)
    Slider(value = hsv[1], onValueChange = { update(1, it) })
    Text("Brightness", style = MaterialTheme.typography.labelMedium)
    Slider(value = hsv[2], onValueChange = { update(2, it) })
}

@Preview
@Composable
private fun ThemeColorsDialogPreview() {
    EmberTheme {
        ThemeColorsDialog(
            title = "Custom night",
            initial = DayNightThemes.DEFAULT_CUSTOM_NIGHT,
            onConfirm = {},
            onDismiss = {},
        )
    }
}
