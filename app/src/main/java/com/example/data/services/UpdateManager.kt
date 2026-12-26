package com.example.data.services

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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
    val sha256: String,
    val packageName: String = ""
)

sealed interface UpdateCheckResult {
    data object NotConfigured : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Available(val info: AppUpdateInfo) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

data class UpdateInstallState(
    val isDownloading: Boolean = false,
    val progressPercent: Int = 0,
    val verifiedApk: File? = null,
    val needsInstallPermission: Boolean = false,
    val errorMessage: String? = null
)

class UpdateManager(
    private val context: Context,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
) {
    suspend fun checkForUpdates(manifestUrl: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        val url = manifestUrl.trim()
        if (url.isBlank()) return@withContext UpdateCheckResult.NotConfigured
        if (!url.startsWith("https://")) {
            return@withContext UpdateCheckResult.Error("يجب أن يكون رابط بيان التحديث بصيغة HTTPS الآمنة.")
        }
        try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "RokhouWorldLauncher/${BuildConfig.VERSION_NAME}")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext UpdateCheckResult.Error("تعذر الاتصال بخادم التحديث (HTTP ${resp.code})")
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val remoteCode = json.optInt("versionCode", BuildConfig.VERSION_CODE)
                val remoteName = json.optString("versionName", BuildConfig.VERSION_NAME)
                val notes = json.optString("releaseNotes", "")
                val dlUrl = json.optString("downloadUrl", "").trim()
                val sha = json.optString("sha256", "").trim()
                val pkg = json.optString("packageName", "").trim()
                if (pkg.isNotBlank() && pkg != context.packageName) {
                    return@withContext UpdateCheckResult.Error("التحديث لا يطابق هوية حزمة هذا التطبيق.")
                }
                if (remoteCode > BuildConfig.VERSION_CODE && dlUrl.startsWith("https://")) {
                    UpdateCheckResult.Available(
                        AppUpdateInfo(
                            versionCode = remoteCode,
                            versionName = remoteName,
                            releaseNotes = notes,
                            downloadUrl = dlUrl,
                            sha256 = sha,
                            packageName = pkg
                        )
                    )
                } else {
                    UpdateCheckResult.UpToDate
                }
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.localizedMessage ?: "تعذر التحقق من التحديثات حالياً.")
        }
    }

    fun findVerifiedCachedApk(info: AppUpdateInfo): File? {
        val updatesDir = File(context.cacheDir, "updates")
        val candidate = File(updatesDir, "rokhou_update_${info.versionCode}.apk")
        if (!candidate.exists() || candidate.length() < 1024L) return null
        if (info.sha256.isNotBlank()) {
            val actualHex = runCatching { computeSha256(candidate) }.getOrNull() ?: return null
            if (!actualHex.equals(info.sha256.trim(), ignoreCase = true)) {
                candidate.delete()
                return null
            }
        }
        return if (verifyApkCompatibility(candidate, info.versionCode).isSuccess) {
            candidate
        } else {
            candidate.delete()
            null
        }
    }

    fun cleanOldUpdateApks(keepVersionCode: Int) {
        val updatesDir = File(context.cacheDir, "updates")
        if (!updatesDir.exists()) return
        val keepName = "rokhou_update_${keepVersionCode}.apk"
        updatesDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".apk") && file.name != keepName) {
                runCatching { file.delete() }
            }
        }
    }

    suspend fun downloadAndVerifyPackage(
        info: AppUpdateInfo,
        onProgress: (Int) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!info.downloadUrl.startsWith("https://")) {
            return@withContext Result.failure(SecurityException("رابط التحميل يجب أن يكون HTTPS فقط."))
        }
        val expectedSha = info.sha256.trim()
        if (expectedSha.isNotBlank() && !Regex("^[a-fA-F0-9]{64}$").matches(expectedSha)) {
            return@withContext Result.failure(SecurityException("بصمة الأمان SHA-256 في بيان التحديث غير صالحة."))
        }

        // Never re-download the same verified version twice
        findVerifiedCachedApk(info)?.let { cached ->
            onProgress(100)
            return@withContext Result.success(cached)
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val outFile = File(updatesDir, "rokhou_update_${info.versionCode}.apk")
        val tmpFile = File(updatesDir, "rokhou_update_${info.versionCode}.apk.part")
        try {
            val req = Request.Builder()
                .url(info.downloadUrl)
                .header("User-Agent", "RokhouWorldLauncher/${BuildConfig.VERSION_NAME}")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Échec du téléchargement (HTTP ${resp.code})"))
                }
                val body = resp.body ?: return@withContext Result.failure(IllegalStateException("Fichier de mise à jour vide."))
                val totalLength = body.contentLength()
                body.byteStream().use { input ->
                    tmpFile.outputStream().use { out ->
                        val buffer = ByteArray(16 * 1024)
                        var copied = 0L
                        var lastPct = -1
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                            copied += read
                            if (totalLength > 0) {
                                val pct = ((copied * 100L) / totalLength).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                        if (totalLength > 0L && copied != totalLength) {
                            tmpFile.delete()
                            return@withContext Result.failure(IllegalStateException("Téléchargement interrompu ($copied / $totalLength octets)."))
                        }
                    }
                }
            }

            if (tmpFile.length() < 1024L) {
                tmpFile.delete()
                return@withContext Result.failure(IllegalStateException("Fichier APK incomplet ou corrompu."))
            }

            // 1. SHA-256 verification when provided by manifest
            if (expectedSha.isNotBlank()) {
                val actualHex = computeSha256(tmpFile)
                if (!actualHex.equals(expectedSha, ignoreCase = true)) {
                    tmpFile.delete()
                    return@withContext Result.failure(SecurityException("Échec de la vérification d'intégrité SHA-256."))
                }
            }

            // 2. Verify APK package name, newer versionCode, and signing compatibility
            verifyApkCompatibility(tmpFile, info.versionCode).getOrElse { err ->
                tmpFile.delete()
                return@withContext Result.failure(err)
            }

            if (outFile.exists()) outFile.delete()
            if (!tmpFile.renameTo(outFile)) {
                tmpFile.copyTo(outFile, overwrite = true)
                tmpFile.delete()
            }
            cleanOldUpdateApks(keepVersionCode = info.versionCode)
            onProgress(100)
            Result.success(outFile)
        } catch (e: CancellationException) {
            tmpFile.delete()
            throw e
        } catch (e: Exception) {
            tmpFile.delete()
            Result.failure(e)
        }
    }

    fun verifyApkCompatibility(apkFile: File, expectedMinVersionCode: Int): Result<Unit> {
        return try {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            val archiveInfo: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            } ?: return Result.failure(SecurityException("Le fichier téléchargé n'est pas un APK Android valide."))

            if (archiveInfo.packageName != context.packageName) {
                return Result.failure(SecurityException("Le package de l'APK ne correspond pas à ROKHOU WORLD LAUNCHER."))
            }
            val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                archiveInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                archiveInfo.versionCode
            }
            if (archiveVersionCode <= BuildConfig.VERSION_CODE || archiveVersionCode < expectedMinVersionCode) {
                return Result.failure(SecurityException("La version de l'APK n'est pas plus récente que la version installée."))
            }

            // Fail-closed signing verification: refuse APK if installed app has signing digests and archive doesn't match
            val installedDigests = getSigningDigests(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(context.packageName, flags)
                }
            )
            val archiveDigests = getSigningDigests(archiveInfo)
            if (installedDigests.isNotEmpty() && (archiveDigests.isEmpty() || installedDigests.intersect(archiveDigests).isEmpty())) {
                return Result.failure(SecurityException("La signature de l'APK ne correspond pas à la clé de l'application installée."))
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildUnknownSourcesSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildInstallApkIntent(apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun launchApkInstaller(apkFile: File): Result<Unit> {
        return try {
            if (!canRequestPackageInstalls()) {
                return Result.failure(IllegalStateException("INSTALL_PERMISSION_REQUIRED"))
            }
            context.startActivity(buildInstallApkIntent(apkFile))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { ins ->
            val buf = ByteArray(8192)
            while (true) {
                val read = ins.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun getSigningDigests(info: PackageInfo): Set<String> {
        val rawSigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
            else signingInfo.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        } ?: return emptySet()

        return rawSigs.map { sig ->
            val md = MessageDigest.getInstance("SHA-256")
            md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }
}

