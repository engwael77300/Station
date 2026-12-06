package com.example

import com.example.data.backup.BranchSnapshot
import com.example.data.backup.FuelBackupCodec
import com.example.domain.BranchSettings
import com.example.domain.ClosedShift
import com.example.domain.CustomerTransaction
import com.example.domain.CustomerWithTransactions
import com.example.domain.Expense
import com.example.domain.FuelType
import com.example.domain.NozzleSale
import com.example.domain.OpenShift
import com.example.domain.TransactionKind
import com.example.domain.Worker
import com.example.util.QrSignatureUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FuelBackupAndQrTest {

    @Test
    fun `backup export and parse preserves all station data`() {
        val branch = BranchSettings(
            id = "b_main",
            name = "الفرع الرئيسي",
            petrolCount = 2,
            dieselCount = 1,
            stationTitle = "محطة النصر",
            petrolPrice = 1200.0,
            dieselPrice = 1100.0,
            deductWorkerWages = true,
            lastBackupDate = "2026-12-06"
        )
        val snapshot = BranchSnapshot(
            branch = branch,
            meters = mapOf("p10" to 1500.5, "p11" to 2300.0, "d10" to 900.25),
            workers = listOf(Worker(id = 1, branchId = "b_main", name = "أحمد", wagePerShift = 5000.0)),
            openShifts = listOf(
                OpenShift(
                    id = 101L,
                    branchId = "b_main",
                    workerName = "أحمد",
                    date = "2026-12-06",
                    machineIds = listOf("p1"),
                    workerWage = 5000.0
                )
            ),
            closedShifts = listOf(
                ClosedShift(
                    id = 100L,
                    branchId = "b_main",
                    workerName = "خالد",
                    date = "2026-12-06",
                    machineIds = listOf("p1", "d1"),
                    petrolLiters = 50.0,
                    dieselLiters = 20.0,
                    petrolAmount = 60000.0,
                    dieselAmount = 22000.0,
                    totalAmount = 82000.0,
                    nozzles = mapOf("p10" to NozzleSale(50.0, 60000.0)),
                    workerWage = 4000.0
                )
            ),
            customers = listOf(
                CustomerWithTransactions(
                    id = 200L,
                    branchId = "b_main",
                    name = "شركة النقل",
                    transactions = listOf(
                        CustomerTransaction(
                            id = "tx_1",
                            branchId = "b_main",
                            customerId = 200L,
                            date = "2026-12-06",
                            kind = TransactionKind.WITHDRAWAL,
                            amount = 24000.0,
                            fuelType = FuelType.PETROL,
                            machineId = "p1",
                            liters = 20.0,
                            shiftId = 100L
                        )
                    )
                )
            ),
            expenses = listOf(
                Expense(
                    id = "ex_1",
                    branchId = "b_main",
                    date = "2026-12-06",
                    description = "صيانة مولد",
                    amount = 3500.0
                )
            )
        )

        val json = FuelBackupCodec.exportStateJson(snapshot, wrapEnvelope = true)
        val parsed = FuelBackupCodec.parseBackupJson(json, branch)

        assertEquals("محطة النصر", parsed.branch.stationTitle)
        assertEquals(1200.0, parsed.branch.petrolPrice, 0.001)
        assertEquals(1100.0, parsed.branch.dieselPrice, 0.001)
        assertTrue(parsed.branch.deductWorkerWages)
        assertEquals(3, parsed.meters.size)
        assertEquals(1, parsed.workers.size)
        assertEquals(1, parsed.openShifts.size)
        assertEquals(1, parsed.closedShifts.size)
        assertEquals(82000.0, parsed.closedShifts.first().totalAmount, 0.001)
        assertEquals(1, parsed.customers.size)
        assertEquals(1, parsed.transactions.size)
        assertEquals(1, parsed.expenses.size)
        assertEquals("صيانة مولد", parsed.expenses.first().description)
    }

    @Test
    fun `qr signature is deterministic and changes when amounts change`() {
        val shift = ClosedShift(
            id = 100L,
            branchId = "b_main",
            workerName = "خالد",
            date = "2026-12-06",
            machineIds = listOf("p1"),
            petrolLiters = 50.0,
            dieselLiters = 0.0,
            petrolAmount = 60000.0,
            dieselAmount = 0.0,
            totalAmount = 60000.0,
            nozzles = emptyMap(),
            workerWage = 0.0
        )
        val sig1 = QrSignatureUtils.computeDaySignature("2026-12-06", listOf(shift), emptyList(), emptyList())
        val sig2 = QrSignatureUtils.computeDaySignature("2026-12-06", listOf(shift), emptyList(), emptyList())
        val sigChanged = QrSignatureUtils.computeDaySignature(
            "2026-12-06",
            listOf(shift.copy(totalAmount = 61000.0)),
            emptyList(),
            emptyList()
        )

        assertTrue(sig1.isNotBlank())
        assertEquals(sig1, sig2)
        assertNotEquals(sig1, sigChanged)
    }
}
