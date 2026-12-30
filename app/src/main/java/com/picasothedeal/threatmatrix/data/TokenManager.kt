package com.picasothedeal.threatmatrix.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

// keeps the session cookie between launches and sends it only to the api that set it
// the preferences file is excluded from backups in res/xml
class TokenManager(context: Context, private val apiHost: String) : CookieJar {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        // the previous version of the app stored a bearer token the server no longer accepts
        if (prefs.contains(LEGACY_TOKEN)) prefs.edit { clear() }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (url.host != apiHost) return
        val cookie = cookies.lastOrNull { it.name == COOKIE_NAME } ?: return
        if (cookie.value.isEmpty() || cookie.expiresAt <= System.currentTimeMillis()) {
            prefs.edit { remove(KEY_COOKIE) }
        } else {
            prefs.edit { putString(KEY_COOKIE, cookie.value) }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        if (!url.isHttps || url.host != apiHost) return emptyList()
        val value = prefs.getString(KEY_COOKIE, null) ?: return emptyList()
        return listOf(
            Cookie.Builder().name(COOKIE_NAME).value(value).hostOnlyDomain(apiHost).path("/api").secure().httpOnly().build()
        )
    }

    fun saveSession(session: Session) {
        prefs.edit {
            putString(KEY_USERNAME, session.username)
            putLong(KEY_EXPIRES_AT, session.expiresAt)
        }
    }

    fun loadSession(): Session? {
        val username = prefs.getString(KEY_USERNAME, null) ?: return null
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0)
        if (!prefs.contains(KEY_COOKIE) || expiresAt * 1000 <= System.currentTimeMillis()) {
            clearSession()
            return null
        }
        return Session(username, expiresAt)
    }

    fun clearSession() {
        prefs.edit {
            remove(KEY_COOKIE)
            remove(KEY_USERNAME)
            remove(KEY_EXPIRES_AT)
        }
    }

    // null follows the system setting
    var darkTheme: Boolean?
        get() = if (prefs.contains(KEY_DARK)) prefs.getBoolean(KEY_DARK, false) else null
        set(value) = prefs.edit { if (value == null) remove(KEY_DARK) else putBoolean(KEY_DARK, value) }

    private companion object {
        const val PREFS_NAME = "threat_matrix_prefs"
        const val COOKIE_NAME = "tm_session"
        const val KEY_COOKIE = "session_cookie"
        const val KEY_USERNAME = "session_username"
        const val KEY_EXPIRES_AT = "session_expires_at"
        const val KEY_DARK = "dark_theme"
        const val LEGACY_TOKEN = "auth_token"
    }
}
