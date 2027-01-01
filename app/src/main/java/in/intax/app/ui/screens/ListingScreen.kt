package `in`.intax.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.intax.app.core.Validators
import `in`.intax.app.data.model.Book
import `in`.intax.app.data.model.Listing
import `in`.intax.app.data.model.ListingInput
import `in`.intax.app.data.model.StorefrontInput
import `in`.intax.app.data.repository.IntaxRepository
import `in`.intax.app.ui.components.ErrorBanner
import `in`.intax.app.ui.components.InfoBanner
import `in`.intax.app.ui.components.LoadingBox
import kotlinx.coroutines.launch

private val ACCENTS = listOf("ink", "orange", "red", "green", "teal", "blue", "violet", "pink")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListingScreen(
    repository: IntaxRepository,
    book: Book,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var listing by remember { mutableStateOf<Listing?>(null) }
    var publicListing by remember { mutableStateOf(false) }
    var publicName by remember { mutableStateOf("") }
    var publicSlug by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var publicChat by remember { mutableStateOf(false) }
    var whatsapp by remember { mutableStateOf("") }
    var about by remember { mutableStateOf("") }
    var accent by remember { mutableStateOf("red") }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(book.id) {
        loading = true
        runCatching { repository.api.listing(book.id) }
            .onSuccess { l ->
                listing = l
                publicListing = l.publicListing
                publicName = l.publicName.ifBlank { l.name }
                publicSlug = l.publicSlug
                area = l.area
                city = l.city
                publicChat = l.publicChat
                whatsapp = l.whatsapp
                about = l.storefront.about.orEmpty()
                accent = l.storefront.accent ?: "red"
            }
            .onFailure { error = it.message }
        loading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sell on 0op.in") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (loading && listing == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding)) { LoadingBox() }
            return@Scaffold
        }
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

            listing?.shortUrl?.let { url ->
                ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Your shop link", style = MaterialTheme.typography.labelMedium)
                            Text(url, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            Text(
                                "${listing?.publishedItems ?: 0} published items",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, url)
                            }
                            context.startActivity(Intent.createChooser(share, "Share shop link"))
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share link")
                        }
                    }
                }
            }

            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show shop on 0op.in", fontWeight = FontWeight.SemiBold)
                        Switch(checked = publicListing, onCheckedChange = { publicListing = it })
                    }
                    OutlinedTextField(value = publicName, onValueChange = { publicName = it }, label = { Text("Public shop name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = publicSlug, onValueChange = { publicSlug = it.lowercase() }, label = { Text("Web address (slug)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("Area") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City *") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("WhatsApp chat button")
                        Switch(checked = publicChat, onCheckedChange = { publicChat = it })
                    }
                    if (publicChat) {
                        OutlinedTextField(value = whatsapp, onValueChange = { whatsapp = it }, label = { Text("WhatsApp number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(value = about, onValueChange = { about = it }, label = { Text("About your shop") }, modifier = Modifier.fillMaxWidth())
                    Text("Brand accent", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ACCENTS) { a ->
                            FilterChip(selected = accent == a, onClick = { accent = a }, label = { Text(a.replaceFirstChar { it.uppercase() }) })
                        }
                    }
                    Button(
                        enabled = !saving,
                        onClick = {
                            val slugErr = Validators.validateSlug(publicSlug)
                            if (slugErr != null) { error = slugErr; return@Button }
                            if (publicListing && city.isBlank()) { error = "City is required to go live on 0op.in"; return@Button }
                            saving = true
                            error = null
                            info = null
                            scope.launch {
                                runCatching {
                                    repository.api.saveListing(
                                        book.id,
                                        ListingInput(
                                            publicListing = publicListing,
                                            publicName = publicName.trim(),
                                            publicSlug = publicSlug.trim(),
                                            area = area.trim(),
                                            city = city.trim(),
                                            publicChat = publicChat,
                                            whatsapp = whatsapp.trim(),
                                            storefront = StorefrontInput(about = about.trim(), accent = accent)
                                        )
                                    )
                                }.onSuccess {
                                    listing = it
                                    info = "Storefront saved"
                                }.onFailure { error = it.message }
                                saving = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (saving) "Saving…" else "Save storefront")
                    }
                }
            }
        }
    }
}
