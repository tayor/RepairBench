package app.repairbench.android

import app.repairbench.android.domain.model.FinancialCalculator
import app.repairbench.android.domain.model.LineItemInput
import app.repairbench.android.domain.model.PaymentInput
import app.repairbench.android.domain.model.PaymentStatus
import app.repairbench.android.domain.model.PaymentType
import app.repairbench.android.service.QrCodeService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialCalculatorTest {

    @Test
    fun calculatesSubtotalTaxHalfUpAndBalanceAccurately() {
        // 1.5 hrs @ $55.00 = $82.50 (8250 cents) + 1 part @ $62.50 (6250 cents) = $145.00 (14500 cents)
        // Tax @ 8.25% (825 bps) -> 14500 * 825 / 10000 = 1196.25 -> HALF_UP = 1196 cents
        // Grand Total = 15696 cents; Deposit = 5000 cents; Balance = 10696 cents
        val summary = FinancialCalculator.calculate(
            items = listOf(
                LineItemInput(quantityHundredths = 150, unitPriceMinor = 5500L, unitCostMinor = 0L),
                LineItemInput(quantityHundredths = 100, unitPriceMinor = 6250L, unitCostMinor = 2800L)
            ),
            payments = listOf(
                PaymentInput(type = PaymentType.DEPOSIT, amountMinor = 5000L)
            ),
            discountMinor = 0L,
            taxRateBps = 825,
            taxEnabled = true
        )

        assertEquals(14500L, summary.subtotalMinor)
        assertEquals(1196L, summary.taxMinor)
        assertEquals(15696L, summary.grandTotalMinor)
        assertEquals(5000L, summary.netPaidMinor)
        assertEquals(10696L, summary.balanceDueMinor)
        assertEquals(PaymentStatus.DEPOSIT_PAID, summary.paymentStatus)
        assertTrue(summary.hasPartCostData)
        assertEquals(2800L, summary.totalPartCostMinor)
        assertEquals(11700L, summary.netMarginMinor)
    }

    @Test
    fun handlesRefundAndOverpaymentStates() {
        val overpaid = FinancialCalculator.calculate(
            items = listOf(LineItemInput(100, 5000L, null)),
            payments = listOf(
                PaymentInput(PaymentType.DEPOSIT, 3000L),
                PaymentInput(PaymentType.PAYMENT, 3000L)
            ),
            discountMinor = 0L,
            taxRateBps = 0,
            taxEnabled = false
        )
        assertEquals(-1000L, overpaid.balanceDueMinor)
        assertEquals(PaymentStatus.OVERPAID, overpaid.paymentStatus)

        val afterRefund = FinancialCalculator.calculate(
            items = listOf(LineItemInput(100, 5000L, null)),
            payments = listOf(
                PaymentInput(PaymentType.DEPOSIT, 3000L),
                PaymentInput(PaymentType.PAYMENT, 3000L),
                PaymentInput(PaymentType.REFUND, 1000L)
            ),
            discountMinor = 0L,
            taxRateBps = 0,
            taxEnabled = false
        )
        assertEquals(0L, afterRefund.balanceDueMinor)
        assertEquals(PaymentStatus.PAID, afterRefund.paymentStatus)
    }

    @Test
    fun parsesAndFormatsZeroTwoAndThreeDecimalCurrencies() {
        // USD (2 decimals)
        assertEquals(12345L, FinancialCalculator.parseMajorToMinor("123.45", "USD"))
        assertEquals("123.45", FinancialCalculator.minorToEditableMajor(12345L, "USD"))

        // JPY (0 decimals)
        assertEquals(0, FinancialCalculator.fractionDigitsFor("JPY"))
        assertEquals(1500L, FinancialCalculator.parseMajorToMinor("1500", "JPY"))
        assertEquals("1500", FinancialCalculator.minorToEditableMajor(1500L, "JPY"))

        // KWD (3 decimals)
        assertEquals(3, FinancialCalculator.fractionDigitsFor("KWD"))
        assertEquals(12500L, FinancialCalculator.parseMajorToMinor("12.500", "KWD"))
        assertEquals("12.500", FinancialCalculator.minorToEditableMajor(12500L, "KWD"))
    }

    @Test
    fun validatesImeiLuhnAndIgnoresAlphanumericSerials() {
        // Valid 15-digit IMEI from PRD Appendix A
        assertFalse(FinancialCalculator.isImeiLuhnWarningNeeded("356938035643809"))
        // Invalid checksum 15-digit numeric string -> soft warning
        assertTrue(FinancialCalculator.isImeiLuhnWarningNeeded("356938035643800"))
        // Laptop alphanumeric serial -> no warning
        assertFalse(FinancialCalculator.isImeiLuhnWarningNeeded("C02ZK1ABMD6T"))
    }

    @Test
    fun buildsDeterministicQrPayload() {
        val payload = QrCodeService.buildTicketPayload(
            ticketNumber = "RB-0142",
            ticketId = "8f3a9c12-4b21-4d8e-9a10-2e6f1c9a0011"
        )
        assertEquals("repairbench://ticket/RB-0142?id=8f3a9c12", payload)
    }
}
