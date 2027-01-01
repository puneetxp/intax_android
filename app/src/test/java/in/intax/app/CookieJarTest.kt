package `in`.intax.app

import `in`.intax.app.data.network.PersistentCookieJar
import `in`.intax.app.data.prefs.CookieStorage
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemoryCookieStorage : CookieStorage {
    var data: String = ""
    override fun getRawCookies(): String = data
    override fun saveRawCookies(serialized: String) {
        data = serialized
    }
    override fun clearCookies() {
        data = ""
    }
}

class CookieJarTest {

    @Test
    fun persistsAndRestoresHostOnlySessionCookie() {
        val storage = InMemoryCookieStorage()
        val url = "https://intax.in/api/login".toHttpUrl()
        val expires = System.currentTimeMillis() + 3600_000L

        val jar1 = PersistentCookieJar(storage)
        val phpSessId = Cookie.Builder()
            .name("PHPSESSID")
            .value("abc-123-uuid")
            .path("/")
            .hostOnlyDomain("intax.in")
            .httpOnly()
            .expiresAt(expires)
            .build()
        jar1.saveFromResponse(url, listOf(phpSessId))

        // Simulate cold app restart
        val jar2 = PersistentCookieJar(storage)
        val loadedForExact = jar2.loadForRequest("https://intax.in/api/islogin/book".toHttpUrl())
        assertEquals(1, loadedForExact.size)
        assertEquals("abc-123-uuid", loadedForExact[0].value)
        assertTrue(loadedForExact[0].hostOnly)

        // hostOnly cookie must not leak to subdomain
        val loadedForSub = jar2.loadForRequest("https://sub.intax.in/api/login".toHttpUrl())
        assertTrue(loadedForSub.isEmpty())
    }

    @Test
    fun persistsDomainCookieAcrossSubdomains() {
        val storage = InMemoryCookieStorage()
        val url = "https://intax.in/api/login".toHttpUrl()
        val expires = System.currentTimeMillis() + 3600_000L

        val jar1 = PersistentCookieJar(storage)
        val domainCookie = Cookie.Builder()
            .name("PHPSESSID")
            .value("domain-456")
            .path("/")
            .domain("intax.in")
            .expiresAt(expires)
            .build()
        jar1.saveFromResponse(url, listOf(domainCookie))

        val jar2 = PersistentCookieJar(storage)
        assertEquals(1, jar2.loadForRequest("https://www.intax.in/api/islogin/book".toHttpUrl()).size)
        assertEquals(1, jar2.loadForRequest("https://intax.in/api/islogin/book".toHttpUrl()).size)

        jar2.clear()
        assertTrue(jar2.loadForRequest(url).isEmpty())
        assertTrue(storage.data.isEmpty())
    }
}
