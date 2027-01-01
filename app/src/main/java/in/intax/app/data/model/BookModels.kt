package `in`.intax.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class Book(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    val name: String = "",
    @SerialName("business_type")
    val businessType: String = "",
    val address: String? = null,
    val phone: String? = null,
    val pincode: String? = null,
    @SerialName("public_listing")
    @Serializable(with = FlexibleFlagSerializer::class)
    val publicListing: Boolean = false,
    @SerialName("public_name")
    val publicName: String? = null,
    @SerialName("public_slug")
    val publicSlug: String? = null,
    val area: String? = null,
    val city: String? = null,
    @SerialName("public_chat")
    @Serializable(with = FlexibleFlagSerializer::class)
    val publicChat: Boolean = false,
    val whatsapp: String? = null,
    val features: String? = null,
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val lat: Double? = null,
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val lng: Double? = null,
    @SerialName("location_source")
    val locationSource: String? = null,
    @SerialName("gstn_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val gstnId: Int? = null,
    val gstin: String? = null,
    val tradename: String? = null,
    @SerialName("user_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val userId: Int? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
)

@Serializable
data class CreateBookRequest(
    val name: String,
    @SerialName("business_type")
    val businessType: String,
    val address: String? = null,
    val phone: String? = null,
    val pincode: String? = null
)

@Serializable
data class UpdateBookRequest(
    val name: String? = null,
    @SerialName("business_type")
    val businessType: String? = null,
    val address: String? = null,
    val phone: String? = null,
    val pincode: String? = null
)

@Serializable
data class EntryField(
    val name: String = "",
    val label: String = "",
    val type: String = "text",
    val required: Boolean = false,
    val suggest: Boolean = false
)

@Serializable
data class EntryKind(
    val kind: String = "",
    val label: String = "",
    val flow: String = "in",
    val customer: Boolean = false,
    val customerRequired: Boolean = false,
    val customerLabel: String? = null,
    val supplier: Boolean = false,
    val credit: Boolean = false,
    val fields: List<EntryField> = emptyList()
)

@Serializable
data class Metric(
    val key: String = "",
    val label: String = "",
    val format: String = "money",
    val hint: String? = null
)

@Serializable
data class BusinessType(
    val slug: String = "",
    val name: String = "",
    val group: String? = null,
    val description: String = "",
    val entries: List<EntryKind> = emptyList(),
    val metrics: List<Metric> = emptyList()
)

@Serializable
data class QuickEntry(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    val kind: String = "",
    @SerialName("entry_date")
    val entryDate: String = "",
    @Serializable(with = FlexibleDoubleSerializer::class)
    val amount: Double = 0.0,
    @SerialName("paid_by")
    val paidBy: String = "cash",
    @SerialName("client_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val clientId: Int? = null,
    val data: Map<String, JsonElement> = emptyMap(),
    val note: String? = null,
    @SerialName("journal_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val journalId: Int = 0
) {
    fun dataText(key: String): String {
        val elem = data[key] ?: return ""
        if (elem is JsonNull) return ""
        return if (elem is JsonPrimitive) elem.content else elem.toString()
    }
}

@Serializable
data class QuickEntryInput(
    val kind: String,
    val amount: Double,
    @SerialName("entry_date")
    val entryDate: String,
    @SerialName("paid_by")
    val paidBy: String,
    @SerialName("client_id")
    val clientId: Int? = null,
    @SerialName("supplier_account_id")
    val supplierAccountId: Int? = null,
    val note: String? = null,
    val data: Map<String, String> = emptyMap()
)

@Serializable
data class EntriesResponse(
    val from: String = "",
    val to: String = "",
    val entries: List<QuickEntry> = emptyList(),
    val summary: Map<String, @Serializable(with = FlexibleDoubleSerializer::class) Double> = emptyMap()
)
