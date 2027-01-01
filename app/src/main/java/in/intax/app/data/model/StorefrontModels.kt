package `in`.intax.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Lead(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    val channel: String = "whatsapp",
    val source: String = "manual",
    val status: String = "new",
    val name: String? = null,
    val phone: String? = null,
    val note: String? = null,
    val page: String? = null,
    @SerialName("external_ref")
    val externalRef: String? = null,
    @SerialName("book_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val bookId: Int = 0,
    @SerialName("product_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val productId: Int? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
)

@Serializable
data class LeadInput(
    val name: String? = null,
    val phone: String? = null,
    val note: String? = null,
    val channel: String? = null,
    val source: String? = null,
    val status: String? = null,
    @SerialName("product_id")
    val productId: Int? = null
)

@Serializable
data class StorefrontView(
    val logo: String? = null,
    val cover: String? = null,
    val about: String? = null,
    val accent: String? = null
)

@Serializable
data class StorefrontInput(
    val about: String? = null,
    val accent: String? = null
)

@Serializable
data class Listing(
    @SerialName("public_listing")
    @Serializable(with = FlexibleFlagSerializer::class)
    val publicListing: Boolean = false,
    @SerialName("public_name")
    val publicName: String = "",
    @SerialName("public_slug")
    val publicSlug: String = "",
    val area: String = "",
    val city: String = "",
    @SerialName("public_chat")
    @Serializable(with = FlexibleFlagSerializer::class)
    val publicChat: Boolean = false,
    val whatsapp: String = "",
    val pincode: String = "",
    val name: String = "",
    val url: String? = null,
    @SerialName("short_url")
    val shortUrl: String? = null,
    @SerialName("published_items")
    @Serializable(with = FlexibleIntSerializer::class)
    val publishedItems: Int = 0,
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val lat: Double? = null,
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val lng: Double? = null,
    @SerialName("location_source")
    val locationSource: String? = null,
    @SerialName("maps_url")
    val mapsUrl: String? = null,
    val storefront: StorefrontView = StorefrontView()
)

@Serializable
data class ListingInput(
    @SerialName("public_listing")
    val publicListing: Boolean,
    @SerialName("public_name")
    val publicName: String,
    @SerialName("public_slug")
    val publicSlug: String,
    val area: String,
    val city: String,
    @SerialName("public_chat")
    val publicChat: Boolean,
    val whatsapp: String,
    val storefront: StorefrontInput? = null
)
