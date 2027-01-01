package `in`.intax.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Client(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    val name: String = "",
    val email: String? = null,
    val phone: String? = null,
    val address: String? = null,
    val gstin: String? = null,
    val state: String? = null,
    @SerialName("book_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val bookId: Int = 0,
    @Serializable(with = FlexibleFlagSerializer::class)
    val enable: Boolean = true,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
)

@Serializable
data class ClientInput(
    val name: String,
    val email: String? = null,
    val phone: String? = null,
    val address: String? = null,
    val gstin: String? = null,
    val state: String? = null
)

@Serializable
data class Invoice(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    @SerialName("invoice_number")
    val invoiceNumber: String = "",
    @Serializable(with = FlexibleDoubleSerializer::class)
    val amount: Double = 0.0,
    val status: String = "draft",
    // Keep exact backend wire spelling ("shiping_address" with single 'p')
    @SerialName("shiping_address")
    val shippingAddress: String? = null,
    @SerialName("gst_rate")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val gstRate: Double = 18.0,
    @SerialName("due_date")
    val dueDate: String = "",
    @SerialName("recovered_at")
    val recoveredAt: String? = null,
    @SerialName("payment_method")
    val paymentMethod: String? = null,
    val notes: String? = null,
    @SerialName("book_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val bookId: Int = 0,
    @SerialName("user_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val userId: Int = 0,
    @SerialName("client_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val clientId: Int? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
)

@Serializable
data class InvoiceItem(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    val description: String = "",
    val hsn: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val qty: Double = 1.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val rate: Double = 0.0,
    @SerialName("cgst_rate")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val cgstRate: Double = 0.0,
    @SerialName("sgst_rate")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val sgstRate: Double = 0.0,
    @SerialName("igst_rate")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val igstRate: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val amount: Double = 0.0,
    @SerialName("invoice_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val invoiceId: Int = 0,
    @SerialName("product_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val productId: Int? = null,
    @SerialName("service_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val serviceId: Int? = null,
    @SerialName("service_plan_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val servicePlanId: Int? = null,
    @SerialName("service_plan_price_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val servicePlanPriceId: Int? = null
)

@Serializable
data class StockWarning(
    @SerialName("book_stock_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val bookStockId: Int = 0,
    @SerialName("product_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val productId: Int = 0,
    val description: String = "",
    @SerialName("on_hand")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val onHand: Double = 0.0
)

@Serializable
data class InvoiceDetail(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    @SerialName("invoice_number")
    val invoiceNumber: String = "",
    @Serializable(with = FlexibleDoubleSerializer::class)
    val amount: Double = 0.0,
    val status: String = "draft",
    @SerialName("shiping_address")
    val shippingAddress: String? = null,
    @SerialName("gst_rate")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val gstRate: Double = 18.0,
    @SerialName("due_date")
    val dueDate: String = "",
    @SerialName("recovered_at")
    val recoveredAt: String? = null,
    @SerialName("payment_method")
    val paymentMethod: String? = null,
    val notes: String? = null,
    @SerialName("book_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val bookId: Int = 0,
    @SerialName("user_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val userId: Int = 0,
    @SerialName("client_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val clientId: Int? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
    val items: List<InvoiceItem> = emptyList(),
    val client: Client? = null,
    @SerialName("stock_warnings")
    val stockWarnings: List<StockWarning> = emptyList(),
    @SerialName("seller_gstin")
    val sellerGstin: String? = null,
    @SerialName("seller_tradename")
    val sellerTradename: String? = null
)

@Serializable
data class InvoiceItemInput(
    val description: String,
    val hsn: String? = null,
    val qty: Double,
    val rate: Double,
    @SerialName("product_id")
    val productId: Int? = null,
    @SerialName("service_id")
    val serviceId: Int? = null,
    @SerialName("service_plan_id")
    val servicePlanId: Int? = null,
    @SerialName("service_plan_price_id")
    val servicePlanPriceId: Int? = null
)

@Serializable
data class InvoiceInput(
    @SerialName("client_id")
    val clientId: Int? = null,
    @SerialName("invoice_number")
    val invoiceNumber: String? = null,
    @SerialName("due_date")
    val dueDate: String,
    @SerialName("gst_rate")
    val gstRate: Double,
    val status: String = "draft",
    @SerialName("shiping_address")
    val shippingAddress: String? = null,
    @SerialName("payment_method")
    val paymentMethod: String? = null,
    val notes: String? = null,
    val items: List<InvoiceItemInput>
)

@Serializable
data class InvoiceStatusPatch(
    val status: String,
    @SerialName("payment_method")
    val paymentMethod: String? = null,
    @SerialName("recovered_at")
    val recoveredAt: String? = null
)

@Serializable
data class SendEmailRequest(
    val to: String? = null,
    @SerialName("customer_name")
    val customerName: String? = null
)

@Serializable
data class SendWhatsappRequest(
    val to: String? = null
)

@Serializable
data class SendWhatsappResponse(
    val success: Boolean = false,
    val to: String? = null
)
