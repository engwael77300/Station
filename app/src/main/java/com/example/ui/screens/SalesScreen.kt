package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.FuelFormatters
import com.example.domain.FuelType
import com.example.domain.OpenShift
import com.example.domain.TransactionKind
import com.example.domain.fuelTypeFromMachineId
import com.example.domain.machineNameFromId
import com.example.ui.FuelStationViewModel
import com.example.ui.FuelUiState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.FuelBadge
import com.example.ui.components.StationCard
import com.example.ui.components.SummaryRow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SalesScreen(
    state: FuelUiState,
    viewModel: FuelStationViewModel,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val today = remember { FuelFormatters.todayIso() }
    val todayClosedShifts = remember(state.closedShifts, today) {
        state.closedShifts.filter { it.date == today }
    }
    val busyMachines = remember(state.openShifts) {
        buildMap {
            state.openShifts.forEach { shift ->
                shift.machineIds.forEach { mId -> put(mId, shift.workerName) }
            }
        }
    }

    var workerNameInput by remember { mutableStateOf("") }
    val selectedMachines = remember { mutableStateMapOf<String, Boolean>() }
    var editingPrices by remember { mutableStateOf(false) }
    var petrolPriceInput by remember(state.activeBranch.petrolPrice) {
        mutableStateOf(if (state.activeBranch.petrolPrice > 0) FuelFormatters.formatNum(state.activeBranch.petrolPrice).replace(",", "") else "")
    }
    var dieselPriceInput by remember(state.activeBranch.dieselPrice) {
        mutableStateOf(if (state.activeBranch.dieselPrice > 0) FuelFormatters.formatNum(state.activeBranch.dieselPrice).replace(",", "") else "")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Fuel Prices Card
        item {
            StationCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("سعر اللتر", style = MaterialTheme.typography.titleMedium)
                    Row {
                        IconButton(onClick = { editingPrices = !editingPrices }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "تعديل الأسعار")
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Outlined.Settings, contentDescription = "فتح الإعدادات")
                        }
                    }
                }
                if (editingPrices) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = petrolPriceInput,
                            onValueChange = { petrolPriceInput = it },
                            label = { Text("بترول") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("petrol_price_input")
                        )
                        OutlinedTextField(
                            value = dieselPriceInput,
                            onValueChange = { dieselPriceInput = it },
                            label = { Text("ديزل") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("diesel_price_input")
                        )
                    }
                    Button(
                        onClick = {
                            val p = petrolPriceInput.toDoubleOrNull() ?: 0.0
                            val d = dieselPriceInput.toDoubleOrNull() ?: 0.0
                            viewModel.updateFuelPrices(p, d)
                            editingPrices = false
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_prices_button")
                    ) {
                        Text("حفظ الأسعار")
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FuelBadge(FuelType.PETROL)
                            Text(
                                text = FuelFormatters.formatNum(state.activeBranch.petrolPrice),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FuelBadge(FuelType.DIESEL)
                            Text(
                                text = FuelFormatters.formatNum(state.activeBranch.dieselPrice),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                    if (state.activeBranch.petrolPrice <= 0.0 || state.activeBranch.dieselPrice <= 0.0) {
                        Text(
                            text = "لم تُحدد الأسعار بعد — اضغط أيقونة التعديل لتعيين سعر اللتر",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // 2. Open New Shift Card
        item {
            StationCard {
                Text("فتح وردية جديدة", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = workerNameInput,
                    onValueChange = { workerNameInput = it },
                    label = { Text("اسم العامل") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("shift_worker_name_input")
                )
                if (state.workers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.workers.forEach { w ->
                            FilterChip(
                                selected = workerNameInput == w.name,
                                onClick = { workerNameInput = w.name },
                                label = { Text(w.name) }
                            )
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    maxItemsInEachRow = 2,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.machines.forEach { machine ->
                        val assignedWorker = busyMachines[machine.id]
                        val isBusy = assignedWorker != null
                        val checked = !isBusy && (selectedMachines[machine.id] == true)
                        Row(
                            modifier = Modifier
                                .weight(1f, fill = true)
                                .clickable(enabled = !isBusy) {
                                    selectedMachines[machine.id] = !checked
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = if (isBusy) null else { v -> selectedMachines[machine.id] = v },
                                enabled = !isBusy
                            )
                            Column {
                                Text(
                                    text = machine.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isBusy) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                )
                                if (assignedWorker != null) {
                                    Text(
                                        text = "($assignedWorker)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        val chosen = state.machines.map { it.id }.filter {
                            busyMachines[it] == null && selectedMachines[it] == true
                        }
                        viewModel.openShift(workerNameInput, chosen)
                        if (workerNameInput.isNotBlank() && chosen.isNotEmpty()) {
                            workerNameInput = ""
                            selectedMachines.clear()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("open_shift_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Filled.AddCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("فتح الوردية")
                }
            }
        }

        // 3. Active Open Shifts
        items(state.openShifts, key = { it.id }) { shift ->
            OpenShiftCard(
                shift = shift,
                state = state,
                viewModel = viewModel,
                onShowMessage = onShowMessage
            )
        }

        // 4. Closed Shifts Today
        if (todayClosedShifts.isNotEmpty()) {
            item {
                StationCard {
                    Text("ورديات اليوم المقفلة", style = MaterialTheme.typography.titleMedium)
                    todayClosedShifts.forEachIndexed { idx, cs ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = cs.workerName.ifBlank { "—" },
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "بترول ${FuelFormatters.formatNum(cs.petrolLiters)} ل — ديزل ${FuelFormatters.formatNum(cs.dieselLiters)} ل",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = FuelFormatters.formatNum(cs.totalAmount),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        } else if (state.openShifts.isEmpty()) {
            item {
                StationCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalGasStation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "لا توجد ورديات مفتوحة حالياً — افتح وردية جديدة للبدء",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenShiftCard(
    shift: OpenShift,
    state: FuelUiState,
    viewModel: FuelStationViewModel,
    onShowMessage: (String) -> Unit
) {
    val currentInputs = remember(shift.id) { mutableStateMapOf<String, String>() }
    val prevInputs = remember(shift.id) { mutableStateMapOf<String, String>() }
    var showCancelConfirm by remember { mutableStateOf(false) }
    var showZeroConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.meterReadings, shift.machineIds) {
        shift.machineIds.forEach { mId ->
            for (hose in 0..1) {
                val k = "$mId$hose"
                val stored = state.meterReadings[k]
                if (!prevInputs.containsKey(k)) {
                    prevInputs[k] = stored?.let { FuelFormatters.formatNum(it).replace(",", "") } ?: ""
                }
            }
        }
    }

    // Live calculation
    var petrolLiters = 0.0
    var dieselLiters = 0.0
    var hasPetrolInput = false
    var hasDieselInput = false

    shift.machineIds.forEach { mId ->
        val fType = fuelTypeFromMachineId(mId)
        for (hose in 0..1) {
            val k = "$mId$hose"
            val prev = state.meterReadings[k] ?: 0.0
            val curStr = currentInputs[k].orEmpty()
            if (curStr.isNotBlank()) {
                val cur = curStr.toDoubleOrNull()
                if (cur != null) {
                    val diff = cur - prev
                    if (fType == FuelType.PETROL) {
                        petrolLiters += diff
                        hasPetrolInput = true
                    } else {
                        dieselLiters += diff
                        hasDieselInput = true
                    }
                }
            }
        }
    }

    val petrolAmt = petrolLiters * state.activeBranch.petrolPrice
    val dieselAmt = dieselLiters * state.activeBranch.dieselPrice
    val totalSales = petrolAmt + dieselAmt
    val creditAmt = viewModel.creditAmountOnShift(shift.id, TransactionKind.WITHDRAWAL)
    val paidAmt = viewModel.creditAmountOnShift(shift.id, TransactionKind.PAYMENT)
    val requiredFromWorker = totalSales - creditAmt + paidAmt
    val minPetrolCredit = viewModel.creditLitersOnShift(shift.id, FuelType.PETROL)
    val minDieselCredit = viewModel.creditLitersOnShift(shift.id, FuelType.DIESEL)
    val isLowLiters = (hasPetrolInput && petrolLiters + 1e-9 < minPetrolCredit) ||
        (hasDieselInput && dieselLiters + 1e-9 < minDieselCredit)

    val linkedTransactions = remember(state.customers, shift.id) {
        buildList {
            state.customers.forEach { c ->
                c.transactions.forEach { t ->
                    if (t.shiftId == shift.id) add(c.name to t)
                }
            }
        }
    }

    StationCard(borderColor = MaterialTheme.colorScheme.primary) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "وردية ${shift.workerName}",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = shift.date,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        shift.machineIds.forEach { mId ->
            val fType = fuelTypeFromMachineId(mId)
            val mName = machineNameFromId(mId)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                FuelBadge(fType)
                Text(mName, style = MaterialTheme.typography.titleMedium)
            }

            for (hose in 0..1) {
                val k = "$mId$hose"
                val prevStored = state.meterReadings[k] ?: 0.0
                val curStr = currentInputs[k].orEmpty()
                val curVal = curStr.toDoubleOrNull()
                val isBad = curStr.isNotBlank() && (curVal == null || curVal < prevStored)
                val liters = if (curVal != null) curVal - prevStored else 0.0

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "خرطوم ${hose + 1}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(54.dp)
                    )
                    OutlinedTextField(
                        value = prevInputs[k].orEmpty(),
                        onValueChange = { newVal ->
                            prevInputs[k] = newVal
                            val parsed = newVal.toDoubleOrNull()
                            if (parsed != null && parsed >= 0.0) {
                                viewModel.updatePreviousReading(k, parsed)
                            }
                        },
                        label = { Text("السابق") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = curStr,
                        onValueChange = { newVal -> currentInputs[k] = newVal },
                        label = { Text("الحالي") },
                        isError = isBad,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("nozzle_current_$k")
                    )
                    Text(
                        text = "${FuelFormatters.formatNum(liters)} ل",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                        color = if (isBad) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(58.dp)
                    )
                }
            }
        }

        if (linkedTransactions.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Text(
                text = "حركات العملاء على هذه الوردية",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
            linkedTransactions.forEach { (custName, tx) ->
                val sub = if (tx.kind == TransactionKind.WITHDRAWAL) {
                    val mPart = if (tx.machineId.isNotBlank()) " — ${machineNameFromId(tx.machineId)}" else ""
                    "سحب آجل$mPart"
                } else {
                    "سداد مستلم"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(custName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = (if (tx.kind == TransactionKind.WITHDRAWAL) "−" else "+") + FuelFormatters.formatNum(tx.amount),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (tx.kind == TransactionKind.WITHDRAWAL) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        SummaryRow("بترول", "${FuelFormatters.formatNum(petrolLiters)} ل = ${FuelFormatters.formatNum(petrolAmt)}")
        SummaryRow("ديزل", "${FuelFormatters.formatNum(dieselLiters)} ل = ${FuelFormatters.formatNum(dieselAmt)}")
        SummaryRow("إجمالي المبيعات", FuelFormatters.formatNum(totalSales), boldLabel = true)
        SummaryRow("آجل (على حساب العملاء)", "−${FuelFormatters.formatNum(creditAmt)}", valueColor = MaterialTheme.colorScheme.error)
        if (paidAmt > 0.0) {
            SummaryRow("سداد مستلم", "+${FuelFormatters.formatNum(paidAmt)}", valueColor = MaterialTheme.colorScheme.secondary)
        }
        SummaryRow(
            label = "المطلوب من العامل",
            value = FuelFormatters.formatNum(requiredFromWorker),
            valueColor = MaterialTheme.colorScheme.primary,
            boldLabel = true
        )
        if (minPetrolCredit > 0.0 || minDieselCredit > 0.0) {
            SummaryRow(
                label = "أقل كمية مسموحة (آجل)",
                value = "بترول ${FuelFormatters.formatNum(minPetrolCredit)} ل — ديزل ${FuelFormatters.formatNum(minDieselCredit)} ل",
                valueColor = if (isLowLiters) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(4.dp))
        Button(
            onClick = {
                when (val res = viewModel.closeShift(shift, currentInputs.toMap())) {
                    FuelStationViewModel.CloseShiftValidation.Success -> Unit
                    FuelStationViewModel.CloseShiftValidation.NeedsZeroConfirmation -> showZeroConfirm = true
                    is FuelStationViewModel.CloseShiftValidation.Error -> onShowMessage(res.message)
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().testTag("close_shift_button_${shift.id}")
        ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("قفل الوردية")
        }

        TextButton(
            onClick = { showCancelConfirm = true },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().testTag("cancel_shift_button_${shift.id}")
        ) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text("إلغاء الوردية")
        }
    }

    if (showCancelConfirm) {
        ConfirmDialog(
            title = "إلغاء الوردية",
            message = "هل تريد إلغاء وردية ${shift.workerName} بدون حفظ؟",
            confirmText = "إلغاء الوردية",
            isDestructive = true,
            onConfirm = {
                showCancelConfirm = false
                viewModel.cancelOpenShift(shift.id)
            },
            onDismiss = { showCancelConfirm = false }
        )
    }

    if (showZeroConfirm) {
        ConfirmDialog(
            title = "مبيعات صفر",
            message = "لم تُدخل أي قراءة عداد، ستُحفظ الوردية بمبيعات صفر. متابعة؟",
            confirmText = "متابعة",
            onConfirm = {
                showZeroConfirm = false
                when (val res = viewModel.closeShift(shift, currentInputs.toMap(), allowZeroSalesConfirmed = true)) {
                    is FuelStationViewModel.CloseShiftValidation.Error -> onShowMessage(res.message)
                    else -> Unit
                }
            },
            onDismiss = { showZeroConfirm = false }
        )
    }
}
