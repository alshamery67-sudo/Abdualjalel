package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ScannedLedgerEntry
import com.example.data.TransactionType
import com.example.ui.theme.Amber400
import com.example.ui.theme.Amber500
import com.example.ui.theme.Cyan600
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Rose400
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950

@Composable
fun AiScanStateDialogs(
    scanState: ScanUiState,
    isSaving: Boolean,
    onUpdateEntry: (ScannedLedgerEntry) -> Unit,
    onRemoveEntry: (String) -> Unit,
    onConfirmAll: () -> Unit,
    onDismiss: () -> Unit
) {
    when (scanState) {
        ScanUiState.Idle -> Unit

        ScanUiState.Analyzing -> {
            AlertDialog(
                onDismissRequest = {},
                confirmButton = {},
                containerColor = Slate800,
                icon = {
                    CircularProgressIndicator(
                        color = Amber400,
                        modifier = Modifier.size(36.dp)
                    )
                },
                title = {
                    Text(
                        text = "جاري تحليل الكشف...",
                        color = Amber400,
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    Text(
                        text = "يقوم الذكاء الاصطناعي بقراءة الأسماء والمبالغ من صفحة الدفتر الورقي.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )
        }

        is ScanUiState.Error -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = Slate800,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = Rose400,
                        modifier = Modifier.size(36.dp)
                    )
                },
                title = {
                    Text("تعذر تحليل الصورة", color = Rose400)
                },
                text = {
                    Text(
                        text = scanState.message,
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Amber500,
                            contentColor = Slate950
                        )
                    ) {
                        Text("حسناً")
                    }
                }
            )
        }

        is ScanUiState.Review -> {
            Dialog(
                onDismissRequest = { if (!isSaving) onDismiss() },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.94f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Slate800)
                        .border(1.dp, Slate700, RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Amber400
                        )
                        Text(
                            text = "مراجعة الحسابات المستخرجة (${scanState.entries.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = Amber400
                        )
                    }

                    scanState.previewBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "صورة الكشف الورقي",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, Slate700, RoundedCornerShape(14.dp))
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(scanState.entries, key = { it.id }) { entry ->
                            ScannedEntryEditorRow(
                                entry = entry,
                                onUpdate = onUpdateEntry,
                                onRemove = { onRemoveEntry(entry.id) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            enabled = !isSaving,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("إلغاء")
                        }
                        Button(
                            onClick = onConfirmAll,
                            enabled = !isSaving && scanState.entries.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Amber500,
                                contentColor = Slate950
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("confirm_ai_entries_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Slate950,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("اعتماد وحفظ الكل", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannedEntryEditorRow(
    entry: ScannedLedgerEntry,
    onUpdate: (ScannedLedgerEntry) -> Unit,
    onRemove: () -> Unit
) {
    var amountText by remember(entry.id) {
        mutableStateOf(
            if (entry.amount % 1.0 == 0.0) entry.amount.toLong().toString()
            else entry.amount.toString()
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Slate900)
            .border(1.dp, Slate700, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = entry.clientName,
                onValueChange = { onUpdate(entry.copy(clientName = it)) },
                label = { Text("العميل") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "إزالة السطر",
                    tint = Rose400
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    amountText = raw
                    val parsed = raw.toDoubleOrNull()
                    if (parsed != null && parsed > 0) {
                        onUpdate(entry.copy(amount = parsed))
                    }
                },
                label = { Text("المبلغ (ر.ي)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )

            FilterChip(
                selected = entry.type == TransactionType.DEBT,
                onClick = { onUpdate(entry.copy(type = TransactionType.DEBT)) },
                label = { Text("سحب") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Rose400.copy(alpha = 0.22f),
                    selectedLabelColor = Rose400
                )
            )

            FilterChip(
                selected = entry.type == TransactionType.PAYMENT,
                onClick = { onUpdate(entry.copy(type = TransactionType.PAYMENT)) },
                label = { Text("واصل") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Emerald400.copy(alpha = 0.22f),
                    selectedLabelColor = Emerald400
                )
            )
        }
    }
}

@Composable
fun ManualTransactionDialog(
    initialClientName: String,
    initialType: TransactionType,
    knownClientNames: List<String>,
    isSaving: Boolean,
    onSave: (String, TransactionType, String, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var clientName by remember(initialClientName) { mutableStateOf(initialClientName) }
    var txType by remember(initialType) { mutableStateOf(initialType) }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val suggestions = remember(clientName, knownClientNames) {
        val q = clientName.trim()
        if (q.isEmpty()) knownClientNames.take(5)
        else knownClientNames.filter { it.contains(q, ignoreCase = true) && it != q }.take(5)
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = Slate800,
        title = {
            Text("إضافة حركة جديدة", color = Amber400)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it },
                    label = { Text("اسم العميل") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_client_name_input")
                )

                if (suggestions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        suggestions.forEach { name ->
                            SuggestionChip(
                                onClick = { clientName = name },
                                label = { Text(name) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = txType == TransactionType.DEBT,
                        onClick = { txType = TransactionType.DEBT },
                        label = { Text("سحب (دين جديد)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Rose400.copy(alpha = 0.22f),
                            selectedLabelColor = Rose400
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dialog_type_debt")
                    )
                    FilterChip(
                        selected = txType == TransactionType.PAYMENT,
                        onClick = { txType = TransactionType.PAYMENT },
                        label = { Text("واصل (تسديد)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Emerald400.copy(alpha = 0.22f),
                            selectedLabelColor = Emerald400
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dialog_type_payment")
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ (ر.ي)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_amount_input")
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("ملاحظة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(clientName, txType, amountText, note)
                    onDismiss()
                },
                enabled = !isSaving && clientName.trim().isNotEmpty() && (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = Cyan600),
                modifier = Modifier.testTag("dialog_save_tx_button")
            ) {
                Text("حفظ الحركة", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("إلغاء")
            }
        }
    )
}
