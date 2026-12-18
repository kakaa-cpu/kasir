package com.example

import com.example.data.remote.AppsScriptSyncClient
import com.example.model.MenuItem
import com.example.model.PosTransaction
import com.example.model.TransactionItem
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

  @Test
  fun parseMenusJsonResponse_handlesFlexibleAppsScriptTypes() {
    val raw = """
      {
        "ok": true,
        "menus": [
          {
            "id": "eko-1",
            "name": "Sayap + Cilok",
            "category": "Menu Seblak Ekonomis",
            "price": 12000,
            "costPrice": 7000,
            "stock": "",
            "available": true
          },
          {
            "id": "tmb-1",
            "name": "Krupuk Mawar",
            "category": "Menu Seblak Tambahan",
            "price": 3000,
            "costPrice": 1500,
            "stock": 0,
            "available": "Habis"
          }
        ]
      }
    """.trimIndent()

    val parsed = client.parseMenusJsonResponse(raw)!!
    assertEquals(2, parsed.size)
    assertEquals(12000L, parsed[0].price)
    assertNull(parsed[0].stock)
    assertTrue(parsed[0].available)
    assertEquals(0, parsed[1].stock)
    assertFalse(parsed[1].available)
  }

  @Test
  fun parseStokMenuCsv_parsesValidRowsAndRejectsWrongTab() {
    val validCsv = """
      "ID Menu","Nama Menu","Kategori","Harga Jual (Rp)","Harga Modal (Rp)","Stok","Tersedia","Terakhir Diperbarui"
      "eko-1","Sayap + Cilok","Menu Seblak Ekonomis","13000","7500","","Tersedia","2026-12-18 10:00:00"
      "tmb-1","Kerupuk ""Spesial"", Pedas","Menu Seblak Tambahan","4000","2000","15","Habis","2026-12-18 10:00:00"
    """.trimIndent()

    val menus = client.parseStokMenuCsv(validCsv)!!
    assertEquals(2, menus.size)
    assertEquals(13000L, menus[0].price)
    assertNull(menus[0].stock)
    assertTrue(menus[0].available)
    assertEquals("Kerupuk \"Spesial\", Pedas", menus[1].name)
    assertEquals(15, menus[1].stock)
    assertFalse(menus[1].available)

    val wrongTabCsv = "\"ID Transaksi\",\"Tanggal\",\"Total\"\n\"SRP-1\",\"2026-12-18\",\"15000\""
    assertNull(client.parseStokMenuCsv(wrongTabCsv))
  }
}
