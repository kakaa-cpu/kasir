package com.example.ui

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PosRepository
import com.example.data.SyncActionOutcome
import com.example.data.local.PosSettings
import com.example.data.local.SheetSyncMode
import com.example.data.remote.AuthCheckResult
import com.example.model.CartItem
import com.example.model.MenuItem
import com.example.model.PaymentMethod
import com.example.model.PosTransaction
import com.example.model.SpiceLevel
import com.example.model.SyncStatus
import com.example.util.ComboMenuHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class PosTab(val label: String) {
  KASIR("Kasir"),
  RIWAYAT("Riwayat"),
  MENU("Menu"),
}

enum class HistoryFilter {
  TODAY,
  ALL,
}

data class PosUiState(
  val activeTab: PosTab = PosTab.KASIR,
  val menus: List<MenuItem> = emptyList(),
  val transactions: List<PosTransaction> = emptyList(),
  val cart: List<CartItem> = emptyList(),
  val selectedCategory: String = "Semua",
  val searchQuery: String = "",
  val customerName: String = "",
  val tableOrType: String = "",
  val selectedSpice: SpiceLevel = SpiceLevel.SEDANG,
  val paymentMethod: PaymentMethod = PaymentMethod.TUNAI,
  val cashInput: String = "",
  val historyFilter: HistoryFilter = HistoryFilter.TODAY,
  val manageCategoryFilter: String = "ALL",
  val syncStatus: SyncStatus = SyncStatus.Pending(0),
  val settings: PosSettings? = null,
  val spreadsheetTitle: String? = null,
  val menuPullNeedsSetup: Boolean = false,
  val receiptTransaction: PosTransaction? = null,
  val showCartSheet: Boolean = false,
  val showSheetConfigDialog: Boolean = false,
  val showOwnerBanner: Boolean = true,
) {
  val cartCount: Int
    get() = cart.sumOf { it.qty }

  val cartTotal: Long
    get() = cart.sumOf { it.price * it.qty }

  val cashReceived: Long?
    get() = if (cashInput.isBlank()) null else cashInput.toLongOrNull()

  val changeAmount: Long
    get() {
      if (paymentMethod == PaymentMethod.QRIS) return 0L
      val cash = cashReceived ?: if (cartTotal == 0L) 0L else return -cartTotal
      return cash - cartTotal
    }

  val canCheckout: Boolean
    get() {
      if (cart.isEmpty()) return false
      if (ComboMenuHelper.validateCartStock(cart, menus) != null) return false
      if (paymentMethod == PaymentMethod.QRIS) return true
      val cash = cashReceived ?: return cartTotal == 0L
      return cash >= cartTotal && cash >= 0L
    }
}

sealed interface PosUiEvent {
  data class Toast(val message: String) : PosUiEvent
  data class LaunchOAuthConsent(val pendingIntent: PendingIntent) : PosUiEvent
}

class PosViewModel(application: Application) : AndroidViewModel(application) {
  private val repository = PosRepository(application)

  private val _draft = MutableStateFlow(DraftState())
  private val _events = MutableSharedFlow<PosUiEvent>(extraBufferCapacity = 8)
  val events: SharedFlow<PosUiEvent> = _events.asSharedFlow()

  private data class DraftState(
    val activeTab: PosTab = PosTab.KASIR,
    val cart: List<CartItem> = emptyList(),
    val selectedCategory: String = "Semua",
    val searchQuery: String = "",
    val customerName: String = "",
    val tableOrType: String = "",
    val selectedSpice: SpiceLevel = SpiceLevel.SEDANG,
    val paymentMethod: PaymentMethod = PaymentMethod.TUNAI,
    val cashInput: String = "",
    val historyFilter: HistoryFilter = HistoryFilter.TODAY,
    val manageCategoryFilter: String = "ALL",
    val receiptTransaction: PosTransaction? = null,
    val showCartSheet: Boolean = false,
    val showSheetConfigDialog: Boolean = false,
    val showOwnerBanner: Boolean = true,
  )

  private val coreDataFlow = combine(
    combine(
      repository.menusFlow,
      repository.transactionsFlow,
      repository.syncStatusFlow,
      repository.settingsFlow,
      repository.spreadsheetTitle,
    ) { menus, txs, syncStatus, settings, title ->
      CoreData(menus, txs, syncStatus, settings, title, false)
    },
    repository.menuPullNeedsSetup,
  ) { core, needsSetup ->
    core.copy(menuPullNeedsSetup = needsSetup)
  }

  private data class CoreData(
    val menus: List<MenuItem>,
    val transactions: List<PosTransaction>,
    val syncStatus: SyncStatus,
    val settings: PosSettings,
    val spreadsheetTitle: String?,
    val menuPullNeedsSetup: Boolean,
  )

  val uiState: StateFlow<PosUiState> =
    combine(_draft, coreDataFlow) { draft, core ->
      PosUiState(
        activeTab = draft.activeTab,
        menus = core.menus,
        transactions = core.transactions,
        cart = draft.cart,
        selectedCategory = draft.selectedCategory,
        searchQuery = draft.searchQuery,
        customerName = draft.customerName,
        tableOrType = draft.tableOrType,
        selectedSpice = draft.selectedSpice,
        paymentMethod = draft.paymentMethod,
        cashInput = draft.cashInput,
        historyFilter = draft.historyFilter,
        manageCategoryFilter = draft.manageCategoryFilter,
        syncStatus = core.syncStatus,
        settings = core.settings,
        spreadsheetTitle = core.spreadsheetTitle,
        menuPullNeedsSetup = core.menuPullNeedsSetup,
        receiptTransaction = draft.receiptTransaction,
        showCartSheet = draft.showCartSheet,
        showSheetConfigDialog = draft.showSheetConfigDialog,
        showOwnerBanner = draft.showOwnerBanner,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = PosUiState(),
    )

  init {
    viewModelScope.launch {
      repository.ensureInitialMenus()
      if (repository.isOnline.value) {
        if (repository.hasPendingWork()) {
          repository.syncNow(manual = false)
        } else {
          repository.pullMenusIfChanged()
        }
      }
    }

    // Keep any open cart synced with live menu updates (local or pulled from another device)
    viewModelScope.launch {
      repository.menusFlow.collect { latestMenus ->
        val byId = latestMenus.associateBy { it.id }
        _draft.update { state ->
          if (state.cart.isEmpty()) return@update state
          val updatedCart = state.cart.mapNotNull { cartItem ->
            val live = byId[cartItem.id] ?: return@mapNotNull null
            cartItem.copy(
              name = live.name,
              category = live.category,
              price = live.price,
              costPrice = live.costPrice,
            )
          }
          if (updatedCart == state.cart) state else state.copy(cart = updatedCart)
        }
      }
    }

    // Auto-sync whenever network comes back online and there are pending items
    viewModelScope.launch {
      combine(repository.isOnline, repository.syncStatusFlow) { online, status ->
        online && (status is SyncStatus.Pending)
      }
        .distinctUntilChanged()
        .collect { shouldAutoSync ->
          if (shouldAutoSync) {
            delay(600)
            repository.syncNow(manual = false)
          }
        }
    }

    // 5-second background retry loop in APPS_SCRIPT mode matching HTML's setInterval(..., 5000)
    viewModelScope.launch {
      while (isActive) {
        delay(5_000L)
        if (repository.isOnline.value && repository.hasPendingWork()) {
          val mode = repository.settingsFlow.first().syncMode
          if (mode == SheetSyncMode.APPS_SCRIPT) {
            repository.syncNow(manual = false)
          }
        }
      }
    }

    // Periodic 15-second auto-pull so price/menu/stock edits on any device propagate automatically
    viewModelScope.launch {
      while (isActive) {
        delay(15_000L)
        if (repository.isOnline.value) {
          repository.pullMenusIfChanged()
        }
      }
    }
  }

  fun selectTab(tab: PosTab) {
    _draft.update { it.copy(activeTab = tab) }
  }

  fun toggleOwnerBanner() {
    _draft.update { it.copy(showOwnerBanner = !it.showOwnerBanner) }
  }

  fun selectCategory(category: String) {
    _draft.update { it.copy(selectedCategory = category) }
  }

  fun updateSearchQuery(query: String) {
    _draft.update { it.copy(searchQuery = query) }
  }

  fun addToCart(menu: MenuItem) {
    val allMenus = uiState.value.menus
    val currentCart = _draft.value.cart
    val existing = currentCart.find { it.id == menu.id }
    val nextQty = (existing?.qty ?: 0) + 1
    val blocking = ComboMenuHelper.findBlockingStockIssue(menu, nextQty, currentCart, allMenus)
    if (blocking != null) {
      emitToast(blocking)
      return
    }
    _draft.update { state ->
      val updated =
        if (existing != null) {
          state.cart.map { if (it.id == menu.id) it.copy(qty = it.qty + 1) else it }
        } else {
          state.cart +
            CartItem(
              id = menu.id,
              name = menu.name,
              category = menu.category,
              price = menu.price,
              costPrice = menu.costPrice,
              qty = 1,
            )
        }
      state.copy(cart = updated)
    }
  }

  fun changeCartQty(id: String, delta: Int) {
    val allMenus = uiState.value.menus
    val menu = allMenus.find { it.id == id }
    _draft.update { state ->
      val item = state.cart.find { it.id == id } ?: return@update state
      val targetQty = item.qty + delta
      if (delta > 0 && menu != null) {
        val blocking = ComboMenuHelper.findBlockingStockIssue(menu, targetQty, state.cart, allMenus)
        if (blocking != null) {
          emitToast(blocking)
          return@update state
        }
      }
      val updated =
        if (targetQty <= 0) state.cart.filterNot { it.id == id }
        else state.cart.map { if (it.id == id) it.copy(qty = targetQty) else it }
      state.copy(cart = updated)
    }
  }

  fun updateCartItemNote(id: String, note: String) {
    _draft.update { state ->
      state.copy(cart = state.cart.map { if (it.id == id) it.copy(note = note) else it })
    }
  }

  fun clearCart() {
    _draft.update {
      it.copy(
        cart = emptyList(),
        customerName = "",
        tableOrType = "",
        cashInput = "",
        showCartSheet = false,
      )
    }
  }

  fun updateCustomerName(name: String) {
    _draft.update { it.copy(customerName = name) }
  }

  fun updateTableOrType(value: String) {
    _draft.update { it.copy(tableOrType = value) }
  }

  fun selectSpice(spice: SpiceLevel) {
    _draft.update { it.copy(selectedSpice = spice) }
  }

  fun selectPaymentMethod(method: PaymentMethod) {
    _draft.update { it.copy(paymentMethod = method) }
  }

  fun updateCashInput(raw: String) {
    val digitsOnly = raw.filter { it.isDigit() }
    _draft.update { it.copy(cashInput = digitsOnly) }
  }

  fun setExactCash() {
    val total = uiState.value.cartTotal
    _draft.update { it.copy(cashInput = total.toString()) }
  }

  fun addQuickCash(amount: Long) {
    val current = _draft.value.cashInput.toLongOrNull() ?: 0L
    _draft.update { it.copy(cashInput = (current + amount).toString()) }
  }

  fun setCartSheetVisible(visible: Boolean) {
    _draft.update { it.copy(showCartSheet = visible) }
  }

  fun processCheckout() {
    val state = uiState.value
    if (state.cart.isEmpty()) return
    val blocking = ComboMenuHelper.validateCartStock(state.cart, state.menus)
    if (blocking != null) {
      emitToast(blocking)
      return
    }
    val total = state.cartTotal
    val cashReceived =
      when (state.paymentMethod) {
        PaymentMethod.QRIS -> total
        PaymentMethod.TUNAI -> state.cashReceived ?: if (total == 0L) 0L else -1L
      }
    if (cashReceived < total || cashReceived < 0L) {
      emitToast("Uang diterima kurang!")
      return
    }

    viewModelScope.launch {
      val tx = repository.recordCheckout(
        cartItems = state.cart,
        customer = state.customerName,
        tableOrType = state.tableOrType,
        spice = state.selectedSpice.label,
        paymentMethod = state.paymentMethod.label,
        cashReceived = cashReceived,
      )
      _draft.update {
        it.copy(
          cart = emptyList(),
          customerName = "",
          tableOrType = "",
          cashInput = "",
          showCartSheet = false,
          receiptTransaction = tx,
        )
      }
      // Attempt silent real-time sync immediately
      repository.syncNow(manual = false)
    }
  }

  fun openReceipt(tx: PosTransaction) {
    _draft.update { it.copy(receiptTransaction = tx) }
  }

  fun closeReceipt() {
    _draft.update { it.copy(receiptTransaction = null) }
  }

  fun setHistoryFilter(filter: HistoryFilter) {
    _draft.update { it.copy(historyFilter = filter) }
  }

  fun setManageCategoryFilter(category: String) {
    _draft.update { it.copy(manageCategoryFilter = category) }
  }

  fun addNewMenu(name: String, category: String, priceText: String, costText: String, stockText: String) {
    val cleanName = name.trim()
    if (cleanName.isBlank()) {
      emitToast("Nama menu wajib diisi.")
      return
    }
    val price = priceText.trim().toLongOrNull()
    if (price == null || price < 0L) {
      emitToast("Harga jual harus berupa angka bulat minimal Rp 0.")
      return
    }
    val cost = if (costText.isBlank()) 0L else costText.trim().toLongOrNull()
    if (cost == null || cost < 0L) {
      emitToast("Harga modal harus berupa angka bulat minimal Rp 0.")
      return
    }
    val stock = if (stockText.isBlank()) null else stockText.trim().toIntOrNull()
    if (stockText.isNotBlank() && (stock == null || stock < 0)) {
      emitToast("Stok harus berupa angka bulat 0 atau lebih.")
      return
    }
    viewModelScope.launch {
      repository.addMenu(cleanName, category, price, cost, stock)
      emitToast("Menu baru ditambahkan!")
      repository.syncNow(manual = false)
    }
  }

  fun updateMenuDetails(
    id: String,
    priceRaw: String,
    costRaw: String,
    stockRaw: String,
    available: Boolean,
  ) {
    val price = priceRaw.trim().toLongOrNull()
    if (price == null || price < 0L) {
      emitToast("Harga jual tidak valid.")
      return
    }
    val cost = if (costRaw.isBlank()) 0L else costRaw.trim().toLongOrNull()
    if (cost == null || cost < 0L) {
      emitToast("Harga modal tidak valid.")
      return
    }
    val stock = if (stockRaw.isBlank()) null else stockRaw.trim().toIntOrNull()
    if (stockRaw.isNotBlank() && (stock == null || stock < 0)) {
      emitToast("Stok harus bilangan bulat 0 atau lebih.")
      return
    }
    viewModelScope.launch {
      repository.updateMenuDetails(
        id = id,
        price = price,
        costPrice = cost,
        stock = stock,
        available = available,
      )
      _draft.update { state ->
        state.copy(
          cart = state.cart.map { item ->
            if (item.id == id) item.copy(price = price, costPrice = cost) else item
          }
        )
      }
      emitToast("Harga & stok menu diperbarui!")
      repository.syncNow(manual = false)
    }
  }

  fun updateMenuPrice(id: String, raw: String) {
    val price = raw.trim().toLongOrNull()
    if (price == null || price < 0L) {
      emitToast("Harga jual tidak valid.")
      return
    }
    viewModelScope.launch {
      repository.updateMenuPrice(id, price)
      repository.syncNow(manual = false)
    }
  }

  fun updateMenuCostPrice(id: String, raw: String) {
    val cost = if (raw.isBlank()) 0L else raw.trim().toLongOrNull()
    if (cost == null || cost < 0L) {
      emitToast("Harga modal tidak valid.")
      return
    }
    viewModelScope.launch {
      repository.updateMenuCostPrice(id, cost)
      repository.syncNow(manual = false)
    }
  }

  fun updateMenuStock(id: String, raw: String) {
    val stock = if (raw.isBlank()) null else raw.trim().toIntOrNull()
    if (raw.isNotBlank() && (stock == null || stock < 0)) {
      emitToast("Stok harus bilangan bulat 0 atau lebih.")
      return
    }
    viewModelScope.launch {
      repository.updateMenuStock(id, stock)
      repository.syncNow(manual = false)
    }
  }

  fun toggleMenuAvailable(id: String) {
    val allMenus = uiState.value.menus
    val target = allMenus.find { it.id == id }
    if (target != null) {
      val summary = ComboMenuHelper.formatComponentsSummary(target, allMenus)
      if (summary != null) {
        emitToast("Status ${target.name} otomatis mengikuti stok Menu Seblak Tambahan: $summary")
        return
      }
    }
    viewModelScope.launch {
      repository.toggleMenuAvailable(id)
      repository.syncNow(manual = false)
    }
  }

  fun deleteMenu(id: String) {
    viewModelScope.launch {
      repository.deleteMenu(id)
      _draft.update { state ->
        state.copy(cart = state.cart.filterNot { it.id == id })
      }
      emitToast("Menu dihapus. Menyinkronkan ke tab Stok_Menu...")
      repository.syncNow(manual = false)
    }
  }

  fun deleteSyncedTransaction(id: String) {
    viewModelScope.launch {
      repository.deleteSyncedTransaction(id)
      emitToast("Riwayat transaksi dihapus dari aplikasi.")
    }
  }

  fun setSheetConfigDialogVisible(visible: Boolean) {
    _draft.update { it.copy(showSheetConfigDialog = visible) }
  }

  fun setSyncMode(mode: SheetSyncMode) {
    viewModelScope.launch {
      repository.updateSyncMode(mode)
      if (mode == SheetSyncMode.APPS_SCRIPT && repository.isOnline.value) {
        repository.syncNow(manual = false)
      }
    }
  }

  fun saveAppsScriptConfig(webAppUrl: String, spreadsheetIdRaw: String) {
    viewModelScope.launch {
      repository.updateWebAppUrl(webAppUrl)
      repository.updateSpreadsheetId(spreadsheetIdRaw)
      emitToast("Konfigurasi Google Sheet disimpan.")
    }
  }

  fun saveAndSyncAppsScript(webAppUrl: String, spreadsheetIdRaw: String) {
    viewModelScope.launch {
      repository.updateWebAppUrl(webAppUrl)
      repository.updateSpreadsheetId(spreadsheetIdRaw)
      handleSyncOutcome(repository.syncNow(manual = true))
    }
  }

  fun saveSpreadsheetId(rawInput: String) {
    viewModelScope.launch {
      repository.updateSpreadsheetId(rawInput)
      emitToast("ID Google Sheet diperbarui.")
    }
  }

  fun connectGoogleSheetsAndSync() {
    viewModelScope.launch {
      when (val auth = repository.requestInteractiveAuthorization()) {
        is AuthCheckResult.Authorized -> handleSyncOutcome(repository.syncNow(manual = true, tokenOverride = auth.accessToken))
        is AuthCheckResult.NeedsConsent -> _events.tryEmit(PosUiEvent.LaunchOAuthConsent(auth.pendingIntent))
        is AuthCheckResult.Failed -> emitToast(auth.message)
      }
    }
  }

  fun syncManual() {
    viewModelScope.launch {
      handleSyncOutcome(repository.syncNow(manual = true))
    }
  }

  fun pullMenusFromSheet() {
    viewModelScope.launch {
      handleSyncOutcome(repository.pullMenusFromSheet())
    }
  }

  fun handleOAuthConsentResult(intent: Intent?) {
    viewModelScope.launch {
      handleSyncOutcome(repository.handleConsentResultAndSync(intent))
    }
  }

  fun disconnectGoogleAccount() {
    viewModelScope.launch {
      repository.disconnectAccount()
      emitToast("Koneksi akun Google diputus. Data lokal tetap aman.")
    }
  }

  suspend fun buildBackupJson(): String = repository.buildBackupJson()

  suspend fun buildCsvReport(): String = repository.buildCsvReport()

  fun restoreBackupJson(json: String) {
    viewModelScope.launch {
      repository.restoreFromBackupJson(json)
        .onSuccess { (menuCount, txCount) ->
          emitToast("Backup dipulihkan: $menuCount menu & $txCount transaksi.")
          repository.syncNow(manual = false)
        }
        .onFailure { err ->
          emitToast("Gagal memulihkan backup: ${err.localizedMessage ?: "Format tidak valid"}")
        }
    }
  }

  private fun handleSyncOutcome(outcome: SyncActionOutcome) {
    when (outcome) {
      is SyncActionOutcome.Success -> emitToast(outcome.message)
      is SyncActionOutcome.NeedsConsent -> _events.tryEmit(PosUiEvent.LaunchOAuthConsent(outcome.pendingIntent))
      is SyncActionOutcome.Offline -> emitToast(outcome.message)
      is SyncActionOutcome.Error -> emitToast(outcome.message)
    }
  }

  fun notifyMessage(msg: String) {
    emitToast(msg)
  }

  private fun emitToast(msg: String) {
    _events.tryEmit(PosUiEvent.Toast(msg))
  }
}
