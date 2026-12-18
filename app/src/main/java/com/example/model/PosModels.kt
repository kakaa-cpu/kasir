package com.example.model

import com.squareup.moshi.JsonClass

enum class SpiceLevel(val label: String, val shortLabel: String) {
  TIDAK_PEDAS("Tidak Pedas", "0 - Tidak Pedas"),
  SEDANG("Pedas Sedang", "1 - Sedang"),
  MANTAP("Pedas Mantap", "2 - Mantap"),
  SUPER_DOWER("Super Dower", "3 - Super Dower"),
}

enum class PaymentMethod(val label: String) {
  TUNAI("Tunai"),
  QRIS("QRIS"),
}

@JsonClass(generateAdapter = true)
data class MenuItem(
  val id: String,
  val name: String,
  val category: String,
  val price: Long,
  val costPrice: Long = 0L,
  val stock: Int? = null,
  val available: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class CartItem(
  val id: String,
  val name: String,
  val category: String,
  val price: Long,
  val costPrice: Long = 0L,
  val qty: Int,
  val note: String = "",
)

@JsonClass(generateAdapter = true)
data class TransactionItem(
  val id: String,
  val name: String,
  val category: String,
  val price: Long,
  val costPrice: Long = 0L,
  val qty: Int,
  val note: String = "",
)

@JsonClass(generateAdapter = true)
data class PosTransaction(
  val id: String,
  val date: String,
  val time: String,
  val customer: String,
  val tableOrType: String,
  val spice: String,
  val items: List<TransactionItem>,
  val itemsSummary: String,
  val total: Long,
  val paymentMethod: String,
  val cashReceived: Long,
  val change: Long,
  val synced: Boolean = false,
  val createdAtMillis: Long = System.currentTimeMillis(),
) {
  val totalCost: Long
    get() = items.sumOf { it.costPrice * it.qty }
}

sealed interface SyncStatus {
  data class Synced(val lastSyncedAt: Long?) : SyncStatus
  data class Syncing(val pendingCount: Int) : SyncStatus
  data class Pending(val pendingCount: Int) : SyncStatus
  data class Offline(val pendingCount: Int) : SyncStatus
  data class NeedsAuth(val pendingCount: Int) : SyncStatus
  data class Error(val message: String, val pendingCount: Int) : SyncStatus
}

@JsonClass(generateAdapter = true)
data class PosBackupPayload(
  val app: String = "Seblak Rok Pendek POS",
  val version: Int = 2,
  val exportedAt: String,
  val menus: List<MenuItem>,
  val transactions: List<PosTransaction>,
  val offlineQueue: List<PosTransaction> = emptyList(),
  val stockSyncQueue: List<StockSyncSnapshot> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class StockSyncSnapshot(
  val menus: List<MenuItem>
)
