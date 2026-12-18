package com.example

import com.example.util.CurrencyFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class CurrencyFormatterTest {
  @Test
  fun `parseSpreadsheetId extracts id from full Google Sheets url`() {
    val url = "https://docs.google.com/spreadsheets/d/11cihCbYEd_CaLkYooc6ofSB7J6GyM78HkFuEJdz4QLM/edit#gid=0"
    assertEquals("11cihCbYEd_CaLkYooc6ofSB7J6GyM78HkFuEJdz4QLM", CurrencyFormatter.parseSpreadsheetId(url))
  }

  @Test
  fun `parseSpreadsheetId preserves raw id`() {
    val id = "11cihCbYEd_CaLkYooc6ofSB7J6GyM78HkFuEJdz4QLM"
    assertEquals(id, CurrencyFormatter.parseSpreadsheetId(id))
  }

  @Test
  fun `parseSheetLong handles Indonesian formatted currency strings`() {
    assertEquals(17000L, CurrencyFormatter.parseSheetLong("Rp 17.000"))
    assertEquals(2500L, CurrencyFormatter.parseSheetLong("2500"))
    assertEquals(0L, CurrencyFormatter.parseSheetLong(""))
  }
}
