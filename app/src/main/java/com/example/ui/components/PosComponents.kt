package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.PosSettings
import com.example.data.local.SheetSyncMode
import com.example.model.CartItem
import com.example.model.PaymentMethod
import com.example.model.PosTransaction
import com.example.model.SpiceLevel
import com.example.model.SyncStatus
import com.example.ui.PosUiState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ChiliDark
import com.example.ui.theme.ChiliDeep
import com.example.ui.theme.ChiliPrimary
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OnEmeraldContainer
import com.example.ui.theme.TangerineAccent
import com.example.util.CurrencyFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PosTopHeader(
  syncStatus: SyncStatus,
  onSyncPillClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val headerBrush = Brush.linearGradient(
    colors = listOf(ChiliDeep, ChiliDark, TangerineAccent),
  )

  Box(
    modifier = modifier
      .fillMaxWidth()
      .background(headerBrush)
      .statusBarsPadding()
      .padding(horizontal = 14.dp, vertical = 10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Color.White.copy(alpha = 0.2f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
          modifier = Modifier.size(40.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Filled.Whatshot,
              contentDescription = null,
              tint = Color(0xFFFDE047),
              modifier = Modifier.size(22.dp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.brand_title),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = stringResource(R.string.brand_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.9f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(modifier = Modifier.width(8.dp))

      SyncStatusPill(
        syncStatus = syncStatus,
        onClick = onSyncPillClick,
      )
    }
  }
}

@Composable
fun SyncStatusPill(
  syncStatus: SyncStatus,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val (icon, label, tint) = when (syncStatus) {
    is SyncStatus.Synced -> Triple(Icons.Filled.CloudDone, "Sheet Real-Time", Color(0xFF86EFAC))
    is SyncStatus.Syncing -> Triple(Icons.Filled.CloudSync, "Sync (${syncStatus.pendingCount})", Color(0xFFFDE047))
    is SyncStatus.Pending -> Triple(Icons.Filled.CloudUpload, "Antre (${syncStatus.pendingCount})", Color(0xFFFDE047))
    is SyncStatus.Offline -> Triple(
      Icons.Filled.CloudOff,
      if (syncStatus.pendingCount > 0) "Offline (${syncStatus.pendingCount})" else "Offline",
      Color(0xFFFDBA74),
    )
    is SyncStatus.NeedsAuth -> Triple(Icons.Filled.Key, "Hubungkan Sheet", Color(0xFFFDE047))
    is SyncStatus.Error -> Triple(Icons.Filled.SyncProblem, "Periksa Sheet", Color(0xFFFCA5A5))
  }

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(999.dp),
    color = Color.Black.copy(alpha = 0.28f),
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
    modifier = modifier
      .minimumInteractiveComponentSize()
      .testTag("sync_status_pill"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = "Status Google Sheets: $label",
        tint = tint,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun OwnerBannerCard(
  expanded: Boolean,
  onToggleExpand: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bannerBrush = Brush.linearGradient(
    colors = listOf(Color(0xFF991B1B), ChiliPrimary, TangerineAccent),
  )

  Surface(
    shape = MaterialTheme.shapes.large,
    shadowElevation = 3.dp,
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
    modifier = modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.large)
      .background(bannerBrush),
    color = Color.Transparent,
  ) {
    Column(
      modifier = Modifier
        .background(bannerBrush)
        .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.owner_tita),
          contentDescription = stringResource(R.string.owner_photo_desc),
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(width = 56.dp, height = 68.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(2.dp, Color(0xFFFDE047), RoundedCornerShape(12.dp)),
        )

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.owner_banner_heading),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
          )
          AnimatedVisibility(visible = expanded) {
            Text(
              text = stringResource(R.string.owner_banner_quote),
              style = MaterialTheme.typography.bodySmall,
              color = Color.White.copy(alpha = 0.92f),
              modifier = Modifier.padding(top = 4.dp),
            )
          }
        }

        IconButton(
          onClick = onToggleExpand,
          modifier = Modifier.testTag("toggle_owner_banner_button"),
        ) {
          Icon(
            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = if (expanded) "Ringkas banner" else "Tampilkan kutipan banner",
            tint = Color.White,
          )
        }
      }
    }
  }
}

@Composable
fun MobileCartFloatingBar(
  count: Int,
  total: Long,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val barBrush = Brush.horizontalGradient(listOf(ChiliDark, ChiliPrimary))
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    shadowElevation = 8.dp,
    color = Color.Transparent,
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .background(barBrush)
      .testTag("mobile_cart_bar"),
  ) {
    Row(
      modifier = Modifier
        .background(barBrush)
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = Color.White,
        ) {
          Text(
            text = "$count item",
            style = MaterialTheme.typography.labelMedium,
            color = ChiliDark,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
        Text(
          text = CurrencyFormatter.formatRp(total),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.ExtraBold,
          color = Color.White,
        )
      }

      Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.22f),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "Lihat Pesanan",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
          )
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}

@Composable
fun CartPanelContent(
  state: PosUiState,
  onUpdateCustomer: (String) -> Unit,
  onUpdateTable: (String) -> Unit,
  onSelectSpice: (SpiceLevel) -> Unit,
  onChangeQty: (String, Int) -> Unit,
  onUpdateItemNote: (String, String) -> Unit,
  onSelectPayment: (PaymentMethod) -> Unit,
  onUpdateCashInput: (String) -> Unit,
  onSetExactCash: () -> Unit,
  onAddQuickCash: (Long) -> Unit,
  onClearCart: () -> Unit,
  onCheckout: () -> Unit,
  onClose: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    // Cart Header
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.ShoppingCart,
          contentDescription = null,
          tint = ChiliPrimary,
        )
        Text(
          text = "Pesanan",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.ExtraBold,
        )
        Surface(
          shape = CircleShape,
          color = ChiliPrimary,
        ) {
          Text(
            text = state.cartCount.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
          )
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        if (state.cart.isNotEmpty()) {
          TextButton(
            onClick = onClearCart,
            modifier = Modifier.testTag("clear_cart_button"),
          ) {
            Text("Hapus", color = MaterialTheme.colorScheme.error)
          }
        }
        if (onClose != null) {
          IconButton(
            onClick = onClose,
            modifier = Modifier.testTag("close_cart_sheet_button"),
          ) {
            Icon(Icons.Filled.Close, contentDescription = "Tutup keranjang")
          }
        }
      }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

    // Scrollable Cart Metadata + Items
    LazyColumn(
      modifier = Modifier
        .weight(1f, fill = false)
        .fillMaxWidth(),
      contentPadding = PaddingValues(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      item {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceVariant,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedTextField(
                value = state.customerName,
                onValueChange = onUpdateCustomer,
                label = { Text("Pelanggan") },
                placeholder = { Text("Umum") },
                singleLine = true,
                modifier = Modifier
                  .weight(1f)
                  .testTag("customer_name_input"),
              )
              OutlinedTextField(
                value = state.tableOrType,
                onValueChange = onUpdateTable,
                label = { Text("Meja / Jenis") },
                placeholder = { Text("Bungkus") },
                singleLine = true,
                modifier = Modifier
                  .weight(1f)
                  .testTag("table_type_input"),
              )
            }

            Text(
              text = "Level Pedas",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
              modifier = Modifier.horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              SpiceLevel.entries.forEach { spice ->
                val selected = spice == state.selectedSpice
                FilterChip(
                  selected = selected,
                  onClick = { onSelectSpice(spice) },
                  label = { Text(spice.shortLabel) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ChiliPrimary,
                    selectedLabelColor = Color.White,
                  ),
                )
              }
            }
          }
        }
      }

      if (state.cart.isEmpty()) {
        item {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.ShoppingCart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp),
              )
              Text(
                text = "Keranjang masih kosong",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Pilih menu seblak, topping, atau minuman untuk memulai pesanan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      } else {
        items(state.cart, key = { it.id }) { item ->
          CartItemRow(
            item = item,
            onDecrement = { onChangeQty(item.id, -1) },
            onIncrement = { onChangeQty(item.id, 1) },
            onRemove = { onChangeQty(item.id, -999) },
            onNoteChange = { onUpdateItemNote(item.id, it) },
          )
        }
      }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

    // Footer: Total + Payment + Checkout
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface)
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Total Bayar",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = CurrencyFormatter.formatRp(state.cartTotal),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.ExtraBold,
          color = ChiliDark,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        PaymentMethod.entries.forEach { method ->
          val active = state.paymentMethod == method
          OutlinedButton(
            onClick = { onSelectPayment(method) },
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(
              width = if (active) 1.5.dp else 1.dp,
              color = if (active) ChiliPrimary else MaterialTheme.colorScheme.outline,
            ),
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
              contentColor = if (active) ChiliDark else MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("payment_${method.name.lowercase()}_button"),
          ) {
            Icon(
              imageVector = if (method == PaymentMethod.TUNAI) Icons.Filled.Payments else Icons.Filled.QrCode2,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(method.label, fontWeight = FontWeight.Bold)
          }
        }
      }

      AnimatedVisibility(visible = state.paymentMethod == PaymentMethod.TUNAI) {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = Color(0xFFFFFBEB),
          border = BorderStroke(1.dp, Color(0xFFFDE68A)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = state.cashInput,
              onValueChange = onUpdateCashInput,
              label = { Text("Uang diterima") },
              prefix = { Text("Rp ") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("cash_received_input"),
            )

            Row(
              modifier = Modifier.horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Surface(
                onClick = onSetExactCash,
                shape = RoundedCornerShape(8.dp),
                color = Color.White,
                border = BorderStroke(1.dp, AmberGold),
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Text(
                  text = "Uang Pas",
                  style = MaterialTheme.typography.labelMedium,
                  color = Color(0xFF92400E),
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
              }
              listOf(5000L to "+5rb", 10000L to "+10rb", 20000L to "+20rb", 50000L to "+50rb").forEach { (amt, lbl) ->
                Surface(
                  onClick = { onAddQuickCash(amt) },
                  shape = RoundedCornerShape(8.dp),
                  color = Color.White,
                  border = BorderStroke(1.dp, Color(0xFFFCD34D)),
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Text(
                    text = lbl,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF92400E),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Kembalian:",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF78350F),
              )
              val diff = state.changeAmount
              val isEnough = state.cashInput.isBlank() && state.cartTotal == 0L ||
                (state.cashReceived != null && diff >= 0L)
              val changeText = when {
                state.cartTotal > 0L && state.cashInput.isBlank() -> "Masukkan uang diterima"
                diff < 0L -> "Kurang ${CurrencyFormatter.formatRp(-diff)}"
                else -> CurrencyFormatter.formatRp(diff)
              }
              Text(
                text = changeText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (isEnough) EmeraldSuccess else ChiliPrimary,
              )
            }
          }
        }
      }

      Button(
        onClick = onCheckout,
        enabled = state.canCheckout,
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
          containerColor = ChiliPrimary,
          contentColor = Color.White,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 50.dp)
          .testTag("checkout_button"),
      ) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Bayar & Cetak Struk",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.ExtraBold,
        )
      }
    }
  }
}

@Composable
private fun CartItemRow(
  item: CartItem,
  onDecrement: () -> Unit,
  onIncrement: () -> Unit,
  onRemove: () -> Unit,
  onNoteChange: (String) -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = item.name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "${CurrencyFormatter.formatRp(item.price)} × ${item.qty} = ${CurrencyFormatter.formatRp(item.price * item.qty)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = onDecrement) {
            Icon(Icons.Filled.Remove, contentDescription = "Kurangi ${item.name}")
          }
          Text(
            text = item.qty.toString(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 4.dp),
          )
          IconButton(onClick = onIncrement) {
            Icon(
              Icons.Filled.Add,
              contentDescription = "Tambah ${item.name}",
              tint = ChiliPrimary,
            )
          }
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        OutlinedTextField(
          value = item.note,
          onValueChange = onNoteChange,
          placeholder = { Text("Catatan (misal: kuah nyemek)") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onRemove) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = "Hapus ${item.name} dari pesanan",
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }
    }
  }
}

@Composable
fun ReceiptDialog(
  tx: PosTransaction,
  isOnline: Boolean,
  onPrint: () -> Unit,
  onShare: () -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surface,
      shadowElevation = 10.dp,
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp)
        .heightIn(max = 640.dp),
    ) {
      Column(
        modifier = Modifier
          .padding(16.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Surface(
          shape = MaterialTheme.shapes.small,
          color = Color.White,
          border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "SEBLAK ROK PÉNDÉK",
              fontFamily = JetBrainsMono,
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
              color = Color(0xFF0F172A),
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
            Text(
              text = "Hj. Tita Agustina Ilham\n${tx.date} ${tx.time}\nNo: ${tx.id}",
              fontFamily = JetBrainsMono,
              fontSize = 12.sp,
              color = Color(0xFF334155),
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
            HorizontalDivider(color = Color(0xFF94A3B8))
            Text(
              text = "Pelanggan: ${tx.customer} (${tx.tableOrType})\nLevel Pedas: ${tx.spice}",
              fontFamily = JetBrainsMono,
              fontSize = 12.sp,
              color = Color(0xFF0F172A),
            )
            HorizontalDivider(color = Color(0xFF94A3B8))
            tx.items.forEach { item ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "${item.name} x${item.qty}",
                  fontFamily = JetBrainsMono,
                  fontSize = 12.sp,
                  color = Color(0xFF0F172A),
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = CurrencyFormatter.formatRp(item.price * item.qty),
                  fontFamily = JetBrainsMono,
                  fontSize = 12.sp,
                  color = Color(0xFF0F172A),
                )
              }
              if (item.note.isNotBlank()) {
                Text(
                  text = "  * ${item.note}",
                  fontFamily = JetBrainsMono,
                  fontSize = 11.sp,
                  color = Color(0xFF475569),
                )
              }
            }
            HorizontalDivider(color = Color(0xFF94A3B8))
            ReceiptLine("TOTAL", CurrencyFormatter.formatRp(tx.total), bold = true)
            ReceiptLine("Bayar (${tx.paymentMethod})", CurrencyFormatter.formatRp(tx.cashReceived))
            ReceiptLine("Kembalian", CurrencyFormatter.formatRp(tx.change))
            HorizontalDivider(color = Color(0xFF94A3B8))
            Text(
              text = if (isOnline) {
                "Terima kasih sudah jajan!\nSync Google Sheets Otomatis"
              } else {
                "Terima kasih sudah jajan!\nTersimpan Offline (Auto-Sync)"
              },
              fontFamily = JetBrainsMono,
              fontSize = 11.5.sp,
              color = Color(0xFF334155),
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = onPrint,
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("print_receipt_button"),
          ) {
            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Cetak")
          }
          OutlinedButton(
            onClick = onShare,
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("share_receipt_button"),
          ) {
            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Bagikan")
          }
        }

        Button(
          onClick = onDismiss,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("close_receipt_button"),
        ) {
          Text("Tutup")
        }
      }
    }
  }
}

@Composable
private fun ReceiptLine(label: String, value: String, bold: Boolean = false) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      fontFamily = JetBrainsMono,
      fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
      fontSize = 12.5.sp,
      color = Color(0xFF0F172A),
    )
    Text(
      text = value,
      fontFamily = JetBrainsMono,
      fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
      fontSize = 12.5.sp,
      color = Color(0xFF0F172A),
    )
  }
}

@Composable
fun GoogleSheetsConfigDialog(
  settings: PosSettings?,
  spreadsheetTitle: String?,
  syncStatus: SyncStatus,
  menuPullNeedsSetup: Boolean,
  onSelectSyncMode: (SheetSyncMode) -> Unit,
  onSaveAppsScriptConfig: (webAppUrl: String, spreadsheetId: String) -> Unit,
  onSaveAndSyncAppsScript: (webAppUrl: String, spreadsheetId: String) -> Unit,
  onCopyTwoWayAppsScript: () -> Unit,
  onSaveSpreadsheetId: (String) -> Unit,
  onConnectAccount: () -> Unit,
  onSyncNow: () -> Unit,
  onPullMenus: () -> Unit,
  onDisconnect: () -> Unit,
  onDismiss: () -> Unit,
) {
  val activeMode = settings?.syncMode ?: SheetSyncMode.APPS_SCRIPT
  var webAppUrlInput by remember(settings?.webAppUrl) {
    mutableStateOf(settings?.webAppUrl.orEmpty())
  }
  var sheetIdInput by remember(settings?.spreadsheetId) {
    mutableStateOf(settings?.spreadsheetId.orEmpty())
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surface,
      shadowElevation = 10.dp,
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
    ) {
      Column(
        modifier = Modifier
          .padding(18.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Koneksi Google Sheet",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
          )
          IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Tutup pengaturan Sheet")
          }
        }

        // Mode switcher: Apps Script (HTML default, no login required) vs Sheets API OAuth
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = activeMode == SheetSyncMode.APPS_SCRIPT,
            onClick = { onSelectSyncMode(SheetSyncMode.APPS_SCRIPT) },
            label = { Text("Apps Script (Langsung)") },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = ChiliPrimary,
              selectedLabelColor = Color.White,
            ),
            modifier = Modifier.weight(1f),
          )
          FilterChip(
            selected = activeMode == SheetSyncMode.SHEETS_API,
            onClick = { onSelectSyncMode(SheetSyncMode.SHEETS_API) },
            label = { Text("Sheets API (OAuth)") },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = ChiliPrimary,
              selectedLabelColor = Color.White,
            ),
            modifier = Modifier.weight(1f),
          )
        }

        Surface(
          shape = MaterialTheme.shapes.medium,
          color = EmeraldContainer.copy(alpha = 0.65f),
          border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.35f)),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (activeMode == SheetSyncMode.APPS_SCRIPT) {
              Text(
                text = "Mode Apps Script Web App (Sesuai HTML)",
                style = MaterialTheme.typography.labelMedium,
                color = OnEmeraldContainer,
              )
              Text(
                text = "Langsung Aktif Tanpa Login Google",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = OnEmeraldContainer,
              )
            } else {
              Text(
                text = "Akun Google Terhubung:",
                style = MaterialTheme.typography.labelMedium,
                color = OnEmeraldContainer,
              )
              Text(
                text = settings?.connectedEmail ?: "Belum terhubung (silakan klik Hubungkan Akun)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = OnEmeraldContainer,
              )
              if (!spreadsheetTitle.isNullOrBlank()) {
                Text(
                  text = "Spreadsheet: $spreadsheetTitle",
                  style = MaterialTheme.typography.bodySmall,
                  color = OnEmeraldContainer,
                )
              }
            }
            settings?.lastSyncedAt?.let { ts ->
              val fmt = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault())
              Text(
                text = "Sync terakhir: ${fmt.format(Date(ts))}",
                style = MaterialTheme.typography.bodySmall,
                color = OnEmeraldContainer,
              )
            }
            val errorMessage = (syncStatus as? SyncStatus.Error)?.message ?: settings?.lastSyncError
            if (!errorMessage.isNullOrBlank()) {
              Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(top = 6.dp),
              ) {
                Text(
                  text = errorMessage,
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.padding(10.dp),
                )
              }
            }
          }
        }

        if (activeMode == SheetSyncMode.APPS_SCRIPT) {
          OutlinedTextField(
            value = webAppUrlInput,
            onValueChange = { webAppUrlInput = it },
            label = { Text("URL Web App Apps Script (/exec)") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("webapp_url_input"),
          )
        }

        OutlinedTextField(
          value = sheetIdInput,
          onValueChange = { sheetIdInput = it },
          label = { Text("Spreadsheet ID atau URL Google Sheet") },
          supportingText = {
            Text(
              if (activeMode == SheetSyncMode.APPS_SCRIPT) {
                "Mengirim transaksi & stok menu ke Apps Script Web App persis seperti versi HTML."
              } else {
                "Otomatis memakai tab \"Transaksi\" & \"Stok_Menu\" langsung via Google Sheets API v4."
              }
            )
          },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("spreadsheet_id_input"),
        )

        if (activeMode == SheetSyncMode.APPS_SCRIPT) {
          if (menuPullNeedsSetup) {
            Surface(
              shape = MaterialTheme.shapes.small,
              color = Color(0xFFFFFBEB),
              border = BorderStroke(1.dp, AmberGold),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = "Agar harga/menu & stok otomatis turun ke semua HP, perbarui kode Apps Script (Code.gs) di Google Sheet Anda dengan kode 2-arah (mendukung GET_MENU_STOCKS) lalu Deploy ulang (Access: Anyone).",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color(0xFF78350F),
                )
                OutlinedButton(
                  onClick = onCopyTwoWayAppsScript,
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("copy_two_way_apps_script_button"),
                ) {
                  Text("Salin Kode Apps Script 2-Arah", fontWeight = FontWeight.SemiBold)
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = { onSaveAppsScriptConfig(webAppUrlInput, sheetIdInput) },
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("save_apps_script_config_button"),
            ) {
              Text("Simpan")
            }
            Button(
              onClick = { onSaveAndSyncAppsScript(webAppUrlInput, sheetIdInput) },
              colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
              modifier = Modifier
                .weight(1.3f)
                .heightIn(min = 48.dp)
                .testTag("sync_now_button"),
            ) {
              Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Sinkronkan")
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = onPullMenus,
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("pull_menus_button"),
            ) {
              Text("Tarik Menu dari Sheet")
            }
            if (!menuPullNeedsSetup) {
              TextButton(
                onClick = onCopyTwoWayAppsScript,
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("copy_two_way_apps_script_button"),
              ) {
                Text("Salin Code.gs")
              }
            }
          }
        } else {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = { onSaveSpreadsheetId(sheetIdInput) },
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
            ) {
              Text("Simpan ID")
            }
            Button(
              onClick = onConnectAccount,
              modifier = Modifier
                .weight(1.3f)
                .heightIn(min = 48.dp)
                .testTag("connect_google_sheets_button"),
            ) {
              Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(if (settings?.connectedEmail == null) "Hubungkan Akun" else "Ganti / Izin Ulang")
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = onSyncNow,
              colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("sync_now_button"),
            ) {
              Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Sinkronkan")
            }
            OutlinedButton(
              onClick = onPullMenus,
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("pull_menus_button"),
            ) {
              Text("Tarik Menu")
            }
          }

          if (settings?.connectedEmail != null) {
            TextButton(
              onClick = onDisconnect,
              modifier = Modifier.align(Alignment.End),
            ) {
              Text("Putuskan Akun Google", color = MaterialTheme.colorScheme.error)
            }
          }
        }
      }
    }
  }
}
