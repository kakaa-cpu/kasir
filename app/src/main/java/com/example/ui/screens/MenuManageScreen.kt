package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.InitialMenus
import com.example.data.local.SheetSyncMode
import com.example.model.MenuItem
import com.example.ui.PosUiState
import com.example.ui.theme.ChiliDark
import com.example.ui.theme.ChiliPrimary
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.OnEmeraldContainer
import com.example.util.ComboMenuHelper
import com.example.util.CurrencyFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuManageScreen(
  state: PosUiState,
  onManageFilterChange: (String) -> Unit,
  onAddNewMenu: (name: String, category: String, price: String, cost: String, stock: String) -> Unit,
  onUpdateMenuDetails: (id: String, price: String, cost: String, stock: String, available: Boolean) -> Unit,
  onToggleAvailable: (String) -> Unit,
  onDeleteMenu: (String) -> Unit,
  onOpenSheetConfig: () -> Unit,
  onSyncNow: () -> Unit,
  onBackupJson: () -> Unit,
  onRestoreJson: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var newName by remember { mutableStateOf("") }
  var newCategory by remember { mutableStateOf(InitialMenus.defaultCategories.first()) }
  var newPrice by remember { mutableStateOf("") }
  var newCost by remember { mutableStateOf("") }
  var newStock by remember { mutableStateOf("") }
  var newCategoryExpanded by remember { mutableStateOf(false) }

  var filterExpanded by remember { mutableStateOf(false) }
  var editingMenu by remember { mutableStateOf<MenuItem?>(null) }
  var deletingMenu by remember { mutableStateOf<MenuItem?>(null) }

  val categories = remember(state.menus) {
    (InitialMenus.defaultCategories + state.menus.map { it.category }).distinct()
  }

  val displayedMenus = remember(state.menus, state.manageCategoryFilter) {
    if (state.manageCategoryFilter == "ALL") state.menus
    else state.menus.filter { it.category == state.manageCategoryFilter }
  }

  editingMenu?.let { menu ->
    EditMenuValuesDialog(
      menu = menu,
      allMenus = state.menus,
      onSave = { price, cost, stock, available ->
        onUpdateMenuDetails(menu.id, price, cost, stock, available)
        editingMenu = null
      },
      onDismiss = { editingMenu = null },
    )
  }

  deletingMenu?.let { menu ->
    AlertDialog(
      onDismissRequest = { deletingMenu = null },
      title = { Text("Hapus Menu?") },
      text = {
        Text("Hapus menu \"${menu.name}\"? Menu akan dihapus dari POS dan tab Stok_Menu di Google Sheets saat sinkronisasi berhasil.")
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteMenu(menu.id)
            deletingMenu = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text("Hapus")
        }
      },
      dismissButton = {
        TextButton(onClick = { deletingMenu = null }) {
          Text("Batal")
        }
      },
    )
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Google Sheets Direct API Card
    item {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val isAppsScript = (state.settings?.syncMode ?: SheetSyncMode.APPS_SCRIPT) == SheetSyncMode.APPS_SCRIPT
          Text(
            text = if (isAppsScript) "Koneksi Google Sheet (Real-Time)" else "Koneksi Google Sheets API (OAuth)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
          )
          Text(
            text = buildString {
              if (isAppsScript) {
                append("Mode: Apps Script Web App (Langsung Aktif)")
                if (state.menuPullNeedsSetup) {
                  append("\nSync menu antar HP: Perlu update Code.gs (buka Atur Sheet)")
                } else {
                  append("\nSync menu & stok antar HP: Aktif otomatis")
                }
              } else {
                append("Akun: ${state.settings?.connectedEmail ?: "Belum dihubungkan"}")
              }
              append("\nSheet ID: ${state.settings?.spreadsheetId.orEmpty()}")
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (isAppsScript && state.menuPullNeedsSetup) ChiliDark else MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = onOpenSheetConfig,
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("open_sheet_config_button"),
            ) {
              Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Atur Sheet")
            }
            Button(
              onClick = onSyncNow,
              colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
            ) {
              Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Sinkronkan")
            }
          }
        }
      }
    }

    // Backup & Restore Card
    item {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "Backup & Pemulihan Data",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = onBackupJson,
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("backup_json_button"),
            ) {
              Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Backup JSON")
            }
            OutlinedButton(
              onClick = onRestoreJson,
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("restore_json_button"),
            ) {
              Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Pulihkan")
            }
          }
          Text(
            text = "Backup berisi menu, harga modal, stok, dan riwayat transaksi.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // Add New Menu Form
    item {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Tambah Menu / Topping Baru",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
          )

          OutlinedTextField(
            value = newName,
            onValueChange = { newName = it },
            label = { Text("Nama Menu / Topping") },
            placeholder = { Text("Contoh: Kerupuk Rafael") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("new_menu_name_input"),
          )

          ExposedDropdownMenuBox(
            expanded = newCategoryExpanded,
            onExpandedChange = { newCategoryExpanded = it },
          ) {
            OutlinedTextField(
              value = newCategory,
              onValueChange = {},
              readOnly = true,
              label = { Text("Kategori") },
              trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = newCategoryExpanded) },
              modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
            )
            ExposedDropdownMenu(
              expanded = newCategoryExpanded,
              onDismissRequest = { newCategoryExpanded = false },
            ) {
              categories.forEach { cat ->
                DropdownMenuItem(
                  text = { Text(cat) },
                  onClick = {
                    newCategory = cat
                    newCategoryExpanded = false
                  },
                )
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = newPrice,
              onValueChange = { newPrice = it.filter { ch -> ch.isDigit() } },
              label = { Text("Harga Jual (Rp)") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier
                .weight(1f)
                .testTag("new_menu_price_input"),
            )
            OutlinedTextField(
              value = newCost,
              onValueChange = { newCost = it.filter { ch -> ch.isDigit() } },
              label = { Text("Modal (Rp)") },
              placeholder = { Text("0") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = newStock,
              onValueChange = { newStock = it.filter { ch -> ch.isDigit() } },
              label = { Text("Stok") },
              placeholder = { Text("∞") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.weight(0.8f),
            )
          }

          Button(
            onClick = {
              onAddNewMenu(newName, newCategory, newPrice, newCost, newStock)
              if (newName.isNotBlank() && newPrice.isNotBlank()) {
                newName = ""
                newPrice = ""
                newCost = ""
                newStock = ""
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = ChiliPrimary),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("save_new_menu_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Simpan Menu", fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    // Menu List Filter Header
    item {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "Daftar Menu & Harga (${displayedMenus.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
          )
          ExposedDropdownMenuBox(
            expanded = filterExpanded,
            onExpandedChange = { filterExpanded = it },
          ) {
            OutlinedTextField(
              value = if (state.manageCategoryFilter == "ALL") "Semua Kategori" else state.manageCategoryFilter,
              onValueChange = {},
              readOnly = true,
              label = { Text("Filter Kategori") },
              trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = filterExpanded) },
              modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
            )
            ExposedDropdownMenu(
              expanded = filterExpanded,
              onDismissRequest = { filterExpanded = false },
            ) {
              DropdownMenuItem(
                text = { Text("Semua Kategori") },
                onClick = {
                  onManageFilterChange("ALL")
                  filterExpanded = false
                },
              )
              categories.forEach { cat ->
                DropdownMenuItem(
                  text = { Text(cat) },
                  onClick = {
                    onManageFilterChange(cat)
                    filterExpanded = false
                  },
                )
              }
            }
          }
        }
      }
    }

    items(displayedMenus, key = { it.id }) { menu ->
      ManageMenuRow(
        menu = menu,
        allMenus = state.menus,
        onEditClick = { editingMenu = menu },
        onToggleAvailable = { onToggleAvailable(menu.id) },
        onDeleteClick = { deletingMenu = menu },
      )
    }
  }
}

@Composable
private fun ManageMenuRow(
  menu: MenuItem,
  allMenus: List<MenuItem>,
  onEditClick: () -> Unit,
  onToggleAvailable: () -> Unit,
  onDeleteClick: () -> Unit,
) {
  val componentsSummary = remember(menu, allMenus) {
    ComboMenuHelper.formatComponentsSummary(menu, allMenus)
  }

  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = menu.name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = menu.category,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (componentsSummary != null) {
            Text(
              text = "Gabungan: $componentsSummary",
              style = MaterialTheme.typography.labelSmall,
              color = ChiliDark,
            )
          }
        }

        IconButton(onClick = onEditClick) {
          Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = "Ubah harga dan stok ${menu.name}",
            tint = ChiliPrimary,
          )
        }
        IconButton(onClick = onDeleteClick) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = "Hapus ${menu.name}",
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          onClick = onEditClick,
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp),
        ) {
          Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text("Jual", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(CurrencyFormatter.formatRp(menu.price), style = MaterialTheme.typography.labelLarge, color = ChiliDark)
          }
        }
        Surface(
          onClick = onEditClick,
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp),
        ) {
          Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text("Modal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(CurrencyFormatter.formatRp(menu.costPrice), style = MaterialTheme.typography.labelLarge)
          }
        }
        Surface(
          onClick = onEditClick,
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier
            .weight(0.75f)
            .heightIn(min = 48.dp),
        ) {
          Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text("Stok", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(menu.stock?.toString() ?: "∞", style = MaterialTheme.typography.labelLarge)
          }
        }

        Surface(
          onClick = onToggleAvailable,
          shape = RoundedCornerShape(8.dp),
          color = if (menu.available) EmeraldContainer else MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(
            text = if (menu.available) "Tersedia" else "Habis",
            style = MaterialTheme.typography.labelMedium,
            color = if (menu.available) OnEmeraldContainer else ChiliDark,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun EditMenuValuesDialog(
  menu: MenuItem,
  allMenus: List<MenuItem>,
  onSave: (price: String, cost: String, stock: String, available: Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val componentsSummary = remember(menu, allMenus) {
    ComboMenuHelper.formatComponentsSummary(menu, allMenus)
  }
  val isDerivedCombo = componentsSummary != null

  var price by remember(menu.id) { mutableStateOf(menu.price.toString()) }
  var cost by remember(menu.id) { mutableStateOf(menu.costPrice.toString()) }
  var stock by remember(menu.id) { mutableStateOf(menu.stock?.toString() ?: "") }
  var available by remember(menu.id) { mutableStateOf(menu.available) }
  var priceError by remember(menu.id) { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Ubah ${menu.name}") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (componentsSummary != null) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = "Stok otomatis mengikuti yang paling sedikit",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              Text(
                text = "Komponen Menu Tambahan: $componentsSummary",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
          }
        }
        OutlinedTextField(
          value = price,
          onValueChange = {
            price = it.filter { ch -> ch.isDigit() }
            priceError = false
          },
          label = { Text("Harga Jual (Rp)") },
          isError = priceError,
          supportingText = if (priceError) {
            { Text("Harga jual wajib diisi (minimal 0).") }
          } else null,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("edit_menu_price_input"),
        )
        OutlinedTextField(
          value = cost,
          onValueChange = { cost = it.filter { ch -> ch.isDigit() } },
          label = { Text("Harga Modal (Rp)") },
          placeholder = { Text("0") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("edit_menu_cost_input"),
        )
        OutlinedTextField(
          value = stock,
          onValueChange = { raw ->
            val filtered = raw.filter { ch -> ch.isDigit() }
            stock = filtered
            val parsed = filtered.toIntOrNull()
            available = if (parsed != null) parsed > 0 else true
          },
          enabled = !isDerivedCombo,
          label = {
            Text(
              if (isDerivedCombo) "Stok (otomatis dari Menu Tambahan)"
              else "Stok (kosongkan = tak terbatas)"
            )
          },
          placeholder = { Text("∞") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("edit_menu_stock_input"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (available) "Status: Tersedia" else "Status: Habis",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = if (isDerivedCombo) {
                "Diatur lewat stok komponen di Menu Seblak Tambahan"
              } else {
                "Nonaktifkan jika menu sedang kosong"
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = available,
            enabled = !isDerivedCombo,
            onCheckedChange = { available = it },
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (price.isBlank() || price.toLongOrNull() == null) {
            priceError = true
          } else {
            onSave(price, cost, stock, available)
          }
        },
        modifier = Modifier.testTag("save_edit_menu_button"),
      ) {
        Text("Simpan")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Batal")
      }
    },
  )
}
