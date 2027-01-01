package `in`.intax.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BookStock(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    @Serializable(with = FlexibleFlagSerializer::class)
    val enable: Boolean = true,
    @Serializable(with = FlexibleDoubleSerializer::class)
    @SerialName("on_hand")
    val onHand: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    @SerialName("low_stock")
    val lowStock: Double = 3.0,
    @Serializable(with = FlexibleFlagSerializer::class)
    val publish: Boolean = false,
    @SerialName("public_price")
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val publicPrice: Double? = null,
    @SerialName("unit_cost")
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val unitCost: Double? = null,
    @SerialName("unit_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val unitId: Int? = null,
    @SerialName("book_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val bookId: Int = 0,
    @SerialName("product_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val productId: Int = 0,
    @SerialName("account_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val accountId: Int = 0,
    @SerialName("updated_at")
    val updatedAt: String? = null
) {
    val isOutOfStock: Boolean get() = onHand <= 0.0
    val isLowStock: Boolean get() = onHand > 0.0 && onHand <= lowStock
}

@Serializable
data class StockMovement(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val qty: Double = 0.0,
    val kind: String = "",
    @SerialName("unit_cost")
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val unitCost: Double? = null,
    val note: String? = null,
    @SerialName("invoice_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val invoiceId: Int? = null,
    @SerialName("book_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val bookId: Int = 0,
    @SerialName("book_stock_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val bookStockId: Int = 0,
    @SerialName("created_at")
    val createdAt: String? = null
)

@Serializable
data class StockLedgerResponse(
    val stock: BookStock,
    val movements: List<StockMovement> = emptyList()
)

@Serializable
data class RecordMovementInput(
    val kind: String,
    val qty: Double,
    @SerialName("unit_cost")
    val unitCost: Double? = null,
    @SerialName("paid_by")
    val paidBy: String? = null,
    @SerialName("contra_account_id")
    val contraAccountId: Int? = null,
    val note: String? = null
)

@Serializable
data class StockSettingsInput(
    @SerialName("low_stock")
    val lowStock: Double? = null,
    val publish: Boolean? = null,
    @SerialName("public_price")
    val publicPrice: Double? = null
)

@Serializable
data class CreateStockInput(
    @SerialName("product_id")
    val productId: Int,
    @SerialName("account_id")
    val accountId: Int,
    @SerialName("unit_id")
    val unitId: Int? = null,
    @SerialName("low_stock")
    val lowStock: Double = 3.0,
    @SerialName("opening_qty")
    val openingQty: Double = 0.0,
    @SerialName("unit_cost")
    val unitCost: Double? = null,
    @SerialName("paid_by")
    val paidBy: String? = null,
    @SerialName("contra_account_id")
    val contraAccountId: Int? = null
)

@Serializable
data class Product(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    val name: String = "",
    @SerialName("unit_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val unitId: Int = 0,
    @SerialName("category_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val categoryId: Int? = null,
    @SerialName("brand_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val brandId: Int? = null,
    @SerialName("short_description")
    val shortDescription: String? = null,
    @Serializable(with = FlexibleFlagSerializer::class)
    val enable: Boolean = true
)

@Serializable
data class UnitItem(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    val name: String = ""
)

@Serializable
data class Category(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    val name: String = ""
)

@Serializable
data class Brand(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    val name: String = ""
)

@Serializable
data class BookAsset(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    val name: String = "",
    val description: String? = null,
    @SerialName("product_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val productId: Int = 0,
    @SerialName("account_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val accountId: Int = 0,
    @Serializable(with = FlexibleFlagSerializer::class)
    val enable: Boolean = true
)

@Serializable
data class Consumable(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    val name: String = "",
    @SerialName("category_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val categoryId: Int? = null
)

@Serializable
data class BookServicePrice(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    val name: String = "",
    @Serializable(with = FlexibleIntSerializer::class)
    val day: Int = 0,
    @Serializable(with = FlexibleIntSerializer::class)
    val month: Int = 0,
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val mrp: Double? = null,
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val amount: Double? = null,
    @SerialName("gst_rate")
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val gstRate: Double? = null
)

@Serializable
data class BookServicePlan(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    val name: String = "",
    @Serializable(with = FlexibleFlagSerializer::class)
    val enable: Boolean = true,
    @SerialName("service_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val serviceId: Int = 0,
    @SerialName("book_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val bookId: Int = 0,
    @SerialName("product_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val productId: Int? = null,
    @SerialName("service_name")
    val serviceName: String = "",
    val kind: String? = null,
    val prices: List<BookServicePrice> = emptyList()
)
