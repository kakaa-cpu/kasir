package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MenuItem
import com.example.model.PaymentMethod
import com.example.model.SpiceLevel
import com.example.ui.PosUiState
import com.example.ui.components.CartPanelContent
import com.example.ui.components.MobileCartFloatingBar
import com.example.ui.components.OwnerBannerCard
import com.example.ui.theme.ChiliDark
import com.example.ui.theme.ChiliPrimary
import com.example.util.CurrencyFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KasirScreen(
  state: PosUiState,
  onToggleBanner: () -> Unit,
  onSearchChange: (String) -> Unit,
  onSelectCategory: (String) -> Unit,
  onAddToCart: (MenuItem) -> Unit,
  onChangeCartQty: (String, Int) -> Unit,
  onUpdateCartItemNote: (String, String) -> Unit,
  onUpdateCustomer: (String) -> Unit,
  onUpdateTable: (String) -> Unit,
  onSelectSpice: (SpiceLevel) -> Unit,
  onSelectPayment: (PaymentMethod) -> Unit,
  onUpdateCashInput: (String) -> Unit,
  onSetExactCash: () -> Unit,
  onAddQuickCash: (Long) -> Unit,
  onClearCart: () -> Unit,
  onCheckout: () -> Unit,
  onToggleCartSheet: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val categories = remember(state.menus) {
    listOf("Semua") + state.menus.map { it.category }.distinct()
  }

  val filteredMenus = remember(state.menus, state.selectedCategory, state.searchQuery) {
    val q = state.searchQuery.trim().lowercase()
    state.menus.filter { m ->
      (state.selectedCategory == "Semua" || m.category == state.selectedCategory) &&
        (q.isEmpty() || m.name.lowercase().contains(q) || m.category.lowercase().contains(q))
    }
  }

  val cartQtyMap = remember(state.cart) {
    state.cart.associate { it.id to it.qty }
  }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val isExpanded = maxWidth >= 840.dp

    if (isExpanded) {
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        CatalogPane(
          state = state,
          categories = categories,
          filteredMenus = filteredMenus,
          cartQtyMap = cartQtyMap,
          bottomExtraPadding = 16.dp,
          onToggleBanner = onToggleBanner,
          onSearchChange = onSearchChange,
          onSelectCategory = onSelectCategory,
          onAddToCart = onAddToCart,
          onChangeCartQty = onChangeCartQty,
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
        )

        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          shadowElevation = 4.dp,
          modifier = Modifier
            .width(390.dp)
            .fillMaxHeight(),
        ) {
          CartPanelContent(
            state = state,
            onUpdateCustomer = onUpdateCustomer,
            onUpdateTable = onUpdateTable,
            onSelectSpice = onSelectSpice,
            onChangeQty = onChangeCartQty,
            onUpdateItemNote = onUpdateCartItemNote,
            onSelectPayment = onSelectPayment,
            onUpdateCashInput = onUpdateCashInput,
            onSetExactCash = onSetExactCash,
            onAddQuickCash = onAddQuickCash,
            onClearCart = onClearCart,
            onCheckout = onCheckout,
          )
        }
      }
    } else {
      Box(modifier = Modifier.fillMaxSize()) {
        CatalogPane(
          state = state,
          categories = categories,
          filteredMenus = filteredMenus,
          cartQtyMap = cartQtyMap,
          bottomExtraPadding = if (state.cartCount > 0) 86.dp else 16.dp,
          onToggleBanner = onToggleBanner,
          onSearchChange = onSearchChange,
          onSelectCategory = onSelectCategory,
          onAddToCart = onAddToCart,
          onChangeCartQty = onChangeCartQty,
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        )

        if (state.cartCount > 0) {
          MobileCartFloatingBar(
            count = state.cartCount,
            total = state.cartTotal,
            onClick = { onToggleCartSheet(true) },
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .padding(horizontal = 12.dp, vertical = 10.dp),
          )
        }
      }

      if (state.showCartSheet) {
        BackHandler { onToggleCartSheet(false) }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
          onDismissRequest = { onToggleCartSheet(false) },
          sheetState = sheetState,
          containerColor = MaterialTheme.colorScheme.surface,
        ) {
          CartPanelContent(
            state = state,
            onUpdateCustomer = onUpdateCustomer,
            onUpdateTable = onUpdateTable,
            onSelectSpice = onSelectSpice,
            onChangeQty = onChangeCartQty,
            onUpdateItemNote = onUpdateCartItemNote,
            onSelectPayment = onSelectPayment,
            onUpdateCashInput = onUpdateCashInput,
            onSetExactCash = onSetExactCash,
            onAddQuickCash = onAddQuickCash,
            onClearCart = onClearCart,
            onCheckout = onCheckout,
            onClose = { onToggleCartSheet(false) },
            modifier = Modifier.fillMaxHeight(0.88f),
          )
        }
      }
    }
  }
}

@Composable
private fun CatalogPane(
  state: PosUiState,
  categories: List<String>,
  filteredMenus: List<MenuItem>,
  cartQtyMap: Map<String, Int>,
  bottomExtraPadding: androidx.compose.ui.unit.Dp,
  onToggleBanner: () -> Unit,
  onSearchChange: (String) -> Unit,
  onSelectCategory: (String) -> Unit,
  onAddToCart: (MenuItem) -> Unit,
  onChangeCartQty: (String, Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyVerticalGrid(
    columns = GridCells.Adaptive(minSize = 152.dp),
    modifier = modifier,
    contentPadding = PaddingValues(top = 12.dp, bottom = bottomExtraPadding),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item(span = { GridItemSpan(maxLineSpan) }) {
      OwnerBannerCard(
        expanded = state.showOwnerBanner,
        onToggleExpand = onToggleBanner,
      )
    }

    item(span = { GridItemSpan(maxLineSpan) }) {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text(stringResource(R.string.search_placeholder)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
              if (state.searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchChange("") }) {
                  Icon(Icons.Filled.Clear, contentDescription = "Bersihkan pencarian")
                }
              }
            },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("search_input"),
          )

          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            categories.forEach { category ->
              val selected = category == state.selectedCategory
              FilterChip(
                selected = selected,
                onClick = { onSelectCategory(category) },
                label = { Text(category) },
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

    if (filteredMenus.isEmpty()) {
      item(span = { GridItemSpan(maxLineSpan) }) {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = Icons.Filled.Search,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(32.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "Menu tidak ditemukan",
              style = MaterialTheme.typography.titleSmall,
            )
            Text(
              text = "Coba kata kunci atau kategori lain.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(filteredMenus, key = { it.id }) { menu ->
        val qtyInCart = cartQtyMap[menu.id] ?: 0
        MenuGridCard(
          menu = menu,
          qtyInCart = qtyInCart,
          onAdd = { onAddToCart(menu) },
          onDecrement = { onChangeCartQty(menu.id, -1) },
          onIncrement = { onChangeCartQty(menu.id, 1) },
        )
      }
    }
  }
}

@Composable
private fun MenuGridCard(
  menu: MenuItem,
  qtyInCart: Int,
  onAdd: () -> Unit,
  onDecrement: () -> Unit,
  onIncrement: () -> Unit,
) {
  val inCart = qtyInCart > 0
  val isAvailable = menu.available && (menu.stock == null || menu.stock > 0)

  Surface(
    shape = MaterialTheme.shapes.medium,
    color = when {
      !isAvailable -> MaterialTheme.colorScheme.surfaceVariant
      inCart -> Color(0xFFFFF5F5)
      else -> MaterialTheme.colorScheme.surface
    },
    border = BorderStroke(
      width = if (inCart) 1.5.dp else 1.dp,
      color = if (inCart) ChiliPrimary else MaterialTheme.colorScheme.outline,
    ),
    shadowElevation = 1.dp,
    modifier = Modifier
      .fillMaxWidth()
      .alpha(if (isAvailable) 1f else 0.65f)
      .testTag("menu_card_${menu.id}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
          modifier = Modifier.weight(1f, fill = false),
        ) {
          Text(
            text = menu.category.removePrefix("Menu "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }

        if (!isAvailable) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Text(
              text = "Habis",
              style = MaterialTheme.typography.labelSmall,
              color = ChiliDark,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        } else if (menu.stock != null) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer,
          ) {
            Text(
              text = "Stok ${menu.stock}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }
      }

      Text(
        text = menu.name,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.height(38.dp),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        if (menu.price == 0L) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer,
          ) {
            Text(
              text = "Gratis",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            )
          }
        } else {
          Text(
            text = CurrencyFormatter.formatRp(menu.price),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = ChiliDark,
          )
        }

        if (isAvailable) {
          if (inCart) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                  onClick = onDecrement,
                  shape = RoundedCornerShape(8.dp),
                  color = Color.White,
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Remove,
                      contentDescription = "Kurangi ${menu.name}",
                      tint = ChiliDark,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
                Text(
                  text = qtyInCart.toString(),
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.ExtraBold,
                  color = ChiliDark,
                  modifier = Modifier.padding(horizontal = 6.dp),
                )
                Surface(
                  onClick = onIncrement,
                  shape = RoundedCornerShape(8.dp),
                  color = ChiliPrimary,
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Add,
                      contentDescription = "Tambah ${menu.name}",
                      tint = Color.White,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              }
            }
          } else {
            Surface(
              onClick = onAdd,
              shape = RoundedCornerShape(10.dp),
              color = ChiliPrimary,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("add_menu_${menu.id}"),
            ) {
              Box(
                modifier = Modifier.size(38.dp),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.Add,
                  contentDescription = "Tambah ${menu.name} ke keranjang",
                  tint = Color.White,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}
