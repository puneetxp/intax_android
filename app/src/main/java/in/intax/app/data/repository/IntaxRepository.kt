package `in`.intax.app.data.repository

import `in`.intax.app.data.model.*
import `in`.intax.app.data.network.IntaxApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface SessionState {
    data object Loading : SessionState
    data object SignedOut : SessionState
    data class SignedIn(
        val user: LoginUser,
        val books: List<Book>,
        val activeBook: Book?,
        val booksError: String? = null
    ) : SessionState
}

class IntaxRepository(
    val api: IntaxApi,
    private val getSavedBookId: () -> Int?,
    private val saveActiveBookId: (Int?) -> Unit,
    private val clearSessionPrefs: () -> Unit
) {
    private val _session = MutableStateFlow<SessionState>(SessionState.Loading)
    val session: StateFlow<SessionState> = _session.asStateFlow()

    private val _businessTypes = MutableStateFlow<List<BusinessType>>(emptyList())
    val businessTypes: StateFlow<List<BusinessType>> = _businessTypes.asStateFlow()

    private val _products = MutableStateFlow<List<Product>>(emptyList())
    val products: StateFlow<List<Product>> = _products.asStateFlow()

    private val _units = MutableStateFlow<List<UnitItem>>(emptyList())
    val units: StateFlow<List<UnitItem>> = _units.asStateFlow()

    private val _categories = MutableStateFlow<List<Category>>(emptyList())
    val categories: StateFlow<List<Category>> = _categories.asStateFlow()

    private val _brands = MutableStateFlow<List<Brand>>(emptyList())
    val brands: StateFlow<List<Brand>> = _brands.asStateFlow()

    private val _consumables = MutableStateFlow<List<Consumable>>(emptyList())
    val consumables: StateFlow<List<Consumable>> = _consumables.asStateFlow()

    private val _accountTypes = MutableStateFlow<List<AccountType>>(emptyList())
    val accountTypes: StateFlow<List<AccountType>> = _accountTypes.asStateFlow()

    private val _authMessage = MutableStateFlow<String?>(null)
    val authMessage: StateFlow<String?> = _authMessage.asStateFlow()

    fun currentBookId(): Int? = (_session.value as? SessionState.SignedIn)?.activeBook?.id

    fun handleUnauthorized() {
        if (_session.value is SessionState.SignedIn) {
            clearSessionPrefs()
            _session.value = SessionState.SignedOut
            _authMessage.value = "Your session expired. Please sign in again."
        }
    }

    fun clearAuthMessage() {
        _authMessage.value = null
    }

    suspend fun bootstrapSession() {
        _session.value = SessionState.Loading
        val user = try {
            api.checkSession()
        } catch (_: Exception) {
            null
        }
        if (user == null) {
            _session.value = SessionState.SignedOut
            return
        }
        hydrateSignedIn(user)
    }

    suspend fun login(email: String, password: String): LoginUser {
        _authMessage.value = null
        val user = api.login(LoginRequest(email.trim().lowercase(), password))
        hydrateSignedIn(user)
        return user
    }

    suspend fun register(name: String, email: String, password: String, company: String?, phone: String?): LoginUser {
        _authMessage.value = null
        val user = api.register(
            RegisterRequest(
                name = name.trim(),
                email = email.trim().lowercase(),
                password = password,
                company = company?.trim()?.takeIf { it.isNotEmpty() },
                phone = phone?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
        hydrateSignedIn(user)
        return user
    }

    suspend fun logout() {
        try {
            api.logout()
        } catch (_: Exception) {
            // Clear local session even if server logout fails
        } finally {
            clearSessionPrefs()
            _products.value = emptyList()
            _units.value = emptyList()
            _categories.value = emptyList()
            _brands.value = emptyList()
            _consumables.value = emptyList()
            _session.value = SessionState.SignedOut
        }
    }

    suspend fun refreshBooks(preferBookId: Int? = null) {
        val current = _session.value as? SessionState.SignedIn ?: return
        val books = api.books()
        val desiredId = preferBookId ?: getSavedBookId() ?: current.activeBook?.id
        val active = books.firstOrNull { it.id == desiredId } ?: books.firstOrNull()
        saveActiveBookId(active?.id)
        _session.value = current.copy(books = books, activeBook = active, booksError = null)
    }

    fun selectBook(bookId: Int) {
        val current = _session.value as? SessionState.SignedIn ?: return
        val chosen = current.books.firstOrNull { it.id == bookId } ?: return
        saveActiveBookId(chosen.id)
        _session.value = current.copy(activeBook = chosen)
    }

    suspend fun createBook(name: String, businessType: String, address: String? = null, phone: String? = null, pincode: String? = null): Book {
        val created = api.createBook(CreateBookRequest(name.trim(), businessType, address?.ifBlank { null }, phone?.ifBlank { null }, pincode?.ifBlank { null }))
        refreshBooks(preferBookId = created.id)
        return created
    }

    suspend fun updateBook(id: Int, request: UpdateBookRequest): Book {
        val updated = api.updateBook(id, request)
        refreshBooks(preferBookId = updated.id)
        return updated
    }

    suspend fun deleteBook(id: Int): Boolean {
        val ok = api.deleteBook(id)
        refreshBooks()
        return ok
    }

    suspend fun updateProfile(name: String?, password: String?) {
        api.updateProfile(
            ProfileUpdateRequest(
                name = name?.trim()?.takeIf { it.isNotEmpty() },
                password = password?.takeIf { it.isNotEmpty() }
            )
        )
        val current = _session.value as? SessionState.SignedIn ?: return
        val updatedName = name?.trim()?.takeIf { it.isNotEmpty() } ?: current.user.name
        _session.value = current.copy(user = current.user.copy(name = updatedName))
    }

    suspend fun ensureBusinessTypesLoaded(): List<BusinessType> {
        if (_businessTypes.value.isNotEmpty()) return _businessTypes.value
        val loaded = try {
            api.businessTypes()
        } catch (_: Exception) {
            emptyList()
        }
        if (loaded.isNotEmpty()) _businessTypes.value = loaded
        return loaded
    }

    suspend fun ensureCatalogLoaded(force: Boolean = false) {
        if (force || _products.value.isEmpty()) {
            runCatching { api.products() }.onSuccess { _products.value = it }
        }
        if (force || _units.value.isEmpty()) {
            runCatching { api.units() }.onSuccess { _units.value = it }
        }
        if (force || _categories.value.isEmpty()) {
            runCatching { api.categories() }.onSuccess { _categories.value = it }
        }
        if (force || _brands.value.isEmpty()) {
            runCatching { api.brands() }.onSuccess { _brands.value = it }
        }
        if (force || _consumables.value.isEmpty()) {
            runCatching { api.consumables() }.onSuccess { _consumables.value = it }
        }
    }

    suspend fun ensureAccountTypesLoaded(): List<AccountType> {
        if (_accountTypes.value.isNotEmpty()) return _accountTypes.value
        val loaded = runCatching { api.accountTypes() }.getOrDefault(emptyList())
        if (loaded.isNotEmpty()) _accountTypes.value = loaded
        return loaded
    }

    /**
     * Immediately after login/register, Deno KV writes in the_deno's Session.reactiveSession()
     * may still be in flight for a moment. Retry loading books briefly before surfacing an error.
     */
    private suspend fun hydrateSignedIn(user: LoginUser) {
        val retryDelays = listOf(0L, 200L, 400L, 700L)
        var books: List<Book> = emptyList()
        var lastError: String? = null
        for (waitMs in retryDelays) {
            if (waitMs > 0L) delay(waitMs)
            try {
                books = api.books(notifyUnauthorized = false)
                lastError = null
                break
            } catch (e: Exception) {
                lastError = e.message ?: "Failed to load books"
            }
        }
        val savedId = getSavedBookId()
        val active = books.firstOrNull { it.id == savedId } ?: books.firstOrNull()
        saveActiveBookId(active?.id)
        _session.value = SessionState.SignedIn(
            user = user,
            books = books,
            activeBook = active,
            booksError = if (books.isEmpty()) lastError else null
        )
        ensureBusinessTypesLoaded()
    }
}
