package com.example.data

import android.app.PendingIntent
import android.content.Context
import com.example.data.local.MenuEntity
import com.example.data.local.PosDao
import com.example.data.local.PosDatabase
import com.example.data.local.PosPreferences
import com.example.data.local.PosSettings
import com.example.data.local.SheetSyncMode
import com.example.data.local.TransactionEntity
import com.example.data.remote.AddSheetProperties
import com.example.data.remote.AddSheetRequest
import com.example.data.remote.AppsScriptSyncClient
import com.example.data.remote.AuthCheckResult
import com.example.data.remote.BatchUpdateRequestItem
import com.example.data.remote.BatchUpdateSpreadsheetRequest
import com.example.data.remote.GoogleSheetsApiService
import com.example.data.remote.GoogleSheetsAuthManager
import com.example.data.remote.ValueRangeDto
import com.example.model.CartItem
import com.example.model.MenuItem
import com.example.model.PosBackupPayload
import com.example.model.PosTransaction
import com.example.model.StockSyncSnapshot
import com.example.model.SyncStatus
import com.example.model.TransactionItem
import com.example.util.CurrencyFormatter
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

sealed interface SyncActionOutcome {
  data class Success(val message: String) : SyncActionOutcome
  data class NeedsConsent(val pendingIntent: PendingIntent) : SyncActionOutcome
  data class Offline(val message: String) : SyncActionOutcome
  data class Error(val message: String) : SyncActionOutcome
}

class PosRepository(context: Context) {
  private val appContext = context.applicationContext
  val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

  private val dao: PosDao = PosDatabase.getInstance(appContext).posDao()
  private val preferences = PosPreferences(appContext)
  private val authManager = GoogleSheetsAuthManager(appContext)
  private val sheetsApi = GoogleSheetsApiService.create(moshi)
  private val appsScriptClient = AppsScriptSyncClient(moshi)
  private val networkMonitor = NetworkMonitor(appContext)
  private val syncMutex = Mutex()
  private val menuMutex = Mutex()
  private val stockRevision = AtomicLong(0L)

  private val _isSyncing = MutableStateFlow(false)
  private val _needsAuth = MutableStateFlow(false)
  private val _spreadsheetTitle = MutableStateFlow<String?>(null)
  val spreadsheetTitle: StateFlow<String?> = _spreadsheetTitle.asStateFlow()

  val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
  val settingsFlow: Flow<PosSettings> = preferences.settingsFlow

  val menusFlow: Flow<List<MenuItem>> =
    dao.observeMenus().map { list -> list.map { it.toDomain() } }

  val transactionsFlow: Flow<List<PosTransaction>> =
    dao.observeTransactions().map { list -> list.map { it.toDomain(moshi) } }

  val syncStatusFlow: Flow<SyncStatus> =
    combine(
      networkMonitor.isOnline,
      _isSyncing,
      _needsAuth,
      transactionsFlow,
      settingsFlow,
    ) { online, syncing, needsAuth, txs, settings ->
      val pendingTx = txs.count { !it.synced }
      val pending = pendingTx + if (settings.stockSyncPending) 1 else 0
      when {
        !online -> SyncStatus.Offline(pending)
        syncing -> SyncStatus.Syncing(pending)
        settings.syncMode == SheetSyncMode.SHEETS_API && needsAuth -> SyncStatus.NeedsAuth(pending)
        !settings.lastSyncError.isNullOrBlank() ->
          SyncStatus.Error(settings.lastSyncError, pending)
        pending > 0 -> SyncStatus.Pending(pending)
        else -> SyncStatus.Synced(settings.lastSyncedAt)
      }
    }

  suspend fun ensureInitialMenus() {
    val settings = preferences.getSettings()
    val count = dao.getMenuCount()
    if (!settings.initialMenusSeeded && count == 0) {
      val entities = InitialMenus.defaults.mapIndexed { index, item ->
        MenuEntity.fromDomain(item, sortOrder = index)
      }
      dao.upsertMenus(entities)
      preferences.setInitialMenusSeeded(true)
      preferences.setStockSyncPending(true)
    }
  }

  suspend fun recordCheckout(
    cartItems: List<CartItem>,
    customer: String,
    tableOrType: String,
    spice: String,
    paymentMethod: String,
    cashReceived: Long,
  ): PosTransaction {
    val now = Date()
    val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
    val idDateFmt = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
    val txId = "SRP-${idDateFmt.format(now)}-${UUID.randomUUID().toString().take(4).uppercase(Locale.US)}"

    val currentMenus = dao.getAllMenusOnce().associateBy { it.id }
    val txItems = cartItems.map { cartItem ->
      val liveMenu = currentMenus[cartItem.id]
      TransactionItem(
        id = cartItem.id,
        name = cartItem.name,
        category = cartItem.category,
        price = cartItem.price,
        costPrice = liveMenu?.costPrice ?: cartItem.costPrice,
        qty = cartItem.qty,
        note = cartItem.note,
      )
    }
    val total = txItems.sumOf { it.price * it.qty }
    val summary = txItems.joinToString(", ") { item ->
      val notePart = if (item.note.isNotBlank()) " - ${item.note}" else ""
      "${item.name} (${item.qty}x$notePart)"
    }

    val tx = PosTransaction(
      id = txId,
      date = dateFmt.format(now),
      time = timeFmt.format(now),
      customer = customer.trim().ifBlank { "Umum" },
      tableOrType = tableOrType.trim().ifBlank { "Makan di Tempat" },
      spice = spice,
      items = txItems,
      itemsSummary = summary,
      total = total,
      paymentMethod = paymentMethod,
      cashReceived = cashReceived,
      change = (cashReceived - total).coerceAtLeast(0L),
      synced = false,
      createdAtMillis = now.time,
    )

    dao.insertTransaction(TransactionEntity.fromDomain(tx, moshi))

    menuMutex.withLock {
      val updatedMenus = mutableListOf<MenuEntity>()
      val freshMenus = dao.getAllMenusOnce().associateBy { it.id }
      cartItems.forEach { cartItem ->
        val menu = freshMenus[cartItem.id] ?: return@forEach
        val currentStock = menu.stock
        if (currentStock != null) {
          val nextStock = (currentStock - cartItem.qty).coerceAtLeast(0)
          updatedMenus += menu.copy(stock = nextStock, available = nextStock > 0)
        }
      }
      if (updatedMenus.isNotEmpty()) {
        dao.upsertMenus(updatedMenus)
      }
      markMenuSyncPending()
    }
    return tx
  }

  private suspend fun markMenuSyncPending() {
    stockRevision.incrementAndGet()
    preferences.setStockSyncPending(true)
  }

  suspend fun addMenu(
    name: String,
    category: String,
    price: Long,
    costPrice: Long = 0L,
    stock: Int? = null,
  ) {
    menuMutex.withLock {
      val current = dao.getAllMenusOnce()
      val nextOrder = (current.maxOfOrNull { it.sortOrder } ?: 0) + 1
      val item = MenuItem(
        id = "mnu-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(4)}",
        name = name.trim(),
        category = category.trim(),
        price = price.coerceAtLeast(0L),
        costPrice = costPrice.coerceAtLeast(0L),
        stock = stock,
        available = stock?.let { it > 0 } ?: true,
      )
      dao.upsertMenu(MenuEntity.fromDomain(item, sortOrder = nextOrder))
      markMenuSyncPending()
    }
  }

  suspend fun updateMenuDetails(
    id: String,
    price: Long,
    costPrice: Long,
    stock: Int?,
    available: Boolean,
  ) {
    menuMutex.withLock {
      val normalizedStock = stock?.coerceAtLeast(0)
      val normalizedAvailable = if (normalizedStock != null && normalizedStock == 0) false else available
      dao.updateMenuDetails(
        id = id,
        price = price.coerceAtLeast(0L),
        costPrice = costPrice.coerceAtLeast(0L),
        stock = normalizedStock,
        available = normalizedAvailable,
      )
      markMenuSyncPending()
    }
  }

  suspend fun updateMenuPrice(id: String, price: Long) {
    menuMutex.withLock {
      val existing = dao.getAllMenusOnce().find { it.id == id } ?: return
      dao.upsertMenu(existing.copy(price = price.coerceAtLeast(0L)))
      markMenuSyncPending()
    }
  }

  suspend fun updateMenuCostPrice(id: String, costPrice: Long) {
    menuMutex.withLock {
      val existing = dao.getAllMenusOnce().find { it.id == id } ?: return
      dao.upsertMenu(existing.copy(costPrice = costPrice.coerceAtLeast(0L)))
      markMenuSyncPending()
    }
  }

  suspend fun updateMenuStock(id: String, stock: Int?) {
    menuMutex.withLock {
      val existing = dao.getAllMenusOnce().find { it.id == id } ?: return
      val nextAvailable = if (stock == null) existing.available else stock > 0
      dao.upsertMenu(existing.copy(stock = stock?.coerceAtLeast(0), available = nextAvailable))
      markMenuSyncPending()
    }
  }

  suspend fun toggleMenuAvailable(id: String) {
    menuMutex.withLock {
      val existing = dao.getAllMenusOnce().find { it.id == id } ?: return
      dao.upsertMenu(existing.copy(available = !existing.available))
      markMenuSyncPending()
    }
  }

  suspend fun deleteMenu(id: String) {
    menuMutex.withLock {
      dao.deleteMenuById(id)
      markMenuSyncPending()
    }
  }

  suspend fun deleteSyncedTransaction(id: String) {
    dao.deleteSyncedTransactionById(id)
  }

  suspend fun updateSyncMode(mode: SheetSyncMode) {
    preferences.setSyncMode(mode)
    preferences.setLastSyncError(null)
    if (mode == SheetSyncMode.APPS_SCRIPT) {
      _needsAuth.value = false
    }
  }

  suspend fun updateWebAppUrl(rawUrl: String) {
    preferences.setWebAppUrl(rawUrl)
    preferences.setLastSyncError(null)
  }

  suspend fun updateSpreadsheetId(rawInput: String) {
    val extracted = CurrencyFormatter.parseSpreadsheetId(rawInput)
    if (extracted.isNotBlank()) {
      preferences.setSpreadsheetId(extracted)
      preferences.setLastSyncError(null)
      _spreadsheetTitle.value = null
    }
  }

  suspend fun hasPendingWork(): Boolean {
    val settings = preferences.getSettings()
    return settings.stockSyncPending || dao.getUnsyncedTransactions().isNotEmpty()
  }

  suspend fun requestInteractiveAuthorization(): AuthCheckResult {
    val result = authManager.authorize()
    when (result) {
      is AuthCheckResult.Authorized -> {
        _needsAuth.value = false
        preferences.setLastSyncError(null)
      }
      is AuthCheckResult.NeedsConsent -> {
        _needsAuth.value = true
      }
      is AuthCheckResult.Failed -> {
        _needsAuth.value = true
        preferences.setLastSyncError(result.message)
      }
    }
    return result
  }

  suspend fun handleConsentResultAndSync(intent: android.content.Intent?): SyncActionOutcome {
    val tokenResult = authManager.parseConsentResult(intent)
    val token = tokenResult.getOrElse { err ->
      val msg = err.localizedMessage ?: "Otorisasi Google Sheets dibatalkan."
      preferences.setLastSyncError(msg)
      return SyncActionOutcome.Error(msg)
    }
    _needsAuth.value = false
    preferences.setLastSyncError(null)
    runCatching {
      val info = sheetsApi.getUserInfo(bearerToken = "Bearer $token")
      if (!info.email.isNullOrBlank()) {
        preferences.setConnectedEmail(info.email)
      }
    }
    return syncNow(manual = true, tokenOverride = token)
  }

  suspend fun disconnectAccount() {
    preferences.setConnectedEmail(null)
    preferences.setLastSyncError(null)
    _needsAuth.value = true
    _spreadsheetTitle.value = null
  }

  suspend fun syncNow(manual: Boolean, tokenOverride: String? = null): SyncActionOutcome {
    if (!networkMonitor.isOnline.value) {
      return SyncActionOutcome.Offline("Internet terputus. Data tetap tersimpan lokal & otomatis dikirim saat online.")
    }

    return syncMutex.withLock {
      _isSyncing.value = true
      try {
        val settings = preferences.getSettings()
        if (settings.syncMode == SheetSyncMode.APPS_SCRIPT && tokenOverride.isNullOrBlank()) {
          return@withLock syncViaAppsScript(settings, manual)
        }
        return@withLock syncViaSheetsApi(settings, manual, tokenOverride)
      } finally {
        _isSyncing.value = false
      }
    }
  }

  private suspend fun syncViaAppsScript(settings: PosSettings, manual: Boolean): SyncActionOutcome {
    return try {
      var syncedTxCount = 0
      val unsyncedEntities = dao.getUnsyncedTransactions()
      if (unsyncedEntities.isNotEmpty()) {
        val batch = unsyncedEntities.map { it.toDomain(moshi) }
        val syncedIds = appsScriptClient.syncTransactionsBatch(
          webAppUrl = settings.webAppUrl,
          spreadsheetId = settings.spreadsheetId,
          transactions = batch,
        )
        if (syncedIds.isNotEmpty()) {
          dao.markTransactionsSynced(syncedIds)
          syncedTxCount = syncedIds.size
        }
      }

      var syncedMenu = false
      if (settings.stockSyncPending || manual) {
        val revisionBeforeSend = stockRevision.get()
        val allMenus = menuMutex.withLock { dao.getAllMenusOnce().map { it.toDomain() } }
        appsScriptClient.syncMenuStocks(
          webAppUrl = settings.webAppUrl,
          spreadsheetId = settings.spreadsheetId,
          menus = allMenus,
        )
        if (stockRevision.get() == revisionBeforeSend) {
          preferences.setStockSyncPending(false)
        }
        syncedMenu = true
      }

      preferences.markSyncSuccess(System.currentTimeMillis())

      val message = when {
        syncedTxCount > 0 && syncedMenu ->
          "$syncedTxCount transaksi & stok menu tersinkron ke Google Sheet!"
        syncedTxCount > 0 ->
          "$syncedTxCount transaksi tersinkron ke Google Sheet!"
        syncedMenu ->
          "Stok menu berhasil diperbarui di tab Stok_Menu!"
        else -> "Semua transaksi sudah tercatat di Google Sheet!"
      }
      SyncActionOutcome.Success(message)
    } catch (e: Exception) {
      val msg = e.localizedMessage ?: "Gagal terhubung ke Apps Script Google Sheet."
      preferences.setLastSyncError(msg)
      SyncActionOutcome.Error(msg)
    }
  }

  private suspend fun syncViaSheetsApi(
    settings: PosSettings,
    manual: Boolean,
    tokenOverride: String?,
  ): SyncActionOutcome {
    return try {
      val token =
        if (!tokenOverride.isNullOrBlank()) {
          tokenOverride
        } else {
          when (val auth = authManager.authorize()) {
            is AuthCheckResult.Authorized -> {
              _needsAuth.value = false
              if (settings.connectedEmail == null) {
                runCatching {
                  val info = sheetsApi.getUserInfo(bearerToken = "Bearer ${auth.accessToken}")
                  if (!info.email.isNullOrBlank()) preferences.setConnectedEmail(info.email)
                }
              }
              auth.accessToken
            }
            is AuthCheckResult.NeedsConsent -> {
              _needsAuth.value = true
              return if (manual) {
                SyncActionOutcome.NeedsConsent(auth.pendingIntent)
              } else {
                SyncActionOutcome.Error("Perlu izin akses Google Sheets.")
              }
            }
            is AuthCheckResult.Failed -> {
              preferences.setLastSyncError(auth.message)
              return SyncActionOutcome.Error(auth.message)
            }
          }
        }

      val bearer = "Bearer $token"
      val spreadsheetId = settings.spreadsheetId

      ensureSheetsAndHeaders(bearer, spreadsheetId)

      var syncedTxCount = 0
      val unsynced = dao.getUnsyncedTransactions()
      if (unsynced.isNotEmpty()) {
        val existingIds =
          runCatching {
            sheetsApi.getValues(bearer, spreadsheetId, "$TAB_TRANSAKSI!A2:A")
              .values
              .orEmpty()
              .mapNotNull { row -> row.firstOrNull()?.trim() }
              .toSet()
          }.getOrDefault(emptySet())

        val toAppend = unsynced.filterNot { it.id in existingIds }
        val alreadyInSheetIds = unsynced.filter { it.id in existingIds }.map { it.id }

        if (alreadyInSheetIds.isNotEmpty()) {
          dao.markTransactionsSynced(alreadyInSheetIds)
        }

        if (toAppend.isNotEmpty()) {
          val rows = toAppend.map { entity ->
            val tx = entity.toDomain(moshi)
            listOf(
              tx.id,
              tx.date,
              tx.time,
              tx.customer,
              tx.tableOrType,
              tx.spice,
              tx.itemsSummary,
              tx.total.toString(),
              tx.paymentMethod,
              tx.cashReceived.toString(),
              tx.change.toString(),
              tx.totalCost.toString(),
              (tx.total - tx.totalCost).toString(),
            )
          }
          sheetsApi.appendValues(
            bearerToken = bearer,
            spreadsheetId = spreadsheetId,
            range = "$TAB_TRANSAKSI!A:M",
            body = ValueRangeDto(values = rows),
          )
          dao.markTransactionsSynced(toAppend.map { it.id })
          syncedTxCount = toAppend.size
        }
      }

      var syncedMenu = false
      if (settings.stockSyncPending || manual) {
        val revisionBeforeSend = stockRevision.get()
        val allMenus = menuMutex.withLock { dao.getAllMenusOnce().map { it.toDomain() } }
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val rows = buildList {
          add(MENU_HEADERS)
          allMenus.forEach { m ->
            add(
              listOf(
                m.id,
                m.name,
                m.category,
                m.price.toString(),
                m.costPrice.toString(),
                m.stock?.toString() ?: "",
                if (m.available) "Tersedia" else "Habis",
                timestamp,
              )
            )
          }
        }
        sheetsApi.clearValues(bearer, spreadsheetId, "$TAB_STOK_MENU!A2:H")
        sheetsApi.updateValues(
          bearerToken = bearer,
          spreadsheetId = spreadsheetId,
          range = "$TAB_STOK_MENU!A1:H${rows.size}",
          body = ValueRangeDto(values = rows),
        )
        if (stockRevision.get() == revisionBeforeSend) {
          preferences.setStockSyncPending(false)
        }
        syncedMenu = true
      }

      preferences.markSyncSuccess(System.currentTimeMillis())

      val message = when {
        syncedTxCount > 0 && syncedMenu ->
          "$syncedTxCount transaksi & daftar menu tersinkron ke Google Sheets!"
        syncedTxCount > 0 ->
          "$syncedTxCount transaksi tersinkron ke Google Sheets!"
        syncedMenu ->
          "Daftar menu & stok berhasil diperbarui di Google Sheets!"
        else -> "Semua data sudah tersinkron dengan Google Sheets."
      }
      SyncActionOutcome.Success(message)
    } catch (e: HttpException) {
      val msg = mapHttpException(e)
      preferences.setLastSyncError(msg)
      SyncActionOutcome.Error(msg)
    } catch (e: Exception) {
      val msg = e.localizedMessage ?: "Gagal terhubung ke Google Sheets API."
      preferences.setLastSyncError(msg)
      SyncActionOutcome.Error(msg)
    }
  }

  suspend fun pullMenusFromSheet(tokenOverride: String? = null): SyncActionOutcome {
    if (!networkMonitor.isOnline.value) {
      return SyncActionOutcome.Offline("Internet terputus. Tidak dapat menarik data dari Google Sheets.")
    }
    return syncMutex.withLock {
      _isSyncing.value = true
      try {
        val token =
          if (!tokenOverride.isNullOrBlank()) tokenOverride
          else when (val auth = authManager.authorize()) {
            is AuthCheckResult.Authorized -> {
              _needsAuth.value = false
              auth.accessToken
            }
            is AuthCheckResult.NeedsConsent -> {
              _needsAuth.value = true
              return@withLock SyncActionOutcome.NeedsConsent(auth.pendingIntent)
            }
            is AuthCheckResult.Failed -> return@withLock SyncActionOutcome.Error(auth.message)
          }

        val bearer = "Bearer $token"
        val spreadsheetId = preferences.getSettings().spreadsheetId
        ensureSheetsAndHeaders(bearer, spreadsheetId)

        val response = sheetsApi.getValues(bearer, spreadsheetId, "$TAB_STOK_MENU!A2:H")
        val rows = response.values.orEmpty()
        if (rows.isEmpty()) {
          return@withLock SyncActionOutcome.Error("Tab Stok_Menu di Google Sheets masih kosong.")
        }

        val parsed = rows.mapIndexedNotNull { idx, cols ->
          val name = cols.getOrNull(1)?.trim().orEmpty()
          if (name.isBlank()) return@mapIndexedNotNull null
          val id = cols.getOrNull(0)?.trim()?.takeIf { it.isNotBlank() }
            ?: "sheet-${idx + 1}-${UUID.randomUUID().toString().take(4)}"
          val category = cols.getOrNull(2)?.trim()?.takeIf { it.isNotBlank() } ?: "Menu Seblak Tambahan"
          val price = CurrencyFormatter.parseSheetLong(cols.getOrNull(3)).coerceAtLeast(0L)
          val costPrice = CurrencyFormatter.parseSheetLong(cols.getOrNull(4)).coerceAtLeast(0L)
          val stockRaw = cols.getOrNull(5)?.trim().orEmpty()
          val stock = if (stockRaw.isBlank()) null else stockRaw.toIntOrNull()?.coerceAtLeast(0)
          val availRaw = cols.getOrNull(6)?.trim()?.lowercase(Locale.US).orEmpty()
          val available = when {
            availRaw in listOf("habis", "false", "0", "tidak") -> false
            stock != null -> stock > 0
            else -> true
          }
          MenuEntity(
            id = id,
            name = name,
            category = category,
            price = price,
            costPrice = costPrice,
            stock = stock,
            available = available,
            sortOrder = idx,
          )
        }

        if (parsed.isEmpty()) {
          return@withLock SyncActionOutcome.Error("Tidak ada baris menu valid di tab Stok_Menu.")
        }

        dao.replaceAllMenus(parsed)
        preferences.setStockSyncPending(false)
        preferences.markSyncSuccess(System.currentTimeMillis())
        SyncActionOutcome.Success("${parsed.size} menu berhasil dimuat dari Google Sheets!")
      } catch (e: HttpException) {
        val msg = mapHttpException(e)
        preferences.setLastSyncError(msg)
        SyncActionOutcome.Error(msg)
      } catch (e: Exception) {
        val msg = e.localizedMessage ?: "Gagal menarik menu dari Google Sheets."
        preferences.setLastSyncError(msg)
        SyncActionOutcome.Error(msg)
      } finally {
        _isSyncing.value = false
      }
    }
  }

  private fun mapHttpException(e: HttpException): String {
    val rawError = runCatching { e.response()?.errorBody()?.string().orEmpty() }.getOrDefault("")
    return when (e.code()) {
      401 -> {
        _needsAuth.value = true
        "Sesi izin Google Sheets kedaluwarsa. Hubungkan ulang akun."
      }
      403 -> {
        if (rawError.contains("has not been used in project", ignoreCase = true) ||
          rawError.contains("is disabled", ignoreCase = true)
        ) {
          "Google Sheets API belum diaktifkan di Google Cloud Console project Anda (Error 403)."
        } else {
          "Akses ke Spreadsheet ditolak (Error 403). Pastikan akun Google ini memiliki izin Edit pada Sheet."
        }
      }
      404 -> "Spreadsheet ID tidak ditemukan (Error 404). Periksa kembali ID atau URL Google Sheet."
      else -> "Gagal sinkronisasi Google Sheets (HTTP ${e.code()})."
    }
  }

  private suspend fun ensureSheetsAndHeaders(bearer: String, spreadsheetId: String) {
    val meta = sheetsApi.getSpreadsheetMetadata(bearer, spreadsheetId)
    _spreadsheetTitle.value = meta.properties?.title
    val existingTabs = meta.sheets.mapNotNull { it.properties?.title }.toSet()

    val missingTabs = listOf(TAB_TRANSAKSI, TAB_STOK_MENU).filterNot { it in existingTabs }
    if (missingTabs.isNotEmpty()) {
      val requests = missingTabs.map { tabName ->
        BatchUpdateRequestItem(addSheet = AddSheetRequest(AddSheetProperties(title = tabName)))
      }
      sheetsApi.batchUpdateSpreadsheet(
        bearerToken = bearer,
        spreadsheetId = spreadsheetId,
        body = BatchUpdateSpreadsheetRequest(requests),
      )
    }

    if (TAB_TRANSAKSI in missingTabs || isHeaderEmpty(bearer, spreadsheetId, "$TAB_TRANSAKSI!A1:A1")) {
      sheetsApi.updateValues(
        bearerToken = bearer,
        spreadsheetId = spreadsheetId,
        range = "$TAB_TRANSAKSI!A1:M1",
        body = ValueRangeDto(values = listOf(TX_HEADERS)),
      )
    }

    if (TAB_STOK_MENU in missingTabs || isHeaderEmpty(bearer, spreadsheetId, "$TAB_STOK_MENU!A1:A1")) {
      sheetsApi.updateValues(
        bearerToken = bearer,
        spreadsheetId = spreadsheetId,
        range = "$TAB_STOK_MENU!A1:H1",
        body = ValueRangeDto(values = listOf(MENU_HEADERS)),
      )
    }
  }

  private suspend fun isHeaderEmpty(bearer: String, spreadsheetId: String, range: String): Boolean {
    val existing = runCatching {
      sheetsApi.getValues(bearer, spreadsheetId, range).values
    }.getOrNull()
    return existing.isNullOrEmpty() || existing.firstOrNull().isNullOrEmpty()
  }

  suspend fun buildBackupJson(): String {
    val menus = dao.getAllMenusOnce().map { it.toDomain() }
    val txs = dao.getAllTransactionsOnce().map { it.toDomain(moshi) }
    val unsynced = txs.filter { !it.synced }
    val settings = preferences.getSettings()
    val payload = PosBackupPayload(
      exportedAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()),
      menus = menus,
      transactions = txs,
      offlineQueue = unsynced,
      stockSyncQueue = if (settings.stockSyncPending) listOf(StockSyncSnapshot(menus)) else emptyList(),
    )
    return moshi.adapter(PosBackupPayload::class.java).indent("  ").toJson(payload)
  }

  suspend fun restoreFromBackupJson(json: String): Result<Pair<Int, Int>> {
    return runCatching {
      val adapter = moshi.adapter(PosBackupPayload::class.java)
      val payload = adapter.fromJson(json) ?: error("Format file backup tidak valid.")
      val menuEntities = payload.menus.mapIndexed { idx, m -> MenuEntity.fromDomain(m, sortOrder = idx) }
      val txEntities = payload.transactions.map { tx -> TransactionEntity.fromDomain(tx, moshi) }
      dao.replaceAllMenus(menuEntities)
      dao.replaceAllTransactions(txEntities)
      preferences.setInitialMenusSeeded(true)
      preferences.setStockSyncPending(true)
      menuEntities.size to txEntities.size
    }
  }

  suspend fun buildCsvReport(): String {
    val txs = dao.getAllTransactionsOnce().map { it.toDomain(moshi) }
    fun csvCell(value: String): String = "\"${value.replace("\"", "\"\"")}\""
    return buildString {
      append('\uFEFF')
      appendLine("ID,Tanggal,Jam,Pelanggan,Jenis,Metode,Total,Modal,Laba Kotor,Status Sheet,Item")
      txs.forEach { tx ->
        val cost = tx.totalCost
        val profit = tx.total - cost
        val status = if (tx.synced) "Synced" else "Antre"
        appendLine(
          listOf(
            csvCell(tx.id),
            csvCell(tx.date),
            csvCell(tx.time),
            csvCell(tx.customer),
            csvCell(tx.tableOrType),
            csvCell(tx.paymentMethod),
            csvCell(tx.total.toString()),
            csvCell(cost.toString()),
            csvCell(profit.toString()),
            csvCell(status),
            csvCell(tx.itemsSummary),
          ).joinToString(",")
        )
      }
    }
  }

  companion object {
    const val TAB_TRANSAKSI = "Transaksi"
    const val TAB_STOK_MENU = "Stok_Menu"

    val TX_HEADERS = listOf(
      "ID Transaksi",
      "Tanggal",
      "Jam",
      "Pelanggan",
      "Meja / Jenis",
      "Level Pedas",
      "Ringkasan Item",
      "Total (Rp)",
      "Metode Bayar",
      "Uang Diterima (Rp)",
      "Kembalian (Rp)",
      "Estimasi Modal (Rp)",
      "Estimasi Laba (Rp)",
    )

    val MENU_HEADERS = listOf(
      "ID Menu",
      "Nama Menu",
      "Kategori",
      "Harga Jual (Rp)",
      "Harga Modal (Rp)",
      "Stok",
      "Tersedia",
      "Terakhir Diperbarui",
    )
  }
}
