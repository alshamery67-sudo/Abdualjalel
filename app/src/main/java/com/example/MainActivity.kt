package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.data.AiReceiptScanner
import com.example.data.LedgerRepository
import com.example.data.local.AppDatabase
import com.example.data.local.LocalLedgerRepository
import com.example.data.local.ShopPreferences
import com.example.ui.LedgerDashboardScreen
import com.example.ui.LedgerViewModel
import com.example.ui.theme.BofiaAlAmalTheme
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            BofiaAlAmalTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AppNavigation()
                }
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val ledgerViewModel: LedgerViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val localDb = AppDatabase.getInstance(app)
                LedgerViewModel(
                    localRepository = LocalLedgerRepository(localDb.ledgerDao()),
                    cloudRepository = LedgerRepository(db),
                    shopPreferences = ShopPreferences(app),
                    scanner = AiReceiptScanner()
                )
            }
        }
    )
    LedgerDashboardScreen(viewModel = ledgerViewModel)
}
