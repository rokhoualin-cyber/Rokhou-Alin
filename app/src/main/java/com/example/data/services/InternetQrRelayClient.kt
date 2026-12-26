package com.example.data.services

import com.example.data.iptv.StalkerClient
import com.example.data.iptv.optCleanString
import com.example.data.iptv.sanitizeIptvCredential
import com.example.data.local.SubscriptionType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.Collections
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class InternetQrSessionState(
    val isConfigured: Boolean = false,
    val relayBaseUrl: String = "",
    val isRunning: Boolean = false,
    val isConnecting: Boolean = false,
    val sessionId: String = "",
    val singleUseToken: String = "",
    val pairingUrl: String = "",
    val expiresAtMs: Long = 0L,
    val scope: String = InternetQrRelayClient.SCOPE_ADD_SUBSCRIPTION_ONLY,
    val statusMessage: String = "",
    val errorMessage: String? = null,
    val confirmedSubscriptionName: String? = null
)

data class PendingInternetQrTransfer(
    val relayBaseUrl: String,
    val sessionId: String,
    val singleUseToken: String,
    val expiresAtMs: Long,
    val scope: String,
    val isEndToEndEncrypted: Boolean,
    val payload: QrTransferPayload
)

data class ParsedRelayPairingLink(
    val relayBaseUrl: String,
    val sessionId: String,
    val singleUseToken: String,
    val scope: String,
    val ephemeralKeyBase64Url: String?
)

data class CreatedRelaySession(
    val relayBaseUrl: String,
    val sessionId: String,
    val singleUseToken: String,
    val expiresAtMs: Long,
    val pairingUrl: String,
    val ephemeralKeyBase64Url: String
)

sealed interface RelayPollOutcome {
    data object Pending : RelayPollOutcome
    data class Submitted(val pending: PendingInternetQrTransfer) : RelayPollOutcome
    data object ExpiredOrConsumed : RelayPollOutcome
    data class Error(val message: String) : RelayPollOutcome
}

/**
 * Client HTTPS sécurisé pour le transfert QR via Internet (Relais HTTPS éphémère).
 *
 * Garanties de sécurité :
 * - HTTPS strict uniquement (refuse http:// ou URL vide, aucune simulation).
 * - Jeton temporaire à usage unique + expiration courte (5 min max par défaut).
 * - Portée stricte `ADD_SUBSCRIPTION_ONLY` : aucun accès aux paramètres, favoris ou historique.
 * - Chiffrement client bout-en-bout AES-256-GCM via fragment `#k=` non transmis au serveur dans l'URL HTTP.
 * - Validation explicite requise sur l'écran TV avant enregistrement et synchronisation.
 */
class InternetQrRelayClient(
    private val http: OkHttpClient = com.example.data.iptv.IptvNetworkPool.deriveClient(
        connectTimeoutSec = 12L,
        readTimeoutSec = 15L,
        writeTimeoutSec = 15L,
        callTimeoutSec = 30L
    )
) {
    private val random = SecureRandom()
    private val consumedSessionKeys: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    fun normalizeHttpsRelayUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) {
            return Result.failure(
                IllegalStateException("Aucun serveur relais HTTPS configuré. Saisissez l'URL HTTPS de votre relais.")
            )
        }
        return try {
            val uri = URI(trimmed)
            if (!uri.scheme.equals("https", ignoreCase = true)) {
                return Result.failure(
                    IllegalArgumentException("Sécurité : le serveur relais Internet doit utiliser HTTPS (https://...).")
                )
            }
            val host = uri.host
            if (host.isNullOrBlank()) {
                return Result.failure(IllegalArgumentException("Nom d'hôte du serveur relais invalide."))
            }
            val portPart = if (uri.port != -1) ":${uri.port}" else ""
            val pathPart = uri.rawPath.orEmpty().trimEnd('/')
            Result.success("https://$host$portPart$pathPart")
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("URL relais HTTPS invalide : ${e.localizedMessage}"))
        }
    }

    fun generateEphemeralKeyBase64Url(): String {
        val keyBytes = ByteArray(32).also { random.nextBytes(it) }
        return encodeBase64Url(keyBytes)
    }

    fun buildPairingQrUrl(
        relayBaseUrl: String,
        sessionId: String,
        singleUseToken: String,
        ephemeralKeyBase64Url: String,
        serverProvidedPairUrl: String? = null
    ): String {
        val baseUrl = serverProvidedPairUrl?.takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: buildString {
                append(relayBaseUrl.trimEnd('/'))
                append("/pair?sessionId=")
                append(URLEncoder.encode(sessionId, "UTF-8"))
                append("&token=")
                append(URLEncoder.encode(singleUseToken, "UTF-8"))
                append("&scope=")
                append(SCOPE_ADD_SUBSCRIPTION_ONLY)
            }
        val withoutFragment = baseUrl.substringBefore("#")
        return "$withoutFragment#k=$ephemeralKeyBase64Url"
    }

    fun parseRelayPairingUrl(rawUrl: String): Result<ParsedRelayPairingLink> {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Le lien QR Internet doit utiliser HTTPS."))
        }
        return try {
            val uri = URI(trimmed)
            val host = uri.host ?: return Result.failure(IllegalArgumentException("Hôte relais manquant."))
            val portPart = if (uri.port != -1) ":${uri.port}" else ""
            val rawPath = uri.rawPath.orEmpty()
            val basePath = when {
                rawPath.endsWith("/pair") -> rawPath.removeSuffix("/pair")
                rawPath.endsWith("/transfer") -> rawPath.removeSuffix("/transfer")
                else -> ""
            }.trimEnd('/')
            val relayBaseUrl = "https://$host$portPart$basePath"

            val queryParams = parseQueryParams(uri.rawQuery.orEmpty())
            val sessionId = queryParams["sessionId"].orEmpty().ifBlank { queryParams["sid"].orEmpty() }
            val token = queryParams["token"].orEmpty()
            val scope = queryParams["scope"].orEmpty().ifBlank { SCOPE_ADD_SUBSCRIPTION_ONLY }

            if (sessionId.isBlank() || token.isBlank()) {
                return Result.failure(IllegalArgumentException("Identifiant de session ou jeton manquant dans le QR."))
            }
            if (scope != SCOPE_ADD_SUBSCRIPTION_ONLY) {
                return Result.failure(SecurityException("Portée QR non autorisée : $scope"))
            }

            val fragment = uri.rawFragment.orEmpty()
            val keyParam = parseQueryParams(fragment)["k"]?.takeIf { it.isNotBlank() }

            Result.success(
                ParsedRelayPairingLink(
                    relayBaseUrl = relayBaseUrl,
                    sessionId = sessionId,
                    singleUseToken = token,
                    scope = scope,
                    ephemeralKeyBase64Url = keyParam
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun encryptWithEphemeralKey(payload: QrTransferPayload, ephemeralKeyBase64Url: String): String {
        val keyBytes = decodeBase64Url(ephemeralKeyBase64Url)
        require(keyBytes.size == 32) { "Clé éphémère AES-256 invalide" }
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        val plaintext = payloadToJson(payload).toString().toByteArray(Charsets.UTF_8)
        val ciphertext = cipher.doFinal(plaintext)
        return JSONObject().apply {
            put("alg", "AES-256-GCM")
            put("iv", encodeBase64Url(iv))
            put("ct", encodeBase64Url(ciphertext))
        }.toString()
    }

    fun decryptWithEphemeralKey(encryptedBlobJson: String, ephemeralKeyBase64Url: String): Result<QrTransferPayload> {
        return try {
            val keyBytes = decodeBase64Url(ephemeralKeyBase64Url)
            require(keyBytes.size == 32) { "Clé éphémère AES-256 invalide" }
            val envelope = JSONObject(encryptedBlobJson)
            val iv = decodeBase64Url(envelope.getString("iv"))
            val ciphertext = decodeBase64Url(envelope.getString("ct"))
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
            val plain = String(cipher.doFinal(ciphertext), Charsets.UTF_8)
            val payload = jsonToPayload(JSONObject(plain))
                ?: return Result.failure(IllegalArgumentException("Contenu déchiffré invalide"))
            Result.success(payload)
        } catch (e: Exception) {
            Result.failure(SecurityException("Déchiffrement E2EE impossible : ${e.localizedMessage}"))
        }
    }

    suspend fun createSession(rawRelayUrl: String): Result<CreatedRelaySession> = withContext(Dispatchers.IO) {
        val baseRes = normalizeHttpsRelayUrl(rawRelayUrl)
        val relayBaseUrl = baseRes.getOrElse { return@withContext Result.failure(it) }

        val ephemeralKey = generateEphemeralKeyBase64Url()
        val reqBody = JSONObject().apply {
            put("scope", SCOPE_ADD_SUBSCRIPTION_ONLY)
            put("ttlSeconds", DEFAULT_TTL_SECONDS)
            put("singleUse", true)
            put("e2ee", true)
        }.toString()

        try {
            val req = Request.Builder()
                .url("$relayBaseUrl/v1/qr-sessions")
                .post(reqBody.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            http.newCall(req).execute().use { resp ->
                val rawBody = runCatching { resp.peekBody(262_144).string() }.getOrDefault("")
                if (!resp.isSuccessful) {
                    val msg = when (resp.code) {
                        429 -> "Serveur relais surchargé (HTTP 429) — réessayez dans un instant."
                        503 -> "Serveur relais temporairement indisponible (HTTP 503)."
                        else -> "Serveur relais HTTP ${resp.code} : refus de création de session"
                    }
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val json = JSONObject(rawBody)
                val sessionId = json.optString("sessionId").trim()
                val token = json.optString("singleUseToken").ifBlank { json.optString("token") }.trim()
                val respScope = json.optString("scope", SCOPE_ADD_SUBSCRIPTION_ONLY).trim()
                if (sessionId.isBlank() || token.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Réponse relais incomplète (sessionId/token manquant)."))
                }
                if (respScope != SCOPE_ADD_SUBSCRIPTION_ONLY) {
                    return@withContext Result.failure(SecurityException("Le relais a retourné une portée non autorisée : $respScope"))
                }
                val now = System.currentTimeMillis()
                val rawExp = json.optLong("expiresAtMs", 0L)
                val ttlSec = json.optLong("expiresInSeconds", DEFAULT_TTL_SECONDS).coerceIn(30L, MAX_TTL_SECONDS)
                val expiresAtMs = if (rawExp > now) minOf(rawExp, now + MAX_TTL_SECONDS * 1000L) else now + ttlSec * 1000L
                val pairingUrl = buildPairingQrUrl(
                    relayBaseUrl = relayBaseUrl,
                    sessionId = sessionId,
                    singleUseToken = token,
                    ephemeralKeyBase64Url = ephemeralKey,
                    serverProvidedPairUrl = json.optString("pairUrl").takeIf { it.isNotBlank() }
                )
                Result.success(
                    CreatedRelaySession(
                        relayBaseUrl = relayBaseUrl,
                        sessionId = sessionId,
                        singleUseToken = token,
                        expiresAtMs = expiresAtMs,
                        pairingUrl = pairingUrl,
                        ephemeralKeyBase64Url = ephemeralKey
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pollSession(session: CreatedRelaySession, nowMs: Long = System.currentTimeMillis()): RelayPollOutcome =
        withContext(Dispatchers.IO) {
            val replayKey = replayGuardKey(session.relayBaseUrl, session.sessionId, session.singleUseToken)
            if (consumedSessionKeys.contains(replayKey)) {
                return@withContext RelayPollOutcome.ExpiredOrConsumed
            }
            if (nowMs > session.expiresAtMs) {
                consumedSessionKeys.add(replayKey)
                return@withContext RelayPollOutcome.ExpiredOrConsumed
            }
            try {
                val encodedToken = URLEncoder.encode(session.singleUseToken, "UTF-8")
                val req = Request.Builder()
                    .url("${session.relayBaseUrl}/v1/qr-sessions/${session.sessionId}?token=$encodedToken")
                    .get()
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (resp.code == 404 || resp.code == 410) {
                        consumedSessionKeys.add(replayKey)
                        return@withContext RelayPollOutcome.ExpiredOrConsumed
                    }
                    if (resp.code == 401 || resp.code == 403) {
                        return@withContext RelayPollOutcome.Error("Accès refusé par le serveur relais (jeton invalide ou révoqué).")
                    }
                    if (resp.code == 429) {
                        return@withContext RelayPollOutcome.Error("Serveur relais surchargé (HTTP 429) — patientez.")
                    }
                    if (resp.code == 503) {
                        return@withContext RelayPollOutcome.Error("Serveur relais temporairement indisponible (HTTP 503).")
                    }
                    val body = runCatching { resp.peekBody(262_144).string() }.getOrDefault("")
                    if (!resp.isSuccessful) {
                        return@withContext RelayPollOutcome.Error("Erreur relais HTTP ${resp.code}")
                    }
                    parsePolledSessionResponse(body, session, nowMs)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                RelayPollOutcome.Error(e.localizedMessage ?: "Erreur réseau relais HTTPS")
            }
        }

    fun parsePolledSessionResponse(
        responseJson: String,
        session: CreatedRelaySession,
        nowMs: Long = System.currentTimeMillis()
    ): RelayPollOutcome {
        val replayKey = replayGuardKey(session.relayBaseUrl, session.sessionId, session.singleUseToken)
        if (consumedSessionKeys.contains(replayKey) || nowMs > session.expiresAtMs) {
            consumedSessionKeys.add(replayKey)
            return RelayPollOutcome.ExpiredOrConsumed
        }
        return try {
            val json = JSONObject(responseJson)
            val status = json.optString("status", "PENDING").uppercase()
            when (status) {
                "PENDING" -> RelayPollOutcome.Pending
                "EXPIRED", "CONSUMED", "REJECTED", "REVOKED" -> {
                    consumedSessionKeys.add(replayKey)
                    RelayPollOutcome.ExpiredOrConsumed
                }
                "SUBMITTED", "READY" -> {
                    val scope = json.optString("scope", "").trim()
                    if (scope != SCOPE_ADD_SUBSCRIPTION_ONLY) {
                        consumedSessionKeys.add(replayKey)
                        return RelayPollOutcome.Error("Sécurité : portée refusée ($scope). Seul l'ajout d'abonnement est autorisé.")
                    }
                    val responseToken = json.optString("token", session.singleUseToken)
                    if (responseToken != session.singleUseToken) {
                        return RelayPollOutcome.Error("Jeton de session incohérent.")
                    }

                    val encryptedBlob = json.optString("encryptedPayload").trim()
                    val plainObj = json.optJSONObject("payload")

                    val (payload, isE2ee) = when {
                        encryptedBlob.isNotEmpty() -> {
                            val dec = decryptWithEphemeralKey(encryptedBlob, session.ephemeralKeyBase64Url)
                            val p = dec.getOrElse {
                                return RelayPollOutcome.Error(it.localizedMessage ?: "Échec du déchiffrement")
                            }
                            p to true
                        }
                        plainObj != null -> {
                            val p = jsonToPayload(plainObj)
                                ?: return RelayPollOutcome.Error("Données d'abonnement reçues invalides.")
                            p to false
                        }
                        else -> return RelayPollOutcome.Error("Aucun abonnement dans la réponse du relais.")
                    }

                    consumedSessionKeys.add(replayKey)
                    RelayPollOutcome.Submitted(
                        PendingInternetQrTransfer(
                            relayBaseUrl = session.relayBaseUrl,
                            sessionId = session.sessionId,
                            singleUseToken = session.singleUseToken,
                            expiresAtMs = session.expiresAtMs,
                            scope = scope,
                            isEndToEndEncrypted = isE2ee,
                            payload = payload
                        )
                    )
                }
                else -> RelayPollOutcome.Error("Statut relais inconnu : $status")
            }
        } catch (e: Exception) {
            RelayPollOutcome.Error("Réponse relais illisible : ${e.localizedMessage}")
        }
    }

    suspend fun consumeOrRejectSession(
        relayBaseUrl: String,
        sessionId: String,
        singleUseToken: String,
        accepted: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        consumedSessionKeys.add(replayGuardKey(relayBaseUrl, sessionId, singleUseToken))
        try {
            val body = JSONObject().apply {
                put("token", singleUseToken)
                put("accepted", accepted)
                put("scope", SCOPE_ADD_SUBSCRIPTION_ONLY)
            }.toString()
            val req = Request.Builder()
                .url("${relayBaseUrl.trimEnd('/')}/v1/qr-sessions/$sessionId/consume")
                .post(body.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.isSuccessful || resp.code == 404 || resp.code == 410) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException("Échec clôture jeton relais (HTTP ${resp.code})"))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun submitViaRelay(
        transferUrl: String,
        payload: QrTransferPayload
    ): Result<String> = withContext(Dispatchers.IO) {
        val parsedServer = payload.serverUrl.trim().toHttpUrlOrNull()
        if (parsedServer == null || parsedServer.host.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("URL du serveur IPTV invalide"))
        }
        val stalker = StalkerClient()
        if (payload.type == SubscriptionType.STALKER && !stalker.isValidMacAddress(payload.macAddress)) {
            return@withContext Result.failure(IllegalArgumentException("Adresse MAC Stalker invalide"))
        }
        val normalizedPayload = if (payload.type == SubscriptionType.STALKER) {
            payload.copy(macAddress = stalker.normalizeMacAddress(payload.macAddress))
        } else {
            payload
        }
        val link = parseRelayPairingUrl(transferUrl).getOrElse { return@withContext Result.failure(it) }
        val replayKey = replayGuardKey(link.relayBaseUrl, link.sessionId, link.singleUseToken)
        if (consumedSessionKeys.contains(replayKey)) {
            return@withContext Result.failure(SecurityException("Ce jeton QR à usage unique a déjà été utilisé."))
        }
        try {
            val bodyJson = JSONObject().apply {
                put("token", link.singleUseToken)
                put("scope", SCOPE_ADD_SUBSCRIPTION_ONLY)
                if (!link.ephemeralKeyBase64Url.isNullOrBlank()) {
                    put("encryptedPayload", encryptWithEphemeralKey(normalizedPayload, link.ephemeralKeyBase64Url))
                } else {
                    put("payload", payloadToJson(normalizedPayload))
                }
            }
            val req = Request.Builder()
                .url("${link.relayBaseUrl}/v1/qr-sessions/${link.sessionId}/submit")
                .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    consumedSessionKeys.add(replayKey)
                    Result.success("Abonnement chiffré envoyé au relais HTTPS — confirmez sur la TV.")
                } else {
                    val errMsg = when (resp.code) {
                        401, 403 -> "Jeton expiré, révoqué ou déjà utilisé."
                        404, 410 -> "Session expirée ou introuvable sur le relais."
                        else -> "Échec d'envoi vers le relais HTTPS (HTTP ${resp.code})."
                    }
                    Result.failure(IllegalStateException(errMsg))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun markTokenConsumedLocally(relayBaseUrl: String, sessionId: String, singleUseToken: String) {
        consumedSessionKeys.add(replayGuardKey(relayBaseUrl, sessionId, singleUseToken))
    }

    fun isTokenConsumedLocally(relayBaseUrl: String, sessionId: String, singleUseToken: String): Boolean =
        consumedSessionKeys.contains(replayGuardKey(relayBaseUrl, sessionId, singleUseToken))

    private fun replayGuardKey(relayBaseUrl: String, sessionId: String, singleUseToken: String): String =
        "${relayBaseUrl.trimEnd('/')}|$sessionId|$singleUseToken"

    private fun payloadToJson(payload: QrTransferPayload): JSONObject = JSONObject().apply {
        put("name", payload.name.ifBlank { "Abonnement TV" })
        put("type", payload.type.name)
        put("serverUrl", payload.serverUrl.trim())
        put("username", payload.username.trim())
        put("password", payload.password)
        put("macAddress", payload.macAddress.trim())
        put("showLive", payload.showLive)
        put("showMovies", payload.showMovies)
        put("showSeries", payload.showSeries)
    }

    private fun jsonToPayload(json: JSONObject): QrTransferPayload? {
        val serverUrl = sanitizeIptvCredential(json.optCleanString("serverUrl"))
        val parsedServer = serverUrl.toHttpUrlOrNull()
        if (parsedServer == null || parsedServer.host.isBlank()) return null
        val typeStr = json.optCleanString("type", "XTREAM").uppercase()
        val type = SubscriptionType.fromStringOrNull(typeStr) ?: return null
        val rawMac = sanitizeIptvCredential(json.optCleanString("macAddress"))
        val stalker = StalkerClient()
        if (type == SubscriptionType.STALKER && !stalker.isValidMacAddress(rawMac)) return null
        return QrTransferPayload(
            name = json.optCleanString("name").trim().ifBlank { "Abonnement QR Internet" },
            type = type,
            serverUrl = serverUrl,
            username = sanitizeIptvCredential(json.optCleanString("username")),
            password = sanitizeIptvCredential(json.optCleanString("password")),
            macAddress = if (type == SubscriptionType.STALKER) stalker.normalizeMacAddress(rawMac) else rawMac,
            showLive = json.optBoolean("showLive", true),
            showMovies = json.optBoolean("showMovies", true),
            showSeries = json.optBoolean("showSeries", true)
        )
    }

    private fun parseQueryParams(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        return rawQuery.split("&")
            .mapNotNull { pair ->
                val parts = pair.split("=", limit = 2)
                val key = URLDecoder.decode(parts.getOrElse(0) { "" }, "UTF-8")
                if (key.isBlank()) null
                else key to URLDecoder.decode(parts.getOrElse(1) { "" }, "UTF-8")
            }
            .toMap()
    }

    private fun encodeBase64Url(bytes: ByteArray): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        val out = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(alphabet[(triple ushr 18) and 0x3F])
            out.append(alphabet[(triple ushr 12) and 0x3F])
            if (hasB1) out.append(alphabet[(triple ushr 6) and 0x3F])
            if (hasB2) out.append(alphabet[triple and 0x3F])
            i += 3
        }
        return out.toString()
    }

    private fun decodeBase64Url(input: String): ByteArray {
        val clean = input.trim().trimEnd('=')
        if (clean.isEmpty()) return ByteArray(0)
        val out = ArrayList<Byte>((clean.length * 3) / 4)
        var buffer = 0
        var bitsLeft = 0
        for (ch in clean) {
            val v = when (ch) {
                in 'A'..'Z' -> ch - 'A'
                in 'a'..'z' -> ch - 'a' + 26
                in '0'..'9' -> ch - '0' + 52
                '-', '+' -> 62
                '_', '/' -> 63
                else -> throw IllegalArgumentException("Caractère Base64URL invalide")
            }
            buffer = (buffer shl 6) or v
            bitsLeft += 6
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                out.add(((buffer ushr bitsLeft) and 0xFF).toByte())
            }
        }
        return out.toByteArray()
    }

    companion object {
        const val SCOPE_ADD_SUBSCRIPTION_ONLY = "ADD_SUBSCRIPTION_ONLY"
        const val DEFAULT_TTL_SECONDS = 300L
        const val MAX_TTL_SECONDS = 300L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
