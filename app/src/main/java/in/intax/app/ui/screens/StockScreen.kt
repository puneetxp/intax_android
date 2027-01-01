package `in`.intax.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import `in`.intax.app.ui.theme.Emerald600
import `in`.intax.app.ui.theme.Red600
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockScreen(
    repository: IntaxRepository,
    book: Book,
    onOpenBooks: () -> Unit,
    onOpenStock: (Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    val products by repository.products.collectAsState()
    val units by repository.units.collectAsState()

    var stocks by remember { mutableStateOf<List<BookStock>>(emptyList()) }
    var accounts by remember { mutableStateOf<List<Account>>(emptyList()) }
    var filter by remember { mutableStateOf("all") }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                repository.ensureCatalogLoaded()
                stocks = repository.api.stocks(book.id)
                accounts = runCatching { repository.api.accounts(book.id) }.getOrDefault(emptyList())
            } catch (e: Exception) {
                error = e.message ?: "Failed to load stock"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(book.id) { load() }

    val filtered = remember(stocks, products, filter, query) {
        val q = query.trim().lowercase()
        stocks.filter { s ->
            when (filter) {
                "low" -> s.isLowStock
                "out" -> s.isOutOfStock
                "live" -> s.publish
                else -> true
            }
        }.filter { s ->
            if (q.isEmpty()) true
            else {
                val pName = products.firstOrNull { it.id == s.productId }?.name.orEmpty()
                pName.lowercase().contains(q)
            }
        }
    }

    if (showAddDialog) {
        AddStockDialog(
            products = products,
            accounts = accounts,
            onSave = { input ->
                scope.launch {
                    runCatching { repository.api.createStock(book.id, input) }
                        .onSuccess {
                            showAddDialog = false
                            load()
                        }
                        .onFailure { error = it.message }
                }
            },
            onDismiss = { showAddDialog = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Stock") },
                actions = {
                    ActiveBookChip(book = book, onClick = onOpenBooks)
                    IconButton(onClick = { load() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "Add stock item")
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
                placeholder = { Text("Search product…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    listOf("all" to "All", "low" to "Low stock", "out" to "Out of stock", "live" to "On 0op.in")
                ) { (key, label) ->
                    FilterChip(selected = filter == key, onClick = { filter = key }, label = { Text(label) })
                }
            }
            error?.let {
                Spacer(Modifier.height(8.dp))
                ErrorBanner(it, onDismiss = { error = null })
            }
            Spacer(Modifier.height(10.dp))

            if (loading && stocks.isEmpty()) {
                LoadingBox()
            } else if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.Inventory2,
                    title = "No stock items",
                    message = "Add products from the catalog to track quantities.",
                    actionLabel = "Add stock",
                    onAction = { showAddDialog = true }
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filtered, key = { it.id }) { item ->
                        val prod = products.firstOrNull { it.id == item.productId }
                        val unitName = units.firstOrNull { it.id == (item.unitId ?: prod?.unitId) }?.name ?: "Pcs"
                        val stockState = when {
                            item.isOutOfStock -> "out_of_stock"
                            item.isLowStock -> "low"
                            else -> "in_stock"
                        }
                        ElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenStock(item.id) },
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
                                        text = prod?.name ?: "Product #${item.productId}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    val meta = listOfNotNull(
                                        "Alert ≤ ${Formatters.trimZeros(item.lowStock)}",
                                        item.publicPrice?.let { "MRP ${Formatters.formatInr(it, false)}" },
                                        if (item.publish) "0op.in Live" else null
                                    ).joinToString(" • ")
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${Formatters.trimZeros(item.onHand)} $unitName",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    StatusBadge(stockState)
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
private fun AddStockDialog(
    products: List<Product>,
    accounts: List<Account>,
    onSave: (CreateStockInput) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedProduct by remember { mutableStateOf<Product?>(null) }
    var selectedAccount by remember { mutableStateOf(accounts.firstOrNull { it.name.contains("stock", true) } ?: accounts.firstOrNull()) }
    var openingQty by remember { mutableStateOf("0") }
    var lowStock by remember { mutableStateOf("3") }
    var unitCost by remember { mutableStateOf("") }
    var showProductPicker by remember { mutableStateOf(false) }
    var showAccountPicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    if (showProductPicker) {
        SearchablePickerDialog(
            title = "Select product",
            options = products.map { PickerOption(it, it.name, it.shortDescription) },
            onSelect = { selectedProduct = it },
            onDismiss = { showProductPicker = false }
        )
    }
    if (showAccountPicker) {
        SearchablePickerDialog(
            title = "Select stock account",
            options = accounts.map { PickerOption(it, it.name) },
            onSelect = { selectedAccount = it },
            onDismiss = { showAccountPicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add stock item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                error?.let { ErrorBanner(it, onDismiss = { error = null }) }
                OutlinedTextField(
                    value = selectedProduct?.name ?: "",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Catalog product *") },
                    trailingIcon = {
                        IconButton(onClick = { showProductPicker = true }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Pick")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().clickable { showProductPicker = true }
                )
                OutlinedTextField(
                    value = selectedAccount?.name ?: "",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Ledger account *") },
                    trailingIcon = {
                        IconButton(onClick = { showAccountPicker = true }) {
                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Pick")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().clickable { showAccountPicker = true }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = openingQty,
                        onValueChange = { openingQty = it },
                        label = { Text("Opening qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lowStock,
                        onValueChange = { lowStock = it },
                        label = { Text("Low alert") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = unitCost,
                    onValueChange = { unitCost = it },
                    label = { Text("Unit cost ₹ (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val p = selectedProduct
                val a = selectedAccount
                if (p == null) { error = "Select a product"; return@Button }
                if (a == null) { error = "Select an account"; return@Button }
                onSave(
                    CreateStockInput(
                        productId = p.id,
                        accountId = a.id,
                        unitId = p.unitId.takeIf { it > 0 },
                        lowStock = lowStock.toDoubleOrNull() ?: 3.0,
                        openingQty = openingQty.toDoubleOrNull() ?: 0.0,
                        unitCost = unitCost.toDoubleOrNull(),
                        paidBy = "opening"
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockDetailScreen(
    repository: IntaxRepository,
    book: Book,
    stockId: Int,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val products by repository.products.collectAsState()
    var ledger by remember { mutableStateOf<StockLedgerResponse?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }

    var moveKind by remember { mutableStateOf("purchase") }
    var moveQty by remember { mutableStateOf("") }
    var moveCost by remember { mutableStateOf("") }
    var moveNote by remember { mutableStateOf("") }

    var lowStockText by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var publish by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                val res = repository.api.stockLedger(book.id, stockId)
                ledger = res
                lowStockText = Formatters.trimZeros(res.stock.lowStock)
                priceText = res.stock.publicPrice?.let { Formatters.trimZeros(it) } ?: ""
                publish = res.stock.publish
            } catch (e: Exception) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(book.id, stockId) { load() }

    val stock = ledger?.stock
    val prodName = stock?.let { s -> products.firstOrNull { it.id == s.productId }?.name } ?: "Stock Item"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(prodName) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (loading && ledger == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding)) { LoadingBox() }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            error?.let { item { ErrorBanner(it, onDismiss = { error = null }) } }
            info?.let { item { InfoBanner(it) } }

            stock?.let { s ->
                item {
                    StatCard(
                        label = "On Hand",
                        value = Formatters.trimZeros(s.onHand),
                        subtitle = "Low stock alert at ${Formatters.trimZeros(s.lowStock)}"
                    )
                }
            }

            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Record stock movement", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("purchase", "opening", "return", "adjustment")) { k ->
                                FilterChip(
                                    selected = moveKind == k,
                                    onClick = { moveKind = k },
                                    label = { Text(k.replaceFirstChar { it.uppercase() }) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = moveQty,
                                onValueChange = { moveQty = it },
                                label = { Text("Qty") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = moveCost,
                                onValueChange = { moveCost = it },
                                label = { Text("Unit cost ₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = moveNote,
                            onValueChange = { moveNote = it },
                            label = { Text("Note (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val qty = moveQty.toDoubleOrNull()
                                if (qty == null || qty == 0.0) {
                                    error = "Enter a valid quantity"
                                    return@Button
                                }
                                scope.launch {
                                    runCatching {
                                        repository.api.recordStockMovement(
                                            book.id,
                                            stockId,
                                            RecordMovementInput(
                                                kind = moveKind,
                                                qty = qty,
                                                unitCost = moveCost.toDoubleOrNull(),
                                                paidBy = if (moveKind == "purchase") "cash" else null,
                                                note = moveNote.ifBlank { null }
                                            )
                                        )
                                    }.onSuccess {
                                        moveQty = ""
                                        moveCost = ""
                                        moveNote = ""
                                        info = "Stock updated"
                                        load()
                                    }.onFailure { error = it.message }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Record movement") }
                    }
                }
            }

            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Settings & 0op.in listing", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = lowStockText,
                                onValueChange = { lowStockText = it },
                                label = { Text("Low-stock alert") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = priceText,
                                onValueChange = { priceText = it },
                                label = { Text("Public price ₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Publish on 0op.in")
                            Switch(checked = publish, onCheckedChange = { publish = it })
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        repository.api.updateStockSettings(
                                            book.id,
                                            stockId,
                                            StockSettingsInput(
                                                lowStock = lowStockText.toDoubleOrNull(),
                                                publish = publish,
                                                publicPrice = priceText.toDoubleOrNull()
                                            )
                                        )
                                    }.onSuccess {
                                        info = "Settings saved"
                                        load()
                                    }.onFailure { error = it.message }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save settings") }
                    }
                }
            }

            item { SectionHeader("Ledger history") }
            items(ledger?.movements.orEmpty(), key = { it.id }) { m ->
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
                            Text(m.kind.replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.Medium)
                            val sub = listOfNotNull(
                                Formatters.shortDate(m.createdAt),
                                m.unitCost?.let { Formatters.formatInr(it) },
                                m.note
                            ).joinToString(" • ")
                            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val pos = m.qty >= 0
                        Text(
                            text = (if (pos) "+" else "") + Formatters.trimZeros(m.qty),
                            fontWeight = FontWeight.Bold,
                            color = if (pos) Emerald600 else Red600
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
