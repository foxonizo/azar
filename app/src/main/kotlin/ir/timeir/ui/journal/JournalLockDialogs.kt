package ir.timeir.ui.journal

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import ir.timeir.R
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory set of locked notes that were unlocked with the PIN during this
 * process, so the library's PIN prompt is not asked again immediately when the
 * editor opens the same note. Cleared automatically when the app process ends.
 */
object JournalUnlockSession {
    private val ids = ConcurrentHashMap.newKeySet<String>()
    fun unlock(pageId: String) { if (pageId.isNotBlank()) ids.add(pageId) }
    fun lock(pageId: String) { ids.remove(pageId) }
    fun isUnlocked(pageId: String): Boolean = pageId.isNotBlank() && ids.contains(pageId)
    fun clear() = ids.clear()
}

/** Dialog asking the user to choose a 4-digit PIN for locked diary notes. */
@Composable
fun JournalSetPinDialog(
    onDismiss: () -> Unit,
    onSet: (String) -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val mismatch = stringResource(R.string.journal_pin_mismatch)
    val invalid = stringResource(R.string.journal_pin_invalid)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.journal_pin_set_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { value -> pin = value.filter { it.isDigit() }.take(4) },
                    label = { Text(stringResource(R.string.journal_pin_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { value -> confirm = value.filter { it.isDigit() }.take(4) },
                    label = { Text(stringResource(R.string.journal_pin_confirm_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    pin.length != 4 -> error = invalid
                    pin != confirm -> error = mismatch
                    else -> onSet(pin)
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/** Dialog that asks for the stored PIN before opening a locked diary note. */
@Composable
fun JournalEnterPinDialog(
    expectedPin: String,
    onDismiss: () -> Unit,
    onUnlocked: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.journal_pin_enter_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        pin = it.filter { ch -> ch.isDigit() }.take(4)
                        error = false
                    },
                    label = { Text(stringResource(R.string.journal_pin_label)) },
                    singleLine = true,
                    isError = error,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error) {
                    Text(
                        text = stringResource(R.string.journal_pin_wrong),
                        color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (expectedPin.isEmpty() || pin == expectedPin) onUnlocked() else error = true
            }) { Text(stringResource(R.string.journal_pin_unlock)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
