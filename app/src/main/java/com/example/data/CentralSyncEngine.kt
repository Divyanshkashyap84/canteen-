package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URI
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Honest synchronization state between this Android Admin APK and a centralized
 * backend API (e.g., Vercel Functions + Supabase PostgreSQL/Realtime).
 *
 * NEVER reports SYNCED unless a real HTTPS health/sync request succeeded.
 */
enum class SyncStatus(val displayLabel: String) {
    NOT_CONFIGURED("Local Mode · No Production API"),
    OFFLINE("Offline · Stale Data"),
    CONNECTING("Connecting to Backend…"),
    SYNCED("Connected · Live Backend"),
    STALE("Sync Stale · Reconnect Needed"),
    ERROR("Backend Unreachable · Local Only"),
}

data class BackendHealthReport(
    val ok: Boolean,
    val httpCode: Int,
    val apiStatus: String,
    val dbStatus: String,
    val authStatus: String,
    val message: String,
)

data class CentralSyncState(
    val status: SyncStatus = SyncStatus.NOT_CONFIGURED,
    val apiBaseUrl: String = "",
    val publicWebsiteUrl: String = "",
    val isNetworkConnected: Boolean = false,
    val lastSyncedAtMs: Long = 0L,
    val apiStatus: String = "not_configured",
    val dbStatus: String = "not_configured",
    val authStatus: String = "not_configured",
    val pendingOpsCount: Int = 0,
    val lastSyncError: String = "",
    val detailMessage: String = "Set CANTEEN_API_BASE_URL to connect this APK to the centralized PostgreSQL backend.",
) {
    val isStale: Boolean
        get() = status == SyncStatus.OFFLINE || status == SyncStatus.STALE || status == SyncStatus.ERROR
}

/**
 * Strict URL validation, idempotency keys, and deterministic SyncStatus resolution.
 * Zero secrets, zero hardcoded localhost defaults.
 */
object CentralSyncConfig {

    private val LOOPBACK_HOSTS = setOf("localhost", "127.0.0.1", "0.0.0.0", "10.0.2.2", "::1")
    const val DEFAULT_STALE_THRESHOLD_MS: Long = 120_000L

    fun validateProductionApiUrl(rawUrl: String, allowDevLoopback: Boolean = false): Result<String> {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("API base URL is empty."))
        }
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return Result.failure(IllegalArgumentException("Invalid API URL format."))
        }
        val scheme = uri.scheme?.lowercase() ?: ""
        val host = uri.host?.lowercase() ?: ""
        if (host.isEmpty()) {
            return Result.failure(IllegalArgumentException("API URL must include a valid host."))
        }
        val isLoopback = host in LOOPBACK_HOSTS
        if (isLoopback && !allowDevLoopback) {
            return Result.failure(
                IllegalArgumentException("Production APK must connect to a deployed HTTPS API, not localhost.")
            )
        }
        if (scheme != "https" && !(allowDevLoopback && isLoopback && scheme == "http")) {
            return Result.failure(
                IllegalArgumentException("Production backend URL must use HTTPS.")
            )
        }
        return Result.success(trimmed)
    }

    fun validatePublicWebsiteUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Website URL is empty."))
        }
        return validateProductionApiUrl(trimmed, allowDevLoopback = false)
    }

    fun generateIdempotencyKey(action: String): String {
        val safeAction = action.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "_").take(24)
        return "${safeAction}_${UUID.randomUUID().toString().replace("-", "")}"
    }

    fun resolveStatus(
        apiBaseUrl: String,
        isNetworkConnected: Boolean,
        lastSyncedAtMs: Long,
        nowMs: Long,
        staleThresholdMs: Long = DEFAULT_STALE_THRESHOLD_MS,
    ): SyncStatus {
        if (apiBaseUrl.isBlank()) return SyncStatus.NOT_CONFIGURED
        if (!isNetworkConnected) return SyncStatus.OFFLINE
        if (lastSyncedAtMs <= 0L) return SyncStatus.STALE
        return if ((nowMs - lastSyncedAtMs) > staleThresholdMs) SyncStatus.STALE else SyncStatus.SYNCED
    }
}

class CentralSyncClient {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    /**
     * Performs a real HTTPS GET against `<baseUrl>/api/health`.
     * Never fabricates a successful response when unreachable.
     */
    suspend fun checkHealth(apiBaseUrl: String): Result<String> =
        checkHealthDetails(apiBaseUrl).mapCatching { report ->
            if (report.ok) report.message else throw IllegalStateException(report.message)
        }

    /**
     * Performs a real HTTPS GET against `<baseUrl>/api/health` and parses API,
     * database, and auth readiness fields truthfully (handles HTTP 503 payloads).
     */
    suspend fun checkHealthDetails(apiBaseUrl: String): Result<BackendHealthReport> = withContext(Dispatchers.IO) {
        val validated = CentralSyncConfig.validateProductionApiUrl(apiBaseUrl)
            .getOrElse { return@withContext Result.failure(it) }
        val req = Request.Builder()
            .url("$validated/api/health")
            .header("X-Idempotency-Key", CentralSyncConfig.generateIdempotencyKey("health"))
            .header("Accept", "application/json")
            .get()
            .build()
        try {
            httpClient.newCall(req).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                val json = try {
                    if (rawBody.isNotBlank()) JSONObject(rawBody) else null
                } catch (_: Exception) {
                    null
                }
                val dbConnected = json?.optBoolean("dbConnected", resp.isSuccessful) ?: resp.isSuccessful
                val apiStatus = json?.optString("apiStatus")?.ifBlank { null }
                    ?: if (resp.code in 200..599) "online" else "unknown"
                val dbStatus = json?.optString("dbStatus")?.ifBlank { null }
                    ?: if (resp.isSuccessful && dbConnected) "connected" else "unreachable"
                val authStatus = json?.optString("authStatus")?.ifBlank { null } ?: "not_configured"
                val message = json?.optString("message")?.ifBlank { null }
                    ?: if (resp.isSuccessful) "Backend healthy (HTTP ${resp.code})" else "Backend returned HTTP ${resp.code}."

                Result.success(
                    BackendHealthReport(
                        ok = resp.isSuccessful && dbConnected,
                        httpCode = resp.code,
                        apiStatus = apiStatus,
                        dbStatus = dbStatus,
                        authStatus = authStatus,
                        message = message,
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not reach backend: ${e.javaClass.simpleName}."))
        }
    }

    /**
     * Observes real Android network availability via ConnectivityManager.
     * Returns an unregister callback to be called when leaving scope.
     */
    fun observeNetworkConnectivity(context: Context, onChanged: (Boolean) -> Unit): () -> Unit {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: run {
                onChanged(false)
                return {}
            }

        fun checkNow(): Boolean {
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }

        onChanged(checkNow())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                onChanged(checkNow())
            }

            override fun onLost(network: Network) {
                onChanged(checkNow())
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                onChanged(
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                )
            }
        }

        return try {
            cm.registerDefaultNetworkCallback(callback)
            val unregister: () -> Unit = {
                try {
                    cm.unregisterNetworkCallback(callback)
                } catch (_: Exception) {
                }
            }
            unregister
        } catch (_: Exception) {
            {}
        }
    }
}
