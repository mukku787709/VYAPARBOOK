package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.InventoryItem
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CreditGreen
import com.example.ui.theme.CreditGreenBg
import com.example.ui.theme.DebitRed
import com.example.ui.theme.DebitRedBg
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.ui.theme.WhatsAppTeal
import com.example.util.BusinessCalculators
import com.example.util.WhatsAppHelper

@Composable
fun InventoryScreen(
  businessName: String,
  inventoryState: UiState<List<InventoryItem>>,
  onSaveItem: (InventoryItem) -> Unit,
  onAdjustQuantity: (InventoryItem, Long) -> Unit,
  onDeleteItem: (String) -> Unit,
) {
  val context = LocalContext.current
  var searchQuery by remember { mutableStateOf("") }
  var selectedFilter by remember { mutableStateOf("All") }
  var editingItem by remember { mutableStateOf<InventoryItem?>(null) }
  var showDialog by remember { mutableStateOf(false) }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editingItem = null
          showDialog = true
        },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("add_stock_fab"),
      ) {
        Icon(Icons.Default.Add, contentDescription = "Add Stock Item")
      }
    },
  ) { innerPadding ->
    when (inventoryState) {
      is UiState.Loading -> LoadingStateBox()
      is UiState.Error -> BoxError(inventoryState.message, innerPadding)
      is UiState.Success -> {
        val items = inventoryState.data
        val categories = remember(items) {
          listOf("All", "Low Stock") + items.map { it.category }.distinct().sorted()
        }
        val filtered = remember(items, searchQuery, selectedFilter) {
          items.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
              item.name.contains(searchQuery, ignoreCase = true) ||
              item.sku.contains(searchQuery, ignoreCase = true) ||
              item.hsnCode.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (selectedFilter) {
              "All" -> true
              "Low Stock" -> item.lowStock
              else -> item.category.equals(selectedFilter, ignoreCase = true)
            }
            matchesQuery && matchesFilter
          }
        }
        val totalVal = items.sumOf { it.quantity * it.sellingPrice }
        val lowCount = items.count { it.lowStock }

        LazyColumn(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              shape = RoundedCornerShape(18.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column {
                  Text("Total SKUs", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text("${items.size}", style = MonoMetricMedium)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Text("Stock Value", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(BusinessCalculators.formatInr(totalVal), style = MonoMetricMedium, color = MaterialTheme.colorScheme.primary)
                }
                Column(horizontalAlignment = Alignment.End) {
                  Text("Low Stock", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(
                    "$lowCount",
                    style = MonoMetricMedium,
                    color = if (lowCount > 0) DebitRed else CreditGreen,
                  )
                }
              }
            }
          }

          item {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
              placeholder = { Text("Search item, SKU, or HSN code...") },
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("stock_search_input"),
            )
          }

          item {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              categories.forEach { cat ->
                FilterChip(
                  selected = selectedFilter == cat,
                  onClick = { selectedFilter = cat },
                  label = { Text(cat) },
                )
              }
            }
          }

          if (filtered.isEmpty()) {
            item {
              EmptyStateCard(
                icon = Icons.Default.Inventory2,
                title = if (items.isEmpty()) "No stock items yet" else "No matching stock items",
                message = "Add products with HSN code, GST %, and reorder thresholds to track inventory in real time.",
                actionLabel = if (items.isEmpty()) "Add First Item" else null,
                onAction = if (items.isEmpty()) {
                  { editingItem = null; showDialog = true }
                } else null,
              )
            }
          } else {
            items(filtered, key = { it.id }) { item ->
              InventoryItemCard(
                item = item,
                onMinus = { onAdjustQuantity(item, -1L) },
                onPlus = { onAdjustQuantity(item, 1L) },
                onEdit = {
                  editingItem = item
                  showDialog = true
                },
                onDelete = { onDeleteItem(item.id) },
                onWhatsAppReorder = {
                  val msg = WhatsAppHelper.buildLowStockAlertMessage(businessName, listOf(item))
                  WhatsAppHelper.sendWhatsAppNotification(context, item.supplierPhone, msg)
                },
              )
            }
          }
        }
      }
    }
  }

  if (showDialog) {
    InventoryItemDialog(
      initial = editingItem,
      onDismiss = { showDialog = false },
      onSave = { item ->
        onSaveItem(item)
        showDialog = false
      },
    )
  }
}

@Composable
private fun BoxError(message: String, innerPadding: PaddingValues) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(innerPadding)
      .padding(16.dp),
  ) {
    ErrorBanner(message)
  }
}

@Composable
private fun InventoryItemCard(
  item: InventoryItem,
  onMinus: () -> Unit,
  onPlus: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  onWhatsAppReorder: () -> Unit,
) {
  val badgeBg = when {
    item.quantity == 0L -> DebitRedBg
    item.lowStock -> WarningAmberBg
    else -> CreditGreenBg
  }
  val badgeFg = when {
    item.quantity == 0L -> DebitRed
    item.lowStock -> WarningAmber
    else -> CreditGreen
  }
  val badgeText = when {
    item.quantity == 0L -> "OUT OF STOCK"
    item.lowStock -> "LOW STOCK"
    else -> "IN STOCK"
  }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("stock_item_card_${item.id}"),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = item.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = buildString {
              append(item.category)
              if (item.sku.isNotBlank()) append(" • SKU: ${item.sku}")
              if (item.hsnCode.isNotBlank()) append(" • HSN: ${item.hsnCode}")
            },
            style = MonoCodeSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusBadge(text = badgeText, containerColor = badgeBg, contentColor = badgeFg)
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "Sell: ${BusinessCalculators.formatInr(item.sellingPrice)} / ${item.unit}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "Cost: ${BusinessCalculators.formatInr(item.costPrice)} • GST ${item.gstRate.toInt()}%",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = onMinus,
                enabled = item.quantity > 0L,
                modifier = Modifier.size(48.dp),
              ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease stock")
              }
              Text(
                text = "${item.quantity} ${item.unit}",
                style = MonoMetricMedium,
                modifier = Modifier.padding(horizontal = 6.dp),
              )
              IconButton(
                onClick = onPlus,
                modifier = Modifier.size(48.dp),
              ) {
                Icon(Icons.Default.Add, contentDescription = "Increase stock")
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (item.lowStock) {
          TextButton(onClick = onWhatsAppReorder) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Chat,
              contentDescription = null,
              tint = WhatsAppTeal,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Reorder via WhatsApp", color = WhatsAppTeal)
          }
        } else {
          Text(
            text = "Min alert: ${item.minStockLevel} ${item.unit}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Row {
          IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Edit, contentDescription = "Edit item")
          }
          IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
            Icon(
              Icons.Default.DeleteOutline,
              contentDescription = "Delete item",
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun InventoryItemDialog(
  initial: InventoryItem?,
  onDismiss: () -> Unit,
  onSave: (InventoryItem) -> Unit,
) {
  var name by remember { mutableStateOf(initial?.name ?: "") }
  var sku by remember { mutableStateOf(initial?.sku ?: "") }
  var category by remember { mutableStateOf(initial?.category ?: "General") }
  var hsn by remember { mutableStateOf(initial?.hsnCode ?: "") }
  var unit by remember { mutableStateOf(initial?.unit ?: "pcs") }
  var qtyText by remember { mutableStateOf((initial?.quantity ?: 10L).toString()) }
  var minStockText by remember { mutableStateOf((initial?.minStockLevel ?: 5L).toString()) }
  var costText by remember { mutableStateOf(if (initial != null) initial.costPrice.toString() else "") }
  var sellText by remember { mutableStateOf(if (initial != null) initial.sellingPrice.toString() else "") }
  var gstRate by remember { mutableDoubleStateOf(initial?.gstRate ?: 18.0) }
  var supplierPhone by remember { mutableStateOf(initial?.supplierPhone ?: "") }

  val slabs = listOf(0.0, 5.0, 12.0, 18.0, 28.0)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "Add Stock Item" else "Edit Stock Item") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Product Name *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = category,
            onValueChange = { category = it },
            label = { Text("Category") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = unit,
            onValueChange = { unit = it },
            label = { Text("Unit") },
            singleLine = true,
            modifier = Modifier.weight(0.7f),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = sku,
            onValueChange = { sku = it },
            label = { Text("SKU") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = hsn,
            onValueChange = { hsn = it },
            label = { Text("HSN Code") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = qtyText,
            onValueChange = { qtyText = it.filter { c -> c.isDigit() } },
            label = { Text("Stock Qty") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = minStockText,
            onValueChange = { minStockText = it.filter { c -> c.isDigit() } },
            label = { Text("Min Alert") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = costText,
            onValueChange = { costText = it },
            label = { Text("Cost ₹") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = sellText,
            onValueChange = { sellText = it },
            label = { Text("Selling ₹") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Text("GST Slab", style = MaterialTheme.typography.labelMedium)
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          slabs.forEach { slab ->
            FilterChip(
              selected = gstRate == slab,
              onClick = { gstRate = slab },
              label = { Text("${slab.toInt()}%") },
            )
          }
        }
        OutlinedTextField(
          value = supplierPhone,
          onValueChange = { supplierPhone = it },
          label = { Text("Supplier WhatsApp Phone") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            (initial ?: InventoryItem()).copy(
              name = name.trim(),
              sku = sku.trim(),
              category = category.trim().ifEmpty { "General" },
              hsnCode = hsn.trim(),
              unit = unit.trim().ifEmpty { "pcs" },
              quantity = qtyText.toLongOrNull() ?: 0L,
              minStockLevel = minStockText.toLongOrNull() ?: 5L,
              costPrice = costText.toDoubleOrNull() ?: 0.0,
              sellingPrice = sellText.toDoubleOrNull() ?: 0.0,
              gstRate = gstRate,
              supplierPhone = supplierPhone.trim(),
            )
          )
        },
        enabled = name.isNotBlank(),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
