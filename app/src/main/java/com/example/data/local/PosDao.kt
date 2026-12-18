package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PosDao {
  @Query("SELECT * FROM menus ORDER BY sortOrder ASC, name ASC")
  fun observeMenus(): Flow<List<MenuEntity>>

  @Query("SELECT * FROM menus ORDER BY sortOrder ASC, name ASC")
  suspend fun getAllMenusOnce(): List<MenuEntity>

  @Query("SELECT COUNT(*) FROM menus")
  suspend fun getMenuCount(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMenu(menu: MenuEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMenus(menus: List<MenuEntity>)

  @Query("UPDATE menus SET price = :price, costPrice = :costPrice, stock = :stock, available = :available WHERE id = :id")
  suspend fun updateMenuDetails(
    id: String,
    price: Long,
    costPrice: Long,
    stock: Int?,
    available: Boolean,
  )

  @Query("DELETE FROM menus WHERE id = :id")
  suspend fun deleteMenuById(id: String)

  @Query("DELETE FROM menus")
  suspend fun clearMenus()

  @Transaction
  suspend fun replaceAllMenus(menus: List<MenuEntity>) {
    clearMenus()
    upsertMenus(menus)
  }

  @Query("SELECT * FROM transactions ORDER BY createdAtMillis DESC")
  fun observeTransactions(): Flow<List<TransactionEntity>>

  @Query("SELECT * FROM transactions ORDER BY createdAtMillis DESC")
  suspend fun getAllTransactionsOnce(): List<TransactionEntity>

  @Query("SELECT * FROM transactions WHERE synced = 0 ORDER BY createdAtMillis ASC")
  suspend fun getUnsyncedTransactions(): List<TransactionEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTransaction(tx: TransactionEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTransactions(txs: List<TransactionEntity>)

  @Query("UPDATE transactions SET synced = 1 WHERE id IN (:ids)")
  suspend fun markTransactionsSynced(ids: List<String>)

  @Query("DELETE FROM transactions WHERE id = :id AND synced = 1")
  suspend fun deleteSyncedTransactionById(id: String)

  @Query("DELETE FROM transactions")
  suspend fun clearTransactions()

  @Transaction
  suspend fun replaceAllTransactions(txs: List<TransactionEntity>) {
    clearTransactions()
    insertTransactions(txs)
  }
}
