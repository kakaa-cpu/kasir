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

  @Test
  fun mieAyamVariants_followPairedTambahanStockAndDeductComponents() {
    val menusWithMie = listOf(
      MenuItem(id = "mie-1", name = "Mi ayam biasa", category = ComboMenuHelper.CATEGORY_MIE_AYAM, price = 10000L),
      MenuItem(id = "mie-2", name = "Mie ayam ceker", category = ComboMenuHelper.CATEGORY_MIE_AYAM, price = 12000L),
      MenuItem(id = "mie-3", name = "Mie ayam bakso", category = ComboMenuHelper.CATEGORY_MIE_AYAM, price = 15000L),
      MenuItem(id = "tmb-17", name = "Mie", category = ComboMenuHelper.CATEGORY_TAMBAHAN, price = 2000L, stock = 4, available = true),
      MenuItem(id = "tmb-31", name = "Ceker", category = ComboMenuHelper.CATEGORY_TAMBAHAN, price = 3000L, stock = 2, available = true),
      MenuItem(id = "tmb-bakso", name = "Bakso", category = ComboMenuHelper.CATEGORY_TAMBAHAN, price = 5000L, stock = 5, available = true),
    )

    val computed = ComboMenuHelper.applyComboStock(menusWithMie).associateBy { it.id }
    assertEquals(4, computed["mie-1"]?.stock) // follows Mie (4)
    assertEquals(2, computed["mie-2"]?.stock) // follows min(Mie=4, Ceker=2) = 2
    assertEquals(4, computed["mie-3"]?.stock) // follows min(Mie=4, Bakso=5) = 4

    val cart = listOf(
      CartItem(id = "mie-1", name = "Mi ayam biasa", category = ComboMenuHelper.CATEGORY_MIE_AYAM, price = 10000L, qty = 2),
      CartItem(id = "mie-2", name = "Mie ayam ceker", category = ComboMenuHelper.CATEGORY_MIE_AYAM, price = 12000L, qty = 1),
      CartItem(id = "mie-3", name = "Mie ayam bakso", category = ComboMenuHelper.CATEGORY_MIE_AYAM, price = 15000L, qty = 1),
    )

    // Total Mie used = 4 (stock = 4) -> valid
    val resolvedList = computed.values.toList()
    assertNull(ComboMenuHelper.validateCartStock(cart, resolvedList))

    // Adding one more Mie ayam bakso exceeds Mie stock
    val issue = ComboMenuHelper.findBlockingStockIssue(computed["mie-3"]!!, targetQty = 2, cart = cart, allMenus = resolvedList)
    assertNotNull(issue)
    assertTrue(issue!!.contains("Mie"))

    val deductions = ComboMenuHelper.computeCheckoutDeductions(cart, resolvedList)
    assertEquals(4, deductions["tmb-17"])
    assertEquals(1, deductions["tmb-31"])
    assertEquals(1, deductions["tmb-bakso"])
    assertNull(deductions["mie-1"])
    assertNull(deductions["mie-2"])
    assertNull(deductions["mie-3"])
  }
}
