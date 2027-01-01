package `in`.intax.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.intax.app.core.Formatters
import `in`.intax.app.data.model.*
import `in`.intax.app.data.repository.IntaxRepository
import `in`.intax.app.ui.components.*
import `in`.intax.app.ui.theme.Emerald600
import `in`.intax.app.ui.theme.Red600
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    repository: IntaxRepository,
    book: Book,
    onOpenAccount: (Int, String) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val accountTypes by repository.accountTypes.collectAsState()
    var accounts by remember { mutableStateOf<List<Account>>(emptyList()) }
    var details by remember { mutableStateOf<List<JournalDetail>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                repository.ensureAccountTypesLoaded()
                accounts = repository.api.accounts(book.id)
                details = runCatching { repository.api.journalDetails(book.id) }.getOrDefault(emptyList())
            } catch (e: Exception) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(book.id) { load() }

    val balanceMap = remember(details) {
        details.groupBy { it.accountId }.mapValues { (_, list) -> list.sumOf { it.amount } }
    }

    if (showCreate) {
        CreateAccountDialog(
            accountTypes = accountTypes,
            onSave = { input ->
                scope.launch {
                    runCatching { repository.api.createAccount(book.id, input) }
                        .onSuccess {
                            showCreate = false
                            load()
                        }.onFailure { error = it.message }
                }
            },
            onDismiss = { showCreate = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Accounts") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreate = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "Add account")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            error?.let { ErrorBanner(it, onDismiss = { error = null }); Spacer(Modifier.height(8.dp)) }
            if (loading && accounts.isEmpty()) {
                LoadingBox()
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(accounts.sortedBy { it.name.lowercase() }, key = { it.id }) { acc ->
                        val bal = balanceMap[acc.id] ?: 0.0
                        val typeName = accountTypes.firstOrNull { it.id == acc.accountTypeId }?.name ?: "Account"
                        ElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenAccount(acc.id, acc.name) },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(acc.name, fontWeight = FontWeight.SemiBold)
                                    Text(typeName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = Formatters.formatInr(bal),
                                    fontWeight = FontWeight.Bold,
                                    color = if (bal >= 0) Emerald600 else Red600
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }
}

@Composable
private fun CreateAccountDialog(
    accountTypes: List<AccountType>,
    onSave: (CreateAccountInput) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(accountTypes.firstOrNull()) }
    var showPicker by remember { mutableStateOf(false) }

    if (showPicker) {
        SearchablePickerDialog(
            title = "Select account type",
            options = accountTypes.map { PickerOption(it, it.name) },
            onSelect = { selectedType = it },
            onDismiss = { showPicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Account name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = selectedType?.name ?: "",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Account type") },
                    trailingIcon = {
                        IconButton(onClick = { showPicker = true }) { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null) }
                    },
                    modifier = Modifier.fillMaxWidth().clickable { showPicker = true }
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val t = selectedType ?: return@Button
                if (name.isBlank()) return@Button
                onSave(CreateAccountInput(name.trim(), t.id))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountLedgerScreen(
    repository: IntaxRepository,
    book: Book,
    accountId: Int,
    accountName: String,
    onBack: () -> Unit
) {
    var journals by remember { mutableStateOf<List<Journal>>(emptyList()) }
    var lines by remember { mutableStateOf<List<JournalDetail>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(book.id, accountId) {
        loading = true
        journals = runCatching { repository.api.journals(book.id) }.getOrDefault(emptyList())
        lines = runCatching { repository.api.journalDetails(book.id) }.getOrDefault(emptyList())
            .filter { it.accountId == accountId }
            .sortedByDescending { it.id }
        loading = false
    }

    val totalDr = lines.filter { it.amount > 0 }.sumOf { it.amount }
    val totalCr = lines.filter { it.amount < 0 }.sumOf { -it.amount }
    val balance = totalDr - totalCr

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(accountName) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (loading) {
            Box(modifier = Modifier.fillMaxSize().padding(padding)) { LoadingBox() }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("Debit", Formatters.formatInr(totalDr, false), accent = Emerald600, modifier = Modifier.weight(1f))
                    StatCard("Credit", Formatters.formatInr(totalCr, false), accent = Red600, modifier = Modifier.weight(1f))
                    StatCard("Balance", Formatters.formatInr(balance, false), modifier = Modifier.weight(1f))
                }
            }
            items(lines, key = { it.id }) { line ->
                val j = journals.firstOrNull { it.id == line.journalId }
                val isDr = line.amount >= 0
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(j?.narration?.ifBlank { "Journal #${line.journalId}" } ?: "Journal #${line.journalId}", fontWeight = FontWeight.Medium)
                            Text(Formatters.shortDate(line.createdAt ?: j?.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = (if (isDr) "Dr " else "Cr ") + Formatters.formatInr(kotlin.math.abs(line.amount)),
                            fontWeight = FontWeight.Bold,
                            color = if (isDr) Emerald600 else Red600
                        )
                    }
                }
            }
        }
    }
}
