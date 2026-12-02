package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.model.EWayBill
import com.example.data.model.InventoryItem
import com.example.data.model.KhataParty
import com.example.data.model.StaffMember
import kotlin.math.abs

object WhatsAppHelper {
  fun cleanWhatsAppPhone(rawPhone: String?): String {
    if (rawPhone.isNullOrBlank()) return ""
    val digits = rawPhone.filter { it.isDigit() }
    return when {
      digits.length == 10 -> "91$digits"
      digits.length == 11 && digits.startsWith("0") -> "91${digits.drop(1)}"
      else -> digits
    }
  }

  fun sendWhatsAppNotification(
    context: Context,
    phone: String?,
    message: String,
  ) {
    val cleaned = cleanWhatsAppPhone(phone)
    if (cleaned.isNotEmpty()) {
      val uri = Uri.parse("https://wa.me/$cleaned?text=${Uri.encode(message)}")
      val waIntent = Intent(Intent.ACTION_VIEW, uri).apply {
        setPackage("com.whatsapp")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      if (waIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(waIntent)
        return
      }
      val webIntent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      if (webIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(webIntent)
        return
      }
    }

    val sendIntent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, message)
      setPackage("com.whatsapp")
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (sendIntent.resolveActivity(context.packageManager) != null) {
      context.startActivity(sendIntent)
      return
    }

    val genericSend = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, message)
    }
    val chooser = Intent.createChooser(genericSend, "Share notification via").apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
      context.startActivity(chooser)
    }.onFailure {
      copyToClipboard(context, message)
      Toast.makeText(context, "Message copied to clipboard", Toast.LENGTH_SHORT).show()
    }
  }

  fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("VyaparKhata", text))
  }

  fun buildKhataReminderMessage(
    businessName: String,
    party: KhataParty,
  ): String {
    val bal = party.netBalance
    val formatted = BusinessCalculators.formatInr(abs(bal), alwaysShowDecimals = true)
    return if (bal > 0.0) {
      "Namaste ${party.name},\n\n" +
        "This is a gentle payment reminder from *$businessName*.\n" +
        "Your pending Khata balance is *$formatted*.\n" +
        "Total Billed: ${BusinessCalculators.formatInr(party.totalGiven)}\n" +
        "Total Received: ${BusinessCalculators.formatInr(party.totalGot)}\n\n" +
        "Please arrange payment at your convenience. Thank you!"
    } else if (bal < 0.0) {
      "Namaste ${party.name},\n\n" +
        "Statement update from *$businessName*:\n" +
        "Net Payable to you: *$formatted*.\n\n" +
        "Thank you for your business!"
    } else {
      "Namaste ${party.name},\n\n" +
        "Your Khata account with *$businessName* is completely settled (₹0.00 balance). Thank you!"
    }
  }

  fun buildSalarySlipMessage(
    businessName: String,
    staff: StaffMember,
    payroll: PayrollSummary,
    monthLabel: String,
  ): String {
    return "*Salary Slip - $monthLabel*\n" +
      "From: *$businessName*\n" +
      "Employee: ${staff.name} (${staff.role})\n" +
      "-----------------------------\n" +
      "Present: ${payroll.presentDays}d | Half-Day: ${payroll.halfDays}d | Leave: ${payroll.leaveDays}d | Absent: ${payroll.absentDays}d\n" +
      "Base Earned: ${BusinessCalculators.formatInr(payroll.basePay, true)}\n" +
      "Overtime: ${payroll.totalOvertimeHours} hrs @ ${BusinessCalculators.formatInr(payroll.effectiveOvertimeRate)}/hr = ${BusinessCalculators.formatInr(payroll.overtimePay, true)}\n" +
      "-----------------------------\n" +
      "*Net Payable: ${BusinessCalculators.formatInr(payroll.netPayable, true)}*"
  }

  fun buildLowStockAlertMessage(
    businessName: String,
    lowStockItems: List<InventoryItem>,
  ): String {
    val header = "*Low Stock Reorder Alert - $businessName*\nThe following items need restocking:\n\n"
    val lines = lowStockItems.joinToString("\n") { item ->
      "- ${item.name} (HSN: ${item.hsnCode.ifEmpty { "N/A" }}): Only *${item.quantity} ${item.unit}* left (Min: ${item.minStockLevel})"
    }
    return header + lines + "\n\nPlease confirm dispatch & pricing."
  }

  fun buildGstQuoteMessage(
    businessName: String,
    breakdown: GstBreakdown,
  ): String {
    val taxLines = if (breakdown.interState) {
      "IGST (${breakdown.gstRate}%): ${BusinessCalculators.formatInr(breakdown.igstAmount, true)}"
    } else {
      "CGST (${breakdown.gstRate / 2}%): ${BusinessCalculators.formatInr(breakdown.cgstAmount, true)}\n" +
        "SGST (${breakdown.gstRate / 2}%): ${BusinessCalculators.formatInr(breakdown.sgstAmount, true)}"
    }
    return "*GST Estimate - $businessName*\n" +
      "Qty: ${breakdown.quantity} | Rate: ${BusinessCalculators.formatInr(breakdown.unitPrice, true)}\n" +
      "Taxable Value: ${BusinessCalculators.formatInr(breakdown.taxableValue, true)}\n" +
      "$taxLines\n" +
      "*Grand Total: ${BusinessCalculators.formatInr(breakdown.grandTotal, true)}*"
  }

  fun buildEWayBillMessage(bill: EWayBill): String {
    val taxText = if (bill.supplyType == "INTER") {
      "IGST: ${BusinessCalculators.formatInr(bill.igstAmount, true)}"
    } else {
      "CGST: ${BusinessCalculators.formatInr(bill.cgstAmount, true)} | SGST: ${BusinessCalculators.formatInr(bill.sgstAmount, true)}"
    }
    val validity = BusinessCalculators.ewayValidityDays(bill.distanceKm)
    return "*E-Way Bill Dispatch Summary*\n" +
      "EWB No: *${bill.billNumber}*\n" +
      "Invoice: ${bill.invoiceNumber} (${bill.invoiceDate})\n" +
      "From: ${bill.supplierName} (${bill.fromPlace})\n" +
      "To: ${bill.recipientName} (${bill.toPlace})\n" +
      "Item: ${bill.itemDescription} (Qty: ${bill.quantity}, HSN: ${bill.hsnCode.ifEmpty { "-" }})\n" +
      "Taxable: ${BusinessCalculators.formatInr(bill.taxableValue, true)} | GST ${bill.gstRate}% ($taxText)\n" +
      "*Total Invoice Value: ${BusinessCalculators.formatInr(bill.totalValue, true)}*\n" +
      "Mode: ${bill.transportMode} | Vehicle: ${bill.vehicleNumber.ifEmpty { "TBA" }} | Dist: ${bill.distanceKm} km (~${validity}d validity)\n" +
      "Status: ${bill.statusEnum().label}"
  }
}
