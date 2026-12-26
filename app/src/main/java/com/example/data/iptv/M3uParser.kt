package com.example.data.iptv

import com.example.data.local.ChannelEntity
import com.example.data.local.EpisodeEntity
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
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.net.URI
import java.net.UnknownHostException
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale
import java.util.concurrent.TimeUnit

data class M3uParseOutput(
    val channels: List<ChannelEntity>,
    val movies: List<VodEntity>,
    val series: List<SeriesEntity>,
    val episodes: List<EpisodeEntity> = emptyList(),
    val liveCategories: List<String> = emptyList(),
    val vodCategories: List<String> = emptyList(),
    val seriesCategories: List<String> = emptyList()
)

data class M3uStreamCounts(
    val channelsCount: Int,
    val moviesCount: Int,
    val seriesCount: Int,
    val episodesCount: Int,
    val liveCategories: List<String> = emptyList(),
    val vodCategories: List<String> = emptyList(),
    val seriesCategories: List<String> = emptyList()
)

data class M3uProbeResult(
    val ok: Boolean,
    val status: SubscriptionStatus,
    val message: String,
    val trace: IptvHttpTrace? = null
)

class M3uParser(
    private val http: OkHttpClient = IptvNetworkPool.sharedClient,
    private val appContext: android.content.Context? = null
) {
    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)')""")
    private val seriesEpisodeRegex = Regex("""(?:S(\d{1,2})E(\d{1,2})|\b(\d{1,2})x(\d{2})\b)""", RegexOption.IGNORE_CASE)
    private val cleanSeriesRegex1 = Regex("""S\d{1,2}E\d{1,2}.*""", RegexOption.IGNORE_CASE)
    private val cleanSeriesRegex2 = Regex("""\b\d{1,2}x\d{2}\b.*""", RegexOption.IGNORE_CASE)
    private val windows1252Charset: Charset = Charset.forName("windows-1252")

    private fun clientFor(timeoutSec: Int?): OkHttpClient = IptvNetworkPool.clientFor(http, timeoutSec)

    private fun extractCharset(contentType: String): Charset {
        val match = Regex("""charset\s*=\s*["']?([A-Za-z0-9._-]+)""", RegexOption.IGNORE_CASE).find(contentType)
        val rawName = match?.groupValues?.getOrNull(1)?.trim().orEmpty()
        if (rawName.isNotEmpty()) {
            runCatching { return Charset.forName(rawName) }
        }
        return Charsets.UTF_8
    }

    private fun openLocalFileStream(cleanUrl: String): InputStream? {
        if (cleanUrl.startsWith("content://", ignoreCase = true) && appContext != null) {
            return appContext.contentResolver.openInputStream(android.net.Uri.parse(cleanUrl))
                ?: throw IllegalStateException("Impossible d'ouvrir le fichier M3U sélectionné")
        }
        if (!cleanUrl.startsWith("file:", ignoreCase = true)) return null
        val file = runCatching { File(URI(cleanUrl)) }.getOrNull() ?: return null
        if (!file.exists() || !file.isFile || !file.canRead()) {
            throw IllegalStateException("Fichier M3U local introuvable ou illisible")
        }
        return file.inputStream()
    }

    private fun extractExtInfTitle(line: String, attrs: Map<String, String>, fallbackIndex: Int): String {
        var inDoubleQuotes = false
        var inSingleQuotes = false
        var unquotedCommaIdx = -1
        for (i in line.indices) {
            val c = line[i]
            when {
                c == '"' && !inSingleQuotes -> inDoubleQuotes = !inDoubleQuotes
                c == '\'' && !inDoubleQuotes -> inSingleQuotes = !inSingleQuotes
                c == ',' && !inDoubleQuotes && !inSingleQuotes -> {
                    unquotedCommaIdx = i
                    break
                }
            }
        }
        return if (unquotedCommaIdx >= 0 && unquotedCommaIdx + 1 < line.length) {
            line.substring(unquotedCommaIdx + 1).trim()
        } else {
            attrs["tvg-name"].orEmpty().ifBlank { "Stream $fallbackIndex" }
        }
    }

    private inline fun <T> executeM3uGetWithUaFallback(
        client: OkHttpClient,
        url: String,
        block: (Response, Long) -> T
    ): T {
        val parsedUrl = url.toHttpUrlOrNull() ?: throw IllegalArgumentException("URL M3U/M3U8 invalide")
        for (idx in IPTV_FALLBACK_USER_AGENTS.indices) {
            val ua = IPTV_FALLBACK_USER_AGENTS[idx]
            val req = Request.Builder()
                .url(parsedUrl)
                .header("User-Agent", ua)
                .header("Accept", "*/*")
                .build()
            val isLast = idx == IPTV_FALLBACK_USER_AGENTS.lastIndex
            var retryNextUa = false
            val t0 = System.currentTimeMillis()
            val result = try {
                executeWithTransientRetry(client, req, retryServer5xx = isLast) { resp ->
                    val latency = System.currentTimeMillis() - t0
                    if (!isLast && !resp.isSuccessful && isUserAgentRetryableHttpCode(resp.code)) {
                        retryNextUa = true
                        null
                    } else {
                        block(resp, latency)
                    }
                }
            } catch (e: UnknownHostException) {
                // User-Agent fallback cannot repair an unresolved hostname.
                throw e
            }
            if (!retryNextUa && result != null) {
                return result
            }
        }
        val finalReq = Request.Builder()
            .url(parsedUrl)
            .header("User-Agent", IPTV_FALLBACK_USER_AGENTS.last())
            .header("Accept", "*/*")
            .build()
        val tLast = System.currentTimeMillis()
        return executeWithTransientRetry(client, finalReq, retryServer5xx = true) { resp ->
            block(resp, System.currentTimeMillis() - tLast)
        }
    }

    suspend fun testM3uUrl(url: String, timeoutSec: Int? = null): Pair<Boolean, String> {
        val res = testM3uUrlForensic(url, timeoutSec)
        return res.ok to res.message
    }

    suspend fun testM3uUrlDetailed(url: String, timeoutSec: Int? = null): Triple<Boolean, SubscriptionStatus, String> {
        val res = testM3uUrlForensic(url, timeoutSec)
        return Triple(res.ok, res.status, res.message)
    }

    suspend fun testM3uUrlForensic(url: String, timeoutSec: Int? = null): M3uProbeResult = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        val maskedUrl = redactSensitiveCredentials(cleanUrl)
        try {
            if (cleanUrl.isEmpty()) {
                return@withContext M3uProbeResult(
                    ok = false,
                    status = SubscriptionStatus.UNREACHABLE,
                    message = "URL M3U/M3U8 invalide ou vide",
                    trace = IptvHttpTrace("M3U_PROBE", maskedUrl, detailMessage = "URL vide")
                )
            }
            if (cleanUrl.startsWith("file:", ignoreCase = true) || cleanUrl.startsWith("content://", ignoreCase = true)) {
                val localStream = openLocalFileStream(cleanUrl)
                    ?: return@withContext M3uProbeResult(
                        ok = false,
                        status = SubscriptionStatus.UNREACHABLE,
                        message = "Fichier M3U local introuvable ou inaccessible",
                        trace = IptvHttpTrace("M3U_FILE_PROBE", maskedUrl, detailMessage = "Local stream null")
                    )
                localStream.use { stream ->
                    return@withContext inspectM3uReader(
                        reader = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)),
                        cleanUrl = cleanUrl,
                        trace = IptvHttpTrace("M3U_FILE_PROBE", maskedUrl, detailMessage = "Local file")
                    )
                }
            }
            if (cleanUrl.toHttpUrlOrNull() == null) {
                return@withContext M3uProbeResult(
                    ok = false,
                    status = SubscriptionStatus.UNREACHABLE,
                    message = "URL M3U/M3U8 invalide ou vide",
                    trace = IptvHttpTrace("M3U_PROBE", maskedUrl, detailMessage = "URL invalide")
                )
            }
            executeM3uGetWithUaFallback(clientFor(timeoutSec), cleanUrl) { resp, latencyMs ->
                if (!resp.isSuccessful) {
                    val contentType = resp.header("Content-Type").orEmpty()
                    val sample = runCatching { resp.peekBody(2048).string() }.getOrDefault("")
                    val (errStatus, errMsg) = formatHttpErrorDiagnostic(
                        "M3U/M3U8", resp.code, resp.message, contentType, sample
                    )
                    val trace = buildResponseTrace("M3U_PROBE", cleanUrl, resp, latencyMs, errMsg)
                    return@executeM3uGetWithUaFallback M3uProbeResult(false, errStatus, errMsg, trace)
                }
                if (resp.code == 204) {
                    val msg = "Réponse M3U vide (HTTP 204)"
                    return@executeM3uGetWithUaFallback M3uProbeResult(
                        false,
                        SubscriptionStatus.ERROR,
                        msg,
                        buildResponseTrace("M3U_PROBE", cleanUrl, resp, latencyMs, msg)
                    )
                }
                val contentType = resp.header("Content-Type").orEmpty()
                if (contentType.contains("text/html", ignoreCase = true)) {
                    val msg = "Page HTML de connexion reçue au lieu d'une playlist M3U"
                    return@executeM3uGetWithUaFallback M3uProbeResult(
                        false,
                        SubscriptionStatus.ERROR,
                        msg,
                        buildResponseTrace("M3U_PROBE", cleanUrl, resp, latencyMs, msg)
                    )
                }
                val stream = resp.body?.byteStream()
                    ?: return@executeM3uGetWithUaFallback M3uProbeResult(
                        false,
                        SubscriptionStatus.ERROR,
                        "Réponse vide",
                        buildResponseTrace("M3U_PROBE", cleanUrl, resp, latencyMs, "Null body stream")
                    )
                val charset = extractCharset(contentType)
                BufferedReader(InputStreamReader(stream, charset)).use { reader ->
                    val baseTrace = buildResponseTrace("M3U_PROBE", cleanUrl, resp, latencyMs)
                    inspectM3uReader(reader, cleanUrl, baseTrace)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val (errStatus, errMsg) = classifyIptvNetworkError(e)
            M3uProbeResult(
                ok = false,
                status = errStatus,
                message = errMsg,
                trace = IptvHttpTrace(
                    stage = "M3U_PROBE",
                    maskedUrl = maskedUrl,
                    exceptionClass = e::class.java.simpleName,
                    detailMessage = redactSensitiveCredentials(e.localizedMessage.orEmpty().ifBlank { errMsg })
                )
            )
        }
    }

    private fun inspectM3uReader(
        reader: BufferedReader,
        cleanUrl: String,
        trace: IptvHttpTrace
    ): M3uProbeResult {
        var firstLines = 0
        var nonEmptyLines = 0
        var foundExt = false
        var foundHls = false
        var foundHtml = false
        var foundJsonError: String? = null
        val firstNonEmptySample = StringBuilder()

        while (firstLines < 24) {
            val rawLine = reader.readLine() ?: break
            val line = rawLine.trim().removePrefix("\uFEFF")
            if (line.isEmpty()) continue
            nonEmptyLines++
            if (firstNonEmptySample.length < 400) {
                firstNonEmptySample.append(line).append('\n')
            }
            if (line.startsWith("<!doctype", ignoreCase = true) ||
                line.startsWith("<html", ignoreCase = true)
            ) {
                foundHtml = true
                break
            }
            if (line.contains("#EXTM3U", true) || line.contains("#EXTINF", true)) {
                foundExt = true
                break
            }
            if (line.contains("#EXT-X-STREAM-INF", true) ||
                line.contains("#EXT-X-TARGETDURATION", true) ||
                line.contains("#EXT-X-VERSION", true) ||
                line.contains("#EXT-X-MEDIA", true)
            ) {
                foundHls = true
                break
            }
            if (nonEmptyLines == 1 && (line.startsWith("{") || line.startsWith("["))) {
                val jsonText = firstNonEmptySample.toString().trim()
                val obj = runCatching { JSONObject(jsonText) }.getOrNull()
                val detail = obj?.optString("message")?.ifBlank { obj.optString("error") }?.ifBlank { null }
                foundJsonError = redactSensitiveCredentials(
                    detail?.let { "Réponse JSON serveur au lieu d'une playlist M3U : $it" }
                        ?: "Réponse JSON reçue au lieu d'une playlist M3U/M3U8"
                )
            }
            firstLines++
        }
        return when {
            foundHtml -> M3uProbeResult(
                false,
                SubscriptionStatus.ERROR,
                "Page HTML de connexion reçue au lieu d'une playlist M3U",
                trace.copy(detailMessage = "HTML payload")
            )
            foundJsonError != null -> M3uProbeResult(
                false,
                SubscriptionStatus.ERROR,
                foundJsonError,
                trace.copy(detailMessage = foundJsonError)
            )
            foundHls -> M3uProbeResult(
                true,
                SubscriptionStatus.UNKNOWN_EXPIRY,
                "Flux HLS M3U8 valide détecté",
                trace.copy(detailMessage = "HLS M3U8 valid")
            )
            foundExt -> M3uProbeResult(
                true,
                SubscriptionStatus.UNKNOWN_EXPIRY,
                "Playlist M3U/M3U8 valide détectée",
                trace.copy(detailMessage = "EXTM3U valid")
            )
            cleanUrl.substringBefore('?').endsWith(".ts", true) -> M3uProbeResult(
                true,
                SubscriptionStatus.UNKNOWN_EXPIRY,
                "Flux TS direct joignable",
                trace.copy(detailMessage = "Direct TS reachable")
            )
            nonEmptyLines == 0 -> M3uProbeResult(
                // HTTP 200 with an empty body is a valid empty catalog response.
                // Let syncFull preserve the previous catalog and report EMPTY_CATALOG,
                // rather than treating an empty playlist as a transport/auth failure.
                true,
                SubscriptionStatus.UNKNOWN_EXPIRY,
                "Playlist M3U vide : aucun contenu à importer",
                trace.copy(detailMessage = "Empty catalog body")
            )
            else -> M3uProbeResult(
                false,
                SubscriptionStatus.ERROR,
                "Format M3U non reconnu",
                trace.copy(detailMessage = "Unrecognized payload format")
            )
        }
    }

    suspend fun parseFromUrl(subId: Long, url: String, limit: Int? = null, timeoutSec: Int? = null): M3uParseOutput = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        openLocalFileStream(cleanUrl)?.use { local ->
            return@withContext parseStream(subId, local, limit, sourceUrl = cleanUrl)
        }
        executeM3uGetWithUaFallback(clientFor(timeoutSec), cleanUrl) { resp, _ ->
            if (!resp.isSuccessful) {
                val contentType = resp.header("Content-Type").orEmpty()
                val sample = runCatching { resp.peekBody(1024).string() }.getOrDefault("")
                val (errStatus, errMsg) = formatHttpErrorDiagnostic("M3U/M3U8", resp.code, resp.message, contentType, sample)
                if (errStatus == SubscriptionStatus.AUTH_FAILED) throw IptvAuthException(errMsg)
                throw IllegalStateException(errMsg)
            }
            if (resp.code == 204) throw IllegalStateException("Réponse M3U vide (HTTP 204)")
            if (resp.header("Content-Type")?.contains("text/html", ignoreCase = true) == true) {
                throw IllegalStateException("Page HTML de connexion reçue au lieu d'une playlist M3U")
            }
            val stream = resp.body?.byteStream() ?: throw IllegalStateException("Flux vide")
            parseStream(subId, stream, limit, sourceUrl = cleanUrl)
        }
    }

    suspend fun parseFromUrlChunked(
        subId: Long,
        url: String,
        limit: Int? = null,
        timeoutSec: Int? = null,
        batchSize: Int = 600,
        firstBatchSize: Int = 120,
        cacheDir: File? = appContext?.cacheDir,
        validateHeaderInline: Boolean = true,
        onBeforeFlushFirstBatch: suspend () -> Unit = {},
        onProgress: (Int) -> Unit = {},
        onBatch: suspend (M3uParseOutput) -> Unit
    ): M3uStreamCounts = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        openLocalFileStream(cleanUrl)?.use { local ->
            var initialized = false
            return@withContext parseStreamChunked(
                subId = subId,
                inputStream = local,
                limit = limit,
                sourceUrl = cleanUrl,
                batchSize = batchSize,
                firstBatchSize = firstBatchSize,
                onProgress = onProgress
            ) { batch ->
                if (!initialized) {
                    initialized = true
                    onBeforeFlushFirstBatch()
                }
                onBatch(batch)
            }.also {
                if (!initialized) onBeforeFlushFirstBatch()
            }
        }
        // True single-pass network streaming: validate header inline on the SAME HTTP response
        // and immediately parse + flush batches as bytes arrive (no double GET, no full temp file wait).
        executeM3uGetWithUaFallback(clientFor(timeoutSec), cleanUrl) { resp, _ ->
            if (!resp.isSuccessful) {
                val contentType = resp.header("Content-Type").orEmpty()
                val sample = runCatching { resp.peekBody(1024).string() }.getOrDefault("")
                val (errStatus, errMsg) = formatHttpErrorDiagnostic("M3U/M3U8", resp.code, resp.message, contentType, sample)
                if (errStatus == SubscriptionStatus.AUTH_FAILED) throw IptvAuthException(errMsg)
                throw IllegalStateException(errMsg)
            }
            if (resp.code == 204) throw IllegalStateException("Réponse M3U vide (HTTP 204)")
            if (resp.header("Content-Type")?.contains("text/html", ignoreCase = true) == true) {
                throw IllegalStateException("Page HTML de connexion reçue au lieu d'une playlist M3U")
            }
            val rawStream = resp.body?.byteStream() ?: throw IllegalStateException("Flux vide")
            val buffered = BufferedInputStream(rawStream, 32 * 1024)
            if (validateHeaderInline) {
                buffered.mark(64 * 1024)
                val probeBytes = ByteArray(16 * 1024)
                val readSample = buffered.read(probeBytes)
                buffered.reset()
                if (readSample > 0) {
                    val sampleStr = String(probeBytes, 0, readSample, Charsets.UTF_8)
                        .trimStart('\uFEFF', ' ', '\r', '\n', '\t')
                    if (sampleStr.startsWith("<!doctype", ignoreCase = true) ||
                        sampleStr.startsWith("<html", ignoreCase = true)
                    ) {
                        throw IllegalStateException("Page HTML de connexion reçue au lieu d'une playlist M3U")
                    }
                    if (sampleStr.startsWith("{") || sampleStr.startsWith("[")) {
                        val obj = runCatching { JSONObject(sampleStr) }.getOrNull()
                        val detail = obj?.optString("message")?.ifBlank { obj.optString("error") }?.ifBlank { null }
                        throw IllegalStateException(
                            redactSensitiveCredentials(
                                detail?.let { "Réponse JSON serveur au lieu d'une playlist M3U : $it" }
                                    ?: "Réponse JSON reçue au lieu d'une playlist M3U/M3U8"
                            )
                        )
                    }
                }
            }
            val contentTypeHeader = resp.header("Content-Type").orEmpty()
                .ifBlank { resp.body?.contentType()?.toString().orEmpty() }
            val declaredCharset = extractCharset(contentTypeHeader)
            var initialized = false
            buffered.use { stream ->
                parseStreamChunked(
                    subId = subId,
                    inputStream = stream,
                    limit = limit,
                    sourceUrl = cleanUrl,
                    batchSize = batchSize,
                    firstBatchSize = firstBatchSize,
                    declaredCharset = declaredCharset,
                    onProgress = onProgress
                ) { batch ->
                    if (!initialized) {
                        initialized = true
                        onBeforeFlushFirstBatch()
                    }
                    onBatch(batch)
                }.also {
                    if (!initialized) {
                        onBeforeFlushFirstBatch()
                    }
                }
            }
        }
    }

    private fun isLikelyValidStreamLine(candidate: String): Boolean {
        val lower = candidate.lowercase(Locale.ROOT)
        if (lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("rtsp://") ||
            lower.startsWith("rtmp://") ||
            lower.startsWith("rtmps://") ||
            lower.startsWith("udp://") ||
            lower.startsWith("rtp://") ||
            lower.startsWith("mms://") ||
            lower.startsWith("mmsh://") ||
            lower.startsWith("icyx://") ||
            lower.startsWith("content://") ||
            lower.startsWith("file://")
        ) {
            return candidate.length > 8 && !candidate.any { it.isISOControl() }
        }
        val cleanPath = lower.substringBefore('?').substringBefore('#')
        return !candidate.contains(' ') && (
            cleanPath.endsWith(".m3u8") ||
                cleanPath.endsWith(".m3u") ||
                cleanPath.endsWith(".ts") ||
                cleanPath.endsWith(".mp4") ||
                cleanPath.endsWith(".mkv") ||
                cleanPath.endsWith(".avi") ||
                cleanPath.endsWith(".mov")
            )
    }

    private fun resolveRelativeStreamUrl(rawUrl: String, sourceUrl: String): String {
        val lower = rawUrl.lowercase(Locale.ROOT)
        if (lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("rtsp://") ||
            lower.startsWith("rtmp://") ||
            lower.startsWith("rtmps://") ||
            lower.startsWith("udp://") ||
            lower.startsWith("rtp://") ||
            lower.startsWith("mms://") ||
            lower.startsWith("mmsh://") ||
            lower.startsWith("icyx://") ||
            lower.startsWith("content://") ||
            lower.startsWith("file://")
        ) {
            return rawUrl
        }
        val base = sourceUrl.trim().toHttpUrlOrNull() ?: return rawUrl
        return base.resolve(rawUrl)?.toString() ?: rawUrl
    }

    private class FastLineBuffer(initialCapacity: Int = 512) {
        var bytes: ByteArray = ByteArray(initialCapacity)
            private set
        var size: Int = 0
            private set

        fun writeByte(b: Byte) {
            if (size >= bytes.size) {
                bytes = bytes.copyOf(bytes.size * 2)
            }
            bytes[size++] = b
        }

        fun reset() {
            size = 0
        }
    }

    private fun fnv1a64(value: String): Long {
        var hash = -0x340d631b7bdddcdbL
        for (i in value.indices) {
            hash = hash xor value[i].code.toLong()
            hash *= 0x100000001b3L
        }
        return hash xor (value.length.toLong() shl 32)
    }

    private fun decodeLineReusable(
        buf: FastLineBuffer,
        bomCharset: Charset?,
        utf8Decoder: java.nio.charset.CharsetDecoder
    ): String {
        val len = buf.size
        if (len == 0) return ""
        if (bomCharset != null) {
            return String(buf.bytes, 0, len, bomCharset)
        }
        val bytes = buf.bytes
        var hasNonAscii = false
        for (i in 0 until len) {
            if (bytes[i] < 0) {
                hasNonAscii = true
                break
            }
        }
        if (!hasNonAscii) {
            return String(bytes, 0, len, Charsets.ISO_8859_1)
        }
        utf8Decoder.reset()
        return try {
            utf8Decoder.decode(ByteBuffer.wrap(bytes, 0, len)).toString()
        } catch (_: Exception) {
            String(bytes, 0, len, windows1252Charset)
        }
    }

    /**
     * Zero-regex single-pass scanner for #EXTINF key="value" / key='value' attributes.
     * Avoids creating Matcher/MatchResult/List allocations on every line of huge playlists.
     */
    private fun parseExtInfAttributesInto(line: String, out: MutableMap<String, String>) {
        out.clear()
        val len = line.length
        var i = 0
        // Advance past "#EXTINF" prefix so we start scanning attributes right away
        while (i < len && line[i] != ' ' && line[i] != '\t' && line[i] != ',') i++
        while (i < len) {
            while (i < len && (line[i] == ' ' || line[i] == '\t')) i++
            if (i >= len || line[i] == ',') break
            val keyStart = i
            while (i < len) {
                val c = line[i]
                if ((c in 'a'..'z') || (c in 'A'..'Z') || (c in '0'..'9') || c == '-' || c == '_') {
                    i++
                } else {
                    break
                }
            }
            val keyEnd = i
            while (i < len && (line[i] == ' ' || line[i] == '\t')) i++
            if (i >= len || line[i] != '=' || keyEnd <= keyStart) {
                if (i < len && line[i] != ',') i++
                continue
            }
            i++ // skip '='
            while (i < len && (line[i] == ' ' || line[i] == '\t')) i++
            if (i >= len) break
            val quote = line[i]
            if (quote == '"' || quote == '\'') {
                i++
                val valStart = i
                while (i < len && line[i] != quote) i++
                val valEnd = i
                if (i < len) i++
                val key = when (keyEnd - keyStart) {
                    6 -> if (line.regionMatches(keyStart, "tvg-id", 0, 6, ignoreCase = true)) "tvg-id" else line.substring(keyStart, keyEnd).lowercase(Locale.ROOT)
                    7 -> if (line.regionMatches(keyStart, "catchup", 0, 7, ignoreCase = true)) "catchup" else line.substring(keyStart, keyEnd).lowercase(Locale.ROOT)
                    8 -> when {
                        line.regionMatches(keyStart, "tvg-logo", 0, 8, ignoreCase = true) -> "tvg-logo"
                        line.regionMatches(keyStart, "tvg-name", 0, 8, ignoreCase = true) -> "tvg-name"
                        else -> line.substring(keyStart, keyEnd).lowercase(Locale.ROOT)
                    }
                    11 -> when {
                        line.regionMatches(keyStart, "group-title", 0, 11, ignoreCase = true) -> "group-title"
                        line.regionMatches(keyStart, "tvg-country", 0, 11, ignoreCase = true) -> "tvg-country"
                        else -> line.substring(keyStart, keyEnd).lowercase(Locale.ROOT)
                    }
                    12 -> if (line.regionMatches(keyStart, "catchup-days", 0, 12, ignoreCase = true)) "catchup-days" else line.substring(keyStart, keyEnd).lowercase(Locale.ROOT)
                    14 -> if (line.regionMatches(keyStart, "catchup-source", 0, 14, ignoreCase = true)) "catchup-source" else line.substring(keyStart, keyEnd).lowercase(Locale.ROOT)
                    else -> line.substring(keyStart, keyEnd).lowercase(Locale.ROOT)
                }
                out[key] = line.substring(valStart, valEnd)
            } else {
                while (i < len && line[i] != ' ' && line[i] != '\t' && line[i] != ',') i++
            }
        }
    }

    private fun hasVideoFileExtension(streamUrl: String): Boolean {
        val qIdx = streamUrl.indexOf('?')
        val hIdx = streamUrl.indexOf('#')
        val end = when {
            qIdx >= 0 && hIdx >= 0 -> minOf(qIdx, hIdx)
            qIdx >= 0 -> qIdx
            hIdx >= 0 -> hIdx
            else -> streamUrl.length
        }
        return (end >= 4 && (
            streamUrl.regionMatches(end - 4, ".mp4", 0, 4, ignoreCase = true) ||
                streamUrl.regionMatches(end - 4, ".mkv", 0, 4, ignoreCase = true) ||
                streamUrl.regionMatches(end - 4, ".avi", 0, 4, ignoreCase = true) ||
                streamUrl.regionMatches(end - 4, ".mov", 0, 4, ignoreCase = true) ||
                streamUrl.regionMatches(end - 4, ".m4v", 0, 4, ignoreCase = true)
            )) || (end >= 5 && streamUrl.regionMatches(end - 5, ".webm", 0, 5, ignoreCase = true))
    }

    private fun forEachDecodedLine(inputStream: InputStream, onLine: (String) -> Boolean) {
        val buffered = BufferedInputStream(inputStream, 32 * 1024)
        buffered.mark(4)
        val b0 = buffered.read()
        val b1 = buffered.read()
        val b2 = buffered.read()
        var bomCharset: Charset? = null
        if (b0 == 0xEF && b1 == 0xBB && b2 == 0xBF) {
            bomCharset = Charsets.UTF_8
        } else if (b0 == 0xFE && b1 == 0xFF) {
            bomCharset = Charsets.UTF_16BE
            buffered.reset()
            buffered.read(); buffered.read()
        } else if (b0 == 0xFF && b1 == 0xFE) {
            bomCharset = Charsets.UTF_16LE
            buffered.reset()
            buffered.read(); buffered.read()
        } else {
            buffered.reset()
        }

        if (bomCharset == Charsets.UTF_16BE || bomCharset == Charsets.UTF_16LE) {
            BufferedReader(InputStreamReader(buffered, bomCharset), 32 * 1024).use { reader ->
                while (true) {
                    val raw = reader.readLine() ?: break
                    if (!onLine(raw)) break
                }
            }
            return
        }

        val utf8Decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val lineBuf = FastLineBuffer(512)
        val chunk = ByteArray(16 * 1024)
        while (true) {
            val read = buffered.read(chunk)
            if (read == -1) break
            for (i in 0 until read) {
                val b = chunk[i]
                if (b == '\n'.code.toByte()) {
                    val decoded = decodeLineReusable(lineBuf, bomCharset, utf8Decoder)
                    lineBuf.reset()
                    if (!onLine(decoded)) return
                } else if (b != '\r'.code.toByte()) {
                    lineBuf.writeByte(b)
                }
            }
        }
        if (lineBuf.size > 0) {
            onLine(decodeLineReusable(lineBuf, bomCharset, utf8Decoder))
        }
    }

    private suspend fun forEachDecodedLineSuspend(
        inputStream: InputStream,
        declaredCharset: Charset? = null,
        onLine: suspend (String) -> Boolean
    ) {
        val buffered = BufferedInputStream(inputStream, 32 * 1024)
        buffered.mark(4)
        val b0 = buffered.read()
        val b1 = buffered.read()
        val b2 = buffered.read()
        var bomCharset: Charset? = null
        if (b0 == 0xEF && b1 == 0xBB && b2 == 0xBF) {
            bomCharset = Charsets.UTF_8
        } else if (b0 == 0xFE && b1 == 0xFF) {
            bomCharset = Charsets.UTF_16BE
            buffered.reset()
            buffered.read(); buffered.read()
        } else if (b0 == 0xFF && b1 == 0xFE) {
            bomCharset = Charsets.UTF_16LE
            buffered.reset()
            buffered.read(); buffered.read()
        } else {
            buffered.reset()
        }

        val explicitNonUtf8 = if (bomCharset == null && declaredCharset != null && declaredCharset != Charsets.UTF_8) {
            declaredCharset
        } else null
        if (bomCharset == Charsets.UTF_16BE || bomCharset == Charsets.UTF_16LE || explicitNonUtf8 != null) {
            val activeCharset = bomCharset ?: explicitNonUtf8 ?: Charsets.UTF_8
            BufferedReader(InputStreamReader(buffered, activeCharset), 32 * 1024).use { reader ->
                var lineNum = 0
                while (true) {
                    if (lineNum % 256 == 0) currentCoroutineContext().ensureActive()
                    val raw = reader.readLine() ?: break
                    if (!onLine(raw)) break
                    lineNum++
                }
            }
            return
        }

        val utf8Decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val lineBuf = FastLineBuffer(512)
        val chunk = ByteArray(16 * 1024)
        var lineNum = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = buffered.read(chunk)
            if (read == -1) break
            for (i in 0 until read) {
                val b = chunk[i]
                if (b == '\n'.code.toByte()) {
                    if (lineNum % 256 == 0) currentCoroutineContext().ensureActive()
                    val decoded = decodeLineReusable(lineBuf, bomCharset, utf8Decoder)
                    lineBuf.reset()
                    lineNum++
                    if (!onLine(decoded)) return
                } else if (b != '\r'.code.toByte()) {
                    lineBuf.writeByte(b)
                }
            }
        }
        if (lineBuf.size > 0) {
            onLine(decodeLineReusable(lineBuf, bomCharset, utf8Decoder))
        }
    }

    suspend fun parseStreamChunked(
        subId: Long,
        inputStream: InputStream,
        limit: Int? = null,
        sourceUrl: String = "",
        batchSize: Int = 600,
        firstBatchSize: Int = 120,
        declaredCharset: Charset? = null,
        onProgress: (Int) -> Unit = {},
        onBatch: suspend (M3uParseOutput) -> Unit
    ): M3uStreamCounts {
        val channels = ArrayList<ChannelEntity>(firstBatchSize.coerceAtLeast(100))
        val movies = ArrayList<VodEntity>(64)
        val pendingSeries = ArrayList<SeriesEntity>(32)
        val episodes = ArrayList<EpisodeEntity>(64)
        val knownSeriesKeys = HashSet<Long>()
        val seenUrlHashes = HashSet<Long>(4096)
        val liveCats = LinkedHashSet<String>()
        val vodCats = LinkedHashSet<String>()
        val seriesCats = LinkedHashSet<String>()
        val newLiveCats = ArrayList<String>()
        val newVodCats = ArrayList<String>()
        val newSeriesCats = ArrayList<String>()

        var totalChannels = 0
        var totalMovies = 0
        var totalSeries = 0
        var totalEpisodes = 0
        var flushedOnce = false

        val reusableAttrs = HashMap<String, String>(16)
        var hasCurrentAttrs = false
        var currentTitle = ""
        var currentExtGrp = ""
        var count = 0
        var isHlsPlaylist = false
        var firstHlsVariantUrl = ""

        val effectiveBatchSize = batchSize.coerceAtLeast(100)
        val effectiveFirstBatch = firstBatchSize.coerceIn(50, effectiveBatchSize)

        suspend fun flushIfNeeded(force: Boolean = false) {
            val batchCount = channels.size + movies.size + pendingSeries.size + episodes.size
            if (batchCount == 0) return
            val threshold = if (!flushedOnce) effectiveFirstBatch else effectiveBatchSize
            if (!force && batchCount < threshold) return
            flushedOnce = true
            val batch = M3uParseOutput(
                channels = channels.toList(),
                movies = movies.toList(),
                series = pendingSeries.toList(),
                episodes = episodes.toList(),
                liveCategories = if (newLiveCats.isEmpty()) emptyList() else newLiveCats.toList(),
                vodCategories = if (newVodCats.isEmpty()) emptyList() else newVodCats.toList(),
                seriesCategories = if (newSeriesCats.isEmpty()) emptyList() else newSeriesCats.toList()
            )
            channels.clear()
            movies.clear()
            pendingSeries.clear()
            episodes.clear()
            newLiveCats.clear()
            newVodCats.clear()
            newSeriesCats.clear()
            onBatch(batch)
            onProgress(count)
        }

        // True low-memory streaming parse: each full batch is flushed immediately to Room during EOF-less streaming
        forEachDecodedLineSuspend(inputStream, declaredCharset = declaredCharset) { rawLine ->
            val line = rawLine.trim().removePrefix("\uFEFF")
            if (line.isEmpty()) return@forEachDecodedLineSuspend true

            when {
                line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true) ||
                    line.startsWith("#EXT-X-TARGETDURATION", ignoreCase = true) ||
                    line.startsWith("#EXT-X-MEDIA-SEQUENCE", ignoreCase = true) -> {
                    isHlsPlaylist = true
                }

                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    parseExtInfAttributesInto(line, reusableAttrs)
                    hasCurrentAttrs = reusableAttrs.isNotEmpty()
                    currentTitle = extractExtInfTitle(line, reusableAttrs, count + 1)
                }

                line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    currentExtGrp = line.substringAfter(':').trim()
                }

                line.startsWith("#EXTVLCOPT:", ignoreCase = true) ||
                    line.startsWith("#KODIPROP:", ignoreCase = true) ||
                    line.startsWith("#") -> {
                    // Ignore metadata directives safely without clearing #EXTINF state
                }

                else -> {
                    if (!isLikelyValidStreamLine(line)) {
                        currentTitle = ""
                        reusableAttrs.clear()
                        hasCurrentAttrs = false
                        currentExtGrp = ""
                        return@forEachDecodedLineSuspend true
                    }
                    val streamUrl = resolveRelativeStreamUrl(line, sourceUrl)
                    if (isHlsPlaylist && currentTitle.isBlank() && !hasCurrentAttrs) {
                        if (firstHlsVariantUrl.isBlank()) {
                            firstHlsVariantUrl = streamUrl
                        }
                        return@forEachDecodedLineSuspend true
                    }
                    if (!seenUrlHashes.add(fnv1a64(streamUrl))) {
                        currentTitle = ""
                        reusableAttrs.clear()
                        hasCurrentAttrs = false
                        currentExtGrp = ""
                        return@forEachDecodedLineSuspend true
                    }

                    val group = reusableAttrs["group-title"].orEmpty()
                        .ifBlank { currentExtGrp }
                        .ifBlank { "Général" }
                    val logo = reusableAttrs["tvg-logo"].orEmpty()
                    val tvgId = reusableAttrs["tvg-id"].orEmpty()
                    val tvgCountry = reusableAttrs["tvg-country"].orEmpty()
                    val catchup = reusableAttrs["catchup"].orEmpty()
                    val catchupDays = reusableAttrs["catchup-days"]?.toIntOrNull() ?: 0
                    val catchupSource = reusableAttrs["catchup-source"].orEmpty()
                    val title = currentTitle.ifBlank { "Chaîne ${count + 1}" }

                    val isSeriesItem = streamUrl.contains("/series/", ignoreCase = true) || seriesEpisodeRegex.containsMatchIn(title)
                    val isMovieItem = !isSeriesItem && (
                        streamUrl.contains("/movie/", ignoreCase = true) ||
                            streamUrl.contains("/movies/", ignoreCase = true) ||
                            streamUrl.contains("/vod/", ignoreCase = true) ||
                            hasVideoFileExtension(streamUrl)
                        )

                    val itemId = "${count}_${title.hashCode()}"
                    when {
                        isSeriesItem -> {
                            if (seriesCats.add(group)) newSeriesCats.add(group)
                            val epMatch = seriesEpisodeRegex.find(title)
                            val seasonNum = (epMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
                                ?: epMatch?.groupValues?.getOrNull(3)?.toIntOrNull()
                                ?: 1).coerceAtLeast(1)
                            val epNum = (epMatch?.groupValues?.getOrNull(2)?.toIntOrNull()
                                ?: epMatch?.groupValues?.getOrNull(4)?.toIntOrNull()
                                ?: (totalEpisodes + 1)).coerceAtLeast(1)
                            val cleanSeriesName = title
                                .replace(cleanSeriesRegex1, "")
                                .replace(cleanSeriesRegex2, "")
                                .trimEnd(' ', '-', ':', '|', '•', '_', '–', '—')
                                .trim()
                                .ifBlank { title }
                            val keyHash = fnv1a64(cleanSeriesName)
                            val key = "${subId}_series_${cleanSeriesName.hashCode()}"
                            if (knownSeriesKeys.add(keyHash)) {
                                pendingSeries.add(
                                    SeriesEntity(
                                        id = key,
                                        subscriptionId = subId,
                                        seriesId = cleanSeriesName.hashCode().toString(),
                                        title = cleanSeriesName,
                                        genre = group,
                                        posterUrl = logo,
                                        isRecent = totalSeries < 25,
                                        isKids = isKidsCategoryOrName(group, cleanSeriesName),
                                        isAdult = isAdultCategoryOrName(group, cleanSeriesName)
                                    )
                                )
                                totalSeries++
                            }
                            episodes.add(
                                EpisodeEntity(
                                    id = "${subId}_ep_${itemId}",
                                    seriesDbId = key,
                                    subscriptionId = subId,
                                    seasonNumber = seasonNum,
                                    episodeNumber = epNum,
                                    title = title,
                                    streamUrl = streamUrl,
                                    posterUrl = logo
                                )
                            )
                            totalEpisodes++
                        }

                        isMovieItem -> {
                            if (vodCats.add(group)) newVodCats.add(group)
                            movies.add(
                                VodEntity(
                                    id = "${subId}_vod_$itemId",
                                    subscriptionId = subId,
                                    streamId = itemId,
                                    title = title,
                                    genre = group,
                                    posterUrl = logo,
                                    streamUrl = streamUrl,
                                    addedTimestamp = System.currentTimeMillis() / 1000L,
                                    isRecent = totalMovies < 25,
                                    isKids = isKidsCategoryOrName(group, title),
                                    isAdult = isAdultCategoryOrName(group, title)
                                )
                            )
                            totalMovies++
                        }

                        else -> {
                            if (liveCats.add(group)) newLiveCats.add(group)
                            channels.add(
                                ChannelEntity(
                                    id = "${subId}_live_$itemId",
                                    subscriptionId = subId,
                                    streamId = itemId,
                                    name = title,
                                    streamUrl = streamUrl,
                                    logoUrl = logo,
                                    category = group,
                                    country = extractCountryHint(title, group, tvgCountry),
                                    bouquet = group,
                                    epgChannelId = tvgId,
                                    hasCatchup = catchup.isNotBlank() || catchupDays > 0 || catchupSource.isNotBlank(),
                                    catchupDays = catchupDays,
                                    catchupSourceTemplate = catchupSource,
                                    isSport = isSportCategoryOrName(group, title),
                                    isKids = isKidsCategoryOrName(group, title),
                                    isAdult = isAdultCategoryOrName(group, title)
                                )
                            )
                            totalChannels++
                        }
                    }

                    count++
                    currentTitle = ""
                    reusableAttrs.clear()
                    hasCurrentAttrs = false
                    currentExtGrp = ""

                    flushIfNeeded(force = false)
                    if (limit != null && count >= limit) return@forEachDecodedLineSuspend false
                }
            }
            true
        }

        // Support direct single-stream HLS master/media .m3u8 links without #EXTINF headers
        if (isHlsPlaylist && totalChannels == 0 && totalMovies == 0 && totalSeries == 0) {
            val directUrl = sourceUrl.ifBlank { firstHlsVariantUrl }
            if (directUrl.isNotBlank()) {
                liveCats.add("Direct HLS")
                val label = directUrl.substringBefore('?').substringAfterLast('/').ifBlank { "Flux Direct HLS" }
                channels.add(
                    ChannelEntity(
                        id = "${subId}_live_hls_${directUrl.hashCode()}",
                        subscriptionId = subId,
                        streamId = "hls_direct",
                        name = label,
                        streamUrl = directUrl,
                        category = "Direct HLS",
                        bouquet = "Direct HLS"
                    )
                )
                totalChannels++
            }
        }
        flushIfNeeded(force = true)
        return M3uStreamCounts(
            channelsCount = totalChannels,
            moviesCount = totalMovies,
            seriesCount = totalSeries,
            episodesCount = totalEpisodes,
            liveCategories = liveCats.toList(),
            vodCategories = vodCats.toList(),
            seriesCategories = seriesCats.toList()
        )
    }

    fun parseStream(
        subId: Long,
        inputStream: InputStream,
        limit: Int? = null,
        sourceUrl: String = ""
    ): M3uParseOutput {
        val channels = mutableListOf<ChannelEntity>()
        val movies = mutableListOf<VodEntity>()
        val seriesMap = LinkedHashMap<String, SeriesEntity>()
        val episodes = mutableListOf<EpisodeEntity>()
        val seenStreamUrls = HashSet<String>()

        var currentAttrs: Map<String, String> = emptyMap()
        var currentTitle = ""
        var currentExtGrp = ""
        var count = 0
        var isHlsPlaylist = false
        var firstHlsVariantUrl = ""

        forEachDecodedLine(inputStream) { rawLine ->
            val line = rawLine.trim().removePrefix("\uFEFF")
            if (line.isEmpty()) return@forEachDecodedLine true

            when {
                line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true) ||
                    line.startsWith("#EXT-X-TARGETDURATION", ignoreCase = true) ||
                    line.startsWith("#EXT-X-MEDIA-SEQUENCE", ignoreCase = true) -> {
                    isHlsPlaylist = true
                }

                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val attrs = mutableMapOf<String, String>()
                    attrRegex.findAll(line).forEach { m ->
                        val key = m.groupValues[1].lowercase(Locale.ROOT)
                        val value = m.groupValues[2].ifEmpty { m.groupValues[3] }
                        attrs[key] = value
                    }
                    currentAttrs = attrs
                    currentTitle = extractExtInfTitle(line, attrs, count + 1)
                }

                line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    currentExtGrp = line.substringAfter(':').trim()
                }

                line.startsWith("#EXTVLCOPT:", ignoreCase = true) ||
                    line.startsWith("#KODIPROP:", ignoreCase = true) ||
                    line.startsWith("#") -> {
                    // Ignore metadata directives safely without clearing #EXTINF state
                }

                else -> {
                    if (!isLikelyValidStreamLine(line)) {
                        currentTitle = ""
                        currentAttrs = emptyMap()
                        currentExtGrp = ""
                        return@forEachDecodedLine true
                    }
                    val streamUrl = resolveRelativeStreamUrl(line, sourceUrl)
                    if (isHlsPlaylist && currentTitle.isBlank() && currentAttrs.isEmpty()) {
                        if (firstHlsVariantUrl.isBlank()) {
                            firstHlsVariantUrl = streamUrl
                        }
                        return@forEachDecodedLine true
                    }
                    if (!seenStreamUrls.add(streamUrl)) {
                        currentTitle = ""
                        currentAttrs = emptyMap()
                        currentExtGrp = ""
                        return@forEachDecodedLine true
                    }

                    val group = currentAttrs["group-title"].orEmpty()
                        .ifBlank { currentExtGrp }
                        .ifBlank { "Général" }
                    val logo = currentAttrs["tvg-logo"].orEmpty()
                    val tvgId = currentAttrs["tvg-id"].orEmpty()
                    val tvgCountry = currentAttrs["tvg-country"].orEmpty()
                    val catchup = currentAttrs["catchup"].orEmpty()
                    val catchupDays = currentAttrs["catchup-days"]?.toIntOrNull() ?: 0
                    val catchupSource = currentAttrs["catchup-source"].orEmpty()
                    val title = currentTitle.ifBlank { "Chaîne ${count + 1}" }

                    val pathOnly = streamUrl.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
                    val lowerUrl = streamUrl.lowercase(Locale.ROOT)
                    val isSeriesItem = lowerUrl.contains("/series/") || seriesEpisodeRegex.containsMatchIn(title)
                    val isMovieItem = !isSeriesItem && (
                        lowerUrl.contains("/movie/") ||
                            pathOnly.endsWith(".mp4") ||
                            pathOnly.endsWith(".mkv") ||
                            pathOnly.endsWith(".avi") ||
                            pathOnly.endsWith(".mov") ||
                            pathOnly.endsWith(".m4v") ||
                            pathOnly.endsWith(".webm")
                        )

                    val itemId = "${count}_${title.hashCode()}"
                    when {
                        isSeriesItem -> {
                            val epMatch = seriesEpisodeRegex.find(title)
                            val seasonNum = (epMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
                                ?: epMatch?.groupValues?.getOrNull(3)?.toIntOrNull()
                                ?: 1).coerceAtLeast(1)
                            val epNum = (epMatch?.groupValues?.getOrNull(2)?.toIntOrNull()
                                ?: epMatch?.groupValues?.getOrNull(4)?.toIntOrNull()
                                ?: (episodes.size + 1)).coerceAtLeast(1)
                            val cleanSeriesName = title
                                .replace(cleanSeriesRegex1, "")
                                .replace(cleanSeriesRegex2, "")
                                .trim()
                                .ifBlank { title }
                            val key = "${subId}_series_${cleanSeriesName.hashCode()}"
                            if (!seriesMap.containsKey(key)) {
                                seriesMap[key] = SeriesEntity(
                                    id = key,
                                    subscriptionId = subId,
                                    seriesId = cleanSeriesName.hashCode().toString(),
                                    title = cleanSeriesName,
                                    genre = group,
                                    posterUrl = logo,
                                    isRecent = seriesMap.size < 25,
                                    isKids = isKidsCategoryOrName(group, cleanSeriesName),
                                    isAdult = isAdultCategoryOrName(group, cleanSeriesName)
                                )
                            }
                            episodes.add(
                                EpisodeEntity(
                                    id = "${subId}_ep_${itemId}",
                                    seriesDbId = key,
                                    subscriptionId = subId,
                                    seasonNumber = seasonNum,
                                    episodeNumber = epNum,
                                    title = title,
                                    streamUrl = streamUrl,
                                    posterUrl = logo
                                )
                            )
                        }

                        isMovieItem -> {
                            movies.add(
                                VodEntity(
                                    id = "${subId}_vod_$itemId",
                                    subscriptionId = subId,
                                    streamId = itemId,
                                    title = title,
                                    genre = group,
                                    posterUrl = logo,
                                    streamUrl = streamUrl,
                                    addedTimestamp = System.currentTimeMillis() / 1000L,
                                    isRecent = movies.size < 25,
                                    isKids = isKidsCategoryOrName(group, title),
                                    isAdult = isAdultCategoryOrName(group, title)
                                )
                            )
                        }

                        else -> {
                            channels.add(
                                ChannelEntity(
                                    id = "${subId}_live_$itemId",
                                    subscriptionId = subId,
                                    streamId = itemId,
                                    name = title,
                                    streamUrl = streamUrl,
                                    logoUrl = logo,
                                    category = group,
                                    country = extractCountryHint(title, group, tvgCountry),
                                    bouquet = group,
                                    epgChannelId = tvgId,
                                    hasCatchup = catchup.isNotBlank() || catchupDays > 0 || catchupSource.isNotBlank(),
                                    catchupDays = catchupDays,
                                    catchupSourceTemplate = catchupSource,
                                    isSport = isSportCategoryOrName(group, title),
                                    isKids = isKidsCategoryOrName(group, title),
                                    isAdult = isAdultCategoryOrName(group, title)
                                )
                            )
                        }
                    }

                    count++
                    currentTitle = ""
                    currentAttrs = emptyMap()
                    currentExtGrp = ""
                    if (limit != null && count >= limit) return@forEachDecodedLine false
                }
            }
            true
        }

        // Support direct single-stream HLS master/media .m3u8 links without #EXTINF headers
        if (isHlsPlaylist && channels.isEmpty() && movies.isEmpty() && seriesMap.isEmpty()) {
            val directUrl = sourceUrl.ifBlank { firstHlsVariantUrl }
            if (directUrl.isNotBlank()) {
                val label = directUrl.substringBefore('?').substringAfterLast('/').ifBlank { "Flux Direct HLS" }
                channels.add(
                    ChannelEntity(
                        id = "${subId}_live_hls_${directUrl.hashCode()}",
                        subscriptionId = subId,
                        streamId = "hls_direct",
                        name = label,
                        streamUrl = directUrl,
                        category = "Direct HLS",
                        bouquet = "Direct HLS"
                    )
                )
            }
        }
        return M3uParseOutput(channels, movies, seriesMap.values.toList(), episodes)
    }

    suspend fun verifyStreamReachabilityDetailed(
        streamUrl: String,
        headers: Map<String, String> = emptyMap()
    ): StreamProbeResult = withContext(Dispatchers.IO) {
        val cleaned = streamUrl.trim()
        val parsed = cleaned.toHttpUrlOrNull()
            ?: return@withContext StreamProbeResult(
                ok = false,
                error = StreamProbeError.INVALID_STREAM,
                detail = "Lien de flux invalide"
            )
        if (parsed.scheme != "http" && parsed.scheme != "https") {
            return@withContext StreamProbeResult(
                ok = false,
                error = StreamProbeError.INVALID_STREAM,
                detail = "Protocole de flux non pris en charge"
            )
        }
        val probeClient = IptvNetworkPool.fastProbeClient(http)
        val probeAgents = IPTV_FALLBACK_USER_AGENTS.take(2)
        var lastResult = StreamProbeResult(false, StreamProbeError.INVALID_STREAM, "Flux indisponible")

        fun applyHeaders(builder: Request.Builder, ua: String) {
            headers.forEach { (k, v) ->
                if (k.isNotBlank() && v.isNotBlank() && !k.equals("User-Agent", ignoreCase = true)) {
                    builder.header(k, v)
                }
            }
            builder.header("User-Agent", ua)
        }

        fun classifyFailure(code: Int, contentType: String, sample: String): StreamProbeResult {
            val isWaf = isLikelyWafHtmlResponse(code, contentType, sample)
            return when {
                isWaf -> StreamProbeResult(false, StreamProbeError.WAF_BLOCKED, "Blocage WAF/Proxy (HTTP $code)", code)
                code == 401 -> StreamProbeResult(false, StreamProbeError.AUTH_FAILED, "Authentification flux refusée (HTTP 401)", code)
                code == 403 -> StreamProbeResult(false, StreamProbeError.HTTP_403, "Accès flux refusé (HTTP 403)", code)
                code == 404 || code == 410 -> StreamProbeResult(false, StreamProbeError.INVALID_STREAM, "Flux introuvable (HTTP $code)", code)
                code == 429 || code == 503 -> StreamProbeResult(false, StreamProbeError.SLOW_SERVER, "Serveur momentanément surchargé (HTTP $code)", code)
                else -> StreamProbeResult(false, StreamProbeError.NETWORK_ERROR, "Flux inaccessible (HTTP $code)", code)
            }
        }

        fun isHtmlBody(contentType: String, sample: String): Boolean {
            val lt = contentType.lowercase(Locale.ROOT)
            val ls = sample.trimStart().lowercase(Locale.ROOT)
            return lt.contains("text/html") || ls.startsWith("<!doctype") || ls.startsWith("<html")
        }

        for (idx in probeAgents.indices) {
            val ua = probeAgents[idx]
            val isLastUa = idx == probeAgents.lastIndex
            var retryNextUa = false

            val headReq = Request.Builder().url(parsed).head().also { applyHeaders(it, ua) }.build()
            val headOutcome = try {
                probeClient.newCall(headReq).execute().use { resp ->
                    val ct = resp.header("Content-Type").orEmpty()
                    when {
                        resp.isSuccessful || resp.code in 300..399 -> {
                            if (isHtmlBody(ct, "")) {
                                StreamProbeResult(false, StreamProbeError.WAF_BLOCKED, "Page HTML/WAF reçue au lieu du flux", resp.code)
                            } else {
                                StreamProbeResult(true, StreamProbeError.NONE, "Flux joignable", resp.code)
                            }
                        }
                        resp.code == 400 || resp.code == 405 || resp.code == 501 -> null // fallback to Range GET
                        !isLastUa && isUserAgentRetryableHttpCode(resp.code) -> {
                            retryNextUa = true
                            null
                        }
                        else -> classifyFailure(resp.code, ct, "")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: java.net.SocketTimeoutException) {
                lastResult = StreamProbeResult(false, StreamProbeError.TIMEOUT, "Délai de réponse du flux dépassé (Timeout)")
                return@withContext lastResult
            } catch (e: UnknownHostException) {
                return@withContext StreamProbeResult(false, StreamProbeError.SERVER_OFFLINE, "Serveur de flux hors ligne (DNS introuvable)")
            } catch (e: java.net.ConnectException) {
                return@withContext StreamProbeResult(false, StreamProbeError.SERVER_OFFLINE, "Connexion au flux refusée (hors ligne)")
            } catch (_: Exception) {
                null
            }
            if (headOutcome != null) {
                if (headOutcome.ok) return@withContext headOutcome
                lastResult = headOutcome
            }
            if (retryNextUa) continue

            // Lightweight partial GET (never downloads the full stream)
            val rangeReq = Request.Builder()
                .url(parsed)
                .header("Range", "bytes=0-512")
                .also { applyHeaders(it, ua) }
                .build()
            val rangeOutcome = try {
                probeClient.newCall(rangeReq).execute().use { resp ->
                    val ct = resp.header("Content-Type").orEmpty()
                    val sample = runCatching { resp.peekBody(512).string() }.getOrDefault("")
                    when {
                        resp.isSuccessful || resp.code == 206 -> {
                            if (isHtmlBody(ct, sample)) {
                                StreamProbeResult(false, StreamProbeError.WAF_BLOCKED, "Page HTML/WAF reçue au lieu du flux", resp.code)
                            } else {
                                StreamProbeResult(true, StreamProbeError.NONE, "Flux joignable", resp.code)
                            }
                        }
                        !isLastUa && isUserAgentRetryableHttpCode(resp.code) -> {
                            retryNextUa = true
                            null
                        }
                        else -> classifyFailure(resp.code, ct, sample)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: java.net.SocketTimeoutException) {
                StreamProbeResult(false, StreamProbeError.TIMEOUT, "Délai de réponse du flux dépassé (Timeout)")
            } catch (e: UnknownHostException) {
                StreamProbeResult(false, StreamProbeError.SERVER_OFFLINE, "Serveur de flux hors ligne (DNS introuvable)")
            } catch (e: java.net.ConnectException) {
                StreamProbeResult(false, StreamProbeError.SERVER_OFFLINE, "Connexion au flux refusée (hors ligne)")
            } catch (e: Exception) {
                StreamProbeResult(false, StreamProbeError.NETWORK_ERROR, redactSensitiveCredentials(e.localizedMessage ?: "Erreur réseau sur le flux"))
            }
            if (rangeOutcome != null) {
                if (rangeOutcome.ok) return@withContext rangeOutcome
                lastResult = rangeOutcome
                if (!retryNextUa) return@withContext lastResult
            }
        }
        lastResult
    }

    suspend fun verifyStreamReachability(streamUrl: String): Boolean =
        verifyStreamReachabilityDetailed(streamUrl).ok
}

enum class StreamProbeError {
    NONE,
    INVALID_STREAM,
    SERVER_OFFLINE,
    AUTH_FAILED,
    HTTP_403,
    WAF_BLOCKED,
    TIMEOUT,
    SLOW_SERVER,
    NETWORK_ERROR
}

data class StreamProbeResult(
    val ok: Boolean,
    val error: StreamProbeError = StreamProbeError.NONE,
    val detail: String = "",
    val httpCode: Int? = null
)

private val genericCategoryNames = setOf(
    "", "général", "general", "live", "live tv", "stalker live", "divers",
    "all", "tout", "uncategorized", "direct hls", "cinéma", "cinema", "séries", "series", "vod"
)

internal fun isSportCategoryOrName(category: String, name: String): Boolean {
    val cleanCat = category.trim().lowercase(Locale.ROOT)
    val sportTokens = listOf("sport", "bein", "foot", "canal+ sport", "rmc sport", "eurosport", "nba", "ufc", "f1", "dazn", "espn", "liga", "premier league", "رياضة")
    if (cleanCat !in genericCategoryNames) {
        return sportTokens.any { cleanCat.contains(it) }
    }
    val lowerName = name.lowercase(Locale.ROOT)
    return sportTokens.any { lowerName.contains(it) }
}

internal fun isKidsCategoryOrName(category: String, name: String): Boolean {
    val cleanCat = category.trim().lowercase(Locale.ROOT)
    val kidsTokens = listOf("kids", "jeunesse", "enfant", "cartoon", "disney", "nickelodeon", "gulli", "tiji", "boing", "boomerang", "piwi", "anim", "أطفال", "كرتون")
    if (cleanCat !in genericCategoryNames) {
        return kidsTokens.any { cleanCat.contains(it) }
    }
    val lowerName = name.lowercase(Locale.ROOT)
    return kidsTokens.any { lowerName.contains(it) }
}

internal fun isAdultCategoryOrName(category: String, name: String): Boolean {
    val text = "$category $name".lowercase(Locale.ROOT)
    return listOf("adult", "xxx", "+18", "18+", "erotic", "porn", "for adults").any {
        text.contains(it)
    }
}

internal fun extractCountryHint(name: String, category: String, tvgCountry: String = ""): String {
    val explicit = tvgCountry.trim().uppercase(Locale.ROOT)
    if (explicit.length == 2 && explicit.all(Char::isLetter)) return explicit
    val text = "$name $category".uppercase(Locale.ROOT)
    return when {
        text.contains("FR|") || text.contains("[FR]") || text.contains("FRANCE") -> "FR"
        text.contains("AR|") || text.contains("[AR]") || text.contains("ARAB") -> "AR"
        text.contains("UK|") || text.contains("[UK]") || text.contains("ENGLAND") || text.contains("GB|") -> "UK"
        text.contains("US|") || text.contains("[US]") || text.contains("USA") -> "US"
        text.contains("ES|") || text.contains("[ES]") || text.contains("SPAIN") || text.contains("ESPANA") -> "ES"
        text.contains("DE|") || text.contains("[DE]") || text.contains("GERMANY") -> "DE"
        text.contains("IT|") || text.contains("[IT]") || text.contains("ITALY") -> "IT"
        text.contains("BE|") || text.contains("[BE]") || text.contains("BELGIUM") -> "BE"
        text.contains("CH|") || text.contains("[CH]") || text.contains("SUISSE") -> "CH"
        text.contains("MA|") || text.contains("[MA]") || text.contains("MAROC") || text.contains("MOROCCO") -> "MA"
        text.contains("DZ|") || text.contains("[DZ]") || text.contains("ALGER") -> "DZ"
        text.contains("TN|") || text.contains("[TN]") || text.contains("TUNIS") -> "TN"
        text.contains("EG|") || text.contains("[EG]") || text.contains("EGYPT") -> "EG"
        text.contains("SA|") || text.contains("[SA]") || text.contains("SAUDI") || text.contains("KSA") -> "SA"
        text.contains("AE|") || text.contains("[AE]") || text.contains("UAE") || text.contains("DUBAI") -> "AE"
        text.contains("QA|") || text.contains("[QA]") || text.contains("QATAR") -> "QA"
        text.contains("TR|") || text.contains("[TR]") || text.contains("TURK") -> "TR"
        text.contains("PT|") || text.contains("[PT]") || text.contains("PORTUGAL") -> "PT"
        text.contains("NL|") || text.contains("[NL]") || text.contains("NETHERLAND") -> "NL"
        text.contains("CA|") || text.contains("[CA]") || text.contains("CANADA") -> "CA"
        text.contains("BR|") || text.contains("[BR]") || text.contains("BRAZIL") -> "BR"
        text.contains("SN|") || text.contains("[SN]") || text.contains("SENEGAL") -> "SN"
        text.contains("CI|") || text.contains("[CI]") || text.contains("IVOIRE") -> "CI"
        text.contains("CM|") || text.contains("[CM]") || text.contains("CAMEROUN") -> "CM"
        text.contains("LB|") || text.contains("[LB]") || text.contains("LEBANON") || text.contains("LIBAN") -> "LB"
        text.contains("IN|") || text.contains("[IN]") || text.contains("INDIA") -> "IN"
        text.contains("PK|") || text.contains("[PK]") || text.contains("PAKISTAN") -> "PK"
        text.contains("JP|") || text.contains("[JP]") || text.contains("JAPAN") -> "JP"
        else -> ""
    }
}
