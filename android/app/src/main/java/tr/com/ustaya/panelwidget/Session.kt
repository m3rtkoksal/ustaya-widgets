package tr.com.ustaya.panelwidget

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Oturum anahtarı ve son sayılar, cihazda şifreli saklanır.
 * Şifre hiçbir yerde saklanmaz: yalnız girişte API'ye gönderilir.
 */
object Session {
    private const val TOKEN = "token"
    private const val EMAIL = "email"
    private const val STATS = "stats"

    private fun prefs(context: Context): SharedPreferences {
        val key = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        return EncryptedSharedPreferences.create(
            context,
            "ustaya_session",
            key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun token(context: Context): String? = prefs(context).getString(TOKEN, null)
    fun email(context: Context): String? = prefs(context).getString(EMAIL, null)

    fun save(context: Context, token: String, email: String) {
        prefs(context).edit().putString(TOKEN, token).putString(EMAIL, email).remove(STATS).apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
    }

    fun cachedStats(context: Context): Stats? = prefs(context).getString(STATS, null)?.let(Stats::fromJson)

    fun cacheStats(context: Context, stats: Stats) {
        prefs(context).edit().putString(STATS, stats.toJson()).apply()
    }
}
