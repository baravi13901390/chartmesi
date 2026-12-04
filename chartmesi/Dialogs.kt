package com.example.chartmesi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

// دکمه کوچک؛ اگر انتخاب شده باشد رنگی می‌شود
@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        FilledTonalButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 10.dp)) {
            Text(text)
        }
    } else {
        TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 10.dp)) {
            Text(text)
        }
    }
}

// فلش کنار تایم‌فریم‌ها: هر کدام را تیک بزنی در ردیف ظاهر می‌شود
@Composable
fun TfMenu(state: ChartState) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(
            onClick = { open = true },
            contentPadding = PaddingValues(horizontal = 8.dp)
        ) {
            Text("▾")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (t in Tf.values()) {
                DropdownMenuItem(
                    text = { Text(t.label) },
                    leadingIcon = {
                        Checkbox(checked = t.name in state.shownTfs, onCheckedChange = null)
                    },
                    onClick = { state.toggleTf(t) }
                )
            }
        }
    }
}

// صفحه تنظیمات
@Composable
fun SettingsDialog(state: ChartState, onClose: () -> Unit) {
    var bubble by remember { mutableStateOf(state.bubble.toString()) }
    var dollar by remember { mutableStateOf(state.store.manualDollar.toString()) }
    var interval by remember { mutableStateOf(state.store.intervalSec.toString()) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("تنظیمات") },
        text = {
            Column {
                OutlinedTextField(
                    value = bubble,
                    onValueChange = { bubble = it },
                    label = { Text("حباب آبشده (درصد، می‌تواند منفی باشد)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = dollar,
                    onValueChange = { dollar = it },
                    label = { Text("دلار دستی به تومان (صفر یعنی خودکار)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.padding(top = 8.dp)
                )
                OutlinedTextField(
                    value = interval,
                    onValueChange = { interval = it },
                    label = { Text("هر چند ثانیه قیمت بگیرد (۱ تا ۶۰)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                state.applySettings(
                    latin(bubble).toDoubleOrNull() ?: 0.0,
                    latin(dollar).toDoubleOrNull() ?: 0.0,
                    latin(interval).toIntOrNull() ?: 3
                )
                onClose()
            }) {
                Text("ذخیره")
            }
        },
        dismissButton = {
            TextButton(onClick = onClose) {
                Text("بستن")
            }
        }
    )
}
