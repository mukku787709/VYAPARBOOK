package com.example.util

import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.StaffMember
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToLong

data class GstBreakdown(
  val unitPrice: Double,
  val quantity: Int,
  val grossBeforeDiscount: Double,
  val discountAmount: Double,
  val taxableValue: Double,
  val gstRate: Double,
  val cgstAmount: Double,
  val sgstAmount: Double,
  val igstAmount: Double,
  val totalGst: Double,
  val grandTotal: Double,
  val interState: Boolean,
  val inclusive: Boolean,
)

data class PayrollSummary(
  val staffId: String,
  val presentDays: Int,
  val halfDays: Int,
  val leaveDays: Int,
  val absentDays: Int,
  val effectiveDays: Double,
  val dailyRate: Double,
  val basePay: Double,
  val totalOvertimeHours: Double,
  val effectiveOvertimeRate: Double,
  val overtimePay: Double,
  val netPayable: Double,
)

object BusinessCalculators {
  private val inrLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()

  private val inrFormatter = NumberFormat.getCurrencyInstance(inrLocale).apply {
    maximumFractionDigits = 2
    minimumFractionDigits = 0
  }

  private val inrPreciseFormatter = NumberFormat.getCurrencyInstance(inrLocale).apply {
    maximumFractionDigits = 2
    minimumFractionDigits = 2
  }

  fun formatInr(amount: Double, alwaysShowDecimals: Boolean = false): String {
    val clean = if (amount.isNaN() || amount.isInfinite()) 0.0 else amount
    return if (alwaysShowDecimals) inrPreciseFormatter.format(clean) else inrFormatter.format(clean)
  }

  fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

  fun calculateGst(
    amount: Double,
    gstRate: Double,
    inclusive: Boolean,
    interState: Boolean,
    quantity: Int = 1,
    discountPercent: Double = 0.0,
  ): GstBreakdown {
    val safeQty = max(1, quantity)
    val safeAmount = max(0.0, amount)
    val safeRate = gstRate.coerceIn(0.0, 28.0)
    val safeDiscount = discountPercent.coerceIn(0.0, 100.0)

    val gross = safeAmount * safeQty
    val discountAmt = gross * (safeDiscount / 100.0)
    val netEntered = max(0.0, gross - discountAmt)

    val taxable: Double
    val totalGst: Double
    val grandTotal: Double

    if (inclusive) {
      taxable = if (safeRate > 0.0) netEntered / (1.0 + safeRate / 100.0) else netEntered
      totalGst = netEntered - taxable
      grandTotal = netEntered
    } else {
      taxable = netEntered
      totalGst = taxable * (safeRate / 100.0)
      grandTotal = taxable + totalGst
    }

    val cgst = if (interState) 0.0 else totalGst / 2.0
    val sgst = if (interState) 0.0 else totalGst / 2.0
    val igst = if (interState) totalGst else 0.0

    return GstBreakdown(
      unitPrice = round2(safeAmount),
      quantity = safeQty,
      grossBeforeDiscount = round2(gross),
      discountAmount = round2(discountAmt),
      taxableValue = round2(taxable),
      gstRate = safeRate,
      cgstAmount = round2(cgst),
      sgstAmount = round2(sgst),
      igstAmount = round2(igst),
      totalGst = round2(totalGst),
      grandTotal = round2(grandTotal),
      interState = interState,
      inclusive = inclusive,
    )
  }

  fun calculateMonthlyPayroll(
    staff: StaffMember,
    allRecords: List<AttendanceRecord>,
    monthKey: String,
  ): PayrollSummary {
    val staffMonthRecords = allRecords.filter { it.staffId == staff.id && it.monthKey == monthKey }
    var present = 0
    var half = 0
    var leave = 0
    var absent = 0
    var otHours = 0.0

    for (rec in staffMonthRecords) {
      when (rec.statusEnum()) {
        AttendanceStatus.PRESENT -> present++
        AttendanceStatus.HALF_DAY -> half++
        AttendanceStatus.LEAVE -> leave++
        AttendanceStatus.ABSENT -> absent++
      }
      otHours += max(0.0, rec.overtimeHours)
    }

    val workingDays = max(1L, staff.workingDaysPerMonth).toDouble()
    val dailyRate = staff.monthlySalary / workingDays
    val effectiveDays = present + (half * 0.5)
    val basePay = effectiveDays * dailyRate

    val fallbackHourly = dailyRate / max(1.0, staff.standardHoursPerDay)
    val otRate = if (staff.overtimeRatePerHour > 0.0) staff.overtimeRatePerHour else fallbackHourly
    val otPay = otHours * otRate

    return PayrollSummary(
      staffId = staff.id,
      presentDays = present,
      halfDays = half,
      leaveDays = leave,
      absentDays = absent,
      effectiveDays = effectiveDays,
      dailyRate = round2(dailyRate),
      basePay = round2(basePay),
      totalOvertimeHours = round2(otHours),
      effectiveOvertimeRate = round2(otRate),
      overtimePay = round2(otPay),
      netPayable = round2(basePay + otPay),
    )
  }

  fun ewayValidityDays(distanceKm: Long): Int {
    if (distanceKm <= 0L) return 1
    return ceil(distanceKm / 200.0).toInt().coerceAtLeast(1)
  }

  fun generateEWayBillNumber(): String {
    val cal = Calendar.getInstance()
    val year = cal.get(Calendar.YEAR)
    val suffix = (System.currentTimeMillis() % 100000L).toString().padStart(5, '0')
    return "EWB-$year-$suffix"
  }

  fun todayDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)

  fun currentMonthKey(): String =
    SimpleDateFormat("yyyy-MM", Locale.US).format(Calendar.getInstance().time)

  fun shiftDateKey(dateKey: String, deltaDays: Int): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val cal = Calendar.getInstance()
    runCatching { fmt.parse(dateKey)?.let { cal.time = it } }
    cal.add(Calendar.DAY_OF_MONTH, deltaDays)
    return fmt.format(cal.time)
  }

  fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
    val fmt = SimpleDateFormat("yyyy-MM", Locale.US)
    val cal = Calendar.getInstance()
    runCatching { fmt.parse(monthKey)?.let { cal.time = it } }
    cal.add(Calendar.MONTH, deltaMonths)
    return fmt.format(cal.time)
  }

  fun formatDisplayDate(dateKey: String): String {
    val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val outFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
    return runCatching { inFmt.parse(dateKey)?.let { outFmt.format(it) } }.getOrNull() ?: dateKey
  }

  fun formatDisplayMonth(monthKey: String): String {
    val inFmt = SimpleDateFormat("yyyy-MM", Locale.US)
    val outFmt = SimpleDateFormat("MMMM yyyy", Locale.US)
    return runCatching { inFmt.parse(monthKey)?.let { outFmt.format(it) } }.getOrNull() ?: monthKey
  }
}
