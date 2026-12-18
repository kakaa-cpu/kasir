package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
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
  val lastSyncedAt: Long?,
  val lastSyncError: String?,
  val initialMenusSeeded: Boolean,
)

class PosPreferences(private val context: Context) {
  private val defaultSpreadsheetId = context.getString(R.string.default_spreadsheet_id)
  private val defaultWebAppUrl = context.getString(R.string.default_webapp_url)

  private object Keys {
    val SYNC_MODE = stringPreferencesKey("sync_mode")
    val WEBAPP_URL = stringPreferencesKey("webapp_url")
    val SPREADSHEET_ID = stringPreferencesKey("spreadsheet_id")
    val CONNECTED_EMAIL = stringPreferencesKey("connected_email")
    val STOCK_SYNC_PENDING = booleanPreferencesKey("stock_sync_pending")
    val LAST_SYNCED_AT = longPreferencesKey("last_synced_at")
    val LAST_SYNC_ERROR = stringPreferencesKey("last_sync_error")
    val INITIAL_MENUS_SEEDED = booleanPreferencesKey("initial_menus_seeded")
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
        lastSyncedAt = prefs[Keys.LAST_SYNCED_AT],
        lastSyncError = prefs[Keys.LAST_SYNC_ERROR],
        initialMenusSeeded = prefs[Keys.INITIAL_MENUS_SEEDED] ?: false,
      )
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
}
