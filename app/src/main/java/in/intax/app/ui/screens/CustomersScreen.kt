package `in`.intax.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.intax.app.core.Formatters
import `in`.intax.app.core.Validators
import `in`.intax.app.data.model.Book
import `in`.intax.app.data.model.Client
import `in`.intax.app.data.model.ClientInput
import `in`.intax.app.data.repository.IntaxRepository
import `in`.intax.app.ui.components.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(
    repository: IntaxRepository,
    book: Book,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var clients by remember { mutableStateOf<List<Client>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Client?>(null) }
    var deleteTarget by remember { mutableStateOf<Client?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                clients = repository.api.clients(book.id)
            } catch (e: Exception) {
                error = e.message ?: "Failed to load customers"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(book.id) { load() }

    val filtered = remember(clients, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) clients.sortedBy { it.name.lowercase() }
        else clients.filter {
            it.name.lowercase().contains(q) ||
                (it.phone?.contains(q) == true) ||
                (it.email?.lowercase()?.contains(q) == true) ||
                (it.gstin?.lowercase()?.contains(q) == true)
        }
    }

    if (showForm || editing != null) {
        ClientFormDialog(
            initial = editing,
            onSave = { input ->
                scope.launch {
                    val target = editing
                    val result = runCatching {
                        if (target == null) repository.api.createClient(book.id, input)
                        else repository.api.updateClient(book.id, target.id, input)
                    }
                    result.onSuccess {
                        showForm = false
                        editing = null
                        load()
                    }.onFailure { error = it.message }
                }
            },
            onDismiss = {
                showForm = false
                editing = null
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "Delete customer?",
            message = "Delete ${target.name}? Customers linked to invoices, entries, or servers cannot be deleted.",
            onConfirm = {
                deleteTarget = null
                scope.launch {
                    runCatching { repository.api.deleteClient(book.id, target.id) }
                        .onSuccess { load() }
                        .onFailure { error = it.message }
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Customers (${clients.size})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { load() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showForm = true }) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = "Add customer")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search name, phone, GSTIN…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            error?.let {
                Spacer(Modifier.height(8.dp))
                ErrorBanner(it, onDismiss = { error = null })
            }
            Spacer(Modifier.height(10.dp))

            if (loading && clients.isEmpty()) {
                LoadingBox()
            } else if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.People,
                    title = "No customers",
                    message = "Add customers and suppliers for billing and credit tracking.",
                    actionLabel = "Add customer",
                    onAction = { showForm = true }
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filtered, key = { it.id }) { c ->
                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    val sub = listOfNotNull(c.phone, c.email, c.gstin?.let { "GSTIN $it" }).joinToString(" • ")
                                    if (sub.isNotBlank()) {
                                        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (!c.phone.isNullOrBlank()) {
                                    IconButton(onClick = {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${c.phone}")))
                                    }) {
                                        Icon(Icons.Rounded.Call, contentDescription = "Call", modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(onClick = {
                                        val wa = Formatters.normaliseWhatsappDigits(c.phone)
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$wa")))
                                    }) {
                                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = "WhatsApp", modifier = Modifier.size(20.dp))
                                    }
                                }
                                IconButton(onClick = { editing = c }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit", modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { deleteTarget = c }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", modifier = Modifier.size(20.dp))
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

@Composable
private fun ClientFormDialog(
    initial: Client?,
    onSave: (ClientInput) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var gstin by remember { mutableStateOf(initial?.gstin ?: "") }
    var state by remember { mutableStateOf(initial?.state ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add customer" else "Edit customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                error?.let { ErrorBanner(it, onDismiss = { error = null }) }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = gstin, onValueChange = { gstin = it.uppercase() }, label = { Text("GSTIN (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = state, onValueChange = { state = it }, label = { Text("State") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) { error = "Name is required"; return@Button }
                val gstinErr = Validators.validateGstin(gstin)
                if (gstinErr != null) { error = gstinErr; return@Button }
                onSave(
                    ClientInput(
                        name = name.trim(),
                        phone = phone.trim().ifBlank { null },
                        email = email.trim().ifBlank { null },
                        gstin = gstin.trim().uppercase().ifBlank { null },
                        state = state.trim().ifBlank { null },
                        address = address.trim().ifBlank { null }
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
