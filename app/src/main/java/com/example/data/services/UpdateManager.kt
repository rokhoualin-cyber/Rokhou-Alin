package com.example.data.services

import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val sha256: String
)

sealed interface UpdateCheckResult {
    data object NotConfigured : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Available(val info: AppUpdateInfo) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

class UpdateManager(
    private val context: Context,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    suspend fun checkForUpdates(manifestUrl: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        val url = manifestUrl.trim()
        if (url.isBlank()) return@withContext UpdateCheckResult.NotConfigured
        if (!url.startsWith("https://")) {
            return@withContext UpdateCheckResult.Error("Le manifeste de mise à jour doit utiliser HTTPS.")
        }
        try {
            val req = Request.Builder().url(url).header("User-Agent", "RokhouDigitalPro/${BuildConfig.VERSION_NAME}").build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext UpdateCheckResult.Error("HTTP ${resp.code}: ${resp.message}")
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val remoteCode = json.optInt("versionCode", BuildConfig.VERSION_CODE)
                val remoteName = json.optString("versionName", BuildConfig.VERSION_NAME)
                val notes = json.optString("releaseNotes", "")
                val dlUrl = json.optString("downloadUrl", "")
                val sha = json.optString("sha256", "")
                if (remoteCode > BuildConfig.VERSION_CODE && dlUrl.startsWith("https://")) {
                    UpdateCheckResult.Available(
                        AppUpdateInfo(remoteCode, remoteName, notes, dlUrl, sha)
                    )
                } else {
                    UpdateCheckResult.UpToDate
                }
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.localizedMessage ?: "Échec de vérification")
        }
    }

    suspend fun downloadAndVerifyPackage(info: AppUpdateInfo): Result<File> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url(info.downloadUrl).build()
            val outFile = File(context.cacheDir, "rokhou_update_${info.versionCode}.apk")
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext Result.failure(IllegalStateException("HTTP ${resp.code}"))
                val bytes = resp.body?.byteStream() ?: return@withContext Result.failure(IllegalStateException("Flux vide"))
                outFile.outputStream().use { out -> bytes.copyTo(out) }
            }
            if (info.sha256.isNotBlank()) {
                val digest = MessageDigest.getInstance("SHA-256")
                outFile.inputStream().use { ins ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val read = ins.read(buf)
                        if (read <= 0) break
                        digest.update(buf, 0, read)
                    }
                }
                val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualHex.equals(info.sha256.trim(), ignoreCase = true)) {
                    outFile.delete()
                    return@withContext Result.failure(SecurityException("Signature SHA-256 invalide"))
                }
            }
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
