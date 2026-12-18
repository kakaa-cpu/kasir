package com.example.data.remote

import com.example.model.MenuItem
import com.example.model.PosTransaction
import com.example.util.CurrencyFormatter
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class AppsScriptTxItemDto(
  val id: String,
  val name: String,
  val category: String,
  val price: Long,
  val costPrice: Long,
  val qty: Int,
  val note: String,
)

@JsonClass(generateAdapter = true)
data class AppsScriptTxDto(
  val id: String,
  val date: String,
  val time: String,
  val customer: String,
  val tableOrType: String,
  val spice: String,
  val items: List<AppsScriptTxItemDto>,
  val itemsSummary: String,
  val total: Long,
  val paymentMethod: String,
  val cashReceived: Long,
  val change: Long,
  val synced: Boolean,
)

@JsonClass(generateAdapter = true)
data class SyncPosBatchRequest(
  val action: String = "SYNC_POS_BATCH",
  val spreadsheetId: String,
  val transactions: List<AppsScriptTxDto>,
)

@JsonClass(generateAdapter = true)
data class AppsScriptMenuDto(
  val id: String,
  val name: String,
  val category: String,
  val price: Long,
  val costPrice: Long,
  val stock: Int?,
  val available: Boolean,
)

@JsonClass(generateAdapter = true)
data class SyncMenuStocksRequest(
  val action: String = "SYNC_MENU_STOCKS",
  val spreadsheetId: String,
  val menus: List<AppsScriptMenuDto>,
)

@JsonClass(generateAdapter = true)
data class GetMenuStocksRequest(
  val action: String = "GET_MENU_STOCKS",
  val spreadsheetId: String,
)

@JsonClass(generateAdapter = true)
data class AppsScriptBatchResponse(
  val ok: Boolean = false,
  val syncedIds: List<String>? = null,
  val error: String? = null,
)

@JsonClass(generateAdapter = true)
data class AppsScriptStockResponse(
  val ok: Boolean = false,
  val error: String? = null,
)

sealed interface RemoteMenuFetchResult {
  data class Success(val menus: List<MenuItem>) : RemoteMenuFetchResult
  data class NeedsSetup(val reason: String) : RemoteMenuFetchResult
  data class NetworkError(val message: String) : RemoteMenuFetchResult
}

class AppsScriptSyncClient(
  private val moshi: Moshi,
  private val httpClient: OkHttpClient = defaultOkHttpClient(),
) {

  private val batchReqAdapter = moshi.adapter(SyncPosBatchRequest::class.java)
  private val stockReqAdapter = moshi.adapter(SyncMenuStocksRequest::class.java).serializeNulls()
  private val getMenuReqAdapter = moshi.adapter(GetMenuStocksRequest::class.java)
  private val batchRespAdapter = moshi.adapter(AppsScriptBatchResponse::class.java)
  private val stockRespAdapter = moshi.adapter(AppsScriptStockResponse::class.java)
  private val mapAdapter = moshi.adapter<Map<String, Any?>>(
    Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
  )

  fun serializeBatchPayload(spreadsheetId: String, transactions: List<PosTransaction>): String {
    val req = SyncPosBatchRequest(
      spreadsheetId = spreadsheetId,
      transactions = transactions.map { tx ->
        AppsScriptTxDto(
          id = tx.id,
          date = tx.date,
          time = tx.time,
          customer = tx.customer,
          tableOrType = tx.tableOrType,
          spice = tx.spice,
          items = tx.items.map { item ->
            AppsScriptTxItemDto(
              id = item.id,
              name = item.name,
              category = item.category,
              price = item.price,
              costPrice = item.costPrice,
              qty = item.qty,
              note = item.note,
            )
          },
          itemsSummary = tx.itemsSummary,
          total = tx.total,
          paymentMethod = tx.paymentMethod,
          cashReceived = tx.cashReceived,
          change = tx.change,
          synced = tx.synced,
        )
      },
    )
    return batchReqAdapter.toJson(req)
  }

  fun serializeMenuStockPayload(spreadsheetId: String, menus: List<MenuItem>): String {
    val uniqueMenus = LinkedHashMap<String, AppsScriptMenuDto>()
    menus.forEach { m ->
      val id = m.id.trim()
      if (id.isNotEmpty()) {
        uniqueMenus[id] = AppsScriptMenuDto(
          id = id,
          name = m.name,
          category = m.category,
          price = m.price,
          costPrice = m.costPrice,
          stock = m.stock,
          available = m.available,
        )
      }
    }
    val req = SyncMenuStocksRequest(
      spreadsheetId = spreadsheetId,
      menus = uniqueMenus.values.toList(),
    )
    return stockReqAdapter.toJson(req)
  }

  suspend fun syncTransactionsBatch(
    webAppUrl: String,
    spreadsheetId: String,
    transactions: List<PosTransaction>,
  ): List<String> = withContext(Dispatchers.IO) {
    val url = validateWebAppUrl(webAppUrl)
    val jsonBody = serializeBatchPayload(spreadsheetId, transactions)
    val rawResp = postTextJson(url, jsonBody)
    val parsed = runCatching { batchRespAdapter.fromJson(rawResp) }.getOrNull()
      ?: throw IllegalStateException("Respons Apps Script tidak valid: ${rawResp.take(120)}")
    if (!parsed.ok) {
      throw IllegalStateException(parsed.error ?: "Apps Script mengembalikan status gagal.")
    }
    parsed.syncedIds?.takeIf { it.isNotEmpty() } ?: transactions.map { it.id }
  }

  suspend fun syncMenuStocks(
    webAppUrl: String,
    spreadsheetId: String,
    menus: List<MenuItem>,
  ) = withContext(Dispatchers.IO) {
    val url = validateWebAppUrl(webAppUrl)
    val jsonBody = serializeMenuStockPayload(spreadsheetId, menus)
    val rawResp = postTextJson(url, jsonBody)
    val parsed = runCatching { stockRespAdapter.fromJson(rawResp) }.getOrNull()
      ?: throw IllegalStateException("Respons stok Apps Script tidak valid: ${rawResp.take(120)}")
    if (!parsed.ok) {
      throw IllegalStateException(parsed.error ?: "Respons sinkronisasi stok tidak valid.")
    }
  }

  suspend fun fetchMenuStocks(
    webAppUrl: String,
    spreadsheetId: String,
  ): RemoteMenuFetchResult = withContext(Dispatchers.IO) {
    val cleanSheetId = spreadsheetId.trim()
    if (cleanSheetId.isBlank()) {
      return@withContext RemoteMenuFetchResult.NeedsSetup("Spreadsheet ID belum diisi.")
    }

    val cleanUrl = runCatching { validateWebAppUrl(webAppUrl) }.getOrNull()

    // 1. Try Apps Script POST action: GET_MENU_STOCKS
    if (cleanUrl != null) {
      try {
        val reqBody = getMenuReqAdapter.toJson(GetMenuStocksRequest(spreadsheetId = cleanSheetId))
        val rawResp = postTextJsonRaw(cleanUrl, reqBody)
        if (rawResp != null) {
          parseMenusJsonResponse(rawResp)?.let { menus ->
            return@withContext RemoteMenuFetchResult.Success(menus)
          }
        }
      } catch (e: IOException) {
        return@withContext RemoteMenuFetchResult.NetworkError(
          e.localizedMessage ?: "Gagal terhubung ke server Apps Script."
        )
      } catch (_: Exception) {
        // Continue to next strategy
      }

      // 2. Try Apps Script GET ?action=GET_MENU_STOCKS&spreadsheetId=...
      try {
        val sep = if (cleanUrl.contains("?")) "&" else "?"
        val encodedId = URLEncoder.encode(cleanSheetId, "UTF-8")
        val getUrl = "${cleanUrl}${sep}action=GET_MENU_STOCKS&spreadsheetId=$encodedId"
        val rawGet = getTextRaw(getUrl)
        if (rawGet != null) {
          parseMenusJsonResponse(rawGet)?.let { menus ->
            return@withContext RemoteMenuFetchResult.Success(menus)
          }
        }
      } catch (e: IOException) {
        return@withContext RemoteMenuFetchResult.NetworkError(
          e.localizedMessage ?: "Gagal terhubung ke server Apps Script."
        )
      } catch (_: Exception) {
        // Continue to GViz CSV fallback
      }
    }

    // 3. Fallback: Google Sheets GViz CSV endpoint (works immediately if Sheet has public view access)
    try {
      val encodedSheet = URLEncoder.encode("Stok_Menu", "UTF-8")
      val gvizUrl = "https://docs.google.com/spreadsheets/d/$cleanSheetId/gviz/tq?tqx=out:csv&sheet=$encodedSheet"
      val csv = getTextRaw(gvizUrl)
      if (!csv.isNullOrBlank() && !csv.trimStart().startsWith("<")) {
        parseStokMenuCsv(csv)?.let { menus ->
          return@withContext RemoteMenuFetchResult.Success(menus)
        }
      }
    } catch (e: IOException) {
      return@withContext RemoteMenuFetchResult.NetworkError(
        e.localizedMessage ?: "Gagal mengambil data Google Sheet."
      )
    } catch (_: Exception) {
      // Fall through to NeedsSetup
    }

    RemoteMenuFetchResult.NeedsSetup(
      "Apps Script saat ini hanya mendukung kirim data ke Sheet. Perbarui Code.gs untuk sinkron menu 2-arah antar perangkat."
    )
  }

  fun parseMenusJsonResponse(rawJson: String): List<MenuItem>? {
    val trimmed = rawJson.trimStart()
    if (trimmed.isEmpty() || trimmed.startsWith("<")) return null
    val root = runCatching { mapAdapter.fromJson(trimmed) }.getOrNull() ?: return null
    val ok = (root["ok"] as? Boolean) ?: false
    if (!ok) return null
    val rawList = root["menus"] as? List<*> ?: return null

    val result = mutableListOf<MenuItem>()
    rawList.forEachIndexed { idx, entry ->
      val obj = entry as? Map<*, *> ?: return@forEachIndexed
      val name = obj["name"]?.toString()?.trim().orEmpty()
      if (name.isBlank()) return@forEachIndexed

      val id = obj["id"]?.toString()?.trim()?.takeIf { it.isNotBlank() } ?: "sheet-${idx + 1}"
      val category = obj["category"]?.toString()?.trim()?.takeIf { it.isNotBlank() }
        ?: "Menu Seblak Tambahan"
      val price = parseFlexibleLong(obj["price"]).coerceAtLeast(0L)
      val costPrice = parseFlexibleLong(obj["costPrice"]).coerceAtLeast(0L)
      val stock = parseFlexibleStock(obj["stock"])
      val available = parseFlexibleAvailable(obj["available"], stock)

      result += MenuItem(
        id = id,
        name = name,
        category = category,
        price = price,
        costPrice = costPrice,
        stock = stock,
        available = available,
      )
    }
    return result
  }

  fun parseStokMenuCsv(csv: String): List<MenuItem>? {
    val rows = parseCsvRows(csv)
    if (rows.isEmpty()) return null

    val header = rows.first().map { it.trim().lowercase(Locale.US) }
    val looksLikeStokMenu = header.any { it.contains("id menu") || it == "id" } &&
      header.any { it.contains("nama menu") || it.contains("harga jual") }
    if (!looksLikeStokMenu) return null

    val items = mutableListOf<MenuItem>()
    for (idx in 1 until rows.size) {
      val cols = rows[idx]
      val name = cols.getOrNull(1)?.trim().orEmpty()
      if (name.isBlank()) continue
      val id = cols.getOrNull(0)?.trim()?.takeIf { it.isNotBlank() } ?: "sheet-$idx"
      val category = cols.getOrNull(2)?.trim()?.takeIf { it.isNotBlank() } ?: "Menu Seblak Tambahan"
      val price = CurrencyFormatter.parseSheetLong(cols.getOrNull(3)).coerceAtLeast(0L)
      val costPrice = CurrencyFormatter.parseSheetLong(cols.getOrNull(4)).coerceAtLeast(0L)
      val stock = parseFlexibleStock(cols.getOrNull(5))
      val available = parseFlexibleAvailable(cols.getOrNull(6), stock)
      items += MenuItem(
        id = id,
        name = name,
        category = category,
        price = price,
        costPrice = costPrice,
        stock = stock,
        available = available,
      )
    }
    return items
  }

  private fun parseCsvRows(raw: String): List<List<String>> {
    val clean = raw.removePrefix("\uFEFF")
    val rows = mutableListOf<List<String>>()
    var currentRow = mutableListOf<String>()
    val cell = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < clean.length) {
      val ch = clean[i]
      if (inQuotes) {
        if (ch == '"') {
          if (i + 1 < clean.length && clean[i + 1] == '"') {
            cell.append('"')
            i++
          } else {
            inQuotes = false
          }
        } else {
          cell.append(ch)
        }
      } else {
        when (ch) {
          '"' -> inQuotes = true
          ',' -> {
            currentRow.add(cell.toString())
            cell.clear()
          }
          '\r' -> {
            if (i + 1 < clean.length && clean[i + 1] == '\n') i++
            currentRow.add(cell.toString())
            cell.clear()
            if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
            currentRow = mutableListOf()
          }
          '\n' -> {
            currentRow.add(cell.toString())
            cell.clear()
            if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
            currentRow = mutableListOf()
          }
          else -> cell.append(ch)
        }
      }
      i++
    }
    if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
      currentRow.add(cell.toString())
      if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
    }
    return rows
  }

  private fun parseFlexibleLong(value: Any?): Long =
    when (value) {
      null -> 0L
      is Number -> value.toLong()
      else -> CurrencyFormatter.parseSheetLong(value.toString())
    }

  private fun parseFlexibleStock(value: Any?): Int? =
    when (value) {
      null -> null
      is Number -> value.toInt().coerceAtLeast(0)
      else -> {
        val text = value.toString().trim()
        if (text.isBlank() || text == "∞") null
        else text.toDoubleOrNull()?.toInt()?.coerceAtLeast(0)
      }
    }

  private fun parseFlexibleAvailable(value: Any?, stock: Int?): Boolean {
    if (stock != null && stock <= 0) return false
    return when (value) {
      is Boolean -> value
      is Number -> value.toInt() != 0
      null -> true
      else -> {
        val text = value.toString().trim().lowercase(Locale.US)
        when {
          text in listOf("habis", "false", "0", "tidak", "kosong") -> false
          text in listOf("tersedia", "true", "1", "ya", "ada") -> true
          else -> stock?.let { it > 0 } ?: true
        }
      }
    }
  }

  private fun validateWebAppUrl(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    if (trimmed.isBlank() || trimmed.contains("YOUR_DEPLOYMENT_ID")) {
      throw IllegalStateException("URL Web App Apps Script (/exec) belum diisi.")
    }
    if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) {
      throw IllegalStateException("URL Web App harus diawali https://.")
    }
    return trimmed
  }

  private fun postTextJson(url: String, jsonPayload: String): String {
    val request = Request.Builder()
      .url(url)
      .post(jsonPayload.toRequestBody(TEXT_PLAIN_UTF8))
      .build()

    httpClient.newCall(request).execute().use { response ->
      val body = response.body?.string().orEmpty()
      if (!response.isSuccessful) {
        throw IllegalStateException("HTTP ${response.code} dari Apps Script Web App.")
      }
      if (body.trimStart().startsWith("<")) {
        throw IllegalStateException("Apps Script meminta login atau akses belum diset ke 'Anyone'.")
      }
      return body
    }
  }

  private fun postTextJsonRaw(url: String, jsonPayload: String): String? {
    val request = Request.Builder()
      .url(url)
      .post(jsonPayload.toRequestBody(TEXT_PLAIN_UTF8))
      .build()

    httpClient.newCall(request).execute().use { response ->
      if (!response.isSuccessful) return null
      val body = response.body?.string().orEmpty()
      if (body.trimStart().startsWith("<")) return null
      return body
    }
  }

  private fun getTextRaw(url: String): String? {
    val request = Request.Builder()
      .url(url)
      .get()
      .build()

    httpClient.newCall(request).execute().use { response ->
      if (!response.isSuccessful) return null
      val body = response.body?.string().orEmpty()
      if (body.trimStart().startsWith("<")) return null
      return body
    }
  }

  companion object {
    private val TEXT_PLAIN_UTF8 = "text/plain; charset=utf-8".toMediaType()

    fun defaultOkHttpClient(): OkHttpClient =
      OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    val TWO_WAY_APPS_SCRIPT_CODE_GS = """
      function jsonOut(obj) {
        return ContentService.createTextOutput(JSON.stringify(obj))
          .setMimeType(ContentService.MimeType.JSON);
      }

      function getOrCreateTab(ss, name, headers) {
        var sheet = ss.getSheetByName(name);
        if (!sheet) {
          sheet = ss.insertSheet(name);
          sheet.appendRow(headers);
        } else if (sheet.getLastRow() === 0) {
          sheet.appendRow(headers);
        }
        return sheet;
      }

      function readMenusFromSheet(ss) {
        var sheet = ss.getSheetByName("Stok_Menu");
        if (!sheet || sheet.getLastRow() < 2) return [];
        var values = sheet.getRange(2, 1, sheet.getLastRow() - 1, 8).getValues();
        var menus = [];
        for (var i = 0; i < values.length; i++) {
          var r = values[i];
          var name = String(r[1] || "").trim();
          if (!name) continue;
          var stockRaw = r[5];
          var stock = (stockRaw === "" || stockRaw === null || stockRaw === undefined) ? null : Number(stockRaw);
          var availRaw = String(r[6] || "").trim().toLowerCase();
          var available = (availRaw === "habis" || availRaw === "false" || availRaw === "0" || availRaw === "tidak")
            ? false
            : (stock !== null ? stock > 0 : true);
          menus.push({
            id: String(r[0] || ("sheet-" + (i + 1))).trim(),
            name: name,
            category: String(r[2] || "Menu Seblak Tambahan").trim(),
            price: Number(r[3] || 0),
            costPrice: Number(r[4] || 0),
            stock: (stock !== null && !isNaN(stock)) ? stock : null,
            available: available
          });
        }
        return menus;
      }

      function doGet(e) {
        try {
          var action = (e && e.parameter && e.parameter.action) ? e.parameter.action : "GET_MENU_STOCKS";
          var ssId = (e && e.parameter && e.parameter.spreadsheetId) ? e.parameter.spreadsheetId : "";
          if (!ssId) return jsonOut({ ok: false, error: "spreadsheetId wajib diisi" });
          if (action === "GET_MENU_STOCKS") {
            var ss = SpreadsheetApp.openById(ssId);
            return jsonOut({ ok: true, menus: readMenusFromSheet(ss) });
          }
          return jsonOut({ ok: false, error: "Action GET tidak dikenal" });
        } catch (err) {
          return jsonOut({ ok: false, error: String(err) });
        }
      }

      function doPost(e) {
        var lock = LockService.getScriptLock();
        lock.waitLock(25000);
        try {
          var data = JSON.parse(e.postData.contents || "{}");
          var action = data.action || "";
          var ss = SpreadsheetApp.openById(data.spreadsheetId);

          if (action === "GET_MENU_STOCKS") {
            return jsonOut({ ok: true, menus: readMenusFromSheet(ss) });
          }

          if (action === "SYNC_POS_BATCH") {
            var txHeaders = ["ID Transaksi","Tanggal","Jam","Pelanggan","Meja / Jenis","Level Pedas","Ringkasan Item","Total (Rp)","Metode Bayar","Uang Diterima (Rp)","Kembalian (Rp)","Estimasi Modal (Rp)","Estimasi Laba (Rp)"];
            var txSheet = getOrCreateTab(ss, "Transaksi", txHeaders);
            var existing = {};
            var lastRow = txSheet.getLastRow();
            if (lastRow >= 2) {
              var idCols = txSheet.getRange(2, 1, lastRow - 1, 1).getValues();
              for (var i = 0; i < idCols.length; i++) {
                existing[String(idCols[i][0]).trim()] = true;
              }
            }
            var syncedIds = [];
            var toAppend = [];
            var txs = data.transactions || [];
            for (var j = 0; j < txs.length; j++) {
              var tx = txs[j];
              var txId = String(tx.id || "").trim();
              if (!txId) continue;
              if (!existing[txId]) {
                var cost = 0;
                var items = tx.items || [];
                for (var k = 0; k < items.length; k++) {
                  cost += Number(items[k].costPrice || 0) * Number(items[k].qty || 0);
                }
                toAppend.push([
                  txId, tx.date, tx.time, tx.customer, tx.tableOrType, tx.spice,
                  tx.itemsSummary, Number(tx.total || 0), tx.paymentMethod,
                  Number(tx.cashReceived || 0), Number(tx.change || 0), cost, Number(tx.total || 0) - cost
                ]);
                existing[txId] = true;
              }
              syncedIds.push(txId);
            }
            if (toAppend.length > 0) {
              txSheet.getRange(txSheet.getLastRow() + 1, 1, toAppend.length, txHeaders.length).setValues(toAppend);
            }
            return jsonOut({ ok: true, syncedIds: syncedIds });
          }

          if (action === "SYNC_MENU_STOCKS") {
            var menuHeaders = ["ID Menu","Nama Menu","Kategori","Harga Jual (Rp)","Harga Modal (Rp)","Stok","Tersedia","Terakhir Diperbarui"];
            var menuSheet = getOrCreateTab(ss, "Stok_Menu", menuHeaders);
            var nowStr = Utilities.formatDate(new Date(), Session.getScriptTimeZone() || "Asia/Jakarta", "yyyy-MM-dd HH:mm:ss");
            var rows = [menuHeaders];
            var menus = data.menus || [];
            for (var m = 0; m < menus.length; m++) {
              var item = menus[m];
              rows.push([
                item.id, item.name, item.category, Number(item.price || 0), Number(item.costPrice || 0),
                (item.stock === null || item.stock === undefined) ? "" : Number(item.stock),
                item.available ? "Tersedia" : "Habis", nowStr
              ]);
            }
            if (menuSheet.getLastRow() > 1) {
              menuSheet.getRange(2, 1, menuSheet.getLastRow() - 1, menuHeaders.length).clearContent();
            }
            menuSheet.getRange(1, 1, rows.length, menuHeaders.length).setValues(rows);
            return jsonOut({ ok: true });
          }

          return jsonOut({ ok: false, error: "Action tidak dikenal: " + action });
        } catch (err) {
          return jsonOut({ ok: false, error: String(err) });
        } finally {
          lock.releaseLock();
        }
      }
    """.trimIndent()
  }
}
