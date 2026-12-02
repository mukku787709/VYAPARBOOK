package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.KhataEntry
import com.example.data.model.KhataEntryType
import com.example.data.model.KhataParty
import com.example.data.model.PartyType
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.StatusBadge
import com.example.ui.components.WhatsAppActionButton
import com.example.ui.theme.CreditGreen
import com.example.ui.theme.CreditGreenBg
import com.example.ui.theme.DebitRed
import com.example.ui.theme.DebitRedBg
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.WhatsAppTeal
import com.example.util.BusinessCalculators
import com.example.util.WhatsAppHelper
import kotlin.math.abs

@Composable
fun KhataScreen(
  businessName: String,
  partiesState: UiState<List<KhataParty>>,
  entriesState: UiState<List<KhataEntry>>,
  onSaveParty: (String, String, String, PartyType, String) -> Unit,
  onDeleteParty: (String) -> Unit,
  onAddEntry: (KhataParty, KhataEntryType, Double, String) -> Unit,
  onDeleteEntry: (KhataEntry) -> Unit,
) {
  val context = LocalContext.current
  var selectedPartyId by remember { mutableStateOf<String?>(null) }
  var searchQuery by remember { mutableStateOf("") }
  var filterType by remember { mutableStateOf("ALL") }
  var showAddPartyDialog by remember { mutableStateOf(false) }

  val parties = (partiesState as? UiState.Success)?.data.orEmpty()
  val entries = (entriesState as? UiState.Success)?.data.orEmpty()
  val selectedParty = parties.firstOrNull { it.id == selectedPartyId }

  if (selectedParty != null) {
    BackHandler { selectedPartyId = null }
    KhataPartyDetailScreen(
      businessName = businessName,
      party = selectedParty,
      entries = entries.filter { it.partyId == selectedParty.id },
      onBack = { selectedPartyId = null },
      onAddEntry = { type, amount, note -> onAddEntry(selectedParty, type, amount, note) },
      onDeleteEntry = onDeleteEntry,
      onDeleteParty = {
        onDeleteParty(selectedParty.id)
        selectedPartyId = null
      },
    )
    return
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showAddPartyDialog = true },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("add_khata_party_fab"),
      ) {
        Icon(Icons.Default.Add, contentDescription = "Add Party")
      }
    },
  ) { innerPadding ->
    when (partiesState) {
      is UiState.Loading -> LoadingStateBox()
      is UiState.Error -> Column(Modifier.padding(innerPadding).padding(16.dp)) { ErrorBanner(partiesState.message) }
      is UiState.Success -> {
        val totalGet = parties.filter { it.netBalance > 0.0 }.sumOf { it.netBalance }
        val totalGive = parties.filter { it.netBalance < 0.0 }.sumOf { -it.netBalance }
        val filtered = remember(parties, searchQuery, filterType) {
          parties.filter { p ->
            val matchText = searchQuery.isBlank() ||
              p.name.contains(searchQuery, ignoreCase = true) ||
              p.phone.contains(searchQuery)
            val matchType = when (filterType) {
              "CUSTOMER" -> p.partyTypeEnum() == PartyType.CUSTOMER
              "SUPPLIER" -> p.partyTypeEnum() == PartyType.SUPPLIER
              else -> true
            }
            matchText && matchType
          }
        }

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
                Column(modifier = Modifier.weight(1f)) {
                  Text("You Will Get", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(BusinessCalculators.formatInr(totalGet), style = MonoMetricLarge, color = CreditGreen)
                }
                Column(
                  modifier = Modifier.weight(1f),
                  horizontalAlignment = Alignment.End,
                ) {
                  Text("You Will Give", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(BusinessCalculators.formatInr(totalGive), style = MonoMetricLarge, color = DebitRed)
                }
              }
            }
          }

          item {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
              placeholder = { Text("Search customer or supplier...") },
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth(),
            )
          }

          item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(selected = filterType == "ALL", onClick = { filterType = "ALL" }, label = { Text("All (${parties.size})") })
              FilterChip(selected = filterType == "CUSTOMER", onClick = { filterType = "CUSTOMER" }, label = { Text("Customers") })
              FilterChip(selected = filterType == "SUPPLIER", onClick = { filterType = "SUPPLIER" }, label = { Text("Suppliers") })
            }
          }

          if (filtered.isEmpty()) {
            item {
              EmptyStateCard(
                icon = Icons.Default.AccountBalanceWallet,
                title = if (parties.isEmpty()) "No Khata Book accounts yet" else "No matching parties",
                message = "Add customers or suppliers to track Udhaar / credit-debit entries and send instant WhatsApp payment reminders.",
                actionLabel = if (parties.isEmpty()) "Add First Party" else null,
                onAction = if (parties.isEmpty()) {
                  { showAddPartyDialog = true }
                } else null,
              )
            }
          } else {
            items(filtered, key = { it.id }) { party ->
              KhataPartyRowCard(
                party = party,
                onClick = { selectedPartyId = party.id },
                onWhatsAppRemind = {
                  val msg = WhatsAppHelper.buildKhataReminderMessage(businessName, party)
                  WhatsAppHelper.sendWhatsAppNotification(context, party.phone, msg)
                },
              )
            }
          }
        }
      }
    }
  }

  if (showAddPartyDialog) {
    AddKhataPartyDialog(
      onDismiss = { showAddPartyDialog = false },
      onSave = { name, phone, type, note ->
        onSaveParty("", name, phone, type, note)
        showAddPartyDialog = false
      },
    )
  }
}

@Composable
private fun KhataPartyRowCard(
  party: KhataParty,
  onClick: () -> Unit,
  onWhatsAppRemind: () -> Unit,
) {
  val bal = party.netBalance
  val balColor = when {
    bal > 0.0 -> CreditGreen
    bal < 0.0 -> DebitRed
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }
  val balLabel = when {
    bal > 0.0 -> "You'll Get"
    bal < 0.0 -> "You'll Give"
    else -> "Settled"
  }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(party.name, style = MaterialTheme.typography.titleMedium)
          StatusBadge(
            text = party.partyTypeEnum().label,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (party.phone.isNotBlank()) {
          Spacer(modifier = Modifier.height(2.dp))
          Text(party.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.End) {
          Text(BusinessCalculators.formatInr(abs(bal)), style = MonoMetricMedium, color = balColor)
          Text(balLabel, style = MaterialTheme.typography.labelSmall, color = balColor)
        }
        Spacer(modifier = Modifier.width(4.dp))
        IconButton(onClick = onWhatsAppRemind, modifier = Modifier.size(48.dp)) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Chat,
            contentDescription = "Send WhatsApp reminder",
            tint = WhatsAppTeal,
          )
        }
      }
    }
  }
}

@Composable
private fun KhataPartyDetailScreen(
  businessName: String,
  party: KhataParty,
  entries: List<KhataEntry>,
  onBack: () -> Unit,
  onAddEntry: (KhataEntryType, Double, String) -> Unit,
  onDeleteEntry: (KhataEntry) -> Unit,
  onDeleteParty: () -> Unit,
) {
  val context = LocalContext.current
  var pendingEntryType by remember { mutableStateOf<KhataEntryType?>(null) }

  val bal = party.netBalance
  val balColor = when {
    bal > 0.0 -> CreditGreen
    bal < 0.0 -> DebitRed
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    bottomBar = {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Button(
            onClick = { pendingEntryType = KhataEntryType.GAVE },
            colors = ButtonDefaults.buttonColors(containerColor = DebitRed, contentColor = Color.White),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .weight(1f)
              .height(50.dp),
          ) {
            Text("YOU GAVE ₹", fontWeight = FontWeight.Bold)
          }
          Button(
            onClick = { pendingEntryType = KhataEntryType.GOT },
            colors = ButtonDefaults.buttonColors(containerColor = CreditGreen, contentColor = Color.White),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .weight(1f)
              .height(50.dp),
          ) {
            Text("YOU GOT ₹", fontWeight = FontWeight.Bold)
          }
        }
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Khata Book")
            }
            Column {
              Text(party.name, style = MaterialTheme.typography.titleLarge)
              Text(
                "${party.partyTypeEnum().label}${if (party.phone.isNotBlank()) " • ${party.phone}" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          IconButton(onClick = onDeleteParty, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete party", tint = MaterialTheme.colorScheme.error)
          }
        }
      }

      item {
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
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(
                  text = when {
                    bal > 0.0 -> "Net Receivable (You Will Get)"
                    bal < 0.0 -> "Net Payable (You Will Give)"
                    else -> "Account Settled"
                  },
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = BusinessCalculators.formatInr(abs(bal), true),
                  style = MonoMetricLarge,
                  color = balColor,
                )
              }
            }
            Spacer(modifier = Modifier.height(12.dp))
            WhatsAppActionButton(
              label = "Send Payment Reminder on WhatsApp",
              onClick = {
                val msg = WhatsAppHelper.buildKhataReminderMessage(businessName, party)
                WhatsAppHelper.sendWhatsAppNotification(context, party.phone, msg)
              },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      if (entries.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Default.AccountBalanceWallet,
            title = "No transactions recorded",
            message = "Tap 'You Gave ₹' when giving credit/goods or 'You Got ₹' when receiving payment.",
          )
        }
      } else {
        items(entries, key = { it.id }) { entry ->
          val isGave = entry.entryTypeEnum() == KhataEntryType.GAVE
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  StatusBadge(
                    text = entry.entryTypeEnum().label,
                    containerColor = if (isGave) DebitRedBg else CreditGreenBg,
                    contentColor = if (isGave) DebitRed else CreditGreen,
                  )
                  Text(
                    BusinessCalculators.formatDisplayDate(entry.dateKey),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (entry.note.isNotBlank()) {
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(entry.note, style = MaterialTheme.typography.bodySmall)
                }
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = BusinessCalculators.formatInr(entry.amount, true),
                  style = MonoMetricMedium,
                  color = if (isGave) DebitRed else CreditGreen,
                )
                IconButton(onClick = { onDeleteEntry(entry) }, modifier = Modifier.size(48.dp)) {
                  Icon(Icons.Default.DeleteOutline, contentDescription = "Delete entry", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }
          }
        }
      }
    }
  }

  pendingEntryType?.let { type ->
    AddKhataEntryDialog(
      partyName = party.name,
      entryType = type,
      onDismiss = { pendingEntryType = null },
      onSave = { amount, note ->
        onAddEntry(type, amount, note)
        pendingEntryType = null
      },
    )
  }
}

@Composable
private fun AddKhataPartyDialog(
  onDismiss: () -> Unit,
  onSave: (String, String, PartyType, String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  var partyType by remember { mutableStateOf(PartyType.CUSTOMER) }
  var note by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add Khata Party") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Customer / Supplier Name *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text("WhatsApp Phone Number") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          PartyType.entries.forEach { type ->
            FilterChip(
              selected = partyType == type,
              onClick = { partyType = type },
              label = { Text(type.label) },
            )
          }
        }
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Note (Optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(name, phone, partyType, note) },
        enabled = name.isNotBlank(),
      ) {
        Text("Add Party")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
private fun AddKhataEntryDialog(
  partyName: String,
  entryType: KhataEntryType,
  onDismiss: () -> Unit,
  onSave: (Double, String) -> Unit,
) {
  var amountText by remember { mutableStateOf("") }
  var note by remember { mutableStateOf("") }
  val parsed = amountText.toDoubleOrNull() ?: 0.0

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("${entryType.label} • $partyName") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = amountText,
          onValueChange = { amountText = it },
          label = { Text("Amount (₹) *") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Bill / Item Note (Optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(parsed, note) },
        enabled = parsed > 0.0,
      ) {
        Text("Record Entry")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
