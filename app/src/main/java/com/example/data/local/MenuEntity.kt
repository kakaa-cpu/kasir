package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.MenuItem

@Entity(tableName = "menus")
data class MenuEntity(
  @PrimaryKey val id: String,
  val name: String,
  val category: String,
  val price: Long,
  val costPrice: Long = 0L,
  val stock: Int? = null,
  val available: Boolean = true,
  val sortOrder: Int = 0,
) {
  fun toDomain(): MenuItem =
    MenuItem(
      id = id,
      name = name,
      category = category,
      price = price,
      costPrice = costPrice,
      stock = stock,
      available = available,
    )

  companion object {
    fun fromDomain(item: MenuItem, sortOrder: Int = 0): MenuEntity =
      MenuEntity(
        id = item.id,
        name = item.name,
        category = item.category,
        price = item.price,
        costPrice = item.costPrice,
        stock = item.stock,
        available = item.available,
        sortOrder = sortOrder,
      )
  }
}
