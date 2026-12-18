package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.PosTransaction
import com.example.model.TransactionItem
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types

@Entity(tableName = "transactions")
data class TransactionEntity(
  @PrimaryKey val id: String,
  val date: String,
  val time: String,
  val customer: String,
  val tableOrType: String,
  val spice: String,
  val itemsJson: String,
  val itemsSummary: String,
  val total: Long,
  val paymentMethod: String,
  val cashReceived: Long,
  val change: Long,
  val synced: Boolean,
  val createdAtMillis: Long,
) {
  fun toDomain(moshi: Moshi): PosTransaction {
    val type = Types.newParameterizedType(List::class.java, TransactionItem::class.java)
    val adapter = moshi.adapter<List<TransactionItem>>(type)
    val decoded = runCatching { adapter.fromJson(itemsJson) }.getOrNull().orEmpty()
    return PosTransaction(
      id = id,
      date = date,
      time = time,
      customer = customer,
      tableOrType = tableOrType,
      spice = spice,
      items = decoded,
      itemsSummary = itemsSummary,
      total = total,
      paymentMethod = paymentMethod,
      cashReceived = cashReceived,
      change = change,
      synced = synced,
      createdAtMillis = createdAtMillis,
    )
  }

  companion object {
    fun fromDomain(tx: PosTransaction, moshi: Moshi): TransactionEntity {
      val type = Types.newParameterizedType(List::class.java, TransactionItem::class.java)
      val adapter = moshi.adapter<List<TransactionItem>>(type)
      return TransactionEntity(
        id = tx.id,
        date = tx.date,
        time = tx.time,
        customer = tx.customer,
        tableOrType = tx.tableOrType,
        spice = tx.spice,
        itemsJson = adapter.toJson(tx.items),
        itemsSummary = tx.itemsSummary,
        total = tx.total,
        paymentMethod = tx.paymentMethod,
        cashReceived = tx.cashReceived,
        change = tx.change,
        synced = tx.synced,
        createdAtMillis = tx.createdAtMillis,
      )
    }
  }
}
