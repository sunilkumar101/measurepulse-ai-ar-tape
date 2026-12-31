package com.measurepulse.ar.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.measurepulse.ar.data.RoomScanRepository
import com.measurepulse.ar.domain.math.DimensionFormatter
import com.measurepulse.ar.domain.math.FractionPrecision
import com.measurepulse.ar.domain.math.LengthInput
import com.measurepulse.ar.domain.math.UnitSystem
import com.measurepulse.ar.ui.theme.MpColors
import com.measurepulse.ar.ui.theme.MpType

/** Frosted dialog body that scrolls instead of being squeezed when the keyboard is open. */
@Composable
fun GlassDialog(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        SmokedFrostedGlassCard(Modifier.fillMaxWidth().imePadding(), tint = MpColors.TwilightHorizon.copy(alpha = 0.97f)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(title, style = MpType.HeadlineItalic.copy(fontSize = 22.sp))
                content()
            }
        }
    }
}

/** "Cancel" and the lime confirm button; [onConfirm] = null greys the action out by ignoring taps. */
@Composable
fun DialogButtons(confirm: String, onDismiss: () -> Unit, onConfirm: (() -> Unit)?, extra: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth()) {
        extra?.invoke()
        Spacer(Modifier.weight(1f))
        GlassPill("Cancel", onClick = onDismiss)
        Spacer(Modifier.width(8.dp))
        ElectricLimePill(confirm, glow = false, onClick = { onConfirm?.invoke() })
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MpColors.ElectricLime, unfocusedBorderColor = MpColors.GlassRim,
    focusedLabelColor = MpColors.ElectricLime, unfocusedLabelColor = MpColors.IceWhite, cursorColor = MpColors.ElectricLime,
    focusedTextColor = MpColors.TextPrimary, unfocusedTextColor = MpColors.TextPrimary,
)

/** Text field with everything selected when it takes focus, so typing replaces the suggestion. */
@Composable
fun NameField(value: TextFieldValue, onChange: (TextFieldValue) -> Unit, modifier: Modifier = Modifier, label: String = "Name") {
    OutlinedTextField(
        value = value, onValueChange = { if (it.text.length <= MAX_NAME) onChange(it) }, singleLine = true,
        label = { Text(label) }, textStyle = MpType.Body.copy(fontSize = 17.sp),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        colors = fieldColors(), modifier = modifier.fillMaxWidth(),
    )
}

/** Length input in either unit system, with the other system shown underneath. */
@Composable
fun LengthField(
    label: String, value: TextFieldValue, system: UnitSystem, onChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier, range: ClosedFloatingPointRange<Double> = 0.1..50.0,
) {
    val parsed = LengthInput.parse(value.text, system, range)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = value, onValueChange = onChange, singleLine = true, label = { Text(label) },
            textStyle = MpType.MetricDisplay.copy(fontSize = 20.sp), isError = parsed == null,
            keyboardOptions = KeyboardOptions(keyboardType = if (system == UnitSystem.METRIC) KeyboardType.Decimal else KeyboardType.Text),
            colors = fieldColors(), modifier = modifier.fillMaxWidth(),
        )
        Text(
            parsed?.let { "= " + DimensionFormatter.formatLength(it, if (system == UnitSystem.METRIC) UnitSystem.IMPERIAL else UnitSystem.METRIC, FractionPrecision.EIGHTH) }
                ?: if (system == UnitSystem.METRIC) "Metres, or type 540 cm" else "Feet and inches, e.g. 17' 8 5/8\"",
            style = MpType.MetricSmall.copy(fontSize = 12.sp), color = if (parsed == null) MpColors.Alert else MpColors.IceWhite,
        )
    }
}

fun selectedText(s: String) = TextFieldValue(s, TextRange(0, s.length))

/** Asks for one length. */
@Composable
fun LengthDialog(
    title: String, initialM: Double, system: UnitSystem, onDismiss: () -> Unit,
    body: String? = null, confirm: String = "Apply", extra: (@Composable () -> Unit)? = null, onConfirm: (Double) -> Unit,
) {
    var field by remember { mutableStateOf(selectedText(LengthInput.format(initialM, system))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val parsed = LengthInput.parse(field.text, system)
    GlassDialog(title, onDismiss) {
        body?.let { Text(it, style = MpType.Body) }
        LengthField(if (system == UnitSystem.METRIC) "Metres" else "Feet & inches", field, system, { field = it }, Modifier.focusRequester(focus))
        extra?.invoke()
        DialogButtons(confirm, onDismiss, parsed?.let { { onConfirm(it) } })
    }
}

/** Renames a project or reading. */
@Composable
fun RenameDialog(current: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(selectedText(current)) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    GlassDialog("Rename", onDismiss) {
        NameField(name, { name = it }, Modifier.focusRequester(focus))
        DialogButtons("Save", onDismiss, name.text.takeIf { it.isNotBlank() }?.let { { onConfirm(it) } })
    }
}

/** A room from typed sizes: for phones without AR, or when the sizes are already known. */
@Composable
fun TypedRoomDialog(system: UnitSystem, ceilingM: Double?, onDismiss: () -> Unit, onConfirm: (name: String, widthM: Double, lengthM: Double, ceilingM: Double) -> Unit) {
    var name by remember { mutableStateOf(selectedText("My room")) }
    var width by remember { mutableStateOf(selectedText(LengthInput.format(4.0, system))) }
    var length by remember { mutableStateOf(selectedText(LengthInput.format(5.0, system))) }
    var ceiling by remember { mutableStateOf(selectedText(LengthInput.format(ceilingM ?: RoomScanRepository.DEFAULT_CEILING_M, system))) }
    val w = LengthInput.parse(width.text, system, ROOM_SIDE)
    val l = LengthInput.parse(length.text, system, ROOM_SIDE)
    val h = LengthInput.parse(ceiling.text, system, CEILING)
    GlassDialog("Type room size", onDismiss) {
        Text("No camera needed. You can move corners and add doors and windows on the plan afterwards.", style = MpType.Body)
        NameField(name, { name = it })
        LengthField("Width", width, system, { width = it }, range = ROOM_SIDE)
        LengthField("Length", length, system, { length = it }, range = ROOM_SIDE)
        LengthField("Ceiling height", ceiling, system, { ceiling = it }, range = CEILING)
        DialogButtons("Draw plan", onDismiss, if (w != null && l != null && h != null && name.text.isNotBlank()) ({ onConfirm(name.text.trim(), w, l, h) }) else null)
    }
}

/** Name and ceiling height for a room that was just marked with the camera. */
@Composable
fun FinishRoomDialog(suggestedName: String, ceilingM: Double?, system: UnitSystem, onDismiss: () -> Unit, onConfirm: (name: String, ceilingM: Double) -> Unit) {
    var name by remember { mutableStateOf(selectedText(suggestedName)) }
    var ceiling by remember { mutableStateOf(selectedText(LengthInput.format(ceilingM ?: RoomScanRepository.DEFAULT_CEILING_M, system))) }
    val h = LengthInput.parse(ceiling.text, system, CEILING)
    GlassDialog("Save this room", onDismiss) {
        NameField(name, { name = it })
        LengthField("Ceiling height", ceiling, system, { ceiling = it }, range = CEILING)
        Text(
            if (ceilingM == null) "Not measured yet: this is a common height. Type yours, or measure it with the Height mode."
            else "This is the last ceiling height you used. Change it if this room is different.",
            style = MpType.Body.copy(fontSize = 13.sp),
        )
        DialogButtons("Save room", onDismiss, if (h != null && name.text.isNotBlank()) ({ onConfirm(name.text.trim(), h) }) else null)
    }
}

/** Names a finished measurement, then saves it (and shares it, if asked). */
@Composable
fun SaveReadingDialog(value: String, suggestedName: String, onDismiss: () -> Unit, onConfirm: (name: String, share: Boolean) -> Unit) {
    var name by remember { mutableStateOf(selectedText(suggestedName)) }
    val valid = name.text.isNotBlank()
    GlassDialog("Save measurement", onDismiss) {
        Text(value, style = MpType.MetricDisplay.copy(fontSize = 20.sp), color = MpColors.ElectricLime)
        NameField(name, { name = it }, label = "Name, e.g. Kitchen door")
        DialogButtons("Save", onDismiss, if (valid) ({ onConfirm(name.text.trim(), false) }) else null) {
            GlassPill("Save & share", onClick = { if (valid) onConfirm(name.text.trim(), true) })
        }
    }
}

private const val MAX_NAME = 60
private val ROOM_SIDE = 0.5..50.0
private val CEILING = 1.5..10.0
