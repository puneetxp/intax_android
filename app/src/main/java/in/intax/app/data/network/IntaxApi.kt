package `in`.intax.app.data.network

import android.util.Log
import `in`.intax.app.core.Formatters
import `in`.intax.app.data.model.*
import `in`.intax.app.data.prefs.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

interface IntaxApi {
    fun baseUrl(): String
    fun setBaseUrl(url: String)
    fun clearSessionCookies()
    suspend fun testConnection(targetUrl: String? = null): String {
        return "Connected"
    }

    // Auth
    suspend fun checkSession(): LoginUser?
    suspend fun login(request: LoginRequest): LoginUser
    suspend fun register(request: RegisterRequest): LoginUser
    suspend fun logout()
    suspend fun updateProfile(request: ProfileUpdateRequest)

    // Books & Business Types
    suspend fun businessTypes(): List<BusinessType>
    suspend fun books(notifyUnauthorized: Boolean = true): List<Book>
    suspend fun createBook(request: CreateBookRequest): Book
    suspend fun updateBook(id: Int, request: UpdateBookRequest): Book
    suspend fun deleteBook(id: Int): Boolean

    // Quick Entries
    suspend fun entries(bookId: Int, from: String, to: String): EntriesResponse
    suspend fun createEntry(bookId: Int, input: QuickEntryInput): QuickEntry
    suspend fun deleteEntry(bookId: Int, id: Int): Boolean
    suspend fun entryNameSuggestions(bookId: Int, field: String): List<String>

    // Clients
    suspend fun clients(bookId: Int): List<Client>
    suspend fun createClient(bookId: Int, input: ClientInput): Client
    suspend fun updateClient(bookId: Int, id: Int, input: ClientInput): Client
    suspend fun deleteClient(bookId: Int, id: Int): Boolean

    // Invoices
    suspend fun invoices(bookId: Int): List<Invoice>
    suspend fun invoiceDetail(bookId: Int, id: Int): InvoiceDetail
    suspend fun createInvoice(bookId: Int, input: InvoiceInput): InvoiceDetail
    suspend fun updateInvoice(bookId: Int, id: Int, input: InvoiceInput): InvoiceDetail
    suspend fun patchInvoiceStatus(bookId: Int, id: Int, patch: InvoiceStatusPatch): InvoiceDetail
    suspend fun deleteInvoice(bookId: Int, id: Int): Boolean
    suspend fun sendInvoiceEmail(invoiceId: Int, request: SendEmailRequest)
    suspend fun sendInvoiceWhatsapp(bookId: Int, invoiceId: Int, request: SendWhatsappRequest): SendWhatsappResponse

    // Stock & Catalog
    suspend fun stocks(bookId: Int): List<BookStock>
    suspend fun createStock(bookId: Int, input: CreateStockInput): BookStock
    suspend fun deleteStock(bookId: Int, id: Int): Boolean
    suspend fun stockLedger(bookId: Int, stockId: Int): StockLedgerResponse
    suspend fun recordStockMovement(bookId: Int, stockId: Int, input: RecordMovementInput): BookStock
    suspend fun updateStockSettings(bookId: Int, stockId: Int, input: StockSettingsInput): BookStock
    suspend fun assets(bookId: Int): List<BookAsset>
    suspend fun services(bookId: Int): List<BookServicePlan>
    suspend fun products(): List<Product>
    suspend fun units(): List<UnitItem>
    suspend fun categories(): List<Category>
    suspend fun brands(): List<Brand>
    suspend fun consumables(): List<Consumable>

    // Enquiries / Leads
    suspend fun leads(bookId: Int): List<Lead>
    suspend fun createLead(bookId: Int, input: LeadInput): Lead
    suspend fun updateLead(bookId: Int, id: Int, input: LeadInput): Lead
    suspend fun deleteLead(bookId: Int, id: Int): Boolean

    // Accounts & Journals
    suspend fun accounts(bookId: Int): List<Account>
    suspend fun createAccount(bookId: Int, input: CreateAccountInput): Account
    suspend fun accountTypes(): List<AccountType>
    suspend fun journals(bookId: Int): List<Journal>
    suspend fun journalDetails(bookId: Int): List<JournalDetail>
    suspend fun createJournal(bookId: Int, request: CreateJournalRequest): CreateJournalResponse

    // 0op.in Storefront
    suspend fun listing(bookId: Int): Listing
    suspend fun saveListing(bookId: Int, input: ListingInput): Listing
}

class OkHttpIntaxApi(
    private val prefs: AppPreferences,
    private val cookieJar: PersistentCookieJar,
    private val onUnauthorized: () -> Unit = {}
) : IntaxApi {

    companion object {
        val jsonCodec = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            encodeDefaults = false
        }
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val TAG = "IntaxApi"
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36 IntaxApp/1.0"
    }

    private val client = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    override fun baseUrl(): String = prefs.baseUrl

    override fun setBaseUrl(url: String) {
        val normalised = Formatters.normaliseBaseUrl(url)
        if (normalised != prefs.baseUrl) {
            cookieJar.clear()
            prefs.activeBookId = null
            prefs.baseUrl = normalised
        }
    }

    override fun clearSessionCookies() {
        cookieJar.clear()
    }

    override suspend fun testConnection(targetUrl: String?): String = withContext(Dispatchers.IO) {
        val base = Formatters.normaliseBaseUrl(targetUrl ?: prefs.baseUrl)
        val req = Request.Builder()
            .url("$base/api/login")
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        val resp = try {
            client.newCall(req).execute()
        } catch (e: IOException) {
            throw IntaxApiException("Cannot reach $base (${e.message ?: "network error"})", 0)
        }
        resp.use {
            val text = it.body?.string().orEmpty()
            if (isHtmlBody(text)) {
                throw IntaxApiException("Server $base returned an HTML page (HTTP ${it.code}). Check the URL.", it.code)
            }
            when (it.code) {
                200, 401, 403 -> "Reachable: $base (HTTP ${it.code})"
                else -> throw IntaxApiException("Unexpected response from $base (HTTP ${it.code})", it.code)
            }
        }
    }

    private fun isHtmlBody(text: String): Boolean {
        val head = text.trimStart().take(64).lowercase()
        return head.startsWith("<!doctype html") || head.startsWith("<html")
    }

    private suspend fun executeRaw(
        method: String,
        path: String,
        jsonBody: String? = null,
        notifyUnauthorized: Boolean = true
    ): String = withContext(Dispatchers.IO) {
        val fullUrl = "${prefs.baseUrl}$path"
        val body = when {
            method == "GET" || method == "HEAD" -> null
            jsonBody != null -> jsonBody.toRequestBody(JSON_MEDIA_TYPE)
            method == "DELETE" -> null
            else -> "{}".toRequestBody(JSON_MEDIA_TYPE)
        }
        val req = Request.Builder()
            .url(fullUrl)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .method(method, body)
            .build()

        val resp = try {
            client.newCall(req).execute()
        } catch (e: IOException) {
            Log.w(TAG, "$method $path network error: ${e.javaClass.simpleName}: ${e.message}")
            throw IntaxApiException(
                "Cannot reach ${prefs.baseUrl}. Check your internet connection.",
                0
            )
        }

        resp.use {
            val text = it.body?.string().orEmpty()
            if (it.code == 401 && notifyUnauthorized) {
                Log.w(TAG, "$method $path -> 401 (session expired)")
                onUnauthorized()
            }
            if (!it.isSuccessful) {
                Log.w(TAG, "$method $path -> HTTP ${it.code}")
                throw IntaxApiException(extractErrorMessage(text, it.code), it.code)
            }
            text
        }
    }

    private fun extractErrorMessage(text: String, statusCode: Int): String {
        if (text.isBlank()) return "Request failed ($statusCode)"
        if (isHtmlBody(text)) {
            return "Server ${prefs.baseUrl} returned an HTML error page (HTTP $statusCode)"
        }
        return try {
            val elem = jsonCodec.parseToJsonElement(text)
            when (elem) {
                is JsonPrimitive -> elem.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: "Request failed ($statusCode)"
                is JsonObject -> {
                    (elem["error"] as? JsonPrimitive)?.contentOrNull
                        ?: (elem["message"] as? JsonPrimitive)?.contentOrNull
                        ?: "Request failed ($statusCode)"
                }
                else -> "Request failed ($statusCode)"
            }
        } catch (_: Exception) {
            text.take(200).ifBlank { "Request failed ($statusCode)" }
        }
    }

    private suspend fun <T> get(
        path: String,
        serializer: KSerializer<T>,
        notifyUnauthorized: Boolean = true
    ): T {
        val text = executeRaw("GET", path, notifyUnauthorized = notifyUnauthorized)
        return decode(text, serializer)
    }

    private suspend fun <T> send(
        method: String,
        path: String,
        bodyJson: String? = null,
        serializer: KSerializer<T>
    ): T {
        val text = executeRaw(method, path, bodyJson)
        return decode(text, serializer)
    }

    private suspend fun deleteBool(path: String): Boolean {
        val text = executeRaw("DELETE", path)
        if (text.isBlank()) return true
        return text.trim() != "false"
    }

    private fun <T> decode(text: String, serializer: KSerializer<T>): T {
        if (isHtmlBody(text)) {
            throw IntaxApiException("Server ${prefs.baseUrl} returned an HTML page instead of JSON.")
        }
        return try {
            jsonCodec.decodeFromString(serializer, text)
        } catch (e: Exception) {
            Log.w(TAG, "Decode error: ${e.message}")
            throw IntaxApiException("Unexpected server response: ${e.message}")
        }
    }

    /**
     * Auth endpoints (POST /api/login, /api/register) reply HTTP 200 with either
     * a LoginUser JSON object OR a plain JSON error string on failure.
     */
    private fun parseAuthResponse(text: String, fallbackError: String): LoginUser {
        val elem: JsonElement = try {
            jsonCodec.parseToJsonElement(text)
        } catch (_: Exception) {
            throw IntaxApiException(fallbackError)
        }
        if (elem is JsonObject && elem.containsKey("id")) {
            return jsonCodec.decodeFromJsonElement(LoginUser.serializer(), elem)
        }
        if (elem is JsonPrimitive && elem.isString) {
            throw IntaxApiException(elem.content.ifBlank { fallbackError })
        }
        throw IntaxApiException(fallbackError)
    }

    // --- Auth ---

    override suspend fun checkSession(): LoginUser? {
        return try {
            val text = executeRaw("GET", "/api/login", notifyUnauthorized = false)
            if (text.isBlank() || text.trim() == "false" || text.trim() == "null") return null
            val elem = jsonCodec.parseToJsonElement(text)
            if (elem is JsonObject && elem.containsKey("id")) {
                jsonCodec.decodeFromJsonElement(LoginUser.serializer(), elem)
            } else {
                null
            }
        } catch (e: IntaxApiException) {
            if (e.statusCode == 401 || e.statusCode == 403) null else throw e
        }
    }

    override suspend fun login(request: LoginRequest): LoginUser {
        val body = jsonCodec.encodeToString(LoginRequest.serializer(), request)
        val text = executeRaw("POST", "/api/login", body, notifyUnauthorized = false)
        return parseAuthResponse(text, "Invalid email or password")
    }

    override suspend fun register(request: RegisterRequest): LoginUser {
        val body = jsonCodec.encodeToString(RegisterRequest.serializer(), request)
        val text = executeRaw("POST", "/api/register", body, notifyUnauthorized = false)
        return parseAuthResponse(text, "Could not create account")
    }

    override suspend fun logout() {
        try {
            executeRaw("POST", "/api/logout", "{}", notifyUnauthorized = false)
        } finally {
            cookieJar.clear()
        }
    }

    override suspend fun updateProfile(request: ProfileUpdateRequest) {
        val body = jsonCodec.encodeToString(ProfileUpdateRequest.serializer(), request)
        executeRaw("POST", "/api/profile", body)
    }

    // --- Books & Types ---

    override suspend fun businessTypes(): List<BusinessType> =
        get("/api/islogin/business_type", ListSerializer(BusinessType.serializer()))

    override suspend fun books(notifyUnauthorized: Boolean): List<Book> =
        get("/api/islogin/book", ListSerializer(Book.serializer()), notifyUnauthorized = notifyUnauthorized)

    override suspend fun createBook(request: CreateBookRequest): Book =
        send(
            "POST",
            "/api/islogin/book",
            jsonCodec.encodeToString(CreateBookRequest.serializer(), request),
            Book.serializer()
        )

    override suspend fun updateBook(id: Int, request: UpdateBookRequest): Book =
        send(
            "PATCH",
            "/api/islogin/book/$id",
            jsonCodec.encodeToString(UpdateBookRequest.serializer(), request),
            Book.serializer()
        )

    override suspend fun deleteBook(id: Int): Boolean =
        deleteBool("/api/islogin/book/$id")

    // --- Quick Entries ---

    override suspend fun entries(bookId: Int, from: String, to: String): EntriesResponse =
        get("/api/islogin/book/$bookId/entry?from=$from&to=$to", EntriesResponse.serializer())

    override suspend fun createEntry(bookId: Int, input: QuickEntryInput): QuickEntry =
        send(
            "POST",
            "/api/islogin/book/$bookId/entry",
            jsonCodec.encodeToString(QuickEntryInput.serializer(), input),
            QuickEntry.serializer()
        )

    override suspend fun deleteEntry(bookId: Int, id: Int): Boolean =
        deleteBool("/api/islogin/book/$bookId/entry/$id")

    override suspend fun entryNameSuggestions(bookId: Int, field: String): List<String> {
        val encoded = URLEncoder.encode(field, "UTF-8")
        return get(
            "/api/islogin/book/$bookId/entry/names?field=$encoded",
            ListSerializer(FlexibleStringSerializer)
        )
    }

    // --- Clients ---

    override suspend fun clients(bookId: Int): List<Client> =
        get("/api/islogin/book/$bookId/client", ListSerializer(Client.serializer()))

    override suspend fun createClient(bookId: Int, input: ClientInput): Client =
        send(
            "POST",
            "/api/islogin/book/$bookId/client",
            jsonCodec.encodeToString(ClientInput.serializer(), input),
            Client.serializer()
        )

    override suspend fun updateClient(bookId: Int, id: Int, input: ClientInput): Client =
        send(
            "PATCH",
            "/api/islogin/book/$bookId/client/$id",
            jsonCodec.encodeToString(ClientInput.serializer(), input),
            Client.serializer()
        )

    override suspend fun deleteClient(bookId: Int, id: Int): Boolean =
        deleteBool("/api/islogin/book/$bookId/client/$id")

    // --- Invoices ---

    override suspend fun invoices(bookId: Int): List<Invoice> =
        get("/api/islogin/book/$bookId/invoice", ListSerializer(Invoice.serializer()))

    override suspend fun invoiceDetail(bookId: Int, id: Int): InvoiceDetail =
        get("/api/islogin/book/$bookId/invoice/$id", InvoiceDetail.serializer())

    override suspend fun createInvoice(bookId: Int, input: InvoiceInput): InvoiceDetail =
        send(
            "POST",
            "/api/islogin/book/$bookId/invoice",
            jsonCodec.encodeToString(InvoiceInput.serializer(), input),
            InvoiceDetail.serializer()
        )

    override suspend fun updateInvoice(bookId: Int, id: Int, input: InvoiceInput): InvoiceDetail =
        send(
            "PATCH",
            "/api/islogin/book/$bookId/invoice/$id",
            jsonCodec.encodeToString(InvoiceInput.serializer(), input),
            InvoiceDetail.serializer()
        )

    override suspend fun patchInvoiceStatus(
        bookId: Int,
        id: Int,
        patch: InvoiceStatusPatch
    ): InvoiceDetail = send(
        "PATCH",
        "/api/islogin/book/$bookId/invoice/$id",
        jsonCodec.encodeToString(InvoiceStatusPatch.serializer(), patch),
        InvoiceDetail.serializer()
    )

    override suspend fun deleteInvoice(bookId: Int, id: Int): Boolean =
        deleteBool("/api/islogin/book/$bookId/invoice/$id")

    override suspend fun sendInvoiceEmail(invoiceId: Int, request: SendEmailRequest) {
        executeRaw(
            "POST",
            "/api/islogin/invoice/$invoiceId/send-email",
            jsonCodec.encodeToString(SendEmailRequest.serializer(), request)
        )
    }

    override suspend fun sendInvoiceWhatsapp(
        bookId: Int,
        invoiceId: Int,
        request: SendWhatsappRequest
    ): SendWhatsappResponse = send(
        "POST",
        "/api/islogin/book/$bookId/whatsapp/send-invoice/$invoiceId",
        jsonCodec.encodeToString(SendWhatsappRequest.serializer(), request),
        SendWhatsappResponse.serializer()
    )

    // --- Stock & Catalog ---

    override suspend fun stocks(bookId: Int): List<BookStock> =
        get("/api/islogin/book/$bookId/stock", ListSerializer(BookStock.serializer()))

    override suspend fun createStock(bookId: Int, input: CreateStockInput): BookStock =
        send(
            "POST",
            "/api/islogin/book/$bookId/stock",
            jsonCodec.encodeToString(CreateStockInput.serializer(), input),
            BookStock.serializer()
        )

    override suspend fun deleteStock(bookId: Int, id: Int): Boolean =
        deleteBool("/api/islogin/book/$bookId/stock/$id")

    override suspend fun stockLedger(bookId: Int, stockId: Int): StockLedgerResponse =
        get("/api/islogin/book/$bookId/stock/$stockId/movement", StockLedgerResponse.serializer())

    override suspend fun recordStockMovement(
        bookId: Int,
        stockId: Int,
        input: RecordMovementInput
    ): BookStock = send(
        "POST",
        "/api/islogin/book/$bookId/stock/$stockId/movement",
        jsonCodec.encodeToString(RecordMovementInput.serializer(), input),
        BookStock.serializer()
    )

    override suspend fun updateStockSettings(
        bookId: Int,
        stockId: Int,
        input: StockSettingsInput
    ): BookStock = send(
        "POST",
        "/api/islogin/book/$bookId/stock/$stockId/settings",
        jsonCodec.encodeToString(StockSettingsInput.serializer(), input),
        BookStock.serializer()
    )

    override suspend fun assets(bookId: Int): List<BookAsset> =
        get("/api/islogin/book/$bookId/asset", ListSerializer(BookAsset.serializer()))

    override suspend fun services(bookId: Int): List<BookServicePlan> =
        get("/api/islogin/book/$bookId/services", ListSerializer(BookServicePlan.serializer()))

    override suspend fun products(): List<Product> =
        get("/api/islogin/product", ListSerializer(Product.serializer()))

    override suspend fun units(): List<UnitItem> =
        get("/api/islogin/unit", ListSerializer(UnitItem.serializer()))

    override suspend fun categories(): List<Category> =
        get("/api/islogin/category", ListSerializer(Category.serializer()))

    override suspend fun brands(): List<Brand> =
        get("/api/islogin/brand", ListSerializer(Brand.serializer()))

    override suspend fun consumables(): List<Consumable> =
        get("/api/islogin/consumable", ListSerializer(Consumable.serializer()))

    // --- Leads ---

    override suspend fun leads(bookId: Int): List<Lead> =
        get("/api/islogin/book/$bookId/lead", ListSerializer(Lead.serializer()))

    override suspend fun createLead(bookId: Int, input: LeadInput): Lead =
        send(
            "POST",
            "/api/islogin/book/$bookId/lead",
            jsonCodec.encodeToString(LeadInput.serializer(), input.copy(source = "manual")),
            Lead.serializer()
        )

    override suspend fun updateLead(bookId: Int, id: Int, input: LeadInput): Lead =
        send(
            "PATCH",
            "/api/islogin/book/$bookId/lead/$id",
            jsonCodec.encodeToString(LeadInput.serializer(), input),
            Lead.serializer()
        )

    override suspend fun deleteLead(bookId: Int, id: Int): Boolean =
        deleteBool("/api/islogin/book/$bookId/lead/$id")

    // --- Accounts & Journals ---

    override suspend fun accounts(bookId: Int): List<Account> =
        get("/api/islogin/book/$bookId/account", ListSerializer(Account.serializer()))

    override suspend fun createAccount(bookId: Int, input: CreateAccountInput): Account =
        send(
            "POST",
            "/api/islogin/book/$bookId/account",
            jsonCodec.encodeToString(CreateAccountInput.serializer(), input),
            Account.serializer()
        )

    override suspend fun accountTypes(): List<AccountType> =
        get("/api/islogin/account_type", ListSerializer(AccountType.serializer()))

    override suspend fun journals(bookId: Int): List<Journal> =
        get("/api/islogin/book/$bookId/journal", ListSerializer(Journal.serializer()))

    override suspend fun journalDetails(bookId: Int): List<JournalDetail> =
        get("/api/islogin/book/$bookId/journal_detail", ListSerializer(JournalDetail.serializer()))

    override suspend fun createJournal(
        bookId: Int,
        request: CreateJournalRequest
    ): CreateJournalResponse = send(
        "POST",
        "/api/islogin/book/$bookId/journal",
        jsonCodec.encodeToString(CreateJournalRequest.serializer(), request),
        CreateJournalResponse.serializer()
    )

    // --- Storefront ---

    override suspend fun listing(bookId: Int): Listing =
        get("/api/islogin/book/$bookId/listing", Listing.serializer())

    override suspend fun saveListing(bookId: Int, input: ListingInput): Listing =
        send(
            "POST",
            "/api/islogin/book/$bookId/listing",
            jsonCodec.encodeToString(ListingInput.serializer(), input),
            Listing.serializer()
        )
}
