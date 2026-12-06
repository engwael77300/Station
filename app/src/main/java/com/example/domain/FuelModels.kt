package com.example.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class FuelType(val code: String, val labelAr: String) {
    PETROL("p", "بترول"),
    DIESEL("d", "ديزل");

    companion object {
        fun fromCode(code: String): FuelType? = entries.firstOrNull { it.code == code }
    }
}

enum class TransactionKind(val code: String, val labelAr: String) {
    WITHDRAWAL("w", "سحب آجل"),
    PAYMENT("p", "سداد");

    companion object {
        fun fromCode(code: String): TransactionKind = entries.firstOrNull { it.code == code } ?: WITHDRAWAL
    }
}

data class PumpMachine(
    val id: String, // e.g., P1, P2, D1
    val type: FuelType,
    val name: String
) {
    val shortName: String get() = name.removePrefix("ماكينة ")
}

fun buildMachinesForBranch(petrolCount: Int, dieselCount: Int): List<PumpMachine> {
    val list = mutableListOf<PumpMachine>()
    for (i in 1..petrolCount.coerceIn(0, 9)) {
        list.add(PumpMachine("P$i", FuelType.PETROL, "ماكينة بترول $i"))
    }
    for (i in 1..dieselCount.coerceIn(0, 9)) {
        list.add(PumpMachine("D$i", FuelType.DIESEL, "ماكينة ديزل $i"))
    }
    return list
}

fun machineNameFromId(id: String): String {
    return when {
        id.startsWith("P") -> "ماكينة بترول ${id.drop(1)}"
        id.startsWith("D") -> "ماكينة ديزل ${id.drop(1)}"
        else -> id
    }
}

fun fuelTypeFromMachineId(id: String): FuelType {
    return if (id.startsWith("D")) FuelType.DIESEL else FuelType.PETROL
}

data class NozzleSale(
    val liters: Double = 0.0,
    val amount: Double = 0.0
)

data class OpenShift(
    val id: Long,
    val branchId: String,
    val workerName: String,
    val date: String,
    val machineIds: List<String>,
    val workerWage: Double = 0.0
)

data class ClosedShift(
    val id: Long,
    val branchId: String,
    val workerName: String,
    val date: String,
    val machineIds: List<String>,
    val petrolLiters: Double,
    val dieselLiters: Double,
    val petrolAmount: Double,
    val dieselAmount: Double,
    val totalAmount: Double,
    val nozzles: Map<String, NozzleSale>,
    val workerWage: Double = 0.0
)

data class CustomerTransaction(
    val id: String,
    val branchId: String,
    val customerId: Long,
    val date: String,
    val kind: TransactionKind,
    val amount: Double,
    val fuelType: FuelType? = null,
    val machineId: String = "",
    val liters: Double = 0.0,
    val shiftId: Long? = null,
    val createdAt: Long = 0L
)

data class CustomerWithTransactions(
    val id: Long,
    val branchId: String,
    val name: String,
    val transactions: List<CustomerTransaction>
) {
    val totalWithdrawals: Double
        get() = transactions.filter { it.kind == TransactionKind.WITHDRAWAL }.sumOf { it.amount }

    val totalPayments: Double
        get() = transactions.filter { it.kind == TransactionKind.PAYMENT }.sumOf { it.amount }

    val balance: Double
        get() = totalWithdrawals - totalPayments
}

data class Expense(
    val id: String,
    val branchId: String,
    val date: String,
    val description: String,
    val amount: Double,
    val createdAt: Long = 0L
)

data class Worker(
    val id: Long = 0,
    val branchId: String,
    val name: String,
    val wagePerShift: Double = 0.0
)

data class BranchSettings(
    val id: String = DEFAULT_BRANCH_ID,
    val name: String = "الفرع الرئيسي",
    val petrolCount: Int = 4,
    val dieselCount: Int = 2,
    val stationTitle: String = "",
    val petrolPrice: Double = 0.0,
    val dieselPrice: Double = 0.0,
    val deductWorkerWages: Boolean = false,
    val lastBackupDate: String = ""
)

const val DEFAULT_BRANCH_ID = "default"

object FuelFormatters {
    private val enSymbols = DecimalFormatSymbols(Locale.US)
    private val numFormat = DecimalFormat("#,##0.##", enSymbols)

    fun formatNum(value: Double): String {
        val clean = if (kotlin.math.abs(value) < 1e-9) 0.0 else value
        return numFormat.format(clean)
    }

    fun round2(value: Double): Double = kotlin.math.round(value * 100.0) / 100.0

    fun todayIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    fun formatArabicDate(isoDate: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(isoDate) ?: return isoDate
            val out = SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar", "EG"))
            out.format(date)
        } catch (_: Exception) {
            isoDate
        }
    }

    fun newUid(): String {
        val ts = System.currentTimeMillis().toString(36)
        val rand = UUID.randomUUID().toString().take(6)
        return "$ts$rand"
    }
}
