package `in`.intax.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.intax.app.core.Formatters
import `in`.intax.app.data.model.*
import `in`.intax.app.data.repository.IntaxRepository
import `in`.intax.app.pdf.InvoicePdfGenerator
import `in`.intax.app.ui.components.*
import `in`.intax.app.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoicesScreen(
    repository: IntaxRepository,
    book: Book,
    onOpenBooks: () -> Unit,
    onNewInvoice: () -> Unit,
    onOpenInvoice: (Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    var invoices by remember { mutableStateOf<List<Invoice>>(emptyList()) }
    var clients by remember { mutableStateOf<List<Client>>(emptyList()) }
    var filter by remember { mutableStateOf("all") }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                invoices = repository.api.invoices(book.id)
                clients = runCatching { repository.api.clients(book.id) }.getOrDefault(emptyList())
            } catch (e: Exception) {
                error = e.message ?: "Failed to load invoices"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(book.id) { load() }

    val filtered = remember(invoices, clients, filter, query) {
        val q = query.trim().lowercase()
        invoices
            .map { it.copy(status = Formatters.effectiveInvoiceStatus(it.status, it.dueDate)) }
            .filter { filter == "all" || it.status == filter }
            .filter { inv ->
                if (q.isEmpty()) true
                else {
                    val clientName = inv.clientId?.let { id -> clients.firstOrNull { it.id == id }?.name }.orEmpty()
                    inv.invoiceNumber.lowercase().contains(q) || clientName.lowercase().contains(q)
                }
            }
            .sortedByDescending { it.id }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Invoices") },
                actions = {
                    ActiveBookChip(book = book, onClick = onOpenBooks)
                    IconButton(onClick = { load() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewInvoice,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("New Bill") }
            )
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
                placeholder = { Text("Search invoice # or customer…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("all", "draft", "sent", "paid", "overdue", "cancelled")) { st ->
                    FilterChip(
                        selected = filter == st,
                        onClick = { filter = st },
                        label = { Text(st.replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
            error?.let {
                Spacer(Modifier.height(8.dp))
                ErrorBanner(it, onRetry = { load() })
            }
            Spacer(Modifier.height(10.dp))

            if (loading && invoices.isEmpty()) {
                LoadingBox()
            } else if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    title = "No invoices found",
                    message = "Tap 'New Bill' to create a GST tax invoice.",
                    actionLabel = "New Bill",
                    onAction = onNewInvoice
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filtered, key = { it.id }) { inv ->
                        val clientName = inv.clientId?.let { id -> clients.firstOrNull { it.id == id }?.name }
                            ?: "Walk-in Customer"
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
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = clientName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Due ${Formatters.shortDate(inv.dueDate)} • GST ${Formatters.trimZeros(inv.gstRate)}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = Formatters.formatInr(inv.amount),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    StatusBadge(inv.status)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(84.dp)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceDetailScreen(
    repository: IntaxRepository,
    book: Book,
    invoiceId: Int,
    onEdit: (Int) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<InvoiceDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                detail = repository.api.invoiceDetail(book.id, invoiceId)
            } catch (e: Exception) {
                error = e.message ?: "Failed to load invoice"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(book.id, invoiceId) { load() }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = "Delete invoice?",
            message = "Delete ${detail?.invoiceNumber ?: "this invoice"}? Stock and journal entries linked to it will be reversed.",
            onConfirm = {
                showDeleteConfirm = false
                scope.launch {
                    runCatching { repository.api.deleteInvoice(book.id, invoiceId) }
                        .onSuccess { onBack() }
                        .onFailure { error = it.message }
                }
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(detail?.invoiceNumber ?: "Invoice") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    detail?.let {
                        IconButton(onClick = { onEdit(it.id) }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete")
                        }
                    }
                }
            )
        }
    ) { padding ->
        val d = detail
        if (loading && d == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding)) { LoadingBox() }
            return@Scaffold
        }
        if (d == null) {
            Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                ErrorBanner(error ?: "Invoice not found", onRetry = { load() })
            }
            return@Scaffold
        }

        val effStatus = Formatters.effectiveInvoiceStatus(d.status, d.dueDate)
        val totals = Formatters.calculateInvoiceTotals(
            d.items.map { InvoiceItemInput(it.description, it.hsn, it.qty, it.rate) },
            d.gstRate
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            error?.let { item { ErrorBanner(it, onDismiss = { error = null }) } }
            info?.let { item { InfoBanner(it) } }

            if (d.stockWarnings.isNotEmpty()) {
                item {
                    ErrorBanner(
                        "Low/negative stock: " + d.stockWarnings.joinToString { "${it.description} (${Formatters.trimZeros(it.onHand)})" }
                    )
                }
            }

            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = Formatters.formatInr(d.amount),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Due ${Formatters.shortDate(d.dueDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(effStatus)
                        }
                        HorizontalDivider()
                        Text(
                            text = "Bill To: ${d.client?.name ?: "Walk-in Customer"}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        d.client?.phone?.takeIf { it.isNotBlank() }?.let {
                            Text("Phone: $it", style = MaterialTheme.typography.bodySmall)
                        }
                        d.client?.gstin?.takeIf { it.isNotBlank() }?.let {
                            Text("GSTIN: $it", style = MaterialTheme.typography.bodySmall)
                        }
                        d.paymentMethod?.takeIf { it.isNotBlank() }?.let {
                            Text("Payment: $it", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Status quick actions
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (effStatus != "paid") {
                        Button(
                            enabled = !working,
                            onClick = {
                                scope.launch {
                                    working = true
                                    runCatching {
                                        repository.api.patchInvoiceStatus(
                                            book.id,
                                            d.id,
                                            InvoiceStatusPatch(status = "paid", recoveredAt = Formatters.isoToday())
                                        )
                                    }.onSuccess {
                                        detail = it
                                        info = "Marked as Paid"
                                    }.onFailure { error = it.message }
                                    working = false
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Mark Paid")
                        }
                    }
                    if (effStatus == "draft" && d.clientId != null) {
                        OutlinedButton(
                            enabled = !working,
                            onClick = {
                                scope.launch {
                                    working = true
                                    runCatching {
                                        repository.api.patchInvoiceStatus(book.id, d.id, InvoiceStatusPatch(status = "sent"))
                                    }.onSuccess {
                                        detail = it
                                        info = "Marked as Sent"
                                    }.onFailure { error = it.message }
                                    working = false
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Mark Sent")
                        }
                    }
                }
            }

            // PDF / Print / Share / WhatsApp / Email actions
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val file = InvoicePdfGenerator.generate(context, d, book)
                                InvoicePdfGenerator.sharePdf(context, file, d.invoiceNumber)
                            }.onFailure { error = "Could not share PDF: ${it.message}" }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share PDF")
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val file = InvoicePdfGenerator.generate(context, d, book)
                                InvoicePdfGenerator.printPdf(context, file, "Invoice_${d.invoiceNumber}")
                            }.onFailure { error = "Could not print: ${it.message}" }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Print")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val waPhone = Formatters.normaliseWhatsappDigits(d.client?.phone.orEmpty())
                    OutlinedButton(
                        onClick = {
                            val msg = "Tax Invoice ${d.invoiceNumber} for ${Formatters.formatInr(d.amount)} from ${book.name}. Due: ${Formatters.shortDate(d.dueDate)}."
                            val uri = if (waPhone.isNotEmpty()) {
                                Uri.parse("https://wa.me/$waPhone?text=${Uri.encode(msg)}")
                            } else {
                                Uri.parse("https://wa.me/?text=${Uri.encode(msg)}")
                            }
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("WhatsApp")
                    }
                    if (!d.client?.email.isNullOrBlank()) {
                        OutlinedButton(
                            enabled = !working,
                            onClick = {
                                scope.launch {
                                    working = true
                                    runCatching {
                                        repository.api.sendInvoiceEmail(
                                            d.id,
                                            SendEmailRequest(to = d.client.email, customerName = d.client.name)
                                        )
                                    }.onSuccess { info = "Invoice email sent" }
                                        .onFailure { error = it.message }
                                    working = false
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Email")
                        }
                    }
                }
            }

            item { SectionHeader("Line items") }
            items(d.items) { item ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.description, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(
                                text = "${Formatters.trimZeros(item.qty)} × ${Formatters.formatInr(item.rate)}" +
                                    (item.hsn?.takeIf { it.isNotBlank() }?.let { " • HSN $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = Formatters.formatInr(item.amount),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TotalRow("Subtotal", Formatters.formatInr(totals.subtotal))
                        val half = Formatters.trimZeros(d.gstRate / 2.0)
                        TotalRow("CGST ($half%)", Formatters.formatInr(totals.cgst))
                        TotalRow("SGST ($half%)", Formatters.formatInr(totals.sgst))
                        HorizontalDivider()
                        TotalRow("Grand Total", Formatters.formatInr(d.amount), bold = true)
                    }
                }
            }

            if (!d.notes.isNullOrBlank()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Notes", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(2.dp))
                            Text(d.notes, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun TotalRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
