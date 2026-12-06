package app.repairbench.android.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.abs

data class LineItemInput(
    val quantityHundredths: Int,
    val unitPriceMinor: Long,
    val unitCostMinor: Long?
)

data class PaymentInput(
    val type: PaymentType,
    val amountMinor: Long
)

data class FinancialSummary(
    val subtotalMinor: Long,
    val discountMinor: Long,
    val taxableBaseMinor: Long,
    val taxMinor: Long,
    val grandTotalMinor: Long,
    val totalDepositsMinor: Long,
    val totalPaymentsMinor: Long,
    val totalRefundsMinor: Long,
    val netPaidMinor: Long,
    val balanceDueMinor: Long,
    val totalPartCostMinor: Long,
    val hasPartCostData: Boolean,
    val netMarginMinor: Long,
    val paymentStatus: PaymentStatus
)

object FinancialCalculator {

    /**
     * Exact integer calculation using BigDecimal HALF_UP rounding.
     * Quantity is stored in hundredths (100 = 1.00 unit, 150 = 1.50 hours).
     * Tax rate is stored in basis points (1800 = 18.00%).
     */
    fun lineTotalMinor(quantityHundredths: Int, unitPriceMinor: Long): Long {
        val raw = BigDecimal.valueOf(unitPriceMinor)
            .multiply(BigDecimal.valueOf(quantityHundredths.toLong()))
            .divide(BigDecimal.valueOf(100L), 0, RoundingMode.HALF_UP)
        return raw.longValueExact()
    }

    fun calculate(
        items: List<LineItemInput>,
        payments: List<PaymentInput>,
        discountMinor: Long,
        taxRateBps: Int,
        taxEnabled: Boolean,
        fallbackEstimateMinor: Long? = null
    ): FinancialSummary {
        val subtotal = items.sumOf { lineTotalMinor(it.quantityHundredths, it.unitPriceMinor) }
        val effectiveBase = if (items.isNotEmpty()) subtotal else (fallbackEstimateMinor ?: 0L)
        val safeDiscount = discountMinor.coerceIn(0L, effectiveBase)
        val taxableBase = (effectiveBase - safeDiscount).coerceAtLeast(0L)

        val tax = if (taxEnabled && taxRateBps > 0 && taxableBase > 0L) {
            BigDecimal.valueOf(taxableBase)
                .multiply(BigDecimal.valueOf(taxRateBps.toLong()))
                .divide(BigDecimal.valueOf(10_000L), 0, RoundingMode.HALF_UP)
                .longValueExact()
        } else {
            0L
        }

        val grandTotal = taxableBase + tax

        var deposits = 0L
        var regularPayments = 0L
        var refunds = 0L
        for (p in payments) {
            val amount = abs(p.amountMinor)
            when (p.type) {
                PaymentType.DEPOSIT -> deposits += amount
                PaymentType.PAYMENT -> regularPayments += amount
                PaymentType.REFUND -> refunds += amount
            }
        }

        val netPaid = (deposits + regularPayments) - refunds
        val balanceDue = grandTotal - netPaid

        var hasCost = false
        var totalCost = 0L
        for (item in items) {
            if (item.unitCostMinor != null && item.unitCostMinor > 0L) {
                hasCost = true
                totalCost += lineTotalMinor(item.quantityHundredths, item.unitCostMinor)
            }
        }
        val netMargin = taxableBase - totalCost

        val paymentStatus = when {
            grandTotal == 0L && netPaid == 0L -> PaymentStatus.UNPAID
            balanceDue < 0L -> PaymentStatus.OVERPAID
            balanceDue == 0L && grandTotal > 0L -> PaymentStatus.PAID
            netPaid <= 0L -> PaymentStatus.UNPAID
            deposits > 0L && regularPayments == 0L -> PaymentStatus.DEPOSIT_PAID
            else -> PaymentStatus.PARTIALLY_PAID
        }

        return FinancialSummary(
            subtotalMinor = subtotal,
            discountMinor = safeDiscount,
            taxableBaseMinor = taxableBase,
            taxMinor = tax,
            grandTotalMinor = grandTotal,
            totalDepositsMinor = deposits,
            totalPaymentsMinor = regularPayments,
            totalRefundsMinor = refunds,
            netPaidMinor = netPaid,
            balanceDueMinor = balanceDue,
            totalPartCostMinor = totalCost,
            hasPartCostData = hasCost,
            netMarginMinor = netMargin,
            paymentStatus = paymentStatus
        )
    }

    fun fractionDigitsFor(currencyCode: String): Int {
        return try {
            Currency.getInstance(currencyCode).defaultFractionDigits.coerceAtLeast(0)
        } catch (_: Exception) {
            2
        }
    }

    fun symbolFor(currencyCode: String): String {
        return try {
            Currency.getInstance(currencyCode).symbol
        } catch (_: Exception) {
            currencyCode
        }
    }

    fun formatMoney(amountMinor: Long, currencyCode: String, locale: Locale = Locale.getDefault()): String {
        val digits = fractionDigitsFor(currencyCode)
        val major = BigDecimal.valueOf(amountMinor, digits)
        return try {
            val nf = NumberFormat.getCurrencyInstance(locale)
            nf.currency = Currency.getInstance(currencyCode)
            nf.minimumFractionDigits = digits
            nf.maximumFractionDigits = digits
            nf.format(major)
        } catch (_: Exception) {
            "$currencyCode ${major.toPlainString()}"
        }
    }

    fun parseMajorToMinor(input: String, currencyCode: String): Long? {
        val cleaned = input.trim().replace(",", ".")
            .filter { it.isDigit() || it == '.' || it == '-' }
        if (cleaned.isEmpty() || cleaned == "-" || cleaned == ".") return null
        val digits = fractionDigitsFor(currencyCode)
        return try {
            val bd = BigDecimal(cleaned)
            bd.movePointRight(digits).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun minorToEditableMajor(amountMinor: Long, currencyCode: String): String {
        val digits = fractionDigitsFor(currencyCode)
        return BigDecimal.valueOf(amountMinor, digits).toPlainString()
    }

    fun formatQuantity(quantityHundredths: Int): String {
        val bd = BigDecimal.valueOf(quantityHundredths.toLong(), 2).stripTrailingZeros()
        return bd.toPlainString()
    }

    fun parseQuantityToHundredths(input: String): Int? {
        val cleaned = input.trim().replace(",", ".")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            val hundredths = bd.movePointRight(2).setScale(0, RoundingMode.HALF_UP).intValueExact()
            if (hundredths <= 0) null else hundredths
        } catch (_: Exception) {
            null
        }
    }

    fun formatTaxBps(bps: Int): String {
        val bd = BigDecimal.valueOf(bps.toLong(), 2).stripTrailingZeros()
        return "${bd.toPlainString()}%"
    }

    fun parsePercentToBps(input: String): Int? {
        val cleaned = input.trim().replace(",", ".").replace("%", "")
        if (cleaned.isEmpty()) return 0
        return try {
            val bd = BigDecimal(cleaned)
            bd.movePointRight(2).setScale(0, RoundingMode.HALF_UP).intValueExact().coerceIn(0, 10000)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Validates a 15-digit IMEI using the Luhn algorithm.
     * Returns true if valid IMEI OR if the string is not a 15-digit numeric string (non-blocking for serials).
     */
    fun isImeiLuhnWarningNeeded(imeiOrSerial: String): Boolean {
        val trimmed = imeiOrSerial.trim()
        if (trimmed.length != 15 || !trimmed.all { it.isDigit() }) return false
        return !passesLuhn(trimmed)
    }

    fun passesLuhn(digits: String): Boolean {
        if (digits.isEmpty() || !digits.all { it.isDigit() }) return false
        var sum = 0
        var doubleDigit = false
        for (i in digits.length - 1 downTo 0) {
            var d = digits[i] - '0'
            if (doubleDigit) {
                d *= 2
                if (d > 9) d -= 9
            }
            sum += d
            doubleDigit = !doubleDigit
        }
        return sum % 10 == 0
    }
}
