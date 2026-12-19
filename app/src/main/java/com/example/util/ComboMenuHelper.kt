package com.example.util

import com.example.model.CartItem
import com.example.model.MenuItem
import java.util.Locale

data class ComboRequirement(
  val component: MenuItem,
  val qtyPerCombo: Int,
)

object ComboMenuHelper {
  const val CATEGORY_EKONOMIS = "Menu Seblak Ekonomis"
  const val CATEGORY_MANTAP = "Menu Seblak Mantap"
  const val CATEGORY_MIE_AYAM = "Mie Ayam"
  const val CATEGORY_TAMBAHAN = "Menu Seblak Tambahan"

  fun isComboCategory(category: String): Boolean {
    val norm = normalizeName(category)
    return norm == normalizeName(CATEGORY_EKONOMIS) ||
      norm == normalizeName(CATEGORY_MANTAP) ||
      norm == normalizeName(CATEGORY_MIE_AYAM)
  }

  fun isMieAyamCategory(category: String): Boolean =
    normalizeName(category) == normalizeName(CATEGORY_MIE_AYAM)

  fun isTambahanCategory(category: String): Boolean =
    normalizeName(category) == normalizeName(CATEGORY_TAMBAHAN)

  fun normalizeName(raw: String): String =
    raw.trim()
      .lowercase(Locale.ROOT)
      .replace(Regex("\\s+"), " ")

  /**
   * Resolves the required items from "Menu Seblak Tambahan" for combo items in:
   * - "Menu Seblak Ekonomis" & "Menu Seblak Mantap": split by "+" and match each part.
   * - "Mie Ayam": base "Mie" component (matching "mie" or "mi") plus any paired toppings
   *   from "Menu Seblak Tambahan" mentioned in the variant name (e.g. Ceker, Bakso).
   */
  fun resolveComponents(menu: MenuItem, allMenus: List<MenuItem>): List<ComboRequirement> {
    if (!isComboCategory(menu.category)) return emptyList()

    val tambahanItems = allMenus.filter { it.id != menu.id && isTambahanCategory(it.category) }
    val tambahanByName = tambahanItems.associateBy { normalizeName(it.name) }

    val counts = LinkedHashMap<String, Pair<MenuItem, Int>>()
    fun addComponent(item: MenuItem) {
      val existing = counts[item.id]
      counts[item.id] = if (existing == null) item to 1 else item to (existing.second + 1)
    }

    if (isMieAyamCategory(menu.category)) {
      val normName = normalizeName(menu.name)
      val mieItem = tambahanByName["mie"]
      val mieAyamPrefix = Regex("^(?:mie|mi)\\s+ayam\\b")
      val hasMieAyamPrefix = mieAyamPrefix.containsMatchIn(normName)

      // Base noodle component for all Mie Ayam variants
      if (mieItem != null && (hasMieAyamPrefix || Regex("\\b(?:mie|mi)\\b").containsMatchIn(normName))) {
        addComponent(mieItem)
      }

      // Remove the "mie ayam" / "mi ayam" prefix before scanning for toppings to avoid false matches
      val remainder = if (hasMieAyamPrefix) {
        normName.replaceFirst(mieAyamPrefix, "").trim()
      } else {
        normName
      }

      if (remainder.isNotEmpty()) {
        val candidates = tambahanItems
          .filter { mieItem == null || it.id != mieItem.id }
          .map { it to normalizeName(it.name) }
          .filter { (_, name) -> name.isNotEmpty() }
          .sortedByDescending { (_, name) -> name.length }

        var remainingText = " $remainder "
        candidates.forEach { (item, compName) ->
          val pattern = Regex("(?<![a-z0-9])${Regex.escape(compName)}(?![a-z0-9])")
          val matches = pattern.findAll(remainingText).count()
          if (matches > 0) {
            repeat(matches) { addComponent(item) }
            remainingText = pattern.replace(remainingText, " ")
          }
        }
      }
      return counts.values.map { (item, qty) -> ComboRequirement(item, qty) }
    }

    val parts = menu.name
      .split("+")
      .map { normalizeName(it) }
      .filter { it.isNotEmpty() }
    if (parts.isEmpty()) return emptyList()

    parts.forEach { part ->
      val matched = tambahanByName[part] ?: return@forEach
      addComponent(matched)
    }
    return counts.values.map { (item, qty) -> ComboRequirement(item, qty) }
  }

  /**
   * Recomputes stock and availability for every combo item that matches at least one
   * item in "Menu Seblak Tambahan". Combo stock equals the minimum obtainable portions
   * across all matched components (floor(component.stock / qtyPerCombo)).
   */
  fun applyComboStock(menus: List<MenuItem>): List<MenuItem> =
    menus.map { menu ->
      val requirements = resolveComponents(menu, menus)
      if (requirements.isEmpty()) {
        menu
      } else {
        val anyUnavailable = requirements.any { req ->
          !req.component.available || (req.component.stock != null && req.component.stock < req.qtyPerCombo)
        }
        val finiteMaxPortions = requirements.mapNotNull { req ->
          req.component.stock?.let { (it / req.qtyPerCombo).coerceAtLeast(0) }
        }
        val derivedStock = finiteMaxPortions.minOrNull()
        val derivedAvailable = !anyUnavailable && (derivedStock == null || derivedStock > 0)
        val effectiveStock = if (derivedStock != null) derivedStock else if (anyUnavailable) 0 else null
        menu.copy(stock = effectiveStock, available = derivedAvailable)
      }
    }

  /**
   * Calculates how many units of each underlying stock-tracked MenuItem
   * (either standalone or referenced as a combo component) are currently consumed by the cart.
   */
  fun computeCartUsage(
    cart: List<CartItem>,
    allMenus: List<MenuItem>,
    excludeCartItemId: String? = null,
  ): Map<String, Int> {
    val byId = allMenus.associateBy { it.id }
    val usage = LinkedHashMap<String, Int>()
    cart.forEach { cartItem ->
      if (cartItem.id == excludeCartItemId || cartItem.qty <= 0) return@forEach
      val menu = byId[cartItem.id] ?: return@forEach
      val requirements = resolveComponents(menu, allMenus)
      if (requirements.isNotEmpty()) {
        requirements.forEach { req ->
          usage[req.component.id] = (usage[req.component.id] ?: 0) + (req.qtyPerCombo * cartItem.qty)
        }
      } else {
        usage[menu.id] = (usage[menu.id] ?: 0) + cartItem.qty
      }
    }
    return usage
  }

  /**
   * Returns a human-readable Indonesian error message if setting [menu] to [targetQty]
   * would exceed stock of the menu itself or any of its "Menu Seblak Tambahan" components.
   */
  fun findBlockingStockIssue(
    menu: MenuItem,
    targetQty: Int,
    cart: List<CartItem>,
    allMenus: List<MenuItem>,
  ): String? {
    if (targetQty <= 0) return null
    val requirements = resolveComponents(menu, allMenus)
    val usageExcludingTarget = computeCartUsage(cart, allMenus, excludeCartItemId = menu.id)

    if (requirements.isNotEmpty()) {
      for (req in requirements) {
        val comp = req.component
        if (!comp.available) return "Stok ${comp.name} sedang habis."
        val stock = comp.stock ?: continue
        val alreadyUsed = usageExcludingTarget[comp.id] ?: 0
        val neededTotal = alreadyUsed + (req.qtyPerCombo * targetQty)
        if (neededTotal > stock) {
          val remainingForThis = ((stock - alreadyUsed) / req.qtyPerCombo).coerceAtLeast(0)
          return if (remainingForThis <= 0) {
            "Stok ${comp.name} sudah habis / terpakai di keranjang."
          } else {
            "Stok ${comp.name} hanya tersisa ${(stock - alreadyUsed).coerceAtLeast(0)} (maks $remainingForThis porsi)."
          }
        }
      }
      return null
    }

    if (!menu.available) return "${menu.name} sedang habis."
    val stock = menu.stock ?: return null
    val alreadyUsed = usageExcludingTarget[menu.id] ?: 0
    val neededTotal = alreadyUsed + targetQty
    if (neededTotal > stock) {
      val remaining = (stock - alreadyUsed).coerceAtLeast(0)
      return "Stok ${menu.name} tersisa $remaining."
    }
    return null
  }

  /**
   * Validates the entire cart together so shared ingredients across multiple combos
   * and standalone toppings cannot be oversold.
   */
  fun validateCartStock(cart: List<CartItem>, allMenus: List<MenuItem>): String? {
    if (cart.isEmpty()) return null
    val byId = allMenus.associateBy { it.id }
    val totalUsage = computeCartUsage(cart, allMenus)

    for (cartItem in cart) {
      val menu = byId[cartItem.id] ?: return "Menu ${cartItem.name} tidak tersedia."
      val requirements = resolveComponents(menu, allMenus)
      if (requirements.isNotEmpty()) {
        for (req in requirements) {
          val comp = req.component
          if (!comp.available) return "Stok ${comp.name} sedang habis."
          val stock = comp.stock ?: continue
          val needed = totalUsage[comp.id] ?: 0
          if (needed > stock) return "Stok ${comp.name} tidak mencukupi (butuh $needed, sisa $stock)."
        }
      } else {
        if (!menu.available) return "Menu ${menu.name} sedang habis."
        val stock = menu.stock ?: continue
        val needed = totalUsage[menu.id] ?: 0
        if (needed > stock) return "Stok ${menu.name} tidak mencukupi (butuh $needed, sisa $stock)."
      }
    }
    return null
  }

  /**
   * Returns per-menu stock deductions to apply on checkout.
   * Combo items deduct from their matched "Menu Seblak Tambahan" components instead of themselves.
   */
  fun computeCheckoutDeductions(
    cart: List<CartItem>,
    allMenus: List<MenuItem>,
  ): Map<String, Int> {
    val byId = allMenus.associateBy { it.id }
    val deductions = LinkedHashMap<String, Int>()
    cart.forEach { cartItem ->
      if (cartItem.qty <= 0) return@forEach
      val menu = byId[cartItem.id] ?: return@forEach
      val requirements = resolveComponents(menu, allMenus)
      if (requirements.isNotEmpty()) {
        requirements.forEach { req ->
          if (req.component.stock != null) {
            deductions[req.component.id] =
              (deductions[req.component.id] ?: 0) + (req.qtyPerCombo * cartItem.qty)
          }
        }
      } else if (menu.stock != null) {
        deductions[menu.id] = (deductions[menu.id] ?: 0) + cartItem.qty
      }
    }
    return deductions
  }

  fun formatComponentsSummary(menu: MenuItem, allMenus: List<MenuItem>): String? {
    val requirements = resolveComponents(menu, allMenus)
    if (requirements.isEmpty()) return null
    return requirements.joinToString(", ") { req ->
      val stockLabel = if (!req.component.available) "Habis" else (req.component.stock?.toString() ?: "∞")
      val qtyPrefix = if (req.qtyPerCombo > 1) "${req.qtyPerCombo}× " else ""
      "$qtyPrefix${req.component.name} ($stockLabel)"
    }
  }
}
