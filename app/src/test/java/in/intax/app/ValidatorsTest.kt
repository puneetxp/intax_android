package `in`.intax.app

import `in`.intax.app.core.Validators
import `in`.intax.app.data.model.JournalLineInput
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidatorsTest {

    @Test
    fun validatePassword_supportsUnicodeAndLengthBounds() {
        assertNotNull(Validators.validatePassword("12345"))
        assertNull(Validators.validatePassword("123456"))
        assertNull(Validators.validatePassword("मेरापासवर्ड123"))
        assertNotNull(Validators.validatePassword("a".repeat(129)))
    }

    @Test
    fun validateEmail_checksFormat() {
        assertNotNull(Validators.validateEmail(""))
        assertNotNull(Validators.validateEmail("not-an-email"))
        assertNull(Validators.validateEmail("shop@intax.in"))
    }

    @Test
    fun validateGstin_optionalAndStrictWhenProvided() {
        assertNull(Validators.validateGstin(""))
        assertNull(Validators.validateGstin("07AAPFU0939F1ZV"))
        assertNotNull(Validators.validateGstin("INVALID123"))
    }

    @Test
    fun validateBalancedJournal_enforcesDoubleEntryBalance() {
        assertNotNull(Validators.validateBalancedJournal(listOf(JournalLineInput(1, 500.0))))
        assertNotNull(
            Validators.validateBalancedJournal(
                listOf(JournalLineInput(1, 500.0), JournalLineInput(2, -450.0))
            )
        )
        assertNull(
            Validators.validateBalancedJournal(
                listOf(JournalLineInput(1, 500.0), JournalLineInput(2, -500.0))
            )
        )
    }
}
