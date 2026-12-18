package com.example.data.services

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AdminDashboardSnapshot(
    val connected: Boolean,
    val totalUsers: Int = 0,
    val activeLicenses: Int = 0,
    val confirmedPaymentsCount: Int = 0,
    val latestAppVersion: String = "",
    val openSupportTickets: Int = 0,
    val serverMessage: String = ""
)

/**
 * Strictly separated Admin Repository.
 * Never embeds any admin secret/password in client code; requires HTTPS Admin API + Bearer Token.
 */
class AdminRepository(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchAdminSnapshot(adminApiUrl: String, bearerToken: String): Result<AdminDashboardSnapshot> =
        withContext(Dispatchers.IO) {
            try {
                val base = adminApiUrl.trim().trimEnd('/')
                if (!base.startsWith("https://")) {
                    return@withContext Result.failure(
                        IllegalArgumentException("L'URL du serveur d'administration doit utiliser HTTPS.")
                    )
                }
                if (bearerToken.isBlank()) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Jeton d'authentification administrateur requis.")
                    )
                }
                val req = Request.Builder()
                    .url("$base/admin/overview")
                    .header("Authorization", "Bearer ${bearerToken.trim()}")
                    .header("Accept", "application/json")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Accès refusé ou erreur serveur (HTTP ${resp.code})")
                        )
                    }
                    val json = JSONObject(resp.body?.string().orEmpty())
                    Result.success(
                        AdminDashboardSnapshot(
                            connected = true,
                            totalUsers = json.optInt("totalUsers", 0),
                            activeLicenses = json.optInt("activeLicenses", 0),
                            confirmedPaymentsCount = json.optInt("confirmedPaymentsCount", 0),
                            latestAppVersion = json.optString("latestAppVersion", ""),
                            openSupportTickets = json.optInt("openSupportTickets", 0),
                            serverMessage = json.optString("message", "Session administrateur authentifiée")
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
