package `in`.intax.app.core

import `in`.intax.app.data.model.InvoiceItemInput
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

data class InvoiceTotals(
    val subtotal: Double,
    val cgst: Double,
    val sgst: Double,
    val total: Double
)

data class LeadListItem(
    val productId: Int,
    val qty: Int
)

object Formatters {

    private val isoDateFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val shortDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    private val listItemsRegex = Regex("^/list\\?items=([0-9x,]+)$")

    fun round2(value: Double): Double {
        if (!value.isFinite()) return 0.0
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    /** Formats a number using Indian lakh/crore grouping (e.g. ₹1,23,456.00). */
    fun formatInr(amount: Double, showDecimals: Boolean = true): String {
        val safe = if (amount.isFinite()) amount else 0.0
        val negative = safe < -0.0001
        val scaled = BigDecimal.valueOf(abs(safe))
            .setScale(if (showDecimals) 2 else 0, RoundingMode.HALF_UP)
        val plain = scaled.toPlainString()
        val dotIndex = plain.indexOf('.')
        val integerPart = if (dotIndex >= 0) plain.substring(0, dotIndex) else plain
        val fractionPart = if (dotIndex >= 0) plain.substring(dotIndex) else ""

        val grouped = groupIndianDigits(integerPart)
        val sign = if (negative) "-" else ""
        return "$sign₹$grouped$fractionPart"
    }

    private fun groupIndianDigits(digits: String): String {
        if (digits.length <= 3) return digits
        val lastThree = digits.substring(digits.length - 3)
        val rest = digits.substring(0, digits.length - 3)
        val sb = StringBuilder()
        var count = 0
        for (i in rest.length - 1 downTo 0) {
            sb.append(rest[i])
            count++
            if (count == 2 && i > 0) {
                sb.append(',')
                count = 0
            }
        }
        return sb.reverse().append(',').append(lastThree).toString()
    }

    fun formatMetric(value: Double, format: String): String {
        return when (format.lowercase(Locale.ROOT)) {
            "money" -> formatInr(value, showDecimals = value % 1.0 != 0.0)
            "percent" -> "${trimZeros(round2(value))}%"
            else -> trimZeros(round2(value))
        }
    }

    fun trimZeros(value: Double): String {
        if (!value.isFinite()) return "0"
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    }

    fun isoToday(today: LocalDate = LocalDate.now()): String = today.format(isoDateFormatter)

    fun isoDaysAgo(days: Int, today: LocalDate = LocalDate.now()): String =
        today.minusDays(days.toLong()).format(isoDateFormatter)

    fun isoDaysFromNow(days: Int, today: LocalDate = LocalDate.now()): String =
        today.plusDays(days.toLong()).format(isoDateFormatter)

    fun shortDate(iso: String?): String {
        if (iso.isNullOrBlank()) return "—"
        val datePart = iso.trim().take(10)
        return try {
            LocalDate.parse(datePart, isoDateFormatter).format(shortDateFormatter)
        } catch (_: Exception) {
            datePart
        }
    }

    /** Effective status: an unpaid draft/sent invoice past its due date is overdue. */
    fun effectiveInvoiceStatus(
        status: String?,
        dueDate: String?,
        today: LocalDate = LocalDate.now()
    ): String {
        val s = (status ?: "draft").trim().lowercase(Locale.ROOT).ifEmpty { "draft" }
        if ((s == "sent" || s == "draft") && !dueDate.isNullOrBlank()) {
            val datePart = dueDate.trim().take(10)
            val parsed = try {
                LocalDate.parse(datePart, isoDateFormatter)
            } catch (_: Exception) {
                null
            }
            if (parsed != null && parsed.isBefore(today)) {
                return "overdue"
            }
        }
        return s
    }

    /** Matches backend InvoiceController.ts rounding & CGST/SGST split. */
    fun calculateInvoiceTotals(items: List<InvoiceItemInput>, gstRate: Double): InvoiceTotals {
        val safeRate = if (gstRate.isFinite() && gstRate >= 0) gstRate else 0.0
        val subtotal = round2(
            items.sumOf { item ->
                val qty = if (item.qty.isFinite() && item.qty > 0) item.qty else 0.0
                val rate = if (item.rate.isFinite() && item.rate >= 0) round2(item.rate) else 0.0
                round2(qty * rate)
            }
        )
        val totalTax = round2(subtotal * safeRate / 100.0)
        val cgst = round2(totalTax / 2.0)
        val sgst = round2(totalTax - cgst)
        val total = round2(subtotal + totalTax)
        return InvoiceTotals(subtotal = subtotal, cgst = cgst, sgst = sgst, total = total)
    }

    /** Parses products from a 0op.in enquiry list page path like "/list?items=12x2,15x1". */
    fun parseLeadListItems(page: String?): List<LeadListItem> {
        if (page.isNullOrBlank()) return emptyList()
        val match = listItemsRegex.matchEntire(page.trim()) ?: return emptyList()
        return match.groupValues[1]
            .split(',')
            .mapNotNull { part ->
                val pair = part.split('x')
                if (pair.size != 2) return@mapNotNull null
                val productId = pair[0].toIntOrNull() ?: return@mapNotNull null
                val qty = pair[1].toIntOrNull() ?: return@mapNotNull null
                if (productId > 0 && qty > 0) LeadListItem(productId, qty) else null
            }
    }

    /** Normalises a phone number to digits with country code (10-digit Indian numbers -> 91xxxxxxxxxx). */
    fun normaliseWhatsappDigits(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return when {
            digits.length == 10 -> "91$digits"
            digits.length == 11 && digits.startsWith("0") -> "91${digits.substring(1)}"
            else -> digits
        }
    }

    fun normaliseBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return "https://intax.in"
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }
}
