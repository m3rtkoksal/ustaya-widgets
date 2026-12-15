package tr.com.ustaya.panelwidget

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

const val API_BASE = "https://api.mika.technology"
const val PANEL_URL = "https://ustaya-panel.onrender.com/"
private val ISTANBUL: ZoneId = ZoneId.of("Europe/Istanbul")

class ApiException(val status: Int, message: String) : Exception(message)

data class LoginResult(val token: String, val role: String)

/** Widget'ın gösterdiği sayılar. API'de olmayan değer null kalır, ekranda "—" görünür. */
data class Stats(
    val unquoted: Int,
    val salesToday: Int?,
    val members: Int?,
    val jobsOpened: Int,
    val quotesGiven: Int,
    val jobsCompleted: Int?,
    val jobsCancelled: Int?,
    val customersJoined: Int?,
    val craftsmenJoined: Int?,
    val fetchedAt: Long,
) {
    fun toJson(): String = JSONObject().apply {
        put("unquoted", unquoted)
        put("salesToday", salesToday ?: JSONObject.NULL)
        put("members", members ?: JSONObject.NULL)
        put("jobsOpened", jobsOpened)
        put("quotesGiven", quotesGiven)
        put("jobsCompleted", jobsCompleted ?: JSONObject.NULL)
        put("jobsCancelled", jobsCancelled ?: JSONObject.NULL)
        put("customersJoined", customersJoined ?: JSONObject.NULL)
        put("craftsmenJoined", craftsmenJoined ?: JSONObject.NULL)
        put("fetchedAt", fetchedAt)
    }.toString()

    companion object {
        fun fromJson(text: String): Stats? = runCatching {
            val o = JSONObject(text)
            Stats(
                unquoted = o.getInt("unquoted"),
                salesToday = o.optWhole("salesToday"),
                members = o.optWhole("members"),
                jobsOpened = o.getInt("jobsOpened"),
                quotesGiven = o.getInt("quotesGiven"),
                jobsCompleted = o.optWhole("jobsCompleted"),
                jobsCancelled = o.optWhole("jobsCancelled"),
                customersJoined = o.optWhole("customersJoined"),
                craftsmenJoined = o.optWhole("craftsmenJoined"),
                fetchedAt = o.getLong("fetchedAt"),
            )
        }.getOrNull()
    }
}

private fun JSONObject.optWhole(key: String): Int? {
    if (!has(key) || isNull(key)) return null
    val value = opt(key)
    return if (value is Number && value.toDouble() >= 0 && value.toDouble() % 1.0 == 0.0) value.toInt() else null
}

object Api {
    suspend fun login(email: String, password: String): LoginResult = withContext(Dispatchers.IO) {
        val body = JSONObject().put("email", email).put("password", password).toString()
        val json = call("POST", "/auth/login", token = null, body = body)
        val token = json.optString("accessToken")
        if (token.isBlank()) throw ApiException(500, "Giriş yanıtı geçersiz.")
        val role = json.optJSONObject("user")?.optString("role").orEmpty()
        LoginResult(token, role)
    }

    /** Panelin "Bugün" sayfasının kullandığı uçlar. 401 gelirse ApiException(401). */
    suspend fun stats(token: String): Stats = coroutineScope {
        val today = async(Dispatchers.IO) { call("GET", "/admin/jobs/today", token) }
        val unquoted = async(Dispatchers.IO) {
            call("GET", "/admin/jobs/unquoted?page=1&limit=1&olderThanHours=0", token)
        }
        val customers = async(Dispatchers.IO) { total("/admin/users?page=1&limit=1&role=CUSTOMER", token) }
        val craftsmen = async(Dispatchers.IO) { total("/admin/users?page=1&limit=1&role=CRAFTSMAN", token) }
        val sales = async(Dispatchers.IO) { salesToday(token) }

        val t = today.await()
        val jobsOpened = t.optWhole("jobsOpened")
        val quotesGiven = t.optWhole("quotesGiven")
        val unquotedTotal = unquoted.await().optJSONObject("meta")?.optWhole("total")
        if (jobsOpened == null || quotesGiven == null || unquotedTotal == null) {
            throw ApiException(500, "Sayılar okunamadı.")
        }
        val c = customers.await()
        val k = craftsmen.await()
        Stats(
            unquoted = unquotedTotal,
            salesToday = sales.await(),
            members = if (c != null && k != null) c + k else null,
            jobsOpened = jobsOpened,
            quotesGiven = quotesGiven,
            jobsCompleted = t.optWhole("jobsCompleted"),
            jobsCancelled = t.optWhole("jobsCancelled"),
            customersJoined = t.optWhole("customersJoined"),
            craftsmenJoined = t.optWhole("craftsmenJoined"),
            fetchedAt = System.currentTimeMillis(),
        )
    }

    private fun total(path: String, token: String): Int? =
        call("GET", path, token).optJSONObject("meta")?.optWhole("total")

    /** Bugün (İstanbul saatiyle) yapılan paket satışı. Uç yoksa (404) null. */
    private fun salesToday(token: String): Int? {
        val json = try {
            call("GET", "/admin/offer-credit-purchases?page=1&limit=100", token)
        } catch (e: ApiException) {
            if (e.status == 404) return null
            throw e
        }
        val items = json.optJSONArray("items") ?: return null
        val today = LocalDate.now(ISTANBUL)
        var count = 0
        for (i in 0 until items.length()) {
            val createdAt = items.optJSONObject(i)?.optString("createdAt").orEmpty()
            val day = runCatching { Instant.parse(createdAt).atZone(ISTANBUL).toLocalDate() }.getOrNull()
            if (day == today) count++
        }
        return count
    }

    private fun call(method: String, path: String, token: String?, body: String? = null): JSONObject {
        val connection = URL(API_BASE + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("Accept", "application/json")
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull() ?: JSONObject()
            if (status !in 200..299) {
                val fallback = if (status == 401) "Oturum gerekli. Lütfen giriş yapın." else "İstek tamamlanamadı."
                val message = json.optString("message").takeIf { it.isNotBlank() } ?: fallback
                throw ApiException(status, message)
            }
            return json
        } catch (e: ApiException) {
            throw e
        } catch (e: Exception) {
            throw ApiException(0, "Sunucuya ulaşılamadı.")
        } finally {
            connection.disconnect()
        }
    }
}
