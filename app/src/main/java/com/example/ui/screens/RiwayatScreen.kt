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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import com.example.model.PosTransaction
import com.example.ui.HistoryFilter
import com.example.ui.PosUiState
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.ChiliDark
import com.example.ui.theme.ChiliPrimary
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.OnAmberContainer
import com.example.ui.theme.OnEmeraldContainer
import com.example.ui.theme.QrisBlue
import com.example.ui.theme.QrisContainer
import com.example.util.CurrencyFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RiwayatScreen(
  state: PosUiState,
  onFilterChange: (HistoryFilter) -> Unit,
  onOpenReceipt: (PosTransaction) -> Unit,
  onDeleteSyncedTransaction: (String) -> Unit,
  onExportCsv: () -> Unit,
  onSyncNow: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val todayDate = remember {
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
  }
  val todayTxs = remember(state.transactions, todayDate) {
    state.transactions.filter { it.date == todayDate }
  }
  val shownTxs = remember(state.transactions, todayTxs, state.historyFilter) {
    if (state.historyFilter == HistoryFilter.TODAY) todayTxs else state.transactions
  }

  val todayOmzet = remember(todayTxs) { todayTxs.sumOf { it.total } }
  val todayCash = remember(todayTxs) { todayTxs.filter { it.paymentMethod == "Tunai" }.sumOf { it.total } }
  val todayQris = remember(todayTxs) { todayTxs.filter { it.paymentMethod == "QRIS" }.sumOf { it.total } }
  val todayCost = remember(todayTxs) { todayTxs.sumOf { it.totalCost } }
  val todayProfit = todayOmzet - todayCost
  val lowStockCount = remember(state.menus) {
    state.menus.count { it.stock != null && it.stock <= 5 }
  }

  var pendingDeleteTx by remember { mutableStateOf<PosTransaction?>(null) }

  pendingDeleteTx?.let { tx ->
    AlertDialog(
      onDismissRequest = { pendingDeleteTx = null },
      title = { Text("Hapus Riwayat Lokal?") },
      text = {
        Text("Hapus transaksi ${tx.id} dari daftar lokal aplikasi? Data yang sudah tercatat di Google Sheets tidak ikut terhapus.")
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteSyncedTransaction(tx.id)
            pendingDeleteTx = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text("Hapus")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteTx = null }) {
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
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          StatCard(
            label = "Omzet Hari Ini",
            value = CurrencyFormatter.formatRp(todayOmzet),
            valueColor = ChiliDark,
            modifier = Modifier.weight(1f),
          )
          StatCard(
            label = "Transaksi Hari Ini",
            value = todayTxs.size.toString(),
            valueColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          StatCard(
            label = "Tunai Hari Ini",
            value = CurrencyFormatter.formatRp(todayCash),
            valueColor = EmeraldSuccess,
            modifier = Modifier.weight(1f),
          )
          StatCard(
            label = "QRIS Hari Ini",
            value = CurrencyFormatter.formatRp(todayQris),
            valueColor = QrisBlue,
            modifier = Modifier.weight(1f),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          StatCard(
            label = "Estimasi Laba Kotor",
            value = CurrencyFormatter.formatRp(todayProfit),
            valueColor = EmeraldSuccess,
            modifier = Modifier.weight(1f),
          )
          StatCard(
            label = "Perkiraan Modal Terjual",
            value = CurrencyFormatter.formatRp(todayCost),
            valueColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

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
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "Ringkasan Penjualan",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
          )
          Text(
            text = "Total ${state.transactions.size} transaksi tersimpan • $lowStockCount menu dengan stok ≤ 5 • Laba dihitung dari harga modal menu.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    item {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Daftar Transaksi & Status Sheet",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FilterChip(
              selected = state.historyFilter == HistoryFilter.TODAY,
              onClick = { onFilterChange(HistoryFilter.TODAY) },
              label = { Text("Hari Ini") },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = ChiliPrimary,
                selectedLabelColor = Color.White,
              ),
            )
            FilterChip(
              selected = state.historyFilter == HistoryFilter.ALL,
              onClick = { onFilterChange(HistoryFilter.ALL) },
              label = { Text("Semua") },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = ChiliPrimary,
                selectedLabelColor = Color.White,
              ),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = onExportCsv,
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("export_csv_button"),
            ) {
              Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Ekspor CSV")
            }
            Button(
              onClick = onSyncNow,
              colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
              modifier = Modifier
                .weight(1.2f)
                .heightIn(min = 48.dp)
                .testTag("flush_queue_button"),
            ) {
              Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Sinkronkan")
            }
          }
        }
      }
    }

    if (shownTxs.isEmpty()) {
      item {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.ReceiptLong,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(32.dp),
            )
            Text(
              text = "Belum ada transaksi pada periode ini",
              style = MaterialTheme.typography.titleSmall,
            )
            Text(
              text = "Transaksi dari tab Kasir akan langsung tampil di sini dan tersinkron ke Google Sheets.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(shownTxs, key = { it.id }) { tx ->
        TransactionHistoryCard(
          tx = tx,
          onOpenReceipt = { onOpenReceipt(tx) },
          onRequestDelete = { pendingDeleteTx = tx },
        )
      }
    }
  }
}

@Composable
private fun StatCard(
  label: String,
  value: String,
  valueColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shadowElevation = 1.dp,
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
        color = valueColor,
      )
    }
  }
}

@Composable
private fun TransactionHistoryCard(
  tx: PosTransaction,
  onOpenReceipt: () -> Unit,
  onRequestDelete: () -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shadowElevation = 1.dp,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("history_card_${tx.id}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = tx.id,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.ExtraBold,
          modifier = Modifier.weight(1f),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          val isQris = tx.paymentMethod.equals("QRIS", ignoreCase = true)
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (isQris) QrisContainer else EmeraldContainer,
          ) {
            Text(
              text = tx.paymentMethod,
              style = MaterialTheme.typography.labelSmall,
              color = if (isQris) QrisBlue else OnEmeraldContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }

          Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (tx.synced) EmeraldContainer else AmberContainer,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = if (tx.synced) Icons.Filled.CloudDone else Icons.Filled.Schedule,
                contentDescription = null,
                tint = if (tx.synced) OnEmeraldContainer else OnAmberContainer,
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = if (tx.synced) "Synced Sheet" else "Antre Sync",
                style = MaterialTheme.typography.labelSmall,
                color = if (tx.synced) OnEmeraldContainer else OnAmberContainer,
              )
            }
          }
        }
      }

      Text(
        text = "${tx.date} ${tx.time} • ${tx.customer} (${tx.tableOrType}) • ${tx.spice}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = tx.itemsSummary,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface,
      )

      HorizontalDivider(color = MaterialTheme.colorScheme.outline)

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = CurrencyFormatter.formatRp(tx.total),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.ExtraBold,
          color = ChiliDark,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = onOpenReceipt,
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Struk")
          }
          if (tx.synced) {
            OutlinedButton(
              onClick = onRequestDelete,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus riwayat ${tx.id}", modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Hapus")
            }
          }
        }
      }
    }
  }
}
