package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "branches")
data class BranchEntity(
    @PrimaryKey val id: String,
    val name: String,
    val petrolCount: Int = 4,
    val dieselCount: Int = 2,
    val stationTitle: String = "",
    val petrolPrice: Double = 0.0,
    val dieselPrice: Double = 0.0,
    val deductWorkerWages: Boolean = false,
    val lastBackupDate: String = ""
)

@Entity(tableName = "meter_readings")
data class MeterReadingEntity(
    @PrimaryKey val id: String, // "$branchId|$nozzleKey"
    val branchId: String,
    val nozzleKey: String,
    val previousReading: Double
)

@Entity(tableName = "workers")
data class WorkerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val branchId: String,
    val name: String,
    val wagePerShift: Double = 0.0
)

@Entity(tableName = "open_shifts")
data class OpenShiftEntity(
    @PrimaryKey val id: Long,
    val branchId: String,
    val workerName: String,
    val date: String,
    val machinesCsv: String,
    val workerWage: Double = 0.0
)

@Entity(tableName = "closed_shifts")
data class ClosedShiftEntity(
    @PrimaryKey val id: Long,
    val branchId: String,
    val workerName: String,
    val date: String,
    val machinesCsv: String,
    val petrolLiters: Double,
    val dieselLiters: Double,
    val petrolAmount: Double,
    val dieselAmount: Double,
    val totalAmount: Double,
    val nozzlesJson: String,
    val workerWage: Double = 0.0
)

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey val id: Long,
    val branchId: String,
    val name: String
)

@Entity(tableName = "customer_transactions")
data class CustomerTransactionEntity(
    @PrimaryKey val id: String,
    val branchId: String,
    val customerId: Long,
    val date: String,
    val kind: String, // "w" or "p"
    val amount: Double,
    val fuelType: String = "", // "p", "d", or ""
    val machineId: String = "",
    val liters: Double = 0.0,
    val shiftId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val branchId: String,
    val date: String,
    val description: String,
    val amount: Double,
    val createdAt: Long = System.currentTimeMillis()
)
