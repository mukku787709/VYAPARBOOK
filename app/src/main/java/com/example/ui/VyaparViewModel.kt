package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.BusinessProfile
import com.example.data.model.EWayBill
import com.example.data.model.EWayStatus
import com.example.data.model.InventoryItem
import com.example.data.model.KhataEntry
import com.example.data.model.KhataEntryType
import com.example.data.model.KhataParty
import com.example.data.model.PartyType
import com.example.data.model.StaffMember
import com.example.data.model.SupplyType
import com.example.data.model.UiState
import com.example.data.repository.VyaparRepository
import com.example.util.BusinessCalculators
import com.example.util.GstBreakdown
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EWayBillDraft(
  val itemDescription: String = "",
  val hsnCode: String = "",
  val quantity: Int = 1,
  val taxableValue: Double = 0.0,
  val gstRate: Double = 18.0,
  val supplyType: SupplyType = SupplyType.INTRA,
)

class VyaparViewModel(
  private val repository: VyaparRepository,
  private val currentUserId: String,
) : ViewModel() {

  private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $label", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load $label"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val profileState: StateFlow<UiState<BusinessProfile?>> =
    repository.observeProfile(currentUserId).toUiState("business profile")

  val inventoryState: StateFlow<UiState<List<InventoryItem>>> =
    repository.observeInventory(currentUserId).toUiState("inventory")

  val staffState: StateFlow<UiState<List<StaffMember>>> =
    repository.observeStaff(currentUserId).toUiState("staff")

  val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
    repository.observeAttendance(currentUserId).toUiState("attendance")

  val khataPartiesState: StateFlow<UiState<List<KhataParty>>> =
    repository.observeKhataParties(currentUserId).toUiState("Khata parties")

  val khataEntriesState: StateFlow<UiState<List<KhataEntry>>> =
    repository.observeKhataEntries(currentUserId).toUiState("Khata entries")

  val ewayBillsState: StateFlow<UiState<List<EWayBill>>> =
    repository.observeEWayBills(currentUserId).toUiState("E-Way bills")

  private val _selectedDateKey = MutableStateFlow(BusinessCalculators.todayDateKey())
  val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

  private val _selectedMonthKey = MutableStateFlow(BusinessCalculators.currentMonthKey())
  val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

  private val _ewayDraft = MutableStateFlow<EWayBillDraft?>(null)
  val ewayDraft: StateFlow<EWayBillDraft?> = _ewayDraft.asStateFlow()

  private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

  fun shiftSelectedDate(deltaDays: Int) {
    val next = BusinessCalculators.shiftDateKey(_selectedDateKey.value, deltaDays)
    _selectedDateKey.value = next
    _selectedMonthKey.value = next.substring(0, 7)
  }

  fun setTodayDate() {
    _selectedDateKey.value = BusinessCalculators.todayDateKey()
    _selectedMonthKey.value = BusinessCalculators.currentMonthKey()
  }

  fun shiftSelectedMonth(deltaMonths: Int) {
    _selectedMonthKey.value = BusinessCalculators.shiftMonthKey(_selectedMonthKey.value, deltaMonths)
  }

  fun prepareEWayFromGst(breakdown: GstBreakdown, description: String = "Taxable Goods", hsn: String = "") {
    _ewayDraft.value = EWayBillDraft(
      itemDescription = description,
      hsnCode = hsn,
      quantity = breakdown.quantity,
      taxableValue = breakdown.taxableValue,
      gstRate = breakdown.gstRate,
      supplyType = if (breakdown.interState) SupplyType.INTER else SupplyType.INTRA,
    )
  }

  fun clearEWayDraft() {
    _ewayDraft.value = null
  }

  fun saveProfile(businessName: String, gstin: String, phone: String, stateName: String) {
    viewModelScope.launch {
      repository.saveProfile(businessName, gstin, phone, stateName)
        .onSuccess { _toastMessages.tryEmit("Business profile saved") }
        .onFailure { _toastMessages.tryEmit(it.message ?: "Failed to save profile") }
    }
  }

  fun saveInventoryItem(item: InventoryItem) {
    viewModelScope.launch {
      repository.saveInventoryItem(item)
        .onSuccess { _toastMessages.tryEmit(if (item.id.isBlank()) "Stock item added" else "Stock item updated") }
        .onFailure { _toastMessages.tryEmit(it.message ?: "Failed to save stock item") }
    }
  }

  fun adjustStockQuantity(item: InventoryItem, delta: Long) {
    val nextQty = (item.quantity + delta).coerceAtLeast(0L)
    viewModelScope.launch {
      repository.adjustStockQuantity(item.id, nextQty)
        .onFailure { _toastMessages.tryEmit(it.message ?: "Failed to update stock") }
    }
  }

  fun deleteInventoryItem(itemId: String) {
    viewModelScope.launch {
      repository.deleteInventoryItem(itemId)
        .onSuccess { _toastMessages.tryEmit("Item removed") }
        .onFailure { _toastMessages.tryEmit(it.message ?: "Failed to delete item") }
    }
  }

  fun saveStaffMember(staff: StaffMember) {
    viewModelScope.launch {
      repository.saveStaffMember(staff)
        .onSuccess { _toastMessages.tryEmit(if (staff.id.isBlank()) "Staff member added" else "Staff updated") }
        .onFailure { _toastMessages.tryEmit(it.message ?: "Failed to save staff") }
    }
  }

  fun deleteStaffMember(staffId: String) {
    viewModelScope.launch {
      repository.deleteStaffMember(staffId)
        .onSuccess { _toastMessages.tryEmit("Staff removed") }
        .onFailure { _toastMessages.tryEmit(it.message ?: "Failed to remove staff") }
    }
  }

  fun markAttendance(
    staff: StaffMember,
    dateKey: String,
    status: AttendanceStatus,
    overtimeHours: Double,
    note: String = "",
  ) {
    viewModelScope.launch {
      repository.markAttendance(staff, dateKey, status, overtimeHours, note)
        .onFailure { _toastMessages.tryEmit(it.message ?: "Failed to mark attendance") }
    }
  }

  fun saveKhataParty(
    partyId: String,
    name: String,
    phone: String,
    partyType: PartyType,
    note: String,
  ) {
    viewModelScope.launch {
      repository.saveKhataParty(partyId, name, phone, partyType, note)
        .onSuccess { _toastMessages.tryEmit(if (partyId.isBlank()) "Khata party added" else "Party updated") }
        .onFailure { _toastMessages.tryEmit(it.message ?: "Failed to save Khata party") }
    }
  }

  fun deleteKhataParty(partyId: String) {
    viewModelScope.launch {
      repository.deleteKhataParty(partyId)
        .onSuccess { _toastMessages.tryEmit("Khata party deleted") }
        .onFailure { _toastMessages.tryEmit(it.message ?: "Failed to delete party") }
    }
  }

  fun addKhataEntry(
    party: KhataParty,
    entryType: KhataEntryType,
    amount: Double,
    note: String,
    dateKey: String = BusinessCalculators.todayDateKey(),
  ) {
    viewModelScope.launch {
      repository.addKhataEntry(party, entryType, amount, note, dateKey)
        .onSuccess { _toastMessages.tryEmit("Entry recorded") }
        .onFailure { _toastMessages.tryEmit(it.message ?: "Failed to record entry") }
    }
  }

  fun deleteKhataEntry(entry: KhataEntry) {
    viewModelScope.launch {
      repository.deleteKhataEntry(entry)
        .onSuccess { _toastMessages.tryEmit("Entry deleted") }
        .onFailure { _toastMessages.tryEmit(it.message ?: "Failed to delete entry") }
    }
  }

  fun createEWayBill(bill: EWayBill) {
    viewModelScope.launch {
      repository.createEWayBill(bill)
        .onSuccess {
          _ewayDraft.value = null
          _toastMessages.tryEmit("E-Way Bill ${bill.billNumber} generated")
        }
        .onFailure { _toastMessages.tryEmit(it.message ?: "Failed to generate E-Way Bill") }
    }
  }

  fun updateEWayBillStatus(billId: String, newStatus: EWayStatus, vehicleNumber: String) {
    viewModelScope.launch {
      repository.updateEWayBillStatus(billId, newStatus, vehicleNumber)
        .onSuccess { _toastMessages.tryEmit("Status updated to ${newStatus.label}") }
        .onFailure { _toastMessages.tryEmit(it.message ?: "Failed to update status") }
    }
  }

  fun deleteEWayBill(billId: String) {
    viewModelScope.launch {
      repository.deleteEWayBill(billId)
        .onSuccess { _toastMessages.tryEmit("E-Way Bill removed") }
        .onFailure { _toastMessages.tryEmit(it.message ?: "Failed to remove E-Way Bill") }
    }
  }

  private companion object {
    const val TAG = "VyaparVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
