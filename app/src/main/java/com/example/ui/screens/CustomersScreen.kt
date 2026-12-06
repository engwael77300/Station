package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.CustomerTransaction
import com.example.domain.CustomerWithTransactions
import com.example.domain.FuelFormatters
import com.example.domain.FuelType
import com.example.domain.TransactionKind
import com.example.domain.fuelTypeFromMachineId
import com.example.domain.machineNameFromId
import com.example.ui.FuelStationViewModel
import com.example.ui.FuelUiState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.StationCard
import com.example.ui.components.SummaryRow

@Composable
fun CustomersScreen(
    state: FuelUiState,
    viewModel: FuelStationViewModel,
    onCustomerClick: (Long) -> Unit
) {
    var newCustomerName by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }

    val totalDebt = remember(state.customers) { state.customers.sumOf { it.balance } }
    val filteredCustomers = remember(state.customers, searchQuery) {
        state.customers
            .filter { searchQuery.isBlank() || it.name.contains(searchQuery.trim(), ignoreCase = true) }
            .sortedByDescending { it.balance }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            StationCard {
                Text("ملخص العملاء", style = MaterialTheme.typography.titleMedium)
                SummaryRow("عدد العملاء", state.customers.size.toString())
                SummaryRow(
                    label = "إجمالي المستحق",
                    value = FuelFormatters.formatNum(totalDebt),
                    valueColor = if (totalDebt > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    boldLabel = true
                )
            }
        }

        item {
            StationCard {
                Text("إضافة عميل", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newCustomerName,
                        onValueChange = { newCustomerName = it },
                        placeholder = { Text("اسم العميل") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("new_customer_name_input")
                    )
                    Button(
                        onClick = {
                            if (newCustomerName.isNotBlank()) {
                                viewModel.addCustomer(newCustomerName)
                                newCustomerName = ""
                            } else {
                                viewModel.addCustomer("")
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("add_customer_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة")
                    }
                }
            }
        }

        if (state.customers.isEmpty()) {
            item {
                StationCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PeopleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "أضف أول عميل ليبدأ تسجيل الآجل",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                StationCard {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("بحث باسم العميل") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "بحث") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("customer_search_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("العميل", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.4f))
                        Text("سحب", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.8f))
                        Text("سداد", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.8f))
                        Text("المستحق", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.9f))
                    }

                    filteredCustomers.forEach { customer ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onCustomerClick(customer.id) }
                                .padding(vertical = 10.dp)
                                .testTag("customer_row_${customer.id}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = customer.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1.4f)
                            )
                            Text(
                                text = FuelFormatters.formatNum(customer.totalWithdrawals),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(0.8f)
                            )
                            Text(
                                text = FuelFormatters.formatNum(customer.totalPayments),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(0.8f)
                            )
                            Text(
                                text = FuelFormatters.formatNum(customer.balance),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (customer.balance > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(0.9f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerDetailScreen(
    customer: CustomerWithTransactions,
    state: FuelUiState,
    viewModel: FuelStationViewModel,
    onBack: () -> Unit
) {
    var editingTx by remember { mutableStateOf<CustomerTransaction?>(null) }
    var selectedKind by remember { mutableStateOf(TransactionKind.WITHDRAWAL) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteCustomerDialog by remember { mutableStateOf(false) }
    var txToDelete by remember { mutableStateOf<CustomerTransaction?>(null) }

    // Available shifts for transaction form
    val availableShifts = remember(state.openShifts, state.closedShifts, editingTx) {
        val list = state.openShifts.map { Triple(it.id, "${it.workerName} — ${it.date}", it.machineIds) }.toMutableList()
        val editSid = editingTx?.shiftId
        if (editSid != null && list.none { it.first == editSid }) {
            state.closedShifts.firstOrNull { it.id == editSid }?.let { cs ->
                list.add(Triple(cs.id, "${cs.workerName} — ${cs.date} (مقفلة)", cs.machineIds))
            }
        }
        list
    }

    var selectedShiftId by remember(availableShifts, editingTx) {
        mutableStateOf(editingTx?.shiftId ?: availableShifts.firstOrNull()?.first)
    }
    var selectedFuelType by remember(editingTx) {
        mutableStateOf(editingTx?.fuelType)
    }
    var selectedMachineId by remember(editingTx) {
        mutableStateOf(editingTx?.machineId ?: "")
    }
    var litersInput by remember(editingTx) {
        mutableStateOf(editingTx?.let { if (it.liters > 0) FuelFormatters.formatNum(it.liters).replace(",", "") else "" } ?: "")
    }
    var amountInput by remember(editingTx) {
        mutableStateOf(editingTx?.let { FuelFormatters.formatNum(it.amount).replace(",", "") } ?: "")
    }
    var dateInput by remember(editingTx) {
        mutableStateOf(editingTx?.date ?: FuelFormatters.todayIso())
    }

    val activeKind = editingTx?.kind ?: selectedKind

    val selectedShiftMachines = remember(selectedShiftId, selectedFuelType, availableShifts) {
        val ms = availableShifts.firstOrNull { it.first == selectedShiftId }?.third.orEmpty()
        if (selectedFuelType == null) emptyList() else ms.filter { fuelTypeFromMachineId(it) == selectedFuelType }
    }

    LaunchedEffect(selectedShiftMachines) {
        if (selectedMachineId !in selectedShiftMachines) {
            selectedMachineId = selectedShiftMachines.firstOrNull() ?: ""
        }
    }

    val unitPrice = when (selectedFuelType) {
        FuelType.PETROL -> state.activeBranch.petrolPrice
        FuelType.DIESEL -> state.activeBranch.dieselPrice
        null -> 0.0
    }

    val sortedRows = remember(customer.transactions) {
        var running = 0.0
        customer.transactions
            .sortedWith(compareBy<CustomerTransaction> { it.date }.thenBy { it.createdAt })
            .map { tx ->
                running += if (tx.kind == TransactionKind.WITHDRAWAL) tx.amount else -tx.amount
                tx to running
            }
    }

    val shiftLabelById = remember(state.openShifts, state.closedShifts) {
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
        item {
            TextButton(onClick = onBack, modifier = Modifier.testTag("back_to_customers_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                Spacer(Modifier.width(6.dp))
                Text("رجوع للعملاء")
            }
        }

        // Balance Card
        item {
            StationCard {
                Text(customer.name, style = MaterialTheme.typography.titleLarge)
                Text("المبلغ المستحق على العميل", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = FuelFormatters.formatNum(customer.balance),
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (customer.balance > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                SummaryRow("إجمالي السحب الآجل", FuelFormatters.formatNum(customer.totalWithdrawals))
                SummaryRow("إجمالي السداد", FuelFormatters.formatNum(customer.totalPayments))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = { showRenameDialog = true }) {
                        Icon(Icons.Outlined.Edit, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("تعديل الاسم")
                    }
                    TextButton(
                        onClick = { showDeleteCustomerDialog = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("حذف العميل")
                    }
                }
            }
        }

        // Transaction Form Card
        item {
            StationCard {
                Text(if (editingTx != null) "تعديل حركة" else "تسجيل حركة", style = MaterialTheme.typography.titleMedium)

                if (editingTx == null) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = activeKind == TransactionKind.WITHDRAWAL,
                            onClick = { selectedKind = TransactionKind.WITHDRAWAL },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("tx_kind_withdrawal")
                        ) { Text("سحب آجل") }
                        SegmentedButton(
                            selected = activeKind == TransactionKind.PAYMENT,
                            onClick = { selectedKind = TransactionKind.PAYMENT },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.testTag("tx_kind_payment")
                        ) { Text("سداد") }
                    }
                }

                val isLegacyNoShift = editingTx != null && editingTx?.shiftId == null
                if (activeKind == TransactionKind.WITHDRAWAL && availableShifts.isEmpty() && !isLegacyNoShift) {
                    Text(
                        text = "لتسجيل سحب آجل افتح وردية أولاً من تبويب المبيعات، حتى يُحسب المبلغ على العميل وليس على العامل.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    // Shift dropdown
                    var shiftExpanded by remember { mutableStateOf(false) }
                    val shiftDisplayText = if (selectedShiftId == null) {
                        "بدون وردية"
                    } else {
                        availableShifts.firstOrNull { it.first == selectedShiftId }?.second ?: "اختر الوردية"
                    }
                    ExposedDropdownMenuBox(
                        expanded = shiftExpanded,
                        onExpandedChange = { shiftExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = shiftDisplayText,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(if (activeKind == TransactionKind.WITHDRAWAL) "الوردية (العامل)" else "استلمه (الوردية)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = shiftExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = shiftExpanded,
                            onDismissRequest = { shiftExpanded = false }
                        ) {
                            if (activeKind == TransactionKind.PAYMENT || isLegacyNoShift) {
                                DropdownMenuItem(
                                    text = { Text("بدون وردية") },
                                    onClick = {
                                        selectedShiftId = null
                                        shiftExpanded = false
                                    }
                                )
                            }
                            availableShifts.forEach { (sid, label, _) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        selectedShiftId = sid
                                        shiftExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    if (activeKind == TransactionKind.WITHDRAWAL) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Fuel type dropdown
                            var fuelExpanded by remember { mutableStateOf(false) }
                            ExposedDropdownMenuBox(
                                expanded = fuelExpanded,
                                onExpandedChange = { fuelExpanded = it },
                                modifier = Modifier.weight(1f)
                            ) {
                                OutlinedTextField(
                                    value = selectedFuelType?.labelAr ?: "اختر المادة",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("نوع المادة") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = fuelExpanded) },
                                    modifier = Modifier.fillMaxWidth().menuAnchor()
                                )
                                ExposedDropdownMenu(
                                    expanded = fuelExpanded,
                                    onDismissRequest = { fuelExpanded = false }
                                ) {
                                    FuelType.entries.forEach { ft ->
                                        DropdownMenuItem(
                                            text = { Text(ft.labelAr) },
                                            onClick = {
                                                selectedFuelType = ft
                                                val p = if (ft == FuelType.PETROL) state.activeBranch.petrolPrice else state.activeBranch.dieselPrice
                                                val l = litersInput.toDoubleOrNull()
                                                val a = amountInput.toDoubleOrNull()
                                                if (p > 0.0) {
                                                    if (l != null && l > 0.0) {
                                                        amountInput = FuelFormatters.round2(l * p).toString()
                                                    } else if (a != null && a > 0.0) {
                                                        litersInput = FuelFormatters.round2(a / p).toString()
                                                    }
                                                }
                                                fuelExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Machine dropdown
                            var machineExpanded by remember { mutableStateOf(false) }
                            ExposedDropdownMenuBox(
                                expanded = machineExpanded,
                                onExpandedChange = { machineExpanded = it },
                                modifier = Modifier.weight(1f)
                            ) {
                                OutlinedTextField(
                                    value = if (selectedMachineId.isNotBlank()) machineNameFromId(selectedMachineId).removePrefix("ماكينة ") else "—",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("الماكينة") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = machineExpanded) },
                                    modifier = Modifier.fillMaxWidth().menuAnchor()
                                )
                                ExposedDropdownMenu(
                                    expanded = machineExpanded,
                                    onDismissRequest = { machineExpanded = false }
                                ) {
                                    selectedShiftMachines.forEach { mId ->
                                        DropdownMenuItem(
                                            text = { Text(machineNameFromId(mId)) },
                                            onClick = {
                                                selectedMachineId = mId
                                                machineExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = litersInput,
                                onValueChange = { v ->
                                    litersInput = v
                                    val l = v.toDoubleOrNull()
                                    if (unitPrice > 0.0) {
                                        amountInput = if (l != null && l > 0.0) FuelFormatters.round2(l * unitPrice).toString() else ""
                                    }
                                },
                                label = { Text("اللترات") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("tx_liters_input")
                            )
                            OutlinedTextField(
                                value = amountInput,
                                onValueChange = { v ->
                                    amountInput = v
                                    val a = v.toDoubleOrNull()
                                    if (unitPrice > 0.0) {
                                        litersInput = if (a != null && a > 0.0) FuelFormatters.round2(a / unitPrice).toString() else ""
                                    }
                                },
                                label = { Text("المبلغ") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("tx_amount_input")
                            )
                        }

                        val hint = when {
                            selectedFuelType == null -> "اختر نوع المادة ليُحسب المبلغ أو الكمية تلقائياً"
                            selectedShiftId != null && selectedShiftMachines.isEmpty() -> "لا توجد ماكينة من هذه المادة في الوردية المختارة"
                            unitPrice > 0.0 -> "سعر اللتر: ${FuelFormatters.formatNum(unitPrice)}"
                            else -> "حدد سعر اللتر من تبويب المبيعات أو الإعدادات"
                        }
                        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        OutlinedTextField(
                            value = amountInput,
                            onValueChange = { amountInput = it },
                            label = { Text("المبلغ") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("tx_payment_amount_input")
                        )
                    }

                    DatePickerField(
                        label = "التاريخ",
                        isoDate = dateInput,
                        onDateSelected = { dateInput = it }
                    )

                    Button(
                        onClick = {
                            val ok = viewModel.saveCustomerTransaction(
                                existingTx = editingTx,
                                customerId = customer.id,
                                kind = activeKind,
                                shiftId = selectedShiftId,
                                fuelType = selectedFuelType,
                                machineId = selectedMachineId,
                                liters = litersInput.toDoubleOrNull() ?: 0.0,
                                amount = amountInput.toDoubleOrNull() ?: 0.0,
                                date = dateInput
                            )
                            if (ok) {
                                editingTx = null
                                litersInput = ""
                                amountInput = ""
                                dateInput = FuelFormatters.todayIso()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (activeKind == TransactionKind.PAYMENT) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("save_tx_button")
                    ) {
                        Text(if (editingTx != null) "حفظ التعديل" else "تسجيل")
                    }

                    if (editingTx != null) {
                        TextButton(
                            onClick = {
                                editingTx = null
                                litersInput = ""
                                amountInput = ""
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("إلغاء التعديل")
                        }
                    }
                }
            }
        }

        // Account Statement
        item {
            StationCard {
                Text("كشف الحساب", style = MaterialTheme.typography.titleMedium)
                if (sortedRows.isEmpty()) {
                    Text("لا توجد حركات بعد", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    sortedRows.forEachIndexed { idx, (tx, runBal) ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        val worker = tx.shiftId?.let { shiftLabelById[it] } ?: "—"
                        val d1 = if (tx.kind == TransactionKind.WITHDRAWAL) {
                            "سحب ${tx.fuelType?.labelAr ?: ""}" + if (tx.liters > 0) " ${FuelFormatters.formatNum(tx.liters)} ل" else ""
                        } else {
                            "سداد"
                        }
                        val d2 = if (tx.kind == TransactionKind.WITHDRAWAL) {
                            (if (tx.machineId.isNotBlank()) "${machineNameFromId(tx.machineId).removePrefix("ماكينة ")} — " else "") + worker
                        } else {
                            if (tx.shiftId != null) "استلمه $worker" else ""
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(d1, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${tx.date}${if (d2.isNotBlank()) " • $d2" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = (if (tx.kind == TransactionKind.WITHDRAWAL) "−" else "+") + FuelFormatters.formatNum(tx.amount),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (tx.kind == TransactionKind.WITHDRAWAL) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "الرصيد: ${FuelFormatters.formatNum(runBal)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row {
                                IconButton(onClick = { editingTx = tx }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "تعديل")
                                }
                                IconButton(onClick = { txToDelete = tx }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        var nameInput by remember(customer.name) { mutableStateOf(customer.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("تعديل اسم العميل") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("اسم العميل") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameCustomer(customer.id, nameInput)
                    showRenameDialog = false
                }) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showDeleteCustomerDialog) {
        ConfirmDialog(
            title = "حذف العميل",
            message = "حذف العميل ${customer.name} وكل حركاته؟",
            confirmText = "حذف",
            isDestructive = true,
            onConfirm = {
                showDeleteCustomerDialog = false
                viewModel.deleteCustomer(customer.id)
                onBack()
            },
            onDismiss = { showDeleteCustomerDialog = false }
        )
    }

    txToDelete?.let { tx ->
        ConfirmDialog(
            title = "حذف الحركة",
            message = "هل تريد حذف هذه الحركة؟",
            confirmText = "حذف",
            isDestructive = true,
            onConfirm = {
                txToDelete = null
                viewModel.deleteTransaction(tx.id)
            },
            onDismiss = { txToDelete = null }
        )
    }
}
