package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import com.example.domain.ClosedShift
import com.example.domain.CustomerWithTransactions
import com.example.domain.Expense
import com.example.domain.TransactionKind
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.json.JSONArray
import org.json.JSONObject

object QrSignatureUtils {

    /**
     * Exact port of the web app's cyrb53 53-bit hash encoded in base36.
     */
    fun cyrbHash(text: String): String {
        var a = 0xdeadbeef.toInt()
        var b = 0x41c6ce57
        for (i in text.indices) {
            val c = text[i].code
            a = (a xor c) * 2654435761.toInt()
            b = (b xor c) * 1597334677
        }
        a = ((a xor (a ushr 16)) * 2246822507.toInt()) xor ((b xor (b ushr 13)) * 3266489909.toInt())
        b = ((b xor (b ushr 16)) * 2246822507.toInt()) xor ((a xor (a ushr 13)) * 3266489909.toInt())
        val high = (2097151L and b.toLong())
        val low = a.toLong() and 0xffffffffL
        val combined = 4294967296L * high + low
        return combined.toString(36)
    }

    fun computeDaySignature(
        date: String,
        closedShifts: List<ClosedShift>,
        customers: List<CustomerWithTransactions>,
        expenses: List<Expense>
    ): String {
        val dayShifts = closedShifts.filter { it.date == date }
        val allTx = customers.flatMap { c -> c.transactions.map { c.id to it } }

        fun shiftCredit(shiftId: Long, kind: TransactionKind): Double =
            allTx.sumOf { (_, t) -> if (t.shiftId == shiftId && t.kind == kind) t.amount else 0.0 }

        val shArray = JSONArray()
        dayShifts.forEach { sh ->
            val arr = JSONArray().apply {
                put(sh.id)
                put(sh.workerName)
                put(cleanNum(sh.totalAmount))
                put(cleanNum(sh.petrolLiters))
                put(cleanNum(sh.dieselLiters))
                put(cleanNum(shiftCredit(sh.id, TransactionKind.WITHDRAWAL)))
                put(cleanNum(shiftCredit(sh.id, TransactionKind.PAYMENT)))
                if (sh.workerWage != 0.0) put(cleanNum(sh.workerWage))
            }
            shArray.put(arr)
        }

        val txArray = JSONArray()
        allTx.forEach { (cid, t) ->
            if (t.date == date) {
                txArray.put(JSONArray().apply {
                    put(cid)
                    put(t.kind.code)
                    put(cleanNum(t.amount))
                    put(t.fuelType?.code ?: "")
                    put(cleanNum(t.liters))
                    put(t.machineId)
                    put(t.shiftId ?: 0L)
                })
            }
        }

        val exArray = JSONArray()
        expenses.filter { it.date == date }.forEach { ex ->
            exArray.put(JSONArray().apply {
                put(ex.description)
                put(cleanNum(ex.amount))
            })
        }

        val root = JSONObject().apply {
            put("sh", shArray)
            put("tx", txArray)
            put("ex", exArray)
        }
        return cyrbHash(root.toString())
    }

    private fun cleanNum(v: Double): Number {
        val longVal = v.toLong()
        return if (v == longVal.toDouble()) longVal else v
    }

    fun buildVerificationLink(date: String, signature: String): String {
        return "fuelstation://report-$date-$signature"
    }

    fun generateQrBitmap(content: String, sizePx: Int = 360): Bitmap? {
        return try {
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        } catch (_: Exception) {
            null
        }
    }
}
