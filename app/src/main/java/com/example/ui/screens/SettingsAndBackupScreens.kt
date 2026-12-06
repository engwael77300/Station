package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.domain.BranchSettings
import com.example.domain.FuelFormatters
import com.example.domain.Worker
import com.example.ui.FuelStationViewModel
import com.example.ui.FuelUiState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.StationCard

@Composable
fun SettingsScreen(
    state: FuelUiState,
    viewModel: FuelStationViewModel
) {
    var stationName by remember(state.activeBranch.id, state.activeBranch.stationTitle) {
        mutableStateOf(state.activeBranch.stationTitle)
    }
    var petrolPrice by remember(state.activeBranch.id, state.activeBranch.petrolPrice) {
        mutableStateOf(if (state.activeBranch.petrolPrice > 0) FuelFormatters.formatNum(state.activeBranch.petrolPrice).replace(",", "") else "")
    }
    var dieselPrice by remember(state.activeBranch.id, state.activeBranch.dieselPrice) {
        mutableStateOf(if (state.activeBranch.dieselPrice > 0) FuelFormatters.formatNum(state.activeBranch.dieselPrice).replace(",", "") else "")
    }
    var newWorkerName by remember { mutableStateOf("") }
    var newWorkerWage by remember { mutableStateOf("") }
    var workerToDelete by remember { mutableStateOf<Worker?>(null) }

    var gasUrl by remember(state.appsScriptUrl) { mutableStateOf(state.appsScriptUrl) }
    var gasToken by remember(state.appsScriptToken) { mutableStateOf(state.appsScriptToken) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Station Title
        item {
            StationCard {
                Text("المحطة", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = stationName,
                    onValueChange = { stationName = it },
                    label = { Text("اسم المحطة (يظهر في التقرير)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("station_title_input")
                )
                Button(
                    onClick = { viewModel.saveStationTitle(stationName) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("save_station_title_button")
                ) {
                    Text("حفظ اسم المحطة")
                }
            }
        }

        // Fuel Prices
        item {
            StationCard {
                Text("أسعار المشتقات (سعر اللتر)", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = petrolPrice,
                        onValueChange = { petrolPrice = it },
                        label = { Text("بترول") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dieselPrice,
                        onValueChange = { dieselPrice = it },
                        label = { Text("ديزل") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        viewModel.updateFuelPrices(
                            petrolPrice = petrolPrice.toDoubleOrNull() ?: 0.0,
                            dieselPrice = dieselPrice.toDoubleOrNull() ?: 0.0
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("حفظ الأسعار")
                }
                Text(
                    text = "يُطبَّق السعر عند قفل الوردية، فتغييره لا يؤثر على الورديات المقفلة سابقاً.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Workers & Wages
        item {
            StationCard {
                Text("العمال وأجورهم", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newWorkerName,
                        onValueChange = { newWorkerName = it },
                        label = { Text("اسم العامل") },
                        singleLine = true,
                        modifier = Modifier.weight(1.5f).testTag("worker_name_input")
                    )
                    OutlinedTextField(
                        value = newWorkerWage,
                        onValueChange = { newWorkerWage = it },
                        label = { Text("الأجر لكل وردية") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("worker_wage_input")
                    )
                }
                Button(
                    onClick = {
                        viewModel.addOrUpdateWorker(
                            name = newWorkerName,
                            wage = newWorkerWage.toDoubleOrNull() ?: 0.0
                        )
                        if (newWorkerName.isNotBlank()) {
                            newWorkerName = ""
                            newWorkerWage = ""
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("add_worker_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("إضافة عامل")
                }

                if (state.workers.isEmpty()) {
                    Text(
                        text = "لم تُضف أسماء عمال بعد",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    state.workers.forEach { w ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(w.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("الأجر: ${FuelFormatters.formatNum(w.wagePerShift)}")
                            IconButton(onClick = { workerToDelete = w }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.setDeductWorkerWages(!state.activeBranch.deductWorkerWages) }
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = state.activeBranch.deductWorkerWages,
                        onCheckedChange = { viewModel.setDeductWorkerWages(it) }
                    )
                    Text("خصم أجور الورديات من صافي النقد اليومي", style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    text = "يُسجَّل أجر العامل مع كل وردية يفتحها باسمه.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Optional Google Apps Script Sync (Code.gs doPost)
        item {
            StationCard {
                Text("المزامنة مع Google Sheets (اختياري)", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "اربط التطبيق بنص Google Apps Script الخاص بك (doPost) لمزامنة البيانات والتقارير مع Google Sheets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = gasUrl,
                    onValueChange = { gasUrl = it },
                    label = { Text("رابط Web App URL") },
                    placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gasToken,
                    onValueChange = { gasToken = it },
                    label = { Text("رمز API_TOKEN") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { viewModel.saveSyncConfig(gasUrl, gasToken) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("حفظ إعدادات الخادم")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.pushToAppsScript() },
                        enabled = !state.isSyncing,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (state.isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.CloudUpload, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("رفع للسحابة")
                        }
                    }
                    OutlinedButton(
                        onClick = { viewModel.pullFromAppsScript() },
                        enabled = !state.isSyncing,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.CloudDownload, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("استيراد")
                    }
                }
            }
        }
    }

    workerToDelete?.let { w ->
        ConfirmDialog(
            title = "حذف العامل",
            message = "حذف ${w.name} من القائمة؟ (الورديات السابقة لا تتأثر)",
            confirmText = "حذف",
            isDestructive = true,
            onConfirm = {
                workerToDelete = null
                viewModel.deleteWorker(w.id)
            },
            onDismiss = { workerToDelete = null }
        )
    }
}

@Composable
fun BranchesScreen(
    state: FuelUiState,
    viewModel: FuelStationViewModel
) {
    var editingBranch by remember { mutableStateOf<BranchSettings?>(null) }
    var showBranchDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = {
                    editingBranch = null
                    showBranchDialog = true
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("add_branch_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("إضافة فرع")
            }
        }

        item {
            StationCard {
                Text("الفروع", style = MaterialTheme.typography.titleMedium)
                state.branches.forEachIndexed { idx, branch ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    val isActive = branch.id == state.activeBranch.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.switchBranch(branch.id) }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(branch.name, fontWeight = FontWeight.Bold)
                                if (isActive) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "الفرع النشط",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = "بترول: ${branch.petrolCount} ماكينات — ديزل: ${branch.dieselCount} ماكينات",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            editingBranch = branch
                            showBranchDialog = true
                        }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "تعديل الفرع")
                        }
                    }
                }
            }
        }
    }

    if (showBranchDialog) {
        var name by remember(editingBranch) { mutableStateOf(editingBranch?.name ?: "") }
        var petrolCount by remember(editingBranch) { mutableStateOf((editingBranch?.petrolCount ?: 4).toString()) }
        var dieselCount by remember(editingBranch) { mutableStateOf((editingBranch?.dieselCount ?: 2).toString()) }

        AlertDialog(
            onDismissRequest = { showBranchDialog = false },
            title = { Text(if (editingBranch == null) "فرع جديد" else "تعديل الفرع") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم الفرع") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = petrolCount,
                            onValueChange = { petrolCount = it },
                            label = { Text("ماكينات البترول") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dieselCount,
                            onValueChange = { dieselCount = it },
                            label = { Text("ماكينات الديزل") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = "لكل ماكينة خرطومان (0-9 ماكينات).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveBranchConfig(
                        existing = editingBranch,
                        name = name,
                        petrolCount = petrolCount.toIntOrNull() ?: 4,
                        dieselCount = dieselCount.toIntOrNull() ?: 2
                    )
                    showBranchDialog = false
                }) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { showBranchDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
fun BackupScreen(
    state: FuelUiState,
    viewModel: FuelStationViewModel
) {
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackupToUri(uri)
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingRestoreUri = uri
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            StationCard {
                Text("نسخة احتياطية", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "الحفظ التلقائي المحلي (Room SQLite): يعمل ✓",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "آخر نسخة احتياطية: ${state.activeBranch.lastBackupDate.ifBlank { "لم تُحفظ بعد" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = {
                        createBackupLauncher.launch("fuel-backup-${FuelFormatters.todayIso()}.json")
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("save_backup_button")
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("حفظ نسخة احتياطية على الجهاز")
                }

                OutlinedButton(
                    onClick = { viewModel.exportBackupJsonToShare() },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("share_backup_button")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("مشاركة / رفع إلى Google Drive")
                }

                Text(
                    text = "ملف النسخة الاحتياطية متوافق تماماً مع نسخة الويب (fuel-backup-*.json).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            StationCard {
                Text("استرجاع نسخة", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(
                    onClick = { openBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("restore_backup_button")
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("اختيار ملف نسخة احتياطية (.json)")
                }
                Text(
                    text = "الاسترجاع يستبدل كل البيانات الحالية للفرع النشط.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    pendingRestoreUri?.let { uri ->
        ConfirmDialog(
            title = "استرجاع النسخة الاحتياطية",
            message = "سيتم استبدال كل البيانات الحالية للفرع (${state.activeBranch.name}) بالنسخة المختارة. متابعة؟",
            confirmText = "استرجاع",
            isDestructive = true,
            onConfirm = {
                pendingRestoreUri = null
                viewModel.restoreBackupFromUri(uri)
            },
            onDismiss = { pendingRestoreUri = null }
        )
    }
}
