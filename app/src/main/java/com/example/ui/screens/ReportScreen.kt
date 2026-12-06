package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.FuelFormatters
import com.example.domain.TransactionKind
import com.example.domain.machineNameFromId
import com.example.ui.FuelStationViewModel
import com.example.ui.FuelUiState
import com.example.ui.components.DatePickerField
import com.example.ui.components.FuelBadge
import com.example.ui.components.StationCard
import com.example.ui.components.SummaryRow

@Composable
fun ReportScreen(
    state: FuelUiState,
    viewModel: FuelStationViewModel
) {
    val report = state.dailyReport ?: return
    var showVerifyDialog by remember { mutableStateOf(false) }

    val shiftWorkerById = remember(state.openShifts, state.closedShifts) {
        buildMap {
            state.openShifts.forEach { put(it.id, it.workerName) }
            state.closedShifts.forEach { put(it.id, it.workerName) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Signature verification banner if present
        state.verifiedSignature?.let { (code, isValid) ->
            item {
                StationCard(
                    borderColor = if (isValid) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                ) {
                    Text(
                        text = if (isValid) "✓ التقرير مطابق للبيانات المسجلة" else "✗ تغيّرت بيانات هذا اليوم بعد إصدار التقرير",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isValid) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "التاريخ ${report.date} — رمز التوقيع $code",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Date & PDF Export
        item {
            StationCard {
                DatePickerField(
                    label = "تاريخ التقرير",
                    isoDate = state.reportDate,
                    onDateSelected = { viewModel.setReportDate(it) }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.exportDailyReportPdf() },
                        enabled = !state.isExportingPdf,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).testTag("export_pdf_button")
                    ) {
                        if (state.isExportingPdf) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("جارٍ الإنشاء...")
                        } else {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("تصدير PDF")
                        }
                    }
                    OutlinedButton(
                        onClick = { showVerifyDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("verify_sig_button")
                    ) {
                        Icon(Icons.Outlined.VerifiedUser, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("تحقق")
                    }
                }
            }
        }

        // Daily Summary Card
        item {
            StationCard {
                Text("ملخص اليوم", style = MaterialTheme.typography.titleMedium)
                SummaryRow("إجمالي المبيعات", FuelFormatters.formatNum(report.totalSales))
                SummaryRow("منها آجل (سحب العملاء)", FuelFormatters.formatNum(report.creditSales))
                SummaryRow("مبيعات نقدية", FuelFormatters.formatNum(report.cashSales))
                SummaryRow("سداد العملاء", FuelFormatters.formatNum(report.customerPayments))
                SummaryRow("المصروفات", FuelFormatters.formatNum(report.expensesTotal))
                if (report.workerWagesTotal > 0.0) {
                    SummaryRow(
                        label = "أجور العمال${if (report.deductWorkerWages) " (مخصومة)" else ""}",
                        value = FuelFormatters.formatNum(report.workerWagesTotal)
                    )
                }
            }
        }

        // Net Cash & Total Debt Hero Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StationCard(modifier = Modifier.weight(1f)) {
                    Text("صافي النقد في الصندوق", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = FuelFormatters.formatNum(report.netCashInBox),
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (report.netCashInBox < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
                StationCard(modifier = Modifier.weight(1f)) {
                    Text("المستحق على العملاء", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = FuelFormatters.formatNum(report.totalCustomerDebt),
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (report.totalCustomerDebt > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Fuel Totals
        item {
            StationCard {
                Text("إجمالي المواد", style = MaterialTheme.typography.titleMedium)
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text("المادة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text("اللترات", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text("المبلغ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("بترول", modifier = Modifier.weight(1f))
                    Text(FuelFormatters.formatNum(report.petrolLiters), modifier = Modifier.weight(1f))
                    Text(FuelFormatters.formatNum(report.petrolAmount), modifier = Modifier.weight(1f))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("ديزل", modifier = Modifier.weight(1f))
                    Text(FuelFormatters.formatNum(report.dieselLiters), modifier = Modifier.weight(1f))
                    Text(FuelFormatters.formatNum(report.dieselAmount), modifier = Modifier.weight(1f))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("الإجمالي", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(FuelFormatters.formatNum(report.petrolLiters + report.dieselLiters), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(FuelFormatters.formatNum(report.petrolAmount + report.dieselAmount), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                }
            }
        }

        // Closed Shifts Table
        item {
            StationCard {
                Text("الورديات المقفلة", style = MaterialTheme.typography.titleMedium)
                if (report.closedShifts.isEmpty()) {
                    Text("لا توجد ورديات مقفلة في هذا اليوم", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    var ta = 0.0; var tc = 0.0; var tp = 0.0
                    report.closedShifts.forEachIndexed { idx, sh ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        val cr = report.customerActivities.filter { it.second.shiftId == sh.id && it.second.kind == TransactionKind.WITHDRAWAL }.sumOf { it.second.amount }
                        val py = report.customerActivities.filter { it.second.shiftId == sh.id && it.second.kind == TransactionKind.PAYMENT }.sumOf { it.second.amount }
                        ta += sh.totalAmount; tc += cr; tp += py
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(sh.workerName.ifBlank { "—" }, fontWeight = FontWeight.Bold)
                                Text("المطلوب: ${FuelFormatters.formatNum(sh.totalAmount - cr + py)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(
                                text = sh.machineIds.joinToString("، ") { machineNameFromId(it).removePrefix("ماكينة ") },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "مبيعات ${FuelFormatters.formatNum(sh.totalAmount)} | آجل ${FuelFormatters.formatNum(cr)} | سداد ${FuelFormatters.formatNum(py)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    SummaryRow("إجمالي المطلوب من العمال", FuelFormatters.formatNum(ta - tc + tp), boldLabel = true)
                }
                if (report.openShiftsOnDate.isNotEmpty()) {
                    Text(
                        text = "ورديات مفتوحة غير محسوبة بعد: ${report.openShiftsOnDate.joinToString("، ") { it.workerName }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }

        // Nozzle Summary
        item {
            StationCard {
                Text("ملخص الخراطيم", style = MaterialTheme.typography.titleMedium)
                val anyReading = state.machines.any { m ->
                    (0..1).any { h ->
                        val k = m.id + h
                        report.closedShifts.any { (it.nozzles[k]?.liters ?: 0.0) > 0.0 || (it.nozzles[k]?.amount ?: 0.0) > 0.0 }
                    }
                }
                if (!anyReading) {
                    Text("لا توجد قراءات خراطيم مسجلة في هذا اليوم", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    state.machines.forEach { m ->
                        (0..1).forEach { hose ->
                            val k = m.id + hose
                            val l = report.closedShifts.sumOf { it.nozzles[k]?.liters ?: 0.0 }
                            val a = report.closedShifts.sumOf { it.nozzles[k]?.amount ?: 0.0 }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FuelBadge(m.type)
                                    Text("${m.name} — خرطوم ${hose + 1}", style = MaterialTheme.typography.bodyMedium)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("${FuelFormatters.formatNum(l)} ل", fontWeight = FontWeight.Bold)
                                    Text(FuelFormatters.formatNum(a), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Customer Activity
        item {
            StationCard {
                Text("حركة العملاء", style = MaterialTheme.typography.titleMedium)
                if (report.customerActivities.isEmpty()) {
                    Text("لا توجد حركات آجل في هذا اليوم", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    report.customerActivities.forEachIndexed { idx, (custName, tx) ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        val worker = tx.shiftId?.let { shiftWorkerById[it] } ?: "—"
                        val desc = if (tx.kind == TransactionKind.WITHDRAWAL) {
                            "سحب ${tx.fuelType?.labelAr ?: ""} ${if (tx.liters > 0) FuelFormatters.formatNum(tx.liters) + " ل" else ""} ($worker)"
                        } else {
                            "سداد ($worker)"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(custName, fontWeight = FontWeight.Bold)
                                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = (if (tx.kind == TransactionKind.PAYMENT) "+" else "") + FuelFormatters.formatNum(tx.amount),
                                fontWeight = FontWeight.Bold,
                                color = if (tx.kind == TransactionKind.WITHDRAWAL) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    SummaryRow("إجمالي السحب الآجل", FuelFormatters.formatNum(report.creditSales), boldLabel = true)
                    SummaryRow("إجمالي السداد", FuelFormatters.formatNum(report.customerPayments), boldLabel = true)
                }
            }
        }

        // Expenses Table
        item {
            StationCard {
                Text("جدول المصروفات", style = MaterialTheme.typography.titleMedium)
                if (report.expensesOnDate.isEmpty()) {
                    Text("لا توجد مصروفات في هذا اليوم", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    report.expensesOnDate.forEachIndexed { idx, ex ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        SummaryRow("${idx + 1}. ${ex.description}", FuelFormatters.formatNum(ex.amount))
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    SummaryRow("الإجمالي", FuelFormatters.formatNum(report.expensesTotal), boldLabel = true)
                }
            }
        }

        // Digital Signature QR Card
        item {
            StationCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("التوقيع الرقمي للتقرير", style = MaterialTheme.typography.titleMedium)
                    }
                    state.qrBitmap?.let { bmp ->
                        Box(
                            modifier = Modifier
                                .background(Color.White, RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "رمز QR للتوقيع الرقمي",
                                modifier = Modifier.size(160.dp)
                            )
                        }
                    }
                    Text(
                        text = "رمز التوقيع: ${report.signature}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "يُستخدم هذا الرمز للتحقق من مطابقة التقرير اليومي للبيانات المسجلة وعدم تعديلها بعد الإصدار.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (showVerifyDialog) {
        var sigInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showVerifyDialog = false },
            title = { Text("التحقق من التوقيع الرقمي") },
            text = {
                OutlinedTextField(
                    value = sigInput,
                    onValueChange = { sigInput = it },
                    label = { Text("رمز التوقيع أو رابط التقرير") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.verifyReportSignature(sigInput)
                    showVerifyDialog = false
                }) { Text("تحقق") }
            },
            dismissButton = {
                TextButton(onClick = { showVerifyDialog = false }) { Text("إلغاء") }
            }
        )
    }
}
