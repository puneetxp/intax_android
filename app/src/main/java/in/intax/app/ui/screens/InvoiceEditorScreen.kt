package `in`.intax.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import `in`.intax.app.core.Formatters
import `in`.intax.app.data.model.*
import `in`.intax.app.data.repository.IntaxRepository
import `in`.intax.app.ui.components.*
import kotlinx.coroutines.launch

private data class EditableInvoiceLine(
    val description: String = "",
    val hsn: String = "",
    val qty: String = "1",
    val rate: String = "",
    val productId: Int? = null
)

private val GST_RATES = listOf(0.0, 5.0, 12.0, 18.0, 28.0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceEditorScreen(
    repository: IntaxRepository,
    book: Book,
    invoiceId: Int?,
    onSaved: (Int) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val products by repository.products.collectAsState()

    var clients by remember { mutableStateOf<List<Client>>(emptyList()) }
    var stocks by remember { mutableStateOf<List<BookStock>>(emptyList()) }
    var selectedClient by remember { mutableStateOf<Client?>(null) }
    var status by remember { mutableStateOf("draft") }
    var gstRate by remember { mutableStateOf(18.0) }
    var dueDate by remember { mutableStateOf(Formatters.isoDaysFromNow(7)) }
    var paymentMethod by remember { mutableStateOf("UPI") }
    var notes by remember { mutableStateOf("") }
    var lines by remember { mutableStateOf(listOf(EditableInvoiceLine())) }
    var showClientPicker by remember { mutableStateOf(false) }
    var showStockPicker by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(book.id, invoiceId) {
        loading = true
        try {
            repository.ensureCatalogLoaded()
            clients = runCatching { repository.api.clients(book.id) }.getOrDefault(emptyList())
            stocks = runCatching { repository.api.stocks(book.id) }.getOrDefault(emptyList())
            if (invoiceId != null) {
                val detail = repository.api.invoiceDetail(book.id, invoiceId)
                selectedClient = detail.client ?: detail.clientId?.let { cid -> clients.firstOrNull { it.id == cid } }
                status = detail.status
                gstRate = detail.gstRate
                dueDate = detail.dueDate.take(10)
                paymentMethod = detail.paymentMethod ?: ""
                notes = detail.notes ?: ""
                lines = detail.items.map {
                    EditableInvoiceLine(
                        description = it.description,
                        hsn = it.hsn ?: "",
                        qty = Formatters.trimZeros(it.qty),
                        rate = Formatters.trimZeros(it.rate),
                        productId = it.productId
                    )
                }.ifEmpty { listOf(EditableInvoiceLine()) }
            }
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    val itemInputs = remember(lines) {
        lines.mapNotNull {
            val q = it.qty.toDoubleOrNull() ?: 0.0
            val r = it.rate.toDoubleOrNull() ?: 0.0
            if (it.description.isBlank() || q <= 0) null
            else InvoiceItemInput(
                description = it.description.trim(),
                hsn = it.hsn.trim().takeIf { h -> h.isNotEmpty() },
                qty = q,
                rate = r,
                productId = it.productId
            )
        }
    }
    val totals = remember(itemInputs, gstRate) {
        Formatters.calculateInvoiceTotals(itemInputs, gstRate)
    }

    if (showClientPicker) {
        SearchablePickerDialog(
            title = "Select customer",
            options = clients.map { PickerOption(it, it.name, it.phone ?: it.gstin) },
            onSelect = { selectedClient = it },
            allowClear = true,
            onClear = { selectedClient = null },
            onDismiss = { showClientPicker = false }
        )
    }

    if (showStockPicker) {
        SearchablePickerDialog(
            title = "Add from stock",
            options = stocks.map { s ->
                val prodName = products.firstOrNull { it.id == s.productId }?.name ?: "Product #${s.productId}"
                PickerOption(
                    value = s,
                    title = prodName,
                    subtitle = "On hand: ${Formatters.trimZeros(s.onHand)}",
                    trailing = s.publicPrice?.let { Formatters.formatInr(it, false) }
                )
            },
            onSelect = { s ->
                val prodName = products.firstOrNull { it.id == s.productId }?.name ?: "Product #${s.productId}"
                val newLine = EditableInvoiceLine(
                    description = prodName,
                    qty = "1",
                    rate = s.publicPrice?.let { Formatters.trimZeros(it) } ?: "",
                    productId = s.productId
                )
                lines = if (lines.size == 1 && lines[0].description.isBlank()) listOf(newLine) else lines + newLine
            },
            onDismiss = { showStockPicker = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (invoiceId == null) "New Invoice" else "Edit Invoice") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Button(
                        enabled = !saving && !loading,
                        onClick = {
                            if (itemInputs.isEmpty()) {
                                error = "Add at least one line item with description and qty > 0"
                                return@Button
                            }
                            if ((status == "sent" || status == "overdue") && selectedClient == null) {
                                error = "Pick a customer for Sent/Overdue invoices (or mark Paid for walk-in)"
                                return@Button
                            }
                            saving = true
                            error = null
                            scope.launch {
                                try {
                                    val input = InvoiceInput(
                                        clientId = selectedClient?.id,
                                        dueDate = dueDate.trim().ifBlank { Formatters.isoDaysFromNow(7) },
                                        gstRate = gstRate,
                                        status = status,
                                        paymentMethod = paymentMethod.trim().takeIf { it.isNotEmpty() },
                                        notes = notes.trim().takeIf { it.isNotEmpty() },
                                        items = itemInputs
                                    )
                                    val saved = if (invoiceId == null) {
                                        repository.api.createInvoice(book.id, input)
                                    } else {
                                        repository.api.updateInvoice(book.id, invoiceId, input)
                                    }
                                    onSaved(saved.id)
                                } catch (e: Exception) {
                                    error = e.message ?: "Failed to save invoice"
                                } finally {
                                    saving = false
                                }
                            }
                        },
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(if (saving) "Saving…" else "Save")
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
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            error?.let { item { ErrorBanner(it, onDismiss = { error = null }) } }

            item {
                OutlinedTextField(
                    value = selectedClient?.name ?: "Walk-in Customer",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Customer") },
                    trailingIcon = {
                        IconButton(onClick = { showClientPicker = true }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Pick customer")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showClientPicker = true }
                )
            }

            item {
                Text("Status", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("draft", "sent", "paid").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = dueDate,
                        onValueChange = { dueDate = it },
                        label = { Text("Due date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = paymentMethod,
                        onValueChange = { paymentMethod = it },
                        label = { Text("Payment") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Text("GST rate", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GST_RATES.forEach { rate ->
                        FilterChip(
                            selected = gstRate == rate,
                            onClick = { gstRate = rate },
                            label = { Text("${Formatters.trimZeros(rate)}%") }
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Items (${lines.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { showStockPicker = true }) {
                            Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("From stock")
                        }
                        TextButton(onClick = { lines = lines + EditableInvoiceLine() }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Add line")
                        }
                    }
                }
            }

            itemsIndexed(lines) { idx, line ->
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = line.description,
                                onValueChange = { v -> lines = lines.toMutableList().also { it[idx] = line.copy(description = v) } },
                                label = { Text("Item description") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (lines.size > 1) {
                                IconButton(onClick = { lines = lines.filterIndexed { i, _ -> i != idx } }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove")
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = line.qty,
                                onValueChange = { v -> lines = lines.toMutableList().also { it[idx] = line.copy(qty = v) } },
                                label = { Text("Qty") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(0.8f)
                            )
                            OutlinedTextField(
                                value = line.rate,
                                onValueChange = { v -> lines = lines.toMutableList().also { it[idx] = line.copy(rate = v) } },
                                label = { Text("Rate (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1.2f)
                            )
                            OutlinedTextField(
                                value = line.hsn,
                                onValueChange = { v -> lines = lines.toMutableList().also { it[idx] = line.copy(hsn = v) } },
                                label = { Text("HSN") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Subtotal")
                            Text(Formatters.formatInr(totals.subtotal))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("GST (${Formatters.trimZeros(gstRate)}%)")
                            Text(Formatters.formatInr(totals.cgst + totals.sgst))
                        }
                        HorizontalDivider()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(
                                Formatters.formatInr(totals.total),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
