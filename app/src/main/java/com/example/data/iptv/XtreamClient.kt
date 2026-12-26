package com.example.data.iptv

import android.util.JsonReader
import android.util.JsonToken
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.ExpiryStatus
import com.example.data.local.SeriesEntity
import com.example.data.local.SubscriptionStatus
import com.example.data.local.VodEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.io.InputStreamReader
import java.io.InterruptedIOException
import java.io.PushbackReader
import java.net.ConnectException
import java.net.ProtocolException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

data class IptvHttpTrace(
    val stage: String,
    val maskedUrl: String,
    val httpCode: Int? = null,
    val contentType: String = "",
    val serverHeader: String = "",
    val contentLengthHeader: String = "",
    val finalMaskedUrl: String = "",
    val redirected: Boolean = false,
    val latencyMs: Long = 0L,
    val exceptionClass: String = "",
    val detailMessage: String = ""
) {
    fun formatCompact(): String = buildString {
        append("[$stage] ")
        if (httpCode != null) append("HTTP $httpCode ")
        if (latencyMs > 0L) append("(${latencyMs}ms) ")
        if (contentType.isNotBlank()) append("Type=$contentType ")
        if (serverHeader.isNotBlank()) append("Server=$serverHeader ")
        if (contentLengthHeader.isNotBlank()) append("Len=$contentLengthHeader ")
        if (redirected && finalMaskedUrl.isNotBlank()) append("Redirect->$finalMaskedUrl ")
        if (exceptionClass.isNotBlank()) append("Ex=$exceptionClass ")
        if (maskedUrl.isNotBlank()) append("URL=$maskedUrl")
        if (detailMessage.isNotBlank()) append(" | $detailMessage")
    }.trim()
}

data class XtreamAuthResult(
    val ok: Boolean,
    val status: SubscriptionStatus,
    val expiryEpochSeconds: Long?,
    val serverMessage: String,
    val activeConnections: String = "",
    val maxConnections: String = "",
    val preferredLiveExtension: String = "m3u8",
    val expiryStatus: ExpiryStatus = ExpiryStatus.UNKNOWN,
    val serverHost: String = "",
    val serverProtocol: String = "",
    val serverPort: String = "",
    val serverTimezone: String = "",
    val trace: IptvHttpTrace? = null
)

internal class IptvAuthException(message: String) : IllegalStateException(message)

internal val IPTV_FALLBACK_USER_AGENTS = listOf(
    "RokhouDigitalPro/3.0",
    "VLC/3.0.20 LibVLC/3.0.20",
    "IPTVSmartersPro/3.1.5",
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36"
)

internal fun isUserAgentRetryableHttpCode(code: Int): Boolean =
    code == 401 || code == 403 || code == 406 || code == 518 || (code >= 600 && code != 884)

internal fun redactSensitiveCredentials(raw: String): String {
    if (raw.isBlank()) return raw
    return raw
        .replace(Regex("""([?&](?:password|pass|pwd|token)=)[^&\s]+""", RegexOption.IGNORE_CASE), "$1***")
        .replace(Regex("""(://[^:/\s]+:)[^@/\s]+@"""), "$1***@")
        .replace(Regex("""(/(?:live|movie|series|timeshift)/[^/\s]+/)[^/\s]+(/[^\s]*)"""), "$1***$2")
}

fun sanitizeIptvCredential(raw: String): String {
    if (raw.isEmpty()) return ""
    return raw
        .replace(Regex("[\\u200B-\\u200F\\u202A-\\u202E\\u2060-\\u206F\\uFEFF\\u00A0]"), "")
        .replace(Regex("[\\r\\n\\t]+"), "")
        .trim()
}

internal fun JSONObject.optCleanString(key: String, fallback: String = ""): String {
    if (!has(key) || isNull(key)) return fallback
    val value = optString(key, fallback)
    return if (value.equals("null", ignoreCase = true)) fallback else value
}

fun extractXtreamCredentialsFromUrl(rawUrl: String): Pair<String, String>? {
    val cleaned = sanitizeIptvCredential(rawUrl)
    if (cleaned.isBlank()) return null
    val httpUrl = cleaned.toHttpUrlOrNull() ?: return null
    val queryUser = httpUrl.queryParameter("username")?.let(::sanitizeIptvCredential).orEmpty()
    val queryPass = httpUrl.queryParameter("password")?.let(::sanitizeIptvCredential).orEmpty()
    if (queryUser.isNotBlank() && queryPass.isNotBlank()) {
        return queryUser to queryPass
    }
    val segs = httpUrl.pathSegments
    val markerIdx = segs.indexOfFirst { it.equals("live", true) || it.equals("movie", true) || it.equals("series", true) }
    if (markerIdx >= 0 && segs.size > markerIdx + 2) {
        val segUser = sanitizeIptvCredential(segs[markerIdx + 1])
        val segPass = sanitizeIptvCredential(segs[markerIdx + 2])
        if (segUser.isNotBlank() && segPass.isNotBlank()) {
            return segUser to segPass
        }
    }
    return null
}

internal fun buildResponseTrace(
    stage: String,
    initialUrl: String,
    resp: Response,
    latencyMs: Long,
    detail: String = ""
): IptvHttpTrace {
    val maskedInitial = redactSensitiveCredentials(initialUrl)
    val finalUrl = redactSensitiveCredentials(resp.request.url.toString())
    return IptvHttpTrace(
        stage = stage,
        maskedUrl = maskedInitial,
        httpCode = resp.code,
        contentType = resp.header("Content-Type").orEmpty().trim(),
        serverHeader = resp.header("Server").orEmpty().trim(),
        contentLengthHeader = resp.header("Content-Length").orEmpty().trim(),
        finalMaskedUrl = finalUrl,
        redirected = finalUrl.isNotBlank() && finalUrl != maskedInitial,
        latencyMs = latencyMs,
        detailMessage = redactSensitiveCredentials(detail)
    )
}

internal fun classifyIptvNetworkError(e: Exception): Pair<SubscriptionStatus, String> = when (e) {
    is IptvAuthException -> SubscriptionStatus.AUTH_FAILED to redactSensitiveCredentials(e.localizedMessage ?: "Identifiants incorrects ou accès refusé")
    is UnknownHostException -> SubscriptionStatus.UNREACHABLE to "Serveur hors ligne ou DNS introuvable"
    is ConnectException -> SubscriptionStatus.UNREACHABLE to "Serveur hors ligne : connexion refusée"
    is SocketTimeoutException, is InterruptedIOException ->
        SubscriptionStatus.UNREACHABLE to "Délai de réponse dépassé (Timeout)"
    is SSLException -> SubscriptionStatus.NETWORK_ERROR to "Erreur TLS/SSL lors de la connexion"
    is ProtocolException, is SocketException, is IOException ->
        SubscriptionStatus.NETWORK_ERROR to redactSensitiveCredentials(e.localizedMessage?.ifBlank { null } ?: "Erreur réseau pendant le transfert IPTV")
    is JSONException -> SubscriptionStatus.ERROR to "Réponse serveur JSON invalide"
    else -> SubscriptionStatus.ERROR to redactSensitiveCredentials(e.localizedMessage ?: "Erreur technique IPTV")
}

internal fun isAuthHttpFailure(code: Int): Boolean = code == 401 || code == 402 || code == 403

internal fun isLikelyWafHtmlResponse(code: Int, contentType: String, bodySample: String): Boolean {
    if (code != 403 && code != 406) return false
    val lowerType = contentType.lowercase(Locale.ROOT)
    val lowerBody = bodySample.lowercase(Locale.ROOT)
    return lowerType.contains("text/html") ||
        lowerBody.contains("<html") ||
        lowerBody.contains("<!doctype") ||
        lowerBody.contains("cloudflare") ||
        lowerBody.contains("cf-ray") ||
        lowerBody.contains("attention required")
}

internal fun extractSafeErrorSnippet(contentType: String, bodySample: String): String {
    if (bodySample.isBlank()) return ""
    val lowerType = contentType.lowercase(Locale.ROOT)
    val trimmed = bodySample.trim()
    if (lowerType.contains("text/html") || trimmed.startsWith("<", ignoreCase = true)) return ""
    val fromJson = runCatching {
        val obj = JSONObject(trimmed)
        obj.optString("message").ifBlank { obj.optString("error") }.ifBlank { obj.optString("reason") }
    }.getOrNull()?.trim().orEmpty()
    val candidate = (if (fromJson.isNotBlank()) fromJson else trimmed.replace(Regex("""\s+"""), " "))
        .take(140)
        .trim()
    return redactSensitiveCredentials(candidate)
}

internal fun formatHttpErrorDiagnostic(protocolLabel: String, code: Int, message: String, contentType: String = "", bodySample: String = ""): Pair<SubscriptionStatus, String> = when {
    isLikelyWafHtmlResponse(code, contentType, bodySample) ->
        SubscriptionStatus.NETWORK_ERROR to "$protocolLabel : accès filtré par pare-feu WAF/Cloudflare ou User-Agent bloqué (HTTP $code)"
    code == 401 -> SubscriptionStatus.AUTH_FAILED to "Identifiants incorrects (HTTP 401)"
    code == 403 -> SubscriptionStatus.AUTH_FAILED to "Accès refusé par le serveur (HTTP 403)"
    code == 402 -> {
        val snippet = extractSafeErrorSnippet(contentType, bodySample)
        val suffix = if (snippet.isNotBlank()) " — $snippet" else ""
        SubscriptionStatus.AUTH_FAILED to "Accès bloqué : paiement requis ou compte restreint (HTTP 402)$suffix"
    }
    code == 404 -> SubscriptionStatus.ERROR to "$protocolLabel : endpoint ou playlist introuvable (HTTP 404)"
    code == 429 -> SubscriptionStatus.NETWORK_ERROR to "$protocolLabel : trop de requêtes vers le serveur (HTTP 429)"
    code == 503 -> SubscriptionStatus.NETWORK_ERROR to "$protocolLabel : service temporairement indisponible (HTTP 503). Le serveur IPTV ou sa passerelle est momentanément surchargé; réessayez plus tard. Les identifiants ne sont pas déclarés invalides."
    code == 518 -> SubscriptionStatus.NETWORK_ERROR to "$protocolLabel : erreur serveur/proxy amont HTTP 518 (passerelle IPTV ou WAF surchargé/filtrant)"
    code in 500..599 -> SubscriptionStatus.NETWORK_ERROR to "$protocolLabel : erreur interne du serveur IPTV (HTTP $code)"
    code == 884 -> SubscriptionStatus.NETWORK_ERROR to "$protocolLabel : code fournisseur non standard 884 — requête refusée ou filtrée par le WAF/proxy IPTV. Vérifier l’URL, le domaine autorisé et les règles d’accès côté fournisseur; ce code ne prouve pas à lui seul que l’abonnement est expiré ou que le mot de passe est incorrect."
    code == 885 -> SubscriptionStatus.ERROR to "$protocolLabel : code HTTP non standard 885 renvoyé par le serveur IPTV (blocage User-Agent, WAF ou proxy fournisseur)"
    code in 600..999 -> SubscriptionStatus.ERROR to "$protocolLabel : code HTTP non standard $code renvoyé par le serveur IPTV (filtrage WAF ou proxy)"
    else -> SubscriptionStatus.ERROR to redactSensitiveCredentials("$protocolLabel HTTP $code${if (message.isNotBlank()) ": $message" else ""}")
}

@PublishedApi
internal fun retryAfterDelayMillis(rawHeader: String?, attempt: Int): Long {
    val value = rawHeader?.trim().orEmpty()
    val seconds = value.toLongOrNull()
    if (seconds != null) return (seconds.coerceAtLeast(0L) * 1000L).coerceAtMost(10_000L)
    if (value.isNotEmpty()) {
        val dateMillis = runCatching {
            SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).apply {
                isLenient = false
                timeZone = java.util.TimeZone.getTimeZone("GMT")
            }.parse(value)?.time
        }.getOrNull()
        if (dateMillis != null) {
            return (dateMillis - System.currentTimeMillis()).coerceAtLeast(0L).coerceAtMost(10_000L)
        }
    }
    return (500L * (attempt + 1)).coerceAtMost(10_000L)
}

internal inline fun <T> executeWithTransientRetry(
    client: OkHttpClient,
    request: Request,
    retryServer5xx: Boolean = true,
    block: (Response) -> T
): T {
    var lastRetryable: IOException? = null
    val maxAttempts = 3
    for (attempt in 0 until maxAttempts) {
        if (Thread.currentThread().isInterrupted) {
            throw InterruptedIOException("Requête annulée")
        }
        try {
            client.newCall(request).execute().use { resp ->
                val retryableHttp = resp.code == 429 || (retryServer5xx && resp.code in 500..599 && resp.code != 518)
                if (attempt < maxAttempts - 1 && retryableHttp) {
                    val delayMs = retryAfterDelayMillis(resp.header("Retry-After"), attempt).coerceAtMost(2_500L)
                    if (delayMs > 0L) Thread.sleep(delayMs)
                    return@use Unit
                }
                return block(resp)
            }
        } catch (e: InterruptedIOException) {
            if (e !is SocketTimeoutException || attempt == maxAttempts - 1) throw e
            lastRetryable = e
            Thread.sleep(400L * (attempt + 1))
        } catch (e: UnknownHostException) {
            lastRetryable = e
            if (attempt == maxAttempts - 1) throw e
            Thread.sleep(500L * (attempt + 1))
        } catch (e: SocketTimeoutException) {
            lastRetryable = e
            if (attempt == maxAttempts - 1) throw e
            Thread.sleep(400L * (attempt + 1))
        } catch (e: SocketException) {
            lastRetryable = e
            if (attempt == maxAttempts - 1) throw e
            Thread.sleep(400L * (attempt + 1))
        }
    }
    throw lastRetryable ?: IOException("Échec réseau temporaire")
}

internal fun isGenuineJsonAuthRejection(resp: Response): Boolean {
    if (resp.code != 401 && resp.code != 403) return false
    val ctype = resp.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
    val sample = runCatching { resp.peekBody(1024).string() }.getOrDefault("").trim()
    val looksJson = ctype.contains("json") || sample.startsWith("{")
    return looksJson && (sample.contains("user_info") || sample.contains("\"auth\""))
}

internal inline fun <T> executeWithUaAndTransientRetry(
    client: OkHttpClient,
    url: okhttp3.HttpUrl,
    acceptHeader: String = "application/json, */*",
    block: (Response) -> T
): T {
    for (idx in IPTV_FALLBACK_USER_AGENTS.indices) {
        val ua = IPTV_FALLBACK_USER_AGENTS[idx]
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", ua)
            .header("Accept", acceptHeader)
            .build()
        val isLast = idx == IPTV_FALLBACK_USER_AGENTS.lastIndex
        var retryNextUa = false
        val result = try {
            executeWithTransientRetry(client, req, retryServer5xx = isLast) { resp ->
                if (!isLast && !resp.isSuccessful && isUserAgentRetryableHttpCode(resp.code) && !isGenuineJsonAuthRejection(resp)) {
                    retryNextUa = true
                    null
                } else {
                    block(resp)
                }
            }
        } catch (e: UnknownHostException) {
            // User-Agent cannot change DNS resolution; stop cycling through agents.
            throw e
        }
        if (!retryNextUa && result != null) {
            return result
        }
    }
    val finalReq = Request.Builder()
        .url(url)
        .header("User-Agent", IPTV_FALLBACK_USER_AGENTS.last())
        .header("Accept", acceptHeader)
        .build()
    return executeWithTransientRetry(client, finalReq, retryServer5xx = true, block = block)
}

class XtreamClient(
    private val http: OkHttpClient = IptvNetworkPool.sharedClient
) {

    private fun clientFor(timeoutSec: Int?): OkHttpClient = IptvNetworkPool.clientFor(http, timeoutSec)

    fun buildM3uFallbackUrls(baseUrl: String, user: String, pass: String): List<String> {
        val base = normalizeBaseUrl(baseUrl)
        val u = URLEncoder.encode(sanitizeIptvCredential(user), "UTF-8")
        val p = URLEncoder.encode(sanitizeIptvCredential(pass), "UTF-8")
        return listOf(
            "$base/get.php?username=$u&password=$p&type=m3u_plus&output=m3u8",
            "$base/get.php?username=$u&password=$p&type=m3u_plus&output=ts",
            "$base/get.php?username=$u&password=$p&type=m3u"
        )
    }

    fun normalizeBaseUrl(raw: String): String {
        var trimmed = sanitizeIptvCredential(raw).substringBefore('?').substringBefore('#').trimEnd('/')
        listOf("/player_api.php", "/get.php", "/xmltv.php").forEach { suffix ->
            if (trimmed.endsWith(suffix, ignoreCase = true)) {
                trimmed = trimmed.dropLast(suffix.length).trimEnd('/')
            }
        }
        return if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "http://$trimmed"
        }
    }

    private fun apiUrl(
        baseUrl: String,
        user: String,
        pass: String,
        action: String? = null,
        extra: Map<String, String> = emptyMap()
    ): String {
        val base = normalizeBaseUrl(baseUrl)
        var effectiveUser = sanitizeIptvCredential(user)
        var effectivePass = sanitizeIptvCredential(pass)
        if (effectiveUser.isBlank() || effectivePass.isBlank()) {
            extractXtreamCredentialsFromUrl(baseUrl)?.let { (embU, embP) ->
                if (effectiveUser.isBlank()) effectiveUser = embU
                if (effectivePass.isBlank()) effectivePass = embP
            }
        }
        val u = URLEncoder.encode(effectiveUser, "UTF-8")
        val p = URLEncoder.encode(effectivePass, "UTF-8")
        val sb = StringBuilder("$base/player_api.php?username=$u&password=$p")
        if (!action.isNullOrBlank()) sb.append("&action=").append(action)
        extra.forEach { (k, v) -> sb.append("&").append(k).append("=").append(URLEncoder.encode(v, "UTF-8")) }
        return sb.toString()
    }

    private fun cleanJsonBody(raw: String): String {
        val trimmed = raw.trimStart('\uFEFF', ' ', '\n', '\r', '\t').trim()
        if (trimmed.isEmpty() || trimmed.startsWith("{") || trimmed.startsWith("[")) return trimmed
        if (trimmed.startsWith("<!doctype", ignoreCase = true) || trimmed.startsWith("<html", ignoreCase = true)) {
            return trimmed
        }
        val objIdx = trimmed.indexOf('{')
        if (objIdx in 1..8192) return trimmed.substring(objIdx)
        val arrIdx = trimmed.indexOf('[')
        if (arrIdx in 1..8192) return trimmed.substring(arrIdx)
        return trimmed
    }

    private fun parseXtreamExpiryEpoch(rawExp: String): Long? {
        val trimmed = rawExp.trim()
        if (trimmed.isEmpty() ||
            trimmed.equals("null", ignoreCase = true) ||
            trimmed.equals("unlimited", ignoreCase = true) ||
            trimmed.equals("infinite", ignoreCase = true) ||
            trimmed == "0" ||
            trimmed == "-1"
        ) {
            return null
        }
        trimmed.toLongOrNull()?.takeIf { it > 0L }?.let { return it }
        for (pattern in listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd")) {
            val parsed = runCatching { SimpleDateFormat(pattern, Locale.US).parse(trimmed) }.getOrNull()
            if (parsed != null && parsed.time > 0L) {
                return parsed.time / 1000L
            }
        }
        return null
    }

    private fun handleNonArrayCatalogResponse(resp: Response, sectionLabel: String, prefixSample: String) {
        val contentType = resp.header("Content-Type").orEmpty()
        val sample = prefixSample.trim()
        val lowerType = contentType.lowercase(Locale.ROOT)
        val lowerSample = sample.lowercase(Locale.ROOT)

        val isHtml = lowerType.contains("text/html") ||
            lowerSample.startsWith("<html") ||
            lowerSample.startsWith("<!doctype") ||
            lowerSample.contains("cloudflare") ||
            lowerSample.contains("cf-ray") ||
            lowerSample.contains("just a moment")
        if (isHtml) {
            throw IllegalStateException("Blocage HTML/WAF lors du chargement $sectionLabel (HTTP ${resp.code})")
        }
        if (sample.isBlank() || sample == "{}" || sample.equals("null", ignoreCase = true)) {
            return
        }
        val jsonObj = runCatching { JSONObject(cleanJsonBody(sample)) }.getOrNull()
        if (jsonObj != null) {
            val userInfo = jsonObj.optJSONObject("user_info")
            if (userInfo != null) {
                val authStr = userInfo.optString("auth", "").trim()
                if (userInfo.optInt("auth", -1) == 0 || authStr == "0" || authStr.equals("false", ignoreCase = true)) {
                    val msg = redactSensitiveCredentials(
                        userInfo.optString("message").ifBlank { "Identifiants refusés ($sectionLabel)" }
                    )
                    throw IptvAuthException(msg)
                }
            }
            val errMsg = jsonObj.optString("error").ifBlank { jsonObj.optString("message") }.trim()
            if (errMsg.isNotBlank()) {
                throw IllegalStateException("$sectionLabel : ${redactSensitiveCredentials(errMsg)}")
            }
        }
        val safeSample = redactSensitiveCredentials(sample).take(160)
        throw IllegalStateException("Réponse liste $sectionLabel invalide (HTTP ${resp.code}): $safeSample")
    }

    private fun openJsonArrayReader(body: okhttp3.ResponseBody?): JsonReader? {
        val stream = body?.byteStream() ?: return null
        val pushback = PushbackReader(InputStreamReader(stream, Charsets.UTF_8), 32)
        var scanned = 0
        val maxPrefixScan = 8192
        while (scanned < maxPrefixScan) {
            val ch = pushback.read()
            if (ch == -1) return null
            scanned++
            val c = ch.toChar()
            if (c == '\uFEFF' || c.isWhitespace()) continue
            if (c == '{') {
                // First non-whitespace token is a JSON object (error/auth/empty {}),
                // never scan inside it for a '[' character inside an error message.
                return null
            }
            if (c == '<') {
                // Peek the tag start to reject full HTML/WAF documents while still allowing
                // inline PHP warning/notice prefixes like "<br /><b>Warning</b>: ... [...]".
                val peekBuf = CharArray(12)
                var peekRead = 0
                while (peekRead < peekBuf.size) {
                    val p = pushback.read()
                    if (p == -1) break
                    peekBuf[peekRead++] = p.toChar()
                }
                val tagPrefix = ("<" + String(peekBuf, 0, peekRead)).lowercase(Locale.ROOT)
                val isHtmlDoc = tagPrefix.startsWith("<!doctype") ||
                    tagPrefix.startsWith("<html") ||
                    tagPrefix.startsWith("<head") ||
                    tagPrefix.startsWith("<body") ||
                    tagPrefix.startsWith("<script") ||
                    tagPrefix.startsWith("<title")
                if (isHtmlDoc) return null
                for (i in peekRead - 1 downTo 0) {
                    pushback.unread(peekBuf[i].code)
                }
                continue
            }
            if (c == '[') {
                pushback.unread(ch)
                return JsonReader(pushback).apply { isLenient = true }
            }
        }
        return null
    }

    private fun handleNonArrayCatalogResponse(resp: Response, sectionLabel: String) {
        val contentType = resp.header("Content-Type").orEmpty()
        val sample = runCatching { resp.peekBody(2048).string() }.getOrDefault("").trim()
        val lowerType = contentType.lowercase(Locale.ROOT)
        val lowerSample = sample.lowercase(Locale.ROOT)

        val isHtml = lowerType.contains("text/html") ||
            lowerSample.startsWith("<html") ||
            lowerSample.startsWith("<!doctype") ||
            lowerSample.contains("cloudflare") ||
            lowerSample.contains("cf-ray") ||
            lowerSample.contains("just a moment")
        if (isHtml) {
            throw IllegalStateException("Blocage HTML/WAF lors du chargement $sectionLabel (HTTP ${resp.code})")
        }
        if (sample.isBlank() || sample == "{}" || sample.equals("null", ignoreCase = true)) {
            return
        }
        val jsonObj = runCatching { JSONObject(cleanJsonBody(sample)) }.getOrNull()
        if (jsonObj != null) {
            val userInfo = jsonObj.optJSONObject("user_info")
            if (userInfo != null) {
                val authStr = userInfo.optString("auth", "").trim()
                if (userInfo.optInt("auth", -1) == 0 || authStr == "0" || authStr.equals("false", ignoreCase = true)) {
                    val msg = redactSensitiveCredentials(
                        userInfo.optString("message").ifBlank { "Identifiants refusés ($sectionLabel)" }
                    )
                    throw IptvAuthException(msg)
                }
            }
            val errMsg = jsonObj.optString("error").ifBlank { jsonObj.optString("message") }.trim()
            if (errMsg.isNotBlank()) {
                throw IllegalStateException("$sectionLabel : ${redactSensitiveCredentials(errMsg)}")
            }
        }
        val safeSample = redactSensitiveCredentials(sample).take(160)
        throw IllegalStateException("Réponse liste $sectionLabel invalide (HTTP ${resp.code}): $safeSample")
    }

    private fun JsonReader.readScalarAsString(): String {
        return when (peek()) {
            JsonToken.NULL -> {
                nextNull()
                ""
            }
            JsonToken.BOOLEAN -> nextBoolean().toString()
            JsonToken.NUMBER, JsonToken.STRING -> nextString()
            else -> {
                skipValue()
                ""
            }
        }
    }

    private fun JsonReader.readFirstCategoryIdFromArray(): String {
        if (peek() != JsonToken.BEGIN_ARRAY) {
            return readScalarAsString()
        }
        var first = ""
        beginArray()
        while (hasNext()) {
            val candidate = readScalarAsString().trim()
            if (first.isBlank() && candidate.isNotBlank() && candidate != "0") {
                first = candidate
            }
        }
        endArray()
        return first
    }

    private fun resolveAssetUrl(raw: String, base: String): String {
        val trimmed = raw.trim()
        return when {
            trimmed.isBlank() -> ""
            trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) -> trimmed
            trimmed.startsWith("//") -> "${base.substringBefore("://", "http")}:$trimmed"
            trimmed.startsWith("/") -> "$base$trimmed"
            else -> trimmed
        }
    }

    suspend fun authenticate(
        baseUrl: String,
        user: String,
        pass: String,
        timeoutSec: Int? = null
    ): XtreamAuthResult = withContext(Dispatchers.IO) {
        val maskedInput = redactSensitiveCredentials(baseUrl.trim())
        try {
            if (baseUrl.trim().isBlank()) {
                return@withContext XtreamAuthResult(
                    ok = false,
                    status = SubscriptionStatus.UNREACHABLE,
                    expiryEpochSeconds = null,
                    serverMessage = "URL serveur Xtream manquante ou invalide",
                    trace = IptvHttpTrace("XTREAM_AUTH", maskedInput, detailMessage = "URL vide")
                )
            }
            val url = apiUrl(baseUrl, user, pass)
            val parsedUrl = url.toHttpUrlOrNull()
            if (parsedUrl == null || parsedUrl.host.isBlank()) {
                return@withContext XtreamAuthResult(
                    ok = false,
                    status = SubscriptionStatus.UNREACHABLE,
                    expiryEpochSeconds = null,
                    serverMessage = "URL serveur Xtream invalide",
                    trace = IptvHttpTrace("XTREAM_AUTH", maskedInput, detailMessage = "URL invalide")
                )
            }

            fun parseAuthResponse(resp: Response, latencyMs: Long): XtreamAuthResult {
                if (!resp.isSuccessful) {
                    val contentType = resp.header("Content-Type").orEmpty()
                    val sample = runCatching { resp.peekBody(2048).string() }.getOrDefault("")
                    val (errStatus, errMsg) = formatHttpErrorDiagnostic("Xtream", resp.code, resp.message, contentType, sample)
                    val trace = buildResponseTrace("XTREAM_AUTH", url, resp, latencyMs, errMsg)
                    return XtreamAuthResult(
                        ok = false,
                        status = errStatus,
                        expiryEpochSeconds = null,
                        serverMessage = errMsg,
                        expiryStatus = if (errStatus == SubscriptionStatus.AUTH_FAILED) ExpiryStatus.REJECTED else ExpiryStatus.UNKNOWN,
                        trace = trace
                    )
                }
                if (resp.code == 204) {
                    val trace = buildResponseTrace("XTREAM_AUTH", url, resp, latencyMs, "HTTP 204 Empty")
                    return XtreamAuthResult(
                        ok = false,
                        status = SubscriptionStatus.ERROR,
                        expiryEpochSeconds = null,
                        serverMessage = "Réponse Xtream vide (HTTP 204)",
                        trace = trace
                    )
                }
                val body = cleanJsonBody(resp.body?.string().orEmpty())
                if (body.isBlank()) {
                    val trace = buildResponseTrace("XTREAM_AUTH", url, resp, latencyMs, "Empty body")
                    return XtreamAuthResult(
                        ok = false,
                        status = SubscriptionStatus.ERROR,
                        expiryEpochSeconds = null,
                        serverMessage = "Réponse Xtream vide",
                        trace = trace
                    )
                }
                val isHtmlDoc = body.startsWith("<!doctype", ignoreCase = true) ||
                    body.startsWith("<html", ignoreCase = true) ||
                    !body.startsWith("{")
                if (isHtmlDoc) {
                    val trace = buildResponseTrace("XTREAM_AUTH", url, resp, latencyMs, "HTML returned")
                    return XtreamAuthResult(
                        ok = false,
                        status = SubscriptionStatus.ERROR,
                        expiryEpochSeconds = null,
                        serverMessage = "Page HTML reçue au lieu d'une réponse Xtream JSON",
                        trace = trace
                    )
                }
                val root = JSONObject(body)
                val userInfo = root.optJSONObject("user_info")
                    ?: return XtreamAuthResult(
                        ok = false,
                        status = SubscriptionStatus.ERROR,
                        expiryEpochSeconds = null,
                        serverMessage = "Réponse Xtream invalide (user_info manquant)",
                        trace = buildResponseTrace("XTREAM_AUTH", url, resp, latencyMs, "Missing user_info")
                    )
                val authInt = userInfo.optInt("auth", -1)
                val authStr = userInfo.optString("auth", "").trim()
                val authOk = authInt == 1 || authStr == "1" || authStr.equals("true", ignoreCase = true)
                val rawStatus = userInfo.optString("status", "").trim().lowercase(Locale.ROOT)
                if (!authOk || rawStatus == "disabled" || rawStatus == "banned") {
                    val msg = redactSensitiveCredentials(
                        userInfo.optString("message", "Identifiants Xtream incorrects ou compte refusé")
                            .ifBlank { "Identifiants Xtream incorrects ou compte refusé" }
                    )
                    return XtreamAuthResult(
                        ok = false,
                        status = SubscriptionStatus.AUTH_FAILED,
                        expiryEpochSeconds = null,
                        serverMessage = msg,
                        expiryStatus = ExpiryStatus.REJECTED,
                        trace = buildResponseTrace("XTREAM_AUTH", url, resp, latencyMs, msg)
                    )
                }

                val expEpoch = parseXtreamExpiryEpoch(userInfo.optString("exp_date", ""))
                val nowSec = System.currentTimeMillis() / 1000L

                val formatsArr = userInfo.optJSONArray("allowed_output_formats")
                val formats = buildList {
                    if (formatsArr != null) {
                        for (i in 0 until formatsArr.length()) {
                            formatsArr.optString(i).lowercase(Locale.ROOT).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                }
                val liveExt = when {
                    formats.contains("m3u8") -> "m3u8"
                    formats.contains("ts") -> "ts"
                    formats.isNotEmpty() -> formats.first()
                    else -> "m3u8"
                }

                val serverInfo = root.optJSONObject("server_info")
                val sHost = serverInfo?.optString("url", "").orEmpty()
                val sProto = serverInfo?.optString("server_protocol", "").orEmpty()
                val sPort = serverInfo?.optString("port", "").orEmpty()
                val sTz = serverInfo?.optString("timezone", "").orEmpty()

                // Non-blocking expiry rule: expired or missing/unparseable date NEVER blocks saving or syncing
                val (computedStatus, computedExpiry) = when {
                    rawStatus == "expired" || (expEpoch != null && expEpoch < nowSec) ->
                        SubscriptionStatus.EXPIRED to ExpiryStatus.EXPIRED
                    expEpoch != null -> SubscriptionStatus.ACTIVE to ExpiryStatus.ACTIVE
                    else -> SubscriptionStatus.UNKNOWN_EXPIRY to ExpiryStatus.UNKNOWN
                }
                val message = when (computedStatus) {
                    SubscriptionStatus.EXPIRED -> "Connecté • Validité expirée (synchronisation autorisée)"
                    SubscriptionStatus.ACTIVE -> "Connecté (${userInfo.optString("status", "Active")})"
                    else -> "Connecté • Validité non précisée"
                }
                return XtreamAuthResult(
                    ok = true,
                    status = computedStatus,
                    expiryEpochSeconds = expEpoch,
                    serverMessage = message,
                    activeConnections = userInfo.optString("active_cons", ""),
                    maxConnections = userInfo.optString("max_connections", ""),
                    preferredLiveExtension = liveExt,
                    expiryStatus = computedExpiry,
                    serverHost = sHost,
                    serverProtocol = sProto,
                    serverPort = sPort,
                    serverTimezone = sTz,
                    trace = buildResponseTrace("XTREAM_AUTH", url, resp, latencyMs, message)
                )
            }

            val client = clientFor(timeoutSec)
            val t0 = System.currentTimeMillis()
            executeWithUaAndTransientRetry(client, parsedUrl) { resp ->
                parseAuthResponse(resp, System.currentTimeMillis() - t0)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val (errStatus, errMsg) = classifyIptvNetworkError(e)
            XtreamAuthResult(
                ok = false,
                status = errStatus,
                expiryEpochSeconds = null,
                serverMessage = errMsg,
                expiryStatus = if (errStatus == SubscriptionStatus.AUTH_FAILED) ExpiryStatus.REJECTED else ExpiryStatus.UNKNOWN,
                trace = IptvHttpTrace(
                    stage = "XTREAM_AUTH",
                    maskedUrl = maskedInput,
                    exceptionClass = e::class.java.simpleName,
                    detailMessage = redactSensitiveCredentials(e.localizedMessage.orEmpty().ifBlank { errMsg })
                )
            )
        }
    }

    suspend fun fetchLiveCategories(baseUrl: String, user: String, pass: String, timeoutSec: Int? = null): Map<String, String> =
        fetchCategoryMap(apiUrl(baseUrl, user, pass, "get_live_categories"), timeoutSec)

    suspend fun fetchVodCategories(baseUrl: String, user: String, pass: String, timeoutSec: Int? = null): Map<String, String> =
        fetchCategoryMap(apiUrl(baseUrl, user, pass, "get_vod_categories"), timeoutSec)

    suspend fun fetchSeriesCategories(baseUrl: String, user: String, pass: String, timeoutSec: Int? = null): Map<String, String> =
        fetchCategoryMap(apiUrl(baseUrl, user, pass, "get_series_categories"), timeoutSec, strict = false)

    private suspend fun fetchCategoryMap(
        url: String,
        timeoutSec: Int? = null,
        strict: Boolean = false
    ): Map<String, String> = withContext(Dispatchers.IO) {
        val result = LinkedHashMap<String, String>()
        val parsed = url.toHttpUrlOrNull() ?: if (strict) throw IllegalStateException("Adresse des catégories Séries invalide") else return@withContext result
        try {
            executeWithUaAndTransientRetry(clientFor(timeoutSec), parsed) { resp ->
                if (!resp.isSuccessful) {
                    if (strict) throw IllegalStateException("Catégories Séries refusées (HTTP ${resp.code})")
                    return@executeWithUaAndTransientRetry
                }
                val reader = openJsonArrayReader(resp.body) ?: run {
                    if (strict) {
                        val sample = runCatching { resp.peekBody(1024).string() }.getOrDefault("")
                            .replace(Regex("""(?i)(password|pass|token)=([^&\s]+)"""), "$1=***")
                            .take(180)
                        throw IllegalStateException("Réponse catégories Séries invalide (HTTP ${resp.code}, ${resp.header("Content-Type").orEmpty()}): ${sample.ifBlank { "JSON array absent" }}")
                    }
                    return@executeWithUaAndTransientRetry
                }
                reader.use { jr ->
                    jr.beginArray()
                    while (jr.hasNext()) {
                        if (jr.peek() != JsonToken.BEGIN_OBJECT) {
                            jr.skipValue()
                            continue
                        }
                        var id = ""
                        var name = ""
                        jr.beginObject()
                        while (jr.hasNext()) {
                            when (jr.nextName()) {
                                "category_id" -> id = jr.readScalarAsString().trim()
                                "category_name" -> name = jr.readScalarAsString().trim()
                                else -> jr.skipValue()
                            }
                        }
                        jr.endObject()
                        if (id.isNotBlank()) {
                            result[id] = name.ifBlank { "Bouquet #$id" }
                        }
                    }
                    jr.endArray()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (strict) throw e
        }
        result
    }

    private fun encodePathSegment(raw: String): String =
        URLEncoder.encode(raw, "UTF-8").replace("+", "%20")

    suspend fun fetchLiveChannelsSmartBatched(
        subId: Long,
        baseUrl: String,
        user: String,
        pass: String,
        categories: Map<String, String>,
        limit: Int? = null,
        liveExtension: String = "m3u8",
        timeoutSec: Int? = null,
        batchSize: Int = 600,
        firstBatchSize: Int = 150,
        onBatch: suspend (List<ChannelEntity>) -> Unit
    ): Pair<Int, List<String>> = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(baseUrl)
        val url = apiUrl(baseUrl, user, pass, "get_live_streams")
        val parsedUrl = url.toHttpUrlOrNull() ?: return@withContext (0 to emptyList())
        val ext = liveExtension.trim().trimStart('.').ifBlank { "m3u8" }
        val effectiveBatchSize = batchSize.coerceAtLeast(1)
        val effectiveFirstBatch = firstBatchSize.coerceIn(1, effectiveBatchSize)
        val buffer = ArrayList<ChannelEntity>(effectiveFirstBatch)
        val seenCategories = LinkedHashSet<String>()
        var total = 0
        var flushedOnce = false

        suspend fun flush(force: Boolean) {
            if (buffer.isEmpty()) return
            val threshold = if (!flushedOnce) effectiveFirstBatch else effectiveBatchSize
            if (!force && buffer.size < threshold) return
            flushedOnce = true
            val chunk = buffer.toList()
            buffer.clear()
            onBatch(chunk)
        }

        executeWithUaAndTransientRetry(clientFor(timeoutSec), parsedUrl) { resp ->
            if (isAuthHttpFailure(resp.code)) {
                val sample = runCatching { resp.peekBody(1024).string() }.getOrDefault("")
                if (isLikelyWafHtmlResponse(resp.code, resp.header("Content-Type").orEmpty(), sample)) {
                    throw IllegalStateException("Blocage WAF/Cloudflare Live TV (HTTP ${resp.code})")
                }
                throw IptvAuthException("Accès Live TV refusé (HTTP ${resp.code})")
            }
            if (!resp.isSuccessful) throw IllegalStateException(formatHttpErrorDiagnostic("Live TV", resp.code, resp.message).second)
            val prefixSample = runCatching { resp.peekBody(2048).string() }.getOrDefault("")
            val reader = openJsonArrayReader(resp.body) ?: run {
                handleNonArrayCatalogResponse(resp, "Live TV", prefixSample)
                return@executeWithUaAndTransientRetry
            }
            val encUser = encodePathSegment(user)
            val encPass = encodePathSegment(pass)
            reader.use { jr ->
                jr.beginArray()
                while (jr.hasNext()) {
                    if (total % 200 == 0) currentCoroutineContext().ensureActive()
                    if (limit != null && total >= limit) break
                    if (jr.peek() != JsonToken.BEGIN_OBJECT) {
                        jr.skipValue()
                        continue
                    }
                    var streamId = ""
                    var name = ""
                    var catId = ""
                    var catIdsFirst = ""
                    var streamIcon = ""
                    var epgChannelId = ""
                    var hasArchive = false
                    var archiveDays = 0
                    var directSource = ""
                    jr.beginObject()
                    while (jr.hasNext()) {
                        when (jr.nextName()) {
                            "stream_id" -> streamId = jr.readScalarAsString()
                            "name" -> name = jr.readScalarAsString()
                            "category_id" -> catId = jr.readScalarAsString().trim()
                            "category_ids" -> catIdsFirst = jr.readFirstCategoryIdFromArray()
                            "stream_icon" -> streamIcon = jr.readScalarAsString()
                            "epg_channel_id" -> epgChannelId = jr.readScalarAsString()
                            "tv_archive" -> hasArchive = jr.readScalarAsString() == "1"
                            "tv_archive_duration" -> archiveDays = jr.readScalarAsString().toIntOrNull() ?: 0
                            "direct_source" -> directSource = jr.readScalarAsString().trim()
                            else -> jr.skipValue()
                        }
                    }
                    jr.endObject()
                    if (streamId == "0" || streamId.isBlank()) continue
                    val effectiveCatId = catId.takeIf { it.isNotBlank() && it != "0" } ?: catIdsFirst
                    val resolvedName = name.ifBlank { "Channel $streamId" }
                    val category = categories[effectiveCatId] ?: "Live TV"
                    seenCategories.add(category)
                    val streamUrl = directSource.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                        ?: "$base/live/$encUser/$encPass/$streamId.$ext"
                    val country = extractCountryHint(resolvedName, category)
                    buffer.add(
                        ChannelEntity(
                            id = "${subId}_live_$streamId",
                            subscriptionId = subId,
                            streamId = streamId,
                            name = resolvedName,
                            streamUrl = streamUrl,
                            logoUrl = resolveAssetUrl(streamIcon, base),
                            category = category,
                            country = country,
                            bouquet = category,
                            epgChannelId = epgChannelId,
                            hasCatchup = hasArchive,
                            catchupDays = archiveDays,
                            isSport = isSportCategoryOrName(category, resolvedName),
                            isKids = isKidsCategoryOrName(category, resolvedName),
                            isAdult = isAdultCategoryOrName(category, resolvedName)
                        )
                    )
                    total++
                    flush(force = false)
                }
            }
        }
        flush(force = true)
        total to seenCategories.toList()
    }

    suspend fun fetchLiveChannels(
        subId: Long,
        baseUrl: String,
        user: String,
        pass: String,
        categories: Map<String, String>,
        limit: Int? = null,
        liveExtension: String = "m3u8",
        timeoutSec: Int? = null
    ): List<ChannelEntity> {
        val all = mutableListOf<ChannelEntity>()
        fetchLiveChannelsSmartBatched(
            subId = subId,
            baseUrl = baseUrl,
            user = user,
            pass = pass,
            categories = categories,
            limit = limit,
            liveExtension = liveExtension,
            timeoutSec = timeoutSec,
            batchSize = 800,
            firstBatchSize = 800
        ) { chunk -> all.addAll(chunk) }
        return all
    }

    suspend fun fetchMoviesBatched(
        subId: Long,
        baseUrl: String,
        user: String,
        pass: String,
        categories: Map<String, String>,
        timeoutSec: Int? = null,
        batchSize: Int = 600,
        firstBatchSize: Int = 100,
        onBatch: suspend (List<VodEntity>) -> Unit
    ): Pair<Int, List<String>> = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(baseUrl)
        val url = apiUrl(baseUrl, user, pass, "get_vod_streams")
        val parsedUrl = url.toHttpUrlOrNull() ?: return@withContext (0 to emptyList())
        val effectiveBatchSize = batchSize.coerceAtLeast(1)
        val effectiveFirstBatch = firstBatchSize.coerceIn(1, effectiveBatchSize)
        val buffer = ArrayList<VodEntity>(effectiveBatchSize.coerceAtMost(800))
        val seenCategories = LinkedHashSet<String>()
        var total = 0
        var firstFlushed = false

        suspend fun flush(force: Boolean) {
            if (buffer.isEmpty()) return
            val threshold = if (!firstFlushed) effectiveFirstBatch else effectiveBatchSize
            if (!force && buffer.size < threshold) return
            val chunk = buffer.toList()
            buffer.clear()
            firstFlushed = true
            onBatch(chunk)
        }

        executeWithUaAndTransientRetry(clientFor(timeoutSec), parsedUrl) { resp ->
            if (isAuthHttpFailure(resp.code)) {
                val sample = runCatching { resp.peekBody(1024).string() }.getOrDefault("")
                if (isLikelyWafHtmlResponse(resp.code, resp.header("Content-Type").orEmpty(), sample)) {
                    throw IllegalStateException("Blocage WAF/Cloudflare VOD (HTTP ${resp.code})")
                }
                throw IptvAuthException("Accès VOD refusé (HTTP ${resp.code})")
            }
            if (!resp.isSuccessful) throw IllegalStateException(formatHttpErrorDiagnostic("VOD", resp.code, resp.message).second)
            val prefixSample = runCatching { resp.peekBody(2048).string() }.getOrDefault("")
            val reader = openJsonArrayReader(resp.body) ?: run {
                handleNonArrayCatalogResponse(resp, "VOD", prefixSample)
                return@executeWithUaAndTransientRetry
            }
            val encUser = encodePathSegment(user)
            val encPass = encodePathSegment(pass)
            var index = 0
            reader.use { jr ->
                jr.beginArray()
                while (jr.hasNext()) {
                    if (index % 200 == 0) currentCoroutineContext().ensureActive()
                    if (jr.peek() != JsonToken.BEGIN_OBJECT) {
                        jr.skipValue()
                        continue
                    }
                    var streamId = ""
                    var rawName = ""
                    var catId = ""
                    var catIdsFirst = ""
                    var ext = "mp4"
                    var ratingStr = ""
                    var added = 0L
                    var streamIcon = ""
                    var directSource = ""
                    var plot = ""
                    var yearStr = ""
                    var rawGenre = ""
                    jr.beginObject()
                    while (jr.hasNext()) {
                        when (jr.nextName()) {
                            "stream_id" -> streamId = jr.readScalarAsString()
                            "name" -> rawName = jr.readScalarAsString()
                            "category_id" -> catId = jr.readScalarAsString().trim()
                            "category_ids" -> catIdsFirst = jr.readFirstCategoryIdFromArray()
                            "container_extension" -> ext = jr.readScalarAsString().ifBlank { "mp4" }
                            "rating" -> ratingStr = jr.readScalarAsString()
                            "added" -> added = jr.readScalarAsString().toLongOrNull() ?: 0L
                            "stream_icon" -> streamIcon = jr.readScalarAsString()
                            "direct_source" -> directSource = jr.readScalarAsString().trim()
                            "plot" -> plot = jr.readScalarAsString()
                            "year", "releaseDate", "release_date" -> if (yearStr.isBlank()) yearStr = jr.readScalarAsString() else jr.skipValue()
                            "genre" -> rawGenre = jr.readScalarAsString()
                            else -> jr.skipValue()
                        }
                    }
                    jr.endObject()
                    if (streamId == "0" || streamId.isBlank()) {
                        index++
                        continue
                    }
                    val effectiveCatId = catId.takeIf { it.isNotBlank() && it != "0" } ?: catIdsFirst
                    val title = rawName.ifBlank { "Film $streamId" }
                    val genre = categories[effectiveCatId] ?: rawGenre.ifBlank { "Cinéma" }
                    seenCategories.add(genre)
                    val streamUrl = directSource.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                        ?: "$base/movie/$encUser/$encPass/$streamId.$ext"
                    val parsedYear = Regex("""(19\d{2}|20\d{2})""").find(yearStr)?.value
                        ?: Regex("""\((19\d{2}|20\d{2})\)""").find(title)?.groupValues?.getOrNull(1)
                        ?: ""
                    buffer.add(
                        VodEntity(
                            id = "${subId}_vod_$streamId",
                            subscriptionId = subId,
                            streamId = streamId,
                            title = title,
                            description = plot,
                            genre = genre,
                            year = parsedYear,
                            posterUrl = resolveAssetUrl(streamIcon, base),
                            streamUrl = streamUrl,
                            containerExtension = ext,
                            rating = ratingStr,
                            addedTimestamp = added,
                            isPopular = (ratingStr.toDoubleOrNull() ?: 0.0) >= 7.0,
                            isRecent = index < 30,
                            isKids = isKidsCategoryOrName(genre, title),
                            isAdult = isAdultCategoryOrName(genre, title)
                        )
                    )
                    total++
                    index++
                    flush(force = false)
                }
                runCatching { jr.endArray() }
            }
        }
        flush(force = true)
        total to seenCategories.toList()
    }

    suspend fun fetchMovies(
        subId: Long,
        baseUrl: String,
        user: String,
        pass: String,
        categories: Map<String, String>,
        timeoutSec: Int? = null
    ): List<VodEntity> {
        val all = mutableListOf<VodEntity>()
        fetchMoviesBatched(subId, baseUrl, user, pass, categories, timeoutSec, batchSize = 800) { all.addAll(it) }
        return all
    }

    suspend fun fetchSeriesBatched(
        subId: Long,
        baseUrl: String,
        user: String,
        pass: String,
        categories: Map<String, String>,
        timeoutSec: Int? = null,
        batchSize: Int = 600,
        firstBatchSize: Int = 100,
        onBatch: suspend (List<SeriesEntity>) -> Unit
    ): Pair<Int, List<String>> = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(baseUrl)
        val url = apiUrl(baseUrl, user, pass, "get_series")
        val parsedUrl = url.toHttpUrlOrNull() ?: return@withContext (0 to emptyList())
        val effectiveBatchSize = batchSize.coerceAtLeast(1)
        val effectiveFirstBatch = firstBatchSize.coerceIn(1, effectiveBatchSize)
        val buffer = ArrayList<SeriesEntity>(effectiveBatchSize.coerceAtMost(800))
        val seenCategories = LinkedHashSet<String>()
        var total = 0
        var firstFlushed = false

        suspend fun flush(force: Boolean) {
            if (buffer.isEmpty()) return
            val threshold = if (!firstFlushed) effectiveFirstBatch else effectiveBatchSize
            if (!force && buffer.size < threshold) return
            val chunk = buffer.toList()
            buffer.clear()
            firstFlushed = true
            onBatch(chunk)
        }

        executeWithUaAndTransientRetry(clientFor(timeoutSec), parsedUrl) { resp ->
            if (isAuthHttpFailure(resp.code)) {
                val sample = runCatching { resp.peekBody(1024).string() }.getOrDefault("")
                if (isLikelyWafHtmlResponse(resp.code, resp.header("Content-Type").orEmpty(), sample)) {
                    throw IllegalStateException("Blocage WAF/Cloudflare Séries (HTTP ${resp.code})")
                }
                throw IptvAuthException("Accès Séries refusé (HTTP ${resp.code})")
            }
            if (!resp.isSuccessful) throw IllegalStateException(formatHttpErrorDiagnostic("Séries", resp.code, resp.message).second)
            val prefixSample = runCatching { resp.peekBody(2048).string() }.getOrDefault("")
            val reader = openJsonArrayReader(resp.body) ?: run {
                handleNonArrayCatalogResponse(resp, "Séries", prefixSample)
                return@executeWithUaAndTransientRetry
            }
            var index = 0
            reader.use { jr ->
                jr.beginArray()
                while (jr.hasNext()) {
                    if (index % 200 == 0) currentCoroutineContext().ensureActive()
                    if (jr.peek() != JsonToken.BEGIN_OBJECT) {
                        jr.skipValue()
                        continue
                    }
                    var seriesId = ""
                    var rawName = ""
                    var catId = ""
                    var catIdsFirst = ""
                    var rawGenre = ""
                    var ratingStr = ""
                    var lastMod = 0L
                    var plot = ""
                    var releaseDate = ""
                    var cover = ""
                    jr.beginObject()
                    while (jr.hasNext()) {
                        when (jr.nextName()) {
                            "series_id" -> seriesId = jr.readScalarAsString()
                            "name" -> rawName = jr.readScalarAsString()
                            "category_id" -> catId = jr.readScalarAsString().trim()
                            "category_ids" -> catIdsFirst = jr.readFirstCategoryIdFromArray()
                            "genre" -> rawGenre = jr.readScalarAsString()
                            "rating" -> ratingStr = jr.readScalarAsString()
                            "last_modified" -> lastMod = jr.readScalarAsString().toLongOrNull() ?: 0L
                            "plot" -> plot = jr.readScalarAsString()
                            "releaseDate", "release_date", "year" -> if (releaseDate.isBlank()) releaseDate = jr.readScalarAsString() else jr.skipValue()
                            "cover" -> cover = jr.readScalarAsString()
                            else -> jr.skipValue()
                        }
                    }
                    jr.endObject()
                    if (seriesId == "0" || seriesId.isBlank()) {
                        index++
                        continue
                    }
                    val effectiveCatId = catId.takeIf { it.isNotBlank() && it != "0" } ?: catIdsFirst
                    val title = rawName.ifBlank { "Série $seriesId" }
                    val genre = categories[effectiveCatId]
                        ?: rawGenre.ifBlank { "Séries" }
                    val parsedYear = Regex("""(19\d{2}|20\d{2})""").find(releaseDate)?.value
                        ?: Regex("""\((19\d{2}|20\d{2})\)""").find(title)?.groupValues?.getOrNull(1)
                        ?: ""
                    seenCategories.add(genre)
                    buffer.add(
                        SeriesEntity(
                            id = "${subId}_series_$seriesId",
                            subscriptionId = subId,
                            seriesId = seriesId,
                            title = title,
                            summary = plot,
                            genre = genre,
                            year = parsedYear,
                            posterUrl = resolveAssetUrl(cover, base),
                            rating = ratingStr,
                            lastModified = lastMod,
                            isPopular = (ratingStr.toDoubleOrNull() ?: 0.0) >= 7.0,
                            isRecent = index < 30,
                            isKids = isKidsCategoryOrName(genre, title),
                            isAdult = isAdultCategoryOrName(genre, title)
                        )
                    )
                    total++
                    index++
                    flush(force = false)
                }
                runCatching { jr.endArray() }
            }
        }
        flush(force = true)
        total to seenCategories.toList()
    }

    suspend fun fetchSeries(
        subId: Long,
        baseUrl: String,
        user: String,
        pass: String,
        categories: Map<String, String>,
        timeoutSec: Int? = null
    ): List<SeriesEntity> {
        val all = mutableListOf<SeriesEntity>()
        fetchSeriesBatched(subId, baseUrl, user, pass, categories, timeoutSec, batchSize = 800) { all.addAll(it) }
        return all
    }

    suspend fun fetchSeriesEpisodes(
        subId: Long,
        seriesDbId: String,
        seriesId: String,
        baseUrl: String,
        user: String,
        pass: String,
        timeoutSec: Int? = null
    ): List<EpisodeEntity> = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(baseUrl)
        val url = apiUrl(baseUrl, user, pass, "get_series_info", mapOf("series_id" to seriesId))
        val parsedUrl = url.toHttpUrlOrNull() ?: return@withContext emptyList()
        val episodes = mutableListOf<EpisodeEntity>()
        executeWithUaAndTransientRetry(clientFor(timeoutSec), parsedUrl) { resp ->
            if (isAuthHttpFailure(resp.code)) {
                val sample = runCatching { resp.peekBody(1024).string() }.getOrDefault("")
                if (isLikelyWafHtmlResponse(resp.code, resp.header("Content-Type").orEmpty(), sample)) {
                    throw IllegalStateException("Blocage WAF/Cloudflare Épisodes (HTTP ${resp.code})")
                }
                throw IptvAuthException("Accès épisodes refusé (HTTP ${resp.code})")
            }
            if (!resp.isSuccessful) throw IllegalStateException(formatHttpErrorDiagnostic("Épisodes", resp.code, resp.message).second)
            val rawBody = resp.body?.string().orEmpty()
            val trimmedLower = rawBody.trimStart().lowercase(Locale.ROOT)
            if (resp.header("Content-Type").orEmpty().contains("text/html", true) ||
                trimmedLower.startsWith("<!doctype") || trimmedLower.startsWith("<html")
            ) {
                throw IllegalStateException("Blocage WAF/HTML reçu lors du chargement des épisodes")
            }
            val body = cleanJsonBody(rawBody)
            if (body.isBlank() || body == "[]" || body == "{}" || body == "null") return@executeWithUaAndTransientRetry
            if (!body.trimStart().startsWith("{")) {
                throw IllegalStateException("Réponse épisodes invalide reçue du serveur")
            }
            val root = JSONObject(body)
            if (root.has("error") && !root.isNull("error") && !root.has("episodes")) {
                val errMsg = root.optCleanString("error").ifBlank { root.optCleanString("message") }.ifBlank { "erreur serveur" }
                throw IllegalStateException("Épisodes : $errMsg")
            }
            val seriesCover = resolveAssetUrl(root.optJSONObject("info")?.optCleanString("cover").orEmpty(), base)
            val encUser = encodePathSegment(user)
            val encPass = encodePathSegment(pass)

            fun appendEpisodeObject(seasonKey: String, ep: JSONObject, fallbackIndex: Int) {
                val epIdRaw = ep.optCleanString("id").trim()
                val rawDirectSource = ep.optCleanString("direct_source").trim()
                val resolvedDirectSource = if (rawDirectSource.startsWith("/") || rawDirectSource.startsWith("//")) {
                    resolveAssetUrl(rawDirectSource, base)
                } else rawDirectSource
                val hasDirectHttp = resolvedDirectSource.startsWith("http://", true) || resolvedDirectSource.startsWith("https://", true)
                if (epIdRaw.isBlank() && !hasDirectHttp) return
                val ext = ep.optCleanString("container_extension", "mp4").trim().trimStart('.').ifBlank { "mp4" }
                val seasonNum = ep.optCleanString("season").toIntOrNull()
                    ?: seasonKey.toIntOrNull()
                    ?: 1
                val safeSeason = seasonNum.coerceAtLeast(1)
                val epNum = (ep.optCleanString("episode_num").toIntOrNull() ?: (fallbackIndex + 1)).coerceAtLeast(1)
                val epId = epIdRaw.ifBlank { "s${safeSeason}e${epNum}_${resolvedDirectSource.hashCode()}" }
                val info = ep.optJSONObject("info")
                val durationSec = info?.optCleanString("duration_secs")?.toIntOrNull() ?: 0
                val streamUrl = if (hasDirectHttp) resolvedDirectSource else "$base/series/$encUser/$encPass/$epId.$ext"
                val epCover = resolveAssetUrl(info?.optCleanString("movie_image").orEmpty(), base)
                    .ifBlank { seriesCover }
                episodes.add(
                    EpisodeEntity(
                        id = "${subId}_ep_$epId",
                        seriesDbId = seriesDbId,
                        subscriptionId = subId,
                        seasonNumber = safeSeason,
                        episodeNumber = epNum,
                        title = ep.optCleanString("title", "Épisode $epNum").ifBlank { "Épisode $epNum" },
                        summary = info?.optCleanString("plot").orEmpty(),
                        durationMinutes = (durationSec / 60).coerceAtLeast(0),
                        streamUrl = streamUrl,
                        posterUrl = epCover
                    )
                )
            }

            fun appendSeasonArray(seasonKey: String, seasonArr: JSONArray) {
                for (i in 0 until seasonArr.length()) {
                    val ep = seasonArr.optJSONObject(i) ?: continue
                    appendEpisodeObject(seasonKey, ep, i)
                }
            }

            fun parseEpisodesNode(node: Any?) {
                when (node) {
                    is JSONObject -> {
                        val keys = node.keys()
                        while (keys.hasNext()) {
                            val seasonKey = keys.next()
                            when (val seasonVal = node.opt(seasonKey)) {
                                is JSONArray -> appendSeasonArray(seasonKey, seasonVal)
                                is JSONObject -> {
                                    val innerKeys = seasonVal.keys()
                                    var idx = 0
                                    while (innerKeys.hasNext()) {
                                        val epKey = innerKeys.next()
                                        seasonVal.optJSONObject(epKey)?.let { epObj ->
                                            appendEpisodeObject(seasonKey, epObj, idx++)
                                        }
                                    }
                                }
                                is String -> {
                                    val trimmedStr = seasonVal.trim()
                                    if (trimmedStr.startsWith("[")) {
                                        runCatching { appendSeasonArray(seasonKey, JSONArray(trimmedStr)) }
                                    }
                                }
                            }
                        }
                    }
                    is JSONArray -> appendSeasonArray("1", node)
                    is String -> {
                        val trimmedStr = node.trim()
                        when {
                            trimmedStr.startsWith("{") -> runCatching { parseEpisodesNode(JSONObject(trimmedStr)) }
                            trimmedStr.startsWith("[") -> runCatching { parseEpisodesNode(JSONArray(trimmedStr)) }
                        }
                    }
                }
            }

            parseEpisodesNode(root.opt("episodes"))
        }
        episodes.distinctBy { it.id }.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
    }

    suspend fun fetchShortEpgForChannel(
        subId: Long,
        channel: ChannelEntity,
        baseUrl: String,
        user: String,
        pass: String,
        timeoutSec: Int? = null
    ): List<EpgProgramEntity> = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(baseUrl)
        val url = apiUrl(baseUrl, user, pass, "get_simple_data_table", mapOf("stream_id" to channel.streamId))
        val parsedUrl = url.toHttpUrlOrNull() ?: return@withContext emptyList()
        val programs = mutableListOf<EpgProgramEntity>()
        try {
            executeWithUaAndTransientRetry(IptvNetworkPool.fastProbeClient(clientFor(timeoutSec)), parsedUrl) { resp ->
                if (!resp.isSuccessful) return@executeWithUaAndTransientRetry
                val root = JSONObject(cleanJsonBody(resp.body?.string().orEmpty()))
                val arr = root.optJSONArray("epg_listings") ?: return@executeWithUaAndTransientRetry
                val fmt = SimpleDateFormat("yyyy-MM-dd:HH-mm", Locale.US)
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val id = item.optString("id", "${channel.streamId}_$i")
                    val rawTitle = decodeBase64Safe(item.optString("title", ""))
                    val rawDesc = decodeBase64Safe(item.optString("description", ""))
                    val startSec = item.optString("start_timestamp", "0").toLongOrNull() ?: 0L
                    val stopSec = item.optString("stop_timestamp", "0").toLongOrNull() ?: 0L
                    val hasArchive = item.optInt("has_archive", 0) == 1 && channel.hasCatchup
                    val durationMin = ((stopSec - startSec).coerceAtLeast(60L) / 60L).toInt()
                    val startFormatted = fmt.format(Date(startSec * 1000L))
                    val archiveUrl = if (hasArchive && startSec > 0L) {
                        "$base/timeshift/${encodePathSegment(user)}/${encodePathSegment(pass)}/$durationMin/$startFormatted/${channel.streamId}.ts"
                    } else ""
                    programs.add(
                        EpgProgramEntity(
                            id = "${subId}_epg_${channel.streamId}_$id",
                            subscriptionId = subId,
                            channelStreamId = channel.streamId,
                            channelName = channel.name,
                            epgChannelId = channel.epgChannelId,
                            title = rawTitle.ifBlank { item.optString("title", "Programme") },
                            description = rawDesc,
                            startEpochSeconds = startSec,
                            endEpochSeconds = stopSec,
                            hasArchive = hasArchive,
                            archiveUrl = archiveUrl
                        )
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        programs
    }

    private fun decodeBase64Safe(value: String): String {
        val trimmed = value.trim()
        if (trimmed.isBlank()) return ""
        // Plain short titles like "News" or "LIVE" are valid Base64 bytes that decode into garbage.
        if (trimmed.length % 4 != 0 || trimmed.any { it.isWhitespace() && it != '\n' && it != '\r' }) {
            return value
        }
        return try {
            val decoded = android.util.Base64.decode(trimmed, android.util.Base64.NO_WRAP)
            if (decoded.isEmpty()) return value
            val text = String(decoded, Charsets.UTF_8)
            val hasControlGarbage = text.any { ch ->
                ch == '\uFFFD' || (ch.code < 0x20 && ch != '\n' && ch != '\r' && ch != '\t')
            }
            if (hasControlGarbage) value else text
        } catch (_: Exception) {
            value
        }
    }
}
