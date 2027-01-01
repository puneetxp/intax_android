package `in`.intax.app.data.network

import `in`.intax.app.data.prefs.AppPreferences
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap

/**
 * Simple persistent CookieJar backed by SharedPreferences so INTAX's PHPSESSID
 * session cookie survives app restarts.
 */
class PersistentCookieJar(private val prefs: AppPreferences) : CookieJar {

    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

    init {
        loadFromPrefs()
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val host = url.host
        val existing = store.getOrPut(host) { mutableListOf() }
        synchronized(existing) {
            for (cookie in cookies) {
                existing.removeAll { it.name == cookie.name && it.path == cookie.path }
                if (cookie.expiresAt > System.currentTimeMillis() || !cookie.persistent) {
                    if (cookie.value.isNotEmpty()) {
                        existing.add(cookie)
                    }
                }
            }
        }
        persistToPrefs()
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val host = url.host
        val list = store[host] ?: return emptyList()
        val valid = mutableListOf<Cookie>()
        synchronized(list) {
            val iterator = list.iterator()
            while (iterator.hasNext()) {
                val cookie = iterator.next()
                if (cookie.persistent && cookie.expiresAt <= now) {
                    iterator.remove()
                } else if (cookie.matches(url)) {
                    valid.add(cookie)
                }
            }
        }
        return valid
    }

    fun clear() {
        store.clear()
        prefs.clearCookies()
    }

    private fun persistToPrefs() {
        val sb = StringBuilder()
        store.forEach { (host, cookies) ->
            synchronized(cookies) {
                for (cookie in cookies) {
                    if (sb.isNotEmpty()) sb.append('\n')
                    sb.append(host)
                        .append('\t').append(cookie.name)
                        .append('\t').append(cookie.value)
                        .append('\t').append(cookie.path)
                        .append('\t').append(cookie.domain)
                        .append('\t').append(if (cookie.secure) "1" else "0")
                        .append('\t').append(if (cookie.httpOnly) "1" else "0")
                        .append('\t').append(cookie.expiresAt)
                }
            }
        }
        prefs.saveRawCookies(sb.toString())
    }

    private fun loadFromPrefs() {
        val raw = prefs.getRawCookies()
        if (raw.isBlank()) return
        val now = System.currentTimeMillis()
        for (line in raw.lineSequence()) {
            val parts = line.split('\t')
            if (parts.size < 8) continue
            val host = parts[0]
            val name = parts[1]
            val value = parts[2]
            val path = parts[3]
            val domain = parts[4]
            val secure = parts[5] == "1"
            val httpOnly = parts[6] == "1"
            val expiresAt = parts[7].toLongOrNull() ?: continue
            if (expiresAt <= now) continue
            val builder = Cookie.Builder()
                .name(name)
                .value(value)
                .path(path)
                .domain(domain)
                .expiresAt(expiresAt)
            if (secure) builder.secure()
            if (httpOnly) builder.httpOnly()
            val cookie = try {
                builder.build()
            } catch (_: Exception) {
                null
            } ?: continue
            store.getOrPut(host) { mutableListOf() }.add(cookie)
        }
    }
}
