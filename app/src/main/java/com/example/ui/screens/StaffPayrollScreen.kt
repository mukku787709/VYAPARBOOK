package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.StaffMember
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
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.util.BusinessCalculators
import com.example.util.WhatsAppHelper

@Composable
fun StaffPayrollScreen(
  businessName: String,
  staffState: UiState<List<StaffMember>>,
  attendanceState: UiState<List<AttendanceRecord>>,
  selectedDateKey: String,
  selectedMonthKey: String,
  onShiftDate: (Int) -> Unit,
  onTodayDate: () -> Unit,
  onShiftMonth: (Int) -> Unit,
  onMarkAttendance: (StaffMember, String, AttendanceStatus, Double) -> Unit,
  onSaveStaff: (StaffMember) -> Unit,
  onDeleteStaff: (String) -> Unit,
) {
  val context = LocalContext.current
  var subTab by remember { mutableIntStateOf(0) }
  var editingStaff by remember { mutableStateOf<StaffMember?>(null) }
  var showStaffDialog by remember { mutableStateOf(false) }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editingStaff = null
          showStaffDialog = true
        },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("add_staff_fab"),
      ) {
        Icon(Icons.Default.Add, contentDescription = "Add Staff Member")
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      TabRow(selectedTabIndex = subTab) {
        Tab(selected = subTab == 0, onClick = { subTab = 0 }, text = { Text("Marksheet") })
        Tab(selected = subTab == 1, onClick = { subTab = 1 }, text = { Text("Salary & OT") })
        Tab(selected = subTab == 2, onClick = { subTab = 2 }, text = { Text("Roster") })
      }

      when {
        staffState is UiState.Loading || attendanceState is UiState.Loading -> LoadingStateBox()
        staffState is UiState.Error -> Column(Modifier.padding(16.dp)) { ErrorBanner(staffState.message) }
        attendanceState is UiState.Error -> Column(Modifier.padding(16.dp)) { ErrorBanner(attendanceState.message) }
        staffState is UiState.Success && attendanceState is UiState.Success -> {
          val staffList = staffState.data
          val records = attendanceState.data

          if (staffList.isEmpty()) {
            Column(Modifier.padding(16.dp)) {
              EmptyStateCard(
                icon = Icons.Default.Badge,
                title = "No staff members added",
                message = "Add your team members with monthly salary and overtime hourly rate to mark attendance and auto-calculate payroll.",
                actionLabel = "Add First Staff",
                onAction = {
                  editingStaff = null
                  showStaffDialog = true
                },
              )
            }
          } else {
            when (subTab) {
              0 -> AttendanceMarksheetTab(
                staffList = staffList,
                records = records,
                selectedDateKey = selectedDateKey,
                onShiftDate = onShiftDate,
                onTodayDate = onTodayDate,
                onMarkAttendance = onMarkAttendance,
              )

              1 -> SalaryAndOvertimeTab(
                businessName = businessName,
                staffList = staffList,
                records = records,
                selectedMonthKey = selectedMonthKey,
                onShiftMonth = onShiftMonth,
                onSendWhatsAppSlip = { staff, payroll, monthLabel ->
                  val msg = WhatsAppHelper.buildSalarySlipMessage(businessName, staff, payroll, monthLabel)
                  WhatsAppHelper.sendWhatsAppNotification(context, staff.phone, msg)
                },
              )

              else -> StaffRosterTab(
                staffList = staffList,
                onEdit = {
                  editingStaff = it
                  showStaffDialog = true
                },
                onDelete = { onDeleteStaff(it.id) },
              )
            }
          }
        }
      }
    }
  }

  if (showStaffDialog) {
    StaffMemberDialog(
      initial = editingStaff,
      onDismiss = { showStaffDialog = false },
      onSave = {
        onSaveStaff(it)
        showStaffDialog = false
      },
    )
  }
}

@Composable
private fun AttendanceMarksheetTab(
  staffList: List<StaffMember>,
  records: List<AttendanceRecord>,
  selectedDateKey: String,
  onShiftDate: (Int) -> Unit,
  onTodayDate: () -> Unit,
  onMarkAttendance: (StaffMember, String, AttendanceStatus, Double) -> Unit,
) {
  val dayMap = remember(records, selectedDateKey) {
    records.filter { it.dateKey == selectedDateKey }.associateBy { it.staffId }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = { onShiftDate(-1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day")
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = BusinessCalculators.formatDisplayDate(selectedDateKey),
              style = MaterialTheme.typography.titleMedium,
            )
            TextButton(onClick = onTodayDate) {
              Text("Jump to Today", style = MaterialTheme.typography.labelSmall)
            }
          }
          IconButton(onClick = { onShiftDate(1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
          }
        }
      }
    }

    items(staffList, key = { it.id }) { staff ->
      val rec = dayMap[staff.id]
      val currentStatus = rec?.statusEnum()
      val currentOt = rec?.overtimeHours ?: 0.0

      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(staff.name, style = MaterialTheme.typography.titleMedium)
              Text(
                staff.role,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (currentStatus != null) {
              val (bg, fg) = when (currentStatus) {
                AttendanceStatus.PRESENT -> CreditGreenBg to CreditGreen
                AttendanceStatus.HALF_DAY -> WarningAmberBg to WarningAmber
                AttendanceStatus.LEAVE -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                AttendanceStatus.ABSENT -> DebitRedBg to DebitRed
              }
              StatusBadge(currentStatus.label, bg, fg)
            } else {
              StatusBadge("UNMARKED", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            AttendanceStatus.entries.forEach { st ->
              val selected = currentStatus == st
              FilterChip(
                selected = selected,
                onClick = { onMarkAttendance(staff, selectedDateKey, st, currentOt) },
                label = { Text(st.shortCode, fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primary,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.weight(1f),
              )
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Overtime Hours",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant,
              shape = RoundedCornerShape(12.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                  onClick = {
                    val nextOt = (currentOt - 0.5).coerceAtLeast(0.0)
                    onMarkAttendance(staff, selectedDateKey, currentStatus ?: AttendanceStatus.PRESENT, nextOt)
                  },
                  enabled = currentOt > 0.0,
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(Icons.Default.Remove, contentDescription = "Decrease overtime")
                }
                Text(
                  text = "${BusinessCalculators.round2(currentOt)} h",
                  style = MonoMetricMedium,
                  modifier = Modifier.padding(horizontal = 8.dp),
                )
                IconButton(
                  onClick = {
                    val nextOt = (currentOt + 0.5).coerceAtMost(16.0)
                    onMarkAttendance(staff, selectedDateKey, currentStatus ?: AttendanceStatus.PRESENT, nextOt)
                  },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(Icons.Default.Add, contentDescription = "Increase overtime")
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SalaryAndOvertimeTab(
  businessName: String,
  staffList: List<StaffMember>,
  records: List<AttendanceRecord>,
  selectedMonthKey: String,
  onShiftMonth: (Int) -> Unit,
  onSendWhatsAppSlip: (StaffMember, com.example.util.PayrollSummary, String) -> Unit,
) {
  val monthLabel = BusinessCalculators.formatDisplayMonth(selectedMonthKey)
  val summaries = remember(staffList, records, selectedMonthKey) {
    staffList.map { it to BusinessCalculators.calculateMonthlyPayroll(it, records, selectedMonthKey) }
  }
  val totalPayroll = summaries.sumOf { it.second.netPayable }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(onClick = { onShiftMonth(-1) }) {
              Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Previous month",
                tint = MaterialTheme.colorScheme.onPrimary,
              )
            }
            Text(
              text = monthLabel,
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            IconButton(onClick = { onShiftMonth(1) }) {
              Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Next month",
                tint = MaterialTheme.colorScheme.onPrimary,
              )
            }
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Total Payable Payroll",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
          )
          Text(
            text = BusinessCalculators.formatInr(totalPayroll, true),
            style = MonoMetricLarge,
            color = MaterialTheme.colorScheme.onPrimary,
          )
        }
      }
    }

    items(summaries, key = { it.first.id }) { (staff, payroll) ->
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
              Text(staff.name, style = MaterialTheme.typography.titleMedium)
              Text(
                "${staff.role} • Base ${BusinessCalculators.formatInr(staff.monthlySalary)}/mo",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = BusinessCalculators.formatInr(payroll.netPayable, true),
              style = MonoMetricLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }

          Spacer(modifier = Modifier.height(10.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            StatusBadge("P: ${payroll.presentDays}", CreditGreenBg, CreditGreen)
            StatusBadge("HD: ${payroll.halfDays}", WarningAmberBg, WarningAmber)
            StatusBadge("L: ${payroll.leaveDays}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
            StatusBadge("A: ${payroll.absentDays}", DebitRedBg, DebitRed)
          }

          Spacer(modifier = Modifier.height(10.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("Base Earned (${payroll.effectiveDays}d)", style = MaterialTheme.typography.bodySmall)
            Text(BusinessCalculators.formatInr(payroll.basePay, true), style = MonoMetricMedium)
          }
          Spacer(modifier = Modifier.height(4.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              "Overtime (${payroll.totalOvertimeHours}h @ ${BusinessCalculators.formatInr(payroll.effectiveOvertimeRate)}/h)",
              style = MaterialTheme.typography.bodySmall,
            )
            Text(BusinessCalculators.formatInr(payroll.overtimePay, true), style = MonoMetricMedium, color = CreditGreen)
          }

          Spacer(modifier = Modifier.height(12.dp))

          WhatsAppActionButton(
            label = "Send Salary Slip on WhatsApp",
            onClick = { onSendWhatsAppSlip(staff, payroll, monthLabel) },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }
  }
}

@Composable
private fun StaffRosterTab(
  staffList: List<StaffMember>,
  onEdit: (StaffMember) -> Unit,
  onDelete: (StaffMember) -> Unit,
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    items(staffList, key = { it.id }) { staff ->
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(staff.name, style = MaterialTheme.typography.titleMedium)
            Text(
              "${staff.role}${if (staff.phone.isNotBlank()) " • ${staff.phone}" else ""}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              "Salary: ${BusinessCalculators.formatInr(staff.monthlySalary)} (${staff.workingDaysPerMonth}d) • OT: ${BusinessCalculators.formatInr(staff.overtimeRatePerHour)}/hr",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Row {
            IconButton(onClick = { onEdit(staff) }, modifier = Modifier.size(48.dp)) {
              Icon(Icons.Default.Edit, contentDescription = "Edit staff")
            }
            IconButton(onClick = { onDelete(staff) }, modifier = Modifier.size(48.dp)) {
              Icon(Icons.Default.DeleteOutline, contentDescription = "Delete staff", tint = MaterialTheme.colorScheme.error)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StaffMemberDialog(
  initial: StaffMember?,
  onDismiss: () -> Unit,
  onSave: (StaffMember) -> Unit,
) {
  var name by remember { mutableStateOf(initial?.name ?: "") }
  var phone by remember { mutableStateOf(initial?.phone ?: "") }
  var role by remember { mutableStateOf(initial?.role ?: "Sales Executive") }
  var salaryText by remember { mutableStateOf(if (initial != null) initial.monthlySalary.toString() else "15000") }
  var workingDaysText by remember { mutableStateOf((initial?.workingDaysPerMonth ?: 26L).toString()) }
  var stdHoursText by remember { mutableStateOf((initial?.standardHoursPerDay ?: 8.0).toString()) }
  var otRateText by remember { mutableStateOf(if (initial != null) initial.overtimeRatePerHour.toString() else "100") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "Add Staff Member" else "Edit Staff Member") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Full Name *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = role,
          onValueChange = { role = it },
          label = { Text("Role / Designation *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text("WhatsApp Phone") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = salaryText,
            onValueChange = { salaryText = it },
            label = { Text("Monthly Salary ₹") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = workingDaysText,
            onValueChange = { workingDaysText = it.filter { c -> c.isDigit() } },
            label = { Text("Days/Month") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(0.8f),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = stdHoursText,
            onValueChange = { stdHoursText = it },
            label = { Text("Std Hrs/Day") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = otRateText,
            onValueChange = { otRateText = it },
            label = { Text("OT Rate ₹/Hr") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            (initial ?: StaffMember()).copy(
              name = name.trim(),
              phone = phone.trim(),
              role = role.trim().ifEmpty { "Staff" },
              monthlySalary = (salaryText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
              workingDaysPerMonth = (workingDaysText.toLongOrNull() ?: 26L).coerceIn(1L, 31L),
              standardHoursPerDay = (stdHoursText.toDoubleOrNull() ?: 8.0).coerceIn(1.0, 24.0),
              overtimeRatePerHour = (otRateText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
              active = true,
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
