package com.example.data.backup

import com.example.data.local.BranchEntity
import com.example.data.local.ClosedShiftEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerTransactionEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.MeterReadingEntity
import com.example.data.local.OpenShiftEntity
import com.example.data.local.WorkerEntity
import com.example.domain.BranchSettings
import com.example.domain.ClosedShift
import com.example.domain.CustomerTransaction
import com.example.domain.CustomerWithTransactions
import com.example.domain.Expense
import com.example.domain.FuelFormatters
import com.example.domain.NozzleSale
import com.example.domain.OpenShift
import com.example.domain.TransactionKind
import com.example.domain.Worker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class BranchSnapshot(
    val branch: BranchSettings,
    val meters: Map<String, Double>,
    val workers: List<Worker>,
    val openShifts: List<OpenShift>,
    val closedShifts: List<ClosedShift>,
    val customers: List<CustomerWithTransactions>,
    val expenses: List<Expense>
)

object FuelBackupCodec {
    fun encodeNozzlesMap(nozzles: Map<String, NozzleSale>): String {
        val obj = JSONObject()
        nozzles.forEach { (k, v) ->
            obj.put(k, JSONObject().apply {
                put("l", v.liters)
                put("a", v.amount)
            })
        }
        return obj.toString()
    }

    fun decodeNozzlesMap(json: String): Map<String, NozzleSale> {
        if (json.isBlank()) return emptyMap()
        return try {
            val obj = JSONObject(json)
            val out = linkedMapOf<String, NozzleSale>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val nObj = obj.optJSONObject(k)
                if (nObj != null) {
                    out[k] = NozzleSale(
                        liters = nObj.optDouble("l", 0.0),
                        amount = nObj.optDouble("a", 0.0)
                    )
                }
            }
            out
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun exportStateJson(snapshot: BranchSnapshot, wrapEnvelope: Boolean = true): String {
        val s = JSONObject().apply {
            put("pr", JSONObject().apply {
                put("p", snapshot.branch.petrolPrice)
                put("d", snapshot.branch.dieselPrice)
            })
            put("m", JSONObject().apply {
                snapshot.meters.forEach { (k, v) -> put(k, v) }
            })
            put("sh", JSONArray().apply {
                snapshot.closedShifts.forEach { sh ->
                    put(JSONObject().apply {
                        put("id", sh.id)
                        put("d", sh.date)
                        put("w", sh.workerName)
                        put("ms", JSONArray(sh.machineIds))
                        put("pl", sh.petrolLiters)
                        put("dl", sh.dieselLiters)
                        put("pa", sh.petrolAmount)
                        put("da", sh.dieselAmount)
                        put("a", sh.totalAmount)
                        put("nz", JSONObject(encodeNozzlesMap(sh.nozzles)))
                        if (sh.workerWage != 0.0) put("wg", sh.workerWage)
                    })
                }
            })
            put("ow", JSONArray().apply {
                snapshot.openShifts.forEach { ow ->
                    put(JSONObject().apply {
                        put("id", ow.id)
                        put("d", ow.date)
                        put("w", ow.workerName)
                        put("ms", JSONArray(ow.machineIds))
                        if (ow.workerWage != 0.0) put("wg", ow.workerWage)
                    })
                }
            })
            put("cu", JSONArray().apply {
                snapshot.customers.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("n", c.name)
                        put("tx", JSONArray().apply {
                            c.transactions.forEach { t ->
                                put(JSONObject().apply {
                                    put("id", t.id)
                                    put("d", t.date)
                                    put("k", t.kind.code)
                                    put("a", t.amount)
                                    if (t.shiftId != null) put("sid", t.shiftId)
                                    if (t.kind == TransactionKind.WITHDRAWAL) {
                                        if (t.fuelType != null) put("t", t.fuelType.code)
                                        if (t.machineId.isNotBlank()) put("m", t.machineId)
                                        put("l", t.liters)
                                    }
                                })
                            }
                        })
                    })
                }
            })
            put("ex", JSONArray().apply {
                snapshot.expenses.forEach { ex ->
                    put(JSONObject().apply {
                        put("id", ex.id)
                        put("d", ex.date)
                        put("n", ex.description)
                        put("a", ex.amount)
                    })
                }
            })
            put("wk", JSONArray().apply {
                snapshot.workers.forEach { wk ->
                    put(JSONObject().apply {
                        put("n", wk.name)
                        put("g", wk.wagePerShift)
                    })
                }
            })
            put("wc", snapshot.branch.deductWorkerWages)
            put("st", snapshot.branch.stationTitle)
            if (snapshot.branch.lastBackupDate.isNotBlank()) {
                put("bk", snapshot.branch.lastBackupDate)
            }
        }
        return if (wrapEnvelope) {
            JSONObject().apply {
                put("v", 1)
                put("t", java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date()))
                put("S", s)
            }.toString(2)
        } else {
            s.toString()
        }
    }

    data class ParsedBackup(
        val branch: BranchEntity,
        val meters: List<MeterReadingEntity>,
        val workers: List<WorkerEntity>,
        val openShifts: List<OpenShiftEntity>,
        val closedShifts: List<ClosedShiftEntity>,
        val customers: List<CustomerEntity>,
        val transactions: List<CustomerTransactionEntity>,
        val expenses: List<ExpenseEntity>
    )

    fun parseBackupJson(rawJson: String, targetBranch: BranchSettings): ParsedBackup {
        val root = JSONObject(rawJson)
        val s = root.optJSONObject("S") ?: root
        val pr = s.optJSONObject("pr") ?: throw IllegalArgumentException("ملف النسخة الاحتياطية غير صالح")
        val shArr = s.optJSONArray("sh") ?: throw IllegalArgumentException("بيانات الورديات غير صالحة")
        val cuArr = s.optJSONArray("cu") ?: throw IllegalArgumentException("بيانات العملاء غير صالحة")
        val exArr = s.optJSONArray("ex") ?: throw IllegalArgumentException("بيانات المصروفات غير صالحة")

        val branchId = targetBranch.id
        val branch = BranchEntity(
            id = branchId,
            name = targetBranch.name,
            petrolCount = targetBranch.petrolCount,
            dieselCount = targetBranch.dieselCount,
            stationTitle = s.optString("st", targetBranch.stationTitle),
            petrolPrice = pr.optDouble("p", 0.0),
            dieselPrice = pr.optDouble("d", 0.0),
            deductWorkerWages = s.optBoolean("wc", false),
            lastBackupDate = s.optString("bk", targetBranch.lastBackupDate)
        )

        val meters = mutableListOf<MeterReadingEntity>()
        val mObj = s.optJSONObject("m")
        if (mObj != null) {
            val keys = mObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                meters.add(
                    MeterReadingEntity(
                        id = "$branchId|$k",
                        branchId = branchId,
                        nozzleKey = k,
                        previousReading = mObj.optDouble(k, 0.0)
                    )
                )
            }
        }

        val workers = mutableListOf<WorkerEntity>()
        val wkArr = s.optJSONArray("wk")
        if (wkArr != null) {
            for (i in 0 until wkArr.length()) {
                val w = wkArr.optJSONObject(i) ?: continue
                val wName = w.optString("n", "").trim()
                if (wName.isNotEmpty()) {
                    workers.add(
                        WorkerEntity(
                            branchId = branchId,
                            name = wName,
                            wagePerShift = w.optDouble("g", 0.0)
                        )
                    )
                }
            }
        }

        val openShifts = mutableListOf<OpenShiftEntity>()
        val owArr = s.optJSONArray("ow")
        if (owArr != null) {
            for (i in 0 until owArr.length()) {
                val o = owArr.optJSONObject(i) ?: continue
                val msList = mutableListOf<String>()
                val msArr = o.optJSONArray("ms")
                if (msArr != null) {
                    for (j in 0 until msArr.length()) {
                        msList.add(msArr.optString(j))
                    }
                }
                openShifts.add(
                    OpenShiftEntity(
                        id = o.optLong("id", System.currentTimeMillis() + i),
                        branchId = branchId,
                        workerName = o.optString("w", ""),
                        date = o.optString("d", FuelFormatters.todayIso()),
                        machinesCsv = msList.joinToString(","),
                        workerWage = o.optDouble("wg", 0.0)
                    )
                )
            }
        }

        val closedShifts = mutableListOf<ClosedShiftEntity>()
        for (i in 0 until shArr.length()) {
            val sh = shArr.optJSONObject(i) ?: continue
            val msList = mutableListOf<String>()
            val msArr = sh.optJSONArray("ms")
            if (msArr != null) {
                for (j in 0 until msArr.length()) {
                    msList.add(msArr.optString(j))
                }
            }
            val nzObj = sh.optJSONObject("nz") ?: JSONObject()
            closedShifts.add(
                ClosedShiftEntity(
                    id = sh.optLong("id", System.currentTimeMillis() + i),
                    branchId = branchId,
                    workerName = sh.optString("w", ""),
                    date = sh.optString("d", FuelFormatters.todayIso()),
                    machinesCsv = msList.joinToString(","),
                    petrolLiters = sh.optDouble("pl", 0.0),
                    dieselLiters = sh.optDouble("dl", 0.0),
                    petrolAmount = sh.optDouble("pa", 0.0),
                    dieselAmount = sh.optDouble("da", 0.0),
                    totalAmount = sh.optDouble("a", 0.0),
                    nozzlesJson = nzObj.toString(),
                    workerWage = sh.optDouble("wg", 0.0)
                )
            )
        }

        val customers = mutableListOf<CustomerEntity>()
        val transactions = mutableListOf<CustomerTransactionEntity>()
        for (i in 0 until cuArr.length()) {
            val c = cuArr.optJSONObject(i) ?: continue
            val cid = c.optLong("id", System.currentTimeMillis() + i)
            customers.add(
                CustomerEntity(
                    id = cid,
                    branchId = branchId,
                    name = c.optString("n", "")
                )
            )
            val txArr = c.optJSONArray("tx")
            if (txArr != null) {
                for (j in 0 until txArr.length()) {
                    val t = txArr.optJSONObject(j) ?: continue
                    val sid = if (t.has("sid") && !t.isNull("sid")) t.optLong("sid") else null
                    transactions.add(
                        CustomerTransactionEntity(
                            id = t.optString("id").ifBlank { "${cid}_${j}_${FuelFormatters.newUid()}" },
                            branchId = branchId,
                            customerId = cid,
                            date = t.optString("d", FuelFormatters.todayIso()),
                            kind = t.optString("k", "w"),
                            amount = t.optDouble("a", 0.0),
                            fuelType = t.optString("t", ""),
                            machineId = t.optString("m", ""),
                            liters = t.optDouble("l", 0.0),
                            shiftId = sid,
                            createdAt = System.currentTimeMillis() + j
                        )
                    )
                }
            }
        }

        val expenses = mutableListOf<ExpenseEntity>()
        for (i in 0 until exArr.length()) {
            val ex = exArr.optJSONObject(i) ?: continue
            expenses.add(
                ExpenseEntity(
                    id = ex.optString("id").ifBlank { "ex_${i}_${FuelFormatters.newUid()}" },
                    branchId = branchId,
                    date = ex.optString("d", FuelFormatters.todayIso()),
                    description = ex.optString("n", ""),
                    amount = ex.optDouble("a", 0.0),
                    createdAt = System.currentTimeMillis() + i
                )
            )
        }

        return ParsedBackup(
            branch = branch,
            meters = meters,
            workers = workers,
            openShifts = openShifts,
            closedShifts = closedShifts,
            customers = customers,
            transactions = transactions,
            expenses = expenses
        )
    }
}

sealed interface AppsScriptResult {
    data class Loaded(val rev: Long, val rawStateJson: String, val sheetUrl: String) : AppsScriptResult
    data class Saved(val rev: Long) : AppsScriptResult
    data class Conflict(val rev: Long, val rawStateJson: String) : AppsScriptResult
    data class Error(val message: String) : AppsScriptResult
}

object AppsScriptSyncClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun loadFromAppsScript(scriptUrl: String, token: String): AppsScriptResult = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().apply {
                put("token", token)
                put("action", "load")
            }.toString()
            val req = Request.Builder()
                .url(scriptUrl.trim())
                .post(body.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext AppsScriptResult.Error("خطأ في الخادم (${resp.code})")
                }
                val j = JSONObject(text)
                if (!j.optBoolean("ok", false)) {
                    return@withContext AppsScriptResult.Error(j.optString("error", "فشل التحميل"))
                }
                AppsScriptResult.Loaded(
                    rev = j.optLong("rev", 0L),
                    rawStateJson = j.optString("data", ""),
                    sheetUrl = j.optString("sheetUrl", "")
                )
            }
        } catch (e: Exception) {
            AppsScriptResult.Error(e.localizedMessage ?: "تعذر الاتصال بالخادم")
        }
    }

    suspend fun saveToAppsScript(
        scriptUrl: String,
        token: String,
        stateJson: String,
        baseRev: Long?
    ): AppsScriptResult = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().apply {
                put("token", token)
                put("action", "save")
                put("data", JSONObject(stateJson))
                if (baseRev != null && baseRev > 0L) put("baseRev", baseRev)
            }.toString()
            val req = Request.Builder()
                .url(scriptUrl.trim())
                .post(body.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext AppsScriptResult.Error("خطأ في الخادم (${resp.code})")
                }
                val j = JSONObject(text)
                if (j.optBoolean("conflict", false)) {
                    return@withContext AppsScriptResult.Conflict(
                        rev = j.optLong("rev", 0L),
                        rawStateJson = j.optString("data", "")
                    )
                }
                if (!j.optBoolean("ok", false)) {
                    return@withContext AppsScriptResult.Error(j.optString("error", "فشل الحفظ"))
                }
                AppsScriptResult.Saved(rev = j.optLong("rev", 0L))
            }
        } catch (e: Exception) {
            AppsScriptResult.Error(e.localizedMessage ?: "تعذر الاتصال بالخادم")
        }
    }
}
