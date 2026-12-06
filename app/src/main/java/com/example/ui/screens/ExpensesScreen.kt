package com.example.ui.screens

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.Expense
import com.example.domain.FuelFormatters
import com.example.ui.FuelStationViewModel
import com.example.ui.FuelUiState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.StationCard

@Composable
fun ExpensesScreen(
    state: FuelUiState,
    viewModel: FuelStationViewModel
) {
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var descriptionInput by remember(editingExpense) { mutableStateOf(editingExpense?.description ?: "") }
    var amountInput by remember(editingExpense) {
        mutableStateOf(editingExpense?.let { FuelFormatters.formatNum(it.amount).replace(",", "") } ?: "")
    }
    var dateInput by remember(editingExpense) {
        mutableStateOf(editingExpense?.date ?: FuelFormatters.todayIso())
    }
    var expenseToDelete by remember { mutableStateOf<Expense?>(null) }

    val today = remember { FuelFormatters.todayIso() }
    val todayTotal = remember(state.expenses, today) {
        state.expenses.filter { it.date == today }.sumOf { it.amount }
    }
    val recentExpenses = remember(state.expenses) {
        state.expenses.take(40)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            StationCard {
                Text(
                    text = if (editingExpense != null) "تعديل مصروف" else "تسجيل مصروف",
                    style = MaterialTheme.typography.titleMedium
                )
                OutlinedTextField(
                    value = descriptionInput,
                    onValueChange = { descriptionInput = it },
                    label = { Text("البيان") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_desc_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("المبلغ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("expense_amount_input")
                    )
                    DatePickerField(
                        label = "التاريخ",
                        isoDate = dateInput,
                        onDateSelected = { dateInput = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        val saved = viewModel.saveExpense(
                            existing = editingExpense,
                            description = descriptionInput,
                            amount = amountInput.toDoubleOrNull() ?: 0.0,
                            date = dateInput
                        )
                        if (saved) {
                            editingExpense = null
                            descriptionInput = ""
                            amountInput = ""
                            dateInput = FuelFormatters.todayIso()
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("save_expense_button")
                ) {
                    Text(if (editingExpense != null) "حفظ التعديل" else "حفظ المصروف")
                }
                if (editingExpense != null) {
                    TextButton(
                        onClick = { editingExpense = null },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("إلغاء التعديل")
                    }
                }
            }
        }

        item {
            StationCard {
                Text("مصروفات اليوم", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = FuelFormatters.formatNum(todayTotal),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (recentExpenses.isEmpty()) {
            item {
                StationCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "لا توجد مصروفات مسجلة",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                StationCard {
                    Text("سجل المصروفات", style = MaterialTheme.typography.titleMedium)
                    recentExpenses.forEachIndexed { idx, ex ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ex.description, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                                Text(ex.date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = FuelFormatters.formatNum(ex.amount),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(onClick = { editingExpense = ex }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "تعديل")
                                }
                                IconButton(onClick = { expenseToDelete = ex }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    expenseToDelete?.let { ex ->
        ConfirmDialog(
            title = "حذف المصروف",
            message = "حذف المصروف (${ex.description})؟",
            confirmText = "حذف",
            isDestructive = true,
            onConfirm = {
                expenseToDelete = null
                viewModel.deleteExpense(ex.id)
            },
            onDismiss = { expenseToDelete = null }
        )
    }
}
