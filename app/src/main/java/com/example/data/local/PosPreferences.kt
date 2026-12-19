package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.posDataStore: DataStore<Preferences> by preferencesDataStore(name = "seblak_pos_prefs")

enum class SheetSyncMode {
  APPS_SCRIPT,
  SHEETS_API,
}

data class PosSettings(
  val syncMode: SheetSyncMode,
  val webAppUrl: String,
  val spreadsheetId: String,
  val connectedEmail: String?,
  val stockSyncPending: Boolean,
  val dirtyMenuIds: Set<String>,
  val deletedMenuIds: Set<String>,
  val stockDeltas: Map<String, Int>,
  val lastSyncedAt: Long?,
  val lastSyncError: String?,
  val initialMenusSeeded: Boolean,
  val comboComponentsSeeded: Boolean,
)

class PosPreferences(
  private val context: Context,
  moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build(),
) {
  private val defaultSpreadsheetId = context.getString(R.string.default_spreadsheet_id)
  private val defaultWebAppUrl = context.getString(R.string.default_webapp_url)
  private val deltaMapAdapter = moshi.adapter<Map<String, Int>>(
    Types.newParameterizedType(Map::class.java, String::class.java, Integer::class.javaObjectType)
  )

  private object Keys {
    val SYNC_MODE = stringPreferencesKey("sync_mode")
    val WEBAPP_URL = stringPreferencesKey("webapp_url")
    val SPREADSHEET_ID = stringPreferencesKey("spreadsheet_id")
    val CONNECTED_EMAIL = stringPreferencesKey("connected_email")
    val STOCK_SYNC_PENDING = booleanPreferencesKey("stock_sync_pending")
    val DIRTY_MENU_IDS = stringSetPreferencesKey("dirty_menu_ids")
    val DELETED_MENU_IDS = stringSetPreferencesKey("deleted_menu_ids")
    val STOCK_DELTAS_JSON = stringPreferencesKey("stock_deltas_json")
    val LAST_SYNCED_AT = longPreferencesKey("last_synced_at")
    val LAST_SYNC_ERROR = stringPreferencesKey("last_sync_error")
    val INITIAL_MENUS_SEEDED = booleanPreferencesKey("initial_menus_seeded")
    val COMBO_COMPONENTS_SEEDED = booleanPreferencesKey("combo_components_seeded")
  }

  val settingsFlow: Flow<PosSettings> =
    context.posDataStore.data.map { prefs ->
      val modeRaw = prefs[Keys.SYNC_MODE]
      val mode = SheetSyncMode.entries.firstOrNull { it.name == modeRaw } ?: SheetSyncMode.APPS_SCRIPT
      PosSettings(
        syncMode = mode,
        webAppUrl = prefs[Keys.WEBAPP_URL]?.takeIf { it.isNotBlank() } ?: defaultWebAppUrl,
        spreadsheetId = prefs[Keys.SPREADSHEET_ID]?.takeIf { it.isNotBlank() } ?: defaultSpreadsheetId,
        connectedEmail = prefs[Keys.CONNECTED_EMAIL]?.takeIf { it.isNotBlank() },
        stockSyncPending = prefs[Keys.STOCK_SYNC_PENDING] ?: false,
        dirtyMenuIds = prefs[Keys.DIRTY_MENU_IDS].orEmpty(),
        deletedMenuIds = prefs[Keys.DELETED_MENU_IDS].orEmpty(),
        stockDeltas = parseDeltas(prefs[Keys.STOCK_DELTAS_JSON]),
        lastSyncedAt = prefs[Keys.LAST_SYNCED_AT],
        lastSyncError = prefs[Keys.LAST_SYNC_ERROR],
        initialMenusSeeded = prefs[Keys.INITIAL_MENUS_SEEDED] ?: false,
        comboComponentsSeeded = prefs[Keys.COMBO_COMPONENTS_SEEDED] ?: false,
      )
    }

  private fun parseDeltas(raw: String?): Map<String, Int> {
    if (raw.isNullOrBlank()) return emptyMap()
    return runCatching { deltaMapAdapter.fromJson(raw).orEmpty() }.getOrDefault(emptyMap())
  }

  suspend fun getSettings(): PosSettings = settingsFlow.first()

  suspend fun setSyncMode(mode: SheetSyncMode) {
    context.posDataStore.edit { prefs -> prefs[Keys.SYNC_MODE] = mode.name }
  }

  suspend fun setWebAppUrl(url: String) {
    context.posDataStore.edit { prefs ->
      val trimmed = url.trim()
      if (trimmed.isBlank()) prefs.remove(Keys.WEBAPP_URL)
      else prefs[Keys.WEBAPP_URL] = trimmed
    }
  }

  suspend fun setSpreadsheetId(id: String) {
    context.posDataStore.edit { prefs -> prefs[Keys.SPREADSHEET_ID] = id.trim() }
  }

  suspend fun setConnectedEmail(email: String?) {
    context.posDataStore.edit { prefs ->
      if (email.isNullOrBlank()) prefs.remove(Keys.CONNECTED_EMAIL)
      else prefs[Keys.CONNECTED_EMAIL] = email.trim()
    }
  }

  suspend fun setStockSyncPending(pending: Boolean) {
    context.posDataStore.edit { prefs -> prefs[Keys.STOCK_SYNC_PENDING] = pending }
  }

  suspend fun markMenuEdited(menuId: String) {
    context.posDataStore.edit { prefs ->
      val dirty = prefs[Keys.DIRTY_MENU_IDS].orEmpty().toMutableSet()
      dirty.add(menuId)
      prefs[Keys.DIRTY_MENU_IDS] = dirty

      val deleted = prefs[Keys.DELETED_MENU_IDS].orEmpty().toMutableSet()
      if (deleted.remove(menuId)) {
        prefs[Keys.DELETED_MENU_IDS] = deleted
      }

      val deltas = parseDeltas(prefs[Keys.STOCK_DELTAS_JSON]).toMutableMap()
      if (deltas.remove(menuId) != null) {
        if (deltas.isEmpty()) prefs.remove(Keys.STOCK_DELTAS_JSON)
        else prefs[Keys.STOCK_DELTAS_JSON] = deltaMapAdapter.toJson(deltas)
      }

      prefs[Keys.STOCK_SYNC_PENDING] = true
    }
  }

  suspend fun markMenuDeleted(menuId: String) {
    context.posDataStore.edit { prefs ->
      val dirty = prefs[Keys.DIRTY_MENU_IDS].orEmpty().toMutableSet()
      if (dirty.remove(menuId)) {
        prefs[Keys.DIRTY_MENU_IDS] = dirty
      }

      val deleted = prefs[Keys.DELETED_MENU_IDS].orEmpty().toMutableSet()
      deleted.add(menuId)
      prefs[Keys.DELETED_MENU_IDS] = deleted

      val deltas = parseDeltas(prefs[Keys.STOCK_DELTAS_JSON]).toMutableMap()
      if (deltas.remove(menuId) != null) {
        if (deltas.isEmpty()) prefs.remove(Keys.STOCK_DELTAS_JSON)
        else prefs[Keys.STOCK_DELTAS_JSON] = deltaMapAdapter.toJson(deltas)
      }

      prefs[Keys.STOCK_SYNC_PENDING] = true
    }
  }

  suspend fun recordStockDeltas(deductions: Map<String, Int>) {
    if (deductions.isEmpty()) return
    context.posDataStore.edit { prefs ->
      val dirty = prefs[Keys.DIRTY_MENU_IDS].orEmpty()
      val deltas = parseDeltas(prefs[Keys.STOCK_DELTAS_JSON]).toMutableMap()
      deductions.forEach { (id, qty) ->
        if (qty > 0 && id !in dirty) {
          deltas[id] = (deltas[id] ?: 0) + qty
        }
      }
      if (deltas.isEmpty()) prefs.remove(Keys.STOCK_DELTAS_JSON)
      else prefs[Keys.STOCK_DELTAS_JSON] = deltaMapAdapter.toJson(deltas)
      prefs[Keys.STOCK_SYNC_PENDING] = true
    }
  }

  suspend fun clearPendingMenuSync() {
    context.posDataStore.edit { prefs ->
      prefs[Keys.STOCK_SYNC_PENDING] = false
      prefs.remove(Keys.DIRTY_MENU_IDS)
      prefs.remove(Keys.DELETED_MENU_IDS)
      prefs.remove(Keys.STOCK_DELTAS_JSON)
    }
  }

  suspend fun markSyncSuccess(timestampMillis: Long) {
    context.posDataStore.edit { prefs ->
      prefs[Keys.LAST_SYNCED_AT] = timestampMillis
      prefs.remove(Keys.LAST_SYNC_ERROR)
    }
  }

  suspend fun setLastSyncError(error: String?) {
    context.posDataStore.edit { prefs ->
      if (error.isNullOrBlank()) prefs.remove(Keys.LAST_SYNC_ERROR)
      else prefs[Keys.LAST_SYNC_ERROR] = error
    }
  }

  suspend fun setInitialMenusSeeded(seeded: Boolean = true) {
    context.posDataStore.edit { prefs -> prefs[Keys.INITIAL_MENUS_SEEDED] = seeded }
  }

  suspend fun setComboComponentsSeeded(seeded: Boolean = true) {
    context.posDataStore.edit { prefs -> prefs[Keys.COMBO_COMPONENTS_SEEDED] = seeded }
  }
}
