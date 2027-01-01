package `in`.intax.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import `in`.intax.app.core.Validators
import `in`.intax.app.data.model.Book
import `in`.intax.app.data.model.LoginUser
import `in`.intax.app.data.repository.IntaxRepository
import `in`.intax.app.ui.components.ErrorBanner
import `in`.intax.app.ui.components.InfoBanner
import `in`.intax.app.ui.components.SectionHeader
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    user: LoginUser,
    book: Book,
    onOpenCustomers: () -> Unit,
    onOpenLeads: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenJournals: () -> Unit,
    onOpenListing: () -> Unit,
    onOpenBooks: () -> Unit,
    onOpenProfile: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("More") })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenProfile() },
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.name.ifBlank { "Account" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                    }
                }
            }

            item { SectionHeader("Workspace") }
            item { MoreRow(Icons.Rounded.People, "Customers & Suppliers", "Contacts, GSTIN & call/WhatsApp", onOpenCustomers) }
            item { MoreRow(Icons.Rounded.Forum, "Enquiries (Leads)", "0op.in chats & walk-in leads", onOpenLeads) }
            item { MoreRow(Icons.Rounded.AccountBalance, "Accounts & Ledgers", "Balances, debit & credit history", onOpenAccounts) }
            item { MoreRow(Icons.AutoMirrored.Rounded.MenuBook, "Journal Entries", "Balanced double-entry vouchers", onOpenJournals) }

            item { SectionHeader("Store & Settings") }
            item { MoreRow(Icons.Rounded.Storefront, "Sell on 0op.in", "Shop page, WhatsApp button & link", onOpenListing) }
            item { MoreRow(Icons.Rounded.Store, "Books (${book.name})", "Switch or create business books", onOpenBooks) }
            item { MoreRow(Icons.Rounded.Settings, "Profile & Server", "Name, password, server URL, sign out", onOpenProfile) }
        }
    }
}

@Composable
private fun MoreRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    repository: IntaxRepository,
    user: LoginUser,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(user.name) }
    var newPassword by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var showServerDialog by remember { mutableStateOf(false) }
    var serverUrl by remember { mutableStateOf(repository.api.baseUrl()) }

    if (showServerDialog) {
        ServerUrlDialog(
            currentUrl = serverUrl,
            onTestConnection = { url -> repository.api.testConnection(url) },
            onSave = { url ->
                repository.api.setBaseUrl(url)
                serverUrl = repository.api.baseUrl()
                showServerDialog = false
                scope.launch { repository.logout() }
            },
            onDismiss = { showServerDialog = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profile & Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            error?.let { ErrorBanner(it, onDismiss = { error = null }) }
            info?.let { InfoBanner(it) }

            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(user.email, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    if (user.roles.isNotEmpty()) {
                        Text("Roles: ${user.roles.joinToString()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = { Text("New password (optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = !saving,
                        onClick = {
                            if (newPassword.isNotEmpty()) {
                                val err = Validators.validatePassword(newPassword)
                                if (err != null) { error = err; return@Button }
                            }
                            saving = true
                            error = null
                            info = null
                            scope.launch {
                                runCatching { repository.updateProfile(name, newPassword) }
                                    .onSuccess {
                                        newPassword = ""
                                        info = "Profile updated"
                                    }
                                    .onFailure { error = it.message }
                                saving = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (saving) "Saving…" else "Save changes") }
                }
            }

            ElevatedCard(
                modifier = Modifier.fillMaxWidth().clickable { showServerDialog = true },
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Server address", fontWeight = FontWeight.SemiBold)
                        Text(serverUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Change", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
            }

            OutlinedButton(
                onClick = { scope.launch { repository.logout() } },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign out")
            }
        }
    }
}
