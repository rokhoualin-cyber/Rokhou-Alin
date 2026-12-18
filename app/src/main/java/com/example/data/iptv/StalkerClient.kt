package com.example.data.iptv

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
import java.net.URLEncoder
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

data class StalkerTestResult(
    val ok: Boolean,
    val status: SubscriptionStatus,
    val expiryStatus: ExpiryStatus = ExpiryStatus.UNKNOWN,
    val expiryEpochSeconds: Long?,
    val token: String,
    val message: String,
    val trace: IptvHttpTrace? = null,
    val sessionCookies: Map<String, String> = emptyMap()
)

class StalkerClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(240, TimeUnit.SECONDS)
        .callTimeout(600, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private fun clientFor(timeoutSec: Int?): OkHttpClient {
        val sec = timeoutSec?.coerceIn(15, 120)?.toLong() ?: return http
        return http.newBuilder()
            .connectTimeout(maxOf(sec, 30L), TimeUnit.SECONDS)
            .readTimeout(maxOf(sec * 4L, 240L), TimeUnit.SECONDS)
            .callTimeout(maxOf(sec * 10L, 600L), TimeUnit.SECONDS)
            .build()
    }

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

    fun normalizeMacAddress(rawMac: String): String {
        val cleaned = rawMac.trim().uppercase(Locale.ROOT)
        if (cleaned.matches(Regex("^[0-9A-F]{12}$"))) {
            return cleaned.chunked(2).joinToString(":")
        }
        return cleaned.replace('-', ':')
    }

    fun isValidMacAddress(rawMac: String): Boolean {
        val cleaned = rawMac.trim()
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
                if (k.isNotBlank() && v.isNotBlank()) target[k] = v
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
                executeWithTransientRetry(client, req) { resp ->
                    extractSetCookies(resp, cookies)
                    if (!isLast && !resp.isSuccessful && (resp.code == 406 || resp.code == 518 || resp.code >= 600)) {
                        retryNext = true
                        null
                    } else {
                        block(resp)
                    }
                }
            } catch (e: UnknownHostException) {
                // A different User-Agent cannot fix a DNS lookup failure.
                throw e
            }
            if (!retryNext && res != null) return res
        }
        val finalReq = buildStalkerRequest(url, normalizedMac, base, token, cookies, STALKER_USER_AGENTS.last())
        return executeWithTransientRetry(client, finalReq) { resp ->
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
            val base = normalizePortalUrl(portalUrl)
            val handshakeUrl = "$base?type=stb&action=handshake&token=&JsHttpRequest=1-xml"
            val parsedHandshake = handshakeUrl.toHttpUrlOrNull()
                ?: return@withContext StalkerTestResult(false, SubscriptionStatus.UNREACHABLE, ExpiryStatus.UNKNOWN, null, "", "URL portail Stalker invalide")

            val sessionCookies = LinkedHashMap<String, String>()
            var token = ""
            var lastTrace: IptvHttpTrace? = null
            val client = clientFor(timeoutSec)
            val t0 = System.currentTimeMillis()
            val handshakeEarlyFailure: StalkerTestResult? = executeStalkerCall(
                client = client,
                url = parsedHandshake.toString(),
                normalizedMac = normalizedMac,
                base = base,
                cookies = sessionCookies
            ) { resp ->
                val latency = System.currentTimeMillis() - t0
                if (isAuthHttpFailure(resp.code)) {
                    val msg = "Adresse MAC non autorisée ou accès bloqué (HTTP ${resp.code})"
                    return@executeStalkerCall StalkerTestResult(
                        ok = false,
                        status = SubscriptionStatus.AUTH_FAILED,
                        expiryStatus = ExpiryStatus.REJECTED,
                        expiryEpochSeconds = null,
                        token = "",
                        message = msg,
                        trace = buildResponseTrace("STALKER_HANDSHAKE", handshakeUrl, resp, latency, msg)
                    )
                }
                if (!resp.isSuccessful) {
                    val (errStatus, errMsg) = formatHttpErrorDiagnostic("Stalker", resp.code, resp.message)
                    return@executeStalkerCall StalkerTestResult(
                        ok = false,
                        status = errStatus,
                        expiryStatus = ExpiryStatus.UNKNOWN,
                        expiryEpochSeconds = null,
                        token = "",
                        message = errMsg,
                        trace = buildResponseTrace("STALKER_HANDSHAKE", handshakeUrl, resp, latency, errMsg)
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
                        trace = buildResponseTrace("STALKER_HANDSHAKE", handshakeUrl, resp, latency, msg)
                    )
                }
                val rawBody = resp.body?.string().orEmpty().trim()
                if (rawBody.isBlank()) {
                    val msg = "Réponse handshake Stalker vide"
                    return@executeStalkerCall StalkerTestResult(
                        ok = false,
                        status = SubscriptionStatus.ERROR,
                        expiryStatus = ExpiryStatus.UNKNOWN,
                        expiryEpochSeconds = null,
                        token = "",
                        message = msg,
                        trace = buildResponseTrace("STALKER_HANDSHAKE", handshakeUrl, resp, latency, msg)
                    )
                }
                val root = extractJsonObject(rawBody)
                token = root.optJSONObject("js")?.optString("token").orEmpty()
                lastTrace = buildResponseTrace("STALKER_HANDSHAKE", handshakeUrl, resp, latency, "Token=${token.isNotBlank()}")
                null
            }
            if (handshakeEarlyFailure != null) {
                return@withContext handshakeEarlyFailure
            }

            if (token.isBlank()) {
                val msg = "Jeton Stalker non reçu (MAC refusée)"
                return@withContext StalkerTestResult(
                    ok = false,
                    status = SubscriptionStatus.AUTH_FAILED,
                    expiryStatus = ExpiryStatus.REJECTED,
                    expiryEpochSeconds = null,
                    token = "",
                    message = msg,
                    trace = lastTrace?.copy(detailMessage = msg)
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
                        val js = extractJsonObject(resp.body?.string().orEmpty()).optJSONObject("js")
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
            StalkerTestResult(
                ok = true,
                status = status,
                expiryStatus = expiryStatus,
                expiryEpochSeconds = expEpoch,
                token = token,
                message = msg,
                trace = lastTrace,
                sessionCookies = sessionCookies.toMap()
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
                val rawBody = resp.body?.string().orEmpty().trimStart('\uFEFF', ' ', '\n', '\r', '\t')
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
        timeoutSec: Int? = null
    ): Triple<Map<String, String>, Map<String, String>, Map<String, String>> = withContext(Dispatchers.IO) {
        val normalizedMac = normalizeMacAddress(mac)
        val base = normalizePortalUrl(portalUrl)
        val client = clientFor(timeoutSec)
        val liveGenres = fetchCategoryOrGenresMap(base, normalizedMac, token, client, "itv", "get_genres")
        val vodCats = fetchCategoryOrGenresMap(base, normalizedMac, token, client, "vod", "get_categories")
        val seriesCats = fetchCategoryOrGenresMap(base, normalizedMac, token, client, "series", "get_categories")
        Triple(liveGenres, vodCats, seriesCats)
    }

    suspend fun fetchItvChannels(subId: Long, portalUrl: String, mac: String, token: String, limit: Int? = null, timeoutSec: Int? = null): List<ChannelEntity> =
        withContext(Dispatchers.IO) {
            val normalizedMac = normalizeMacAddress(mac)
            val base = normalizePortalUrl(portalUrl)
            val client = clientFor(timeoutSec)
            val cookies = LinkedHashMap<String, String>()
            val genres = fetchCategoryOrGenresMap(base, normalizedMac, token, client, "itv", "get_genres", cookies)
            val channels = mutableListOf<ChannelEntity>()
            val seenIds = mutableSetOf<String>()

            fun parseItvArray(data: org.json.JSONArray, maxCount: Int?): Int {
                var added = 0
                for (i in 0 until data.length()) {
                    if (maxCount != null && channels.size >= maxCount) break
                    val obj = data.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    if (id.isBlank() || !seenIds.add(id)) continue
                    val name = obj.optString("name", "TV $id")
                    val cmd = cleanStreamCmd(obj.optString("cmd", ""), base)
                    if (cmd.isBlank()) continue
                    val genreId = obj.optString("tv_genre_id", "")
                    val category = genres[genreId] ?: "Stalker Live"
                    channels.add(
                        ChannelEntity(
                            id = "${subId}_live_$id",
                            subscriptionId = subId,
                            streamId = id,
                            name = name,
                            streamUrl = cmd,
                            logoUrl = obj.optString("logo", ""),
                            category = category,
                            bouquet = category,
                            country = extractCountryHint(name, category),
                            isSport = isSportCategoryOrName(category, name),
                            isKids = isKidsCategoryOrName(category, name),
                            isAdult = isAdultCategoryOrName(category, name)
                        )
                    )
                    added++
                }
                return added
            }

            val allUrl = "$base?type=itv&action=get_all_channels&JsHttpRequest=1-xml"
            var tryOrderedListFallback = false
            executeStalkerCall(client, allUrl, normalizedMac, base, token, cookies) { resp ->
                if (isAuthHttpFailure(resp.code)) throw IptvAuthException("Accès Stalker Live refusé (HTTP ${resp.code})")
                if (!resp.isSuccessful) {
                    if (resp.code == 404 || resp.code == 400 || resp.code == 501) {
                        tryOrderedListFallback = true
                        return@executeStalkerCall
                    }
                    throw IllegalStateException(formatHttpErrorDiagnostic("Stalker Live", resp.code, resp.message).second)
                }
                val data = extractJsonObject(resp.body?.string().orEmpty()).optJSONObject("js")?.optJSONArray("data")
                if (data == null || data.length() == 0) {
                    tryOrderedListFallback = true
                } else {
                    parseItvArray(data, limit)
                }
            }

            if (tryOrderedListFallback && channels.isEmpty()) {
                var page = 1
                val seenPageFingerprints = HashSet<String>()
                while (limit == null || channels.size < limit) {
                    currentCoroutineContext().ensureActive()
                    val pageUrl = "$base?type=itv&action=get_ordered_list&p=$page&JsHttpRequest=1-xml"
                    var shouldContinue = false
                    try {
                        executeStalkerCall(client, pageUrl, normalizedMac, base, token, cookies) { resp ->
                            if (isAuthHttpFailure(resp.code)) throw IptvAuthException("Accès Stalker Live refusé (HTTP ${resp.code})")
                            if (!resp.isSuccessful) {
                                if (page == 1) {
                                    throw IllegalStateException(formatHttpErrorDiagnostic("Stalker Live", resp.code, resp.message).second)
                                }
                                return@executeStalkerCall
                            }
                            val js = extractJsonObject(resp.body?.string().orEmpty()).optJSONObject("js") ?: return@executeStalkerCall
                            val totalItems = js.optInt("total_items", -1)
                            val data = js.optJSONArray("data") ?: return@executeStalkerCall
                            if (data.length() == 0) return@executeStalkerCall
                            val fingerprint = buildPageFingerprint(data)
                            if (!seenPageFingerprints.add(fingerprint)) return@executeStalkerCall
                            val added = parseItvArray(data, limit)
                            shouldContinue = added > 0 &&
                                (limit == null || channels.size < limit) &&
                                (totalItems <= 0 || seenIds.size < totalItems)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IptvAuthException) {
                        throw e
                    } catch (e: Exception) {
                        if (page == 1 || channels.isEmpty()) throw e
                        shouldContinue = false
                    }
                    if (!shouldContinue) break
                    page++
                }
            }
            channels
        }

    private fun buildPageFingerprint(data: org.json.JSONArray): String {
        val len = data.length()
        val firstId = data.optJSONObject(0)?.optString("id").orEmpty()
        val lastId = data.optJSONObject((len - 1).coerceAtLeast(0))?.optString("id").orEmpty()
        return "$len:$firstId:$lastId"
    }

    suspend fun fetchVod(subId: Long, portalUrl: String, mac: String, token: String, timeoutSec: Int? = null): List<VodEntity> =
        withContext(Dispatchers.IO) {
            val normalizedMac = normalizeMacAddress(mac)
            val base = normalizePortalUrl(portalUrl)
            val client = clientFor(timeoutSec)
            val cookies = LinkedHashMap<String, String>()
            val vodCats = fetchCategoryOrGenresMap(base, normalizedMac, token, client, "vod", "get_categories", cookies)
            val movies = mutableListOf<VodEntity>()
            val seenIds = mutableSetOf<String>()
            val seenPageFingerprints = HashSet<String>()
            var page = 1
            while (true) {
                currentCoroutineContext().ensureActive()
                val url = "$base?type=vod&action=get_ordered_list&p=$page&JsHttpRequest=1-xml"
                var shouldContinue = false
                try {
                    executeStalkerCall(client, url, normalizedMac, base, token, cookies) { resp ->
                        if (isAuthHttpFailure(resp.code)) throw IptvAuthException("Accès Stalker VOD refusé (HTTP ${resp.code})")
                        if (!resp.isSuccessful) {
                            if (page == 1 || movies.isEmpty()) {
                                throw IllegalStateException(formatHttpErrorDiagnostic("Stalker VOD", resp.code, resp.message).second)
                            }
                            return@executeStalkerCall
                        }
                        val js = extractJsonObject(resp.body?.string().orEmpty()).optJSONObject("js") ?: return@executeStalkerCall
                        val totalItems = js.optInt("total_items", -1)
                        val data = js.optJSONArray("data") ?: return@executeStalkerCall
                        if (data.length() == 0) return@executeStalkerCall
                        val fingerprint = buildPageFingerprint(data)
                        if (!seenPageFingerprints.add(fingerprint)) return@executeStalkerCall
                        var addedOnPage = 0
                        for (i in 0 until data.length()) {
                            val obj = data.optJSONObject(i) ?: continue
                            val id = obj.optString("id")
                            if (id.isBlank() || !seenIds.add(id)) continue
                            val title = obj.optString("name", "Film $id")
                            val cmd = cleanStreamCmd(obj.optString("cmd", ""), base)
                            if (cmd.isBlank()) continue
                            val catId = obj.optString("category_id", "").trim()
                            val genre = vodCats[catId]
                                ?: obj.optString("genres_str", "").trim().ifBlank { "Cinéma" }
                            movies.add(
                                VodEntity(
                                    id = "${subId}_vod_$id",
                                    subscriptionId = subId,
                                    streamId = id,
                                    title = title,
                                    description = obj.optString("description", ""),
                                    genre = genre,
                                    year = obj.optString("year", ""),
                                    posterUrl = obj.optString("screenshot_uri", ""),
                                    streamUrl = cmd,
                                    isRecent = movies.size < 20,
                                    isKids = isKidsCategoryOrName(genre, title),
                                    isAdult = isAdultCategoryOrName(genre, title)
                                )
                            )
                            addedOnPage++
                        }
                        shouldContinue = addedOnPage > 0 && (totalItems <= 0 || seenIds.size < totalItems)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IptvAuthException) {
                    throw e
                } catch (e: Exception) {
                    if (page == 1 || movies.isEmpty()) throw e
                    shouldContinue = false
                }
                if (!shouldContinue) break
                page++
            }
            movies
        }

    suspend fun fetchSeries(subId: Long, portalUrl: String, mac: String, token: String, timeoutSec: Int? = null): List<SeriesEntity> =
        withContext(Dispatchers.IO) {
            val normalizedMac = normalizeMacAddress(mac)
            val base = normalizePortalUrl(portalUrl)
            val client = clientFor(timeoutSec)
            val cookies = LinkedHashMap<String, String>()
            val seriesCats = fetchCategoryOrGenresMap(base, normalizedMac, token, client, "series", "get_categories", cookies)
            val series = mutableListOf<SeriesEntity>()
            val seenIds = mutableSetOf<String>()
            val seenPageFingerprints = HashSet<String>()
            var page = 1
            while (true) {
                currentCoroutineContext().ensureActive()
                val url = "$base?type=series&action=get_ordered_list&p=$page&JsHttpRequest=1-xml"
                var shouldContinue = false
                try {
                    executeStalkerCall(client, url, normalizedMac, base, token, cookies) { resp ->
                        if (isAuthHttpFailure(resp.code)) throw IptvAuthException("Accès Stalker Séries refusé (HTTP ${resp.code})")
                        if (!resp.isSuccessful) {
                            if (page == 1 || series.isEmpty()) {
                                throw IllegalStateException(formatHttpErrorDiagnostic("Stalker Séries", resp.code, resp.message).second)
                            }
                            return@executeStalkerCall
                        }
                        val js = extractJsonObject(resp.body?.string().orEmpty()).optJSONObject("js") ?: return@executeStalkerCall
                        val totalItems = js.optInt("total_items", -1)
                        val data = js.optJSONArray("data") ?: return@executeStalkerCall
                        if (data.length() == 0) return@executeStalkerCall
                        val fingerprint = buildPageFingerprint(data)
                        if (!seenPageFingerprints.add(fingerprint)) return@executeStalkerCall
                        var addedOnPage = 0
                        for (i in 0 until data.length()) {
                            val obj = data.optJSONObject(i) ?: continue
                            val id = obj.optString("id")
                            if (id.isBlank() || !seenIds.add(id)) continue
                            val title = obj.optString("name", "Série $id")
                            val catId = obj.optString("category_id", "").trim()
                            val genre = seriesCats[catId]
                                ?: obj.optString("genres_str", "").trim().ifBlank { "Séries" }
                            series.add(
                                SeriesEntity(
                                    id = "${subId}_series_$id",
                                    subscriptionId = subId,
                                    seriesId = id,
                                    title = title,
                                    summary = obj.optString("description", ""),
                                    genre = genre,
                                    year = obj.optString("year", ""),
                                    posterUrl = obj.optString("screenshot_uri", ""),
                                    isRecent = series.size < 20,
                                    isKids = isKidsCategoryOrName(genre, title),
                                    isAdult = isAdultCategoryOrName(genre, title)
                                )
                            )
                            addedOnPage++
                        }
                        shouldContinue = addedOnPage > 0 && (totalItems <= 0 || seenIds.size < totalItems)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IptvAuthException) {
                    throw e
                } catch (e: Exception) {
                    if (page == 1 || series.isEmpty()) throw e
                    shouldContinue = false
                }
                if (!shouldContinue) break
                page++
            }
            series
        }

    suspend fun fetchSeriesEpisodes(
        subId: Long,
        seriesDbId: String,
        seriesId: String,
        portalUrl: String,
        mac: String,
        token: String,
        timeoutSec: Int? = null
    ): List<EpisodeEntity> = withContext(Dispatchers.IO) {
        val base = normalizePortalUrl(portalUrl)
        val normalizedMac = normalizeMacAddress(mac)
        val client = clientFor(timeoutSec)
        val cookies = LinkedHashMap<String, String>()
        val episodes = mutableListOf<EpisodeEntity>()
        val seenEpisodeIds = HashSet<String>()
        val seenRootFingerprints = HashSet<String>()
        var rootPage = 1
        while (true) {
            currentCoroutineContext().ensureActive()
            val url = "$base?type=series&action=get_ordered_list&movie_id=${URLEncoder.encode(seriesId, "UTF-8")}&p=$rootPage&JsHttpRequest=1-xml"
            var shouldContinueRoot = false
            executeStalkerCall(client, url, normalizedMac, base, token, cookies) { resp ->
                if (isAuthHttpFailure(resp.code)) throw IptvAuthException("Accès Stalker Épisodes refusé (HTTP ${resp.code})")
                if (!resp.isSuccessful) {
                    if (rootPage == 1 && episodes.isEmpty()) {
                        throw IllegalStateException(formatHttpErrorDiagnostic("Stalker Épisodes", resp.code, resp.message).second)
                    }
                    return@executeStalkerCall
                }
                val js = extractJsonObject(resp.body?.string().orEmpty()).optJSONObject("js") ?: return@executeStalkerCall
                val totalRootItems = js.optInt("total_items", -1)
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
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val seasonReqUrl = "$base?type=series&action=get_ordered_list&movie_id=${URLEncoder.encode(seriesId, "UTF-8")}&season_id=${URLEncoder.encode(seasonId, "UTF-8")}&p=$seasonPage&JsHttpRequest=1-xml"
                            var shouldContinueSeason = false
                            val okSeasonCall = runCatching {
                                executeStalkerCall(client, seasonReqUrl, normalizedMac, base, token, cookies) { sResp ->
                                    if (!sResp.isSuccessful) return@executeStalkerCall
                                    val sJs = extractJsonObject(sResp.body?.string().orEmpty()).optJSONObject("js") ?: return@executeStalkerCall
                                    val sTotal = sJs.optInt("total_items", -1)
                                    val sData = sJs.optJSONArray("data") ?: return@executeStalkerCall
                                    if (sData.length() == 0) return@executeStalkerCall
                                    if (!seenSeasonFingerprints.add(buildPageFingerprint(sData))) return@executeStalkerCall
                                    var addedInSeasonPage = 0
                                    for (j in 0 until sData.length()) {
                                        val epObj = sData.optJSONObject(j) ?: continue
                                        val epId = epObj.optString("id").ifBlank { "${seasonId}_${seasonPage}_$j" }
                                        val cmd = cleanStreamCmd(epObj.optString("cmd", ""), base)
                                        val rowId = "${subId}_ep_${seriesId}_${seasonNum}_$epId"
                                        if (cmd.isNotBlank() && seenEpisodeIds.add(rowId)) {
                                            seasonEps.add(
                                                EpisodeEntity(
                                                    id = rowId,
                                                    seriesDbId = seriesDbId,
                                                    subscriptionId = subId,
                                                    seasonNumber = seasonNum,
                                                    episodeNumber = epObj.optInt("series_number", seasonEps.size + 1),
                                                    title = epObj.optString("name", "Épisode ${seasonEps.size + 1}"),
                                                    streamUrl = cmd,
                                                    posterUrl = epObj.optString("screenshot_uri", "")
                                                )
                                            )
                                            addedInSeasonPage++
                                        }
                                    }
                                    shouldContinueSeason = addedInSeasonPage > 0 && (sTotal <= 0 || seasonEps.size < sTotal)
                                }
                            }.isSuccess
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
                                            posterUrl = obj.optString("screenshot_uri", "")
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
                                    posterUrl = obj.optString("screenshot_uri", "")
                                )
                            )
                        }
                    }
                }
                val addedRoot = episodes.size - beforeCount
                shouldContinueRoot = addedRoot > 0 && (totalRootItems <= 0 || episodes.size < totalRootItems)
            }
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
        val base = normalizePortalUrl(portalUrl)
        val auth = handshakeAndProfile(portalUrl, mac, timeoutSec)
        val sessionCookies = auth.sessionCookies.toMutableMap()
        val lower = trimmed.lowercase(Locale.ROOT)
        val needsCreateLink = lower.contains("localhost") ||
            lower.contains("127.0.0.1") ||
            lower.contains("/ch/") ||
            (!lower.startsWith("http://") && !lower.startsWith("https://"))

        val resolvedUrl = if (needsCreateLink && auth.ok && auth.token.isNotBlank()) {
            val client = clientFor(timeoutSec)
            val stalkerType = when (mediaType.uppercase(Locale.ROOT)) {
                "VOD", "SERIES", "EPISODE" -> "vod"
                else -> "itv"
            }
            val cmdParam = URLEncoder.encode(trimmed, "UTF-8")
            val linkUrl = "$base?type=$stalkerType&action=create_link&cmd=$cmdParam&JsHttpRequest=1-xml"
            runCatching {
                executeStalkerCall(client, linkUrl, normalizedMac, base, auth.token, sessionCookies) { resp ->
                    if (!resp.isSuccessful) return@executeStalkerCall trimmed
                    val cmd = extractJsonObject(resp.body?.string().orEmpty())
                        .optJSONObject("js")
                        ?.optString("cmd")
                        .orEmpty()
                    val cleaned = cleanStreamCmd(cmd, base)
                    if (cleaned.startsWith("http://", true) || cleaned.startsWith("https://", true)) cleaned else trimmed
                }
            }.getOrDefault(trimmed)
        } else {
            trimmed
        }

        val headers = buildMap {
            put("Referer", base)
            put("Cookie", cookieHeader(normalizedMac, sessionCookies))
            put("X-User-Agent", "Model: MAG250; Link: WiFi")
            if (auth.token.isNotBlank()) {
                put("Authorization", "Bearer ${auth.token}")
            }
        }
        resolvedUrl to headers
    }

    private fun parseDateToEpoch(raw: String): Long? {
        if (raw.isBlank() || raw == "0000-00-00" || raw.equals("null", true)) return null
        val formats = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd")
        for (pattern in formats) {
            try {
                val date = SimpleDateFormat(pattern, Locale.US).parse(raw)
                if (date != null) return date.time / 1000L
            } catch (_: Exception) {
            }
        }
        return raw.toLongOrNull()?.takeIf { it > 0L }
    }

    companion object {
        private val STALKER_USER_AGENTS = listOf(
            "Mozilla/5.0 (QtEmbedded; U; Linux; C) MAG200 stbapp",
            "VLC/3.0.20 LibVLC/3.0.20",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36"
        )
    }
}
