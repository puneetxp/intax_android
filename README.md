# INTAX Android

Native Kotlin + Jetpack Compose Android app for **INTAX** (GST billing, daily quick entries, stock ledger, customers, enquiries/leads, double-entry accounts/journals, and 0op.in storefront settings).

Connects directly to INTAX's existing Deno API (`https://intax.in/api/...`, or a local dev server such as `http://10.0.2.2:8000` on the Android Emulator).

## Features

- **Auth & Sessions**: Sign in / Register with persistent `PHPSESSID` cookies, Unicode password support (6–128 chars), configurable server URL.
- **Multi-Book & Business Type Onboarding**: Switch/create books and pick your business type on first run.
- **Quick Entry** *(default tab)*: Business-type metric cards, period filters (`Today`, `7d`, `30d`, `90d`), one-tap entry buttons supporting stock/service/asset/consumable pickers, customer/supplier, payment mode, and person-name suggestions.
- **Dashboard**: Collected/pending/overdue totals, customer & low-stock counts, quick New Bill shortcut, recent invoices.
- **GST Invoices**: Search & status filter (`draft`, `sent`, `paid`, `overdue`, `cancelled`), create/edit with stock picker & live CGST/SGST calculation, mark paid/sent, **A4 GST Tax Invoice PDF generation**, share via `FileProvider`, native `PrintManager` printing, WhatsApp share, and server email.
- **Stock Ledger**: Search & filters (`All`, `Low stock`, `Out of stock`, `On 0op.in`), add stock items, record opening/purchase/return/adjustment movements, configure low-stock threshold and 0op.in publish/price.
- **Customers & Suppliers**: Search, create/edit/delete with GSTIN validation, one-tap Call & WhatsApp.
- **Enquiries (Leads)**: Status filter chips, inline status updates, manual enquiry entry, 0op.in enquiry list item parsing, one-tap Call & WhatsApp.
- **Accounts & Journals**: Account balances, per-account Dr/Cr ledger history, and balanced double-entry journal voucher posting.
- **Sell on 0op.in**: Public listing toggle, shop name/slug, area/city, WhatsApp chat toggle, accent color, and shareable short link.
- **Profile & Settings**: Update display name, change password, switch server URL, sign out.

## Build & Test

Requires JDK 17+ (or Android Studio JBR) and Android SDK 36.

```powershell
.\gradlew :app:testDebugUnitTest
.\gradlew :app:assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.
