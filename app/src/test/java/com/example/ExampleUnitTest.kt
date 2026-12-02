package com.example

import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.StaffMember
import com.example.util.BusinessCalculators
import com.example.util.WhatsAppHelper
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun gstExclusiveIntraState_calculatesCgstAndSgst() {
    val result = BusinessCalculators.calculateGst(
      amount = 1000.0,
      gstRate = 18.0,
      inclusive = false,
      interState = false,
      quantity = 2,
      discountPercent = 10.0,
    )
    // Gross = 2000, 10% discount = 200, taxable = 1800, GST 18% = 324 -> CGST 162, SGST 162, total = 2124
    assertEquals(1800.0, result.taxableValue, 0.01)
    assertEquals(162.0, result.cgstAmount, 0.01)
    assertEquals(162.0, result.sgstAmount, 0.01)
    assertEquals(0.0, result.igstAmount, 0.01)
    assertEquals(2124.0, result.grandTotal, 0.01)
  }

  @Test
  fun gstInclusiveInterState_calculatesIgstAndBase() {
    val result = BusinessCalculators.calculateGst(
      amount = 1180.0,
      gstRate = 18.0,
      inclusive = true,
      interState = true,
      quantity = 1,
    )
    assertEquals(1000.0, result.taxableValue, 0.01)
    assertEquals(180.0, result.igstAmount, 0.01)
    assertEquals(0.0, result.cgstAmount, 0.01)
    assertEquals(1180.0, result.grandTotal, 0.01)
  }

  @Test
  fun payrollAndOvertime_calculatesPresentHalfDayAndOt() {
    val staff = StaffMember(
      id = "s1",
      name = "Ramesh",
      monthlySalary = 26000.0,
      workingDaysPerMonth = 26L,
      standardHoursPerDay = 8.0,
      overtimeRatePerHour = 150.0,
    )
    val records = listOf(
      AttendanceRecord(staffId = "s1", dateKey = "2026-12-01", monthKey = "2026-12", status = AttendanceStatus.PRESENT.name, overtimeHours = 2.0),
      AttendanceRecord(staffId = "s1", dateKey = "2026-12-02", monthKey = "2026-12", status = AttendanceStatus.HALF_DAY.name, overtimeHours = 1.0),
      AttendanceRecord(staffId = "s1", dateKey = "2026-12-03", monthKey = "2026-12", status = AttendanceStatus.ABSENT.name, overtimeHours = 0.0),
      AttendanceRecord(staffId = "s1", dateKey = "2026-11-30", monthKey = "2026-11", status = AttendanceStatus.PRESENT.name, overtimeHours = 5.0),
    )
    val summary = BusinessCalculators.calculateMonthlyPayroll(staff, records, "2026-12")
    assertEquals(1, summary.presentDays)
    assertEquals(1, summary.halfDays)
    assertEquals(1, summary.absentDays)
    assertEquals(1.5, summary.effectiveDays, 0.01)
    assertEquals(1500.0, summary.basePay, 0.01)
    assertEquals(3.0, summary.totalOvertimeHours, 0.01)
    assertEquals(450.0, summary.overtimePay, 0.01)
    assertEquals(1950.0, summary.netPayable, 0.01)
  }

  @Test
  fun ewayValidity_roundsUpPer200Km() {
    assertEquals(1, BusinessCalculators.ewayValidityDays(150L))
    assertEquals(1, BusinessCalculators.ewayValidityDays(200L))
    assertEquals(2, BusinessCalculators.ewayValidityDays(201L))
    assertEquals(4, BusinessCalculators.ewayValidityDays(660L))
  }

  @Test
  fun whatsappPhoneNormalization_prependsIndianCode() {
    assertEquals("919876543210", WhatsAppHelper.cleanWhatsAppPhone("98765-43210"))
    assertEquals("919876543210", WhatsAppHelper.cleanWhatsAppPhone("09876543210"))
    assertEquals("919876543210", WhatsAppHelper.cleanWhatsAppPhone("+91 98765 43210"))
  }
}
