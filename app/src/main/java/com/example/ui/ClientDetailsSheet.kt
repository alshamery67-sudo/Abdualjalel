package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ClientLedgerSummary
import com.example.data.LedgerFormatters
import com.example.data.LedgerTransaction
import com.example.data.TransactionType
import com.example.ui.theme.Amber400
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Cyan600
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Rose400
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900

@Composable
fun ClientDetailsContent(
    summary: ClientLedgerSummary,
    shopName: String,
    onClose: (() -> Unit)?,
    onShareWhatsApp: () -> Unit,
    onRenameClient: (String) -> Unit,
    onDeleteClient: () -> Unit,
    onEditTransaction: (String, TransactionType, String, String?, String) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onSettleBalance: () -> Unit,
    onQuickAdd: (TransactionType) -> Unit,
    modifier: Modifier = Modifier
) {
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteClientDialog by remember { mutableStateOf(false) }
    var showSettleDialog by remember { mutableStateOf(false) }
    var pendingEditTx by remember { mutableStateOf<LedgerTransaction?>(null) }
    var pendingDeleteTx by remember { mutableStateOf<LedgerTransaction?>(null) }

    val runningBalances = remember(summary.transactions) {
        var running = 0.0
        summary.transactions.map { tx ->
            if (tx.transactionType() == TransactionType.DEBT) running += tx.amount
            else running -= tx.amount
            tx to running
        }.reversed()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "كشف حساب: ${summary.client.name}",
                    style = MaterialTheme.typography.titleLarge,
                    color = Amber400
                )
                Text(
                    text = "$shopName • ${summary.transactions.size} حركة",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onClose != null) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_client_details_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "إغلاق",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Balance summary strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryMetricChip(
                label = "إجمالي السحب",
                value = LedgerFormatters.formatAmount(summary.totalDebt),
                valueColor = Rose400,
                modifier = Modifier.weight(1f)
            )
            SummaryMetricChip(
                label = "إجمالي الواصل",
                value = LedgerFormatters.formatAmount(summary.totalPayments),
                valueColor = Emerald400,
                modifier = Modifier.weight(1f)
            )
            SummaryMetricChip(
                label = "صافي المتبقي",
                value = LedgerFormatters.formatAmount(summary.balance),
                valueColor = if (summary.balance > 0) Rose400 else Emerald400,
                modifier = Modifier.weight(1f)
            )
        }

        // Quick Add actions for this client
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onQuickAdd(TransactionType.DEBT) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("client_quick_debt_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = Rose400,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("تسجيل سحب", color = Rose400, style = MaterialTheme.typography.labelLarge)
            }

            OutlinedButton(
                onClick = { onQuickAdd(TransactionType.PAYMENT) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("client_quick_payment_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Payments,
                    contentDescription = null,
                    tint = Emerald400,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("تسجيل واصل", color = Emerald400, style = MaterialTheme.typography.labelLarge)
            }
        }

        if (summary.balance > 0.0) {
            OutlinedButton(
                onClick = { showSettleDialog = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settle_full_balance_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = Emerald400,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "تصفية الحساب بالكامل (${LedgerFormatters.formatAmount(summary.balance)})",
                    color = Emerald400,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        HorizontalDivider(color = Slate700)

        if (runningBalances.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ReceiptLong,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "لا توجد حركات مسجلة لهذا العميل.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(runningBalances, key = { it.first.id }) { (tx, runningBal) ->
                    val isDebt = tx.transactionType() == TransactionType.DEBT
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Slate900)
                            .border(1.dp, Slate700, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = tx.displayDate,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (tx.source == LedgerTransaction.SOURCE_AI_SCAN) {
                                    Surface(
                                        color = Amber400.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "مسح ذكي",
                                            color = Amber400,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${if (isDebt) "سحب" else "واصل"}: ${LedgerFormatters.formatAmount(tx.amount)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isDebt) Rose400 else Emerald400
                            )
                            if (!tx.note.isNullOrBlank()) {
                                Text(
                                    text = tx.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "المتبقي",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = LedgerFormatters.formatAmount(runningBal),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = { pendingEditTx = tx },
                                modifier = Modifier.testTag("edit_tx_${tx.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "تعديل الحركة",
                                    tint = Cyan400
                                )
                            }
                            IconButton(
                                onClick = { pendingDeleteTx = tx },
                                modifier = Modifier.testTag("delete_tx_${tx.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "حذف الحركة",
                                    tint = Rose400
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Actions Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onShareWhatsApp,
                colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("share_whatsapp_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("إرسال واتساب", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = { showRenameDialog = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("rename_client_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "تعديل الاسم",
                    tint = Cyan400,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("تعديل", color = Cyan400)
            }

            IconButton(
                onClick = { showDeleteClientDialog = true },
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Rose400.copy(alpha = 0.14f))
                    .testTag("delete_client_detail_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "حذف العميل",
                    tint = Rose400
                )
            }
        }
    }

    if (showRenameDialog) {
        var newName by remember(summary.client.name) { mutableStateOf(summary.client.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = Slate800,
            title = { Text("تعديل اسم العميل", color = Amber400) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("الاسم الجديد") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_client_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRenameDialog = false
                        onRenameClient(newName)
                    },
                    enabled = newName.trim().isNotEmpty(),
                    modifier = Modifier.testTag("confirm_rename_button")
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    if (showDeleteClientDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteClientDialog = false },
            containerColor = Slate800,
            title = { Text("حذف حساب العميل", color = Rose400) },
            text = {
                Text("هل أنت متأكد من حذف حساب العميل (${summary.client.name}) وجميع حركاته نهائياً؟")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteClientDialog = false
                        onDeleteClient()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Rose400),
                    modifier = Modifier.testTag("confirm_delete_client_button")
                ) {
                    Text("حذف نهائي", color = Slate900, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteClientDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    pendingEditTx?.let { tx ->
        var editType by remember(tx.id) { mutableStateOf(tx.transactionType()) }
        var editAmount by remember(tx.id) {
            mutableStateOf(
                if (tx.amount % 1.0 == 0.0) tx.amount.toLong().toString() else tx.amount.toString()
            )
        }
        var editNote by remember(tx.id) { mutableStateOf(tx.note.orEmpty()) }
        var editDate by remember(tx.id) { mutableStateOf(tx.displayDate) }
        AlertDialog(
            onDismissRequest = { pendingEditTx = null },
            containerColor = Slate800,
            title = { Text("تعديل الحركة", color = Amber400) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = editType == TransactionType.DEBT,
                            onClick = { editType = TransactionType.DEBT },
                            label = { Text("سحب") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Rose400.copy(alpha = 0.22f),
                                selectedLabelColor = Rose400
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = editType == TransactionType.PAYMENT,
                            onClick = { editType = TransactionType.PAYMENT },
                            label = { Text("واصل") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Emerald400.copy(alpha = 0.22f),
                                selectedLabelColor = Emerald400
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = editAmount,
                        onValueChange = { editAmount = it },
                        label = { Text("المبلغ (ر.ي)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editNote,
                        onValueChange = { editNote = it },
                        label = { Text("ملاحظة (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editDate,
                        onValueChange = { editDate = it },
                        label = { Text("تاريخ الحركة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val txId = tx.id
                        pendingEditTx = null
                        onEditTransaction(txId, editType, editAmount, editNote, editDate)
                    },
                    enabled = (editAmount.toDoubleOrNull() ?: 0.0) > 0.0 && editDate.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = Cyan600)
                ) {
                    Text("حفظ التعديل", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingEditTx = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    if (showSettleDialog) {
        AlertDialog(
            onDismissRequest = { showSettleDialog = false },
            containerColor = Slate800,
            title = { Text("تصفية الحساب", color = Emerald400) },
            text = {
                Text(
                    "هل تريد تسجيل دفعة واصل بمبلغ ${LedgerFormatters.formatAmount(summary.balance)} لتصفية حساب (${summary.client.name}) بالكامل؟"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSettleDialog = false
                        onSettleBalance()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                ) {
                    Text("تأكيد التصفية", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettleDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    pendingDeleteTx?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTx = null },
            containerColor = Slate800,
            title = { Text("حذف الحركة", color = Rose400) },
            text = {
                Text(
                    "هل تريد حذف حركة ${tx.transactionType().arabicLabel} بقيمة ${LedgerFormatters.formatAmount(tx.amount)}؟"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = tx.id
                        pendingDeleteTx = null
                        onDeleteTransaction(id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Rose400)
                ) {
                    Text("حذف", color = Slate900, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTx = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun SummaryMetricChip(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Slate900)
            .border(1.dp, Slate700, RoundedCornerShape(12.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = valueColor,
            fontWeight = FontWeight.ExtraBold
        )
    }
}
