package com.example.data

import com.example.model.MenuItem

object InitialMenus {
  val baseComboComponents: List<MenuItem> = listOf(
    MenuItem(id = "tmb-sayap", name = "Sayap", category = "Menu Seblak Tambahan", price = 6000L),
    MenuItem(id = "tmb-paha", name = "Paha", category = "Menu Seblak Tambahan", price = 6000L),
    MenuItem(id = "tmb-tulang", name = "Tulang", category = "Menu Seblak Tambahan", price = 5000L),
    MenuItem(id = "tmb-cilok", name = "Cilok", category = "Menu Seblak Tambahan", price = 4000L),
    MenuItem(id = "tmb-bakso", name = "Bakso", category = "Menu Seblak Tambahan", price = 5000L),
  )

  val defaults: List<MenuItem> = listOf(
    MenuItem(id = "eko-1", name = "Sayap + Cilok", category = "Menu Seblak Ekonomis", price = 10000L),
    MenuItem(id = "eko-2", name = "Paha + Cilok", category = "Menu Seblak Ekonomis", price = 10000L),
    MenuItem(id = "eko-3", name = "Tulang + Cilok", category = "Menu Seblak Ekonomis", price = 8000L),
    MenuItem(id = "eko-4", name = "Ceker + Cilok", category = "Menu Seblak Ekonomis", price = 7000L),
    MenuItem(id = "eko-5", name = "Bakso", category = "Menu Seblak Ekonomis", price = 8000L),
    MenuItem(id = "rem-1", name = "Paha + Bakso + Cilok", category = "Menu Seblak Mantap", price = 17000L),
    MenuItem(id = "rem-2", name = "Sayap + Bakso + Cilok", category = "Menu Seblak Mantap", price = 17000L),
    MenuItem(id = "rem-3", name = "Sayap + Bakso + Tulang + Cilok", category = "Menu Seblak Mantap", price = 22000L),
    MenuItem(id = "rem-4", name = "Paha + Bakso + Tulang + Cilok", category = "Menu Seblak Mantap", price = 22000L),
    MenuItem(id = "tmb-1", name = "Krupuk Mawar Merah Putih Kuning", category = "Menu Seblak Tambahan", price = 2000L),
    MenuItem(id = "tmb-2", name = "Krupuk Bintang", category = "Menu Seblak Tambahan", price = 2000L),
    MenuItem(id = "tmb-4", name = "Cikuwa", category = "Menu Seblak Tambahan", price = 2000L),
    MenuItem(id = "tmb-5", name = "Dampling Keju", category = "Menu Seblak Tambahan", price = 2500L),
    MenuItem(id = "tmb-14", name = "Sosis", category = "Menu Seblak Tambahan", price = 2000L),
    MenuItem(id = "tmb-15", name = "Krupuk Lidah", category = "Menu Seblak Tambahan", price = 2000L),
    MenuItem(id = "tmb-17", name = "Mie", category = "Menu Seblak Tambahan", price = 2000L),
    MenuItem(id = "tmb-19", name = "Telur Puyuh", category = "Menu Seblak Tambahan", price = 3000L),
    MenuItem(id = "tmb-22", name = "Jamur Enoki", category = "Menu Seblak Tambahan", price = 3000L),
    MenuItem(id = "tmb-26", name = "Makroni", category = "Menu Seblak Tambahan", price = 2000L),
    MenuItem(id = "tmb-29", name = "Sawi", category = "Menu Seblak Tambahan", price = 2000L),
    MenuItem(id = "tmb-31", name = "Ceker", category = "Menu Seblak Tambahan", price = 3000L),
    MenuItem(id = "mie-1", name = "Mi ayam biasa", category = "Mie Ayam", price = 10000L),
    MenuItem(id = "mie-2", name = "Mie ayam ceker", category = "Mie Ayam", price = 12000L),
    MenuItem(id = "mie-3", name = "Mie ayam bakso", category = "Mie Ayam", price = 15000L),
    MenuItem(id = "min-1", name = "Tea Jus", category = "Menu Minuman", price = 2000L),
    MenuItem(id = "min-2", name = "Marimas", category = "Menu Minuman", price = 2000L),
    MenuItem(id = "min-3", name = "Nutrisari", category = "Menu Minuman", price = 3000L),
    MenuItem(id = "min-4", name = "Pop Ice", category = "Menu Minuman", price = 3000L),
    MenuItem(id = "min-5", name = "Kopi Hitam Kapal Api", category = "Menu Minuman", price = 4000L),
    MenuItem(id = "min-6", name = "Good Day", category = "Menu Minuman", price = 4000L),
  ) + baseComboComponents

  val defaultCategories: List<String> = listOf(
    "Menu Seblak Ekonomis",
    "Menu Seblak Mantap",
    "Menu Seblak Tambahan",
    "Mie Ayam",
    "Menu Minuman",
  )
}
