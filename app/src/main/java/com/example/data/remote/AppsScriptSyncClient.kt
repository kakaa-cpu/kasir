package com.example.data.remote

import com.example.model.MenuItem
import com.example.model.PosTransaction
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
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

class AppsScriptSyncClient(
  private val moshi: Moshi,
  private val httpClient: OkHttpClient = defaultOkHttpClient(),
) {

  private val batchReqAdapter = moshi.adapter(SyncPosBatchRequest::class.java)
  private val stockReqAdapter = moshi.adapter(SyncMenuStocksRequest::class.java).serializeNulls()
  private val batchRespAdapter = moshi.adapter(AppsScriptBatchResponse::class.java)
  private val stockRespAdapter = moshi.adapter(AppsScriptStockResponse::class.java)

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
  }
}
