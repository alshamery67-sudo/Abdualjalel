package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiReceiptScanner
import com.example.data.ClientLedgerSummary
import com.example.data.LedgerFormatters
import com.example.data.LedgerRepository
import com.example.data.LedgerTransaction
import com.example.data.ScannedLedgerEntry
import com.example.data.TransactionType
import com.example.data.local.LocalLedgerRepository
import com.example.data.local.ShopPreferences
import com.example.data.local.ShopSettings
import com.example.importer.ExcelLedgerRow
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface LedgerUiState {
    data object Loading : LedgerUiState
    data class Ready(
        val summaries: List<ClientLedgerSummary>,
        val totalGeneralDebt: Double,
        val totalClients: Int,
        val debtorsCount: Int
    ) : LedgerUiState
    data class Error(val message: String) : LedgerUiState
}

sealed interface ScanUiState {
    data object Idle : ScanUiState
    data object Analyzing : ScanUiState
    data class Review(
        val entries: List<ScannedLedgerEntry>,
        val previewBitmap: Bitmap? = null
    ) : ScanUiState
    data class Error(val message: String) : ScanUiState
}

enum class ClientFilter(val label: String) {
    ALL("الكل"),
    DEBTORS("عليهم رصيد"),
    SETTLED("مسددين")
}

class LedgerViewModel(
    private val localRepository: LocalLedgerRepository,
    private val cloudRepository: LedgerRepository,
    private val shopPreferences: ShopPreferences,
    private val scanner: AiReceiptScanner
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _clientFilter = MutableStateFlow(ClientFilter.ALL)
    val clientFilter: StateFlow<ClientFilter> = _clientFilter.asStateFlow()

    private val _scanState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val scanState: StateFlow<ScanUiState> = _scanState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _selectedClientId = MutableStateFlow<String?>(null)
    val selectedClientId: StateFlow<String?> = _selectedClientId.asStateFlow()

    private val _cloudUserEmail = MutableStateFlow(Firebase.auth.currentUser?.email)
    val cloudUserEmail: StateFlow<String?> = _cloudUserEmail.asStateFlow()

    val shopSettings: StateFlow<ShopSettings> = shopPreferences.observeShopSettings()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = ShopSettings()
        )

    val ledgerState: StateFlow<LedgerUiState> = combine(
        localRepository.observeClients(),
        localRepository.observeTransactions()
    ) { clients, transactions ->
        val txByClient = transactions.groupBy { it.clientId }
        val summaries = clients.map { client ->
            val clientTxs = txByClient[client.id].orEmpty().sortedBy {
                it.createdAt ?: Timestamp(0, 0)
            }
            var debtSum = 0.0
            var paymentSum = 0.0
            clientTxs.forEach { tx ->
                if (tx.transactionType() == TransactionType.DEBT) {
                    debtSum += tx.amount
                } else {
                    paymentSum += tx.amount
                }
            }
            ClientLedgerSummary(
                client = client,
                transactions = clientTxs,
                balance = debtSum - paymentSum,
                totalDebt = debtSum,
                totalPayments = paymentSum
            )
        }.sortedWith(
            compareByDescending<ClientLedgerSummary> { it.balance }
                .thenBy { it.client.name }
        )

        val totalDebt = summaries.sumOf { it.balance }
        val debtorsCount = summaries.count { it.balance > 0.0 }
        LedgerUiState.Ready(
            summaries = summaries,
            totalGeneralDebt = totalDebt,
            totalClients = summaries.size,
            debtorsCount = debtorsCount
        ) as LedgerUiState
    }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing local ledger", error)
            emit(LedgerUiState.Error(error.message ?: "تعذر تحميل بيانات الدفتر."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = LedgerUiState.Loading
        )

    fun refreshCloudUserState() {
        _cloudUserEmail.value = Firebase.auth.currentUser?.email
    }

    fun updateShopSettings(shopName: String, shopPhone: String) {
        val cleanName = shopName.trim()
        if (cleanName.isEmpty()) {
            _snackbarMessage.value = "الرجاء إدخال اسم المحل."
            return
        }
        viewModelScope.launch {
            shopPreferences.updateShopSettings(cleanName, shopPhone.trim())
            _snackbarMessage.value = "تم تحديث اسم المحل ورقم الهاتف."
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateClientFilter(filter: ClientFilter) {
        _clientFilter.value = filter
    }

    fun selectClient(clientId: String?) {
        _selectedClientId.value = clientId
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun addManualTransaction(
        clientName: String,
        type: TransactionType,
        amountText: String,
        note: String?
    ) {
        val cleanName = clientName.trim()
        val amount = amountText.trim().toDoubleOrNull()
        if (cleanName.isEmpty()) {
            _snackbarMessage.value = "الرجاء إدخال اسم العميل."
            return
        }
        if (amount == null || amount <= 0.0) {
            _snackbarMessage.value = "الرجاء إدخال مبلغ صحيح أكبر من 0."
            return
        }

        viewModelScope.launch {
            _isSaving.value = true
            val result = localRepository.addTransaction(
                clientName = cleanName,
                type = type,
                amount = amount,
                displayDate = LedgerFormatters.formatArabicDayAndDate(),
                note = note,
                source = LedgerTransaction.SOURCE_MANUAL
            )
            _isSaving.value = false
            result.onSuccess {
                _snackbarMessage.value = "تمت إضافة الحركة بنجاح."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر حفظ الحركة."
            }
        }
    }

    fun renameClient(clientId: String, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isEmpty()) {
            _snackbarMessage.value = "الرجاء إدخال اسم صحيح للعميل."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = localRepository.renameClient(clientId, cleanName)
            _isSaving.value = false
            result.onSuccess {
                _snackbarMessage.value = "تم تعديل اسم العميل بنجاح."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر تعديل الاسم."
            }
        }
    }

    fun updateTransaction(
        transactionId: String,
        type: TransactionType,
        amountText: String,
        note: String?,
        displayDate: String
    ) {
        val amount = amountText.trim().toDoubleOrNull()
        if (amount == null || amount <= 0.0) {
            _snackbarMessage.value = "الرجاء إدخال مبلغ صحيح أكبر من 0."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = localRepository.updateTransaction(transactionId, type, amount, note, displayDate)
            _isSaving.value = false
            result.onSuccess {
                _snackbarMessage.value = "تم تعديل الحركة بنجاح."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر تعديل الحركة."
            }
        }
    }

    fun settleClientBalance(summary: ClientLedgerSummary) {
        if (summary.balance <= 0.0) {
            _snackbarMessage.value = "حساب العميل مسدد بالفعل."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = localRepository.addTransaction(
                clientName = summary.client.name,
                type = TransactionType.PAYMENT,
                amount = summary.balance,
                displayDate = LedgerFormatters.formatArabicDayAndDate(),
                note = "تصفية كامل الحساب",
                source = LedgerTransaction.SOURCE_MANUAL
            )
            _isSaving.value = false
            result.onSuccess {
                _snackbarMessage.value = "تم تسديد كامل رصيد ${summary.client.name} بنجاح."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر تصفية الحساب."
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = localRepository.deleteTransaction(transactionId)
            _isSaving.value = false
            result.onSuccess {
                _snackbarMessage.value = "تم حذف الحركة بنجاح."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر حذف الحركة."
            }
        }
    }

    fun deleteClient(clientId: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = localRepository.deleteClientAndTransactions(clientId)
            _isSaving.value = false
            result.onSuccess {
                if (_selectedClientId.value == clientId) {
                    _selectedClientId.value = null
                }
                _snackbarMessage.value = "تم حذف حساب العميل بالكامل."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر حذف العميل."
            }
        }
    }

    fun analyzeLedgerImage(bitmap: Bitmap) {
        viewModelScope.launch {
            _scanState.value = ScanUiState.Analyzing
            try {
                val entries = scanner.scanLedgerBitmap(bitmap)
                if (entries.isEmpty()) {
                    _scanState.value = ScanUiState.Error(
                        "لم يتم العثور على أسماء أو مبالغ واضحة في الصورة. حاول التقاط صورة أوضح."
                    )
                } else {
                    _scanState.value = ScanUiState.Review(
                        entries = entries,
                        previewBitmap = bitmap
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI scan timed out", e)
                _scanState.value = ScanUiState.Error(
                    "انتهت مهلة تحليل الصورة. تأكد من الاتصال بالإنترنت وأعد المحاولة."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI scan failed", e)
                _scanState.value = ScanUiState.Error(
                    e.localizedMessage ?: "حدث خطأ أثناء تحليل الصورة بالذكاء الاصطناعي."
                )
            }
        }
    }

    fun updateScannedEntry(updated: ScannedLedgerEntry) {
        val current = _scanState.value as? ScanUiState.Review ?: return
        _scanState.value = current.copy(
            entries = current.entries.map { if (it.id == updated.id) updated else it }
        )
    }

    fun removeScannedEntry(entryId: String) {
        val current = _scanState.value as? ScanUiState.Review ?: return
        val remaining = current.entries.filterNot { it.id == entryId }
        if (remaining.isEmpty()) {
            _scanState.value = ScanUiState.Idle
        } else {
            _scanState.value = current.copy(entries = remaining)
        }
    }

    fun dismissScanState() {
        _scanState.value = ScanUiState.Idle
    }

    fun confirmScannedEntries() {
        val current = _scanState.value as? ScanUiState.Review ?: return
        viewModelScope.launch {
            _isSaving.value = true
            val result = localRepository.addBatchEntries(
                entries = current.entries,
                displayDate = LedgerFormatters.formatArabicDayAndDate(),
                source = LedgerTransaction.SOURCE_AI_SCAN
            )
            _isSaving.value = false
            result.onSuccess { count ->
                _scanState.value = ScanUiState.Idle
                _snackbarMessage.value = "تم استخراج وإضافة $count حركات بنجاح!"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر حفظ الحركات المستخرجة."
            }
        }
    }

    fun importBackupJson(jsonText: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = localRepository.importJsonBackup(jsonText)
            _isSaving.value = false
            result.onSuccess { count ->
                _snackbarMessage.value = "تم استيراد $count حركة من النسخة الاحتياطية."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر استيراد النسخة الاحتياطية."
            }
        }
    }

    fun importExcelRows(clientName: String, rows: List<ExcelLedgerRow>) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = localRepository.importExcelRows(clientName, rows)
            _isSaving.value = false
            result.onSuccess { count ->
                _snackbarMessage.value = if (count > 0) {
                    "تم استيراد $count حركة إلى حساب $clientName."
                } else {
                    "هذه الحركات مستوردة مسبقاً؛ لم تتم إضافة أي تكرار."
                }
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر استيراد ملف Excel."
            }
        }
    }

    fun syncLocalToCloud() {
        val uid = Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            _snackbarMessage.value = "الرجاء ربط حساب Google أولاً للمزامنة السحابية."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val localClients = localRepository.getAllClientsOnce()
            val localTxs = localRepository.getAllTransactionsOnce()
            val result = cloudRepository.syncLocalToCloud(uid, localClients, localTxs)
            _isSaving.value = false
            result.onSuccess { count ->
                _snackbarMessage.value = if (count > 0) {
                    "تم رفع $count حركة جديدة إلى السحابة بنجاح."
                } else {
                    "جميع البيانات المحلية متزامنة بالفعل مع السحابة."
                }
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر رفع النسخة السحابية."
            }
        }
    }

    fun restoreFromCloud() {
        val uid = Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            _snackbarMessage.value = "الرجاء ربط حساب Google أولاً لاستعادة النسخة السحابية."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val fetchResult = cloudRepository.fetchCloudLedger(uid)
            fetchResult.fold(
                onSuccess = { (clients, transactions) ->
                    val mergeResult = localRepository.mergeCloudLedger(clients, transactions)
                    _isSaving.value = false
                    mergeResult.onSuccess { count ->
                        _snackbarMessage.value = if (count > 0) {
                            "تمت استعادة $count حركة من السحابة بنجاح."
                        } else {
                            "لا توجد حركات جديدة في السحابة."
                        }
                    }.onFailure { err ->
                        _snackbarMessage.value = err.localizedMessage ?: "تعذر دمج البيانات المستعادة."
                    }
                },
                onFailure = { err ->
                    _isSaving.value = false
                    _snackbarMessage.value = err.localizedMessage ?: "تعذر جلب البيانات من السحابة."
                }
            )
        }
    }

    private companion object {
        const val TAG = "LedgerViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
