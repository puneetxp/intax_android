package `in`.intax.app

import `in`.intax.app.data.model.*
import `in`.intax.app.data.network.IntaxApi
import `in`.intax.app.data.repository.IntaxRepository
import `in`.intax.app.data.repository.SessionState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeIntaxApi : IntaxApi {
    var sessionUser: LoginUser? = null
    var savedBooks: MutableList<Book> = mutableListOf(
        Book(id = 1, name = "Main Shop", businessType = "retail"),
        Book(id = 2, name = "Branch 2", businessType = "service")
    )
    var loggedOut = false
    var booksFailuresRemaining = 0
    var booksCallCount = 0

    override fun baseUrl() = "https://intax.in"
    override fun setBaseUrl(url: String) {}
    override fun clearSessionCookies() {}

    override suspend fun checkSession() = sessionUser
    override suspend fun login(request: LoginRequest): LoginUser {
        return LoginUser(id = 10, name = "Puneet", email = request.email, roles = listOf("user"))
            .also { sessionUser = it }
    }
    override suspend fun register(request: RegisterRequest) = login(LoginRequest(request.email, request.password))
    override suspend fun logout() {
        loggedOut = true
        sessionUser = null
    }
    override suspend fun updateProfile(request: ProfileUpdateRequest) {}
    override suspend fun businessTypes() = listOf(BusinessType(slug = "retail", name = "Retail Shop"))
    override suspend fun books(notifyUnauthorized: Boolean): List<Book> {
        booksCallCount++
        if (booksFailuresRemaining > 0) {
            booksFailuresRemaining--
            throw RuntimeException("Session KV not ready")
        }
        return savedBooks.toList()
    }
    override suspend fun createBook(request: CreateBookRequest) =
        Book(id = 3, name = request.name, businessType = request.businessType).also { savedBooks.add(it) }
    override suspend fun updateBook(id: Int, request: UpdateBookRequest) =
        savedBooks.first { it.id == id }.copy(name = request.name ?: savedBooks.first { it.id == id }.name)
    override suspend fun deleteBook(id: Int) = savedBooks.removeAll { it.id == id }
    override suspend fun entries(bookId: Int, from: String, to: String) = EntriesResponse(from, to)
    override suspend fun createEntry(bookId: Int, input: QuickEntryInput) =
        QuickEntry(id = 1, kind = input.kind, entryDate = input.entryDate, amount = input.amount, paidBy = input.paidBy)
    override suspend fun deleteEntry(bookId: Int, id: Int) = true
    override suspend fun entryNameSuggestions(bookId: Int, field: String) = emptyList<String>()
    override suspend fun clients(bookId: Int) = emptyList<Client>()
    override suspend fun createClient(bookId: Int, input: ClientInput) = Client(id = 1, name = input.name, bookId = bookId)
    override suspend fun updateClient(bookId: Int, id: Int, input: ClientInput) = Client(id = id, name = input.name, bookId = bookId)
    override suspend fun deleteClient(bookId: Int, id: Int) = true
    override suspend fun invoices(bookId: Int) = emptyList<Invoice>()
    override suspend fun invoiceDetail(bookId: Int, id: Int) = InvoiceDetail(id = id, invoiceNumber = "INV-1", bookId = bookId)
    override suspend fun createInvoice(bookId: Int, input: InvoiceInput) =
        InvoiceDetail(id = 99, invoiceNumber = "INV-99", bookId = bookId, status = input.status)
    override suspend fun updateInvoice(bookId: Int, id: Int, input: InvoiceInput) =
        InvoiceDetail(id = id, invoiceNumber = "INV-$id", bookId = bookId, status = input.status)
    override suspend fun patchInvoiceStatus(bookId: Int, id: Int, patch: InvoiceStatusPatch) =
        InvoiceDetail(id = id, invoiceNumber = "INV-$id", bookId = bookId, status = patch.status)
    override suspend fun deleteInvoice(bookId: Int, id: Int) = true
    override suspend fun sendInvoiceEmail(invoiceId: Int, request: SendEmailRequest) {}
    override suspend fun sendInvoiceWhatsapp(bookId: Int, invoiceId: Int, request: SendWhatsappRequest) =
        SendWhatsappResponse(true, request.to)
    override suspend fun stocks(bookId: Int) = emptyList<BookStock>()
    override suspend fun createStock(bookId: Int, input: CreateStockInput) = BookStock(id = 1, productId = input.productId, bookId = bookId, accountId = input.accountId)
    override suspend fun deleteStock(bookId: Int, id: Int) = true
    override suspend fun stockLedger(bookId: Int, stockId: Int) = StockLedgerResponse(BookStock(id = stockId, bookId = bookId))
    override suspend fun recordStockMovement(bookId: Int, stockId: Int, input: RecordMovementInput) = BookStock(id = stockId, onHand = input.qty)
    override suspend fun updateStockSettings(bookId: Int, stockId: Int, input: StockSettingsInput) = BookStock(id = stockId)
    override suspend fun assets(bookId: Int) = emptyList<BookAsset>()
    override suspend fun services(bookId: Int) = emptyList<BookServicePlan>()
    override suspend fun products() = emptyList<Product>()
    override suspend fun units() = emptyList<UnitItem>()
    override suspend fun categories() = emptyList<Category>()
    override suspend fun brands() = emptyList<Brand>()
    override suspend fun consumables() = emptyList<Consumable>()
    override suspend fun leads(bookId: Int) = emptyList<Lead>()
    override suspend fun createLead(bookId: Int, input: LeadInput) = Lead(id = 1, name = input.name, bookId = bookId)
    override suspend fun updateLead(bookId: Int, id: Int, input: LeadInput) = Lead(id = id, status = input.status ?: "new", bookId = bookId)
    override suspend fun deleteLead(bookId: Int, id: Int) = true
    override suspend fun accounts(bookId: Int) = emptyList<Account>()
    override suspend fun createAccount(bookId: Int, input: CreateAccountInput) = Account(id = 1, name = input.name, accountTypeId = input.accountTypeId, bookId = bookId)
    override suspend fun accountTypes() = emptyList<AccountType>()
    override suspend fun journals(bookId: Int) = emptyList<Journal>()
    override suspend fun journalDetails(bookId: Int) = emptyList<JournalDetail>()
    override suspend fun createJournal(bookId: Int, request: CreateJournalRequest) = CreateJournalResponse(Journal(id = 1, narration = request.narration, bookId = bookId))
    override suspend fun listing(bookId: Int) = Listing(name = "Main Shop")
    override suspend fun saveListing(bookId: Int, input: ListingInput) = Listing(publicListing = input.publicListing, publicName = input.publicName)
}

class RepositoryTest {

    @Test
    fun loginSelectBookAndLogoutFlow() = runTest {
        var savedBookId: Int? = null
        val api = FakeIntaxApi()
        val repo = IntaxRepository(
            api = api,
            getSavedBookId = { savedBookId },
            saveActiveBookId = { savedBookId = it },
            clearSessionPrefs = { savedBookId = null }
        )

        repo.bootstrapSession()
        assertEquals(SessionState.SignedOut, repo.session.value)

        repo.login("shop@intax.in", "secret123")
        val signedIn = repo.session.value as SessionState.SignedIn
        assertEquals("Puneet", signedIn.user.name)
        assertEquals(1, signedIn.activeBook?.id)

        repo.selectBook(2)
        assertEquals(2, savedBookId)
        assertEquals(2, repo.currentBookId())

        repo.createBook("Third Shop", "retail")
        assertEquals(3, repo.currentBookId())

        repo.logout()
        assertTrue(api.loggedOut)
        assertEquals(SessionState.SignedOut, repo.session.value)
        assertEquals(null, savedBookId)
    }

    @Test
    fun unauthorizedExpiresSignedInSession() = runTest {
        var cleared = false
        val api = FakeIntaxApi()
        val repo = IntaxRepository(
            api = api,
            getSavedBookId = { null },
            saveActiveBookId = {},
            clearSessionPrefs = { cleared = true }
        )

        repo.login("shop@intax.in", "secret123")
        repo.handleUnauthorized()

        assertTrue(cleared)
        assertEquals(SessionState.SignedOut, repo.session.value)
        assertTrue(repo.authMessage.value?.contains("expired", ignoreCase = true) == true)
    }

    @Test
    fun loginRetriesBooksDuringTransientKvRace() = runTest {
        val api = FakeIntaxApi().apply { booksFailuresRemaining = 2 }
        val repo = IntaxRepository(
            api = api,
            getSavedBookId = { null },
            saveActiveBookId = {},
            clearSessionPrefs = {}
        )

        repo.login("shop@intax.in", "secret123")
        val signedIn = repo.session.value as SessionState.SignedIn
        assertEquals(3, api.booksCallCount)
        assertEquals(2, signedIn.books.size)
        assertEquals(null, signedIn.booksError)
    }
}
