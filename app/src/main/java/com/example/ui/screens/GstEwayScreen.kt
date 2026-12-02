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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BusinessProfile
import com.example.data.model.EWayBill
import com.example.data.model.EWayStatus
import com.example.data.model.InventoryItem
import com.example.data.model.SupplyType
import com.example.data.model.TransportMode
import com.example.data.model.UiState
import com.example.ui.EWayBillDraft
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.StatusBadge
import com.example.ui.components.WhatsAppActionButton
import com.example.ui.theme.CreditGreen
import com.example.ui.theme.CreditGreenBg
import com.example.ui.theme.DebitRed
import com.example.ui.theme.DebitRedBg
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.util.BusinessCalculators
import com.example.util.GstBreakdown
import com.example.util.WhatsAppHelper

@Composable
fun GstEwayScreen(
  profile: BusinessProfile?,
  inventoryItems: List<InventoryItem>,
  ewayBillsState: UiState<List<EWayBill>>,
  ewayDraft: EWayBillDraft?,
  onPrepareEWayFromGst: (GstBreakdown) -> Unit,
  onClearDraft: () -> Unit,
  onCreateEWayBill: (EWayBill) -> Unit,
  onUpdateStatus: (String, EWayStatus, String) -> Unit,
  onDeleteBill: (String) -> Unit,
) {
  var subTab by remember { mutableIntStateOf(0) }
  var showCreateDialog by remember { mutableStateOf(false) }

  LaunchedEffect(ewayDraft) {
    if (ewayDraft != null) {
      subTab = 1
      showCreateDialog = true
    }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    floatingActionButton = {
      if (subTab == 1) {
        FloatingActionButton(
          onClick = { showCreateDialog = true },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("create_eway_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = "Generate E-Way Bill")
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      TabRow(selectedTabIndex = subTab) {
        Tab(selected = subTab == 0, onClick = { subTab = 0 }, text = { Text("GST Calculator") })
        Tab(selected = subTab == 1, onClick = { subTab = 1 }, text = { Text("E-Way Bills") })
      }

      if (subTab == 0) {
        GstCalculatorTab(
          businessName = profile?.businessName?.ifBlank { "My Vyapar" } ?: "My Vyapar",
          onCreateEWayBill = onPrepareEWayFromGst,
        )
      } else {
        EWayBillsTab(
          ewayBillsState = ewayBillsState,
          onOpenCreate = { showCreateDialog = true },
          onUpdateStatus = onUpdateStatus,
          onDeleteBill = onDeleteBill,
        )
      }
    }
  }

  if (showCreateDialog) {
    CreateEWayBillDialog(
      profile = profile,
      inventoryItems = inventoryItems,
      draft = ewayDraft,
      onDismiss = {
        showCreateDialog = false
        onClearDraft()
      },
      onCreate = { bill ->
        onCreateEWayBill(bill)
        showCreateDialog = false
      },
    )
  }
}

@Composable
private fun GstCalculatorTab(
  businessName: String,
  onCreateEWayBill: (GstBreakdown) -> Unit,
) {
  val context = LocalContext.current
  var amountText by remember { mutableStateOf("10000") }
  var qtyText by remember { mutableStateOf("1") }
  var discountText by remember { mutableStateOf("0") }
  var gstRate by remember { mutableDoubleStateOf(18.0) }
  var inclusive by remember { mutableStateOf(false) }
  var interState by remember { mutableStateOf(false) }

  val breakdown = remember(amountText, qtyText, discountText, gstRate, inclusive, interState) {
    BusinessCalculators.calculateGst(
      amount = amountText.toDoubleOrNull() ?: 0.0,
      gstRate = gstRate,
      inclusive = inclusive,
      interState = interState,
      quantity = qtyText.toIntOrNull() ?: 1,
      discountPercent = discountText.toDoubleOrNull() ?: 0.0,
    )
  }

  val slabs = listOf(0.0, 5.0, 12.0, 18.0, 28.0)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      shape = RoundedCornerShape(18.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedTextField(
          value = amountText,
          onValueChange = { amountText = it },
          label = { Text(if (inclusive) "Tax-Inclusive Unit Price (₹)" else "Base Unit Price (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("gst_amount_input"),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = qtyText,
            onValueChange = { qtyText = it.filter { c -> c.isDigit() } },
            label = { Text("Quantity") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = discountText,
            onValueChange = { discountText = it },
            label = { Text("Discount %") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }

        Text("GST Slab", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          slabs.forEach { slab ->
            FilterChip(
              selected = gstRate == slab,
              onClick = { gstRate = slab },
              label = { Text("${slab.toInt()}%") },
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = !inclusive,
            onClick = { inclusive = false },
            label = { Text("Exclusive GST") },
            modifier = Modifier.weight(1f),
          )
          FilterChip(
            selected = inclusive,
            onClick = { inclusive = true },
            label = { Text("Inclusive GST") },
            modifier = Modifier.weight(1f),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = !interState,
            onClick = { interState = false },
            label = { Text("Intra (CGST+SGST)") },
            modifier = Modifier.weight(1f),
          )
          FilterChip(
            selected = interState,
            onClick = { interState = true },
            label = { Text("Inter (IGST)") },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
      shape = RoundedCornerShape(20.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "GST Breakdown",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Icon(
            imageVector = Icons.Default.Calculate,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
          )
        }
        BreakdownRow("Taxable Value", BusinessCalculators.formatInr(breakdown.taxableValue, true))
        if (breakdown.discountAmount > 0.0) {
          BreakdownRow("Discount Applied", "- ${BusinessCalculators.formatInr(breakdown.discountAmount, true)}")
        }
        if (breakdown.interState) {
          BreakdownRow("IGST (${breakdown.gstRate}%)", BusinessCalculators.formatInr(breakdown.igstAmount, true))
        } else {
          BreakdownRow("CGST (${breakdown.gstRate / 2}%)", BusinessCalculators.formatInr(breakdown.cgstAmount, true))
          BreakdownRow("SGST (${breakdown.gstRate / 2}%)", BusinessCalculators.formatInr(breakdown.sgstAmount, true))
        }
        BreakdownRow("Total GST", BusinessCalculators.formatInr(breakdown.totalGst, true))
        HorizontalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Grand Total",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Text(
            text = BusinessCalculators.formatInr(breakdown.grandTotal, true),
            style = MonoMetricLarge,
            color = MaterialTheme.colorScheme.onPrimary,
          )
        }
      }
    }

    WhatsAppActionButton(
      label = "Share GST Estimate on WhatsApp",
      onClick = {
        val msg = WhatsAppHelper.buildGstQuoteMessage(businessName, breakdown)
        WhatsAppHelper.sendWhatsAppNotification(context, null, msg)
      },
      modifier = Modifier.fillMaxWidth(),
    )

    OutlinedButton(
      onClick = { onCreateEWayBill(breakdown) },
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier
        .fillMaxWidth()
        .height(50.dp),
    ) {
      Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Text("Create E-Way Bill from Calculation")
    }
  }
}

@Composable
private fun BreakdownRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
    )
    Text(
      text = value,
      style = MonoMetricMedium,
      color = MaterialTheme.colorScheme.onPrimary,
    )
  }
}

@Composable
private fun EWayBillsTab(
  ewayBillsState: UiState<List<EWayBill>>,
  onOpenCreate: () -> Unit,
  onUpdateStatus: (String, EWayStatus, String) -> Unit,
  onDeleteBill: (String) -> Unit,
) {
  val context = LocalContext.current

  when (ewayBillsState) {
    is UiState.Loading -> LoadingStateBox()
    is UiState.Error -> Column(Modifier.padding(16.dp)) { ErrorBanner(ewayBillsState.message) }
    is UiState.Success -> {
      val bills = ewayBillsState.data
      if (bills.isEmpty()) {
        Column(Modifier.padding(16.dp)) {
          EmptyStateCard(
            icon = Icons.Default.LocalShipping,
            title = "No E-Way Bills generated",
            message = "Generate GST-compliant E-Way Bills with HSN, route distance, validity, and share dispatch slips directly on WhatsApp.",
            actionLabel = "Generate E-Way Bill",
            onAction = onOpenCreate,
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(bills, key = { it.id }) { bill ->
            EWayBillCard(
              bill = bill,
              onAdvanceStatus = { nextStatus ->
                onUpdateStatus(bill.id, nextStatus, bill.vehicleNumber)
              },
              onShareWhatsApp = {
                val msg = WhatsAppHelper.buildEWayBillMessage(bill)
                WhatsAppHelper.sendWhatsAppNotification(context, bill.recipientPhone, msg)
              },
              onDelete = { onDeleteBill(bill.id) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun EWayBillCard(
  bill: EWayBill,
  onAdvanceStatus: (EWayStatus) -> Unit,
  onShareWhatsApp: () -> Unit,
  onDelete: () -> Unit,
) {
  val status = bill.statusEnum()
  val (statusBg, statusFg) = when (status) {
    EWayStatus.GENERATED -> WarningAmberBg to WarningAmber
    EWayStatus.IN_TRANSIT -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    EWayStatus.DELIVERED -> CreditGreenBg to CreditGreen
    EWayStatus.CANCELLED -> DebitRedBg to DebitRed
  }
  val mandatory = bill.totalValue > 50000.0
  val validityDays = BusinessCalculators.ewayValidityDays(bill.distanceKm)

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(bill.billNumber, style = MonoMetricMedium, color = MaterialTheme.colorScheme.primary)
          Text(
            "Inv: ${bill.invoiceNumber} • ${bill.invoiceDate}",
            style = MonoCodeSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusBadge(status.label, statusBg, statusFg)
      }

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = "${bill.supplierName} (${bill.fromPlace}) → ${bill.recipientName} (${bill.toPlace})",
        style = MaterialTheme.typography.titleSmall,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "${bill.itemDescription} • Qty: ${bill.quantity} • HSN: ${bill.hsnCode.ifEmpty { "N/A" }}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "${bill.transportMode} • Vehicle: ${bill.vehicleNumber.ifEmpty { "TBA" }} • ${bill.distanceKm} km (${validityDays}d validity)",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            BusinessCalculators.formatInr(bill.totalValue, true),
            style = MonoMetricLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            if (mandatory) "EWB Mandatory (> ₹50,000)" else "Below ₹50,000 threshold",
            style = MaterialTheme.typography.labelSmall,
            color = if (mandatory) WarningAmber else CreditGreen,
          )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
          Icon(Icons.Default.DeleteOutline, contentDescription = "Delete E-Way Bill", tint = MaterialTheme.colorScheme.error)
        }
      }

      if (status == EWayStatus.GENERATED || status == EWayStatus.IN_TRANSIT) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (status == EWayStatus.GENERATED) {
            OutlinedButton(
              onClick = { onAdvanceStatus(EWayStatus.IN_TRANSIT) },
              modifier = Modifier.weight(1f),
            ) {
              Text("Mark In Transit")
            }
          }
          OutlinedButton(
            onClick = { onAdvanceStatus(EWayStatus.DELIVERED) },
            modifier = Modifier.weight(1f),
          ) {
            Text("Mark Delivered")
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      WhatsAppActionButton(
        label = "Share E-Way Bill on WhatsApp",
        onClick = onShareWhatsApp,
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}

@Composable
private fun CreateEWayBillDialog(
  profile: BusinessProfile?,
  inventoryItems: List<InventoryItem>,
  draft: EWayBillDraft?,
  onDismiss: () -> Unit,
  onCreate: (EWayBill) -> Unit,
) {
  var billNumber by remember { mutableStateOf(BusinessCalculators.generateEWayBillNumber()) }
  var invoiceNumber by remember { mutableStateOf("INV-${System.currentTimeMillis() % 10000}") }
  var invoiceDate by remember { mutableStateOf(BusinessCalculators.todayDateKey()) }
  var supplierName by remember { mutableStateOf(profile?.businessName?.ifBlank { "My Business" } ?: "My Business") }
  var supplierGstin by remember { mutableStateOf(profile?.gstin ?: "") }
  var recipientName by remember { mutableStateOf("") }
  var recipientGstin by remember { mutableStateOf("") }
  var recipientPhone by remember { mutableStateOf("") }
  var fromPlace by remember { mutableStateOf(profile?.stateName?.ifBlank { "Mumbai" } ?: "Mumbai") }
  var toPlace by remember { mutableStateOf("") }
  var distanceText by remember { mutableStateOf("120") }
  var transportMode by remember { mutableStateOf(TransportMode.ROAD) }
  var vehicleNumber by remember { mutableStateOf("") }
  var hsnCode by remember { mutableStateOf(draft?.hsnCode ?: "") }
  var itemDescription by remember { mutableStateOf(draft?.itemDescription ?: "") }
  var quantityText by remember { mutableStateOf((draft?.quantity ?: 1).toString()) }
  var supplyType by remember { mutableStateOf(draft?.supplyType ?: SupplyType.INTRA) }
  var taxableText by remember {
    mutableStateOf(if (draft != null && draft.taxableValue > 0) draft.taxableValue.toString() else "")
  }
  var gstRate by remember { mutableDoubleStateOf(draft?.gstRate ?: 18.0) }

  val taxableVal = taxableText.toDoubleOrNull() ?: 0.0
  val gstCalc = remember(taxableVal, gstRate, supplyType) {
    BusinessCalculators.calculateGst(
      amount = taxableVal,
      gstRate = gstRate,
      inclusive = false,
      interState = supplyType == SupplyType.INTER,
      quantity = 1,
    )
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Generate E-Way Bill") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (inventoryItems.isNotEmpty()) {
          Text("Quick-fill from Stock:", style = MaterialTheme.typography.labelMedium)
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            inventoryItems.take(6).forEach { stock ->
              FilterChip(
                selected = itemDescription == stock.name,
                onClick = {
                  itemDescription = stock.name
                  hsnCode = stock.hsnCode
                  gstRate = stock.gstRate
                  val qty = quantityText.toIntOrNull() ?: 1
                  taxableText = (stock.sellingPrice * qty).toString()
                },
                label = { Text(stock.name) },
              )
            }
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = billNumber,
            onValueChange = { billNumber = it },
            label = { Text("EWB No. *") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = invoiceNumber,
            onValueChange = { invoiceNumber = it },
            label = { Text("Invoice No. *") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = supplierName,
          onValueChange = { supplierName = it },
          label = { Text("Supplier Name *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = supplierGstin,
          onValueChange = { supplierGstin = it.uppercase() },
          label = { Text("Supplier GSTIN") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = recipientName,
          onValueChange = { recipientName = it },
          label = { Text("Recipient / Buyer Name *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = recipientGstin,
            onValueChange = { recipientGstin = it.uppercase() },
            label = { Text("Buyer GSTIN") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = recipientPhone,
            onValueChange = { recipientPhone = it },
            label = { Text("Buyer WhatsApp") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = fromPlace,
            onValueChange = { fromPlace = it },
            label = { Text("From City *") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = toPlace,
            onValueChange = { toPlace = it },
            label = { Text("To City *") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = distanceText,
            onValueChange = { distanceText = it.filter { c -> c.isDigit() } },
            label = { Text("Distance (km)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(0.8f),
          )
          OutlinedTextField(
            value = vehicleNumber,
            onValueChange = { vehicleNumber = it.uppercase() },
            label = { Text("Vehicle No.") },
            singleLine = true,
            modifier = Modifier.weight(1.2f),
          )
        }
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          TransportMode.entries.forEach { mode ->
            FilterChip(
              selected = transportMode == mode,
              onClick = { transportMode = mode },
              label = { Text(mode.label) },
            )
          }
        }
        OutlinedTextField(
          value = itemDescription,
          onValueChange = { itemDescription = it },
          label = { Text("Goods Description *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = hsnCode,
            onValueChange = { hsnCode = it },
            label = { Text("HSN Code") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = quantityText,
            onValueChange = { quantityText = it.filter { c -> c.isDigit() } },
            label = { Text("Qty") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(0.7f),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = taxableText,
            onValueChange = { taxableText = it },
            label = { Text("Taxable Value ₹ *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text("Supply Type", style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              FilterChip(
                selected = supplyType == SupplyType.INTRA,
                onClick = { supplyType = SupplyType.INTRA },
                label = { Text("Intra") },
              )
              FilterChip(
                selected = supplyType == SupplyType.INTER,
                onClick = { supplyType = SupplyType.INTER },
                label = { Text("Inter") },
              )
            }
          }
        }
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf(0.0, 5.0, 12.0, 18.0, 28.0).forEach { slab ->
            FilterChip(
              selected = gstRate == slab,
              onClick = { gstRate = slab },
              label = { Text("${slab.toInt()}% GST") },
            )
          }
        }
        Text(
          text = "Invoice Total: ${BusinessCalculators.formatInr(gstCalc.grandTotal, true)}",
          style = MonoMetricMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onCreate(
            EWayBill(
              billNumber = billNumber.trim(),
              invoiceNumber = invoiceNumber.trim(),
              invoiceDate = invoiceDate,
              supplierName = supplierName.trim(),
              supplierGstin = supplierGstin.trim(),
              recipientName = recipientName.trim(),
              recipientGstin = recipientGstin.trim(),
              recipientPhone = recipientPhone.trim(),
              fromPlace = fromPlace.trim(),
              toPlace = toPlace.trim(),
              distanceKm = (distanceText.toLongOrNull() ?: 0L).coerceIn(0L, 10000L),
              transportMode = transportMode.name,
              vehicleNumber = vehicleNumber.trim(),
              hsnCode = hsnCode.trim(),
              itemDescription = itemDescription.trim(),
              quantity = (quantityText.toLongOrNull() ?: 1L).coerceAtLeast(1L),
              supplyType = supplyType.name,
              taxableValue = gstCalc.taxableValue,
              gstRate = gstRate,
              cgstAmount = gstCalc.cgstAmount,
              sgstAmount = gstCalc.sgstAmount,
              igstAmount = gstCalc.igstAmount,
              totalValue = gstCalc.grandTotal,
              status = EWayStatus.GENERATED.name,
            )
          )
        },
        enabled = billNumber.isNotBlank() &&
          invoiceNumber.isNotBlank() &&
          supplierName.isNotBlank() &&
          recipientName.isNotBlank() &&
          fromPlace.isNotBlank() &&
          toPlace.isNotBlank() &&
          itemDescription.isNotBlank(),
      ) {
        Text("Generate")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
