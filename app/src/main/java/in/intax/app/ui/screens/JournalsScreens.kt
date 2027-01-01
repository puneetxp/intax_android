package `in`.intax.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import `in`.intax.app.core.Formatters
import `in`.intax.app.core.Validators
import `in`.intax.app.data.model.*
import `in`.intax.app.data.repository.IntaxRepository
import `in`.intax.app.ui.components.*
import `in`.intax.app.ui.theme.Emerald600
import `in`.intax.app.ui.theme.Red600
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalsScreen(
    repository: IntaxRepository,
    book: Book,
    onNewJournal: () -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var journals by remember { mutableStateOf<List<Journal>>(emptyList()) }
    var details by remember { mutableStateOf<List<JournalDetail>>(emptyList()) }
    var accounts by remember { mutableStateOf<List<Account>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                journals = repository.api.journals(book.id).sortedByDescending { it.id }
                details = runCatching { repository.api.journalDetails(book.id) }.getOrDefault(emptyList())
                accounts = runCatching { repository.api.accounts(book.id) }.getOrDefault(emptyList())
            } catch (e: Exception) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(book.id) { load() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Journals") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { load() }) { Icon(Icons.Rounded.Refresh, contentDescription = "Refresh") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onNewJournal) {
                Icon(Icons.Rounded.Add, contentDescription = "New journal")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            error?.let { ErrorBanner(it, onRetry = { load() }); Spacer(Modifier.height(8.dp)) }
            if (loading && journals.isEmpty()) {
                LoadingBox()
            } else if (journals.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    title = "No journal entries",
                    message = "Post balanced debit/credit entries directly to your ledger.",
                    actionLabel = "New journal",
                    onAction = onNewJournal
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(journals, key = { it.id }) { j ->
                        val lines = details.filter { it.journalId == j.id }
                        ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(j.narration.ifBlank { "Journal #${j.id}" }, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Text(Formatters.formatInr(j.amount), fontWeight = FontWeight.Bold)
                                }
                                Text(Formatters.shortDate(j.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                lines.forEach { ln ->
                                    val accName = accounts.firstOrNull { it.id == ln.accountId }?.name ?: "Account #${ln.accountId}"
                                    val isDr = ln.amount >= 0
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(accName, style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = (if (isDr) "Dr " else "Cr ") + Formatters.formatInr(kotlin.math.abs(ln.amount)),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isDr) Emerald600 else Red600
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }
}

private data class DraftJournalLine(
    val account: Account? = null,
    val isDebit: Boolean = true,
    val amount: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewJournalScreen(
    repository: IntaxRepository,
    book: Book,
    onSaved: () -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var accounts by remember { mutableStateOf<List<Account>>(emptyList()) }
    var narration by remember { mutableStateOf("") }
    var lines by remember { mutableStateOf(listOf(DraftJournalLine(isDebit = true), DraftJournalLine(isDebit = false))) }
    var pickLineIndex by remember { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(book.id) {
        accounts = runCatching { repository.api.accounts(book.id) }.getOrDefault(emptyList())
    }

    val inputs = lines.map {
        val raw = it.amount.toDoubleOrNull() ?: 0.0
        JournalLineInput(
            accountId = it.account?.id ?: 0,
            amount = if (it.isDebit) raw else -raw
        )
    }
    val drSum = lines.filter { it.isDebit }.sumOf { it.amount.toDoubleOrNull() ?: 0.0 }
    val crSum = lines.filter { !it.isDebit }.sumOf { it.amount.toDoubleOrNull() ?: 0.0 }

    pickLineIndex?.let { idx ->
        SearchablePickerDialog(
            title = "Select account",
            options = accounts.map { PickerOption(it, it.name) },
            onSelect = { acc ->
                lines = lines.toMutableList().also { it[idx] = it[idx].copy(account = acc) }
            },
            onDismiss = { pickLineIndex = null }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New Journal Entry") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    Button(
                        enabled = !saving,
                        onClick = {
                            val validationErr = Validators.validateBalancedJournal(inputs)
                            if (validationErr != null) { error = validationErr; return@Button }
                            saving = true
                            error = null
                            scope.launch {
                                runCatching {
                                    repository.api.createJournal(book.id, CreateJournalRequest(narration.trim(), inputs))
                                }.onSuccess { onSaved() }
                                    .onFailure { error = it.message }
                                saving = false
                            }
                        },
                        modifier = Modifier.padding(end = 8.dp)
                    ) { Text(if (saving) "Posting…" else "Post") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            error?.let { item { ErrorBanner(it, onDismiss = { error = null }) } }
            item {
                OutlinedTextField(
                    value = narration,
                    onValueChange = { narration = it },
                    label = { Text("Narration") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            itemsIndexed(lines) { idx, line ->
                ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = line.account?.name ?: "",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Account") },
                                trailingIcon = { IconButton(onClick = { pickLineIndex = idx }) { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null) } },
                                modifier = Modifier.weight(1f).clickable { pickLineIndex = idx }
                            )
                            if (lines.size > 2) {
                                IconButton(onClick = { lines = lines.filterIndexed { i, _ -> i != idx } }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove")
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(
                                selected = line.isDebit,
                                onClick = { lines = lines.toMutableList().also { it[idx] = line.copy(isDebit = true) } },
                                label = { Text("Dr") }
                            )
                            FilterChip(
                                selected = !line.isDebit,
                                onClick = { lines = lines.toMutableList().also { it[idx] = line.copy(isDebit = false) } },
                                label = { Text("Cr") }
                            )
                            OutlinedTextField(
                                value = line.amount,
                                onValueChange = { v -> lines = lines.toMutableList().also { it[idx] = line.copy(amount = v) } },
                                label = { Text("Amount ₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            item {
                TextButton(onClick = { lines = lines + DraftJournalLine() }) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add line")
                }
            }
            item {
                val balanced = kotlin.math.abs(drSum - crSum) < 0.01 && drSum > 0
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = if (balanced) Emerald600.copy(alpha = 0.12f) else MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Dr: ${Formatters.formatInr(drSum)}")
                        Text("Cr: ${Formatters.formatInr(crSum)}")
                    }
                }
            }
        }
    }
}
