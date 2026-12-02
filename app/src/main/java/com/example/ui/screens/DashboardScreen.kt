package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.BusinessProfile
import com.example.data.model.EWayBill
import com.example.data.model.InventoryItem
import com.example.data.model.KhataParty
import com.example.data.model.StaffMember
import com.example.data.model.UiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.WhatsAppActionButton
import com.example.ui.theme.CreditGreen
import com.example.ui.theme.CreditGreenBg
import com.example.ui.theme.DebitRed
import com.example.ui.theme.DebitRedBg
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.ui.theme.WhatsAppContainer
import com.example.ui.theme.WhatsAppTeal
import com.example.util.BusinessCalculators
import com.example.util.WhatsAppHelper

enum class AppTab {
  HOME,
  STOCK,
  STAFF,
  KHATA,
  GST_EWAY,
}

@Composable
fun DashboardScreen(
  profileState: UiState<BusinessProfile?>,
  inventoryState: UiState<List<InventoryItem>>,
  staffState: UiState<List<StaffMember>>,
  attendanceState: UiState<List<AttendanceRecord>>,
  khataState: UiState<List<KhataParty>>,
  ewayState: UiState<List<EWayBill>>,
  userEmail: String?,
  onNavigateTab: (AppTab) -> Unit,
  onSaveProfile: (String, String, String, String) -> Unit,
  onSignOut: () -> Unit,
) {
  val context = LocalContext.current
  val profile = (profileState as? UiState.Success)?.data
  val businessName = profile?.businessName?.ifBlank { "My Vyapar" } ?: "My Vyapar"
  val inventory = (inventoryState as? UiState.Success)?.data.orEmpty()
  val staff = (staffState as? UiState.Success)?.data.orEmpty()
  val attendance = (attendanceState as? UiState.Success)?.data.orEmpty()
  val khataParties = (khataState as? UiState.Success)?.data.orEmpty()
  val ewayBills = (ewayState as? UiState.Success)?.data.orEmpty()

  var showProfileDialog by remember { mutableStateOf(false) }
  var showWhatsAppComposer by remember { mutableStateOf(false) }

  val totalStockValue = inventory.sumOf { it.quantity * it.sellingPrice }
  val lowStockItems = inventory.filter { it.lowStock }

  val totalReceivable = khataParties.filter { it.netBalance > 0.0 }.sumOf { it.netBalance }
  val totalPayable = khataParties.filter { it.netBalance < 0.0 }.sumOf { -it.netBalance }
  val topDebtor = khataParties.filter { it.netBalance > 0.0 }.maxByOrNull { it.netBalance }

  val todayKey = remember { BusinessCalculators.todayDateKey() }
  val todayAttendance = attendance.filter { it.dateKey == todayKey }
  val presentToday = todayAttendance.count {
    it.statusEnum() == AttendanceStatus.PRESENT || it.statusEnum() == AttendanceStatus.HALF_DAY
  }
  val todayOt = todayAttendance.sumOf { it.overtimeHours }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(20.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.weight(1f),
            ) {
              Surface(
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(48.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Default.Store,
                    contentDescription = "Business store",
                    tint = MaterialTheme.colorScheme.onPrimary,
                  )
                }
              }
              Column {
                Text(
                  text = businessName,
                  style = MaterialTheme.typography.headlineSmall,
                  color = MaterialTheme.colorScheme.onPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = if (!profile?.gstin.isNullOrBlank()) "GSTIN: ${profile.gstin}" else (userEmail ?: "Tap edit to add GSTIN"),
                  style = MonoCodeSmall,
                  color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            Row {
              IconButton(
                onClick = { showProfileDialog = true },
                modifier = Modifier.testTag("edit_profile_button"),
              ) {
                Icon(
                  imageVector = Icons.Default.Edit,
                  contentDescription = "Edit business profile",
                  tint = MaterialTheme.colorScheme.onPrimary,
                )
              }
              IconButton(
                onClick = onSignOut,
                modifier = Modifier.testTag("sign_out_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Logout,
                  contentDescription = "Sign out",
                  tint = MaterialTheme.colorScheme.onPrimary,
                )
              }
            }
          }
        }
      }
    }

    item {
      SectionHeader(
        title = "Business Pulse",
        subtitle = "Live sync across stock, staff, Khata & GST",
      )
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          BentoKpiCard(
            title = "Stock Value",
            value = BusinessCalculators.formatInr(totalStockValue),
            badgeText = if (lowStockItems.isNotEmpty()) "${lowStockItems.size} Low Stock" else "${inventory.size} SKUs",
            badgeBg = if (lowStockItems.isNotEmpty()) WarningAmberBg else CreditGreenBg,
            badgeFg = if (lowStockItems.isNotEmpty()) WarningAmber else CreditGreen,
            icon = Icons.Default.Inventory2,
            modifier = Modifier
              .weight(1f)
              .testTag("kpi_stock_card"),
            onClick = { onNavigateTab(AppTab.STOCK) },
          )
          BentoKpiCard(
            title = "Khata Receivable",
            value = BusinessCalculators.formatInr(totalReceivable),
            badgeText = "Give: ${BusinessCalculators.formatInr(totalPayable)}",
            badgeBg = if (totalPayable > 0) DebitRedBg else CreditGreenBg,
            badgeFg = if (totalPayable > 0) DebitRed else CreditGreen,
            icon = Icons.Default.AccountBalanceWallet,
            modifier = Modifier
              .weight(1f)
              .testTag("kpi_khata_card"),
            onClick = { onNavigateTab(AppTab.KHATA) },
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          BentoKpiCard(
            title = "Attendance Today",
            value = "$presentToday / ${staff.size}",
            badgeText = "OT: ${BusinessCalculators.round2(todayOt)} hrs",
            badgeBg = MaterialTheme.colorScheme.secondaryContainer,
            badgeFg = MaterialTheme.colorScheme.onSecondaryContainer,
            icon = Icons.Default.Badge,
            modifier = Modifier
              .weight(1f)
              .testTag("kpi_staff_card"),
            onClick = { onNavigateTab(AppTab.STAFF) },
          )
          BentoKpiCard(
            title = "E-Way Bills",
            value = "${ewayBills.size}",
            badgeText = "GST & Dispatch",
            badgeBg = MaterialTheme.colorScheme.primaryContainer,
            badgeFg = MaterialTheme.colorScheme.onPrimaryContainer,
            icon = Icons.Default.LocalShipping,
            modifier = Modifier
              .weight(1f)
              .testTag("kpi_eway_card"),
            onClick = { onNavigateTab(AppTab.GST_EWAY) },
          )
        }
      }
    }

    item {
      SectionHeader(
        title = "WhatsApp Notification Hub",
        subtitle = "Instant customer reminders, reorder alerts & custom messages",
        trailing = {
          OutlinedButton(
            onClick = { showWhatsAppComposer = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("whatsapp_custom_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Chat,
              contentDescription = null,
              tint = WhatsAppTeal,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Compose")
          }
        },
      )
    }

    if (lowStockItems.isNotEmpty()) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Default.WarningAmber,
                contentDescription = null,
                tint = WarningAmber,
              )
              Text(
                text = "${lowStockItems.size} item(s) below minimum stock",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
              )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = lowStockItems.take(3).joinToString(", ") { "${it.name} (${it.quantity} ${it.unit})" },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            WhatsAppActionButton(
              label = "Send Supplier Reorder Alert",
              onClick = {
                val targetPhone = lowStockItems.firstOrNull { it.supplierPhone.isNotBlank() }?.supplierPhone
                val msg = WhatsAppHelper.buildLowStockAlertMessage(businessName, lowStockItems)
                WhatsAppHelper.sendWhatsAppNotification(context, targetPhone, msg)
              },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }
    }

    if (topDebtor != null) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Default.NotificationsActive,
                contentDescription = null,
                tint = WhatsAppTeal,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Top Khata Payment Due",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "${topDebtor.name} • ${BusinessCalculators.formatInr(topDebtor.netBalance)}",
                  style = MaterialTheme.typography.titleMedium,
                )
              }
            }
            Spacer(modifier = Modifier.height(12.dp))
            WhatsAppActionButton(
              label = "Send Payment Reminder on WhatsApp",
              onClick = {
                val msg = WhatsAppHelper.buildKhataReminderMessage(businessName, topDebtor)
                WhatsAppHelper.sendWhatsAppNotification(context, topDebtor.phone, msg)
              },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }
    }

    if (lowStockItems.isEmpty() && topDebtor == null) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = WhatsAppContainer.copy(alpha = 0.45f)),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Text(
              text = "All stock & ledgers look healthy",
              style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Use Compose above anytime to send quick WhatsApp updates, or send salary slips, Khata reminders, and E-Way bills straight from their tabs.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }

  if (showProfileDialog) {
    BusinessProfileDialog(
      initial = profile,
      onDismiss = { showProfileDialog = false },
      onSave = { name, gstin, phone, state ->
        onSaveProfile(name, gstin, phone, state)
        showProfileDialog = false
      },
    )
  }

  if (showWhatsAppComposer) {
    WhatsAppComposerDialog(
      businessName = businessName,
      onDismiss = { showWhatsAppComposer = false },
      onSend = { phone, msg ->
        WhatsAppHelper.sendWhatsAppNotification(context, phone, msg)
        showWhatsAppComposer = false
      },
    )
  }
}

@Composable
private fun BentoKpiCard(
  title: String,
  value: String,
  badgeText: String,
  badgeBg: Color,
  badgeFg: Color,
  icon: ImageVector,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = RoundedCornerShape(18.dp),
    modifier = modifier.clickable(onClick = onClick),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = value,
        style = MonoMetricLarge,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(8.dp))
      StatusBadge(
        text = badgeText,
        containerColor = badgeBg,
        contentColor = badgeFg,
      )
    }
  }
}

@Composable
private fun BusinessProfileDialog(
  initial: BusinessProfile?,
  onDismiss: () -> Unit,
  onSave: (String, String, String, String) -> Unit,
) {
  var name by remember { mutableStateOf(initial?.businessName ?: "") }
  var gstin by remember { mutableStateOf(initial?.gstin ?: "") }
  var phone by remember { mutableStateOf(initial?.phone ?: "") }
  var stateName by remember { mutableStateOf(initial?.stateName ?: "Maharashtra") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Business Profile") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Business / Shop Name *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = gstin,
          onValueChange = { gstin = it.uppercase() },
          label = { Text("GSTIN (Optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text("Business WhatsApp Phone") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = stateName,
          onValueChange = { stateName = it },
          label = { Text("Home State") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(name, gstin, phone, stateName) },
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

@Composable
private fun WhatsAppComposerDialog(
  businessName: String,
  onDismiss: () -> Unit,
  onSend: (String, String) -> Unit,
) {
  var phone by remember { mutableStateOf("") }
  var message by remember {
    mutableStateOf("Namaste from $businessName!\n\n")
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Send WhatsApp Notification") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text("Phone Number (leave blank to pick contact)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = message,
          onValueChange = { message = it },
          label = { Text("Notification Message *") },
          minLines = 4,
          maxLines = 6,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSend(phone, message) },
        enabled = message.isNotBlank(),
      ) {
        Text("Open WhatsApp")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
