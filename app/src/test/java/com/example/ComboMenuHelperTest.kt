package com.example

import com.example.model.CartItem
import com.example.model.MenuItem
import com.example.util.ComboMenuHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComboMenuHelperTest {

  private fun baseMenus(): List<MenuItem> = listOf(
    MenuItem(id = "eko-1", name = "Sayap + Cilok", category = ComboMenuHelper.CATEGORY_EKONOMIS, price = 10000L),
    MenuItem(id = "eko-5", name = "Bakso", category = ComboMenuHelper.CATEGORY_EKONOMIS, price = 8000L),
    MenuItem(id = "rem-2", name = "Sayap + Bakso + Cilok", category = ComboMenuHelper.CATEGORY_MANTAP, price = 17000L),
    MenuItem(id = "tmb-sayap", name = "Sayap", category = ComboMenuHelper.CATEGORY_TAMBAHAN, price = 6000L, stock = 3, available = true),
    MenuItem(id = "tmb-cilok", name = "Cilok", category = ComboMenuHelper.CATEGORY_TAMBAHAN, price = 4000L, stock = 8, available = true),
    MenuItem(id = "tmb-bakso", name = "Bakso", category = ComboMenuHelper.CATEGORY_TAMBAHAN, price = 5000L, stock = null, available = true),
  )

  @Test
  fun applyComboStock_usesMinimumFiniteComponentStock() {
    val result = ComboMenuHelper.applyComboStock(baseMenus()).associateBy { it.id }

    assertEquals(3, result["eko-1"]?.stock)
    assertTrue(result["eko-1"]?.available == true)

    assertNull(result["eko-5"]?.stock)
    assertTrue(result["eko-5"]?.available == true)

    assertEquals(3, result["rem-2"]?.stock)
    assertTrue(result["rem-2"]?.available == true)
  }

  @Test
  fun applyComboStock_marksComboUnavailableWhenAnyComponentUnavailableOrZero() {
    val menus = baseMenus().map {
      if (it.id == "tmb-cilok") it.copy(stock = 0, available = false) else it
    }
    val result = ComboMenuHelper.applyComboStock(menus).associateBy { it.id }

    assertEquals(0, result["eko-1"]?.stock)
    assertFalse(result["eko-1"]?.available == true)
    assertEquals(0, result["rem-2"]?.stock)
    assertFalse(result["rem-2"]?.available == true)
    assertNull(result["eko-5"]?.stock)
    assertTrue(result["eko-5"]?.available == true)
  }

  @Test
  fun sharedIngredientCartValidation_blocksOversellingAcrossCombos() {
    val menus = ComboMenuHelper.applyComboStock(baseMenus())
    val cart = listOf(
      CartItem(id = "eko-1", name = "Sayap + Cilok", category = ComboMenuHelper.CATEGORY_EKONOMIS, price = 10000L, qty = 2),
      CartItem(id = "rem-2", name = "Sayap + Bakso + Cilok", category = ComboMenuHelper.CATEGORY_MANTAP, price = 17000L, qty = 1),
    )

    // Total Sayap needed = 3, available = 3 -> valid
    assertNull(ComboMenuHelper.validateCartStock(cart, menus))

    // Trying to increase rem-2 to 2 needs 4 Sayap -> blocked
    val rem2 = menus.first { it.id == "rem-2" }
    val issue = ComboMenuHelper.findBlockingStockIssue(rem2, targetQty = 2, cart = cart, allMenus = menus)
    assertNotNull(issue)
    assertTrue(issue!!.contains("Sayap"))
  }

  @Test
  fun checkoutDeductions_deductFromUnderlyingTambahanComponentsOnly() {
    val menus = ComboMenuHelper.applyComboStock(baseMenus())
    val cart = listOf(
      CartItem(id = "eko-1", name = "Sayap + Cilok", category = ComboMenuHelper.CATEGORY_EKONOMIS, price = 10000L, qty = 2),
      CartItem(id = "rem-2", name = "Sayap + Bakso + Cilok", category = ComboMenuHelper.CATEGORY_MANTAP, price = 17000L, qty = 1),
      CartItem(id = "tmb-cilok", name = "Cilok", category = ComboMenuHelper.CATEGORY_TAMBAHAN, price = 4000L, qty = 1),
    )

    val deductions = ComboMenuHelper.computeCheckoutDeductions(cart, menus)
    assertEquals(3, deductions["tmb-sayap"])
    assertEquals(4, deductions["tmb-cilok"])
    assertNull(deductions["tmb-bakso"]) // unlimited stock
    assertNull(deductions["eko-1"]) // derived combo, not deducted directly
    assertNull(deductions["rem-2"]) // derived combo, not deducted directly
  }
}
