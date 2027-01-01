package `in`.intax.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Account(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    val name: String = "",
    @SerialName("book_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val bookId: Int = 0,
    @SerialName("account_type_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val accountTypeId: Int = 0,
    @SerialName("account_type_company_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val accountTypeCompanyId: Int? = null,
    @SerialName("gstn_id")
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val gstnId: Int? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
)

@Serializable
data class AccountType(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    val name: String = ""
)

@Serializable
data class CreateAccountInput(
    val name: String,
    @SerialName("account_type_id")
    val accountTypeId: Int
)

@Serializable
data class Journal(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val amount: Double = 0.0,
    val narration: String = "",
    @SerialName("book_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val bookId: Int = 0,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
)

@Serializable
data class JournalDetail(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val amount: Double = 0.0,
    @SerialName("account_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val accountId: Int = 0,
    @SerialName("journal_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val journalId: Int = 0,
    @SerialName("book_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val bookId: Int = 0,
    @SerialName("created_at")
    val createdAt: String? = null
)

@Serializable
data class JournalLineInput(
    @SerialName("account_id")
    val accountId: Int,
    val amount: Double,
    @SerialName("book_stock_id")
    val bookStockId: Int? = null,
    val qty: Double? = null
)

@Serializable
data class CreateJournalRequest(
    val narration: String,
    val entry: List<JournalLineInput>
)

@Serializable
data class CreateJournalResponse(
    val journal: Journal,
    val entry: List<JournalDetail> = emptyList()
)
