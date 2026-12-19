package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.PosRepository
import com.example.model.CartItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PosRepositoryTest {

  @Test
  fun `initial menus seed, checkout deducts stock, and backup restores cleanly`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = PosRepository(context)

    repo.ensureInitialMenus()
    val menus = repo.menusFlow.first()
    assertEquals(35, menus.size)

    // Add a menu with finite stock and verify checkout deducts stock
    repo.addMenu("Kerupuk Seblak Spesial", "Menu Seblak Tambahan", price = 3000L, costPrice = 1500L, stock = 5)
    val added = repo.menusFlow.first().first { it.name == "Kerupuk Seblak Spesial" }

    val tx = repo.recordCheckout(
      cartItems = listOf(
        CartItem(
          id = added.id,
          name = added.name,
          category = added.category,
          price = added.price,
          costPrice = added.costPrice,
          qty = 2,
          note = "kuah nyemek",
        )
      ),
      customer = "Budi",
      tableOrType = "Meja 3",
      spice = "Pedas Mantap",
      paymentMethod = "Tunai",
      cashReceived = 10000L,
    )

    assertEquals(6000L, tx.total)
    assertEquals(4000L, tx.change)
    assertFalse(tx.synced)

    val updatedMenu = repo.menusFlow.first().first { it.id == added.id }
    assertEquals(3, updatedMenu.stock)

    val csv = repo.buildCsvReport()
    assertTrue(csv.contains("Kerupuk Seblak Spesial"))
    assertTrue(csv.contains("Budi"))

    val backup = repo.buildBackupJson()
    assertTrue(backup.contains("Kerupuk Seblak Spesial"))
    val restored = repo.restoreFromBackupJson(backup)
    assertTrue(restored.isSuccess)
  }
}
