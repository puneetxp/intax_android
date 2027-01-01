package `in`.intax.app.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import `in`.intax.app.data.repository.IntaxRepository
import `in`.intax.app.data.repository.SessionState
import `in`.intax.app.ui.screens.*

@Composable
fun IntaxAppRoot(repository: IntaxRepository) {
    val session by repository.session.collectAsState()
    val authMessage by repository.authMessage.collectAsState()

    LaunchedEffect(Unit) {
        repository.bootstrapSession()
    }

    when (val state = session) {
        SessionState.Loading -> {
            Surface(modifier = Modifier.fillMaxSize()) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }

        SessionState.SignedOut -> {
            AuthScreen(repository = repository, authMessage = authMessage)
        }

        is SessionState.SignedIn -> {
            val activeBook = state.activeBook
            if (activeBook == null) {
                BooksScreen(
                    repository = repository,
                    books = state.books,
                    activeBook = null,
                    initialError = state.booksError,
                    showBack = false,
                    onBack = {}
                )
            } else if (activeBook.businessType.isBlank()) {
                BusinessTypeOnboardingScreen(
                    repository = repository,
                    book = activeBook
                )
            } else {
                SignedInScaffold(
                    repository = repository,
                    state = state,
                    activeBook = activeBook
                )
            }
        }
    }
}

@Composable
private fun SignedInScaffold(
    repository: IntaxRepository,
    state: SessionState.SignedIn,
    activeBook: `in`.intax.app.data.model.Book
) {
    var selectedTab by remember { mutableStateOf(MainTab.QUICK) }
    val backStack = remember { mutableStateListOf<Screen>(Screen.TabRoot(MainTab.QUICK)) }
    val current = backStack.lastOrNull() ?: Screen.TabRoot(selectedTab)

    fun push(screen: Screen) {
        backStack.add(screen)
    }

    fun pop() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    fun switchTab(tab: MainTab) {
        selectedTab = tab
        backStack.clear()
        backStack.add(Screen.TabRoot(tab))
    }

    BackHandler(enabled = backStack.size > 1) { pop() }

    val showBottomBar = current is Screen.TabRoot

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    MainTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { switchTab(tab) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            when (val scr = current) {
                is Screen.TabRoot -> when (scr.tab) {
                    MainTab.QUICK -> QuickEntryScreen(
                        repository = repository,
                        book = activeBook,
                        onOpenBooks = { push(Screen.Books) }
                    )
                    MainTab.HOME -> DashboardScreen(
                        repository = repository,
                        user = state.user,
                        book = activeBook,
                        onOpenBooks = { push(Screen.Books) },
                        onNewInvoice = { push(Screen.InvoiceEditor(null)) },
                        onOpenInvoice = { id -> push(Screen.InvoiceDetail(id)) },
                        onOpenCustomers = { push(Screen.Customers) },
                        onOpenLeads = { push(Screen.Leads) },
                        onOpenStock = { switchTab(MainTab.STOCK) }
                    )
                    MainTab.BILLS -> InvoicesScreen(
                        repository = repository,
                        book = activeBook,
                        onOpenBooks = { push(Screen.Books) },
                        onNewInvoice = { push(Screen.InvoiceEditor(null)) },
                        onOpenInvoice = { id -> push(Screen.InvoiceDetail(id)) }
                    )
                    MainTab.STOCK -> StockScreen(
                        repository = repository,
                        book = activeBook,
                        onOpenBooks = { push(Screen.Books) },
                        onOpenStock = { id -> push(Screen.StockDetail(id)) }
                    )
                    MainTab.MORE -> MoreScreen(
                        user = state.user,
                        book = activeBook,
                        onOpenCustomers = { push(Screen.Customers) },
                        onOpenLeads = { push(Screen.Leads) },
                        onOpenAccounts = { push(Screen.Accounts) },
                        onOpenJournals = { push(Screen.Journals) },
                        onOpenListing = { push(Screen.Listing) },
                        onOpenBooks = { push(Screen.Books) },
                        onOpenProfile = { push(Screen.Profile) }
                    )
                }

                is Screen.InvoiceDetail -> InvoiceDetailScreen(
                    repository = repository,
                    book = activeBook,
                    invoiceId = scr.invoiceId,
                    onEdit = { id -> push(Screen.InvoiceEditor(id)) },
                    onBack = { pop() }
                )

                is Screen.InvoiceEditor -> InvoiceEditorScreen(
                    repository = repository,
                    book = activeBook,
                    invoiceId = scr.invoiceId,
                    onSaved = { savedId ->
                        pop()
                        if (scr.invoiceId == null) push(Screen.InvoiceDetail(savedId))
                    },
                    onBack = { pop() }
                )

                is Screen.StockDetail -> StockDetailScreen(
                    repository = repository,
                    book = activeBook,
                    stockId = scr.stockId,
                    onBack = { pop() }
                )

                Screen.Customers -> CustomersScreen(
                    repository = repository,
                    book = activeBook,
                    onBack = { pop() }
                )

                Screen.Leads -> LeadsScreen(
                    repository = repository,
                    book = activeBook,
                    onBack = { pop() }
                )

                Screen.Accounts -> AccountsScreen(
                    repository = repository,
                    book = activeBook,
                    onOpenAccount = { id, name -> push(Screen.AccountLedger(id, name)) },
                    onBack = { pop() }
                )

                is Screen.AccountLedger -> AccountLedgerScreen(
                    repository = repository,
                    book = activeBook,
                    accountId = scr.accountId,
                    accountName = scr.accountName,
                    onBack = { pop() }
                )

                Screen.Journals -> JournalsScreen(
                    repository = repository,
                    book = activeBook,
                    onNewJournal = { push(Screen.NewJournal) },
                    onBack = { pop() }
                )

                Screen.NewJournal -> NewJournalScreen(
                    repository = repository,
                    book = activeBook,
                    onSaved = { pop() },
                    onBack = { pop() }
                )

                Screen.Listing -> ListingScreen(
                    repository = repository,
                    book = activeBook,
                    onBack = { pop() }
                )

                Screen.Books -> BooksScreen(
                    repository = repository,
                    books = state.books,
                    activeBook = activeBook,
                    onBack = { pop() }
                )

                Screen.Profile -> ProfileScreen(
                    repository = repository,
                    user = state.user,
                    onBack = { pop() }
                )
            }
        }
    }
}
