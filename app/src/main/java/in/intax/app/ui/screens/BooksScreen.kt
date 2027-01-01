package `in`.intax.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.intax.app.data.model.Book
import `in`.intax.app.data.model.BusinessType
import `in`.intax.app.data.model.UpdateBookRequest
import `in`.intax.app.data.repository.IntaxRepository
import `in`.intax.app.ui.components.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BooksScreen(
    repository: IntaxRepository,
    books: List<Book>,
    activeBook: Book?,
    initialError: String? = null,
    showBack: Boolean = true,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val businessTypes by repository.businessTypes.collectAsState()
    var error by remember(initialError) { mutableStateOf(initialError) }
    var showCreate by remember { mutableStateOf(false) }
    var editingBook by remember { mutableStateOf<Book?>(null) }
    var refreshing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        repository.ensureBusinessTypesLoaded()
    }

    if (showCreate) {
        BookFormDialog(
            title = "New business book",
            initialBook = null,
            businessTypes = businessTypes,
            onSave = { name, typeSlug, address, phone, pincode ->
                scope.launch {
                    try {
                        repository.createBook(name, typeSlug, address, phone, pincode)
                        showCreate = false
                    } catch (e: Exception) {
                        error = e.message
                    }
                }
            },
            onDismiss = { showCreate = false }
        )
    }

    editingBook?.let { target ->
        BookFormDialog(
            title = "Edit book",
            initialBook = target,
            businessTypes = businessTypes,
            onSave = { name, typeSlug, address, phone, pincode ->
                scope.launch {
                    try {
                        repository.updateBook(
                            target.id,
                            UpdateBookRequest(
                                name = name,
                                businessType = typeSlug.takeIf { it.isNotBlank() && it != target.businessType },
                                address = address.ifBlank { null },
                                phone = phone.ifBlank { null },
                                pincode = pincode.ifBlank { null }
                            )
                        )
                        editingBook = null
                    } catch (e: Exception) {
                        error = e.message
                    }
                }
            },
            onDismiss = { editingBook = null }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Books") },
                navigationIcon = {
                    if (showBack) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            refreshing = true
                            error = null
                            runCatching { repository.refreshBooks() }.onFailure { error = it.message }
                            refreshing = false
                        }
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                    }
                    if (!showBack) {
                        IconButton(onClick = { scope.launch { repository.logout() } }) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreate = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "New book")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            if (refreshing) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            error?.let {
                Spacer(Modifier.height(8.dp))
                ErrorBanner(it, onDismiss = { error = null })
            }
            Spacer(Modifier.height(10.dp))
            if (books.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.Store,
                    title = "No books yet",
                    message = "Create your first business book to start billing.",
                    actionLabel = "Create book",
                    onAction = { showCreate = true }
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(books, key = { it.id }) { book ->
                        val isActive = book.id == activeBook?.id
                        val typeName = businessTypes.firstOrNull { it.slug == book.businessType }?.name
                            ?: book.businessType.ifBlank { "Business type not set" }
                        ElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    repository.selectBook(book.id)
                                    onBack()
                                },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.Store,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = book.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = typeName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!book.gstin.isNullOrBlank()) {
                                        Text(
                                            text = "GSTIN: ${book.gstin}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { editingBook = book }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit")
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
private fun BookFormDialog(
    title: String,
    initialBook: Book?,
    businessTypes: List<BusinessType>,
    onSave: (name: String, typeSlug: String, address: String, phone: String, pincode: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialBook?.name ?: "") }
    var typeSlug by remember { mutableStateOf(initialBook?.businessType ?: businessTypes.firstOrNull()?.slug ?: "") }
    var address by remember { mutableStateOf(initialBook?.address ?: "") }
    var phone by remember { mutableStateOf(initialBook?.phone ?: "") }
    var pincode by remember { mutableStateOf(initialBook?.pincode ?: "") }
    var showTypePicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    if (showTypePicker) {
        SearchablePickerDialog(
            title = "Select business type",
            options = businessTypes.map {
                PickerOption(value = it.slug, title = it.name, subtitle = it.group ?: it.description)
            },
            onSelect = { typeSlug = it },
            onDismiss = { showTypePicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                error?.let { ErrorBanner(it, onDismiss = { error = null }) }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Book / Shop name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = businessTypes.firstOrNull { it.slug == typeSlug }?.name ?: typeSlug,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Business type") },
                    trailingIcon = {
                        IconButton(onClick = { showTypePicker = true }) {
                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Pick type")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTypePicker = true }
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pincode,
                    onValueChange = { pincode = it },
                    label = { Text("Pincode (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) {
                    error = "Book name is required"
                    return@Button
                }
                if (typeSlug.isBlank()) {
                    error = "Choose a business type"
                    return@Button
                }
                onSave(name.trim(), typeSlug, address.trim(), phone.trim(), pincode.trim())
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun BusinessTypeOnboardingScreen(
    repository: IntaxRepository,
    book: Book
) {
    val scope = rememberCoroutineScope()
    val businessTypes by repository.businessTypes.collectAsState()
    var query by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        repository.ensureBusinessTypesLoaded()
    }

    val filtered = remember(query, businessTypes) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) businessTypes
        else businessTypes.filter {
            it.name.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                (it.group?.lowercase()?.contains(q) == true)
        }
    }

    Surface(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Text(
                text = "Set up ${book.name}",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Choose your business type so INTAX creates the right accounts and quick-entry buttons.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search shop, salon, cafe, clinic…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            error?.let {
                Spacer(Modifier.height(10.dp))
                ErrorBanner(it, onDismiss = { error = null })
            }
            Spacer(Modifier.height(12.dp))
            if (businessTypes.isEmpty()) {
                LoadingBox()
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { it.slug }) { bt ->
                        ElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !saving) {
                                    saving = true
                                    error = null
                                    scope.launch {
                                        try {
                                            repository.updateBook(
                                                book.id,
                                                UpdateBookRequest(businessType = bt.slug)
                                            )
                                        } catch (e: Exception) {
                                            error = e.message ?: "Failed to save business type"
                                        } finally {
                                            saving = false
                                        }
                                    }
                                },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = bt.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!bt.group.isNullOrBlank()) {
                                        StatusBadge(bt.group)
                                    }
                                }
                                if (bt.description.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = bt.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
