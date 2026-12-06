package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface FuelDao {
    // Branches
    @Query("SELECT * FROM branches ORDER BY id ASC")
    fun observeBranches(): Flow<List<BranchEntity>>

    @Query("SELECT * FROM branches WHERE id = :branchId LIMIT 1")
    suspend fun getBranchById(branchId: String): BranchEntity?

    @Query("SELECT * FROM branches ORDER BY id ASC")
    suspend fun getAllBranchesOnce(): List<BranchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBranch(branch: BranchEntity)

    @Query("DELETE FROM branches WHERE id = :branchId")
    suspend fun deleteBranch(branchId: String)

    // Meter readings
    @Query("SELECT * FROM meter_readings WHERE branchId = :branchId")
    fun observeMeterReadings(branchId: String): Flow<List<MeterReadingEntity>>

    @Query("SELECT * FROM meter_readings WHERE branchId = :branchId")
    suspend fun getMeterReadingsOnce(branchId: String): List<MeterReadingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeterReading(reading: MeterReadingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeterReadings(readings: List<MeterReadingEntity>)

    @Query("DELETE FROM meter_readings WHERE branchId = :branchId")
    suspend fun deleteMeterReadingsForBranch(branchId: String)

    // Workers
    @Query("SELECT * FROM workers WHERE branchId = :branchId ORDER BY id ASC")
    fun observeWorkers(branchId: String): Flow<List<WorkerEntity>>

    @Query("SELECT * FROM workers WHERE branchId = :branchId ORDER BY id ASC")
    suspend fun getWorkersOnce(branchId: String): List<WorkerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorker(worker: WorkerEntity)

    @Query("DELETE FROM workers WHERE id = :workerId")
    suspend fun deleteWorker(workerId: Long)

    @Query("DELETE FROM workers WHERE branchId = :branchId")
    suspend fun deleteWorkersForBranch(branchId: String)

    // Open Shifts
    @Query("SELECT * FROM open_shifts WHERE branchId = :branchId ORDER BY id ASC")
    fun observeOpenShifts(branchId: String): Flow<List<OpenShiftEntity>>

    @Query("SELECT * FROM open_shifts WHERE branchId = :branchId ORDER BY id ASC")
    suspend fun getOpenShiftsOnce(branchId: String): List<OpenShiftEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOpenShift(shift: OpenShiftEntity)

    @Query("DELETE FROM open_shifts WHERE id = :shiftId")
    suspend fun deleteOpenShift(shiftId: Long)

    @Query("DELETE FROM open_shifts WHERE branchId = :branchId")
    suspend fun deleteOpenShiftsForBranch(branchId: String)

    // Closed Shifts
    @Query("SELECT * FROM closed_shifts WHERE branchId = :branchId ORDER BY date DESC, id DESC")
    fun observeClosedShifts(branchId: String): Flow<List<ClosedShiftEntity>>

    @Query("SELECT * FROM closed_shifts WHERE branchId = :branchId ORDER BY id ASC")
    suspend fun getClosedShiftsOnce(branchId: String): List<ClosedShiftEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClosedShift(shift: ClosedShiftEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClosedShifts(shifts: List<ClosedShiftEntity>)

    @Query("DELETE FROM closed_shifts WHERE branchId = :branchId")
    suspend fun deleteClosedShiftsForBranch(branchId: String)

    // Customers
    @Query("SELECT * FROM customers WHERE branchId = :branchId ORDER BY id ASC")
    fun observeCustomers(branchId: String): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE branchId = :branchId ORDER BY id ASC")
    suspend fun getCustomersOnce(branchId: String): List<CustomerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomer(customer: CustomerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomers(customers: List<CustomerEntity>)

    @Query("DELETE FROM customers WHERE id = :customerId")
    suspend fun deleteCustomer(customerId: Long)

    @Query("DELETE FROM customers WHERE branchId = :branchId")
    suspend fun deleteCustomersForBranch(branchId: String)

    // Customer Transactions
    @Query("SELECT * FROM customer_transactions WHERE branchId = :branchId ORDER BY date ASC, createdAt ASC")
    fun observeTransactions(branchId: String): Flow<List<CustomerTransactionEntity>>

    @Query("SELECT * FROM customer_transactions WHERE branchId = :branchId ORDER BY date ASC, createdAt ASC")
    suspend fun getTransactionsOnce(branchId: String): List<CustomerTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(tx: CustomerTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(txs: List<CustomerTransactionEntity>)

    @Query("DELETE FROM customer_transactions WHERE id = :txId")
    suspend fun deleteTransaction(txId: String)

    @Query("DELETE FROM customer_transactions WHERE customerId = :customerId")
    suspend fun deleteTransactionsForCustomer(customerId: Long)

    @Query("DELETE FROM customer_transactions WHERE branchId = :branchId")
    suspend fun deleteTransactionsForBranch(branchId: String)

    // Expenses
    @Query("SELECT * FROM expenses WHERE branchId = :branchId ORDER BY date DESC, createdAt DESC")
    fun observeExpenses(branchId: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE branchId = :branchId ORDER BY date ASC, createdAt ASC")
    suspend fun getExpensesOnce(branchId: String): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpenses(expenses: List<ExpenseEntity>)

    @Query("DELETE FROM expenses WHERE id = :expenseId")
    suspend fun deleteExpense(expenseId: String)

    @Query("DELETE FROM expenses WHERE branchId = :branchId")
    suspend fun deleteExpensesForBranch(branchId: String)

    @Transaction
    suspend fun replaceBranchData(
        branch: BranchEntity,
        meters: List<MeterReadingEntity>,
        workers: List<WorkerEntity>,
        openShifts: List<OpenShiftEntity>,
        closedShifts: List<ClosedShiftEntity>,
        customers: List<CustomerEntity>,
        transactions: List<CustomerTransactionEntity>,
        expenses: List<ExpenseEntity>
    ) {
        upsertBranch(branch)
        deleteMeterReadingsForBranch(branch.id)
        if (meters.isNotEmpty()) upsertMeterReadings(meters)
        deleteWorkersForBranch(branch.id)
        workers.forEach { upsertWorker(it) }
        deleteOpenShiftsForBranch(branch.id)
        openShifts.forEach { upsertOpenShift(it) }
        deleteClosedShiftsForBranch(branch.id)
        if (closedShifts.isNotEmpty()) upsertClosedShifts(closedShifts)
        deleteCustomersForBranch(branch.id)
        if (customers.isNotEmpty()) upsertCustomers(customers)
        deleteTransactionsForBranch(branch.id)
        if (transactions.isNotEmpty()) upsertTransactions(transactions)
        deleteExpensesForBranch(branch.id)
        if (expenses.isNotEmpty()) upsertExpenses(expenses)
    }
}
