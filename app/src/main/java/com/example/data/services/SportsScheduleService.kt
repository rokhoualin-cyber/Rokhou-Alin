package com.example.data.services

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class SportLeagueSpec(
    val key: String,
    val label: String,
    val espnPath: String
)

data class SportMatchEvent(
    val id: String,
    val leagueLabel: String,
    val homeTeam: String,
    val awayTeam: String,
    val homeScore: String,
    val awayScore: String,
    val statusText: String,
    val startTimeText: String,
    val isLive: Boolean,
    val venue: String = "",
    val broadcastHint: String = ""
)

class SportsScheduleService(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    val supportedLeagues: List<SportLeagueSpec> = listOf(
        SportLeagueSpec("ucl", "Champions League", "soccer/uefa.champions"),
        SportLeagueSpec("ligue1", "Ligue 1", "soccer/fra.1"),
        SportLeagueSpec("epl", "Premier League", "soccer/eng.1"),
        SportLeagueSpec("laliga", "LaLiga", "soccer/esp.1"),
        SportLeagueSpec("nba", "NBA", "basketball/nba")
    )

    suspend fun fetchScoreboard(leagueKey: String): Result<List<SportMatchEvent>> = withContext(Dispatchers.IO) {
        val spec = supportedLeagues.firstOrNull { it.key == leagueKey } ?: supportedLeagues.first()
        val url = "https://site.api.espn.com/apis/site/v2/sports/${spec.espnPath}/scoreboard"
        try {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "RokhouDigitalPro/3.0")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Serveur Sport HTTP ${resp.code} (${resp.message.ifBlank { "erreur" }})")
                    )
                }
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Réponse programme sport vide"))
                }
                parseEspnScoreboardJson(body, spec.label)
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Programme sportif indisponible hors ligne", e))
        }
    }

    fun parseEspnScoreboardJson(jsonText: String, leagueLabel: String): Result<List<SportMatchEvent>> {
        return try {
            val root = JSONObject(jsonText)
            val events = root.optJSONArray("events") ?: return Result.success(emptyList())
            val list = buildList {
                for (i in 0 until events.length()) {
                    val ev = events.optJSONObject(i) ?: continue
                    val id = ev.optString("id").ifBlank { "${leagueLabel}_$i" }
                    val comp = ev.optJSONArray("competitions")?.optJSONObject(0) ?: continue
                    val competitors = comp.optJSONArray("competitors") ?: continue
                    var homeTeam = ""
                    var awayTeam = ""
                    var homeScore = ""
                    var awayScore = ""
                    for (c in 0 until competitors.length()) {
                        val entry = competitors.optJSONObject(c) ?: continue
                        val teamName = entry.optJSONObject("team")?.optString("shortDisplayName")
                            ?.ifBlank { entry.optJSONObject("team")?.optString("displayName").orEmpty() }
                            .orEmpty()
                        val score = entry.optString("score", "")
                        if (entry.optString("homeAway") == "home") {
                            homeTeam = teamName
                            homeScore = score
                        } else {
                            awayTeam = teamName
                            awayScore = score
                        }
                    }
                    if (homeTeam.isBlank() && awayTeam.isBlank()) continue
                    val statusObj = comp.optJSONObject("status") ?: ev.optJSONObject("status")
                    val statusType = statusObj?.optJSONObject("type")
                    val state = statusType?.optString("state").orEmpty()
                    val statusDetail = statusType?.optString("shortDetail")
                        ?.ifBlank { statusType.optString("description") }
                        .orEmpty()
                    val venue = comp.optJSONObject("venue")?.optString("fullName").orEmpty()
                    val broadcasts = comp.optJSONArray("broadcasts")
                    val broadcastHint = buildString {
                        if (broadcasts != null && broadcasts.length() > 0) {
                            val names = broadcasts.optJSONObject(0)?.optJSONArray("names")
                            if (names != null) {
                                for (b in 0 until names.length()) {
                                    val n = names.optString(b)
                                    if (n.isNotBlank()) {
                                        if (isNotEmpty()) append(", ")
                                        append(n)
                                    }
                                }
                            }
                        }
                    }
                    add(
                        SportMatchEvent(
                            id = id,
                            leagueLabel = leagueLabel,
                            homeTeam = homeTeam.ifBlank { "Équipe A" },
                            awayTeam = awayTeam.ifBlank { "Équipe B" },
                            homeScore = homeScore.ifBlank { "-" },
                            awayScore = awayScore.ifBlank { "-" },
                            statusText = statusDetail.ifBlank { ev.optString("date").take(16).replace("T", " ") },
                            startTimeText = ev.optString("date").take(16).replace("T", " "),
                            isLive = state.equals("in", ignoreCase = true),
                            venue = venue,
                            broadcastHint = broadcastHint
                        )
                    )
                }
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("JSON Sport invalide : ${e.localizedMessage}", e))
        }
    }
}
