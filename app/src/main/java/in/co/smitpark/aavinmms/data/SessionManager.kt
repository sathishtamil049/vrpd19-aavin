package `in`.co.smitpark.aavinmms.data

import android.content.Context
import android.content.SharedPreferences

class SessionManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("aavin_mms_session", Context.MODE_PRIVATE)

    fun saveSession(token: String, fullName: String, username: String, role: String, expiresInSec: Long) {
        val expiresAt = System.currentTimeMillis() + (expiresInSec * 1000L)
        prefs.edit()
            .putString("token", token)
            .putString("full_name", fullName)
            .putString("username", username)
            .putString("role", role.lowercase())
            .putLong("expires_at", expiresAt)
            .apply()
    }

    fun getToken(): String? {
        val tok = prefs.getString("token", null) ?: return null
        val exp = prefs.getLong("expires_at", 0L)
        if (exp > 0L && System.currentTimeMillis() > exp) {
            clear()
            return null
        }
        return tok
    }

    fun isLoggedIn(): Boolean = !getToken().isNullOrBlank()
    fun isAdmin(): Boolean = prefs.getString("role", "operator") == "admin"
    fun getFullName(): String = prefs.getString("full_name", "") ?: ""
    fun getRole(): String = prefs.getString("role", "operator") ?: "operator"

    fun clear() {
        prefs.edit().clear().apply()
    }
}
