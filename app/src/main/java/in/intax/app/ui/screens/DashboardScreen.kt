package `in`.intax.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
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
import `in`.intax.app.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    repository: IntaxRepository,
    user: LoginUser,
    book: Book,
    onOpenBooks: () -> Unit,
    onNewInvoice: () -> Unit,
    onOpenInvoice: (Int) -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenLeads: () -> Unit,
    onOpenStock: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var invoices by remember { mutableStateOf<List<Invoice>>(emptyList()) }
    var clients by remember { mutableStateOf<List<Client>>(emptyList()) }
    var stocks by remember { mutableStateOf<List<BookStock>>(emptyList()) }
    var leads by remember { mutableStateOf<List<Lead>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                invoices = runCatching { repository.api.invoices(book.id) }.getOrDefault(emptyList())
                clients = runCatching { repository.api.clients(book.id) }.getOrDefault(emptyList())
                stocks = runCatching { repository.api.stocks(book.id) }.getOrDefault(emptyList())
                leads = runCatching { repository.api.leads(book.id) }.getOrDefault(emptyList())
            } catch (e: Exception) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(book.id) { load() }

    val effectiveInvoices = remember(invoices) {
        invoices.map { it.copy(status = Formatters.effectiveInvoiceStatus(it.status, it.dueDate)) }
            .sortedByDescending { it.id }
    }
    val collected = remember(effectiveInvoices) {
        effectiveInvoices.filter { it.status == "paid" }.sumOf { it.amount }
    }
    val outstanding = remember(effectiveInvoices) {
        effectiveInvoices.filter { it.status == "sent" || it.status == "overdue" }.sumOf { it.amount }
    }
    val overdueCount = remember(effectiveInvoices) {
        effectiveInvoices.count { it.status == "overdue" }
    }
    val lowStockCount = remember(stocks) {
        stocks.count { it.enable && (it.isOutOfStock || it.isLowStock) }
    }
    val newLeadsCount = remember(leads) {
        leads.count { it.status.equals("new", ignoreCase = true) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Hi, ${user.name.ifBlank { user.email }.substringBefore(' ')}",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = book.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    ActiveBookChip(book = book, onClick = onOpenBooks)
                    IconButton(onClick = { load() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            error?.let { item { ErrorBanner(it, onRetry = { load() }) } }

            if (loading && invoices.isEmpty()) {
                item { LoadingBox() }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        label = "Collected",
                        value = Formatters.formatInr(collected, false),
                        subtitle = "${effectiveInvoices.count { it.status == "paid" }} paid",
                        accent = Emerald600,
                        icon = Icons.Rounded.CheckCircle,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        label = "Pending",
                        value = Formatters.formatInr(outstanding, false),
                        subtitle = if (overdueCount > 0) "$overdueCount overdue" else "All on time",
                        accent = if (overdueCount > 0) Red600 else Amber600,
                        icon = Icons.Rounded.Schedule,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        label = "Customers",
                        value = clients.size.toString(),
                        accent = Blue600,
                        icon = Icons.Rounded.People,
                        onClick = onOpenCustomers,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        label = "Low Stock",
                        value = lowStockCount.toString(),
                        subtitle = if (newLeadsCount > 0) "$newLeadsCount new leads" else "${stocks.size} SKUs",
                        accent = if (lowStockCount > 0) Amber600 else Emerald600,
                        icon = Icons.Rounded.Inventory2,
                        onClick = onOpenStock,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onNewInvoice,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Bill")
                    }
                    OutlinedButton(
                        onClick = onOpenLeads,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Forum, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Leads ($newLeadsCount)")
                    }
                }
            }

            item { SectionHeader("Recent invoices") }

            val recent = effectiveInvoices.take(8)
            if (recent.isEmpty() && !loading) {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = "No invoices yet",
                        message = "Create your first GST invoice in seconds.",
                        actionLabel = "Create invoice",
                        onAction = onNewInvoice
                    )
                }
            } else {
                items(recent, key = { it.id }) { inv ->
                    val clientName = inv.clientId?.let { id -> clients.firstOrNull { it.id == id }?.name }
                        ?: "Walk-in"
                    ElevatedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenInvoice(inv.id) },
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
                                Text(
                                    text = inv.invoiceNumber,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "$clientName • Due ${Formatters.shortDate(inv.dueDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = Formatters.formatInr(inv.amount),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                StatusBadge(inv.status)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
