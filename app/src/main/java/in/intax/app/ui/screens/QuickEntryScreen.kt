package `in`.intax.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import `in`.intax.app.ui.theme.Emerald600
import `in`.intax.app.ui.theme.Rose600
import kotlinx.coroutines.launch

private val QUICK_PERIODS = listOf(
    "Today" to 1,
    "7d" to 7,
    "30d" to 30,
    "90d" to 90
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickEntryScreen(
    repository: IntaxRepository,
    book: Book,
    onOpenBooks: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val businessTypes by repository.businessTypes.collectAsState()
    val products by repository.products.collectAsState()
    val consumables by repository.consumables.collectAsState()

    val businessType = remember(businessTypes, book.businessType) {
        businessTypes.firstOrNull { it.slug == book.businessType }
    }

    var selectedDays by remember { mutableIntStateOf(30) }
    var response by remember { mutableStateOf<EntriesResponse?>(null) }
    var clients by remember { mutableStateOf<List<Client>>(emptyList()) }
    var stocks by remember { mutableStateOf<List<BookStock>>(emptyList()) }
    var assets by remember { mutableStateOf<List<BookAsset>>(emptyList()) }
    var services by remember { mutableStateOf<List<BookServicePlan>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var activeKind by remember { mutableStateOf<EntryKind?>(null) }
    var deleteTarget by remember { mutableStateOf<QuickEntry?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                repository.ensureBusinessTypesLoaded()
                repository.ensureCatalogLoaded()
                val from = Formatters.isoDaysAgo(selectedDays - 1)
                val to = Formatters.isoToday()
                response = repository.api.entries(book.id, from, to)
                clients = runCatching { repository.api.clients(book.id) }.getOrDefault(emptyList())
                stocks = runCatching { repository.api.stocks(book.id) }.getOrDefault(emptyList())
                assets = runCatching { repository.api.assets(book.id) }.getOrDefault(emptyList())
                services = runCatching { repository.api.services(book.id) }.getOrDefault(emptyList())
            } catch (e: Exception) {
                error = e.message ?: "Failed to load entries"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(book.id, selectedDays) { load() }

    activeKind?.let { kind ->
        QuickEntryModalDialog(
            repository = repository,
            bookId = book.id,
            kind = kind,
            clients = clients,
            stocks = stocks,
            products = products,
            assets = assets,
            services = services,
            consumables = consumables,
            onSaved = {
                activeKind = null
                load()
            },
            onDismiss = { activeKind = null }
        )
    }

    deleteTarget?.let { entry ->
        ConfirmDialog(
            title = "Delete entry?",
            message = "Remove ${Formatters.formatInr(entry.amount)} entry from ${Formatters.shortDate(entry.entryDate)}? Its journal entry will also be deleted.",
            onConfirm = {
                deleteTarget = null
                scope.launch {
                    runCatching { repository.api.deleteEntry(book.id, entry.id) }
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
                title = {
                    Column {
                        Text("Quick Entry", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = businessType?.name ?: book.businessType,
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
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QUICK_PERIODS.forEach { (label, days) ->
                        FilterChip(
                            selected = selectedDays == days,
                            onClick = { selectedDays = days },
                            label = { Text(label) }
                        )
                    }
                }
            }

            error?.let { msg ->
                item { ErrorBanner(msg, onRetry = { load() }) }
            }

            if (businessType != null && businessType.entries.isNotEmpty()) {
                item {
                    SectionHeader("Record now")
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(businessType.entries) { kind ->
                            val isIn = kind.flow == "in"
                            FilledTonalButton(
                                onClick = { activeKind = kind },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (isIn) {
                                        Emerald600.copy(alpha = 0.14f)
                                    } else {
                                        Rose600.copy(alpha = 0.12f)
                                    },
                                    contentColor = if (isIn) Emerald600 else Rose600
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Icon(
                                    imageVector = if (isIn) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(kind.label, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            val summary = response?.summary.orEmpty()
            val metrics = businessType?.metrics.orEmpty()
            if (metrics.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        metrics.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { metric ->
                                    val value = summary[metric.key] ?: 0.0
                                    StatCard(
                                        label = metric.label,
                                        value = Formatters.formatMetric(value, metric.format),
                                        subtitle = metric.hint,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            item { SectionHeader("Entries (${response?.entries?.size ?: 0})") }

            if (loading && response == null) {
                item { LoadingBox() }
            } else {
                val entries = response?.entries.orEmpty()
                if (entries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Bolt,
                            title = "No entries in this period",
                            message = "Tap one of the buttons above to record a sale, purchase, or expense."
                        )
                    }
                } else {
                    items(entries, key = { it.id }) { entry ->
                        val kindDef = businessType?.entries?.firstOrNull { it.kind == entry.kind }
                        val isIn = kindDef?.flow != "out"
                        val clientName = entry.clientId?.let { id -> clients.firstOrNull { it.id == id }?.name }
                        val itemName = entry.dataText("item_name").ifBlank { entry.dataText("consumable_name") }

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
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isIn) Emerald600.copy(alpha = 0.12f) else Rose600.copy(alpha = 0.12f)
                                ) {
                                    Icon(
                                        imageVector = if (isIn) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                        contentDescription = null,
                                        tint = if (isIn) Emerald600 else Rose600,
                                        modifier = Modifier.padding(8.dp).size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = kindDef?.label ?: entry.kind.replace('_', ' '),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    val meta = listOfNotNull(
                                        Formatters.shortDate(entry.entryDate),
                                        entry.paidBy.replaceFirstChar { it.uppercase() },
                                        clientName,
                                        itemName.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ")
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!entry.note.isNullOrBlank()) {
                                        Text(
                                            text = entry.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = Formatters.formatInr(entry.amount),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isIn) Emerald600 else Rose600
                                    )
                                    IconButton(
                                        onClick = { deleteTarget = entry },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun QuickEntryModalDialog(
    repository: IntaxRepository,
    bookId: Int,
    kind: EntryKind,
    clients: List<Client>,
    stocks: List<BookStock>,
    products: List<Product>,
    assets: List<BookAsset>,
    services: List<BookServicePlan>,
    consumables: List<Consumable>,
    onSaved: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var amountText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf(Formatters.isoToday()) }
    var paidBy by remember { mutableStateOf("cash") }
    var selectedClient by remember { mutableStateOf<Client?>(null) }
    var note by remember { mutableStateOf("") }
    val fieldValues = remember { mutableStateMapOf<String, String>() }
    val fieldLabels = remember { mutableStateMapOf<String, String>() }
    val suggestionsMap = remember { mutableStateMapOf<String, List<String>>() }

    var showClientPicker by remember { mutableStateOf(false) }
    var activePickerField by remember { mutableStateOf<EntryField?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(kind) {
        kind.fields.filter { it.suggest }.forEach { f ->
            runCatching { repository.api.entryNameSuggestions(bookId, f.name) }
                .onSuccess { suggestionsMap[f.name] = it }
        }
    }

    if (showClientPicker) {
        SearchablePickerDialog(
            title = kind.customerLabel ?: if (kind.supplier) "Select supplier" else "Select customer",
            options = clients.map { PickerOption(it, it.name, it.phone) },
            onSelect = { selectedClient = it },
            allowClear = !kind.customerRequired,
            onClear = { selectedClient = null },
            onDismiss = { showClientPicker = false }
        )
    }

    activePickerField?.let { field ->
        when (field.type) {
            "stock" -> SearchablePickerDialog(
                title = field.label,
                options = stocks.map { s ->
                    val pName = products.firstOrNull { it.id == s.productId }?.name ?: "Product #${s.productId}"
                    PickerOption(
                        value = s.id.toString(),
                        title = pName,
                        subtitle = "On hand: ${Formatters.trimZeros(s.onHand)}",
                        trailing = s.publicPrice?.let { Formatters.formatInr(it, false) }
                    )
                },
                onSelect = { valId ->
                    fieldValues[field.name] = valId
                    val stock = stocks.firstOrNull { it.id.toString() == valId }
                    val pName = stock?.let { s -> products.firstOrNull { it.id == s.productId }?.name } ?: ""
                    fieldLabels[field.name] = pName
                    if (amountText.isBlank() && (stock?.publicPrice ?: 0.0) > 0) {
                        amountText = Formatters.trimZeros(stock!!.publicPrice!!)
                    }
                },
                allowClear = !field.required,
                onClear = {
                    fieldValues.remove(field.name)
                    fieldLabels.remove(field.name)
                },
                onDismiss = { activePickerField = null }
            )
            "service" -> SearchablePickerDialog(
                title = field.label,
                options = services.map { sv ->
                    val price = sv.prices.firstOrNull()?.amount
                    PickerOption(
                        value = sv.id.toString(),
                        title = sv.name.ifBlank { sv.serviceName },
                        trailing = price?.let { Formatters.formatInr(it, false) }
                    )
                },
                onSelect = { valId ->
                    fieldValues[field.name] = valId
                    val sv = services.firstOrNull { it.id.toString() == valId }
                    fieldLabels[field.name] = sv?.name ?: ""
                    if (amountText.isBlank()) {
                        sv?.prices?.firstOrNull()?.amount?.let { amountText = Formatters.trimZeros(it) }
                    }
                },
                allowClear = !field.required,
                onClear = {
                    fieldValues.remove(field.name)
                    fieldLabels.remove(field.name)
                },
                onDismiss = { activePickerField = null }
            )
            "asset" -> SearchablePickerDialog(
                title = field.label,
                options = assets.map { PickerOption(it.id.toString(), it.name, it.description) },
                onSelect = { valId ->
                    fieldValues[field.name] = valId
                    fieldLabels[field.name] = assets.firstOrNull { it.id.toString() == valId }?.name ?: ""
                },
                allowClear = !field.required,
                onClear = {
                    fieldValues.remove(field.name)
                    fieldLabels.remove(field.name)
                },
                onDismiss = { activePickerField = null }
            )
            "consumable" -> SearchablePickerDialog(
                title = field.label,
                options = consumables.map { PickerOption(it.id.toString(), it.name) },
                onSelect = { valId ->
                    fieldValues[field.name] = valId
                    fieldLabels[field.name] = consumables.firstOrNull { it.id.toString() == valId }?.name ?: ""
                },
                allowClear = !field.required,
                onClear = {
                    fieldValues.remove(field.name)
                    fieldLabels.remove(field.name)
                },
                onDismiss = { activePickerField = null }
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(kind.label) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                error?.let { ErrorBanner(it, onDismiss = { error = null }) }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Payment mode", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = paidBy == "cash", onClick = { paidBy = "cash" }, label = { Text("Cash") })
                    FilterChip(selected = paidBy == "bank", onClick = { paidBy = "bank" }, label = { Text("Bank/UPI") })
                    if (kind.credit) {
                        FilterChip(selected = paidBy == "credit", onClick = { paidBy = "credit" }, label = { Text("Credit") })
                    }
                }

                if (kind.customer || kind.supplier) {
                    val label = kind.customerLabel ?: if (kind.supplier) "Supplier" else "Customer"
                    OutlinedTextField(
                        value = selectedClient?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(if (kind.customerRequired) "$label *" else "$label (optional)") },
                        trailingIcon = {
                            IconButton(onClick = { showClientPicker = true }) {
                                Icon(Icons.Rounded.Search, contentDescription = "Pick")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showClientPicker = true }
                    )
                }

                kind.fields.forEach { field ->
                    when (field.type) {
                        "stock", "service", "asset", "consumable" -> {
                            OutlinedTextField(
                                value = fieldLabels[field.name] ?: fieldValues[field.name] ?: "",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(if (field.required) "${field.label} *" else field.label) },
                                trailingIcon = {
                                    IconButton(onClick = { activePickerField = field }) {
                                        Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Pick")
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { activePickerField = field }
                            )
                        }
                        "number" -> {
                            OutlinedTextField(
                                value = fieldValues[field.name] ?: "",
                                onValueChange = { fieldValues[field.name] = it },
                                label = { Text(if (field.required) "${field.label} *" else field.label) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        else -> {
                            OutlinedTextField(
                                value = fieldValues[field.name] ?: "",
                                onValueChange = { fieldValues[field.name] = it },
                                label = { Text(if (field.required) "${field.label} *" else field.label) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            val sug = suggestionsMap[field.name].orEmpty()
                            if (sug.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(sug.take(8)) { s ->
                                        AssistChip(
                                            onClick = { fieldValues[field.name] = s },
                                            label = { Text(s) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !saving,
                onClick = {
                    val amount = amountText.trim().toDoubleOrNull()
                    if (amount == null || amount <= 0.0) {
                        error = "Enter an amount greater than 0"
                        return@Button
                    }
                    saving = true
                    error = null
                    scope.launch {
                        try {
                            repository.api.createEntry(
                                bookId,
                                QuickEntryInput(
                                    kind = kind.kind,
                                    amount = amount,
                                    entryDate = dateText.trim().ifBlank { Formatters.isoToday() },
                                    paidBy = paidBy,
                                    clientId = selectedClient?.id,
                                    note = note.trim().takeIf { it.isNotEmpty() },
                                    data = fieldValues.filterValues { it.isNotBlank() }
                                )
                            )
                            onSaved()
                        } catch (e: Exception) {
                            error = e.message ?: "Could not save entry"
                        } finally {
                            saving = false
                        }
                    }
                }
            ) {
                Text(if (saving) "Saving…" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
