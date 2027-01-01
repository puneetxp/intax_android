package `in`.intax.app.data.prefs

import android.content.Context
import `in`.intax.app.BuildConfig
import `in`.intax.app.core.Formatters

interface CookieStorage {
    fun getRawCookies(): String
    fun saveRawCookies(serialized: String)
    fun clearCookies()
}

class AppPreferences(context: Context) : CookieStorage {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var baseUrl: String
        get() = Formatters.normaliseBaseUrl(
            prefs.getString(KEY_BASE_URL, BuildConfig.DEFAULT_BASE_URL)
                ?: BuildConfig.DEFAULT_BASE_URL
        )
        set(value) {
            prefs.edit().putString(KEY_BASE_URL, Formatters.normaliseBaseUrl(value)).apply()
        }

    var activeBookId: Int?
        get() {
            val v = prefs.getInt(KEY_ACTIVE_BOOK_ID, -1)
            return if (v > 0) v else null
        }
        set(value) {
            if (value == null || value <= 0) {
                prefs.edit().remove(KEY_ACTIVE_BOOK_ID).apply()
            } else {
                prefs.edit().putInt(KEY_ACTIVE_BOOK_ID, value).apply()
            }
        }

    override fun getRawCookies(): String = prefs.getString(KEY_COOKIES, "") ?: ""

    override fun saveRawCookies(serialized: String) {
        prefs.edit().putString(KEY_COOKIES, serialized).apply()
    }

    override fun clearCookies() {
        prefs.edit().remove(KEY_COOKIES).apply()
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_COOKIES)
            .remove(KEY_ACTIVE_BOOK_ID)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "intax_prefs"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_ACTIVE_BOOK_ID = "active_book_id"
        private const val KEY_COOKIES = "cookies"
    }
}
