package com.example.data.iptv

import android.util.JsonReader
import android.util.JsonToken
import com.example.data.local.ChannelEntity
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
import org.json.JSONObject
import java.io.InputStreamReader
import java.io.PushbackReader
import java.net.URLEncoder
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class StalkerTestResult(
    val ok: Boolean,
    val status: SubscriptionStatus,
    val expiryStatus: ExpiryStatus = ExpiryStatus.UNKNOWN,
    val expiryEpochSeconds: Long?,
    val token: String,
    val message: String,
    val trace: IptvHttpTrace? = null,
    val sessionCookies: Map<String, String> = emptyMap(),
    val resolvedPortalUrl: String = ""
)

private data class CachedStalkerSession(
    val resolvedPortalUrl: String,
    val token: String,
    val cookies: Map<String, String>,
    val cachedAtMs: Long
)

class StalkerClient(
    private val http: OkHttpClient = IptvNetworkPool.sharedClient
) {
    private val sessionCache = ConcurrentHashMap<String, CachedStalkerSession>()

    private fun clientFor(timeoutSec: Int?): OkHttpClient = IptvNetworkPool.clientFor(http, timeoutSec)

    fun clearSessionCache() {
        sessionCache.clear()
    }

    private fun cacheKey(portalUrl: String, mac: String): String =
        "${portalUrl.trim().lowercase(Locale.ROOT)}|${normalizeMacAddress(mac)}"

    fun normalizePortalUrl(raw: String): String {
        val trimmed = raw.trim().substringBefore('?').substringBefore('#').trimEnd('/')
        val withScheme = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return when {
            withScheme.endsWith(".php", true) -> withScheme
            withScheme.endsWith("/stalker_portal/c", true) ->
                withScheme.dropLast(2) + "/server/load.php"
            withScheme.endsWith("/stalker_portal", true) ->
                "$withScheme/server/load.php"
            withScheme.endsWith("/c", true) ->
                withScheme.dropLast(2) + "/portal.php"
            else -> "$withScheme/portal.php"
        }
    }

    private fun buildCandidatePortalUrls(raw: String): List<String> {
        val primary = normalizePortalUrl(raw)
        val trimmed = raw.trim().substringBefore('?').substringBefore('#').trimEnd('/')
        val withScheme = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "http://$trimmed"
        }
        val origin = runCatching {
            val u = withScheme.toHttpUrlOrNull() ?: return@runCatching ""
            "${u.scheme}://${u.host}" + if ((u.scheme == "http" && u.port != 80) || (u.scheme == "https" && u.port != 443)) ":${u.port}" else ""
        }.getOrDefault("")
        val list = LinkedHashSet<String>()
        list.add(primary)
        if (origin.isNotBlank() && !withScheme.endsWith(".php", true)) {
            list.add("$origin/portal.php")
            list.add("$origin/stalker_portal/server/load.php")
            list.add("$origin/server/load.php")
        }
        return list.toList()
    }

    fun normalizeMacAddress(rawMac: String): String {
        val cleaned = sanitizeIptvCredential(rawMac)
            .replace(" ", "")
            .uppercase(Locale.ROOT)
        if (cleaned.matches(Regex("^[0-9A-F]{12}$"))) {
            return cleaned.chunked(2).joinToString(":")
        }
        return cleaned.replace('-', ':')
    }

    fun isValidMacAddress(rawMac: String): Boolean {
        val cleaned = sanitizeIptvCredential(rawMac).replace(" ", "")
        if (cleaned.isEmpty()) return false
        return cleaned.matches(Regex("^([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}$")) ||
            cleaned.matches(Regex("^[0-9A-Fa-f]{12}$"))
    }

    private fun extractJsonObject(raw: String): JSONObject {
        val clean = raw.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        val start = clean.indexOf('{')
        val end = clean.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return JSONObject(clean.substring(start, end + 1))
        }
        return JSONObject(clean)
    }

    private fun cleanStreamCmd(rawCmd: String, portalBaseUrl: String): String {
        var cmd = rawCmd.trim()
        listOf("ffrt ", "ffmpeg ", "auto ", "solution ").forEach { prefix ->
            if (cmd.startsWith(prefix, ignoreCase = true)) {
                cmd = cmd.substring(prefix.length).trim()
            }
        }
        if (cmd.startsWith("/") && portalBaseUrl.startsWith("http", true)) {
            val origin = portalBaseUrl.substringBefore("://") + "://" +
                portalBaseUrl.substringAfter("://").substringBefore('/')
            cmd = "$origin$cmd"
        }
        return cmd
    }

    private fun cookieHeader(mac: String, extraCookies: Map<String, String> = emptyMap()): String {
        val baseCookies = "mac=${URLEncoder.encode(normalizeMacAddress(mac), "UTF-8")}; stb_lang=fr; timezone=Europe/Paris"
        if (extraCookies.isEmpty()) return baseCookies
        val extras = extraCookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
        return "$baseCookies; $extras"
    }

    private fun extractSetCookies(resp: Response, target: MutableMap<String, String>) {
        resp.headers("Set-Cookie").forEach { header ->
            val kv = header.substringBefore(';').trim()
            val eq = kv.indexOf('=')
            if (eq > 0) {
                val k = kv.substring(0, eq).trim()
                val v = kv.substring(eq + 1).trim()
                if (k.isBlank()) return@forEach
                if (v.isBlank() || v.equals("deleted", ignoreCase = true) || v.equals("null", ignoreCase = true)) {
                    target.remove(k)
                } else {
                    target[k] = v
                }
            }
        }
    }

    private fun buildStalkerRequest(
        url: String,
        normalizedMac: String,
        base: String,
        token: String = "",
        cookies: Map<String, String> = emptyMap(),
        userAgent: String = STALKER_USER_AGENTS.first()
    ): Request {
        val builder = Request.Builder()
            .url(url)
            .header("Cookie", cookieHeader(normalizedMac, cookies))
            .header("Referer", base)
            .header("User-Agent", userAgent)
            .header("X-User-Agent", "Model: MAG250; Link: WiFi")
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        return builder.build()
    }

    private inline fun <T> executeStalkerCall(
        client: OkHttpClient,
        url: String,
        normalizedMac: String,
        base: String,
        token: String = "",
        cookies: MutableMap<String, String> = mutableMapOf(),
        block: (Response) -> T
    ): T {
        for (idx in STALKER_USER_AGENTS.indices) {
            val ua = STALKER_USER_AGENTS[idx]
            val req = buildStalkerRequest(url, normalizedMac, base, token, cookies, ua)
            val isLast = idx == STALKER_USER_AGENTS.lastIndex
            var retryNext = false
            val res = try {
                executeWithTransientRetry(client, req, retryServer5xx = isLast) { resp ->
                    extractSetCookies(resp, cookies)
                    if (!isLast && !resp.isSuccessful && (resp.code == 401 || resp.code == 403 || resp.code == 406 || resp.code == 518 || resp.code >= 600)) {
                        retryNext = true
                        @Suppress("UNCHECKED_CAST")
                        null as T
                    } else {
                        block(resp)
                    }
                }
            } catch (e: UnknownHostException) {
                // A different User-Agent cannot fix a DNS lookup failure.
                throw e
            }
            if (!retryNext) return res
        }
        val finalReq = buildStalkerRequest(url, normalizedMac, base, token, cookies, STALKER_USER_AGENTS.last())
        return executeWithTransientRetry(client, finalReq, retryServer5xx = true) { resp ->
            extractSetCookies(resp, cookies)
            block(resp)
        }
    }

    suspend fun handshakeAndProfile(portalUrl: String, mac: String, timeoutSec: Int? = null): StalkerTestResult = withContext(Dispatchers.IO) {
        try {
            if (portalUrl.trim().isBlank()) {
                return@withContext StalkerTestResult(
                    ok = false,
                    status = SubscriptionStatus.UNREACHABLE,
                    expiryStatus = ExpiryStatus.UNKNOWN,
                    expiryEpochSeconds = null,
                    token = "",
                    message = "URL du portail Stalker manquante"
                )
            }
            if (!isValidMacAddress(mac)) {
                return@withContext StalkerTestResult(
                    ok = false,
                    status = SubscriptionStatus.AUTH_FAILED,
                    expiryStatus = ExpiryStatus.REJECTED,
                    expiryEpochSeconds = null,
                    token = "",
                    message = "Adresse MAC Stalker invalide (ex: 00:1A:79:XX:XX:XX)"
                )
            }
            val normalizedMac = normalizeMacAddress(mac)
            val candidates = buildCandidatePortalUrls(portalUrl)
            var base = candidates.first()
            val sessionCookies = LinkedHashMap<String, String>()
            var token = ""
            var lastTrace: IptvHttpTrace? = null
            val client = clientFor(timeoutSec)
            var lastFailure: StalkerTestResult? = null

            for (candIdx in candidates.indices) {
                currentCoroutineContext().ensureActive()
                val candidate = candidates[candIdx]
                val handshakeUrl = "$candidate?type=stb&action=handshake&token=&JsHttpRequest=1-xml"
                val parsedHandshake = handshakeUrl.toHttpUrlOrNull() ?: continue
                val t0 = System.currentTimeMillis()
                var retryNextEndpoint = false
                val failure: StalkerTestResult? = executeStalkerCall(
                    client = client,
                    url = parsedHandshake.toString(),
                    normalizedMac = normalizedMac,
                    base = candidate,
                    cookies = sessionCookies
                ) { resp ->
                    val latency = System.currentTimeMillis() - t0
                    if (!resp.isSuccessful) {
                        if (candIdx < candidates.lastIndex && (resp.code == 404 || resp.code == 400 || resp.code == 501)) {
                            retryNextEndpoint = true
                            return@executeStalkerCall null
                        }
                        val contentType = resp.header("Content-Type").orEmpty()
                        val sample = runCatching { resp.peekBody(1024).string() }.getOrDefault("")
                        val (errStatus, errMsg) = if (isLikelyWafHtmlResponse(resp.code, contentType, sample)) {
                            SubscriptionStatus.NETWORK_ERROR to "Stalker : accès filtré par pare-feu WAF/Cloudflare (HTTP ${resp.code})"
                        } else if (isAuthHttpFailure(resp.code)) {
                            SubscriptionStatus.AUTH_FAILED to "Adresse MAC non autorisée ou accès bloqué (HTTP ${resp.code})"
                        } else {
                            formatHttpErrorDiagnostic("Stalker", resp.code, resp.message, contentType, sample)
                        }
                        return@executeStalkerCall StalkerTestResult(
                            ok = false,
                            status = errStatus,
                            expiryStatus = if (errStatus == SubscriptionStatus.AUTH_FAILED) ExpiryStatus.REJECTED else ExpiryStatus.UNKNOWN,
                            expiryEpochSeconds = null,
                            token = "",
                            message = errMsg,
                            trace = buildResponseTrace("STALKER_HANDSHAKE", handshakeUrl, resp, latency, errMsg),
                            resolvedPortalUrl = candidate
                        )
                    }
                    if (resp.code == 204) {
                        val msg = "Réponse Stalker vide (HTTP 204)"
                        return@executeStalkerCall StalkerTestResult(
                            ok = false,
                            status = SubscriptionStatus.ERROR,
                            expiryStatus = ExpiryStatus.UNKNOWN,
                            expiryEpochSeconds = null,
                            token = "",
                            message = msg,
                            trace = buildResponseTrace("STALKER_HANDSHAKE", handshakeUrl, resp, latency, msg),
                            resolvedPortalUrl = candidate
                        )
                    }
                    val rawBody = readBoundedBody(resp.body, maxBytes = 1024L * 1024L).trim()
                    if (rawBody.isBlank()) {
                        val msg = "Réponse handshake Stalker vide"
                        return@executeStalkerCall StalkerTestResult(
                            ok = false,
                            status = SubscriptionStatus.ERROR,
                            expiryStatus = ExpiryStatus.UNKNOWN,
                            expiryEpochSeconds = null,
                            token = "",
                            message = msg,
                            trace = buildResponseTrace("STALKER_HANDSHAKE", handshakeUrl, resp, latency, msg),
                            resolvedPortalUrl = candidate
                        )
                    }
                    val lowerBody = rawBody.lowercase(Locale.ROOT)
                    val isHtmlPayload = resp.header("Content-Type").orEmpty().contains("text/html", ignoreCase = true) ||
                        lowerBody.startsWith("<!doctype") || lowerBody.startsWith("<html")
                    val root = if (isHtmlPayload) null else runCatching { extractJsonObject(rawBody) }.getOrNull()
                    if (root == null) {
                        if (candIdx < candidates.lastIndex) {
                            retryNextEndpoint = true
                            return@executeStalkerCall null
                        }
                        val msg = if (isHtmlPayload) {
                            "Page HTML/WAF reçue au lieu d'une réponse Stalker JSON"
                        } else {
                            "Réponse Stalker JSON invalide"
                        }
                        return@executeStalkerCall StalkerTestResult(
                            ok = false,
                            status = if (isHtmlPayload) SubscriptionStatus.NETWORK_ERROR else SubscriptionStatus.ERROR,
                            expiryStatus = ExpiryStatus.UNKNOWN,
                            expiryEpochSeconds = null,
                            token = "",
                            message = msg,
                            trace = buildResponseTrace("STALKER_HANDSHAKE", handshakeUrl, resp, latency, msg),
                            resolvedPortalUrl = candidate
                        )
                    }
                    token = root.optJSONObject("js")?.optCleanString("token").orEmpty().trim()
                    base = candidate
                    lastTrace = buildResponseTrace("STALKER_HANDSHAKE", handshakeUrl, resp, latency, "Token=${token.isNotBlank()}")
                    null
                }
                if (failure != null) {
                    lastFailure = failure
                    if (!retryNextEndpoint) {
                        return@withContext failure
                    }
                } else if (!retryNextEndpoint) {
                    break
                }
            }

            if (token.isBlank()) {
                return@withContext lastFailure ?: StalkerTestResult(
                    ok = false,
                    status = SubscriptionStatus.AUTH_FAILED,
                    expiryStatus = ExpiryStatus.REJECTED,
                    expiryEpochSeconds = null,
                    token = "",
                    message = "Jeton Stalker non reçu (MAC refusée)",
                    trace = lastTrace?.copy(detailMessage = "Jeton Stalker non reçu (MAC refusée)"),
                    resolvedPortalUrl = base
                )
            }

            // Try fetching profile for expiry/block status without rejecting if absent or expired
            val profileUrl = "$base?type=stb&action=get_profile&JsHttpRequest=1-xml"
            var expEpoch: Long? = null
            var status = SubscriptionStatus.UNKNOWN_EXPIRY
            var expiryStatus = ExpiryStatus.UNKNOWN
            try {
                val tProf = System.currentTimeMillis()
                val profileFailure: StalkerTestResult? = executeStalkerCall(
                    client = client,
                    url = profileUrl,
                    normalizedMac = normalizedMac,
                    base = base,
                    token = token,
                    cookies = sessionCookies
                ) { resp ->
                    val profLatency = System.currentTimeMillis() - tProf
                    if (isAuthHttpFailure(resp.code)) {
                        val msg = "Profil Stalker refusé (HTTP ${resp.code})"
                        return@executeStalkerCall StalkerTestResult(
                            ok = false,
                            status = SubscriptionStatus.AUTH_FAILED,
                            expiryStatus = ExpiryStatus.REJECTED,
                            expiryEpochSeconds = null,
                            token = "",
                            message = msg,
                            trace = buildResponseTrace("STALKER_PROFILE", profileUrl, resp, profLatency, msg)
                        )
                    }
                    if (resp.isSuccessful) {
                        val js = extractJsonObject(readBoundedBody(resp.body, maxBytes = 1024L * 1024L)).optJSONObject("js")
                        val isBlocked = (js?.optInt("blocked", 0) == 1) ||
                            js?.optString("status", "").equals("blocked", ignoreCase = true) ||
                            js?.optString("status", "").equals("disabled", ignoreCase = true)
                        if (isBlocked) {
                            val msg = "Compte MAC bloqué ou désactivé sur le portail Stalker"
                            return@executeStalkerCall StalkerTestResult(
                                ok = false,
                                status = SubscriptionStatus.AUTH_FAILED,
                                expiryStatus = ExpiryStatus.REJECTED,
                                expiryEpochSeconds = null,
                                token = "",
                                message = msg,
                                trace = buildResponseTrace("STALKER_PROFILE", profileUrl, resp, profLatency, msg)
                            )
                        }
                        val expRaw = js?.optString("expire_billing_date").orEmpty().trim()
                            .ifBlank { js?.optString("tariff_expired_date").orEmpty().trim() }
                        expEpoch = parseDateToEpoch(expRaw)
                        val nowSec = System.currentTimeMillis() / 1000L
                        val exp = expEpoch
                        if (exp != null && exp < nowSec) {
                            status = SubscriptionStatus.EXPIRED
                            expiryStatus = ExpiryStatus.EXPIRED
                        } else if (exp != null) {
                            status = SubscriptionStatus.ACTIVE
                            expiryStatus = ExpiryStatus.ACTIVE
                        } else {
                            status = SubscriptionStatus.UNKNOWN_EXPIRY
                            expiryStatus = ExpiryStatus.UNKNOWN
                        }
                        lastTrace = buildResponseTrace("STALKER_PROFILE", profileUrl, resp, profLatency, "Status=${status.name}")
                    }
                    null
                }
                if (profileFailure != null) {
                    return@withContext profileFailure
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }

            val msg = when (status) {
                SubscriptionStatus.EXPIRED -> "Portail Stalker connecté • Validité expirée (synchronisation autorisée)"
                SubscriptionStatus.ACTIVE -> "Portail Stalker connecté"
                else -> "Portail Stalker connecté (validité non précisée)"
            }
            val savedCookies = sessionCookies.toMap()
            if (sessionCache.size > 16) sessionCache.clear()
            sessionCache[cacheKey(portalUrl, normalizedMac)] = CachedStalkerSession(
                resolvedPortalUrl = base,
                token = token,
                cookies = savedCookies,
                cachedAtMs = System.currentTimeMillis()
            )
            StalkerTestResult(
                ok = true,
                status = status,
                expiryStatus = expiryStatus,
                expiryEpochSeconds = expEpoch,
                token = token,
                message = msg,
                trace = lastTrace,
                sessionCookies = savedCookies,
                resolvedPortalUrl = base
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val (errStatus, errMsg) = classifyIptvNetworkError(e)
            val expSt = if (e is IptvAuthException) ExpiryStatus.REJECTED else ExpiryStatus.UNKNOWN
            StalkerTestResult(
                ok = false,
                status = errStatus,
                expiryStatus = expSt,
                expiryEpochSeconds = null,
                token = "",
                message = errMsg,
                trace = IptvHttpTrace(
                    stage = "STALKER_HANDSHAKE",
                    maskedUrl = redactSensitiveCredentials(portalUrl.trim()),
                    exceptionClass = e::class.java.simpleName,
                    detailMessage = redactSensitiveCredentials(e.localizedMessage.orEmpty().ifBlank { errMsg })
                )
            )
        }
    }

    private fun fetchCategoryOrGenresMap(
        base: String,
        normalizedMac: String,
        token: String,
        client: OkHttpClient,
        type: String,
        action: String,
        cookies: MutableMap<String, String> = mutableMapOf()
    ): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        runCatching {
            val url = "$base?type=$type&action=$action&JsHttpRequest=1-xml"
            executeStalkerCall(client, url, normalizedMac, base, token, cookies) { resp ->
                if (!resp.isSuccessful) return@executeStalkerCall
                val rawBody = readBoundedBody(resp.body, maxBytes = 4L * 1024L * 1024L).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
                val arr = if (rawBody.startsWith("[")) {
                    org.json.JSONArray(rawBody)
                } else {
                    extractJsonObject(rawBody).optJSONArray("js")
                } ?: return@executeStalkerCall
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val id = item.optString("id").trim()
                    val title = item.optString("title").ifBlank { item.optString("alias") }.trim()
                    if (id.isNotBlank()) {
                        result[id] = title.ifBlank { "Catégorie #$id" }
                    }
                }
            }
        }
        return result
    }

    suspend fun fetchAllCategories(
        portalUrl: String,
        mac: String,
        token: String,
        timeoutSec: Int? = null,
        initialCookies: Map<String, String> = emptyMap()
    ): Triple<Map<String, String>, Map<String, String>, Map<String, String>> = withContext(Dispatchers.IO) {
        val normalizedMac = normalizeMacAddress(mac)
        val base = normalizePortalUrl(portalUrl)
        val client = clientFor(timeoutSec)
        val cookies = LinkedHashMap<String, String>(initialCookies)
        val liveGenres = fetchCategoryOrGenresMap(base, normalizedMac, token, client, "itv", "get_genres", cookies)
        val vodCats = fetchCategoryOrGenresMap(base, normalizedMac, token, client, "vod", "get_categories", cookies)
        val seriesCats = fetchCategoryOrGenresMap(base, normalizedMac, token, client, "series", "get_categories", cookies)
        Triple(liveGenres, vodCats, seriesCats)
    }

    suspend fun fetchItvChannelsBatched(
        subId: Long,
        portalUrl: String,
        mac: String,
        token: String,
        limit: Int? = null,
        timeoutSec: Int? = null,
        preloadedGenres: Map<String, String>? = null,
        initialCookies: Map<String, String> = emptyMap(),
        batchSize: Int = 250,
        onBatch: suspend (List<ChannelEntity>) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val normalizedMac = normalizeMacAddress(mac)
        val base = normalizePortalUrl(portalUrl)
        val client = clientFor(timeoutSec)
        val cookies = LinkedHashMap<String, String>(initialCookies)
        val genres = preloadedGenres ?: fetchCategoryOrGenresMap(base, normalizedMac, token, client, "itv", "get_genres", cookies)
        val seenIds = HashSet<String>(1024)
        val buffer = ArrayList<ChannelEntity>(batchSize.coerceIn(50, 500))
        var total = 0

        suspend fun flush(force: Boolean) {
            if (buffer.isEmpty()) return
            if (!force && buffer.size < batchSize) return
            val chunk = buffer.toList()
            buffer.clear()
            onBatch(chunk)
        }

        fun addChannelObj(id: String, name: String, rawCmd: String, logo: String, genreId: String): Boolean {
            if (limit != null && total >= limit) return false
            if (id.isBlank() || !seenIds.add(id)) return false
            val cmd = cleanStreamCmd(rawCmd, base)
            if (cmd.isBlank()) return false
            val category = genres[genreId] ?: "Stalker Live"
            buffer.add(
                ChannelEntity(
                    id = "${subId}_live_$id",
                    subscriptionId = subId,
                    streamId = id,
                    name = name.ifBlank { "TV $id" },
                    streamUrl = cmd,
                    logoUrl = logo,
                    category = category,
                    bouquet = category,
                    country = extractCountryHint(name, category),
                    isSport = isSportCategoryOrName(category, name),
                    isKids = isKidsCategoryOrName(category, name),
                    isAdult = isAdultCategoryOrName(category, name)
                )
            )
            total++
            return true
        }

        suspend fun streamAllChannelsFromResponse(resp: Response): Boolean {
            val body = resp.body ?: return false
            val pushback = PushbackReader(InputStreamReader(body.byteStream(), Charsets.UTF_8), 16)
            var foundAny = false
            return runCatching {
                JsonReader(pushback).use { jr ->
                    jr.isLenient = true
                    if (jr.peek() != JsonToken.BEGIN_OBJECT) return@runCatching false
                    jr.beginObject()
                    while (jr.hasNext()) {
                        if (jr.nextName() == "js" && jr.peek() == JsonToken.BEGIN_OBJECT) {
                            jr.beginObject()
                            while (jr.hasNext()) {
                                if (jr.nextName() == "data" && jr.peek() == JsonToken.BEGIN_ARRAY) {
                                    jr.beginArray()
                                    while (jr.hasNext()) {
                                        if (total % 200 == 0) currentCoroutineContext().ensureActive()
                                        if (limit != null && total >= limit) {
                                            jr.skipValue()
                                            continue
                                        }
                                        if (jr.peek() != JsonToken.BEGIN_OBJECT) {
                                            jr.skipValue()
                                            continue
                                        }
                                        var id = ""
                                        var name = ""
                                        var cmd = ""
                                        var logo = ""
                                        var genreId = ""
                                        jr.beginObject()
                                        while (jr.hasNext()) {
                                            when (jr.nextName()) {
                                                "id" -> id = if (jr.peek() == JsonToken.NULL) { jr.nextNull(); "" } else jr.nextString()
                                                "name" -> name = if (jr.peek() == JsonToken.NULL) { jr.nextNull(); "" } else jr.nextString()
                                                "cmd" -> cmd = if (jr.peek() == JsonToken.NULL) { jr.nextNull(); "" } else jr.nextString()
                                                "logo" -> logo = if (jr.peek() == JsonToken.NULL) { jr.nextNull(); "" } else jr.nextString()
                                                "tv_genre_id" -> genreId = if (jr.peek() == JsonToken.NULL) { jr.nextNull(); "" } else jr.nextString()
                                                else -> jr.skipValue()
                                            }
                                        }
                                        jr.endObject()
                                        if (addChannelObj(id, name, cmd, logo, genreId)) {
                                            foundAny = true
                                            flush(force = false)
                                        }
                                    }
                                    jr.endArray()
                                } else {
                                    jr.skipValue()
                                }
                            }
                            jr.endObject()
                        } else {
                            jr.skipValue()
                        }
                    }
                    jr.endObject()
                }
                foundAny
            }.getOrDefault(false)
        }

        val allUrl = "$base?type=itv&action=get_all_channels&JsHttpRequest=1-xml"
        var tryOrderedListFallback = false
        executeStalkerCall(client, allUrl, normalizedMac, base, token, cookies) { resp ->
            if (!resp.isSuccessful) {
                val contentType = resp.header("Content-Type").orEmpty()
                val sample = runCatching { resp.peekBody(1024).string() }.getOrDefault("")
                if (resp.code == 404 || resp.code == 400 || resp.code == 501) {
                    tryOrderedListFallback = true
                    return@executeStalkerCall
                }
                val (errStatus, errMsg) = formatHttpErrorDiagnostic("Stalker Live", resp.code, resp.message, contentType, sample)
                if (errStatus == SubscriptionStatus.AUTH_FAILED) throw IptvAuthException(errMsg)
                throw IllegalStateException(errMsg)
            }
            val parsedOk = streamAllChannelsFromResponse(resp)
            if (!parsedOk && total == 0) {
                tryOrderedListFallback = true
            }
        }
        flush(force = true)

        if (tryOrderedListFallback && total == 0) {
            var page = 1
            val seenPageFingerprints = HashSet<String>()
            while (limit == null || total < limit) {
                currentCoroutineContext().ensureActive()
                val pageUrl = "$base?type=itv&action=get_ordered_list&p=$page&JsHttpRequest=1-xml"
                var shouldContinue = false
                try {
                    executeStalkerCall(client, pageUrl, normalizedMac, base, token, cookies) { resp ->
                        if (!resp.isSuccessful) {
                            val contentType = resp.header("Content-Type").orEmpty()
                            val sample = runCatching { resp.peekBody(1024).string() }.getOrDefault("")
                            val (errStatus, errMsg) = formatHttpErrorDiagnostic("Stalker Live", resp.code, resp.message, contentType, sample)
                            if (errStatus == SubscriptionStatus.AUTH_FAILED) throw IptvAuthException(errMsg)
                            if (page == 1) throw IllegalStateException(errMsg)
                            return@executeStalkerCall
                        }
                        val rawBody = readBoundedBody(resp.body)
                        val lower = rawBody.trimStart().lowercase(Locale.ROOT)
                        if (resp.header("Content-Type").orEmpty().contains("text/html", true) ||
                            lower.startsWith("<!doctype") || lower.startsWith("<html")
                        ) {
                            if (page == 1) throw IllegalStateException("Stalker Live : page HTML/WAF reçue au lieu de JSON")
                            return@executeStalkerCall
                        }
                        val rootObj = extractJsonObject(rawBody)
                        val js = rootObj.optJSONObject("js") ?: run {
                            if (page == 1 && rootObj.has("error")) {
                                val snippet = extractSafeErrorSnippet(resp.header("Content-Type").orEmpty(), rawBody)
                                throw IllegalStateException("Stalker Live : erreur serveur${if (snippet.isNotBlank()) " — $snippet" else ""}")
                            }
                            return@executeStalkerCall
                        }
                        val totalItems = js.optInt("total_items", -1)
                        val data = js.optJSONArray("data") ?: return@executeStalkerCall
                        if (data.length() == 0) return@executeStalkerCall
                        val fingerprint = buildPageFingerprint(data)
                        if (!seenPageFingerprints.add(fingerprint)) return@executeStalkerCall
                        var added = 0
                        for (i in 0 until data.length()) {
                            val obj = data.optJSONObject(i) ?: continue
                            if (addChannelObj(
                                    id = obj.optString("id"),
                                    name = obj.optString("name", "TV"),
                                    rawCmd = obj.optString("cmd", ""),
                                    logo = obj.optString("logo", ""),
                                    genreId = obj.optString("tv_genre_id", "")
                                )
                            ) added++
                        }
                        shouldContinue = added > 0 &&
                            (limit == null || total < limit) &&
                            (totalItems <= 0 || seenIds.size < totalItems)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IptvAuthException) {
                    throw e
                } catch (e: Exception) {
                    if (page == 1 || total == 0) throw e
                    shouldContinue = false
                }
                flush(force = true)
                if (!shouldContinue) break
                page++
            }
        }
        flush(force = true)
        total
    }

    suspend fun fetchItvChannels(
        subId: Long,
        portalUrl: String,
        mac: String,
        token: String,
        limit: Int? = null,
        timeoutSec: Int? = null,
        initialCookies: Map<String, String> = emptyMap(),
        preloadedGenres: Map<String, String>? = null
    ): List<ChannelEntity> {
        val channels = mutableListOf<ChannelEntity>()
        fetchItvChannelsBatched(
            subId = subId,
            portalUrl = portalUrl,
            mac = mac,
            token = token,
            limit = limit,
            timeoutSec = timeoutSec,
            preloadedGenres = preloadedGenres,
            initialCookies = initialCookies
        ) { chunk -> channels.addAll(chunk) }
        return channels
    }

    private fun buildPageFingerprint(data: org.json.JSONArray): String {
        val len = data.length()
        val firstId = data.optJSONObject(0)?.optString("id").orEmpty()
        val lastId = data.optJSONObject((len - 1).coerceAtLeast(0))?.optString("id").orEmpty()
        return "$len:$firstId:$lastId"
    }

    private fun resolveStalkerAssetUrl(raw: String, portalBaseUrl: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank() || trimmed.equals("null", ignoreCase = true)) return ""
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed
        }
        val origin = runCatching {
            val uri = java.net.URI(portalBaseUrl)
            if (uri.scheme != null && uri.host != null) {
                val portPart = if (uri.port > 0) ":${uri.port}" else ""
                "${uri.scheme}://${uri.host}$portPart"
            } else ""
        }.getOrDefault("")
        if (origin.isBlank()) return trimmed
        return when {
            trimmed.startsWith("//") -> "${origin.substringBefore("://")}:$trimmed"
            trimmed.startsWith("/") -> "$origin$trimmed"
            else -> "$origin/$trimmed"
        }
    }

    private fun readBoundedBody(body: okhttp3.ResponseBody?, maxBytes: Long = 12L * 1024L * 1024L): String {
        if (body == null) return ""
        val declared = body.contentLength()
        if (declared > maxBytes) {
            throw IllegalStateException("Réponse Stalker trop volumineuse (${declared / (1024 * 1024)} Mo)")
        }
        val src = body.source()
        src.request(maxBytes + 1)
        val available = src.buffer.size
        val toRead = available.coerceAtMost(maxBytes)
        return src.buffer.readUtf8(toRead)
    }

    suspend fun fetchVodBatched(
        subId: Long,
        portalUrl: String,
        mac: String,
        token: String,
        timeoutSec: Int? = null,
        preloadedCategories: Map<String, String>? = null,
        initialCookies: Map<String, String> = emptyMap(),
        onBatch: suspend (List<VodEntity>) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val normalizedMac = normalizeMacAddress(mac)
        val base = normalizePortalUrl(portalUrl)
        val client = clientFor(timeoutSec)
        val cookies = LinkedHashMap<String, String>(initialCookies)
        val vodCats = preloadedCategories ?: fetchCategoryOrGenresMap(base, normalizedMac, token, client, "vod", "get_categories", cookies)
        val seenIds = HashSet<String>(512)
        val seenPageFingerprints = HashSet<String>()
        var total = 0
        var page = 1
        var retriedPage = -1
        var maxPageItems = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            val url = "$base?type=vod&action=get_ordered_list&p=$page&JsHttpRequest=1-xml"
            var shouldContinue = false
            var retrySamePage = false
            val pageItems = mutableListOf<VodEntity>()
            try {
                executeStalkerCall(client, url, normalizedMac, base, token, cookies) { resp ->
                    if (!resp.isSuccessful) {
                        val contentType = resp.header("Content-Type").orEmpty()
                        val sample = runCatching { resp.peekBody(1024).string() }.getOrDefault("")
                        val (errStatus, errMsg) = formatHttpErrorDiagnostic("Stalker VOD", resp.code, resp.message, contentType, sample)
                        if (errStatus == SubscriptionStatus.AUTH_FAILED) throw IptvAuthException(errMsg)
                        if (page == 1 || total == 0) {
                            throw IllegalStateException(errMsg)
                        }
                        if (retriedPage != page) {
                            retriedPage = page
                            retrySamePage = true
                        }
                        return@executeStalkerCall
                    }
                    val rawVodBody = readBoundedBody(resp.body)
                    val lowerVod = rawVodBody.trimStart().lowercase(Locale.ROOT)
                    if (resp.header("Content-Type").orEmpty().contains("text/html", true) ||
                        lowerVod.startsWith("<!doctype") || lowerVod.startsWith("<html")
                    ) {
                        if (page == 1 || total == 0) throw IllegalStateException("Stalker VOD : page HTML/WAF reçue au lieu de JSON")
                        return@executeStalkerCall
                    }
                    val rootVod = extractJsonObject(rawVodBody)
                    val js = rootVod.optJSONObject("js") ?: run {
                        if ((page == 1 || total == 0) && rootVod.has("error")) {
                            val snippet = extractSafeErrorSnippet(resp.header("Content-Type").orEmpty(), rawVodBody)
                            throw IllegalStateException("Stalker VOD : erreur serveur${if (snippet.isNotBlank()) " — $snippet" else ""}")
                        }
                        return@executeStalkerCall
                    }
                    val totalItems = js.optString("total_items", "").trim().toIntOrNull() ?: js.optInt("total_items", -1)
                    val data = js.optJSONArray("data") ?: return@executeStalkerCall
                    if (data.length() == 0) return@executeStalkerCall
                    val fingerprint = buildPageFingerprint(data)
                    if (!seenPageFingerprints.add(fingerprint)) return@executeStalkerCall
                    for (i in 0 until data.length()) {
                        val obj = data.optJSONObject(i) ?: continue
                        val id = obj.optCleanString("id").trim()
                        if (id.isBlank() || !seenIds.add(id)) continue
                        val title = obj.optCleanString("name", "Film $id").ifBlank { "Film $id" }
                        val cmd = cleanStreamCmd(obj.optCleanString("cmd"), base)
                        if (cmd.isBlank()) continue
                        val catId = obj.optCleanString("category_id").trim()
                        val genre = vodCats[catId]
                            ?: obj.optCleanString("genres_str").trim().ifBlank { "Cinéma" }
                        val parsedYear = Regex("""(19\d{2}|20\d{2})""").find(obj.optCleanString("year"))?.value.orEmpty()
                        pageItems.add(
                            VodEntity(
                                id = "${subId}_vod_$id",
                                subscriptionId = subId,
                                streamId = id,
                                title = title,
                                description = obj.optCleanString("description"),
                                genre = genre,
                                year = parsedYear,
                                posterUrl = resolveStalkerAssetUrl(obj.optCleanString("screenshot_uri"), base),
                                streamUrl = cmd,
                                isRecent = total < 20,
                                isKids = isKidsCategoryOrName(genre, title),
                                isAdult = isAdultCategoryOrName(genre, title)
                            )
                        )
                        total++
                    }
                    if (data.length() > maxPageItems) maxPageItems = data.length()
                    shouldContinue = data.length() > 0 && (totalItems <= 0 || (page * maxPageItems) < totalItems || seenIds.size < totalItems)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IptvAuthException) {
                throw e
            } catch (e: Exception) {
                if (page == 1 || total == 0) throw e
                if (retriedPage != page) {
                    retriedPage = page
                    retrySamePage = true
                } else {
                    shouldContinue = false
                }
            }
            if (retrySamePage) {
                continue
            }
            if (pageItems.isNotEmpty()) {
                onBatch(pageItems)
            }
            if (!shouldContinue) break
            page++
        }
        total
    }

    suspend fun fetchVod(
        subId: Long,
        portalUrl: String,
        mac: String,
        token: String,
        timeoutSec: Int? = null,
        initialCookies: Map<String, String> = emptyMap()
    ): List<VodEntity> {
        val movies = mutableListOf<VodEntity>()
        fetchVodBatched(subId, portalUrl, mac, token, timeoutSec, initialCookies = initialCookies) { movies.addAll(it) }
        return movies
    }

    suspend fun fetchSeriesBatched(
        subId: Long,
        portalUrl: String,
        mac: String,
        token: String,
        timeoutSec: Int? = null,
        preloadedCategories: Map<String, String>? = null,
        initialCookies: Map<String, String> = emptyMap(),
        onBatch: suspend (List<SeriesEntity>) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val normalizedMac = normalizeMacAddress(mac)
        val base = normalizePortalUrl(portalUrl)
        val client = clientFor(timeoutSec)
        val cookies = LinkedHashMap<String, String>(initialCookies)
        val seriesCats = preloadedCategories ?: fetchCategoryOrGenresMap(base, normalizedMac, token, client, "series", "get_categories", cookies)
        val seenIds = HashSet<String>(512)
        val seenPageFingerprints = HashSet<String>()
        var total = 0
        var page = 1
        var retriedPage = -1
        var maxPageItems = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            val url = "$base?type=series&action=get_ordered_list&p=$page&JsHttpRequest=1-xml"
            var shouldContinue = false
            var retrySamePage = false
            val pageItems = mutableListOf<SeriesEntity>()
            try {
                executeStalkerCall(client, url, normalizedMac, base, token, cookies) { resp ->
                    if (!resp.isSuccessful) {
                        val contentType = resp.header("Content-Type").orEmpty()
                        val sample = runCatching { resp.peekBody(1024).string() }.getOrDefault("")
                        val (errStatus, errMsg) = formatHttpErrorDiagnostic("Stalker Séries", resp.code, resp.message, contentType, sample)
                        if (errStatus == SubscriptionStatus.AUTH_FAILED) throw IptvAuthException(errMsg)
                        if (page == 1 || total == 0) {
                            throw IllegalStateException(errMsg)
                        }
                        if (retriedPage != page) {
                            retriedPage = page
                            retrySamePage = true
                        }
                        return@executeStalkerCall
                    }
                    val rawSerBody = readBoundedBody(resp.body)
                    val lowerSer = rawSerBody.trimStart().lowercase(Locale.ROOT)
                    if (resp.header("Content-Type").orEmpty().contains("text/html", true) ||
                        lowerSer.startsWith("<!doctype") || lowerSer.startsWith("<html")
                    ) {
                        if (page == 1 || total == 0) throw IllegalStateException("Stalker Séries : page HTML/WAF reçue au lieu de JSON")
                        return@executeStalkerCall
                    }
                    val rootSer = extractJsonObject(rawSerBody)
                    val js = rootSer.optJSONObject("js") ?: run {
                        if ((page == 1 || total == 0) && rootSer.has("error")) {
                            val snippet = extractSafeErrorSnippet(resp.header("Content-Type").orEmpty(), rawSerBody)
                            throw IllegalStateException("Stalker Séries : erreur serveur${if (snippet.isNotBlank()) " — $snippet" else ""}")
                        }
                        return@executeStalkerCall
                    }
                    val totalItems = js.optString("total_items", "").trim().toIntOrNull() ?: js.optInt("total_items", -1)
                    val data = js.optJSONArray("data") ?: return@executeStalkerCall
                    if (data.length() == 0) return@executeStalkerCall
                    val fingerprint = buildPageFingerprint(data)
                    if (!seenPageFingerprints.add(fingerprint)) return@executeStalkerCall
                    for (i in 0 until data.length()) {
                        val obj = data.optJSONObject(i) ?: continue
                        val id = obj.optCleanString("id").trim()
                        if (id.isBlank() || !seenIds.add(id)) continue
                        val title = obj.optCleanString("name", "Série $id").ifBlank { "Série $id" }
                        val catId = obj.optCleanString("category_id").trim()
                        val genre = seriesCats[catId]
                            ?: obj.optCleanString("genres_str").trim().ifBlank { "Séries" }
                        val parsedYear = Regex("""(19\d{2}|20\d{2})""").find(obj.optCleanString("year"))?.value.orEmpty()
                        pageItems.add(
                            SeriesEntity(
                                id = "${subId}_series_$id",
                                subscriptionId = subId,
                                seriesId = id,
                                title = title,
                                summary = obj.optCleanString("description"),
                                genre = genre,
                                year = parsedYear,
                                posterUrl = resolveStalkerAssetUrl(obj.optCleanString("screenshot_uri"), base),
                                isRecent = total < 20,
                                isKids = isKidsCategoryOrName(genre, title),
                                isAdult = isAdultCategoryOrName(genre, title)
                            )
                        )
                        total++
                    }
                    if (data.length() > maxPageItems) maxPageItems = data.length()
                    shouldContinue = data.length() > 0 && (totalItems <= 0 || (page * maxPageItems) < totalItems || seenIds.size < totalItems)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IptvAuthException) {
                throw e
            } catch (e: Exception) {
                if (page == 1 || total == 0) throw e
                if (retriedPage != page) {
                    retriedPage = page
                    retrySamePage = true
                } else {
                    shouldContinue = false
                }
            }
            if (retrySamePage) {
                continue
            }
            if (pageItems.isNotEmpty()) {
                onBatch(pageItems)
            }
            if (!shouldContinue) break
            page++
        }
        total
    }

    suspend fun fetchSeries(
        subId: Long,
        portalUrl: String,
        mac: String,
        token: String,
        timeoutSec: Int? = null,
        initialCookies: Map<String, String> = emptyMap()
    ): List<SeriesEntity> {
        val series = mutableListOf<SeriesEntity>()
        fetchSeriesBatched(subId, portalUrl, mac, token, timeoutSec, initialCookies = initialCookies) { series.addAll(it) }
        return series
    }

    suspend fun fetchSeriesEpisodes(
        subId: Long,
        seriesDbId: String,
        seriesId: String,
        portalUrl: String,
        mac: String,
        token: String,
        timeoutSec: Int? = null,
        initialCookies: Map<String, String> = emptyMap()
    ): List<EpisodeEntity> = withContext(Dispatchers.IO) {
        val base = normalizePortalUrl(portalUrl)
        val normalizedMac = normalizeMacAddress(mac)
        val client = clientFor(timeoutSec)
        val cachedSession = sessionCache[cacheKey(portalUrl, normalizedMac)]
        val cookies = LinkedHashMap<String, String>(
            if (initialCookies.isNotEmpty()) initialCookies else cachedSession?.cookies.orEmpty()
        )
        val episodes = mutableListOf<EpisodeEntity>()
        val seenEpisodeIds = HashSet<String>()
        val seenRootFingerprints = HashSet<String>()
        var rootPage = 1
        var retriedRootPage = -1
        while (true) {
            currentCoroutineContext().ensureActive()
            val url = "$base?type=series&action=get_ordered_list&movie_id=${URLEncoder.encode(seriesId, "UTF-8")}&p=$rootPage&JsHttpRequest=1-xml"
            var shouldContinueRoot = false
            var retrySameRoot = false
            executeStalkerCall(client, url, normalizedMac, base, token, cookies) { resp ->
                if (isAuthHttpFailure(resp.code)) throw IptvAuthException("Accès Stalker Épisodes refusé (HTTP ${resp.code})")
                if (!resp.isSuccessful) {
                    if (rootPage == 1 && episodes.isEmpty()) {
                        throw IllegalStateException(formatHttpErrorDiagnostic("Stalker Épisodes", resp.code, resp.message).second)
                    }
                    if (retriedRootPage != rootPage) {
                        retriedRootPage = rootPage
                        retrySameRoot = true
                    }
                    return@executeStalkerCall
                }
                val rawEpBody = readBoundedBody(resp.body)
                val lowerEp = rawEpBody.trimStart().lowercase(Locale.ROOT)
                if (resp.header("Content-Type").orEmpty().contains("text/html", true) ||
                    lowerEp.startsWith("<!doctype") || lowerEp.startsWith("<html")
                ) {
                    if (rootPage == 1 && episodes.isEmpty()) {
                        throw IllegalStateException("Stalker Épisodes : page HTML/WAF reçue au lieu de JSON")
                    }
                    return@executeStalkerCall
                }
                val js = extractJsonObject(rawEpBody).optJSONObject("js") ?: return@executeStalkerCall
                val totalRootItems = js.optString("total_items", "").trim().toIntOrNull() ?: js.optInt("total_items", -1)
                val data = js.optJSONArray("data") ?: return@executeStalkerCall
                if (data.length() == 0) return@executeStalkerCall
                if (!seenRootFingerprints.add(buildPageFingerprint(data))) return@executeStalkerCall

                val beforeCount = episodes.size
                for (i in 0 until data.length()) {
                    val obj = data.optJSONObject(i) ?: continue
                    val isSeasonContainer = obj.optInt("is_season", 0) == 1 || obj.has("series")
                    val seasonNum = obj.optInt("season_number", (rootPage - 1) * 14 + i + 1).coerceAtLeast(1)
                    if (isSeasonContainer && obj.has("series")) {
                        val seasonId = obj.optString("id")
                        val epArray = obj.optJSONArray("series")
                        val seasonEps = mutableListOf<EpisodeEntity>()
                        val seenSeasonFingerprints = HashSet<String>()
                        var seasonPage = 1
                        var retriedSeasonPage = -1
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val seasonReqUrl = "$base?type=series&action=get_ordered_list&movie_id=${URLEncoder.encode(seriesId, "UTF-8")}&season_id=${URLEncoder.encode(seasonId, "UTF-8")}&p=$seasonPage&JsHttpRequest=1-xml"
                            var shouldContinueSeason = false
                            var retrySameSeason = false
                            val okSeasonCall = runCatching {
                                executeStalkerCall(client, seasonReqUrl, normalizedMac, base, token, cookies) { sResp ->
                                    if (isAuthHttpFailure(sResp.code)) {
                                        throw IptvAuthException("Token Stalker expiré pendant chargement saison (HTTP ${sResp.code})")
                                    }
                                    if (!sResp.isSuccessful) {
                                        if (seasonPage > 1 && retriedSeasonPage != seasonPage) {
                                            retriedSeasonPage = seasonPage
                                            retrySameSeason = true
                                        }
                                        return@executeStalkerCall
                                    }
                                    val sJs = extractJsonObject(readBoundedBody(sResp.body)).optJSONObject("js") ?: return@executeStalkerCall
                                    val sTotal = sJs.optCleanString("total_items").trim().toIntOrNull() ?: sJs.optInt("total_items", -1)
                                    val sData = sJs.optJSONArray("data") ?: return@executeStalkerCall
                                    if (sData.length() == 0) return@executeStalkerCall
                                    if (!seenSeasonFingerprints.add(buildPageFingerprint(sData))) return@executeStalkerCall
                                    var addedInSeasonPage = 0
                                    for (j in 0 until sData.length()) {
                                        val epObj = sData.optJSONObject(j) ?: continue
                                        val epId = epObj.optCleanString("id").ifBlank { "${seasonId}_${seasonPage}_$j" }
                                        val cmd = cleanStreamCmd(epObj.optCleanString("cmd"), base)
                                        val rowId = "${subId}_ep_${seriesId}_${seasonNum}_$epId"
                                        if (cmd.isNotBlank() && seenEpisodeIds.add(rowId)) {
                                            seasonEps.add(
                                                EpisodeEntity(
                                                    id = rowId,
                                                    seriesDbId = seriesDbId,
                                                    subscriptionId = subId,
                                                    seasonNumber = seasonNum,
                                                    episodeNumber = epObj.optCleanString("series_number").toIntOrNull() ?: (seasonEps.size + 1),
                                                    title = epObj.optCleanString("name", "Épisode ${seasonEps.size + 1}").ifBlank { "Épisode ${seasonEps.size + 1}" },
                                                    streamUrl = cmd,
                                                    posterUrl = resolveStalkerAssetUrl(epObj.optCleanString("screenshot_uri"), base)
                                                )
                                            )
                                            addedInSeasonPage++
                                        }
                                    }
                                    shouldContinueSeason = sData.length() > 0 && (sTotal <= 0 || seasonEps.size < sTotal) && (addedInSeasonPage > 0 || sTotal > 0)
                                }
                            }.onFailure { err ->
                                if (err is IptvAuthException || err is CancellationException) throw err
                            }.isSuccess
                            if (retrySameSeason) continue
                            if (!okSeasonCall || !shouldContinueSeason) break
                            seasonPage++
                        }
                        if (seasonEps.isNotEmpty()) {
                            episodes.addAll(seasonEps)
                        } else if (epArray != null) {
                            val baseCmd = cleanStreamCmd(obj.optString("cmd", ""), base)
                            for (j in 0 until epArray.length()) {
                                val epNum = epArray.optInt(j, j + 1)
                                val rowId = "${subId}_ep_${seriesId}_${seasonNum}_$epNum"
                                if (baseCmd.isNotBlank() && seenEpisodeIds.add(rowId)) {
                                    episodes.add(
                                        EpisodeEntity(
                                            id = rowId,
                                            seriesDbId = seriesDbId,
                                            subscriptionId = subId,
                                            seasonNumber = seasonNum,
                                            episodeNumber = epNum,
                                            title = "S$seasonNum • Épisode $epNum",
                                            streamUrl = baseCmd,
                                            posterUrl = resolveStalkerAssetUrl(obj.optString("screenshot_uri", ""), base)
                                        )
                                    )
                                }
                            }
                        }
                    } else {
                        val epId = obj.optString("id").ifBlank { "${rootPage}_$i" }
                        val cmd = cleanStreamCmd(obj.optString("cmd", ""), base)
                        val rowId = "${subId}_ep_${seriesId}_$epId"
                        if (cmd.isNotBlank() && seenEpisodeIds.add(rowId)) {
                            episodes.add(
                                EpisodeEntity(
                                    id = rowId,
                                    seriesDbId = seriesDbId,
                                    subscriptionId = subId,
                                    seasonNumber = obj.optInt("season_number", 1).coerceAtLeast(1),
                                    episodeNumber = obj.optInt("series_number", episodes.size + 1).coerceAtLeast(1),
                                    title = obj.optString("name", "Épisode ${episodes.size + 1}"),
                                    streamUrl = cmd,
                                    posterUrl = resolveStalkerAssetUrl(obj.optString("screenshot_uri", ""), base)
                                )
                            )
                        }
                    }
                }
                val addedRoot = episodes.size - beforeCount
                shouldContinueRoot = addedRoot > 0 && (totalRootItems <= 0 || episodes.size < totalRootItems)
            }
            if (retrySameRoot) continue
            if (!shouldContinueRoot) break
            rootPage++
        }
        episodes.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
    }

    suspend fun resolvePlayableUrlIfNeeded(
        portalUrl: String,
        mac: String,
        rawCmd: String,
        mediaType: String,
        timeoutSec: Int? = null
    ): String = resolvePlayableTargetWithHeaders(portalUrl, mac, rawCmd, mediaType, timeoutSec).first

    suspend fun resolvePlayableTargetWithHeaders(
        portalUrl: String,
        mac: String,
        rawCmd: String,
        mediaType: String,
        timeoutSec: Int? = null
    ): Pair<String, Map<String, String>> = withContext(Dispatchers.IO) {
        val trimmed = rawCmd.trim()
        val normalizedMac = normalizeMacAddress(mac)
        val key = cacheKey(portalUrl, normalizedMac)
        val cached = sessionCache[key]?.takeIf { System.currentTimeMillis() - it.cachedAtMs < 600_000L }
        val auth = if (cached != null) {
            StalkerTestResult(
                ok = true,
                status = SubscriptionStatus.UNKNOWN_EXPIRY,
                expiryEpochSeconds = null,
                token = cached.token,
                message = "cached",
                sessionCookies = cached.cookies,
                resolvedPortalUrl = cached.resolvedPortalUrl
            )
        } else {
            handshakeAndProfile(portalUrl, mac, timeoutSec)
        }
        val base = auth.resolvedPortalUrl.ifBlank { normalizePortalUrl(portalUrl) }
        val sessionCookies = auth.sessionCookies.toMutableMap()
        val lower = trimmed.lowercase(Locale.ROOT)
        val needsCreateLink = lower.contains("localhost") ||
            lower.contains("127.0.0.1") ||
            lower.contains("/ch/") ||
            (!lower.startsWith("http://") && !lower.startsWith("https://"))

        var activeAuth = auth
        var resolvedBase = base
        var activeCookies = sessionCookies
        val resolvedUrl = if (needsCreateLink && activeAuth.ok && activeAuth.token.isNotBlank()) {
            val client = clientFor(timeoutSec)
            val stalkerType = when (mediaType.uppercase(Locale.ROOT)) {
                "VOD", "SERIES", "EPISODE" -> "vod"
                else -> "itv"
            }
            val cmdParam = URLEncoder.encode(trimmed, "UTF-8")
            suspend fun requestLink(tok: String, basePortal: String): String {
                val linkUrl = "$basePortal?type=$stalkerType&action=create_link&cmd=$cmdParam&JsHttpRequest=1-xml"
                return executeStalkerCall(client, linkUrl, normalizedMac, basePortal, tok, activeCookies) { resp ->
                    if (isAuthHttpFailure(resp.code)) {
                        throw IptvAuthException("Token Stalker expiré (HTTP ${resp.code})")
                    }
                    if (!resp.isSuccessful) return@executeStalkerCall trimmed
                    val jsObj = extractJsonObject(readBoundedBody(resp.body)).optJSONObject("js")
                    val cmd = jsObj?.optCleanString("cmd").orEmpty()
                    val cleaned = cleanStreamCmd(cmd, basePortal)
                    if (cleaned.startsWith("http://", true) || cleaned.startsWith("https://", true)) {
                        cleaned
                    } else if (cached != null) {
                        throw IptvAuthException("Lien Stalker vide — rafraîchissement du jeton requis")
                    } else {
                        trimmed
                    }
                }
            }
            runCatching {
                requestLink(activeAuth.token, resolvedBase)
            }.recoverCatching { err ->
                if (err is IptvAuthException && cached != null) {
                    val refreshed = handshakeAndProfile(portalUrl, mac, timeoutSec)
                    if (refreshed.ok && refreshed.token.isNotBlank()) {
                        activeAuth = refreshed
                        resolvedBase = refreshed.resolvedPortalUrl.ifBlank { resolvedBase }
                        activeCookies = refreshed.sessionCookies.toMutableMap()
                        return@recoverCatching requestLink(refreshed.token, resolvedBase)
                    }
                }
                trimmed
            }.getOrDefault(trimmed)
        } else {
            trimmed
        }

        val headers = buildMap {
            put("Referer", resolvedBase)
            put("Cookie", cookieHeader(normalizedMac, activeCookies))
            put("X-User-Agent", "Model: MAG250; Link: WiFi")
            if (activeAuth.token.isNotBlank()) {
                put("Authorization", "Bearer ${activeAuth.token}")
            }
        }
        resolvedUrl to headers
    }

    private fun parseDateToEpoch(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isBlank() ||
            trimmed == "0000-00-00" ||
            trimmed == "0" ||
            trimmed == "-1" ||
            trimmed.equals("null", true) ||
            trimmed.equals("unlimited", true) ||
            trimmed.equals("infinite", true)
        ) return null
        val formats = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd")
        for (pattern in formats) {
            try {
                val date = SimpleDateFormat(pattern, Locale.US).parse(trimmed)
                if (date != null) return date.time / 1000L
            } catch (_: Exception) {
            }
        }
        return trimmed.toLongOrNull()?.takeIf { it > 0L }
    }

    companion object {
        private val STALKER_USER_AGENTS = listOf(
            "Mozilla/5.0 (QtEmbedded; U; Linux; C) MAG200 stbapp",
            "VLC/3.0.20 LibVLC/3.0.20",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36"
        )
    }
}
