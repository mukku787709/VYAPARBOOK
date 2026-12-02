package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class BusinessProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val businessName: String = "My Business",
  val gstin: String = "",
  val phone: String = "",
  val stateName: String = "Maharashtra",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class InventoryItem(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val sku: String = "",
  val category: String = "General",
  val hsnCode: String = "",
  val unit: String = "pcs",
  val quantity: Long = 0L,
  val minStockLevel: Long = 5L,
  val costPrice: Double = 0.0,
  val sellingPrice: Double = 0.0,
  val gstRate: Double = 18.0,
  val supplierPhone: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val lowStock: Boolean
    get() = quantity <= minStockLevel
}

enum class AttendanceStatus(val label: String, val shortCode: String) {
  PRESENT("Present", "P"),
  HALF_DAY("Half Day", "HD"),
  LEAVE("Leave", "L"),
  ABSENT("Absent", "A");

  companion object {
    fun safeValueOf(raw: String): AttendanceStatus =
      entries.firstOrNull { it.name == raw } ?: PRESENT
  }
}

@Keep
@IgnoreExtraProperties
data class StaffMember(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val phone: String = "",
  val role: String = "Staff",
  val monthlySalary: Double = 0.0,
  val workingDaysPerMonth: Long = 26L,
  val standardHoursPerDay: Double = 8.0,
  val overtimeRatePerHour: Double = 0.0,
  val active: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val staffId: String = "",
  val staffName: String = "",
  val dateKey: String = "",
  val monthKey: String = "",
  val status: String = AttendanceStatus.PRESENT.name,
  val overtimeHours: Double = 0.0,
  val note: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun statusEnum(): AttendanceStatus = AttendanceStatus.safeValueOf(status)
}

enum class PartyType(val label: String) {
  CUSTOMER("Customer"),
  SUPPLIER("Supplier");

  companion object {
    fun safeValueOf(raw: String): PartyType =
      entries.firstOrNull { it.name == raw } ?: CUSTOMER
  }
}

enum class KhataEntryType(val label: String) {
  GAVE("You Gave"),
  GOT("You Got");

  companion object {
    fun safeValueOf(raw: String): KhataEntryType =
      entries.firstOrNull { it.name == raw } ?: GAVE
  }
}

@Keep
@IgnoreExtraProperties
data class KhataParty(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val phone: String = "",
  val partyType: String = PartyType.CUSTOMER.name,
  val totalGiven: Double = 0.0,
  val totalGot: Double = 0.0,
  val note: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun partyTypeEnum(): PartyType = PartyType.safeValueOf(partyType)

  // Positive => Customer owes you (You will get); Negative => You owe (You will give)
  val netBalance: Double
    get() = totalGiven - totalGot
}

@Keep
@IgnoreExtraProperties
data class KhataEntry(
  @DocumentId val id: String = "",
  val userId: String = "",
  val partyId: String = "",
  val partyName: String = "",
  val entryType: String = KhataEntryType.GAVE.name,
  val amount: Double = 0.0,
  val note: String = "",
  val dateKey: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun entryTypeEnum(): KhataEntryType = KhataEntryType.safeValueOf(entryType)
}

enum class TransportMode(val label: String) {
  ROAD("Road"),
  RAIL("Rail"),
  AIR("Air"),
  SHIP("Ship");

  companion object {
    fun safeValueOf(raw: String): TransportMode =
      entries.firstOrNull { it.name == raw } ?: ROAD
  }
}

enum class SupplyType(val label: String) {
  INTRA("Intra-State (CGST + SGST)"),
  INTER("Inter-State (IGST)");

  companion object {
    fun safeValueOf(raw: String): SupplyType =
      entries.firstOrNull { it.name == raw } ?: INTRA
  }
}

enum class EWayStatus(val label: String) {
  GENERATED("Generated"),
  IN_TRANSIT("In Transit"),
  DELIVERED("Delivered"),
  CANCELLED("Cancelled");

  companion object {
    fun safeValueOf(raw: String): EWayStatus =
      entries.firstOrNull { it.name == raw } ?: GENERATED
  }
}

@Keep
@IgnoreExtraProperties
data class EWayBill(
  @DocumentId val id: String = "",
  val userId: String = "",
  val billNumber: String = "",
  val invoiceNumber: String = "",
  val invoiceDate: String = "",
  val supplierName: String = "",
  val supplierGstin: String = "",
  val recipientName: String = "",
  val recipientGstin: String = "",
  val recipientPhone: String = "",
  val fromPlace: String = "",
  val toPlace: String = "",
  val distanceKm: Long = 0L,
  val transportMode: String = TransportMode.ROAD.name,
  val vehicleNumber: String = "",
  val hsnCode: String = "",
  val itemDescription: String = "",
  val quantity: Long = 1L,
  val supplyType: String = SupplyType.INTRA.name,
  val taxableValue: Double = 0.0,
  val gstRate: Double = 18.0,
  val cgstAmount: Double = 0.0,
  val sgstAmount: Double = 0.0,
  val igstAmount: Double = 0.0,
  val totalValue: Double = 0.0,
  val status: String = EWayStatus.GENERATED.name,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun transportModeEnum(): TransportMode = TransportMode.safeValueOf(transportMode)
  fun supplyTypeEnum(): SupplyType = SupplyType.safeValueOf(supplyType)
  fun statusEnum(): EWayStatus = EWayStatus.safeValueOf(status)
}
