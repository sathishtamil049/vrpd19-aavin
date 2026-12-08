package `in`.co.smitpark.aavinmms.network

import android.content.Context
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.load.model.LazyHeaders
import `in`.co.smitpark.aavinmms.data.SessionManager

object GlideAuth {
    fun resolveUrl(relativeOrAbs: String): String {
        val clean = relativeOrAbs.trim()
        if (clean.startsWith("http://") || clean.startsWith("https://")) return clean
        return ApiClient.BASE_URL + clean.removePrefix("/")
    }

    fun buildGlideUrl(context: Context, relativeOrAbs: String): GlideUrl {
        val fullUrl = resolveUrl(relativeOrAbs)
        val token = SessionManager(context.applicationContext).getToken().orEmpty()
        val headers = LazyHeaders.Builder()
            .apply {
                if (token.isNotBlank()) {
                    addHeader("Authorization", "Bearer $token")
                }
            }
            .build()
        return GlideUrl(fullUrl, headers)
    }
}
