package `in`.intax.app

import `in`.intax.app.data.model.Book
import `in`.intax.app.data.model.EntriesResponse
import `in`.intax.app.data.model.InvoiceDetail
import `in`.intax.app.data.network.OkHttpIntaxApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SerializationTest {

    private val json = OkHttpIntaxApi.jsonCodec

    @Test
    fun decodesBookWithNumericFlagsAndStrings() {
        val raw = """
            {
              "id": "42",
              "name": "Sharma Auto Parts",
              "business_type": "retail",
              "public_listing": 1,
              "public_chat": "1",
              "lat": "28.6139",
              "lng": 77.2090,
              "gstn_id": "3"
            }
        """.trimIndent()
        val book = json.decodeFromString(Book.serializer(), raw)
        assertEquals(42, book.id)
        assertTrue(book.publicListing)
        assertTrue(book.publicChat)
        assertEquals(28.6139, book.lat ?: 0.0, 0.0001)
        assertEquals(3, book.gstnId)
    }

    @Test
    fun decodesInvoiceDetailWithStringAmountsAndSinglePShipping() {
        val raw = """
            {
              "id": 9,
              "invoice_number": "INV-2027-0001",
              "amount": "1180.00",
              "status": "sent",
              "shiping_address": "MG Road, Delhi",
              "gst_rate": "18",
              "due_date": "2027-01-20",
              "items": [
                {
                  "id": 100,
                  "description": "Brake Pad",
                  "qty": "2",
                  "rate": "500.00",
                  "amount": "1000.00"
                }
              ],
              "stock_warnings": [
                {
                  "book_stock_id": 7,
                  "product_id": 33,
                  "description": "Brake Pad",
                  "on_hand": "-1"
                }
              ]
            }
        """.trimIndent()
        val detail = json.decodeFromString(InvoiceDetail.serializer(), raw)
        assertEquals(1180.0, detail.amount, 0.001)
        assertEquals("MG Road, Delhi", detail.shippingAddress)
        assertEquals(18.0, detail.gstRate, 0.001)
        assertEquals(1, detail.items.size)
        assertEquals(1, detail.stockWarnings.size)
        assertEquals(-1.0, detail.stockWarnings[0].onHand, 0.001)
    }

    @Test
    fun decodesEntriesResponseWithMixedDataMap() {
        val raw = """
            {
              "from": "2027-01-01",
              "to": "2027-01-31",
              "entries": [
                {
                  "id": 5,
                  "kind": "sale",
                  "entry_date": "2027-01-05",
                  "amount": "750.50",
                  "paid_by": "cash",
                  "data": { "qty": 3, "item_name": "Oil Filter" }
                }
              ],
              "summary": { "sales": "750.50", "count": 1 }
            }
        """.trimIndent()
        val res = json.decodeFromString(EntriesResponse.serializer(), raw)
        assertEquals(1, res.entries.size)
        assertEquals(750.5, res.entries[0].amount, 0.001)
        assertEquals("Oil Filter", res.entries[0].dataText("item_name"))
        assertEquals("3", res.entries[0].dataText("qty"))
        assertEquals(750.5, res.summary["sales"] ?: 0.0, 0.001)
    }
}
