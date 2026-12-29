package com.example.data.services

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.iptv.StalkerClient
import com.example.data.iptv.optCleanString
import com.example.data.iptv.sanitizeIptvCredential
import com.example.data.local.SubscriptionType
import com.example.data.iptv.detectSubscriptionText
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

data class QrTransferPayload(
    val name: String,
    val type: SubscriptionType,
    val serverUrl: String,
    val username: String = "",
    val password: String = "",
    val macAddress: String = "",
    val showLive: Boolean = true,
    val showMovies: Boolean = true,
    val showSeries: Boolean = true
)

data class QrSessionState(
    val isRunning: Boolean = false,
    val transferUrl: String = "",
    val sessionToken: String = "",
    val expiresAtMs: Long = 0L,
    val statusMessage: String = "",
    val receivedSubscriptionName: String? = null
)

object QrCodeGenerator {
    fun generate(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 2,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val darkColor = Color.rgb(15, 43, 118)   // RoyalCanvas
            val lightColor = Color.rgb(238, 244, 255) // SkyPearlCanvas
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (bitMatrix.get(x, y)) darkColor else lightColor)
                }
            }
            bmp
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * Embedded LAN HTTP transfer server for TV <-> Phone QR Pairing.
 * Strictly add-only permission during ephemeral 10-minute session: cannot delete, edit settings, or admin.
 */
class QrTransferServer(
    private val scope: CoroutineScope,
    private val onReceiveSubscription: suspend (QrTransferPayload) -> Unit
) {
    private val _state = MutableStateFlow(QrSessionState())
    val state: StateFlow<QrSessionState> = _state.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private val random = SecureRandom()
    private val sessionConsumed = AtomicBoolean(false)

    fun startSession() {
        stopSession()
        sessionConsumed.set(false)
        val tokenBytes = ByteArray(16).also { random.nextBytes(it) }
        val token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes)
        val expiresAt = System.currentTimeMillis() + 10 * 60 * 1000L

        acceptJob = scope.launch(Dispatchers.IO) {
            try {
                val socket = ServerSocket(0)
                serverSocket = socket
                val port = socket.localPort
                val detectedLanIp = findLanIpv4Address()
                val lanIp = detectedLanIp ?: "127.0.0.1"
                val url = "http://$lanIp:$port/transfer?token=$token"

                _state.value = QrSessionState(
                    isRunning = true,
                    transferUrl = url,
                    sessionToken = token,
                    expiresAtMs = expiresAt,
                    statusMessage = if (detectedLanIp != null) {
                        "Session active (usage unique • ajout uniquement • expire dans 10 min)"
                    } else {
                        "Adresse LAN indisponible (repli 127.0.0.1) — vérifiez la connexion Wi-Fi"
                    }
                )

                while (isActive && !socket.isClosed) {
                    val client = socket.accept()
                    launch(Dispatchers.IO) {
                        handleClient(client, token, expiresAt)
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    _state.value = QrSessionState(
                        isRunning = false,
                        statusMessage = "Serveur QR arrêté: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun stopSession() {
        acceptJob?.cancel()
        acceptJob = null
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
        _state.value = QrSessionState()
    }

    private suspend fun handleClient(client: Socket, expectedToken: String, expiresAt: Long) {
        client.use { sock ->
            sock.soTimeout = 15_000
            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0]
            val fullPath = parts[1]

            var contentLength = 0
            while (true) {
                val header = reader.readLine() ?: break
                if (header.isEmpty()) break
                if (header.startsWith("Content-Length:", true)) {
                    contentLength = header.substringAfter(':').trim().toIntOrNull() ?: 0
                }
            }

            if (System.currentTimeMillis() > expiresAt) {
                writeHttpResponse(sock, 403, "text/plain; charset=utf-8", "Session expirée")
                return
            }

            if (method == "GET" && fullPath.startsWith("/transfer")) {
                val queryToken = fullPath.substringAfter("token=", "").substringBefore("&")
                if (!tokensEqualConstantTime(queryToken, expectedToken)) {
                    writeHttpResponse(sock, 403, "text/plain; charset=utf-8", "Jeton invalide")
                    return
                }
                if (sessionConsumed.get()) {
                    writeHttpResponse(
                        sock,
                        403,
                        "text/plain; charset=utf-8",
                        "Jeton QR déjà consommé. Appuyez sur « Nouveau QR » sur la TV pour générer un nouveau code."
                    )
                    return
                }
                writeHttpResponse(sock, 200, "text/html; charset=utf-8", buildMobileTransferHtml(expectedToken))
            } else if (method == "POST" && fullPath.startsWith("/api/transfer")) {
                if (contentLength > 16384) {
                    writeHttpResponse(sock, 413, "application/json", """{"ok":false,"error":"Payload QR trop volumineux"}""")
                    return
                }
                val bodyChars = CharArray(contentLength.coerceIn(0, 16384))
                var read = 0
                while (read < bodyChars.size) {
                    val r = reader.read(bodyChars, read, bodyChars.size - read)
                    if (r <= 0) break
                    read += r
                }
                val bodyStr = String(bodyChars, 0, read)
                val parsed = parseSubmission(bodyStr, expectedToken)
                if (parsed == null) {
                    writeHttpResponse(sock, 400, "application/json", """{"ok":false,"error":"Payload, URL ou jeton invalide"}""")
                    return
                }
                if (!sessionConsumed.compareAndSet(false, true)) {
                    writeHttpResponse(sock, 403, "application/json", """{"ok":false,"error":"Jeton QR déjà consommé"}""")
                    return
                }
                try {
                    onReceiveSubscription(parsed)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    sessionConsumed.set(false)
                    writeHttpResponse(sock, 500, "application/json", """{"ok":false,"error":"Échec traitement abonnement"}""")
                    return
                }
                _state.value = _state.value.copy(
                    receivedSubscriptionName = parsed.name,
                    statusMessage = "Abonnement « ${parsed.name} » reçu et ajouté (jeton consommé) !"
                )
                writeHttpResponse(sock, 200, "application/json", """{"ok":true,"message":"Abonnement reçu par la TV"}""")
            } else {
                // Strictly forbid any delete, settings, or admin calls on this pairing server
                writeHttpResponse(sock, 403, "text/plain; charset=utf-8", "Action non autorisée dans cette session QR")
            }
        }
    }

    private fun parseSubmission(body: String, expectedToken: String): QrTransferPayload? {
        return try {
            val json = if (body.trim().startsWith("{")) {
                JSONObject(body)
            } else {
                val map = body.split("&").associate { pair ->
                    val kv = pair.split("=", limit = 2)
                    val k = URLDecoder.decode(kv.getOrElse(0) { "" }, "UTF-8")
                    val v = URLDecoder.decode(kv.getOrElse(1) { "" }, "UTF-8")
                    k to v
                }
                JSONObject(map)
            }
            if (!tokensEqualConstantTime(json.optCleanString("token"), expectedToken)) return null
            val showLive = json.optBooleanOrString("showLive", true)
            val showMovies = json.optBooleanOrString("showMovies", true)
            val showSeries = json.optBooleanOrString("showSeries", true)
            val stalker = StalkerClient()
            val rawText = json.optCleanString("rawText").ifBlank { json.optCleanString("text") }
            val declaredType = SubscriptionType.fromStringOrNull(json.optCleanString("type", "").uppercase())
            val rawServer = sanitizeIptvCredential(json.optCleanString("serverUrl"))
            val rawUser = sanitizeIptvCredential(json.optCleanString("username"))
            val rawPass = sanitizeIptvCredential(json.optCleanString("password"))
            val rawMac = sanitizeIptvCredential(json.optCleanString("macAddress"))
            val declaredName = json.optCleanString("name").trim()

            // Universal detection: covers links pasted from any app/provider (Xtream get.php /
            // player_api.php / xtream://, M3U/M3U8, Stalker + MAC, JSON payloads, messages).
            val combined = if (rawText.isNotBlank()) rawText else buildString {
                append(rawServer)
                if (rawUser.isNotBlank()) append("\nUsername: ").append(rawUser)
                if (rawPass.isNotBlank()) append("\nPassword: ").append(rawPass)
                if (rawMac.isNotBlank()) append("\nMAC: ").append(rawMac)
                if (declaredName.isNotBlank()) append("\nName: ").append(declaredName)
            }
            val detected = if (combined.isNotBlank()) detectSubscriptionText(combined) else null

            fun isComplete(type: SubscriptionType?, server: String, user: String, password: String, mac: String): Boolean {
                val parsed = server.toHttpUrlOrNull() ?: return false
                if (parsed.host.isBlank() || (parsed.scheme != "http" && parsed.scheme != "https")) return false
                return when (type) {
                    SubscriptionType.XTREAM -> user.isNotBlank() && password.isNotBlank()
                    SubscriptionType.STALKER -> stalker.isValidMacAddress(mac)
                    SubscriptionType.M3U, SubscriptionType.M3U8 -> true
                    null -> false
                }
            }

            val useDetected = detected != null && detected.serverUrl.isNotBlank() &&
                !isComplete(declaredType, rawServer, rawUser, rawPass, rawMac)
            // Prefer the universal parse when the declared fields are incomplete or point to a raw link.
            if (useDetected && detected != null) {
                val resolvedMac = if (detected.type == SubscriptionType.STALKER) stalker.normalizeMacAddress(detected.macAddress) else ""
                QrTransferPayload(
                    name = declaredName.ifBlank { detected.name }.ifBlank { "Abonnement QR" },
                    type = detected.type,
                    serverUrl = detected.serverUrl,
                    username = detected.username,
                    password = detected.password,
                    macAddress = resolvedMac,
                    showLive = showLive,
                    showMovies = showMovies,
                    showSeries = showSeries
                )
            } else {
                val type = declaredType ?: return null
                val serverUrl = rawServer
                val parsedUrl = serverUrl.toHttpUrlOrNull()
                if (parsedUrl == null || parsedUrl.host.isBlank() || (parsedUrl.scheme != "http" && parsedUrl.scheme != "https")) return null
                if (type == SubscriptionType.STALKER && !stalker.isValidMacAddress(rawMac)) return null
                QrTransferPayload(
                    name = declaredName.ifBlank { "Abonnement QR" },
                    type = type,
                    serverUrl = serverUrl,
                    username = rawUser,
                    password = rawPass,
                    macAddress = if (type == SubscriptionType.STALKER) stalker.normalizeMacAddress(rawMac) else rawMac,
                    showLive = showLive,
                    showMovies = showMovies,
                    showSeries = showSeries
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun writeHttpResponse(sock: Socket, code: Int, contentType: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val statusText = when (code) {
            200 -> "OK"
            400 -> "Bad Request"
            403 -> "Forbidden"
            413 -> "Payload Too Large"
            else -> "Error"
        }
        val headers = "HTTP/1.1 $code $statusText\r\n" +
            "Content-Type: $contentType\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        sock.getOutputStream().apply {
            write(headers.toByteArray(Charsets.UTF_8))
            write(bytes)
            flush()
        }
    }

    private fun findLanIpv4Address(): String? {
        return try {
            NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }
                .firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
                ?.hostAddress
        } catch (_: Exception) {
            null
        }
    }

    private fun JSONObject.optBooleanOrString(key: String, defaultValue: Boolean): Boolean {
        if (!has(key)) return defaultValue
        val raw = opt(key) ?: return defaultValue
        return when (raw) {
            is Boolean -> raw
            is Number -> raw.toInt() != 0
            is String -> when (raw.trim().lowercase()) {
                "true", "1", "yes", "on" -> true
                "false", "0", "no", "off" -> false
                else -> defaultValue
            }
            else -> defaultValue
        }
    }

    private fun tokensEqualConstantTime(a: String, b: String): Boolean {
        if (a.isEmpty() || b.isEmpty()) return false
        return MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
    }

    private fun buildMobileTransferHtml(token: String): String = """
        <!doctype html>
        <html lang="fr">
        <head>
          <meta charset="utf-8"/>
          <meta name="viewport" content="width=device-width,initial-scale=1"/>
          <title>ROKHOU WORLD LAUNCHER — Transfert Sécurisé</title>
          <style>
            body{margin:0;font-family:system-ui,sans-serif;background:radial-gradient(circle at top,#38BDF8 0%,#1742AD 38%,#2E1E6B 100%);color:#F8FAFC;padding:20px;min-height:100vh}
            .card{max-width:440px;margin:auto;background:rgba(20,53,138,.88);backdrop-filter:blur(16px);border:1px solid rgba(235,210,130,.45);border-radius:24px;padding:24px;box-shadow:0 18px 48px rgba(14,43,122,.45)}
            h1{font-size:20px;margin:0 0 6px;color:#EBD282;letter-spacing:.08em}
            p{font-size:13px;color:#E2E8F0;margin:0 0 16px;line-height:1.45}
            label{display:block;font-size:12px;color:#E2E8F0;margin:10px 0 4px}
            input,select{width:100%;box-sizing:border-box;padding:12px;border-radius:14px;border:1px solid rgba(125,211,252,.38);background:rgba(15,43,118,.88);color:#F8FAFC;font-size:14px}
            button{margin-top:18px;width:100%;padding:14px;border:0;border-radius:999px;background:linear-gradient(90deg,#2563EB,#38BDF8,#7C3AED);color:#F8FAFC;font-weight:700;font-size:15px;cursor:pointer}
            button:disabled{opacity:.6}
            .ok{margin-top:14px;color:#7DD3FC;font-weight:600;font-size:14px}
            .err{margin-top:14px;color:#EBD282;font-weight:600;font-size:14px}
          </style>
        </head>
        <body>
          <div class="card">
            <h1>ROKHOU WORLD LAUNCHER</h1>
            <p>Transfert sécurisé vers votre TV (jeton éphémère à usage unique • ajout d'abonnement uniquement).</p>
            <form id="f">
              <input type="hidden" name="token" value="$token"/>
              <label>Format</label>
              <select name="type"><option value="XTREAM">Xtream Codes</option><option value="M3U">M3U</option><option value="M3U8">M3U8</option><option value="STALKER">Stalker Portal</option></select>
              <label>Nom</label><input name="name" placeholder="Mon Abonnement" required/>
              <label>URL Serveur / M3U / Portail</label><input name="serverUrl" placeholder="http://..." required/>
              <label>Utilisateur (Xtream)</label><input name="username"/>
              <label>Mot de passe (Xtream)</label><input name="password" type="password"/>
              <label>Adresse MAC (Stalker)</label><input name="macAddress" placeholder="00:1A:79:..."/>
              <div style="display:flex;gap:12px;margin-top:12px;flex-wrap:wrap">
                <label style="display:flex;align-items:center;gap:6px;margin:0"><input type="checkbox" name="showLive" checked style="width:auto"/>القنوات (Live)</label>
                <label style="display:flex;align-items:center;gap:6px;margin:0"><input type="checkbox" name="showMovies" checked style="width:auto"/>الأفلام (VOD)</label>
                <label style="display:flex;align-items:center;gap:6px;margin:0"><input type="checkbox" name="showSeries" checked style="width:auto"/>المسلسلات (Series)</label>
              </div>
              <button id="btn" type="submit">Envoyer vers la TV</button>
              <div id="msg"></div>
            </form>
          </div>
          <script>
            document.getElementById('f').onsubmit = async (e) => {
              e.preventDefault();
              const btn = document.getElementById('btn');
              const msg = document.getElementById('msg');
              btn.disabled = true;
              msg.className = '';
              msg.textContent = 'Envoi en cours...';
              try {
                const fd = new FormData(e.target);
                const data = Object.fromEntries(fd.entries());
                data.showLive = !!e.target.querySelector('[name="showLive"]').checked;
                data.showMovies = !!e.target.querySelector('[name="showMovies"]').checked;
                data.showSeries = !!e.target.querySelector('[name="showSeries"]').checked;
                const res = await fetch('/api/transfer', {method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(data)});
                const text = await res.text();
                let j = null;
                try { j = JSON.parse(text); } catch(_) {}
                if (res.ok && j && j.ok) {
                  msg.className = 'ok';
                  msg.textContent = 'Abonnement transmis à la TV avec succès !';
                } else {
                  msg.className = 'err';
                  msg.textContent = (j && j.error) ? j.error : ('Erreur serveur (' + res.status + ')');
                  btn.disabled = false;
                }
              } catch (err) {
                msg.className = 'err';
                msg.textContent = 'Connexion interrompue. Vérifiez le Wi-Fi et réessayez.';
                btn.disabled = false;
              }
            };
          </script>
        </body>
        </html>
    """.trimIndent()
}

class QrPhoneSender(
    private val http: OkHttpClient = com.example.data.iptv.IptvNetworkPool.deriveClient(
        connectTimeoutSec = 10L,
        readTimeoutSec = 15L,
        writeTimeoutSec = 15L,
        callTimeoutSec = 25L
    )
) {
    suspend fun pushToTv(transferUrl: String, payload: QrTransferPayload): Result<String> = withContext(Dispatchers.IO) {
        try {
            val trimmed = transferUrl.trim()
            val parsedTransfer = trimmed.toHttpUrlOrNull()
                ?: return@withContext Result.failure(IllegalArgumentException("URL de transfert QR invalide"))
            val token = parsedTransfer.queryParameter("token")?.trim().orEmpty()
            if (token.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Jeton QR manquant dans l'URL"))
            }
            val cleanServerUrl = sanitizeIptvCredential(payload.serverUrl)
            val cleanUsername = sanitizeIptvCredential(payload.username)
            val cleanPassword = sanitizeIptvCredential(payload.password)
            val cleanMac = sanitizeIptvCredential(payload.macAddress)
            val parsedServer = cleanServerUrl.toHttpUrlOrNull()
            if (parsedServer == null || parsedServer.host.isBlank() || (parsedServer.scheme != "http" && parsedServer.scheme != "https")) {
                return@withContext Result.failure(IllegalArgumentException("URL du serveur IPTV invalide"))
            }
            val stalker = StalkerClient()
            if (payload.type == SubscriptionType.STALKER && !stalker.isValidMacAddress(cleanMac)) {
                return@withContext Result.failure(IllegalArgumentException("Adresse MAC Stalker invalide"))
            }
            val normalizedMac = if (payload.type == SubscriptionType.STALKER) {
                stalker.normalizeMacAddress(cleanMac)
            } else {
                cleanMac
            }
            val basePostUrl = parsedTransfer.newBuilder()
                .encodedPath("/api/transfer")
                .query(null)
                .fragment(null)
                .build()
                .toString()
            val json = JSONObject().apply {
                put("token", token)
                put("name", payload.name.ifBlank { "Abonnement QR" })
                put("type", payload.type.name)
                put("serverUrl", cleanServerUrl)
                put("username", cleanUsername)
                put("password", cleanPassword)
                put("macAddress", normalizedMac)
                put("showLive", payload.showLive)
                put("showMovies", payload.showMovies)
                put("showSeries", payload.showSeries)
            }
            val req = Request.Builder()
                .url(basePostUrl)
                .post(json.toString().toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(req).execute().use { resp ->
                val rawBody = runCatching { resp.peekBody(65_536).string() }.getOrDefault("")
                val bodyJson = runCatching { JSONObject(rawBody) }.getOrNull()
                val ok = resp.isSuccessful && (bodyJson?.optBoolean("ok", false) == true)
                if (ok) {
                    Result.success("Abonnement transmis à la TV avec succès")
                } else {
                    val err = bodyJson?.optCleanString("error")?.takeIf { it.isNotBlank() }
                        ?: "Échec du transfert (${resp.code})"
                    Result.failure(IllegalStateException(com.example.data.iptv.redactSensitiveCredentials(err)))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
