package `in`.intax.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector

enum class MainTab(val label: String, val icon: ImageVector) {
    QUICK("Quick", Icons.Rounded.Bolt),
    HOME("Home", Icons.Rounded.Dashboard),
    BILLS("Bills", Icons.AutoMirrored.Rounded.ReceiptLong),
    STOCK("Stock", Icons.Rounded.Inventory2),
    MORE("More", Icons.Rounded.GridView)
}

sealed interface Screen {
    data class TabRoot(val tab: MainTab) : Screen
    data class InvoiceDetail(val invoiceId: Int) : Screen
    data class InvoiceEditor(val invoiceId: Int? = null) : Screen
    data class StockDetail(val stockId: Int) : Screen
    data object Customers : Screen
    data object Leads : Screen
    data object Accounts : Screen
    data class AccountLedger(val accountId: Int, val accountName: String) : Screen
    data object Journals : Screen
    data object NewJournal : Screen
    data object Listing : Screen
    data object Books : Screen
    data object Profile : Screen
}
