package com.example

import com.example.data.remote.AppsScriptSyncClient
import com.example.model.MenuItem
import com.example.model.PosTransaction
import com.example.model.TransactionItem
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppsScriptSyncClientTest {
  private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  private val client = AppsScriptSyncClient(moshi)

  @Test
  fun serializeMenuStockPayload_preservesNullStockForUnlimitedItems() {
    val menus = listOf(
      MenuItem(
        id = "eko-1",
        name = "Sayap + Cilok",
        category = "Menu Seblak Ekonomis",
        price = 10000L,
        costPrice = 6000L,
        stock = null,
        available = true,
      ),
      MenuItem(
        id = "tmb-1",
        name = "Krupuk Mawar",
        category = "Menu Seblak Tambahan",
        price = 2000L,
        costPrice = 1000L,
        stock = 25,
        available = true,
      ),
    )

    val json = client.serializeMenuStockPayload(
      spreadsheetId = "11cihCbYEd_CaLkYooc6ofSB7J6GyM78HkFuEJdz4QLM",
      menus = menus,
    )

    assertTrue(json.contains("\"action\":\"SYNC_MENU_STOCKS\""))
    assertTrue(json.contains("\"spreadsheetId\":\"11cihCbYEd_CaLkYooc6ofSB7J6GyM78HkFuEJdz4QLM\""))
    assertTrue(json.contains("\"stock\":null"))
    assertTrue(json.contains("\"stock\":25"))
  }

  @Test
  fun serializeBatchPayload_matchesHtmlTransactionSchema() {
    val tx = PosTransaction(
      id = "SRP-20261217-120000-ABCD",
      date = "2026-12-17",
      time = "12:00:00",
      customer = "Budi",
      tableOrType = "Meja 2",
      spice = "Pedas Sedang",
      items = listOf(
        TransactionItem(
          id = "eko-1",
          name = "Sayap + Cilok",
          category = "Menu Seblak Ekonomis",
          price = 10000L,
          costPrice = 6000L,
          qty = 2,
          note = "kuah nyemek",
        )
      ),
      itemsSummary = "Sayap + Cilok (2x - kuah nyemek)",
      total = 20000L,
      paymentMethod = "Tunai",
      cashReceived = 50000L,
      change = 30000L,
      synced = false,
      createdAtMillis = 123456789L,
    )

    val json = client.serializeBatchPayload(
      spreadsheetId = "11cihCbYEd_CaLkYooc6ofSB7J6GyM78HkFuEJdz4QLM",
      transactions = listOf(tx),
    )

    assertTrue(json.contains("\"action\":\"SYNC_POS_BATCH\""))
    assertTrue(json.contains("\"id\":\"SRP-20261217-120000-ABCD\""))
    assertTrue(json.contains("\"itemsSummary\":\"Sayap + Cilok (2x - kuah nyemek)\""))
    assertTrue(json.contains("\"paymentMethod\":\"Tunai\""))
    assertFalse(json.contains("createdAtMillis"))
  }
}
