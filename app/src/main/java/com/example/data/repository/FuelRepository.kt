package com.example.data.repository

import com.example.data.backup.BranchSnapshot
import com.example.data.backup.FuelBackupCodec
import com.example.data.local.BranchEntity
import com.example.data.local.ClosedShiftEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerTransactionEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelDao
import com.example.data.local.MeterReadingEntity
import com.example.data.local.OpenShiftEntity
import com.example.data.local.WorkerEntity
import com.example.domain.BranchSettings
import com.example.domain.ClosedShift
import com.example.domain.CustomerTransaction
import com.example.domain.CustomerWithTransactions
import com.example.domain.DEFAULT_BRANCH_ID
import com.example.domain.Expense
import com.example.domain.FuelFormatters
import com.example.domain.FuelType
import com.example.domain.OpenShift
import com.example.domain.TransactionKind
import com.example.domain.Worker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class FuelRepository(private val dao: FuelDao) {

    suspend fun ensureDefaultBranchExists() {
        if (dao.getAllBranchesOnce().isEmpty()) {
            dao.upsertBranch(
                BranchEntity(
                    id = DEFAULT_BRANCH_ID,
                    name = "الفرع الرئيسي",
                    petrolCount = 4,
                    dieselCount = 2
                )
            )
        }
    }

    fun observeBranches(): Flow<List<BranchSettings>> =
        dao.observeBranches().map { list -> list.map { it.toDomain() } }

    fun observeMeterReadings(branchId: String): Flow<Map<String, Double>> =
        dao.observeMeterReadings(branchId).map { list ->
            list.associate { it.nozzleKey to it.previousReading }
        }

    fun observeWorkers(branchId: String): Flow<List<Worker>> =
        dao.observeWorkers(branchId).map { list ->
            list.map { Worker(it.id, it.branchId, it.name, it.wagePerShift) }
        }

    fun observeOpenShifts(branchId: String): Flow<List<OpenShift>> =
        dao.observeOpenShifts(branchId).map { list ->
            list.map {
                OpenShift(
                    id = it.id,
                    branchId = it.branchId,
                    workerName = it.workerName,
                    date = it.date,
                    machineIds = it.machinesCsv.split(",").filter { m -> m.isNotBlank() },
                    workerWage = it.workerWage
                )
            }
        }

    fun observeClosedShifts(branchId: String): Flow<List<ClosedShift>> =
        dao.observeClosedShifts(branchId).map { list ->
            list.map {
                ClosedShift(
                    id = it.id,
                    branchId = it.branchId,
                    workerName = it.workerName,
                    date = it.date,
                    machineIds = it.machinesCsv.split(",").filter { m -> m.isNotBlank() },
                    petrolLiters = it.petrolLiters,
                    dieselLiters = it.dieselLiters,
                    petrolAmount = it.petrolAmount,
                    dieselAmount = it.dieselAmount,
                    totalAmount = it.totalAmount,
                    nozzles = FuelBackupCodec.decodeNozzlesMap(it.nozzlesJson),
                    workerWage = it.workerWage
                )
            }
        }

    fun observeCustomers(branchId: String): Flow<List<CustomerWithTransactions>> =
        combine(
            dao.observeCustomers(branchId),
            dao.observeTransactions(branchId)
        ) { customers, txs ->
            val txByCust = txs.groupBy { it.customerId }
            customers.map { c ->
                val list = txByCust[c.id].orEmpty().map { it.toDomain() }
                CustomerWithTransactions(
                    id = c.id,
                    branchId = c.branchId,
                    name = c.name,
                    transactions = list
                )
            }
        }

    fun observeExpenses(branchId: String): Flow<List<Expense>> =
        dao.observeExpenses(branchId).map { list ->
            list.map {
                Expense(
                    id = it.id,
                    branchId = it.branchId,
                    date = it.date,
                    description = it.description,
                    amount = it.amount,
                    createdAt = it.createdAt
                )
            }
        }

    suspend fun saveBranch(branch: BranchSettings) {
        dao.upsertBranch(branch.toEntity())
    }

    suspend fun setPreviousReading(branchId: String, nozzleKey: String, value: Double) {
        dao.upsertMeterReading(
            MeterReadingEntity(
                id = "$branchId|$nozzleKey",
                branchId = branchId,
                nozzleKey = nozzleKey,
                previousReading = value
            )
        )
    }

    suspend fun openShift(
        branchId: String,
        workerName: String,
        machineIds: List<String>,
        workerWage: Double
    ) {
        val shift = OpenShiftEntity(
            id = System.currentTimeMillis(),
            branchId = branchId,
            workerName = workerName,
            date = FuelFormatters.todayIso(),
            machinesCsv = machineIds.joinToString(","),
            workerWage = workerWage
        )
        dao.upsertOpenShift(shift)
    }

    suspend fun cancelOpenShift(shiftId: Long) {
        dao.deleteOpenShift(shiftId)
    }

    suspend fun closeShift(
        shift: ClosedShift,
        updatedMeterReadings: Map<String, Double>
    ) {
        dao.upsertClosedShift(
            ClosedShiftEntity(
                id = shift.id,
                branchId = shift.branchId,
                workerName = shift.workerName,
                date = shift.date,
                machinesCsv = shift.machineIds.joinToString(","),
                petrolLiters = shift.petrolLiters,
                dieselLiters = shift.dieselLiters,
                petrolAmount = shift.petrolAmount,
                dieselAmount = shift.dieselAmount,
                totalAmount = shift.totalAmount,
                nozzlesJson = FuelBackupCodec.encodeNozzlesMap(shift.nozzles),
                workerWage = shift.workerWage
            )
        )
        val entities = updatedMeterReadings.map { (k, v) ->
            MeterReadingEntity(
                id = "${shift.branchId}|$k",
                branchId = shift.branchId,
                nozzleKey = k,
                previousReading = v
            )
        }
        if (entities.isNotEmpty()) {
            dao.upsertMeterReadings(entities)
        }
        dao.deleteOpenShift(shift.id)
    }

    suspend fun addCustomer(branchId: String, name: String) {
        dao.upsertCustomer(
            CustomerEntity(
                id = System.currentTimeMillis(),
                branchId = branchId,
                name = name
            )
        )
    }

    suspend fun renameCustomer(customerId: Long, branchId: String, newName: String) {
        dao.upsertCustomer(CustomerEntity(id = customerId, branchId = branchId, name = newName))
    }

    suspend fun deleteCustomer(customerId: Long) {
        dao.deleteTransactionsForCustomer(customerId)
        dao.deleteCustomer(customerId)
    }

    suspend fun saveTransaction(tx: CustomerTransaction) {
        dao.upsertTransaction(
            CustomerTransactionEntity(
                id = tx.id,
                branchId = tx.branchId,
                customerId = tx.customerId,
                date = tx.date,
                kind = tx.kind.code,
                amount = tx.amount,
                fuelType = tx.fuelType?.code ?: "",
                machineId = tx.machineId,
                liters = tx.liters,
                shiftId = tx.shiftId,
                createdAt = if (tx.createdAt > 0L) tx.createdAt else System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteTransaction(txId: String) {
        dao.deleteTransaction(txId)
    }

    suspend fun saveExpense(expense: Expense) {
        dao.upsertExpense(
            ExpenseEntity(
                id = expense.id,
                branchId = expense.branchId,
                date = expense.date,
                description = expense.description,
                amount = expense.amount,
                createdAt = if (expense.createdAt > 0L) expense.createdAt else System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteExpense(expenseId: String) {
        dao.deleteExpense(expenseId)
    }

    suspend fun saveWorker(worker: Worker) {
        dao.upsertWorker(
            WorkerEntity(
                id = worker.id,
                branchId = worker.branchId,
                name = worker.name,
                wagePerShift = worker.wagePerShift
            )
        )
    }

    suspend fun deleteWorker(workerId: Long) {
        dao.deleteWorker(workerId)
    }

    suspend fun captureSnapshot(branchId: String): BranchSnapshot? {
        val branch = dao.getBranchById(branchId)?.toDomain() ?: return null
        val meters = dao.getMeterReadingsOnce(branchId).associate { it.nozzleKey to it.previousReading }
        val workers = dao.getWorkersOnce(branchId).map { Worker(it.id, it.branchId, it.name, it.wagePerShift) }
        val openShifts = dao.getOpenShiftsOnce(branchId).map {
            OpenShift(
                id = it.id,
                branchId = it.branchId,
                workerName = it.workerName,
                date = it.date,
                machineIds = it.machinesCsv.split(",").filter { m -> m.isNotBlank() },
                workerWage = it.workerWage
            )
        }
        val closedShifts = dao.getClosedShiftsOnce(branchId).map {
            ClosedShift(
                id = it.id,
                branchId = it.branchId,
                workerName = it.workerName,
                date = it.date,
                machineIds = it.machinesCsv.split(",").filter { m -> m.isNotBlank() },
                petrolLiters = it.petrolLiters,
                dieselLiters = it.dieselLiters,
                petrolAmount = it.petrolAmount,
                dieselAmount = it.dieselAmount,
                totalAmount = it.totalAmount,
                nozzles = FuelBackupCodec.decodeNozzlesMap(it.nozzlesJson),
                workerWage = it.workerWage
            )
        }
        val txsByCust = dao.getTransactionsOnce(branchId).groupBy { it.customerId }
        val customers = dao.getCustomersOnce(branchId).map { c ->
            CustomerWithTransactions(
                id = c.id,
                branchId = c.branchId,
                name = c.name,
                transactions = txsByCust[c.id].orEmpty().map { it.toDomain() }
            )
        }
        val expenses = dao.getExpensesOnce(branchId).map {
            Expense(it.id, it.branchId, it.date, it.description, it.amount, it.createdAt)
        }
        return BranchSnapshot(
            branch = branch,
            meters = meters,
            workers = workers,
            openShifts = openShifts,
            closedShifts = closedShifts,
            customers = customers,
            expenses = expenses
        )
    }

    suspend fun restoreFromBackup(rawJson: String, targetBranch: BranchSettings) {
        val parsed = FuelBackupCodec.parseBackupJson(rawJson, targetBranch)
        dao.replaceBranchData(
            branch = parsed.branch,
            meters = parsed.meters,
            workers = parsed.workers,
            openShifts = parsed.openShifts,
            closedShifts = parsed.closedShifts,
            customers = parsed.customers,
            transactions = parsed.transactions,
            expenses = parsed.expenses
        )
    }

    private fun BranchEntity.toDomain() = BranchSettings(
        id = id,
        name = name,
        petrolCount = petrolCount,
        dieselCount = dieselCount,
        stationTitle = stationTitle,
        petrolPrice = petrolPrice,
        dieselPrice = dieselPrice,
        deductWorkerWages = deductWorkerWages,
        lastBackupDate = lastBackupDate
    )

    private fun BranchSettings.toEntity() = BranchEntity(
        id = id,
        name = name,
        petrolCount = petrolCount,
        dieselCount = dieselCount,
        stationTitle = stationTitle,
        petrolPrice = petrolPrice,
        dieselPrice = dieselPrice,
        deductWorkerWages = deductWorkerWages,
        lastBackupDate = lastBackupDate
    )

    private fun CustomerTransactionEntity.toDomain() = CustomerTransaction(
        id = id,
        branchId = branchId,
        customerId = customerId,
        date = date,
        kind = TransactionKind.fromCode(kind),
        amount = amount,
        fuelType = FuelType.fromCode(fuelType),
        machineId = machineId,
        liters = liters,
        shiftId = shiftId,
        createdAt = createdAt
    )
}
