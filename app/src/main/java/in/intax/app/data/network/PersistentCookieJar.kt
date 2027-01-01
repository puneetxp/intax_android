package `in`.intax.app.data.network

import `in`.intax.app.data.prefs.CookieStorage
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * Persistent RFC-6265 CookieJar backed by [CookieStorage] so INTAX's PHPSESSID
 * cookie survives app restarts and matches hostOnly / domain cookies reliably.
 */
class PersistentCookieJar(private val storage: CookieStorage) : CookieJar {

    private val cookies = mutableListOf<Cookie>()

    init {
        loadFromStorage()
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val now = System.currentTimeMillis()
        synchronized(this.cookies) {
            for (cookie in cookies) {
                this.cookies.removeAll {
                    it.name == cookie.name &&
                        it.domain.equals(cookie.domain, ignoreCase = true) &&
                        it.path == cookie.path
                }
                val expired = cookie.persistent && cookie.expiresAt <= now
                if (!expired && cookie.value.isNotEmpty()) {
                    this.cookies.add(cookie)
                }
            }
            persistToStorageLocked()
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        synchronized(cookies) {
            var removed = false
            val iterator = cookies.iterator()
            while (iterator.hasNext()) {
                val c = iterator.next()
                if (c.persistent && c.expiresAt <= now) {
                    iterator.remove()
                    removed = true
                }
            }
            if (removed) persistToStorageLocked()
            return cookies.filter { it.matches(url) }
        }
    }

    fun clear() {
        synchronized(cookies) {
            cookies.clear()
            storage.clearCookies()
        }
    }

    private fun persistToStorageLocked() {
        val sb = StringBuilder()
        for (cookie in cookies) {
            if (sb.isNotEmpty()) sb.append('\n')
            sb.append(cookie.name)
                .append('\t').append(cookie.value)
                .append('\t').append(cookie.path)
                .append('\t').append(cookie.domain)
                .append('\t').append(if (cookie.secure) "1" else "0")
                .append('\t').append(if (cookie.httpOnly) "1" else "0")
                .append('\t').append(if (cookie.hostOnly) "1" else "0")
                .append('\t').append(cookie.expiresAt)
        }
        storage.saveRawCookies(sb.toString())
    }

    private fun loadFromStorage() {
        val raw = storage.getRawCookies()
        if (raw.isBlank()) return
        val now = System.currentTimeMillis()
        synchronized(cookies) {
            for (line in raw.lineSequence()) {
                val parts = line.split('\t')
                val parsed = when (parts.size) {
                    8 -> {
                        val name = parts[0]
                        val value = parts[1]
                        val path = parts[2]
                        val domain = parts[3]
                        val secure = parts[4] == "1"
                        val httpOnly = parts[5] == "1"
                        val hostOnly = parts[6] == "1"
                        val expiresAt = parts[7].toLongOrNull() ?: continue
                        if (expiresAt <= now) continue
                        buildCookie(name, value, path, domain, secure, httpOnly, hostOnly, expiresAt)
                    }
                    else -> continue
                } ?: continue
                cookies.add(parsed)
            }
        }
    }

    private fun buildCookie(
        name: String,
        value: String,
        path: String,
        domain: String,
        secure: Boolean,
        httpOnly: Boolean,
        hostOnly: Boolean,
        expiresAt: Long
    ): Cookie? {
        return try {
            val builder = Cookie.Builder()
                .name(name)
                .value(value)
                .path(path)
                .expiresAt(expiresAt)
            if (hostOnly) builder.hostOnlyDomain(domain) else builder.domain(domain)
            if (secure) builder.secure()
            if (httpOnly) builder.httpOnly()
            builder.build()
        } catch (_: Exception) {
            null
        }
    }
}
