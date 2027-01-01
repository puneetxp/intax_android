package `in`.intax.app.core

import `in`.intax.app.data.model.JournalLineInput
import kotlin.math.abs

object Validators {

    private val emailRegex = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
    private val gstinRegex = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$")
    private val slugRegex = Regex("^[a-z0-9][a-z0-9-]{1,62}[a-z0-9]$")

    /** Same rule as backend & solidjs/src/shared/password.ts: 6–128 chars (supports Hindi/Unicode). */
    fun validatePassword(password: String): String? {
        val length = password.length
        return when {
            length < 6 -> "Password must be at least 6 characters"
            length > 128 -> "Password must be at most 128 characters"
            else -> null
        }
    }

    fun validateEmail(email: String): String? {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> "Email is required"
            !emailRegex.matches(trimmed) -> "Enter a valid email address"
            else -> null
        }
    }

    /** Optional GSTIN; when provided, validates standard 15-character Indian GSTIN format. */
    fun validateGstin(gstin: String): String? {
        val trimmed = gstin.trim().uppercase()
        if (trimmed.isEmpty()) return null
        return if (gstinRegex.matches(trimmed)) null else "Enter a valid 15-character GSTIN"
    }

    fun validateSlug(slug: String): String? {
        val trimmed = slug.trim().lowercase()
        if (trimmed.isEmpty()) return null
        return if (slugRegex.matches(trimmed)) null else "Use lowercase letters, numbers, and hyphens (3–64 chars)"
    }

    /** Validates a double-entry journal: ≥2 lines, positive total, and debits == credits. */
    fun validateBalancedJournal(lines: List<JournalLineInput>): String? {
        val activeLines = lines.filter { abs(it.amount) > 0.0001 }
        if (activeLines.size < 2) {
            return "At least one debit and one credit line are required"
        }
        if (activeLines.any { it.accountId <= 0 }) {
            return "Choose an account for every line"
        }
        val sum = Formatters.round2(activeLines.sumOf { it.amount })
        val total = Formatters.round2(activeLines.sumOf { abs(it.amount) } / 2.0)
        if (total <= 0.0) {
            return "Enter amounts greater than zero"
        }
        if (abs(sum) >= 0.01) {
            val diff = Formatters.formatInr(abs(sum))
            val side = if (sum > 0) "debit" else "credit"
            return "Entry is off by $diff ($side heavy)"
        }
        return null
    }
}
