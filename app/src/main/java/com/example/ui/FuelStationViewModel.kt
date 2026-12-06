package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.backup.AppsScriptResult
import com.example.data.backup.AppsScriptSyncClient
import com.example.data.backup.FuelBackupCodec
import com.example.data.repository.FuelRepository
import com.example.domain.BranchSettings
import com.example.domain.ClosedShift
import com.example.domain.CustomerTransaction
import com.example.domain.CustomerWithTransactions
import com.example.domain.DEFAULT_BRANCH_ID
import com.example.domain.Expense
import com.example.domain.FuelFormatters
import com.example.domain.FuelType
import com.example.domain.NozzleSale
import com.example.domain.OpenShift
import com.example.domain.PumpMachine
import com.example.domain.TransactionKind
import com.example.domain.Worker
import com.example.domain.buildMachinesForBranch
import com.example.domain.fuelTypeFromMachineId
import com.example.domain.machineNameFromId
import com.example.util.DailyReportSummary
import com.example.util.PdfReportExporter
import com.example.util.QrSignatureUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class FuelUiState(
    val isLoading: Boolean = true,
    val branches: List<BranchSettings> = emptyList(),
    val activeBranch: BranchSettings = BranchSettings(),
    val machines: List<PumpMachine> = buildMachinesForBranch(4, 2),
    val meterReadings: Map<String, Double> = emptyMap(),
    val workers: List<Worker> = emptyList(),
    val openShifts: List<OpenShift> = emptyList(),
    val closedShifts: List<ClosedShift> = emptyList(),
    val customers: List<CustomerWithTransactions> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val reportDate: String = FuelFormatters.todayIso(),
    val dailyReport: DailyReportSummary? = null,
    val qrBitmap: Bitmap? = null,
    val verifiedSignature: Pair<String, Boolean>? = null,
    val appsScriptUrl: String = "",
    val appsScriptToken: String = "",
    val appsScriptRev: Long = 0L,
    val isSyncing: Boolean = false,
    val isExportingPdf: Boolean = false
)

sealed interface UiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent
    data class ShareFile(val file: File, val mimeType: String) : UiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class FuelStationViewModel(
    private val repository: FuelRepository,
    private val appContext: Context
) : ViewModel() {

    private val prefs = appContext.getSharedPreferences("fuel_prefs", Context.MODE_PRIVATE)
    private val activeBranchId = MutableStateFlow(prefs.getString("active_branch_id", DEFAULT_BRANCH_ID) ?: DEFAULT_BRANCH_ID)
    private val reportDate = MutableStateFlow(FuelFormatters.todayIso())
    private val verifiedSignature = MutableStateFlow<Pair<String, Boolean>?>(null)
    private val appsScriptUrl = MutableStateFlow(prefs.getString("gas_url", "") ?: "")
    private val appsScriptToken = MutableStateFlow(prefs.getString("gas_token", "") ?: "")
    private val appsScriptRev = MutableStateFlow(prefs.getLong("gas_rev", 0L))
    private val isSyncing = MutableStateFlow(false)
    private val isExportingPdf = MutableStateFlow(false)

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultBranchExists()
        }
    }

    private val branchDataFlow = activeBranchId.flatMapLatest { branchId ->
        combine(
            repository.observeMeterReadings(branchId),
            repository.observeWorkers(branchId),
            repository.observeOpenShifts(branchId),
            repository.observeClosedShifts(branchId),
            repository.observeCustomers(branchId),
            repository.observeExpenses(branchId)
        ) { arr ->
            @Suppress("UNCHECKED_CAST")
            BranchDataBundle(
                meters = arr[0] as Map<String, Double>,
                workers = arr[1] as List<Worker>,
                openShifts = arr[2] as List<OpenShift>,
                closedShifts = arr[3] as List<ClosedShift>,
                customers = arr[4] as List<CustomerWithTransactions>,
                expenses = arr[5] as List<Expense>
            )
        }
    }

    private data class BranchDataBundle(
        val meters: Map<String, Double>,
        val workers: List<Worker>,
        val openShifts: List<OpenShift>,
        val closedShifts: List<ClosedShift>,
        val customers: List<CustomerWithTransactions>,
        val expenses: List<Expense>
    )

    private val metaFlow = combine(
        reportDate,
        verifiedSignature,
        appsScriptUrl,
        appsScriptToken,
        appsScriptRev,
        isSyncing,
        isExportingPdf
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        MetaState(
            reportDate = arr[0] as String,
            verifiedSignature = arr[1] as Pair<String, Boolean>?,
            appsScriptUrl = arr[2] as String,
            appsScriptToken = arr[3] as String,
            appsScriptRev = arr[4] as Long,
            isSyncing = arr[5] as Boolean,
            isExportingPdf = arr[6] as Boolean
        )
    }

    private data class MetaState(
        val reportDate: String,
        val verifiedSignature: Pair<String, Boolean>?,
        val appsScriptUrl: String,
        val appsScriptToken: String,
        val appsScriptRev: Long,
        val isSyncing: Boolean,
        val isExportingPdf: Boolean
    )

    val uiState: StateFlow<FuelUiState> = combine(
        repository.observeBranches(),
        activeBranchId,
        branchDataFlow,
        metaFlow
    ) { branches, branchId, data, meta ->
        val activeBranch = branches.firstOrNull { it.id == branchId }
            ?: branches.firstOrNull()
            ?: BranchSettings()
        if (activeBranch.id != branchId && branches.isNotEmpty()) {
            activeBranchId.value = activeBranch.id
        }
        val machines = buildMachinesForBranch(activeBranch.petrolCount, activeBranch.dieselCount)
        val report = computeDailyReport(
            date = meta.reportDate,
            branch = activeBranch,
            closedShifts = data.closedShifts,
            openShifts = data.openShifts,
            customers = data.customers,
            expenses = data.expenses
        )
        val qrBitmap = QrSignatureUtils.generateQrBitmap(
            QrSignatureUtils.buildVerificationLink(meta.reportDate, report.signature),
            320
        )

        FuelUiState(
            isLoading = false,
            branches = branches,
            activeBranch = activeBranch,
            machines = machines,
            meterReadings = data.meters,
            workers = data.workers,
            openShifts = data.openShifts,
            closedShifts = data.closedShifts,
            customers = data.customers,
            expenses = data.expenses,
            reportDate = meta.reportDate,
            dailyReport = report,
            qrBitmap = qrBitmap,
            verifiedSignature = meta.verifiedSignature,
            appsScriptUrl = meta.appsScriptUrl,
            appsScriptToken = meta.appsScriptToken,
            appsScriptRev = meta.appsScriptRev,
            isSyncing = meta.isSyncing,
            isExportingPdf = meta.isExportingPdf
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = FuelUiState()
    )

    private fun computeDailyReport(
        date: String,
        branch: BranchSettings,
        closedShifts: List<ClosedShift>,
        openShifts: List<OpenShift>,
        customers: List<CustomerWithTransactions>,
        expenses: List<Expense>
    ): DailyReportSummary {
        val shOnDate = closedShifts.filter { it.date == date }
        val openOnDate = openShifts.filter { it.date == date }
        val totalSales = shOnDate.sumOf { it.totalAmount }
        val custActivities = customers.flatMap { c ->
            c.transactions.filter { it.date == date }.map { c.name to it }
        }
        val creditSales = custActivities.filter { it.second.kind == TransactionKind.WITHDRAWAL }.sumOf { it.second.amount }
        val payments = custActivities.filter { it.second.kind == TransactionKind.PAYMENT }.sumOf { it.second.amount }
        val expensesOnDate = expenses.filter { it.date == date }
        val expensesTotal = expensesOnDate.sumOf { it.amount }
        val wagesTotal = shOnDate.sumOf { it.workerWage }
        val cashSales = totalSales - creditSales
        val netCash = cashSales + payments - expensesTotal - (if (branch.deductWorkerWages) wagesTotal else 0.0)
        val totalDebt = customers.sumOf { it.balance }
        val sig = QrSignatureUtils.computeDaySignature(date, closedShifts, customers, expenses)

        return DailyReportSummary(
            date = date,
            totalSales = totalSales,
            creditSales = creditSales,
            cashSales = cashSales,
            customerPayments = payments,
            expensesTotal = expensesTotal,
            workerWagesTotal = wagesTotal,
            deductWorkerWages = branch.deductWorkerWages,
            netCashInBox = netCash,
            totalCustomerDebt = totalDebt,
            petrolLiters = shOnDate.sumOf { it.petrolLiters },
            petrolAmount = shOnDate.sumOf { it.petrolAmount },
            dieselLiters = shOnDate.sumOf { it.dieselLiters },
            dieselAmount = shOnDate.sumOf { it.dieselAmount },
            closedShifts = shOnDate,
            openShiftsOnDate = openOnDate,
            customerActivities = custActivities,
            expensesOnDate = expensesOnDate,
            signature = sig
        )
    }

    // --- Sales & Shifts Actions ---

    fun updateFuelPrices(petrolPrice: Double, dieselPrice: Double) {
        if (petrolPrice < 0 || dieselPrice < 0) {
            emitMessage("أدخل سعراً صحيحاً", isError = true)
            return
        }
        val current = uiState.value.activeBranch
        viewModelScope.launch {
            repository.saveBranch(current.copy(petrolPrice = petrolPrice, dieselPrice = dieselPrice))
        }
    }

    fun updatePreviousReading(nozzleKey: String, value: Double) {
        if (value < 0) {
            emitMessage("أدخل قراءة صحيحة (لا تقل عن صفر)", isError = true)
            return
        }
        val branchId = uiState.value.activeBranch.id
        viewModelScope.launch {
            repository.setPreviousReading(branchId, nozzleKey, value)
        }
    }

    fun openShift(workerName: String, machineIds: List<String>) {
        val trimmed = workerName.trim()
        if (trimmed.isEmpty()) {
            emitMessage("اكتب اسم العامل", isError = true)
            return
        }
        if (machineIds.isEmpty()) {
            emitMessage("اختر الماكينات التي استلمها العامل", isError = true)
            return
        }
        val state = uiState.value
        val worker = state.workers.firstOrNull { it.name == trimmed }
        viewModelScope.launch {
            repository.openShift(
                branchId = state.activeBranch.id,
                workerName = trimmed,
                machineIds = machineIds,
                workerWage = worker?.wagePerShift ?: 0.0
            )
            emitMessage("تم فتح الوردية بنجاح")
        }
    }

    fun cancelOpenShift(shiftId: Long) {
        viewModelScope.launch {
            repository.cancelOpenShift(shiftId)
            emitMessage("تم إلغاء الوردية")
        }
    }

    fun creditLitersOnShift(shiftId: Long, fuelType: FuelType, excludeTxId: String? = null): Double {
        return uiState.value.customers.sumOf { c ->
            c.transactions.sumOf { t ->
                if (t.shiftId == shiftId && t.kind == TransactionKind.WITHDRAWAL && t.fuelType == fuelType && t.id != excludeTxId) {
                    t.liters
                } else 0.0
            }
        }
    }

    fun creditAmountOnShift(shiftId: Long, kind: TransactionKind): Double {
        return uiState.value.customers.sumOf { c ->
            c.transactions.sumOf { t ->
                if (t.shiftId == shiftId && t.kind == kind) t.amount else 0.0
            }
        }
    }

    fun closeShift(
        shift: OpenShift,
        currentReadingsInput: Map<String, String>,
        allowZeroSalesConfirmed: Boolean = false
    ): CloseShiftValidation {
        val state = uiState.value
        val branch = state.activeBranch
        val meters = state.meterReadings
        val nozzles = linkedMapOf<String, NozzleSale>()
        val updatedMeters = linkedMapOf<String, Double>()
        var petrolLiters = 0.0
        var dieselLiters = 0.0

        for (machineId in shift.machineIds) {
            val fType = fuelTypeFromMachineId(machineId)
            val mName = machineNameFromId(machineId)
            for (hoseIdx in 0..1) {
                val k = "$machineId$hoseIdx"
                val raw = currentReadingsInput[k]?.trim().orEmpty()
                val prev = meters[k] ?: 0.0
                if (raw.isEmpty()) {
                    nozzles[k] = NozzleSale(0.0, 0.0)
                    continue
                }
                val current = raw.toDoubleOrNull()
                if (current == null || current < 0) {
                    return CloseShiftValidation.Error("قراءة غير صالحة في $mName")
                }
                if (current < prev) {
                    return CloseShiftValidation.Error("القراءة الحالية أقل من السابقة في $mName")
                }
                val liters = current - prev
                val price = if (fType == FuelType.PETROL) branch.petrolPrice else branch.dieselPrice
                if (liters > 0.0 && price <= 0.0) {
                    return CloseShiftValidation.Error("حدد سعر اللتر من الإعدادات أولاً")
                }
                nozzles[k] = NozzleSale(liters = liters, amount = liters * price)
                updatedMeters[k] = current
                if (fType == FuelType.PETROL) petrolLiters += liters else dieselLiters += liters
            }
        }

        if (updatedMeters.isEmpty() && !allowZeroSalesConfirmed) {
            return CloseShiftValidation.NeedsZeroConfirmation
        }

        val minPetrol = creditLitersOnShift(shift.id, FuelType.PETROL)
        val minDiesel = creditLitersOnShift(shift.id, FuelType.DIESEL)
        if (petrolLiters + 1e-9 < minPetrol) {
            return CloseShiftValidation.Error(
                "كمية البترول المباعة (${FuelFormatters.formatNum(petrolLiters)} ل) أقل من البترول الآجل المسجل (${FuelFormatters.formatNum(minPetrol)} ل)."
            )
        }
        if (dieselLiters + 1e-9 < minDiesel) {
            return CloseShiftValidation.Error(
                "كمية الديزل المباعة (${FuelFormatters.formatNum(dieselLiters)} ل) أقل من الديزل الآجل المسجل (${FuelFormatters.formatNum(minDiesel)} ل)."
            )
        }

        val pa = petrolLiters * branch.petrolPrice
        val da = dieselLiters * branch.dieselPrice
        val closed = ClosedShift(
            id = shift.id,
            branchId = shift.branchId,
            workerName = shift.workerName,
            date = shift.date,
            machineIds = shift.machineIds,
            petrolLiters = petrolLiters,
            dieselLiters = dieselLiters,
            petrolAmount = pa,
            dieselAmount = da,
            totalAmount = pa + da,
            nozzles = nozzles,
            workerWage = shift.workerWage
        )

        viewModelScope.launch {
            repository.closeShift(closed, updatedMeters)
            emitMessage("تم قفل الوردية بنجاح")
        }
        return CloseShiftValidation.Success
    }

    sealed interface CloseShiftValidation {
        data object Success : CloseShiftValidation
        data object NeedsZeroConfirmation : CloseShiftValidation
        data class Error(val message: String) : CloseShiftValidation
    }

    // --- Customers & Transactions Actions ---

    fun addCustomer(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            emitMessage("اكتب اسم العميل", isError = true)
            return
        }
        val branchId = uiState.value.activeBranch.id
        viewModelScope.launch {
            repository.addCustomer(branchId, trimmed)
            emitMessage("تمت إضافة العميل")
        }
    }

    fun renameCustomer(customerId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val branchId = uiState.value.activeBranch.id
        viewModelScope.launch {
            repository.renameCustomer(customerId, branchId, trimmed)
            emitMessage("تم تعديل الاسم")
        }
    }

    fun deleteCustomer(customerId: Long) {
        viewModelScope.launch {
            repository.deleteCustomer(customerId)
            emitMessage("تم حذف العميل")
        }
    }

    fun saveCustomerTransaction(
        existingTx: CustomerTransaction?,
        customerId: Long,
        kind: TransactionKind,
        shiftId: Long?,
        fuelType: FuelType?,
        machineId: String,
        liters: Double,
        amount: Double,
        date: String
    ): Boolean {
        if (amount <= 0.0) {
            emitMessage("أدخل المبلغ أو الكمية", isError = true)
            return false
        }
        if (kind == TransactionKind.WITHDRAWAL) {
            if (fuelType == null) {
                emitMessage("اختر نوع المادة (بترول أو ديزل)", isError = true)
                return false
            }
            val isLegacyNoShift = existingTx != null && existingTx.shiftId == null
            if (shiftId == null && !isLegacyNoShift) {
                emitMessage("اختر الوردية", isError = true)
                return false
            }
            if (machineId.isBlank() && !isLegacyNoShift) {
                emitMessage("لا توجد ماكينة من هذه المادة في الوردية المختارة", isError = true)
                return false
            }
            if (shiftId != null) {
                val closed = uiState.value.closedShifts.firstOrNull { it.id == shiftId }
                if (closed != null) {
                    val sold = if (fuelType == FuelType.PETROL) closed.petrolLiters else closed.dieselLiters
                    val used = creditLitersOnShift(closed.id, fuelType, excludeTxId = existingTx?.id)
                    if (used + liters > sold + 1e-9) {
                        emitMessage(
                            "الكمية الآجلة تتجاوز الكمية المباعة في هذه الوردية (${FuelFormatters.formatNum(sold)} ل)",
                            isError = true
                        )
                        return false
                    }
                }
            }
        }

        val tx = CustomerTransaction(
            id = existingTx?.id ?: FuelFormatters.newUid(),
            branchId = uiState.value.activeBranch.id,
            customerId = customerId,
            date = date.ifBlank { FuelFormatters.todayIso() },
            kind = kind,
            amount = amount,
            fuelType = if (kind == TransactionKind.WITHDRAWAL) fuelType else null,
            machineId = if (kind == TransactionKind.WITHDRAWAL) machineId else "",
            liters = if (kind == TransactionKind.WITHDRAWAL) liters else 0.0,
            shiftId = shiftId,
            createdAt = existingTx?.createdAt ?: System.currentTimeMillis()
        )
        viewModelScope.launch {
            repository.saveTransaction(tx)
            emitMessage(if (existingTx != null) "تم تعديل الحركة" else "تم تسجيل الحركة")
        }
        return true
    }

    fun deleteTransaction(txId: String) {
        viewModelScope.launch {
            repository.deleteTransaction(txId)
            emitMessage("تم حذف الحركة")
        }
    }

    // --- Expenses Actions ---

    fun saveExpense(existing: Expense?, description: String, amount: Double, date: String): Boolean {
        val desc = description.trim()
        if (desc.isEmpty() || amount <= 0.0) {
            emitMessage("اكتب البيان والمبلغ", isError = true)
            return false
        }
        val expense = Expense(
            id = existing?.id ?: FuelFormatters.newUid(),
            branchId = uiState.value.activeBranch.id,
            date = date.ifBlank { FuelFormatters.todayIso() },
            description = desc,
            amount = amount,
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        )
        viewModelScope.launch {
            repository.saveExpense(expense)
            emitMessage(if (existing != null) "تم تعديل المصروف" else "تم حفظ المصروف")
        }
        return true
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            repository.deleteExpense(expenseId)
            emitMessage("تم حذف المصروف")
        }
    }

    // --- Report Actions ---

    fun setReportDate(date: String) {
        reportDate.value = date.ifBlank { FuelFormatters.todayIso() }
        verifiedSignature.value = null
    }

    fun verifyReportSignature(inputCode: String) {
        val cleaned = inputCode.trim()
            .substringAfterLast("report-", inputCode.trim())
            .substringAfterLast("-", inputCode.trim())
        val currentSig = uiState.value.dailyReport?.signature ?: return
        if (cleaned.isBlank()) {
            verifiedSignature.value = null
            return
        }
        verifiedSignature.value = cleaned to (cleaned == currentSig)
    }

    fun exportDailyReportPdf() {
        val state = uiState.value
        val report = state.dailyReport ?: return
        if (state.isExportingPdf) return
        isExportingPdf.value = true
        viewModelScope.launch {
            try {
                val shiftsById = buildMap {
                    state.openShifts.forEach { put(it.id, it.workerName) }
                    state.closedShifts.forEach { put(it.id, it.workerName) }
                }
                val pdfFile = PdfReportExporter.exportDailyReportPdf(
                    context = appContext,
                    branch = state.activeBranch,
                    machines = state.machines,
                    report = report,
                    allShiftsById = shiftsById
                )
                _events.emit(UiEvent.ShareFile(pdfFile, "application/pdf"))
            } catch (e: Exception) {
                emitMessage("تعذر إنشاء ملف PDF: ${e.localizedMessage ?: ""}", isError = true)
            } finally {
                isExportingPdf.value = false
            }
        }
    }

    // --- Settings, Workers, Branches ---

    fun saveStationTitle(title: String) {
        val current = uiState.value.activeBranch
        viewModelScope.launch {
            repository.saveBranch(current.copy(stationTitle = title.trim()))
            emitMessage("تم حفظ اسم المحطة")
        }
    }

    fun setDeductWorkerWages(enabled: Boolean) {
        val current = uiState.value.activeBranch
        viewModelScope.launch {
            repository.saveBranch(current.copy(deductWorkerWages = enabled))
        }
    }

    fun addOrUpdateWorker(name: String, wage: Double) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            emitMessage("اكتب اسم العامل", isError = true)
            return
        }
        if (wage < 0) {
            emitMessage("الأجر لا يكون سالباً", isError = true)
            return
        }
        val state = uiState.value
        val existing = state.workers.firstOrNull { it.name == trimmed }
        viewModelScope.launch {
            repository.saveWorker(
                Worker(
                    id = existing?.id ?: 0L,
                    branchId = state.activeBranch.id,
                    name = trimmed,
                    wagePerShift = wage
                )
            )
            emitMessage("تم حفظ بيانات العامل")
        }
    }

    fun updateWorkerWage(worker: Worker, newWage: Double) {
        if (newWage < 0) {
            emitMessage("أدخل أجراً صحيحاً", isError = true)
            return
        }
        viewModelScope.launch {
            repository.saveWorker(worker.copy(wagePerShift = newWage))
        }
    }

    fun deleteWorker(workerId: Long) {
        viewModelScope.launch {
            repository.deleteWorker(workerId)
            emitMessage("تم حذف العامل")
        }
    }

    fun switchBranch(branchId: String) {
        activeBranchId.value = branchId
        prefs.edit().putString("active_branch_id", branchId).apply()
    }

    fun saveBranchConfig(existing: BranchSettings?, name: String, petrolCount: Int, dieselCount: Int) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            emitMessage("اكتب اسم الفرع", isError = true)
            return
        }
        val updated = (existing ?: BranchSettings(id = "br_${FuelFormatters.newUid()}")).copy(
            name = trimmed,
            petrolCount = petrolCount.coerceIn(0, 9),
            dieselCount = dieselCount.coerceIn(0, 9)
        )
        viewModelScope.launch {
            repository.saveBranch(updated)
            if (existing == null) {
                switchBranch(updated.id)
            }
            emitMessage("تم حفظ الفرع")
        }
    }

    // --- Backup & Restore & Optional Google Apps Script Sync ---

    fun exportBackupJsonToShare() {
        val branch = uiState.value.activeBranch
        viewModelScope.launch {
            try {
                val snap = repository.captureSnapshot(branch.id) ?: return@launch
                val today = FuelFormatters.todayIso()
                val updatedBranch = snap.branch.copy(lastBackupDate = today)
                repository.saveBranch(updatedBranch)
                val json = FuelBackupCodec.exportStateJson(snap.copy(branch = updatedBranch), wrapEnvelope = true)
                val file = withContext(Dispatchers.IO) {
                    val dir = File(appContext.cacheDir, "exports").apply { mkdirs() }
                    File(dir, "fuel-backup-$today.json").apply { writeText(json) }
                }
                _events.emit(UiEvent.ShareFile(file, "application/json"))
            } catch (e: Exception) {
                emitMessage("تعذر تصدير النسخة الاحتياطية", isError = true)
            }
        }
    }

    fun exportBackupToUri(uri: Uri) {
        val branch = uiState.value.activeBranch
        viewModelScope.launch {
            try {
                val snap = repository.captureSnapshot(branch.id) ?: return@launch
                val today = FuelFormatters.todayIso()
                val updatedBranch = snap.branch.copy(lastBackupDate = today)
                repository.saveBranch(updatedBranch)
                val json = FuelBackupCodec.exportStateJson(snap.copy(branch = updatedBranch), wrapEnvelope = true)
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(json.toByteArray(Charsets.UTF_8))
                    }
                }
                emitMessage("تم حفظ النسخة الاحتياطية بنجاح")
            } catch (_: Exception) {
                emitMessage("تعذر حفظ الملف", isError = true)
            }
        }
    }

    fun restoreBackupFromUri(uri: Uri) {
        val branch = uiState.value.activeBranch
        viewModelScope.launch {
            try {
                val raw = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                }
                repository.restoreFromBackup(raw, branch)
                emitMessage("تم استرجاع النسخة الاحتياطية بنجاح")
            } catch (e: Exception) {
                emitMessage("الملف غير صالح: ${e.localizedMessage ?: ""}", isError = true)
            }
        }
    }

    fun saveSyncConfig(url: String, token: String) {
        val trimmedUrl = url.trim()
        val trimmedToken = token.trim()
        appsScriptUrl.value = trimmedUrl
        appsScriptToken.value = trimmedToken
        prefs.edit()
            .putString("gas_url", trimmedUrl)
            .putString("gas_token", trimmedToken)
            .apply()
        emitMessage("تم حفظ إعدادات الخادم")
    }

    fun pushToAppsScript() {
        val url = appsScriptUrl.value
        val token = appsScriptToken.value
        if (url.isBlank() || token.isBlank()) {
            emitMessage("أدخل رابط الخادم والرمز السري أولاً", isError = true)
            return
        }
        if (isSyncing.value) return
        isSyncing.value = true
        viewModelScope.launch {
            try {
                val snap = repository.captureSnapshot(uiState.value.activeBranch.id) ?: return@launch
                val stateJson = FuelBackupCodec.exportStateJson(snap, wrapEnvelope = false)
                when (val res = AppsScriptSyncClient.saveToAppsScript(url, token, stateJson, appsScriptRev.value)) {
                    is AppsScriptResult.Saved -> {
                        appsScriptRev.value = res.rev
                        prefs.edit().putLong("gas_rev", res.rev).apply()
                        emitMessage("تمت المزامنة والرفع إلى Google Sheets بنجاح (الإصدار ${res.rev})")
                    }
                    is AppsScriptResult.Conflict -> {
                        appsScriptRev.value = res.rev
                        prefs.edit().putLong("gas_rev", res.rev).apply()
                        emitMessage("يوجد تحديث أحدث على السحابة (الإصدار ${res.rev}). اسحب البيانات أولاً.", isError = true)
                    }
                    is AppsScriptResult.Error -> emitMessage(res.message, isError = true)
                    is AppsScriptResult.Loaded -> Unit
                }
            } finally {
                isSyncing.value = false
            }
        }
    }

    fun pullFromAppsScript() {
        val url = appsScriptUrl.value
        val token = appsScriptToken.value
        if (url.isBlank() || token.isBlank()) {
            emitMessage("أدخل رابط الخادم والرمز السري أولاً", isError = true)
            return
        }
        if (isSyncing.value) return
        isSyncing.value = true
        viewModelScope.launch {
            try {
                when (val res = AppsScriptSyncClient.loadFromAppsScript(url, token)) {
                    is AppsScriptResult.Loaded -> {
                        if (res.rawStateJson.isNotBlank()) {
                            repository.restoreFromBackup(res.rawStateJson, uiState.value.activeBranch)
                        }
                        appsScriptRev.value = res.rev
                        prefs.edit().putLong("gas_rev", res.rev).apply()
                        emitMessage("تم استيراد البيانات من Google Sheets بنجاح (الإصدار ${res.rev})")
                    }
                    is AppsScriptResult.Error -> emitMessage(res.message, isError = true)
                    else -> Unit
                }
            } finally {
                isSyncing.value = false
            }
        }
    }

    private fun emitMessage(message: String, isError: Boolean = false) {
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage(message, isError))
        }
    }

    class Factory(
        private val repository: FuelRepository,
        private val appContext: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FuelStationViewModel(repository, appContext.applicationContext) as T
        }
    }
}
