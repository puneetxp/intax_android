package `in`.intax.app

import `in`.intax.app.core.Formatters
import `in`.intax.app.core.LeadListItem
import `in`.intax.app.data.model.InvoiceItemInput
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class FormattersTest {

    @Test
    fun formatInr_indianGrouping() {
        assertEquals("₹0.00", Formatters.formatInr(0.0))
        assertEquals("₹999.00", Formatters.formatInr(999.0))
        assertEquals("₹1,000.00", Formatters.formatInr(1000.0))
        assertEquals("₹1,23,456.78", Formatters.formatInr(123456.78))
        assertEquals("₹1,00,00,000", Formatters.formatInr(10000000.0, showDecimals = false))
        assertEquals("-₹12,500.50", Formatters.formatInr(-12500.5))
    }

    @Test
    fun calculateInvoiceTotals_matchesBackendSplit() {
        val items = listOf(
            InvoiceItemInput("Helmet", "6506", qty = 2.0, rate = 1500.0),
            InvoiceItemInput("Gloves", "6216", qty = 1.0, rate = 499.0)
        )
        val totals = Formatters.calculateInvoiceTotals(items, 18.0)
        assertEquals(3499.0, totals.subtotal, 0.001)
        assertEquals(314.91, totals.cgst, 0.001)
        assertEquals(314.91, totals.sgst, 0.001)
        assertEquals(4128.82, totals.total, 0.001)
    }

    @Test
    fun effectiveInvoiceStatus_marksPastDueUnpaidAsOverdue() {
        val today = LocalDate.of(2027, 1, 15)
        assertEquals("overdue", Formatters.effectiveInvoiceStatus("sent", "2027-01-10", today))
        assertEquals("overdue", Formatters.effectiveInvoiceStatus("draft", "2027-01-14", today))
        assertEquals("sent", Formatters.effectiveInvoiceStatus("sent", "2027-01-15", today))
        assertEquals("paid", Formatters.effectiveInvoiceStatus("paid", "2027-01-01", today))
        assertEquals("cancelled", Formatters.effectiveInvoiceStatus("cancelled", "2027-01-01", today))
    }

    @Test
    fun parseLeadListItems_parsesValidAndRejectsInvalid() {
        assertEquals(
            listOf(LeadListItem(12, 2), LeadListItem(15, 1)),
            Formatters.parseLeadListItems("/list?items=12x2,15x1")
        )
        assertEquals(emptyList<LeadListItem>(), Formatters.parseLeadListItems("/product/12"))
        assertEquals(emptyList<LeadListItem>(), Formatters.parseLeadListItems(null))
        assertEquals(emptyList<LeadListItem>(), Formatters.parseLeadListItems("/list?items=abc"))
    }

    @Test
    fun normaliseWhatsappDigits_indianAndInternational() {
        assertEquals("919876543210", Formatters.normaliseWhatsappDigits("98765 43210"))
        assertEquals("919876543210", Formatters.normaliseWhatsappDigits("09876543210"))
        assertEquals("447700900123", Formatters.normaliseWhatsappDigits("+44 7700 900123"))
        assertEquals("", Formatters.normaliseWhatsappDigits("   "))
    }
}
