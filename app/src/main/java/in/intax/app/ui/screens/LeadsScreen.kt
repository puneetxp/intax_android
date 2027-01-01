package `in`.intax.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import `in`.intax.app.data.model.Book
import `in`.intax.app.data.model.Lead
import `in`.intax.app.data.model.LeadInput
import `in`.intax.app.data.repository.IntaxRepository
import `in`.intax.app.ui.components.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeadsScreen(
    repository: IntaxRepository,
    book: Book,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val products by repository.products.collectAsState()
    var leads by remember { mutableStateOf<List<Lead>>(emptyList()) }
    var filter by remember { mutableStateOf("all") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var showAdd by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                repository.ensureCatalogLoaded()
                leads = repository.api.leads(book.id).sortedByDescending { it.id }
            } catch (e: Exception) {
                error = e.message ?: "Failed to load enquiries"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(book.id) { load() }

    val filtered = remember(leads, filter) {
        if (filter == "all") leads else leads.filter { it.status.equals(filter, ignoreCase = true) }
    }

    if (showAdd) {
        AddLeadDialog(
            onSave = { input ->
                scope.launch {
                    runCatching { repository.api.createLead(book.id, input) }
                        .onSuccess {
                            showAdd = false
                            load()
                        }
                        .onFailure { error = it.message }
                }
            },
            onDismiss = { showAdd = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Enquiries (${leads.size})") },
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
            FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "Add enquiry")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("all", "new", "contacted", "won", "lost")) { st ->
                    FilterChip(
                        selected = filter == st,
                        onClick = { filter = st },
                        label = { Text(st.replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
            error?.let {
                Spacer(Modifier.height(8.dp))
                ErrorBanner(it, onDismiss = { error = null })
            }
            Spacer(Modifier.height(10.dp))

            if (loading && leads.isEmpty()) {
                LoadingBox()
            } else if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.Forum,
                    title = "No enquiries yet",
                    message = "0op.in WhatsApp chats and manual walk-ins appear here.",
                    actionLabel = "Add enquiry",
                    onAction = { showAdd = true }
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filtered, key = { it.id }) { lead ->
                        val prodName = lead.productId?.let { id -> products.firstOrNull { it.id == id }?.name }
                        val listItems = Formatters.parseLeadListItems(lead.page)

                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = lead.name?.takeIf { it.isNotBlank() } ?: "Shopper (${lead.source})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${lead.channel.uppercase()} • ${Formatters.shortDate(lead.createdAt)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusBadge(lead.status)
                                }
                                if (prodName != null) {
                                    Text("Product: $prodName", style = MaterialTheme.typography.bodySmall)
                                }
                                if (listItems.isNotEmpty()) {
                                    val summary = listItems.joinToString { li ->
                                        val p = products.firstOrNull { it.id == li.productId }?.name ?: "#${li.productId}"
                                        "$p × ${li.qty}"
                                    }
                                    Text("Enquiry list: $summary", style = MaterialTheme.typography.bodySmall)
                                }
                                lead.note?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(listOf("new", "contacted", "won", "lost")) { nextSt ->
                                        FilterChip(
                                            selected = lead.status == nextSt,
                                            onClick = {
                                                scope.launch {
                                                    runCatching {
                                                        repository.api.updateLead(book.id, lead.id, LeadInput(status = nextSt))
                                                    }.onSuccess { load() }.onFailure { error = it.message }
                                                }
                                            },
                                            label = { Text(nextSt.replaceFirstChar { it.uppercase() }) }
                                        )
                                    }
                                }
                                if (!lead.phone.isNullOrBlank()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = {
                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${lead.phone}")))
                                        }) {
                                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Call")
                                        }
                                        TextButton(onClick = {
                                            val wa = Formatters.normaliseWhatsappDigits(lead.phone)
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$wa")))
                                        }) {
                                            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("WhatsApp")
                                        }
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

@Composable
private fun AddLeadDialog(
    onSave: (LeadInput) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var channel by remember { mutableStateOf("walk_in") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add enquiry") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("walk_in", "call", "whatsapp", "other")) { ch ->
                        FilterChip(selected = channel == ch, onClick = { channel = ch }, label = { Text(ch.replace('_', ' ')) })
                    }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    LeadInput(
                        name = name.ifBlank { null },
                        phone = phone.ifBlank { null },
                        channel = channel,
                        source = "manual",
                        status = "new",
                        note = note.ifBlank { null }
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
