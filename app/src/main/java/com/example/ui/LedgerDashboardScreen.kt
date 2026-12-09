package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutUser
import com.example.data.ClientLedgerSummary
import com.example.data.LedgerFormatters
import com.example.data.TransactionType
import com.example.data.local.ShopSettings
import com.example.export.LedgerExporter
import com.example.importer.ExcelLedgerImporter
import com.example.importer.ExcelLedgerRow
import com.example.ui.theme.Amber400
import com.example.ui.theme.Amber500
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Cyan600
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Rose400
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate850
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerDashboardScreen(
    viewModel: LedgerViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val ledgerState by viewModel.ledgerState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val clientFilter by viewModel.clientFilter.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val selectedClientId by viewModel.selectedClientId.collectAsStateWithLifecycle()
    val shopSettings by viewModel.shopSettings.collectAsStateWithLifecycle()
    val cloudUserEmail by viewModel.cloudUserEmail.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showShopSettingsDialog by remember { mutableStateOf(false) }
    var dialogInitialClient by remember { mutableStateOf("") }
    var dialogInitialType by remember { mutableStateOf(TransactionType.DEBT) }
    var pendingDeleteClient by remember { mutableStateOf<ClientLedgerSummary?>(null) }
    var excelPreview by remember { mutableStateOf<List<ExcelLedgerRow>?>(null) }

    // Inline quick-add form states
    var inlineName by remember { mutableStateOf("") }
    var inlineType by remember { mutableStateOf(TransactionType.DEBT) }
    var inlineAmount by remember { mutableStateOf("") }

    // Camera capture URI state
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bitmap = decodeBitmapFromUri(context, uri)
                if (bitmap != null) {
                    viewModel.analyzeLedgerImage(bitmap)
                } else {
                    viewModel.showMessage("تعذر قراءة الصورة المختارة.")
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            scope.launch {
                val bitmap = decodeBitmapFromUri(context, uri)
                if (bitmap != null) {
                    viewModel.analyzeLedgerImage(bitmap)
                } else {
                    viewModel.showMessage("تعذر قراءة صورة الكاميرا.")
                }
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val ready = ledgerState as? LedgerUiState.Ready
        if (uri != null && ready != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val json = LedgerExporter.buildJsonBackup(ready.summaries)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    viewModel.showMessage("تم حفظ النسخة الاحتياطية (JSON) بنجاح.")
                }.onFailure {
                    viewModel.showMessage("تعذر حفظ ملف النسخة الاحتياطية.")
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val text = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                if (!text.isNullOrBlank()) {
                    viewModel.importBackupJson(text)
                } else {
                    viewModel.showMessage("تعذر قراءة ملف النسخة الاحتياطية.")
                }
            }
        }
    }

    val importExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            ExcelLedgerImporter.readXls(input)
                        } ?: error("تعذر فتح ملف Excel.")
                    }
                }.onSuccess { rows ->
                    excelPreview = rows
                }.onFailure { error ->
                    viewModel.showMessage(error.localizedMessage ?: "تعذر قراءة ملف Excel.")
                }
            }
        }
    }

    fun triggerPdfExport() {
        val ready = ledgerState as? LedgerUiState.Ready ?: return
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    LedgerExporter.generatePdfFile(
                        context = context,
                        summaries = ready.summaries,
                        totalGeneralDebt = ready.totalGeneralDebt,
                        shopName = shopSettings.shopName,
                        shopPhone = shopSettings.shopPhone
                    )
                }
            }.onSuccess { pdfFile ->
                LedgerExporter.shareFile(
                    context = context,
                    file = pdfFile,
                    mimeType = "application/pdf",
                    chooserTitle = "تصدير تقرير ${shopSettings.shopName} PDF"
                )
            }.onFailure {
                viewModel.showMessage("حدث خطأ أثناء إنشاء تقرير PDF.")
            }
        }
    }

    fun triggerGoogleSignIn() {
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                viewModel.refreshCloudUserState()
                viewModel.showMessage("تم ربط حساب Google للمزامنة السحابية.")
            },
            onAuthError = { msg ->
                viewModel.showMessage(msg)
            },
            scope = scope,
            onAuthCancelled = {
                viewModel.showMessage("تم إلغاء ربط الحساب. بياناتك محفوظة محلياً على جهازك.")
            }
        )
    }

    BackHandler(enabled = selectedClientId != null) {
        viewModel.selectClient(null)
    }

    Scaffold(
        containerColor = Slate900,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Slate800,
                    titleContentColor = Amber400
                ),
                title = {
                    Column(
                        modifier = Modifier
                            .clickable { showShopSettingsDialog = true }
                            .testTag("shop_header_button")
                    ) {
                        Text(
                            text = shopSettings.shopName,
                            style = MaterialTheme.typography.titleLarge,
                            color = Amber400,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = if (shopSettings.shopPhone.isNotBlank()) {
                            "دفتر الآجل الذكي | ${shopSettings.shopPhone}"
                        } else {
                            "دفتر الآجل الذكي • أضف رقم الهاتف"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = Emerald400,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { showShopSettingsDialog = true },
                        modifier = Modifier.testTag("change_shop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "تغيير اسم المحل ورقم الهاتف",
                            tint = Amber400,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "تغيير المحل",
                            color = Amber400,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("top_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "خيارات الدفتر",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("تغيير اسم المحل ورقم الهاتف") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Storefront, contentDescription = null, tint = Amber400)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    showShopSettingsDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("تنزيل تقرير PDF") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Emerald400)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    triggerPdfExport()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("حفظ نسخة احتياطية (JSON)") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Backup, contentDescription = null, tint = Cyan400)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    exportJsonLauncher.launch("ledger_backup.json")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("استيراد نسخة احتياطية (JSON)") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = Amber400)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    importJsonLauncher.launch(arrayOf("application/json", "*/*"))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("استيراد ملف Excel (.xls)") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = Emerald400)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    importExcelLauncher.launch(
                                        arrayOf("application/vnd.ms-excel", "application/octet-stream", "*/*")
                                    )
                                }
                            )
                            HorizontalDivider()
                            if (cloudUserEmail == null) {
                                DropdownMenuItem(
                                    text = { Text("ربط Google للمزامنة (اختياري)") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Cloud, contentDescription = null, tint = Cyan400)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        triggerGoogleSignIn()
                                    }
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("رفع النسخة للسحابة") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = Cyan400)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.syncLocalToCloud()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("استعادة من السحابة") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = Emerald400)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.restoreFromCloud()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("فصل حساب Google", color = Rose400) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Logout,
                                            contentDescription = null,
                                            tint = Rose400
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        signOutUser(credentialManager, scope) {
                                            viewModel.refreshCloudUserState()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    dialogInitialClient = ""
                    dialogInitialType = TransactionType.DEBT
                    showAddDialog = true
                },
                containerColor = Cyan600,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_transaction_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "إضافة حركة جديدة"
                )
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isExpandedLayout = maxWidth >= 840.dp

            when (val state = ledgerState) {
                LedgerUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = Amber400)
                            Text("جاري تحميل الدفتر...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                is LedgerUiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Slate800),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.border(1.dp, Rose400.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("تعذر الاتصال بقاعدة البيانات", color = Rose400, style = MaterialTheme.typography.titleMedium)
                                Text(state.message, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                is LedgerUiState.Ready -> {
                    val filteredSummaries = remember(state.summaries, searchQuery, clientFilter) {
                        val q = searchQuery.trim()
                        state.summaries.filter { item ->
                            val matchesSearch = q.isEmpty() || item.client.name.contains(q, ignoreCase = true)
                            val matchesFilter = when (clientFilter) {
                                ClientFilter.ALL -> true
                                ClientFilter.DEBTORS -> item.balance > 0.0
                                ClientFilter.SETTLED -> item.balance <= 0.0
                            }
                            matchesSearch && matchesFilter
                        }
                    }

                    val selectedSummary = remember(state.summaries, selectedClientId) {
                        state.summaries.firstOrNull { it.client.id == selectedClientId }
                    }

                    Row(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Quick Stats Row
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    StatCard(
                                        label = "إجمالي الديون العامة",
                                        value = LedgerFormatters.formatAmount(state.totalGeneralDebt),
                                        accent = Rose400,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatCard(
                                        label = "عدد العملاء",
                                        value = "${state.totalClients}",
                                        subtitle = "${state.debtorsCount} عليهم رصيد",
                                        accent = Cyan400,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // AI Paper Ledger Scanner Card
                            item {
                                AiScannerCard(
                                    isAnalyzing = scanState is ScanUiState.Analyzing,
                                    onCaptureCamera = {
                                        val uri = createTempCaptureUri(context)
                                        pendingCameraUri = uri
                                        cameraLauncher.launch(uri)
                                    },
                                    onPickImage = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                )
                            }

                            // Inline Manual Entry Card
                            item {
                                ManualEntryCard(
                                    clientName = inlineName,
                                    onClientNameChange = { inlineName = it },
                                    transType = inlineType,
                                    onTransTypeChange = { inlineType = it },
                                    amountText = inlineAmount,
                                    onAmountChange = { inlineAmount = it },
                                    isSaving = isSaving,
                                    onSave = {
                                        viewModel.addManualTransaction(
                                            clientName = inlineName,
                                            type = inlineType,
                                            amountText = inlineAmount,
                                            note = null
                                        )
                                        if (inlineName.trim().isNotEmpty() && (inlineAmount.toDoubleOrNull() ?: 0.0) > 0.0) {
                                            inlineName = ""
                                            inlineAmount = ""
                                        }
                                    }
                                )
                            }

                            // Clients List Header + Search + Filters
                            item {
                                ClientsSectionHeader(
                                    shopName = shopSettings.shopName,
                                    searchQuery = searchQuery,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    selectedFilter = clientFilter,
                                    onFilterChange = viewModel::updateClientFilter
                                )
                            }

                            if (filteredSummaries.isEmpty()) {
                                item {
                                    EmptyClientsCard(
                                        shopName = shopSettings.shopName,
                                        hasAnyClients = state.summaries.isNotEmpty(),
                                        onAddFirst = {
                                            dialogInitialClient = ""
                                            dialogInitialType = TransactionType.DEBT
                                            showAddDialog = true
                                        }
                                    )
                                }
                            } else {
                                items(filteredSummaries, key = { it.client.id }) { summary ->
                                    ClientLedgerCard(
                                        summary = summary,
                                        isSelected = summary.client.id == selectedClientId,
                                        onOpenDetails = { viewModel.selectClient(summary.client.id) },
                                        onDelete = { pendingDeleteClient = summary }
                                    )
                                }
                            }

                            // Backup & PDF Section
                            item {
                                BackupAndReportsCard(
                                    cloudUserEmail = cloudUserEmail,
                                    isSaving = isSaving,
                                    onExportPdf = { triggerPdfExport() },
                                    onExportJson = { exportJsonLauncher.launch("ledger_backup.json") },
                                    onImportJson = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                                    onConnectCloud = { triggerGoogleSignIn() },
                                    onSyncToCloud = viewModel::syncLocalToCloud,
                                    onRestoreFromCloud = viewModel::restoreFromCloud
                                )
                            }

                            item { DesignerCreditCard() }

                            item { Spacer(modifier = Modifier.height(72.dp)) }
                        }

                        // Expanded Tablet / Foldable Side Detail Pane
                        if (isExpandedLayout && selectedSummary != null) {
                            Surface(
                                color = Slate800,
                                modifier = Modifier
                                    .width(420.dp)
                                    .fillMaxHeight()
                                    .border(1.dp, Slate700)
                            ) {
                                ClientDetailsContent(
                                    summary = selectedSummary,
                                    shopName = shopSettings.shopName,
                                    onClose = { viewModel.selectClient(null) },
                                    onShareWhatsApp = {
                                        val msg = LedgerExporter.buildWhatsAppStatement(
                                            summary = selectedSummary,
                                            shopName = shopSettings.shopName,
                                            shopPhone = shopSettings.shopPhone
                                        )
                                        LedgerExporter.openWhatsAppOrShare(context, msg)
                                    },
                                    onRenameClient = { newName ->
                                        viewModel.renameClient(selectedSummary.client.id, newName)
                                    },
                                    onDeleteClient = {
                                        viewModel.deleteClient(selectedSummary.client.id)
                                    },
                                    onEditTransaction = viewModel::updateTransaction,
                                    onDeleteTransaction = viewModel::deleteTransaction,
                                    onSettleBalance = {
                                        viewModel.settleClientBalance(selectedSummary)
                                    },
                                    onQuickAdd = { type ->
                                        dialogInitialClient = selectedSummary.client.name
                                        dialogInitialType = type
                                        showAddDialog = true
                                    }
                                )
                            }
                        }
                    }

                    // Compact / Phone Modal Bottom Sheet for Client Details
                    if (!isExpandedLayout && selectedSummary != null) {
                        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                        ModalBottomSheet(
                            onDismissRequest = { viewModel.selectClient(null) },
                            sheetState = sheetState,
                            containerColor = Slate800
                        ) {
                            ClientDetailsContent(
                                summary = selectedSummary,
                                shopName = shopSettings.shopName,
                                onClose = { viewModel.selectClient(null) },
                                onShareWhatsApp = {
                                    val msg = LedgerExporter.buildWhatsAppStatement(
                                        summary = selectedSummary,
                                        shopName = shopSettings.shopName,
                                        shopPhone = shopSettings.shopPhone
                                    )
                                    LedgerExporter.openWhatsAppOrShare(context, msg)
                                },
                                onRenameClient = { newName ->
                                    viewModel.renameClient(selectedSummary.client.id, newName)
                                },
                                onDeleteClient = {
                                    viewModel.deleteClient(selectedSummary.client.id)
                                },
                                onEditTransaction = viewModel::updateTransaction,
                                onDeleteTransaction = viewModel::deleteTransaction,
                                onSettleBalance = {
                                    viewModel.settleClientBalance(selectedSummary)
                                },
                                onQuickAdd = { type ->
                                    dialogInitialClient = selectedSummary.client.name
                                    dialogInitialType = type
                                    showAddDialog = true
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    AiScanStateDialogs(
        scanState = scanState,
        isSaving = isSaving,
        onUpdateEntry = viewModel::updateScannedEntry,
        onRemoveEntry = viewModel::removeScannedEntry,
        onConfirmAll = viewModel::confirmScannedEntries,
        onDismiss = viewModel::dismissScanState
    )

    excelPreview?.let { rows ->
        val total = rows.sumOf { it.amount }
        AlertDialog(
            onDismissRequest = { excelPreview = null },
            containerColor = Slate800,
            title = { Text("مراجعة ملف Excel", color = Amber400) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("الحساب: الخضر")
                    Text("عدد الحركات: ${rows.size}")
                    Text("إجمالي المبالغ: ${LedgerFormatters.formatAmount(total)} ر.ي")
                    Text("سيتم حفظ «منصرف» كحركات سحب، مع تواريخ الملف وأوصافه. إعادة الاستيراد لن تضيف الحركات نفسها مرة أخرى.")
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        items(rows, key = { it.sourceId }) { row ->
                            Text(
                                text = "${row.sourceId} • ${row.displayDate} • ${row.description} • ${LedgerFormatters.formatAmount(row.amount)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val selectedRows = rows
                        excelPreview = null
                        viewModel.importExcelRows("الخضر", selectedRows)
                    },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = Cyan600)
                ) { Text("تأكيد الاستيراد") }
            },
            dismissButton = {
                TextButton(onClick = { excelPreview = null }) { Text("إلغاء") }
            }
        )
    }

    if (showAddDialog) {
        val knownNames = (ledgerState as? LedgerUiState.Ready)?.summaries?.map { it.client.name }.orEmpty()
        ManualTransactionDialog(
            initialClientName = dialogInitialClient,
            initialType = dialogInitialType,
            knownClientNames = knownNames,
            isSaving = isSaving,
            onSave = viewModel::addManualTransaction,
            onDismiss = { showAddDialog = false }
        )
    }

    if (showShopSettingsDialog) {
        ShopSettingsDialog(
            currentSettings = shopSettings,
            onSave = { name, phone ->
                viewModel.updateShopSettings(name, phone)
                showShopSettingsDialog = false
            },
            onDismiss = { showShopSettingsDialog = false }
        )
    }

    pendingDeleteClient?.let { summary ->
        AlertDialog(
            onDismissRequest = { pendingDeleteClient = null },
            containerColor = Slate800,
            title = { Text("حذف حساب العميل", color = Rose400) },
            text = {
                Text("هل أنت متأكد من حذف حساب العميل (${summary.client.name}) نهائياً؟")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = summary.client.id
                        pendingDeleteClient = null
                        viewModel.deleteClient(id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Rose400)
                ) {
                    Text("حذف نهائي", color = Slate900, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteClient = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun DesignerCreditCard() {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Slate800),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Cyan600.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(colors = listOf(Cyan600.copy(alpha = 0.16f), Slate800)))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text("تصميم التطبيق", color = Amber400, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text("عبدالجليل السويدي", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            Text("alshamery67@gmail.com", color = Cyan400, style = MaterialTheme.typography.bodyMedium)
            Text("هاتف: 770928719", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
@Composable
private fun ShopSettingsDialog(
    currentSettings: ShopSettings,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(currentSettings) { mutableStateOf(currentSettings.shopName) }
    var phone by remember(currentSettings) { mutableStateOf(currentSettings.shopPhone) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Slate800,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Storefront,
                contentDescription = null,
                tint = Amber400,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = "بيانات المحل والنشاط التجاري",
                color = Amber400,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "خصص اسم المحل ورقم الهاتف ليظهر في الشاشة الرئيسية وتقارير PDF وكشوفات واتساب.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم المحل") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Storefront, contentDescription = null, tint = Amber400)
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shop_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم الهاتف (اختياري)") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Phone, contentDescription = null, tint = Emerald400)
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shop_phone_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, phone) },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Amber500,
                    contentColor = Slate950
                ),
                modifier = Modifier.testTag("save_shop_settings_button")
            ) {
                Text("حفظ التغييرات", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Slate800),
        modifier = modifier.border(1.dp, Slate700, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(accent.copy(alpha = 0.08f), Color.Transparent)
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AiScannerCard(
    isAnalyzing: Boolean,
    onCaptureCamera: () -> Unit,
    onPickImage: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Slate800),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Amber400.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Amber500.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Amber400,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "مسح كشف الدفتر الورقي (ذكاء اصطناعي)",
                        style = MaterialTheme.typography.titleMedium,
                        color = Amber400
                    )
                    Text(
                        text = "صوّر صفحة الدفتر أو اختر صورة لاستخراج الحسابات تلقائياً",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onCaptureCamera,
                    enabled = !isAnalyzing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Amber500,
                        contentColor = Slate950
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("scan_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تصوير الكشف", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onPickImage,
                    enabled = !isAnalyzing,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("scan_gallery_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = Amber400,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("اختيار صورة", color = Amber400, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ManualEntryCard(
    clientName: String,
    onClientNameChange: (String) -> Unit,
    transType: TransactionType,
    onTransTypeChange: (TransactionType) -> Unit,
    amountText: String,
    onAmountChange: (String) -> Unit,
    isSaving: Boolean,
    onSave: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Slate800),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Slate700, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "إضافة حركة جديدة يدوياً",
                style = MaterialTheme.typography.titleMedium,
                color = Cyan400
            )

            OutlinedTextField(
                value = clientName,
                onValueChange = onClientNameChange,
                label = { Text("اسم العميل") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inline_client_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = onAmountChange,
                    label = { Text("المبلغ (ر.ي)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("inline_amount_input")
                )

                FilterChip(
                    selected = transType == TransactionType.DEBT,
                    onClick = { onTransTypeChange(TransactionType.DEBT) },
                    label = { Text("سحب") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Rose400.copy(alpha = 0.22f),
                        selectedLabelColor = Rose400
                    ),
                    modifier = Modifier.testTag("inline_debt_chip")
                )

                FilterChip(
                    selected = transType == TransactionType.PAYMENT,
                    onClick = { onTransTypeChange(TransactionType.PAYMENT) },
                    label = { Text("واصل") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Emerald400.copy(alpha = 0.22f),
                        selectedLabelColor = Emerald400
                    ),
                    modifier = Modifier.testTag("inline_payment_chip")
                )
            }

            Button(
                onClick = onSave,
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = Cyan600),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("inline_save_tx_button")
            ) {
                Text("حفظ الحركة", fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
private fun ClientsSectionHeader(
    shopName: String,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedFilter: ClientFilter,
    onFilterChange: (ClientFilter) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.People,
                contentDescription = null,
                tint = Amber400
            )
            Text(
                text = "حسابات عملاء $shopName",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("بحث عن عميل...") },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = "بحث")
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_client_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ClientFilter.entries.forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onFilterChange(filter) },
                    label = { Text(filter.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Amber500.copy(alpha = 0.2f),
                        selectedLabelColor = Amber400
                    )
                )
            }
        }
    }
}

@Composable
private fun ClientLedgerCard(
    summary: ClientLedgerSummary,
    isSelected: Boolean,
    onOpenDetails: () -> Unit,
    onDelete: () -> Unit
) {
    val borderColor = if (isSelected) Amber400 else Slate700
    val bgColor = if (isSelected) Slate850 else Slate800
    val balanceColor = if (summary.balance > 0) Rose400 else Emerald400
    val initialChar = summary.client.name.trim().firstOrNull()?.toString() ?: "ع"

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenDetails)
            .testTag("client_card_${summary.client.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(balanceColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initialChar,
                    style = MaterialTheme.typography.titleMedium,
                    color = balanceColor,
                    fontWeight = FontWeight.Black
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = summary.client.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val lastDate = summary.transactions.lastOrNull()?.displayDate ?: "بدون حركات"
                Text(
                    text = "${summary.transactions.size} حركة • $lastDate",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = LedgerFormatters.formatAmount(summary.balance),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = balanceColor
                )
                Text(
                    text = "التفاصيل",
                    style = MaterialTheme.typography.labelSmall,
                    color = Cyan400
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_client_${summary.client.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "حذف العميل",
                    tint = Rose400.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun EmptyClientsCard(
    shopName: String,
    hasAnyClients: Boolean,
    onAddFirst: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Slate800),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Slate700, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedVisibility(visible = !hasAnyClients) {
                Image(
                    painter = painterResource(id = R.drawable.img_ledger_hero_1796364281929),
                    contentDescription = "ابدأ دفتر $shopName",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }
            Text(
                text = if (hasAnyClients) "لا يوجد عملاء مطابقون للبحث." else "لا توجد حسابات عملاء بعد",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (hasAnyClients) {
                    "جرب تغيير كلمة البحث أو الفلتر."
                } else {
                    "أضف أول حركة يدوياً أو امسح صفحة الدفتر الورقي بالكاميرا."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!hasAnyClients) {
                Button(
                    onClick = onAddFirst,
                    colors = ButtonDefaults.buttonColors(containerColor = Cyan600),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("إضافة أول عميل", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun BackupAndReportsCard(
    cloudUserEmail: String?,
    isSaving: Boolean,
    onExportPdf: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onConnectCloud: () -> Unit,
    onSyncToCloud: () -> Unit,
    onRestoreFromCloud: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Slate800),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Slate700, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "النسخ الاحتياطي وتصدير التقارير",
                style = MaterialTheme.typography.titleMedium,
                color = Emerald400
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onExportPdf,
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_pdf_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تقرير PDF", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onExportJson,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_json_button")
                ) {
                    Icon(Icons.Rounded.Backup, contentDescription = null, tint = Cyan400, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("حفظ JSON", color = Cyan400, fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(
                onClick = onImportJson,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("import_json_button")
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = Amber400, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("استيراد نسخة احتياطية (JSON)", color = Amber400)
            }

            HorizontalDivider(color = Slate700)

            if (cloudUserEmail == null) {
                OutlinedButton(
                    onClick = onConnectCloud,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("optional_cloud_connect_button")
                ) {
                    Icon(Icons.Rounded.Cloud, contentDescription = null, tint = Cyan400, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("مزامنة سحابية عبر Google (اختياري)", color = Cyan400)
                }
            } else {
                Text(
                    text = "المزامنة السحابية مفعلة: $cloudUserEmail",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSyncToCloud,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("sync_to_cloud_button")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = Cyan400, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("رفع للسحابة", color = Cyan400)
                    }
                    OutlinedButton(
                        onClick = onRestoreFromCloud,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("restore_from_cloud_button")
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = Emerald400, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("استعادة", color = Emerald400)
                    }
                }
            }
        }
    }
}

private fun createTempCaptureUri(context: Context): Uri {
    val capturesDir = File(context.cacheDir, "captures").apply { mkdirs() }
    val imageFile = File(capturesDir, "ledger_scan_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        imageFile
    )
}

private suspend fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? =
    withContext(Dispatchers.IO) {
        // Try ImageDecoder first on Android 9+, then fall back to BitmapFactory.
        val modernBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                    val width = info.size.width
                    val height = info.size.height
                    val longestSide = maxOf(width, height)
                    if (longestSide > 2048) {
                        val scale = 2048f / longestSide
                        decoder.setTargetSize(
                            (width * scale).toInt().coerceAtLeast(1),
                            (height * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()
        } else null

        modernBitmap ?: runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@runCatching null
            }

            val options = BitmapFactory.Options().apply {
                inSampleSize = 1
                while (bounds.outWidth / inSampleSize > 2048 || bounds.outHeight / inSampleSize > 2048) {
                    inSampleSize *= 2
                }
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        }.getOrNull()
    }
