package com.example.data.repository

import android.content.Context
import com.example.R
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max

class VyaparRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  private fun userDoc(uid: String) = db.collection("users").document(uid)

  private fun <T> Flow<T>.guardFirestoreErrors(
    uid: String,
    operationType: OperationType,
    path: String,
  ): Flow<T> = catch { error ->
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val exceptionToLog = firestoreError ?: (error as? Exception)
    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
      handleFirestoreError(exceptionToLog, operationType, path)
    }
    throw error
  }

  fun observeProfile(userId: String): Flow<BusinessProfile?> = flow {
    val uid = requireUserId()
    check(uid == userId)
    val path = "users/$uid"
    emitAll(
      userDoc(uid)
        .snapshots()
        .map { snap ->
          if (snap.exists()) {
            snap.toObject(BusinessProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else null
        }
        .guardFirestoreErrors(uid, OperationType.GET, path)
    )
  }

  fun observeInventory(userId: String): Flow<List<InventoryItem>> = flow {
    val uid = requireUserId()
    check(uid == userId)
    val path = "users/$uid/inventory"
    emitAll(
      userDoc(uid).collection("inventory")
        .orderBy("name", Query.Direction.ASCENDING)
        .snapshots()
        .map { it.toObjects(InventoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .guardFirestoreErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeStaff(userId: String): Flow<List<StaffMember>> = flow {
    val uid = requireUserId()
    check(uid == userId)
    val path = "users/$uid/staff"
    emitAll(
      userDoc(uid).collection("staff")
        .orderBy("name", Query.Direction.ASCENDING)
        .snapshots()
        .map { it.toObjects(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .guardFirestoreErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeAttendance(userId: String): Flow<List<AttendanceRecord>> = flow {
    val uid = requireUserId()
    check(uid == userId)
    val path = "users/$uid/attendance"
    emitAll(
      userDoc(uid).collection("attendance")
        .snapshots()
        .map { it.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .guardFirestoreErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeKhataParties(userId: String): Flow<List<KhataParty>> = flow {
    val uid = requireUserId()
    check(uid == userId)
    val path = "users/$uid/khata_parties"
    emitAll(
      userDoc(uid).collection("khata_parties")
        .orderBy("name", Query.Direction.ASCENDING)
        .snapshots()
        .map { it.toObjects(KhataParty::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .guardFirestoreErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeKhataEntries(userId: String): Flow<List<KhataEntry>> = flow {
    val uid = requireUserId()
    check(uid == userId)
    val path = "users/$uid/khata_entries"
    emitAll(
      userDoc(uid).collection("khata_entries")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { it.toObjects(KhataEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .guardFirestoreErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeEWayBills(userId: String): Flow<List<EWayBill>> = flow {
    val uid = requireUserId()
    check(uid == userId)
    val path = "users/$uid/eway_bills"
    emitAll(
      userDoc(uid).collection("eway_bills")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { it.toObjects(EWayBill::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .guardFirestoreErrors(uid, OperationType.LIST, path)
    )
  }

  suspend fun saveProfile(
    businessName: String,
    gstin: String,
    phone: String,
    stateName: String,
  ): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      val trimmedName = businessName.trim().take(100)
      require(trimmedName.isNotEmpty()) { "Business name is required" }
      val docRef = userDoc(uid)
      path = docRef.path
      val existingSnap = docRef.get().await()
      if (existingSnap.exists()) {
        docRef.update(
          mapOf(
            "businessName" to trimmedName,
            "gstin" to gstin.trim().uppercase().take(20),
            "phone" to phone.trim().take(20),
            "stateName" to stateName.trim().take(60),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        docRef.set(
          mapOf(
            "userId" to uid,
            "businessName" to trimmedName,
            "gstin" to gstin.trim().uppercase().take(20),
            "phone" to phone.trim().take(20),
            "stateName" to stateName.trim().take(60),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun saveInventoryItem(item: InventoryItem): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inventory"
    return try {
      val uid = requireUserId()
      val name = item.name.trim().take(100)
      val category = item.category.trim().ifEmpty { "General" }.take(50)
      val unit = item.unit.trim().ifEmpty { "pcs" }.take(20)
      require(name.isNotEmpty()) { "Item name is required" }
      require(item.quantity in 0L..10_000_000L) { "Invalid quantity" }
      require(item.minStockLevel in 0L..1_000_000L) { "Invalid min stock level" }
      require(item.costPrice >= 0.0 && item.sellingPrice >= 0.0) { "Prices cannot be negative" }
      require(item.gstRate in 0.0..28.0) { "GST rate must be between 0% and 28%" }

      val colRef = userDoc(uid).collection("inventory")
      if (item.id.isBlank()) {
        val docRef = colRef.document()
        path = docRef.path
        val payload = mapOf(
          "userId" to uid,
          "name" to name,
          "sku" to item.sku.trim().take(40),
          "category" to category,
          "hsnCode" to item.hsnCode.trim().take(16),
          "unit" to unit,
          "quantity" to item.quantity,
          "minStockLevel" to item.minStockLevel,
          "costPrice" to item.costPrice,
          "sellingPrice" to item.sellingPrice,
          "gstRate" to item.gstRate,
          "supplierPhone" to item.supplierPhone.trim().take(20),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        docRef.set(payload).await()
      } else {
        val docRef = colRef.document(item.id)
        path = docRef.path
        docRef.update(
          mapOf(
            "name" to name,
            "sku" to item.sku.trim().take(40),
            "category" to category,
            "hsnCode" to item.hsnCode.trim().take(16),
            "unit" to unit,
            "quantity" to item.quantity,
            "minStockLevel" to item.minStockLevel,
            "costPrice" to item.costPrice,
            "sellingPrice" to item.sellingPrice,
            "gstRate" to item.gstRate,
            "supplierPhone" to item.supplierPhone.trim().take(20),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun adjustStockQuantity(itemId: String, newQuantity: Long): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inventory/$itemId"
    return try {
      val uid = requireUserId()
      require(itemId.isNotBlank())
      val clamped = newQuantity.coerceIn(0L, 10_000_000L)
      val docRef = userDoc(uid).collection("inventory").document(itemId)
      path = docRef.path
      docRef.update(
        mapOf(
          "quantity" to clamped,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteInventoryItem(itemId: String): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inventory/$itemId"
    return try {
      val uid = requireUserId()
      require(itemId.isNotBlank())
      val docRef = userDoc(uid).collection("inventory").document(itemId)
      path = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun saveStaffMember(staff: StaffMember): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/staff"
    return try {
      val uid = requireUserId()
      val name = staff.name.trim().take(80)
      val role = staff.role.trim().ifEmpty { "Staff" }.take(50)
      require(name.isNotEmpty()) { "Staff name is required" }
      require(staff.monthlySalary in 0.0..10_000_000.0) { "Invalid monthly salary" }
      require(staff.workingDaysPerMonth in 1L..31L) { "Working days must be 1..31" }
      require(staff.standardHoursPerDay in 1.0..24.0) { "Standard hours must be 1..24" }
      require(staff.overtimeRatePerHour in 0.0..100_000.0) { "Invalid OT rate" }

      val colRef = userDoc(uid).collection("staff")
      if (staff.id.isBlank()) {
        val docRef = colRef.document()
        path = docRef.path
        docRef.set(
          mapOf(
            "userId" to uid,
            "name" to name,
            "phone" to staff.phone.trim().take(20),
            "role" to role,
            "monthlySalary" to staff.monthlySalary,
            "workingDaysPerMonth" to staff.workingDaysPerMonth,
            "standardHoursPerDay" to staff.standardHoursPerDay,
            "overtimeRatePerHour" to staff.overtimeRatePerHour,
            "active" to staff.active,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        val docRef = colRef.document(staff.id)
        path = docRef.path
        docRef.update(
          mapOf(
            "name" to name,
            "phone" to staff.phone.trim().take(20),
            "role" to role,
            "monthlySalary" to staff.monthlySalary,
            "workingDaysPerMonth" to staff.workingDaysPerMonth,
            "standardHoursPerDay" to staff.standardHoursPerDay,
            "overtimeRatePerHour" to staff.overtimeRatePerHour,
            "active" to staff.active,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteStaffMember(staffId: String): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/staff/$staffId"
    return try {
      val uid = requireUserId()
      require(staffId.isNotBlank())
      val docRef = userDoc(uid).collection("staff").document(staffId)
      path = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun markAttendance(
    staff: StaffMember,
    dateKey: String,
    status: AttendanceStatus,
    overtimeHours: Double,
    note: String = "",
  ): Result<Unit> {
    val recordId = "${staff.id}_$dateKey"
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/attendance/$recordId"
    return try {
      val uid = requireUserId()
      require(staff.id.isNotBlank())
      require(dateKey.length == 10) { "Date must be YYYY-MM-DD" }
      val monthKey = dateKey.substring(0, 7)
      val clampedOt = overtimeHours.coerceIn(0.0, 16.0)
      val docRef = userDoc(uid).collection("attendance").document(recordId)
      path = docRef.path
      val existingSnap = docRef.get().await()
      if (existingSnap.exists()) {
        docRef.update(
          mapOf(
            "staffName" to staff.name.trim().take(80),
            "status" to status.name,
            "overtimeHours" to clampedOt,
            "note" to note.trim().take(200),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        docRef.set(
          mapOf(
            "userId" to uid,
            "staffId" to staff.id,
            "staffName" to staff.name.trim().take(80),
            "dateKey" to dateKey,
            "monthKey" to monthKey,
            "status" to status.name,
            "overtimeHours" to clampedOt,
            "note" to note.trim().take(200),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun saveKhataParty(
    partyId: String,
    name: String,
    phone: String,
    partyType: PartyType,
    note: String,
  ): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/khata_parties"
    return try {
      val uid = requireUserId()
      val trimmedName = name.trim().take(80)
      require(trimmedName.isNotEmpty()) { "Party name is required" }
      val colRef = userDoc(uid).collection("khata_parties")
      if (partyId.isBlank()) {
        val docRef = colRef.document()
        path = docRef.path
        docRef.set(
          mapOf(
            "userId" to uid,
            "name" to trimmedName,
            "phone" to phone.trim().take(20),
            "partyType" to partyType.name,
            "totalGiven" to 0.0,
            "totalGot" to 0.0,
            "note" to note.trim().take(200),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        val docRef = colRef.document(partyId)
        path = docRef.path
        docRef.update(
          mapOf(
            "name" to trimmedName,
            "phone" to phone.trim().take(20),
            "partyType" to partyType.name,
            "note" to note.trim().take(200),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteKhataParty(partyId: String): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/khata_parties/$partyId"
    return try {
      val uid = requireUserId()
      require(partyId.isNotBlank())
      val docRef = userDoc(uid).collection("khata_parties").document(partyId)
      path = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun addKhataEntry(
    party: KhataParty,
    entryType: KhataEntryType,
    amount: Double,
    note: String,
    dateKey: String,
  ): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/khata_entries"
    return try {
      val uid = requireUserId()
      require(party.id.isNotBlank())
      require(amount > 0.0 && amount <= 100_000_000.0) { "Amount must be greater than 0" }
      require(dateKey.length == 10)
      val partyRef = userDoc(uid).collection("khata_parties").document(party.id)
      val entryRef = userDoc(uid).collection("khata_entries").document()
      path = entryRef.path

      val batch = db.batch()
      batch.set(
        entryRef,
        mapOf(
          "userId" to uid,
          "partyId" to party.id,
          "partyName" to party.name.trim().take(80),
          "entryType" to entryType.name,
          "amount" to amount,
          "note" to note.trim().take(200),
          "dateKey" to dateKey,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      val balanceField = if (entryType == KhataEntryType.GAVE) "totalGiven" else "totalGot"
      batch.update(
        partyRef,
        mapOf(
          balanceField to FieldValue.increment(amount),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteKhataEntry(entry: KhataEntry): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/khata_entries/${entry.id}"
    return try {
      val uid = requireUserId()
      require(entry.id.isNotBlank() && entry.partyId.isNotBlank())
      val entryRef = userDoc(uid).collection("khata_entries").document(entry.id)
      val partyRef = userDoc(uid).collection("khata_parties").document(entry.partyId)
      path = entryRef.path

      db.runTransaction { tx ->
        val partySnap = tx.get(partyRef)
        tx.delete(entryRef)
        if (partySnap.exists()) {
          val field = if (entry.entryTypeEnum() == KhataEntryType.GAVE) "totalGiven" else "totalGot"
          val currentVal = partySnap.getDouble(field) ?: 0.0
          val updatedVal = max(0.0, currentVal - entry.amount)
          tx.update(
            partyRef,
            mapOf(
              field to updatedVal,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
        }
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun createEWayBill(bill: EWayBill): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/eway_bills"
    return try {
      val uid = requireUserId()
      require(bill.billNumber.isNotBlank()) { "Bill number required" }
      require(bill.invoiceNumber.isNotBlank()) { "Invoice number required" }
      require(bill.supplierName.isNotBlank()) { "Supplier name required" }
      require(bill.recipientName.isNotBlank()) { "Recipient name required" }
      require(bill.fromPlace.isNotBlank() && bill.toPlace.isNotBlank()) { "Route places required" }
      require(bill.itemDescription.isNotBlank()) { "Item description required" }
      require(bill.quantity >= 1L) { "Quantity must be at least 1" }
      require(bill.distanceKm in 0L..10_000L) { "Distance must be 0..10,000 km" }

      val docRef = userDoc(uid).collection("eway_bills").document()
      path = docRef.path
      docRef.set(
        mapOf(
          "userId" to uid,
          "billNumber" to bill.billNumber.trim().take(40),
          "invoiceNumber" to bill.invoiceNumber.trim().take(40),
          "invoiceDate" to bill.invoiceDate.trim().take(20),
          "supplierName" to bill.supplierName.trim().take(100),
          "supplierGstin" to bill.supplierGstin.trim().uppercase().take(20),
          "recipientName" to bill.recipientName.trim().take(100),
          "recipientGstin" to bill.recipientGstin.trim().uppercase().take(20),
          "recipientPhone" to bill.recipientPhone.trim().take(20),
          "fromPlace" to bill.fromPlace.trim().take(80),
          "toPlace" to bill.toPlace.trim().take(80),
          "distanceKm" to bill.distanceKm,
          "transportMode" to bill.transportMode,
          "vehicleNumber" to bill.vehicleNumber.trim().uppercase().take(30),
          "hsnCode" to bill.hsnCode.trim().take(16),
          "itemDescription" to bill.itemDescription.trim().take(150),
          "quantity" to bill.quantity,
          "supplyType" to bill.supplyType,
          "taxableValue" to bill.taxableValue,
          "gstRate" to bill.gstRate,
          "cgstAmount" to bill.cgstAmount,
          "sgstAmount" to bill.sgstAmount,
          "igstAmount" to bill.igstAmount,
          "totalValue" to bill.totalValue,
          "status" to EWayStatus.GENERATED.name,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateEWayBillStatus(
    billId: String,
    newStatus: EWayStatus,
    vehicleNumber: String,
  ): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/eway_bills/$billId"
    return try {
      val uid = requireUserId()
      require(billId.isNotBlank())
      val docRef = userDoc(uid).collection("eway_bills").document(billId)
      path = docRef.path
      docRef.update(
        mapOf(
          "status" to newStatus.name,
          "vehicleNumber" to vehicleNumber.trim().uppercase().take(30),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteEWayBill(billId: String): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/eway_bills/$billId"
    return try {
      val uid = requireUserId()
      require(billId.isNotBlank())
      val docRef = userDoc(uid).collection("eway_bills").document(billId)
      path = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }
}
