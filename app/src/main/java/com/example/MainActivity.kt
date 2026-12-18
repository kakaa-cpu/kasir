package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.remote.AppsScriptSyncClient
import com.example.ui.PosTab
import com.example.ui.PosUiEvent
import com.example.ui.PosViewModel
import com.example.ui.components.GoogleSheetsConfigDialog
import com.example.ui.components.PosTopHeader
import com.example.ui.components.ReceiptDialog
import com.example.ui.screens.KasirScreen
import com.example.ui.screens.MenuManageScreen
import com.example.ui.screens.RiwayatScreen
import com.example.ui.theme.SeblakPosTheme
import com.example.util.ReceiptPrinter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      SeblakPosTheme {
        SeblakPosApp()
      }
    }
  }
}

@Composable
fun SeblakPosApp(viewModel: PosViewModel = viewModel()) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  // Google Identity AuthorizationClient OAuth consent launcher
  val oauthConsentLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartIntentSenderForResult(),
  ) { result ->
    viewModel.handleOAuthConsentResult(result.data)
  }

  // Storage Access Framework launchers (Play Policy compliant, zero broad storage permissions)
  val exportCsvLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("text/csv"),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val csv = viewModel.buildCsvReport()
        withContext(Dispatchers.IO) {
          context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(csv.toByteArray(Charsets.UTF_8))
          }
        }
        viewModel.notifyMessage("Laporan CSV berhasil disimpan.")
      }
    }
  }

  val backupJsonLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json"),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val json = viewModel.buildBackupJson()
        withContext(Dispatchers.IO) {
          context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
          }
        }
        viewModel.notifyMessage("File backup JSON berhasil disimpan.")
      }
    }
  }

  val restoreJsonLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val json = withContext(Dispatchers.IO) {
          context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }
        if (json != null) {
          viewModel.restoreBackupJson(json)
        } else {
          viewModel.notifyMessage("File tidak dapat dibaca.")
        }
      }
    }
  }

  LaunchedEffect(Unit) {
    viewModel.events.collect { event ->
      when (event) {
        is PosUiEvent.Toast -> snackbarHostState.showSnackbar(event.message)
        is PosUiEvent.LaunchOAuthConsent -> {
          oauthConsentLauncher.launch(
            IntentSenderRequest.Builder(event.pendingIntent.intentSender).build()
          )
        }
      }
    }
  }

  // Back navigation from secondary tabs returns to Kasir
  if (state.activeTab != PosTab.KASIR) {
    BackHandler { viewModel.selectTab(PosTab.KASIR) }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 840.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        PosTopHeader(
          syncStatus = state.syncStatus,
          onSyncPillClick = { viewModel.setSheetConfigDialogVisible(true) },
        )
      },
      bottomBar = {
        if (!useNavigationRail) {
          NavigationBar(
            windowInsets = WindowInsets.navigationBars,
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            PosTab.entries.forEach { tab ->
              val selected = state.activeTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectTab(tab) },
                icon = {
                  Icon(
                    imageVector = tabIcon(tab, selected),
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label) },
                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (useNavigationRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier
              .fillMaxHeight()
              .windowInsetsPadding(WindowInsets.navigationBars),
          ) {
            PosTab.entries.forEach { tab ->
              val selected = state.activeTab == tab
              NavigationRailItem(
                selected = selected,
                onClick = { viewModel.selectTab(tab) },
                icon = {
                  Icon(
                    imageVector = tabIcon(tab, selected),
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label) },
                modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
              )
            }
          }
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
          Box(modifier = Modifier.weight(1f)) {
            when (state.activeTab) {
              PosTab.KASIR -> KasirScreen(
                state = state,
                onToggleBanner = viewModel::toggleOwnerBanner,
                onSearchChange = viewModel::updateSearchQuery,
                onSelectCategory = viewModel::selectCategory,
                onAddToCart = viewModel::addToCart,
                onChangeCartQty = viewModel::changeCartQty,
                onUpdateCartItemNote = viewModel::updateCartItemNote,
                onUpdateCustomer = viewModel::updateCustomerName,
                onUpdateTable = viewModel::updateTableOrType,
                onSelectSpice = viewModel::selectSpice,
                onSelectPayment = viewModel::selectPaymentMethod,
                onUpdateCashInput = viewModel::updateCashInput,
                onSetExactCash = viewModel::setExactCash,
                onAddQuickCash = viewModel::addQuickCash,
                onClearCart = viewModel::clearCart,
                onCheckout = viewModel::processCheckout,
                onToggleCartSheet = viewModel::setCartSheetVisible,
              )

              PosTab.RIWAYAT -> RiwayatScreen(
                state = state,
                onFilterChange = viewModel::setHistoryFilter,
                onOpenReceipt = viewModel::openReceipt,
                onDeleteSyncedTransaction = viewModel::deleteSyncedTransaction,
                onExportCsv = {
                  val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                  exportCsvLauncher.launch("laporan-penjualan-$date.csv")
                },
                onSyncNow = viewModel::syncManual,
              )

              PosTab.MENU -> MenuManageScreen(
                state = state,
                onManageFilterChange = viewModel::setManageCategoryFilter,
                onAddNewMenu = viewModel::addNewMenu,
                onUpdateMenuDetails = viewModel::updateMenuDetails,
                onToggleAvailable = viewModel::toggleMenuAvailable,
                onDeleteMenu = viewModel::deleteMenu,
                onOpenSheetConfig = { viewModel.setSheetConfigDialogVisible(true) },
                onSyncNow = viewModel::syncManual,
                onBackupJson = {
                  val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                  backupJsonLauncher.launch("backup-seblak-rok-pendek-$date.json")
                },
                onRestoreJson = {
                  restoreJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
              )
            }
          }
        }
      }
    }
  }

  state.receiptTransaction?.let { tx ->
    ReceiptDialog(
      tx = tx,
      isOnline = state.syncStatus !is com.example.model.SyncStatus.Offline,
      onPrint = { ReceiptPrinter.printReceipt(context, tx) },
      onShare = { ReceiptPrinter.shareReceiptText(context, tx) },
      onDismiss = viewModel::closeReceipt,
    )
  }

  if (state.showSheetConfigDialog) {
    GoogleSheetsConfigDialog(
      settings = state.settings,
      spreadsheetTitle = state.spreadsheetTitle,
      syncStatus = state.syncStatus,
      menuPullNeedsSetup = state.menuPullNeedsSetup,
      onSelectSyncMode = viewModel::setSyncMode,
      onSaveAppsScriptConfig = viewModel::saveAppsScriptConfig,
      onSaveAndSyncAppsScript = viewModel::saveAndSyncAppsScript,
      onCopyTwoWayAppsScript = {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Apps Script 2-Arah", AppsScriptSyncClient.TWO_WAY_APPS_SCRIPT_CODE_GS))
        viewModel.notifyMessage("Kode Apps Script 2-arah disalin ke clipboard!")
      },
      onSaveSpreadsheetId = viewModel::saveSpreadsheetId,
      onConnectAccount = viewModel::connectGoogleSheetsAndSync,
      onSyncNow = viewModel::syncManual,
      onPullMenus = viewModel::pullMenusFromSheet,
      onDisconnect = viewModel::disconnectGoogleAccount,
      onDismiss = { viewModel.setSheetConfigDialogVisible(false) },
    )
  }
}

private fun tabIcon(tab: PosTab, selected: Boolean) =
  when (tab) {
    PosTab.KASIR -> if (selected) Icons.Filled.PointOfSale else Icons.Outlined.PointOfSale
    PosTab.RIWAYAT -> if (selected) Icons.Filled.BarChart else Icons.Outlined.BarChart
    PosTab.MENU -> if (selected) Icons.Filled.RestaurantMenu else Icons.Outlined.RestaurantMenu
  }
