package `in`.intax.app

import android.app.Application
import `in`.intax.app.data.network.OkHttpIntaxApi
import `in`.intax.app.data.network.PersistentCookieJar
import `in`.intax.app.data.prefs.AppPreferences
import `in`.intax.app.data.repository.IntaxRepository

class AppContainer(app: Application) {
    val prefs = AppPreferences(app)
    private val cookieJar = PersistentCookieJar(prefs)

    val repository: IntaxRepository

    init {
        var repoRef: IntaxRepository? = null
        val api = OkHttpIntaxApi(
            prefs = prefs,
            cookieJar = cookieJar,
            onUnauthorized = {
                repoRef?.handleUnauthorized()
            }
        )
        repository = IntaxRepository(
            api = api,
            getSavedBookId = { prefs.activeBookId },
            saveActiveBookId = { prefs.activeBookId = it },
            clearSessionPrefs = {
                cookieJar.clear()
                prefs.clearSession()
            }
        )
        repoRef = repository
    }
}

class IntaxApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
