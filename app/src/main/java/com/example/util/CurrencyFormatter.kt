package com.example.util

import java.text.NumberFormat
import java.util.Locale

object CurrencyFormatter {
  private val idLocale: Locale = Locale.Builder().setLanguage("id").setRegion("ID").build()

  fun formatRp(amount: Long): String {
    val nf = NumberFormat.getNumberInstance(idLocale)
    return "Rp ${nf.format(amount)}"
  }

  fun parseSpreadsheetId(input: String): String {
    val trimmed = input.trim()
    val match = Regex("/spreadsheets/d/([a-zA-Z0-9-_]+)").find(trimmed)
    return match?.groupValues?.getOrNull(1) ?: trimmed
  }

  fun parseSheetLong(raw: String?): Long {
    if (raw.isNullOrBlank()) return 0L
    val digits = raw.replace(Regex("[^0-9-]"), "")
    return digits.toLongOrNull() ?: 0L
  }
}
